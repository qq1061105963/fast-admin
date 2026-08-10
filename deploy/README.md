# 工时测算与加工报价系统部署说明

`deploy/docker-compose.yml` 默认启动 Redis 6、Spring Boot API 和 Web。API 不直接暴露宿主机端口，Web 通过 Nginx 将 `/api/` 转发到 API。MySQL 使用运行时提供的连接信息，Compose 不创建本地数据库。

## 1. 部署前提

- Docker Engine 与 Docker Compose v2 可用。
- 已准备独立的 MySQL 5.7.44 数据库和最小权限业务账号。
- 已明确目标库是“新基础库”还是“迁移历史已到 V116 的既有库”。
- 生产密码只放在权限受限的环境文件或密钥系统中，不提交到仓库。

创建环境文件：

    mkdir -p "$HOME/machining-time-estimation"
    cp deploy/.env.example "$HOME/machining-time-estimation/.env"
    chmod 600 "$HOME/machining-time-estimation/.env"

至少填写数据库连接和 Redis 密码。数据库 URL 必须使用
`jdbc:mysql://IPv4或主机名[:端口]/machining_time_estimation?参数`；省略端口时按 3306 处理，JDBC 查询参数不参与目标比较。当前发布入口不接受多主机、负载均衡或 IPv6 URL。
`MYSQL_BACKUP_HOST`、`MYSQL_BACKUP_PORT` 和 `MYSQL_BACKUP_DATABASE` 必须与 URL 指向同一个目标；`release.sh` 在停止现有服务前使用 Compose 已解析的环境值做硬校验，不一致时立即失败。
`DEPLOY_IMAGE_TAG` 用于手工 Compose 操作，必须是当前构建或准备回滚的完整 40 位 Git SHA；自动发布会用 `GITHUB_SHA` 覆盖它。发布门槛还要求配置可读目标库的 `MYSQL_BACKUP_*`，否则数据库备份、V117 重复数据预检或 Flyway 核验失败后不会继续上线。
`fast_admin_init.sql` 中的 `admin/admin123` 只用于首次本地初始化；`release.sh` 会在停止现有服务前读取其固定密码哈希，未修改默认管理员密码时直接拒绝发布。

## 2. Flyway 位置选择

### 2.1 新基础库

先在专用空库执行 `scripts/sql/fast_admin_init.sql`。该脚本包含基础结构重建语句，禁止对既有业务库执行。

首次启动使用：

    SPRING_FLYWAY_LOCATIONS=classpath:db/migration
    FLYWAY_BASELINE_ON_MIGRATE=true
    FLYWAY_BASELINE_VERSION=99

这样会在 fast-admin 基础结构上创建版本 99 基线，再执行工时测算 V100 至 V119 共 20 条迁移。首次迁移成功后必须立即改回：

    FLYWAY_BASELINE_ON_MIGRATE=false

### 2.2 已迁移到 V116 的既有库

既有库的 `flyway_schema_history` 已记录早期迁移，运行时必须同时加载两个位置：

    SPRING_FLYWAY_LOCATIONS=classpath:db/migration,classpath:db/legacy-migration
    FLYWAY_BASELINE_ON_MIGRATE=false
    FLYWAY_BASELINE_VERSION=99

Compose 当前默认值面向该既有库。旧迁移只用于解析已经存在的历史记录，不应在新库执行。
应用启动后应按顺序向前执行 V117、V118、V119；执行前必须备份并检查 V117 新增的活动记录唯一键是否存在重复数据，不得跳过中间版本。`release.sh` 在停止写入并完成数据库备份后，对 V117 涉及的任务、候选、方案工序、预览、主数据、历史零件/工序和实际工时全部活动唯一键执行硬预检；发现重复或只存在部分工时测算表时拒绝启动 API。新基础库尚无任何工时测算表时安全跳过该预检，由 V100 创建空表。

2026-07-29 已在隔离 MySQL 5.7.44 完成新基础库 V100-V119 和既有 V116 库顺序升级 V117-V119；两库均最高 V119、0 失败，升级库 readiness 为 `UP`，隔离库临时报价员/工艺员的确认与提交权限链路通过。正式发布仍必须对实际目标库执行备份、V117 重复预检、账号/数据范围核验及完整业务冒烟。

无论哪种数据库，都禁止：

- 修改或改名已发布迁移；
- 使用 Flyway `repair` 删除或改写校验历史；
- 忽略 missing migration；
- 手工修改 `flyway_schema_history` 伪造成功；
- 启用 `clean`。

详细规则见 [DATABASE_MIGRATIONS.md](../docs/DATABASE_MIGRATIONS.md)。

## 3. 启动与检查

    export MACHINING_TIME_ESTIMATION_ENV_FILE="$HOME/machining-time-estimation/.env"
    export DEPLOY_IMAGE_TAG="$(git rev-parse HEAD)"
    export DEPLOY_EXPECTED_FLYWAY_VERSION=119
    export DEPLOY_BACKUP_DIR="$HOME/machining-time-estimation/backups"
    sh deploy/release.sh

`release.sh` 会校验镜像标签与当前检出提交一致，然后按固定顺序执行：校验应用与备份连接指向同一数据库、拒绝公开默认管理员密码、停止 Web/API 并备份 LOCAL 文件与运行配置、备份 MySQL、执行 V117 重复数据预检、构建带 Git SHA 标签的 API/Web 镜像、只启动 Redis 与单个 API 完成迁移、核对包含数据库/Redis/磁盘的 readiness、精确核对 Flyway 失败数和最高版本，最后才启动 Web。任一门槛失败时 Web 保持停止，禁止绕过后续检查手工恢复流量。

失败清理只在本轮准备执行 `compose up ... api` 时开启：数据库目标校验、备份、重复预检或构建阶段失败不会额外停止容器；本轮开始启动 API 后若启动、readiness、Flyway、Web 或外部健康检查失败，则停止本轮启动的 API，Web 已进入启动阶段时同时停止 Web。发布入口在此之前已经通过一致性备份流程停止原 Web/API，因此失败清理不会把一个发布前仍在运行的既有容器误判为本轮启动容器。

Web 入口监听 `WEB_HTTP_PORT`。上线前至少检查：

1. Redis、API、Web 均处于健康或运行状态；
2. `/api/actuator/health/readiness` 返回 `UP`；
3. `flyway_schema_history` 最高版本为预期版本且无失败记录；
4. 管理员可登录，工时测算菜单与权限正常；
5. 上传 PDF、逐页预览、分析、保存方案和缺价格拒绝报价链路正常；
6. 文件实际可下载，LOCAL 存储的 `api-data` 卷已持久化。

V115 只在不存在有效激活文件存储时创建 LOCAL 配置，Docker 中目录为 `/app/data`。它适合单 API 实例；多实例生产环境必须改用共享 OSS、S3 等存储并完整验证上传、下载、预览和删除。

V116 创建报价员、工艺员、报价审核员、基础数据管理员和只读查看者五个角色，但不会给现有用户自动分配角色。部署后应按组织边界分配角色并复核数据范围；原图下载权限不得授予基础数据管理员和只读查看者。

V118 为报价工序增加材料系数、难度系数和变更规则编号；V119 增加工艺确认快照及独立 `estimation:quote:process:confirm` 权限，默认只授予工艺员和系统管理员。工艺相关输入变化后原确认失效，报价员重新提交前必须由工艺员确认当前所选方案。

## 4. OCR

OCR 默认关闭，不影响有文本层 PDF 的解析。启用本地 Tesseract 时配置：

    ESTIMATION_OCR_ENABLED=true
    ESTIMATION_OCR_EXECUTABLE=tesseract
    ESTIMATION_OCR_LANGUAGES=chi_sim,eng
    ESTIMATION_OCR_PSM=11
    ESTIMATION_OCR_TIMEOUT=30s

Spring 配置前缀为 `estimation.ocr`。API 镜像已安装 Tesseract、`chi_sim` 和 `eng`，构建时会校验命令与语言包；启用后仍需通过后台 OCR 状态接口和一份中文扫描图纸做应用级准确率验证。

## 5. 查看迁移历史

先在环境文件中填写 `MYSQL_RESTORE_HOST`、`MYSQL_RESTORE_PORT`、`MYSQL_RESTORE_USER` 和 `MYSQL_RESTORE_PASSWORD`，再运行只读客户端：

    docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
      -p machining-time-estimation -f deploy/docker-compose.yml --profile tools \
      run --rm -T mysql-client sh -c \
      'mysql --default-character-set=utf8mb4 --host="$MYSQL_HOST" --port="$MYSQL_PORT" \
      --user="$MYSQL_USER" machining_time_estimation -e \
      "SELECT installed_rank,version,description,success,installed_on FROM flyway_schema_history ORDER BY installed_rank"'

## 6. 升级

升级必须使用同一个有门槛的入口：

    export DEPLOY_IMAGE_TAG="$(git rev-parse HEAD)"
    export DEPLOY_EXPECTED_FLYWAY_VERSION=119
    export DEPLOY_BACKUP_DIR="$HOME/machining-time-estimation/backups"
    sh deploy/release.sh

API 与 Web 镜像都保留完整 Git SHA 标签，工作流不会自动 prune 旧镜像。回退前先确认目标 SHA 镜像仍在本机；如果数据库变更向后兼容，可以设置旧 `DEPLOY_IMAGE_TAG` 后依次只启动 API、完成 readiness/Flyway 核验，再启动 Web。不要重新构建并标记旧 SHA。如果新版本已经执行不兼容数据库变更，必须停写后恢复升级前数据库与 LOCAL 文件备份，并同步回退 API 与 Web 镜像。

## 7. 数据库备份

备份 profile 默认不启动。填写独立的 `MYSQL_BACKUP_*`，备份账号应为只读账号，并能读取目标库全部表、`information_schema.tables`、Flyway 历史以及执行包含 routines、triggers、events 的 `mysqldump`。同一账号还用于发布前 V117 重复数据预检。

周期备份：

    docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
      -p machining-time-estimation -f deploy/docker-compose.yml \
      --profile backup up -d mysql-backup

`mysql-backup` 默认每 24 小时生成一次 gzip 压缩备份并保留 30 天，文件保存到 `mysql-backups` 卷。脚本使用 077 umask，明文临时文件会在成功、失败或进程退出时清理，最终压缩文件权限为 0600。需要发布前只执行一次时：

    DB_BACKUP_ONCE=true docker compose \
      --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
      -p machining-time-estimation -f deploy/docker-compose.yml \
      --profile backup run --rm mysql-backup

查看备份：

    docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
      -p machining-time-estimation -f deploy/docker-compose.yml \
      --profile backup exec mysql-backup ls -lh /backups

## 8. 恢复

恢复仅允许用于已核对的专用目标库。脚本会先生成恢复前安全备份，然后删除并以 `utf8mb4/utf8mb4_unicode_ci` 重建目标库，确保备份之后新增的表不会残留。维护账号必须具备目标库的备份、删除、创建和恢复权限，三个确认值必须逐字匹配：

    MACHINING_TIME_ESTIMATION_ENV_FILE="$HOME/machining-time-estimation/.env" \
    RESTORE_DATABASE=machining_time_estimation \
    RESTORE_CONFIRM=machining_time_estimation-YYYYMMDD-HHMMSS.sql.gz \
    RESTORE_DATABASE_CONFIRM=machining_time_estimation \
    RESTORE_DROP_CONFIRM=DROP_AND_RECREATE_machining_time_estimation \
    sh deploy/mysql-restore.sh machining_time_estimation-YYYYMMDD-HHMMSS.sql.gz

脚本会校验 gzip、数据库标识和目标库，计算校验值，停止 Web/API 和周期备份，创建恢复前安全快照，精确重建并导入目标库，最后核对表数量与 Flyway 历史。无论成功还是失败，Web 和 API 都保持停止，不会在业务冒烟前自动恢复外部流量。

恢复成功后按顺序人工执行：

    docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
      -p machining-time-estimation -f deploy/docker-compose.yml up -d redis api
    docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
      -p machining-time-estimation -f deploy/docker-compose.yml \
      exec -T api curl -fsS http://127.0.0.1:8080/actuator/health/readiness

完成登录、迁移版本、PDF 上传/下载、预览和缺价格拒绝报价等业务冒烟后，才允许人工启动 Web：

    docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
      -p machining-time-estimation -f deploy/docker-compose.yml up -d web

只有目标库已损坏、无法生成安全快照，并且已经保存其他恢复点且获得明确批准时，才允许使用 `RESTORE_SKIP_SAFETY_BACKUP=true`。恢复演练应在隔离环境完成并记录校验值、耗时和抽查结果。

2026-07-29 已完成一次 MySQL 5.7.44 隔离恢复演练：恢复前后均为 94 张表、21 条 Flyway 历史、最高 V119、0 失败和相同探针值，备份后故意增加的额外表在删库重建后未残留；备份 SHA-256 为 `8dc0ba1ee0b6ef7ce10a02ab1c72a49fc0784f6809eba6d7ee983e8ad8af2097`，恢复耗时 7 秒。该值只标识本次临时恢复点，生产每次备份必须重新记录校验值。

## 9. LOCAL 文件与运行密钥备份

数据库备份不包含 `api-data` 卷和宿主机环境文件。单实例 LOCAL 部署必须另行执行应用备份；脚本会先停止 Web/API，分别生成 LOCAL 文件压缩包和运行环境文件副本，两者权限均为 0600，完成后保持服务停止：

    mkdir -p "$HOME/machining-time-estimation/backups"
    chmod 700 "$HOME/machining-time-estimation/backups"
    MACHINING_TIME_ESTIMATION_ENV_FILE="$HOME/machining-time-estimation/.env" \
      sh deploy/application-backup.sh "$HOME/machining-time-estimation/backups"

环境文件副本含数据库、Redis 等明文密钥，只能进入加密且离机的备份介质，不能提交仓库。`api-logs` 不属于业务恢复点；如需留存，应接入独立日志归档系统。

恢复应用文件和运行密钥前，必须提供两个精确文件名确认。脚本先停止 Web/API，并默认在源数据旁再生成一份恢复前安全快照，然后清空并恢复 `api-data`、以 0600 恢复环境文件，最后保持服务停止：

    MACHINING_TIME_ESTIMATION_ENV_FILE="$HOME/machining-time-estimation/.env" \
    RESTORE_APPLICATION_CONFIRM=machining-time-estimation-application-data-YYYYMMDD-HHMMSS.tar.gz \
    RESTORE_CONFIG_CONFIRM=machining-time-estimation-application-config-YYYYMMDD-HHMMSS.env \
      sh deploy/application-restore.sh \
      /secure/backups/machining-time-estimation-application-data-YYYYMMDD-HHMMSS.tar.gz \
      /secure/backups/machining-time-estimation-application-config-YYYYMMDD-HHMMSS.env

只有当前 LOCAL 数据无法读取、已有其他恢复点且获得明确批准时，才允许设置 `RESTORE_SKIP_APPLICATION_SAFETY_BACKUP=true`。恢复后先启动 Redis/API，验证 readiness、原 PDF、逐页预览、下载和删除，再人工启动 Web。

2026-07-29 已在独立 Compose 卷和临时配置副本上完成恢复演练：先备份，再分别替换文件和清空合法 `.env`，恢复后文件与配置 SHA-256 均回到备份前值，配置权限为 `0600`，耗时 2 秒；另一次非法 `.env` 演练在创建恢复前安全快照时失败，脚本在清空数据卷前停止。演练卷、网络和容器已清理。

这对脚本只覆盖当前 Compose 的单实例 LOCAL 存储。切换 OSS、S3 或其他共享存储后，必须停用该数据卷流程，改用供应商的版本控制、对象锁、跨区域复制和恢复演练；数据库中的存储配置仍随 MySQL 备份保存，供应商密钥还必须进入独立密钥系统备份。

## 10. 卷与日志

| 数据卷 | 内容 |
|---|---|
| `redis-data` | Redis AOF |
| `api-data` | LOCAL 文件存储目录 |
| `api-logs` | API 日志 |
| `mysql-backups` | 数据库压缩备份 |

生产环境还应纳入磁盘容量、备份失败、API 健康状态和 OCR 运行时状态告警。
