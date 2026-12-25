package org.mybatis.generator.plugins;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.FullyQualifiedTable;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.config.ConditionOptionConfiguration;
import org.mybatis.generator.config.ConditionTermConfiguration;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.JavaModelGeneratorConfiguration;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.QueryColumnConfiguration;
import org.mybatis.generator.config.TableConfiguration;
import org.mybatis.generator.config.VoGeneratorConfiguration;
import org.mybatis.generator.config.VoViewGeneratorConfiguration;
import com.vgosoft.core.constant.enums.core.QueryConditionOperatorEnum;
import com.vgosoft.core.constant.enums.core.QueryConditionValueTypeEnum;
import com.vgosoft.core.constant.enums.view.HtmlElementTagTypeEnum;
import org.mybatis.generator.internal.ObjectFactory;
import org.mybatis.generator.internal.PluginAggregator;
import org.mybatis.generator.internal.rules.ConditionalModelRules;

import java.sql.Types;
import java.util.ArrayList;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证普通查询项的注解输出兼容性。
 *
 * @author vgosoft-agent
 */
class ViewMetaAnnotationPluginTest {

    @Test
    void ordinaryQueryDoesNotReceiveConditionOrdering() {
        Context context = new Context(ModelType.CONDITIONAL);
        context.setId("test");
        context.setAppKeyword("test");
        try {
            var plugins = Context.class.getDeclaredField("pluginAggregator");
            plugins.setAccessible(true);
            plugins.set(context, new PluginAggregator());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        JavaModelGeneratorConfiguration modelConfiguration = new JavaModelGeneratorConfiguration(context);
        modelConfiguration.setTargetPackage("sample.pojo");
        modelConfiguration.setTargetProject("target/test-project");
        modelConfiguration.getProperties().setProperty("rootClass", "sample.AbstractRecord");
        context.setJavaModelGeneratorConfiguration(modelConfiguration);

        TableConfiguration tableConfiguration = new TableConfiguration(context, new ArrayList<>());
        tableConfiguration.setTableName("record_");
        tableConfiguration.setDomainObjectName("Record");
        tableConfiguration.setAlias("r");
        VoGeneratorConfiguration voGenerator = new VoGeneratorConfiguration(context, tableConfiguration);
        VoViewGeneratorConfiguration viewConfiguration =
                new VoViewGeneratorConfiguration(context, tableConfiguration);
        viewConfiguration.getQueryColumns().add("name_");
        QueryColumnConfiguration queryColumn = new QueryColumnConfiguration(tableConfiguration);
        queryColumn.setColumn("name_");
        viewConfiguration.addQueryColumnConfigurations(queryColumn);
        voGenerator.setVoViewConfiguration(viewConfiguration);
        tableConfiguration.setVoGeneratorConfiguration(voGenerator);

        IntrospectedTableMyBatis3Impl table = (IntrospectedTableMyBatis3Impl) ObjectFactory.createIntrospectedTable(
                tableConfiguration,
                new FullyQualifiedTable(null, null, "record_", "Record", null, true, null, null, null, false, null,
                        context),
                context);
        table.setBaseRecordType("sample.Record");
        table.setRemarks("记录");
        IntrospectedColumn column = new IntrospectedColumn();
        column.setContext(context);
        column.setActualColumnName("name_");
        column.setJavaProperty("name");
        column.setJdbcType(Types.VARCHAR);
        column.setJdbcTypeName("VARCHAR");
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());
        column.setRemarks("名称");
        table.addColumn(column);
        table.initialize();
        table.setRules(new ConditionalModelRules(table) {
            @Override
            public boolean isGenerateViewVo() {
                return true;
            }
        });

        ViewMetaAnnotationPlugin plugin = new ViewMetaAnnotationPlugin();
        plugin.setContext(context);
        TopLevelClass viewVo = new TopLevelClass("sample.RecordViewVo");

        plugin.voModelViewClassGenerated(viewVo, table);

        assertThat(String.join("\n", viewVo.getAnnotations()))
                .contains("querys =")
                .doesNotContain("order = 1");
    }

    // 验证 ViewMetaAnnotationPlugin 将选项、clear 谓词和控件基数写入视图注解。
    @Test
    void optionQueryShouldEmitQueryConditionMetadata() {
        Context context = new Context(ModelType.CONDITIONAL);
        context.setId("test");
        context.setAppKeyword("test");
        try {
            var plugins = Context.class.getDeclaredField("pluginAggregator");
            plugins.setAccessible(true);
            plugins.set(context, new PluginAggregator());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        JavaModelGeneratorConfiguration modelConfiguration = new JavaModelGeneratorConfiguration(context);
        modelConfiguration.setTargetPackage("sample.pojo");
        modelConfiguration.setTargetProject("target/test-project");
        modelConfiguration.getProperties().setProperty("rootClass", "sample.AbstractRecord");
        context.setJavaModelGeneratorConfiguration(modelConfiguration);

        TableConfiguration tableConfiguration = new TableConfiguration(context, new ArrayList<>());
        tableConfiguration.setTableName("record_");
        tableConfiguration.setDomainObjectName("Record");
        tableConfiguration.setAlias("r");
        VoGeneratorConfiguration voGenerator = new VoGeneratorConfiguration(context, tableConfiguration);
        VoViewGeneratorConfiguration viewConfiguration = new VoViewGeneratorConfiguration(context, tableConfiguration);
        viewConfiguration.getQueryColumns().add("state_filter");
        QueryColumnConfiguration queryColumn = new QueryColumnConfiguration(tableConfiguration);
        queryColumn.setQueryType("condition");
        queryColumn.setKey("state_filter");
        queryColumn.setRemark("状态");
        queryColumn.setTagName(HtmlElementTagTypeEnum.CHECKBOX);
        queryColumn.setMultiple(true);
        ConditionOptionConfiguration clear = new ConditionOptionConfiguration();
        clear.setValue("all");
        clear.setRemark("全部");
        clear.setClear(true);
        ConditionOptionConfiguration active = new ConditionOptionConfiguration();
        active.setValue("active");
        active.setRemark("启用");
        ConditionTermConfiguration term = new ConditionTermConfiguration();
        term.setColumn("state_");
        term.setOperator(QueryConditionOperatorEnum.EQ);
        term.setValue("1");
        term.setValueType(QueryConditionValueTypeEnum.NUMBER);
        active.getConditionTermConfigurations().add(term);
        queryColumn.getConditionOptionConfigurations().add(clear);
        queryColumn.getConditionOptionConfigurations().add(active);
        viewConfiguration.addQueryColumnConfigurations(queryColumn);
        voGenerator.setVoViewConfiguration(viewConfiguration);
        tableConfiguration.setVoGeneratorConfiguration(voGenerator);

        IntrospectedTableMyBatis3Impl table = (IntrospectedTableMyBatis3Impl) ObjectFactory.createIntrospectedTable(
                tableConfiguration,
                new FullyQualifiedTable(null, null, "record_", "Record", null, true, null, null, null, false, null,
                        context),
                context);
        table.setBaseRecordType("sample.Record");
        IntrospectedColumn column = new IntrospectedColumn();
        column.setContext(context);
        column.setActualColumnName("state_");
        column.setJavaProperty("state");
        column.setJdbcType(Types.INTEGER);
        column.setJdbcTypeName("INTEGER");
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getIntInstance());
        table.addColumn(column);
        table.initialize();
        table.setRules(new ConditionalModelRules(table) {
            @Override
            public boolean isGenerateViewVo() {
                return true;
            }
        });

        ViewMetaAnnotationPlugin plugin = new ViewMetaAnnotationPlugin();
        plugin.setContext(context);
        TopLevelClass viewVo = new TopLevelClass("sample.RecordViewVo");
        plugin.voModelViewClassGenerated(viewVo, table);

        String annotations = String.join("\n", viewVo.getAnnotations());
        assertThat(annotations).contains("@QueryCondition(", "key = \"state_filter\"",
                "tagName = HtmlElementTagTypeEnum.CHECKBOX", "multiple = true",
                "@QueryConditionOption(value = \"all\", remark = \"全部\", clear = true)",
                "@QueryConditionOption(value = \"active\", remark = \"启用\"");
        assertThat(viewVo.getImportedTypes().stream().map(Object::toString).toList())
                .anySatisfy(type -> assertThat(type).isEqualTo("com.vgosoft.core.annotation.QueryConditionOption"));
    }

    // 验证 viewVo.enablePreview=true 时 ViewTableMeta 输出 enablePreview = true。
    @Test
    void enablePreviewTrueEmitsAnnotationItem() {
        TopLevelClass viewVo = generateViewVoAnnotations(v -> v.setEnablePreview(true));
        assertThat(String.join("\n", viewVo.getAnnotations())).contains("enablePreview = true");
    }

    // 验证 enablePreview 缺省为 true 时输出注解项；显式关闭时注解文本不输出 enablePreview。
    @Test
    void enablePreviewDefaultEmitsAndFalseOmitsAnnotationItem() {
        assertThat(String.join("\n", generateViewVoAnnotations(v -> {}).getAnnotations()))
                .contains("enablePreview = true");
        assertThat(String.join("\n", generateViewVoAnnotations(v -> v.setEnablePreview(false)).getAnnotations()))
                .doesNotContain("enablePreview");
    }

    private TopLevelClass generateViewVoAnnotations(Consumer<VoViewGeneratorConfiguration> viewCustomizer) {
        Context context = new Context(ModelType.CONDITIONAL);
        context.setId("test");
        context.setAppKeyword("test");
        try {
            var plugins = Context.class.getDeclaredField("pluginAggregator");
            plugins.setAccessible(true);
            plugins.set(context, new PluginAggregator());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        JavaModelGeneratorConfiguration modelConfiguration = new JavaModelGeneratorConfiguration(context);
        modelConfiguration.setTargetPackage("sample.pojo");
        modelConfiguration.setTargetProject("target/test-project");
        modelConfiguration.getProperties().setProperty("rootClass", "sample.AbstractRecord");
        context.setJavaModelGeneratorConfiguration(modelConfiguration);

        TableConfiguration tableConfiguration = new TableConfiguration(context, new ArrayList<>());
        tableConfiguration.setTableName("record_");
        tableConfiguration.setDomainObjectName("Record");
        tableConfiguration.setAlias("r");
        VoGeneratorConfiguration voGenerator = new VoGeneratorConfiguration(context, tableConfiguration);
        VoViewGeneratorConfiguration viewConfiguration =
                new VoViewGeneratorConfiguration(context, tableConfiguration);
        viewCustomizer.accept(viewConfiguration);
        voGenerator.setVoViewConfiguration(viewConfiguration);
        tableConfiguration.setVoGeneratorConfiguration(voGenerator);

        IntrospectedTableMyBatis3Impl table = (IntrospectedTableMyBatis3Impl) ObjectFactory.createIntrospectedTable(
                tableConfiguration,
                new FullyQualifiedTable(null, null, "record_", "Record", null, true, null, null, null, false, null,
                        context),
                context);
        table.setBaseRecordType("sample.Record");
        table.setRemarks("记录");
        IntrospectedColumn column = new IntrospectedColumn();
        column.setContext(context);
        column.setActualColumnName("name_");
        column.setJavaProperty("name");
        column.setJdbcType(Types.VARCHAR);
        column.setJdbcTypeName("VARCHAR");
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());
        column.setRemarks("名称");
        table.addColumn(column);
        table.initialize();
        table.setRules(new ConditionalModelRules(table) {
            @Override
            public boolean isGenerateViewVo() {
                return true;
            }
        });

        ViewMetaAnnotationPlugin plugin = new ViewMetaAnnotationPlugin();
        plugin.setContext(context);
        TopLevelClass viewVo = new TopLevelClass("sample.RecordViewVo");
        plugin.voModelViewClassGenerated(viewVo, table);
        return viewVo;
    }
}
