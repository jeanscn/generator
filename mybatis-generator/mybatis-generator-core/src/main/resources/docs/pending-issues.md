# mybatis-generator-core 待处理问题台账

> 所属项目：`generator/mybatis-generator`
> 模块/范围：`mybatis-generator-core`
> 规范：[非主线问题登记与后续处理规范](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-doc-spec\src\main\resources\docs\deferred-issue-management-standard.md)
> 更新时间：2026-12-25

## 1. 问题总览

| ID | 优先级 | 类别 | 标题 | 证据状态 | 处理状态 | 复核状态 | 发现日期 | 关联任务/主记录 |
|---|---|---|---|---|---|---|---|---|
| generator-core-ISSUE-0001 | 中 | 其他 | CAS/逻辑删除回归依赖可变消费配置导致历史基线漂移 | 已复现并固定当前输入 | 已处理（当前快照版本化） | — | 2026-10-26 | [Service 停用任务书](D:\java\idea_projs7\project-vgosoft\vgosoft-sensitive\src\main\resources\docs\task\service-entry-disable-contract-task.md) |
| generator-core-ISSUE-0002 | 中 | 数据一致性 | 根实体结构同步可能为主键生成可空列变更 | 已修复并回归 | 已处理（主键强制 NOT NULL） | — | 2026-10-26 | [Service 停用任务书](D:\java\idea_projs7\project-vgosoft\vgosoft-sensitive\src\main\resources\docs\task\service-entry-disable-contract-task.md) |
| generator-core-ISSUE-0003 | 中 | 其他 | 未启用停用配置的业务消费者缺真实再生成编译测试证据 | core 1.7→1.8 同输入生成对照、消费编译及 Service 测试已验证；Controller 测试受隔离上下文依赖阻塞 | 部分完成，仍待处理（跨仓库，需 application/root 维护方提供隔离测试配置） | — | 2026-10-26 | [遗留项核查](D:\java\idea_projs7\project-vgosoft\vgosoft-sensitive\src\main\resources\docs\task\service-entry-disable-contract-task.md#5-后续遗留项核查2026-10-26) |
| generator-core-ISSUE-0004 | 中 | 测试与基线 | 锁查询离线输出基线漂移（Excel 限额拒绝已修复） | 已定位根因并更新基线（2026-11-07） | 已处理（基线更新为 codegen 子包设计后的当前输出） | — | 2026-10-26 | 无（生成器关联回归发现） |
| generator-core-ISSUE-0005 | 中 | 测试与基线 | 消费方完整输出基线测试存在既有失败（前端产物重复键） | 已定位根因并修复（2026-11-07） | 已处理（测试 key 构造纳入 targetProject 尾部目录） | — | 2026-10-26 | 无（import 登记侧审计的验证旁路发现） |
| generator-core-ISSUE-0006 | 中 | 测试与基线 | CAS 消费者生成 fixture 的 TIMESTAMP 类型与受管契约不匹配 | 已定位根因并修复（2026-11-07） | 已处理（测试补 customConfig，与真实 Maven 入口一致） | — | 2026-10-28 | Sensitive SC05 隔离生成回归阻塞 |
| generator-core-ISSUE-0007 | 低 | 测试与基线 | SensitiveGenerationTest 的 FreeMarker include 缺少模板加载器 | 已定位根因并修复（2026-11-07） | 已处理（render 补 ClassTemplateLoader） | — | 2026-10-28 | 无（同批生成器回归中的非主线问题） |
| generator-core-ISSUE-0008 | 中 | 数据一致性 | 根实体结构同步 DDL 失败仅告警且生成继续 | 已复现 | 已实现待验收（可配置 fail-fast，默认继续） | 离线回归待补充 Maven Mojo 验收 | 2026-12-24 | [根实体结构同步检查任务书](task/root-class-schema-sync-task.md) |
| generator-core-ISSUE-0009 | 中 | 依赖兼容 | `vgosoft-tool:7.0.0-SNAPSHOT` 的 `VArrayUtil.merge` 新增受检异常导致生成器无法全量编译 | 已复现 | 已解决（生成器适配异常契约） | 复核通过 | 2026-11-07 | [审计字段自动填充任务书](task/audit-field-filling-task.md) T08 |
| generator-core-ISSUE-0010 | 中 | 权限 | `generateController` 缺少按接口简称排除 `@PreAuthorize` 的配置 | 已实现并回归 | 已处理（apiPermissions 白名单） | — | 2026-11-20 | [接口权限白名单任务书](task/api-permission-whitelist-task.md) |
| generator-core-ISSUE-0011 | 中 | 测试与基线 | 全量测试中既有基线漂移与 Excel 导入夹具失败 | 已定位根因并修复（2026-11-15） | 已处理（基线重录 + 夹具固定快照 + 孤儿 import 生成逻辑修复） | — | 2026-11-15 | VgoTable 查询表单 W2 |
| generator-core-ISSUE-0012 | 低 | 测试与基线 | `pageNavigatorGeneratesMatchingEditAndDetailAnchorsWithComponentDefaults` 期望 width 220/zIndex 60 与当前默认 150/120 不符 | 已复现 | 已处理（2026-12-02 断言对齐默认 width 180 / zIndex 120） | — | 2026-11-16 | [表单 Markdown 字段支持任务书](task/markdown-form-field-task.md) |
| generator-core-ISSUE-0013 | 中 | 测试与基线 | Service Impl 输出演进导致 CAS 基线 3 个 Impl 文件与两个哈希基线的服务实现层漂移 | 已复现并经 worktree 逐层核对归因 | 已解决（2026-12-25 负责人批准重录两哈希基线 14 格；CAS zip 3 Impl 随 G02 删除失效） | 待复核 | 2026-11-20 | [接口权限白名单任务书](task/api-permission-whitelist-task.md) 回归旁路发现 |
| generator-core-ISSUE-0014 | 低 | 测试与基线 | 消费配置精简重构触发 consumerXml 夹具漂移 | 已复现并归因 | 已处理（夹具固定快照；遗留基线随 ISSUE-0013 于 2026-12-25 批准重录） | — | 2026-11-20 | 敏感词精简重构回归旁路发现 |
| generator-core-ISSUE-0015 | 中 | 生成逻辑 | 数据库列无默认值时生成 `this.field = ;` 空初始化表达式 | 已复现并修复 | 已解决（addInitialization 跳过空/空白默认值 + 定向测试） | 待复核 | 2026-11-20 | 敏感词精简重构 S03 旁路发现 |
| generator-core-ISSUE-0016 | 低 | 命名一致性 | RequestVo 字段命名 `isHideIds` 与 JSON 属性名不一致 | 已定位根因并修复（2026-11-22） | 已处理（字段改 hideIds + 新增 is 前缀布尔校验器） | — | 2026-11-22 | 隐藏列表任务联调发现 |
| generator-core-ISSUE-0017 | 中 | 生成逻辑 | `enumList` 校验规则误取 `pattern` 配置值 | 已修复 | 已解决（getPattern→getEnumList + 定向测试） | 待复核 | 2026-11-24 | 验证器配置生成完善任务（61e4f977） |
| generator-core-ISSUE-0018 | 低 | 生成逻辑 | `ValidatorPlugin.addDecimalMax` 空实现死方法 | 已定位 | 已解决（删除死方法，DecimalMin/Max 已由 addConfiguredValidate 覆盖） | 待复核 | 2026-11-24 | 验证器配置生成完善任务（61e4f977） |
| generator-core-ISSUE-0019 | 低 | 测试与基线 | `VueUiConventionAuditTest` 的 pageNavigator 默认值断言与源码漂移 | 已复现并定位根因 | 已处理（2026-12-02 默认宽度统一 180，断言对齐 `width: 180`/`zIndex: 120`） | — | 2026-11-26 | [Markdown 编辑器默认上传任务书](task/markdown-editor-default-upload-task.md)；与 ISSUE-0012 同源 |
| generator-core-ISSUE-0020 | 中 | 数据一致性 | 条件删除事件预读集合与实际删除集合的并发一致性待确认 | 源码已定位 | 已解决 | 待复核 | 2026-11-27 | [主子表动态关系任务书 W04](D:\vscode\tmri-ui4\docs\task\master-detail-dynamic-relation-task.md) |
| generator-core-ISSUE-0021 | 低 | 测试与基线 | 全量测试中 SaveBatch 白名单断言与无版本逻辑删除布局校验既有失败 | 已复现并定位根因 | 已解决（测试断言与夹具对齐现行契约，生成逻辑无缺陷） | 待复核 | 2026-11-30 | [页面导航器生成任务书 §6](task/page-navigator-generation-task.md) |
| generator-core-ISSUE-0022 | 低 | 数据一致性 | `onlyTables` 限定生成会截断模块聚合初始化 SQL 并改写权限排序 | 已复现并修复 | 已解决（限定生成时 context 级聚合产物整体跳过不重写） | 待复核 | 2026-11-30 | [vgosoft-flowable 外出授权任务书 T15](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-flowable\src\main\resources\docs\task\delegate-authorization-implementation-task.md)；2026-12-02 tmri-serv 复现 |
| generator-core-ISSUE-0023 | 中 | 生成逻辑 | 两阶段导入预览管线硬编码 DefaultReadListener，业务转换无法复用解析期监听器 | 已复现 | 已处理（监听器工厂钩子 + 共享解析 + 结构化错误契约落地，2026-12-01） | — | 2026-11-30 | [内嵌子表导入接入缓存提交任务书](D:\vscode\tmri-ui4\docs\task\inner-list-import-cache-task.md) |
| generator-core-ISSUE-0024 | 中 | 生成逻辑 | 定向生成时 ViewVo 组合查询 remark 跨表串值 | 历史已复现；本次全表生成未复现 | 不处理（本次关闭，后续再发现时重新评估） | — | 2026-12-02 | [tmri-serv 审批单项目选择锁定任务书](D:\java\idea_projs10\tmri_v4\tmri-serv\src\main\resources\docs\task\approval-project-select-lock-task.md) |
| generator-core-ISSUE-0025 | 中 | 测试与基线 | `SensitiveGenerationTest.offlineOutputBaseline` 场景0实体层摘要与基线漂移（既有） | 已复现并经 worktree 核对归因 | 已解决（与 ISSUE-0013 同步经负责人批准重录） | 待复核 | 2026-12-01 | 关联 ISSUE-0013（同类基线待授权重录） |
| generator-core-ISSUE-0026 | 低 | 测试与基线 | `ImportScopeAuditTest` 审计 `IGenSensitiveWord.java` 存在未引用 import `VgoFesodSheet`（既有） | 已复现并修复 | 已解决（签名工厂移除无使用的外部类 import） | 待复核 | 2026-12-02 | E01 多值字段查询任务全量回归旁路发现；与 ISSUE-0013 同类输出演进漂移 |
| generator-core-ISSUE-0027 | 低 | 生成逻辑 | `htmlButton` 的 `localeKey` 属性生成至前端视图配置但 tmri-ui4 无消费方 | 已修复并回归 | 已解决 | 待复核 | 2026-12-08 | [帮助手册三层结构任务书](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-bizcore\src\main\resources\docs\task\manual-structure-task.md) M06 旁路发现 |
| generator-core-ISSUE-0028 | 中 | 生成逻辑 | 开启版本检查时生成的 Service 包含非法右花括号 | 已修复并回归 | 待复核 | — | 2026-12-24 | [文件发布人任务书](D:\java\idea_projs7\project-vgosoft\vgosoft-application\src\main\resources\docs\task\file-publish-user-task.md) G02 旁路发现；2026-12-24 修正无参花括号行并增加 JavaParser 回归 |
| generator-core-ISSUE-0029 | 中 | 测试与基线 | `enablePreview` 两项断言失败：`VoViewEnablePreviewParserTest.shouldDefaultEnablePreviewToFalse`、`ViewMetaAnnotationPluginTest.enablePreviewUnsetOrFalseOmitsAnnotationItem`（317cf996 引入） | 已复现 | 已解决（断言与文档对齐 ca81f97c 默认 true 设计决策） | 待复核 | 2026-12-25 | 无 |
| generator-core-ISSUE-0030 | 中 | 测试与基线 | `consumerXml()` live 路径受 `consumer-current-v1` 快照 DDL 滞后阻塞，`sensitive_hit_log` 布局引用的 4 列不在快照元数据中 | 已复现 | 已解决（新增 consumer-current-v2 快照，`VueUiConventionAuditTest` 恢复 live 审计） | 待复核 | 2026-12-25 | 原触发问题已迁移并随 project-vgosoft `sensitive-ISSUE-0010` 解决 |

## 2. 问题详情

### generator-core-ISSUE-0028 开启版本检查时生成的 Service 包含非法右花括号

- 发现来源：2026-12-24 文件发布人事件兼容性回归的版本检查配置组合。
- 位置与证据：`service\elements\UpdateByPrimaryKeyElement.java` 的 `addVersionConflictGuard`、`service\elements\UpdateBatchElement.java` 的版本冲突分支调用 `addBodyLine("'}'")`；`api\dom\java\Method.java` 的单参数重载直接保留字符串。固定消费配置开启 `versionCheck=true` 并生成后，JavaParser 在生成 Service 的三个位置报告 `'}'` 语法错误。
- 修复与复核：已将上述两个无参数右花括号行改为直接输出 `}`，并在 `VersionCheckGenerationTest.truePropertyAddsSingleAndPerRowOldVersionPredicatesAndServiceRollback` 中增加生成 Service 的 JavaParser 解析断言。定向回归 `12` 项通过、失败与错误均为 `0`。
- 问题现象与触发条件：启用版本检查且生成相应单条或批量更新方法时，输出的 Java 方法体含字符字面量形式的右花括号，无法作为合法代码解析。本次未另行执行完整消费项目编译。
- 影响与分级依据：中。该 opt-in 组合的生成 Service 无法使用；未启用版本检查的表不受该问题影响，可暂时避免此生成配置。
- 与当前任务的关系：目标 `ba_file_mgr` 未启用版本检查；该问题在本次修改前已存在，不属于本任务批准修复范围。复合配置运行验证因此受阻，不能记为通过。
- 建议后续处理：由生成器维护方单独修复并以完整生成 Service 编译和版本冲突事务回归验证单条、批量及事件组合。
- 责任与关联：生成器维护方待指定；关联文件发布人任务书 G02。
- 更新与关闭记录：2026-12-24 首次登记并修复；定向回归 12 项通过，剩余完整消费再生成与复核待跟进。

### generator-core-ISSUE-0001 CAS/逻辑删除回归依赖可变消费配置导致历史基线漂移

- 发现来源：显式 Service 停用配置实施后的关联兼容回归，2026-10-26。
- 位置与证据：原 `consumerXml` 从消费仓当前 `generatorConfig.xml` 读取配置，导致输入漂移。当前配置生成 80 个原始文件，而旧历史 ZIP 仅含 75 个；配置差异还使 `LogicalDeleteGenerationTest` 重复添加 `selectByColumn` 并触发重复删除方法。历史原始 XML/DDL 已无法取得，因此按批准方案新建当前输入快照 `src\test\resources\sc03\consumer-current-v1\` 及其 80 文件基线 `consumer-current-v1-parser-baseline.zip`；旧 `non-enabled-parser-baseline.zip` 未修改。
- 问题现象与触发条件：配置输入随外部消费仓变化，导致当前输出与旧历史快照不可直接比较；同一已内省配置被再次生成时，逻辑删除条件列也可能丢失。本次 CAS/逻辑删除回归改用固定快照和固定 DDL；逻辑删除测试替换既有 `selectByColumn`，避免重复注入；重复生成场景重新解析配置。未连接远程数据库。
- 影响与分级依据：原问题影响测试可重复性及失败归因。新快照明确标识为当前消费配置版本，不声称复原旧历史输入；旧 ZIP 继续保留作历史证据，避免以不明来源覆盖历史。
- 与当前任务的关系：`CasWriteGenerationTest`、`LogicalDeleteGenerationTest` 与快照捕获测试共 69 项通过。当前快照原始输出逐文件匹配新版本 ZIP；CAS 关闭/开启输出差异断言保持有效。CAS 专项测试配置关闭无关 HTML/ExcelImport 入口，以隔离 CAS 行为；历史旧 ZIP 与当前快照之间的差异未被重录或掩盖。
- 后续约束：今后修改消费配置时，新建带版本号的去敏 XML、DDL/元数据和输出基线，不覆盖旧版本；任何新基线须审阅并说明逐文件差异。旧 ZIP 对应的原始输入不可得，故不再用它断言当前消费者输出与历史配置等价。
- 责任与关联：生成器测试维护方。当前输入固定问题已处理；旧历史输入无法复原的限制已记录。
- 更新与关闭记录：2026-10-26 首次登记；2026-10-27 新增当前快照 v1、保留旧 ZIP、修复配置重复注入及重复内省使用，聚焦回归通过。

### generator-core-ISSUE-0002 根实体结构同步可能为主键生成可空列变更

- 发现来源：2026-10-26 使用六列 H2/MySQL 模式执行 revision Service 隔离生成。
- 位置与证据：`custom.db.ValidateDatabaseTable.isModifyColumn/columnBuilder` 原按 `ColumnMeta.nullable()` 比较并构造变更，未对主键不可空约束作独立保护。新增 `isNullable` 将实际主键或根实体声明主键的列按不可空处理，并在注解标为可空时写入 warning。新增 `RootClassSchemaSynchronizationTest` 覆盖仅有主键 nullable 差异不发起 DDL，以及其他元数据变化仍生成 `NOT NULL` 的 DDL。
- 问题现象与触发条件：根实体 nullable 标注与 JDBC 元数据不一致时，原逻辑可生成主键可空变更。现在该差异不会单独触发列修改；如果长度等其他元数据需要变更，目标列仍保持 `NOT NULL`。隔离测试通过拒绝执行的 Statement 记录 SQL；未连接或写入真实数据库。
- 影响与分级依据：主键 DDL 不再因根实体 nullable 标注被降为可空；对不一致标注显式记录 warning，避免静默忽略。测试覆盖 MySQL DDL 渲染和通用主键规则；未对其他真实数据库执行验证。
- 与当前任务的关系：为满足获准离线生成的零结构写入要求，新增默认兼容的程序 API `Context.setRootClassSchemaSynchronizationEnabled(false)`，驱动已启用，实际 H2 重新运行零警告。该开关不修复默认同步路径的主键 DDL 语义，不将警告当作成功验收。
- 建议后续处理：主键约束优先于根实体 nullable 标注；本修复不更改基础实体注解或关闭默认结构同步。若未来扩展列同步语义，继续使用拒绝执行写入的隔离测试验证 SQL。
- 责任与关联：生成器同步能力维护方；根实体注解归属方无需为本修复修改业务模型。
- 更新与关闭记录：2026-10-26 首次登记；2026-10-27 按主键语义保护 nullable、增加隔离 SQL 回归，`RootClassSchemaSynchronizationTest` 2 项及 `DisabledServiceEntryGenerationTest` 57 项通过，问题关闭。

### generator-core-ISSUE-0003 未启用停用配置的业务消费者缺真实再生成编译测试证据

- 发现来源：2026-10-26 用户提出 P3；2026-10-27 在获准范围内继续验证 `vgosoft-application`，不修改其生产源文件、生成配置或 CI。
- 位置与证据：`D:\java\idea_projs7\project-vgosoft\vgosoft-application\src\main\resources\generatorConfig.xml:74-75,120-123` 两表启用 Service/Controller 单元测试且没有 `disabledMethod`。application 的有效依赖为 `mybatis-generator-core:1.8.0-SNAPSHOT`，有效 Maven 插件为 `mybatis-generator-maven-plugin:1.8.0-SNAPSHOT`；插件 POM 对 core 使用 `${project.version}`。`pom.xml` 声明 core 为 optional，因此单看 application 运行时依赖不能替代插件版本核验。
- 版本控制核实：从 `D:\java\idea_projs14\generator\mybatis-generator` 执行 `git rev-parse --show-toplevel` 返回父目录 `D:\java\idea_projs14\generator`，因此“子目录无 .git 即不在版本控制”的判断不成立。现有 `git ls-files` 包含新停用配置/实现/测试以及既有生成器文件；`git status` 显示部分新增文件在暂存区、部分修改未暂存，不能把 Git 索引中的 A/AM 当成已提交快照。本轮不提交、撤销或改动暂存区。
- 改动归属：此前任务已明确 `AbstractUnitTestGenerator.java` 是既有 dirty，未纳入其实施；本轮 `ExampleGenerator.java` 在暂存和未暂存区域均无差异。不能把它们仅因文件名列入本次停用变更；其他工作副本变更仍需提交前逐项归属审阅。
- 同输入再生成：在 application 的 `target\issue-0003-validation` 临时副本中，使用原配置解析/customConfig、两张固定本地 DDL、同一离线元数据适配器，分别以 core `1.7.0-SNAPSHOT` 和 `1.8.0-SNAPSHOT` 生成；不连接数据库，关闭菜单/模块更新，输出只写临时目录。两版各 66 个完整输出项，无新增/删除、12 项内容变化。变化涉及 Controller OpenAPI 描述/模板清理、分类表 Excel 从 Alibaba EasyExcel 迁移到 Fesod、分类 Service 增加字典预取接口与缓存键支持、生成测试头部/导入、Request VO 删除未用导入、权限 SQL 排序号 15→16、Mapper XML 增加显式 NULL 排序及稳定次序。application 配置未声明停用入口，这些差异不属于停用拒绝输出；该版本间对照不能替代同一 1.8 代码在停用功能改动前后的精确源码对照。
- 与现有消费源码对比的解释：早期列出的 10 个源文件差异不是有效的回归结论。离线元数据解析器把未写宽度的 INT/TIMESTAMP 记为 `COLUMN_SIZE=0`，导致 `@Digits` 与 ColumnMeta 尺寸变化；固定 DDL 的 TEXT 与现有实体 MEDIUMTEXT/LONGTEXT 注释不一致；`parent_id` 的字符串默认值保留了引号；Request VO 的 `TableField` 是生成后可清理的未用导入。故这些现有源码差异不能用来替代上面的同输入版本比较。
- 消费编译与测试：隔离 application 副本的主代码及全部测试源 `test-compile` 成功；当前 1.8 输出对应的两个生成 Service Mockito 测试各 26 项通过（合计 52）。生成的两组 Controller 测试已在隔离配置下执行，但均在测试方法前因完整上下文缺少运行期依赖而报错：application 副本缺少 `RoleServiceAdapter<?, SysPermission, SysMenu>`；再把测试放入临时 root 模块副本后，缺少 `IWorkflowProcessorResolver<IUser, ?>`。两组共 22 个测试方法未实际执行，不能记为运行通过。测试上下文强制 H2、未加载远程 profile 配置，Redis 仅指向 `127.0.0.1:1`；不再通过不断添加业务 stub 伪造完整应用上下文。
- 安全边界：当前 core 通过 API 关闭根实体结构同步，拦截记录只有 `SELECT DATABASE()`；旧 core 不具备该 API，触发的两条 `ALTER TABLE` 均被离线工厂拒绝并记录。所有验证均未连接真实业务数据库，菜单/模块更新关闭，application 原工作源文件未修改。临时生成归档和测试依赖仅在 `target\issue-0003-validation`，结束时精确清理。
- 影响与分级依据：中。新能力和 generator-core 本地测试已有证据，application 的同输入再生成、主/测试编译及 Service 测试已补齐；Controller 测试因消费方完整上下文依赖不齐仍缺运行通过证据。不把环境阻塞解释成生成器功能失败或已验收。
- 与当前任务的关系：本轮不重开 revision 问题；跨消费者交付证据作为独立后续项，不通过重录历史基线掩盖 generator-core-ISSUE-0001。
- 建议后续处理：由 application/root 模块维护方提供可复用的隔离 Controller 测试配置或完整测试依赖（H2、RoleServiceAdapter、IWorkflowProcessorResolver 等运行期 Bean 均明确本地化），再执行两组生成 Controller 测试；不得加载真实远程配置。要严格归因停用特性本身，还需从停用功能改动前的 1.8 源码构建 core，并与当前 1.8 对同一配置/DDL 再生成比较。不得触发目标库结构同步、菜单/权限更新或直接覆盖工作副本。
- 责任与关联：生成器维护方与 application/root 消费模块维护方；版本提交及基线来源由仓库负责人确认。
- 更新与关闭记录：2026-10-26 首次登记，中/源码已定位/待处理；2026-10-27 补齐 application 有效版本、core 1.7→1.8 同输入输出比较、主/测试编译和 52 项 Service 测试。Controller 测试 22 项因缺失 root 上下文 bean 未通过，ISSUE 保持部分完成、未关闭。2026-11-07 确认属跨仓库问题：缺失 `RoleServiceAdapter`、`IWorkflowProcessorResolver` 等运行期 Bean 需 application/root 模块维护方提供可复用隔离测试配置，超出生成器仓库范围，本次仅登记不处理。2026-12-25 复核（积压问题处理批次）：project-vgosoft 仍未提供 `RoleServiceAdapter`、`IWorkflowProcessorResolver` 本地化运行期 Bean 与隔离测试配置，跨仓库阻塞维持原判，本仓继续仅登记不处理。

### generator-core-ISSUE-0004 锁查询离线输出基线漂移（Excel 限额拒绝已修复）

- 发现来源：2026-10-26 扩大 Service 生成相关回归范围时发现，原记录包含锁查询基线漂移与 Excel 限额拒绝校验失效两个现象。
- 位置与证据：锁查询项为 `SelectForUpdateGenerationTest.offlineOutputBaseline`（第 85 行），断言「重构前真实输出基线：模型 0，层 3」期望摘要 `e611db88837710b8c92f58ffbe4cdfbf0a07b9abc4312fd94ab1730a9fdd6665`，最近一次记录的实际摘要为 `c7b11865021a59a04bc5e152773ef379210225632722e50e82b73a5b8213c4f7`（2026-10-28，17 项中 1 失败）。Excel 限额项位于 `ExcelImportWorkflowGenerationTest.rejectsEnabledWorkflowWithoutExplicitResourceLimits`；2026-10-29 已修正解析器对缺失限额使用默认值的问题，六项资源限制现要求显式提供并校验，`ExcelImportWorkflowGenerationTest` 全类 11 项通过。未连接数据库。
- 问题现象与触发条件：锁查询离线输出摘要与已记录的历史基线不一致；本轮未重新执行该非主线基线测试。Excel 限额遗漏不再复现；工作流启用时缺任一限额、限额非正或边界不一致均应被拒绝。
- 影响与分级依据：中。剩余问题限于历史离线输出基线漂移，不影响本轮两阶段导入资源限制验收；不得通过改写期望摘要或删除断言通过。
- 与当前任务的关系：Excel 限额校验缺陷与本轮显式两阶段工作流契约紧密相关，已通过解析器修正和 11 项回归覆盖解决；锁查询基线属于独立回归问题，本轮未改动或重验。
- 建议后续处理：独立安排后固定去敏输入与基线版本，核实锁查询摘要不匹配是否与 generator-core-ISSUE-0001 同源；说明真实差异后再决定修复或更新快照，不调整期望值掩盖问题。
- 责任与关联：生成器测试维护方，负责人待指定；锁查询余项仍待处理。
- 更新与关闭记录：2026-10-26 首次登记；2026-10-28 锁查询摘要仍不一致。2026-10-29 修复 Excel 限额解析和校验，`ExcelImportWorkflowGenerationTest` 11 项通过；该 ID 部分解决，锁查询基线余项仍待处理，未关闭。2026-11-07 定位根因：`SelectForUpdateGuardGenerator` 经 `getTargetPackageGen()` 把 guard 类落到 `codegen.dao` 子包（权威规范「codegen 生成区」+ `select-for-update-task.md` 已批准的设计），包名/类名较「重构前基线」漂移；与 ISSUE-0001（CAS/逻辑删除消费配置漂移）不同源。按负责人批准更新 `SelectForUpdateGenerationTest.offlineOutputBaseline` 三个 variant 的层 3 期望摘要为当前输出，问题关闭。

### generator-core-ISSUE-0005 消费方完整输出基线测试存在既有失败（前端产物重复键）

- 发现来源：2026-10-26 import 登记侧审计（`ImportScopeAuditTest`）扩大回归范围时发现；与 import 改动无关。
- 位置与证据：`CasConsumerBaselineTest.capturesCompleteConsumerOutputWithoutExternalWrites`（第 87 行）断言 `digests` 不含重复键失败，实际输出中 `PrivateTableColumnSlots.vue` 作为键出现两次（`assertThat(digests).doesNotContainKey("PrivateTableColumnSlots.vue")`）。改前对照：临时回退本次全部源码到 HEAD 后执行该测试，失败项与数量完全一致（1 项失败），证据 `mybatis-generator-core\target\surefire-reports`。未连接任何数据库。
- 问题现象与触发条件：直接执行 `CasConsumerBaselineTest` 即失败；疑似两个表配置各自生成同名前端片段文件且目标包相同，或同一文件被重复加入输出清单。Java/XML 产物的 import 内容与本失败无关。
- 影响与分级依据：中。属于既有回归的可重复性缺陷，不影响本次 import 交付；不得通过删除断言或改写基线通过。
- 与当前任务的关系：本次 import 改动的回归（`DisabledServiceEntryGenerationTest` 57 项、`SensitiveGenerationTest` 20 项含 1 项既有跳过、`CacheAwareBaseMethodsElementTest` 2 项、`DictPrefetchGenerationTest` 7 项、`ImportScopeAuditTest` 1 项）全部通过；本问题不通过修改断言、重录基线或放宽校验处理。
- 建议后续处理：独立批准后定位 `PrivateTableColumnSlots.vue` 的重复生成来源（表配置或前端元素装配），确认是应去重还是输出路径应区分，说明差异原因后方可调整。
- 责任与关联：生成器测试维护方，负责人待指定；当前任务只登记，不修复、不更新快照、不执行提交。
- 更新与关闭记录：2026-10-26 首次登记，中/已复现/待处理。2026-10-28 当前 CAS fixture 生成命令在生成阶段先因 TIMESTAMP 元数据类型不符合受管契约而失败，未执行到重复文件键断言；此前记录的重复键仍待独立复验。2026-11-07 定位根因：`GeneratedVueFile` 的 `targetPackage` 恒为空、两张管理表同名 `PrivateTableColumnSlots.vue` 的真实区分在 `targetProject` 尾部 modelPath（`sensitivecategory`/`sensitiveword`），测试 digests key 用 `targetPackage+fileName` 把两个不同文件误判为重复。按「输出路径应区分」结论修正测试 key 构造（targetPackage 为空时纳入 targetProject 尾部目录），问题关闭。

### generator-core-ISSUE-0006 CAS 消费者生成 fixture 的 TIMESTAMP 类型与受管契约不匹配

- 发现来源：2026-10-28 为 Sensitive SC05 运行任务书规定的隔离生成器与 Plus 工厂两步回归。
- 位置与证据：`src\test\java\org\mybatis\generator\codegen\mybatis3\CasConsumerBaselineTest.java` 的 `capturesCompleteConsumerOutputWithoutExternalWrites` 在 `generator.generate(...)` 期间失败；Surefire 错误为 `sensitive_category` 的 `created_` 列类型/可写性不受支持：`java.util.Date/TIMESTAMP`。同批 `CasWriteGenerationTest` 的 43 项通过；`GeneratedCasPlusTest` 随后因所需 `target\sc03-final-generated\output\META-INF\vgosoft\write-contracts\sensitive.xml` 未生成，在 Plus 测试入口断言失败。全程使用隔离生成配置和测试元数据，未连接业务数据库。
- 问题现象与触发条件：按已记录命令设置 `sc03.cas=true` 并执行消费者快照生成时，测试元数据解析出的审计时间 Java 类型与受管契约校验允许类型不一致，导致生成中止，无法提供真实生成文件给 Plus 组合测试。尚未证明是 metadata fixture 缺少类型覆盖、消费配置形状变化或契约校验问题。
- 影响与分级依据：中。阻断本次所需的真实生成文件组合回归，但不构成生产运行故障证据；可通过核对测试元数据、消费配置和契约类型规则后确认，且没有数据库副作用。
- 与当前任务的关系：SC05 的共享门禁手工 fixture 回归 152 项通过；真实生成 Plus 组合验收仍未完成。未修改测试、生成器配置或业务生成产物，也未用手工 fixture 替代生成输出。
- 建议后续处理：由生成器维护方核对固定消费配置的 TIMESTAMP Java 类型、离线 `DatabaseMetaData` 替身及 `CasWriteContractValidator` 的审计类型约束；确认唯一正确契约后，修复隔离 fixture 或实现并重新运行两步测试。不得放宽校验以掩盖不兼容，也不得连接业务数据库或覆盖 Sensitive 工作副本。
- 责任与关联：生成器测试/契约维护方；关联 Sensitive SC05/SC03 当前隔离验证。
- 更新与关闭记录：2026-10-28 首次登记，低/已复现/待处理。2026-10-29 完整运行 `SensitiveGenerationTest` 再次复现两项模板渲染错误；同批 5 项 Sensitive 写支持矩阵方法通过。未修改测试加载器或模板，本问题仍待单独处理。2026-11-07 定位根因：`CasConsumerBaselineTest.capturesCompleteConsumerOutputWithoutExternalWrites` 解析配置后遗漏真实 Maven 入口（`MyBatisGeneratorMojo`）本会调用的 `parser.customConfig(config)`，故 `useJSR310Types` 未生效、TIMESTAMP→`java.util.Date`，与父类 `AbstractPersistenceObjectEntity` 的 `LocalDateTime` 契约不符。修复为补 `customConfig` 调用（与真实生成链一致），同步调整 targetRuntime 断言；`sc03.cas=true` 与默认场景均通过，问题关闭。

### generator-core-ISSUE-0007 SensitiveGenerationTest 的 FreeMarker include 缺少模板加载器

- 发现来源：2026-10-28 执行 SC05 隔离生成器回归时，附带的 `SensitiveGenerationTest` 两项模板渲染用例失败。
- 位置与证据：`src\test\java\org\mybatis\generator\codegen\mybatis3\SensitiveGenerationTest.java` 的 `render`（第 662 行）创建包含 `sensitive-types` 的 FreeMarker `Template`；模板包含 `vue_module_type_imports.ts.ftl`，当前测试配置未能解析该 include。Surefire 中 `rendersEscapedFrontendMappingAndKeepsUnconfiguredTemplateBytes` 与 `offlineOutputBaseline` 均报 `TemplateNotFoundException`，提示 `template_loader` 未设置。
- 问题现象与触发条件：运行该测试类的相应模板用例时，模板处理遇到 include 即失败；本轮未修改模板、测试或生成配置。
- 影响与分级依据：低。仅确认测试辅助渲染路径无法完成，未发现生产生成或运行故障证据；问题可通过补齐测试模板加载配置并复验确认。
- 与当前任务的关系：该类的失败不解释 CAS Consumer 的 TIMESTAMP 契约错误，也不是形成 SC05 Plus fixture 的单独替代路径；按非主线只登记，不处理。
- 建议后续处理：由生成器测试维护方核对 include 所需的 classpath/file template loader，并以测试资源验证两项用例；不删除 include 断言或降低输出基线校验。
- 责任与关联：生成器测试维护方；无当前 Sensitive 业务实现依赖。
- 更新与关闭记录：2026-10-28 首次登记，低/已复现/待处理；本轮不修复。2026-11-07 定位根因：`render` 创建 FreeMarker `Configuration` 后未设 template loader，模板内 `#include "vue_module_type_imports.ts.ftl"` 无法解析。修复为设置 `ClassTemplateLoader(getClass(), "/templates/vue3")`，两项模板用例（`rendersEscapedFrontendMappingAndKeepsUnconfiguredTemplateBytes`、`offlineOutputBaseline` 层 2）恢复，问题关闭。

### generator-core-ISSUE-0008 根实体结构同步 DDL 失败仅告警且生成继续

- 发现来源：2026-10-29 检查 `ValidateDatabaseTable.executeUpdate()` 的异常处理与 Maven Mojo warning 处理，并运行既有隔离回归。
- 位置与证据：`mybatis-generator-core/src/main/java/org/mybatis/generator/custom/db/ValidateDatabaseTable.java` 捕获 DDL 执行的 `SQLException` 后仅加入 warning；`mybatis-generator-core/src/main/java/org/mybatis/generator/config/Context.java` 随后继续正常生成；`mybatis-generator-maven-plugin/src/main/java/org/mybatis/generator/maven/MyBatisGeneratorMojo.java` 将 warning 逐条记录为 WARN。`RootClassSchemaSynchronizationTest.keepsPrimaryKeyNotNullWhenAnotherMetadataChangeRequiresModify` 以拒绝 DDL 的 Statement 替身确认错误被记录，生成调用未因该异常终止。未连接真实数据库。
- 问题现象与触发条件：当根实体结构同步生成的 DDL 执行失败时，异常不会向生成入口传播；本次内存内省列也不会按失败操作更新，但后续生成仍可使用原内省元数据继续输出。Maven warning 不会单独使 Mojo 失败。
- 影响与分级依据：中。特定 DDL/权限/方言失败会使数据库结构与生成物契约不一致；通过检查 warning 和复核实际 schema 可规避，未证明发生过真实数据库数据损坏。
- 与当前任务的关系：结构同步的失败语义已纳入当前任务书及权威/配置说明；受控消费者生成后必须审阅全部结构同步 warning。当前仅获准检查和说明该行为，不改变生成失败契约。
- 后续处理：已实现可配置 `rootClassSchemaSynchronizationFailFast`；省略或 `false` 保持原 warning 后继续，`true` 时传播 `SQLException` 并阻止后续文件写盘。需补充 Maven Mojo 退出契约和真实数据库拒绝验收。
- 责任与关联：`mybatis-generator-core` 结构同步能力维护方；关联[根实体结构同步检查任务书](task/root-class-schema-sync-task.md)。
- 更新与关闭记录：2026-10-29 首次登记，中/已复现/待处理；2026-11-07 曾确认保持登记、不实现；2026-12-24 用户批准本次处理并实现 context 可配置 fail-fast，进入验证阶段。

### generator-core-ISSUE-0009 vgosoft-tool:7.0.0 的 VArrayUtil.merge 受检异常导致生成器无法全量编译

- 发现来源：2026-11-07 执行审计字段自动填充任务书 T08（生成器清理 getter 回退）时，`clean compile` 全量重编暴露。
- 位置与证据：`vgosoft-tool:7.0.0-SNAPSHOT` 的 `com.vgosoft.tool.core.VArrayUtil.merge(Collection, Collection, boolean)` 签名为 `throws InvocationTargetException, IllegalAccessException`（basic 已提交代码，本地 jar `vgosoft-tool-7.0.0-SNAPSHOT.jar` 为 2026-11-05 install）。生成器 `TableConfiguration.calculateReusableElementsConfiguration` 的五处调用位于当前源码 L577、L598、L603、L620、L631；直接调用由方法声明传播，lambda 内调用在各自位置转换为带中文上下文的 `IllegalStateException`，方法入口 `reprocessConfiguration`（L429-L430）统一包装传播出的受检异常。此前 `mvn clean compile` 因未处理受检异常失败。
- 问题现象与触发条件：全量重编（`clean compile`）即失败；`vgosoft-tool` 5.3.0/6.0.0 的 `merge` 无受检异常，7.0.0 起新增。生成器 dependencyManagement 未锁定 `vgosoft-tool` 版本，传递解析到 7.0.0-SNAPSHOT 后触发。
- 影响与分级依据：中。原问题阻塞生成器全量编译与后续 T12 回归；`merge` 反射异常在配置合并路径被转为运行时失败信号，不会静默跳过合并或形成成功输出。
- 与当前任务的关系：2026-11-07 需求负责人明确批准将 `TableConfiguration` 兼容修复纳入 T08，选择生成器适配受检异常契约，不调整 `vgosoft-tool` 依赖版本。修复覆盖全部五处调用，并随 T08 代码提交 `c1c0a318` 落地。
- 建议后续处理：无需后续处理。若 `VArrayUtil.merge` 的异常签名再次变化，按编译器诊断更新调用边界和上下文错误信息。
- 责任与关联：生成器维护方；关联 basic `vgosoft-tool` 模块。
- 更新与关闭记录：2026-11-07 首次登记，中/已复现/待处理；同日需求负责人批准纳入 T08，Copilot 独立检查五处调用与异常包装并确认通过；使用 JDK 17 执行 T08 `clean test`，`AuditFieldInitGenerationTest` 3 项通过且生成器模块完整编译通过，问题关闭。异常分支未通过故障注入做运行期复现，关闭依据为编译器契约验证与调用边界源码复核。

### generator-core-ISSUE-0010 `generateController` 缺少按接口简称排除 `@PreAuthorize` 的配置

- 发现来源：用户于 2026-11-12 提出，在生成器的 `generateController` 中增加 property 配置，按逗号分隔的接口简称（生成方法名）指定不生成权限过滤注解。
- 位置与证据：`mybatis-generator-core\src\main\java\org\mybatis\generator\config\xml\MyBatisGeneratorConfigurationParser.java:2461-2490` 解析 `generateController` 并处理通用 property；`mybatis-generator-core\src\main\java\org\mybatis\generator\codegen\mybatis3\controller\AbstractControllerElementGenerator.java:271-285` 的 `addSecurityPreAuthorize` 在启用 Spring Security 时按调用方提供的方法前缀生成 `@PreAuthorize("@uss.hasPermission(...)")`，当前没有按接口名称排除注解的配置。
- 问题现象与触发条件：启用 `integrateSpringSecurity` 时，调用 `addSecurityPreAuthorize` 的生成接口都会按既有规则添加权限注解；目前不能通过 `generateController` property 按“Controller 可生成接口清单”中的简称选择性省略该注解。
- 影响与分级依据：中。缺少按接口粒度配置权限注解的能力，消费者无法通过生成配置表达指定接口不使用该权限过滤；该配置会影响生成路由上的授权过滤边界，实际宿主访问策略仍须单独评估，因此登记为后续需求，不作为已确认的安全漏洞。
- 与当前任务的关系：本次只将用户提出的能力需求登记到台账，不修改解析器、DTD、Controller 生成逻辑或接口清单。
- 建议后续处理：在 `generateController` 下增加 property，值为逗号分隔的 Controller 生成方法简称；生成时将其与接口清单中的简称一致匹配，对命中接口省略 `@PreAuthorize`，未命中接口继续保持现有行为。后续实施时同步评估 DTD/property 解析、生成配置指南、权限 key 清单及覆盖默认行为的生成回归。
- 责任与关联：`mybatis-generator-core` 配置解析及 Controller 生成能力维护方；需求来源为用户，本次未获授权实施功能。
- 更新与关闭记录：2026-11-12 首次登记，中/源码已定位/待处理；当前仅记录需求，未实现或验证该能力。2026-11-20 按确认方案落地：接口权限改为默认不生成，`generateController` 新增 `apiPermissions` property 白名单（`all` 全量、逗号前缀、`relation` 保留值、动态 code 精确匹配），注解与权限 SQL 同生同灭；`PreAuthorize` import 按实际注解存在性引入；见[接口权限白名单任务书](task/api-permission-whitelist-task.md)，问题关闭。

### generator-core-ISSUE-0011 全量测试中既有基线漂移与 Excel 导入夹具失败

- 发现来源：2026-11-15 VgoTable 查询表单 W2（生成器组合条件）收尾时执行 `mvn -pl mybatis-generator-core test` 全量回归。
- 位置与证据：首次全量 679 项中 8 项失败；加入查询元数据兼容回归后复跑为 681 项中 8 项失败、5 项跳过：`CasWriteGenerationTest.retainsCompleteVersionedRawBaseline`（原始输出与 CAS 基线差异）、`SensitiveGenerationTest.offlineOutputBaseline`（场景 0 层 0 模型输出摘要不符）、`ImportScopeAuditTest.keepsEveryGeneratedImportReferencedWithoutGlobalFallback`（`SensitiveWordExcelVo.java` 存在未使用 import `com.vgosoft.core.annotation.Dict`/`DictEnum`）、`ExcelImportWorkflowGenerationTest` 1 失败 4 错误（`keepsOnlyExplicitWorkflowImportForSensitiveTables` 断言缺 `import/preview`、`import/confirm`；4 项报 `Sensitive word legacy Excel VO configuration was not found`）。对照证据：用 `git stash` 暂存 W2 改动后单独重跑这 4 个测试类，失败项与数量完全一致（77 项中 4 失败 4 错误）；本轮新增的 `ViewMetaAnnotationPluginTest` 与其他组合条件定向测试共 28 项全部通过。
- 问题现象与触发条件：直接执行上述测试类即失败；输出基线/导入审计/Excel 夹具的期望与当前生成输出不一致，非本次 queryColumn 组合条件改动引入。
- 影响与分级依据：中。属于既有回归漂移或夹具配置缺陷；不阻塞 W2 交付，但全量回归无法整体通过。生成 Example 新增的 `andBoundCondition`/`andLiteralLike`/`andTokenLike` 方法会使既有输出基线进一步漂移，后续修复基线时应一并重录。
- 与当前任务的关系：W2 组合条件及普通查询兼容定向测试 28 项全部通过；全量失败集中在既有 CAS/Sensitive 基线与 Excel 导入 fixture 路径。本轮不重录基线、不改断言、不修复 Excel 夹具。
- 建议后续处理：独立排查各基线漂移来源（可能是工作区其他未提交改动或上游未同步的生成逻辑变更）与 `SensitiveWordExcelVo` 无效 import、legacy Excel VO 夹具缺失配置；说明真实差异后再决定修复生成逻辑或更新快照。
- 责任与关联：`mybatis-generator-core` 测试维护方；关联 CAS/敏感信息/Excel 导入工作流相关生成能力。

### generator-core-ISSUE-0012 pageNavigator 默认值演进后测试断言未同步

- 发现来源：2026-11-16 执行[表单 Markdown 字段支持任务书](task/markdown-form-field-task.md) 回归时，`VueUiConventionAuditTest` 7 项中 1 项失败，与 markdown 改动无关。
- 位置与证据：`VueUiConventionAuditTest.pageNavigatorGeneratesMatchingEditAndDetailAnchorsWithComponentDefaults`（第 99 行起）断言 `width: 220`、`zIndex: 60`；当前 `PageNavigatorConfiguration` 默认值为 `width = 150`、`zIndex = 120`（源码第 28、44 行），生成产物输出 `width: 150`、`zIndex: 120`。断言期望落后于默认值演进，非生成缺陷。
- 问题现象与触发条件：直接执行该测试即失败；打印页/重复列等相邻断言不受影响。
- 影响与分级依据：低。属测试基线漂移，不影响生成行为；不得通过回退默认值掩盖，应将断言更新为当前既定默认（width 150、zIndex 120）并说明演进原因。
- 与当前任务的关系：markdown 字段相关两项定向测试（`markdownFieldEmitsMarkdownComponentInGeneratedVo`、`markdownFieldRejectedOnPrintPages`）均通过；本问题只登记，不改断言。
- 建议后续处理：把该用例的默认属性断言更新为 width 150 / zIndex 120，并与 pageNavigator 任务书 §4 中「edge 默认 8、滚动容器外预留」等后续演进记录对齐。
- 责任与关联：`mybatis-generator-core` 测试维护方；关联[页面导航器生成任务书](task/page-navigator-generation-task.md)。
- 更新与关闭记录：2026-11-16 首次登记，低/已复现/待处理；本轮只登记，不修改断言或默认值。2026-12-01 在 [vgoForm 描述列表展示模式任务书](D:\vscode\tmri-ui4\packages\framework\docs\task\vgo-form-descriptions-display-mode-task.md) 回归中再次复现（17 项中仅此 1 项失败，新增 displayMode 用例 3 项通过），状态不变。2026-12-02 用户确认默认宽度统一为 180，断言对齐生成器当前默认 `width: 180`、`zIndex: 120`，`VueUiConventionAuditTest` 全部通过，关闭。
- 根因与修复（2026-11-15 关闭）：8 项失败分三类。①基线漂移（2 项）：已提交的 query-condition 组合条件特性将 Example 的 `andXxxAnyCondition` 改为 `andXxxRegexp`、实体 `anyWhereCondition` 描述由「任意过滤条件」改为「受限条件表达式…」、Controller `andAnyCondition` 改为 `andRegexp`/`andTrustedCondition` 并引入 `parseCondition`/`parseFilterMap` 列白名单，属合法变更，按批准方案重录 `consumer-current-v1-parser-baseline.zip`（16 个文件逐项核对均属上述变更）与 `SensitiveGenerationTest.offlineOutputBaseline` 四个场景×三层摘要（实体层与 TS 层变化，服务实现层不变）。②Excel 夹具（6 项）：`ExcelImportWorkflowGenerationTest` 与 `ImportScopeAuditTest` 通过 `consumerXml` 读取漂移的实时消费配置（`sensitive_word` 的 `excelVo` 由 `generate="false"` 改为 `generate="true" includeFields="…"`），改为固定快照 `consumerSnapshotXml` 消除配置漂移。③孤儿 import（生成逻辑缺陷）：`VoExcelGenerator` 经 `buildOverrideColumn` 为派生转换字段（如 `categoryText`/`strategyText`）登记 `@Dict`/`@DictEnum` 导入后，字段又被 `exportIncludeFields` 过滤掉，遗留孤儿 import；修复为仅在 include 过滤下构建会被导出的转换属性。全量复跑 684 项 0 失败 5 跳过通过。
- 后续约束：`DisabledServiceEntryGenerationTest` 与 `VueUiConventionAuditTest` 仍通过 `consumerXml` 读取实时消费配置，当前不失败但存在后续漂移风险，宜在后续统一固定到快照；`VoExcelGenerator` 孤儿 import 修复的确定性回归建议由既有 `ImportScopeAuditTest`（revision 场景含 `excelVo` 路径）覆盖，若消费配置再次关闭 `excelVo` 需另立固定夹具。
- 更新与关闭记录：2026-11-15 首次登记，中/已复现/待处理；同日全量复跑 681 项，8 项失败仍为原失败集合，新增兼容测试及组合条件定向测试 28 项全部通过。2026-11-15 定位根因并按批准方案修复：重录 CAS 原始输出基线、更新敏感离线基线摘要、将 Excel/Import 审计夹具固定到快照配置、修复 `VoExcelGenerator` 孤儿 import；全量 684 项 0 失败 5 跳过通过，问题关闭。

### generator-core-ISSUE-0013 Service Impl 输出演进导致 CAS 基线 3 个 Impl 文件与两个哈希基线的服务实现层漂移

- 发现来源：2026-11-20 执行[接口权限白名单任务书](task/api-permission-whitelist-task.md) 全量回归时，`mvn -o -pl mybatis-generator-core test` 722 项中 4 项失败，其中 3 项与本任务无关。
- 位置与证据：`CasWriteGenerationTest.retainsCompleteVersionedRawBaseline` 差异仅剩 `AbstractSensitiveCategoryImpl.java`、`AbstractSensitiveRuleRevisionImpl.java`、`AbstractSensitiveWordImpl.java` 三个 Service Impl 文件（权限 SQL 差异已按本任务批准的权限显示名方案对齐基线后消除）；`SelectForUpdateGenerationTest.offlineOutputBaseline` 场景 0 层 2（Service Impl）摘要不符；`SensitiveGenerationTest.offlineOutputBaseline` 场景 0 层 1（Service Impl）摘要不符。
- 问题现象与触发条件：直接执行上述测试即失败。差异内容为 Service Impl 输出演进：写操作异常由 `throw new VgoException(ServiceCodeEnum.FAIL.code(), e.getMessage())` 变为 `throw new VgoException(e.getMessage(), e).setCode(...)`（已合入提交 `5c98f5e9 fix(generator): 保留服务写操作异常原因链`，2026-11-19）、`Example` 包迁至 `entity.example.*` 子包、生成文件头注释更新。三个失败用例的 Service Impl 生成路径与本任务（Controller 接口权限白名单）无交集，且两个哈希用例的夹具 `generateController="false"`，可确证为既有漂移。
- 影响与分级依据：中。属既有基线/摘要漂移，不影响生成行为；但全量回归无法整体通过，且 CAS 基线 zip 与哈希摘要的更新均须先说明真实差异并经负责人确认（参照 generator-core-ISSUE-0004 关闭先例），本次未获授权，只登记不重录。
- 与当前任务的关系：本任务在 `CasWriteGenerationTest.parse` 注入 `apiPermissions=all` 保持 CAS 夹具的历史全量权限输出语义，并按批准的权限显示名方案对齐了基线 zip 中两个 `data-permission-*.sql` 条目；剩余 3 个 Impl 差异与上述两个哈希用例失败均属本项漂移。`retainsAllDisabledOutputsAndLimitsOptInDiff` 与本任务相关用例全部通过。
- 建议后续处理：独立核对三个 Impl 差异是否全部为 `5c98f5e9` 与 example 子包迁移/文件头演进的合法输出；确认后按批准范围重录 `consumer-current-v1-parser-baseline.zip` 对应 3 个条目及两个哈希基线的 Service Impl 层摘要，不回退生成逻辑掩盖。
- 责任与关联：`mybatis-generator-core` 测试维护方；与 generator-core-ISSUE-0001（消费配置漂移）不同源，与 generator-core-ISSUE-0004（锁查询基线历史漂移）同测试。
- 更新与关闭记录：2026-11-20 首次登记，中/已复现并归因/待处理；本轮只登记，不修改基线与断言。2026-11-24 复核（权限树表级模块层任务定向回归）：`SensitiveGenerationTest.offlineOutputBaseline` 失败点前移至场景 0 层 0（实体层，期望 `62b90762` 实得 `e7a14aa3`），经 stash A/B 对照确认与本任务改动无关，属上游提交引入的既有漂移继续扩大；重录仍需负责人授权，本轮只登记。2026-12-25 处理并关闭：git worktree 双锚点核对——`SelectForUpdateGenerationTest` 锚点 a440c26f（11-07）worktree 复跑 15 格摘要与期望数组逐位一致，`SensitiveGenerationTest` 锚点 90cab882（11-20）抽查一致；逐层 diff 清单：`SelectForUpdate` 层0/层3/层4 无变化，层1 仅 +saveBatch 签名、层2 +saveBatch 方法体及 import + `VgoException(code,msg)`→`VgoException(msg,e).setCode(code)`（归因 a1078e77 save-batch 端点、5c98f5e9 异常原因链），`Sensitive` 层2 TS 无变化，层0 单行 `isHideIds`→`hideIds`（75536c11），层1 纯新增 saveBatch 及 import（a1078e77）；无不明差异。经负责人批准按 HEAD 实际输出重录两哈希基线共 14 格（SelectForUpdate 6、Sensitive 8），两测试 39 项通过。`CasWriteGenerationTest`（含 `consumer-current-v1-parser-baseline.zip` 3 个 Impl 差异）已随 90cab882 G02 删除，该部分失效无需重录。

### generator-core-ISSUE-0014 消费配置精简重构触发 consumerXml 夹具漂移

- 发现来源：2026-11-20 敏感词精简重构（sensitive-simplification-task）G01 全量回归时，`DisabledServiceEntryGenerationTest` 56 项错误、`ImportScopeAuditTest` 1 项错误。
- 位置与证据：`DisabledServiceEntryGenerationTest.configuration` 与 `managedMigrationConfiguration` 通过 `CasConsumerBaselineTest.consumerXml` 读取实时消费配置，依赖已被精简基线删除的 `sensitive_rule_revision` 表；`StringIndexOutOfBounds` 由 `indexOf` 返回 -1 触发。
- 处理（已修复）：按 generator-core-ISSUE-0012 关闭先例将两处固定到已提交快照 `consumerSnapshotXml`，57+1 项全部通过；`VueUiConventionAuditTest` 保留 `consumerXml` 实时审计语义不动（其唯一失败 `pageNavigatorGeneratesMatchingEditAndDetailAnchorsWithComponentDefaults` 为干净树遗留，已见 width/zIndex 条目）。
- 遗留未决：`SelectForUpdateGenerationTest.offlineOutputBaseline`、`CasWriteGenerationTest.retainsCompleteVersionedRawBaseline` 在干净树上同样失败，属 generator-core-ISSUE-0013 已登记的既有基线漂移，重录需负责人授权；后者属 G02 删除范围。
- 更新与关闭记录：2026-11-20 首次登记并同日修复夹具漂移部分，低/已修复。2026-12-25 遗留项随 ISSUE-0013 经负责人批准重录两哈希基线而终结，`CasWriteGenerationTest` 相关引用已随 G02 删除失效。

### generator-core-ISSUE-0015 数据库列无默认值时生成 `this.field = ;` 空初始化表达式

- 发现来源：2026-11-20 敏感词精简重构 S03 受控再生成时，`SensitiveCategory.java` 与 `SensitiveCategoryCreateVo.java` 出现 `this.sort = ;` 非法表达式导致模块编译失败。
- 位置与证据：`AbstractJavaGenerator.addInitialization(...)` 依据数据库列 `defaultValue` 生成字段初始化代码；当列无默认值（`sort_` 经 `ValidateDatabaseTable` 按根实体 `@ColumnMeta` 规范回写为 `INT DEFAULT NULL`，`defaultValue` 取到空串）时输出 `this.sort = ;`。
- 问题现象与触发条件：实体字段存在对应列但数据库默认值为空时必现；本次由 `sensitive_category.sort_` 触发，根实体 `AbstractPersistenceLockSortableEntity.sort` 的 `@ColumnMeta` 规范即为可空无默认。
- 影响与分级依据：中。生成产物含非法 Java 表达式，下游模块编译直接失败；当前已通过将消费 schema 与 `@ColumnMeta` 规范对齐（`sort_ INT NULL COMMENT '排序'`）消除触发条件，但生成逻辑缺陷仍在，其他无默认列可再触发。
- 建议后续处理：`addInitialization` 在 `defaultValue` 为空/空白时应跳过生成赋值语句（或回退 Java 初始化值），并补一条无默认值列的定向测试。
- 责任与关联：`mybatis-generator-core` 生成逻辑维护方；与敏感词精简重构 S03 相关联但不阻塞（已绕过）。
- 更新与关闭记录：2026-11-20 首次登记，中/已复现/待处理；本轮只登记，不改生成逻辑。2026-12-25 处理并关闭：`AbstractJavaGenerator.addInitialization` 在 `defaultValue` 为空/空白（`VStringUtil.stringHasValue` 判空）时跳过生成赋值语句，不再输出 `this.field = ;` 或 `this.field = ""`；`AuditFieldInitGenerationTest.fixture()` 支持追加列并新增空串/纯空白默认值两用例，类内 4 项通过。

### generator-core-ISSUE-0016 RequestVo 字段命名 `isHideIds` 与 JSON 属性名不一致

- 发现来源：2026-11-22 隐藏列表任务联调：前端 `listPost` 注入 `isHideIds:true` 后端收到 false（三仓共 118 个 RequestVo 命中：vgosoft-basic 71、tmri_v4 31、project-vgosoft 16）。
- 位置与证据：生成器为 RequestVo 产出 `private boolean isHideIds;`（`@Data`）；Lombok 对 `is` 前缀布尔字段生成 `isHideIds()`/`setHideIds`，Jackson 按 setter 名绑定 JSON 属性 `hideIds`，发送 `isHideIds` 落为默认值。对照：`ignoreDeleteFlag`/`ignorePermissionAnnotation` 生成时即不带 `is` 前缀（字段/setter/JSON 三名一致）——`isHideIds` 是生成器命名不一致点。
- 问题现象与触发条件：凡按 Java 字段名发 `isHideIds` 的调用方静默失效；本次已由前端改发 `hideIds` 规避，但后端契约与生成 TS 类型名（`isHideIds?: boolean`）和 Java 字段名不一致的风险仍在。
- 影响与分级依据：低。已有前端规避方案；属命名一致性缺陷，后续新调用方可能再踩。
- 建议后续处理：生成器把字段命名改为 `hideIds`（`isHideIds()`/`setHideIds`/JSON `hideIds` 三名一致，Java 侧 `requestVo.isHideIds()` 调用不变）；同时修正生成的 TS 类型字段名。评估存量生成产物再生成成本后由生成器维护方定。
- 与当前任务的关系：与隐藏列表主线相关但已有前端规避；按"不改生成逻辑"仅登记。
- 处理（已修复，2026-11-22）：负责人批准后实施。`AbstractJavaGenerator.getIsHideIds` 更名 `getHideIds` 并改产出 `private boolean hideIds`（`BaseRecordGenerator`/`VoModelGenerator`/`VoRequestGenerator` 三个注入点同步改名；`JavaControllerGenerator` 的 `isHideIds()` getter 调用不变，因 Lombok 对 `hideIds` 字段生成同名 getter/setter，JSON 绑定属性仍为 `hideIds`，生成契约不变）。`sys_per_filter_out_bin` 受控再生成实证：RequestVo 产出 `private boolean hideIds`、TS 类型产出 `hideIds?: boolean`。配套新增 `IsPrefixedBooleanColumnValidator` 在表初始化阶段禁止 `is` 前缀布尔属性生成；数据库命名规范禁令见 `vgosoft-core-db` `database-authoritative-spec.md` §2.2 第 3 条。存量其余模块产物将在各自下次再生成时获得新字段名，接线契约（访问器名/JSON 属性名 `hideIds`）前后一致，无需强制全量再生成。
- 更新与关闭记录：2026-11-22 首次登记，低/源码已定位/待处理；同日负责人批准后修复并回归（定向生成测试 26 项通过），关闭。

### generator-core-ISSUE-0017 enumList 校验规则误取 pattern 配置值

- 发现来源：2026-11 验证器配置生成完善任务中核对 `VueFormItemRuleDesc` 各规则分支时发现。
- 位置与证据：`VueFormItemRuleDesc.toAnnotation()` ENUM 分支取 `enumListConfigs.get(0).getPattern()` 赋给 `enumList`（应为 `getEnumList()`）。配置 `enumList` 而未配 `pattern` 时枚举校验输出空值；两者都配时会错误透传 pattern 文本。
- 问题现象与触发条件：validator 元素配置 `enumList` 属性时，生成的 `@VueFormItemRule(enumList=...)` 取不到配置值，枚举校验不生效或值错误。
- 影响与分级依据：中。配置可达且输出确定错误，但 enumList 属低频配置项，影响面有限。
- 与当前任务的关系：与本轮 validator 属性扩展无关，属既有缺陷；本轮只登记，不改该分支取值（改动需负责人确认是否与历史产物兼容）。
- 建议后续处理：将 `getPattern()` 更正为 `getEnumList()`，并核对既有生成产物中 enumList 规则的实际输出后决定是否回归重录。
- 责任与关联：`mybatis-generator-core` 生成逻辑维护方；关联 validator 规则生成链路。
- 更新与关闭记录：2026-11 首次登记，中/源码已定位/待处理；本轮只登记，不改生成逻辑。2026-12-25 处理并关闭：`VueFormItemRuleDesc.java:269` ENUM 分支 `enumListConfigs.get(0).getPattern()` 更正为 `getEnumList()`；`VueFormItemRuleDescTest` 新增 enumList 取值与 pattern 不透传两断言，类内 15 项通过。既有生成产物若曾错误透传 pattern，下次全量再生成时随之纠正。

### generator-core-ISSUE-0018 ValidatorPlugin.addDecimalMax 空实现死方法

- 发现来源：2026-11 验证器配置生成完善任务中改造 `ValidatorPlugin` 时发现。
- 位置与证据：`ValidatorPlugin.addDecimalMax(...)` 方法体仅声明 `shortName` 变量后返回，无任何注解输出，且无任何调用方。
- 影响与分级依据：低。死代码不影响生成行为，仅增加阅读噪声。
- 建议后续处理：删除该空方法，或按本轮 `DecimalMin/DecimalMax` 接入模式补全实现；删除前确认无反射/插件调用方。
- 责任与关联：`mybatis-generator-core` 生成逻辑维护方。
- 更新与关闭记录：2026-11 首次登记，低/已定位/待处理；本轮只登记，不删除。2026-12-25 处理并关闭：确认无任何调用方后删除 `ValidatorPlugin.addDecimalMax` 私有空方法（min/max→`@DecimalMin`/`@DecimalMax` 已在 `addConfiguredValidate` L400-417 实现，无功能缺口）；编译通过。

### generator-core-ISSUE-0019 VueUiConventionAuditTest 的 pageNavigator 默认值断言与源码漂移

- 发现来源：2026-11-26，htmlMarkDownDescriptor 改造收尾运行 `VueUiConventionAuditTest` 时观察到。
- 位置与证据：`VueUiConventionAuditTest.pageNavigatorGeneratesMatchingEditAndDetailAnchorsWithComponentDefaults`（约 L89-106）断言默认 `width: 220`、`zIndex: 60`；`PageNavigatorConfiguration` 源码现值为 `width = 150`、`zIndex = 120`，用例稳定失败。
- 问题现象与触发条件：运行该类时该用例失败，断言缺省导航面板宽度/层级与生成产物不一致；其余 11 个用例（含本次新增 3 个 htmlMarkDownDescriptor 用例）通过。
- 影响与分级依据：低。仅测试期望值与源码默认值漂移，生成行为本身符合 `PageNavigatorConfiguration` 定义。
- 与当前任务的关系：与 htmlMarkDownDescriptor/默认上传兜底改造无关，属既有漂移；按规范只登记，不擅自改测试期望或源码默认值（涉及默认产物口径，需负责人确认期望值方向）。
- 建议后续处理：与负责人确认缺省值口径后同步两侧（测试期望或 `PageNavigatorConfiguration` 默认值）；该用例同文件中 `pageNavigatorMapsConfiguredComponentProperties` 因显式传 width=300/zIndex=80 不受影响。
- 责任与关联：`mybatis-generator-core` 页面导航生成与测试维护方；关联 commit ca9ebb08「增强锁查询与页面导航生成」引入的默认值调整。
- 更新与关闭记录：2026-11-26 首次登记，低 / 源码已定位 / 待处理；未修改相关代码与测试。2026-12-02 用户确认默认宽度统一为 180：`PageNavigatorConfiguration.width` 与 Framework `VgoPageNav` 默认值改为 180，断言对齐 `width: 180`、`zIndex: 120`，`VueUiConventionAuditTest` 全部通过，关闭（与 ISSUE-0012 同源）。

### generator-core-ISSUE-0020 条件删除事件预读集合与实际删除集合的并发一致性待确认

- 发现来源：2026-11-27 主子表动态关系任务 W04 的删除事务边界评审。
- 位置与证据：`DeleteByExampleElement.java:43-68` 和 `DeleteByColumnElement.java:55-66` 生成先预读、再按条件删除并比较影响行数的流程；生成器权威说明 §2.1.3 已说明数量相等不证明记录集合相同。
- 问题现象与触发条件：若数据库隔离和并发写入允许预读后的匹配记录发生等数量替换，事件可能针对预读集合，而实际删除另一集合；行数检查无法识别。尚未进行并发复现，实际数据库隔离、锁及业务写入路径待核实。
- 影响与分级依据：中。启用删除事件或关联级联且发生上述并发变化时，可能导致关联处理或源状态与删除记录不一致；对相关写操作实施可靠串行可规避，是否已有此保障尚未确认。
- 与当前任务的关系：需求负责人确认 W04 按业务串行前提验收，强并发方案另行评估；现有隔离事务测试未覆盖该场景，本轮不扩展并发机制。
- 建议后续处理：核对目标数据库隔离和全部相关写入口，在明确业务一致性要求后评估锁定记录、约束或串行化方案，并以真实生成方法及目标数据库并发测试验证事件集合与删除集合一致。
- 责任与关联：生成器维护方与消费业务维护方，负责人待指定；关联[主子表动态关系任务书 W04](D:\vscode\tmri-ui4\docs\task\master-detail-dynamic-relation-task.md)。
- 更新与关闭记录：2026-11-27 首次登记，中 / 源码已定位 / 待确认；仅记录风险，未复现或修复。2026-12-24 修复：启用 `enableSelectForUpdate=true` 时，`deleteByPrimaryKey`、`deleteByExample`、按列删除和 `saveBatch` 删除预读统一使用锁定查询先锁后删；按列删除由列条件构造 Example 后调用 `selectByExampleForUpdate`。`DeleteTransactionGenerationTest` 定向回归通过，关闭当前未执行真实数据库并发复现的实现缺口；跨数据库隔离级别、锁竞争、超时与重试仍需宿主独立复核。

### generator-core-ISSUE-0021 全量测试中 SaveBatch 与无版本逻辑删除用例既有失败

- 发现来源：2026-11-30 页面导航 includeElements 扩展任务收尾全量回归（[任务书 §6](task/page-navigator-generation-task.md#6-导航元素扩展为-includeelements2026-11-30)）。
- 位置与证据：`SaveBatchGenerationTest.emitsSaveBatchPermissionOnlyWhenWhitelisted`（第 126 行）断言期望某集合不含 `SensitiveCategoryExample.java` 等生成文件但实际包含；`LogicalDeleteGenerationTest.supportsNonVersionedTables` 两个参数化用例在 `VueFormLayoutValidator.validate` 报 `elementRequired 引用了不存在的列名：version_`（无版本表仍注入 `version_` 必填列）。`git stash` 暂存本轮改动后在干净树复跑，失败与错误完全一致。
- 问题现象与触发条件：运行 `mvn -pl mybatis-generator-core test` 必现；全量 722 项中 4 失败 2 错误，其余 2 项为已登记 ISSUE-0012、ISSUE-0013。
- 影响与分级依据：低。仅影响回归信号；后者可能反映无版本表的必填列注入与布局校验口径不一致，尚未确认是否影响真实消费配置。
- 与当前任务的关系：与页面导航改动无关，本轮只登记，不修改测试或生成逻辑。
- 建议后续处理：核对 SaveBatch 断言的过滤集合是否随消费配置漂移；排查 `requiredColumns`/`elementRequired` 对无 `version_` 列表的注入来源，确认后修正生成逻辑或测试夹具。
- 责任与关联：`mybatis-generator-core` 测试与生成维护方，负责人待指定。
- 更新与关闭记录：2026-11-30 首次登记，低 / 已复现 / 待处理；未修改。2026-12-24 在 HEAD（bf0de1ba）干净副本复现 1 失败 2 错误并修复，仅改测试：① SaveBatch 断言自提交 1d734124 起过期——菜单镜像行使未配置白名单时仍产出 `data-permission-<表名>.sql`（配置指南 `apiPermissions` 节已约定），改为断言文件仅含菜单镜像行、不含接口级权限行，命中白名单时精确包含 `savebatch` 权限 code；② 无版本用例原在插件 `initialized` 回调才移除 `version_`，晚于 `TableConfiguration` 按实际列计算 `elementRequired`，造成夹具自身不一致，改为以 `IgnoredColumn` 在内省阶段排除；`elementRequired` 按 `isRequired()` 的自动注入仅遍历实际列，真实无版本表不会由此注入 `version_`，布局校验保持不变。干净副本叠加本修复后两个测试类 23 项全部通过。同日 ISSUE-0020 提交 ce4e2352 将启用锁定查询时的预读改为 `selectByExampleForUpdate`，同步对齐 `SaveBatchGenerationTest` 两处旧预读断言。

### generator-core-ISSUE-0022 `onlyTables` 限定生成会截断模块聚合初始化 SQL 并改写权限排序

- 发现来源：2026-11-30，vgosoft-flowable 外出授权 T15 以 `onlyTables="wf_delegate_tasks"` 运行 `mvn mybatis-generator:generate`。
- 位置与证据：模块聚合文件 `db\init\data-menu-workflow.sql`、`data-module-workflow.sql` 被重写为只含该表的内容；`data-permission[-action]-wf_delegate_tasks.sql` 的 sort 由 50 变为 20（按限定集合重新编号）。
- 问题现象与触发条件：只要设置 `onlyTables`，聚合类产物按限定后的表集合整体重写，而非仅更新命中表的片段。
- 影响与分级依据：低。可通过 `svn revert`/手工恢复规避；未察觉时提交会丢失其他表的菜单/模块初始化数据。
- 与当前任务的关系：非主线问题，本轮已在消费仓恢复相关文件，未修改生成器。
- 建议后续处理：限定生成时聚合产物跳过或按表片段合并，排序沿用全量口径；或在文档中注明限定生成后需恢复聚合文件。
- 责任与关联：`mybatis-generator-core` 初始化 SQL 生成维护方，负责人待指定。
- 更新与关闭记录：2026-11-30 首次登记，低 / 已复现 / 待处理；未修改。2026-12-02 tmri-serv 以 `onlyTables`（9 张审批表）+ `updateModuleData/updateMenuData=false` 定向生成复现同类漂移：各表 `data-permission[-action]-*.sql` 仍被重写为新结构，且 tmri-ui4 对应 Vue 视图的 `permissionKey` 随之改变，与已部署权限数据可能不一致；已在消费仓 `svn revert` 恢复，状态不变。2026-12-25 处理并关闭：经负责人确认采用"限定生成跳过聚合产物"方案——`GenerateAdditionalFilesPlugin.contextGenerateAdditionalFiles()` 在 `context.getOnlyTablesGenerate()` 非空时直接返回空集，`data-menu-*.sql`/`data-module-*.sql`/`data-permission-root-*.sql`/`data-permission-action-root-*.sql`/`data-wf-proc-type-*.sql` 不再按限定表集合截断重写，磁盘既有聚合文件保持不变；命中表的逐表产物照常生成。`generator-config-guide.md` §生成范围已同步注明该行为。`MenuMirrorPermissionDataTest.aggregateFilesAreSkippedUnderOnlyTablesLimitedGeneration` 定向用例通过（全量产出、限定为空），类内 8 项通过。注意：tmri-serv 复现记录中逐表 `data-permission[-action]-<表名>.sql` 重写与 permissionKey 变化属逐表产物行为，不在本次聚合产物修复范围内，仍按原有逐表覆盖语义执行。

### generator-core-ISSUE-0023 两阶段导入预览管线硬编码 DefaultReadListener，业务转换无法复用解析期监听器

- 发现来源：2026-11-30 内嵌子表导入接入缓存提交任务（[任务书](D:\vscode\tmri-ui4\docs\task\inner-list-import-cache-task.md)）W04 预算明细预览实现。
- 位置与证据：`ExcelImportWorkflowElement.java:58-67` 生成的 `previewExcelImport` 以 `new DefaultReadListener<>()` 裸解析后委托 `createExcelImportPreview(rows, fileSha256)`；`tmri_budget_detail` 的部门名称→id、字典中文→key、预算编号/金额/导入批次回填耦合在解析期监听器 `TmriBudgetDetailImportReadListener`（依赖 AnalysisContext 行号），钩子内既无监听器实例也无上下文无法复用。
- 问题现象与触发条件：凡业务校验/转换写在解析期监听器（旧式导入既有模式）的实体启用两阶段导入时，业务只能整体重写公开 `previewExcelImport` 包装方法，偏离配置指南"只重写受保护钩子"的指引，有界读取语义靠手工保持一致，生成器演进不再传导。
- 影响与分级依据：中。功能可绕行（预算明细已按相同限额重写），但契约偏离会随消费面扩大而扩散；确认端点的重解析同样硬编码裸监听器。
- 与当前任务的关系：非主线。本轮在消费侧以公开方法重写绕行并保留有界语义，未修改生成器。
- 建议后续处理：生成器在预览/确认管线增加受保护 `createExcelImportReadListener()` 钩子（默认返回 DefaultReadListener），业务子类仅重写钩子注入业务监听器；同时评估监听器错误收集模式（抛整批 vs 结构化逐行）与 VgoExcelImportRowErrorVo 的通用映射。
- 责任与关联：`mybatis-generator-core` 生成维护方，负责人待指定；关联[内嵌子表导入接入缓存提交任务书](D:\vscode\tmri-ui4\docs\task\inner-list-import-cache-task.md)。
- 更新与关闭记录：2026-11-30 首次登记，中 / 源码已定位 / 待处理。2026-12-01 按二期方案落地并关闭：`ExcelImportWorkflowElement` 现生成受保护 `createExcelImportReadListener(param)` 工厂钩子（默认裸监听器），共享解析入口 `parseExcelImport` 供 `import/preview` 与新契约 `import` 直写端点复用；监听器错误契约同步结构化——vgosoft-excel 插件 `DefaultReadListener` 新增 `recordError`/`getRowErrors`（显式结构化优先、「第N行」字符串兜底），`BoundedReadResult` 扩展 `errors` 组件，`VgoExcelValidationException` 可携带 `rowErrors`；`ExcelImportWorkflowGenerationTest` 11 项按新契约重写并通过，mybatis3 包回归与既有基线一致。

### generator-core-ISSUE-0024 定向生成时 ViewVo 组合查询 remark 跨表串值

- 发现来源：2026-12-02 tmri-serv 审批单"项目编号"弹窗禁用（`disabledExpression`）定向生成 9 张审批表后的产物比对。
- 位置与证据：多张审批表 `pojo\vo\Tmri*ViewVo.java` 中 `execute_type` 列的 CompositeQuery remark 被统一改写为"变更后方式"（仅 `tmri_execute_change` 配置该文案），这些文件在生成前与 SVN 基线一致、生成配置未改动该列。
- 问题现象与触发条件：同一次生成会话处理多表时，同名列的组合查询描述疑似共享可变状态，后处理表沿用前表的 remark。
- 影响与分级依据：中。查询条件标签显示错误，且漂移不易察觉，可能随其他改动一起提交。
- 与当前任务的关系：非主线；本轮已 `svn revert` 恢复受影响 ViewVo，未修改生成器。
- 建议后续处理：本次按负责人决定关闭；后续再发现相同现象时补充本条证据并重新评估，必要时排查 CompositeQuery/列 remark 的缓存或对象复用，补充多表同名列 remark 隔离回归测试。
- 责任与关联：`mybatis-generator-core` Vo 生成维护方，负责人待指定；关联 [审批单项目选择锁定任务书](D:\java\idea_projs10\tmri_v4\tmri-serv\src\main\resources\docs\task\approval-project-select-lock-task.md)。
- 更新与关闭记录：2026-12-02 首次登记，中 / 已复现 / 待处理；未修改。2026-12-24 经负责人授权使用 tmri-serv 业务配置全表生成并调试，同一会话中 `tmri_execute_type`、`tmri_execute_change`、`tmri_procure_purpose` 的 `execute_type` 查询注解依次为“实施方式”“变更后方式”“实施方式”，生成后的相关 ViewVo 未观察到历史串值。使用的是本地 Maven 仓库 1.8.0-SNAPSHOT 工件，其中 `ViewMetaAnnotationPlugin` 和 `CompositeQueryDesc` 的源码包内容与工作区一致，未确认整个工件与当前源码一致；本次不是隔离输出或历史九表定向生成，未覆盖不同表顺序，不能据此证明缺陷不存在或已经修复。未修改生成器代码，未补充回归测试。负责人决定本次不再处理并关闭，后续再发现时记录证据并重新评估。

### generator-core-ISSUE-0025 `SensitiveGenerationTest.offlineOutputBaseline` 场景0实体层摘要与基线漂移（既有）

- 发现来源：2026-12-01 anyWhereCondition 白名单放宽（`JavaControllerGenerator` buildExample 段）定向回归。
- 位置与证据：`SensitiveGenerationTest.offlineOutputBaseline`（约第 250 行）场景 0 层 0（实体层）SHA-256 期望 `62b90762…aced9fd`，实际 `e7a14aa3…de9e2af4`。
- 问题现象与触发条件：`mvn -pl mybatis-generator-core test -Dtest=SensitiveGenerationTest#offlineOutputBaseline` 必现。`git stash` 暂存本轮全部改动后在干净树复跑，摘要与失败完全一致，确认与本次改动无关；漂移应来自 2026-11-15 基线重录之后的合入提交（如 excludeIds/innerList 元数据、save-batch、apiPermissions、导入工作流修正）。
- 影响与分级依据：中。仅影响回归信号，不阻塞本次生成逻辑修改本身；但基线未重录期间真实回归可能被漂移噪声掩盖。
- 与当前任务的关系：非主线，本轮只登记，未修改测试或基线。
- 建议后续处理：按 ISSUE-0011 既有流程核对实体层输出逐文件差异（重点核对 2026-11-15 之后合入的特性是否进入敏感夹具输出），经负责人批准后重录 `offlineOutputBaseline` 摘要，并与 ISSUE-0013 的重录一并安排。
- 责任与关联：`mybatis-generator-core` 测试维护方，负责人待指定；关联 ISSUE-0013（服务实现层基线重录授权）。
- 更新与关闭记录：2026-12-01 首次登记，中 / 已复现 / 待处理；未修改。2026-12-02 补充（多值字段查询 E01 复核 R2）：E01 改变了几乎全部表的 Example/Controller/Mapper 输出（token 族成员、`parseFilter` 接线、`BoundCondition` 迁至 `com.vgosoft.core.util`），该输出变化同样计入 `SensitiveGenerationTest`/`SelectForUpdateGenerationTest` 的 `offlineOutputBaseline` 漂移；与 ISSUE-0013 一并重录时须作为预期变更逐项评审，不得以“HEAD 同现失败”视为无影响。见 [E01 任务书](task/multi-value-column-query-generation-task.md)。 2026-12-05 补充（敏感词 contentType 按组件推断修复）：暂时还原本次 3 个 main 源文件为 HEAD 后复跑仍同样失败（场景 0，层 0），确认与本次改动无关；本次改动不影响该基线场景（夹具无页面配置，推断结果仍为 PLAIN_TEXT）。2026-12-25 处理并关闭：git worktree 锚点 90cab882 核对证实层0 实体差异仅为 `private boolean isHideIds`→`hideIds`（75536c11 禁止 is 前缀布尔字段，11-22）、层1 为纯新增 saveBatch 方法体（a1078e77，11-23），层2 TS 无变化；无不明差异（E01 的 Example/Controller/Mapper 演进未触及本基线三层输出）。与 ISSUE-0013 同步经负责人批准按 HEAD 实际输出重录 8 格摘要，`SensitiveGenerationTest` 22 项通过。

### generator-core-ISSUE-0026 `ImportScopeAuditTest` 审计 `IGenSensitiveWord.java` 存在未引用 import `VgoFesodSheet`（既有）

- 发现来源：2026-12-02 E01 多值字段查询任务全量回归（`mvn -pl mybatis-generator-core test`）旁路发现。
- 位置与证据：`ImportScopeAuditTest.keepsEveryGeneratedImportReferencedWithoutGlobalFallback`（约第 40 行）断言「无停用基线的全部生成类不得存在无效 import」，实际 `baseline-no-disabled:com.vgosoft.sensitive.codegen.service.IGenSensitiveWord.java` 含未引用 `com.vgosoft.plugins.excel.service.VgoFesodSheet`。
- 问题现象与触发条件：直接执行该测试类即失败。git worktree 于 HEAD（8e0ec14b）干净树复跑同一用例失败一致，确认与本任务改动无关；与 ISSUE-0013/ISSUE-0025 同类——敏感夹具输出随合入提交演进，import 审计与生成产物漂移未同步复核。
- 影响与分级依据：低。仅影响回归信号；未引用 import 属生成产物质量问题但非本任务引入。
- 与当前任务的关系：非主线，本任务只登记，未修改审计或生成逻辑。
- 建议后续处理：核对敏感夹具 IGenSensitiveWord 输出中 `VgoFesodSheet` 引用是否真实缺失（Fesod 迁移遗留孤儿 import 或审计判定口径），与 ISSUE-0013 授权重录/孤儿 import 修复一并安排。
- 责任与关联：`mybatis-generator-core` Service 生成与 import 审计维护方，负责人待指定；关联 ISSUE-0013。
- 更新与关闭记录：2026-12-02 首次登记，低 / 已复现 / 待处理；未修改。2026-12-24 修复：`ServiceMethods.getParseExcelImportMethod` 不再为接口签名额外登记外部类 `VgoFesodSheet`，`VgoFesodSheet.BoundedReadResult` 已由 `parseResultType` 独立登记；实现类方法体所需的 `VgoFesodSheet` import 仍由 `ExcelImportWorkflowElement` 在使用位置登记。已执行 `mvn -q -pl mybatis-generator-core -Dtest=ImportScopeAuditTest test` 通过；复核状态待复核。

### generator-core-ISSUE-0027 `htmlButton` 的 `localeKey` 属性生成至前端视图配置但 tmri-ui4 无消费方

- 发现来源：2026-12-08 帮助手册三层结构任务书 M06 前端联调，为章节管理页 `view-row-add-child` 行按钮配置 `localeKey="vgoTable.addChild"` 后核实消费链路时发现。
- 位置与证据：`generatorConfig.xml` 的 `htmlButton localeKey` 属性经 `@HtmlButton` 注解生成至 `*ViewVo`（如 `VbizManualChapterViewVo`），但 tmri-ui4 全仓（`src/`、`packages/framework/src/`）检索 `localeKey` 无任何消费方；`IButtonProps`（`packages/framework/src/types/core.ts`）无该字段，行按钮显示实际取 `label`/`title`。同时 `vgoTable.addChild` 语言键在 `packages/framework/src/locales/{zh-cn,en}.ts` 中不存在。
- 问题现象与触发条件：配置了 `localeKey` 的生成按钮在前端只显示 `label` 文本，`localeKey` 为死契约字段；若按字面理解为"语言键"会误以为可配 i18n 键值。
- 影响与分级依据：低。不影响运行行为（按钮正常渲染 label），但契约字段无消费方造成误导性配置，且暴露生成器产物契约与前端消费的脱节。
- 与当前任务的关系：非主线；章节行按钮依赖 `label="新增子级"` 正常显示，本任务不受影响。
- 建议后续处理：二选一——①前端在按钮渲染处接入 `localeKey`（`i18n.t(localeKey)` 优先、回退 `label`），使语言键契约生效；②若无 i18n 诉求则从 `@HtmlButton`/DTD 移除该属性。处理前先排查是否有其他渠道消费（如视图配置序列化后被非 Vue 端使用）。
- 责任与关联：`mybatis-generator-core` Vue3 视图配置生成维护方与 tmri-ui4 按钮渲染维护方，负责人待指定；关联 doc-spec-ISSUE-0003（生成产物契约与消费方成文清单同类问题）。
- 更新与关闭记录：2026-12-08 首次登记，低 / 源码已定位 / 待处理。2026-12-24 按负责人指定的方案一处理：`tmri-ui4` Framework 的 `VgoButton`、表格工作流新建按钮和表格选择按钮按当前宿主语言翻译 `localeKey`，语言链无键时回退 `label`；无键时保持原文案及提示行为。补充 `IButtonProps.localeKey`、`vgoTable.addChild` 中英文资源与组件文档；`ViewDtTableAnnotationMappings` 亦将该注解转换为列表及内嵌表格按钮对象，其他 HTML 消费端未改。前端类型检查及按钮定向回归通过；未执行浏览器、真实接口或重新生成验收，独立复核待安排。

### generator-core-ISSUE-0029 `enablePreview` 两项断言失败：`VoViewEnablePreviewParserTest.shouldDefaultEnablePreviewToFalse`、`ViewMetaAnnotationPluginTest.enablePreviewUnsetOrFalseOmitsAnnotationItem`（317cf996 引入）

- 发现来源：2026-12-25 `enableInsertOrUpdate`/`excelVo` 不一致快速失败任务的 core 全量回归（`mvn -pl mybatis-generator-core test`）旁路发现。
- 位置与证据：`VoViewEnablePreviewParserTest.java:39` `Expecting value to be false but was true`（解析层默认期望 false、实际 true）；`ViewMetaAnnotationPluginTest.java:203` 断言 `enablePreview` 未设置或 false 时 `@ViewTableMeta` 应省略 `enablePreview` 注解项，实际仍输出。失败用例均来自 HEAD 提交 `317cf996 feat(generator): viewVo 新增 enablePreview 行数据预览配置链路` 的同批测试文件。
- 问题现象与触发条件：直接执行两个测试类即失败。本次任务改动仅涉及 `TableConfiguration.validate`（无解析输出）、service/controller/unittest 元素生成，均不触及 viewVo 解析与 `ViewMetaAnnotationPlugin`，失败与本任务无关。
- 影响与分级依据：中。要么是 `enablePreview` 默认值的实现与测试契约不一致（应为 false 实际 true），要么是注解项省略条件实现与断言口径偏差；属新增特性自身缺陷，影响回归信号但不阻塞其他特性。
- 与当前任务的关系：非主线，本任务只登记，未修改解析/插件代码或断言。
- 建议后续处理：对照 317cf996 中 `enablePreview` 默认语义的设计意图确认应以实现还是断言为准——若默认应为 false 则修正解析默认；若默认 true 属设计变更则更新两项断言。处理时可顺带核实 DTD 注释与 `generator-config-guide.md` 对默认值的描述一致性。
- 责任与关联：`mybatis-generator-core` viewVo 预览特性维护方，负责人待指定；关联提交 317cf996。
- 更新与关闭记录：2026-12-25 首次登记，中 / 已复现 / 待处理；未修改。2026-12-25 处理并关闭：确认 `ca81f97c 修改enablePreview默认值为true`（317cf996 特性作者于 2026-12-04 提交）为将缺省值改为 true 的明确设计决策，`VoViewGeneratorConfiguration` Javadoc 亦同步改为「缺省 true」；据此以断言侧为准修正——`VoViewEnablePreviewParserTest` 缺省用例改为 `shouldDefaultEnablePreviewToTrue` 断言 true，`ViewMetaAnnotationPluginTest` 改为缺省输出 `enablePreview = true`、显式 false 省略注解项；同步把 `mybatis-generator-config_1_8_0.dtd` 第 34 项注释、`generator-config-guide.md` 表行、`generatorConfiguration.md` 默认值列由 false 改为 true。运行时 `@ViewTableMeta.enablePreview` 注解缺省仍为 false，插件显式输出 `enablePreview = true` 使缺省开启经注解项落地，与既有产物中大量 `enablePreview = true` 一致。两测试类 7 项全部通过；同日 core 全量 823 项复跑仅余 `SelectForUpdateGenerationTest`（层 1，ISSUE-0013 既有漂移前移）与 `SensitiveGenerationTest`（层 0，ISSUE-0025 既有漂移）2 项已登记失败，5 项跳过。

### generator-core-ISSUE-0030 `consumerXml()` live 路径受 `consumer-current-v1` 快照 DDL 滞后阻塞，`sensitive_hit_log` 布局引用的 4 列不在快照元数据中

- 发现来源：2026-12-25 `enableInsertOrUpdate`/`excelVo` 不一致快速失败任务的 core 全量回归，`VueUiConventionAuditTest` 工作副本当时含未提交改动（`consumerXml()` 读真实消费配置），14 项用例统一报 `InvalidConfiguration: excelVo requires enableInsertOrUpdate != "false" for table sensitive_hit_log_detail`；该未提交改动已随核实还原，HEAD 版本即为 `consumerSnapshotXml()`。
- 位置与证据：`CasConsumerBaselineTest.consumerXml()` 读取 `D:\java\idea_projs7\project-vgosoft\vgosoft-sensitive\src\main\resources\generatorConfig.xml` 真实配置并以内置 `MetadataFactory`（解析 `consumer-current-v1` 快照 DDL）离线内省。2026-12-25 消费侧按 sensitive-ISSUE-0010 方案 (a) 修复并重新生成后复跑 live 路径，原 `InvalidConfiguration` 消除，但 `sensitive_hit_log` 的 `generateHtml` 布局引用 `record_count_`、`hit_count_`、`confirmed_`、`replaced_` 四列触发 `VueFormLayoutValidator` 失败——该四列不在快照 DDL 中（真实库/配置已先行演进，生成侧负责人已完成重新生成可佐证真实库存在这些列），`consumerXml()` 离线路径仍不可用。
- 问题现象与触发条件：任何经 `consumerXml()` 跑完整消费配置的测试，在快照 DDL 刷新前都会因 `sensitive_hit_log` 布局校验失败；`consumerSnapshotXml()` 路径不受影响（17 项用例全部通过）。
- 影响与分级依据：中。仅影响将测试切回 live 配置的可行性，套件本身绿色；快照 DDL 刷新会影响全部快照消费方基线，须评估而非顺手更新。
- 与当前任务的关系：非主线，HEAD 锚定状态无需本任务改动；按非主线问题规范登记演进事实与待办。
- 建议后续处理：核实 `consumer-current-v1` 快照 DDL 与真实库列集合差异（至少 `sensitive_hit_log` 四列），按 ISSUE-0001 版本化流程刷新快照并同步核对基线影响；此后可评估 `VueUiConventionAuditTest` 是否切回 `consumerXml()` 恢复 live 审计覆盖。
- 责任与关联：`mybatis-generator-core` 消费基线测试维护方，负责人待指定；关联 ISSUE-0001（快照版本化模式）、project-vgosoft `sensitive-ISSUE-0010`（原触发问题，已解决待复核）。
- 更新与关闭记录：2026-12-25 首次登记为消费侧配置缺陷迁移条目；同日消费侧修复完成、原 `InvalidConfiguration` 不再出现，条目改写为快照 DDL 滞后问题，中 / 已复现 / 待处理。2026-12-25 处理并关闭：核实差异不止四列——v1 快照为 2026-11-20 敏感词精简重构（svn r1288/r1290）之前的八表设计，真实侧已精简为四表（`sensitive_hit_log` 恢复 `record_count_`/`hit_count_`/`confirmed_`/`replaced_` 等列）。按 ISSUE-0001 版本化流程新增 `sc03/consumer-current-v2/`（去敏 `generatorConfig.xml` 四表配置 + `sql/mysql/schema_sensitive.sql` 四表 DDL 逐字副本），`consumer-current-v1` 保留不动供 `consumerSnapshotXml()` 消费方继续使用；`MetadataFactory` 重构为按快照版本解析 DDL 与表数断言，新增 `MetadataFactoryV2`（4 表），`consumerXml()` 改注入该替身；`VueUiConventionAuditTest` 全部 18 处恢复 `consumerXml()` live 审计覆盖。验证：`VueUiConventionAuditTest` 17 项 + `CasConsumerBaselineTest` 1 项通过；v1 快照消费方 `DisabledServiceEntryGenerationTest` 54、`ImportScopeAuditTest` 1、`SaveBatchGenerationTest` 5、`ExcelImportWorkflowGenerationTest` 14、`RootClassSchemaSynchronizationTest` 5、`OrderByClauseSanitizationGenerationTest` 1、`AuditFieldGenerationTest` 3 项全部通过，v1 基线无变化；同日 core 全量 823 项复跑仅余 ISSUE-0013（`SelectForUpdateGenerationTest` 层 1）与 ISSUE-0025（`SensitiveGenerationTest` 层 0）2 项已登记既有漂移，无新增失败。
