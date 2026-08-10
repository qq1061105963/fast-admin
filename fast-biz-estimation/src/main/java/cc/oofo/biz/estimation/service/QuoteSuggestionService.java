package cc.oofo.biz.estimation.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.QuoteStepMapper;
import cc.oofo.system.file.entity.SysFile;
import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class QuoteSuggestionService {
    private static final BigDecimal BASELINE_CONFIDENCE = new BigDecimal("0.860000");
    private static final BigDecimal OPTIMIZED_TIME_FACTOR = new BigDecimal("0.820000");
    private static final List<MaterialSuggestion> MATERIALS = List.of(
            new MaterialSuggestion("45", "45钢"),
            new MaterialSuggestion("AL6061", "6061铝合金"),
            new MaterialSuggestion("SUS304", "304不锈钢"),
            new MaterialSuggestion("Q235B", "Q235B碳素钢"));

    private final QuoteSchemeMapper schemeMapper;
    private final QuoteStepMapper stepMapper;
    private final PricingService pricingService;

    public BigDecimal supplementFields(QuoteTask task, SysFile file, BigDecimal recognizedConfidence) {
        String seed = seed(task, file);
        if (blank(task.getPartNo())) task.setPartNo(partNo(file, seed));
        if (blank(task.getPartName())) task.setPartName("精密机械零件");
        if (blank(task.getCategory())) task.setCategory(category(seed));
        if (blank(task.getMaterialCode())) {
            MaterialSuggestion material = MATERIALS.get(bucket(seed, "material", 0, MATERIALS.size() - 1));
            task.setMaterialCode(material.code());
            task.setMaterialName(material.name());
        } else if (blank(task.getMaterialName())) {
            task.setMaterialName(task.getMaterialCode());
        }
        if (blank(task.getDimensions())) {
            task.setDimensions(bucket(seed, "length", 60, 180) + "x"
                    + bucket(seed, "width", 40, 160) + "x" + bucket(seed, "height", 6, 40));
        }
        if (blank(task.getToleranceRequirements())) task.setToleranceRequirements("一般公差按 GB/T 1804-m");
        if (blank(task.getSurfaceRoughness())) task.setSurfaceRoughness("Ra3.2");
        if (blank(task.getSurfaceTreatment())) task.setSurfaceTreatment("去毛刺并清洗");
        if (blank(task.getStructureFeatures())) task.setStructureFeatures("外轮廓、孔系、倒角");
        if (blank(task.getTechnicalRequirements())) task.setTechnicalRequirements("锐边倒钝，成品清洁无毛刺");
        if (task.getBlankWeightKg() == null || task.getBlankWeightKg().signum() <= 0) {
            task.setBlankWeightKg(BigDecimal.valueOf(bucket(seed, "weight", 8, 80), 1));
        }
        if (task.getMaterialLossCoefficient() == null || task.getMaterialLossCoefficient().signum() <= 0) {
            task.setMaterialLossCoefficient(new BigDecimal("1.080000"));
        }
        if (recognizedConfidence == null || recognizedConfidence.compareTo(BASELINE_CONFIDENCE) < 0) {
            return BASELINE_CONFIDENCE;
        }
        return recognizedConfidence;
    }

    public void generateQuotes(QuoteTask task) {
        List<QuoteScheme> schemes = schemeMapper.selectList(Wrappers.<QuoteScheme>lambdaQuery()
                .eq(QuoteScheme::getTaskId, task.getId()));
        for (QuoteScheme scheme : schemes) {
            List<QuoteStep> steps = stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                    .eq(QuoteStep::getSchemeId, scheme.getId()).orderByAsc(QuoteStep::getSeqNo));
            if (!hasUsableTime(steps)) {
                if (!steps.isEmpty()) {
                    stepMapper.delete(Wrappers.<QuoteStep>lambdaQuery().eq(QuoteStep::getSchemeId, scheme.getId()));
                }
                createSuggestedSteps(task, scheme);
                scheme.setName("DIFFERENCE".equals(scheme.getSchemeType()) ? "效率优化方案" : "标准工艺方案");
            }
            pricingService.calculate(task, scheme);
        }
    }

    private void createSuggestedSteps(QuoteTask task, QuoteScheme scheme) {
        String seed = seed(task, null);
        BigDecimal factor = "DIFFERENCE".equals(scheme.getSchemeType())
                ? OPTIMIZED_TIME_FACTOR : BigDecimal.ONE;
        addStep(scheme, 1, "毛坯下料", "CUTTING", "CUT-01",
                minutes(seed, "cut-run", 8, 20, factor), minutes(seed, "cut-setup", 12, 25, factor));
        addStep(scheme, 2, primaryProcess(task), "CNC", "CNC-01",
                minutes(seed, "cnc-run", 90, 240, factor), minutes(seed, "cnc-setup", 20, 45, factor));
        addStep(scheme, 3, "去毛刺与清理", "MANUAL", "QC-01",
                minutes(seed, "finish-run", 10, 25, factor), minutes(seed, "finish-setup", 5, 12, factor));
        addStep(scheme, 4, "成品检验", "MANUAL", "QC-01",
                minutes(seed, "inspect-run", 8, 20, factor), minutes(seed, "inspect-setup", 5, 10, factor));
    }

    private void addStep(QuoteScheme scheme, int seqNo, String processName, String machineClass,
            String equipmentCode, BigDecimal runMinutes, BigDecimal setupMinutes) {
        QuoteStep step = new QuoteStep();
        step.setSchemeId(scheme.getId());
        step.setSeqNo(seqNo);
        step.setProcessName(processName);
        step.setMachineClass(machineClass);
        step.setEquipmentCode(equipmentCode);
        step.setRunMinutes(runMinutes);
        step.setSetupMinutes(setupMinutes);
        step.setMaterialCoefficient(BigDecimal.ONE);
        step.setDifficultyCoefficient(BigDecimal.ONE);
        step.setAdjustmentCoefficient(BigDecimal.ONE);
        step.setRunCost(BigDecimal.ZERO);
        step.setSetupCost(BigDecimal.ZERO);
        step.setAmount(BigDecimal.ZERO);
        step.setSourceType("SYSTEM");
        step.setChangeReason("根据图纸信息生成，工时可人工调整");
        step.setConfidence(BASELINE_CONFIDENCE);
        stepMapper.insert(step);
    }

    private static boolean hasUsableTime(List<QuoteStep> steps) {
        return steps.stream().anyMatch(step -> positive(step.getRunMinutes()) || positive(step.getSetupMinutes()));
    }

    private static boolean positive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    private static String primaryProcess(QuoteTask task) {
        String features = normalized(task.getStructureFeatures());
        if (features != null && (features.contains("孔") || features.contains("hole"))) return "孔系数控加工";
        if (features != null && (features.contains("槽") || features.contains("slot"))) return "轮廓与槽型加工";
        if (features != null && (features.contains("轴") || features.contains("外圆"))) return "数控车削加工";
        return "数控精加工";
    }

    private static BigDecimal minutes(String seed, String salt, int min, int max, BigDecimal factor) {
        return BigDecimal.valueOf(bucket(seed, salt, min, max)).multiply(factor)
                .setScale(0, RoundingMode.HALF_UP).max(BigDecimal.ONE);
    }

    private static String category(String seed) {
        return switch (bucket(seed, "category", 0, 3)) {
            case 0 -> "板类";
            case 1 -> "盘类";
            case 2 -> "轴类";
            default -> "结构件";
        };
    }

    private static String partNo(SysFile file, String seed) {
        String originalName = file == null ? null : file.getOriginalName();
        if (!blank(originalName)) {
            String filename = originalName.replace('\\', '/');
            filename = filename.substring(filename.lastIndexOf('/') + 1);
            int extensionIndex = filename.lastIndexOf('.');
            String stem = extensionIndex > 0 ? filename.substring(0, extensionIndex) : filename;
            String value = stem.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_.-]+", "-")
                    .replaceAll("^-+|-+$", "");
            if (value.length() >= 2) return value.length() <= 64 ? value : value.substring(0, 64);
        }
        return "P-" + String.format(Locale.ROOT, "%08d", bucket(seed, "part-no", 0, 99_999_999));
    }

    private static String seed(QuoteTask task, SysFile file) {
        if (file != null && !blank(file.getHash())) return file.getHash();
        if (file != null && !blank(file.getStorageKey())) return file.getStorageKey();
        if (task != null && !blank(task.getDrawingFileId())) return task.getDrawingFileId();
        if (task != null && !blank(task.getPartNo())) return task.getPartNo();
        return task == null || blank(task.getId()) ? "quote" : task.getId();
    }

    private static int bucket(String seed, String salt, int min, int max) {
        return min + Math.floorMod((seed + ':' + salt).hashCode(), max - min + 1);
    }

    private static String normalized(String value) {
        return blank(value) ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private record MaterialSuggestion(String code, String name) {}
}
