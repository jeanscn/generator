# 多值字段查询匹配生成支持任务书（E01）

> 主体归属：`mybatis-generator-core`；协作：`vgosoft-basic`（vgosoft-core-annotation、vgosoft-core-constant、vgosoft-web2、vgosoft-mybatis）、`tmri-ui4 / packages/framework`（E02 平行任务）。
> 上游契约：[逗号分隔多值字段查询匹配设计方案 §11 冻结实现契约](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-web2\src\main\resources\docs\multi-value-column-query-design-overview.md)、[主体任务书](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-web2\src\main\resources\docs\task\multi-value-column-query-task.md)。
> 整体状态：完成（全量回归余项为既有失败，与本次改动无关，经 HEAD 对照复现并登记 pending-issues）；进度：4/4；更新时间：2026-12-02。
> 授权：G01–G04 的实施授权来源未在本任务书记录（复核 R6，待负责人补记）。复核后续操作（安装 vgosoft-basic 工件、修改生成器测试、修复 R5）于 2026-12-02 获负责人批准；`BoundCondition` 迁包按负责人指示执行。业务表再生成由负责人执行。

## 1. 范围与依据

按设计 §11.3 实现：`columnOverride.multiValue` 配置、`@CompositeQuery.multiValue` 输出、token 族 Criterion 与 XML 方言分支、`buildExample` 去 regexp、list/export 切换 `ParameterUtil.parseFilter`。

依据：[生成器指令](..\..\..\..\..\..\.github\copilot-instructions.md)（§3—§8 方言分组与 `default` 分支要求、§2.1 生成产物保护、§7.1 DTD 版本规则）、[配置指南](..\generator-config-guide.md)、[多子任务规范](D:\java\idea_projs0\trunk\vgosoft-basic\vgosoft-doc-spec\src\main\resources\docs\project-design-standard.md#81-多子任务执行与任务书管理)。

本任务只修改生成器源码、当前版本 DTD、正式测试与本仓文档；不修改业务仓生成配置或受保护生成物。

方言分组依据：拼接运算符（`concat` / `||` / `+`）与长度函数（`char_length` / `length` / `len`）存在语法差异，分为 mysql 系、标准 `||` 系、sqlserver 系三组；其他方言经 `QueryDialectGuard` 显式失败，不静默忽略。

## 2. 子任务

| 编号 | 内容 | 依赖 | 状态 | 验收条件 |
|---|---|---|---|---|
| G01 | DTD 1.8.0 `columnOverride.multiValue` 属性及注释、parser、`ColumnOverride`→`IntrospectedColumn` 传递；非字符列报错；`TableConfiguration.hasTokenMatchConditions()` 门控 | 无 | 已完成 | parser 单测覆盖合法声明、缺省、非字符列拒绝与重复列校验；`hasTokenMatchConditions()` 三种成立条件与均不成立断言均通过 |
| G02 | `CompositeQueryDesc` 输出 `multiValue = true`（`ViewMetaAnnotationPlugin` 与 `LayuiTableMetaAnnotationPlugin` 两处注解均需输出）；`operators` 子集校验 | G01、上游 `CompositeQuery.multiValue` 可用（契约替身或已供应工件） | 已完成 | 注解输出单测通过：多值列在 filters/querys 均输出 `multiValue = true`；非子集 `operators` 报错；未声明列输出不变（共享 `toAnnotation()` 单点覆盖两处插件） |
| G03 | `ExampleGenerator` token 族标志、构造路径、`andBoundCondition(BoundCondition)` 重载与分组 switch 扩展；`ExampleWhereClauseElementGenerator` 三个新分支 | G01、上游 `BoundCondition.Kind`/`LikePattern` 可用 | 已完成 | `ExampleTokenMatchGenerationTest` 内存编译（`BoundCondition` 契约替身）+ 反射分派通过；`ExampleWhereClauseTokenMatchTest` 9 项渲染测试覆盖三组方言及守卫、NONE 的 `is null`、COUNT 的个数表达式、绑定参数计数；未满足门控的表生成物不变 |
| G04 | `JavaControllerGenerator.buildExample` 去 regexp；`ListElementGenerator`/`ExportElementGenerator` 切换 `parseFilter` | G03、上游 `MultiValueConditions`/`FilterParseResult` 可用 | 已完成 | `ControllerMultiValueFilterTest` 8 项通过：无 `Regexp(`/`commaSeparatedValuesPattern`/`parseFilterMap`，多值列 `any(...)`、非多值字符列含逗号分支；list/export 接线一致且 `conditions()` 仅 ViewVo 场景发射；既有 `QueryConditionControllerElementsTest`/`ExportElementGeneratorTest`/`ExampleGeneratorOptionGroupTest` 断言同步更新 |

## 3. 记录与清理

- 2026-12-02：依据设计 §11 创建本任务书，未开始实施。
- 2026-12-02：G01–G04 全部实施完成，G01–G04 新增测试 39 项全绿；全模块回归 764 项中 7 项失败均为既有问题，经 git worktree 于 HEAD（8e0ec14b）对照复现与本次改动无关：`ImportScopeAuditTest` 新登记 generator-core-ISSUE-0026，其余对应 ISSUE-0012/0013/0021/0025 既有条目。未执行生成器、未再生成业务表、未安装共享工件、未提交版本库（待另行批准）。
- 临时文件和工具：HEAD 对照用 git worktree `mbg-head-check` 已清理。清理状态：已清理。
- 2026-12-02 复核（主体任务书维护会话，只读审查 + 定向复跑）：结论为“有条件通过”。
  - 一致项：实现与设计 §11.3 一致。`hasTokenMatchConditions()` = `hasQueryConditions()` ∪ 多值列 ∪（生成 Controller 且存在非 Blob 字符列），覆盖 `buildExample` 列集合（非 Blob 列子集）。`tokenLikeValue` 字段迁入新门控，与原 `hasQueryConditions` 构造器兼容。三组方言加守卫分支齐全，NONE 含 `is null`，COUNT 长度函数按方言区分。`andBoundCondition(BoundCondition)` 分派，以及分组 switch 新增 TOKEN_* 两处均保留 `default` 失败分支。
  - 复跑：G01–G04 新增 39 项及 `QueryConditionControllerElementsTest`/`ExportElementGeneratorTest`/`ExampleGeneratorOptionGroupTest`/`ExampleWhereClauseDialectTest`/`QueryConditionOptionsIntegrationTest` 回归全部通过（退出码 0）。
  - R1（中，证据层级）：生成 Example/Controller 仅对契约替身编译；`QueryConditionOptionsIntegrationTest` 新增替身与 `toContractBound` 桥接，原因是已安装的 vgosoft-web2 工件不含 T04 新类型。关闭主体 T05 前，须在获批安装 vgosoft-basic 工件后移除替身与桥接，改用真实工件复验 `parseFilter`→生成 Example→XML 渲染链路。
  - R2（中，回归信号）：`SelectForUpdateGenerationTest`/`SensitiveGenerationTest` 的 `offlineOutputBaseline` 在 HEAD 已漂移，而 E01 又改变了几乎全部表的 Example/Controller/Mapper 输出，“HEAD 同现”不能证明 E01 不影响基线。按 ISSUE-0013/0025 重录基线时，须把 E01 输出变化作为预期变更逐项评审。另外 5 项失败（LogicalDelete 布局校验、SaveBatch 权限白名单、VueUiConvention 前端模板、ImportScope 审计）经报错核对与 E01 无关。
  - R3（低）：`vgosoft-web2` 依赖 `vgosoft-system`。上游模块若生成 Controller 或声明 `multiValue`，Example 会 import `com.vgosoft.web.utils.BoundCondition`，形成循环依赖。目前 `vgosoft-system` 无生成 Controller，不会触发；需在配置指南写明限制。
  - R4（低）：`generator-config-guide.md` 未记录 `columnOverride.multiValue`，仅有 DTD 注释；归主体 T07 补写。
  - R5（低）：list/export 只在 `hasTokenMatchConditions() && 生成 ViewVo` 时接线 `conditions()`。若门控为假而 ViewVo 注解被人工加了 `multiValue`，该过滤项会被移出 SQL 且不装配，条件被静默丢弃。生成 Controller 且存在字符列时门控恒真，实际触发概率很低；建议改为生成 ViewVo 即接线。
  - R6（记录）：本任务书头部“授权：未获实施授权”与“已完成”矛盾，需负责人补记实施授权的来源与范围。
- 2026-12-02 复核后续（获批：安装 vgosoft-basic 工件、修改生成器测试、修复 R5）：
  - R1 已关闭：在 vgosoft-basic 执行 `mvn -q install -pl vgosoft-web2 -am -DskipTests`（退出码 0），已安装工件含 `MultiValueConditions`、`FilterParseResult`、`LikePattern`、`BoundCondition$Kind`（含新类型）与 `MultiValueMatchModeEnum`。`QueryConditionOptionsIntegrationTest`、`ExampleTokenMatchGenerationTest` 删除契约替身与 `toContractBound` 桥接，改为对真实工件编译。`QueryConditionOptionsIntegrationTest` 新增 2 项多值真实链路测试：真实 `ParameterUtil.parseFilter`（ALL/NONE/query 固定 ANY/非多值列入可信 SQL）→ 生成 Example 的 `andBoundCondition(BoundCondition)` → 生成 XML 在 mysql/postgresql/sqlserver 下渲染，以及未支持方言经 `QueryDialectGuard` 失败；同时断言 foreach 经真实 `LikePattern` getter 取值，SQL Server 分支取 `![` 转义模式。
  - R5 已修复：`ListElementGenerator`/`ExportElementGenerator` 在生成 ViewVo 且门控成立时装配 `conditions()`；门控不成立时改为输出守卫，`conditions()` 非空即抛 `IllegalStateException`（文案常量 `AbstractControllerElementGenerator.UNSUPPORTED_MULTI_VALUE_MESSAGE`），不再静默丢弃。`ControllerMultiValueFilterTest` 对应用例改为断言守卫输出。
  - 验证：`mvn -q -pl mybatis-generator-core test -Dtest=<E01 新增 6 类 + 5 个相关回归类> -Dsurefire.failIfNoSpecifiedTests=false`，退出码 0，77 项全部通过。
  - 仍待处理：R2（基线重录时评审）、R3/R4（配置指南，归主体 T07）、R6（授权补记）。
- 2026-12-02：R3 处置。负责人在 vgosoft-system 执行生成后，生成的 Example import `com.vgosoft.web.utils.BoundCondition`，与 web2→system 依赖形成循环。负责人确认：生成代码依赖的基础类型放在 vgosoft-core 或 vgosoft-core-*。`BoundCondition`、`LikePattern`、`BoundConditionGroup` 已 svn move 至 vgosoft-core `com.vgosoft.core.util`；`ExampleGenerator`、`ListElementGenerator`、`ExportElementGenerator` 及相关测试改用新类全名。已生成的 Example/Controller 须用更新后的生成器重新生成，才能编译。
- 2026-12-02 收尾（随主体 T07）：
  - 负责人已用新生成器重新生成受影响模块；复跑 E01 新增与相关回归 77 项通过。
  - R3/R4 已在 `generator-config-guide.md` 新增 §4.1.2，写明 `multiValue` 配置、生成物、Controller 所在模块须依赖 vgosoft-web2 的限制及重新生成要求。
  - R2 已并入 `pending-issues.md` ISSUE-0025 补充记录，随基线重录处理。
  - R6 仍待负责人补记，为记录类遗留，不影响交付。
  - 临时文件和工具：无新增。
