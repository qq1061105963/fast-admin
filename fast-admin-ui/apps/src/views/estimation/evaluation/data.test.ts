import { describe, expect, it } from 'vitest';

import { formatMinutes, formatRate, normalizeEvaluationFilters, useColumns } from './data';

describe('time feedback evaluation filters', () => {
  it('trims text and converts the occurred date range for the backend', () => {
    const result = normalizeEvaluationFilters({
      category: ' 轴类 ',
      occurredAtRange: [{ format: () => '2026-07-01' }, { format: () => '2026-07-31' }],
      processName: ' 数控铣 ',
    });

    expect(result).toEqual({
      category: '轴类',
      occurredFrom: '2026-07-01',
      occurredTo: '2026-07-31',
      processName: '数控铣',
    });
  });
});

describe('time feedback evaluation values', () => {
  it('does not invent a percentage when the backend cannot evaluate it', () => {
    expect(formatRate(null)).toBe('-');
    expect(formatRate(0.2)).toBe('20.00%');
    expect(formatMinutes(120)).toBe('120.00');
  });

  it('shows both predicted and actual run/setup values in the ledger', () => {
    const fields = useColumns()?.map((item) => item.field);
    expect(fields).toEqual(
      expect.arrayContaining([
        'predictedRunTotalMinutes',
        'actualRunTotalMinutes',
        'predictedSetupMinutes',
        'actualSetupMinutes',
      ]),
    );
  });
});
