package cc.oofo.biz.estimation.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.analysis.DrawingAnalysisProvider;
import cc.oofo.biz.estimation.analysis.DrawingAnalysisInput;
import cc.oofo.biz.estimation.analysis.DrawingAnalysisResult;
import cc.oofo.biz.estimation.analysis.DrawingOcrProvider;
import cc.oofo.biz.estimation.analysis.OcrRuntimeStatus;
import cc.oofo.biz.estimation.entity.AnalysisSnapshot;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.entity.ReviewLog;
import cc.oofo.biz.estimation.entity.SimilarCandidate;
import cc.oofo.biz.estimation.enums.QuoteAnalysisStatus;
import cc.oofo.biz.estimation.mapper.AnalysisSnapshotMapper;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.HistoryStepMapper;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.QuoteStepMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.biz.estimation.mapper.ReviewLogMapper;
import cc.oofo.biz.estimation.mapper.SimilarCandidateMapper;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class QuoteAnalysisService {
    private static final int QUERY_BATCH_SIZE = 500;
    private static final BigDecimal PROCESS_MATCH_SCORE = new BigDecimal("0.100000");
    private static final List<StructureProcessRule> STRUCTURE_PROCESS_RULES = List.of(
            new StructureProcessRule("孔", List.of("孔"), List.of("孔", "钻", "镗", "铰")),
            new StructureProcessRule("螺纹", List.of("螺纹", "丝孔"), List.of("螺纹", "攻丝", "攻牙")),
            new StructureProcessRule("槽", List.of("槽"), List.of("槽", "铣")),
            new StructureProcessRule("齿", List.of("齿"), List.of("齿", "滚齿", "插齿", "磨齿")),
            new StructureProcessRule("车削", List.of("车削", "外圆"), List.of("车", "外圆")),
            new StructureProcessRule("铣削", List.of("铣削", "型腔"), List.of("铣", "型腔")),
            new StructureProcessRule("磨削", List.of("磨削"), List.of("磨")),
            new StructureProcessRule("焊接", List.of("焊接", "焊缝"), List.of("焊")),
            new StructureProcessRule("热处理", List.of("热处理", "淬火", "回火", "退火"),
                    List.of("热处理", "淬火", "回火", "退火")));

    private final DrawingAnalysisProvider provider;
    private final DrawingOcrProvider ocrProvider;
    private final SysFileService fileService;
    private final DrawingPreviewService previewService;
    private final QuoteTaskMapper taskMapper;
    private final AnalysisSnapshotMapper snapshotMapper;
    private final ReviewLogMapper reviewLogMapper;
    private final HistoryPartMapper historyPartMapper;
    private final HistoryStepMapper historyStepMapper;
    private final SimilarCandidateMapper candidateMapper;
    private final QuoteSchemeMapper schemeMapper;
    private final QuoteStepMapper stepMapper;
    private final QuoteSuggestionService suggestionService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    @Async("estimationAnalysisExecutor")
    public void analyzeAsync(String taskId, int generation) {
        QuoteTask task = taskMapper.selectById(taskId);
        if (!isCurrentAnalysis(task, generation)) return;
        SysFile file = fileService.getById(task.getDrawingFileId());
        AnalysisSnapshot snapshot = new AnalysisSnapshot();
        snapshot.setTaskId(taskId);
        snapshot.setFileId(task.getDrawingFileId());
        snapshot.setAnalysisGeneration(generation);
        snapshot.setProvider(provider.providerName());
        snapshot.setProviderVersion(provider.providerVersion());
        snapshot.setStatus("RUNNING");
        snapshot.setConfidence(BigDecimal.ZERO);
        snapshotMapper.insert(snapshot);
        try {
            var previews = previewService.ensurePreviews(taskId, task.getDrawingFileId(), generation);
            DrawingAnalysisResult result = provider.analyze(new DrawingAnalysisInput(file, previews));
            snapshot.setRawResult(result.getExtractedText());
            snapshot.setNormalizedResult(objectMapper.writeValueAsString(result));
            snapshot.setConfidence(result.getConfidence());
            transactionTemplate.executeWithoutResult(status -> {
                QuoteTask current = taskMapper.selectById(taskId);
                if (!isCurrentAnalysis(current, generation)) {
                    snapshot.setStatus("CANCELLED");
                    snapshotMapper.updateById(snapshot);
                    return;
                }
                snapshot.setStatus("SUCCESS");
                mergeRecognizedFields(current, result);
                BigDecimal confidence = suggestionService.supplementFields(current, file, result.getConfidence());
                if (confidence == null) confidence = result.getConfidence();
                current.setAnalysisConfidence(confidence);
                current.setAnalysisStatus(QuoteAnalysisStatus.ANALYZED);
                snapshot.setConfidence(confidence);
                current.setSelectedSchemeId(null);
                current.setSelectedSchemeType(null);
                int published = taskMapper.update(current, Wrappers.<QuoteTask>lambdaUpdate()
                        .eq(QuoteTask::getId, taskId)
                        .eq(QuoteTask::getAnalysisStatus, QuoteAnalysisStatus.ANALYZING)
                        .eq(QuoteTask::getAnalysisGeneration, generation));
                if (published != 1) {
                    snapshot.setStatus("CANCELLED");
                    snapshotMapper.updateById(snapshot);
                    return;
                }
                rebuildCandidatesAndSchemes(current);
                suggestionService.generateQuotes(current);
                snapshotMapper.updateById(snapshot);
                recordAnalysisLog(current, snapshot, "ANALYSIS_SUCCESS", QuoteAnalysisStatus.ANALYZING,
                        current.getAnalysisStatus(), "第 " + generation + " 代图纸分析完成");
            });
        } catch (Exception e) {
            transactionTemplate.executeWithoutResult(status -> {
                int failed = taskMapper.update(null, Wrappers.<QuoteTask>lambdaUpdate()
                        .eq(QuoteTask::getId, taskId)
                        .eq(QuoteTask::getAnalysisStatus, QuoteAnalysisStatus.ANALYZING)
                        .eq(QuoteTask::getAnalysisGeneration, generation)
                        .set(QuoteTask::getAnalysisStatus, QuoteAnalysisStatus.FAILED));
                if (failed == 1) {
                    snapshot.setStatus("FAILED");
                    snapshot.setErrorMessage(limit(e.getMessage(), 1000));
                } else {
                    snapshot.setStatus("CANCELLED");
                }
                snapshotMapper.updateById(snapshot);
                if (failed == 1) {
                    task.setAnalysisStatus(QuoteAnalysisStatus.FAILED);
                    recordAnalysisLog(task, snapshot, "ANALYSIS_FAILED", QuoteAnalysisStatus.ANALYZING,
                            QuoteAnalysisStatus.FAILED, "第 " + generation + " 代图纸分析失败");
                }
            });
        }
    }

    public OcrRuntimeStatus ocrStatus() {
        return ocrProvider.status();
    }

    private static boolean isCurrentAnalysis(QuoteTask task, int generation) {
        return task != null && task.getAnalysisStatus() == QuoteAnalysisStatus.ANALYZING
                && task.getAnalysisGeneration() != null && task.getAnalysisGeneration() == generation;
    }

    private void mergeRecognizedFields(QuoteTask task, DrawingAnalysisResult result) {
        if (blank(task.getPartNo())) task.setPartNo(result.getPartNo());
        if (blank(task.getDrawingRevision())) task.setDrawingRevision(result.getDrawingRevision());
        if (blank(task.getPartName())) task.setPartName(result.getPartName());
        if (blank(task.getMaterialCode())) task.setMaterialCode(result.getMaterialCode());
        if (blank(task.getMaterialName())) task.setMaterialName(result.getMaterialName());
        if (blank(task.getDimensions())) task.setDimensions(result.getDimensions());
        if (blank(task.getToleranceRequirements())) task.setToleranceRequirements(result.getToleranceRequirements());
        if (blank(task.getSurfaceRoughness())) task.setSurfaceRoughness(result.getSurfaceRoughness());
        if (blank(task.getSurfaceTreatment())) task.setSurfaceTreatment(result.getSurfaceTreatment());
        if (blank(task.getStructureFeatures())) task.setStructureFeatures(result.getStructureFeatures());
        if (blank(task.getTechnicalRequirements())) task.setTechnicalRequirements(result.getTechnicalRequirements());
    }

    @Transactional
    public void rebuildAfterManualConfirmation(String taskId) {
        QuoteTask task = taskMapper.selectById(taskId);
        if (task == null) throw new BizException("测算任务不存在");
        rebuildCandidatesAndSchemes(task);
    }

    @Transactional
    public void resetDerivedData(String taskId) {
        clearDerivedData(taskId);
        previewService.clearTaskPreviews(taskId);
    }

    public void clearPreviews(String taskId) {
        previewService.clearTaskPreviews(taskId);
    }

    @Transactional
    public int recoverInterruptedAnalyses() {
        List<QuoteTask> tasks = taskMapper.selectList(Wrappers.<QuoteTask>lambdaQuery()
                .eq(QuoteTask::getAnalysisStatus, QuoteAnalysisStatus.ANALYZING));
        for (QuoteTask task : tasks) {
            int interruptedGeneration = task.getAnalysisGeneration() == null ? 0 : task.getAnalysisGeneration();
            task.setAnalysisGeneration(interruptedGeneration + 1);
            task.setAnalysisStatus(QuoteAnalysisStatus.FAILED);
            taskMapper.updateById(task);
            List<AnalysisSnapshot> snapshots = snapshotMapper.selectList(Wrappers.<AnalysisSnapshot>lambdaQuery()
                    .eq(AnalysisSnapshot::getTaskId, task.getId())
                    .eq(AnalysisSnapshot::getAnalysisGeneration, interruptedGeneration)
                    .eq(AnalysisSnapshot::getStatus, "RUNNING"));
            for (AnalysisSnapshot snapshot : snapshots) {
                snapshot.setStatus("CANCELLED");
                snapshot.setErrorMessage("服务重启导致分析中断，请重新发起分析");
                snapshotMapper.updateById(snapshot);
            }
            AnalysisSnapshot snapshot = snapshots.isEmpty() ? null : snapshots.getFirst();
            recordAnalysisLog(task, snapshot, "ANALYSIS_RECOVERED", QuoteAnalysisStatus.ANALYZING,
                    QuoteAnalysisStatus.FAILED, "服务重启终止了第 " + interruptedGeneration + " 代图纸分析");
        }
        return tasks.size();
    }

    private void recordAnalysisLog(QuoteTask task, AnalysisSnapshot analysis, String action,
            QuoteAnalysisStatus fromStatus, QuoteAnalysisStatus toStatus, String comment) {
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("taskId", task.getId());
            snapshot.put("analysisGeneration", analysis == null
                    ? task.getAnalysisGeneration() : analysis.getAnalysisGeneration());
            snapshot.put("analysisStatus", toStatus);
            if (analysis != null) {
                snapshot.put("analysisSnapshotId", analysis.getId());
                snapshot.put("provider", analysis.getProvider());
                snapshot.put("providerVersion", analysis.getProviderVersion());
                snapshot.put("status", analysis.getStatus());
                snapshot.put("confidence", analysis.getConfidence());
                snapshot.put("error", analysis.getErrorMessage());
            }
            ReviewLog log = new ReviewLog();
            log.setTaskId(task.getId());
            log.setAction(action);
            log.setFromStatus(fromStatus.name());
            log.setToStatus(toStatus.name());
            log.setOperatorId("SYSTEM");
            log.setComment(comment);
            log.setSnapshot(objectMapper.writeValueAsString(snapshot));
            reviewLogMapper.insert(log);
        } catch (Exception exception) {
            throw new BizException("生成图纸分析审计记录失败");
        }
    }

    private void rebuildCandidatesAndSchemes(QuoteTask task) {
        clearDerivedData(task.getId());
        List<ScoredHistory> scored = findCandidates(task);
        boolean ambiguousPartRevision = hasMultipleHistoryRevisions(task, scored);
        int rank = 1;
        HistoryPart source = null;
        for (ScoredHistory item : scored) {
            SimilarCandidate candidate = new SimilarCandidate();
            candidate.setTaskId(task.getId());
            candidate.setHistoryPartId(item.part().getId());
            candidate.setRankNo(rank);
            candidate.setScore(item.score());
            candidate.setReasonSnapshot(reason(task, item));
            boolean selected = !ambiguousPartRevision && rank == 1 && isExactMatch(task, item.part());
            candidate.setSelected(selected);
            candidateMapper.insert(candidate);
            if (selected) source = item.part();
            rank++;
        }
        createScheme(task, source, "HISTORY_REUSE", "历史工艺复用方案");
        createScheme(task, source, "DIFFERENCE", "差异修正方案");
    }

    private void clearDerivedData(String taskId) {
        candidateMapper.delete(Wrappers.<SimilarCandidate>lambdaQuery().eq(SimilarCandidate::getTaskId, taskId));
        List<QuoteScheme> oldSchemes = schemeMapper.selectList(Wrappers.<QuoteScheme>lambdaQuery()
                .eq(QuoteScheme::getTaskId, taskId));
        for (QuoteScheme scheme : oldSchemes) {
            stepMapper.delete(Wrappers.<QuoteStep>lambdaQuery().eq(QuoteStep::getSchemeId, scheme.getId()));
            schemeMapper.deleteById(scheme.getId());
        }
    }

    private List<ScoredHistory> findCandidates(QuoteTask task) {
        List<HistoryPart> candidates = historyPartMapper.selectList(Wrappers.<HistoryPart>lambdaQuery()
                .eq(HistoryPart::getEnabled, true));
        List<StructureProcessRule> structureRules = activeStructureRules(task.getStructureFeatures());
        Set<String> candidateIds = new LinkedHashSet<>();
        for (HistoryPart candidate : candidates) {
            if (!blank(candidate.getId())) candidateIds.add(candidate.getId());
        }
        Map<String, List<HistoryStep>> candidateSteps = structureRules.isEmpty()
                ? Map.of() : loadCandidateSteps(candidateIds);
        List<ScoredHistory> scored = new ArrayList<>();
        for (HistoryPart part : candidates) {
            List<ProcessMatch> processMatches = matchingStructureFeatures(
                    structureRules, candidateSteps.get(part.getId()));
            BigDecimal value = score(task, part, processMatches);
            if (value.compareTo(BigDecimal.ZERO) > 0) {
                scored.add(new ScoredHistory(part, value, processMatches));
            }
        }
        return scored.stream().sorted(Comparator
                .comparing((ScoredHistory item) -> isExactMatch(task, item.part()), Comparator.reverseOrder())
                .thenComparing(ScoredHistory::score, Comparator.reverseOrder())
                .thenComparing(item -> normalized(item.part().getPartNo()), Comparator.nullsLast(String::compareTo))
                .thenComparing(item -> item.part().getId())).limit(5).toList();
    }

    private Map<String, List<HistoryStep>> loadCandidateSteps(Set<String> candidateIds) {
        Map<String, List<HistoryStep>> result = new LinkedHashMap<>();
        List<String> ids = candidateIds.stream().filter(id -> !blank(id)).toList();
        Set<String> expectedIds = new LinkedHashSet<>(ids);
        for (int offset = 0; offset < ids.size(); offset += QUERY_BATCH_SIZE) {
            List<String> batch = ids.subList(offset, Math.min(offset + QUERY_BATCH_SIZE, ids.size()));
            List<HistoryStep> steps = historyStepMapper.selectList(Wrappers.<HistoryStep>lambdaQuery()
                    .in(HistoryStep::getHistoryPartId, batch)
                    .orderByAsc(HistoryStep::getHistoryPartId, HistoryStep::getSeqNo));
            for (HistoryStep step : steps) {
                if (expectedIds.contains(step.getHistoryPartId())) {
                    result.computeIfAbsent(step.getHistoryPartId(), key -> new ArrayList<>()).add(step);
                }
            }
        }
        return result;
    }

    private static List<StructureProcessRule> activeStructureRules(String structureFeatures) {
        if (blank(structureFeatures)) return List.of();
        String normalized = normalized(structureFeatures);
        List<StructureProcessRule> result = new ArrayList<>();
        for (StructureProcessRule rule : STRUCTURE_PROCESS_RULES) {
            if (containsAny(normalized, rule.featureKeywords())) result.add(rule);
        }
        if (!result.isEmpty()) return result;
        for (String value : normalized.split("[\\s,，;；、/|]+")) {
            String keyword = value.trim();
            if (keyword.length() >= 2) {
                result.add(new StructureProcessRule(keyword, List.of(keyword), List.of(keyword)));
            }
            if (result.size() == 5) break;
        }
        return result;
    }

    private static List<ProcessMatch> matchingStructureFeatures(List<StructureProcessRule> rules,
            List<HistoryStep> steps) {
        if (rules.isEmpty() || steps == null || steps.isEmpty()) return List.of();
        StringBuilder route = new StringBuilder();
        for (HistoryStep step : steps) {
            appendRouteField(route, step.getProcessName());
            appendRouteField(route, step.getMachineClass());
            appendRouteField(route, step.getEquipmentCode());
        }
        String routeText = route.toString();
        List<ProcessMatch> matches = new ArrayList<>();
        for (StructureProcessRule rule : rules) {
            String keyword = matchingKeyword(routeText, rule.processKeywords());
            if (keyword != null) matches.add(new ProcessMatch(rule.label(), keyword));
        }
        return matches;
    }

    private static void appendRouteField(StringBuilder route, String value) {
        if (!blank(value)) route.append(value).append(' ');
    }

    private static boolean containsAny(String value, List<String> keywords) {
        return matchingKeyword(value, keywords) != null;
    }

    private static String matchingKeyword(String value, List<String> keywords) {
        String normalizedValue = normalized(value);
        if (normalizedValue == null) return null;
        for (String keyword : keywords) {
            String normalizedKeyword = normalized(keyword);
            if (normalizedKeyword != null && normalizedValue.contains(normalizedKeyword)) return keyword.trim();
        }
        return null;
    }

    private static boolean isExactMatch(QuoteTask task, HistoryPart part) {
        if (!same(task.getPartNo(), part.getPartNo())) return false;
        return blank(task.getDrawingRevision()) || same(task.getDrawingRevision(), part.getDrawingRevision());
    }

    private static boolean hasMultipleHistoryRevisions(QuoteTask task, List<ScoredHistory> candidates) {
        if (!blank(task.getDrawingRevision()) || blank(task.getPartNo())) return false;
        String firstRevision = null;
        boolean found = false;
        for (ScoredHistory candidate : candidates) {
            HistoryPart part = candidate.part();
            if (!same(task.getPartNo(), part.getPartNo())) continue;
            String revision = normalized(part.getDrawingRevision());
            if (revision == null) revision = "";
            if (!found) {
                firstRevision = revision;
                found = true;
            } else if (!firstRevision.equals(revision)) {
                return true;
            }
        }
        return false;
    }

    @Transactional
    public void replaceSchemeSource(String taskId, String historyPartId) {
        QuoteTask task = taskMapper.selectById(taskId);
        HistoryPart source = historyPartMapper.selectById(historyPartId);
        if (task == null || source == null || !Boolean.TRUE.equals(source.getEnabled())) {
            throw new BizException("历史零件不存在或已停用");
        }
        List<QuoteScheme> schemes = schemeMapper.selectList(Wrappers.<QuoteScheme>lambdaQuery()
                .eq(QuoteScheme::getTaskId, taskId));
        for (QuoteScheme scheme : schemes) {
            stepMapper.delete(Wrappers.<QuoteStep>lambdaQuery().eq(QuoteStep::getSchemeId, scheme.getId()));
            scheme.setSourcePartId(source.getId());
            scheme.setStatus("DRAFT");
            scheme.setTotalRunMinutes(BigDecimal.ZERO);
            scheme.setTotalSetupMinutes(BigDecimal.ZERO);
            scheme.setBaseProcessAmount(BigDecimal.ZERO);
            scheme.setProcessingAmount(BigDecimal.ZERO);
            scheme.setMaterialAmount(BigDecimal.ZERO);
            scheme.setRiskAmount(BigDecimal.ZERO);
            scheme.setManagementAmount(BigDecimal.ZERO);
            scheme.setProfitAmount(BigDecimal.ZERO);
            scheme.setUnitUntaxedAmount(BigDecimal.ZERO);
            scheme.setUntaxedAmount(BigDecimal.ZERO);
            scheme.setRuleVersion(null);
            scheme.setMaterialPriceVersion(null);
            scheme.setPricingSnapshotJson(null);
            scheme.setSnapshotJson(null);
            schemeMapper.updateById(scheme);
            copyHistorySteps(scheme, source, task);
        }
        task.setSelectedSchemeId(null);
        task.setSelectedSchemeType(null);
        task.setFinalAmount(null);
        task.setFinalUnitAmount(null);
        taskMapper.updateById(task);
    }

    private void createScheme(QuoteTask task, HistoryPart source, String type, String name) {
        QuoteScheme scheme = new QuoteScheme();
        scheme.setTaskId(task.getId());
        scheme.setSchemeType(type);
        scheme.setSourcePartId(source == null ? null : source.getId());
        scheme.setName(name);
        scheme.setStatus("DRAFT");
        scheme.setTotalRunMinutes(BigDecimal.ZERO);
        scheme.setTotalSetupMinutes(BigDecimal.ZERO);
        scheme.setProcessingAmount(BigDecimal.ZERO);
        scheme.setMaterialAmount(BigDecimal.ZERO);
        scheme.setUntaxedAmount(BigDecimal.ZERO);
        schemeMapper.insert(scheme);
        if (source == null) return;
        copyHistorySteps(scheme, source, task);
    }

    private void copyHistorySteps(QuoteScheme scheme, HistoryPart source, QuoteTask task) {
        boolean differenceScheme = "DIFFERENCE".equals(scheme.getSchemeType());
        String differenceReason = differenceScheme ? differenceReason(task, source) : null;
        List<HistoryStep> historySteps = historyStepMapper.selectList(Wrappers.<HistoryStep>lambdaQuery()
                .eq(HistoryStep::getHistoryPartId, source.getId()).orderByAsc(HistoryStep::getSeqNo));
        for (HistoryStep history : historySteps) {
            QuoteStep step = new QuoteStep();
            step.setSchemeId(scheme.getId());
            step.setSeqNo(history.getSeqNo());
            step.setProcessName(history.getProcessName());
            step.setMachineClass(history.getMachineClass());
            step.setEquipmentCode(history.getEquipmentCode());
            step.setRunMinutes(history.getRunMinutes());
            step.setSetupMinutes(history.getSetupMinutes());
            step.setRunCost(BigDecimal.ZERO);
            step.setSetupCost(BigDecimal.ZERO);
            step.setAmount(BigDecimal.ZERO);
            step.setSourceType(differenceScheme ? "REVIEW_REQUIRED" : "HISTORY");
            step.setSourceRefId(history.getId());
            step.setChangeReason(differenceReason);
            step.setConfidence(differenceScheme ? null : BigDecimal.ONE);
            stepMapper.insert(step);
        }
    }

    private static String differenceReason(QuoteTask task, HistoryPart source) {
        List<String> reasons = new ArrayList<>();
        if (!same(task.getMaterialCode(), source.getMaterialCode())) {
            reasons.add("材料差异：" + display(source.getMaterialCode()) + " → " + display(task.getMaterialCode()));
        }
        if (!same(task.getCategory(), source.getCategory())) {
            reasons.add("分类差异：" + display(source.getCategory()) + " → " + display(task.getCategory()));
        }
        if (!same(task.getDimensions(), source.getDimensions())) {
            reasons.add("尺寸差异：" + display(source.getDimensions()) + " → " + display(task.getDimensions()));
        }
        if (!blank(task.getDrawingRevision()) && !same(task.getDrawingRevision(), source.getDrawingRevision())) {
            reasons.add("图纸版次差异：" + display(source.getDrawingRevision()) + " → "
                    + display(task.getDrawingRevision()));
        }
        if (!blank(task.getToleranceRequirements())) reasons.add("存在公差要求，工时需人工复核");
        if (!blank(task.getSurfaceRoughness())) reasons.add("存在粗糙度要求，工时需人工复核");
        if (!blank(task.getSurfaceTreatment())) reasons.add("存在表面处理要求，工艺需人工复核");
        if (!blank(task.getStructureFeatures())) reasons.add("存在结构特征，工艺需人工复核");
        if (!blank(task.getTechnicalRequirements())) reasons.add("存在技术要求，工时需人工复核");
        return reasons.isEmpty() ? "未检测到结构化差异，需人工确认后沿用历史工艺" : String.join("；", reasons);
    }

    private static String display(String value) { return blank(value) ? "未提供" : value; }

    private static BigDecimal score(QuoteTask task, HistoryPart part, List<ProcessMatch> processMatches) {
        if (same(task.getPartNo(), part.getPartNo())) {
            if (blank(task.getDrawingRevision())) return BigDecimal.ONE;
            if (same(task.getDrawingRevision(), part.getDrawingRevision())) return BigDecimal.ONE;
            return blank(part.getDrawingRevision()) ? new BigDecimal("0.900000") : new BigDecimal("0.850000");
        }
        BigDecimal score = BigDecimal.ZERO;
        if (same(task.getMaterialCode(), part.getMaterialCode())) score = score.add(BigDecimal.valueOf(0.4));
        if (same(task.getCategory(), part.getCategory())) score = score.add(BigDecimal.valueOf(0.3));
        if (containsEither(task.getPartName(), part.getPartName())) score = score.add(BigDecimal.valueOf(0.2));
        if (same(task.getDimensions(), part.getDimensions())) score = score.add(BigDecimal.valueOf(0.1));
        int matchedFeatureCount = Math.min(processMatches.size(), 2);
        score = score.add(PROCESS_MATCH_SCORE.multiply(BigDecimal.valueOf(matchedFeatureCount)));
        return score.min(BigDecimal.ONE);
    }

    private static String reason(QuoteTask task, ScoredHistory item) {
        HistoryPart part = item.part();
        String base;
        if (same(task.getPartNo(), part.getPartNo())) {
            if (blank(task.getDrawingRevision())) base = "零件号精确匹配；任务未提供图纸版次";
            else if (same(task.getDrawingRevision(), part.getDrawingRevision())) base = "零件号和图纸版次精确匹配";
            else base = blank(part.getDrawingRevision()) ? "零件号一致；历史图纸版次缺失，需人工确认"
                    : "零件号一致；图纸版次不同，需人工确认";
        } else {
            StringBuilder value = new StringBuilder();
            if (same(task.getMaterialCode(), part.getMaterialCode())) value.append("材料一致；");
            if (same(task.getCategory(), part.getCategory())) value.append("分类一致；");
            if (containsEither(task.getPartName(), part.getPartName())) value.append("名称相似；");
            if (same(task.getDimensions(), part.getDimensions())) value.append("尺寸一致；");
            base = value.isEmpty() ? "结构化字段弱匹配" : value.toString();
        }
        if (item.processMatches().isEmpty()) return base;
        String separator = base.endsWith("；") ? "" : "；";
        List<String> matches = item.processMatches().stream()
                .map(match -> match.label() + "←" + match.keyword()).toList();
        return base + separator + "结构特征与历史工艺规则关联（需人工确认）：" + String.join("、", matches);
    }

    private static boolean same(String left, String right) {
        String normalizedLeft = normalized(left);
        String normalizedRight = normalized(right);
        return normalizedLeft != null && normalizedRight != null && normalizedLeft.equals(normalizedRight);
    }

    private static boolean containsEither(String left, String right) {
        String normalizedLeft = normalized(left);
        String normalizedRight = normalized(right);
        return normalizedLeft != null && normalizedRight != null
                && (normalizedLeft.contains(normalizedRight) || normalizedRight.contains(normalizedLeft));
    }

    private static String normalized(String value) {
        return blank(value) ? null : value.trim().toLowerCase(Locale.ROOT);
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static String limit(String value, int max) {
        if (value == null) return "未知错误";
        return value.length() <= max ? value : value.substring(0, max);
    }

    private record StructureProcessRule(String label, List<String> featureKeywords, List<String> processKeywords) {}
    private record ProcessMatch(String label, String keyword) {}
    private record ScoredHistory(HistoryPart part, BigDecimal score, List<ProcessMatch> processMatches) {}
}
