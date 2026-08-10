# 数据库迁移说明

## 1. 迁移资源

工时测算迁移源文件位于 `scripts/sql/estimation`，构建时打包到 `classpath:db/migration`。

为兼容已经执行过早期版本的既有数据库，原迁移文件保存在 `scripts/sql/legacy-migration`，构建时打包到 `classpath:db/legacy-migration`。这些文件只用于让 Flyway 校验既有 `flyway_schema_history`，不属于新工时测算数据库的初始化链路。

## 2. 工时测算迁移清单

| 版本 | 文件 | 内容 |
|---|---|---|
| V100 | `V100__estimation_core.sql` | 创建任务、分析、候选、方案、工序、审核、主数据和历史数据核心表 |
| V101 | `V101__estimation_menu.sql` | 初始化工时测算菜单与权限 |
| V102 | `V102__estimation_pricing_trace.sql` | 增加材料自动计价、费率版本和报价计算快照 |
| V103 | `V103__estimation_admin_permission.sql` | 为系统管理员补齐工时测算权限 |
| V104 | `V104__estimation_version_trace.sql` | 增加任务复制来源和版本追溯 |
| V105 | `V105__estimation_cost_breakdown.sql` | 增加费用分项、工序调整系数和正式未税单价 |
| V106 | `V106__estimation_state_and_history.sql` | 增加分析代次保护、审核撤回和定稿历史沉淀 |
| V107 | `V107__estimation_drawing_features.sql` | 增加报价日期、交期和图纸结构化特征 |
| V108 | `V108__estimation_master_version_uniqueness.sql` | 约束设备费率与材料价格的业务版本唯一性 |
| V109 | `V109__estimation_drawing_revision.sql` | 增加任务和历史零件图纸版次 |
| V110 | `V110__estimation_disable_placeholder_pricing.sql` | 停用早期联调占位费率和报价规则 |
| V111 | `V111__estimation_history_import_source.sql` | 保存并保护成功历史导入的 Excel 来源文件 |
| V112 | `V112__estimation_drawing_preview.sql` | 创建 PDF 逐页受控预览表 |
| V113 | `V113__estimation_time_feedback.sql` | 创建实际工时回填和预测快照表 |
| V114 | `V114__estimation_time_feedback_evaluation.sql` | 初始化工时误差评估菜单和权限 |
| V115 | `V115__default_local_file_storage.sql` | 无有效存储时初始化单实例 LOCAL 文件存储 |
| V116 | `V116__estimation_default_roles.sql` | 初始化五个业务角色、最小权限和原图下载权限 |
| V117 | `V117__estimation_active_uniqueness_and_indexes.sql` | 使用活动记录生成列修正逻辑删除唯一键，并补充常用查询索引 |
| V118 | `V118__estimation_quote_step_coefficients.sql` | 增加工序材料系数、难度系数和变更规则编号 |
| V119 | `V119__estimation_process_confirmation.sql` | 增加独立工艺确认快照、权限菜单及工艺员默认授权 |

当前新基础库迁移范围为 V100 至 V119，共 20 条。已发布迁移视为不可变，后续只允许新增更高版本文件。

## 3. 新基础库

适用条件：目标是新建的专用空库，尚无业务数据和 `flyway_schema_history`。

1. 创建字符集为 `utf8mb4`、排序规则为 `utf8mb4_unicode_ci` 的数据库。
2. 明确选择目标库，执行一次 `scripts/sql/fast_admin_init.sql`。
3. 首次启动只加载工时测算位置：

       SPRING_FLYWAY_LOCATIONS=classpath:db/migration
       FLYWAY_BASELINE_ON_MIGRATE=true
       FLYWAY_BASELINE_VERSION=99

4. Flyway 在已有 fast-admin 基础结构上记录版本 99 基线，然后执行 V100 至当前最高版本。
5. 核对全部记录成功、表与菜单存在后，立即将 `FLYWAY_BASELINE_ON_MIGRATE` 恢复为 `false`。

`scripts/sql/fast_admin_init.sql` 包含基础表重建语句，只允许对经过确认的专用空库执行。不得将它用于升级或修复既有库。

## 4. 已到 V116 的既有库升级

适用条件：目标库的 `flyway_schema_history` 已经包含早期版本和工时测算 V100 至 V116。

运行时配置：

    SPRING_FLYWAY_LOCATIONS=classpath:db/migration,classpath:db/legacy-migration
    FLYWAY_BASELINE_ON_MIGRATE=false
    FLYWAY_BASELINE_VERSION=99

必须保留第二个位置，否则 Flyway 会把数据库已经执行过的迁移判定为本地缺失并拒绝启动。兼容位置的作用是解析历史，不是让新库执行旧业务结构。

升级前必须备份并检查 V117 将约束的有效任务版本、历史零件号与版次、预览页、候选、方案工序、历史工序和实际工时是否存在重复；应用启动后应按 V117、V118、V119 顺序向前执行，不得跳过中间版本。

切换前后核对：

    SELECT installed_rank, version, description, checksum, success, installed_on
    FROM flyway_schema_history
    ORDER BY installed_rank;

- 已有记录数量、版本、描述、校验值和成功状态保持不变；
- 当前最高版本为预期版本；
- 没有 failed、missing 或 checksum mismatch；
- 工时测算表及数据数量未变化。

2026-07-29 隔离实测结果：新基础库以版本 99 baseline 后执行 V100-V119，历史共 21 条、最高 V119、0 失败；既有库夹具以版本 0 baseline、14 条已执行 legacy 和 V100-V116 形成 32 条 V116 历史，再顺序执行 V117-V119，升级后共 35 条、最高 V119、0 失败，readiness 为 `UP`。升级前后用户、角色、文件配置和业务数据计数不变，菜单只增加 V119 预期权限。该结果不替代生产目标库备份、重复数据预检、账号权限与业务冒烟。

同日使用独立临时库执行 `mysql-backup.sh` 与 `mysql-restore.sh` 真实恢复演练：备份后故意删除探针并增加额外表，恢复脚本创建安全快照、删除并重建目标库后导入；恢复前后均为 94 张表、21 条 Flyway 历史、最高 V119、0 失败，探针值一致且额外表不存在，耗时 7 秒。演练库、Compose 网络和临时容器已清理。该演练证明脚本与 MySQL 5.7 备份兼容，不替代生产恢复点和维护账号权限验证。

## 5. 发布流程

每次发布数据库变更必须：

1. 对目标库做可恢复备份并记录校验值；
2. 在隔离 MySQL 5.7.44 从同类基线执行完整迁移；
3. 运行迁移兼容性测试和业务模块测试；
4. 检查最终 JAR 同时包含预期的两个资源目录；
5. 在维护窗口启动单个 API 实例执行迁移；
6. 核对 Flyway 历史、关键表结构和数据量；
7. 完成登录、上传、分析、报价和文件访问冒烟后再恢复流量。

应用启动时迁移失败必须保持发布失败，不允许继续启动旧逻辑写入部分升级的数据库。

## 6. 明确禁止

- 禁止修改、覆盖、删除或改名已经发布的迁移。
- 禁止执行 Flyway `clean`。
- 禁止用 Flyway `repair` 消除 missing 或 checksum mismatch。
- 禁止配置忽略 missing migration。
- 禁止手工更新、删除或补造 `flyway_schema_history`。
- 禁止为了通过启动而提高 baseline 版本跳过真实迁移。
- 禁止在未备份、未核对的非空数据库上自动 baseline。
- 禁止将数据库地址、账号或密码写入迁移文件、仓库配置或文档。

出现校验失败时，先停止发布，判断是应用包错误、迁移文件漂移还是数据库状态异常；修正应用包，或从发布前备份恢复后重新执行。历史表不是故障绕过入口。

## 7. 验证命令

检查打包资源：

    jar tf fast-application/target/fast-application-0.0.1-dev.jar \
      | rg '^BOOT-INF/classes/db/(migration|legacy-migration)/V'

检查仓库迁移是否包含不兼容排序规则或硬编码切库：

    rg -n 'utf8mb4_0900|^(CREATE DATABASE|USE )' scripts/sql/estimation scripts/sql/legacy-migration

运行相关测试：

    mvn -pl fast-application -am test

最终验收以实际 MySQL 5.7.44 迁移、应用健康状态和业务冒烟为准，不能只以 SQL 静态扫描通过作为完成依据。
