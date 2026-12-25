# generatorConfig.xml 配置指南

> 本文档是生成配置的**详细操作参考**：逐项说明配置参数含义、配置方法、适用场景与示例，供编写或评审 `generatorConfig.xml` 时查阅。需求/设计阶段快速了解配置可生成的能力全貌，先读[《generatorConfig.xml 配置能力概要》](generator-config-overview.md)；对外能力契约见[《生成器权威说明》](generator-authoritative-spec.md)。

AI 验收/测试所需的数据库、浏览器和 API 地址及用户名、密码/token 统一且仅从 `D:\java\achievable_connection_information.yml` 读取；文件缺项时停止相关验收并沟通，不得回退读取其他本机配置。本文描述的 `generatorConfig.xml`、properties/YAML 和 JDBC 属性仅属于生成器实际运行配置，不是 AI 验收凭据的其他读取入口。

## 受管 CAS 输出（已删除）

受管 CAS 写契约生成能力已随敏感词精简重构（`sensitive-simplification-task.md` G02）整体删除：`enableCasWriteContract` 表属性、`updateByPrimaryKey(Selective)Cas` 方法、`META-INF\vgosoft\write-contracts\<moduleKeyword>.xml` 契约文件、`CasWriteContractGeneratedFile`/`CasWriteGenerationValidator`/`CasWriteMethodGenerator`/`CasWriteElement`/`CasWriteElementGenerator` 及 `checkCasAttributeLiterals` 预检全部移除；乐观锁改由基础包 MyBatis-Plus `@Version` + `OptimisticLockerInnerInterceptor` 承担。旧配置中含 `enableCasWriteContract` 属性的 `generatorConfig.xml` 将在 DTD 校验期失败，须删除该属性后再生成。

## 显式 Service 入口停用（1.8.0）

使用当前 `1_8_0` DTD，在 `generateService` 的原有 `property*` 之后、统计配置之前添加 `disabledMethod*`：

```xml
<generateService generate="true" generateUnitTest="true">
    <property name="entityEvent" value="PRE_UPDATE"/>
    <disabledMethod signature="deleteByPrimaryKey(java.lang.String)"
                    reason="规则版本只能通过 advance 推进"/>
    <disabledMethod signature="insert(com.vgosoft.sensitive.entity.SensitiveRuleRevision)"
                    reason="规则版本只能通过 advance 推进"/>
    <disabledMethod signature="updateBatchByPrimaryKey(java.util.List)"
                    reason="规则版本只能通过 advance 推进"/>
    <disabledMethod signature="incrementRevisionByPrimaryKey(java.lang.String)"
                    reason="规则版本只能通过 advance 推进"
                    internalMethod="incrementRevisionInternal"/>
</generateService>
```

| 属性 | 约束与语义 |
|---|---|
| `signature` | 必填，方法名与**准确全限定、擦除后的参数类型**，不含参数名或任何空格；数组用 `[]`，集合用 `java.util.List` 而不是泛型。短类名、错误重载、未知、重复、歧义及不可覆盖方法显式失败，不做猜测或宽松匹配。 |
| `reason` | 必填且非空白，原样进入异常与生成测试映射；字符串中的引号、反斜杠及换行按 Java 字符串转义。 |
| `internalMethod` | 可选，合法 Java 标识符且不能与公开、受保护继承方法或本地生成方法同名。本地生成方法原样复制既有方法体；没有本地生成体时，仅对真实可调用的具体父类公开实例方法生成 `protected` 的 `return super.原方法(参数);` 委托（void 不带 return）。抽象覆盖、仅接口声明/默认实现及 final/static/方法级泛型入口不支持内部原语，明确失败；不以空方法体猜测可调用性，不暴露到接口，不自动创建其他旁路。 |

**输出与使用：** 停用入口生成 public、非 final 的 `@Override`，唯一执行语句为 `throw new com.vgosoft.core.exception.VgoServiceEntryDisabledException(signature, reason)`；不保留原有事务、缓存、敏感写或事件等方法注解。内部复制只保留原签名与方法体，设为 protected 并清除全部方法注解，包括 `@Override`、缓存、事务和事件拦截注解；不改变原类的 private final Mapper 字段。上例内部递增保留原 `return mapper.incrementRevisionByPrimaryKey(id);` 原语，业务扩展的 `advance` 可在明确事务和业务门禁中调用 `super.incrementRevisionInternal(id)`，事务、缓存及事件编排由业务入口显式负责。业务扩展依然按原覆盖保护规则接管，禁止手改 codegen Java/XML；非 final 是为了允许业务重写，不代表允许绕过验收。

继承原语示例：为继承的 `insert(完整实体类型)` 配置 `internalMethod="insertInternal"`，生成 `protected ServiceResult<实体> insertInternal(实体 arg0) { return super.insert(arg0); }`。签名解析按 Java 类方法优先和最近覆盖优先处理，接口抽象声明不得遮蔽具体祖先类方法，最近的抽象类覆盖也不得回退到更远的具体实现。该委托**依赖实际父实现**，不改写基础持久化行为；若父实现内部调用其他虚方法，仍会动态分派到其他停用覆盖或业务重写，不能承诺绕过所有停用入口。业务必须验收实际父实现调用链、返回/失败、事务、缓存、事件及所依赖入口。

**测试与失败门禁：** 显式停用要求生成 Service 接口及实现；沿用 `generateUnitTest` 配置，不强制打开原本关闭的测试生成。开启时生成 `protected Map<String,String> disabledServiceEntries()`，返回全部精确签名及原因。基类已有 CRUD/SQL-builder/相应 BLOB 用例通过共用 helper 验证，其余入口补充 `assertDisabledServiceEntry(signature, () -> serviceImplUnderTest.method(...))` 测试；对象仍为真实业务 Service，不是拒绝专用替身。关闭时不生成映射/补充测试，也不要求不存在的测试产物，但公开拒绝、内部原语及接口的插件后校验仍执行，业务接管后的测试由消费项目负责。补充参数支持实际实体、Example、非空字符串、整数/长整数/布尔、BigDecimal、Date、ComSelSqlParameter 及有界单元素 List/Collection/Set；不能可靠构造有效参数时明确失败，不以 null 伪造通过。方法级泛型、final/static/非 public 入口不在当前可覆盖范围。

运行依赖必须提供基础 `VgoServiceEntryDisabledException` 及 `vgosoft-test` 的 `disabledServiceEntries/assertDisabledServiceEntry` 契约；helper 校验精确异常类型、operation、reason、FAIL 以及无 Mapper 交互。基类覆盖清单与生成侧补充测试清单须同步维护；仅生成映射不代表实际业务 Service 已通过测试。最后一个 context 附加文件回调之后统一校验接口继承/签名、拒绝体、protected 原语及测试契约；插件删除、否决、重新开放、增加拒绝方法注解或更改测试对象均失败。

**兼容边界：** 未配置时沿用原生成条件、接口、Service、测试输出，不自动停用任何方法。配置只关闭 Service 路径，不改变 SQL 方言和 Mapper 许可。

**实现与验证入口：** 配置解析归 `DisabledServiceMethodConfiguration`/Parser，`ServiceMethods` 共用完整签名与继承泛型解析，`DisabledServiceEntriesElement` 沿既有 elements 装配，`DisabledServiceEntries` 的有效策略供服务、测试和最终校验共用。正式回归：

```powershell
mvn -q -o -pl mybatis-generator-core "-Denforcer.skip=true" "-Dtest=DisabledServiceEntryGenerationTest" test
```

可由获准的交付方复用既有 `CasConsumerBaselineTest` 做 Sensitive revision **离线捕获**：`-Dsc03.disabled=true` 保留消费配置中的显式停用；不传该参数时移除停用子项以保留旧兼容基线。该既有 fixture 使用提交 DDL 构造 JDBC 元数据替身，剔除连接和驱动配置，重定向到 `target`，`generate(..., false)` 不走业务写盘器；可设置 `-Dsc03.baseline.name=service-entry-disabled`。它不是业务 Maven 生成入口，不需远程数据库、不安装工件，也不能替代业务扩展测试或真实宿主验收。执行捕获、供应工件与业务再生成分别需要授权。

**独立离线驱动的隔离 API：** 配置只保留目标表，移除远端连接/驱动/外部 properties，并替换为已获准的本地 H2 或元数据替身；解析及 `ConfigurationParser.customConfig` 完成后，将该表的 `getJavaServiceGeneratorConfiguration().setTargetProject(outputRoot)`、`getJavaServiceImplGeneratorConfiguration().setTargetProject(outputRoot)` 与模型、Mapper、XML 等输出配置全部指向隔离目录。必须调用四参数 `generator.generate(null, null, Set.of("sensitive_rule_revision"), false)`，再从 `getGeneratedJavaFiles()` 以准确包名和文件名白名单选取 `getFormattedContent()`，手工保存到隔离目录并核对后受控落地。不能调用 `generate(null)`：该重载默认写盘，且当前 Service 测试生成器的 targetProject 独立硬编码为 `src/test/java`，没有专用配置 setter，仅调整 model/client/sqlMap 目录不能隔离所有写盘路径。不要使用生成文件对象自带的 targetProject 作为白名单捕获目的地；接口、模型和 Mapper 仍在内存中生成以满足最终契约校验，不应通过关闭这些层绕过校验。

**禁止离线结构同步：** `generate(..., false)` 只禁止文件写盘，不代表禁止内省后执行数据库结构同步。独立驱动须在生成前对每个 context 调用 `context.setRootClassSchemaSynchronizationEnabled(false)`，跳过 `ValidateDatabaseTable` 的根实体注解比较与 DDL 执行，同时保留真实元数据内省、rootClass 继承和正常生成。此程序 API 默认 `true`，保留既有正式入口行为；不新增 XML/DTD 属性，不通过清空 rootClass、修改 nullable 或吞掉 SQL 异常伪造隔离。不能以 `columnOverride` 的 required/nullable 配置替代此开关。驱动还应对结构更新警告显式失败；正式回归以禁止写入的连接替身确认关闭后结构写入尝试为零，默认开启仍走原路径。

**Example 类型排查：** `enableDeleteByExample=false`、`enableDeleteByPrimaryKey=false`、`enableInsert=false` 等只关闭对应 SQL 生成，不能从 Service 的真实父类移除继承入口；显式停用仍可覆盖这些方法。签名中的 Example 包必须与实际配置链一致：原始 Parser 默认随实体包生成，既有 Maven 的 `customConfig` 默认补充 `.example` 子包。不要为消除未知签名错误而放宽匹配、修改业务签名或重新打开 SQL 开关；先核对驱动是否完成同一 `customConfig` 链路。未知签名异常会列出实际同名签名及 `getExampleType()`，正式回归同时覆盖原始/完整配置链在 CRUD SQL 关闭时的继承封闭。

该包名不依赖额外 `CustomConfig` 插件。独立 API 可在解析以及所需 `customConfig` **完成后**，对 `context.getJavaModelGeneratorConfiguration().addProperty(PropertyRegistry.MODEL_GENERATOR_EXAMPLE_PACKAGE, "com.vgosoft.sensitive.entity.example")` 显式设置绝对包名，再开始生成；不能先设置绝对包名后重复调用 `customConfig`，其既有规则会再次加实体包前缀。诊断混合版本时同时输出 `ConfigurationParser.class` 和 `DisabledServiceEntries.class` 的 `getProtectionDomain().getCodeSource().getLocation()`，确保两个类都优先加载当前 core 的 `target\classes`，而不是只让新类来自源码输出、其他同包类仍被旧 JAR 抢先加载。

**离线主键类型对齐：** 原子递增的参数来自实际内省主键列，而不是固定写成 String。已验证的 H2 隔离场景中，`id_ varchar(36)` 可被当前元数据链解析成 `java.lang.Object`，此时实际候选为 `incrementRevisionByPrimaryKey(java.lang.Object)`；这不表示递增方法未生成。若生产契约明确为 String，应仅在会话内存配置添加 `<columnOverride column="id_" javaType="java.lang.String"/>` 对齐已知生产映射，再验证精确签名；不能改真实停用签名或放宽匹配。对应正式回归验证类型不一致时显示实际候选，成功场景验证 protected 原语保留原 Mapper 调用。

> 读法约定：**DTD 定义结构**，**源码定义真实行为**。当两者不一致时，以源码行为为准。

## 审计字段输出（1.8.0）

当前行为对应 `mybatis-generator-core:1.8.0-SNAPSHOT` 与 `mybatis-generator-config_1_8_0.dtd`。本节说明生成器输出，不表示消费项目已升级、再生成或完成运行时验收。

**实体、VO 与映射：**

- Entity、CreateVo、ExcelImportVo 不再为服务端审计字段生成当前用户 getter 回退或字段初始化；`deleteFlag` 等非受保护字段保留既有初始化。
- 命中 `DbFiledDefaultValueEnum` 的字段由 Entity `@ColumnMeta.defaultValue` 暴露规范化约定值，不再以生成 getter 懒加载。
- VO→Entity 映射忽略创建/修改审计字段、租户、删除标记等 A 类字段；CreateVo、ExcelImportVo 同时忽略 `version`，UpdateVo 保留 `version` 作为旧版本输入。仅对目标实体实际具有的属性生成忽略声明。

**更新 SQL：**

- 主键、Example、批量 CASE 与可区分插入/更新分支的 upsert 更新语句不写 `created_`、`created_id`、`tenant_id` 及受控主键；`modified_`、`modified_id` 无条件赋值，`version_` 在 SQL 中自增。`delete_flag` 仍是普通可写字段。列角色识别兼容大写数据库元数据列名。
- upsert 插入列保持原有行为。Phoenix 的单一 `UPSERT INTO` 无法区分插入与更新赋值，因此 `insertOrUpdate` 明确生成失败，不会静默输出可能覆盖创建审计或租户字段的 SQL。

**旧链乐观锁：**

在 `<table>` 的 `<property>` 子项中显式配置：

```xml
<table tableName="example">
    <property name="versionCheck" value="true"/>
</table>
```

省略或设为 `false` 时保持未启用版本检查的既有输出；只接受小写字面量 `true`/`false`，空值、空白、大小写变体及其他字符串均在生成时失败。启用时要求 MyBatis3 `XMLMAPPER`、唯一非空可写且非生成列的 `Integer/INTEGER` 或 `Long/BIGINT` 版本列，以及主键更新；启用批量更新时仅支持单一 `id_` 主键。单条主键更新按主键与旧版本匹配，批量更新按每行主键与旧版本匹配；影响行数不足时 Service 返回 `WARN` 冲突结果并将事务标记回滚。此开关不为 Example、upsert 或原始 SQL 增加乐观锁条件。

启用表的消费运行时必须配置 `vgosoft.mybatis.audit.mode=strict`；生成器不读取或校验消费项目的运行时配置，也不会自动安装审计拦截器。版本检查回归覆盖 `VersionCheckGenerationTest` 的 H2 Mapper SQL 执行、配置失败及生成输出检查；综合输出回归见 `AuditFieldGenerationTest`，消费配置快照与产物捕获由 `CasConsumerBaselineTest` 保留。这些隔离测试不替代业务再生成、目标数据库或宿主验收。

## 1. 根结构

### 1.1 生成器与配置 DTD 版本一致规则

`generatorConfig.xml`、`generator.xml` 等生成配置必须引用与**实际执行的生成器 core 版本**一致的 DTD，不能仅因旧 DTD 仍可解析而继续使用旧版本。当前版本 `1.8.0-SNAPSHOT` 对应 `mybatis-generator-config_1_8_0.dtd`：去掉 `-SNAPSHOT` 后，将版本号中的点号替换为下划线。其他版本须核实发布包内的实际文件，不凭命名规则假定资源存在。

```xml
<!DOCTYPE generatorConfiguration
        PUBLIC "-//mybatis.org//DTD MyBatis Generator Configuration 1.0//EN"
        "mybatis-generator-config_1_8_0.dtd">
```

PUBLIC 标识保持既有值，版本由 SYSTEM 文件名表达。执行前核对 Maven 插件实际加载的 core 版本或直接调用入口的运行 classpath，而非只看业务 POM 中声明的依赖；确认对应 DTD 位于生成器 JAR 的 `org\mybatis\generator\config\xml` 下，并使用该 DTD 校验结构。

升级时同步生成器版本、配置 DOCTYPE、配置说明和相关设计文档，复核 parser 的资源解析及新增配置行为。当前 `ParserEntityResolver` 对 `mybatis-generator-config_1_8_0.dtd` 选择对应资源，其他文件名走历史 `1_7_0` 分支；这种兼容行为不是版本一致校验，也不保证任意未来版本会被正确解析。不得通过只改文件名、沿用旧 core 或依赖兼容回退声称升级完成。

DTD 维护只修改当前版本文件，保留历史版本契约；元素、属性、默认值或约束变更同时更新对应注释。生成器维护者按 `.github\copilot-instructions.md` 第 7.1 节维护发布资源；业务项目引用本节，不复制通用规则正文。

### 1.2 根节点配置

| 节点 | 作用 | 关键点 |
|---|---|---|
| `generatorConfiguration` | 根节点 | 包含 `properties?`、`classPathEntry*`、`context+`。 |
| `properties` | 外部属性文件 | `resource` / `url` / `path` 三选一。用于占位符替换。 |
| `classPathEntry` | JDBC 驱动扩展 | `location` 必填。 |

### 1.2.1 外部属性文件格式与路径

根级 `<properties>` 必须且只能指定 `resource`、`url`、`path` 其中一个：

| 属性 | 文件定位方式 |
|---|---|
| `resource` | 从生成器 classpath 加载资源 |
| `url` | 使用绝对 URL 加载，例如 `file:///D:/settings/generator.properties` |
| `path` | 使用文件系统路径；相对路径以 `generatorConfig.xml` 所在目录为基准，绝对路径按原样使用 |

文件格式由文件名扩展名决定，`.properties` 使用 Java Properties 格式，`.yml` / `.yaml` 使用 YAML 格式，扩展名大小写不敏感。YAML 的嵌套映射展开为点分属性名，数组项展开为带索引的属性名；根节点必须是映射。属性键重复、无法解析或不支持的扩展名会明确报错，不输出文件内容。Reader/InputStream 入口没有配置文件目录，使用相对 `path` 时会失败；文件路径入口（包括 Maven 插件的配置文件入口）以配置文件目录解析。

例如，读取 Spring Boot YAML 中的嵌套属性：

```xml
<generatorConfiguration>
    <properties path="../config/application.yml"/>
    <!-- context 中的 JDBC 配置 -->
    <context id="example" appKeyword="example" moduleKeyword="example" moduleName="示例" jdkVersion="17">
        <jdbcConnection driverClass="com.mysql.cj.jdbc.Driver"
                        connectionURL="jdbc:mysql://localhost/example"
                        userId="root" password="${spring.datasource.password}">
            <property name="useInformationSchema" value="true"/>
        </jdbcConnection>
        <table tableName="example"/>
    </context>
</generatorConfiguration>
```

配置占位符仍按既有优先级解析：JVM 系统属性优先于 `<properties>` 文件，Maven/Ant 附加属性最低。配置文件可含凭据；不得将凭据复制到生成器 XML、文档、命令参数或日志。
YAML 值按文件中的 YAML 标量读取；生成器不会启动 Spring 容器，也不会展开 Spring 环境变量占位符。

## 2. `context`

| 属性/子项 | 含义 | 默认/行为 |
|---|---|---|
| `id` | 上下文 ID | 必填。 |
| `appKeyword` | 应用标识 | 影响包路径 / 代码归属。 |
| `moduleKeyword` | 模块标识 | 影响 controller 路由、页面路径、菜单。 |
| `moduleName` | 模块中文名 | 用于展示/模块数据。 |
| `jdkVersion` | JDK 版本 | 必填，取值 `8/9/11/17/21`。 |
| `targetRuntime` | 生成运行时 | 当前 1.8.0：省略、null、空字符串或纯空白默认 `MyBatis3`；显式内置名称忽略大小写，其他非空值按实现类名解析。 |
| `integrateMybatisPlus` | 当前 `context` 下生成物是否包含 MyBatis-Plus 相关内容 | 默认 `true`；仅控制生成输出，不决定宿主工程是否集成 MyBatis-Plus。 |
| `integrateSpringSecurity` | 是否集成安全组件 | 默认 `true`；仅为总开关，接口级 `@PreAuthorize` 与 `data-permission-*.sql` 权限数据的生成范围由 `<generateController>` 的 `apiPermissions` 白名单控制（未配置不生成）。 |
| `forceUpdateScalableElement` | 是否强制覆盖可扩展元素 | 配合 `forceUpdateElementList` 使用。 |
| `parentMenuId` | 菜单父级 | 生成 view 时可继承。 |
| `updateModuleData` | 是否更新模块数据 | 默认 `false`。 |
| `updateMenuData` | 是否更新菜单数据 | 默认 `false`。 |
| `onlyTables` | 限制仅生成指定表 | 多表用逗号分隔。 |
| `vueEndProjectPath` | Vue 前端项目路径 | 仅项目根路径，不含 `src`。 |
| `plugin*` | 插件 | 额外扩展点。 |
| `javaTypeResolver` | 类型解析器 | 影响 JDBC -> Java 类型。 |
| `javaModelGenerator` | Java Model 生成器 | 实体/主键类/Example 类。 |
| `sqlMapGenerator` | XML Mapper 生成器 | Mapper XML 输出。 |
| `javaClientGenerator` | Java Client 生成器 | Mapper/DAO 接口。 |
| `reusableElements` | 可复用表配置 | 供多表共享的 UI / 值转换 / 列配置。 |

`integrateMybatisPlus` 是 `context` 级生成选项，对该 context 下的表生成物生效。例如设为 `false` 时，不生成由该选项控制的 MyBatis-Plus 专属内容，如 Mapper 接口上的 Plus `Mapper<T>` 继承、模型/字段上的 Plus 注解。它不表示消费宿主未依赖或未启用 MyBatis-Plus，也不控制宿主的依赖、自动配置、`SqlSessionFactory` 或插件；宿主运行时集成情况须独立核对。DTD 接受该属性不等于切换或排除宿主运行框架。

### 生成范围、全量恢复与产物覆盖边界

`onlyTables` 用于单表或少量表的临时调试，不是最终输出清单。自 ISSUE-0022 修复起，限定生成时 context 级聚合产物（`data-menu-*.sql`、`data-module-*.sql`、`data-permission-root-*.sql`、`data-permission-action-root-*.sql`、`data-wf-proc-type-*.sql`）整体跳过不重写，避免按限定表集合截断未生成表脚本行并漂移菜单/权限排序编号；磁盘既有聚合文件保持不变，命中表的逐表产物（含 `data-permission[-action]-<表名>.sql`）仍正常生成覆盖。调试完成后，应清空为 `onlyTables=""`，在表级配置未变更且本次任务已授权覆盖的前提下执行全量生成，恢复与完整配置一致的生成产物和数据脚本。`updateModuleData`、`updateMenuData` 及 Mojo 的 `sqlScript` 是独立开关；生成 SQL 文件不等于执行 SQL，未经单独授权不得应用 DDL/DML、权限或菜单脚本。

生成前必须确认 Maven Mojo 实际读取的配置文件。若继承的 `pluginManagement` 显式配置了 `configurationFile`，命令行 `-Dmybatis.generator.configurationFile=...` 不一定能替换该值；不能只依据命令参数推断 `onlyTables` 或临时安全配置已经生效。应核对有效插件配置及实际运行日志中的配置路径，日志不得输出或留存明文凭据。

每次覆盖前，在任务记录中逐类列出实际输出路径，并明确标为**生成器受保护产物**或**允许人工维护的扩展产物**；不得用“生成代码”一词笼统代替边界。受保护产物的权威来源是生成器与当前配置；当配置或生成逻辑变化且全量输出已获批准时，覆盖这些产物是保持“生成器—配置—代码”一致性的预期动作，不应把受保护产物可被覆盖误解为禁止再生成。`codegen` 目录、带 `@mbg.generated` 标记的 Mapper/XML 片段及显式强制覆盖文件按生成器受保护产物处理，不直接手改；可人工维护的扩展壳、Hooks、列插槽等必须列明合法路径及覆盖标记/扩展机制。标记含义以对应生成器与消费项目规则为准，例如 Vue3 文件的完整 `@VCF.overridable` 表示可被覆盖，人工接管时须按项目约定使其不再严格匹配；显式强制覆盖的类型或 Modal 文件应把自定义行为迁到受支持扩展点，不能依赖该标记保留。生成前记录完整文件清单、工作副本状态与哈希，生成后审阅完整 Diff，确认受保护扩展未丢失、所有变化均在授权范围内，并完成消费编译/回归。

**执行目录**：生成命令必须在承载 `generatorConfig.xml` 的宿主模块目录内执行（如 `cd tmri-serv && mvn -o mybatis-generator:generate`）。`targetProject="src/main/java"` 等相对路径按进程工作目录解析；在仓库根目录 `-pl` 执行时 Java 产物会落到不存在的路径并被静默跳过（仅 `target project directory does not exist` 警告），`BUILD SUCCESS` 不等于 Java 产物已生成。核验以日志 `Saving file *.java` 计数与目标文件时间戳为准。

### `additionalDbTypes` 说明

- 这是 **表级/上下文级** 方言扩展集合。
- 合法值以 `DatabaseType.code` 为准，DTD 中的枚举只是兼容提示。
- 生成 SQL 时不能只写单方言分支，必须遍历 `additionalDbTypes`。

### 2.1 默认运行时兼容性变更（1.8.0）

经用户明确批准，当前 core 将缺省运行时从 `MyBatis3DynamicSql` 改为 `MyBatis3`。这是**全局默认变化**，不仅影响锁查询：未指定运行时的普通生成现在走 MyBatis3 的 Model/Example/Mapper/XML 链路，XMLMAPPER 配置需具备 `sqlMapGenerator`；即使 `enableSelectForUpdate=false` 也会受到默认运行时变更影响。需要保留动态 SQL 产物的消费者必须显式设置 `targetRuntime="MyBatis3DynamicSql"`。已有显式动态 SQL 示例无需修改。

共享入口 `Context.getEffectiveTargetRuntime()` 只处理缺省；保留原始 `getTargetRuntime()` 值。验证及实际内省共用 `ObjectFactory.createIntrospectedTableForValidation(...)` 的别名/反射分支。四种内置运行时的大小写兼容、显式自定义实现类及其构造异常仍保持工厂原行为；未知非空值不回退，不修剪带前后空格的非空名称。当前 `StringUtility.stringHasValue` 仅处理 null/empty，因此有效运行时入口额外识别 `trim()` 后为空的值，不改变其他配置的字符串语义。

DTD 属性仍为 `#IMPLIED`，仅当前 `mybatis-generator-config_1_8_0.dtd` 增补说明，历史 DTD/版本契约不改；使用旧 core 的历史默认未被追溯改写。当前 core 解析旧配置资源时仍会使用当前代码默认，因此不能以旧 DOCTYPE 保留动态 SQL 行为，应保持 core/DTD 版本一致并显式选择运行时。

## 3. `table`

| 属性/子项 | 含义 | 默认/行为 |
|---|---|---|
| `tableName` | 表名 | 必填。 |
| `ignore` | 是否忽略生成 | `true` 时不进入后续生成。 |
| `domainObjectName` | 实体名 | 为空则按表名推导。 |
| `alias` | 表别名 | 影响 SQL 片段。 |
| `tableType` | `dataTable` / `relationTable` | 影响关联/关系表语义。 |
| `isModules` | 是否模块主表 | `true` 时可生成模块数据。 |
| `validateIgnoreColumns` | 免校验列 | 为空有默认忽略列。空字符串表示不忽略。 |
| `enableInsert` 等 | 基础 CRUD/批量/upsert 开关 | 控制普通表方法；与 `selectByTable` 的 `enableSplit` / `enableUnion` 关系维护开关无关。 |
| `enableSelectForUpdate` | 独立主键/Example 锁定查询 | 默认 `false`，当前 1.8.0 DTD；事务、条件、分页及方言限制见第 3.2 节。 |
| `enableDropTables` | 可清除业务表 | 需放在主模块表。 |
| `cleanAllGeneratedElements` | 清理所有生成元素 | 适合重建。 |
| `generatedKey` | 主键生成策略 | 序列/identity 等。 |
| `domainObjectRenamingRule` | 实体名重命名 | 字符串替换。 |
| `columnRenamingRule` | 列名重命名 | 字段命名预处理。 |
| `columnOverride*` | 列覆盖 | 改类型、注释、长度、必填、属性名等。 |
| `ignoreColumn*` | 忽略列 | 不生成 SQL/属性。 |
| `selectByColumn*` | 按列查询 | 可生成 controller 方法。 |
| `selectByTable*` | 中间表查询及可选关系维护 | 用于多对多；两端分别配置，列方向、生成方法及幂等边界见第 8、13.2 节。 |
| `selectBySqlMethod*` | SQL 函数查询 | 主要用于父子层级 ids。 |
| `javaModelAssociation*` | 一对一关联 | 级联 insert/update/delete。 |
| `javaModelCollection*` | 一对多关联 | 子查询 / 级联。 |
| `generateModel` | 实体模型开关 | `enableChildren` 依赖 `parent_id`。 |
| `generateSqlMap` | XML Mapper 开关 | 生成 `mapper.xml`。 |
| `generateDao` | DAO 开关 | 可指定子包。 |
| `generateService` | Service 开关 | 可生成测试类、事件监听配置。 |
| `generateController` | Controller 开关 | 可生成测试类、树接口、选项接口。 |
| `generateHtml*` | 页面生成 | 可生成多个页面定义。 |
| `generateSqlSchema` | DDL 脚本 | 可按方言生成变体。 |
| `generateVo` | VO 总开关 | 子 VO 共用父配置。 |
| `generateCachePo` | 缓存模型 | 主要用于字典/映射。 |

必填校验（`@NotEmpty`/`@NotNull`）对服务端管理列默认豁免：审计字段、`version`、`tenantId`（即 `VoGeneratorUtil.auditIgnoreFields()` 集合，按 Java 属性名匹配），无论列是否 NOT NULL；`columnOverride required="true"` 可显式恢复必填。

#### `generateController` 与 `generateOptions`

`<generateOptions>` 必须放在已启用的 `<generateController generate="true">` 内；仅写该子节点不会独立生成 Controller。当前 DTD 要求显式提供 `nameColumn`。每个节点按 `nameColumn` 指定的**物理列名**增加 GET 选项接口。接口尾段由列的 Java 属性名转为短横线形式，例如 `name_` 通常生成 `{controllerBasePath}/option/name`；应以生成的 Controller 注解为准，不要只按 XML 节点名推断路由。生成器以 `id_` 为默认值列、`type="flat"` 为默认结构；`type="tree"` 会使用树选项 DTO 和模型 `children` 关系，须确保模型/父子字段与宿主树组件均支持。显式 `idColumn` 可改变返回值来源。

```xml
<generateController generate="true">
    <generateOptions nameColumn="name_"/>
</generateController>
```

查询列必须存在且能映射到生成实体属性；当前 `OptionElementGenerator` 在找不到 `nameColumn` 时会跳过该方法，因此生成后须检查路由确实存在。该端点返回 `FormSelectOption` / `FormSelectTreeOption` 列表，包含 ID、显示名称及可选 `selected` 回显；平面选项在存在 `sort_` 时排序，树选项递归使用 `sort` 排序，须确保对应模型属性存在。分页响应取决于 RequestVo 的 `includePageParam` 和请求分页参数。控制器方法会生成独立的数据选项权限 action（权限键由模块、Controller Bean 名及小写化的方法前缀组成，如 `optionname`）；静态权限 SQL 生成不等于权限数据已部署或用户已获权。接口本身不意味着响应来自 `generateCachePo` 缓存。

`generateController` 下所有已接入的 HTTP 路由、生成方法简称、用途和逐项生成条件，见[生成器权威说明 §2.1.2 Controller 可生成接口清单](generator-authoritative-spec.md#212-controller-可生成接口清单)。该清单覆盖基础 CRUD、按列/关系查询、树、统计、视图及 Excel 接口；未接入 Controller 装配流程的 Mapper 能力不算 Controller 路由。配置型路径可能冲突，生成后应以实际 Controller 的 Spring Mapping 注解核对最终路径。

#### `generateController` 的 `apiPermissions` 接口权限白名单

`<property name="apiPermissions" value="..."/>` 控制接口级 `@PreAuthorize` 注解与 `data-permission-<table>.sql` 权限数据的生成范围，仅在 `integrateSpringSecurity=true` 时生效：

- 未配置或为空（默认）：不生成任何接口权限注解与权限数据，Controller 不登记 `PreAuthorize` import。
- `all`：全部已接入权限的接口生成。
- 逗号白名单（匹配不区分大小写）：仅命中前缀的接口生成，注解与权限 SQL 同生同灭。保留值 `relation` 覆盖全部 union/split 关系维护端点、`option` 覆盖全部选项接口；动态方法名端点也可直接写其小写权限 code 段（如 `insertbytable{suffix}`、`option{属性}`）精确放行单个端点。
- 权限数据形态：`id_` 为权限 code 的确定性哈希（重复生成不变）。配置 `parentMenuId`（view 配置优先、context 兜底）且本表有视图菜单时，视图菜单镜像行兼作表级模块节点——不单独产出模块行，末级权限行 `module:bean:action` 直挂视图菜单（viewMenuId，镜像行同 id）下，树形为 menu→permissionCode，与菜单树逐层一致；有 `parentMenuId` 但无视图菜单时保留表级模块行（code/name 按 `module:bean` 累计、`parent_id` 直挂 `parentMenuId` 目录菜单、按 id 去重），末级权限行挂到模块行下；未配置 `parentMenuId` 时按 `module→bean→action` 逐级产出，首级 moduleKeyword 根节点（`parent_id='0'`，归入目录菜单体系）存入 context 级集合按 id 去重、全 context 仅产出一次，统一输出至 `data-permission-root-<moduleKeyword>.sql` 与 `data-permission-action-root-<moduleKeyword>.sql`，逐表文件不再重复产出同 id 根行。按钮级 `data-permission-action-*.sql` 与接口权限共用同一表级模块节点语义：有视图菜单时操作叶 `bean:button` 直挂视图菜单，无视图菜单时产出独立模块行（code/name/id 与接口权限模块行一致、直挂目录菜单）作为叶子父级；生成 Vue 的 `permissionKey` 取本表操作权限叶子的实际父节点 id（有视图菜单时为 viewMenuId，否则回退表级模块节点 id）。
- 菜单镜像数据行：视图菜单属于确定性模型节点（`id_` 由表信息哈希，生成与否不取决于本次是否重写菜单行），`data-permission-*.sql` 与 `data-permission-action-*.sql` 同步产出其镜像行（`id_`/`parent_id` 与菜单一致、`name_` 取菜单标题、`sort_` 取菜单序号、`code_` 取菜单 `name_`（domainObjectName，为空回退 `id_`）），使角色操作/权限配置树的父级结构与菜单树一致；镜像行独立存放，不影响既有模块/权限行的 `sort_` 编号，表未产权限/操作行时文件仍随镜像行产出。

| `apiPermissions` 值 | 权限 code 段 | 权限显示名 |
|---|---|---|
| `list` | `list` | 列表查询 |
| `get` | `get` | 查看详情 |
| `create` | `create` | 新增 |
| `createBatch` | `createbatch` | 批量新增 |
| `update` | `update` | 修改 |
| `updateBatch` | `updatebatch` | 批量修改 |
| `delete` | `delete` | 删除（含按列删除） |
| `deleteBatch` | `deletebatch` | 批量删除 |
| `saveBatch` | `savebatch` | 批量保存（变更集统一保存） |
| `recycleBatch` | `recyclebatch` | 移入回收站 |
| `export` | `export` | 导出 |
| `import` | `import` | 导入 |
| `template` | `template` | 下载导入模板 |
| `upload` | `upload` | 上传 |
| `option` | `option{属性}` | 选项查询 |
| `getDict` | `getdict` | 字典查询 |
| `getDefaultView` | `getdefaultview` | 默认视图查询 |
| `getDefaultViewConfig` | `getdefaultviewconfig` | 默认视图配置查询 |
| `statistics` | `statistics` | 统计查询 |
| `relation` | 各关系方法 code | 添加/删除{对方列备注}关联 |
| `all` | 全部接口 | - |

**配置规则**：未列入白名单不代表接口公开，`integrateSpringSecurity` 下接口仍受认证链保护，白名单只决定哪些接口需要按角色单独授权；白名单越长，权限配置界面待分配条目越多。因此默认按"写严读宽"的典型最小集配置，其余按具体业务单独追加：

- 典型最小集（默认口径）：`create,update,delete`；表启用批量、回收站、导入、上传或关系端点时再追加对应项 `createBatch,updateBatch,deleteBatch,recycleBatch,import,upload,relation`。
- 敏感数据表追加 `export`（读操作但属批量数据外泄面）；含敏感字段的查询表再追加 `list,get`。
- 查询类 `list,get,option,getDict,getDefaultView,getDefaultViewConfig,template,statistics` 默认不加（菜单/页面权限与行级数据过滤已覆盖）。
- 与按钮权限保持一致：凡按钮 `isConfigurable` 管控的写操作，对应接口必须进白名单，否则前端隐藏按钮是唯一防线；未进白名单的接口也不应配置按钮权限，避免"按钮可见但接口 403"。
- 工作流审批表整体不加：提交/审批/驳回等流转操作由工作流引擎的任务分配与节点权限控制，接口权限与之重叠；且各参与角色都要高频调用这些接口，配置权限项只会增加逐角色分配的负担。
- 按表分档：基础配置/字典/参数表写面全加；审计/权限管理类核心表可用 `all`；纯只读报表不加。
- 反模式：为"保险"给只读查询加白名单（每加一项都要在角色管理中逐条分配，漏配即 403）；`import` 与 `template` 是两个独立 code 按需取舍；保留值与精确 code 不重复书写（`relation` 已含全部 `insert/deleteByTable{Suffix}`）。

#### `generateController` 的 `enableSysLogAnnotation` 操作审计注解开关

`<property name="enableSysLogAnnotation" value="..."/>` 控制 `@SystemLog` 操作审计注解的生成，是总开关而非范围：

- 缺省或 `true`：启用，但仅对 `apiPermissions` 白名单命中的接口生成 `@SystemLog`，与接口权限共用同一白名单（`all` 全量、保留值 `relation`/`option`、精确方法前缀 code、匹配不区分大小写）。
- `false`：全部接口不生成 `@SystemLog`。
- `apiPermissions` 未配置或为空：即使开关启用也无任何接口命中，`@SystemLog` 全部不生成。
- `@SystemLog` 生成不受 `integrateSpringSecurity` 开关限制：白名单命中即生成，与是否输出 `@PreAuthorize` 独立。

生成 `@SystemLog` 但无权限 code 的端点（`view`、`newInstance`、`fetchTreeData`、`asyncFetchTreeData`、关系查询 `selectByTable`、关系维护 `union/split`）按各自方法前缀或保留值 `relation` 参与白名单匹配，命中才生成；`statistics`、`download`、`getLayuiTable`、`hideListBatch`、`selectByColumn` 端点本身不生成 `@SystemLog`，与白名单无关。

### 表级歧义修正

| DTD/注释 | 源码真实含义 |
|---|---|
| `sortColumn` | 实际属性是 `orderByClause`。 |
| `enableSelectByIds` | 实际属性是 `enableSelectByPrimaryKeys`。 |
| `excludedTable` | 实际属性是 `excludedTables`。 |

### 3.1 敏感字段与受检写方法标记（1.8.0）

`table` 末尾的可重复 `sensitiveCheck` 子节点按**精确物理列名**声明字段；不接受 Java 属性名、别名、通配符或大小写模糊匹配。节点与 `columnOverride`/忽略列节点共享末尾位置，字段重命名仍由 `columnOverride.property` 完成。不同声明不得重复引用同一列，包括 enable 值不同的声明。

```xml
<table tableName="article_" domainObjectName="Article">
    <generateModel generate="true"/>
    <generateService generate="true"/>
    <columnOverride column="content_" property="bodyText"/>
    <sensitiveCheck columns="content_,description_"
                    enable="true" strategy="INHERIT" contentType="PLAIN_TEXT"/>
</table>
```

| 配置 | 默认值 | 契约 |
|---|---|---|
| `columns` | 必填 | 非空、逗号分隔的物理列名；内省后必须唯一存在且未忽略 |
| `enable` | `true` | 仅 `enable=true` 参与敏感生成；`enable=false` 或未配置 `sensitiveCheck` 时完全忽略敏感生成，不改变原有输出 |
| `strategy` | `INHERIT` | `INHERIT/BLOCK/CONFIRM/REPLACE/WARN`，区分大小写 |
| `contentType` | 按组件推断 | `PLAIN_TEXT/RICH_TEXT`，区分大小写；`RICH_TEXT` 声明字段为 HTML 内容，由消费端 `vgosoft-sensitive` 富文本处理器按显示文本检测（长度上限也按显示文本计），命中区间回映原始 HTML；未知类型明确失败。显式声明时优先；未声明时按列的前端表单组件推断：任一 `htmlMapGenerator` 页面中该列组件为 `editor`（含 LONGVARCHAR 未配置 `htmlElementDescriptor` 时默认的 `editor`）即 `RICH_TEXT`，否则（含无页面配置）为 `PLAIN_TEXT`；同一声明的多个列逐列推断 |

内省后验证最终 Java 类型为 `java.lang.String`、可写列、唯一属性和实际实体字段。支持单实体模型中的 VARCHAR/LONGVARCHAR String 及列重命名；父类持有字段、分层主键/BLOB 模型、不可变模型、其他 runtime、逻辑 JSON/派生双表示字段、被插件删除/改为静态或 final 的字段均明确报表/列错误，不静默漏标。启用声明要求同时生成实体和 Service，不能配置 `modelOnly=true`。未确认全部子实体写前检测的级联写入不支持。

#### 3.1.1 生成阻止提示（配置向导）

以下条件一旦命中，生成器会直接失败并提示“表/列/方法”原因；建议在向导中逐项预检：

| 阻止类别 | 命中条件 | 配置建议 |
|---|---|---|
| 列定位失败 | `columns` 对应列不存在、被忽略或匹配不唯一 | 只填真实物理列名；先确认未被 `ignoreColumn`/正则忽略 |
| 列声明冲突 | 同一列被多个 `sensitiveCheck` 重复声明 | 合并为一次声明，避免策略冲突 |
| 列类型不支持 | 最终 Java 类型不是 `String`，或列为 generated-always | 仅对可写纯文本列启用敏感检测 |
| 逻辑类型冲突 | 配置了 `columnOverride.logicalType` 且非空 | 先移除逻辑 JSON/双表示，或暂不启用敏感检测 |
| 双表示/派生映射 | 命中 `overridePropertyConfigurations` 的源列 | 先完成“持久值=检测文本”一致性方案 |
| Java 属性异常 | 属性名缺失、非法、关键字或重名 | 先修复列到属性映射，再启用敏感检测 |
| 模型形态不支持 | 非 MyBatis3 可变单实体，或分层主键/BLOB/immutable | 切回单实体可变模型，或暂不启用 |
| 父类字段承载 | 目标字段在 rootClass 父类中 | 将字段留在当前实体类，确保可落注解 |
| Service 不可落地 | 未生成 ServiceImpl 或 `modelOnly=true` | 启用 Service 生成并关闭 `modelOnly` |
| 多实体级联写 | relation 开启 insert/update/upsert | 先拆分为可受控单实体写，或补齐多实体检测方案 |
| 方法签名异常 | 写方法重复/不可代理；单条方法参数不是 `(Entity)`，批量方法不是 `(List<Entity>)`，按例更新不是 `(Entity, Example)` | 保持标准方法签名 |
| 事务声明不在白名单 | 已有 `@Transactional` 非已验证模板 | 统一为受支持事务模板后再启用 |
| 方法矩阵不完整 | 标准写方法未完整装配 | 保证标准写方法生成开关与规则一致 |

> 开关语义：未配置 `sensitiveCheck`，或所有声明均为 `enable=false`，不会触发上述阻止检查，也不会生成任何敏感相关内容。

当至少一个 `sensitiveCheck` 声明启用时，创建 Controller 不生成单条新增/更新失败后的 `insertOrUpdate` 兜底，并且 `excelVo` 不生成旧式逐行 upsert 导入端点；原始单条写结果沿既有失败响应返回。非 Sensitive 表的默认输出不变。需要导入时必须显式配置 `<excelImport generate="true">`，由预览/直写双端点工作流承载，且业务监听器钩子实现及通过消费验收后才可用；导出及模板能力不受此限制。

实体生成 `com.vgosoft.core.annotation.sensitive` 包的 `SensitiveCheck`/策略/内容类型 import；仅实体字段生成规则注解，不在 VO 中复制可被客户端覆盖的策略。

具体 Service 写方法按实际源码生成矩阵标记：

| 方法 | 实体参数索引 | 生成行为 |
|---|---:|---|
| `insert`、`insertSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` | 0 | 为 opt-in 表装配具体 override 并标记 `(Entity)` |
| `insertBatch`、`updateBatchByPrimaryKey` | 0 | 生成时标记 `(List<Entity>)`；批量命中策略由敏感运行时聚合处理 |
| `insertOrUpdate`、`insertOrUpdateSelective` | 0 | 生成时标记 `(Entity)` |
| `updateByExample`、`updateByExampleSelective`、`updateByExampleSelectiveAndSelect` | 0 | 实际生成时标记 `(Entity, Example)`；此类服务方法仅在存在缓存同步目标或关联更新时生成 |
| select/delete/纯关系维护、SQL builder、直接 Mapper/JDBC | — | 不生成敏感标记；非标准内容写入口必须显式适配或限制入口 |

`operationKey = 实体全限定名 + ":" + 实际方法名`，同一输入重生成稳定，长度不超过 256；实体包名/方法名改变时必须重新核对运行时操作注册。不再要求以 `disabledMethod` 封闭 batch/upsert 入口，也不再要求关闭 `enableUpdateByExample`；这些入口生成后即带 `@SensitiveWrite`，由运行时切面统一检测。重复方法、参数角色不明确或不能被 Spring 代理的受检写方法，以及已启用但未完整装配的方法均生成失败。当前 opt-in 基线要求 `insert`、`insertSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` 四个单实体写方法完整装配。

每个受标记方法在没有已有事务声明时添加 `@Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)`；已有受支持的 REQUIRED/Exception 回滚模板事务声明保留，不重复添加，其他自定义事务声明明确失败并要求评审。既有缓存失效、关系元数据和事件语句保留，标记只加在具体方法而不是仅接口。事务 Advisor 必须在检测 Aspect 外层；批次原子性、失败结果、缓存提交时序和事件处理仍须宿主集成验收，生成元数据不是已安装敏感运行时。

满足既有 Vue3 TypeScript 类型生成条件时，在 `T{Domain}.ts` 附加只读 `T{Domain}SensitiveFields` 常量，包含 `table/entity/property/label/contentType`，字符串采用 JS 转义。映射仅辅助显示，不授权客户端覆盖后端策略；没有 Vue 目标路径/VO 类型产物时不强行创建前端项目。没有敏感配置的表不改变输出；全部 disabled 时 Service/前端映射保持无配置输出。增量/强制覆盖仍遵守原覆盖规则，标记重建由生成器完成，不能手改受保护产物。

源码职责入口（包路径均相对 `org.mybatis.generator`）：

| 职责 | 源码与调用入口 |
|---|---|
| 配置值及 XML 解析 | `config.SensitiveCheckConfiguration`、`config.xml.MyBatisGeneratorConfigurationParser`；配置对象不承担内省后预检或渲染 |
| 内省后支持范围预检 | `codegen.mybatis3.SensitiveGenerationValidator.validate`，由 `api.AbstractIntrospectedTable.initialize` 调用；模型/Service 插件执行后的渲染再次预检 |
| 唯一跨层共享字段解析 | `codegen.mybatis3.SensitiveFieldResolver`，仅解析启用配置、精确物理列及最终 Java 字段，保持配置顺序和原失败文本 |
| 注解文本和 imports 描述 | `custom.annotations.SensitiveCheckDesc`，从 `SensitiveCheckConfiguration` 读取注解属性；`toAnnotation()` 不修改实例状态，可重复渲染 |
| 实体字段验证、注解装配与插件否决保护 | `codegen.mybatis3.model.SensitiveModelAnnotations`，由 `BaseRecordGenerator` 的模型插件回调后执行；负责匹配实际字段、校验类型和可写性并去重，不承担注解描述渲染 |
| 受检写方法标记 | `codegen.mybatis3.service.elements.SensitiveWriteMethodsElement`；`JavaServiceImplGenerator` 在关系注解/服务插件前补继承方法，插件通过后沿既有 elements 初始化流程验证实际方法并添加敏感及事务注解，否决时仍显式失败 |
| 前端字段元数据 | `plugins.vue3.Vue3OtherFilesPlugin.frontendFields` 在既有 TS 生成入口填充模板上下文，交由 `vue_module_type.ts.ftl` 转义并渲染；不独立创建前端项目 |

模型注解描述职责调整见[正式任务书第 8 节](task\select-for-update-task.md#8-敏感实体注解描述职责拆分2026-10-14)。仅拆分文本/imports 描述与字段验证/装配，不改变配置、生成产物、方法签名、开关、执行顺序及插件安全门禁；不保留兼容装配空壳。当前 DTD 仍为 `mybatis-generator-config_1_8_0.dtd`，历史 DTD 未修改。

无数据库定向回归入口：

```powershell
Set-Location 'D:\java\idea_projs14\generator\mybatis-generator'
mvn -q -pl mybatis-generator-core "-Dtest=SensitiveGenerationTest,CacheConfigurationResolverTest,CacheEnableAnnotationTest,JavaBeansUtilTest" "-Denforcer.skip=true" test
```

测试使用内存列元数据、实际 Model/Service 渲染、当前 DTD 和 TS 模板；注解消费编译也在内存完成。不运行业务生成器、不连接数据库、不写业务产物。业务受控再生成及宿主拦截/事务验证另行授权。

### 3.2 独立锁定查询（1.8.0）

本节是 `enableSelectForUpdate` 配置及消费契约入口；按第 1.1 节匹配实际 core 与当前 DTD。该 table attribute 默认为 `false`，严格接受小写 `true/false`，不修改历史 DTD。

```xml
<table tableName="dictionary_" domainObjectName="Dictionary"
       enableSelectForUpdate="true"
       enableSelectByPrimaryKey="true" enableSelectByExample="true">
    <generateModel generate="true"/>
    <generateSqlMap generate="true"/>
    <generateDao generate="true"/>
    <generateService generate="true"/>
</table>
```

Context 的有效运行时必须由工厂解析为标准 `IntrospectedTableMyBatis3Impl`（可省略 `targetRuntime`，显式内置名称忽略大小写，也可直接指定该标准实现的完整类名），且使用 `javaClientGenerator type="XMLMAPPER"`，配置模型、XML、DAO 和 Service 输出。预检使用实际工厂解析而非原始字符串精确比较；Simple/DynamicSql/Kotlin 虽然继承该基类，其实际生成链路不同，仍拒绝锁查询。自定义派生实现继续可用于普通生成，但不自动授予锁查询输出契约。支持可变 flat/conditional/hierarchical 模型，含复合主键、主键类和 BLOB 类；immutable、model-only、其他 runtime/Client 类型、缺失任一必需生成输出均分别失败，例如 `必须启用 Mapper/DAO 输出（generateDao）`、`必须启用 Service 接口输出（generateService）`，错误均带表名及 `enableSelectForUpdate`。启用主键查询却无主键、启用 Example 查询却不能生成 Example、两个普通查询开关都关闭时也失败，不静默漏生成锁方法。

#### 3.2.1 方法签名与产物

设完整查询实体类型为 `Record`（生成 BLOB 类时使用实际 `RecordWithBLOBs`），Example 为 `RecordExample`，主键类型为 `K1/K2` 或 `RecordKey`：

| 模型 | Mapper | 生成 Service 接口及实现 |
|---|---|---|
| 单主键 | `Record selectByPrimaryKeyForUpdate(K1 id)` | `ServiceResult<Record> selectByPrimaryKeyForUpdate(K1 id)` |
| 复合主键，无主键类 | `Record selectByPrimaryKeyForUpdate(@Param("key1") K1 key1, @Param("key2") K2 key2)` | `ServiceResult<Record> selectByPrimaryKeyForUpdate(K1 key1, K2 key2)` |
| 生成主键类 | `Record selectByPrimaryKeyForUpdate(RecordKey key)` | `ServiceResult<Record> selectByPrimaryKeyForUpdate(RecordKey key)` |
| Example | `List<Record> selectByExampleForUpdate(RecordExample example)` | `ServiceResult<List<Record>> selectByExampleForUpdate(RecordExample example)` |

实际参数名/类型以列内省结果为准。主键锁方法受普通 `enableSelectByPrimaryKey` 控制，Example 锁方法受普通 `enableSelectByExample` 控制；普通方法和 SQL 保持原样。独立 XML 返回普通基础/BLOB resultMap，不使用关联扩展 resultMap，避免通过关联查询隐含扩大锁查询范围。

额外生成 DAO `codegen` 包中的 `Gen{Domain}MapperLockQueryGuard`，所有产物需要一起部署。Service 方法与 XML bind 均调用该门禁；它是生成器维护的产物，不得人工修改。具体方法带中文参数、返回、事务/异常和缓存说明。

#### 3.2.2 事务、条件、缓存及分页

- 具体 Service 方法声明 `@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)`；锁在调用方既有事务结束时释放，不新建事务、不改变其隔离级别。门禁同时检测实际事务是否开启以及 `isCurrentTransactionReadOnly`，无事务或 read-only 时抛 `IllegalStateException`。宿主必须通过 Spring 代理并将目标 Mapper 路由到该事务的同一数据源；线程事务标志不能验证跨数据源路由、连接真实事务及被代理方法的自调用。
- Mapper 返回实体/列表，Service 仅以 `ServiceResult.success(...)` 包装正常返回；数据库异常直接向外传播并由事务处理，不能捕获后返回失败假装成功提交。
- Example 必须非空且至少有一个有效非空条件组。不接受 `distinct=true`、任何非 null `orderByClause`（包括空字符串）、原始 SQL 条件或空列表 `IN/NOT IN`。条件仅接受内省非 BLOB 列与标准 `is null/is not null/=/<>/>/>=/</<=/like/not like/in/not in/between/not between` 的精确组合，列别名和分隔符按生成 Example 一致处理。业务使用标准生成 Criteria 方法；禁止通过自定义 Example/Criteria 子类、可变条件并发修改或插件替换 where 片段来规避门禁。
- 非空条件不保证锁范围小，不自动添加租户、逻辑删除或数据权限约束；业务负责明确条件、授权、索引、行数上限与锁顺序。禁止以 `is not null` 等宽泛条件当作“已自动限制行数”。
- XML `useCache=false` 禁用 MyBatis 二级查询缓存，`flushCache=true` 在每次执行前清理既有一级/二级缓存，防止普通查询缓存命中跳过数据库锁。Service 无 `Cacheable` 等缓存注解；宿主自定义缓存/查询替换拦截器须另行验收。
- XML bind 也校验门禁，直接 Mapper 调用不能绕过事务或条件校验。`PageHelper.getLocalPage()!=null` 时明确拒绝，包括 `startPage` 与 `orderBy` 的线程状态，不自动清除调用方状态。调用方完成/清理原分页作用域后，才可调用锁定查询。生成方法不含分页参数，不生成 RowBounds 变体；使用原始 SqlSession 显式 RowBounds、其他分页插件/自定义拦截器不属于受支持调用契约，不得将此边界理解为通用插件安全保证。

#### 3.2.3 方言与隔离边界

| 方言 | 生成锁语法 | 已完成验证 |
|---|---|---|
| MySQL、MariaDB、PostgreSQL、Oracle、H2 | 查询末尾 `FOR UPDATE` | 离线生成字符串分支与 `databaseId` 检查；MySQL 分支完成实际 MyBatis XML/动态 SQL 解析 |
| SQL Server、SQL Server 2005 | 表引用 `WITH (UPDLOCK, HOLDLOCK)` | 离线生成及 SQL Server 分支实际 MyBatis XML/动态 SQL 解析 |
| 其他 `DatabaseType`，含 SQLite、OTHER | 无通用等价回退，明确拒绝 | 遍历枚举全部拒绝分支；不借用受管关系先 INSERT 获取 SQLite 写锁的特殊实现 |

预检遍历 Context/table 合并并由内省加入当前连接方言后的完整 `additionalDbTypes`。每个受支持方言产生明确 `databaseId`，消费方须配置匹配 `DatabaseType.code` 的 MyBatis databaseIdProvider；不提供没有 databaseId 的危险默认分支。配置任一未核对方言会在生成前失败，并提示表及方言。

此处验证的是生成语法与执行门禁，不是数据库服务器实测。MySQL/InnoDB 锁定读不能推广为所有方言 REPEATABLE READ 均返回最新提交版本；例如 PostgreSQL REPEATABLE READ 遇到并发版本变化可能抛序列化失败。SQL Server HOLDLOCK 也可能影响锁范围及隔离语义，不等同于其他数据库的行锁行为。业务必须在实际驱动、隔离级别、索引和数据源事务配置下验证竞争、超时、死锁、可见版本及重试策略。

#### 3.2.4 验证与再生成

正式离线 suite：`SelectForUpdateGenerationTest`，15 项用例覆盖 DTD/无 DTD Parser、默认关闭与普通产物不变、配置失败、所有方言预检、复合主键/主键类/BLOB、中文契约、JavaCompiler 内存编译、真实 Spring 代理的非只读既有事务、原始条件/分页拒绝、真实 PageInterceptor，以及 MyBatis XML/databaseId 和无数据库执行器的一级/二级缓存绕过。另验证 Rules 的全部模型实现、代理否决传递、独立元素接入、插件默认兼容及短路顺序，并以重构前真实输出的 15 个 SHA-256 验证三种模型的五层生成文本（仅统一换行）保持一致。过程与命令记录见[实施任务书](task\select-for-update-task.md)。

升级实际执行 core 后，业务消费者先评审需要启用的表和方言，再用当前 DTD 受控重新生成 Model/Example（按需）、Mapper、XML、Service 和新增门禁类。不得只手改业务生成 XML 或遗漏门禁类；已取消完整覆盖标记的人工 Service 扩展仍需人工按新契约适配。该扩展不自动替换业务 revision 路径，不执行业务生成、DDL、权限、菜单或部署。

架构入口：

- `Rules.generateSelectByPrimaryKeyForUpdate/generateSelectByExampleForUpdate` 统一生成判断；接口默认实现保持既有 Rules 实现兼容，`RulesDelegate` 传递独立锁方法否决并尊重代理的普通查询限制。
- `JavaMapperGenerator` 初始化并执行 `SelectByPrimaryKeyForUpdateMethodGenerator`、`SelectByExampleForUpdateMethodGenerator`；`XMLMapperGenerator` 按既有方言顺序初始化对应两个 `*ElementGenerator`，共用 `AbstractSelectForUpdateElementGenerator` 的 XML 结构。
- `JavaServiceGenerator` 经 `ServiceMethods` 获取签名；`JavaServiceImplGenerator` 通过 `AbstractServiceElementGenerator` 的初始化流程执行 `SelectByPrimaryKeyForUpdateElement`、`SelectByExampleForUpdateElement`。服务实现仍只添加强制事务、门禁及 Mapper 调用，不复用写入或批处理回调。
- `org.mybatis.generator.codegen.mybatis3.SelectForUpdateValidator` 仅负责内省后完整配置预检，保留生成侧而非配置模型层；`org.mybatis.generator.dbstrategy.SelectForUpdateDialect` 维护预检与 XML 共享的锁 SQL 分组；`SelectForUpdateGuardGenerator` 仅维护门禁产物及稳定命名。签名、实际模型和参数逻辑归 `ServiceMethods`，不存在跨层集中装配器。配置入口仍为 `TableConfiguration` 与 `MyBatisGeneratorConfigurationParser`。

锁定查询专用插件回调为 `clientSelectByPrimaryKeyForUpdateMethodGenerated`、`clientSelectByExampleForUpdateMethodGenerated`、`sqlMapSelectByPrimaryKeyForUpdateElementGenerated`、`sqlMapSelectByExampleForUpdateElementGenerated`。均为 `Plugin` 默认返回 `true` 的方法，由 `CompositePlugin` 按配置顺序传播，首次 `false` 短路；两个 XML 回调逐方言执行。普通 select 回调不接收锁定方法，避免已有缓存/分页插件改变锁查询契约，也不借用 update/batch 回调；既有整接口/整文档/整服务生成回调不变。插件主动否决时需自行协调 Mapper/XML/Service 产物，保持事务、缓存、条件及分页门禁，不以单层删方法替代完整生成配置评审。

## 4. 列级配置

**实践入口：** 字段类型、长度、默认值与页面/业务行为应联合评审，不能只填 XML 属性。按[第 20 章](#20-约定驱动配置与实践建议)选择复用约定、显式配置或扩展；字段命名及 `apply_date` 的分层默认值事实统一见[数据库规范 §4.5、§4.6](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-core-db\src\main\resources\docs\database-authoritative-spec.md#45-面向生成与业务使用的字段设计实践)。

| 节点 | 含义 | 真实行为 |
|---|---|---|
| `columnOverride` | 覆盖列元数据 | 可改 `property`、`javaType`、`jdbcType`、`typeHandler`、长度、注释、对齐；`multiValue="true"` 声明逗号分隔多值列，见 [4.1.2](#412-逗号分隔多值列multivalue)。 |
| `ignoreColumn` | 忽略单列 | 不出 SQL / 不出属性。 |
| `ignoreColumnsByRegex` | 正则忽略列 | 支持 `except` 白名单。 |
| `generatedKey` | 生成列策略 | 适合序列/identity。 |

### 显式置空的选择性更新（1.8.0）

```xml
<columnOverride column="publish_user_id" explicitNull="true"/>
```

`explicitNull` 默认关闭，只接受 `true` 或 `false`；按精确物理列名声明，必须对应唯一、可空、非主键的普通可写列。生成列、自增列、版本列及受控审计列不支持；支持 MyBatis3 `XMLMAPPER` 和可变基础实体。分层模型仅支持位于基础实体中的列，父类字段或单独 BLOB 子类字段不能使用。启用批量更新时要求单个 `id_` 主键、Java 属性名为 `id`。

对声明字段（按最终 Java 属性名确定方法名）生成 `markPublishUserIdNull()`、`isExplicitNullPublishUserId()` 和 `clearPublishUserIdNull()`。标记方法将属性置为 null 并设置服务端标志；查询方法和标志使用 `@JsonIgnore`，标志为 transient 且不生成 setter。若同一实体实例重用、改为写入非空值，须先调用 `clearPublishUserIdNull()` 再赋值；未标记时 null 仍表示选择性更新不修改该列。该标志不由 VO 或页面生成，也不代替服务端业务校验。

标记仅影响生成的 `updateByPrimaryKeySelective`、`updateBatchByPrimaryKey` 和 `insertOrUpdate` 更新分支：写入 SQL NULL 而非跳过该列；upsert 的插入分支仍按原有选择性插入及数据库默认值处理。启用该能力的表，其批量更新普通列使用 `CASE ... ELSE 原列 END` 保留混合批次中未指定字段的旧值；未启用的表保持原有输出。其他更新入口、直接 SQL 和调用方自行生成的 SQL 不自动支持该标记。

SQL 逐方言沿既有 upsert 分组生成；不支持的方言沿用原有显式失败行为。对于启用表，插件不得否决或修改受保护的三种更新语句，否则生成失败；其他不影响这些语句和 Mapper 命名空间的文档级插件改动不受限制。生成器离线回归不等于业务重新生成、目标数据库执行或宿主验收。

### 4.1 文本列的逻辑 JSON 契约（Jackson 3）

物理 TEXT/VARCHAR 列如承载现有 JSON 展示契约，使用已有 `columnOverride/property` 扩展配置：

```xml
<columnOverride column="json_content">
    <property name="logicalType" value="JSON"/>
</columnOverride>
```

`logicalType` 当前仅接受 `JSON`（大小写不敏感），其他非空值明确报错。若 Java 类型为 `String`，保留现有 `JsonRecordSerializer` 序列化契约，不增加数据库 TypeHandler；若 Java 类型为 Jackson 3 `JsonNode` 或 DTO，生成器配置 `JacksonJsonTypeHandler`，由 MyBatis 按类型读写 JSON 文本。未配置的普通 TEXT 列不自动视为 JSON；物理 JSON 列保留自动识别。日期格式注解仍使用官方 `com.fasterxml.jackson.annotation.JsonFormat`。

### 4.1.1 跨方言结构化 JSON 字段

结构化 JSON 使用明确的 Java 类型和 JDBC 文本类型，并通过 columnOverride 现有属性接入生成器：

```xml
<columnOverride column="payload"
                javaType="tools.jackson.databind.JsonNode"
                jdbcType="LONGVARCHAR">
    <property name="logicalType" value="JSON"/>
</columnOverride>
```

非 `String` JSON 列缺省绑定 `com.vgosoft.mybatis.typehandler.JacksonJsonTypeHandler`；显式 `typeHandler` 可覆盖默认值。该 Handler 通过 Jackson 3 编解码，并将畸形 JSON 作为 JDBC 映射错误抛出。`String` 字段保持既有行为，不会自动转换为树对象。

JSON Schema 输出按目标 `DatabaseType` 将逻辑 JSON 映射到文本型列，例如 MySQL 系列 `LONGTEXT`、PostgreSQL 系列 `TEXT`、SQL Server `NVARCHAR(MAX)`、Oracle/DM/DB2 系列 `CLOB`。其他未能分类的 `OTHER` 必须配置 `jsonStorageType`，例如：

```xml
<columnOverride column="payload" javaType="tools.jackson.databind.JsonNode" jdbcType="LONGVARCHAR">
    <property name="logicalType" value="JSON"/>
    <property name="jsonStorageType" value="CLOB"/>
</columnOverride>
```

`DatabaseIntrospectorFactory` 为全部枚举 `DatabaseType` 提供 DDL profile；未具备专用 SQL 方言实现的类型使用通用 DDL 模板，目标数据库仍须以其厂商文档/隔离环境验证输出脚本。文本存储的基础读写不代表具备原生 JSON 运算符、路径查询或索引支持；这些能力需另行按方言验证。

对于保留既有字段/注解及业务扩展的局部迁移，测试源码中的 `org.mybatis.generator.codegen.mybatis3.vo.OfflineJsonVoGenerator` 提供无连接的离线 bootstrap 入口：

```text
java -cp "<generator test classpath>" org.mybatis.generator.codegen.mybatis3.vo.OfflineJsonVoGenerator <generatorConfig.xml> <schema.sql> <existingVo.java> <stagingVo.java>
```

它只读取单表 `CREATE TABLE IF NOT EXISTS` schema 文本及列级配置，以带生成标记的已有 VO 作为扩展模板，通过同一插件重新生成 JSON 序列化注解。它不调用 JDBC，不执行 SQL，不解析外部 DTD，不执行配置中的前端/SQL/其他生成开关。模板字段必须能匹配 schema，配置的逻辑 JSON 列必须全部匹配单独声明的 String 字段及已有 `JsonRecordSerializer` 契约；自定义序列化器、缺列、未匹配配置均拒绝覆盖。

输出必须使用不同于输入的 staging 文件。应用前必须比较差异并检查源文件未被并发修改；非序列化注解、字段、方法、长度/展示规则、生成标记保持原样。此入口是局部契约再生成，不是全模型生成，也不能用于把历史 VO 元数据宣称为当前物理 schema；它不能重建缺失的业务扩展模板。

### 4.1.2 逗号分隔多值列（`multiValue`）

字符列按 `a,b,c` 存储多个值（元素不含空格、首尾无逗号、无重复）时，在 `columnOverride` 上声明：

```xml
<columnOverride column="expend_item" multiValue="true"/>
```

| 生成物 | 行为 |
|---|---|
| ViewVo `@ViewTableMeta`/`@LayuiTableMeta` 的 `filters`/`querys` | 该列条目自动输出 `@CompositeQuery(..., multiValue = true)`；前端过滤器比较符为 `ANY`/`ALL`/`NONE`/`EXACT`。显式配置 `operators` 时必须是这四者的子集，否则生成期报错 |
| Controller `buildExample` | 多值列恒以 `MultiValueConditions.any(...)` 逐项任一命中；其他字符列值含逗号时同样走 `any(...)`，不再生成 `xxxRegexp` |
| Controller list/export | 以 `ParameterUtil.parseFilter(..., XxxViewVo.class)` 解析过滤参数，多值项装配为绑定条件 |
| Example / Mapper XML | 生成 token 族条件（逐项 LIKE、ANY、NONE、元素个数），按 `_databaseId` 输出 mysql/mariadb、postgresql/h2/oracle/db2/dm、sqlserver 三组方言分支，未支持方言经 `QueryDialectGuard` 显式失败 |

约束与限制：
- 只能声明在字符列上，非字符列生成期报错。
- 生成代码依赖的 `BoundCondition`/`LikePattern`/`BoundConditionGroup` 位于 vgosoft-core `com.vgosoft.core.util`，上游模块可生成。但 `buildExample` 与 list/export 引用的 `MultiValueConditions`/`ParameterUtil` 在 vgosoft-web2，生成 Controller 的模块必须依赖 vgosoft-web2；vgosoft-web2 的上游模块（如 vgosoft-system）不应生成 Controller。
- 生成 Controller 且存在字符列时，几乎所有表的 Example/Mapper 都会包含 token 族成员。升级生成器后须重新生成，旧产物引用 `com.vgosoft.web.utils.BoundCondition` 的须一并重生成。
- 匹配语义、请求格式与 search 关键词拆分见 vgosoft-web2 [前端能力规范 §6.7.1](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-web2\src\main\resources\docs\frontend-business-capabilities-spec.md#671-逗号分隔多值字段与快速检索关键词)。

### 4.2 授权业务扩展快照的 Jakarta 再生成

只有明确授权当前完整业务实现作为离线模板时，才可使用测试源码入口 `org.mybatis.generator.codegen.mybatis3.vo.OfflineJakartaTemplateGenerator`。它使用 JavaParser 保留词法布局、Java DOM 类型输出，仅支持显式 `javax.annotation.Resource`、`javax.validation.constraints.AssertTrue` import 迁移到对应 Jakarta 类型；保留方法体、注解参数和生成标记，不改 JDK javax 类型、JSR305、字符串或注释。

```text
java -cp "<generator test classpath>" org.mybatis.generator.codegen.mybatis3.vo.OfflineJakartaTemplateGenerator stage <businessRoot> <snapshotRoot> <stagingRoot> <manifest.properties>
java -cp "<generator test classpath>" org.mybatis.generator.codegen.mybatis3.vo.OfflineJakartaTemplateGenerator apply <manifest.properties>
```

`stage` 只处理 `src/main/java` 下具有生成标记且引用上述类型的源码，创建完整快照、生成结果及 SHA-256 manifest；输出目录必须与业务目录隔离，不覆盖已有快照。检查 staging diff 后才能运行 `apply`：它重新验证整个批次的源文件、快照、结果哈希，并重新执行生成验证后受控复制。源文件被其他流程修改时拒绝覆盖。此流程不连接数据库、不执行 XML 配置、不生成 Mapper/SQL/前端；普通生成模板继续采用现有 Jakarta 类型输出。

## 5. Java 模型 / VO

### 5.0 使用生成 Entity 注解读取表与列元数据

设计或开发阶段若要从已有实体确认“实体对应哪张物理表、Java 属性对应哪个物理列、列上记录了哪些描述/建模属性”，优先检查具体生成 Entity 的 `@TableMeta` 与字段 `@ColumnMeta`，无需仅凭类名、属性名或 VO 命名推测。属性的完整含义、当前生成来源与限制见[生成器权威说明 §2.1.1](generator-authoritative-spec.md#211-实体物理表与列元数据注解)。

- `entityClass.getDeclaredAnnotation(TableMeta.class)` 获取该 Entity 声明的表元数据；`value()` 为物理表名，`alias()` 为生成配置中的表别名。优先读取声明注解，避免 `@Inherited` 将父类表注解误用于具体实体。其余 `descript`、`beanname`、`summary`、`voClass`、`superClass`、`superInterfaces` 是生成器提供的描述或模型信息，按字段语义使用。
- `ColumnMeta` 位于字段，不是类注解。遍历具体 Entity 及各父类的 `getDeclaredFields()`，每个带 `ColumnMeta` 的字段以 Java 字段名作为 property、以 `ColumnMeta.value()` 作为物理列名；`type()`、`nullable()`、`size()`、`scale()`、`pkid()`、`description()`、`remarks()` 等提供已生成的列描述。`ColumnMeta` 上的 `@Inherited` 不会继承字段注解，故不能只扫描子类声明字段。
- 有基础工具依赖时，可复用 `VReflectionUtil.getAnnotationFields(entityClass, ColumnMeta.class)` 获取类及父类的注解字段；否则按上述层级遍历实现。对需稳定顺序的场景按 `order()` 排序并补物理列名/property tie-break；`order` 是元数据顺序，不保证 SQL 参数顺序。
- 读取前确认目标为持久化 Entity，并检查 `TableMeta` 缺失、重复物理列映射和父类映射完整性。生成的 VO 字段也可能带 `ColumnMeta`，但通常没有类级 `TableMeta`，不能把 VO 当作表身份入口。

JDK 反射的最小读取形状如下；正式实现还应校验注解存在、重复映射及字段是否属于持久化模型：

```java
TableMeta tableMeta = entityClass.getDeclaredAnnotation(TableMeta.class);
if (tableMeta == null) {
    throw new IllegalStateException("实体缺少 TableMeta");
}
for (Class<?> type = entityClass; type != null && type != Object.class; type = type.getSuperclass()) {
    for (Field field : type.getDeclaredFields()) {
        ColumnMeta columnMeta = field.getDeclaredAnnotation(ColumnMeta.class);
        if (columnMeta != null) {
            String property = field.getName();
            String physicalColumn = columnMeta.value();
        }
    }
}
```

适用场景包括：需求/设计阶段盘点既有 Entity 的表列映射和列说明；实现通用的实体元数据展示或依据持久化字段作字段级处理；检查某实体是否具备所需列描述。基础包已有 `AbstractMybatisBGService` 作为复用实例：查询构建器未显式指定时，从实体注解取得表与字段默认映射。若类/字段缺少注解（例如在 `generateModel` 上配置 `noMetaAnnotation=true`），明确转查生成配置、生成源码或数据库权威元数据，不从 Java 命名规则猜测。

**能力边界：** 这些注解是表/列元数据快照，不是完整生成配置或数据库 schema。它们不能单独说明 catalog/schema、索引/唯一约束、外键、identity/generated-always、所有 table/context 开关、最终 SQL、`databaseId`、插件变更或 Mapper statement 的 allow/reject 执行规则。判断要生成哪些文件/方法、实际写入列、逻辑删除行为、SQL 执行许可时，仍须检查实际 `generatorConfig.xml`、生成产物及运行契约；判断数据库真实结构或目标环境状态时，仍以 DDL/数据库权威来源与获准核验为准。页面展示/编辑/过滤/排序布局应读 View VO 上的 `ViewTableMeta`/`ViewColumnMeta` 与视图配置，不从 Entity 的 `ColumnMeta` 推导。

| 节点 | 含义 | 备注 |
|---|---|---|
| `generateModel` | 实体类生成 | `enableChildren` 依赖 `parent_id`。 |
| `generateVo` | VO 总控 | 控制 `modelVo/createVo/updateVo/viewVo/excelVo/requestVo`。 |
| `modelVo` | 查询/展示 VO | 默认排除抽象父类字段。 |
| `createVo` | 新增参数 VO | 可指定必填列、选择性创建。 |
| `updateVo` | 更新参数 VO | 可指定必填列、选择性编辑。 |
| `requestVo` | 查询参数 VO | 支持分页参数和查询片段。 |
| `viewVo` | 列表/详情 VO 与视图元数据 | 控制 ViewVo 字段及列表列、查询/过滤、默认排序和菜单元数据；详见第 5.3 节。 |
| `excelVo` | 导入导出 VO | 导入字段与导入流程见第 5.1 节，导出字段与接口见第 5.2 节。 |
| `excelImport` | Excel 导入工作流（预览+直写） | 独立 opt-in；资源限制、双端点及监听器钩子契约见第 5.1.1 节。 |
| `generateCachePo` | 缓存 PO | 常用于字典值映射。 |
| `overridePropertyValue` | 值转换字段 | 生成 `Text`/展示字段或注解映射。 |
| `additionalProperty` | 附加属性 | 给 VO 增加新字段。 |

### 5.1 `excelVo` 导入字段与生成行为

`excelVo` 是导入与导出的共同开关，不是独立的“仅导入”开关。必须同时启用父级 `<generateVo generate="true">`；`excelVo generate="false"` 时，导入/导出 VO、导入模板、导入端点及导出端点均不生成。首次配置时建议显式写出 `generate` 和导入字段范围：

```xml
<generateVo generate="true">
    <excelVo generate="true"
             importIncludeColumns="code,name,category_id"
             importIgnoreFields="id,version"/>
</generateVo>
```

`importIncludeColumns` / `importExcludeColumns` 使用数据库物理列名；`importIgnoreFields` 使用 Java 属性名。它们与 `includeFields`、`excludeFields`、`ignoreFields` 不同，后者控制导出 Excel VO：

| 属性 | 作用 | 生效规则 |
|---|---|---|
| `importIncludeColumns` | 指定导入 VO 的数据库列集合 | 非空时只按所列物理列生成导入 VO 字段，并按配置顺序处理；不存在的列不生成。全局 VO 排除列仍然生效，不能通过 include 重新加入。 |
| `importExcludeColumns` | 从导入 VO 排除数据库列 | 仅在 `importIncludeColumns` 为空时生效；配置 include 后此项不再筛选。 |
| `importIgnoreFields` | 标记不参与 Excel 导入的导入 VO 属性 | 使用 Java 属性名；生成字段仍保留在 VO 中。启用 `EasyExcelAnnotationPlugin` 时，字段添加 `@ExcelIgnore`；生成的模板样例也跳过这些属性。它不等同于从 Entity 映射或数据库写入列中移除字段。 |
| `includeFields` | 指定 Excel 导出 VO 的 Java 属性集合及顺序 | 非空时只生成所列属性，并按该列表顺序生成；字段不存在或重复时生成明确失败。它优先于 `excludeFields`。 |
| `excludeFields` | 从 Excel 导出 VO 排除 Java 属性 | 仅在 `includeFields` 为空时生效；`generateVo` 全局排除列也会参与筛选。 |
| `ignoreFields` | 将导出 VO 属性标记为 Excel 忽略字段 | 属性始终物化保留在生成的 VO 中（即使未列入 `includeFields`），但由 Excel 忽略；适用于字典/转换字段需要源属性做序列化解析但不应单独导出的情形。 |

`includeFields` 同时限定范围并按列表顺序生成 Excel VO 字段；该顺序进入生成字段及列元数据；`viewVo.defaultDisplayFields` 只控制列表显示，不能代替导出顺序配置。字典/转换字段有两种等价写法：直接把派生文本字段名（如 `expendItemText`）列入 `includeFields`，此时只需把其 source 源字段列入 `ignoreFields` 即可保留隐藏供解析；或者把源字段名列入 `includeFields` 并同时标记 `ignoreFields`，生成器会在该位次自动派生文本导出列（源列隐藏）。

除上述筛选外，`generateVo` 的全局排除列仍参与导入字段筛选；`excelVo` 自身的附加属性配置也可能增加导入 VO 字段。修改配置后应检查实际生成的 `ExcelImportVo`、模板字段和 mappings，不仅依据配置文本推断最终字段集合。

启用后，生成器在 Controller 基础路由下提供 `GET import/template` 和 `POST import`，并生成 `<Entity>ExcelImportVo`、模板样例方法及 VO/Entity 映射。模板样例方法可在生成的可扩展 Controller 子类中重写；导入监听器工厂 `getImportReadListener` 也可在子类扩展。以上扩展点不改变默认导入流程的事务或业务语义。

模板表头可复用 `generateHtml` 中对应物理列的 `htmlElementDescriptor` 配置：`tips` 写入表头批注；未设置 `tips` 时使用物理列注释作为回退说明。`dataSource="DictEnum"` 且配置了枚举类的固定选项，会按枚举声明生成单元格下拉；实现 `IBaseEnum` 的枚举使用 `code()` 作为实际导入值，其他枚举使用常量名。动态数据源（如 `Dict`、组织或用户）不生成下拉，选项不会写入模板数据行。模板仍保持原有表头结构；无说明、无固定选项的列不增加元数据。`importIgnoreFields` 指定的字段不生成说明或下拉；自定义非物理附加字段没有物理列注释回退。

**默认导入边界：** 当前生成的 `POST import` 保存上传文件到本地 `upload` 路径后解析 Excel，再将行映射为 Entity 并逐条调用 `insertOrUpdate`；成功数按实际成功项计数。该端点依赖表级 `insertOrUpdate` 方法，要求 `enableInsertOrUpdate` 不为 `false`，否则配置校验失败、生成中止。因此它可能更新已有数据，且代码没有为整份文件提供全有或全无事务保证，某些行成功、其他行失败时已成功行不会因该接口而自动回滚。默认配置也没有通过上述字段属性定义预览/确认、仅新增、业务级重复检查、文件/行数限制或预览过期控制；不能把通用导入端点直接当作这些业务契约的实现。需要预览后确认、严格整批原子性或特定业务校验时，应先设计可验证的共享生成器扩展契约和业务实现，不要仅开启 `excelVo`。

### 5.1.1 显式 Excel 导入工作流（预览 + 直写双端点）

`excelImport` 是与 `excelVo` 分离、默认关闭的导入工作流配置。启用时仍须启用父级 `<generateVo generate="true">`，并生成 Java Controller、Service 及 Service 实现；直写端点调用 `insertOrUpdate`，表级 `enableInsertOrUpdate` 须不为 `false`，否则配置校验失败；当前 `mybatis-generator-config_1_8_0.dtd` 中的全部资源限制均为必填正数。`maxInputBytes` 不能超过 `Integer.MAX_VALUE`，`maxEntryBytes` 不能超过 `maxExpandedBytes`：

```xml
<generateVo generate="true">
    <excelImport generate="true"
                 importIncludeColumns="code,name,category_id"
                 importIgnoreFields="id,version"
                 importRequiredParams="categoryId"
                 maxInputBytes="10485760"
                 maxExpandedBytes="52428800"
                 maxEntryBytes="10485760"
                 maxZipEntries="256"
                 maxRows="1000"
                 maxErrorMessages="100"/>
</generateVo>
```

限制值必须由使用方根据上传并发、内存预算和业务容量显式确定；示例值不是通用安全默认值。`VgoFesodSheet` 会按原始文件字节上限暂存文件，因此 `maxInputBytes` 同时是单个导入文件的内存上限。ZIP 展开字节、单条目字节和条目数限制作用于 XLSX 预检；数据行数和解析错误条数由有界读取器限制。当前 Excel 插件的有界接口仅接受 XLS/XLSX 文件签名。

`importIncludeColumns` / `importExcludeColumns` 使用数据库物理列名，`importIgnoreFields` 使用 Java 属性名，`importRequiredParams` 使用 Java 属性名（可选，逗号分隔）；筛选及全局 VO 排除规则与 `excelVo` 导入 VO 一致。`excelImport` 生成独立工作流使用的 `<Entity>ExcelImportVo`、映射方法、导入模板和两个 Controller 端点：`POST import/preview`（行级预览，结果返回不写库）与 `POST import`（一次性直写，行错误非空时整体失败）均为 multipart，沿用导入权限及系统日志声明。业务层必须依赖提供 `VgoFesodSheet.readBounded`、`BoundedReadResult.errors` 结构化错误和 `com.vgosoft.plugins.excel.pojo.vo` 导入 DTO 的 Excel 插件版本。

导入模板沿用第 5.1 节相同的 `tips` 批注、物理列注释回退及固定枚举下拉规则，不另增模板配置项。两种模板均由字段名对齐 Excel 表头，`@ExcelIgnore`/`importIgnoreFields` 排除的字段不接收元数据；固定枚举下拉候选值须与导入 VO 接受的实际值一致。说明来源、动态数据源和非物理附加字段边界见第 5.1 节。

生成的 Service 接口包含 `previewExcelImport(MultipartFile)` 与 `parseExcelImport(MultipartFile, EntityExcelImportVo param)`：后者为预览/直写共用的有界解析入口，按配置构造 `ImportReadLimits` 并调用 `VgoFesodSheet.readBounded`，监听器取自受保护工厂钩子 `createExcelImportReadListener(param)`——默认返回无业务处理的裸 `DefaultReadListener`，业务子类只重写该钩子即可为两个端点同时注入校验/转换逻辑，无需重写公开方法。监听器恒定收集结构化行错误（`DefaultReadListener` 的 `recordError(rowNumber, field, message)` 或既有 `errorMsg` 字符串按「第N行」前缀兜底解析），不抛出；行错误经 `BoundedReadResult.errors` 返回，由端点决策。

预览入口 `previewExcelImport` 调用共享解析后委托 `createExcelImportPreview(rows, errors)` 组装 `VgoExcelImportPreviewVo`（默认直接返回行与错误，不签发凭证）；业务子类仅在有额外预览加工需求时重写该钩子。直写端点先按 `importRequiredParams` 逐个校验 `param` 中非空关联参数（未配置时可从其他表 `htmlElementInnerList` 的 `sourceBeanName`+`relationField` 引用自动推导，显式配置优先），再共享解析：`errors` 非空即整体失败不写库，通过后逐实体 `insertOrUpdate` 并返回成功计数，保持旧直导响应契约。`ExcelImportVo` 还会按与 ViewVo 同一套「描述符→转换属性」推导生成 `@Dict`/`@DictData` 等注解的同名显示属性（标注 `@ExcelIgnore`），使预览/直写响应序列化时与查询管线同口径解析显示值；描述符表达不了的特殊转换字段由业务监听器手工回填。

生成器内部由 `ServiceMethods.getPreviewExcelImportMethod`、`getParseExcelImportMethod` 统一构建方法签名、参数说明、异常声明及依赖导入；`JavaServiceGenerator` 使用接口模式，`ExcelImportWorkflowElement` 使用实现模式，再补充覆盖注解及方法体。业务扩展钩子仍由 `ExcelImportWorkflowElement` 生成，配置与对外契约不变。

未配置或关闭 `excelImport` 时，非 Sensitive 表既有 `excelVo` 输出不变。Sensitive 启用时，即使未配置导入工作流，旧的逐行 `POST import` 也会被抑制；`excelVo` 的导出及模板能力保留。只有显式启用 `excelImport` 才生成 `import/preview` 与新契约 `import` 端点。若同时启用 `excelVo` 和 `excelImport`，Excel 导出能力仍由 `excelVo` 提供，旧式逐行 upsert 导入实现被替换为共用有界解析与结构化错误契约的新直写端点。缺少任一必需限额、限额非正数或边界不一致时，配置解析/校验明确失败，不使用安全形态未知的默认值。

### 5.2 个性化导出接口与接入

当规则启用 `excelVo` 时，`ExportElementGenerator` 为单列 `String` 主键表生成以下端点（均相对于 Controller 基础路由）：

| 方法/路径 | 输入/输出 | 兼容性 |
|---|---|---|
| `GET export` | 原 `ids` 列表，旧 Excel 下载 | 保留原调用；主键属性从内省获取，不写死 `id` |
| `GET export/options` | `ResponseResult<VgoExportOptionsViewVo>`，包含 columns、sortFields、formats、maxRowsByFormat、defaultMaxRows、scopes、maxScopeIds（500） | 与 POST 共享原 `export` 权限、系统日志和 OpenAPI 声明 |
| `POST export` | `VgoExportRequestVo<该表实际列表查询类型>`；响应为文件流 | 同时验证 Default/ValidateQuery 组并沿公共 VO 的 `@Valid` 级联；`query` 和 `options` 必填且再次显式判空；新增接口，不改变列表接口 |

宿主须升级到提供 `com.vgosoft.plugins.excel.pojo.vo` 导出 VO、`ExportSupport` 与 `VgoFesodSheet.export(response, options, ExcelVo.class, Iterable<List<ExcelVo>>)` 的 Excel 插件。生成器只组装查询、内省白名单与批次，不实现格式编码；格式与列 schema 以[Excel 插件权威说明](D:\java\idea_projs6\vgosoft-plugins\vgosoft-excel\src\main\resources\docs\vgosoft-excel-authoritative-spec.md)为准。

- `query` 按 RequestVo → modelVo → entity 的现有列表规则选择；存在 `filterParam` 时沿用 POST 列表的解析入口。执行 `buildExample` 前清除 `anyWhereCondition/orderByClause`，并将已有权限/删除绕过字段设为 `false`；构造后的 Example 也强制设为 `false`。业务子类重写 `buildExample` 必须继续维护授权与逻辑删除语义。
- 个性化导出继续使用不含 BLOB 列的 `selectByExample`；内省归类为 BLOB 的列（包含 LONGVARCHAR）及 Excel 配置中以其为来源的派生字段从接口元数据中排除，请求这些字段会在查询前报错。实际允许列是公共 Excel schema 与生成的可查询字段限制的交集；不得仅依据 ExcelVo 注解承诺大字段已查询。旧 GET Excel 接口不扩展为大字段加载接口。
- `options.scope` 为 `all/page/selected`；页面、选中范围分别传 `pageIds/selectedIds`。元数据 `maxScopeIds=500` 明确约束 ID 范围为 1–500 个不重复主键（还须满足格式配置上限），客户端不能用 `maxRowsByFormat` 推导选中 ID 上限；全部 OR 分支追加同一主键约束。在同一数据库查询内执行白名单排序，不分块后用 Java 排序，避免改变数据库排序规则。先查询并核对全部 ID，缺失、删除或不可见记录直接报错，不导出剩余子集；无自定义排序时恢复客户端 ID 顺序，再应用 `maxRows`。该 ID 上限限制单次 IN 参数量，不代替宿主对其他复杂筛选参数总量的数据库限制。
- 多个 OR 分支会重复绑定 ID 参数；生成器额外检查 `ID 数 × OR 分支数 <= 1000`，超出则在查询前明确报错，不通过截断 ID 或改变条件范围降级。任意自定义复杂筛选仍须由宿主约束其他参数数量。
- `options.sorts` 只接收属性名和方向，不接收 SQL。属性映射到内省获得的物理列（保留别名与配置分隔符），由公共 helper 验证方向和生成 ORDER BY；默认顺序取 sort/create_time/update_time 列，并追加主键，保证分页稳定。
- `maxRows` 默认值由公共 VO 提供（10000）；PDF 请求必须主动设为不超过 5000，其他格式不超过 50000。校验发生在查询前。`all` 每批最多 500 行，通过 PageHelper 分页，不生成方言专属 LIMIT；输出必须在当前请求同步消费批次。查询异常向外抛出，每次查询与输出退出均清理 PageHelper 线程上下文。此机制不是异步导出任务，也不承诺并发修改期间的数据库快照一致性。
- 无主键、复合或非字符串主键表不会生成这些导出端点，生成日志给出警告；不得用固定 `id` 回退。现有 Vue3 主列表模板使用框架 `VgoTableView`，导出上下文由框架统一收集；不手改已生成的 UI 或新增旧版 `ServiceApi.exportSelect` 调用。
- 旧完整列表模板 `vue_module_list.all.vue.ftl` 给 `vgo-table` 显式绑定 `exportBasePath=restBasePath`；该路径来自表配置，不能从 `apiObj` 函数反推。框架处理 `top-custom-export` 时通过 `tableRef.openExport(basePath?)` 打开选择器，空选择仍能打开并选择全量/当前页范围，模板不添加“必须选中行”的前置判断。框架统一收集当前 query、pageIds、selectedIds；导出计划资源键使用去掉首尾斜杠的标准资源路径。

回归入口：`mvn -pl mybatis-generator-core "-Dtest=ExportElementGeneratorTest" "-Denforcer.skip=true" test`，覆盖类型回退、主键边界、SQL/权限清理、批次与实际渲染 Java 的内存编译。

跨项目 API 兼容验证可为同一测试传入 `-Dexport.contract.classes=<Excel 模块已编译 classes 目录>` 与 `-Dexport.contract.classpath-file=<Excel dependency:build-classpath 输出文件>`。此模式移除插件契约替身，将实际渲染 Controller 直接对当前编译的 `VgoExportRequestVo/OptionsVo/OptionsViewVo`、`ExportSupport` 与 `VgoFesodSheet` 类型检查；常规独立运行仍使用内存契约替身，不要求另一仓库存在。

### 5.3 `viewVo` 默认列表视图配置

`viewVo` 必须放在 `<generateVo>` 内。当前配置构造器默认关闭它；要生成 ViewVo，必须显式写 `generate="true"`，并同时启用父级 `<generateVo generate="true">`。启用后生成的是后端 ViewVo 和视图元数据，不等同于 Vue 页面布局，也不会单独实现自定义查询、按钮服务端逻辑或权限。

#### 5.3.1 主要属性

| 属性 | 配置作用 | 设计/使用要点 |
|---|---|---|
| `generate` | 启用 ViewVo；缺省为 `false` | 必须同时满足父级 `generateVo` 启用；既有文件是否跳过/强制更新还受生成策略影响 |
| `includeColumns` / `excludeColumns` | ViewVo 可用字段范围 | 与父级 `generateVo` 及其他 VO 字段规则共同影响最终字段；显式检查生成类，不从 Entity 或其他 VO 的字段列表推断 |
| `listKey` | 列表配置标识 | 当前 `ViewMetaAnnotationPlugin` 不会将它写入默认 `ViewTableMeta`，也不改变默认 `value` 视图 ID；只有确认具体消费方支持时才配置 |
| `title` | 生成菜单标题 | 未配置时菜单标题回退到表备注；`ViewMetaAnnotationPlugin` 不会将其写入默认 `ViewTableMeta` |
| `size` | 列表大小 | DTD/Parser 接受此属性，但当前 `ViewMetaAnnotationPlugin` 不会将其传入默认 `ViewTableMeta`；确认具体消费方后再依赖其效果 |
| `indexColumn`、`indexColumnFixed` | 行选择/序号列及固定方式 | `indexColumn` 会进入视图元数据；固定方式以当前 DTD 和目标 UI 框架消费逻辑核验 |
| `toolbar`、`actionColumn`、`actionColumnFixed`、`actionColumnWidth` | 工具栏及行操作列 | 标准动作需与生成接口匹配；自定义 ID 需有按钮描述、前端 handler、服务端动作和权限实现 |
| `queryColumns`、`fuzzyColumns`、`filterColumns` | 复合查询、模糊查询和过滤字段集合 | 与 RequestVo 和后端列表查询实现一致；需细配的字段使用对应子节点 |
| `defaultDisplayFields`、`defaultHiddenFields` | 默认显示/隐藏字段 | 使用 ViewVo 属性名；控制列元数据的顺序/默认显示标志，核验生成注解和运行时实际可见性 |
| `defaultSort`、`totalRow`、`totalFields`、`totalText` | 默认排序及合计行 | 排序字段应映射为支持的列；合计字段需为适合聚合的字段 |
| `tableType`、`uiFrameType` | 表格类型与 UI 框架类型 | 使用当前 DTD 枚举值；不能只因某个示例设置就推定其他宿主具备相同组件 |
| `categoryTreeUrl`、`categoryTreeMultiple` | 分类树接口及多选 | 确认接口、参数、权限及宿主对分类树元数据的消费方式 |
| `defaultFilterExpr` | 默认过滤表达式 | 属于生成器/后端查询表达式，不是可信客户端权限条件；核验别名、列名、占位符及方言 |
| `parentMenuId`、`viewMenuIcon`、`viewMenuElIcon`、`enableShortcut` | 默认视图菜单元数据 | 菜单只在完整菜单生成条件满足时追加；父节点必须已存在并纳入初始化链路 |
| `editFormIn`、`detailFormIn` | 编辑和详情的打开方式元数据 | 按 DTD 的 `inner` / `dialog` / `drawer` 配置，并与宿主组件支持方式一致 |
| `enablePreview` | 是否允许列表使用行数据预览模式 | 取值 `true`/`false`，缺省 `true`；适用 vue3：经 `@ViewTableMeta` 传递，仅注解来源视图生效；关闭后需重新生成该模块的 ViewVo 与 Detail，未关闭的模块继续使用行数据预览 |

`queryColumns`、`fuzzyColumns`、`filterColumns` 是三个互相独立的字段集合，分别对应列表页的「精确/复合查询」「模糊检索」「过滤」三种输入，缺一不可、不能互相替代：

- `queryColumns`：精确（等值）或复合查询字段，供前端按字段逐项构造查询条件；也可列入组合条件的 `key`（见下文 `queryType="condition"`）。字段可选入 RequestVo 并由后端解析。
- `fuzzyColumns`：**模糊检索字段**。生成器 `ViewMetaAnnotationPlugin` 会为 `fuzzyColumns` 中命中的 ViewVo 字段额外生成 `@ViewFuzzyColumnMeta` 注解（`comparator` 默认 `LA`，即 `LIKE '%值%'` 前后模糊匹配），前端搜索框据此把统一文本输入映射到这些字段做 `LIKE` 查询。**只应指定字符型业务字段（这类列在后端以 `LIKE` 匹配）**，如 `code_`、`name_`、标题/备注等 VARCHAR 列；对数值、日期、状态枚举等非字符列指定 `fuzzyColumns` 没有意义，会得到无效的 `LIKE` 条件。
- `filterColumns`：过滤字段，供过滤面板按业务列组合精确条件；枚举/状态等离散取值列常另用 `<filterColumn>` 子节点补充控件与 `operators`，操作符和值域须与后端解析支持一致。

一个列表同时需要「按名称模糊检索」和「按状态等值过滤」时，必须分别把名称列写入 `fuzzyColumns`、把状态列写入 `filterColumns`，二者不会互相推导。只配置 `queryColumns` 而未配置 `fuzzyColumns`，会导致前端统一搜索框的文本输入没有可映射的模糊字段、搜索条件为空（这是常见配置遗漏，例如敏感词分类 `sensitive_category` 曾只配 `queryColumns="code_,name_,state_"` 而漏配 `fuzzyColumns="code_,name_"`）。

无特殊要求的新列表，三个集合的字段覆盖面建议按下列默认起点配置（最终以目标表真实列、ViewVo 实际字段及宿主消费能力为准）：

1. `fuzzyColumns`（模糊查询）：**字符型的业务字段都可以配置**。把 `code_`、`name_`、标题、备注、描述等 VARCHAR/文本类业务列尽量纳入，让统一搜索框覆盖尽可能多的文本入口；主键、审计列（如 `created_id`、`modified_id`）、日期与数值/枚举列不纳入，它们不属于可用模糊检索的业务字段。
2. `filterColumns`（过滤器字段）：**没有特殊说明的情况尽量包含所有业务字段**，使精确过滤面板可按任意业务列组合条件；确有不需要或宿主不支持过滤的列（如超长文本、二进制列）再按例外剔除。列名必须是 ViewVo 中真实存在的字段——不存在的 filter 字段会在生成阶段抛异常；需细配控件与操作符的字段另用 `<filterColumn>` 子节点补充 `operators` 等描述。
3. `queryColumns`（复合查询）：**配置高频的过滤条件业务字段**，即列表最常用来定位记录的少数列（如编码、名称、状态、归属分类），避免把所有列都塞进复合查询使条件区臃肿；需细配的字段用 `<queryColumn>` 子节点补充类型、控件与顺序描述。

上述是覆盖面建议，不改变前面的约束：三个集合仍须各自显式列出、互不推导；`fuzzyColumns` 仍只配字符型字段；`queryColumns` / `filterColumns` 的列名都须与 RequestVo 及后端列表查询实现一致。

`toolbar="WF_IMPORT"` 可配置主列表导入工作流按钮（生成 ID：`top-custom-wf-import`）；内嵌列表可用 `vxeListButtons="INNER_WF_IMPORT"` 配置对应按钮（生成 ID：`inner-list-wf-import`）。两者沿用各自默认 handler，并标记为可配置操作。它们只提供操作元数据和快速配置入口，不实现前端预览/提交交互，也不会自动调用 `import/preview`、`import`；运行时须由宿主或业务前端实现对应交互。不要把新 ID 与旧 `IMPORT` / `INNER_IMPORT` 同时配置在同一列表并假定旧导入弹窗会处理新工作流。

属性解析成功不等于进入默认视图注解。当前 `ViewMetaAnnotationPlugin` 显式传递 `tableType`、合计行、表单打开方式、`showActionColumn`、`enablePreview`、`defaultSort`、`indexColumn`、查询/过滤与按钮描述、分类树 URL、包含/排除列、类名及路由；默认显示及列顺序写入字段级 `@ViewColumnMeta`。`listKey`、`title`、`size`、`enablePager`、固定列属性、`showRowNumber` 等没有被该插件传入默认 `ViewTableMeta`；`title` 会独立用于生成菜单标题。不要只依据 DTD 声明推断实际产物。

`defaultDisplayFields` 是 ViewVo 属性名列表，只影响已有展示字段的默认列展示与顺序；它不创建关联字段、不执行 ID 到名称转换，也不替代后端查询/映射。例如 `defaultDisplayFields="categoryText"` 只有在 ViewVo 实际含有 `categoryText`（并有可靠的值来源或字典转换声明）时才成立。通常仍须保留 `categoryId` 作为编辑表单保存的 ID 字段，再另有 `categoryText` 展示属性；对 `categoryText` 加 `@ViewColumnMeta(columnName="category_id")` 以绑定原业务列，并确认其 Dict/MapStruct 转换链。若列表或详情也要显示中文，检查后端返回值上该转换能实际执行，不能只通过前端把 ID 换成 option label。

默认视图 ID 由生成器根据 controller bean 名计算：小写的 bean 名与默认视图后缀拼接后取 `MD5_15`，生成在 `ViewTableMeta.value` 中。XML `listKey` 与该 ID 相互独立，且当前 ViewMetaAnnotationPlugin 不将 `listKey` 写入默认 `ViewTableMeta`；不要按 DTD 中过期的 listKey 描述手工设置或覆盖默认视图 ID。视图数据 URL 按生成器 controller 基础路由构造为 `{controllerBasePath}/getdtdata`，路由及数据查询由宿主运行时提供。

#### 5.3.2 子节点与列级元数据

| 子节点 | 作用 | 关键约束 |
|---|---|---|
| `fieldOverrides` | 覆盖指定 ViewVo 字段的标签、宽度、对齐、固定、排序、隐藏及编辑标记 | `fields` 必填，按 VO 属性名匹配；优先核对生成的 `ViewColumnMeta` |
| `queryColumn` | 补充查询字段描述；`queryType="condition"` 时声明自定义组合条件 | `queryType="field"`（默认）时 `column` 必填；可配置 tag/query mode、类型、顺序、格式、数据源、枚举/字典或 dataUrl。`queryType="condition"` 时 `key` 必填（视图内唯一、不得与真实列名冲突、同时列入 `queryColumns`），不配置 `column`，用 `conditionParam`/`conditionTerm` 子节点描述，完整配置方法与链路见 §5.3.2.1。该描述不自动添加 RequestVo 字段 |
| `conditionParam` | 组合条件的参数声明 | `name` 必填且条件内唯一；可选 `remark`、`column`（借用真实列的表单项，须存在）、`tagType`、`fieldType`、`dataUrl`、`multiple`、`required`（默认 true）。`In`/`ContainsAll` 引用的参数必须 `multiple="true"`，其余操作符引用单值参数 |
| `conditionTerm` | 组合条件的原子条件，同条件内各 term 以 AND 合取；参数模式下不支持 OR/嵌套，选项模式下以 `conditionOption` 组提供声明式 OR | `column` 必填且须为真实列（配置了自定义 `typeHandler` 的列第一期不支持）；`operator` 必填；`param` 与 `value` 恰配一个，常量值必须声明 `valueType`（string/number/boolean）且不支持 `In`/`ContainsAll`；`containsMode` 仅 `ContainsAll` 有效，Token（默认）为逗号分隔字段逐值精确匹配，Text 为文本子串全部包含 |
| `conditionOption` | 选项型组合条件的谓词组声明；配置后整项转为选项模式，与 `conditionParam`/顶层 `conditionTerm` 互斥 | `value` 必填且条件内唯一非空；`remark` 为显示名；`clear="true"` 标记唯一的「全部」清空选项（不得含 term）；普通选项至少一个 `conditionTerm` 且只能用常量 `value`，数量不超过 20 |
| `filterColumn` | 补充过滤字段描述 | `column` 必填；可配置控件、query mode、顺序、重复/多选/范围及 `operators`；操作符和值域必须与后端解析支持一致 |
| `htmlButton` | 描述自定义工具栏/行操作按钮 | 用 `toolbar` / `actionColumn` 引用相应按钮 ID；描述按钮不等于实现 handler、服务端动作或授权 |
| `overridePropertyValue` / `columnRenderFun` | 配置显示值转换/列表渲染 | 核对来源字段、目标 ViewVo 属性、值来源及实际前端渲染支持 |
| `additionalProperty` | 增加展示属性 | 新字段需核验类型、赋值来源和 ViewVo 生成结果 |
| `innerListView` | 配置关联/内嵌列表视图 | 需单独设计关系键、数据来源及保存行为；具体生成行为按内嵌列表配置规则检查 |

DTD 允许 `viewVo` 含上述及相关子节点；当前 Parser 对 `queryColumn`、`filterColumn`、`fieldOverrides` 等分别解析。`queryColumn` / `filterColumn` 描述只有同时列入 `queryColumns` / `filterColumns` 时才参与对应元数据；无显式 `queryColumn` 描述时，不存在的 query 字段会被忽略，显式描述须匹配真实列；不存在的 filter 字段会抛出异常。子节点合法仅表示可被配置解析，不表示宿主页面一定消费或服务端已有对应行为。

#### 5.3.2.1 组合条件（`queryType="condition"`）

`queryType="condition"` 把一个查询项定义为「一组按服务端固定模板展开的原子谓词」：前端只提交条件 `key` 和参数值（或选项标识），作用的列、操作符与组合方式全部来自 `@ViewTableMeta.queryConditions` 注解，用户输入一律经 `#{}` 绑定或转义字面量，不拼接 SQL。它适合表达单字段项无法表达的谓词形态——多列合取、值集合 `IN`、固定阈值组——以及需要把多个物理列收敛成一个业务查询项的场景（例如「项目进度」一项展开为某列的一组状态值）。

条件项有两种互斥形态：**参数模式**（`conditionParam` + `conditionTerm`，前端提交参数值）与**选项模式**（`conditionOption`，前端只提交选中的选项 `value`）。选项模式把若干「服务端预定义的谓词组」呈现为普通字段查询控件（单选/多选），选中项之间按 OR 析取、组内原子条件按 AND 合取，用于可复用的状态分组筛选（例如「项目进度」：全部 / 进行中 / 已完成），前端无法自定义谓词内容。

##### 快速选型

| 需求场景 | 配置形态 | 前端提交形态 |
|---|---|---|
| 单字段等值/模糊/范围查询 | 普通 `queryColumn` 字段项或 `filterColumn` | 查询表单字段值 |
| 同列多值取并集（`IN`） | 字段项 `multiple="true"` | 字段值数组 |
| 多列合取谓词（一个查询项同时约束多列） | 参数模式：多个 `conditionTerm` | `{key, params:{...}}` |
| 前端输入值集合 → 某列 `IN` | 参数模式：`multiple` 参数 + `In` | `{key, params:{p:[v1,…]}}` |
| 各自可选的区间上下限 | 参数模式：`required="false"` 参数 | `{key, params:{可选}}` |
| 勾选即启用的固定谓词组 | 参数模式：无 `conditionParam`、全常量 term | `{key}`（params 为空） |
| 预定义谓词组做单选/多选（状态分组筛选） | 选项模式：`conditionOption` | `{key, options:[v,…]}` |
| 二态开关（启用/全部） | 选项模式：`tagType="switch"` | `{key, options:["on"]}` 或省略 |

不要为「任一组命中」的多选场景堆叠多个互斥条件 `key`——同时提交多个 `key` 会变成 AND 交集，通常得到空结果；选项模式才是该场景的正解。需要「列与列比较」（如 `数量 = 已采购数量`）或前端自由组合谓词任意 OR/嵌套时，改用宿主支持的 `anyWhereCondition` 或服务端扩展查询，组合条件不支持。

##### 配置与生成链路

完整链路如下，任一环节缺失都会使配置无效：

1. **声明查询项**：`<queryColumn queryType="condition" key="…" …>` 在 `<viewVo>` 中声明参数或选项模式子节点。
2. **列入 `queryColumns`**：`viewVo` 的 `queryColumns` 属性必须包含该 `key`，与普通字段混合排序，该位置决定条件项在查询项中的顺序；`key` 优先于同名列名匹配。`hasQueryConditions()` 仅当「存在 condition 配置且其 `key` 列入 `queryColumns`」时为真——**只写 `<queryColumn>` 子节点而不把 `key` 列入 `queryColumns`，既不生成条件元数据也不接入后端解析，且不报错**，这是最常见的配置失误。
3. **注解元数据生成**：`ViewMetaAnnotationPlugin` 为 ViewVo 生成 `@ViewTableMeta.queryConditions`：参数模式输出 `@QueryCondition(key, remark, order, params={@QueryConditionParam}, terms={@QueryConditionTerm})`；选项模式输出 `@QueryCondition(key, remark, order, tagName, multiple, options={@QueryConditionOption(value, remark, clear, terms={@QueryConditionTerm})})`（`tagName` 为 `select` 时省略、`multiple` 为 `false` 时省略）。普通项仍生成 `querys = {@CompositeQuery}`。视图内存在条件项时，`querys` 与 `queryConditions` 各项 `order` 统一按 `queryColumns` 位置重新编号，`queryColumn` 上的 `order` 属性不保证生效。`viewVo` 配置 `listKey` 时透传为 `@QueryCondition.listKey`，与 `@CompositeQuery.listKey` 语义一致。
4. **Controller 接线**：`hasQueryConditions()` 为真时，生成 Controller 的 `list` 与 `export` 方法自动接入 `QueryConditionResolver`：仅参数模式走 `resolve`，存在选项条件（`hasOptionQueryConditions()`）时走 `resolveConditions`——后者返回 `ResolvedConditions(conditions, groups)`，平铺谓词照旧 AND 进各 Criteria，各 `BoundConditionGroup` 经生成的 `Criteria.andBoundConditionGroup` 装配为 `((组内 AND) or (组内 AND))` 单个谓词。**该接线由重新生成产出**：在组合条件能力合入之前生成的 Controller 不含此调用，配置组合条件后必须重新生成对应表才会补齐；判断依据以生成产物中是否出现 `QueryConditionResolver` 调用为准。
5. **前端提交**：参数模式提交 `filterParam.conditions = [{key, params:{参数名: 值或数组}}]`（无 `conditionParam` 的条件呈现为可勾选的固定谓词项）；选项模式提交 `[{key, options:[选项 value, ...]}]`，未选中或仅选「全部」时该项整体省略，不进入提交数组。列表查询、导出与已保存查询方案的恢复使用同一语义。

边界：`innerListView` 虽然也接受 `queryColumn` 子节点，但其视图元数据只按列名生成 `@CompositeQuery`，`queryType="condition"` 在其中配置会被静默忽略——组合条件当前只支持 `viewVo` 主视图。

##### 参数模式配置示例

**示例 A：区间上下限（必填 + 可选参数）**——「最低分必填、最高分可选」：

```xml
<queryColumn queryType="condition" key="score_range" remark="分数区间">
    <conditionParam name="minScore" remark="最低分" fieldType="number" tagType="number" required="true"/>
    <conditionParam name="maxScore" remark="最高分" fieldType="number" tagType="number" required="false"/>
    <conditionTerm column="score_" operator="GreaterThanOrEqualTo" param="minScore"/>
    <conditionTerm column="score_" operator="LessThanOrEqualTo" param="maxScore"/>
</queryColumn>
```

- 提交 `{key:"score_range", params:{minScore:"60", maxScore:"90"}}` → `score_ >= ? and score_ <= ?`（绑定 60/90）
- 只提交 `minScore` → 仅 `score_ >= ?`（`maxScore` 的 term 整个跳过）
- `remark` 原文即前端输入框 placeholder（`"最低分"`/`"最高分"`），勿写说明性长句

**示例 B：前端多值 → 列 `IN`**——值集合由前端控件提交：

```xml
<queryColumn queryType="condition" key="phase_in" remark="指定阶段">
    <conditionParam name="phases" remark="阶段" column="phase_state" fieldType="number" multiple="true"/>
    <conditionTerm column="phase_state" operator="In" param="phases"/>
</queryColumn>
```

- 提交 `{key:"phase_in", params:{phases:[2,3,5]}}` → `phase_state in (?, ?, ?)`
- `multiple="true"` 参数必须被 `In`/`ContainsAll` 引用；`column="phase_state"` 借用该列的表单项（字典/选项/控件描述），参数控件沿用列配置

**示例 C：标签全包含（`ContainsAll`）**：

```xml
<queryColumn queryType="condition" key="tags_all" remark="含全部标签">
    <conditionParam name="tags" remark="标签" multiple="true"/>
    <conditionTerm column="tags_" operator="ContainsAll" param="tags" containsMode="Token"/>
</queryColumn>
```

- 提交 `tags:["a","b"]` → `concat(',',tags_,',') like ? and concat(',',tags_,',') like ?`（绑定 `%,a,%`、`%,b,%`，逐值精确匹配，存储值以逗号分隔为前提）
- `containsMode="Text"` 则生成 `tags_ like ? and tags_ like ?`（`%a%`、`%b%`，文本子串）

**示例 D：无参固定条件（勾选即启用）**：

```xml
<queryColumn queryType="condition" key="only_valid" remark="仅有效数据">
    <conditionTerm column="del_flag" operator="EqualTo" value="0" valueType="number"/>
    <conditionTerm column="audit_state" operator="EqualTo" value="P" valueType="string"/>
</queryColumn>
```

- 无 `conditionParam`，前端呈现为可勾选固定条件项；勾选提交 `{key:"only_valid"}`（params 为空）→ `del_flag = ? and audit_state = ?`
- 常量必须声明 `valueType`（`string`/`number`/`boolean`），且不能用于 `In`/`ContainsAll`

##### 选项模式配置示例

**示例 E：多选分组（`checkbox`）**——可复用状态筛选：

```xml
<queryColumn queryType="condition" key="phase_group" remark="项目进度" tagType="checkbox">
    <conditionOption value="all" remark="全部" clear="true"/>
    <conditionOption value="doing" remark="进行中">
        <conditionTerm column="phase_state" operator="LessThan" value="7" valueType="number"/>
    </conditionOption>
    <conditionOption value="done" remark="已完成">
        <conditionTerm column="phase_state" operator="GreaterThanOrEqualTo" value="7" valueType="number"/>
        <conditionTerm column="audit_state" operator="EqualTo" value="P" valueType="string"/>
    </conditionOption>
</queryColumn>
```

- 多选提交 `[{key:"phase_group", options:["doing","done"]}]` → `((phase_state < ?) or (phase_state >= ? and audit_state = ?))` 单个分组谓词：组间 OR、组内 AND
- `checkbox` 强制多选（显式 `multiple="false"` 报错）；`select`/`dropdownlist` 加 `multiple="true"` 等价呈现为下拉多选

**示例 F：单选分组（`radio`/`select`/`dropdownlist`）**：

```xml
<queryColumn queryType="condition" key="level" remark="级别" tagType="radio">
    <conditionOption value="all" remark="全部" clear="true"/>
    <conditionOption value="high" remark="高">
        <conditionTerm column="lv_" operator="GreaterThanOrEqualTo" value="3" valueType="number"/>
    </conditionOption>
    <conditionOption value="low" remark="低">
        <conditionTerm column="lv_" operator="LessThan" value="3" valueType="number"/>
    </conditionOption>
</queryColumn>
```

- `radio`/`switch` 固定单选，不得配 `multiple="true"`；`select`/`dropdownlist` 默认单选
- 提交 `{key:"level", options:["high"]}` → `lv_ >= ?`
- `dropdownlist` 在注解中保留原值，由前端显式映射到 select 渲染；未配置 `tagType` 默认 `select`

**示例 G：二态开关（`switch`）**：

```xml
<queryColumn queryType="condition" key="enabled" remark="启用状态" tagType="switch">
    <conditionOption value="all" remark="全部" clear="true"/>
    <conditionOption value="on" remark="已启用">
        <conditionTerm column="enabled_" operator="EqualTo" value="true" valueType="boolean"/>
    </conditionOption>
</queryColumn>
```

- `switch` 结构固定：恰为一个 `clear` + 一个普通选项，多一个少一个都报错
- 打开提交 `{key:"enabled", options:["on"]}` → `enabled_ = ?`（绑定 true）；关闭等同「全部」，不产谓词

**提交形态对照**（任一选项条件）：

| 界面操作 | `filterParam.conditions` 提交 | 后端语义 |
|---|---|---|
| 未操作该项 / 选中「全部」 | 不包含该项（前端整体省略） | 不产生谓词 |
| 显式提交 `options:["all"]` | `[{key, options:["all"]}]` | 视为清空，不产生谓词 |
| 单选 `done` | `[{key, options:["done"]}]` | 该选项 term 组 |
| 多选 `doing`+`done` | `[{key, options:["doing","done"]}]` | `(组A) or (组B)` 单个谓词 |
| `options:["all","done"]` 混传 | 校验失败 | `IllegalArgumentException`，请求整体失败 |
| `options:[]` 空数组 | 视同清空 | 不产生谓词（`options` 字段本身不得为 null——选项型条件提交时必须携带数组） |

**示例 H：实战进阶模式**——以下三种模式均来自真实业务配置，覆盖「以…开头」「列与列等值」「主状态+在途标志」三类常见变形需求：

1. *前缀匹配（"编号以 XX 开头"）*：`conditionTerm` 没有前缀 LIKE 算子，`LikeAny` 是 `%值%` 包含匹配不能当前缀用；但「以 `XM26` 开头」等价于字符串区间 `['XM26','XM27')`，用 `GE + LT` 两个常量 term 可**精确**表达：

```xml
<!-- 年度筛选：project_number 以 "XM"+yy 开头；20 个普通选项 + 1 个 clear 恰好顶满上限 -->
<queryColumn key="project_year" queryType="condition" tagType="select" multiple="true" remark="项目所属年度">
    <conditionOption value="all" remark="全部" clear="true"/>
    <conditionOption value="2026" remark="2026年">
        <conditionTerm column="project_number" operator="GreaterThanOrEqualTo" value="XM26" valueType="string"/>
        <conditionTerm column="project_number" operator="LessThan" value="XM27" valueType="string"/>
    </conditionOption>
    <!-- …其余年份同构… -->
</queryColumn>
```

多选后按选项 OR：`（project_number>='XM26' and project_number<'XM27'） or （>='XM28' and <'XM29'）…`。

2. *列与列等值（"数量 = 已采购数量"）*：term 只能「列 vs 常量/参数」，列间比较不可直接表达；若存在不变量可换算为常量谓词。如预算表 `available = budget - completed - freeze`，则 `budget = completed` ⟺ `available = 0 AND freeze = 0`：

```xml
<conditionOption value="submitted" remark="完成提交">
    <conditionTerm column="available_quantity" operator="EqualTo" value="0" valueType="number"/>
    <conditionTerm column="freeze_quantity" operator="EqualTo" value="0" valueType="number"/>
</conditionOption>
```

3. *主状态 + 在途标志的复合阶段（"XX审批中"）*：若宿主以 `phase_state`（已完成阶段）+ `apply_state`（1=审批在途）两列组合派生显示态，则「采购需求审批中」=`phase_state=4 AND apply_state=1`，直接映射为两个常量 term。但若需求分组是 `(phase=2∧apply=1) ∨ (phase∈3~6)` 这类**选项内 OR**，单选项无法表达——须与业务确认近似口径（如取 `phase∈3~6`，在途子集仅落入「全部」），并把取舍写入注释。

##### 生成产物对照

以示例 E 为例，各层产物如下，可据此核对配置是否生效：

ViewVo 注解（`select` 与 `multiple=false` 按默认省略，`dropdownlist` 保留原值）：

```java
@ViewTableMeta(value = "record_", listName = "记录", beanName = "record", queryConditions = {
        @QueryCondition(key = "phase_group", remark = "项目进度",
                tagName = HtmlElementTagTypeEnum.CHECKBOX, multiple = true,
                options = {
                        @QueryConditionOption(value = "all", remark = "全部", clear = true),
                        @QueryConditionOption(value = "doing", remark = "进行中",
                                terms = {@QueryConditionTerm(column = "phase_state",
                                        operator = QueryConditionOperatorEnum.LT,
                                        value = "7", valueType = QueryConditionValueTypeEnum.NUMBER)}),
                        @QueryConditionOption(value = "done", remark = "已完成",
                                terms = {@QueryConditionTerm(column = "phase_state",
                                        operator = QueryConditionOperatorEnum.GE,
                                        value = "7", valueType = QueryConditionValueTypeEnum.NUMBER),
                                        @QueryConditionTerm(column = "audit_state",
                                                operator = QueryConditionOperatorEnum.EQ,
                                                value = "P", valueType = QueryConditionValueTypeEnum.STRING)})})})
public class RecordViewVo extends RecordVo { … }
```

Controller `list`/`export`（options 存在时走分组入口）：

```java
ResolvedConditions resolved = QueryConditionResolver.resolveConditions(RecordViewVo.class, filterParam.getConditions(), "r");
List<BoundCondition> conditions = resolved.conditions();
example.getOredCriteria().forEach(criteria -> conditions.forEach(bound -> {
    switch (bound.kind()) {
        case VALUE -> criteria.andBoundCondition(bound.condition(), bound.value());
        case LITERAL_LIKE -> criteria.andLiteralLike(bound.condition(), (String) bound.value(), bound.sqlServerValue());
        case TOKEN_LIKE -> criteria.andTokenLike(bound.condition(), (String) bound.value(), bound.sqlServerValue());
        default -> throw new IllegalStateException("不支持的查询条件类型: " + bound.kind());
    }
}));
example.getOredCriteria().forEach(criteria -> resolved.groups().forEach(group -> criteria.andBoundConditionGroup(group.orGroups())));
```

纯参数模式视图则生成 `List<BoundCondition> conditions = QueryConditionResolver.resolve(…)`，无 `resolved.groups()` 一行；`list` 与 `export` 两处的接线结构一致。

Example/Mapper 产物：选项视图的 `Criteria` 额外生成 `andBoundConditionGroup(List<List<BoundCondition>>)`；`Example_Where_Clause` 片段按 `groupValue` 分派嵌套 OR 渲染，全部值经 `#{}` 绑定。

##### 元素属性速查

`queryColumn`（`queryType="condition"`）：

| 属性 | 说明 |
|---|---|
| `key` | 必填。视图内唯一，不得与真实列名冲突，必须同时列入 `queryColumns`；前端凭 `key` 提交 |
| `remark` | 可选。查询项显示名，生成 `@QueryCondition.remark` |
| `queryType` | 固定 `condition`。此时不得配置 `column`；参数模式下 `tagType`/`queryMode`/`fieldType`/`multiple`/`dataFormat`/`dataSource`/`enumClassFullName`/`dictCode`/`dataUrl` 等字段项属性对条件项无意义（输入控件由 `conditionParam` 各自声明），`key` 也不允许出现在字段项上 |
| `tagType` | 仅选项模式有效：选项控件 `radio`/`checkbox`/`select`/`dropdownlist`/`switch`，未配置默认 `select`。`checkbox` 按多选处理；`radio`/`switch` 为单选且不得配 `multiple="true"`；`select`/`dropdownlist` 默认单选，可显式设为多选；`switch` 结构固定为「一个 `clear` + 一个普通选项」 |
| `multiple` | 仅选项模式有效：`checkbox` 按 `true` 处理（显式配 `false` 报错）；`select`/`dropdownlist` 默认 `false`，可设为 `true`；`radio`/`switch` 必须为 `false` |

`conditionParam`（可多个，声明前端可提交的参数）：

| 属性 | 说明 |
|---|---|
| `name` | 必填。条件内唯一，供 `conditionTerm.param` 引用 |
| `remark` | 可选。参数显示名 |
| `column` | 可选。借用该真实列的表单项（字典/选项/控件描述），列必须存在；不借则按 `tagType`/`fieldType` 生成默认控件 |
| `tagType` | 可选。输入控件类型，未配置时由字段类型推断 |
| `fieldType` | 可选。参数值类型，服务端按此严格转换：`number`→BigDecimal、`date`→`uuuu-MM-dd`、`datetime`→`uuuu-MM-dd HH:mm:ss`、`time`→`HH:mm:ss`，其余按文本；默认文本 |
| `dataUrl` | 可选。参数选项数据来源 |
| `multiple` | 可选，默认 `false`。多值参数提交数组；`In`/`ContainsAll` 引用的参数必须为 `true`，其余操作符引用的参数必须为 `false` |
| `required` | 可选，默认 `true`。为 `false` 且未提交时，引用该参数的 term 整个跳过 |

`conditionTerm`（至少一个，同条件内各 term 以 AND 合取）：

| 属性 | 说明 |
|---|---|
| `column` | 必填。当前表真实列名；配置了自定义 `typeHandler` 的列当前版本不支持 |
| `operator` | 必填，见下表 |
| `param` / `value` | 恰配一个：`param` 引用已声明参数名；`value` 为常量且必须同时声明 `valueType` |
| `valueType` | 常量值类型 `string`/`number`/`boolean`；引用参数时禁止配置 |
| `containsMode` | 仅 `ContainsAll` 有效：`Token`（默认）按逗号分隔字段逐值精确匹配，`Text` 按文本子串全部包含 |

`conditionOption`（选项模式，与 `conditionParam`/顶层 `conditionTerm` 互斥）：

| 属性 | 说明 |
|---|---|
| `value` | 必填。条件内唯一非空，前端按 `options` 数组提交该标识 |
| `remark` | 可选。选项显示名 |
| `clear` | 可选，默认 `false`。唯一允许的「全部」清空选项：恰好一个、不得含 `conditionTerm`，选中即清空该项且不产谓词 |
| `conditionTerm` | 普通选项至少一个；**只允许常量 `value` 项**（必须声明 `valueType`），不得引用 `param`——选项谓词完全由服务端声明固定 |

普通选项数量上限 20 个；`clear` 选项不计入。选项谓词与参数模式共用同一 `conditionTerm` 属性表与操作符表，但常量约束同样生效（`In`/`ContainsAll` 不接受常量）。

操作符语义（DTD 值 → 运行时谓词）：

| `operator` | 生成谓词 | 参数与常量约束 |
|---|---|---|
| `EqualTo` | `列 = 值` | 单值参数或常量 |
| `NotEqualTo` | `列 <> 值` | 单值参数或常量 |
| `GreaterThan` / `GreaterThanOrEqualTo` | `列 > / >= 值` | 单值参数或常量 |
| `LessThan` / `LessThanOrEqualTo` | `列 < / <= 值` | 单值参数或常量 |
| `LikeAny` | `列 LIKE '%值%'`（包含匹配，**非前缀**），`!`/`%`/`_` 以 `!` 转义，SQL Server 另转义 `[` | 单值文本参数或常量 |
| `In` | `列 IN (v1,…,vn)` | 仅 `multiple="true"` 参数，不接受常量 |
| `ContainsAll` | 每个候选值各产出一个谓词并以 AND 合取：`Token` → `concat(',',列,',') LIKE '%,v,%'`（候选值不得为空或含逗号，逐值匹配依赖逗号定界）；`Text` → `列 LIKE '%v%'` | 仅 `multiple="true"` 文本参数，不接受常量 |

##### 组合语义与表达边界

- 参数模式：同一条件内各 `conditionTerm` 以 **AND** 合取；一次请求提交的多个条件实例之间也以 **AND** 合取，不支持 OR 与嵌套分组。
- 选项模式：同一选项内各 `conditionTerm` 以 **AND** 合取；多选时各选中选项之间以 **OR** 析取并装配为单个分组谓词；不同查询项（条件项、字段项、可信约束）之间仍以 **AND** 合取。OR 只存在于「已声明选项」这一层，不存在任意谓词的自由分组。
- 可表达：「值集合 → 某列 `IN`」（`multiple` 参数 + `In`，由前端把选项映射为值数组，例如进度分组 → 阶段编码数组）、「多列合取谓词」（多个 term）、「固定阈值谓词组」（全常量 term 的无参条件）、「各自可选的区间上下限」（可选参数缺失即跳过）、「若干固定谓词组取并集」（选项模式多选，如进度分组多选）、「文本前缀匹配」（`GE '前缀' AND LT '后继前缀'` 区间对，见示例 H-1）、「可经不变量换算为常量谓词的列间关系」（见示例 H-2）。
- 不可表达：「列与列直接比较」（无不变量时）、「常量值集合 `IN`」（`In` 只引用多值参数，选项 term 必须是常量 → 枚举编码集合须改写为多个 `EqualTo` 选项或区间）、「选项内 OR」（一个选项只能是 AND 合取，`(a∧b)∨c` 形态须业务取舍近似，见示例 H-3）、「前端自由组合谓词并任意 OR/嵌套」。需要这些形态时改用宿主支持的 `anyWhereCondition` 或服务端扩展查询。不要为「任一组命中」的多选场景堆叠多个互斥条件 key——同时提交多个 key 会变成 AND 交集，通常得到空结果；选项模式才是该场景的正解。
- 可选参数：`required="false"` 的参数未提交时其 term 被跳过；所有参数均可选且均未提交时，该条件不产生谓词。
- 无 `conditionParam` 的条件是固定谓词组（全部 term 用常量），适合「勾选即启用」的开关类条件项。

##### 校验与运行约束

三层校验，配置错误尽早失败：

1. 配置解析期（Parser）：`key` 必填且 condition 项不得配置 `column`；参数模式至少一个 `conditionTerm`；`conditionParam` 的 `name` 非空且不重复；term 的 `column`/`operator` 必填、`param` 与 `value` 恰配一个；常量必须声明合法 `valueType`（`number` 须可解析为数值、`boolean` 仅 `true`/`false`）且不得用于 `In`/`ContainsAll`；引用的参数必须已声明、`param.multiple` 与操作符多重性一致；`LikeAny`/`ContainsAll` 参数不得为数值/日期/时间类 `fieldType`；`containsMode` 配为非默认值时仅允许 `ContainsAll`；`queryType="field"` 项必须配置 `column` 且不得含 condition 子节点和 `key`。选项模式额外校验：`conditionOption` 与 `conditionParam`/顶层 `conditionTerm` 互斥；`value` 非空且不重复；`clear` 恰好一个且不含 term；普通选项至少一个 term 且不得引用 `param`；普通选项不超过 20 个；`tagType` 限 `radio`/`checkbox`/`select`/`dropdownlist`/`switch`；`radio` 不得 `multiple="true"`、`checkbox` 不得 `multiple="false"`、`switch` 必须恰为「一个 `clear` + 一个普通选项」。
2. 生成期（`QueryConditionDesc.create`）：`key` 不得与真实列名冲突、不得重复；term 的 `column`（含各 `conditionOption` 内）必须在表中存在且未配置自定义 `typeHandler`；`conditionParam.column` 借用列必须在表中存在。`queryColumns` 中既未匹配 condition key 也未匹配真实列的条目被忽略（不报错）。
3. 运行期（`QueryConditionResolver.resolve`/`resolveConditions`）：提交的 `key` 必须已声明且不重复，条件实例数不得超过视图声明数；提交的参数名必须已声明；`required` 参数缺失报错；非多值参数收到数组报错；多值参数必须为数组、元素不超过 50 个、非空且非嵌套；标量值仅接受字符串/数值，文本不超过 200 字符并按 `fieldType` 严格转换。选项项额外校验：必须携带 `options`（不得同时携带 `params`）；`options` 元素必须是已声明的选项 `value` 且不重复、数量不超过声明数；`clear` 值与其他值混传报错；单选控件收到多个值报错；仅含 `clear` 值等价于清空、不产生谓词。参数模式下向选项型条件提交（或向旧 `resolve` 路径提交选项型条件）按配置/集成缺陷显式失败，不静默降级。任一校验失败抛出 `IllegalArgumentException`（集成缺陷为 `IllegalStateException`），请求整体失败，不静默降级。

LIKE 谓词按执行语句所属 `Configuration` 的 `_databaseId` 选择方言：mysql/mariadb 用 `concat`，postgresql/h2/oracle/db2/dm 用 `||`，sqlserver/sqlserver2005 用 `+` 并绑定 `secondValue`；未支持方言在 SQL 构建阶段由 `vgosoft-mybatis` 的 `QueryDialectGuard` 显式报错，不静默降级。上述方言分支已通过渲染层测试断言；2026-11-15，mpmm 本机 `local-mysql` profile 已实测 Token/Text `ContainsAll`、日期查询及 `%`、`_`、`!` 字面语义。其余方言为“已渲染验证、未实库验证”，不代表实库支持已验证。

##### 常见配置错误速查

按「报错/现象 → 原因 → 修正」对照排障；解析期报错均以 `表 X 的 queryColumn[…]` 前缀抛出：

| 现象 / 报错关键词 | 原因 | 修正 |
|---|---|---|
| 配置了 `<queryColumn queryType="condition">` 但生成物无 `@QueryCondition`、查询项不出现 | `key` 未列入 `viewVo` 的 `queryColumns`（静默忽略，不报错） | 把 `key` 加入 `queryColumns` 并重生成 |
| `queryType=condition 时 key 必填` | 条件项未配 `key` | 补唯一 `key` 并写入 `queryColumns` |
| `condition 项不配置 column` | condition 项误配了 `column` 属性 | 删除 `column`，列由 `conditionTerm.column` 声明 |
| `至少需要一个 conditionTerm 或 conditionOption` | 条件项无子谓词 | 参数模式补 `conditionTerm`；选项模式补 `conditionOption` |
| `conditionParam 的 name 为空或重复` | 参数名缺失或同名 | 保证条件内 `name` 唯一 |
| `param 与 value 必须且只能配置一个` | term 两者都配或都没配 | 恰配一个：`param` 引用参数，`value` 常量 |
| `conditionTerm 引用了未声明的参数` | `param` 指向不存在的 `conditionParam` | 补齐参数声明或修正引用名 |
| `参数多值设置与操作符不匹配` | `In`/`ContainsAll` 引用了 `multiple="false"` 参数，或单值操作符引用了多值参数 | 多值操作符配 `multiple="true"`，其余配 `false` |
| `常量值必须声明 valueType` | 常量 term 未配 `valueType` | 补 `string`/`number`/`boolean` |
| `常量不是合法数值` / `常量不是合法布尔值` | `valueType` 与 `value` 不匹配 | 数值可解析为 BigDecimal；布尔仅 `true`/`false` |
| `常量值不支持多值操作符` | `In`/`ContainsAll` 配了 `value` 常量 | 多值操作符只能引用多值参数 |
| `引用参数时不得配置 valueType` | 参数引用 term 误配 `valueType` | 删除 `valueType`，类型在 `conditionParam.fieldType` 声明 |
| `包含类操作符只允许文本参数` | `LikeAny`/`ContainsAll` 参数配了 `number`/`date`/`datetime`/`time` | 改用文本类型参数或换操作符 |
| `conditionOption 与 conditionParam、直接 conditionTerm 互斥` | 选项与参数/顶层 term 混配 | 同一条件只选一种模式 |
| `conditionOption 必须恰好配置一个 clear=true 选项` | 无 clear 或有多个 clear | 恰配一个 `clear="true"` 且不含 term 的选项 |
| `clear=true 的 conditionOption 不得配置 conditionTerm` | 「全部」项下写了谓词 | 删除该选项内所有 term |
| `普通 conditionOption 至少需要一个 conditionTerm` | 普通选项为空壳 | 每选项至少一个常量 term |
| `conditionOption 的 conditionTerm 必须使用常量 value，不能使用 param` | 选项 term 引用了参数 | 选项谓词只能用常量；需要参数请改参数模式 |
| `conditionOption 的 value 重复` / `value 必填且不能为空` | 选项标识重复或为空 | 保证 `value` 非空且条件内唯一 |
| `普通 conditionOption 最多允许 20 个` | 超过上限 | 拆分条件或收敛选项设计 |
| `选项型条件不支持的 tagType` | 配了 `date`/`input`/`checkboxGroup` 等非选项控件 | 限 `radio`/`checkbox`/`select`/`dropdownlist`/`switch` |
| `tagType=radio/switch 不支持 multiple=true` | 单选控件配了多选 | 去掉 `multiple` 或改 `checkbox`/`select` |
| `tagType=checkbox 不支持 multiple=false` | 显式声明了 `multiple="false"` | `checkbox` 恒为多选，删除该属性 |
| `tagType=switch 必须恰好包含一个 clear 选项和一个普通选项` | switch 选项数 ≠ 2 | 恰为一个 `clear` + 一个普通选项 |
| `conditionTerm 的 column 在表中未找到` / `配置了自定义 typeHandler`（生成期） | term 引用了不存在列或 typeHandler 列 | 修正列名；typeHandler 列暂不支持 |
| `组合条件 key 不得与真实列名冲突`（生成期） | `key` 取了与本表某列同名的名字（如条件列即 `budget_year` 时 key 也写 `budget_year`） | key 加区分后缀（如 `budget_year_cond`）并同步 `queryColumns`；字段查询项才用列名 |
| 条件项在 `innerListView` 下不生效 | 组合条件只支持 `viewVo` 主视图 | 移出 `innerListView` 或改用其他方案 |
| 已保存方案恢复时报「未知选项」 | 选项 `value` 改名/删除后旧方案仍引用 | 属预期显式失败，迁移或丢弃旧方案 |
| 向参数型条件提交 `options`（或反之）报错 | 提交形态与声明模式不符 | 参数模式提交 `params`；选项模式提交 `options` |

##### 配置核对清单

生成前逐项确认：

1. `key` 在视图内唯一、不与真实列同名，且已列入 `queryColumns` 的目标位置（顺序即查询项顺序）。
2. 参数/选项模式二选一：不得混配 `conditionParam` 与 `conditionOption`，也不得在选项模式下写顶层 `conditionTerm`。
3. 参数模式：每个 `conditionTerm` 的 `param` 引用的参数已声明且 `multiple` 与操作符匹配；可选参数 `required="false"`；`remark` 即 placeholder 文案。
4. 选项模式：恰一个 `clear`（无 term），普通选项 ≥1 个常量 term 且 ≤20 个；`tagType`/`multiple` 组合合法（见示例 F 注记）。
5. 常量 term 必配合法 `valueType` 且不得用于 `In`/`ContainsAll`；`containsMode` 仅 `ContainsAll` 可配。
6. term 引用的列真实存在、无自定义 `typeHandler`；借用列 `conditionParam.column` 真实存在。
7. 条件项只配在 `viewVo` 下（`innerListView` 静默忽略）。
8. 生成后核对三处产物：ViewVo 含 `@QueryCondition`（选项模式含 `options`）；Controller `list`/`export` 含 `QueryConditionResolver.resolve`（纯参数）或 `resolveConditions`（含选项）；选项视图的 Example 含 `andBoundConditionGroup`、Mapper XML 含 `Example_Where_Clause_Criterion_Choose` 片段。能力合入前的旧产物须重生成补齐。

#### 5.3.3 最小视图配置示例

以下片段放在既有 `<table>` 的 `<generateVo>` 中，字段名必须替换为真实表列/VO 属性：

```xml
<generateVo generate="true">
    <createVo generate="true"/>
    <updateVo generate="true"/>
    <viewVo generate="true"
            title="示例管理"
            includeColumns="name_,state_,created_"
            queryColumns="name_"
            fuzzyColumns="name_"
            filterColumns="state_"
            toolbar="CREATE,REMOVE"
            actionColumn="ROW_VIEW,ROW_EDIT"
            defaultDisplayFields="name_,state_,created_"
            defaultSort="created_ desc">
        <queryColumn column="name_" remark="名称"/>
        <fieldOverrides fields="name_" label="名称" minWidth="140"/>
        <filterColumn column="state_" remark="状态"
                      operators="EqualTo,NotEqualTo"/>
    </viewVo>
    <requestVo generate="true"/>
</generateVo>
```

本示例只建立 VO/视图元数据的配置起点。生成前后都应核对目标字段是否在 ViewVo 中、查询是否由 RequestVo/后端消费、过滤操作符是否受支持、工具栏和行操作是否有实现及权限、列元数据是否被目标宿主消费。

#### 5.3.4 分页属性与菜单数据限制

当前 1.8.0 DTD 的 `viewVo.enablePager` 声明接受 `true`、`false`、`simple`、`auto`，而 Parser 使用 `Boolean.parseBoolean` 解析，且配置对象默认值为 `true`；因此只有 `true` 会解析为真，`simple` 和 `auto` 都会变成假。它也不是 `ViewTableMeta` 注解成员，不可将其当作 Vue3 表格分页模式的可靠配置。需使用分页显示模式时，先按实际模板和宿主运行时核验；不要依赖 DTD 的枚举声明推断行为。

#### 5.3.5 菜单期初数据生成

本节只说明生成器能够保证的菜单配置与脚本边界。所有数据库期初资源（包括 DDL、权限数据、菜单数据和存储过程等）的汇总、执行顺序及 Spring 首次写库流程统一见[第 19 节「Spring 首次初始化」](#19-spring-首次初始化)。生成器本身只产出对应 SQL 资源，不连接应用数据库执行，也不自动触发 Spring 初始化。

##### 项目菜单树与模块期初数据约定

非生成器生成的菜单数据作为项目自有期初数据，写入所属模块的 `src/main/resources/sql/init/data-init-<模块名>.sql`，例如 `data-init-system.sql`、`data-init-mpmm-serv.sql`。通常在模块期初数据文件中配置一个模块级菜单，作为该模块多个表所生成的功能菜单的父菜单；生成器配置中的 `parentMenuId` 应填写该模块级菜单的 ID。模块级菜单的 ID 及其在项目菜单树中的归属由功能设计确定。

项目顶级菜单一般配置在启动模块（如 `xxxx-root`）的期初数据文件中。项目初始菜单树由**项目顶级菜单 → 模块级菜单 → 表级功能菜单**构成。初次写入期初菜单数据后，可通过系统菜单管理调整菜单配置。

这些期初数据是否在 Spring Boot 启动时执行、以及执行顺序，取决于项目实际配置的初始化或迁移机制；文件路径本身不保证自动执行。初始化入口与执行要求见[第 19 节「Spring 首次初始化」](#19-spring-首次初始化)。

##### 生成前配置

默认视图菜单 SQL 仅在以下条件全部满足时产生：

| 条件 | 配置 / 判定 |
|---|---|
| ViewVo 启用 | `<generateVo generate="true">` 下配置 `<viewVo generate="true">`。 |
| ViewVo 本次实际生成 | ViewVo 生成规则通过，且目标文件不存在或被强制重新生成；若已有 ViewVo 文件被跳过，则不会在该次生成路径中收集菜单数据。插件回调也必须允许生成。 |
| 菜单数据开关启用 | Context 显式配置 `updateMenuData="true"`；缺省为 `false`。 |
| 表参与模块菜单 | 对应 `<table>` 配置 `isModules="true"`；缺省为 `false`。 |
| 父菜单 ID 有效 | ViewVo 的 `parentMenuId` 优先；未配置时使用 Context 的 `parentMenuId`。两处都未提供时没有隐式默认父菜单，菜单 SQL 不会生成。 |

示例中的父菜单 ID、模块名及表名都应替换为目标项目已确认的值：

```xml
<context id="example"
         moduleKeyword="example"
         updateMenuData="true"
         parentMenuId="EXISTING_PARENT_MENU_ID">
    <!-- 其他 context 配置 -->
    <table tableName="biz_example" domainObjectName="BizExample" isModules="true">
        <!-- 其他 table 配置 -->
        <generateVo generate="true">
            <viewVo generate="true"
                    title="示例管理"
                    parentMenuId="EXISTING_PARENT_MENU_ID"
                    enableShortcut="false"/>
        </generateVo>
    </table>
</context>
```

如果所有表使用同一个父节点，可只在 Context 配置 `parentMenuId`，ViewVo 级配置可省略；需要将某个视图放到不同父节点时，在该 ViewVo 单独配置并覆盖 Context 值。`title` 未配置时回退到表备注；菜单 ID 使用生成器计算的默认视图 ID。菜单项记录的名称、图标、父 ID、排序、标题、组件、路径、URL、备注、审计和租户字段来自生成器模板；启用快捷入口时还会写入相应字段。生成器不会替项目创建 `EXISTING_PARENT_MENU_ID` 对应的菜单行。

##### 生成结果检查

生成成功后检查目标项目中的：

```text
src/main/resources/sql/init/data-menu-<moduleKeyword小写>.sql
```

该文件只有在收集到菜单数据且 `updateMenuData="true"` 时才输出。逐条检查菜单 ID、父菜单 ID、标题、路径 / URL、数据库方言及项目必需的租户/审计字段；确认父菜单及其依赖数据会先于本脚本写入。按表或模块局部生成时，不能把本次输出误认为已包含其他 Context / 其他生成批次的菜单项；部署前应核对最终汇总脚本是否完整。文件存在只证明生成器输出了 SQL，不证明 SQL 已被打包、Spring 已执行或数据库已成功写入。

配置前依据完整属性与子节点结构核对当前版本 `mybatis-generator-config_1_8_0.dtd` 的 `<viewVo>` 声明及 `MyBatisGeneratorConfigurationParser.parseVoView`、`parseTableListCommon`；生成结果则检查 `ViewObjectClassGenerator`、`ViewMetaAnnotationPlugin` 与目标宿主运行时，不得把旧 DTD 注释或 mpmm-ui 单一实现当成通用契约。

## 6. 值转换 / 渲染

| 节点 | 用途 | 说明 |
|---|---|---|
| `overridePropertyValue` | 字段值转换 | 适合 `state_ -> stateText`、字典中文回填等。 |
| `columnRenderFun` | 列渲染函数 | 适合列表展示态格式化。 |
| `htmlElementDescriptor` | 表单控件定义 | 兼顾编辑态和展示态。 |

### `overridePropertyValue` 关键属性

| 属性 | 含义 |
|---|---|
| `sourceColumn` | 原始列。 |
| `annotationType` | `DictUser` / `DictSys` / `DictModule` / `Dict` / `DictData` / `DictEnum`。 |
| `beanName` | `Dict` 时必配。 |
| `targetColumn` | 目标列名已存在时复用该列。 |
| `targetProperty` | 生成的新展示属性名。 |
| `targetPropertyType` | 新属性类型，默认 `java.lang.String`。 |
| `typeValue` | 字典类型/编码。 |
| `applyProperty` | 映射结果取值属性。 |
| `enumClassFullName` | 枚举类全名。 |

### 展示属性（`Text` 伴生字段）命名约定与列表配置要求

字典类/引用类字段（`dataSource`/`annotationType` 为 `DictEnum`、`Dict`、`DictData`、`DictSys`、`DictModule`、`DictUser`、`YesNo` 等）在只读列表、详情与导出中不直接展示存储值，而是展示翻译后的伴生显示属性，由后端按 `@DictXxx`/`@DictEnum` 注解完成翻译，前端不做二次翻译。

**列表配置要求**：`viewVo` 的 `defaultDisplayFields`、`defaultHiddenFields`、`fieldOverrides` 等按 ViewVo 属性名匹配的入口，字典/引用类字段必须写展示属性名（`sendStateText`、`moduleText`），不得写原编码属性（`sendState`、`moduleId`）。写原属性会把编码列作为默认显示列（如列表直接显示 `0/1/2/3`），而翻译列被隐藏。原编码属性对应的数据库列仍用于排序/筛选，不需要展示时可保持隐藏（不列入 `defaultDisplayFields`）。

展示属性命名只有两种情况（实现见 `ConfigUtil.getOverrideJavaProperty`）：

1. **默认推导**：Java 属性以 `Id` 结尾（长度 > 2）时去掉 `Id` 再加 `Text`（`moduleId` → `moduleText`、`userId` → `userText`）；其他属性直接加 `Text`（`sendState` → `sendStateText`、`status` → `statusText`）。
2. **显式命名**：配置 `htmlElementDescriptor@otherFieldName` 或 `overridePropertyValue@targetProperty` 显式指定展示属性名，显式值优先于默认推导。

生效范围：默认推导作用于 `viewVo`/普通 VO 的伴生属性与 `@ViewColumnMeta`/`@DictXxx(source=...)` 注解值，`excelVo` 亦按同一规则命名；列表列绑定 `...Text` 展示翻译值，原始编码保留在原字段。`input`/`date`/`time`/`datetime`/`title`/`number`/`color` 等控件字段本身即显示值，不产生伴生属性，不适用上述命名。

### 常见用法

```xml
<overridePropertyValue sourceColumn="f"
                       annotationType="DictSys"
                       typeValue="c"
                       targetProperty="fText"
                       targetPropertyType="java.lang.String"/>
```

## 7. 页面生成

本章按当前 1.8.0 的 **DTD → Parser → 配置计算 → 生成消费点** 核对，不将 DTD 注释直接当作实际默认值。权威文档的能力边界见[第 2.2 节](generator-authoritative-spec.md#22-vue3-前端可生成能力)，具体属性统一在本章维护。

表中“影响”使用 `vue3`、`html`、`vue3和html`：`vue3` 包括写入 Java VO 的 `VueForm*Meta` 注解，再由后端配置接口交给 Framework 表单消费的**间接影响**，不只指 `.vue` 文件文本；`html` 指 Thymeleaf/静态资源生成链路。`vue3和html` 不表示各框架、页面类型逐项等效支持。当前未解析、未传递的属性仍列在其配置归属范围下，但备注明确标为**未生效**，不可据“影响”列推断已实现。未设置的字符串一般为 `null`、集合一般为空；注解未输出的成员由所用 basic 版本的注解默认值及宿主运行时决定，不应把配置对象初值冒充运行时默认值。

### 7.1 通用配置

#### 7.1.1 `generateHtml` 属性

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `generate` | 是否启用页面生成 | 必填，无 DTD 默认；Parser 用 `Boolean.parseBoolean` | vue3和html | 参与 editable/viewOnly 页面产物门控；并不是所有 VO 表单元数据的总开关，见下文。 |
| `type` | 页面类型 | `editable`（配置对象构造值） | vue3和html | 可选 `editable` / `viewOnly` / `print`；print 不触发 Vue3 编辑或详情规则。 |
| `viewPath` | HTML 相对视图路径及文件名主体 | 未填取数据库表名小写 | html | 完整路径为基础包路径 + `/` + viewPath，末段加 `.html`；可带子目录，不决定 Vue3 文件名。 |
| `title` | HTML 页面标题 | 未填时由 HTML 文档生成器使用表简要备注 | html | `none` 不生成可见标题；不是 Vue3 列表标题，后者见 `viewVo.title`。 |
| `targetProject` | HTML 输出根目录 | 本属性 → Context `htmlTargetProject` → `src/main/resources/templates` | html | 不代替 `vueEndProjectPath`，也不控制 JQuery 静态 JS 根目录。 |
| `targetPackage` | HTML 基础包路径 | 本属性 → Context `htmlTargetPackage` → `moduleKeyword` → `html`（模块关键字为 null 时） | html | Parser 再按完整 viewPath 计算实际子目录。 |
| `overWriteHtmlFile` | 已有 HTML 文件是否允许覆盖 | `false` | html | 不控制 Vue3；最终还受写盘回调影响。 |
| `overWriteJsFile` | 已有静态 JS 文件是否允许覆盖 | `false` | html | 作用于 JQuery 插件的 JS/min.js。 |
| `overWriteCssFile` | 已有 CSS 文件是否允许覆盖 | `false` | html | 仅在实际生成样式文件时有意义。 |
| `default` | 选择共用表单元数据的页面配置 | **`true`**（`defaultConfig` 初值） | vue3和html | Vue 表单注解取第一个 default=true 的配置；若全为 false 则取第一个。多个页面应显式设定，不能按 DTD 注释推断省略为 false。 |
| `displayMode` | Vue 只读详情组件 `*Detail.vue` 的查看态展示风格 | `form` | vue3 | 可选 `form`（表单项布局）/ `descriptions`（`el-descriptions` 描述列表）；其他值解析时报错。仅 Vue 表单元数据所用的默认页面配置生效；`form` 不输出属性，产物与旧版一致。`descriptions` 时在 `vgoForm` 上输出 `displayMode="descriptions"`，渲染规则见 Framework [组件指南 §1.10](D:\vscode\tmri-ui4\packages\framework\docs\components-reuse-capability-overview.md#110-查看态描述列表展示模式displaymode)；运行时 `formConfig.displayMode` 可覆盖。 |
| `key` | DTD 预留页面键 | 无；`parseHtml` 未读取 | vue3和html | **未生效**，不用于选择 Vue3 页面或表单。 |

**多页面配置的两个不同选择规则**：Vue3 文件是否生成按整张表“是否存在已启用的 editable/viewOnly”判断；`VueHtmMetaAnnotationPlugin` 则从所有页面配置中选择上述默认配置，**不按 generate/type 过滤**。因此 `generate="false"` 仍可能成为 VO 表单注解来源；改为 print 也不等于关闭表单元数据。表单注解还要求对应 VO/字段实际生成且插件生效，不能只看前端输出目录。

#### 7.1.2 `property` 与字段状态

`property` 使用必填属性 `name`（属性名）和 `value`（属性值），均无默认值；影响取决于具体 name。以下四项按逗号分隔，使用数据库列名，并由配置计算阶段转入相关字段集合；不要与 Java/TS 属性名混写。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `name="htmlHiddenFields"` 的 `value` | 隐藏列 | 空；合并 Context、Table 及本页面集合 | vue3和html | 合并为集合而非子级替换；还可能影响列表字段计算。Vue 字段注解生成亦会筛选隐藏列，不保证仅产生一个前端 hidden 标志。 |
| `name="requiredColumns"` 的 `value` | 表单必填列 | 空；另合并列必填标志及 validator 派生 verify 中的 required | vue3和html | Vue 校验还读取列 nullable；前端校验不能代替服务端约束。 |
| `name="htmlReadonlyFields"` 的 `value` | 只读列 | 空；合并 Context、Table 及本页面集合 | vue3和html | Vue 写入表单级 readonlyFields；并非后端禁止更新。 |
| `name="htmlDisplayOnlyFields"` 的 `value` | 仅展示列 | 空；合并 Context、Table 及本页面集合 | vue3和html | 不等于隐藏或只读；需核对宿主表单提交行为。 |

#### 7.1.3 `pageNavigator`

`generateHtml` 可包含一个空元素 `pageNavigator`，由 Vue3 编辑/详情模板生成 `VgoPageNav` 配置。该元素仅在当前 1.8.0 DTD 中提供。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `includeElements` | 导航元素 | 必填，无默认值 | vue3 | 逗号分隔，语义同 `groupContainer.includeElements`：数据库列名，或 `groupContainer`、`htmlFileAttachment`、`approvalComment`、`htmlElementInnerList` 的 `elementKey`；按配置顺序生成；拒绝空项、重复项及未知元素。原 `columns` 属性已移除，继续配置将被 DTD 或解析器拒绝。 |
| `title` | 导航器标题 | 空字符串 | vue3 | 空标题仍传递给组件；是否显示标题栏由 `showTitle` 控制。 |
| `trigger` | 展开方式 | `auto` | vue3 | `auto` / `hover` / `click`。 |
| `placement` | 导航位置 | `right` | vue3 | `left` / `right`。 |
| `offset` | 锚点顶部偏移 | `0` | vue3 | 整数；可为负数。 |
| `width` / `railWidth` / `tickGap` | 展开宽度、收缩轨宽、刻度间距 | `180` / `36` / `14` | vue3 | 正整数；按 `VgoPageNav` 的组件契约解释。 |
| `maxHeight` | 面板最大高度 | 未设置（不输出，组件充满外部容器，上下各留 15px） | vue3 | 正整数；配置后取 min(maxHeight, 充满高度)。 |
| `edge` | 整页模式的水平边距；局部容器模式的上下安全间距 | `8` | vue3 | 非负整数；局部模式的水平刻度区位置由容器外侧预留区确定。 |
| `theme` | 主题 | `auto` | vue3 | `auto` / `light` / `dark`。 |
| `showTitle` | 是否显示标题栏 | `true` | vue3 | `true` / `false`。 |
| `scrollContainer` | 滚动容器 CSS 选择器 | 未设置（`VgoForm` 自动解析实际滚动容器） | vue3 | 显式配置时使用非空选择器字符串；未找到局部容器时使用整页模式。 |
| `zIndex` | 层级 | `120` | vue3 | 非负整数。 |

```xml
<generateHtml generate="true" type="editable" default="true">
    <pageNavigator includeElements="code_,detailGroup,name_,edit_file_attachment" title="" trigger="auto" placement="right"/>
</generateHtml>
```

每项固定 `level=1`，锚点 id 为 `nav-<实际列名或 elementKey>`。标题来源：列取数据库列注释（为空回退列名）；容器依次取 `title`、`name`；附件、审批意见、内置列表取 `label`；均为空时回退 `elementKey`。生成的 `anchors` 以运行时元素 id（字段为物理列名，容器与组件为 `elementKey`）为键；Framework 将锚点 id 设置到该元素外层栅格列，字段、容器或组件的运行时条件隐藏时导航项同步移除。Framework 同时兼容旧产物以字段名为键的映射。

局部滚动容器的外侧预留及导航定位规则以 [Framework 组件复用指南 §45.6](D:\vscode\mpmm-ui\packages\framework\docs\components-reuse-capability-overview.md#456-复用与测试关键点) 为准；生成器只传递配置，不生成表单内部留白或宿主布局样式。

以下约束在生成阶段明确校验：

1. 仅支持 `generate="true"` 的 `editable` / `viewOnly` 页面；`print` 页面不支持。
2. 列必须对应非 BLOB、未静态隐藏、实际进入 VO 表单元数据且包含在静态页面布局中的字段；附件、审批意见、内置列表必须是当前页面已生成的组件，且包含在静态页面布局中；容器必须在当前 `layout` 中声明，`tab` / `collapse` 的直接子容器（页签、折叠项）不支持导航，可改为导航其父容器。
3. 一个表存在多个 `generateHtml` 时，`pageNavigator` 必须配置在 Vue 表单元数据实际采用的页面配置上：第一个 `default="true"` 配置，若没有则为第一个配置。`VueHtmMetaAnnotationPlugin` 使用同一选择规则，因此不允许导航项与表单字段布局/隐藏配置脱节。
4. `items` 由 `includeElements` 生成，`activeId` 由组件根据滚动位置维护，不单独提供 XML 配置。

Vue3 的 Edit/Detail 组件只由上述选中的表单配置输出一次；同表的其他配置（例如后置 `print`）不会再输出同名组件并覆盖导航。已有业务组件须使用包含此修复的生成器重新生成后生效，不直接手改受保护产物。

### 7.2 页面布局

#### 7.2.1 `layout`

省略节点时 Parser 仍建立 `HtmlLayoutDescriptor`。Vue3 不是直接套用 HTML DOM，而是从布局配置生成表单/字段/容器注解。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `loadingFrameType` | HTML 页面打开方式 | `pop` | html | `pop` / `inner` / `full`；不控制 Vue3 弹窗。 |
| `pageColumnsNum` | 每行字段数 | `2` | vue3和html | `1,2,3,4,6,12`；Vue 普通字段 span=`24/列数`，长文本/编辑器还可调整为 24。 |
| `barPosition` | HTML 工具条位置 | `bottom` | html | `bottom` / `top`。 |
| `uiFrameType` | HTML 渲染分支 | **`layui`**（当前类初值） | html | DTD 接受 layui/zui/elPlus/antd；当前 `JavaClientGeneratePlugins` 的 HTML 文档分支仅实现 layui、zui，其余返回 false。不能按 DTD 旧注释认为默认 elPlus，或认为设置 elPlus 才生成 Vue3。 |
| `exclusiveColumns` | 独占一行的数据库列 | 空列表 | vue3和html | 逗号分隔；Vue 字段 span=24。 |
| `borderWidth` | HTML 内容边框宽度 | `1`（`ConstantsUtil.HTML_BORDER_WIDTH`） | html | Parser 用整数解析，填 `1` 而非 `1px`；偏离默认边框配置会触发样式文件生成。 |
| `borderColor` | HTML 边框颜色 | `#eee` | html | 与宽度共同决定是否输出 CSS。 |
| `labelWidth` | 表单标签宽度 | `120px` | vue3和html | 写入 VueFormMeta，也用于 HTML 内嵌列表 form 打印标签宽度；如 `auto`、`100px`，不等于 labelCss。 |
| `labelPosition` | 标签位置 | `right` | vue3 | `left` / `right` / `top`，由宿主表单解释。 |
| `size` | 控件大小 | `default` | vue3 | `large` / `default` / `small`。 |
| `popSize` | 表单弹窗大小 | `default` | vue3 | `largeX` / `large` / `default` / `small`。 |
| `popDraggable` | 弹窗可拖动 | `true` | vue3 | 写入表单元数据，不控制 HTML loadingFrameType。 |

#### 7.2.2 `groupContainer`

位于 `layout` 下，可递归嵌套。以下属性由 `VueFormContainerMetaDesc` 转为容器注解，不能据此保证旧 HTML 模板同样实现 tab/card/collapse。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `elementKey` | 容器唯一键 | DTD 必填 | vue3 | 不与列名、属性名、其他组件键重名；供 includeElements 等引用。 |
| `name` | 容器名称 | 未设置不输出 | vue3 | 与唯一键、标题区分。 |
| `type` | 容器类型 | DTD 必填；Parser 缺失则丢弃该容器 | vue3 | `border` / `tab` / `card` / `collapse`。 |
| `title` | 容器标题 | 未设置不输出 | vue3 | 不改变内嵌列表 label 的配置值。 |
| `span` | 容器占用栅格 | `24` | vue3 | 24 栅格制。 |
| `columnNum` | 容器内字段列数 | **`1`**（不是 DTD 注释中的 2） | vue3 | `1,2,3,4,6,12`；不要与 span 混淆。 |
| `afterColumn` | 放置在指定元素后 | 未设置不输出 | vue3 | 最终定位由运行时布局处理；生成时校验，引用不可定位的元素中止生成。 |
| `includeElements` | 容器包含的元素 | 空列表 | vue3 | 逗号分隔列名或组件 elementKey；生成时校验，引用不存在的元素或多容器重复声明将中止生成。 |
| `noBorder` | 无边框 | `false` | vue3 | 写入容器元数据。 |
| `hideExpression` | 隐藏条件 | 未设置不输出 | vue3 | 表单表达式，不是 SQL；见 7.3.2。 |
| `className` | 容器 CSS 类 | 未设置不输出 | vue3 | 类样式须由宿主提供。 |

父容器键由 XML 嵌套层级计算：顶层无父键，子层使用直接父容器 elementKey；当前 DTD **没有** `parentElementKey` 属性，不能照旧注释手填。

#### 7.2.3 布局实践建议与宿主边界

**推荐实践：** 普通表单优先评估增加一个 `type="border"`、`noBorder="true"` 且不设置 `title` 的外层 `groupContainer`，统一管理顺序、分组和列数；这是设计建议，不是强制增加的生成默认值。小而简单的表单可不设容器，但仍须检查最终顺序与对齐。

字段按业务操作习惯排列，而非机械照搬表结构。无显式编排时，数据库列经内省和生成后的顺序会影响初始字段顺序；这不保证与物理列顺序完全相同，继承、隐藏和附加组件也会参与。**需要重新排序或稳定业务顺序时，必须在对应容器的 `includeElements` 中显式列出所需字段/组件顺序**，使用数据库列名或组件 `elementKey`，不为页面排序调整数据库物理列。生成器将该列表按序写入容器元数据，最终显示须由目标宿主消费并核对。

字段多时可按业务主题/信息类型设置多个容器，短字段适度多列，说明、富文本、附件和子表按需独立区域。分别确认 `layout.pageColumnsNum`、容器 `columnNum`、容器 `span` 和字段独占行；容器 `columnNum` 当前默认 1，不继承“页面默认两列”的假设。

**已知宿主限制：** 当前示例 Framework 的 `LayoutItems.vue#getSpan` 在容器 `columnNum > 0` 时，对普通字段直接返回 `24/columnNum`，优先于字段 span。因此生成器为长 input、editor 或 `exclusiveColumns` 输出 span=24，不保证其在多列容器里仍独占一行。需要整行显示时，可将长文本放入 `span="24"`、`columnNum="1"` 的独立子容器；若业务要求同一多列容器混排且保留字段独占行，先评审 Framework 能力，不把配置建议冒充已经实现的运行行为。该观察只针对当前示例源码，不推定所有宿主相同。

以下为放入既有 `generateHtml` 的布局示意；表须实际包含 `subject_`、`apply_date`、`remark_`，否则先替换为真实列。外层无标题，短字段两列，长文本区域单列：

```xml
<layout pageColumnsNum="2" exclusiveColumns="remark_">
    <groupContainer elementKey="mainGroup" type="border"
                    noBorder="true" columnNum="2"
                    includeElements="subject_,apply_date,descriptionGroup">
        <groupContainer elementKey="descriptionGroup" type="border"
                        noBorder="true" span="24" columnNum="1"
                        includeElements="remark_"/>
    </groupContainer>
</layout>
```

**结果检查：** 核对 `VueFormContainerMeta` 中的包含顺序与父键、`VueFormItemMeta` 的 span，以及宿主实际表单中的排列、整行区域、条件隐藏、标签对齐和弹窗/窄屏效果。不能只检查 XML 合法；列表列排序和查询区布局也不由此片段自动确定。源码入口见 §7.8；示例运行时依据为 `D:\vscode\mpmm-ui\packages\framework\src\components\vgoForm\items\LayoutItems.vue` 的 `getElementIds/getSpan`。

### 7.3 输入组件配置

#### 7.3.1 `htmlElementDescriptor`：字段、控件与数据源

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `column` | 绑定数据库列 | DTD 必填 | vue3和html | Parser 用作 name；内省绑定失败会警告并移除配置，不是新增虚拟字段的方法。 |
| `tagType` | 控件类型 | DTD 必填；显式节点不自动补齐 | vue3和html | 可选值见当前 DTD `%tagType;`；Vue 将 dropdownlist 转为 select，markdown 仅 vue3 表单生效（见 §7.3.6）。省略整个 descriptor 时才可能由列规则推导控件。 |
| `dataSource` | 字典/枚举/实体等来源 | 未设置；可被 dataFormat、自动列规则补齐 | vue3和html | 取当前 DTD `%dataSource;` 值，如 Dict/DictData/DictSys/DictUser/DictEnum/Department/User/Organization/InnerList；不是任意 bean 标识。 |
| `dataUrl` | 选项/数据接口 | 显式值优先；字典来源可计算，见下文 | vue3和html | getter 对非空且无前导 `/` 的值补 `/`，不应未经核对就写外部绝对 URL。 |
| `dataFormat` | 快捷语义/日期格式 | 未设置 | vue3和html | 是否/有无/性别/启停/缓急/级别会转换为对应枚举来源；日期类保留给日期控件处理。该转换可覆盖原 dataSource/enumClass，避免矛盾配置。 |
| `otherFieldName` | 关联显示值属性 | 显式值优先；普通输入/日期等通常取原 Java 属性；其他常去掉末尾 Id 再加 Text，否则属性名加 Text | vue3和html | `ConfigUtil.getOverrideJavaProperty` 计算，默认列还可能有专用映射；必须核对实际 VO 字段。 |
| `beanName` | 引用数据的 bean/类型 | 未设置；部分自动列描述有专用来源 | vue3和html | Dict 引用须与后端转换及选项服务对应，不自动实现该服务。 |
| `applyProperty` | 引用对象显示属性 | 未设置，无 Parser 通用默认 | vue3和html | 与 keyMapLabel 不同：前者描述引用对象转换，后者描述远程选项字段映射。 |
| `applyPropertyKey` | 引用对象值属性 | 未设置，无 Parser 通用默认 | vue3和html | 应与保存字段类型及后端关联键一致。 |
| `enumClassFullName` | 枚举全类名 | 显式值，或由 dataFormat 推导 | vue3和html | DictEnum 使用；枚举类必须在实际运行 classpath。 |
| `dictCode` | 字典编码 | 未设置；DictSys/DictData/DictUser 无 dataUrl 时缺省取列名转小驼峰 | vue3和html | 有显式 dataUrl 时不执行这段补值逻辑。 |
| `callback` | 选择回调名 | 未设置 | vue3和html | HTML 可与关系方法后缀关联；Vue 写入字段注解，不代表业务回调已自动实现。 |
| `switchText` | 开关文案 | 显式值 → dataFormat 对应枚举文案；否则可为空 | vue3和html | 不将 DTD 的“启用/禁用”注释当所有控件的统一缺省。 |
| ~~`verify`~~ | （已移除） | — | — | 属性已删除；layui `lay-verify` 由 `validator` 子元素自动派生：required→required、type=email/url/mobile 同名透传、money→amount、idCard→identity、数值族→number、其余命名验证器与 `validator` 自定义名原样透传；date/time/datetime/number/limit 仍由列类型与长度自动补充。 |
| `labelCss` / `elementCss` | 标签/组件附加样式 | 未设置 | vue3和html | Vue 写入字段元数据；实际样式支持依组件实现。 |
| `dataFmt` | 旧 HTML 控件格式 | 未设置 | html | 不同于 dataFormat；Vue 日期格式计算读取 dataFormat/列类型，未将 dataFmt 作为 valueFormat 传递。 |
| `dateRange` | 日期范围选择 | `false` | vue3 | 与日期 dataFormat 联合计算 yearrange/monthrange/daterange/datetimerange。 |
| `multiple` | 多选 | `false` | vue3和html | 日期可转 years/months/dates，引用选择为多值；保存类型/序列化须匹配。 |
| `listKey` | 引用列表标识 | 未设置 | vue3和html | 不会自动创建相应列表配置。 |
| `listViewClass` | 引用列表 VO 类 | 未设置 | vue3和html | Vue 写为 sourceListViewClass；必须有可用列表元数据。 |

字典 URL 的实际补值（`TableConfiguration.setHtmlElementDescriptorColumn`）：DictSys → `/system/sys-cfg-dict-impl/option/{dictCode}`，DictData → `/system/sys-dict-data-impl/option/{dictCode}`，DictUser → `/system/dict-content-impl/option/{dictCode}`。仅当 dataSource 匹配且 dataUrl 为空时执行；这些是当前生成器约定，并非所有宿主已有对应接口。

无显式描述时，`TableConfiguration.generateDefaultElementDescriptor` 的列规则会为 state_、priority_、wf_state、parent_id、备注以“是否”开头等列建立描述；Vue 的后备类型推断为数值→number、日期/时间→date/time、长文本→editor、Boolean→switch、其他→input。普通 input 长度大于 499 占满行，大于 1499 转 textarea；editor 与 markdown 占满行。不要把自动列规则等同于任意业务字段都已有正确字典、权限和联动。

##### 文本输入实践建议

以下为当前 1.8.0 源码 `VueFormGenerateUtil.setComponentName` 的行为；前提是最终组件为 `input` 且绑定了内省列。textarea 是 input 的 `type`，并非独立 `tagType`：

| 内省列长度 | 该分支的输出 | 设计影响 |
|---|---|---|
| 499 及以下 | 不因长度强制 span=24，也不设置 textarea | 是否单行仍按业务需求判断 |
| 500～1499 | span=24，不因长度设置 textarea | 单行输入也可能占满一行，不要只按多列数估算布局 |
| 1500 及以上 | span=24、type=textarea | 适用于容量确实较大的多行纯文本；边界是大于 1499，不是大于等于 1499 |

LONGVARCHAR 等被识别为 `isLongVarchar()` 的列，在无显式描述时先走 editor 推断，不经过普通 input 阈值分支；显式选择其他组件也不适用此表。字段 span 在容器中的实际呈现还受 §7.2.3 的宿主规则影响。

**推荐实践：** 先确定业务容量和纯文本/富文本语义，再利用相符的类型、长度约定。不要只为生成 textarea 把原本较短的字段放大到 1500，也不要将“能输入换行”当成必须存储富文本。当前 DTD 的 `tagType` 不含 textarea，`htmlElementDescriptor` 也没有通用 `type` 属性；短字段需要多行时，先核对所用版本是否已有完整配置接点，没有时评审生成器通用完善或受保护的 Framework/业务扩展，不能编造 `tagType="textarea"`、`type="textarea"` 或未经消费验证的 property 配置。

**结果检查：** 检查内省类型/长度、生成的 component/type/span、前后端长度校验，以及换行保存后重新打开、详情展示和窄屏布局；不要把字段容量、输入控件和最终占宽视为同一个配置。

#### 7.3.2 远程选项、联动、显隐与只读链接

以下为 `htmlElementDescriptor` 的其余属性；标注 vue3 的项已进入 Vue 字段元数据，不据此承诺旧 HTML 分支支持相同表达式。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `remoteApiParse` | 使用远程解析 | `false` | vue3 | 生成字段标志；接口响应须符合宿主协议。 |
| `remoteToTree` | 远程选项转树 | `false` | vue3 | 树关系字段及转换规则由运行时决定。 |
| `remoteAsync` | 远程异步模式 | `false` | vue3 | 不是生成时请求远程数据。 |
| `keyMapLabel` / `keyMapValue` | 远程选项 label/value 字段映射 | 配置对象为空；注解描述器分别以 name/id 为省略比较值 | vue3 | DTD 注释写 label/value，不能当作 Parser 默认；最终默认核对 basic 注解和宿主。 |
| `enablePager` | 引用列表分页 | **`false`**（继承配置类布尔初值） | vue3 | TableSelect 也共用此初值，不是其 DTD 注释所写 true。 |
| `vxeListButtons` | 引用列表工具栏动作键 | 空列表 | vue3 | 逗号分隔；转换为 toolbarActions，不是自动实现 handler。 |
| `defaultFilterExpr` | 引用列表默认过滤 SQL | 未设置 | vue3 | SQL 用 `=`；不应接受客户端任意 SQL，业务授权须在服务端实现。 |
| `hideExpression` | 隐藏条件 | 未设置 | vue3 | 表单表达式如 `$.state == 1`；按 Java/TS 属性名引用，而不是数据库列名。 |
| `disabledExpression` | 禁用条件 | 未设置 | vue3 | 与隐藏不同；禁用不构成后端写权限校验。 |
| `dataUrlParams` | 数据请求附加参数 | 未设置 | vue3 | 占位符替换依宿主协议；XML 中 `&` 须写作 `&amp;`。 |
| `watchFields` | 选项刷新监听字段 | 空集合 | vue3 | 逗号分隔表单属性名；只对消费此配置的组件生效。 |
| `renderHref` | 只读字段链接化 | `false` | vue3 | 不同于 HTML 子节点 hrefElement；还依赖宿主路由。 |
| `hrefDataKeyField` | 链接目标数据键属性 | 未设置 | vue3 | 当前显示值不是记录键时显式提供；配合 renderHref。 |
| `tips` | 字段提示 | 未设置 | vue3 | 写入 Vue 字段元数据。 |

显隐表达式与 SQL 过滤表达式是两种语言。DTD 提示可引用 `$`（当前表单）、viewStatus、currentUser，但变量注入及求值由宿主实现；本章不保证所有 HTML/Vue 控件均支持，也不把显示条件当权限规则。

#### 7.3.3 `htmlTableSelectDescriptor`

Parser 复用普通 descriptor 解析，随后强制 dataSource=Dict，tagType 缺省 tableselect。下表覆盖其专有声明；其余已声明属性按 7.3.1、7.3.2 对应行读取，不是继承普通节点的全部可选属性。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `column` | 保存选择值的列 | DTD 必填 | vue3和html | 仍须绑定真实列。 |
| `tagType` | 表格选择形式 | `tableselect` | vue3和html | 还可为 tableSelectPop；不改变强制 Dict 来源。 |
| `dataUrl` / `beanName` / `listKey` / `listViewClass` | 接口、引用类型、列表标识与 VO 类 | **四项在 DTD 均必填** | vue3和html | 即使某运行时可能推导，验证型 XML 也不能省略。 |
| `otherFieldName` / `applyProperty` / `applyPropertyKey` / `callback` | 回填与回调 | 同普通 descriptor | vue3和html | 不会自动提供引用查询业务。 |
| `multiple` | 多选 | `false` | vue3和html | 默认单选。 |
| `enablePager` | 分页 | `false` | vue3 | 显式配置 true 才能依靠生成标志开启。 |
| `dataUrlParams` / `defaultFilterExpr` / `hideExpression` / `disabledExpression` | 参数、过滤、显隐、禁用 | 未设置 | vue3 | 语义与 7.3.2 一致。 |
| `renderHref` / `hrefDataKeyField` / `tips` | 只读链接及提示 | false / 未设置 / 未设置 | vue3 | 语义与 7.3.2 一致。 |

#### 7.3.4 `htmlSwitchDescriptor`

`htmlSwitchDescriptor` 是开关字段的简写节点：`generateHtml` 直接子节点与 `reusableElements` 中均已解析，走普通 descriptor 解析链（`validator` 等子节点同 `htmlElementDescriptor`），未显式配置 `tagType` 时按元素名补 `switch`；显式配置时归一为标准 codeName。早于本轮修复的版本会静默忽略该节点，升级既有配置后应核对开关字段是否按预期进入描述符池。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `column` | 开关绑定列 | DTD 必填 | vue3和html | 仍须绑定真实列。 |
| `tagType` | 控件类型 | `switch`（未配置时按元素名补默认） | vue3和html | 显式配置时归一为标准 codeName。 |
| `dataUrl` / `dataFormat` / `dataSource` | 数据接口、快捷格式、来源 | 普通描述器逻辑 | vue3和html | dataFormat 限启停/有无/是否，dataSource 限 Dict/DictData/DictUser/DictSys/DictEnum。 |
| `otherFieldName` / `beanName` / `applyProperty` / `applyPropertyKey` / `dictCode` | 回填与字典映射 | 普通描述器逻辑 | vue3和html | 不额外支持 enumClassFullName 属性。 |
| `callback` / `switchText` | 回调与文案 | 普通描述器逻辑 | vue3和html | — |
| `hideExpression` / `disabledExpression` / `watchFields` / `tips` | 状态、联动与提示 | 普通描述器逻辑 | vue3和html | 语义见 §7.3.2。 |

#### 7.3.5 `htmlFormExtendDescriptor`

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `column` | 设计 JSON / 数据 JSON 保存列 | DTD 必填 | vue3 | 按真实数据库列绑定，不会建立新持久化字段。 |
| `tagType` | 自定义表单设计/渲染控件 | DTD 必填 | vue3 | formDesign / formRender；复用普通 descriptor 解析后写入 Vue 字段注解。 |
| `parentFormKey` | 设计时父表单键 | 未设置 | vue3 | 运行时用以定位父表单容器。 |
| `designIdField` | 渲染时设计 ID 的属性 | 未设置 | vue3 | 应是宿主可读取的表单属性。 |
| `designRestBasePath` | 设计资源接口基础路径 | 未设置；Parser 保存到 dataUrl | vue3 | 读取时同样可能补前导 `/`。 |
| `configJsonfield` | 设计配置 JSON 属性名 | `jsonContent` | vue3 | 大小写以此拼写为准；不是 dataUrl 成员。 |
| `hideExpression` / `disabledExpression` | 隐藏/禁用条件 | 未设置 | vue3 | 同 7.3.2。 |

DTD 的子内容模型为 `properties*`，而 Parser 只识别 `property`；不要在此节点内配置 property 并期待同时通过当前 DTD 验证及解析。此处只记录限制，本次不修改 DTD/Parser。

#### 7.3.6 `tagType="markdown"`：Markdown 表单字段

`tagType="markdown"` 是 vue3 专用控件声明：`htmlElementDescriptor` 按普通 descriptor 解析，`setComponentName` 将其透传为 `@VueFormItemMeta(component = "markdown")`，宿主表单按 `component='markdown'` 渲染 Markdown 编辑器。

- **布局**：与 `editor` 一致强制 `span=24`（整行）；默认 placeholder 为“请输入内容”。
- **可用页面**：仅 editable / viewOnly；`generateHtml type="print"` 配置 markdown 字段在解析期即抛出 `generateHtml.type="print" 不支持 tagType="markdown"`，不会静默降级。
- **宿主契约**：Framework `EFormComponentType.markdown` → `RenderFormItem` → `VgoMarkdownEditor`（vditor）。编辑态即时渲染，查看态 `Vditor.preview` 只读渲染，`preview.markdown.sanitize` 默认开启。编辑器高度、mode、cdn、上传配置经表单项 `props` 透传（`height`/`mode`/`cdn`/`upload`/`vditor`）；字段值就是 Markdown 原文，上传参数回填等运行时接线属于宿主业务配置，不在生成器侧承诺。
- **适用范围**：正文、说明、指引类长文本；不替代富文本 `editor`（HTML 存储）与纯文本 textarea 语义。

示例：

```xml
<htmlElementDescriptor column="content_md" tagType="markdown"/>
```

#### 7.3.7 `htmlMarkDownDescriptor`：Markdown 编辑器独立描述符

`htmlMarkDownDescriptor` 是 Markdown 表单字段的独立描述节点：`generateHtml` 直接子节点与 `reusableElements` 中均已解析，走普通 descriptor 解析链（`validator` 等子节点同 `htmlElementDescriptor`），解析阶段并入 elementDescriptors 配置，tagType 固定为 `markdown`（节点本身不声明 tagType）。与 §7.3.6 的 `tagType="markdown"` 等价，额外提供编辑器专属属性；`generateHtml type="print"` 配置该节点在解析期即抛出 `generateHtml.type="print" 不支持 htmlMarkDownDescriptor`。

专属属性尽量映射 vditor 原生选项，经 `@VueFormItemMeta` → `FormItem.props` → `VgoMarkdownEditor` 链路消费；`maxHeight` 非 vditor 原生项，由组件以 CSS `max-height` 约束 `.vditor` 实现；`readonly`/`hideExpression`/`disabledExpression`/`tips` 属表单层机制。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `column` | Markdown 绑定列 | DTD 必填 | vue3 | 列不存在时配置被忽略并告警。 |
| `readonly` | 是否只读 | `false` | vue3 | `true` 时将列 javaProperty 并入表单 readonlyFields，前端以只读预览态渲染。 |
| `uploadUrl` | 编辑器内置上传接口 | 未设置 | vue3 | 映射为 `props.upload.url`；未指定时组件兜底为附件表 `view_md_attachment` 生成的默认上传接口 `webcore/view-md-attachment-impl/upload`。 |
| `height` | 编辑器高度 | 未设置（组件默认 360） | vue3 | vditor 原生选项，仅数值（px）；非数值配置不下发。 |
| `minHeight` | 编辑器最小高度 | 未设置 | vue3 | vditor 原生选项，仅数值（px）；非数值配置不下发。 |
| `maxHeight` | 编辑器最大高度 | 未设置 | vue3 | 非 vditor 原生项；组件以 CSS `max-height` 约束 `.vditor` 容器，支持数值或带单位字符串。 |
| `mode` | 编辑器模式 | 未设置（组件默认 `ir`） | vue3 | vditor 原生选项：`ir`/`sv`/`wysiwyg`。 |
| `cdn` | vditor 静态资源路径 | 未设置（组件默认 `/vditor`） | vue3 | vditor 原生选项。 |
| `placeholder` | 输入占位提示 | 未设置（默认“请输入内容”） | vue3 | vditor 原生选项，覆盖普通 descriptor 的默认占位推导。 |
| `hideExpression` / `disabledExpression` / `tips` | 状态与提示 | 普通描述器逻辑 | vue3 | 语义见 §7.3.2。 |

示例：

```xml
<htmlMarkDownDescriptor column="content_md" height="420" minHeight="200" maxHeight="800"
                        mode="ir" uploadUrl="/bizcore/vbiz-manual-attachment-impl/upload"/>
```

### 7.4 校验、链接与按钮

#### 7.4.1 `validator`

可作为普通 descriptor、`htmlSwitchDescriptor`、`htmlTableSelectDescriptor` 的子节点；同一字段可声明多个 `validator` 元素。各验证维度（required/type/min-max/len/pattern/validator 函数）独立成规则叠加，同维度内取首个匹配配置生效。

**兜底与优先级：** 未配置 `validator` 时按列类型与长度推导兜底规则（非空列 → `required`、String 列长 → `max`、数值列 → number/integer 类型、可推导 minLength → `min`）；配置了 `validator` 时，与列类型/长度同维度的验证优先取显式配置值，其余维度继续叠加。`scope` 决定规则生效面：0（通用）同时下发，1 仅表单（el-form）规则，2 仅内嵌 vxe 表格列规则。

**required 规则的 type 派生：** 非空必填规则同时携带按绑定值类型推断的 `type`（数值派生类型 number/integer/float 归一为 `number`、布尔 → `boolean`、checkbox/checkboxGroup 等数组取值控件 → `array`），避免前端 async-validator 对未声明 type 的规则默认按 string 校验而误报 `xxx is not a string`；date、url/email 等字符串绑定类型与命名验证器不补 type，由运行时按绑定值类型兜底推断。required 只承担非空与数值类型检查，精度语义仍由独立 type 规则承担。

**layui `lay-verify` 派生：** 原 `htmlElementDescriptor.verify` 属性已移除，`validator` 是唯一校验配置源。解析器按 `validator` 配置派生 lay-verify token：`required="true"`→required；`type=email/url/mobile` 等→同名 token；`money`→amount、`idCard`→identity、`digits/positiveInteger/integer/float/number`→number；其余命名验证器与 `validator` 自定义名原样透传；`date/time/datetime/number/limit` 仍由列类型与长度自动补充。派生 required 同时汇入 `elementRequired`/`beValidated`，与原 verify 链路等价。`htmlElementInnerList` 的 `verify` 属性不受影响（仅 required 有效）。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `scope` | 规则适用范围 | `0`（未指定，通用）；DTD 显式仅允许 1/2 | vue3 | 1 为表单，2 为内嵌表格编辑；按匹配 scope 或 0 筛选。 |
| `required` | 必填 | Boolean 未设置；规则先看列非空，再看 validator=true/requiredColumns | vue3 | false 不能取消非空列必填；可空列上显式 `required="true"` 会同时补后端 `@NotNull`/`@NotEmpty`。 |
| `type` | 验证值类型/命名验证器 | 显式规则优先，否则由 JavaTypeMapEnum 按字段类型推导 | vue3 | 值域见 `%validatorType;`：A 组为 async-validator 内置类型（string/number/…/email/url），B 组命名验证器按 `validator` 规则名下发，见下节清单；不要与 tagType 混用。 |
| `min` | 下限/最短长度 | 列 minLength>0 时可推导，再由显式规则覆盖 | vue3 | Parser 要求可解析为数值，否则添加警告。 |
| `max` | 上限/最长长度 | 字符串列长度可推导，再由显式规则覆盖 | vue3 | 字符串列的 min/max 与 `len` 还会映射后端 `@Size`；数值列映射 `@DecimalMin`/`@DecimalMax`。 |
| `len` | 精确长度 | 配置对象未设置 | vue3 | string/array 使用；同时生成后端 `@Size(min=max=len)`，应核对生成规则而非仅看 XML。 |
| `pattern` | 正则 | 未设置 | vue3 | 字符串列同时生成后端 `@Pattern`；注意 XML 与 Java 注解字符串的转义。 |
| `enum` | 允许值集合 | 未设置 | vue3 | **已知实现偏差**：规则描述器 ENUM 分支读取 pattern 而非 enumList（generator-core-ISSUE-0017），不能保证按声明值输出。 |
| `whitespace` | 仅空白输入的校验标志 | Boolean 未设置 | vue3 | Parser 读取，但当前规则描述器未传递该配置，不应承诺生效。 |
| `transform` | 校验前转换函数 | 未设置 | vue3 | 作为规则文本输出；宿主须支持。 |
| `validator` | 自定义校验函数名或命名验证器名 | 未设置 | vue3 | 可填命名验证器名（同 type 的 B 组，不区分大小写，如 `validator="mobile"`）或宿主已注册的函数字符串名；不会生成业务函数实现。业务自定义名须在前端 `src/modules/<域>/<业务>/PrivateUseFormValidators.ts` 用 `registerValidator` 注册同名函数（见前端开发手册 vgo-form-validation-dev-guide §3.3），未注册名前端降级告警；该名同时作为 layui lay-verify token 透传。 |
| `message` | 校验提示 | 显式配置或按列备注/规则类型生成 | vue3 | 各规则分支取值不完全一致，不是所有规则的全局覆盖值。 |
| `trigger` | 校验触发方式 | 采用显式值的规则分支优先取配置；否则 scope=1 为 blur、scope=2 为 change | vue3 | DTD 为 blur/change/submit/blurChange；非空列必填等分支直接采用范围默认值，不读取本项。 |
| `compareField` | 跨字段对照字段 | 未设置 | vue3 | equalTo/dateNotBefore/dateNotAfter 适用；可填数据库列名（生成时解析为 Java 属性名）或表单属性名。 |
| `compareLabel` | 对照字段提示名 | 对照列注释，仍无则回退 compareField 原值 | vue3 | 仅用于错误文案。 |
| `compareValue` | 直接给定对照值 | 未设置 | vue3 | 未配置 compareField 时生效。 |
| `allowEqual` | 日期比较是否允许相等 | `true` | vue3 | false 时要求严格大于/小于。 |
| `precision` | 小数位数 | `2` | vue3 | money 验证器适用。 |
| `allowNegative` | 是否允许负数 | `false` | vue3 | money 验证器适用；数值列金额默认补 `@DecimalMin("0")`。 |
| `requireSpecial` | 强制包含特殊字符 | `false` | vue3 | password 验证器适用。 |

##### 命名验证器清单与前后端映射

`type` 或 `validator` 属性命中下列命名验证器（不区分大小写）时，规则以 `validator="<名称>"` 下发到前端：Framework `vgoForm` 经 `getValidator` 解析为 `commonValidators` 已注册函数；scope=2 的内嵌 vxe 表格由 `VgoVxeTable` 自动适配其校验签名。`ValidatorPlugin` 同时按 jakarta.validation 能力生成后端等价约束；@Pattern/@Email 只对字符串列输出，无对应能力的跨字段验证器仅前端生效。A 组内置类型 `email`/`url`（type 规则）亦分别映射后端 `@Email`/`@Pattern`。

| 验证器 | 用途 | 可调参数 | 后端映射 |
|---|---|---|---|
| `mobile` | 手机号 | — | `@Pattern` |
| `digits` | 纯数字 | — | `@Pattern` |
| `positiveInteger` | 正整数（>0） | — | 数值列 `@Positive`；字符串列 `@Pattern` |
| `money` | 金额（默认非负） | `precision`/`allowNegative` | 字符串列 `@Pattern`；数值列默认 `@DecimalMin("0")`，小数位由列长 `@Digits` 覆盖 |
| `idCard` | 身份证 15/18 位 | — | `@Pattern`（格式段；18 位校验码仅前端验证） |
| `tel` | 固定电话 | — | `@Pattern` |
| `postalCode` | 6 位邮编 | — | `@Pattern` |
| `ipv4` | IPv4 地址 | — | `@Pattern` |
| `mac` | MAC 地址 | — | `@Pattern` |
| `chinese` | 仅中文（含间隔号） | — | `@Pattern` |
| `username` | 登录名：字母开头+字母数字下划线 | `min`/`max` 长度 | `@Pattern`（长度由 `@Size` 覆盖） |
| `plateNo` | 车牌号（含新能源） | — | `@Pattern` |
| `password` | 密码强度：默认6-20位含字母+数字 | `min`/`max`/`requireSpecial` | `@Pattern` |
| `equalTo` | 与对照字段值一致（确认密码等） | `compareField`/`compareValue`/`compareLabel` | 无对应能力，仅前端 |
| `dateNotBefore` | 字段值不得早于对照日期 | `compareField`/`compareValue`/`compareLabel`/`allowEqual` | 无对应能力，仅前端 |
| `dateNotAfter` | 字段值不得晚于对照日期 | `compareField`/`compareValue`/`compareLabel`/`allowEqual` | 无对应能力，仅前端 |

示例：

```xml
<htmlElementDescriptor column="phone_no" tagType="input">
    <validator type="mobile" message="手机号格式不正确"/>
</htmlElementDescriptor>
<htmlElementDescriptor column="end_date" tagType="date">
    <validator type="dateNotBefore" compareField="begin_date" allowEqual="true"/>
</htmlElementDescriptor>
<htmlElementDescriptor column="amount" tagType="number">
    <validator type="money" precision="2" allowNegative="false" min="0" max="999999.99"/>
</htmlElementDescriptor>
<htmlElementDescriptor column="login_name" tagType="input">
    <validator type="username" min="4" max="20"/>
</htmlElementDescriptor>
```

#### 7.4.2 `hrefElement`

普通 descriptor 下可配置一个，用于 HTML 字段附加链接；Vue 字段链接请用 renderHref/hrefDataKeyField。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `href` | 链接地址 | DTD 必填；Parser 空值则丢弃 | html | 不自动创建目标路由。 |
| `target` | 打开目标 | 配置类 **`_blank`**；DTD 显式值 blank/self/parent/top | html | 省略值与显式值拼写不同，需核对实际 HTML。 |
| `type` | 滑出/弹窗方式 | **`slideLeft`**（不是注释中的 slideRight） | html | 还支持 slideRight/slideDown/slideUp/pop。 |
| `text` / `title` | 文案/提示标题 | 配置对象未设置 | html | 不将 DTD 注释中的列备注回退视为 Parser 行为。 |
| `icon` | 图标 | 未设置 | html | 图标资源由宿主提供。 |
| `keySelector` | 取记录键的选择器 | `#id` | html | 配合页面实际 DOM。 |
| `hideExpression` | 隐藏条件 | 未设置 | html | 具体消费以 HTML 控件实现为准。 |
| `method` / `disabledExpression` | 回调/禁用条件 | DTD 声明但 Parser 未读取 | html | **当前未生效**，不要假定配置后自动创建回调。 |

#### 7.4.3 `htmlButton`

generateHtml、普通 descriptor、innerList 下可声明按钮；Vue 列表按钮另见第 5.3 节。按钮定义不等于自动加入所有工具栏，需有对应动作键引用/模板消费；innerList 的 vxeListButtons/actionColumn 会参与动作描述转换。

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `id` | 动作键 | DTD 必填 | vue3和html | 应与工具栏/行操作动作键匹配。 |
| `label` / `title` | 文案/标题 | 未设置 | vue3和html | 标准动作可能另有既有描述；自定义动作应明确提供。 |
| `handler` | 处理函数 | 未设置 | vue3和html | 引用宿主实现，不会自动实现业务。 |
| `icon` / `elIcon` | 图标 | 未设置 | vue3和html | 按实际前端实现选用，不能保证两种图标通用。 |
| `type` | 按钮语义样式 | `primary` | vue3和html | primary/success/warning/danger/info。 |
| `text` / `isLink` / `isRound` / `isCircle` / `isPlain` | 文本、链接、圆角、圆形、朴素样式 | 均 `false` | vue3和html | 是否呈现取决于动作注解/模板及组件支持。 |
| `classes` / `css` | 类名/内联样式 | 未设置 | vue3和html | 不自动生成样式资源。 |
| `showCondition` | 显示条件 | 字符串 `true` | vue3和html | 不同于 hideExpression 的隐藏语义。 |
| `disabledCondition` | 禁用条件 | 字符串 `false` | vue3和html | 不是服务端授权。 |
| `configurable` | 是否可配置 | `false` | vue3和html | 由消费动作元数据的宿主解释。 |
| `localeKey` | 国际化键 | 未设置 | vue3和html | Vue Framework 按宿主当前语言翻译，语言链中无此键时回退 `label`；其他 HTML 消费端行为以其实现为准。业务键须由宿主提供。 |
| `componentType` | 动作组件类型 | `button` | vue3和html | icon/text/popSelect/button。 |
| `uiFrameType` | DTD 预留框架选择 | Parser 未读取 | vue3和html | **当前未生效**，不切换按钮生成分支。 |

**自定义按钮国际化配置规范**

新增或调整自定义 `htmlButton` 时，须配置 `localeKey`，并同步维护宿主支持的各语言资源；检查既有配置时补齐缺失的键，不因本规范擅自重命名已有键。业务键使用以下命名约定，生成器不会自动推导键名或创建翻译：

```text
模块.表关键字[.位置].操作类型
```

1. **模块**取配置中的 `moduleKeyword`，不是 Maven 模块名。例如 `moduleKeyword="organization"` 使用 `organization`。
2. **表关键字**取声明按钮的表对应业务关键字，去掉项目、模块等无业务区分作用的表名前缀；多词可分段，保留区分业务对象所需的语义。例如 `org_user` 使用 `user`，`tmri_plan_detail_pre` 使用 `plan.detail.pre`。子表按钮同样按声明它的配置所属表确定，不按按钮 ID 推断表名。
3. **位置**根据按钮实际被引用的列表位置判断，而不是仅看 ID、样式类或 handler：

   以下示例仅说明命名方式，不表示对应按钮均已存在。

   | 位置 | 键中的位置段 | 示例 |
   |---|---|---|
   | 模块主列表右上工具栏 | 省略 | `organization.user.resetPassword` |
   | 模块主列表行操作 | `row` | `organization.user.row.setRoles` |
   | 页面内子表工具栏操作 | `inner` | `serv.plan.inner.add` |
   | 页面内子表行操作 | `inner.row` | `serv.plan.inner.row.view` |

   按 `viewVo` 的 `toolbar` / `actionColumn`，以及子表的 `vxeListButtons` / `toolbar` / `actionColumn` 等实际引用和消费位置判定；`htmlElementInnerList`、`innerListView` 的按钮也遵循相同位置规则。
4. **操作类型**使用能表达实际动作的英文标识，常用 `view`（查看）、`edit`（编辑）、`remove`（删除）、`add`（新增）；业务动作使用清晰的 lowerCamelCase，例如 `resetPassword`、`setRoles`。不同表或位置的动作不得仅因按钮 ID 相同而复用错误的键；确实共享同一语义及翻译时可复用既有公共键。

例如，`org_user` 所属 `viewVo` 中的行按钮可配置为：

```xml
<viewVo actionColumn="ROW_VIEW,row-permission-set-roles">
    <htmlButton id="row-permission-set-roles" label="权限角色设置"
                localeKey="organization.user.row.setRoles"/>
</viewVo>
```

在宿主的各语言资源中提供同一路径，例如中文 `organization.user.row.setRoles` 为“权限角色设置”，英文为“Set permission roles”。`label` 保留明确的默认文案；仅有 `title` 的既有按钮应核对目标消费端，不能假定其会作为 `localeKey` 缺失时的回退文案。TMRI 宿主业务语言资源分别维护在 `D:\vscode\tmri-ui4\src\locales\lang\zh-cn.ts` 和 `D:\vscode\tmri-ui4\src\locales\lang\en.ts`；其他宿主使用自身实际加载的语言资源，不在生成器中硬编码业务翻译。

配置后核对动作键引用、各语言资源路径与文案，并按目标端检查实际生成的按钮元数据及语言切换效果。仅修改配置或语言文件不会更新既有生成产物；重新生成须先确认执行版本、输出范围和覆盖保护并取得单独授权。Vue Framework 的翻译及回退行为见上表，其他 HTML 模板或宿主是否消费 `localeKey` 必须分别核实，不能由属性存在推断生效。

### 7.5 附件与审批意见

#### 7.5.1 `htmlFileAttachment`

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `generate` | HTML 附件生成标志 | `true` | html | **Vue 元数据插件遍历所有附件，不检查此标志**；false 不保证移除 Vue 上传组件。 |
| `elementKey` | 上传组件唯一键 | DTD 必填 | vue3和html | Parser 缺省分支按字符串拼接产生 upload_tmp_field01、upload_tmp_field11 等，但验证型配置不可省略。 |
| `multiple` | 多附件 | `true` | vue3和html | 单文件须显式 false。 |
| `type` | 文件列表展示形式 | `text` | vue3 | text/picture/picture-card；不等于文件后缀限制。 |
| `location` | 存储类型 | `table` | vue3和html | DTD 接受 file/table/local/oss；不表示各宿主均实现所有类型。 |
| `limit` | 数量上限 | `0` | vue3 | 按协议表示不限制；Parser 解析整数。 |
| `tips` | 上传提示 | 空字符串 | vue3 | 非服务端文件校验规则。 |
| `restBasePath` | 上传/访问基础路由 | `/bizcore/vbiz-file-attachment-impl` | vue3和html | 是框架约定路径，不是文件系统目录；本地/OSS 方案须匹配宿主服务。 |
| `label` | 标题 | `附件` | vue3和html | Vue 非默认值才显式输出。 |
| `afterColumn` | 定位到指定列后 | 未设置 | vue3和html | 可为列名或已配置组件元素键（如内表 elementKey）；生成时校验锚定存在性。 |
| `exclusive` | 独占行 | `true` | html | Vue 上传描述器未读取该字段，span 固定初值 24。 |
| `order` | 附加组件顺序 | `10` | html | **Vue 上传描述器未复制配置 order**，仍按自身 10 判断，不保证此值改变 Vue 排序。 |
| `hideExpression` | 隐藏条件 | 未设置 | vue3和html | Parser 保存，但 VueFormUploadMetaDesc 未传递；不可依此隐藏 Vue 上传组件，HTML 同样需核对具体模板。 |
| `verify` | 必填/不校验 | DTD 声明 none/required，Parser 未读取 | vue3和html | **当前未生效**。 |

#### 7.5.2 `approvalComment`

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `generate` | 审批组件生成标志 | **`false`**（Java 布尔初值，不是 DTD 注释中的 true） | html | Vue 规则只判断配置列表非空，描述器未检查 generate；false 不保证移除 Vue 审批组件。 |
| `elementKey` | 组件键 | DTD 必填 | vue3和html | 不自动实现审批业务。 |
| `afterColumn` | 放置位置 | 未设置 | vue3和html | 使用实际存在的列名或已配置组件元素键。 |
| `label` | 标题 | `审批意见` | vue3和html | 对应组件文案。 |
| `placeholder` | 输入提示 | `请输入审批意见` | vue3和html | 不属于必填校验。 |
| `locationTag` | 业务位置标记 | `审批意见` | vue3和html | Vue 输出为 busLocation。 |
| `rows` | 文本行数 | `3` | vue3和html | Parser 整数解析。 |
| `tips` | 提示 | 空字符串 | vue3 | 写入审批元数据。 |
| `hideExpression` / `verify` | 隐藏/校验 | DTD 声明，Parser 未读取 | vue3和html | **当前未生效**；verify 为 none/required。 |

Parser 还读取 approvalComment 的 span（默认 24），但当前 DTD 未声明，不能在验证型配置中添加此属性。

### 7.6 内嵌列表与打印

#### 7.6.1 `htmlElementInnerList`：来源与布局

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `elementKey` | 组件键 | DTD 必填 | vue3和html | Vue 描述器的备用算法为模块 + 默认 HTML 键 + 序号，但不是可省略 DTD 必填属性的依据。 |
| `listKey` | 列表标识 | 未设置，不自动生成 | vue3和html | 不同于组件键；应对应真实列表配置。 |
| `label` | 列表标题 | 配置初值空；Vue 回退为**当前主表**简要备注 | vue3和html | 不应声称自动读取来源表备注。 |
| `showTitle` | 显示标题 | **`false`**（配置类初值） | vue3 | 描述器会据此输出 showTitle=false。 |
| `moduleKeyword` | 来源模块 | 显式值转小写；否则取 Context 模块转小写 | vue3和html | Context 必须提供有效模块关键字。 |
| `sourceBeanName` | 来源 bean | DTD 必填 | vue3和html | Parser 同时计算短横线形式，供路由使用。 |
| `relationField` | 关联字段 | DTD 必填 | vue3和html | 不自动增加数据库外键或实现级联保存。 |
| `sourceListViewClass` | 来源列表 VO 全类名 | 未设置 | vue3和html | 必须有可供宿主读取的列表元数据。 |
| `relationKey` | 关联记录键 | `id` | vue3和html | 与主表/来源对象键保持一致。 |
| `tagId` | 前端列表引用标识 | DTD 必填 | vue3和html | 不与其他列表引用冲突。 |
| `dataField` | 主表响应中的子列表属性 | 未设置 | vue3和html | 与 dataUrl 选择合适加载方式；Parser 不校验二选一，需人工保证数据契约。 |
| `dataUrl` | 子列表请求地址 | 未设置；getter 可补 `/` | vue3和html | 不自动生成该接口。 |
| `span` | 栅格宽度 | `24` | vue3 | 不等于字段列数。 |
| `afterColumn` | 放置位置 | 未设置 | vue3和html | 指定已有列名或已配置组件元素键。 |
| `containerType` | 列表容器 | 未设置，不是自动 none | vue3和html | none/tab/border；与 layout/groupContainer 分开配置。 |
| `order` | 附加组件顺序 | `10` | vue3和html | Vue 内嵌列表描述器会复制此值，与附件不同。 |
| `restBasePath` | 来源 REST 基础路径 | 未设置 | vue3和html | **当前 Parser 偏差**：显式非空且 sourceBeanName 非 null 时，反而重算为“局部 moduleKeyword 属性值 + `/` + bean 短横线名”；未填时仍为空。仅靠 Context 回退可能得到 null 前缀，不可假定总按配置值/自动路由生效。 |
| `sourceViewPath` | HTML 来源视图名 | 初值空；显式转小写，getter 取末段 | html | 不控制 Vue 组件文件路径。 |
| `title` | DTD 预留标题 | Parser 未读取 | vue3和html | **当前未生效**；使用 label 或容器 title。 |

#### 7.6.2 `htmlElementInnerList`：交互、操作与汇总

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `editMode` | 行/单元格/禁编辑 | `row` | vue3 | row/cell/none；不等于保存接口权限。 |
| `editableFields` | 可编辑字段 | 空集合 | vue3 | 逗号分隔；与来源 VO 字段对齐。 |
| `enablePager` | 分页 | `false` | vue3 | 不是主列表 viewVo 的分页配置。 |
| `vxeListButtons` | 工具栏动作键 | 空列表 | vue3 | 逗号分隔，输出 toolbarActions；`INNER_IMPORT` 为旧导入操作，`INNER_WF_IMPORT` 只声明导入工作流操作元数据，不实现预览/导入交互。 |
| `actionColumn` | 行操作动作键 | 空列表 | vue3 | 逗号分隔，输出 columnActions；可配子 htmlButton。 |
| `showActionColumn` | 行操作列显示策略 | `default` | vue3 | **当前 VueFormInnerListMetaDesc 未复制/输出此字段**，不能保证生效。 |
| `actionColumnWidth` | 操作列宽度 | 未设置 | vue3 | 作为字符串进入元数据。 |
| `defaultFilterExpr` | 默认过滤 SQL | 未设置 | vue3 | 不是隐藏表达式，也不是可信服务端授权条件。 |
| `batchUpdateColumns` | 批量修改列 | 空集合 | vue3 | 配套接口、字段白名单及权限仍需实现。 |
| `defaultSort` | 默认排序 | 未设置 | vue3 | 传入列表元数据；服务端仍需约束可排序字段。 |
| `showRowNumber` | 显示行号 | `true` | vue3 | false 时显式输出。 |
| `enableEdit` | 编辑策略 | 字符串 `default` | vue3 | default/true/false，不是 boolean 属性。 |
| `totalRow` | 合计行 | `false` | vue3 | 不自动生成数据库统计。 |
| `totalFields` | 合计字段 | 空集合 | vue3 | 逗号分隔；字段应支持汇总。 |
| `totalText` | 合计文案 | `合计` | vue3 | 与合计数据计算分开。 |
| `editFormIn` / `detailFormIn` | 编辑/详情打开方式 | 配置对象未设置；Vue 描述器对 `editFormIn` 显式非空即输出（含 dialog，用于内表弹窗缓存编辑开关），`detailFormIn` 仍以 drawer 为省略比较值 | vue3 | inner/dialog/drawer；未配置不输出，宿主缺省为行内编辑；`dialog` 使行编辑入口走弹窗缓存编辑器。 |
| `hideExpression` / `disabledExpression` | 隐藏/禁用条件 | 未设置 | vue3 | 两者均进入内嵌列表注解。 |
| `dataUrlParams` | 请求参数 | 未设置 | vue3 | **Parser 保存但 Vue 内嵌列表描述器未传递**，不能依此保证请求携带参数。 |
| `verify` | 必填/不验证 | 配置初值空列表；DTD 为 none/required | vue3 | 注解描述器默认 none，实际配置 required 会输出；仍需服务端校验。 |

#### 7.6.3 `htmlElementInnerList`：打印

| 属性 | 含义 | 默认值或值来源 | 影响 | 备注 |
|---|---|---|---|---|
| `printMode` | HTML 打印布局 | `table` | html | table/form，不触发 Vue3 打印组件。 |
| `printFormColumnsNum` | 表单式打印列数 | `2` | html | Parser 整数解析。 |
| `printFields` | 打印字段 | 空列表；getter 去重 | html | 逗号分隔，按打印模板支持范围消费。 |

### 7.7 Vue3 页面生成、接入与覆盖边界

Vue3 文件由 `Vue3OtherFilesPlugin` 与 `Vue3FormFilesPlugin` 生成；对应源码和模板分别位于 `src/main/java/org/mybatis/generator/plugins/vue3/` 与 `src/main/resources/templates/vue3/`。与 `generateHtml` 相关的规则共用表级页面配置：**至少配置一个已启用的 editable 页面才能触发编辑型 Vue3 页面**，只读页面配置则可触发详情组件。除此以外，必须在 Context 设置非空 `vueEndProjectPath`，且 model-only 表不会生成页面。

当前版本的生成条件及输出如下。`{Domain}` 为解析后的 `domainObjectName`，`{domainLower}` 为其小写形式：

| 文件（相对于 `src/modules/{moduleKeyword}/`） | 生成条件 |
|---|---|
| `views/{Domain}.vue` | 至少一个 editable 页面配置启用，且 `generateVo/viewVo` 启用 |
| `{domainLower}/components/{Domain}Edit.vue` | 至少一个 editable 页面配置启用 |
| `{domainLower}/components/{Domain}Detail.vue` | editable 或 viewOnly 页面配置启用 |
| `modals/{Domain}Modal.vue` | 至少一个 editable 页面配置启用 |
| `{domainLower}/types/T{Domain}.ts` | editable 页面配置启用或任一 VO 生成规则启用，且有收集到的 VO 字段 |
| `{domainLower}/PrivateUseFormHooks.ts`、`{domainLower}/sharedVariables.ts` | 至少一个 editable 页面配置启用 |
| `{domainLower}/PrivateTableColumnSlots.vue` | editable 页面配置启用，且 `viewVo` 启用 |

以上 Vue3 产物的完整清单与权威设计边界见[生成器权威说明第 2.2 节](generator-authoritative-spec.md#22-vue3-前端可生成能力)。在多 `generateHtml` 配置场景下，检查是否存在有效 `generate="true"` 且 `type="editable"` / `type="viewOnly"` 的配置；不要只看 XML 中是否出现了 `generateHtml` 节点。

类型模板通过 `Vue3TypeImports` 为继承声明引用的同 Context 其他表实体生成 `import type`，导入路径指向其 `{domainLower}/types/T{Domain}.ts`；当前文件已有声明和 Framework 全局基础类型不会重复导入。`Vue3TypeImportsTest` 覆盖自引用、嵌套泛型、去重与真实模板输出。测试源码入口 `offline.Vue3TypeImportRegenerator` 仅用于已批准的 OrgDepartment、OrgGroup、OrgRole、OrgTeam 导入区局部再生成：读取真实消费配置，校验已有实体继承签名及覆盖标记，复用生产解析器和导入模板，逐字保留其他产物内容，不连接数据库；它不等同于完整业务再生成，也不更新字段/VO 元数据。

#### 7.7.1 Vue3 与 `generateHtml` 的职责边界

1. `generateHtml` 是表级页面配置节点。它配置的 `type`（`editable`、`viewOnly`、`print`）及 `generate` 值参与 HTML 页面规则判断，也参与 Vue3 editable/viewOnly 产物规则判断；`generate="false"` 或 model-only 不能触发相应页面。
2. 页面配置存在两条消费链：一条输出 HTML/静态资源；另一条经 `VueHtmMetaAnnotationPlugin` 生成 VO 的表单、字段、容器、上传、内嵌列表及审批注解，再由后端配置服务与 Framework `vgoForm` 消费。`layout` 的字段列数/独占列、标签/弹窗配置，以及多数输入控件和附加组件配置会通过第二条链路影响 Vue3；HTML loadingFrameType/barPosition/uiFrameType、文件路径/覆盖、打印项不能据此当作 Vue3 配置。逐项影响与未传递限制以 7.1～7.6 表格为准；直接子节点 `htmlSwitchDescriptor` 已按开关简写解析（§7.3.4），与普通 descriptor 的 `tagType="switch"` 等价。
3. Vue3 列表需要 `viewVo`，其视图标识、标题、列/查询/过滤、工具栏、默认排序和菜单元数据等配置按第 5 节 `viewVo` 配置及当前 DTD 生效。`generateVo` 父级必须启用，`viewVo` 子项必须实际启用；仅启用 `generateHtml` 不会生成列表页。
4. Vue3 编辑/详情模板本身是组件骨架；表单字段定义、数据源和控件如何装配，应通过已生成的 VO/表单元数据及服务端返回的配置确认。不要仅因某列存在于 Entity 或 TypeScript 类型中，就假定它会出现在查询区、表格列或表单中。

#### 7.7.2 `generateHtml` 的附带 HTML 产物

`generateHtml generate="true"` 不只是 Vue3 的触发标志：同一配置也会进入生成器的 HTML 输出路径。当前 core 的解析器将 HTML 根目录默认为 `context.htmlTargetProject`，未配置时为 `src/main/resources/templates`；HTML 包路径默认为 `context.htmlTargetPackage`，未配置时取 `moduleKeyword`，最终 HTML 路径由包路径和 `viewPath` 拼成。未显式设置 `viewPath` 时使用表名小写。

对 `type="editable"`，当前插件还会在 `src/main/resources/static/js/{moduleKeyword}` 输出以 `viewPath` 最后一段命名的 `.js` 与 `.min.js` 文件。HTML、JS、CSS 的 `overWrite*File` 缺省均为 `false`；已有文件是否被跳过或覆盖，须按当前 core 的写文件逻辑和运行 Diff 确认。CSS 另受布局边框样式是否偏离默认值约束，不应仅因启用 editable 就预期必然产生 CSS。

因此，启用 editable 以取得 Vue3 页面时，授权范围和生成前清单必须同时列出 Vue3 输出及此处的 HTML/静态资源输出；不能只核对 `vueEndProjectPath`。该结论来自当前 Parser、HTML 文件收集和 JQuery/CSS 插件源码，仍须在实际目标配置生成后核对文件清单及覆盖结果。

Framework API/组件契约以 mpmm-ui 的[Framework 能力总览](D:\vscode\mpmm-ui\packages\framework\docs\framework-capability-overview.md)和[组件开发与复用能力指南](D:\vscode\mpmm-ui\packages\framework\docs\components-reuse-capability-overview.md)为复用依据；mpmm-ui 的[OrgRole 列表页](D:\vscode\mpmm-ui\src\modules\organization\views\OrgRole.vue)及其[编辑组件](D:\vscode\mpmm-ui\src\modules\organization\orgrole\components\OrgRoleEdit.vue)、[Hooks](D:\vscode\mpmm-ui\src\modules\organization\orgrole\PrivateUseFormHooks.ts)、[列插槽](D:\vscode\mpmm-ui\src\modules\organization\orgrole\PrivateTableColumnSlots.vue)仅用于核对真实宿主接入方式。示例项目的业务实现不能取代本生成器的 DTD、配置解析、插件/模板源码，也不构成其他宿主必须照搬的方案。

#### 7.7.3 最小配置片段

下面是放入既有 `<context>` 的 `<table>` 配置片段，不是完整可执行的 `generatorConfig.xml`。`vueEndProjectPath` 应配置在 `<context>` 上，值为 Vue 项目根目录（不含 `src`）；表配置顺序遵循当前 DTD：

```xml
<table tableName="biz_example" domainObjectName="BizExample">
    <generateHtml generate="true" type="editable"/>
    <generateVo generate="true">
        <createVo generate="true"/>
        <updateVo generate="true"/>
        <viewVo generate="true"
                title="示例管理"
                queryColumns="name_"
                fuzzyColumns="name_"
                filterColumns="state_"
                defaultSort="created_ desc"
                defaultDisplayFields="name_,state_,created_"/>
        <requestVo generate="true"/>
    </generateVo>
</table>
```

这是启动 Vue3 列表、编辑、详情及弹窗骨架的配置起点，不代表页面功能完整。根据需求补齐 VO 字段范围、必填/忽略校验、`queryColumn` / `filterColumn` 细项、`fieldOverrides`、列表按钮、值转换、附件和 innerList 等；每项均以当前 DTD 可接受的节点/属性及解析源码为准。仅需要只读详情时可配置启用的 `type="viewOnly"` 页面，但不会因此得到列表页或编辑/弹窗文件。`layout` 中已传入表单注解的配置会影响 Vue3 运行时布局，但不会生成任意定制 Vue 模板；HTML 文件覆盖属性不控制 Vue3 覆盖。

#### 7.7.4 页面与配置项对应关系

| 设计目标 | 优先检查的配置 | 说明 |
|---|---|---|
| 列表字段、默认显示和排序 | `generateVo/viewVo` 的 `includeColumns` / `excludeColumns`、`defaultDisplayFields` / `defaultHiddenFields`、`defaultSort`、`fieldOverrides` | ViewVo 是列表页面视图的主要配置入口；核对属性名与数据库列名的转换关系 |
| 复合查询和模糊查询 | `viewVo.queryColumns`、`fuzzyColumns`、`queryColumn` | 查询字段必须与 RequestVo、接口查询实现相匹配 |
| 过滤器 | `viewVo.filterColumns`、`filterColumn` | 明确字段、控件/操作和值域；需要跨表共用时可评估 `reusableElements` |
| 列表和行操作 | `viewVo.toolbar`、`actionColumn`、`htmlButton` | 确认按钮 ID 对应已生成动作或已实现的业务扩展，不可只配置前端按钮 |
| 新增/编辑/详情数据模型 | `generateVo` 及 `modelVo`、`createVo`、`updateVo`、`viewVo` | 列表/表单用途不同，分别核对字段白名单、必填项与校验忽略项 |
| 表单控件和页面组件 | `htmlElementDescriptor`、`htmlTableSelectDescriptor`、`htmlMarkDownDescriptor`、`htmlFormExtendDescriptor`、`htmlFileAttachment`、`approvalComment`、`htmlElementInnerList` | 对照 7.3～7.6 的属性传递链与限制；页面直接子节点 `htmlSwitchDescriptor` 已解析为开关简写，与普通 descriptor 的 `tagType="switch"` 等价；`htmlMarkDownDescriptor` 为 Markdown 编辑器独立描述符，tagType 固定 markdown，见 §7.3.7 |
| 多表复用 | `reusableElements` 中受支持的字段、控件、列和过滤器描述 | 仅复用指南和当前 DTD/源码实际支持的描述，表级配置保留差异项 |
| 页面菜单及权限 | `viewVo.parentMenuId`、ViewVo 菜单属性，以及 Context/Table 的模块和菜单数据配置 | 确认初始化 SQL 纳入部署链路、父节点和权限数据正确；具体生成条件见项目菜单规范及生成器菜单配置说明 |

#### 7.7.5 Vue3 产物覆盖策略

Vue3 列表、编辑、详情、Hooks 和列插槽文件，仅当既有目标文件前 10 行包含完整 `@VCF.overridable` 标记时才被插件标记为可覆盖；没有该标记的既有文件会保留。`T{Domain}.ts`、`{Domain}Modal.vue` 和 `sharedVariables.ts` 在当前插件中显式设为覆盖，不能依赖标记保护人工内容。最终写盘还受运行时 `ShellCallback` 覆盖模式影响。

开始人工维护之前，逐文件核实生成策略，并遵守 `.github/copilot-instructions.md` 第 2.1 节：对于允许扩展且按标记控制的文件，开始人工扩展时先将完整标记改为无法严格匹配的形式，确认标记不再存在；恢复标记前须确认扩展已迁出或可以丢弃。对显式覆盖文件应将必要扩展放入已验证的 Hooks、列插槽或宿主模块扩展点，不应直接依赖文件标记保留内容。生成器升级或修改插件后，重新核验本节条件和生成物差异。

#### 7.7.6 生成 HTML view 路由的权限边界

当前 `ViewElementGenerator` 为生成 Controller 的 GET `view` 方法添加 `@PermitAll`。该方法可按可选 ID 读取实体并把 VO 放入页面模型；在会把 `@PermitAll` 转换为匿名 URL 放行规则的宿主安全配置中，这不等价于“已登录用户可访问”或“具有模块管理权限”。任何启用该路由的管理页面都必须核对实际安全配置和读数据路径，并在业务扩展层实施合适的权限保护；不得只依赖列表页按钮权限或前端菜单隐藏。不要直接修改 `codegen` Controller，优先在允许维护的 Controller 扩展壳覆盖路由，并以实际宿主 HTTP 请求验收匿名拒绝和授权访问。该行为来自生成器 Controller 源码；具体宿主如何解释 `@PermitAll` 仍须在对应安全配置中核实。

### 7.8 源码核对入口与补充规则

以下路径相对于 core 模块 `src\main\`。本章记录当前实现，不授权业务重新生成，也不在本次文档补齐中修复已标出的生成器偏差。

| 核对内容 | 源码入口 |
|---|---|
| 合法节点、属性、顺序及必填项 | `resources\org\mybatis\generator\config\xml\mybatis-generator-config_1_8_0.dtd` |
| 属性读取、类型转换、未处理子节点 | `java\org\mybatis\generator\config\xml\MyBatisGeneratorConfigurationParser.java`：parseHtml、parseHtmlLayout、parseHtmlElementDescriptor、各附加组件解析方法 |
| 初值、字典 URL、快捷格式、默认列与字段状态合并 | `java\org\mybatis\generator\config\Html*Configuration.java`、`HtmlLayoutDescriptor.java`、`HtmlElementDescriptor.java`、`AbstractHtmlElementDescriptor.java`、`TableConfiguration.java`、`ConfigUtil.java` |
| Vue 元数据默认页面选择、字段 span 和属性复制 | `java\org\mybatis\generator\plugins\VueHtmMetaAnnotationPlugin.java` |
| 注解实际输出及省略成员 | `java\org\mybatis\generator\custom\annotations\VueForm*MetaDesc.java`、`VueFormItemRuleDesc.java` |
| Vue 控件/日期格式/校验推导 | `java\org\mybatis\generator\codegen\mybatis3\vue\VueFormGenerateUtil.java` |
| HTML 框架分支、打印与附加组件 | `java\org\mybatis\generator\plugins\JavaClientGeneratePlugins.java`、`java\org\mybatis\generator\codegen\mybatis3\htmlmapper\document\` |
| Vue 文件产物、模板和覆盖 | `java\org\mybatis\generator\plugins\vue3\`、`resources\templates\vue3\` |

后续补充每个属性时，分别确认“DTD 可配置”“Parser 已读取”“计算后最终值”“描述器/模板已传递”“宿主实际消费”五个环节；未输出的注解成员再核对项目实际依赖的 basic 注解默认值。配置存在、生成成功、页面能打开，都不能单独证明某个交互行为已生效。

## 8. 查询 / 关联 / 统计

| 节点 | 含义 | 备注 |
|---|---|---|
| `selectByColumn` | 按列查询 | `column` 支持多列，`genControllerMethod` 可生成接口。 |
| `selectByTable` | 中间表查询及可选关系维护 | 适合多对多；配置语义与 `javaModelCollection` 不同，详见本节下文及第 13.2 节。 |
| `selectBySqlMethod` | SQL 方法查询 | 适合树/祖先/后代。 |
| `javaModelAssociation` | 一对一 | 级联行为需配 `relationProperty` / `beanClassFullName`。 |
| `javaModelCollection` | 一对多 | 常用于 `children` / 子查询。 |
| `generateTreeViewCate` | 树接口 | 依赖 `id/name/parentId` 语义。 |
| `generateOptions` | 下拉选项接口 | `flat` / `tree`。 |
| `generateDateDimStatistics` | 时间维度统计 | `total/yoy/mom`。 |
| `generateCustomStatistics` | 自定义统计 | 支持 `joinTableClause`。 |
| `joinTableClause` | 统计关联表 | 连接表达式必须是 SQL 表达式。 |

### 8.1 按列逻辑删除

1.8.0 源码已实现，尚未安装或发布。

```xml
<selectByColumn column="id_,version_" enableDelete="true"
                parameterType="single" genControllerMethod="true">
    <property name="isLogicalDelete" value="true"/>
</selectByColumn>
```

当前 DTD 允许 `selectByColumn` 包含 `property*`，Parser 复用既有属性解析。`isLogicalDelete` 仅接受字面 `true` / `false`，省略或 false 保持原物理删除全部输出；空值、空白及大小写变体明确失败，不静默退回硬删除。使用旧版 core/DTD 不支持该配置，须同步供应当前生成器及运行依赖。

| 项目 | 显式逻辑删除契约 |
| --- | --- |
| 适用范围 | MyBatis3/XMLMAPPER；实际表须含非空、可写的 Integer/INTEGER `delete_flag`，固定 0 有效、1 删除 |
| 无版本表 | 按配置列等值或 IN 交集更新 `delete_flag=1`，附加 `delete_flag=0`；列表不是逐行条件配对 |
| 有 `version_` 的表 | 必须提交完整主键及旧版本，单值参数；版本列须为非空可写 Integer/INTEGER 或 Long/BIGINT；同条 UPDATE 更新标志和版本加一，拒绝不完整条件、版本化列表及溢出 |
| Controller | 仅 `genControllerMethod=true` 输出，示例为 `POST {basePath}/delete-by-column-id-and-version`；`@RequestParam` 接收 String id、Integer version，可用 query/form 传参，不是 JSON 请求体；复用既有 delete 权限及操作日志，未启用 Spring Security 时遵循现有开关 |
| Service/Mapper | `int deleteByColumnIdAndVersion(String id, Integer version)`，Mapper 参数显式 `@Param`；Service 不捕获失败，版本表要求影响行数严格为 1，重复删除/旧版本抛出冲突，不伪装幂等成功 |
| 事务/缓存/事件 | 普通逻辑删除 Service 为 REQUIRED、Exception 回滚；沿用 mutation cache eviction。新分支不发布旧物理 PRE_DELETE/DELETED 事件，业务如需要应在扩展层单独编排 |
| 默认兼容 | 不修改普通删除、旧 GET/POST 物理删除、其他表及查询语义；历史 DTD 不变。不要以省略新开关误启用逻辑删除 |

SQL 使用普通 UPDATE、等值/IN 和算术自增，无方言专属函数，不需新增方言分组；各表按 `additionalDbTypes` 输出，不扩大运行支持矩阵。

通用逻辑删除不计算墓碑摘要、不推进领域 revision、不检查业务引用。业务墓碑/恢复、批量配对及权限部署由消费方扩展层编排验收。

源码归属：`SelectByColumnGeneratorConfiguration` / Parser 负责配置，`LogicalDeleteGenerationValidator` 负责实际列/模型预检；沿用 `DeleteByColumnGenerator`、`DeleteByColumnElement`、`JavaMapperGenerator`、`DeleteByColumnElementGenerator` 的分层输出。正式回归为 `LogicalDeleteGenerationTest`、basic `LogicalDeleteContractTest` 及 Plus `GeneratedLogicalDeletePlusTest`；隔离生成不代表用户业务生成或宿主已经验收。

### 8.2 关系查询说明

`selectByTable` 的 `thisColumn` 是关系表中属于当前 table 主键的一侧，`otherColumn` 是对端主键的一侧。查询当前实体时，以一个或多个对端 ID 过滤关系表；双向查询需在另一实体下使用相同关系表并交换两列。`javaModelCollection` 是实体上的一对多集合/子查询/级联配置，不会由 `selectByTable` 自动创建或填充关系集合属性。

可选 `relationIdKey` 显式启用受管关系生成；两侧都必须配置相同稳定逻辑关系标识和显式共享 `<enableCache cacheNames="..."/>`。关系表 table 的 `relationKeyColumns` 单独声明 DDL 约束覆盖。未选择该模式的关系保持旧行为；完整契约与离线再生成见第 13.2.1 节。

该节点不接受 `genControllerMethod`、`enableInsert` 或 `enableDelete`。配置后生成 Service/Mapper/XML 查询；`enableSplit` 和 `enableUnion`（默认均为 `true`）分别控制关系删除/插入方法及对应 Controller 端点。只要其中任一开关为真，也会生成该配置的 select Controller 端点；两者都为假时，查询 Service/Mapper/XML 仍生成，但不生成这些 Controller 端点。普通 CRUD 开关与这组关系开关互不替代。

## 9. 其他辅助配置

| 节点 | 含义 |
|---|---|
| `htmlButton` | 自定义按钮。 |
| `queryColumn` | 查询列配置。 |
| `filterColumn` | 过滤器列配置。 |
| `nameFragment` | `requestVo` 查询片段映射。 |
| `mapstructMapping` | DTO/VO 映射。 |
| `reusableElements` | 表级复用配置池。 |

## 10. 常见歧义 / 纠错

| 文档写法 | 建议按源码理解为 |
|---|---|
| `sortColumn` | `orderByClause` |
| `enableSelectByIds` | `enableSelectByPrimaryKeys` |
| `excludedTable` | `excludedTables` |
| `Organization` / `Organ` | 以源码枚举/实现为准，不以注释单词判断 |
| `queryColumn` 中 `switchText` | 该属性不在 DTD 中，不能直接配置 |

## 11. 快速配置策略

1. **先看表语义**：数据表 / 关系表 / 树表 / 模块主表。
2. **再看方言**：是否需要 `additionalDbTypes` 分支。
3. **再定输出**：实体、VO、XML、DAO、Service、Controller、HTML。
4. **最后补页面和映射**：字典、展示字段、渲染函数、校验、附件、内嵌列表。

## 12. 推荐使用方式

- 配置前先按本文件找对应节点。
- 对于“显示中文/字典映射/状态渲染”，优先判断是：
  - **值转换**：用 `overridePropertyValue`
  - **列表渲染**：用 `columnRenderFun`
  - **编辑控件**：用 `htmlElementDescriptor`
- 对于不确定项，优先以 **源码行为** 覆盖注释表述。

## 13. 实际案例摘录（已脱敏）

### 13.1 `reusableElements` + 列覆盖

来自 `vgosoft-organization` 的用户表配置：

```xml
<reusableElements>
    <fieldOverrides fields="sort" align="center" width="100"/>
    <fieldOverrides fields="state" align="center" width="110"/>
    <fieldOverrides fields="username_" align="center" sort="true" width="140"/>
    <fieldOverrides fields="mainDeptText" align="center" sort="true" width="160"/>
</reusableElements>
```

用途：把跨表通用的列表列宽、对齐、排序规则集中复用，避免每个表重复写。

### 13.2 多对多 `selectByTable`

下面以 `sys_menu` 通过 `org_role_menu` 关联角色为例。该配置放在 `sys_menu` 的 table 下；反向查询配置放在 `org_role` 下并交换两列。以下为两侧配置片段，分别合入各自项目的生成配置，不是完整可运行的配置文件：

```xml
<table tableName="sys_menu">
    <selectByTable table="org_role_menu"
                   thisColumn="menu_id" otherColumn="role_id"
                   methodSuffix="ForRole"
                   orderByClause="sort_"
                   enableSplit="true" enableUnion="true"/>
</table>

<table tableName="org_role">
    <selectByTable table="org_role_menu"
                   thisColumn="role_id" otherColumn="menu_id"
                   methodSuffix="ForMenu"
                   returnType="primaryKey"
                   enableSplit="true" enableUnion="true"/>
</table>
```

`sys_menu` 侧的方向和生成结果：

| 配置/调用 | 方向与结果 |
|---|---|
| `thisColumn="menu_id"` | 关系表中指向当前菜单（当前 table）的键。 |
| `otherColumn="role_id"` | 关系表中指向角色（对端）的键。 |
| `selectByTableForRole(roleId)` | 按 `org_role_menu.role_id` 查菜单；默认 `parameterType="single"`，Service 返回菜单实体列表并按 `sort_` 排序。Controller 是单个 ID 查询参数。 |
| `split/for-role(menuId, roleIds)` | 接收当前菜单 ID 和 `@RequestBody List<String>`；只删除 `menu_id = menuId` 且 `role_id` 属于 `roleIds` 的关系行。 |
| `union/for-role(menuId, roleIds)` | 接收当前菜单 ID 和 `@RequestBody List<String>`；为该菜单新增与 `roleIds` 中角色的关系，只做增量添加，不删除未提交的其他关系，也不是全量替换。 |
| `selectByTableForMenu(menuId)`（角色侧） | 按菜单 ID 查询角色主键字符串列表；`returnType="primaryKey"` 改为返回当前实体 ID，而不是角色实体。Controller 查询仍是单个 ID 参数。 |

列名会转换为 Java 参数属性名：维护方法的第一个参数是当前侧 ID，第二个参数是对端 ID 列表。查询的 `parameterType="list"` 可将对端查询键改为列表；`returnType="primaryKey"` 将查询结果改为当前实体主键值列表（Java 类型为 `String`），默认 `returnType="model"` 返回实体列表。DTD 允许的 `returnType` 为 `model|primaryKey`，`parameterType` 为 `single|list`。当前生成实现按字符串 ID 处理关系键，查询 join 也使用当前表的首个主键列；因此应按单列字符串主键使用，不能假设复合主键可被正确映射。

`methodSuffix` 生成 `selectByTable` / `deleteByTable` / `insertByTable` 方法名后缀，同时用于 Controller 的 `select/`、`split/`、`union/` 路径片段（如 `ForRole` 对应 `for-role`）。Controller 中 select 端点受 `enableSplit` 或 `enableUnion` 控制，不使用 `genControllerMethod`；该属性属于其他节点（如 `selectByColumn`），不是 `selectByTable` 的 DTD 属性。table 的普通 CRUD 开关（如 `enableInsert`、`enableDeleteByPrimaryKey`）也不控制关系维护方法。

可选 SQL 属性的边界：

| 属性 | 生成位置与限制 |
|---|---|
| `additionClause` | 作为静态 SQL 片段追加到查询的关系表 JOIN `ON` 条件；不是参数化动态筛选，不作用于 split/union。只应配置可信、适用于目标方言的 SQL 片段。 |
| `orderByClause` | 直接追加到查询 SQL 的 `order by`；不作用于 split/union。 |

以下 SQL 和缓存描述适用于**未配置 `relationIdKey` 的旧模式**；受管模式见第 13.2.1 节。维护关系依赖关系表键和标识列的数据库约束。`split` 使用当前 ID 相等条件加对端 ID `IN` 列表，split/union 调用均须提供有效的当前 ID 和有效且非空的对端 ID 列表；空数组不是清空全部关系指令，现有 SQL 未为其生成无操作分支。旧模式 `union` 生成关系行标识时使用 `MD5(CONCAT(thisId, otherId))`，多个数据库类型按 `additionalDbTypes` 生成相应 SQL：

| 方言组 | 插入形式 |
|---|---|
| MySQL / MariaDB | `INSERT IGNORE`。 |
| PostgreSQL / KingbaseES / HighGo / SQLite | `ON CONFLICT DO NOTHING`。 |
| Oracle / DM / Xugu / CacheDB | `INSERT ... SELECT ... FROM dual WHERE NOT EXISTS`。 |
| DB2 | `INSERT ... SELECT ... FROM SYSIBM.SYSDUMMY1 WHERE NOT EXISTS`。 |
| 其他方言 | 通用 `INSERT ... SELECT ... WHERE NOT EXISTS`。 |

关系写入的重复与并发边界应分别评估：

| 场景 | 生成行为与边界 |
|---|---|
| 同一方向重复提交 | 对相同的非空两侧键和拼接顺序，重复关系得到相同 `id_`。原生冲突语法按数据库唯一/冲突约束处理；兜底 SQL 对本次来源用 `SELECT DISTINCT` 去重，并按两侧键检查已有关系。MySQL `INSERT IGNORE` 还可能忽略非重复键错误。 |
| 从反向配置写入同一关系 | 两端 `thisColumn` / `otherColumn` 顺序相反，`MD5(CONCAT(...))` 的输入顺序也相反，因此不能保证生成相同 `id_`；仅有 `PRIMARY KEY(id_)` 不能去重同一业务关系。 |
| 并发写入 | `NOT EXISTS` 检查与插入不是原子操作；无数据库联合唯一约束时，并发调用仍可能插入重复关系。 |

**建设建议**：关系表两侧键按业务语义设为非空，并建立两侧键的联合唯一约束；清理存量重复关系并使约束生效后，才能据此阻止重复关系并避免查询返回重复实体。**生成物与现状边界**：仅配置 `selectByTable` 不会自动推导上述约束；须显式建模 `relationKeyColumns`，或提供已有约束的内省元数据。组织项目角色—菜单样例现已选择受管模式并离线生成 MySQL/PostgreSQL/DM 新建表 DDL，不代表存量数据库已完成迁移；详见[组织项目关系设计 3.6](D:\java\idea_projs7\project-vgosoft\vgosoft-organization\src\main\resources\docs\vgosoft-organization-design-overview.md)。旧模式仍固定使用 `MD5(CONCAT(...))`，不能把拼接哈希当作无歧义的复合键编码。

完整配置可按实际缓存需要添加 `<enableCache>`：

```xml
<selectByTable table="org_role_menu"
               thisColumn="menu_id" otherColumn="role_id"
               methodSuffix="ForRole" enableSplit="true" enableUnion="true">
    <enableCache/>
</selectByTable>
```

用途：

| 配置 | 作用 |
|---|---|
| `enableSplit="true"` | 生成关系解除方法和 split Controller 端点。 |
| `enableUnion="true"` | 生成关系新增方法和 union Controller 端点。 |
| `returnType="primaryKey"` | 查询时返回当前实体主键字符串列表，而不是实体列表。 |
| `<enableCache/>` | 生成缓存支持。 |

`<enableCache>` 可用 `enable="false"` 禁用当前查询缓存（兼容别名 `enableCache="false"`，同时指定时别名优先），也可用 `cacheNames="nameA,nameB"` 指定一个或多个缓存区。完全省略 `<enableCache>` 时不生成查询缓存，也不为该查询增加缓存失效目标。显式缓存名可带 `#<正整数><s|m|h|d>` TTL（如 `userRole#12h`），数值不超过 `Integer.MAX_VALUE`，只允许一个 `#`；毫秒、零、负数及重复后缀均报错。带合法后缀时按原值输出；未指定 TTL 的显式名称默认追加 `#72h`。启用缓存但未指定 `cacheNames` 时，配置了 `relationIdKey` 的受管关系使用 `<relationIdKey>#72h` 作为默认缓存名，双侧配置相同 `relationIdKey` 即共享缓存区；未配置 `relationIdKey` 的旧模式仍按当前查询方向生成默认名称。受管关系省略缓存配置后，关系写入仍保留事务与幂等处理，但不执行缓存失效。关系新增/解除所生成的缓存清理仅能覆盖当前生成器 Context 中可发现的查询配置；分属不同模块/Context 时，不会自动发现并清理另一侧的查询缓存。跨模块启用双侧查询缓存时，两端必须配置相同 `relationIdKey`；若指定 `cacheNames`，两端还必须确保缓存名称一致，否则可能短暂不一致。角色—菜单样例的实际缓存名和调用方向见[组织项目关系设计 3.6](D:\java\idea_projs7\project-vgosoft\vgosoft-organization\src\main\resources\docs\vgosoft-organization-design-overview.md)；当前 HTTP 请求的 query 参数、JSON body 及返回值契约见[前后端接口契约第 6.5 节](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-web2\src\main\resources\docs\frontend-business-capabilities-spec.md)。

同一 `selectByTable` 可配置多个 `<enableCache>`；生成器去重后使用单个 `@Cacheable` 或 `@Caching` 组合注解，避免重复声明不可重复的注解。

查询缓存键使用独立的方法标识、当前租户及带类型的参数结构化序列化；数组、集合和 `Optional` 也按值结构序列化，避免不同方法或不同参数边界相互命中。生成的实体写操作清理实体缓存（默认 `#8h`）及配置可识别的关系查询缓存；SQL builder 明确指定其它表时不会按当前实体推断并清理缓存。

当前缓存键采用 v3 嵌套类型元组，例如 `["vgosoft-cache-key-v3","SysDictData","com.vgosoft.system.entity.SysDictData#selectByKeysDict","10000",["java.util.Optional<java.lang.String>","present","idCardType"],["java.lang.String","1"]]`。普通参数使用 `[声明类型,原始值]`，`Optional` 使用 `[声明类型,"null"|"empty"|"present",原始值或null]`，自定义 SpEL key 使用 `["custom",表达式原始结果]`；字符串不预先编码为 JSON 字符串。

生成的缓存查询类包含一个静态复用的独立 Jackson 3 `JsonMapper` 及序列化方法，SpEL 通过 `#root.target` 调用；整个元组仅序列化一次，输出紧凑 JSON，并固定 Map 键及对象属性排序。不读取应用共享 ObjectMapper、缩进配置或默认类型信息配置，不依赖生成器运行时类，也不逐参数或逐查询新建 mapper。应用特有的共享 mapper 模块/序列化器不会用于缓存键；参数必须能由独立 Jackson 3 mapper 序列化。

迁移时须重新生成对应缓存查询类（保留人工扩展的覆盖保护规则），v3 不读取 v2/更早格式的键；建议发布时清理受影响缓存区，或等待原 TTL 自然淘汰。混合版本部署期间不同版本分别建键；已有写操作的全缓存区失效语义及 TTL 保持不变。

缓存键通过核心门面 `com.vgosoft.core.util.VCurrentUserUtil.getCurrentTenantId()` 获取租户，由已有 `CurrentUserProvider` 提供上下文，不直接依赖 `vgosoft-security`。

关系 ResultMap 的已配置 Mapper 子查询依赖也参与失效解析，支持沿已知 Mapper 依赖传递；未配置的手写 Mapper SQL 不做推断。继承写方法的包装器保持 `public` 签名并调用原 `super` 实现；抽象实现类声明缓存管理器，使保留的扩展子类也能获得生成层配置。

实体写操作清理自身全部已启用的关系查询缓存，包括仅返回主键的查询：实体删除或重新插入会改变经关系表连接返回的主键集合，即使没有 `CachePo` 也生成对应写包装器。

`insertBySql` 和 `updateBySql` 共用目标表失效条件：同时识别调用前空表名、实体表名及基础服务填充的 `表名 as 配置别名`，确保调用后的条件判断仍清理默认目标缓存；明确指定无关表或其它别名时不匹配。

### 13.2.1 显式受管关系与离线再生成

```xml
<!-- 菜单侧；角色侧交换 thisColumn/otherColumn，并改为 ForMenu、returnType="primaryKey" -->
<selectByTable table="org_role_menu" thisColumn="menu_id" otherColumn="role_id"
               methodSuffix="ForRole" relationIdKey="org_role_menu"
               enableSplit="true" enableUnion="true">
    <enableCache cacheNames="orgRoleMenuRelations#72h"/>
</selectByTable>
<!-- 放在生成关系表 DDL 的 table 上；不自动从 selectByTable 推断 -->
<table tableName="org_role_menu" relationKeyColumns="role_id,menu_id">
    <!-- 原有 generateSqlSchema 及其它开关保持不变 -->
</table>
```

| 配置/产物 | 受管模式契约 |
|---|---|
| `relationIdKey` | 两端相同的稳定逻辑关系标识，不是关系行随机主键；不包含租户，不跨 Context 自动发现。实体要求单 String 主键，两关系列也是不同的 String 列。 |
| `cacheNames` | 启用缓存时，两端显式声明同一共享缓存；若省略名称，则按相同 `relationIdKey` 推导 `<relationIdKey>#72h`。关系读与提交后失效仅使用该共享区域，不生成旧区域兼容失效。省略 `<enableCache>` 时不缓存且不执行缓存失效。 |
| Service union | 保留原公开签名及返回计数，调用 `RelationWriteSupport.union`；随机 UUID 由基础包生成，逐行普通 INSERT 由运行时 NESTED 保存点保护。仅唯一键冲突且回滚后确认同一关系已存在时算作幂等重复；其它失败抛出并回滚。 |
| Mapper / XML | 新增 `int insertByTable<Suffix>Row(thisId,otherId,relationId)` 和 `String selectRelationIdByTable<Suffix>(thisId,otherId)`；插入参数 `relationId` 是随机关系行主键，与配置 `relationIdKey` 不同。后者当前/锁定读取关系 `id_`，不存在返回 null，Service predicate 为 `!= null`。受管关系不保留旧危险批量 Mapper 插入入口。普通 INSERT 使用通用 `INSERT ... VALUES`，无 MD5、函数依赖或忽略错误语法。 |
| Service split | 保留增量删除；调用 `RelationWriteSupport.normalize` 校验当前 ID 和非空/非空白列表并去重；空数组绝非清空指令。 |
| `RelationMutation` | `relation` 字段仍使用逻辑关系标识，并仅声明共享关系缓存；基础包负责 REQUIRED 事务、提交前登记持久 outbox 与提交后失效，零行写入也登记失效。不生成普通关系写 `CacheEvict`。 |
| 受管实体 CRUD | 当前实体已有 CacheEvict 的 CRUD/批量/SQL 写包装器另声明全部受管关系：单个逻辑关系仍使用 `RelationMutation`，多个逻辑关系使用 `RelationMutations` 容器。相同 `relationIdKey` 的描述合并缓存范围，各关系的缓存范围保持独立；同一关系首个描述未启用缓存时，也会合并后续描述的缓存。全部关系均未启用缓存时不增加实体失效注解。保留实体普通缓存和非受管关系各自缓存清理，并在外层提交后再次失效共享关系缓存。SQL builder 指向其它表时允许保守多清理；不改变方法体、异常返回或增加主表删除后的关系清理。非受管关系写方法不自动标注。 |
| `Cacheable` | 复用 `CacheAnnotationDesc` 原有完整 v3 key，保留实体、方法、当前租户及带类型的参数；无租户业务键不代表查询上下文无租户。`condition` 在事务内绕过缓存读和填充，不引入额外读注解。实体写入通过现有缓存解析器包含共享缓存，并声明同一 `RelationMutation` 提交后失效，不执行关系数据自动清理。提交后即时清理及延迟补清只降低并发旧查询晚填风险，不保证线性一致。共享 TTL 保持 `#72h`。 |
| Controller | 保留 select/split/union 路由与返回类型；当前 ID 为 query 参数，对端列表只能是 JSON body，与是否生成 Vue 无关。不生成全量原子 save 入口或 form 兼容入口。 |
| `relationKeyColumns` | 显式两列模型覆盖；Schema 生成器复用 `IndexInfo` 生成 NOT NULL、联合唯一索引和反向索引。保留代理主键和已有其它元数据，不添加租户、外键或执行迁移。 |

部署前必须人工清理无效/重复关系并使联合唯一、非空约束生效；保留有效旧行 ID，无需批量换成 UUID。部署基础包的 outbox 表及事务能力验证后再启用双侧写入。目标数据库必须提供关系表事务和 JDBC 保存点，不支持时由运行时显式报错，不能退化为忽略错误。主表删除后的关系清理不在本次模式内。

冲突保存点回滚后的关系验证不能使用普通 COUNT：MySQL 默认 REPEATABLE_READ 可能沿用旧快照。按两侧键读取 `id_`，仅在重复键异常发生后调用，不预先探测；验证语句声明 `useCache="false"` / `flushCache="true"`，避免 MyBatis 查询缓存绕过实际读取。

| 当前读取方言组 | SQL / 边界 |
|---|---|
| MySQL、MariaDB、Oracle、PostgreSQL、DM、HighGo、KingbaseES、GaussDB、UXDB、H2、HSQL | `SELECT id_ FROM ... WHERE pair FOR UPDATE`；事务/保存点与隔离能力仍须由运行时验证。 |
| SQL Server / SQL Server 2005 | `SELECT id_ FROM table WITH (UPDLOCK,HOLDLOCK) WHERE pair`。 |
| SQLite | 不生成 FOR UPDATE；前一 INSERT 已建立单写者事务，冲突回滚后的读取在同一事务内执行。 |
| 其它 DatabaseType | 受管 union 生成显式报错，整个目标方言集合预检后再输出，绝不退化为普通快照 COUNT。未选择受管模式的旧生成行为不变。 |

TiDB、PolarDB、TDSQL、DB2、Xugu、GBase、Phoenix、CacheDB、Informix、Cloudscape、Sybase、OTHER 尚未证明当前读与保存点组合语义，不宣称受管 union 支持；补充等价能力及测试后才能加入。`additionalDbTypes` 包含这些类型时失败提示对应 code；本实例只生成 MySQL/PostgreSQL/DM。目标数据库必须提供关系表事务和 JDBC 保存点，不支持时由运行时显式报错，不能退化为忽略错误。主表删除后的关系清理不在本次模式内。

基础包 `vgosoft.relation.enabled=true` 仅可在人工创建 outbox 结构后开启；缺少配置时受管服务所需写支持不能静默降级。重试与延迟补清的实际调度及故障语义以基础包运行时文档为准；不可把默认约 30 秒的延迟补清当成陈旧数据上界，晚完成的并发读仍可能回填旧值，健康 TTL 淘汰机制下通常以最后一次旧值填充后的 `#72h` 到期为最终边界。目标数据库必须提供关系表事务和 JDBC 保存点，不支持时由运行时显式报错，不能退化为忽略错误。主表删除后的关系清理不在本次模式内。
运行时部署入口为[基础包关系维护指南](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-mybatis\src\main\resources\docs\relation-maintenance-guide.md)；角色—菜单的备份映射、最小有效旧 ID 去重和约束补齐见[组织迁移手册](D:\java\idea_projs7\project-vgosoft\vgosoft-organization\src\main\resources\docs\org-role-menu-migration-runbook.md)。仅维护引用，不复制运行时权威正文。

禁止为了更新这组保护产物运行会连接业务库的普通内省流程。已提供 `src\test\java\org\mybatis\generator\offline\ManagedRelationOfflineRegenerator.java`：读取两份配置中的选定关系，使用人工快照元数据直接调用现有 Service/Mapper/XML/Controller DOM 与 Schema 生成器；先把选定文件写到 `target\offline-relations`，再机械替换生成方法/语句块，保留其它内容和换行。不会执行 `DatabaseIntrospector`、`ValidateDatabaseTable` 或更新 init 数据。

在生成器根目录、JDK 21 / Maven 3.9.12 下执行（PowerShell 每个 `-D` 参数加引号）：

```powershell
mvn -q -pl mybatis-generator-core "-Denforcer.skip=true" `
  "-Dtest=ManagedRelationGenerationTest,PrimaryKeyRelationCacheGenerationTest" `
  "-Doffline.basicRoot=D:\java\idea_projs0\trunk\vgosoft-basic" `
  "-Doffline.organizationModule=D:\java\idea_projs7\project-vgosoft\vgosoft-organization" test
```

上述命令仅生成待审文件；审查差异后在同一命令增加 `"-Doffline.write=true"` 才落地。快照只覆盖当前角色—菜单两侧和三种 DDL，不应将其当作任意业务表的完整离线内省替代。扩展到其它关系必须补充相应已验证元数据与保护边界测试。

### 13.3 `htmlElementDescriptor` 的字典/组织/用户联动

来自组织模块的用户编辑页：

```xml
<htmlElementDescriptor column="role_type" tagType="dropdownlist" dataSource="DictEnum"/>
<htmlElementDescriptor column="job_status" tagType="dropdownlist" dataSource="DictEnum"/>
<htmlElementDescriptor column="id_card_type" tagType="dropdownlist" dataSource="DictData"/>
<htmlElementDescriptor column="main_dept_id" tagType="select" dataSource="Department"/>
<htmlElementDescriptor column="other_dept_id" tagType="select" dataSource="Department" multiple="true"/>
<htmlElementDescriptor column="mobile_phone" tagType="input"><validator type="mobile"/></htmlElementDescriptor>
```

再比如组织角色页中的部门联动：

```xml
<htmlElementDescriptor column="data_scope_dept_ids"
                       tagType="select"
                       dataSource="Department"
                       dataUrlParams="organId=#organId#"/>
```

用途：`dataSource` 决定数据来源，`multiple="true"` 支持多选，`dataUrlParams` 支持按当前表单字段动态传参。业务表作为引用选项时，需显式配置与目标 Controller 路由对应的 `dataUrl`；启用 `remoteApiParse="true"` 后，远端响应按选项字段映射转换，缺少自定义 key 映射时按当前注解默认 `name`/`id` 读取。表单保存值仍应是引用 ID，显示标签与提交字段不能混为一谈。复杂父子级联还要确认数据是否具有真实层级结构、生成接口返回的 flat/tree DTO 与 Framework 组件协议是否匹配；普通 `<select>` 配置本身不产生级联规则。

### 13.4 `columnRenderFun` 的列表展示渲染

```xml
<columnRenderFun fieldNames="name,username" renderFun="colDefsAsLink"/>
<columnRenderFun fieldNames="state" renderFun="colDefsState"/>
```

用途：

- `colDefsAsLink`：把文本列渲染成链接。
- `colDefsState`：把状态列渲染成启停样式。

### 13.5 `generateCachePo`

```xml
<generateCachePo generate="true" valueColumn="name_"/>
```

用途：启用缓存字典模型与按键名称查询链路，常用于把引用 ID 转为名称。该节点缺省关闭；`generate="true"` 会生成 `{Domain}CachePo`、对应 MapStruct 转换方法和 Service `selectByKeysDict` 缓存查询方法；同时启用 Controller 生成时，会增加 `/dict` 查询端点及缓存配置。当前 DTD 即使 `generate` 缺省为 `false`，仍要求显式填写 `valueColumn`。该列指向用作翻译文本的物理列，生成器把它映射到缓存 PO 的 `dictValueText`；应配置为业务展示名称列（常见为 `name_`），并确认列存在及生成映射正确。

`keyColumn` 缺省为 `id_`，`typeColumn` 可选；配置后查询键/类型语义随之变化，需同时核对调用方 `@Dict(beanName=...)`、接口参数与唯一性范围。`includeColumns` 不是简单的全部字段白名单：源码将主键、配置的 key/type/value 列始终纳入；指定非空 include 集合时再加所选基础列，省略或解析为空时回退为所有基础列。若希望 PO 最小化，应先确认其转换、缓存调用和后续业务映射需要哪些列，并查看生成的 CachePo/Mapper 映射。

此缓存字典查询与 `generateOptions` 的表单选项 GET 路由是两套用途不同的接口：前者通过 Service 的缓存查询按键取翻译值（Controller 查询路由为 `/dict`），后者查询记录并投影 `FormSelectOption`（如 `/option/name`）。不要因启用了 CachePo 就假定 `/option/name` 已被缓存；也不要因下拉接口可用，就假定列表 ViewVo 的 `categoryText` 已能完成 ID 到名称的后端转换。实际缓存还依赖生成的缓存注解配置与宿主 Spring Cache/缓存实现及失效链路，须检查运行时配置，不能仅以生成了 CachePo 宣称缓存已生效。

#### 字典预取排序契约

`generateCachePo generate="true"` 即同时生成常规 `selectByKeysDict` 与 `selectByKeysDictForPrefetch`，不以是否填写 `dictCacheOrderColumns` 控制预取方法生成。需要覆盖默认顺序时可显式配置，例如：

```xml
<generateCachePo generate="true" valueColumn="name_" includeColumns="name_,nick_name,username_"
                 dictCacheOrderColumns="sort_,created_,id_"/>
```

该属性使用物理列名，显式配置必须同时设置 `generate="true"`，列必须存在且不得重复（同一非转义物理列的大小写别名也视为重复）。缺省依次收集存在的 `sort_`、`created_`；无论默认还是显式配置，最后均按内省顺序补齐缺失的全部主键，已包含的主键不移动，联合主键不遗漏。显式顺序可以是 `sort_,id_,created_`，不再要求末列为字典键。`keyColumn`（缺省 `id_`）仍必须指向有效物理列，与排序主键不是同一职责。

SQL、CachePo 和 `ServiceMethods` 注解共用有效排序解析。生成器将缺失排序列补入 CachePo：显式配置的非 key/type/value 排序字段继续以 `@JsonIgnore` 隐藏；默认补入且原先不在业务 includeColumns/原主键中的字段才隐藏，不能因新增默认排序隐藏原有 JSON 业务字段。仅作为元数据补入的 `sort_` 不触发业务 `compareTo`。预取注解为 `@DictPrefetchProvider(keyProperty="字典键Java属性", orderProperties={"有效排序Java属性"}, uniqueOrderProperties={"全部主键Java属性"})`；无主键输出空唯一数组，不使所有无主键 CachePo 生成失败。

两个公开入口共用 `private queryByKeysDict(Optional<String> types, String keys)` 查询及映射，只有该私有方法调用 Mapper。常规入口保留原类型签名、`@Cacheable` 及键转换语义（BigDecimal 使用 `toPlainString`，字符串 null 不改为字面量 `"null"`）；非字符串类型参数在委托前转为字符串，BigDecimal 同样避免科学计数法。预取入口绝不调用缓存公开入口，不读取或写入 Spring Cache。Service 接口及实现的公开签名由 `ServiceMethods` 统一构建。

字典 SQL 对每个有效排序列生成 `CASE WHEN column IS NULL THEN 0 ELSE 1 END ASC, column ASC`（NULLS FIRST），复用既有列别名/标识符转义，不新增方言分组；不改变其他查询共用的默认排序。Web 在跨批合并前仍须证明唯一组合和比较安全；无主键且无其他可证明唯一依据时跳过预取、回退原查询。字符串跨批比较仅对字典键接受规范小写、无连字符的 32 位 UUID，不承诺所有字符串主键可比较。消费方仍需核对 CachePo 字段/JSON、Service 签名及 Mapper SQL，业务再生成、真实数据库 collation 和宿主缓存验收须另行受控执行。实施及离线验证记录见[字典预取排序任务书](task/dict-prefetch-order-contract-task.md)。

### 13.5.1 分类/业务字典作为引用选项与展示转换

此场景包含两条相互配合、但不能互相替代的链路：表单通过选项 API 将显示名称选为引用 ID；列表/详情通过后端字典转换将引用 ID 显示为名称。建议按以下顺序完成配置，再逐步核对生成物和宿主行为。示例以引用方字段 `category_id`、分类主键 `id_`、显示列 `name_` 为例；应替换为实际表名、列名、模块路由和 Service Bean 名。

**步骤 1：在被引用表启用缓存字典转换。** 在分类/字典表的 table 配置下启用 Cache PO：

```xml
<generateCachePo generate="true" valueColumn="name_"/>
```

`valueColumn` 是用于 ID→名称转换的物理列，生成器会将其映射为缓存 PO 的 `dictValueText`。`keyColumn` 缺省为 `id_`；只有键不是主键时才显式配置。若同一字典需按类型区分，再配置 `typeColumn`，并确保 `@Dict` 调用方提供匹配的类型值。当前 DTD 即使 `generate` 缺省关闭，也要求 `valueColumn`。生成后检查 Cache PO 字段、MapStruct 转换、`selectByKeysDict` 查询及缓存注解；缓存真正可用还依赖宿主 Spring Cache 配置和缓存失效链路。

**步骤 2：在同一被引用表生成选项 API。** 确认 Controller 已启用，并在其中增加 `generateOptions`：

```xml
<generateController generate="true">
    <generateOptions nameColumn="name_"/>
</generateController>
```

`nameColumn` 必须是存在且可映射到实体属性的物理列，`idColumn` 缺省为 `id_`。以 `name_` 为例，通常生成 `{controllerBasePath}/option/name` 的 GET 方法，返回平面 `FormSelectOption` 列表；该选项 API 查询记录并投影选项，**不会因为步骤 1 启用了 Cache PO 就自动使用字典缓存**。生成后核对真实 Controller 路由、请求参数、返回类型及权限 action；当前生成器在找不到 `nameColumn` 时会跳过该方法。

**步骤 3：在引用方页面配置选择控件。** 在引用方表的对应 `generateHtml` 下，把 `htmlElementDescriptor.column` 指向实际引用 ID 列，并使用步骤 2 核对过的 URL：

```xml
<htmlElementDescriptor column="category_id"
                       tagType="select"
                       dataSource="Dict"
                       beanName="sensitiveCategoryImpl"
                       remoteApiParse="true"
                       dataUrl="/sensitive/sensitive-category-impl/option/name"/>
```

`beanName` 用于 ID→名称的字典转换，必须对应步骤 1 所生成并注册的缓存字典 Service；`dataUrl` 则用于获取表单选项，必须对应步骤 2 的真实路由。`remoteApiParse="true"` 要求前端解析远端响应，默认选项字段映射为 `name`/`id`；响应契约不同时，按当前配置能力显式映射并验证。表单提交值仍应是 ID。该配置不实现服务端引用有效性、状态/租户过滤或级联校验。

**步骤 4：在引用方 ViewVo 配置中文展示。** 确保 `categoryText` 是最终 ViewVo 的实际属性，具有可靠的字典转换来源，再把它列入默认显示字段：

```xml
<viewVo generate="true"
        defaultDisplayFields="categoryText,name,created"/>
```

例如，ViewVo 可为 `categoryText` 配置 `@Dict(beanName="sensitiveCategoryImpl", source="categoryId")`，并以 `@ViewColumnMeta(value="categoryText", columnName="category_id")` 关联引用列。`defaultDisplayFields` 使用 ViewVo 属性名，仅决定已有字段的默认展示/顺序；它不创建属性、不增加 SQL JOIN，也不执行 ID 翻译。若项目使用 `overridePropertyValue`、MapStruct 或人工扩展实现转换，生成后都应确认最终 VO 字段、映射调用和接口响应。

**完成检查：** 先核对 ID、显示列及可选类型键的实际语义；再分别验证选项接口路由/权限/响应和字典缓存 Bean/key/value。最后验证编辑表单回显名称且提交 ID、列表/详情能将 ID 转成名称，并覆盖空引用、已删除或停用引用、无权限及缓存更新/失效等场景。若需求是级联选择，还须另行配置和验证父子关系、树选项接口、响应结构及 Framework 级联行为；平面 `select` 配置不会自动形成级联。

### 13.6 `generateHtml` + 附件/打印页

来自 `mpmm-serv` 的申请单配置：

```xml
<generateHtml generate="true" type="editable" viewPath="nddc_generic_apply" overWriteHtmlFile="true">
    <htmlFileAttachment elementKey="edit_file_attachment" generate="true" label="附件"
                        afterColumn="note_"/>
    <approvalComment elementKey="edit_approval_comment" generate="true" label="审批意见"
                     locationTag="审批意见"
                     afterColumn="note_"/>
</generateHtml>

<generateHtml generate="true" type="print" viewPath="print_nddc_generic_apply" overWriteHtmlFile="true"
              overWriteJsFile="false"
              overWriteCssFile="true">
    <property name="htmlHiddenFields"
              value="id,deleteFlag,created,fileCategory,wfState,modified,createdId,modifiedId,version,regDocNumber,numberRule,fldSerNumber,procTypeId,curProcessors,subject,moduleId,author,applyOrgId"/>
    <property name="requiredColumns" value="apply_contact"/>
    <layout pageColumnsNum="3"/>
    <htmlFileAttachment elementKey="print_file_attachment" generate="true" label="附件"
                        afterColumn="note_"/>
    <approvalComment elementKey="print_approval_comment" generate="true" label="审批意见"
                     locationTag="审批意见"
                     afterColumn="note_"/>
</generateHtml>
```

用途：同一张表可以定义多个页面；编辑页和打印页可以分别控制隐藏列、必填列、布局和附件组件。

### 13.7 `javaModelCollection`

来自示例项目的子集合配置：

```xml
<javaModelCollection fieldName="members"
                     modelType="String"
                     whereColumn="id_"/>
```

用途：给实体添加一对多集合属性，适合子表、成员列表、明细集合等场景。`enableInsertOrUpdate` 级联分支在父表 `insertOrUpdate` 时调用子表 Service 的 `insertOrUpdate`，启用时要求子表自身也开启表级 `enableInsertOrUpdate`（默认 `true`）；`javaModelAssociation` 同样适用。

## 14. 配置前准备与数据收集（建议先做）

在开始写 `generatorConfig.xml` 前，先收集下面信息，能显著减少反复修改。

### 14.1 Context 级准备清单

| 项                                     | 必填/建议    | 说明                                                      |
|---------------------------------------|----------|---------------------------------------------------------|
| `id`                                  | 必填       | 本次生成上下文标识。默认使用context001                                |
| `appKeyword`                          | 必填       | 应用关键字，影响包路径归属。如没有指定，则默认使用模块名称（全字符)                      |
| `moduleKeyword`                       | 必填       | 模块关键字，影响接口根路径和前端模块路径。如没有指定，则默认使用模块名称（全字符)               |
| `moduleName`                          | 必填       | 模块中文名，用于模块/菜单数据。如没有指定，则默认使用“业务”                         |
| `jdkVersion`                          | 必填       | `8/9/11/17/21`。 。如没有指定，则默认使用21                          |
| `parentMenuId`                        | 视需求      | 菜单父级。ViewVo 级 `parentMenuId` 优先，否则使用 Context 值；没有配置时无隐式默认父菜单。 |
| `updateModuleData` / `updateMenuData` | 视需求      | 是否产出模块/菜单数据 SQL；两项缺省均为 `false`，需按需显式开启。 |
| `onlyTables`                          | 建议       | 多人协作时建议限制本次生成表范围。 没有指定，则默认为空                            |
| `vueEndProjectPath`                   | 前后端联动时必配 | Vue 项目根路径（不含 `src`）。                                    |
| `additionalDbTypes`                   | 多库场景必配   | 目标数据库方言集合。 没有指定，则默认为空                                   |

### 14.2 Table 级准备清单

| 项     | 建议                                                                |
|-------|-------------------------------------------------------------------|
| 表角色   | 先确定是 `dataTable` 还是 `relationTable`。                              |
| 模块主表  | 需要生成默认视图菜单时配置 `isModules=true`，并确保 Context 或 ViewVo 有有效 `parentMenuId`；另须显式启用 Context `updateMenuData=true`。 |
| 别名    | `alias` 是否统一（影响 SQL/filter 拼接）。                                   |
| 上传下载  | 是否启用 `enableFileUpLoad`。 没有指定，则默认为false                           |
| 关系设计  | 是否需要双侧 `selectByTable`（多对多）、`selectByColumn` 或独立的一对多 `javaModelCollection`；确定关系表两侧键和维护方向。 |
| 校验忽略列 | `validateIgnoreColumns` 是否按项目规范统一。                                |
| 清理策略  | 是否需要 `cleanAllGeneratedElements=true`（重建场景）。                      |

### 14.3 列级准备清单

| 项 | 建议 |
|---|---|
| 字段展示策略 | 哪些字段走字典/枚举转换（`overridePropertyValue`）。 |
| 查询策略 | 哪些字段用于 query/filter/fuzzy/between。 |
| 页面控件策略 | 每个字段的 `tagType/dataSource/dataFormat` 是否明确。 |
| 大字段策略 | `bytes_`/BLOB/LONGTEXT 字段是否走上传下载、富文本、或仅详情展示。 |
| 默认值策略 | 列默认值是否可用于 `new-instance` 与 VO 初始化。 |

准备时同时填写采用的默认约定、业务适用性、显式配置/扩展位置、默认值赋值时机、字段业务顺序、容器列数与长文本区域；按[第 20 章](#20-约定驱动配置与实践建议)说明例外及检查场景，避免只收集技术属性而遗漏交互和业务语义。

## 15. 常量选项与决策参考（字典/枚举/控件）

### 15.1 DTD 内置可选值（优先参考）

| 类别 | 可选值 |
|---|---|
| `tagType` | `input/radio/checkbox/switch/date/time/datetime/select/title/cascader/checkboxGroup/slider/number/color/rate/tableselect/upload/editor/markdown/dropdownlist/signArea` |
| `dataSource` | `Dict/DictData/DictUser/DictSys/DictEnum/DictModule/Organ/Department/User/Role/InnerList/DateRange` |
| `dataFormat` | `启停/有无/是否/性别/缓急/级别/年/年月/年周/日期/日期时间/时间` |
| `annotationType`（`overridePropertyValue`） | `DictUser/DictSys/DictModule/Dict/DictData/DictEnum` |

### 15.2 “字典还是枚举”如何选

| 场景 | 推荐 | 关键配置 |
|---|---|---|
| 值集稳定、随代码版本发布 | `DictEnum` | `enumClassFullName`（必配） |
| 值集需运维在线维护 | `DictData` / `DictSys` | `dictCode` 或 `typeValue` |
| 特殊来源由业务 Bean 提供 | `Dict` | `beanName`（必配） |

### 15.3 `DictEnum` 可用枚举来源建议

1. 首选项目依赖中的业务枚举（通常在 `com.vgosoft.*.enums`）。
2. DTD 注释已给出典型示例：
   - `priority_` -> `com.vgosoft.core.constant.enums.core.UrgencyEnum`
   - `wf_state` -> `com.vgosoft.workflow.enums.WorkFlowStatusEnum`
3. 若不确定，优先先用 `DictData` 落地，再逐步收敛到 `DictEnum`。

## 16. `rootClass` 范围、父类关系与影响

`rootClass` 不是单纯的“父类引用”，而是生成器的**实体继承契约、业务类型识别依据与约定字段元数据来源**。配置时在 table 上以 property 声明全限定类名：

```xml
<property name="rootClass" value="com.vgosoft.core.entity.abs.AbstractPersistenceLockSortableEntity"/>
```

### 16.1 配置入口与默认值

| 行为 | 说明 |
|---|---|
| 默认值 | table 未配置 `rootClass` 时，`MyBatisGeneratorConfigurationParser` 在解析时回填 `com.vgosoft.core.entity.abs.AbstractEntity`。 |
| 回退路径 | `JavaBeansUtil.getRootClass` 在 table property 为空时回退读取 `javaModelGenerator` properties。XML 解析路径下表级属性已被回填默认值，该回退实际不可达，仅在程序化构造配置时生效。 |
| 泛型支持 | 可通过 `rootClassTypeArguments` 追加父类泛型实参（写入生成子类的 `extends 父类<...>`）。 |
| 加载失败 | `isAssignable` 用 `ObjectFactory.internalClassForName` 加载类，`ClassNotFoundException` 时静默返回 false——rootClass 写错或不在 classpath 时，工作流/BLOB/业务判定全部退化为普通实体，且字段去重、结构同步失效，务必保证类可达。 |

### 16.2 两类生成期作用

**作用一：按继承关系判定业务类型，分流生成逻辑**（`GenerateUtils` 对 rootClass 与平台接口做 `ClassUtils.isAssignable` 判定）。

| 判定 | 目标接口 | 命中的主要生成分支 |
|---|---|---|
| `isWorkflowInstance` | `com.vgosoft.core.entity.IWorkflowBaseEntity` | Service 增加 `cleanupInvalidRecords`；实体监听器父类换为 `AbstractWorkflowEventListener`；Mapper 子接口加 `@TableDataScope`（主键集合 + `wf_state != 4` 数据范围）；`@ViewTableMeta` 置 `dataFilterType=1` 且不生成 `createUrl`；`WorkflowPropertyPlugin` 置 `workflowEnabled=1`；Controller/单测以 `business` 作参数键；Layui/Zui/Vue3 页面走流程表单分支；table `processDefinedKey` 非空时输出 `data-wf-proc-type-*.sql` 流程类型期初脚本。 |
| `isBlobInstance` | `com.vgosoft.core.entity.upload.IPersistenceBlob` | Mapper 父接口换为 `MBGMapperBlobInterface`；Service 接口按 `javaModelByteStreamOutputMode`（file/string/bytes）换为 `IMybatisBGBlob{File,Bytes,String}Service`（未配置时用 `IMybatisBGBlobService`），实现基类换为 `AbstractMybatisBGBlob{Base,File,Bytes,String}Service` 家族。 |
| `isBusinessInstance` | `com.vgosoft.core.entity.IBusinessEntity` | 业务对象标记；与 blob 同时命中时 Service 抽象实现换为 `AbstractBlob{File,Bytes,String}ServiceBusiness` 家族。 |

**作用二：声明约定字段、去重生成并校正物理表结构**（即“生成时为表添加必须的约定字段，修改长度、类型与约定不一致的字段”）。

- **字段去重**：`RootClassInfo` 对 rootClass 及父类做 JavaBeans 内省，父类已有属性不在子类重复生成；属性名、Java 类型、getter/setter 须全部匹配，类型不一致记 Warning.21 且该列照常生成。
- **结构同步**：默认开启的 `Context.rootClassSchemaSynchronizationEnabled` 使 `ValidateDatabaseTable` 把 rootClass 及父类全部 `@ColumnMeta` 字段与物理表比较——缺列生成 `ADD`，JDBC 类型/长度/精度/备注/可空/显式默认值/主键不一致生成 `MODIFY`（机制与风险详见 §16.5）。
- **初始化与 VO 字段范围**：`EntityAbstractParentEnum`（`com.vgosoft.core.constant.enums.core`，位于 `vgosoft-core-constant` 模块）登记生成器已知的实体根类及其字段清单，用于实体初始化跳过、VO MapStruct 忽略目标与 Vue3 父类字段判定；`scope` 取值 0=普通持久化、1=工作流、2=BLOB、3=其他。注意该枚举字段清单为手工维护，可能与类源码滞后不一致（如 `ABSTRACT_ENTITY` 登记的 `delete_flag` 实际并不在该类中），字段去重与结构同步仍以 `@ColumnMeta` 反射为准。
- **枚举 scope 分支**：`<Entity>FlowableEventListener`（`JavaFlowableListenerGenerator`）、模块数据 `wf_apply=1`、`@ViewTableMeta.createUrl` 抑制按枚举 `scope()==1` 判定而非接口判定。配置了实现 `IWorkflowBaseEntity` 但未登记进该枚举的根类时，接口分支生效、枚举分支不生效。

### 16.3 非工作流根类清单（`com.vgosoft.core.entity.abs`）

下表“新增字段”只列本类声明的持久化列（`@ColumnMeta` + `@TableField`），未标注 `@ColumnMeta` 的字段不参与结构同步；表实际约定列 = 沿继承链向上的全部字段累计。标（非持久）者为 `@TableField(exist=false)`，只入实体不入表。

| 根类 | 继承自 | 本类新增持久化字段 | 说明与适用 |
|---|---|---|---|
| `AbstractEntity` | —（`IPersistenceBasic`） | `id_`（PK，VARCHAR 36）；`persistenceBeanName`、`modelTempId`、`persistenceStatus`（非持久） | 最小根类：仅主键，无逻辑删除/审计/版本。Parser 默认值；适合只需 `id_` 的极简表（如 tmri-core `tmri_main_budget_freeze`）。注意：DTD 旧注释称其含 `delete_flag`，与源码不符，需要逻辑删除时应选下游类。 |
| `AbstractPersistenceObjectEntity` | `AbstractEntity` | + `delete_flag`（INT）、`created_`、`modified_`、`created_id`、`modified_id` | `IPersistenceObject`；逻辑删除 + 创建/修改时间与操作人审计基线。 |
| `AbstractPersistenceLockEntity` | `AbstractPersistenceObjectEntity` | + `version_`（INT，乐观锁） | `IPersistenceLock`；版本列是 MyBatis-Plus `@Version`/`versionCheck` 版本校验类服务前提，tmri `tmri_recycle_bin`、`tmri_format_contract_setting` 使用。 |
| `AbstractPersistenceLockSortableEntity` | `AbstractPersistenceLockEntity` | + `sort_`（INT） | `ISortableEntity`（`compareTo`）；主数据、明细、设置等需排序的普通业务表，tmri 非流程表的主力根类（含 `tmri_main_project`）。 |
| `AbstractPersistenceLockNumberableEntity` | `AbstractPersistenceLockEntity` | + `reg_doc_number`（VARCHAR 64，单号）、`number_rule`（255）、`fld_ser_number`（INT，流水号） | `INumberable`；需单号/编号规则但不需 `sort_` 的非流程单据。未登记 `EntityAbstractParentEnum`，字段去重与结构同步不受影响，但枚举驱动的初始化/VO 字段清单分支不覆盖。 |
| `AbstractPersistenceSimpleEntity` | `AbstractPersistenceLockSortableEntity` | + `apply_dept_id`、`apply_org_id`、`reg_doc_number`、`number_rule`、`fld_ser_number`、`apply_user_id`、`apply_date`、`apply_handler_id`、`apply_contact`（50） | 非流程“简单申请”模型：申请人套件 + 单号套件 + `sort_`，一次带齐。源码声明为 `public class`（非 abstract），仍可用作 rootClass。 |
| `AbstractBusinessEntity` | `AbstractPersistenceLockEntity` | + `priority_`、`subject_`（500，标题）、`file_category`（64）、`module_id`（64）、`author_`；`readers`（非持久） | `IBusinessEntity` → `isBusinessInstance` 命中。有标题/缓急/所属模块/文种/作者语义的非流程业务对象；也是全部工作流实体根类的父类。未登记 `EntityAbstractParentEnum`。 |
| `AbstractBlobEntity` | —（`IPersistenceBlob`，独立继承树，不挂 `AbstractEntity`） | `id_`（PK）、`delete_flag`、`name_`（500，文件名）、`size_`（BIGINT）、`mime_type`、`bytes_`（BLOB 文件体） | `isBlobInstance` 命中：Mapper/Service 切到 BLOB 家族；文件内容直接存表 `bytes_` 列。 |
| `AbstractBlobPersistenceObjectEntity` | `AbstractBlobEntity` | + `created_`、`modified_`、`created_id`、`modified_id` | BLOB + 审计字段。 |
| `AbstractBlobPersistenceLockEntity` | `AbstractBlobPersistenceObjectEntity` | + `version_` | BLOB + 审计 + 版本；表存储附件类的基线。 |
| `AbstractBlobBusinessEntity` | `AbstractBlobPersistenceLockEntity` | + `fld_ser_number`、`subject_`、`priority_`、`module_id`、`file_category`、`author_`；`viewPath`、`readers`（非持久） | `IBusinessEntity` + `IPersistenceBlob` 双命中 → `AbstractBlob*ServiceBusiness` 家族。未登记 `EntityAbstractParentEnum`。 |
| `upload.AbstractTableFilesMgr` | `AbstractBlobPersistenceLockEntity` | + `sort_`、`record_id`（64，关联记录标识）、`title_`、`type_`（附件类型）、`notes_`（2000） | 附件管理（表存储）：业务记录附件统一经 `record_id` 挂接；`EntityAbstractParentEnum` scope=2。`public class` 非 abstract，仍可用作 rootClass。 |
| `upload.AbstractDiskFilesMgr` | `AbstractPersistenceLockSortableEntity` | + `record_id`（36）、`title_`、`name_`（500）、`size_`（BIGINT）、`type_`、`mime_type`、`sub_dir`、`full_path`（500）、`relative_path`（500）、`notes_`（2000） | 附件管理（磁盘存储）：实现 `IPersistenceDiskFile`（非 `IPersistenceBlob`），**不命中 BLOB 分支**；表只存路径与元数据，文件体在磁盘。枚举 scope=0。 |

### 16.4 工作流根类清单（`com.vgosoft.workflow.absimpl`）

可作为表 `rootClass` 的实体根类共 4 个；继承链上自动携带 `AbstractBusinessEntity`/`AbstractPersistence*` 全部约定字段。选择任一工作流根类即声明“该表生成的模块需要绑定工作流”，生成器按 §16.2 作用一分支产出流程相关产物。

| 根类 | 继承自 | 本类新增持久化字段 | 说明与适用 |
|---|---|---|---|
| `AbstractWorkflowBusinessEntity` | `AbstractBusinessEntity` | + `wf_state`（INT，默认 `'4'`=起草中）、`proc_type_id`（36，流程类型标识）、`cur_processors`（480，当前处理人）；`businessKey`、`taskExtAttributes`（非持久） | `IWorkflowBusinessEntity` → `IWorkflowBaseEntity` 命中，枚举 scope=1。最基础流程根类：业务对象字段 + 流转三要素；`getBusinessKey()` 为空时回退 `id`。适合不需编号、不带申请人套件的流程业务。 |
| `AbstractWorkflowBusinessNumberable` | `AbstractWorkflowBusinessEntity` | + `reg_doc_number`（64）、`number_rule`（255）、`fld_ser_number`（INT） | `INumberable`，scope=1；流程业务 + 单号套件。tmri-serv `tmri_budget_rec` 使用。 |
| `AbstractWorkflowSampleEntity` | `AbstractWorkflowBusinessNumberable` | + `apply_dept_id`（36）、`apply_user_id`（36）、`apply_date`（TIMESTAMP，默认 `CURRENT_TIMESTAMP`）、`apply_handler_id`（36）、`apply_contact`（50）、`apply_org_id`（36） | `WorkflowSampleEntity`，scope=1；标准审批单根类 = 流程字段 + 单号 + 申请人套件（申请部门/人/时间/经办人/联系方式/机构，带默认值约定）。tmri-serv 各审批表统一使用（如 `tmri_project_phase_change`）。 |
| `AbstractBlobWorkflowBusinessEntity` | `AbstractBlobBusinessEntity` | + `wf_state`（INT）、`cur_processors`（1000）；`businessKey`、`taskExtAttributes` 未注解 | 接口判定同时命中 workflow + BLOB + business，适用于流程型大字段业务。注意：**未登记 `EntityAbstractParentEnum`**，`FlowableEventListener`、模块 `wf_apply`、`createUrl` 抑制等枚举分支不生效；`businessKey`/`taskExtAttributes` 既无 `@TableField(exist=false)` 也无 `@ColumnMeta`，选用前需核对宿主 MyBatis-Plus 映射与建表方式。 |

同包下**不能**用作表 `rootClass` 的类（属服务/引擎/DTO 层，没有 `@ColumnMeta` 实体契约，误配会导致字段缺失与类型判定错误）：

| 类 | 实际用途 |
|---|---|
| `AbstractServiceWorkflowBusiness` | 工作流 Service 抽象实现：删除业务数据时级联清理待办/已办/流程关联数据，供宿主 ServiceImpl 继承 |
| `AbstractBlob{Bytes,File,String}ServiceWorkflowBusiness` | BLOB 工作流 Service 抽象实现，按 `javaModelByteStreamOutputMode` 三选一 |
| `AbstractWorkflowEngine` | 流程引擎门面：`initWorkflowEntityEngine`/`initWorkflowExecuteEntity`/`completeTask` 等，宿主服务侧调用 |
| `AbstractTaskExtensionAttributes` | 任务节点扩展属性基类（多实例、办理者、区段权限等流程元数据） |
| `AbstractExecuteEntity` | 流程执行对象基类（`processDefinitionKey`/`businessKey`/`variables`），发起/完成任务传参用 |

### 16.5 根实体字段与数据库物理结构同步

生成器正式入口默认启用 `Context.rootClassSchemaSynchronizationEnabled=true`。内省当前生成范围内启用语句的表后，生成器会跳过 `ignore=true` 的表，并对其最终配置的 `rootClass` 及父类中带 `@ColumnMeta` 的字段执行结构比较。缺失物理列可能生成 `ALTER TABLE ... ADD`；类型、长度、精度、备注、主键/可空或显式默认值等已比较元数据不一致时可能生成 `ALTER TABLE ... MODIFY`。根字段标记为主键而数据库内省未识别时，还可能附加 `ADD PRIMARY KEY`。此同步不生成删除列操作，但 `MODIFY` 仍可能改变既有列定义，不能视为无风险的只读检查或替代数据库迁移评审。

SQL 由当前数据库产品名选择 DDL 方言格式，并通过生成使用的 JDBC `Connection` 直接执行；执行成功后才将新增/更新列加入本次生成使用的内存内省结果。默认情况下，SQL 执行的 `SQLException` 会转为 warning，生成继续；Maven Mojo 将 warning 记录为 WARN 而不据此失败。可在 context 中配置 `<property name="rootClassSchemaSynchronizationFailFast" value="true"/>`启用 fail-fast；该模式会立即传播 `SQLException`，阻止后续生成及全部文件写盘。省略或设为 `false` 时保持兼容策略。Maven Java API 也可调用 `Context.setRootClassSchemaSynchronizationFailFast(true)`。因此出现“结构同步失败”warning 时，不能仅凭 Maven 成功退出认定 schema 和生成产物一致；fail-fast 模式则应检查异常退出并核查目标数据库是否已部分执行。真实目标数据库、驱动及 DDL 方言需在获准环境中验证。

该行为不由普通 XML/DTD 属性控制。独立离线生成程序须显式对每个 context 调用 `context.setRootClassSchemaSynchronizationEnabled(false)`；`generate(..., false)` 只关闭生成文件写盘，不关闭结构同步。Maven Mojo 的可选 `sqlScript`（`mybatis.generator.sqlScript`）是另一条“生成前运行指定脚本”的独立入口；`sqlScript` 未配置时不运行该脚本，但不会因此关闭 Context 自动结构同步。权威能力说明见[生成器权威说明 §2.1.1](generator-authoritative-spec.md#211-实体物理表与列元数据注解)。

### 16.6 选择建议

1. **先按业务类型选族**：流程审批 → `com.vgosoft.workflow.absimpl` 中已登记的工作流根类；附件/大字段 → `AbstractBlob*`、`upload.AbstractTableFilesMgr`（表存储）或 `upload.AbstractDiskFilesMgr`（磁盘存储）；普通数据 → `AbstractPersistence*` 族。同一项目应按表的业务语义混配，如 tmri 中审批表用 `AbstractWorkflowSampleEntity`、主数据/明细用 `AbstractPersistenceLockSortableEntity`。
2. **再按能力选层级**：逻辑删除+审计（→`AbstractPersistenceObjectEntity`）、乐观锁（→`AbstractPersistenceLockEntity`）、排序（→`...LockSortableEntity`）、单号（→`...Numberable*`）、申请人套件（→`AbstractPersistenceSimpleEntity`/`AbstractWorkflowSampleEntity`）。字段沿继承链累加，选“够用”的最深类即可，不必为多余字段选过深的根类。
3. **工作流根类必须表业务匹配**：仅当该表确实是流程业务时才能配工作流根类——否则实体被误判为流程模块，页面/Mapper/Service 走流程分支，结构同步还会补入 `wf_state`/`proc_type_id`/`cur_processors` 等约定列；普通主数据/明细表误配工作流根类是典型错配（参见 tmri `pending-issues.md` TMRI-SERV-ISSUE-0001）。
4. **选定后核对约定列**：rootClass 全链 `@ColumnMeta` 会同步进物理表；表上已有的同名但类型/长度/可空/默认值不一致的列会被 `MODIFY` 为约定形态。先按 §16.5 风险口径评审再执行生成。
5. **枚举登记的分支差异**：需要 `FlowableEventListener`、模块数据 `wf_apply=1`、`createUrl` 抑制时，只能选枚举 scope=1 的三个工作流根类；自定义工作流根类须同步登记 `EntityAbstractParentEnum` 才能获得完整分支，否则仅接口判定部分生效。
6. **极简表可省略 `rootClass`**：默认 `AbstractEntity` 仅提供 `id_`；需要 `delete_flag` 至少选 `AbstractPersistenceObjectEntity`。
7. **先选父类再定表结构**：不要先建字段后“硬塞”父类；父类一旦确定，VO/页面默认字段、校验与查询能力随之变化。

## 17. 补充：与 `mybatis-generator-config_1_8_0.dtd` 的对照关系

本指南是“可执行解释”，DTD 是“结构定义源”。两者配套使用时，建议按“先 DTD 定位节点，再回本指南看行为与案例”的顺序。

### 17.1 DTD 文件位置

- `mybatis-generator-core/src/main/resources/org/mybatis/generator/config/xml/mybatis-generator-config_1_8_0.dtd`

该路径对应当前 `1.8.0-SNAPSHOT`，不是所有版本通用的固定文件；配置版本选择与升级门禁见第 1.1 节。

### 17.2 本文章节与 DTD 节点映射

| 本文章节 | 对应 DTD 节点/实体 |
|---|---|
| 1 根结构 | `generatorConfiguration`、`properties`、`classPathEntry` |
| 2 context | `context`、`jdbcConnection`、`connectionFactory`、`javaTypeResolver`、`javaModelGenerator`、`sqlMapGenerator`、`javaClientGenerator` |
| 3 table | `table`、`generatedKey`、`domainObjectRenamingRule`、`columnRenamingRule` |
| 4 列级配置 | `columnOverride`、`ignoreColumn`、`ignoreColumnsByRegex`、`except` |
| 5 Java 模型/VO | `generateModel`、`generateVo`、`modelVo/createVo/updateVo/viewVo/excelVo/requestVo`、`additionalProperty`、`generateCachePo` |
| 6 值转换/渲染 | `overridePropertyValue`、`columnRenderFun`、`htmlElementDescriptor` |
| 7 页面生成 | `generateHtml`、`property`、`layout`、`groupContainer`、`htmlElementDescriptor`、`htmlSwitchDescriptor`、`htmlTableSelectDescriptor`、`htmlMarkDownDescriptor`、`htmlFormExtendDescriptor`、`validator`、`hrefElement`、`htmlButton`、`htmlFileAttachment`、`approvalComment`、`htmlElementInnerList`；逐项解析/传递限制见第 7 章 |
| 8 查询/关联/统计 | `selectByColumn`、`selectByTable`、`selectBySqlMethod`、`javaModelAssociation`、`javaModelCollection`、`generateTreeViewCate`、`generateOptions`、`generateDateDimStatistics`、`generateCustomStatistics` |
| 9 其他辅助 | `htmlButton`、`queryColumn`、`filterColumn`、`nameFragment`、`mapstructMapping`、`reusableElements` |
| 10 常见歧义/纠错 | DTD 注释 + Parser/Generator 源码校准（如 `excludedTables`、`orderByClause` 等） |
| 15 常量选项 | DTD 实体：`%tagType;`、`%dataSource;`、`%dataFormat;`、`%validatorType;` |

### 17.3 使用规则（AI/人工统一）

1. 先按 DTD 确认“节点是否允许、属性名是否存在、属性值枚举是否合法”。
2. 再按本指南确认“实际生成行为、默认值、联动影响、已知歧义修正”。
3. DTD 注释与生成结果冲突时，以源码实现为准，并在配置中采用已校准字段名（例如 `excludedTables`、`orderByClause`、`enableSelectByPrimaryKeys`）。

## 18. 生成物命名规则

本节列出生成代码、页面及辅助文件中的主要默认命名。表中的“可配置”包含直接配置名称、配置派生名称，以及由目标包/输出路径配置影响的情况；“条件生成”表示仅在相应生成器启用或满足列、关联等条件时出现。自定义插件、模板或配置中直接填写的名称无法在此穷举。

| 类型 | 默认命名 | 是否可配置 | 命名依据说明 | 主要源码 |
|---|---|---|---|---|
| 实体类名 | 表名转 PascalCase，如 `sys_user` → `SysUser` | 是 | 优先使用 `domainObjectName`；未配置时从运行时表名或数据库表名转换。未配置实体名时可应用 `domainObjectRenamingRule`。 | `api\FullyQualifiedTable.java` |
| 主键模型类 | `<Entity>Key` | 间接可配置 | 实体名后追加 `Key`；是否生成取决于模型规则及主键列。 | `api\AbstractIntrospectedTable.java`、`codegen\mybatis3\model\PrimaryKeyGenerator.java` |
| 普通模型类 | `<Entity>` | 间接可配置 | 使用实体名作为基础记录类名；目标包受 Java model 配置及子包规则影响。 | `api\AbstractIntrospectedTable.java`、`codegen\mybatis3\model\BaseRecordGenerator.java` |
| BLOB 模型类 | `<Entity>WithBLOBs` | 间接可配置 | 实体名后追加 `WithBLOBs`；有 BLOB 列且相应生成规则开启时生成。 | `api\AbstractIntrospectedTable.java`、`codegen\mybatis3\model\RecordWithBLOBsGenerator.java` |
| Example 类 | `<Entity>Example` | 间接可配置 | 实体名后追加 `Example`；Example 目标包可单独配置。 | `api\AbstractIntrospectedTable.java`、`codegen\mybatis3\model\ExampleGenerator.java` |
| Java 字段及访问器 | 字段使用 `javaProperty`；访问器为 `get<Property>` / `set<Property>` | 是 | 属性名由列名转换及 `columnOverride.property` 等配置决定；布尔属性 getter 可能使用 `is<Property>`。 | `internal\db\DatabaseIntrospector.java`、`internal\util\JavaBeansUtil.java` |
| Mapper 接口 | `<Entity>Mapper` | 是 | 默认由实体名加 `Mapper`；`mapperName` 可覆盖，包名受 Java client target package 和子包规则影响。 | `api\AbstractIntrospectedTable.java` |
| SQL Provider 类 | `<Entity>SqlProvider` | 是 | 默认由实体名加 `SqlProvider`；可由 `sqlProviderName` 覆盖。 | `api\AbstractIntrospectedTable.java` |
| Dynamic SQL 支持类 / 表对象 | `<Entity>DynamicSqlSupport` / `<Entity>` | 是 | 默认分别由实体名加 `DynamicSqlSupport`、实体名构成；类名和表对象名均有配置覆盖入口。 | `api\AbstractIntrospectedTable.java` |
| Mapper XML 文件及命名空间 | `<Entity>Mapper.xml`；namespace 默认优先使用 Mapper 全限定名 | 是 | 默认 Mapper 文件名由 Mapper 名称确定；`mapperName` 可覆盖文件名及 Mapper 类型。包和 namespace 还受 target package、表子包及实体子包影响。 | `api\AbstractIntrospectedTable.java`、`codegen\mybatis3\IntrospectedTableMyBatis3Impl.java` |
| 标准 Mapper statement / resultMap ID | 如 `selectByPrimaryKey`、`insertSelective`、`BaseResultMap`、`Base_Column_List` | 名称固定；生成项有条件 | ID 由生成器设定；具体语句是否生成仍受模型类型、列类型和生成规则影响。 | `api\AbstractIntrospectedTable.java`、`codegen\mybatis3\xmlmapper\elements\*` |
| 扩展 Mapper statement ID | 如 `insertBatch`、`updateBatchByPrimaryKey`、`selectByKeysDict`、`selectByExampleWithChildrenCount` | 部分可配置 | 部分 ID 固定，部分由自定义 generator 配置提供；批量、关系、子表等功能决定是否生成。 | `api\AbstractIntrospectedTable.java`、`codegen\mybatis3\xmlmapper\elements\*` |
| Service 接口 | `IGen<Entity>`、`I<Entity>` | 间接可配置 | 分别生成在 gen 包和普通包；类名由实体名拼出，目标包可配置。 | `codegen\mybatis3\service\AbstractServiceGenerator.java`、`JavaServiceGenerator.java` |
| Service 实现类 | `Abstract<Entity>Impl`、`<Entity>Impl` | 间接可配置 | 抽象实现类由实体名拼成；具体实现类由 Service Bean 名首字母大写得到。生成包可配置。 | `codegen\mybatis3\service\JavaServiceImplGenerator.java` |
| Controller / Service Bean 名 | 表名转 lowerCamelCase + `Impl`，如 `sys_user` → `sysUserImpl` | 间接可配置 | 配置 `domainObjectName` 时取其首字母小写后加 `Impl`；否则表名转 lowerCamelCase 后加 `Impl`。 | `config\ConfigUtil.java`、`api\AbstractIntrospectedTable.java` |
| Controller 类 | `Abstract<Entity>Controller`、`<Entity>Controller` | 间接可配置 | 抽象类在 gen 包，具体类在普通包；类名由实体名拼接固定前后缀，包路径可配置。 | `codegen\mybatis3\controller\JavaControllerGenerator.java` |
| Controller 基础请求路径 | `<serviceApiBasePath>/<Bean名转中划线>`，如 `sysUserImpl` → `sys-user-impl` | 是 | 前缀默认取 `moduleKeyword`；缺省时回退到 HTML target package 或 `app`。`appKeyword` 用于包名构造，不是此路径前缀。 | `config\xml\MyBatisGeneratorConfigurationParser.java`、`internal\util\Mb3GenUtil.java`、`codegen\mybatis3\controller\JavaControllerGenerator.java` |
| Controller 固定端点 / 方法 | 如 `list`、`get`、`create`、`update`、`delete`、`upload`、`download`、`import`、`export`、`dict`、`tree` | 部分条件生成 | 端点名由对应生成器固定；回收站、Excel、视图、树等端点取决于配置和列/关联条件。 | `codegen\mybatis3\controller\JavaControllerGenerator.java`、`codegen\mybatis3\controller\elements\*` |
| Controller 配置型端点 | 配置方法名转中划线；URL 可带 `select/`、`split/`、`union/`、`option/` 前缀 | 是 | 列查询、删除、统计、表拆分/合并等端点会使用配置的方法名或后缀；URL 前缀及字段名由相应生成器决定。 | `codegen\mybatis3\controller\elements\SelectByColumnGenerator.java`、`DeleteByColumnGenerator.java`、`SelectByTableGenerator.java`、`OptionElementGenerator.java` |
| Service 扩展方法 | 如 `insertBatch`、`updateBatch`、`insertOrUpdate`、`selectByColumn`、`selectByTable`、`selectBySqlMethod` | 部分可配置 | 基础方法名固定；SQL 方法、列/表查询和统计方法可由配置生成，部分方法名直接来自配置。 | `codegen\mybatis3\service\ServiceMethods.java`、`codegen\mybatis3\service\JavaServiceGenerator.java` |
| VO / PO 类名 | `<Entity>Vo`、`<Entity>RequestVo`、`<Entity>CreateVo`、`<Entity>UpdateVo`、`<Entity>ViewVo`、`<Entity>ExcelVo`、`<Entity>ExcelImportVo`、`<Entity>CachePo` | 条件生成；后缀固定 | 由实体名加固定后缀生成；是否生成由各 VO 配置及生成规则决定。 | `codegen\mybatis3\vo\*Generator.java`、`codegen\mybatis3\controller\AbstractControllerElementGenerator.java` |
| VO 字段及转换属性 | 数据列字段使用 `javaProperty`；默认文本属性为 `...Text`，如 `userId` → `userText` | 是 | 属性以 `Id` 结尾时去掉 `Id` 再加 `Text`，否则直接加 `Text`。HTML 元素的 `otherFieldName` 可覆盖；部分元素类型沿用原属性名。 | `config\ConfigUtil.java`、`internal\util\VoGenService.java` |
| VO 附加 / 覆盖属性 | 附加属性使用配置的 `name`；覆盖属性使用配置的目标属性名 | 是 | `additionalProperty`、`overridePropertyValue` 等配置可自定义属性名和类型；否则转换属性按默认规则推导。 | `config\ConfigUtil.java`、`internal\util\VoGenService.java` |
| VO 映射方法 | `from<X>`、`to<Y>`、`from<X>To<Y>`；列表映射通常追加 `s` | 由类型关系推导 | 方法名根据源、目标类型与实体类型的关系确定；列表映射会改变参数/返回类型并可能追加 `s`。 | `codegen\mybatis3\vo\VoGeneratorUtil.java` |
| Vue 文件名 | `<Entity>.vue`、`<Entity>Edit.vue`、`<Entity>Detail.vue`、`<Entity>Modal.vue`、`T<Entity>.ts` | 条件生成；输出路径可配置 | 文件名以实体名为基础；按列表、编辑、详情、表单等生成功能决定生成哪些文件。 | `plugins\vue3\Vue3OtherFilesPlugin.java`、`Vue3FormFilesPlugin.java` |
| Vue 固定文件名 | `PrivateTableColumnSlots.vue`、`sharedVariables.ts`、`PrivateUseFormHooks.ts` | 条件生成 | 文件名固定；是否生成取决于 Vue 页面、编辑功能和 VO 配置。 | `plugins\vue3\Vue3OtherFilesPlugin.java` |
| Vue 模块目录与 key | 模块目录名为实体名小写；REST path 使用 Controller 基础路径 | 间接可配置 | 目录和路径由实体名、Bean 名及模块配置派生；permission key 则由小写 Bean 名计算哈希值。 | `plugins\vue3\Vue3OtherFilesPlugin.java`、`Vue3FormFilesPlugin.java`、`internal\util\Mb3GenUtil.java` |
| Layui 内嵌列表文件名 | `<sourceViewPath>[_<listKey>]_inner_list_fragments.html`；缺省为 `<tableName>_inner_list_fragments.html` | 是 | `sourceViewPath`、`listKey` 可改变文件名；引用的片段名和模块名由配置或 context 提供。 | `internal\util\Mb3GenUtil.java`、`codegen\mybatis3\htmlmapper\document\LayuiDocumentGenerated.java` |
| Layui JS / CSS 文件名 | `<viewPath最后一段>.js`、`.min.js`、`.css`、`.min.css` | 间接可配置 | 基名取 `viewPath` 最后一段；是否生成取决于视图类型、生成开关和布局设置。 | `plugins\html\JQueryPlugin.java`、`StyleFileGeneratePlugin.java` |
| Layui HTML / JS 标识符 | 固定片段 ID 如 `TPL-inner-list-row-toolbar`；列模板及输入 ID 使用 `fieldName` | 部分可配置 | 固定模板 ID 写在模板中；列相关 ID 由字段名拼接得到。 | `resources\templates\layui\app_html_fragments.html.ftl`、`app_main_wf_js.js.ftl` |
| 数据库 schema SQL 文件 | `<tableName小写>.sql`，可加 `filePrefix` | 是 | 表名转小写作为基础文件名；可配置前缀，并可为额外数据库类型生成方言文件。 | `codegen\mybatis3\IntrospectedTableMyBatis3Impl.java` |
| 权限 SQL 文件 | `data-permission-<tableName小写>.sql`、`data-permission-action-<tableName小写>.sql` | 表名派生；条件生成 | 有相应权限数据时生成，固定前缀后追加小写表名。 | `codegen\mybatis3\IntrospectedTableMyBatis3Impl.java` |

常见命名依赖链为：**表名 → `domainObjectName` → 实体派生类名、Bean 名、请求路径及前端文件名**；列相关名称以数据库列名转换得到的 **`javaProperty`** 为基础，并可受列覆盖、VO 属性配置或 HTML 元素配置影响。

## 19. Spring 首次初始化

本节统一指导将生成器及项目提供的数据库初始化资源部署到目标数据库。范围包括数据库结构（DDL）、存储过程 / 函数等数据库程序对象、权限及权限动作数据、菜单 / 模块 / 流程类型等期初数据，以及项目自有的其他 SQL。生成器输出 SQL 文件不等于 Spring 已执行或数据库已写入；`src/main/resources/sql` 下的文件也不会仅因位于该目录而自动执行。

### 19.1 初始化资源盘点

生成完成后，先对**本次完整生成范围**和项目既有初始化目录做资源清单，记录文件来源、数据库方言、目标 schema、前置依赖、是否可重复执行及负责人。至少核对以下类型：

| 资源 | 当前生成器中的常见位置 / 命名 | 检查要点 |
|---|---|---|
| 表结构 DDL | 默认位于 `src/main/resources/sql/<方言>/schema_<tableName小写>.sql`；可受 `filePrefix`、目标路径及方言配置影响 | 只执行与目标数据库匹配的方言脚本；核对表、索引、约束和已有 schema 的迁移策略。 |
| 权限与权限动作期初数据 | `src/main/resources/sql/init/data-permission-<tableName小写>.sql`、`data-permission-action-<tableName小写>.sql` | 仅在生成器收集到相应数据时输出；确认主体权限、动作及其关联 ID 与现有菜单/资源一致。 |
| 菜单数据 | `src/main/resources/sql/init/data-menu-<moduleKeyword小写>.sql` | 受 `updateMenuData` 及 ViewVo 等条件控制；父菜单、权限数据及本次脚本覆盖范围见第 5.3.5 节。 |
| 模块数据 | `src/main/resources/sql/init/data-module-<moduleKeyword小写>.sql` | 受 `updateModuleData` 及模块数据收集条件控制；检查其他期初记录对模块 ID 的引用。 |
| 流程类型等业务数据 | 例如 `src/main/resources/sql/init/data-wf-proc-type-<moduleKeyword小写>.sql` | 按流程定义及业务数据依赖顺序执行。 |
| 存储过程、函数、触发器及自定义 SQL | 由项目、数据库迁移工具或自定义生成插件提供；不应假定上述默认产物已经包含这些程序对象 | 核实方言、分隔符、创建/替换语法、权限、依赖表以及执行器对脚本分隔符的支持。 |

上述路径和文件名是当前实现中的默认模式，不替代生成后检查；其他插件、配置和项目脚本可能增加或改变资源。逐个确认实际生成目录、构建产物中的 classpath 路径以及目标数据库方言，不要仅依赖文件名推断。

### 19.2 建立执行顺序与重复执行策略

执行顺序必须从真实 SQL 的外键、引用和程序对象依赖得出，不存在对所有业务项目都适用的固定序列。通常先准备数据库/schema，再创建表和基础约束；需要依赖表的存储过程 / 函数随后部署；再写入被其他记录引用的基础数据（例如顶级菜单、模块、基础角色/权限）；最后写入依赖这些记录的菜单项、权限动作及其他业务期初数据。若项目的 DDL 或数据库平台要求其他顺序，以目标数据库和既有迁移规范为准。明确记录依赖图，确保外键目标、父菜单、模块 ID、权限资源 ID 和存储过程依赖在引用者之前可用。

对每个脚本确认首次执行和重跑行为。生成的 INSERT 不应默认视为幂等；若脚本会重复插入、覆盖业务变更或与已有 ID 冲突，应由迁移版本记录、一次性门禁或经过审核的方言级幂等策略控制，不要直接重启反复执行。DDL 的“已存在”处理、事务支持、存储过程替换语义和失败后的部分提交均依数据库方言而异，必须在隔离数据库验证。

### 19.3 接入 Spring / 数据库迁移机制

先检查宿主实际使用的 Spring / Spring Boot 版本、DataSource、初始化配置、资源打包、迁移工具（如 Flyway / Liquibase）和既有启动钩子。**优先使用项目已有的版本化数据库迁移流程**：把审核后的 DDL、程序对象和数据脚本放入受控迁移，并显式保证顺序和版本记录。不要为了单个菜单脚本另外建立与项目现有流程并行的 Spring 初始化入口。

如果项目没有迁移工具，且使用的 Spring Boot 版本支持 `spring.sql.init.*`，可在确认兼容后通过 `schema-locations` 和 `data-locations` 显式配置简单 schema/data 脚本。例如，以下仅示意配置形状，必须替换为项目实际存在、已审核且顺序正确的 classpath 资源：

```yaml
spring:
  sql:
    init:
      mode: always
      schema-locations: classpath:sql/<方言>/<schema-script>.sql
      data-locations: classpath:sql/init/<ordered-data-script>.sql
      continue-on-error: false
```

该配置不是一次性门禁：`mode: always` 会在每次应用启动时尝试执行所配置的脚本。只用于受控的一次性初始化时，成功后必须关闭/移除该配置；长期部署应使用迁移版本记录，避免普通重启再次执行。属性中声明的脚本需确认实际版本支持、资源能被 classloader 读取，并且 Spring SQL initializer 对脚本格式和分隔符的处理适用。存储过程等含内部分号或数据库专用 delimiter 的脚本，不应假定简单 SQL 初始化器可正确解析；优先使用迁移工具或经项目验证、能指定 separator 的执行器。`continue-on-error` 保持 `false`，确保失败显式暴露，不得把部分初始化当成成功。

非 Spring Boot 项目或已有自定义初始化器，应使用项目现有的 Spring JDBC / `DataSource` 执行机制，明确配置资源、数据库连接、一次性标记、事务边界、失败回滚或补偿策略。不要仅凭“由 Spring 启动”推断其会自动扫描并执行任意 SQL 资源。

### 19.4 首次初始化操作与验收

1. **盘点与确认：** 选定目标环境、数据库/schema 和方言；收齐本次全部生成文件及项目自有脚本，核对资源打包路径、迁移状态和所有前置依赖。
2. **排序与审核：** 按依赖整理执行序列；检查 DDL、存储过程、权限、菜单及其他数据脚本的实际 SQL、ID、引用、冲突和重跑策略。菜单条件及父菜单验证见第 5.3.5 节。
3. **隔离环境演练：** 使用与目标环境匹配的数据库版本和权限，在空库或可恢复的隔离库执行完整序列；确认脚本格式、方言、事务/提交行为和失败处理。
4. **接入正式执行入口：** 使用项目统一迁移工具或经确认的 Spring 初始化机制；确保数据源指向目标数据库、执行顺序正确、错误不会被忽略，且资源实际打包进运行时 classpath。
5. **首次执行并核验：** 检查迁移/启动日志及退出结果；核验表结构、程序对象、权限关联、菜单父子关系和业务期初数据；任一步骤失败时停止后续初始化，按数据库实际提交状态修复或恢复后再重试。
6. **关闭一次性开关：** 成功后关闭一次性 `mode: always` 配置或确认迁移版本已被记录；使用同一应用配置做普通重启，验证不会重新执行非幂等脚本。

**AI 自主执行要求：** 先确认当前生成器版本、DTD 与宿主启动/迁移配置；盘点并读取脚本，而不是仅看目录名称；区分生成器产物与项目自有存储过程等资源；建立并验证依赖顺序、方言、运行时 classpath 和重复执行策略；只有实际完成 Spring/迁移执行并核对数据库结果后，才可报告“已初始化”。只生成或接入脚本时，应准确报告“脚本已生成/配置，尚未确认执行入库”。

**开发人员验收要求：** 审核资源清单及差异，确认目标库、备份/恢复方案、依赖次序和迁移版本；在匹配的隔离环境演练后执行正式初始化；检查实际数据库对象与记录、日志错误和重启行为，并归档已执行脚本版本及结果。生成器版本、目标数据库、Spring 初始化实现和迁移机制未核实时，不得把示例 YAML 直接作为生产配置。

## 20. 约定驱动配置与实践建议

### 20.1 使用方法与性质

本章是实践决策和阅读索引，具体配置行为仍在对应主题章节唯一维护。目的不是让数据库和业务迁就生成器，而是在业务语义正确的前提下利用约定，减少重复配置、重复代码和跨人员理解成本。

配置前按以下顺序判断：**业务目标与字段语义 → 默认约定及其前提 → 是否适用 → 显式配置或扩展归属 → 数据库/后端/页面联动 → 生成结果与宿主检查**。已有行为须有版本及源码依据；推荐实践允许按场景取舍；强制要求按相应规范执行。配置合法、注解已输出和页面实际生效是不同证据。

### 20.2 实践主题与决策入口

| 场景 | 推荐操作与必须确认的事项 | 规则归属/操作入口 |
|---|---|---|
| 分类/业务字典引用 | 将选择 API、缓存字典转换、引用方控件和 ViewVo 展示字段分开配置；核对 beanName、key/value、完整路由、响应映射、权限、缓存失效和父子级联，不把 `defaultDisplayFields` 当转换器 | 本文 §3 `generateOptions`、§5.2 `defaultDisplayFields`、§7.3、§13.5、§13.5.1 |
| 多行文本或大容量说明 | 先定容量及纯文本/富文本，匹配默认控件；短字段多行不靠虚增长度实现，核对配置或扩展接点 | 本文 §7.3.1“文本输入实践建议”；数据库规范 §4.5 |
| `apply_date` 等语义字段 | 核对标准名称、父类、实际类型、默认值来源及切面条件；明确新增缺省、显式值、编辑保留、草稿与提交赋值差异 | [数据库规范 §4.6](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-core-db\src\main\resources\docs\database-authoritative-spec.md#46-apply_date语义默认值与页面的联动实例)；本文 §7.3.1 日期控件/格式及 §7.8 源码入口 |
| 页面顺序、分组与多列 | 推荐评估无边框无标题外层容器，用 `includeElements` 表达业务顺序；长文本/富文本/显式整行单独评估，注意宿主容器列数优先级 | 本文 §7.2.3；不要靠数据库列迁移调整页面 |
| 状态、字典和关联字段 | 按值集维护方式选择枚举/字典/引用选择，统一保存值与展示值；检查数据源接口、回填属性、权限及联动清空 | 本文第 6 章、§7.3、§15.2；来源稳定不等于所有宿主都已提供接口 |
| 跨表复用 | 真正同语义、同来源、同交互的配置优先进入 `reusableElements`，表内保留差异；不可只因字段同名就合并 | 本文 §13.1；复用前检查列绑定、覆盖和最终 VO/页面元数据 |
| 新增、编辑、详情与系统字段 | 分开确定可见/可写/必填/默认值；用户可编辑字段与审计、租户等可信系统字段分开；前端隐藏/禁用不替代后端约束 | 本文 §7.1.2、§7.4；项目设计记录维护方及服务端校验 |
| 列表展示与查询 | 列表、查询、过滤、表单和详情分别选字段，长内容按需摘要/详情展示，避免整表字段平铺 | 本文 §5.2、第 6 章；字段进入 VO 不等于有查询实现 |
| 标题、说明与提示 | 复用数据库短标题，说明和页面提示另行设计；不把技术长度或内部标识堆进标签 | [数据库规范 §2.5](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-core-db\src\main\resources\docs\database-authoritative-spec.md#25-字段中文标题与说明强制)；本文 `columnSubComment`、`tips` 等配置 |
| 配置不能表达的业务行为 | 先评审已有生成能力、基础组件及合法扩展点；人工代码进入受保护扩展区，并保持接口/实现同步 | [全局过程 §1.1](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-doc-spec\src\main\resources\docs\ai-assisted-development-standard.md#11-持久化实现与生成扩展评审门禁)；本仓指令 §2.1 |

### 20.3 协作记录与持续维护

生成配置向导记录本项目采用的约定、配置节点、输出和保护范围；设计说明书记录业务取舍、默认值时机、布局及扩展职责；已有任务书记录许可、实际结果和未覆盖项。同一事实只维护一处，其他记录回链，不能只在聊天中约定。

AI 与开发人员在配置评审时应主动指出适用的实践建议和重要连带影响，例如“字段加长将改变输入控件和占宽”“增加容器后须重新确认列数与长文本整行”，而非只报告 XML 可解析。检查至少覆盖新增与编辑、历史值保留、边界长度、条件隐藏、保存后重开及实际宿主布局。

沟通交流或阅读代码时发现新的实践指导，按[全局过程 §1.5](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-doc-spec\src\main\resources\docs\ai-assisted-development-standard.md#15-实践指导的持续发现确认与沉淀)先说明候选内容、依据、价值和归属，获得许可后补充；当前清单不是封闭目录，也不是随时自动修改文档、代码或生成产物的授权。

### 20.4 从业务需求到配置、实现与验收的闭环

本节用 tmri_v4 采购系统作**消费配置对照实例**，说明如何把需求拆成字段、页面、生成配置和业务扩展。业务口径仍以 [tmri_v4 最新升级需求](D:\java\idea_projs10\tmri_v4\tmri-docs\doc\采购管理系统升级需求清单.md)、[功能需求整理](D:\java\idea_projs10\tmri_v4\tmri-docs\doc\procurement-system-functional-requirements.md)及[采购系统设计总览](D:\java\idea_projs10\tmri_v4\tmri-docs\doc\procurement-system-design-overview.md)为准；配置事实分别见 [tmri-core generatorConfig.xml](D:\java\idea_projs10\tmri_v4\tmri-core\src\main\resources\generatorConfig.xml) 和 [tmri-serv generatorConfig.xml](D:\java\idea_projs10\tmri_v4\tmri-serv\src\main\resources\generatorConfig.xml)。以下对照只记录静态配置证据，不表示消费项目已重新生成、运行或满足升级验收。

两份配置当前均引用 `mybatis-generator-config_1_8_0.dtd`。开始设计时先将每项需求分解为**数据归属/字段、用户操作、读写及查询契约、页面配置、生成器输出、人工扩展、验收证据**；随后按此链逐层核对，不以“XML 可解析”或“按钮已配置”作为功能完成依据。

| 需求/设计对象 | 对应配置入口与消费实例 | 生成器负责生成的部分 | 仍须由业务/宿主实现并单独验收 |
|---|---|---|---|
| 预算、计划、项目主数据字段与表单 | `table`、`generateVo` 下各 VO、`generateHtml`、`layout`；tmri-core 的 `tmri_main_budget`、`tmri_main_plan`、`tmri_main_project` 配置分别从约第 124、214、289 行起 | 依据实际内省字段、VO 规则及页面元数据生成基础模型、字段描述和页面骨架；`groupContainer/includeElements` 表达表单分组和字段顺序 | 核实物理列、VO 字段映射、默认值来源、历史数据和服务端写入规则；审批流间的数据回填、主表/明细一致性、阶段转换不是布局配置行为 |
| 页面布局与字段组件 | Context `reusableElements`、Table `generateHtml/htmlElementDescriptor` 与 `layout/groupContainer`；按需再评估 `htmlTableSelectDescriptor`、`htmlFormExtendDescriptor`、`htmlFileAttachment`、`approvalComment`、`htmlElementInnerList` 等变种。直接子节点 `htmlSwitchDescriptor` 已解析为开关简写，与普通 descriptor 的 `tagType="switch"` 等价，见 §7.3.4。tmri-core 复用用户/部门/字典/金额描述，tmri-serv 另含 `plan_type` 的字典单选、数量/金额校验与回调描述 | 生成或传递已支持的控件类型、数据源/URL 参数、表单元数据和校验描述；布局按列名/`elementKey` 输出分组与顺序 | `callback` 只是回调标识，不生成回调业务；选择控件不自动保证关联 ID、显示名、部门权限或级联清理正确。需核对请求/响应字段、前后端校验及宿主组件消费；各变种的解析/消费差异按 §7.3–§7.6 分别核验 |
| 采购计划类型与所属季度 | 升级需求 §2.12–2.13 要求字段、选项、默认值和可编辑性；tmri-serv `reusableElements` 静态配置了 `plan_type` 的 `DictData` 控件描述 | 当目标表确有列且该表配置了相应 VO/页面规则时，生成器可生成该列对应的模型和表单元数据；`htmlElementDescriptor` 本身不创建数据库列 | 区分审批单字段与采购计划主数据字段；核实目标表列、生成 VO、保存/更新映射、默认值时机及旧数据回填。两份配置中未检索到 `quarter_` 字符串，这只表示当前配置文本未显式引用该名称，不证明数据库列或生成类中不存在该字段 |
| 列表查询、快速统计与筛选 | `generateVo/viewVo` 的 `queryColumns`、`fuzzyColumns`、`filterColumns`、`queryColumn/filterColumn`、`requestVo`；tmri-core 的主数据配置包含这些集合及 `toolbar="EXPORT"` | 生成视图/请求元数据和已配置的基础查询骨架；三个字段集合用途不同，不能相互推导，详见 §5.3 | 升级需求 §2.2、§2.4、§2.6 的业务统计口径、实施进度计算、多选部门以及查询/清除交互，须映射到请求字段、服务端过滤与统计逻辑。不能从 `filterColumns` 或工具栏元数据推断相应接口已实现，也不能让前端筛选替代服务端权限范围 |
| 导出与文件列 | `excelVo`、`viewVo.toolbar` 及当前生成器支持的导出配置；tmri-core 主数据配置启用了 `excelVo` 和 `toolbar="EXPORT"` | 可按已配置字段范围生成导出 VO/端点或操作元数据，具体能力及限制按本指南导出章节核实 | 升级需求 §2.3、§2.5、§2.7 的自定义列选择、默认列顺序、筛选范围及金额口径须核对实际 API、前端交互、权限和导出结果；`toolbar="EXPORT"` 只是操作声明，不代表自定义导出行为已实现 |
| 字典缓存与引用显示 | 被引用表的 `generateCachePo`；选项 API 由独立的 `generateOptions` 配置；引用方再配置 `htmlElementDescriptor`，列表展示由 VO、`@Dict`/映射及 `viewVo.defaultDisplayFields` 配合。tmri-core 的预算、计划、项目表分别配置 `valueColumn="procure_name"`、`procure_name`、`project_name` 作为缓存文本列 | `generateCachePo` 生成 CachePo/缓存查询能力；`generateOptions` 在配置有效且 Controller 启用时生成选项端点；详见 §13.5、§13.5.1 | 明确 key/type/value 与引用字段类型一致，检查转换服务、缓存实现及失效链路；`includeColumns` 和 `defaultDisplayFields` 不会创建 ID→名称转换、JOIN 或 ViewVo 字段 |
| 主从明细与双侧多对多 | 主从表可使用经核实的数据字段、`htmlElementInnerList`/视图配置；只有真正的多对多才使用 `selectByTable`，双侧配置见 §8.2、§13.2 | `htmlElementInnerList` 传递列表来源/关联属性等元数据；`selectByTable` 在配置两端时生成相应关系查询/维护方法 | 主从保存次序、事务、跨表字段回写须由业务服务实现；多对多需明确两侧键、写入是增量还是解除、去重约束、缓存一致性和事务边界。下述 tmri 两份配置静态检索未发现 `<selectByTable>`、`<javaModelAssociation>` 或 `<javaModelCollection>` |
| 阶段、审批、通知及其他流程行为 | 可用枚举或字典描述器呈现状态字段；`viewVo`/按钮配置可声明视图或动作元数据 | 状态字段展示、基础表单和操作描述 | 阶段新增值、审批状态迁移、审批回写、待办隐藏、敏感词确认/日志及邮件收件人均需核对枚举、Service/Listener、流程与前后端契约；页面配置不会实现工作流或副作用 |

**双侧 `selectByTable` 的适用判定：** 只有两类实体通过同一张关系表形成多对多关联时，才在两侧分别配置 `selectByTable`，复用同一关系表名并交换 `thisColumn` / `otherColumn`，再分别设定不冲突的 `methodSuffix`、返回类型及 split/union 需要。调用方向应按“当前实体主键列 / 对端主键列”解释；同时核对关系表主键、两侧键非空与唯一约束，以及新增/解除 API 的请求形状。该配置不会自动创建数据库约束，也不会提供全量替换语义。tmri 的预算→计划→项目及项目→明细链路是业务主从/引用关系，不能因为存在跨表关联就直接套成双侧多对多；当前两份 tmri 配置未声明 `selectByTable`，本指南其他章节的关系示例仍是生成器通用示例，并非 tmri 已使用该能力的证据。预算、预审批、计划、项目明细之间的字段传递和后续审批回写，应先按[采购系统设计总览](D:\java\idea_projs10\tmri_v4\tmri-docs\doc\procurement-system-design-overview.md)确认业务来源与目标字段，再选择真实主外键、主从配置或业务 Service/Listener 扩展，不以关系查询节点替代业务数据流设计。

**验收顺序：** 对每个字段逐项核对物理列及表归属 → Entity/VO 属性与映射 → XML/Mapper/Service/Controller 的输入输出 → 表单/列表元数据及宿主消费 → 人工扩展和保护标记 → 服务端授权、事务与错误行为 → 实际保存、回读、筛选/统计、导出或关系维护结果。若未运行消费者再生成、目标数据库和宿主测试，应明确标记未验证；需求落在通用生成器能力之外时，记录到业务项目设计/任务书并按归属评审扩展，不通过修改配置指南来承诺未实现能力。
