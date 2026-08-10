package cc.oofo.biz.estimation.service;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.dto.MasterQuery;
import cc.oofo.biz.estimation.entity.EquipmentRate;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.entity.MaterialPrice;
import cc.oofo.biz.estimation.entity.PricingRule;
import cc.oofo.biz.estimation.entity.ProcessDefinition;
import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.SimilarCandidate;
import cc.oofo.biz.estimation.mapper.EquipmentRateMapper;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.HistoryStepMapper;
import cc.oofo.biz.estimation.mapper.MaterialPriceMapper;
import cc.oofo.biz.estimation.mapper.PricingRuleMapper;
import cc.oofo.biz.estimation.mapper.ProcessDefinitionMapper;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.SimilarCandidateMapper;
import cc.oofo.framework.exception.BizException;
import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class MasterDataService {
    private final ProcessDefinitionMapper processMapper;
    private final EquipmentRateMapper rateMapper;
    private final MaterialPriceMapper materialMapper;
    private final PricingRuleMapper ruleMapper;
    private final HistoryPartMapper historyMapper;
    private final HistoryStepMapper historyStepMapper;
    private final SimilarCandidateMapper candidateMapper;
    private final QuoteSchemeMapper schemeMapper;
    private final HistoryDrawingService historyDrawingService;
    private final ObjectMapper objectMapper;

    public Page<ProcessDefinition> pageProcesses(MasterQuery query) {
        LambdaQueryWrapper<ProcessDefinition> wrapper = Wrappers.lambdaQuery();
        if (text(query.getKeyword())) wrapper.and(w -> w.like(ProcessDefinition::getCode, query.getKeyword())
                .or().like(ProcessDefinition::getName, query.getKeyword()));
        return processMapper.selectPage(page(query), wrapper.orderByAsc(ProcessDefinition::getCode));
    }

    public void saveProcess(ProcessDefinition entity) {
        require(entity.getCode(), "工序编码不能为空"); require(entity.getName(), "工序名称不能为空");
        if (entity.getEnabled() == null) entity.setEnabled(true);
        save(entity, processMapper, "工序编码已存在，请修订或停用现有记录");
    }

    public Page<EquipmentRate> pageRates(MasterQuery query) {
        LambdaQueryWrapper<EquipmentRate> wrapper = Wrappers.lambdaQuery();
        if (text(query.getKeyword())) wrapper.and(w -> w.like(EquipmentRate::getEquipmentCode, query.getKeyword())
                .or().like(EquipmentRate::getEquipmentName, query.getKeyword()));
        if (text(query.getStatus())) wrapper.eq(EquipmentRate::getStatus, query.getStatus());
        return rateMapper.selectPage(page(query), wrapper.orderByDesc(EquipmentRate::getEffectiveFrom));
    }

    public void saveRate(EquipmentRate entity) {
        EquipmentRate existing = existingForUpdate(entity, rateMapper);
        require(entity.getEquipmentCode(), "设备编码不能为空"); require(entity.getEquipmentName(), "设备名称不能为空");
        if (entity.getRunRate() == null || entity.getRunRate().signum() < 0) throw new BizException("运行费率不能为空且不能小于0");
        if (entity.getSetupRate() == null || entity.getSetupRate().signum() < 0) throw new BizException("准备费率不能为空且不能小于0");
        defaults(entity);
        if (existing != null && activatingDraft(existing.getStatus(), entity.getStatus())) {
            entity.setVersion(existing.getVersion());
        }
        validateStatus(entity.getStatus());
        validatePublishedRate(existing, entity);
        validateDateRange(entity.getEffectiveFrom(), entity.getEffectiveTo());
        validateActiveRateInterval(entity);
        save(entity, rateMapper, "相同设备编码和版本已存在，请修订或停用现有记录", existing);
    }

    public Page<MaterialPrice> pageMaterials(MasterQuery query) {
        LambdaQueryWrapper<MaterialPrice> wrapper = Wrappers.lambdaQuery();
        if (text(query.getKeyword())) wrapper.and(w -> w.like(MaterialPrice::getMaterialCode, query.getKeyword())
                .or().like(MaterialPrice::getMaterialName, query.getKeyword()));
        if (text(query.getStatus())) wrapper.eq(MaterialPrice::getStatus, query.getStatus());
        return materialMapper.selectPage(page(query), wrapper.orderByDesc(MaterialPrice::getEffectiveFrom));
    }

    public void saveMaterial(MaterialPrice entity) {
        MaterialPrice existing = existingForUpdate(entity, materialMapper);
        require(entity.getMaterialCode(), "材料编码不能为空"); require(entity.getMaterialName(), "材料名称不能为空");
        require(entity.getUnit(), "计价单位不能为空");
        if (entity.getUntaxedPrice() == null || entity.getUntaxedPrice().signum() < 0) throw new BizException("材料未税单价不能为空且不能小于0");
        if (entity.getDensity() != null && entity.getDensity().signum() < 0) throw new BizException("材料密度不能小于0");
        if (!text(entity.getStatus())) entity.setStatus("ACTIVE");
        if (!text(entity.getVersion())) entity.setVersion(LocalDate.now().toString());
        if (entity.getEffectiveFrom() == null) entity.setEffectiveFrom(LocalDate.now());
        if (existing != null && activatingDraft(existing.getStatus(), entity.getStatus())) {
            entity.setVersion(existing.getVersion());
        }
        validateStatus(entity.getStatus());
        validatePublishedMaterial(existing, entity);
        validateDateRange(entity.getEffectiveFrom(), entity.getEffectiveTo());
        validateActiveMaterialInterval(entity);
        save(entity, materialMapper, "相同材料编码和版本已存在，请修订或停用现有记录", existing);
    }

    public Page<PricingRule> pageRules(MasterQuery query) {
        LambdaQueryWrapper<PricingRule> wrapper = Wrappers.lambdaQuery();
        if (text(query.getKeyword())) wrapper.and(w -> w.like(PricingRule::getCode, query.getKeyword())
                .or().like(PricingRule::getName, query.getKeyword()));
        if (text(query.getStatus())) wrapper.eq(PricingRule::getStatus, query.getStatus());
        return ruleMapper.selectPage(page(query), wrapper.orderByDesc(PricingRule::getEffectiveFrom));
    }

    public void saveRule(PricingRule entity) {
        PricingRule existing = existingForUpdate(entity, ruleMapper);
        require(entity.getCode(), "规则编码不能为空"); require(entity.getName(), "规则名称不能为空");
        require(entity.getRuleJson(), "规则内容不能为空");
        if (!text(entity.getStatus())) entity.setStatus("DRAFT");
        if (!text(entity.getVersion())) entity.setVersion(LocalDate.now().toString());
        if (!text(entity.getRoundingMode())) entity.setRoundingMode("HALF_UP");
        if (entity.getEffectiveFrom() == null) entity.setEffectiveFrom(LocalDate.now());
        if (existing != null && activatingDraft(existing.getStatus(), entity.getStatus())) {
            entity.setVersion(existing.getVersion());
        }
        validateStatus(entity.getStatus());
        validatePublishedRule(existing, entity);
        validateDateRange(entity.getEffectiveFrom(), entity.getEffectiveTo());
        validateRule(entity);
        validateActiveRuleInterval(entity);
        save(entity, ruleMapper, "相同规则编码和版本已存在，请修订或停用现有记录", existing);
    }

    public Page<HistoryPart> pageHistory(MasterQuery query) {
        LambdaQueryWrapper<HistoryPart> wrapper = Wrappers.lambdaQuery();
        if (text(query.getKeyword())) wrapper.and(w -> w.like(HistoryPart::getPartNo, query.getKeyword())
                .or().like(HistoryPart::getPartName, query.getKeyword()));
        return historyMapper.selectPage(page(query), wrapper.orderByDesc(HistoryPart::getCreatedAt));
    }

    public void saveHistory(HistoryPart entity) {
        require(entity.getPartNo(), "零件号不能为空");
        if (entity.getHistoricalPrice() != null && entity.getHistoricalPrice().signum() < 0) {
            throw new BizException("历史未税价格不能小于0");
        }
        if (entity.getEnabled() == null) entity.setEnabled(true);
        try {
            if (text(entity.getId())) {
                HistoryPart existing = selectForUpdateById(entity.getId(), historyMapper);
                entity.setDrawingFileId(existing.getDrawingFileId());
                entity.setSourceFileId(existing.getSourceFileId());
                entity.setSourceTaskId(existing.getSourceTaskId());
                ensureChanged(historyMapper.updateById(entity));
            } else {
                entity.setDrawingFileId(null);
                entity.setSourceFileId(null);
                entity.setSourceTaskId(null);
                historyMapper.insert(entity);
            }
        } catch (DuplicateKeyException exception) {
            throw new BizException("同零件号/版次已有有效历史，请先修订或停用现有历史记录");
        }
    }

    public List<HistoryStep> historySteps(String historyPartId) {
        return historyStepMapper.selectList(Wrappers.<HistoryStep>lambdaQuery()
                .eq(HistoryStep::getHistoryPartId, historyPartId).orderByAsc(HistoryStep::getSeqNo));
    }

    public void saveHistorySteps(String historyPartId, List<HistoryStep> steps) {
        if (historyMapper.selectById(historyPartId) == null) throw new BizException("历史零件不存在");
        historyStepMapper.delete(Wrappers.<HistoryStep>lambdaQuery().eq(HistoryStep::getHistoryPartId, historyPartId));
        int seq = 1;
        for (HistoryStep step : steps) {
            require(step.getProcessName(), "历史工序名称不能为空");
            if ((step.getRunMinutes() != null && step.getRunMinutes().signum() < 0)
                    || (step.getSetupMinutes() != null && step.getSetupMinutes().signum() < 0)) {
                throw new BizException("历史工序运行工时和准备工时不能小于0");
            }
            if (step.getHistoricalUnitPrice() != null && step.getHistoricalUnitPrice().signum() < 0) {
                throw new BizException("历史工序未税单价不能小于0");
            }
            step.setId(null); step.setHistoryPartId(historyPartId); step.setSeqNo(seq++);
            historyStepMapper.insert(step);
        }
    }

    public void delete(String type, String id) {
        switch (type) {
            case "process" -> {
                selectForUpdateById(id, processMapper);
                ensureChanged(processMapper.deleteById(id));
            }
            case "rate" -> {
                EquipmentRate existing = selectForUpdateById(id, rateMapper);
                validateDraftDeletion(existing.getStatus());
                ensureChanged(rateMapper.deleteById(id));
            }
            case "material" -> {
                MaterialPrice existing = selectForUpdateById(id, materialMapper);
                validateDraftDeletion(existing.getStatus());
                ensureChanged(materialMapper.deleteById(id));
            }
            case "rule" -> {
                PricingRule existing = selectForUpdateById(id, ruleMapper);
                validateDraftDeletion(existing.getStatus());
                ensureChanged(ruleMapper.deleteById(id));
            }
            case "history" -> {
                HistoryPart historyPart = selectForUpdateById(id, historyMapper);
                boolean referenced = candidateMapper.selectCount(Wrappers.<SimilarCandidate>lambdaQuery()
                                .eq(SimilarCandidate::getHistoryPartId, id)) > 0
                        || schemeMapper.selectCount(Wrappers.<QuoteScheme>lambdaQuery()
                                .eq(QuoteScheme::getSourcePartId, id)) > 0;
                if (referenced) throw new BizException("历史零件已被测算任务引用，请停用而不是删除");
                historyStepMapper.delete(Wrappers.<HistoryStep>lambdaQuery().eq(HistoryStep::getHistoryPartId, id));
                ensureChanged(historyMapper.deleteById(id));
                historyDrawingService.deleteIfUnreferenced(historyPart.getDrawingFileId());
                if (!Objects.equals(historyPart.getDrawingFileId(), historyPart.getSourceFileId())) {
                    historyDrawingService.deleteIfUnreferenced(historyPart.getSourceFileId());
                }
            }
            default -> throw new BizException("不支持的基础数据类型");
        }
    }

    private void defaults(EquipmentRate entity) {
        if (!text(entity.getStatus())) entity.setStatus("ACTIVE");
        if (!text(entity.getVersion())) entity.setVersion(LocalDate.now().toString());
        if (entity.getEffectiveFrom() == null) entity.setEffectiveFrom(LocalDate.now());
    }

    private <T> void save(T entity, com.baomidou.mybatisplus.core.mapper.BaseMapper<T> mapper,
            String duplicateMessage) {
        save(entity, mapper, duplicateMessage, existingForUpdate(entity, mapper));
    }

    private <T> void save(T entity, com.baomidou.mybatisplus.core.mapper.BaseMapper<T> mapper,
            String duplicateMessage, T existing) {
        try {
            String id = entity instanceof cc.oofo.framework.core.entity.BaseEntity<?> base ? base.getId() : null;
            if (text(id)) {
                if (existing == null) throw new BizException("数据不存在");
                ensureChanged(mapper.updateById(entity));
            } else mapper.insert(entity);
        } catch (DuplicateKeyException exception) {
            throw new BizException(duplicateMessage);
        }
    }

    private <T> T existingForUpdate(T entity, com.baomidou.mybatisplus.core.mapper.BaseMapper<T> mapper) {
        String id = entity instanceof cc.oofo.framework.core.entity.BaseEntity<?> base ? base.getId() : null;
        if (!text(id)) return null;
        return selectForUpdateById(id, mapper);
    }

    private <T> T selectForUpdateById(String id, com.baomidou.mybatisplus.core.mapper.BaseMapper<T> mapper) {
        T existing = mapper.selectOne(Wrappers.<T>query()
                .eq("id", id)
                .last("FOR UPDATE"));
        if (existing == null) throw new BizException("数据不存在");
        return existing;
    }

    private void validatePublishedRate(EquipmentRate existing, EquipmentRate incoming) {
        if (existing == null || !published(existing.getStatus())) return;
        validatePublishedStatus(incoming.getStatus(), "设备费率");
        if (!Objects.equals(existing.getEquipmentCode(), incoming.getEquipmentCode())
                || !Objects.equals(existing.getEquipmentName(), incoming.getEquipmentName())
                || !Objects.equals(existing.getMachineClass(), incoming.getMachineClass())
                || !sameDecimal(existing.getRunRate(), incoming.getRunRate())
                || !sameDecimal(existing.getSetupRate(), incoming.getSetupRate())
                || !Objects.equals(existing.getEffectiveFrom(), incoming.getEffectiveFrom())
                || !Objects.equals(existing.getVersion(), incoming.getVersion())) {
            throw new BizException("设备费率已生效或停用，只允许修改状态和失效日期，请新建版本");
        }
    }

    private void validatePublishedMaterial(MaterialPrice existing, MaterialPrice incoming) {
        if (existing == null || !published(existing.getStatus())) return;
        validatePublishedStatus(incoming.getStatus(), "材料价格");
        if (!Objects.equals(existing.getMaterialCode(), incoming.getMaterialCode())
                || !Objects.equals(existing.getMaterialName(), incoming.getMaterialName())
                || !Objects.equals(existing.getMaterialState(), incoming.getMaterialState())
                || !Objects.equals(existing.getSpecification(), incoming.getSpecification())
                || !Objects.equals(existing.getUnit(), incoming.getUnit())
                || !sameDecimal(existing.getDensity(), incoming.getDensity())
                || !sameDecimal(existing.getUntaxedPrice(), incoming.getUntaxedPrice())
                || !Objects.equals(existing.getSupplier(), incoming.getSupplier())
                || !Objects.equals(existing.getEffectiveFrom(), incoming.getEffectiveFrom())
                || !Objects.equals(existing.getVersion(), incoming.getVersion())) {
            throw new BizException("材料价格已生效或停用，只允许修改状态和失效日期，请新建版本");
        }
    }

    private void validatePublishedRule(PricingRule existing, PricingRule incoming) {
        if (existing == null || !published(existing.getStatus())) return;
        validatePublishedStatus(incoming.getStatus(), "报价规则");
        if (!Objects.equals(existing.getCode(), incoming.getCode())
                || !Objects.equals(existing.getName(), incoming.getName())
                || !sameJson(existing.getRuleJson(), incoming.getRuleJson())
                || !Objects.equals(existing.getRoundingMode(), incoming.getRoundingMode())
                || !Objects.equals(existing.getVersion(), incoming.getVersion())
                || !Objects.equals(existing.getEffectiveFrom(), incoming.getEffectiveFrom())) {
            throw new BizException("报价规则已生效或停用，只允许修改状态和失效日期，请新建版本");
        }
    }

    private void validateActiveRateInterval(EquipmentRate entity) {
        if (!"ACTIVE".equals(entity.getStatus())) return;
        rateMapper.selectList(Wrappers.<EquipmentRate>query()
                .eq("active_equipment_code", entity.getEquipmentCode())
                .last("FOR UPDATE"));
        LambdaQueryWrapper<EquipmentRate> wrapper = Wrappers.<EquipmentRate>lambdaQuery()
                .eq(EquipmentRate::getEquipmentCode, entity.getEquipmentCode())
                .eq(EquipmentRate::getStatus, "ACTIVE")
                .ne(text(entity.getId()), EquipmentRate::getId, entity.getId())
                .le(entity.getEffectiveTo() != null, EquipmentRate::getEffectiveFrom, entity.getEffectiveTo())
                .and(w -> w.isNull(EquipmentRate::getEffectiveTo)
                        .or().ge(EquipmentRate::getEffectiveTo, entity.getEffectiveFrom()));
        if (rateMapper.selectCount(wrapper) > 0) {
            throw new BizException("设备费率生效区间与现有版本重叠，请新建版本并调整生效日期");
        }
    }

    private void validateActiveMaterialInterval(MaterialPrice entity) {
        if (!"ACTIVE".equals(entity.getStatus())) return;
        materialMapper.selectList(Wrappers.<MaterialPrice>query()
                .eq("active_material_code", entity.getMaterialCode())
                .last("FOR UPDATE"));
        LambdaQueryWrapper<MaterialPrice> wrapper = Wrappers.<MaterialPrice>lambdaQuery()
                .eq(MaterialPrice::getMaterialCode, entity.getMaterialCode())
                .eq(MaterialPrice::getStatus, "ACTIVE")
                .ne(text(entity.getId()), MaterialPrice::getId, entity.getId())
                .le(entity.getEffectiveTo() != null, MaterialPrice::getEffectiveFrom, entity.getEffectiveTo())
                .and(w -> w.isNull(MaterialPrice::getEffectiveTo)
                        .or().ge(MaterialPrice::getEffectiveTo, entity.getEffectiveFrom()));
        if (materialMapper.selectCount(wrapper) > 0) {
            throw new BizException("材料价格生效区间与现有版本重叠，请新建版本并调整生效日期");
        }
    }

    private void validateActiveRuleInterval(PricingRule entity) {
        if (!"ACTIVE".equals(entity.getStatus())) return;
        ruleMapper.selectList(Wrappers.<PricingRule>query()
                .eq("active_code", entity.getCode())
                .last("FOR UPDATE"));
        LambdaQueryWrapper<PricingRule> wrapper = Wrappers.<PricingRule>lambdaQuery()
                .eq(PricingRule::getCode, entity.getCode())
                .eq(PricingRule::getStatus, "ACTIVE")
                .ne(text(entity.getId()), PricingRule::getId, entity.getId())
                .le(entity.getEffectiveTo() != null, PricingRule::getEffectiveFrom, entity.getEffectiveTo())
                .and(w -> w.isNull(PricingRule::getEffectiveTo)
                        .or().ge(PricingRule::getEffectiveTo, entity.getEffectiveFrom()));
        if (ruleMapper.selectCount(wrapper) > 0) {
            throw new BizException("报价规则生效区间与现有版本重叠，请新建版本并调整生效日期");
        }
    }

    private boolean sameJson(String first, String second) {
        try {
            return sameJsonNode(readExactJson(first), readExactJson(second));
        } catch (Exception exception) {
            return Objects.equals(first, second);
        }
    }

    private static boolean sameJsonNode(JsonNode first, JsonNode second) {
        if (first == null || second == null) return first == second;
        if (first.isNumber() && second.isNumber()) {
            return first.decimalValue().compareTo(second.decimalValue()) == 0;
        }
        if (first.isObject() && second.isObject()) {
            if (first.size() != second.size()) return false;
            Iterator<String> fields = first.fieldNames();
            while (fields.hasNext()) {
                String field = fields.next();
                if (!second.has(field) || !sameJsonNode(first.get(field), second.get(field))) return false;
            }
            return true;
        }
        if (first.isArray() && second.isArray()) {
            if (first.size() != second.size()) return false;
            for (int index = 0; index < first.size(); index++) {
                if (!sameJsonNode(first.get(index), second.get(index))) return false;
            }
            return true;
        }
        return first.equals(second);
    }

    private static boolean sameDecimal(java.math.BigDecimal first, java.math.BigDecimal second) {
        if (first == null || second == null) return first == second;
        return first.compareTo(second) == 0;
    }

    private static boolean published(String status) {
        return "ACTIVE".equals(status) || "INACTIVE".equals(status);
    }

    private static boolean activatingDraft(String existingStatus, String incomingStatus) {
        return "DRAFT".equals(existingStatus) && "ACTIVE".equals(incomingStatus);
    }

    private static void validatePublishedStatus(String status, String type) {
        if ("DRAFT".equals(status)) {
            throw new BizException(type + "已生效或停用，不能退回草稿，请新建版本");
        }
    }

    private static void validateDraftDeletion(String status) {
        if (!"DRAFT".equals(status)) {
            throw new BizException("已生效或停用的基础数据不能删除，请停用或设置失效日期");
        }
    }

    private static void ensureChanged(int affectedRows) {
        if (affectedRows != 1) throw new BizException("数据状态已变化，请刷新后重试");
    }

    private JsonNode readExactJson(String value) throws Exception {
        return objectMapper.readerFor(JsonNode.class)
                .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .readTree(value);
    }

    private static <T> Page<T> page(MasterQuery query) {
        return new Page<>(Math.max(1, query.getPage()), Math.max(1, Math.min(200, query.getPageSize())));
    }
    private void validateRule(PricingRule entity) {
        try {
            JsonNode json = readExactJson(entity.getRuleJson());
            if (json == null || !json.isObject()) {
                throw new BizException("报价规则内容必须是JSON对象");
            }
            validateRuleNumber(json, "processCoefficient", true);
            validateRuleNumber(json, "riskRate", false);
            validateRuleNumber(json, "managementRate", false);
            validateRuleNumber(json, "profitRate", false);
            validateRuleNumber(json, "minimumCharge", false);
            RoundingMode.valueOf(entity.getRoundingMode());
        } catch (BizException exception) {
            throw exception;
        } catch (IllegalArgumentException exception) {
            throw new BizException("报价规则舍入方式无效");
        } catch (Exception exception) {
            throw new BizException("报价规则JSON格式错误");
        }
    }
    private static void validateRuleNumber(JsonNode json, String field, boolean positive) {
        JsonNode value = json.get(field);
        if (value == null || value.isNull()) return;
        if (!value.isNumber()) throw new BizException("报价规则字段 " + field + " 必须是数字");
        if (positive && value.decimalValue().signum() <= 0) {
            throw new BizException("报价规则字段 " + field + " 必须大于0");
        }
        if (!positive && value.decimalValue().signum() < 0) {
            throw new BizException("报价规则字段 " + field + " 不能小于0");
        }
    }
    private static void validateStatus(String status) {
        if (!List.of("ACTIVE", "DRAFT", "INACTIVE").contains(status)) throw new BizException("状态值无效");
    }
    private static void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && to.isBefore(from)) throw new BizException("失效日期不能早于生效日期");
    }
    private static void require(String value, String message) { if (!text(value)) throw new BizException(message); }
    private static boolean text(String value) { return value != null && !value.isBlank(); }
}
