/** 关系类型(对应 biz_org_relation.rel_type) */
export const REL_TYPE_OPTIONS = [
  { color: 'processing', label: '检定机构', value: 'instit' },
  { color: 'warning', label: '监管单位', value: 'govern' },
  { color: 'success', label: '两者', value: 'both' },
];

export function relTypeTag(v?: string) {
  return REL_TYPE_OPTIONS.find((o) => o.value === v);
}
