# 工时测算功能测试报告

## 1. 报告口径

项目：`machining-time-estimation`
日期：2026-07-29
范围：工时测算后端、管理端页面、MySQL 迁移、PDF/OCR、文件链路、Docker 运行与备份恢复。

本报告区分“已经完成的业务验证”和“同步 fast-admin 上游后必须重跑的回归”。历史构建产物与测试报告只能作为同步前证据，最终交付以当前工作树重新执行的结果为准。

## 2. 已完成的业务验证

| 范围 | 结果 |
|---|---|
| 任务状态机 | 草稿、上传、分析、取消、人工确认、独立工艺确认、提交、撤回、审核、定稿、作废和复制的合法状态与越权拒绝已有服务测试 |
| 异步分析 | 分析代次递增、取消后迟到结果不覆盖、队列拒绝回滚状态、重启恢复未完成任务已有测试 |
| PDF | 文本层提取、页面渲染、预览文件生成、MIME、页码边界、禁缓存和文件清理已有测试 |
| OCR | 默认关闭、本地命令参数、超时、输出大小限制、运行时状态和失败降级已有测试 |
| 历史匹配 | 零件号与版次精确匹配、相似候选、人工指定历史零件、候选图纸受控查看已有测试 |
| 双方案 | 历史复用与差异方案生成、工序编辑、三类工序系数、规则编号、来源和变更理由保存已有测试 |
| 报价计算 | 运行/准结工时、批量分摊、材料/难度/人工调整三系数、费用分项、费率与规则版本、材料价格快照和舍入已有测试 |
| 正式价格保护 | 无有效真实费率或报价规则时明确拒绝计算，不使用早期占位金额 |
| 审核与追溯 | 工艺确认快照、变更失效、提交门槛、撤回、审核、定稿、作废、复制和审核快照已有测试 |
| 实际工时 | 定稿方案逐工序回填、预测快照、误差率、覆盖率和只读评估汇总已有测试 |
| Excel 导入 | 文件大小/行数限制、表头别名、多 Sheet 归并、版次、负值拒绝、来源文件保护已有测试 |
| 文件安全 | 报价图纸、历史图纸、导入源文件的引用保护和独立下载权限已有测试 |
| 响应最小化 | 普通报价详情不返回内部 `drawingFileId`，前端使用 `hasDrawing` 判断可用性；定向后端测试和前端专项测试已通过 |

同步前 `fast-biz-estimation` 的 125 项测试全部通过；管理端 estimation 页面/API 共 4 个测试文件、23 项测试通过，对应 TypeScript 类型检查和生产构建通过。上游同步改变了基础代码和 Maven Reactor，因此已按第 5 节重新验证，结果记录如下。

## 2.1 上游同步后回归结果

| 检查 | 2026-07-29 当前结果 |
|---|---|
| `mvn -B clean verify` | 8 个 Reactor 模块成功；共 247 项测试通过，0 failure、0 error、0 skipped；其中 `fast-system` 16 项、`fast-biz-estimation` 217 项、`fast-ai` 3 项、`fast-application` 11 项 |
| 最终 JAR | 构建成功，大小 221,186,331 字节，SHA-256 为 `a7cbc9d534615cc21d13087641a53bf960f5d337d77895dd809ff15af8dd5a75`；包含 V100-V119 共 20 个 estimation 和 15 个 legacy 迁移，默认迁移目录未混入 V00-V97 |
| 前端单测 | estimation 6 个文件、59 项，系统文件安全契约 3 项；全前端 42 个文件、371 项全部通过 |
| estimation / system-file ESLint、Prettier | 全部通过 |
| 管理端生产构建 | 通过；`dist.zip` 为 2,106,204 字节，SHA-256 为 `43193fb25e07a682e598d95954bc181372f403a3a01ccbd4fbe4b580528321e2` |
| 管理端全仓类型检查 | 未通过；仅报告 fast-admin `b3deddd` 原有 5 个 Flow 页面中的 10 项类型错误，这 5 个文件与上游字节一致，未为通过检查而恢复被上游撤回的改动；estimation 目录未报告类型错误 |
| Compose、备份/恢复脚本、workflow YAML | `sh deploy/test-deploy-scripts.sh`、脚本语法和静态配置检查通过 |
| 隔离 MySQL 5.7.44 | 新基础库 baseline 99 至 V119 共 21 条历史、既有 V116 库顺序升级 V117-V119 后共 35 条历史；两库均最高 V119、0 失败，升级库 health、liveness、readiness 均为 `UP` |
| API Docker 镜像 | 当前工作树镜像构建成功，ID 为 `sha256:7d01d39ce9604b2e373eb40d1b38d286b5dd363bf09b12b2c436805bde89c8ed`；非 root、Tesseract 5.5.0、`chi_sim`、`eng`、`osd` 和连接 V119 库的容器 readiness 检查通过 |
| Web 运行冒烟 | 当前 `dist` 使用项目 Nginx 配置完成首页、SPA 回退与 `/api` readiness 代理，均返回 200/UP；最新 Node/Nginx 基础镜像拉取卡住，因此本轮不宣称正式 `Dockerfile.web` 镜像已构建 |
| 恢复演练 | 数据库真实恢复后 94 张表、21 条历史、最高 V119、0 失败和探针一致，备份后额外表被清除；LOCAL 文件与配置 SHA-256 恢复一致、配置权限为 0600 |

本次最终回归没有连接或修改远端数据库。本机 Docker 隔离环境已完成第 5.3 节两种 MySQL 5.7.44 迁移场景、真实角色工艺确认链路、当前 API 镜像、Actuator、系统文件安全列表、数据库恢复以及 LOCAL 文件/配置恢复验证。该证据不替代生产目标库的发布窗口预检和正式业务数据验收。

## 3. 真实数据与 HTTP 验收记录

在获授权的 MySQL 5.7.44 环境中曾完成以下验证，连接凭据未写入仓库：

- Flyway 已向前执行到 V116，历史中无失败记录。
- 应用整体健康、liveness 和 readiness 返回 `UP`。
- 三份真实 Excel 已通过系统上传和历史导入接口处理。
- 有效历史零件 20,976 条、有效历史工序 121 条，同零件号与版次的有效重复组为 0。
- 31 份 PDF 中，20 份与历史零件建立唯一关联；其余样本在历史表中无对应零件。
- 真实 PDF 完成上传、原文件一致性检查、逐页预览、待人工确认、双方案和缺费率拒绝报价。
- 实际工时回填及预测误差评估 API 完成验证。

这些记录说明核心链路可运行，但不代表任意 PDF 已能直接形成正式报价。正式设备费率、材料价格、工艺规则和业务验收样本仍需业务方提供。

## 4. 权限测试

| 权限 | 验证重点 |
|---|---|
| `estimation:quote:list` | 列表、详情、进度和逐页预览 |
| `estimation:quote:add` | 创建任务、绑定 PDF |
| `estimation:quote:analyze` | 发起、取消和重新分析 |
| `estimation:quote:edit` | 确认识别、候选、工序、费用、选择方案和提交 |
| `estimation:quote:process:confirm` | 工艺员确认当前所选方案；无权限 HTTP 403 与有权限成功调用均已有 MockMvc 测试 |
| `estimation:quote:review` | 审核通过或驳回 |
| `estimation:quote:finalize` | 定稿 |
| `estimation:quote:void` | 作废 |
| `estimation:quote:export` | 导出正式报价 |
| `estimation:quote:drawing:download` | 原 PDF 与候选历史原图下载 |
| `estimation:feedback:edit` | 实际工时回填 |
| `estimation:feedback:evaluate` | 误差评估台账 |
| `estimation:master:manage` | 工序、设备费率、材料价格和报价规则 |
| `estimation:history:manage` | 历史零件、工序、图纸和 Excel 导入 |

V116 的默认角色权限矩阵已做迁移契约测试；V119 默认只向工艺员和系统管理员授予独立工艺确认权限。隔离库临时报价员工艺确认返回 403 且数据库无变化，工艺员确认成功后报价员提交进入 `PENDING_REVIEW`。部署后仍需按正式组织账号复核数据范围，并特别确认基础数据管理员、只读查看者不能下载原图。

## 5. 上游同步后的必跑回归

### 5.1 后端

    mvn -pl fast-biz-estimation -am test
    mvn clean verify

成功标准：

- 所有测试 0 failure、0 error；
- Maven Reactor 只包含当前 fast-admin 基础模块和 `fast-biz-estimation`；
- 可执行 JAR 同时包含 `db/migration` 与 `db/legacy-migration`；
- 工时测算迁移 V100 至 V119 共 20 条且内容未漂移，默认迁移目录不得包含 V00 至 V97。

### 5.2 前端

    cd fast-admin-ui
    pnpm exec vitest run --dom apps/src/views/estimation apps/src/api/estimation
    pnpm -F fast-admin run typecheck
    pnpm -F fast-admin run build

对 `apps/src/api/estimation`、`apps/src/views/estimation` 和系统文件安全契约另行执行 ESLint 与 Prettier。当前标准为 6 个 estimation 测试文件、59 项测试，系统文件契约 3 项，全前端 42 个文件、371 项测试，专项规范检查和生产构建通过；全管理端类型检查不得新增 estimation 或 system/file 错误，上游 Flow 基线错误单独跟踪。

### 5.3 数据库

当前 MySQL 5.7.44 实库证据如下：

1. 新基础库导入 fast-admin 基础脚本后只加载 `classpath:db/migration`，baseline 版本为 99，V100 至 V119 共 20 条 estimation 迁移全部成功；含 baseline 共 21 条历史、最高 V119、0 失败；
2. 模拟既有 V116 库加载 `classpath:db/migration,classpath:db/legacy-migration`，保留 V116 的 32 条历史，只顺序执行 V117、V118、V119；升级后共 35 条、最高 V119、0 失败，用户、角色、文件配置和业务数据计数不变；
3. 升级库 health、liveness、readiness 均为 `UP`；隔离库临时报价员 403、工艺员确认、报价员提交链路通过；
4. V117 活动唯一键、V118 三系数/规则编号和 V119 工艺确认字段、菜单与角色授权均完成结构核对；
5. 全程未使用 `repair`、忽略 missing migration 或手工改写历史。

### 5.4 部署静态检查

    docker compose --env-file deploy/.env.example -f deploy/docker-compose.yml config
    sh -n deploy/mysql-backup.sh
    sh -n deploy/mysql-restore.sh

Compose 解析时需使用非敏感占位值补齐必填环境变量。检查 API 只依赖 Redis 与外部 MySQL，OCR 变量为 `ESTIMATION_OCR_*`，备份单次模式和 UTF-8 字符集参数生效。

## 6. 尚未完成的验收

- 正式材料价格、设备费率、报价规则和生效日期的业务确认。
- 试点零件 Top 5 命中率、工时误差与报价误差阈值。
- 中文扫描工程图标注集上的 OCR 准确率。
- 生产对象存储、多实例上传/预览/下载/删除一致性。
- 目标并发量、响应时间和大文件资源占用压测。
- 安全扫描、渗透测试和故障告警。
- 生产目标库发布窗口的账号权限、重复数据预检、备份恢复点、完整业务冒烟及恢复流量验证。
- 正式 Node/Nginx 基础镜像可用时重建 `Dockerfile.web` 发布镜像；当前生产构建与 Nginx 运行冒烟已通过。

上述事项完成前，系统应定位为“可解释的报价辅助与审核系统”，不能承诺任意图纸无人工参与直接生成正式价格。
