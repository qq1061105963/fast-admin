# 数据库设计

## 1. 范围与约定

数据库使用 MySQL 5.7.44，字符集为 `utf8mb4`，排序规则为 `utf8mb4_unicode_ci`。工时测算业务表统一使用 `biz_est_` 前缀，主键为 fast-admin 现有字符串 ID，审计字段和逻辑删除遵循 `BaseEntity` 约定。

图纸、预览图和 Excel 源文件不写入业务表 BLOB 字段，而是由 `sys_file` 及当前激活的文件存储实现保存；业务表只保存文件 ID。数据库不声明跨模块外键，关联完整性由服务层校验和删除保护保证。

## 2. 领域关系

    biz_est_quote_task
      ├─ biz_est_analysis_snapshot
      ├─ biz_est_drawing_preview
      ├─ biz_est_similar_candidate ── biz_est_history_part
      ├─ biz_est_quote_scheme
      │    └─ biz_est_quote_step
      ├─ biz_est_review_log
      └─ biz_est_time_feedback

    biz_est_history_part
      └─ biz_est_history_step

    biz_est_process
    biz_est_equipment_rate
    biz_est_material_price
    biz_est_pricing_rule

任务是聚合根。分析、候选、方案、审核轨迹和实际工时均通过任务 ID 关联；方案工序通过方案 ID 关联；历史零件与历史工序独立沉淀，供后续任务复用。

## 3. 交易与分析表

| 表名 | 用途 | 关键字段与约束 |
|---|---|---|
| `biz_est_quote_task` | 测算任务与状态 | `task_no` 逻辑唯一；保存零件号、图纸版次、数量、报价类型、图纸文件、分析代次、审核状态、选择方案和最终金额 |
| `biz_est_analysis_snapshot` | 每次图纸分析的原始与标准化结果 | 记录 `task_id`、`file_id`、`analysis_generation`、供应方与版本、置信度、状态和错误 |
| `biz_est_drawing_preview` | PDF 逐页 JPEG 预览 | 同一有效任务、源文件、页码唯一；记录分析代次、预览文件、页数、宽高和大小 |
| `biz_est_similar_candidate` | Top 5 历史候选 | 同一任务的排名逻辑唯一；保存历史零件、分数、理由快照和是否选中 |
| `biz_est_quote_scheme` | 历史复用与差异修正方案 | 保存工时合计、加工及材料费用分项、规则版本、材料价格版本和计算快照 |
| `biz_est_quote_step` | 方案逐工序明细 | 同一方案工序顺序逻辑唯一；分别保存运行/准结工时、费率、版本、调整系数、成本、来源和理由 |
| `biz_est_review_log` | 状态与人工操作轨迹 | 保存动作、前后状态、操作人、意见和必要快照 |
| `biz_est_time_feedback` | 定稿方案实际工时 | 每个定稿任务的每道工序一条有效反馈；保存预测快照、实际值、误差指标、确认人和确认时间 |

## 4. 基础与历史表

| 表名 | 用途 | 关键字段与约束 |
|---|---|---|
| `biz_est_process` | 标准工序 | 工序编码逻辑唯一，保存分类、设备类别、默认设备和启用状态 |
| `biz_est_equipment_rate` | 设备或工种费率 | 有效记录的 `equipment_code + version` 唯一，运行和准结费率分开保存并带有效期 |
| `biz_est_material_price` | 材料未税价格 | 有效记录的 `material_code + version` 唯一，保存形态、规格、单位、密度、供应商和有效期 |
| `biz_est_pricing_rule` | 版本化报价规则 | 有效记录的 `code + version` 唯一，规则参数使用 JSON 快照并保存舍入方式和有效期 |
| `biz_est_history_part` | 历史零件 | 零件号与图纸版次作为业务识别口径；保存来源文件、历史图纸、历史价格和结构化特征 |
| `biz_est_history_step` | 历史逐工序工时 | 同一历史零件工序顺序逻辑唯一，保存运行/准结工时、设备分类和历史未税单价 |

## 5. 文件引用

| 引用字段 | 文件用途 | 删除规则 |
|---|---|---|
| `biz_est_quote_task.drawing_file_id` | 报价任务原 PDF | 任务存在时禁止通用文件接口删除 |
| `biz_est_analysis_snapshot.file_id` | 分析输入来源 | 分析快照存在时保留 |
| `biz_est_drawing_preview.preview_file_id` | 单页 JPEG | 由预览生命周期服务管理，不返回内部 ID 给普通详情响应 |
| `biz_est_history_part.drawing_file_id` | 历史候选图纸 | 仅历史维护权限可关联、替换或移除 |
| `biz_est_history_part.source_file_id` | 成功导入的 Excel 来源 | 成功导入后禁止通用文件接口删除 |

报价原图和候选历史原图需要独立的 `estimation:quote:drawing:download` 权限。普通任务详情只返回 `hasDrawing` 等可用性字段，不暴露内部文件 ID；逐页预览使用受控业务端点。

## 6. 版本与快照

正式金额必须可以复算：

- 任务保存业务版本、来源任务和最终单价/总价。
- 分析快照保存分析供应方、供应方版本、代次、原始结果和标准化结果。
- 工序保存设备费率数值及 `rate_version`，不能只保存费率表 ID。
- 方案保存 `rule_version`、`material_price_version` 和完整 `pricing_snapshot_json`。
- 定稿和审核日志保存当时的方案与费用快照；后续主数据变化不得改写旧报价。
- 实际工时反馈保存定稿时预测工时快照，评估查询不反向修改生产数据。

## 7. 数据完整性

- `quantity` 必须大于 0；运行工时、准结工时、费率和费用不得为负数。
- 同一方案的工序顺序不得重复。
- 同一设备或材料编码的同版本记录不得重复。
- 同一历史零件的来源任务不得重复沉淀。
- 同一任务、源文件和页码只允许一个有效预览。
- 状态转换、任务版本和分析代次由服务层校验，防止并发覆盖。
- 删除任务、图纸、历史导入源或主数据前必须检查业务引用。

MySQL 5.7 会解析但不执行部分 `CHECK` 约束，因此数量、非负值和状态等约束必须同时在 DTO 与服务层强制校验，不能只依赖 DDL。

## 8. 索引原则

- 任务按任务号唯一，按零件号、分析/审核状态和创建时间查询。
- 历史零件按零件号与版次精确匹配，并按类别、材料和启用状态筛选相似候选。
- 分析快照、候选、方案、审核日志和工时反馈均以任务 ID 建索引。
- 文件引用字段建索引，支持删除前快速判定。
- 评估台账只读取已确认反馈，按零件、确认时间和误差条件分页统计。

## 9. 数据保留

- 草稿可按业务规则删除，已定稿或作废记录保留审计历史。
- 正式报价、审核轨迹、计算快照和实际工时反馈不做物理级联删除。
- 成功导入的 Excel 来源文件与导入结果共同保留。
- LOCAL 文件存储只适合单实例；多实例部署使用共享对象存储，并保证数据库记录与对象生命周期一致。

结构变更只能通过新增 Flyway 文件完成，具体规则见 [DATABASE_MIGRATIONS.md](DATABASE_MIGRATIONS.md)。
