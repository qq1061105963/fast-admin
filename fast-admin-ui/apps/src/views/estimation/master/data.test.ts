import { describe, expect, it } from 'vitest';

import {
  buildPricingRulePayload,
  createHistoryImportWarningDialog,
  preparePricingRuleForm,
  roundingModeOptions,
} from './data';

describe('pricing rule structured form', () => {
  it('parses the five pricing parameters from ruleJson for editing', () => {
    expect(
      preparePricingRuleForm({
        code: 'DEFAULT',
        roundingMode: 'HALF_EVEN',
        ruleJson: JSON.stringify({
          managementRate: 0.03,
          minimumCharge: 50,
          processCoefficient: 1.2,
          profitRate: 0.08,
          riskRate: 0.02,
        }),
      }),
    ).toEqual(
      expect.objectContaining({
        code: 'DEFAULT',
        managementRate: 0.03,
        minimumCharge: 50,
        processCoefficient: 1.2,
        profitRate: 0.08,
        riskRate: 0.02,
        roundingMode: 'HALF_EVEN',
      }),
    );
  });

  it('combines edited parameters while preserving unknown extension fields', () => {
    const form = preparePricingRuleForm({
      id: 'rule-1',
      roundingMode: 'HALF_UP',
      ruleJson: JSON.stringify({
        futureFlag: true,
        nestedExtension: { mode: 'custom' },
        processCoefficient: 1.1,
        riskRate: 0.01,
      }),
    });
    form.processCoefficient = 1.25;
    form.riskRate = 0.05;

    const payload = buildPricingRulePayload(form);

    expect(payload).not.toHaveProperty('processCoefficient');
    expect(payload).not.toHaveProperty('riskRate');
    expect(JSON.parse(payload.ruleJson)).toEqual({
      futureFlag: true,
      managementRate: 0,
      minimumCharge: 0,
      nestedExtension: { mode: 'custom' },
      processCoefficient: 1.25,
      profitRate: 0,
      riskRate: 0.05,
    });
  });

  it('provides safe defaults and every backend-supported rounding mode', () => {
    expect(preparePricingRuleForm()).toEqual(
      expect.objectContaining({
        managementRate: 0,
        minimumCharge: 0,
        processCoefficient: 1,
        profitRate: 0,
        riskRate: 0,
        roundingMode: 'HALF_UP',
      }),
    );
    expect(roundingModeOptions.map((item) => item.value)).toEqual([
      'HALF_UP',
      'HALF_DOWN',
      'HALF_EVEN',
      'UP',
      'DOWN',
      'CEILING',
      'FLOOR',
      'UNNECESSARY',
    ]);
  });
});

describe('history Excel import warnings', () => {
  it('keeps every warning in source order for the result dialog', () => {
    expect(
      createHistoryImportWarningDialog([
        '第2行价格格式异常',
        '第7行未识别零件号',
        '工作表2缺少工序列',
      ]),
    ).toEqual({
      content: '1. 第2行价格格式异常\n2. 第7行未识别零件号\n3. 工作表2缺少工序列',
      title: '导入警告（3条）',
    });
    expect(createHistoryImportWarningDialog([])).toBeUndefined();
  });
});
