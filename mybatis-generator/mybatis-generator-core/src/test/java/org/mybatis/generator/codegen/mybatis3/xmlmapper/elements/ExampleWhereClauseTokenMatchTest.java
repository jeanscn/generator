package org.mybatis.generator.codegen.mybatis3.xmlmapper.elements;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.FullyQualifiedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.xml.VisitableElement;
import org.mybatis.generator.api.dom.xml.XmlElement;
import org.mybatis.generator.api.dom.xml.render.ElementRenderer;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.config.ColumnOverride;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.JavaModelGeneratorConfiguration;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.TableConfiguration;
import org.mybatis.generator.internal.PluginAggregator;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link ExampleWhereClauseElementGenerator} 多值匹配 TOKEN_ANY/TOKEN_NONE/TOKEN_COUNT
 * 方言分支渲染测试：三组拼接/长度方言、守卫显式失败、NONE 的空字段命中与绑定参数计数。
 * 多值列经 {@code columnOverride.multiValue} 声明，Map 模拟 criterion 触发各 when 分支。
 *
 * @author vgosoft-agent
 */
class ExampleWhereClauseTokenMatchTest {

    private static List<Map<String, Object>> tokens(String... values) {
        List<Map<String, Object>> tokens = new ArrayList<>();
        for (String value : values) {
            tokens.add(Map.of("value", "%," + value + ",%",
                    "sqlServerValue", "%," + value + ",%"));
        }
        return tokens;
    }

    private static Map<String, Object> anyCriterion(String... values) {
        return Map.of("tokenAnyValue", true, "condition", "t.tags_", "value", tokens(values));
    }

    private static Map<String, Object> noneCriterion(String... values) {
        return Map.of("tokenNoneValue", true, "condition", "t.tags_", "value", tokens(values));
    }

    private static Map<String, Object> countCriterion(int count) {
        return Map.of("tokenCountValue", true, "condition", "t.tags_", "value", count);
    }

    @Test
    void shouldRenderTokenAnyPredicateForEachDialect() {
        for (String databaseId : List.of("mysql", "mariadb")) {
            BoundSql boundSql = render(databaseId, anyCriterion("a", "b"));
            assertThat(normalize(boundSql.getSql()).replaceAll("\\s+", ""))
                    .contains("concat(',',t.tags_,',')like?escape'!'orconcat(',',t.tags_,',')like?escape'!'");
            assertThat(boundSql.getParameterMappings()).hasSize(2);
        }
        for (String databaseId : List.of("postgresql", "h2", "oracle", "db2", "dm")) {
            BoundSql boundSql = render(databaseId, anyCriterion("a", "b"));
            assertThat(normalize(boundSql.getSql()).replaceAll("\\s+", ""))
                    .contains("(','||t.tags_||',')like?escape'!'or(','||t.tags_||',')like?escape'!'");
            assertThat(boundSql.getParameterMappings()).hasSize(2);
        }
        for (String databaseId : List.of("sqlserver", "sqlserver2005")) {
            BoundSql boundSql = render(databaseId, anyCriterion("a", "b"));
            assertThat(normalize(boundSql.getSql()).replaceAll("\\s+", ""))
                    .contains("(','+t.tags_+',')like?escape'!'or(','+t.tags_+',')like?escape'!'");
            assertThat(boundSql.getParameterMappings()).hasSize(2);
            assertThat(boundSql.getParameterMappings().get(0).getProperty()).endsWith("sqlServerValue");
        }
    }

    @Test
    void shouldRenderTokenNoneWithNullFallbackForEachDialect() {
        BoundSql mysql = render("mysql", noneCriterion("a", "b"));
        assertThat(normalize(mysql.getSql()).replaceAll("\\s+", ""))
                .contains("(t.tags_isnullor((t.tags_isnullorconcat(',',t.tags_,',')notlike?escape'!')"
                        + "and(t.tags_isnullorconcat(',',t.tags_,',')notlike?escape'!')))");
        assertThat(mysql.getParameterMappings()).hasSize(2);

        BoundSql pg = render("postgresql", noneCriterion("a"));
        assertThat(normalize(pg.getSql()).replaceAll("\\s+", ""))
                .contains("(t.tags_isnullor((t.tags_isnullor(','||t.tags_||',')notlike?escape'!')))");

        BoundSql mssql = render("sqlserver", noneCriterion("a"));
        assertThat(normalize(mssql.getSql()).replaceAll("\\s+", ""))
                .contains("(t.tags_isnullor((t.tags_isnullor(','+t.tags_+',')notlike?escape'!')))");
        assertThat(mssql.getParameterMappings().get(0).getProperty()).endsWith("sqlServerValue");
    }

    @Test
    void shouldRenderTokenCountExpressionForEachDialect() {
        BoundSql mysql = render("mysql", countCriterion(2));
        assertThat(normalize(mysql.getSql()))
                .contains("char_length(t.tags_) - char_length(replace(t.tags_, ',', '')) + 1 = ?");
        BoundSql pg = render("postgresql", countCriterion(3));
        assertThat(normalize(pg.getSql()))
                .contains("length(t.tags_) - length(replace(t.tags_, ',', '')) + 1 = ?");
        BoundSql mssql = render("sqlserver", countCriterion(1));
        assertThat(normalize(mssql.getSql()))
                .contains("len(t.tags_) - len(replace(t.tags_, ',', '')) + 1 = ?");
        // 个数比较值经参数绑定，每项一个参数
        assertThat(mysql.getParameterMappings()).hasSize(1);
        assertThat(mysql.getParameterMappings().get(0).getProperty()).endsWith(".value");
    }

    @Test
    void shouldRenderExactAsTokenLikesAndCount() {
        // EXACT 由解析层产出 n 个 TOKEN_LIKE + 1 个 TOKEN_COUNT：逐项 AND 加个数相等
        BoundSql boundSql = render("mysql", List.of(
                Map.of("tokenLikeValue", true, "condition", "t.tags_",
                        "value", "%,a,%", "secondValue", "%,a!,%"),
                Map.of("tokenLikeValue", true, "condition", "t.tags_",
                        "value", "%,b,%", "secondValue", "%,b!,%"),
                countCriterion(2)));
        String sql = normalize(boundSql.getSql()).replaceAll("\\s+", "");
        assertThat(sql).contains(
                "concat(',',t.tags_,',')like?escape'!'andconcat(',',t.tags_,',')like?escape'!'"
                        + "andchar_length(t.tags_)-char_length(replace(t.tags_,',',''))+1=?");
        assertThat(boundSql.getParameterMappings()).hasSize(3);
    }

    @Test
    void shouldFailAtSqlBuildForUnsupportedDialects() {
        for (String databaseId : new String[]{null, "other", "sqlite", "kingbasees"}) {
            assertThatThrownBy(() -> render(databaseId, anyCriterion("a")))
                    .satisfies(e -> assertThat(causeMessages(e)).contains("TOKEN_ANY"));
            assertThatThrownBy(() -> render(databaseId, noneCriterion("a")))
                    .satisfies(e -> assertThat(causeMessages(e)).contains("TOKEN_NONE"));
            assertThatThrownBy(() -> render(databaseId, countCriterion(1)))
                    .satisfies(e -> assertThat(causeMessages(e)).contains("TOKEN_COUNT"));
        }
    }

    @Test
    void shouldEmitTokenBranchesWithoutLiteralLikeForMultiValueOnlyTable() {
        // 仅多值列、无组合条件：token 族分支齐备，字面 LIKE 分支不出现（原门控不变）
        String fragment = whereClauseXml(multiValueTable(), false);
        assertThat(fragment).contains("criterion.tokenLikeValue", "criterion.tokenAnyValue",
                "criterion.tokenNoneValue", "criterion.tokenCountValue");
        assertThat(fragment).doesNotContain("criterion.literalLikeValue");
    }

    @Test
    void shouldKeepBranchesOrderedBetweenNoValueAndSingleValue() {
        String fragment = whereClauseXml(multiValueTable(), false);
        int noValue = fragment.indexOf("criterion.noValue");
        int tokenLike = fragment.indexOf("criterion.tokenLikeValue");
        int tokenAny = fragment.indexOf("criterion.tokenAnyValue");
        int tokenNone = fragment.indexOf("criterion.tokenNoneValue");
        int tokenCount = fragment.indexOf("criterion.tokenCountValue");
        int singleValue = fragment.indexOf("criterion.singleValue");
        assertThat(noValue).isLessThan(tokenLike);
        assertThat(tokenLike).isLessThan(tokenAny);
        assertThat(tokenAny).isLessThan(tokenNone);
        assertThat(tokenNone).isLessThan(tokenCount);
        assertThat(tokenCount).isLessThan(singleValue);
        assertThat(fragment).contains(
                "@com.vgosoft.mybatis.query.QueryDialectGuard@unsupported(_databaseId, 'TOKEN_ANY')",
                "@com.vgosoft.mybatis.query.QueryDialectGuard@unsupported(_databaseId, 'TOKEN_NONE')",
                "@com.vgosoft.mybatis.query.QueryDialectGuard@unsupported(_databaseId, 'TOKEN_COUNT')");
    }

    @Test
    void shouldNotEmitTokenBranchesWhenGateNotSatisfied() {
        String fragment = whereClauseXml(tableWithoutGate(), false);
        assertThat(fragment).doesNotContain("tokenLikeValue", "tokenAnyValue",
                "tokenNoneValue", "tokenCountValue", "literalLikeValue");
    }

    @Test
    void shouldRenderTokenAnyAtomInsideOptionGroup() {
        // 分组原子走共享片段：多值 ANY 在组内同样按方言渲染
        BoundSql boundSql = render("mysql",
                List.of(Map.of("groupValue", true,
                        "orGroups", List.of(List.of(anyCriterion("a", "b"))))),
                whereClauseXml(optionTable(), false));
        String sql = normalize(boundSql.getSql()).replaceAll("\\s+", "");
        assertThat(sql).contains("((concat(',',t.tags_,',')like?escape'!'orconcat(',',t.tags_,',')like?escape'!'))");
        assertThat(boundSql.getParameterMappings()).hasSize(2);
    }

    // ===== 夹具与渲染 =====

    private Context context() {
        Context context = new Context(ModelType.CONDITIONAL);
        try {
            var plugins = Context.class.getDeclaredField("pluginAggregator");
            plugins.setAccessible(true);
            plugins.set(context, new PluginAggregator());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return context;
    }

    /**
     * 仅声明多值列的表：hasTokenMatchConditions 经多值列项成立，无组合条件。
     */
    private IntrospectedTableMyBatis3Impl multiValueTable() {
        Context context = context();
        JavaModelGeneratorConfiguration model = new JavaModelGeneratorConfiguration(context);
        model.setTargetPackage("sample.pojo");
        model.setTargetProject("target/test-project");
        context.setJavaModelGeneratorConfiguration(model);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        tc.setTableName("record_");
        ColumnOverride override = new ColumnOverride("tags_");
        override.setMultiValue(true);
        tc.addColumnOverride(override);
        IntrospectedTableMyBatis3Impl table = new IntrospectedTableMyBatis3Impl();
        table.setContext(context);
        table.setTableConfiguration(tc);
        table.setFullyQualifiedTable(new FullyQualifiedTable(null, null, "record_", "Record", null,
                false, null, null, null, false, null, context));
        table.setExampleWhereClauseId("Example_Where_Clause");
        table.setMyBatis3UpdateByExampleWhereClauseId("Update_By_Example_Where_Clause");
        table.addColumn(characterColumn(context));
        tc.updateMultiValueColumns(table);
        return table;
    }

    /**
     * 不满足任一门控项的表：无组合条件、无多值列、无 Controller 字符列条件。
     */
    private IntrospectedTableMyBatis3Impl tableWithoutGate() {
        Context context = context();
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        tc.setTableName("record_");
        IntrospectedTableMyBatis3Impl table = new IntrospectedTableMyBatis3Impl();
        table.setContext(context);
        table.setTableConfiguration(tc);
        table.setExampleWhereClauseId("Example_Where_Clause");
        table.setMyBatis3UpdateByExampleWhereClauseId("Update_By_Example_Where_Clause");
        table.addColumn(characterColumn(context));
        tc.updateMultiValueColumns(table);
        return table;
    }

    /**
     * 选项型组合条件表：分组谓词引用共享片段，多值门控经组合条件项成立。
     */
    private IntrospectedTableMyBatis3Impl optionTable() {
        Context context = context();
        JavaModelGeneratorConfiguration model = new JavaModelGeneratorConfiguration(context);
        model.setTargetPackage("sample.pojo");
        model.setTargetProject("target/test-project");
        context.setJavaModelGeneratorConfiguration(model);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        tc.setTableName("record_");
        org.mybatis.generator.config.VoGeneratorConfiguration vo =
                new org.mybatis.generator.config.VoGeneratorConfiguration(context, tc);
        org.mybatis.generator.config.VoViewGeneratorConfiguration view =
                new org.mybatis.generator.config.VoViewGeneratorConfiguration(context, tc);
        view.getQueryColumns().add("state_group");
        org.mybatis.generator.config.QueryColumnConfiguration condition =
                new org.mybatis.generator.config.QueryColumnConfiguration(tc);
        condition.setQueryType("condition");
        condition.setKey("state_group");
        org.mybatis.generator.config.ConditionOptionConfiguration clear =
                new org.mybatis.generator.config.ConditionOptionConfiguration();
        clear.setValue("all");
        clear.setClear(true);
        org.mybatis.generator.config.ConditionOptionConfiguration done =
                new org.mybatis.generator.config.ConditionOptionConfiguration();
        done.setValue("done");
        condition.getConditionOptionConfigurations().add(clear);
        condition.getConditionOptionConfigurations().add(done);
        view.addQueryColumnConfigurations(condition);
        vo.setVoViewConfiguration(view);
        tc.setVoGeneratorConfiguration(vo);
        IntrospectedTableMyBatis3Impl table = new IntrospectedTableMyBatis3Impl();
        table.setContext(context);
        table.setTableConfiguration(tc);
        table.setExampleWhereClauseId("Example_Where_Clause");
        table.setMyBatis3UpdateByExampleWhereClauseId("Update_By_Example_Where_Clause");
        table.addColumn(characterColumn(context));
        tc.updateMultiValueColumns(table);
        return table;
    }

    private IntrospectedColumn characterColumn(Context context) {
        IntrospectedColumn column = new IntrospectedColumn();
        column.setContext(context);
        column.setActualColumnName("tags_");
        column.setJavaProperty("tags");
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());
        column.setJdbcTypeName("VARCHAR");
        column.setJdbcType(Types.VARCHAR);
        return column;
    }

    private String whereClauseXml(IntrospectedTableMyBatis3Impl table, boolean forUpdate) {
        ExampleWhereClauseElementGenerator generator = new ExampleWhereClauseElementGenerator(forUpdate);
        generator.setContext(context());
        generator.setIntrospectedTable(table);
        XmlElement parent = new XmlElement("mapper");
        generator.addElements(parent);
        ElementRenderer renderer = new ElementRenderer();
        StringBuilder sb = new StringBuilder();
        for (VisitableElement element : parent.getElements()) {
            element.accept(renderer).forEach(line -> sb.append(line).append('\n'));
        }
        return sb.toString();
    }

    private BoundSql render(String databaseId, Map<String, Object> criterion) {
        return render(databaseId, List.of(criterion), whereClauseXml(multiValueTable(), false));
    }

    private BoundSql render(String databaseId, List<Map<String, Object>> criteria) {
        return render(databaseId, criteria, whereClauseXml(multiValueTable(), false));
    }

    private BoundSql render(String databaseId, List<Map<String, Object>> criteria, String xml) {
        Configuration configuration = new Configuration();
        if (databaseId != null) {
            configuration.setDatabaseId(databaseId);
        }
        String mapper = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
                <mapper namespace="t.T">
                %s
                <select id="s" resultType="map">
                <include refid="Example_Where_Clause"/>
                </select>
                </mapper>
                """.formatted(xml);
        XMLMapperBuilder builder = new XMLMapperBuilder(
                new ByteArrayInputStream(mapper.getBytes(StandardCharsets.UTF_8)),
                configuration, "token-match-dialect-test.xml", configuration.getSqlFragments());
        builder.parse();
        MappedStatement statement = configuration.getMappedStatement("t.T.s");
        Map<String, Object> parameter = Map.of("oredCriteria",
                List.of(Map.of("valid", true, "criteria", criteria)));
        return statement.getBoundSql(parameter);
    }

    private String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").trim();
    }

    private String causeMessages(Throwable throwable) {
        StringBuilder sb = new StringBuilder();
        for (Throwable e = throwable; e != null; e = e.getCause()) {
            sb.append(e.getClass().getSimpleName()).append(':').append(String.valueOf(e.getMessage())).append('|');
        }
        return sb.toString();
    }
}
