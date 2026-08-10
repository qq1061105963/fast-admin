package cc.oofo.biz.estimation.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.entity.EquipmentRate;
import cc.oofo.biz.estimation.entity.MaterialPrice;
import cc.oofo.biz.estimation.entity.PricingRule;
import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.mapper.EquipmentRateMapper;
import cc.oofo.biz.estimation.mapper.MaterialPriceMapper;
import cc.oofo.biz.estimation.mapper.PricingRuleMapper;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.QuoteStepMapper;
import cc.oofo.framework.exception.BizException;
import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class PricingService {
    private static final BigDecimal MINUTES_PER_HOUR = BigDecimal.valueOf(60);
    private static final String BASELINE_VERSION = "BASELINE-2026";
    private final QuoteStepMapper stepMapper;
    private final QuoteSchemeMapper schemeMapper;
    private final EquipmentRateMapper rateMapper;
    private final PricingRuleMapper ruleMapper;
    private final MaterialPriceMapper materialPriceMapper;
    private final ObjectMapper objectMapper;

    public QuoteScheme calculate(QuoteTask task, QuoteScheme scheme) {
        if (task.getQuantity() == null || task.getQuantity() <= 0) throw new BizException("加工数量必须大于0");
        List<QuoteStep> steps = stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                .eq(QuoteStep::getSchemeId, scheme.getId()).orderByAsc(QuoteStep::getSeqNo));
        if (steps.isEmpty()) throw new BizException("方案没有工序，不能报价");
        LocalDate pricingDate = task.getQuoteDate() == null ? LocalDate.now() : task.getQuoteDate();
        PricingRule rule = effectiveRule(pricingDate);
        RuleParameters parameters = parseRule(rule);
        RoundingMode roundingMode = roundingMode(rule.getRoundingMode());
        BigDecimal totalRun = BigDecimal.ZERO;
        BigDecimal totalSetup = BigDecimal.ZERO;
        BigDecimal processing = BigDecimal.ZERO;
        for (QuoteStep step : steps) {
            EquipmentRate rate = effectiveRate(step.getEquipmentCode(), step.getMachineClass(), pricingDate);
            BigDecimal runRate = rate.getRunRate();
            BigDecimal setupRate = rate.getSetupRate();
            BigDecimal runMinutes = nvl(step.getRunMinutes());
            BigDecimal setupMinutes = nvl(step.getSetupMinutes());
            if (runMinutes.signum() < 0 || setupMinutes.signum() < 0) {
                throw new BizException("工序运行工时和准备工时不能小于0");
            }
            BigDecimal materialCoefficient = step.getMaterialCoefficient() == null
                    ? BigDecimal.ONE : step.getMaterialCoefficient();
            if (materialCoefficient.signum() <= 0) throw new BizException("工序材料系数必须大于0");
            BigDecimal difficultyCoefficient = step.getDifficultyCoefficient() == null
                    ? BigDecimal.ONE : step.getDifficultyCoefficient();
            if (difficultyCoefficient.signum() <= 0) throw new BizException("工序难度系数必须大于0");
            BigDecimal adjustmentCoefficient = step.getAdjustmentCoefficient() == null
                    ? BigDecimal.ONE : step.getAdjustmentCoefficient();
            if (adjustmentCoefficient.signum() <= 0) throw new BizException("工序调整系数必须大于0");
            BigDecimal runCost = runMinutes.divide(MINUTES_PER_HOUR, 8, roundingMode)
                    .multiply(runRate).multiply(BigDecimal.valueOf(task.getQuantity()));
            BigDecimal setupCost = setupMinutes.divide(MINUTES_PER_HOUR, 8, roundingMode).multiply(setupRate);
            step.setRunRate(runRate);
            step.setSetupRate(setupRate);
            step.setRateVersion(rate.getVersion());
            step.setRunCost(money(runCost, roundingMode));
            step.setSetupCost(money(setupCost, roundingMode));
            step.setMaterialCoefficient(materialCoefficient);
            step.setDifficultyCoefficient(difficultyCoefficient);
            step.setAdjustmentCoefficient(adjustmentCoefficient);
            step.setAmount(money(runCost.add(setupCost)
                    .multiply(materialCoefficient)
                    .multiply(difficultyCoefficient)
                    .multiply(adjustmentCoefficient), roundingMode));
            stepMapper.updateById(step);
            totalRun = totalRun.add(runMinutes.multiply(BigDecimal.valueOf(task.getQuantity())));
            totalSetup = totalSetup.add(setupMinutes);
            processing = processing.add(step.getAmount());
        }
        BigDecimal baseProcessAmount = processing.multiply(parameters.processCoefficient());
        BigDecimal processingAmount = baseProcessAmount
                .add(nvl(scheme.getOutsourcingAmount()))
                .add(nvl(scheme.getToolingAmount()))
                .add(nvl(scheme.getInspectionAmount()));
        MaterialCalculation materialCalculation = calculateMaterial(task, pricingDate);
        BigDecimal material = materialCalculation.amount();
        BigDecimal quoteBase = processingAmount.add(material).add(nvl(scheme.getOtherAmount()));
        BigDecimal riskAmount = quoteBase.multiply(parameters.riskRate());
        BigDecimal managementAmount = quoteBase.add(riskAmount).multiply(parameters.managementRate());
        BigDecimal profitAmount = quoteBase.add(riskAmount).add(managementAmount)
                .multiply(parameters.profitRate());
        BigDecimal untaxedAmount = quoteBase.add(riskAmount).add(managementAmount).add(profitAmount)
                .max(parameters.minimumCharge());
        scheme.setTotalRunMinutes(totalRun);
        scheme.setTotalSetupMinutes(totalSetup);
        scheme.setBaseProcessAmount(money(baseProcessAmount, roundingMode));
        scheme.setOutsourcingAmount(money(nvl(scheme.getOutsourcingAmount()), roundingMode));
        scheme.setToolingAmount(money(nvl(scheme.getToolingAmount()), roundingMode));
        scheme.setInspectionAmount(money(nvl(scheme.getInspectionAmount()), roundingMode));
        scheme.setProcessingAmount(money(processingAmount, roundingMode));
        scheme.setMaterialAmount(money(material, roundingMode));
        scheme.setOtherAmount(money(nvl(scheme.getOtherAmount()), roundingMode));
        scheme.setRiskAmount(money(riskAmount, roundingMode));
        scheme.setManagementAmount(money(managementAmount, roundingMode));
        scheme.setProfitAmount(money(profitAmount, roundingMode));
        scheme.setUntaxedAmount(money(untaxedAmount, roundingMode));
        scheme.setUnitUntaxedAmount(money(untaxedAmount.divide(BigDecimal.valueOf(task.getQuantity()),
                8, roundingMode), roundingMode));
        scheme.setRuleVersion(rule.getVersion());
        scheme.setMaterialPriceVersion(materialCalculation.version());
        scheme.setPricingSnapshotJson(pricingSnapshot(rule, parameters, materialCalculation, pricingDate,
                roundingMode));
        scheme.setStatus("CALCULATED");
        schemeMapper.updateById(scheme);
        return scheme;
    }

    private EquipmentRate effectiveRate(String equipmentCode, String machineClass, LocalDate date) {
        var query = Wrappers.<EquipmentRate>lambdaQuery().eq(EquipmentRate::getStatus, "ACTIVE")
                .le(EquipmentRate::getEffectiveFrom, date)
                .and(w -> w.isNull(EquipmentRate::getEffectiveTo).or().ge(EquipmentRate::getEffectiveTo, date));
        String rateScope;
        if (equipmentCode != null && !equipmentCode.isBlank()) {
            query.eq(EquipmentRate::getEquipmentCode, equipmentCode);
            rateScope = "设备编码 " + equipmentCode;
        } else if (machineClass != null && !machineClass.isBlank()) {
            query.eq(EquipmentRate::getMachineClass, machineClass);
            rateScope = "设备分类 " + machineClass;
        } else {
            return baselineRate(null, null);
        }
        if (rateMapper.selectCount(query) > 1) {
            throw new BizException(rateScope + " 存在多个同时生效的费率版本");
        }
        EquipmentRate rate = rateMapper.selectOne(query.orderByDesc(EquipmentRate::getEffectiveFrom)
                .orderByDesc(EquipmentRate::getCreatedAt).last("LIMIT 1"));
        return rate == null ? baselineRate(equipmentCode, machineClass) : rate;
    }

    private PricingRule effectiveRule(LocalDate date) {
        var query = Wrappers.<PricingRule>lambdaQuery()
                .eq(PricingRule::getCode, "DEFAULT").eq(PricingRule::getStatus, "ACTIVE")
                .le(PricingRule::getEffectiveFrom, date)
                .and(w -> w.isNull(PricingRule::getEffectiveTo).or().ge(PricingRule::getEffectiveTo, date));
        if (ruleMapper.selectCount(query) > 1) {
            throw new BizException("默认报价规则存在多个同时生效的版本");
        }
        PricingRule rule = ruleMapper.selectOne(query.orderByDesc(PricingRule::getEffectiveFrom)
                .orderByDesc(PricingRule::getCreatedAt).last("LIMIT 1"));
        return rule == null ? baselineRule() : rule;
    }

    private MaterialCalculation calculateMaterial(QuoteTask task, LocalDate date) {
        if (!"PROCESSING_WITH_MATERIAL".equals(task.getQuoteType())) {
            return new MaterialCalculation(BigDecimal.ZERO, null, null, "NOT_INCLUDED", null);
        }
        if (nvl(task.getMaterialCost()).signum() > 0) {
            return new MaterialCalculation(task.getMaterialCost(), "MANUAL", null, "MANUAL", null);
        }
        if (task.getMaterialCode() == null || task.getMaterialCode().isBlank()
                || task.getBlankWeightKg() == null || task.getBlankWeightKg().signum() <= 0) {
            throw new BizException("材料报价需填写材料编码和单件毛坯重量，或直接填写材料成本");
        }
        var query = Wrappers.<MaterialPrice>lambdaQuery()
                .eq(MaterialPrice::getMaterialCode, task.getMaterialCode())
                .eq(MaterialPrice::getStatus, "ACTIVE")
                .le(MaterialPrice::getEffectiveFrom, date)
                .and(w -> w.isNull(MaterialPrice::getEffectiveTo).or().ge(MaterialPrice::getEffectiveTo, date));
        if (materialPriceMapper.selectCount(query) > 1) {
            throw new BizException("材料编码 " + task.getMaterialCode() + " 存在多个同时生效的价格版本");
        }
        MaterialPrice price = materialPriceMapper.selectOne(query.orderByDesc(MaterialPrice::getEffectiveFrom)
                .orderByDesc(MaterialPrice::getCreatedAt).last("LIMIT 1"));
        if (price == null) price = baselineMaterialPrice(task.getMaterialCode());
        if (!"KG".equalsIgnoreCase(price.getUnit())) throw new BizException("材料自动计价当前仅支持KG单位");
        BigDecimal loss = task.getMaterialLossCoefficient() == null
                ? BigDecimal.ONE : task.getMaterialLossCoefficient();
        BigDecimal amount = task.getBlankWeightKg().multiply(price.getUntaxedPrice()).multiply(loss)
                .multiply(BigDecimal.valueOf(task.getQuantity()));
        String source = BASELINE_VERSION.equals(price.getVersion()) ? "BASELINE" : "MASTER_DATA";
        return new MaterialCalculation(amount, price.getVersion(), price.getUntaxedPrice(), source, price);
    }

    private static EquipmentRate baselineRate(String equipmentCode, String machineClass) {
        String scope = ((equipmentCode == null ? "" : equipmentCode) + ' '
                + (machineClass == null ? "" : machineClass)).toUpperCase();
        BigDecimal runRate;
        BigDecimal setupRate;
        if (scope.contains("CNC") || scope.contains("数控")) {
            runRate = new BigDecimal("240");
            setupRate = new BigDecimal("160");
        } else if (scope.contains("CUT") || scope.contains("下料")) {
            runRate = new BigDecimal("120");
            setupRate = new BigDecimal("80");
        } else if (scope.contains("MANUAL") || scope.contains("QC") || scope.contains("检验")) {
            runRate = new BigDecimal("90");
            setupRate = new BigDecimal("90");
        } else {
            runRate = new BigDecimal("160");
            setupRate = new BigDecimal("120");
        }
        EquipmentRate rate = new EquipmentRate();
        rate.setEquipmentCode(equipmentCode);
        rate.setMachineClass(machineClass);
        rate.setRunRate(runRate);
        rate.setSetupRate(setupRate);
        rate.setVersion(BASELINE_VERSION);
        return rate;
    }

    private static PricingRule baselineRule() {
        PricingRule rule = new PricingRule();
        rule.setCode("DEFAULT");
        rule.setName("默认报价规则");
        rule.setVersion(BASELINE_VERSION);
        rule.setRoundingMode(RoundingMode.HALF_UP.name());
        rule.setRuleJson("{\"processCoefficient\":1.0,\"riskRate\":0.05,"
                + "\"managementRate\":0.08,\"profitRate\":0.12,\"minimumCharge\":100}");
        return rule;
    }

    private static MaterialPrice baselineMaterialPrice(String materialCode) {
        String code = materialCode == null ? "" : materialCode.trim().toUpperCase();
        BigDecimal unitPrice;
        if (code.contains("TA") || code.contains("TI") || code.contains("钛")) {
            unitPrice = new BigDecimal("85");
        } else if (code.contains("AL") || code.contains("6061") || code.contains("铝")) {
            unitPrice = new BigDecimal("24");
        } else if (code.contains("SUS") || code.contains("304") || code.contains("316")
                || code.contains("不锈钢")) {
            unitPrice = new BigDecimal("26");
        } else if (code.contains("CU") || code.contains("铜")) {
            unitPrice = new BigDecimal("72");
        } else {
            unitPrice = new BigDecimal("7");
        }
        MaterialPrice price = new MaterialPrice();
        price.setMaterialCode(materialCode);
        price.setMaterialName(materialCode);
        price.setUnit("KG");
        price.setUntaxedPrice(unitPrice);
        price.setVersion(BASELINE_VERSION);
        return price;
    }

    private String pricingSnapshot(PricingRule rule, RuleParameters parameters,
            MaterialCalculation materialCalculation, LocalDate pricingDate, RoundingMode roundingMode) {
        try {
            var snapshot = new LinkedHashMap<String, Object>();
            snapshot.put("ruleId", rule.getId());
            snapshot.put("ruleCode", rule.getCode());
            snapshot.put("ruleVersion", rule.getVersion());
            snapshot.put("ruleJson", rule.getRuleJson());
            snapshot.put("ruleEffectiveFrom", dateText(rule.getEffectiveFrom()));
            snapshot.put("ruleEffectiveTo", dateText(rule.getEffectiveTo()));
            snapshot.put("processCoefficient", parameters.processCoefficient());
            snapshot.put("riskRate", parameters.riskRate());
            snapshot.put("managementRate", parameters.managementRate());
            snapshot.put("profitRate", parameters.profitRate());
            snapshot.put("minimumCharge", parameters.minimumCharge());
            snapshot.put("roundingMode", roundingMode.name());
            snapshot.put("pricingDate", pricingDate.toString());
            snapshot.put("materialAmount", materialCalculation.amount());
            snapshot.put("materialSource", materialCalculation.source());
            snapshot.put("materialPriceVersion",
                    materialCalculation.version() == null ? "" : materialCalculation.version());
            snapshot.put("materialUnitPrice",
                    materialCalculation.unitPrice() == null ? BigDecimal.ZERO : materialCalculation.unitPrice());
            if (materialCalculation.price() != null) {
                MaterialPrice price = materialCalculation.price();
                var materialPrice = new LinkedHashMap<String, Object>();
                materialPrice.put("id", price.getId());
                materialPrice.put("materialCode", price.getMaterialCode());
                materialPrice.put("materialName", price.getMaterialName());
                materialPrice.put("materialState", price.getMaterialState());
                materialPrice.put("specification", price.getSpecification());
                materialPrice.put("unit", price.getUnit());
                materialPrice.put("density", price.getDensity());
                materialPrice.put("untaxedPrice", price.getUntaxedPrice());
                materialPrice.put("supplier", price.getSupplier());
                materialPrice.put("effectiveFrom", dateText(price.getEffectiveFrom()));
                materialPrice.put("effectiveTo", dateText(price.getEffectiveTo()));
                materialPrice.put("version", price.getVersion());
                snapshot.put("materialPrice", materialPrice);
            }
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            throw new BizException("生成报价计算快照失败");
        }
    }

    private RuleParameters parseRule(PricingRule rule) {
        try {
            JsonNode json = objectMapper.readTree(rule.getRuleJson());
            BigDecimal processCoefficient = decimal(json, "processCoefficient", BigDecimal.ONE);
            BigDecimal riskRate = decimal(json, "riskRate", BigDecimal.ZERO);
            BigDecimal managementRate = decimal(json, "managementRate", BigDecimal.ZERO);
            BigDecimal profitRate = decimal(json, "profitRate", BigDecimal.ZERO);
            BigDecimal minimumCharge = decimal(json, "minimumCharge", BigDecimal.ZERO);
            if (processCoefficient.signum() <= 0) throw new BizException("报价规则的加工系数必须大于0");
            if (riskRate.signum() < 0 || managementRate.signum() < 0
                    || profitRate.signum() < 0 || minimumCharge.signum() < 0) {
                throw new BizException("报价规则费率和最低收费不能小于0");
            }
            return new RuleParameters(processCoefficient, riskRate, managementRate, profitRate, minimumCharge);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException("生效报价规则JSON格式错误");
        }
    }

    private static BigDecimal decimal(JsonNode json, String field, BigDecimal defaultValue) {
        JsonNode value = json == null ? null : json.get(field);
        if (value == null || value.isNull()) return defaultValue;
        if (!value.isNumber()) throw new BizException("报价规则字段 " + field + " 必须是数字");
        return value.decimalValue();
    }

    private static RoundingMode roundingMode(String value) {
        if (value == null || value.isBlank()) return RoundingMode.HALF_UP;
        try {
            return RoundingMode.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BizException("报价规则舍入方式无效");
        }
    }

    private static BigDecimal nvl(BigDecimal value) { return value == null ? BigDecimal.ZERO : value; }
    private static String dateText(LocalDate value) { return value == null ? "" : value.toString(); }
    private static BigDecimal money(BigDecimal value, RoundingMode roundingMode) {
        return value.setScale(4, roundingMode);
    }

    private record RuleParameters(BigDecimal processCoefficient, BigDecimal riskRate, BigDecimal managementRate,
            BigDecimal profitRate, BigDecimal minimumCharge) {}
    private record MaterialCalculation(BigDecimal amount, String version, BigDecimal unitPrice, String source,
            MaterialPrice price) {}
}
