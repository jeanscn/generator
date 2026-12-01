package org.mybatis.generator.custom.annotations;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.FullyQualifiedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.FilterColumnConfiguration;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.TableConfiguration;

import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link CompositeQueryDesc#toAnnotation()} 的多值列输出测试：filters/querys 均输出
 * {@code multiValue = true}；显式 operators 必须是 ANY/ALL/NONE/EXACT 子集；未声明列输出不变。
 *
 * @author vgosoft-agent
 */
class CompositeQueryDescMultiValueTest {

    @Test
    void shouldEmitMultiValueOnQuerysPath() {
        IntrospectedColumn column = multiValueColumn();
        String annotation = CompositeQueryDesc.create(column).toAnnotation();
        assertThat(annotation).contains("value = \"tags_\"", "multiValue = true");
    }

    @Test
    void shouldEmitMultiValueOnFiltersPath() {
        Context context = new Context(ModelType.CONDITIONAL);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        tc.setTableName("record_");
        IntrospectedTableMyBatis3Impl table = new IntrospectedTableMyBatis3Impl();
        table.setContext(context);
        table.setTableConfiguration(tc);
        table.setFullyQualifiedTable(new FullyQualifiedTable(null, null, "record_", "Record", null,
                false, null, null, null, false, null, context));
        table.addColumn(multiValueColumn());
        FilterColumnConfiguration filterColumn = new FilterColumnConfiguration(tc);
        filterColumn.setColumn("tags_");

        String annotation = CompositeQueryDesc.create(filterColumn, table).toAnnotation();

        assertThat(annotation).contains("value = \"tags_\"", "multiValue = true");
    }

    @Test
    void shouldAcceptOperatorsSubset() {
        IntrospectedColumn column = multiValueColumn();
        CompositeQueryDesc desc = CompositeQueryDesc.create(column);
        desc.setOperators("ANY,ALL");
        assertThat(desc.toAnnotation()).contains("operators = \"ANY,ALL\"", "multiValue = true");
    }

    @Test
    void shouldEmitMultiValueWithoutOperators() {
        IntrospectedColumn column = multiValueColumn();
        String annotation = CompositeQueryDesc.create(column).toAnnotation();
        assertThat(annotation).contains("multiValue = true").doesNotContain("operators");
    }

    @Test
    void shouldRejectOperatorsOutsideSubset() {
        for (String operators : List.of("EQ", "ANY,IN", "LA,EXACT")) {
            IntrospectedColumn column = multiValueColumn();
            CompositeQueryDesc desc = CompositeQueryDesc.create(column);
            desc.setOperators(operators);
            assertThatThrownBy(desc::toAnnotation)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("ANY/ALL/NONE/EXACT");
        }
    }

    @Test
    void shouldNotEmitMultiValueOnUndeclaredColumn() {
        IntrospectedColumn column = multiValueColumn();
        column.setMultiValue(false);
        CompositeQueryDesc desc = CompositeQueryDesc.create(column);
        desc.setOperators("EQ");
        String annotation = desc.toAnnotation();
        assertThat(annotation).doesNotContain("multiValue");
        assertThat(annotation).contains("operators = \"EQ\"");
    }

    private IntrospectedColumn multiValueColumn() {
        Context context = new Context(ModelType.CONDITIONAL);
        IntrospectedColumn column = new IntrospectedColumn();
        column.setContext(context);
        column.setActualColumnName("tags_");
        column.setJavaProperty("tags");
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());
        column.setJdbcTypeName("VARCHAR");
        column.setJdbcType(Types.VARCHAR);
        column.setMultiValue(true);
        return column;
    }
}
