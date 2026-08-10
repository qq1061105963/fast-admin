# 工时测算与加工报价系统设计

## 1. 设计目标

系统在 fast-admin 管理后台上增加一条可解释、可审核、可复现的机械零件报价链路：

    上传 PDF
      → 文本提取/逐页预览/OCR
      → 人工确认图纸特征
      → 历史精确匹配或相似候选
      → 双工艺方案
      → 工时与费用计算
      → 工艺确认
      → 报价审核、定稿
      → 实际工时反馈与误差评估

模型或 OCR 只提供分析输入，不能绕过主数据、定价规则和人工审核直接形成正式金额。

## 2. 总体架构

| 层次 | 组件 | 职责 |
|---|---|---|
| 管理端 | `fast-admin-ui/apps/src/views/estimation` | 任务列表、分析工作区、基础数据、历史数据和评估台账 |
| API | `QuoteController`、`MasterDataController`、`TimeFeedbackEvaluationController` | 参数接收、权限、统一响应和操作日志 |
| 领域服务 | `fast-biz-estimation` 的 service/analysis | 状态机、分析、匹配、方案、定价、导入、文件保护和评估 |
| 基础能力 | `fast-system`、`fast-framework` | 用户、角色、菜单、文件、审计、异常和分页 |
| 数据 | MySQL、Flyway | 任务、快照、主数据、历史样本、审核和反馈 |
| 缓存/会话 | Redis 6 | Sa-Token 会话及 fast-admin 运行依赖 |
| 文件 | LOCAL/OSS/S3/FTP/SFTP | PDF、预览图与 Excel 来源文件 |
| 可选分析 | PDFBox、Tesseract CLI | PDF 文本、页面渲染和本地 OCR |

根 Maven Reactor 保留 fast-admin 基础模块、`fast-biz-estimation` 和启动模块。业务逻辑集中在 estimation 模块，不散落到系统模块；系统模块只补充可复用的流式上传、引用检查和文件访问能力。

## 3. 前端设计

### 3.1 页面复用

- 主列表与基础数据页面复用 `Page + useVbenVxeGrid`。
- 上传复用现有 `uploadFile` 与 Ant Design Vue `Upload`。
- 详情工作区复用 Tabs、Descriptions、Table、Tag、Timeline、Alert、Modal。
- 权限使用现有 access 指令和按钮封装，前端隐藏不能替代后端校验。
- estimation API 与页面目录保持 fast-admin 现有命名、请求和表格风格。

### 3.2 页面结构

- 测算报价：查询、分页、新建、分析、审核和正式报价操作。
- 任务工作区：左侧 PDF 逐页预览，右侧基础识别、相似候选、方案比较、工时、报价和审核记录。
- 工序库、设备费率、材料价格、报价规则：统一基础数据 CRUD。
- 历史零件：Excel 导入、零件/工序维护和图纸关联。
- 工时评估：已确认实际工时样本列表与聚合指标。

普通详情仅返回页面需要的安全 DTO。内部图纸文件 ID 不进入响应，页面使用 `hasDrawing` 决定是否展示受控入口。

## 4. 后端设计

### 4.1 控制器边界

`/estimation/quote`：

- 任务列表、详情、创建、更新和删除草稿；
- 图纸绑定、预览与原图下载；
- 分析、取消、进度和 OCR 状态；
- 识别确认、候选选择和人工指定历史零件；
- 方案工序、费用、计算、方案选择和独立工艺确认；
- 提交、撤回、审核、定稿、作废、复制和导出；
- 实际工时回填。

`/estimation/master`：

- 标准工序、设备费率、材料价格和报价规则；
- 历史零件、历史工序、历史图纸和 Excel 导入。

`/estimation/evaluation/time-feedback`：

- 已确认实际工时样本分页；
- 误差、覆盖率等汇总指标。

### 4.2 领域服务

- `QuoteService` 是任务、方案和状态机的主要业务入口。
- `QuoteAnalysisService` 协调 PDF 分析、预览、历史匹配和异步落库。
- `PricingService` 只接受明确输入和生效版本，输出费用明细与快照。
- `MasterDataService` 维护版本化基础数据。
- `HistoryImportService` 流式解析 Excel 并在事务中写入历史样本。
- `HistoryDrawingService` 管理历史图纸关联与受控访问。
- `DrawingPreviewService` 管理 PDF 页面渲染及预览文件生命周期。
- `TimeFeedbackService` 保存定稿方案实际工时和预测快照。
- `TimeFeedbackEvaluationService` 只读汇总评估数据。
- `EstimationFileReferenceChecker` 阻止通用文件接口删除业务引用文件。

## 5. 分析与并发

每次发起分析：

1. 校验任务、PDF 和权限；
2. 将任务标记为 `ANALYZING` 并递增 `analysis_generation`；
3. 在线程池执行文本提取、页面预览、可选 OCR、字段标准化和历史匹配；
4. 保存分析快照、候选和双方案；
5. 落库前再次确认任务仍处于分析中且代次未变化；
6. 关键字段不足时进入 `NEED_CONFIRM`，否则进入 `ANALYZED`。

取消分析也递增代次。迟到结果只记录取消状态，不得覆盖当前任务。线程池拒绝任务时回滚分析状态并返回“任务繁忙”，应用重启时恢复可恢复的分析任务。

## 6. 报价计算

单道工序：

    运行费用 = 运行工时 / 60 × 运行费率
    准结分摊 = 准结工时 / 60 × 准结费率 / 数量
    工序费用 = (运行费用 + 准结分摊) × 材料系数 × 难度系数 × 人工调整系数

汇总顺序：

    基础工序费 = 工序费用合计 × 加工系数
    未税加工费 = 基础工序费 + 外协费 + 工装分摊 + 检验费
    报价基础 = 未税加工费 + 可选材料成本 + 其他费用
    风险费 = 报价基础 × 风险率
    管理费 = (报价基础 + 风险费) × 管理率
    利润 = (报价基础 + 风险费 + 管理费) × 利润率
    未税总价 = max(以上合计, 最低收费)
    未税单价 = 未税总价 / 数量

公式参数、舍入方式和有效期来自版本化报价规则。计算同时固化工序费率、三类工序系数、变更规则编号、材料价格、报价规则版本与输入快照；数量、工序或费用变化后清空旧计算结果及工艺确认，必须重新计算并确认。

## 7. 文件与 OCR

- 原 PDF、预览 JPEG 和 Excel 由 fast-admin 文件服务保存。
- 任务和历史数据只保存文件 ID，下载通过业务端点执行二次权限与引用校验；通用文件列表和下载端点排除受保护的工时测算 `bizType`，不能绕过业务权限。
- 原 PDF 使用独立下载权限；预览只提供当前任务的指定页。
- 响应设置正确 MIME、`no-store` 和 `nosniff`。
- Tesseract 使用参数列表启动，页面图像从标准输入传入，不拼接 shell 命令或临时路径。
- 配置前缀为 `estimation.ocr`，环境变量统一为 `ESTIMATION_OCR_*`。
- OCR 默认关闭；没有文本层或 OCR 失败时转人工确认，不伪造识别值。

## 8. 权限与审计

端点按查询、创建、分析、编辑、工艺确认、报价审核、定稿、作废、导出、原图、反馈、评估、主数据和历史数据拆分权限。V116 初始化五个最小业务角色但不自动分配用户；V119 新增 `estimation:quote:process:confirm`，默认只授予工艺员和系统管理员。当前选中方案未完成工艺确认或确认快照已失效时，后端拒绝提交报价审核。

以下操作记录业务审核轨迹或系统操作日志：

- 图纸上传、替换、分析、取消和识别确认；
- 候选选择、工序和费用修改、方案选择与工艺确认；
- 提交、撤回、审核、定稿、作废和复制；
- 主数据、历史工序、图纸和 Excel 导入；
- 实际工时保存和确认。

## 9. 数据迁移

- 新基础库：只加载 `classpath:db/migration`，首次以版本 99 baseline 后执行 V100-V119 共 20 条迁移。
- 已迁移到 V116 的既有库：加载 `classpath:db/migration,classpath:db/legacy-migration`，保留并校验已有历史，再按顺序向前执行 V117、V118、V119。
- 隔离 MySQL 5.7.44 已完成新基础库 V100-V119 和既有 V116 库顺序升级 V117-V119；两种场景均最高 V119、0 失败，升级后健康检查为 `UP`。生产上线仍需核验目标库备份、重复数据、账号与业务冒烟。
- 禁止 `repair`、忽略 missing migration、修改已发布 SQL 或手工改写历史。

具体步骤见 [DATABASE_MIGRATIONS.md](DATABASE_MIGRATIONS.md)。

## 10. 部署

Compose 运行 Redis、API 与 Web，数据库为外部 MySQL。Web 是唯一宿主机入口，API 通过内部网络访问。LOCAL 文件使用 `api-data` 持久卷，多 API 实例必须改为共享对象存储。

发布顺序：备份数据库、构建镜像、单实例迁移、检查 Flyway、健康检查、业务冒烟、恢复流量。迁移或业务冒烟失败时停止发布。

## 11. 可扩展点

`DrawingAnalysisProvider` 和 `DrawingOcrProvider` 是明确替换边界，可在不改变状态机和报价规则的前提下接入内网 OCR 或图纸分析引擎。任何新模型输出仍需落为结构化特征、来源、版本、置信度和证据，并经过人工确认。

ERP、MES、PLM、CAD 解析、数控程序和自动下单不在当前阶段，不提前为这些未确定需求增加接口或表。
