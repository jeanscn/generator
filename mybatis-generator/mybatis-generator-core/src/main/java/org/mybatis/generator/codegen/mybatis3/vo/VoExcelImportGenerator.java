package org.mybatis.generator.codegen.mybatis3.vo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.mybatis.generator.api.AbstractIntrospectedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.ProgressCallback;
import org.mybatis.generator.api.dom.java.Field;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.InitializationBlock;
import org.mybatis.generator.api.dom.java.Interface;
import org.mybatis.generator.api.dom.java.JavaVisibility;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.config.OverridePropertyValueGeneratorConfiguration;
import org.mybatis.generator.config.VoExcelGeneratorConfiguration;
import org.mybatis.generator.config.VoExcelImportWorkflowConfiguration;
import org.mybatis.generator.config.VoAdditionalPropertyGeneratorConfiguration;
import org.mybatis.generator.custom.ConstantsUtil;
import org.mybatis.generator.custom.enums.ModelClassTypeEnum;

import com.vgosoft.tool.core.VCollectionUtil;

/**
 * @author <a href="mailto:TechCenter@vgosoft.com">vgosoft</a>
 * 2023-03-29 16:45
 * @version 3.0
 */
public class VoExcelImportGenerator extends AbstractVoGenerator {

    public VoExcelImportGenerator(AbstractIntrospectedTable abstractIntrospectedTable, String project, ProgressCallback progressCallback, List<String> warnings, Interface mappingsInterface) {
        super(abstractIntrospectedTable, project, progressCallback, warnings,mappingsInterface);
    }

    @Override
    public TopLevelClass generate() {
        boolean importWorkflow = introspectedTable.getRules().isGenerateExcelImportWorkflow();
        VoExcelGeneratorConfiguration voExcelGeneratorConfiguration = voGeneratorConfiguration.getVoExcelConfiguration();
        VoExcelImportWorkflowConfiguration workflowConfiguration =
                voGeneratorConfiguration.getVoExcelImportWorkflowConfiguration();
        FullyQualifiedJavaType excelImportVoType = importWorkflow
                ? workflowConfiguration.getExcelImportType()
                : voExcelGeneratorConfiguration.getExcelImportType();
        TopLevelClass excelImportVoClass = createTopLevelClass(excelImportVoType.getFullyQualifiedName(), null);
        commentGenerator.addModelClassComment(excelImportVoClass, introspectedTable);
        FullyQualifiedJavaType superInterface = new FullyQualifiedJavaType(ConstantsUtil.I_BASE_DTO);
        excelImportVoClass.addSuperInterface(superInterface);
        voGenService.addConfigurationSuperInterface(excelImportVoClass,
                importWorkflow ? workflowConfiguration : voExcelGeneratorConfiguration);
        excelImportVoClass.addImportedType(superInterface);
        excelImportVoClass.addImportedType("lombok.*");
        excelImportVoClass.addAnnotation("@Data");
        excelImportVoClass.addAnnotation("@Builder");
        excelImportVoClass.addAnnotation("@NoArgsConstructor");
        excelImportVoClass.addSerialVersionUID(introspectedTable.getContext().getJdkVersion());

        //添加属性
        List<String> importIncludeColumns = importWorkflow
                ? workflowConfiguration.getImportIncludeColumns()
                : voExcelGeneratorConfiguration.getImportIncludeColumns();
        Set<String> importExcludeColumns = importWorkflow
                ? workflowConfiguration.getImportExcludeColumns()
                : voExcelGeneratorConfiguration.getImportExcludeColumns();
        Set<String> importIgnoreFields = importWorkflow
                ? workflowConfiguration.getImportIgnoreFields()
                : voExcelGeneratorConfiguration.getImportIgnoreFields();
        List<IntrospectedColumn> introspectedColumns = voGenService.getVoColumns(
                new ArrayList<>(), importIncludeColumns, importExcludeColumns);
        if (!introspectedColumns.isEmpty()) {
            excelImportVoClass.addAnnotation("@AllArgsConstructor");
        }

        List<Field> importFields = new ArrayList<>();
        List<IntrospectedColumn> initColumns = new ArrayList<>();
        for (IntrospectedColumn voColumn : introspectedColumns) {
            Field field = new Field(voColumn.getJavaProperty(), voColumn.getFullyQualifiedJavaType());
            field.setVisibility(JavaVisibility.PRIVATE);
            field.setRemark(voColumn.getRemarks(true));
            if (voColumn.getDefaultValue() != null) {
                initColumns.add(voColumn);
            }
            importFields.add(field);
        }

        //附加属性
        List<VoAdditionalPropertyGeneratorConfiguration> additionalPropertyConfigurations = new ArrayList<>(
                importWorkflow
                        ? workflowConfiguration.getAdditionalPropertyConfigurations()
                        : voExcelGeneratorConfiguration.getAdditionalPropertyConfigurations());
        VCollectionUtil.addAllIfNotContains(additionalPropertyConfigurations, voGeneratorConfiguration.getAdditionalPropertyConfigurations());
        importFields.addAll(excelImportVoClass.getAdditionalPropertiesFields(additionalPropertyConfigurations));
        int idx = 1;
        for (Field importField : importFields) {
            if (plugins.voExcelImportFieldGenerated(importField, excelImportVoClass, null, introspectedTable,idx++)) {
                excelImportVoClass.addField(importField);
                excelImportVoClass.addImportedType(importField.getType());
            }
        }

        /*
         * 显示字段：复用 ViewVo 同一套"描述符→转换属性"推导（buildOverrideColumn），
         * 为源列已入 VO 的字段生成带 @Dict/@DictData 等注解的同名显示属性并标 @ExcelIgnore，
         * 使预览/直写响应序列化时与查询管线同口径解析显示值。
         */
        addDisplayFields(excelImportVoClass, voExcelGeneratorConfiguration, importWorkflow);

        //静态代码块
        if (!initColumns.isEmpty()) {
            InitializationBlock initializationBlock = new InitializationBlock(false);
            addInitialization(new ArrayList<>(initColumns), initializationBlock,excelImportVoClass);
            excelImportVoClass.addInitializationBlock(initializationBlock);
        }

        /*
         * 添加映射方法
         */
        mappingsInterface.addImportedType(new FullyQualifiedJavaType(excelImportVoType.getFullyQualifiedName()));
        mappingsInterface.addMethod(addMappingMethod(entityType, excelImportVoClass.getType(), false));
        mappingsInterface.addMethod(addMappingMethod(entityType, excelImportVoClass.getType(), true));
        // 仅 VO→实体方向忽略服务端强制字段，实体→VO 方向保持原样
        mappingsInterface.addMethod(addMappingMethod(excelImportVoClass.getType(), entityType, false, VoGeneratorUtil.auditIgnoreFields()));
        mappingsInterface.addMethod(addMappingMethod(excelImportVoClass.getType(), entityType, true, VoGeneratorUtil.auditIgnoreFields()));

        return excelImportVoClass;
    }

    /**
     * 为导入 VO 生成显示属性：转换属性配置优先取 excelVo 配置池（描述符派生配置的
     * 常规落点），为空时回退 viewVo、voModel 同名池；仅保留源列已在本 VO 中的
     * 显示字段，避免解析时引用缺失的 source 属性。
     */
    private void addDisplayFields(TopLevelClass excelImportVoClass,
                                  VoExcelGeneratorConfiguration voExcelGeneratorConfiguration,
                                  boolean importWorkflow) {
        List<OverridePropertyValueGeneratorConfiguration> overridePropertyConfigurations =
                voExcelGeneratorConfiguration == null ? List.of()
                        : voExcelGeneratorConfiguration.getOverridePropertyConfigurations();
        if (overridePropertyConfigurations.isEmpty()
                && voGeneratorConfiguration.getVoViewConfiguration() != null) {
            overridePropertyConfigurations = voGeneratorConfiguration.getVoViewConfiguration()
                    .getOverridePropertyConfigurations();
        }
        if (overridePropertyConfigurations.isEmpty()
                && voGeneratorConfiguration.getVoModelConfiguration() != null) {
            overridePropertyConfigurations = voGeneratorConfiguration.getVoModelConfiguration()
                    .getOverridePropertyConfigurations();
        }
        if (overridePropertyConfigurations.isEmpty()) {
            return;
        }
        List<OverridePropertyValueGeneratorConfiguration> relevant = overridePropertyConfigurations.stream()
                .filter(configuration -> introspectedTable.getColumn(configuration.getSourceColumnName())
                        .map(column -> excelImportVoClass.getFields().stream()
                                .anyMatch(field -> field.getName().equals(column.getJavaProperty())))
                        .orElse(false))
                .toList();
        if (relevant.isEmpty()) {
            return;
        }
        List<Field> displayFields = voGenService.buildOverrideColumn(relevant, excelImportVoClass,
                ModelClassTypeEnum.excelVoClass);
        for (Field displayField : displayFields) {
            displayField.addAnnotation("@ExcelIgnore");
            if (displayField.getInitializationString().isPresent()) {
                displayField.addAnnotation("@Builder.Default");
            }
            excelImportVoClass.addField(displayField);
        }
        if (!displayFields.isEmpty()) {
            excelImportVoClass.addImportedType("org.apache.fesod.sheet.annotation.ExcelIgnore");
        }
    }
}
