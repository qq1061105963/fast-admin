# fast-admin — jlqj_b 重构目标工程(Claude 上下文)

> 本工程是老项目 jlqj_b(计量器具管理)重构的**目标后端+前端**。业务梳理与迁移设计在 `D:\Project\jlqj_b\doc\`(以那边为准),本文件只讲本工程的开发约定。

## 技术栈
JDK25 + Spring Boot 3.5.11 + MyBatis-Plus(+Join)+ Sa-Token + Redis + Quartz;多模块:fast-framework / fast-system / fast-biz-simple(业务模板)/ fast-application(启动)/ fast-admin-ui(Vue 前端)。主键 KSUID,密码 jBCrypt,逻辑删除 is_deleted。

## 业务模块代码范式(仿 fast-biz-simple/demo)
一个模块 6 件套(见 `fast-biz-simple/.../cc/oofo/biz/org/` 样板 biz_org):
- `entity/X.java` extends `BaseEntity<X>`,`@TableName`;驼峰字段自动映射下划线列(map-underscore 已开)。
- `entity/dto/XSaveDto.java` 保存入参;`entity/query/XQuery.java` extends `BaseQuery<X>`,字段加 `@QueryField(operator=Operator.LIKE/EQ/...)` 自动拼条件,分页参数 `page`/`pageSize`。
- `mapper/XMapper.java` extends framework `BaseMapper<X>`,`@Mapper`。
- `service/XService.java` extends `BaseService<X>`,`@Service @Transactional`,page/list/add/update/del。
- `controller/XController.java` `@RestController` `@RequestMapping("/biz/x")`,返回 `Rs.ok(...)`。
- 新业务直接复制 demo 包重命名;放在 fast-biz-simple(已是 fast-application 依赖,自动扫描)。

## 本地运行(连 jlqj_b 的 btqjxt)
- 配置已改:`application-database.yml`→ btqjxt;`application-redis.yml`→ 远程 152.136.110.224:6379 **db5(协作时各人用不同 db,如 db6)**,密码见配置。
- 构建:`export JAVA_HOME=/d/Java/jdk-25; export PATH="$JAVA_HOME/bin:/e/Maven/3.6.3/bin:$PATH"; mvn -DskipTests install`
- 启动:`mvn -pl fast-application spring-boot:run`(Tomcat 8080)。
- 登录:`POST /auth/login {username,password}`(不校验验证码),token 放 **Authorization** 头。种子管理员 yuxuan;密码可用 jBCrypt 重置(`java -cp <maven仓>/org/mindrot/jbcrypt/0.4/jbcrypt-0.4.jar Gen.java`)。
- 验证样板:`GET /biz/org?page=1&pageSize=3&name=蒙牛`(详见 jlqj_b/doc/migration-design/C1-样板模块跑通结果.md)。

## 约定
- 配置文件含密钥/口令,**勿推公开仓库**;协作用 git bundle 私下传。
- 老项目的 ssoLogin 后门、明文密钥、passbase 明文等**一律不带入**;SSO 用 StpUtil.login 重做、对外凭证用 ext_passbase。
