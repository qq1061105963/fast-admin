const pricingRuleParameterDefaults = {
  managementRate: 0,
  minimumCharge: 0,
  processCoefficient: 1,
  profitRate: 0,
  riskRate: 0,
};

const pricingRuleParameterFields = Object.keys(pricingRuleParameterDefaults) as Array<
  keyof typeof pricingRuleParameterDefaults
>;
const pricingRuleParameterFieldSet = new Set<string>(pricingRuleParameterFields);

export const roundingModeOptions = [
  { label: '四舍五入（HALF_UP）', value: 'HALF_UP' },
  { label: '五舍六入（HALF_DOWN）', value: 'HALF_DOWN' },
  { label: '银行家舍入（HALF_EVEN）', value: 'HALF_EVEN' },
  { label: '远离零（UP）', value: 'UP' },
  { label: '向零（DOWN）', value: 'DOWN' },
  { label: '向正无穷（CEILING）', value: 'CEILING' },
  { label: '向负无穷（FLOOR）', value: 'FLOOR' },
  { label: '禁止舍入（UNNECESSARY）', value: 'UNNECESSARY' },
] as const;

export interface PricingRuleForm extends Record<string, unknown> {
  managementRate: number;
  minimumCharge: number;
  processCoefficient: number;
  profitRate: number;
  riskRate: number;
  roundingMode: string;
  ruleJson?: string;
}

function parseRuleJson(value: unknown): Record<string, unknown> {
  if (typeof value !== 'string' || !value.trim()) return {};
  try {
    const parsed = JSON.parse(value);
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {};
  } catch {
    return {};
  }
}

export function preparePricingRuleForm(source: Record<string, unknown> = {}): PricingRuleForm {
  const rule = parseRuleJson(source.ruleJson);
  const parameters = { ...pricingRuleParameterDefaults };
  for (const field of pricingRuleParameterFields) {
    if (typeof rule[field] === 'number') parameters[field] = rule[field];
  }
  return {
    ...source,
    ...parameters,
    roundingMode:
      typeof source.roundingMode === 'string' && source.roundingMode
        ? source.roundingMode
        : 'HALF_UP',
  };
}

export function buildPricingRulePayload(form: Record<string, unknown>) {
  const payload = Object.fromEntries(
    Object.entries(form).filter(([field]) => !pricingRuleParameterFieldSet.has(field)),
  );
  const rule = parseRuleJson(form.ruleJson);
  for (const field of pricingRuleParameterFields) {
    rule[field] =
      typeof form[field] === 'number' ? form[field] : pricingRuleParameterDefaults[field];
  }
  return { ...payload, ruleJson: JSON.stringify(rule) };
}

export function createHistoryImportWarningDialog(warnings: readonly string[]) {
  if (warnings.length === 0) return undefined;
  return {
    content: warnings.map((warning, index) => `${index + 1}. ${warning}`).join('\n'),
    title: `导入警告（${warnings.length}条）`,
  };
}
