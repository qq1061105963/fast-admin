package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.entity.EquipmentRate;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.entity.MaterialPrice;
import cc.oofo.biz.estimation.entity.PricingRule;
import cc.oofo.biz.estimation.entity.ProcessDefinition;
import cc.oofo.biz.estimation.mapper.EquipmentRateMapper;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.HistoryStepMapper;
import cc.oofo.biz.estimation.mapper.MaterialPriceMapper;
import cc.oofo.biz.estimation.mapper.PricingRuleMapper;
import cc.oofo.biz.estimation.mapper.ProcessDefinitionMapper;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.SimilarCandidateMapper;
import cc.oofo.framework.exception.BizException;

class MasterDataServiceTest {
    private EquipmentRateMapper rateMapper;
    private ProcessDefinitionMapper processMapper;
    private MaterialPriceMapper materialMapper;
    private PricingRuleMapper ruleMapper;
    private HistoryPartMapper historyMapper;
    private SimilarCandidateMapper candidateMapper;
    private QuoteSchemeMapper schemeMapper;
    private HistoryDrawingService historyDrawingService;
    private MasterDataService service;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), EquipmentRateMapper.class.getName()),
                EquipmentRate.class);
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), MaterialPriceMapper.class.getName()),
                MaterialPrice.class);
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), PricingRuleMapper.class.getName()),
                PricingRule.class);
        processMapper = mock(ProcessDefinitionMapper.class);
        rateMapper = mock(EquipmentRateMapper.class);
        materialMapper = mock(MaterialPriceMapper.class);
        ruleMapper = mock(PricingRuleMapper.class);
        historyMapper = mock(HistoryPartMapper.class);
        candidateMapper = mock(SimilarCandidateMapper.class);
        schemeMapper = mock(QuoteSchemeMapper.class);
        historyDrawingService = mock(HistoryDrawingService.class);
        service = new MasterDataService(processMapper, rateMapper,
                materialMapper, ruleMapper, historyMapper,
                mock(HistoryStepMapper.class), candidateMapper, schemeMapper,
                historyDrawingService, new ObjectMapper());
        when(processMapper.updateById(any(ProcessDefinition.class))).thenReturn(1);
        when(rateMapper.updateById(any(EquipmentRate.class))).thenReturn(1);
        when(materialMapper.updateById(any(MaterialPrice.class))).thenReturn(1);
        when(ruleMapper.updateById(any(PricingRule.class))).thenReturn(1);
        when(historyMapper.updateById(any(HistoryPart.class))).thenReturn(1);
        when(processMapper.deleteById(any(String.class))).thenReturn(1);
        when(rateMapper.deleteById(any(String.class))).thenReturn(1);
        when(materialMapper.deleteById(any(String.class))).thenReturn(1);
        when(ruleMapper.deleteById(any(String.class))).thenReturn(1);
        when(historyMapper.deleteById(any(String.class))).thenReturn(1);
    }

    @Test
    void rejectsEffectiveDateRangeInReverseOrder() {
        EquipmentRate rate = new EquipmentRate();
        rate.setEquipmentCode("CNC-01");
        rate.setEquipmentName("数控车床");
        rate.setRunRate(BigDecimal.ONE);
        rate.setSetupRate(BigDecimal.ONE);
        rate.setEffectiveFrom(LocalDate.of(2026, 7, 2));
        rate.setEffectiveTo(LocalDate.of(2026, 7, 1));

        assertThatThrownBy(() -> service.saveRate(rate))
                .isInstanceOf(BizException.class)
                .hasMessage("失效日期不能早于生效日期");
    }

    @Test
    void rejectsInvalidPricingRuleJsonBeforeSaving() {
        PricingRule rule = new PricingRule();
        rule.setCode("DEFAULT");
        rule.setName("默认报价规则");
        rule.setRuleJson("not-json");

        assertThatThrownBy(() -> service.saveRule(rule))
                .isInstanceOf(BizException.class)
                .hasMessage("报价规则JSON格式错误");
    }

    @Test
    void processDuplicateKeyUsesBusinessMessage() {
        ProcessDefinition process = new ProcessDefinition();
        process.setCode("CNC");
        process.setName("数控加工");
        when(processMapper.insert(any(ProcessDefinition.class)))
                .thenThrow(new DuplicateKeyException("uk_est_process_code"));

        assertThatThrownBy(() -> service.saveProcess(process))
                .isInstanceOf(BizException.class)
                .hasMessage("工序编码已存在，请修订或停用现有记录");
    }

    @Test
    void equipmentRateDuplicateKeyUsesBusinessMessage() {
        EquipmentRate rate = new EquipmentRate();
        rate.setEquipmentCode("CNC-01");
        rate.setEquipmentName("数控机床");
        rate.setRunRate(BigDecimal.ONE);
        rate.setSetupRate(BigDecimal.ONE);
        rate.setVersion("V1");
        when(rateMapper.insert(any(EquipmentRate.class)))
                .thenThrow(new DuplicateKeyException("uk_est_rate_version"));

        assertThatThrownBy(() -> service.saveRate(rate))
                .isInstanceOf(BizException.class)
                .hasMessage("相同设备编码和版本已存在，请修订或停用现有记录");
    }

    @Test
    void materialPriceDuplicateKeyUsesBusinessMessage() {
        MaterialPrice material = new MaterialPrice();
        material.setMaterialCode("AL6061");
        material.setMaterialName("铝合金6061");
        material.setUnit("KG");
        material.setUntaxedPrice(BigDecimal.ONE);
        material.setVersion("V1");
        when(materialMapper.insert(any(MaterialPrice.class)))
                .thenThrow(new DuplicateKeyException("uk_est_material_version"));

        assertThatThrownBy(() -> service.saveMaterial(material))
                .isInstanceOf(BizException.class)
                .hasMessage("相同材料编码和版本已存在，请修订或停用现有记录");
    }

    @Test
    void pricingRuleDuplicateKeyUsesBusinessMessage() {
        PricingRule rule = pricingRule("{}");
        rule.setVersion("V1");
        when(ruleMapper.insert(any(PricingRule.class)))
                .thenThrow(new DuplicateKeyException("uk_est_rule_version"));

        assertThatThrownBy(() -> service.saveRule(rule))
                .isInstanceOf(BizException.class)
                .hasMessage("相同规则编码和版本已存在，请修订或停用现有记录");
    }

    @Test
    void historyPartDuplicateKeyUsesRevisionStrategyMessage() {
        HistoryPart history = new HistoryPart();
        history.setPartNo("P-001");
        history.setDrawingRevision("A");
        when(historyMapper.insert(any(HistoryPart.class)))
                .thenThrow(new DuplicateKeyException("uk_est_history_part_revision"));

        assertThatThrownBy(() -> service.saveHistory(history))
                .isInstanceOf(BizException.class)
                .hasMessage("同零件号/版次已有有效历史，请先修订或停用现有历史记录");
    }

    @Test
    void rejectsNegativeHistoricalStepValues() {
        HistoryStep step = new HistoryStep();
        step.setProcessName("数控加工");
        step.setRunMinutes(new BigDecimal("-1"));
        when(historyMapper.selectById("history-1")).thenReturn(new HistoryPart());

        assertThatThrownBy(() -> service.saveHistorySteps("history-1", List.of(step)))
                .isInstanceOf(BizException.class)
                .hasMessage("历史工序运行工时和准备工时不能小于0");
    }

    @Test
    void deletingHistoryPartReleasesItsDrawingAfterDatabaseReferencesAreRemoved() {
        HistoryPart history = new HistoryPart();
        history.setId("history-1");
        history.setDrawingFileId("drawing-1");
        history.setSourceFileId("source-file-1");
        when(historyMapper.selectOne(any())).thenReturn(history);

        service.delete("history", "history-1");

        verify(historyDrawingService).deleteIfUnreferenced("drawing-1");
        verify(historyDrawingService).deleteIfUnreferenced("source-file-1");
    }

    @Test
    void referencedHistoryPartMustBeDisabledInsteadOfDeleted() {
        when(historyMapper.selectOne(any())).thenReturn(new HistoryPart());
        when(candidateMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(1L);

        assertThatThrownBy(() -> service.delete("history", "history-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("历史零件已被测算任务引用，请停用而不是删除");
        verify(historyMapper, never()).deleteById("history-1");
    }

    @Test
    void historyPartUsedAsSchemeSourceMustBeDisabledInsteadOfDeleted() {
        when(historyMapper.selectOne(any())).thenReturn(new HistoryPart());
        when(candidateMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        when(schemeMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(1L);

        assertThatThrownBy(() -> service.delete("history", "history-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("历史零件已被测算任务引用，请停用而不是删除");
        verify(historyMapper, never()).deleteById("history-1");
    }

    @Test
    void rejectsNonNumericSupportedPricingRuleField() {
        PricingRule rule = pricingRule("{\"processCoefficient\":\"1.2\"}");

        assertThatThrownBy(() -> service.saveRule(rule))
                .isInstanceOf(BizException.class)
                .hasMessage("报价规则字段 processCoefficient 必须是数字");
    }

    @Test
    void rejectsZeroProcessCoefficient() {
        PricingRule rule = pricingRule("{\"processCoefficient\":0}");

        assertThatThrownBy(() -> service.saveRule(rule))
                .isInstanceOf(BizException.class)
                .hasMessage("报价规则字段 processCoefficient 必须大于0");
    }

    @Test
    void rejectsNegativeSupportedPricingRate() {
        PricingRule rule = pricingRule("{\"riskRate\":-0.01}");

        assertThatThrownBy(() -> service.saveRule(rule))
                .isInstanceOf(BizException.class)
                .hasMessage("报价规则字段 riskRate 不能小于0");
    }

    @Test
    void publishedEquipmentRateCalculationChangeRequiresNewVersion() {
        EquipmentRate existing = equipmentRate("rate-1", "ACTIVE");
        EquipmentRate request = equipmentRate("rate-1", "ACTIVE");
        request.setRunRate(new BigDecimal("260"));
        when(rateMapper.selectOne(any())).thenReturn(existing);

        assertThatThrownBy(() -> service.saveRate(request))
                .isInstanceOf(BizException.class)
                .hasMessage("设备费率已生效或停用，只允许修改状态和失效日期，请新建版本");
        verify(rateMapper, never()).updateById(any(EquipmentRate.class));
    }

    @Test
    void inactiveMaterialDescriptiveChangeRequiresNewVersion() {
        MaterialPrice existing = materialPrice("material-1", "INACTIVE");
        MaterialPrice request = materialPrice("material-1", "INACTIVE");
        request.setSupplier("新供应商");
        when(materialMapper.selectOne(any())).thenReturn(existing);

        assertThatThrownBy(() -> service.saveMaterial(request))
                .isInstanceOf(BizException.class)
                .hasMessage("材料价格已生效或停用，只允许修改状态和失效日期，请新建版本");
        verify(materialMapper, never()).updateById(any(MaterialPrice.class));
    }

    @Test
    void publishedPricingRuleCalculationChangeRequiresNewVersion() {
        PricingRule existing = pricingRule("{\"processCoefficient\":1,\"riskRate\":0}");
        existing.setId("rule-1");
        existing.setStatus("ACTIVE");
        existing.setVersion("V1");
        existing.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        PricingRule request = pricingRule("{\"riskRate\":0.1,\"processCoefficient\":1}");
        request.setId("rule-1");
        request.setStatus("ACTIVE");
        request.setVersion("V1");
        request.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        when(ruleMapper.selectOne(any())).thenReturn(existing);

        assertThatThrownBy(() -> service.saveRule(request))
                .isInstanceOf(BizException.class)
                .hasMessage("报价规则已生效或停用，只允许修改状态和失效日期，请新建版本");
        verify(ruleMapper, never()).updateById(any(PricingRule.class));
    }

    @Test
    void publishedRecordsAllowStatusAndEffectiveToChanges() {
        EquipmentRate existingRate = equipmentRate("rate-1", "ACTIVE");
        EquipmentRate rateRequest = equipmentRate("rate-1", "INACTIVE");
        rateRequest.setRunRate(new BigDecimal("240.0000"));
        rateRequest.setSetupRate(new BigDecimal("160.0000"));
        rateRequest.setEffectiveTo(LocalDate.of(2026, 12, 31));
        when(rateMapper.selectOne(any())).thenReturn(existingRate);

        MaterialPrice existingMaterial = materialPrice("material-1", "INACTIVE");
        MaterialPrice materialRequest = materialPrice("material-1", "ACTIVE");
        materialRequest.setDensity(new BigDecimal("2.700000"));
        materialRequest.setUntaxedPrice(new BigDecimal("20.0000"));
        materialRequest.setEffectiveTo(LocalDate.of(2026, 12, 31));
        when(materialMapper.selectOne(any())).thenReturn(existingMaterial);

        PricingRule existingRule = versionedRule("rule-1", "ACTIVE");
        PricingRule ruleRequest = versionedRule("rule-1", "INACTIVE");
        existingRule.setRuleJson("{\"processCoefficient\":1.0,\"riskRate\":0,\"extension\":{\"weight\":2.00}}");
        ruleRequest.setRuleJson("{\"extension\":{\"weight\":2},\"riskRate\":0.00,\"processCoefficient\":1}");
        ruleRequest.setEffectiveTo(LocalDate.of(2026, 12, 31));
        when(ruleMapper.selectOne(any())).thenReturn(existingRule);

        service.saveRate(rateRequest);
        service.saveMaterial(materialRequest);
        service.saveRule(ruleRequest);

        verify(rateMapper).updateById(rateRequest);
        verify(materialMapper).updateById(materialRequest);
        verify(ruleMapper).updateById(ruleRequest);
    }

    @Test
    void publishedRecordsCannotReturnToDraft() {
        EquipmentRate existingRate = equipmentRate("rate-1", "ACTIVE");
        EquipmentRate rateRequest = equipmentRate("rate-1", "DRAFT");
        when(rateMapper.selectOne(any())).thenReturn(existingRate);

        MaterialPrice existingMaterial = materialPrice("material-1", "INACTIVE");
        MaterialPrice materialRequest = materialPrice("material-1", "DRAFT");
        when(materialMapper.selectOne(any())).thenReturn(existingMaterial);

        PricingRule existingRule = versionedRule("rule-1", "ACTIVE");
        PricingRule ruleRequest = versionedRule("rule-1", "DRAFT");
        when(ruleMapper.selectOne(any())).thenReturn(existingRule);

        assertThatThrownBy(() -> service.saveRate(rateRequest))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不能退回草稿");
        assertThatThrownBy(() -> service.saveMaterial(materialRequest))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不能退回草稿");
        assertThatThrownBy(() -> service.saveRule(ruleRequest))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不能退回草稿");
        verify(rateMapper, never()).updateById(rateRequest);
        verify(materialMapper, never()).updateById(materialRequest);
        verify(ruleMapper, never()).updateById(ruleRequest);
    }

    @Test
    void publishedPricingRuleHighPrecisionChangeRequiresNewVersion() {
        PricingRule existing = versionedRule("rule-1", "ACTIVE");
        existing.setRuleJson("{\"processCoefficient\":1,\"riskRate\":0.10000000000000001}");
        PricingRule request = versionedRule("rule-1", "ACTIVE");
        request.setRuleJson("{\"riskRate\":0.1,\"processCoefficient\":1}");
        when(ruleMapper.selectOne(any())).thenReturn(existing);

        assertThatThrownBy(() -> service.saveRule(request))
                .isInstanceOf(BizException.class)
                .hasMessage("报价规则已生效或停用，只允许修改状态和失效日期，请新建版本");
        verify(ruleMapper, never()).updateById(request);
    }

    @Test
    void publishedBusinessKeyVersionAndEffectiveFromChangesRequireNewVersion() {
        EquipmentRate existingRate = equipmentRate("rate-1", "ACTIVE");
        EquipmentRate rateRequest = equipmentRate("rate-1", "ACTIVE");
        rateRequest.setEquipmentCode("CNC-02");
        when(rateMapper.selectOne(any())).thenReturn(existingRate);

        MaterialPrice existingMaterial = materialPrice("material-1", "ACTIVE");
        MaterialPrice materialRequest = materialPrice("material-1", "ACTIVE");
        materialRequest.setVersion("V2");
        when(materialMapper.selectOne(any())).thenReturn(existingMaterial);

        PricingRule existingRule = versionedRule("rule-1", "INACTIVE");
        PricingRule ruleRequest = versionedRule("rule-1", "INACTIVE");
        ruleRequest.setEffectiveFrom(LocalDate.of(2026, 2, 1));
        when(ruleMapper.selectOne(any())).thenReturn(existingRule);

        assertThatThrownBy(() -> service.saveRate(rateRequest))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("请新建版本");
        assertThatThrownBy(() -> service.saveMaterial(materialRequest))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("请新建版本");
        assertThatThrownBy(() -> service.saveRule(ruleRequest))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("请新建版本");
    }

    @Test
    void draftCanBeEditedWithoutCheckingActiveOverlap() {
        EquipmentRate existing = equipmentRate("rate-1", "DRAFT");
        EquipmentRate request = equipmentRate("rate-1", "DRAFT");
        request.setRunRate(new BigDecimal("260"));
        request.setVersion("V2");
        when(rateMapper.selectOne(any())).thenReturn(existing);

        service.saveRate(request);

        verify(rateMapper).updateById(request);
        assertThat(request.getVersion()).isEqualTo("V2");
        verify(rateMapper, never()).selectCount(any());
    }

    @Test
    void materialDraftCanBeEditedWithoutCheckingActiveOverlap() {
        MaterialPrice existing = materialPrice("material-1", "DRAFT");
        MaterialPrice request = materialPrice("material-1", "DRAFT");
        request.setUntaxedPrice(new BigDecimal("21"));
        request.setVersion("V2");
        when(materialMapper.selectOne(any())).thenReturn(existing);

        service.saveMaterial(request);

        verify(materialMapper).updateById(request);
        assertThat(request.getVersion()).isEqualTo("V2");
        verify(materialMapper, never()).selectCount(any());
        verify(materialMapper, never()).selectList(any());
    }

    @Test
    void pricingRuleDraftCanBeEditedWithoutCheckingActiveOverlap() {
        PricingRule existing = versionedRule("rule-1", "DRAFT");
        PricingRule request = versionedRule("rule-1", "DRAFT");
        request.setRuleJson("{\"processCoefficient\":1.2,\"riskRate\":0}");
        request.setVersion("V2");
        when(ruleMapper.selectOne(any())).thenReturn(existing);

        service.saveRule(request);

        verify(ruleMapper).updateById(request);
        assertThat(request.getVersion()).isEqualTo("V2");
        verify(ruleMapper, never()).selectCount(any());
        verify(ruleMapper, never()).selectList(any());
    }

    @Test
    void draftActivationKeepsVersionAndExcludesItselfFromOverlapCheck() {
        EquipmentRate existing = equipmentRate("rate-1", "DRAFT");
        EquipmentRate request = equipmentRate("rate-1", "ACTIVE");
        request.setRunRate(new BigDecimal("260"));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        request.setVersion("V2");
        when(rateMapper.selectOne(any())).thenReturn(existing);
        when(rateMapper.selectCount(any())).thenReturn(0L);

        service.saveRate(request);

        ArgumentCaptor<EquipmentRate> entityCaptor = ArgumentCaptor.forClass(EquipmentRate.class);
        verify(rateMapper).updateById(entityCaptor.capture());
        assertThat(entityCaptor.getValue().getId()).isEqualTo("rate-1");
        assertThat(entityCaptor.getValue().getVersion()).isEqualTo("V1");
        ArgumentCaptor<Wrapper<EquipmentRate>> queryCaptor = wrapperCaptor();
        verify(rateMapper).selectCount(queryCaptor.capture());
        AbstractWrapper<?, ?, ?> overlapQuery = (AbstractWrapper<?, ?, ?>) queryCaptor.getValue();
        assertThat(overlapQuery.getSqlSegment())
                .contains("equipment_code", "status", "effective_from", "effective_to", "id", "<>");
        assertThat(overlapQuery.getParamNameValuePairs().values())
                .contains("CNC-01", "ACTIVE", "rate-1", LocalDate.of(2026, 1, 1));
    }

    @Test
    void materialDraftActivationKeepsVersion() {
        MaterialPrice existing = materialPrice("material-1", "DRAFT");
        MaterialPrice request = materialPrice("material-1", "ACTIVE");
        request.setUntaxedPrice(new BigDecimal("21"));
        request.setVersion("V2");
        when(materialMapper.selectOne(any())).thenReturn(existing);
        when(materialMapper.selectCount(any())).thenReturn(0L);

        service.saveMaterial(request);

        assertThat(request.getVersion()).isEqualTo("V1");
        verify(materialMapper).updateById(request);
    }

    @Test
    void pricingRuleDraftActivationKeepsVersion() {
        PricingRule existing = versionedRule("rule-1", "DRAFT");
        PricingRule request = versionedRule("rule-1", "ACTIVE");
        request.setRuleJson("{\"processCoefficient\":1.2,\"riskRate\":0}");
        request.setVersion("V2");
        when(ruleMapper.selectOne(any())).thenReturn(existing);
        when(ruleMapper.selectCount(any())).thenReturn(0L);

        service.saveRule(request);

        assertThat(request.getVersion()).isEqualTo("V1");
        verify(ruleMapper).updateById(request);
    }

    @Test
    void existingRecordAndActiveBusinessKeyRangesAreLockedForUpdate() {
        EquipmentRate existingRate = equipmentRate("rate-1", "DRAFT");
        EquipmentRate rateRequest = equipmentRate("rate-1", "ACTIVE");
        when(rateMapper.selectOne(any())).thenReturn(existingRate);

        MaterialPrice materialRequest = materialPrice(null, "ACTIVE");
        PricingRule ruleRequest = versionedRule(null, "ACTIVE");

        service.saveRate(rateRequest);
        service.saveMaterial(materialRequest);
        service.saveRule(ruleRequest);

        ArgumentCaptor<Wrapper<EquipmentRate>> idQueryCaptor = wrapperCaptor();
        verify(rateMapper).selectOne(idQueryCaptor.capture());
        assertThat(((AbstractWrapper<?, ?, ?>) idQueryCaptor.getValue()).getSqlSegment())
                .containsIgnoringCase("id")
                .containsIgnoringCase("FOR UPDATE");

        assertBusinessKeyLock(rateMapper, "active_equipment_code", "CNC-01");
        assertBusinessKeyLock(materialMapper, "active_material_code", "AL6061");
        assertBusinessKeyLock(ruleMapper, "active_code", "DEFAULT");
    }

    @Test
    void activeIntervalOverlapQueryUsesClosedDateBounds() {
        EquipmentRate request = equipmentRate(null, "ACTIVE");
        request.setEffectiveFrom(LocalDate.of(2026, 7, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));

        service.saveRate(request);

        ArgumentCaptor<Wrapper<EquipmentRate>> queryCaptor = wrapperCaptor();
        verify(rateMapper).selectCount(queryCaptor.capture());
        AbstractWrapper<?, ?, ?> query = (AbstractWrapper<?, ?, ?>) queryCaptor.getValue();
        assertThat(query.getSqlSegment())
                .contains("effective_from", "<=", "effective_to", ">=", "IS NULL");
        assertThat(query.getParamNameValuePairs().values())
                .contains(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 12, 31));
    }

    @Test
    void openEndedIncomingIntervalTreatsNullAsInfinity() {
        EquipmentRate request = equipmentRate(null, "ACTIVE");
        request.setEffectiveFrom(LocalDate.of(2026, 7, 1));
        request.setEffectiveTo(null);

        service.saveRate(request);

        ArgumentCaptor<Wrapper<EquipmentRate>> queryCaptor = wrapperCaptor();
        verify(rateMapper).selectCount(queryCaptor.capture());
        AbstractWrapper<?, ?, ?> query = (AbstractWrapper<?, ?, ?>) queryCaptor.getValue();
        assertThat(query.getSqlSegment())
                .doesNotContain("effective_from <=")
                .contains("effective_to", ">=", "IS NULL");
        assertThat(query.getParamNameValuePairs().values())
                .contains(LocalDate.of(2026, 7, 1));
    }

    @Test
    void zeroUpdateCountReportsConcurrentStateChange() {
        EquipmentRate existing = equipmentRate("rate-1", "DRAFT");
        EquipmentRate request = equipmentRate("rate-1", "DRAFT");
        when(rateMapper.selectOne(any())).thenReturn(existing);
        when(rateMapper.updateById(any(EquipmentRate.class))).thenReturn(0);

        assertThatThrownBy(() -> service.saveRate(request))
                .isInstanceOf(BizException.class)
                .hasMessage("数据状态已变化，请刷新后重试");
    }

    @Test
    void publishedVersionedMasterDataCannotBeDeleted() {
        when(rateMapper.selectOne(any())).thenReturn(equipmentRate("rate-1", "ACTIVE"));
        when(materialMapper.selectOne(any())).thenReturn(materialPrice("material-1", "INACTIVE"));
        when(ruleMapper.selectOne(any())).thenReturn(versionedRule("rule-1", "ACTIVE"));

        assertThatThrownBy(() -> service.delete("rate", "rate-1"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不能删除");
        assertThatThrownBy(() -> service.delete("material", "material-1"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不能删除");
        assertThatThrownBy(() -> service.delete("rule", "rule-1"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不能删除");
        verify(rateMapper, never()).deleteById("rate-1");
        verify(materialMapper, never()).deleteById("material-1");
        verify(ruleMapper, never()).deleteById("rule-1");
    }

    @Test
    void draftVersionedMasterDataCanBeDeleted() {
        when(rateMapper.selectOne(any())).thenReturn(equipmentRate("rate-1", "DRAFT"));
        when(materialMapper.selectOne(any())).thenReturn(materialPrice("material-1", "DRAFT"));
        when(ruleMapper.selectOne(any())).thenReturn(versionedRule("rule-1", "DRAFT"));

        service.delete("rate", "rate-1");
        service.delete("material", "material-1");
        service.delete("rule", "rule-1");

        verify(rateMapper).deleteById("rate-1");
        verify(materialMapper).deleteById("material-1");
        verify(ruleMapper).deleteById("rule-1");
    }

    @Test
    void zeroDeleteCountReportsConcurrentStateChange() {
        when(rateMapper.selectOne(any())).thenReturn(equipmentRate("rate-1", "DRAFT"));
        when(rateMapper.deleteById("rate-1")).thenReturn(0);

        assertThatThrownBy(() -> service.delete("rate", "rate-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("数据状态已变化，请刷新后重试");
    }

    @Test
    void activeEquipmentRateRejectsOverlappingEffectiveInterval() {
        EquipmentRate request = equipmentRate(null, "ACTIVE");
        request.setEffectiveFrom(LocalDate.of(2026, 7, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        when(rateMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.saveRate(request))
                .isInstanceOf(BizException.class)
                .hasMessage("设备费率生效区间与现有版本重叠，请新建版本并调整生效日期");
        verify(rateMapper, never()).insert(any(EquipmentRate.class));
    }

    @Test
    void activeMaterialPriceRejectsOverlappingEffectiveInterval() {
        MaterialPrice request = materialPrice(null, "ACTIVE");
        when(materialMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.saveMaterial(request))
                .isInstanceOf(BizException.class)
                .hasMessage("材料价格生效区间与现有版本重叠，请新建版本并调整生效日期");
        verify(materialMapper, never()).insert(any(MaterialPrice.class));
    }

    @Test
    void activePricingRuleRejectsOverlappingEffectiveInterval() {
        PricingRule request = versionedRule(null, "ACTIVE");
        when(ruleMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.saveRule(request))
                .isInstanceOf(BizException.class)
                .hasMessage("报价规则生效区间与现有版本重叠，请新建版本并调整生效日期");
        verify(ruleMapper, never()).insert(any(PricingRule.class));
    }

    @Test
    void editingHistoryPartCannotReplaceProtectedFileAndProvenanceFields() {
        HistoryPart existing = new HistoryPart();
        existing.setId("history-1");
        existing.setDrawingFileId("drawing-original");
        existing.setSourceFileId("import-original");
        existing.setSourceTaskId("task-original");
        when(historyMapper.selectOne(any())).thenReturn(existing);
        HistoryPart request = new HistoryPart();
        request.setId("history-1");
        request.setPartNo("P-001");
        request.setDrawingFileId("drawing-forged");
        request.setSourceFileId("import-forged");
        request.setSourceTaskId("task-forged");

        service.saveHistory(request);

        ArgumentCaptor<HistoryPart> captor = ArgumentCaptor.forClass(HistoryPart.class);
        verify(historyMapper).updateById(captor.capture());
        assertThat(captor.getValue().getDrawingFileId()).isEqualTo("drawing-original");
        assertThat(captor.getValue().getSourceFileId()).isEqualTo("import-original");
        assertThat(captor.getValue().getSourceTaskId()).isEqualTo("task-original");
    }

    @Test
    void creatingHistoryPartCannotInjectProtectedFileAndProvenanceFields() {
        HistoryPart request = new HistoryPart();
        request.setPartNo("P-001");
        request.setDrawingFileId("drawing-forged");
        request.setSourceFileId("import-forged");
        request.setSourceTaskId("task-forged");

        service.saveHistory(request);

        ArgumentCaptor<HistoryPart> captor = ArgumentCaptor.forClass(HistoryPart.class);
        verify(historyMapper).insert(captor.capture());
        assertThat(captor.getValue().getDrawingFileId()).isNull();
        assertThat(captor.getValue().getSourceFileId()).isNull();
        assertThat(captor.getValue().getSourceTaskId()).isNull();
    }

    private static PricingRule pricingRule(String json) {
        PricingRule rule = new PricingRule();
        rule.setCode("DEFAULT");
        rule.setName("默认报价规则");
        rule.setRuleJson(json);
        return rule;
    }

    private static EquipmentRate equipmentRate(String id, String status) {
        EquipmentRate rate = new EquipmentRate();
        rate.setId(id);
        rate.setEquipmentCode("CNC-01");
        rate.setEquipmentName("数控机床");
        rate.setMachineClass("CNC");
        rate.setRunRate(new BigDecimal("240"));
        rate.setSetupRate(new BigDecimal("160"));
        rate.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        rate.setVersion("V1");
        rate.setStatus(status);
        return rate;
    }

    private static MaterialPrice materialPrice(String id, String status) {
        MaterialPrice material = new MaterialPrice();
        material.setId(id);
        material.setMaterialCode("AL6061");
        material.setMaterialName("铝合金6061");
        material.setMaterialState("板材");
        material.setSpecification("10mm");
        material.setUnit("KG");
        material.setDensity(new BigDecimal("2.7"));
        material.setUntaxedPrice(new BigDecimal("20"));
        material.setSupplier("供应商A");
        material.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        material.setVersion("V1");
        material.setStatus(status);
        return material;
    }

    private static PricingRule versionedRule(String id, String status) {
        PricingRule rule = pricingRule("{\"processCoefficient\":1,\"riskRate\":0}");
        rule.setId(id);
        rule.setRoundingMode("HALF_UP");
        rule.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        rule.setVersion("V1");
        rule.setStatus(status);
        return rule;
    }

    private static <T> void assertBusinessKeyLock(
            cc.oofo.framework.core.mapper.BaseMapper<T> mapper, String column, String value) {
        ArgumentCaptor<Wrapper<T>> queryCaptor = wrapperCaptor();
        verify(mapper).selectList(queryCaptor.capture());
        AbstractWrapper<?, ?, ?> query = (AbstractWrapper<?, ?, ?>) queryCaptor.getValue();
        assertThat(query.getSqlSegment())
                .containsIgnoringCase(column)
                .containsIgnoringCase("FOR UPDATE");
        assertThat(query.getParamNameValuePairs().values()).contains(value);
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static <T> ArgumentCaptor<Wrapper<T>> wrapperCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(Wrapper.class);
    }
}
