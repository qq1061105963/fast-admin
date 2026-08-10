package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.entity.EquipmentRate;
import cc.oofo.biz.estimation.entity.PricingRule;
import cc.oofo.biz.estimation.entity.MaterialPrice;
import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.mapper.EquipmentRateMapper;
import cc.oofo.biz.estimation.mapper.PricingRuleMapper;
import cc.oofo.biz.estimation.mapper.MaterialPriceMapper;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.QuoteStepMapper;
import cc.oofo.framework.exception.BizException;

@ExtendWith(MockitoExtension.class)
class PricingServiceTest {
    @Mock private QuoteStepMapper stepMapper;
    @Mock private QuoteSchemeMapper schemeMapper;
    @Mock private EquipmentRateMapper rateMapper;
    @Mock private PricingRuleMapper ruleMapper;
    @Mock private MaterialPriceMapper materialPriceMapper;
    private PricingService service;

    @BeforeEach
    void setUp() {
        service = new PricingService(stepMapper, schemeMapper, rateMapper, ruleMapper,
                materialPriceMapper, new ObjectMapper());
    }

    @Test
    void calculatesRunSetupAndMaterialCostDeterministically() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(10);
        task.setQuoteType("PROCESSING_WITH_MATERIAL");
        task.setMaterialCost(new BigDecimal("20"));
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        QuoteStep step = new QuoteStep();
        step.setId("step-1");
        step.setSchemeId("scheme-1");
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(new BigDecimal("6"));
        step.setSetupMinutes(new BigDecimal("30"));
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(new BigDecimal("100"));
        rate.setSetupRate(new BigDecimal("60"));
        PricingRule rule = new PricingRule();
        rule.setVersion("V1");
        rule.setEffectiveFrom(LocalDate.now());
        rule.setRuleJson("{\"processCoefficient\":1,\"managementRate\":0,\"profitRate\":0,\"minimumCharge\":0}");
        rule.setRoundingMode("HALF_UP");

        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectCount(any())).thenReturn(1L);
        when(rateMapper.selectOne(any())).thenReturn(rate);
        when(ruleMapper.selectCount(any())).thenReturn(1L);
        when(ruleMapper.selectOne(any())).thenReturn(rule);

        QuoteScheme result = service.calculate(task, scheme);

        assertThat(step.getRunCost()).isEqualByComparingTo("100.0000");
        assertThat(step.getSetupCost()).isEqualByComparingTo("30.0000");
        assertThat(result.getProcessingAmount()).isEqualByComparingTo("130.0000");
        assertThat(result.getMaterialAmount()).isEqualByComparingTo("20.0000");
        assertThat(result.getUntaxedAmount()).isEqualByComparingTo("150.0000");
        assertThat(result.getUnitUntaxedAmount()).isEqualByComparingTo("15.0000");
        assertThat(result.getTotalRunMinutes()).isEqualByComparingTo("60");
        assertThat(result.getTotalSetupMinutes()).isEqualByComparingTo("30");
        assertThat(result.getStatus()).isEqualTo("CALCULATED");
        verify(stepMapper).updateById(step);
        verify(schemeMapper).updateById(scheme);
        verify(rateMapper).selectCount(any());
        verify(ruleMapper).selectCount(any());
    }

    @Test
    void rejectsMultipleEffectiveRatesForOneEquipmentCode() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-ambiguous-equipment");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        PricingRule rule = new PricingRule();
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(ruleMapper.selectOne(any())).thenReturn(rule);
        when(rateMapper.selectCount(any())).thenReturn(2L);

        assertThatThrownBy(() -> service.calculate(task, scheme))
                .isInstanceOf(BizException.class)
                .hasMessage("设备编码 CNC-01 存在多个同时生效的费率版本");

        verify(rateMapper, never()).selectOne(any());
    }

    @Test
    void rejectsMultipleEffectiveRatesAcrossEquipmentForOneMachineClass() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-ambiguous-class");
        QuoteStep step = new QuoteStep();
        step.setMachineClass("三轴");
        PricingRule rule = new PricingRule();
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(ruleMapper.selectOne(any())).thenReturn(rule);
        when(rateMapper.selectCount(any())).thenReturn(2L);

        assertThatThrownBy(() -> service.calculate(task, scheme))
                .isInstanceOf(BizException.class)
                .hasMessage("设备分类 三轴 存在多个同时生效的费率版本");

        verify(rateMapper, never()).selectOne(any());
    }

    @Test
    void rejectsMultipleEffectiveDefaultPricingRules() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-ambiguous-rule");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(ruleMapper.selectCount(any())).thenReturn(2L);

        assertThatThrownBy(() -> service.calculate(task, scheme))
                .isInstanceOf(BizException.class)
                .hasMessage("默认报价规则存在多个同时生效的版本");

        verify(ruleMapper, never()).selectOne(any());
        verify(rateMapper, never()).selectCount(any());
    }

    @Test
    void calculatesCostBreakdownRiskAndStepAdjustment() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(2);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-costs");
        scheme.setOutsourcingAmount(new BigDecimal("20"));
        scheme.setToolingAmount(new BigDecimal("10"));
        scheme.setInspectionAmount(new BigDecimal("5"));
        scheme.setOtherAmount(new BigDecimal("7"));
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(new BigDecimal("30"));
        step.setSetupMinutes(new BigDecimal("60"));
        step.setAdjustmentCoefficient(new BigDecimal("1.2"));
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(new BigDecimal("100"));
        rate.setSetupRate(new BigDecimal("50"));
        PricingRule rule = new PricingRule();
        rule.setVersion("V-COSTS");
        rule.setRuleJson("{\"processCoefficient\":1.1,\"riskRate\":0.1,\"managementRate\":0.1,\"profitRate\":0.2}");
        rule.setRoundingMode("HALF_UP");

        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectOne(any())).thenReturn(rate);
        when(ruleMapper.selectOne(any())).thenReturn(rule);

        QuoteScheme result = service.calculate(task, scheme);

        assertThat(step.getRunCost()).isEqualByComparingTo("100.0000");
        assertThat(step.getSetupCost()).isEqualByComparingTo("50.0000");
        assertThat(step.getAmount()).isEqualByComparingTo("180.0000");
        assertThat(result.getBaseProcessAmount()).isEqualByComparingTo("198.0000");
        assertThat(result.getProcessingAmount()).isEqualByComparingTo("233.0000");
        assertThat(result.getRiskAmount()).isEqualByComparingTo("24.0000");
        assertThat(result.getManagementAmount()).isEqualByComparingTo("26.4000");
        assertThat(result.getProfitAmount()).isEqualByComparingTo("58.0800");
        assertThat(result.getUnitUntaxedAmount()).isEqualByComparingTo("174.2400");
        assertThat(result.getUntaxedAmount()).isEqualByComparingTo("348.4800");
        assertThat(result.getPricingSnapshotJson()).contains("\"riskRate\":0.1");
    }

    @Test
    void appliesEveryStepCoefficientToRunAndSetupCost() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(2);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-coefficients");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(new BigDecimal("30"));
        step.setSetupMinutes(new BigDecimal("60"));
        step.setMaterialCoefficient(new BigDecimal("1.2"));
        step.setDifficultyCoefficient(new BigDecimal("1.5"));
        step.setAdjustmentCoefficient(new BigDecimal("1.1"));
        step.setChangeRuleCode("RULE-STEP-001");
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(new BigDecimal("100"));
        rate.setSetupRate(new BigDecimal("50"));
        PricingRule rule = new PricingRule();
        rule.setVersion("V-COEFFICIENTS");
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectOne(any())).thenReturn(rate);
        when(ruleMapper.selectOne(any())).thenReturn(rule);

        QuoteScheme result = service.calculate(task, scheme);

        assertThat(step.getRunCost()).isEqualByComparingTo("100.0000");
        assertThat(step.getSetupCost()).isEqualByComparingTo("50.0000");
        assertThat(step.getAmount()).isEqualByComparingTo("297.0000");
        assertThat(result.getProcessingAmount()).isEqualByComparingTo("297.0000");
        assertThat(step.getChangeRuleCode()).isEqualTo("RULE-STEP-001");
    }

    @Test
    void rejectsNonPositiveMaterialAndDifficultyCoefficients() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-invalid-coefficients");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        step.setMaterialCoefficient(BigDecimal.ZERO);
        step.setDifficultyCoefficient(BigDecimal.ONE);
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(BigDecimal.ZERO);
        rate.setSetupRate(BigDecimal.ZERO);
        PricingRule rule = new PricingRule();
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectOne(any())).thenReturn(rate);
        when(ruleMapper.selectOne(any())).thenReturn(rule);

        assertThatThrownBy(() -> service.calculate(task, scheme))
                .isInstanceOf(BizException.class)
                .hasMessage("工序材料系数必须大于0");

        step.setMaterialCoefficient(BigDecimal.ONE);
        step.setDifficultyCoefficient(BigDecimal.ZERO);
        assertThatThrownBy(() -> service.calculate(task, scheme))
                .isInstanceOf(BizException.class)
                .hasMessage("工序难度系数必须大于0");
    }

    @Test
    void appliesVersionedCoefficientRatesAndMinimumCharge() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-2");
        QuoteStep step = new QuoteStep();
        step.setId("step-2");
        step.setSchemeId("scheme-2");
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(new BigDecimal("30"));
        step.setSetupMinutes(BigDecimal.ZERO);
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(new BigDecimal("100"));
        rate.setSetupRate(new BigDecimal("60"));
        PricingRule rule = new PricingRule();
        rule.setVersion("V2");
        rule.setRuleJson("{\"processCoefficient\":1.2,\"managementRate\":0.1,\"profitRate\":0.2,\"minimumCharge\":100}");
        rule.setRoundingMode("HALF_UP");

        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectOne(any())).thenReturn(rate);
        when(ruleMapper.selectOne(any())).thenReturn(rule);

        QuoteScheme result = service.calculate(task, scheme);

        assertThat(result.getProcessingAmount()).isEqualByComparingTo("60.0000");
        assertThat(result.getUntaxedAmount()).isEqualByComparingTo("100.0000");
        assertThat(result.getRuleVersion()).isEqualTo("V2");
    }

    @Test
    void calculatesMaterialFromEffectiveKgPrice() throws Exception {
        QuoteTask task = new QuoteTask();
        task.setQuantity(10);
        task.setQuoteType("PROCESSING_WITH_MATERIAL");
        task.setMaterialCode("45STEEL");
        task.setBlankWeightKg(new BigDecimal("2"));
        task.setMaterialLossCoefficient(new BigDecimal("1.1"));
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-3");
        QuoteStep step = new QuoteStep();
        step.setId("step-3");
        step.setSchemeId("scheme-3");
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(BigDecimal.ZERO);
        step.setSetupMinutes(BigDecimal.ZERO);
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(new BigDecimal("100"));
        rate.setSetupRate(new BigDecimal("60"));
        PricingRule rule = new PricingRule();
        rule.setVersion("V1");
        rule.setRuleJson("{}");
        rule.setRoundingMode("HALF_UP");
        MaterialPrice price = new MaterialPrice();
        price.setId("material-price-1");
        price.setMaterialCode("45STEEL");
        price.setMaterialName("45号钢");
        price.setMaterialState("BAR");
        price.setSpecification("φ50");
        price.setUnit("KG");
        price.setDensity(new BigDecimal("7.85"));
        price.setUntaxedPrice(new BigDecimal("5"));
        price.setSupplier("供应商A");
        price.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        price.setEffectiveTo(LocalDate.of(2026, 12, 31));
        price.setVersion("MP-V1");

        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectOne(any())).thenReturn(rate);
        when(ruleMapper.selectOne(any())).thenReturn(rule);
        when(materialPriceMapper.selectOne(any())).thenReturn(price);

        QuoteScheme result = service.calculate(task, scheme);

        assertThat(result.getMaterialAmount()).isEqualByComparingTo("110.0000");
        assertThat(result.getMaterialPriceVersion()).isEqualTo("MP-V1");
        var snapshot = new ObjectMapper().readTree(result.getPricingSnapshotJson());
        assertThat(snapshot.path("materialSource").asText()).isEqualTo("MASTER_DATA");
        assertThat(snapshot.path("materialPrice").path("id").asText()).isEqualTo("material-price-1");
        assertThat(snapshot.path("materialPrice").path("materialCode").asText()).isEqualTo("45STEEL");
        assertThat(snapshot.path("materialPrice").path("materialState").asText()).isEqualTo("BAR");
        assertThat(snapshot.path("materialPrice").path("specification").asText()).isEqualTo("φ50");
        assertThat(snapshot.path("materialPrice").path("unit").asText()).isEqualTo("KG");
        assertThat(snapshot.path("materialPrice").path("supplier").asText()).isEqualTo("供应商A");
        assertThat(snapshot.path("materialPrice").path("effectiveFrom").asText()).isEqualTo("2026-01-01");
        assertThat(snapshot.path("materialPrice").path("effectiveTo").asText()).isEqualTo("2026-12-31");
    }

    @Test
    void rejectsAmbiguousEffectiveMaterialPricesForOneMaterialCode() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_WITH_MATERIAL");
        task.setMaterialCode("45STEEL");
        task.setBlankWeightKg(BigDecimal.ONE);
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-ambiguous-material");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(BigDecimal.ZERO);
        rate.setSetupRate(BigDecimal.ZERO);
        PricingRule rule = new PricingRule();
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectOne(any())).thenReturn(rate);
        when(ruleMapper.selectOne(any())).thenReturn(rule);
        when(materialPriceMapper.selectCount(any())).thenReturn(2L);

        assertThatThrownBy(() -> service.calculate(task, scheme))
                .isInstanceOf(BizException.class)
                .hasMessage("材料编码 45STEEL 存在多个同时生效的价格版本");
    }

    @Test
    void setupCostStaysPerBatchAndUnitShareChangesWithQuantity() {
        QuoteStep step = new QuoteStep();
        step.setId("step-4");
        step.setSchemeId("scheme-4");
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(BigDecimal.ZERO);
        step.setSetupMinutes(new BigDecimal("60"));
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(new BigDecimal("100"));
        rate.setSetupRate(new BigDecimal("60"));
        PricingRule rule = new PricingRule();
        rule.setVersion("V1");
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectOne(any())).thenReturn(rate);
        when(ruleMapper.selectOne(any())).thenReturn(rule);

        for (int quantity : List.of(1, 10, 50, 100)) {
            QuoteTask task = new QuoteTask();
            task.setQuantity(quantity);
            task.setQuoteType("PROCESSING_ONLY");
            QuoteScheme scheme = new QuoteScheme();
            scheme.setId("scheme-4");

            QuoteScheme result = service.calculate(task, scheme);

            assertThat(result.getProcessingAmount()).isEqualByComparingTo("60.0000");
            assertThat(result.getProcessingAmount().divide(BigDecimal.valueOf(quantity)))
                    .isEqualByComparingTo(BigDecimal.valueOf(60).divide(BigDecimal.valueOf(quantity)));
        }
    }

    @Test
    void storesQuoteDateInPricingSnapshot() {
        LocalDate quoteDate = LocalDate.of(2026, 6, 30);
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        task.setQuoteDate(quoteDate);
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-date");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(BigDecimal.ZERO);
        step.setSetupMinutes(BigDecimal.ZERO);
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(BigDecimal.ZERO);
        rate.setSetupRate(BigDecimal.ZERO);
        PricingRule rule = new PricingRule();
        rule.setVersion("V-DATE");
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectOne(any())).thenReturn(rate);
        when(ruleMapper.selectOne(any())).thenReturn(rule);

        service.calculate(task, scheme);

        assertThat(scheme.getPricingSnapshotJson()).contains("\"pricingDate\":\"2026-06-30\"");
    }

    @Test
    void appliesConfiguredRoundingModeToStepsTotalsAndSnapshot() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-rounding");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(BigDecimal.ONE);
        step.setSetupMinutes(BigDecimal.ONE);
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(BigDecimal.ONE);
        rate.setSetupRate(BigDecimal.ONE);
        PricingRule rule = new PricingRule();
        rule.setVersion("V-UP");
        rule.setRuleJson("{}");
        rule.setRoundingMode("UP");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(ruleMapper.selectOne(any())).thenReturn(rule);
        when(rateMapper.selectOne(any())).thenReturn(rate);

        QuoteScheme result = service.calculate(task, scheme);

        assertThat(step.getRunCost()).isEqualByComparingTo("0.0167");
        assertThat(step.getSetupCost()).isEqualByComparingTo("0.0167");
        assertThat(step.getAmount()).isEqualByComparingTo("0.0334");
        assertThat(result.getProcessingAmount()).isEqualByComparingTo("0.0334");
        assertThat(result.getUntaxedAmount()).isEqualByComparingTo("0.0334");
        assertThat(result.getPricingSnapshotJson()).contains("\"roundingMode\":\"UP\"");
    }

    @Test
    void rejectsAStoredRuleWithANonNumericSupportedField() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-invalid-rule");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        PricingRule rule = new PricingRule();
        rule.setRuleJson("{\"riskRate\":\"0.1\"}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(ruleMapper.selectOne(any())).thenReturn(rule);

        assertThatThrownBy(() -> service.calculate(task, scheme))
                .isInstanceOf(BizException.class)
                .hasMessage("报价规则字段 riskRate 必须是数字");
    }

    @Test
    void rejectsNegativeImportedHistoryTimeBeforePricing() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-negative");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(new BigDecimal("-1"));
        step.setSetupMinutes(BigDecimal.ZERO);
        EquipmentRate rate = new EquipmentRate();
        rate.setRunRate(BigDecimal.ONE);
        rate.setSetupRate(BigDecimal.ONE);
        PricingRule rule = new PricingRule();
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(ruleMapper.selectOne(any())).thenReturn(rule);
        when(rateMapper.selectOne(any())).thenReturn(rate);

        assertThatThrownBy(() -> service.calculate(task, scheme))
                .isInstanceOf(BizException.class)
                .hasMessage("工序运行工时和准备工时不能小于0");
    }

    @Test
    void recalculationAlwaysUsesLatestEffectiveRate() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-5");
        QuoteStep step = new QuoteStep();
        step.setId("step-5");
        step.setSchemeId("scheme-5");
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(new BigDecimal("60"));
        step.setSetupMinutes(BigDecimal.ZERO);
        EquipmentRate firstRate = new EquipmentRate();
        firstRate.setRunRate(new BigDecimal("100"));
        firstRate.setSetupRate(new BigDecimal("60"));
        firstRate.setVersion("RATE-V1");
        EquipmentRate secondRate = new EquipmentRate();
        secondRate.setRunRate(new BigDecimal("150"));
        secondRate.setSetupRate(new BigDecimal("60"));
        secondRate.setVersion("RATE-V2");
        PricingRule rule = new PricingRule();
        rule.setVersion("V1");
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(rateMapper.selectOne(any())).thenReturn(firstRate, secondRate);
        when(ruleMapper.selectOne(any())).thenReturn(rule);

        service.calculate(task, scheme);
        assertThat(step.getRunRate()).isEqualByComparingTo("100");
        service.calculate(task, scheme);

        assertThat(step.getRunRate()).isEqualByComparingTo("150");
        assertThat(step.getRateVersion()).isEqualTo("RATE-V2");
        assertThat(scheme.getProcessingAmount()).isEqualByComparingTo("150.0000");
    }

    @Test
    void usesBaselineRateWhenEffectiveEquipmentRateIsMissing() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-6");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("UNKNOWN");
        step.setRunMinutes(BigDecimal.ONE);
        PricingRule rule = new PricingRule();
        rule.setRuleJson("{}");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(ruleMapper.selectOne(any())).thenReturn(rule);
        when(rateMapper.selectOne(any())).thenReturn(null);

        QuoteScheme result = service.calculate(task, scheme);

        assertThat(step.getRunRate()).isEqualByComparingTo("160");
        assertThat(step.getSetupRate()).isEqualByComparingTo("120");
        assertThat(step.getRateVersion()).isEqualTo("BASELINE-2026");
        assertThat(result.getUntaxedAmount()).isPositive();
    }

    @Test
    void usesBaselineRuleWhenEffectivePricingRuleIsMissing() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(1);
        task.setQuoteType("PROCESSING_ONLY");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-no-rule");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(BigDecimal.ONE);
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(ruleMapper.selectOne(any())).thenReturn(null);

        QuoteScheme result = service.calculate(task, scheme);

        assertThat(result.getRuleVersion()).isEqualTo("BASELINE-2026");
        assertThat(result.getUntaxedAmount()).isPositive();
        assertThat(result.getPricingSnapshotJson()).contains("\"riskRate\":0.05");
    }

    @Test
    void usesBaselineMaterialPriceWhenMasterPriceIsMissing() {
        QuoteTask task = new QuoteTask();
        task.setQuantity(2);
        task.setQuoteType("PROCESSING_WITH_MATERIAL");
        task.setMaterialCode("TA1");
        task.setBlankWeightKg(new BigDecimal("1.5"));
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-baseline-material");
        QuoteStep step = new QuoteStep();
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(new BigDecimal("60"));
        when(stepMapper.selectList(any())).thenReturn(List.of(step));

        QuoteScheme result = service.calculate(task, scheme);

        assertThat(result.getMaterialAmount()).isEqualByComparingTo("255.0000");
        assertThat(result.getMaterialPriceVersion()).isEqualTo("BASELINE-2026");
        assertThat(result.getPricingSnapshotJson()).contains("\"materialSource\":\"BASELINE\"")
                .contains("\"materialUnitPrice\":85");
    }
}
