# 工时测算与加工报价系统

基于 [fast-admin](https://github.com/SirYuxuan/fast-admin) 的机械零件工时测算与加工报价后台。项目目录名为 `machining-time-estimation`，上游仓库保留为 `upstream`，业务提交不得直接推送到上游。

## 当前能力

- 复用系统文件服务上传、保存和下载 PDF 工程图。
- 提取 PDF 文本并生成逐页 JPEG 预览；可选调用本地 Tesseract OCR。
- 识别零件号、图纸版次、材料、尺寸、公差、粗糙度、表面处理和结构特征，低置信度结果进入人工确认。
- 按零件号和版次精确匹配历史零件，或返回 Top 5 相似候选。
- 生成历史复用、差异修正两套工艺方案，分别保存运行/准结工时、材料/难度/人工调整系数和变更规则编号。
- 根据有效设备费率、材料价格和报价规则计算未税加工费，保存完整版本与计算快照。
- 支持独立工艺确认，并在确认后提交、撤回、审核、定稿、作废、复制、导出和实际工时回填。
- 支持历史 Excel 导入、历史图纸维护和预测误差评估台账。

正式报价依赖经业务确认并启用的设备费率、材料价格、报价规则和工艺数据。只有 PDF、没有批量和有效价格数据时，系统只能给出识别与工时建议，不能生成可靠的正式金额。

详细业务范围见 [需求文档](需求文档.md)，设计与运维资料位于 [docs](docs/)。

## 技术栈

| 层次 | 选型 |
|---|---|
| 后端 | JDK 25、Spring Boot 4.1、MyBatis-Plus、Sa-Token |
| 数据库 | MySQL 5.7.44，字符集 `utf8mb4`，排序规则 `utf8mb4_unicode_ci` |
| 数据迁移 | Flyway，工时测算版本 V100 至 V119，共 20 条 |
| 文件与 PDF | fast-admin 文件服务、Apache PDFBox 3.0.5 |
| OCR | 本地 Tesseract CLI，可关闭、可替换 |
| 前端 | Vue 3、Vben Admin 5、Ant Design Vue、VXE Table |
| 运行依赖 | Redis 6 |

## 模块

| 模块 | 说明 |
|---|---|
| `fast-framework` | 通用实体、服务、异常、响应、审计和工具 |
| `fast-system` | 用户、角色、菜单、权限、文件和日志 |
| `fast-biz-simple` | fast-admin 示例业务模块 |
| `fast-biz-estimation` | 图纸分析、历史匹配、工艺方案、报价和工时反馈 |
| `fast-ai` | 可选 AI 能力基础；正式报价不依赖自由文本直接出价 |
| `fast-flow` | 可选工作流基础 |
| `fast-application` | 启动入口、配置和 Flyway 资源打包 |
| `fast-admin-ui` | 管理后台及 `estimation` 页面 |

根 Maven Reactor 只包含上表中的 Java 模块，不包含仓库中未接入构建的旧目录。

## 本地启动

前置条件：JDK 25、Maven 3.9+、MySQL 5.7.44、Redis 6、Node.js 与 pnpm。

数据库连接必须通过运行时环境变量注入，仓库不保存真实地址、账号或密码。

新建独立空库后：

    mysql -h HOST -u USER -p machining_time_estimation < scripts/sql/fast_admin_init.sql
    export SPRING_DATASOURCE_URL='jdbc:mysql://HOST:3306/machining_time_estimation?...'
    export SPRING_DATASOURCE_USERNAME='...'
    export SPRING_DATASOURCE_PASSWORD='...'
    export FLYWAY_BASELINE_ON_MIGRATE=true
    export FLYWAY_BASELINE_VERSION=99
    export SPRING_FLYWAY_LOCATIONS=classpath:db/migration
    mvn -pl fast-application -am spring-boot:run

`scripts/sql/fast_admin_init.sql` 只允许对专用空库执行。首次迁移成功后立即将 `FLYWAY_BASELINE_ON_MIGRATE` 恢复为 `false`。

已经迁移到 V116、且历史表中包含旧版本记录的既有库升级到当前 V119 时，必须使用以下位置，并顺序执行 V117、V118、V119：

    SPRING_FLYWAY_LOCATIONS=classpath:db/migration,classpath:db/legacy-migration

两类数据库的完整规则见 [数据库迁移说明](docs/DATABASE_MIGRATIONS.md)。禁止用 Flyway `repair`、忽略 missing migration 或手工修改 `flyway_schema_history` 来绕过校验。

后端启动后：

- API 文档：`http://localhost:8080/doc.html`
- 健康检查：`http://localhost:8080/actuator/health`

前端启动：

    cd fast-admin-ui
    pnpm install
    pnpm dev:antd

## OCR

配置前缀为 `estimation.ocr`，环境变量统一使用 `ESTIMATION_OCR_*`：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `ESTIMATION_OCR_ENABLED` | `false` | 是否启用本地 OCR |
| `ESTIMATION_OCR_EXECUTABLE` | `tesseract` | 可执行文件 |
| `ESTIMATION_OCR_LANGUAGES` | `chi_sim,eng` | 语言列表 |
| `ESTIMATION_OCR_PSM` | `11` | 页面分割模式 |
| `ESTIMATION_OCR_TIMEOUT` | `30s` | 单页超时 |

关闭 OCR 时，有文本层的 PDF 仍可解析；扫描件会进入人工确认。生产环境启用中文 OCR 前必须安装并验证中文语言数据。

## 测试

    mvn -pl fast-biz-estimation -am test
    mvn -B clean verify
    cd fast-admin-ui
    pnpm exec vitest run --dom apps/src/views/estimation apps/src/api/estimation
    pnpm -F fast-admin run typecheck
    pnpm -F fast-admin run build

前端全仓检查可能包含 fast-admin 上游页面的既有问题；工时测算目录仍应单独执行 ESLint 与 Prettier，有样式块改动时再执行 Stylelint。

## Docker

Compose 默认启动 Redis、API 和 Web，数据库使用运行时配置的远端 MySQL，不创建本地 MySQL：

    cp deploy/.env.example /安全目录/machining-time-estimation.env
    export MACHINING_TIME_ESTIMATION_ENV_FILE=/安全目录/machining-time-estimation.env
    export DEPLOY_IMAGE_TAG="$(git rev-parse HEAD)"
    export DEPLOY_EXPECTED_FLYWAY_VERSION=119
    export DEPLOY_BACKUP_DIR=/安全目录/machining-time-estimation-backups
    sh deploy/release.sh

部署、备份和恢复步骤见 [部署说明](deploy/README.md)。

## 上游同步

    git fetch upstream
    git merge upstream/main

上游可能改写历史。同步前先核对 `upstream/main` 的变化并保留本地未提交工作；不要把业务提交推送到 `upstream`。
