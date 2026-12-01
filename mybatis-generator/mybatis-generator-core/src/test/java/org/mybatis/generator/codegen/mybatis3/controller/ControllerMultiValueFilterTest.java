package org.mybatis.generator.codegen.mybatis3.controller;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.Method;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.codegen.mybatis3.controller.elements.ExportElementGenerator;
import org.mybatis.generator.codegen.mybatis3.controller.elements.ListElementGenerator;
import org.mybatis.generator.config.ColumnOverride;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.JavaModelGeneratorConfiguration;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.TableConfiguration;
import org.mybatis.generator.config.VoGeneratorConfiguration;
import org.mybatis.generator.config.VoRequestGeneratorConfiguration;
import org.mybatis.generator.internal.DefaultCommentGenerator;
import org.mybatis.generator.internal.PluginAggregator;
import org.mybatis.generator.internal.rules.ConditionalModelRules;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * G04 验收：buildExample 字符列去 regexp 化与 list/export 的 {@code parseFilter} 接线。
 * <ul>
 * <li>多值列恒输出 {@code andBoundCondition(MultiValueConditions.any(...))}，不再判断逗号；</li>
 * <li>非多值字符列保留含逗号分流：逗号走同一 {@code any(...)}，无逗号走原等值方法；</li>
 * <li>listPost/exportPost 以 {@code FilterParseResult} 承载可信 SQL 与绑定条件，
 * ViewVo 类引用存在与否分别输出 {@code XxxViewVo.class}/{@code null}；</li>
 * <li>有 ViewVo 时：门控成立接线 {@code conditions()} 到 {@code andBoundCondition(BoundCondition)}；
 * 门控不成立则输出非空即抛 {@code IllegalStateException} 的守卫，不静默丢弃条件。</li>
 * </ul>
 *
 * @author vgosoft-agent
 */
class ControllerMultiValueFilterTest {

    // ===== buildExample 字符列发射 =====

    @Test
    void shouldEmitAnyForMultiValueColumnWithoutCommaCheck() {
        Method method = new Method("buildExample");
        TopLevelClass output = new TopLevelClass("sample.Controller");
        generator("r").addCharacterColumnCondition(method, output,
                characterColumn("tags_", "tags", true), "recordVo", "getTags", "andTagsEqualTo");
        String body = String.join("\n", method.getBodyLines());
        assertThat(body).contains("criteria.andBoundCondition(MultiValueConditions.any(\"r.tags_\", recordVo.getTags()));");
        assertThat(body).doesNotContain("SymbolConstants.COMMA", "andTagsEqualTo", "Regexp",
                "commaSeparatedValuesPattern");
        assertImported(output, "com.vgosoft.web.utils.MultiValueConditions");
        assertNotImported(output, "com.vgosoft.core.constant.SymbolConstants");
    }

    @Test
    void shouldEmitCommaBranchForPlainCharacterColumn() {
        Method method = new Method("buildExample");
        TopLevelClass output = new TopLevelClass("sample.Controller");
        generator("r").addCharacterColumnCondition(method, output,
                characterColumn("name_", "name", false), "recordVo", "getName", "andNameEqualTo");
        String body = String.join("\n", method.getBodyLines());
        assertThat(body).contains(
                "if (VStringUtil.indexOf(recordVo.getName(), SymbolConstants.COMMA.charAt(0)) > -1) {",
                "criteria.andBoundCondition(MultiValueConditions.any(\"r.name_\", recordVo.getName()));",
                "criteria.andNameEqualTo(recordVo.getName());");
        assertThat(body).doesNotContain("Regexp", "commaSeparatedValuesPattern");
        assertImported(output, "com.vgosoft.web.utils.MultiValueConditions",
                "com.vgosoft.core.constant.SymbolConstants");
    }

    @Test
    void shouldEmitBareColumnWhenAliasAbsent() {
        Method method = new Method("buildExample");
        TopLevelClass output = new TopLevelClass("sample.Controller");
        generator(null).addCharacterColumnCondition(method, output,
                characterColumn("tags_", "tags", true), "recordVo", "getTags", "andTagsEqualTo");
        assertThat(String.join("\n", method.getBodyLines()))
                .contains("MultiValueConditions.any(\"tags_\", recordVo.getTags())");
    }

    // ===== list 接线 =====

    @Test
    void listPostShouldUseParseFilterAndWireConditionsWhenViewVoPresent() {
        ListFixture fixture = listFixture(true, true);
        fixture.generator().addElements(fixture.output());
        String body = String.join("\n", method(fixture.output(), "listPostRecord").getBodyLines());
        assertThat(body).contains(
                "FilterParseResult filterResult = ParameterUtil.parseFilter(filterParam, \"r\", Set.of(\"tags_\", \"name_\"), RecordViewVo.class);",
                "if (VStringUtil.stringHasValue(filterResult.trustedSql())) {",
                "example.getOredCriteria().forEach(criteria -> criteria.andTrustedCondition(filterResult.trustedSql()));",
                "example.getOredCriteria().forEach(criteria -> filterResult.conditions().forEach(bound -> criteria.andBoundCondition(bound)));");
        assertThat(body).doesNotContain("parseFilterMap", "String filterSql");
        assertImported(fixture.output(), "com.vgosoft.web.utils.FilterParseResult",
                "sample.Support.RecordViewVo");
    }

    @Test
    void listPostShouldGuardConditionsWhenViewVoPresentButGateOff() {
        // 有 ViewVo 但 Example 未生成 token 族：不输出装配，多值条件非空时显式失败而非静默丢弃
        ListFixture fixture = listFixture(true, false);
        fixture.generator().addElements(fixture.output());
        String body = String.join("\n", method(fixture.output(), "listPostRecord").getBodyLines());
        assertThat(body).contains("ParameterUtil.parseFilter(filterParam, \"r\", Set.of(\"tags_\", \"name_\"), RecordViewVo.class);",
                "if (!filterResult.conditions().isEmpty()) {",
                "throw new IllegalStateException(\"多值查询条件缺少生成的匹配支持");
        assertThat(body).doesNotContain("criteria.andBoundCondition(bound)");
    }

    @Test
    void listPostShouldPassNullViewVoAndSkipConditionsWhenViewVoAbsent() {
        ListFixture fixture = listFixture(false, true);
        fixture.generator().addElements(fixture.output());
        String body = String.join("\n", method(fixture.output(), "listPostRecord").getBodyLines());
        assertThat(body).contains("ParameterUtil.parseFilter(filterParam, \"r\", Set.of(\"tags_\", \"name_\"), null);");
        assertThat(body).doesNotContain("filterResult.conditions()", "parseFilterMap");
    }

    // ===== export 接线 =====

    @Test
    void exportPostShouldUseParseFilterAndWireConditionsWhenViewVoPresent() {
        ExportFixture fixture = exportFixture(true, true);
        fixture.generator().addElements(fixture.output());
        String body = String.join("\n", method(fixture.output(), "exportPostRecord").getBodyLines());
        assertThat(body).contains(
                "FilterParseResult filterResult = ParameterUtil.parseFilter(filterParam, \"r\", Set.of(\"record_key\", \"tags_\", \"name_\"), RecordViewVo.class);",
                "example.getOredCriteria().forEach(criteria -> criteria.andTrustedCondition(filterResult.trustedSql()));",
                "example.getOredCriteria().forEach(criteria -> filterResult.conditions().forEach(bound -> criteria.andBoundCondition(bound)));");
        assertThat(body).doesNotContain("parseFilterMap", "String filterSql");
        assertImported(fixture.output(), "com.vgosoft.web.utils.FilterParseResult");
    }

    @Test
    void exportPostShouldPassNullViewVoAndSkipConditionsWhenViewVoAbsent() {
        ExportFixture fixture = exportFixture(false, true);
        fixture.generator().addElements(fixture.output());
        String body = String.join("\n", method(fixture.output(), "exportPostRecord").getBodyLines());
        assertThat(body).contains("ParameterUtil.parseFilter(filterParam, \"r\", Set.of(\"record_key\", \"tags_\", \"name_\"), null);");
        assertThat(body).doesNotContain("filterResult.conditions()", "parseFilterMap");
    }

    // ===== 夹具 =====

    private static JavaControllerGenerator generator(String alias) {
        Context context = context();
        TableConfiguration configuration = new TableConfiguration(context, new ArrayList<>());
        configuration.setTableName("record_");
        configuration.setDomainObjectName("Record");
        configuration.setAlias(alias);
        IntrospectedTableMyBatis3Impl table = new IntrospectedTableMyBatis3Impl();
        table.setContext(context);
        table.setTableConfiguration(configuration);
        JavaControllerGenerator generator = new JavaControllerGenerator("src");
        generator.setIntrospectedTable(table);
        return generator;
    }

    private static Method method(TopLevelClass output, String name) {
        return output.getMethods().stream().filter(m -> m.getName().equals(name))
                .findFirst().orElseThrow();
    }

    private static void assertImported(TopLevelClass output, String... types) {
        for (String type : types) {
            assertThat(output.getImportedTypes())
                    .anySatisfy(i -> assertThat(i.getFullyQualifiedName()).isEqualTo(type));
        }
    }

    private static void assertNotImported(TopLevelClass output, String... types) {
        for (String type : types) {
            assertThat(output.getImportedTypes())
                    .noneSatisfy(i -> assertThat(i.getFullyQualifiedName()).isEqualTo(type));
        }
    }

    private static ListFixture listFixture(boolean viewVo, boolean multiValue) {
        Context context = context();
        IntrospectedTableMyBatis3Impl table = table(context, viewVo, multiValue);
        ListElementGenerator generator = new ListElementGenerator();
        wire(generator, context, table);
        generator.setEntityVoType(new FullyQualifiedJavaType("sample.Support.RecordVo"));
        generator.setEntityMappings(new FullyQualifiedJavaType("sample.Support.RecordMappings"));
        return new ListFixture(generator, new TopLevelClass("sample.Controller"));
    }

    private static ExportFixture exportFixture(boolean viewVo, boolean multiValue) {
        Context context = context();
        IntrospectedTableMyBatis3Impl table = table(context, viewVo, multiValue);
        table.getPrimaryKeyColumns().add(column(context, "record_key", "recordKey"));
        table.getTopLevelClassExampleFields().put("RecordRequestVo", List.of("ignorePermissionAnnotation",
                "ignoreDeleteFlag", "anyWhereCondition", "orderByClause", "filterParam"));
        ExportElementGenerator generator = new ExportElementGenerator();
        wire(generator, context, table);
        generator.setEntityExcelVoType(new FullyQualifiedJavaType("sample.Support.RecordExcelVo"));
        return new ExportFixture(generator, new TopLevelClass("sample.Controller"));
    }

    /**
     * 构造带 list/export 所需最小配置的表：别名 r、两个字符列，multiValue 时 tags_ 声明多值并
     * 经 {@code updateMultiValueColumns} 传递（门控与列标志一次到位）。
     */
    private static IntrospectedTableMyBatis3Impl table(Context context, boolean viewVo, boolean multiValue) {
        TableConfiguration configuration = new TableConfiguration(context, new ArrayList<>());
        configuration.setTableName("record_");
        configuration.setDomainObjectName("Record");
        configuration.setAlias("r");
        if (multiValue) {
            ColumnOverride override = new ColumnOverride("tags_");
            override.setMultiValue(true);
            configuration.addColumnOverride(override);
        }
        VoGeneratorConfiguration voGenerator = new VoGeneratorConfiguration(context, configuration);
        VoRequestGeneratorConfiguration request = new VoRequestGeneratorConfiguration(context, configuration);
        request.setIncludePageParam(false);
        voGenerator.setVoRequestConfiguration(request);
        configuration.setVoGeneratorConfiguration(voGenerator);
        IntrospectedTableMyBatis3Impl table = new IntrospectedTableMyBatis3Impl();
        table.setContext(context);
        table.setTableConfiguration(configuration);
        table.setBaseRecordType("sample.Support.Record");
        table.setExampleType("sample.Support.RecordExample");
        table.setRules(rules(table, viewVo));
        table.getBaseColumns().add(characterColumn(context, "tags_", "tags"));
        table.getBaseColumns().add(characterColumn(context, "name_", "name"));
        configuration.updateMultiValueColumns(table);
        return table;
    }

    private static void wire(AbstractControllerElementGenerator generator,
                             Context context, IntrospectedTableMyBatis3Impl table) {
        generator.setContext(context);
        generator.setIntrospectedTable(table);
        generator.setEntityType(new FullyQualifiedJavaType("sample.Support.Record"));
        generator.setExampleType(new FullyQualifiedJavaType("sample.Support.RecordExample"));
        generator.setEntityViewVoType(new FullyQualifiedJavaType("sample.Support.RecordViewVo"));
        generator.setEntityRequestVoType(new FullyQualifiedJavaType("sample.Support.RecordRequestVo"));
        generator.setServiceBeanName("service");
        generator.setCommentGenerator(new DefaultCommentGenerator());
        generator.setWarnings(new ArrayList<>());
    }

    private static ConditionalModelRules rules(IntrospectedTableMyBatis3Impl table, boolean viewVo) {
        return new ConditionalModelRules(table) {
            @Override
            public boolean isGenerateRequestVo() {
                return true;
            }

            @Override
            public boolean isGenerateViewVo() {
                return viewVo;
            }

            @Override
            public boolean isIntegrateSpringSecurity() {
                return false;
            }
        };
    }

    private static Context context() {
        Context context = new Context(ModelType.CONDITIONAL);
        try {
            var plugins = Context.class.getDeclaredField("pluginAggregator");
            plugins.setAccessible(true);
            plugins.set(context, new PluginAggregator());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        JavaModelGeneratorConfiguration model = new JavaModelGeneratorConfiguration(context);
        model.setTargetPackage("sample.pojo");
        model.setTargetProject("target/test-project");
        context.setJavaModelGeneratorConfiguration(model);
        return context;
    }

    private static IntrospectedColumn characterColumn(String physical, String property, boolean multiValue) {
        IntrospectedColumn column = new IntrospectedColumn();
        column.setActualColumnName(physical);
        column.setJavaProperty(property);
        column.setMultiValue(multiValue);
        return column;
    }

    private static IntrospectedColumn characterColumn(Context context, String physical, String property) {
        IntrospectedColumn column = column(context, physical, property);
        column.setJdbcTypeName("VARCHAR");
        return column;
    }

    private static IntrospectedColumn column(Context context, String physical, String property) {
        IntrospectedColumn column = new IntrospectedColumn();
        column.setContext(context);
        column.setActualColumnName(physical);
        column.setJavaProperty(property);
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());
        column.setJdbcTypeName("VARCHAR");
        column.setJdbcType(java.sql.Types.VARCHAR);
        return column;
    }

    private record ListFixture(ListElementGenerator generator, TopLevelClass output) {}

    private record ExportFixture(ExportElementGenerator generator, TopLevelClass output) {}
}
