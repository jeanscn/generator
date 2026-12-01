package org.mybatis.generator.config;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.FullyQualifiedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;

import java.sql.Types;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@code columnOverride.multiValue} 传递、非字符列拒绝与 {@link TableConfiguration#hasTokenMatchConditions()}
 * 门控三种成立条件的测试。
 *
 * @author vgosoft-agent
 */
class TableConfigurationTokenMatchTest {

    @Test
    void shouldPropagateMultiValueAndEnableTokenGate() {
        Context context = new Context(ModelType.CONDITIONAL);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        ColumnOverride override = new ColumnOverride("tags_");
        override.setMultiValue(true);
        tc.addColumnOverride(override);
        IntrospectedColumn column = characterColumn(context, "tags_", "tags");
        IntrospectedTableMyBatis3Impl table = table(tc, context, column);

        tc.updateMultiValueColumns(table);

        assertThat(column.isMultiValue()).isTrue();
        assertThat(tc.hasMultiValueColumns()).isTrue();
        assertThat(tc.hasTokenMatchConditions()).isTrue();
    }

    @Test
    void shouldRejectMultiValueOnNonCharacterColumn() {
        Context context = new Context(ModelType.CONDITIONAL);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        ColumnOverride override = new ColumnOverride("score_");
        override.setMultiValue(true);
        tc.addColumnOverride(override);
        IntrospectedTableMyBatis3Impl table = table(tc, context, numberColumn(context, "score_", "score"));

        assertThatThrownBy(() -> tc.updateMultiValueColumns(table))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("字符列");
    }

    @Test
    void shouldEnableTokenGateForQueryConditions() {
        Context context = new Context(ModelType.CONDITIONAL);
        JavaModelGeneratorConfiguration model = new JavaModelGeneratorConfiguration(context);
        model.setTargetPackage("sample.pojo");
        model.setTargetProject("target/test-project");
        context.setJavaModelGeneratorConfiguration(model);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        VoGeneratorConfiguration vo = new VoGeneratorConfiguration(context, tc);
        VoViewGeneratorConfiguration view = new VoViewGeneratorConfiguration(context, tc);
        view.getQueryColumns().add("tags_condition");
        QueryColumnConfiguration condition = new QueryColumnConfiguration(tc);
        condition.setQueryType("condition");
        condition.setKey("tags_condition");
        view.addQueryColumnConfigurations(condition);
        vo.setVoViewConfiguration(view);
        tc.setVoGeneratorConfiguration(vo);

        // 组合条件存在即成立，无需多值列或 Controller 字符列
        assertThat(tc.hasTokenMatchConditions()).isTrue();
    }

    @Test
    void shouldEnableTokenGateForControllerCharacterColumns() {
        Context context = new Context(ModelType.CONDITIONAL);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        JavaControllerGeneratorConfiguration controller = new JavaControllerGeneratorConfiguration(context, tc);
        controller.setGenerate(true);
        tc.setJavaControllerGeneratorConfiguration(controller);
        IntrospectedTableMyBatis3Impl table = table(tc, context, characterColumn(context, "name_", "name"));

        tc.updateMultiValueColumns(table);

        assertThat(tc.hasMultiValueColumns()).isFalse();
        assertThat(tc.hasTokenMatchConditions()).isTrue();
    }

    @Test
    void shouldStayDisabledWithoutAnyGateTerm() {
        Context context = new Context(ModelType.CONDITIONAL);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        JavaControllerGeneratorConfiguration controller = new JavaControllerGeneratorConfiguration(context, tc);
        controller.setGenerate(true);
        tc.setJavaControllerGeneratorConfiguration(controller);
        IntrospectedTableMyBatis3Impl table = table(tc, context, numberColumn(context, "score_", "score"));

        tc.updateMultiValueColumns(table);

        assertThat(tc.hasMultiValueColumns()).isFalse();
        assertThat(tc.hasTokenMatchConditions()).isFalse();
    }

    @Test
    void shouldStayDisabledWhenControllerNotGenerated() {
        Context context = new Context(ModelType.CONDITIONAL);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        IntrospectedTableMyBatis3Impl table = table(tc, context, characterColumn(context, "name_", "name"));

        tc.updateMultiValueColumns(table);

        assertThat(tc.hasTokenMatchConditions()).isFalse();
    }

    private IntrospectedTableMyBatis3Impl table(TableConfiguration tc, Context context,
                                              IntrospectedColumn... columns) {
        IntrospectedTableMyBatis3Impl table = new IntrospectedTableMyBatis3Impl();
        table.setContext(context);
        table.setTableConfiguration(tc);
        table.setFullyQualifiedTable(new FullyQualifiedTable(null, null, "record_", "Record", null,
                false, null, null, null, false, null, context));
        for (IntrospectedColumn column : columns) {
            table.addColumn(column);
        }
        return table;
    }

    private IntrospectedColumn characterColumn(Context context, String physical, String property) {
        IntrospectedColumn column = new IntrospectedColumn();
        column.setContext(context);
        column.setActualColumnName(physical);
        column.setJavaProperty(property);
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());
        column.setJdbcTypeName("VARCHAR");
        column.setJdbcType(Types.VARCHAR);
        return column;
    }

    private IntrospectedColumn numberColumn(Context context, String physical, String property) {
        IntrospectedColumn column = new IntrospectedColumn();
        column.setContext(context);
        column.setActualColumnName(physical);
        column.setJavaProperty(property);
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getIntInstance());
        column.setJdbcTypeName("INTEGER");
        column.setJdbcType(Types.INTEGER);
        return column;
    }
}
