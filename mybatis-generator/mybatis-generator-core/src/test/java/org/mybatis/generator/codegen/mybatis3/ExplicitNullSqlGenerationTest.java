package org.mybatis.generator.codegen.mybatis3;

import com.vgosoft.core.db.query.DatabaseType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.scripting.xmltags.XMLLanguageDriver;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.generator.api.AbstractIntrospectedTable;
import org.mybatis.generator.api.FullyQualifiedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.PluginAdapter;
import org.mybatis.generator.api.ProgressCallback;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.api.dom.java.render.TopLevelClassRenderer;
import org.mybatis.generator.api.dom.xml.Document;
import org.mybatis.generator.api.dom.xml.XmlElement;
import org.mybatis.generator.api.dom.xml.TextElement;
import org.mybatis.generator.api.dom.xml.render.ElementRenderer;
import org.mybatis.generator.codegen.mybatis3.model.BaseRecordGenerator;
import org.mybatis.generator.codegen.mybatis3.xmlmapper.XMLMapperGenerator;
import org.mybatis.generator.codegen.mybatis3.xmlmapper.elements.AbstractXmlElementGenerator;
import org.mybatis.generator.codegen.mybatis3.xmlmapper.elements.InsertOrUpdateSelectiveElementGenerator;
import org.mybatis.generator.codegen.mybatis3.xmlmapper.elements.UpdateBatchByPrimaryKeySelectiveElementGenerator;
import org.mybatis.generator.codegen.mybatis3.xmlmapper.elements.UpdateByPrimaryKeySelectiveElementGenerator;
import org.mybatis.generator.config.ColumnOverride;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.xml.ConfigurationParser;
import org.mybatis.generator.internal.ObjectFactory;
import org.mybatis.generator.internal.PluginAggregator;
import org.mybatis.generator.internal.rules.FlatModelRules;
import org.mybatis.generator.plugins.JavaClientGeneratePlugins;

import java.io.StringReader;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 在不连接数据库的条件下检查显式置空配置、实体标记及动态 SQL 的实际分支与绑定。
 *
 * @author vgosoft-agent
 */
class ExplicitNullSqlGenerationTest {
    private static final Pattern ASSIGNMENT = Pattern.compile("(?i)\\b(?:t\\.)?name_\\s*=\\s*(\\?|null\\b|s\\.name\\b)");
    private static final Pattern BRANCH = Pattern.compile("(?i)\\bwhen\\s+\\?\\s+then\\s+(\\?|null|name_)(?=\\s|$)");

    /** 单条选择性更新区分未提供、非空和明确置空，且绑定目标值而非仅输出列名。 */
    @Test
    void singleUpdateDistinguishesThreeStates() throws Exception {
        var table = fixture(DatabaseType.MYSQL, "name_", true);
        Row row = new Row("one", null, null);
        BoundSql omitted = bind(table, new UpdateByPrimaryKeySelectiveElementGenerator(), row);
        assertThat(assignment(omitted.getSql())).isNull();

        row.setName("新名称");
        BoundSql provided = bind(table, new UpdateByPrimaryKeySelectiveElementGenerator(), row);
        assertAssignmentValue(provided, "新名称");
        assertThat(values(provided)).contains("one");

        row.markNameNull();
        BoundSql marked = bind(table, new UpdateByPrimaryKeySelectiveElementGenerator(), row);
        assertAssignmentValue(marked, null);
        assertThat(values(marked)).contains("one");
        assertThat(marked.getSql()).doesNotContain("plain_ =");
    }

    /** 批量混合三种输入时按主键绑定非空和空值，未提供的行使用原列值。 */
    @ParameterizedTest
    @EnumSource(value = DatabaseType.class, names = {"MYSQL", "POSTGRE_SQL"})
    void batchPreservesUnspecifiedRowsAndBindsEachSelectedBranch(DatabaseType dialect) throws Exception {
        var table = fixture(dialect, "name_", true);
        Row empty = new Row("unchanged", null, null);
        Row cleared = new Row("clear", null, null);
        cleared.markNameNull();
        Row changed = new Row("change", "新名称", "普通值");
        BoundSql bound = bind(table, new UpdateBatchByPrimaryKeySelectiveElementGenerator(),
                Map.of("list", List.of(cleared, changed, empty)));
        String sql = bound.getSql();
        Matcher expression = Pattern.compile("(?is)\\bname_\\s*=\\s*case\\s+id_\\b(.*?)\\bend\\b").matcher(sql);
        assertThat(expression.find()).as("启用列的批量 CASE").isTrue();
        String caseBody = expression.group(1);
        Matcher branch = BRANCH.matcher(caseBody);
        var observed = new java.util.HashMap<Object, Object>();
        while (branch.find()) {
            int absoluteStart = expression.start(1) + branch.start();
            Object id = valueAt(bound, countQuestions(sql, absoluteStart));
            Object value = "?".equals(branch.group(1))
                    ? valueAt(bound, countQuestions(sql, expression.start(1) + branch.start(1)))
                    : "name_".equalsIgnoreCase(branch.group(1)) ? "保留原值" : null;
            observed.put(id, value);
        }
        assertThat(observed).containsOnlyKeys("clear", "change", "unchanged")
                .containsEntry("clear", null).containsEntry("change", "新名称")
                .containsEntry("unchanged", "保留原值");
        assertThat(caseBody).matches("(?is).*\\belse\\s+name_\\s*$");
        Matcher ordinary = Pattern.compile("(?is)\\bplain_\\s*=\\s*case\\s+id_\\b(.*?)\\bend\\b").matcher(sql);
        assertThat(ordinary.find()).as("未启用列的批量 CASE").isTrue();
        String ordinaryBody = ordinary.group(1);
        assertThat(ordinaryBody).matches("(?is)\\s*when\\s+\\?\\s+then\\s+\\?\\s+else\\s+plain_\\s*");
        int ordinaryBranch = countQuestionsInt(sql, ordinary.start(1));
        assertThat(valueAt(bound, ordinaryBranch)).isEqualTo("change");
        assertThat(valueAt(bound, ordinaryBranch + 1)).isEqualTo("普通值");
        assertThat(values(bound)).contains("unchanged", "clear", "change", "普通值");
    }

    /** 批量输入全部未提供时，启用列仍逐行生成保留原值的分支。 */
    @Test
    void batchWithNoProvidedValuesOmitsAssignmentOrKeepsOriginalValue() throws Exception {
        var table = fixture(DatabaseType.MYSQL, "name_", true);
        BoundSql bound = bind(table, new UpdateBatchByPrimaryKeySelectiveElementGenerator(),
                Map.of("list", List.of(new Row("one", null, "保留其他列"))));
        Matcher expression = Pattern.compile("(?is)\\bname_\\s*=\\s*(.*?)(?:,|\\bwhere\\b)").matcher(bound.getSql());
        assertThat(expression.find()).isTrue();
        String value = expression.group(1).trim();
        assertThat(value).matches("(?is)case\\s+id_\\s+when\\s+\\?\\s+then\\s+name_\\s+else\\s+name_\\s+end");
        assertThat(valueAt(bound, countQuestions(bound.getSql(), expression.start(1)))).isEqualTo("one");
        assertThat(values(bound)).contains("one", "保留其他列");
    }

    /** 三种 upsert 的更新分支分别使用实际绑定或 MERGE 来源列实现置空，未标记时不更新。 */
    @ParameterizedTest
    @EnumSource(value = DatabaseType.class, names = {"MYSQL", "POSTGRE_SQL", "DM"})
    void upsertUsesSelectedUpdateBranchAndItsBoundValue(DatabaseType dialect) throws Exception {
        var table = fixture(dialect, "name_", true);
        Row row = new Row("one", null, "其他值");
        BoundSql omitted = bind(table, new InsertOrUpdateSelectiveElementGenerator(), row);
        assertThat(assignment(updatePart(omitted.getSql(), dialect))).isNull();

        row.markNameNull();
        BoundSql cleared = bind(table, new InsertOrUpdateSelectiveElementGenerator(), row);
        assertUpsertValue(cleared, dialect, null);
        assertThat(values(cleared)).contains("one", "其他值");

        row = new Row("one", "更新值", "其他值");
        BoundSql changed = bind(table, new InsertOrUpdateSelectiveElementGenerator(), row);
        assertUpsertValue(changed, dialect, "更新值");
    }

    /** 缺省配置与显式 false 生成相同旧 SQL，标记不会改变关闭列的选择条件。 */
    @Test
    void defaultAndFalsePreserveLegacySelectiveBehavior() throws Exception {
        var omitted = fixture(DatabaseType.MYSQL, null, false);
        var disabled = fixture(DatabaseType.MYSQL, "name_", false);
        for (AbstractXmlElementGenerator generator : List.of(new UpdateByPrimaryKeySelectiveElementGenerator(),
                new UpdateBatchByPrimaryKeySelectiveElementGenerator(), new InsertOrUpdateSelectiveElementGenerator())) {
            assertThat(script(disabled, generator)).isEqualTo(script(omitted, generator));
        }
        Row marked = new Row("one", null, "其他值");
        marked.markNameNull();
        BoundSql single = bind(disabled, new UpdateByPrimaryKeySelectiveElementGenerator(), marked);
        assertThat(assignment(single.getSql())).isNull();
        BoundSql upsert = bind(disabled, new InsertOrUpdateSelectiveElementGenerator(), marked);
        assertThat(assignment(updatePart(upsert.getSql(), DatabaseType.MYSQL))).isNull();
        BoundSql batch = bind(disabled, new UpdateBatchByPrimaryKeySelectiveElementGenerator(),
                Map.of("list", List.of(marked)));
        assertThat(batch.getSql()).doesNotContainPattern("(?i)\\bname_\\s*=");
        BoundSql mixed = bind(disabled, new UpdateBatchByPrimaryKeySelectiveElementGenerator(),
                Map.of("list", List.of(marked, new Row("two", null, null))));
        Matcher legacy = Pattern.compile("(?is)\\bplain_\\s*=\\s*case\\s+id_\\b(.*?)\\bend\\b")
                .matcher(mixed.getSql());
        assertThat(legacy.find()).isTrue();
        assertThat(legacy.group(1)).matches("(?is)\\s*when\\s+\\?\\s+then\\s+\\?\\s*");
        int index = countQuestionsInt(mixed.getSql(), legacy.start(1));
        assertThat(valueAt(mixed, index)).isEqualTo("one");
        assertThat(valueAt(mixed, index + 1)).isEqualTo("其他值");
    }

    /** 仅启用的实体字段生成服务端标记方法，查询方法上的 JsonIgnore 禁止 JSON 读写标记。 */
    @Test
    void modelOnlyExposesIgnoredMarkersForEnabledColumns() throws Exception {
        var enabled = fixture(DatabaseType.MYSQL, "name_", true);
        TopLevelClass model = model(enabled);
        assertThat(model.getMethods()).extracting(org.mybatis.generator.api.dom.java.Method::getName)
                .contains("markNameNull", "isExplicitNullName", "clearNameNull")
                .doesNotContain("markPlainNull", "isExplicitNullPlain");
        var getter = model.getMethods().stream().filter(m -> m.getName().equals("isExplicitNullName"))
                .findFirst().orElseThrow();
        assertThat(getter.getAnnotations()).anyMatch(annotation -> annotation.contains("JsonIgnore"));
        assertThat(model.getMethods()).extracting(org.mybatis.generator.api.dom.java.Method::getName)
                .doesNotContain("setExplicitNullName");
        assertThat(model(fixture(DatabaseType.MYSQL, null, false)).getMethods())
                .extracting(org.mybatis.generator.api.dom.java.Method::getName)
                .doesNotContain("markNameNull", "isExplicitNullName", "clearNameNull");
    }

    /** 真实生成实体在内存编译后拒绝 JSON 设置标记，服务端调用标记和清除方法仍然生效。 */
    @Test
    void generatedEntityCompilesAndIgnoresJsonMarker() throws Exception {
        var table = fixture(DatabaseType.MYSQL, "name_", true);
        ((PluginAggregator) table.getContext().getPlugins()).addPlugin(new JavaClientGeneratePlugins());
        TopLevelClass model = model(table);
        Class<?> type = compileModel(model);
        ObjectMapper mapper = new ObjectMapper();
        Object entity = mapper.readValue("{\"name\":\"原值\",\"explicitNullName\":true}", type);
        assertThat(type.getMethod("getName").invoke(entity)).isEqualTo("原值");
        assertThat(type.getMethod("isExplicitNullName").invoke(entity)).isEqualTo(false);
        type.getMethod("markNameNull").invoke(entity);
        assertThat(type.getMethod("getName").invoke(entity)).isNull();
        assertThat(type.getMethod("isExplicitNullName").invoke(entity)).isEqualTo(true);
        assertThat(mapper.writeValueAsString(entity)).doesNotContain("explicitNullName");
        mapper.readerForUpdating(entity).readValue("{\"explicitNullName\":false}");
        assertThat(type.getMethod("isExplicitNullName").invoke(entity)).isEqualTo(true);
        type.getMethod("clearNameNull").invoke(entity);
        assertThat(type.getMethod("isExplicitNullName").invoke(entity)).isEqualTo(false);

        var jackson3 = tools.jackson.databind.json.JsonMapper.builder().build();
        Object jackson3Entity = jackson3.readValue("{\"name\":\"原值\",\"explicitNullName\":true}", type);
        assertThat(type.getMethod("getName").invoke(jackson3Entity)).isEqualTo("原值");
        assertThat(type.getMethod("isExplicitNullName").invoke(jackson3Entity)).isEqualTo(false);
        type.getMethod("markNameNull").invoke(jackson3Entity);
        assertThat(jackson3.writeValueAsString(jackson3Entity)).doesNotContain("explicitNullName");
        jackson3.readerForUpdating(jackson3Entity).readValue("{\"explicitNullName\":false}");
        assertThat(type.getMethod("isExplicitNullName").invoke(jackson3Entity)).isEqualTo(true);
    }

    /** 启用配置时插件篡改或否决受保护语句必须失败，关闭时保留原插件行为。 */
    @Test
    void protectedStatementsRejectPluginMutationsAndVeto() throws Exception {
        for (boolean veto : List.of(false, true)) {
            for (int kind = 0; kind < 3; kind++) {
                var enabled = fixture(DatabaseType.MYSQL, "name_", true);
                ((PluginAggregator) enabled.getContext().getPlugins()).addPlugin(new SqlChangingPlugin(veto));
                AbstractXmlElementGenerator generator = generator(kind);
                assertThatThrownBy(() -> script(enabled, generator))
                        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("显式置空");
            }
        }
        var disabled = fixture(DatabaseType.MYSQL, null, false);
        ((PluginAggregator) disabled.getContext().getPlugins()).addPlugin(new SqlChangingPlugin(false));
        assertThat(script(disabled, new UpdateBatchByPrimaryKeySelectiveElementGenerator()))
                .contains("plugin_changed");
    }

    /** 文档插件删除或篡改每种受保护语句时拒绝生成，非受保护节点变更仍允许。 */
    @Test
    void documentPluginCannotRemoveOrChangeProtectedStatements() throws Exception {
        for (int kind = 0; kind < 3; kind++) {
            for (boolean remove : List.of(true, false)) {
                var table = fixture(DatabaseType.MYSQL, "name_", true);
                String id = switch (kind) {
                    case 0 -> table.getUpdateByPrimaryKeySelectiveStatementId();
                    case 1 -> table.getUpdateBatchStatementId();
                    case 2 -> table.getInsertOrUpdateStatementId();
                    default -> throw new IllegalStateException("未知测试语句");
                };
                ((PluginAggregator) table.getContext().getPlugins()).addPlugin(new SqlChangingPlugin.DocumentChangingPlugin(id, remove));
                assertThatThrownBy(() -> mapperDocument(table))
                        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("显式置空");
            }
        }
        var table = fixture(DatabaseType.MYSQL, "name_", true);
        ((PluginAggregator) table.getContext().getPlugins()).addPlugin(new SqlChangingPlugin.DocumentChangingPlugin(null, false));
        assertThat(mapperDocument(table).getRootElement().getElements()).isNotEmpty();
    }

    /** XML 中非布尔配置必须被拒绝，不能静默降级成 false。 */
    @ParameterizedTest
    @ValueSource(strings = {"", "yes", "1", "TRUE", " true "})
    void invalidBooleanConfigurationIsRejected(String value) throws Exception {
        String xml = fixtureXml().replace("</table>",
                "<columnOverride column=\"name_\" explicitNull=\"" + value + "\"/></table>");
        assertThatThrownBy(() -> parse(xml)).isInstanceOf(Exception.class).hasMessageContaining("explicitNull");
    }

    /** XML 中 true 和 false 被解析为对应配置，不因缺省语义混淆。 */
    @Test
    void parsesExplicitBooleanConfiguration() throws Exception {
        for (boolean value : List.of(true, false)) {
            String xml = fixtureXml().replace("</table>",
                    "<columnOverride column=\"name_\" explicitNull=\"" + value + "\"/></table>");
            assertThat(parse(xml).getTableConfigurations().get(0).getColumnOverride("name_").isExplicitNull())
                    .isEqualTo(value);
        }
    }

    /** 不存在的列和主键不能启用置空，应在内省表初始化时明确失败。 */
    @ParameterizedTest
    @ValueSource(strings = {"missing_", "id_"})
    void invalidColumnsAreRejected(String column) {
        assertThatThrownBy(() -> fixture(DatabaseType.MYSQL, column, true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(column);
    }

    /** 非空列、生成列和重复配置不得启用显式置空，均应在内省表初始化时失败。 */
    @ParameterizedTest
    @ValueSource(strings = {"nonnullable", "generated", "duplicate"})
    void rejectsNonNullableGeneratedAndDuplicatedColumns(String mode) {
        assertThatThrownBy(() -> fixture(DatabaseType.MYSQL, "name_", true, mode))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name_");
    }

    private static IntrospectedTableMyBatis3Impl fixture(DatabaseType dialect, String overrideName, boolean enabled)
            throws Exception {
        return fixture(dialect, overrideName, enabled, "");
    }

    private static IntrospectedTableMyBatis3Impl fixture(DatabaseType dialect, String overrideName,
                                                         boolean enabled, String mode) throws Exception {
        Context context = parse(fixtureXml());
        var plugins = Context.class.getDeclaredField("pluginAggregator");
        plugins.setAccessible(true);
        plugins.set(context, new PluginAggregator());
        var config = context.getTableConfigurations().get(0);
        config.getAdditionalDbTypes().clear();
        config.getAdditionalDbTypes().add(dialect);
        if (overrideName != null) {
            ColumnOverride override = new ColumnOverride(overrideName);
            override.setExplicitNull(enabled);
            config.addColumnOverride(override);
            if ("duplicate".equals(mode)) {
                ColumnOverride duplicate = new ColumnOverride(overrideName);
                duplicate.setExplicitNull(true);
                config.addColumnOverride(duplicate);
            }
        }
        var table = (IntrospectedTableMyBatis3Impl) ObjectFactory.createIntrospectedTable(config,
                new FullyQualifiedTable(null, null, "article_", "Article", null, true,
                        null, null, null, false, null, context), context);
        table.setRemarks("文章");
        table.addColumn(column("id_", "id", false));
        IntrospectedColumn name = column("name_", "name", !"nonnullable".equals(mode));
        name.setGeneratedColumn("generated".equals(mode));
        table.addColumn(name);
        table.addColumn(column("plain_", "plain", true));
        table.addPrimaryKeyColumn("id_");
        table.initialize();
        table.setRules(new FlatModelRules(table));
        return table;
    }

    private static IntrospectedColumn column(String name, String property, boolean nullable) {
        var column = new IntrospectedColumn();
        column.setActualColumnName(name);
        column.setJavaProperty(property);
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());
        column.setJdbcType(Types.VARCHAR);
        column.setJdbcTypeName("VARCHAR");
        column.setNullable(nullable);
        column.setLength(128);
        column.setRemarks("测试字段");
        return column;
    }

    private static String fixtureXml() throws Exception {
        try (var stream = ExplicitNullSqlGenerationTest.class.getResourceAsStream("/dict-prefetch-generator.xml")) {
            assertThat(stream).as("离线生成配置资源").isNotNull();
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Context parse(String xml) throws Exception {
        return new ConfigurationParser(new ArrayList<>()).parseConfiguration(new StringReader(xml))
                .getContexts().get(0);
    }

    private static TopLevelClass model(IntrospectedTableMyBatis3Impl table) {
        var generator = new BaseRecordGenerator("src");
        generator.setContext(table.getContext());
        generator.setIntrospectedTable(table);
        generator.setProgressCallback(new ProgressCallback() { });
        generator.setWarnings(new ArrayList<>());
        return (TopLevelClass) generator.getCompilationUnits().get(0);
    }

    private static Class<?> compileModel(TopLevelClass model) throws Exception {
        String name = model.getType().getFullyQualifiedName();
        String source = new TopLevelClassRenderer().render(model);
        var compiler = ToolProvider.getSystemJavaCompiler();
        assertThat(compiler).as("必须使用完整 JDK").isNotNull();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        Map<String, ByteArrayOutputStream> outputs = new HashMap<>();
        try (var manager = new ForwardingJavaFileManager<StandardJavaFileManager>(
                compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            @Override
            public JavaFileObject getJavaFileForOutput(Location location, String className,
                                                       JavaFileObject.Kind kind, FileObject sibling) {
                var bytes = new ByteArrayOutputStream();
                outputs.put(className, bytes);
                return new SimpleJavaFileObject(URI.create("memory:///" + className.replace('.', '/') + kind.extension),
                        kind) {
                    @Override
                    public OutputStream openOutputStream() {
                        return bytes;
                    }
                };
            }
        }) {
            JavaFileObject input = new SimpleJavaFileObject(
                    URI.create("string:///" + name.replace('.', '/') + JavaFileObject.Kind.SOURCE.extension),
                    JavaFileObject.Kind.SOURCE) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return source;
                }
            };
            assertThat(compiler.getTask(null, manager, diagnostics,
                    List.of("-classpath", System.getProperty("java.class.path")), null, List.of(input)).call())
                    .withFailMessage("实体内存编译失败：%s%n%s", diagnostics.getDiagnostics(), source).isTrue();
        }
        ClassLoader loader = new ClassLoader(ExplicitNullSqlGenerationTest.class.getClassLoader()) {
            @Override
            protected Class<?> findClass(String className) throws ClassNotFoundException {
                ByteArrayOutputStream bytes = outputs.get(className);
                if (bytes == null) {
                    return super.findClass(className);
                }
                byte[] content = bytes.toByteArray();
                return defineClass(className, content, 0, content.length);
            }
        };
        return loader.loadClass(name);
    }

    private static Document mapperDocument(IntrospectedTableMyBatis3Impl table) {
        var generator = new XMLMapperGenerator();
        generator.setContext(table.getContext());
        generator.setIntrospectedTable(table);
        generator.setProgressCallback(new ProgressCallback() { });
        generator.setWarnings(new ArrayList<>());
        return generator.getDocument();
    }

    private static String script(IntrospectedTableMyBatis3Impl table, AbstractXmlElementGenerator generator) {
        generator.setContext(table.getContext());
        generator.setIntrospectedTable(table);
        generator.setProgressCallback(new ProgressCallback() { });
        generator.setWarnings(new ArrayList<>());
        XmlElement root = new XmlElement("mapper");
        generator.addElements(root);
        assertThat(root.getElements()).hasSize(1);
        XmlElement statement = (XmlElement) root.getElements().get(0);
        ElementRenderer renderer = new ElementRenderer();
        return "<script>" + statement.getElements().stream()
                .flatMap(element -> element.accept(renderer)).collect(Collectors.joining("\n")) + "</script>";
    }

    private static BoundSql bind(IntrospectedTableMyBatis3Impl table, AbstractXmlElementGenerator generator,
                                 Object parameter) {
        Configuration configuration = new Configuration();
        configuration.setDatabaseId(table.getTableConfiguration().getAdditionalDbTypes().iterator().next().getCode());
        return new XMLLanguageDriver().createSqlSource(configuration, script(table, generator), Object.class)
                .getBoundSql(parameter);
    }

    private static Matcher assignment(String sql) {
        Matcher matcher = ASSIGNMENT.matcher(sql);
        return matcher.find() ? matcher : null;
    }

    private static void assertAssignmentValue(BoundSql bound, Object expected) {
        Matcher matcher = assignment(bound.getSql());
        assertThat(matcher).as("目标列更新赋值").isNotNull();
        assertThat(assignmentValue(bound, matcher)).isEqualTo(expected);
    }

    private static void assertUpsertValue(BoundSql bound, DatabaseType dialect, Object expected) {
        String sql = bound.getSql();
        String update = updatePart(sql, dialect);
        Matcher matcher = assignment(update);
        assertThat(matcher).as("目标列 upsert 更新赋值").isNotNull();
        if ("s.name".equalsIgnoreCase(matcher.group(1))) {
            Matcher source = Pattern.compile("(?i)\\?\\s+as\\s+name\\b").matcher(sql);
            assertThat(source.find()).as("MERGE 来源列必须绑定目标属性").isTrue();
            assertThat(valueAt(bound, countQuestions(sql, source.start()))).isEqualTo(expected);
        } else {
            int offset = sql.indexOf(update) + matcher.start(1);
            Object actual = "?".equals(matcher.group(1))
                    ? valueAt(bound, countQuestions(sql, offset)) : null;
            assertThat(actual).isEqualTo(expected);
        }
    }

    private static Object assignmentValue(BoundSql bound, Matcher matcher) {
        return "?".equals(matcher.group(1))
                ? valueAt(bound, countQuestions(bound.getSql(), matcher.start(1))) : null;
    }

    private static String updatePart(String sql, DatabaseType dialect) {
        String lower = sql.toLowerCase(java.util.Locale.ROOT);
        String start = dialect == DatabaseType.MYSQL ? "on duplicate key update"
                : dialect == DatabaseType.POSTGRE_SQL ? "do update" : "update set";
        int index = lower.indexOf(start);
        assertThat(index).as("upsert 更新子句").isGreaterThanOrEqualTo(0);
        int end = dialect == DatabaseType.DM ? lower.indexOf("when not matched", index) : sql.length();
        assertThat(end).as("upsert 更新子句结束位置").isGreaterThan(index);
        return sql.substring(index, end);
    }

    private static long countQuestions(String sql, int end) {
        return sql.substring(0, end).chars().filter(character -> character == '?').count();
    }

    private static int countQuestionsInt(String sql, int end) {
        return Math.toIntExact(countQuestions(sql, end));
    }

    private static AbstractXmlElementGenerator generator(int kind) {
        return switch (kind) {
            case 0 -> new UpdateByPrimaryKeySelectiveElementGenerator();
            case 1 -> new UpdateBatchByPrimaryKeySelectiveElementGenerator();
            case 2 -> new InsertOrUpdateSelectiveElementGenerator();
            default -> throw new IllegalArgumentException("未知测试语句");
        };
    }

    private static Object valueAt(BoundSql bound, long index) {
        String property = bound.getParameterMappings().get(Math.toIntExact(index)).getProperty();
        if (bound.hasAdditionalParameter(property)) {
            return bound.getAdditionalParameter(property);
        }
        return new Configuration().newMetaObject(bound.getParameterObject()).getValue(property);
    }

    private static List<Object> values(BoundSql bound) {
        List<Object> result = new ArrayList<>();
        for (int i = 0; i < bound.getParameterMappings().size(); i++) {
            result.add(valueAt(bound, i));
        }
        return result;
    }

    /**
     * 模拟插件在语句回调中篡改或否决输出。
     *
     * @author vgosoft-agent
     */
    public static class SqlChangingPlugin extends PluginAdapter {
        private final boolean veto;

        SqlChangingPlugin(boolean veto) {
            this.veto = veto;
        }

        /**
         * 模拟表级文档插件删除、篡改指定语句或增加无关节点。
         *
         * @author vgosoft-agent
         */
        public static class DocumentChangingPlugin extends PluginAdapter {
            private final String id;
            private final boolean remove;

            DocumentChangingPlugin(String id, boolean remove) {
                this.id = id;
                this.remove = remove;
            }

            @Override
            public boolean validate(List<String> warnings) {
                return true;
            }

            @Override
            public boolean sqlMapDocumentGenerated(Document document, AbstractIntrospectedTable table) {
                if (id == null) {
                    document.getRootElement().addElement(new XmlElement("sql"));
                    return true;
                }
                var elements = document.getRootElement().getElements();
                XmlElement target = elements.stream().filter(XmlElement.class::isInstance)
                        .map(XmlElement.class::cast)
                        .filter(element -> element.getAttributes().stream()
                                .anyMatch(attribute -> "id".equals(attribute.getName()) && id.equals(attribute.getValue())))
                        .findFirst().orElseThrow(() -> new AssertionError("缺少受保护语句：" + id));
                if (remove) {
                    elements.remove(target);
                } else {
                    target.addElement(new TextElement("plugin_changed"));
                }
                return true;
            }
        }

        @Override
        public boolean validate(List<String> warnings) {
            return true;
        }

        @Override
        public boolean sqlMapUpdateByPrimaryKeySelectiveElementGenerated(XmlElement element,
                                                                         AbstractIntrospectedTable table) {
            return change(element);
        }

        @Override
        public boolean sqlMapUpdateBatchElementGenerated(XmlElement element, AbstractIntrospectedTable table) {
            return change(element);
        }

        @Override
        public boolean sqlMapInsertOrUpdateSelectiveElementGenerated(XmlElement element,
                                                                      AbstractIntrospectedTable table) {
            return change(element);
        }

        private boolean change(XmlElement element) {
            if (veto) {
                return false;
            }
            element.addElement(new TextElement("plugin_changed"));
            return true;
        }
    }

    /**
     * 模拟生成实体的公开标记接口，供 MyBatis 表达式与参数绑定共同使用。
     *
     * @author vgosoft-agent
     */
    public static class Row {
        private final String id;
        private String name;
        private final String plain;
        private boolean explicitNullName;

        Row(String id, String name, String plain) {
            this.id = id;
            this.name = name;
            this.plain = plain;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getPlain() {
            return plain;
        }

        public boolean isExplicitNullName() {
            return explicitNullName;
        }

        public void markNameNull() {
            name = null;
            explicitNullName = true;
        }
    }
}
