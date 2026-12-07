package org.mybatis.generator.codegen.mybatis3.controller;

import com.vgosoft.core.constant.enums.core.JdkVersionEnum;
import com.vgosoft.core.constant.enums.data.StatTypeEnum;
import com.vgosoft.core.constant.enums.db.DefaultColumnNameEnum;
import com.vgosoft.tool.core.VStringUtil;
import org.mybatis.generator.api.CommentGenerator;
import org.mybatis.generator.api.FullyQualifiedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.*;
import org.mybatis.generator.codegen.AbstractJavaGenerator;
import org.mybatis.generator.codegen.mybatis3.SensitiveFieldResolver;
import org.mybatis.generator.codegen.mybatis3.controller.elements.*;
import org.mybatis.generator.codegen.mybatis3.service.DisabledServiceEntries;
import org.mybatis.generator.config.*;
import org.mybatis.generator.custom.annotations.RequestMappingDesc;
import org.mybatis.generator.internal.util.JavaBeansUtil;
import org.mybatis.generator.internal.util.Mb3GenUtil;
import org.mybatis.generator.internal.util.VoGenService;

import java.sql.JDBCType;
import java.util.*;
import java.util.stream.Collectors;

import static org.mybatis.generator.custom.ConstantsUtil.*;
import static org.mybatis.generator.internal.util.StringUtility.escapeStringForJava;
import static org.mybatis.generator.internal.util.StringUtility.stringHasValue;
import static org.mybatis.generator.internal.util.messages.Messages.getString;

/**
 * @author cen_c
 */
public class JavaControllerGenerator extends AbstractJavaGenerator {
    public JavaControllerGenerator(String project) {
        super(project);
    }

    @Override
    public List<CompilationUnit> getCompilationUnits() {
        TableConfiguration tc = introspectedTable.getTableConfiguration();
        VoGenService voGenService = new VoGenService(introspectedTable);
        String voTargetPackage = context.getJavaModelGeneratorConfiguration().getBaseTargetPackage() + ".pojo";
        FullyQualifiedJavaType exampleType = new FullyQualifiedJavaType(introspectedTable.getExampleType());
        FullyQualifiedJavaType entityType = new FullyQualifiedJavaType(introspectedTable.getBaseRecordType());
        FullyQualifiedJavaType entityVoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "vo", entityType.getShortName() + "Vo"));
        FullyQualifiedJavaType entityRequestVoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "vo", entityType.getShortName() + "RequestVo"));
        FullyQualifiedJavaType entityExcelImportVoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "vo", entityType.getShortName() + "ExcelImportVo"));
        List<CompilationUnit> answer = new ArrayList<>();
        FullyQualifiedTable table = introspectedTable.getFullyQualifiedTable();
        progressCallback.startTask(getString("Progress.48", table.toString()));
        CommentGenerator commentGenerator = context.getCommentGenerator();
        List<String> classComments = new ArrayList<>();
        JavaControllerGeneratorConfiguration javaControllerGeneratorConfiguration = tc.getJavaControllerGeneratorConfiguration();
        JavaServiceGeneratorConfiguration javaServiceGeneratorConfiguration = tc.getJavaServiceGeneratorConfiguration();
        String controllerName = "Abstract" + entityType.getShortName() + "Controller";
        StringBuilder sb = new StringBuilder();
        sb.append(javaControllerGeneratorConfiguration.getTargetPackageGen());
        sb.append(".").append(controllerName);
        FullyQualifiedJavaType conClazzType = new FullyQualifiedJavaType(sb.toString());
        TopLevelClass conTopClazz = new TopLevelClass(conClazzType);
        conTopClazz.setVisibility(JavaVisibility.PUBLIC);
        conTopClazz.setAbstract(true);
        commentGenerator.addJavaFileComment(conTopClazz,false);
        FullyQualifiedJavaType supClazzType = new FullyQualifiedJavaType(ABSTRACT_BASE_CONTROLLER);
        if (introspectedTable.getRules().isGenerateVoModel()) {
            supClazzType.addTypeArgument(entityType);
            supClazzType.addTypeArgument(entityVoType);
            conTopClazz.addImportedType(entityVoType);
        } else {
            supClazzType.addTypeArgument(entityType);
            supClazzType.addTypeArgument(entityType);
        }
        conTopClazz.setSuperClass(supClazzType);
        classComments.add(VStringUtil.format("该类继承自'{'@link {0}'}'，",supClazzType.getShortNameWithoutTypeArguments()));
        sb.setLength(0);
        sb.append(javaServiceGeneratorConfiguration.getTargetPackage()).append(".I");
        sb.append(entityType.getShortName());
        String infName = sb.toString();
        conTopClazz.addImportedType(infName);
        conTopClazz.addImportedType(supClazzType);
        conTopClazz.addImportedType("org.springframework.web.bind.annotation.*");
        conTopClazz.addStaticImport(RESPONSE_RESULT + ".*");
        conTopClazz.addImportedType(new FullyQualifiedJavaType(API_CODE_ENUM));

        FullyQualifiedJavaType bizInfType = new FullyQualifiedJavaType(infName);
        Field field = new Field(introspectedTable.getControllerBeanName(), bizInfType);
        field.setVisibility(JavaVisibility.PRIVATE);
        field.setFinal(true);
        conTopClazz.addField(field);
        //构造器
        Method method = new Method(controllerName);
        Parameter parameterBean = new Parameter(bizInfType, introspectedTable.getControllerBeanName());
        method.addParameter(parameterBean);
        method.setConstructor(true);
        method.setVisibility(JavaVisibility.PUBLIC);
        method.addBodyLine("this.{0} = {0};", introspectedTable.getControllerBeanName());
        //增加Mappings属性
        FullyQualifiedJavaType entityMappings = new FullyQualifiedJavaType(
                String.join(".",voTargetPackage, "maps", entityType.getShortName() + "Mappings"));
        if (introspectedTable.getRules().isGenerateAnyVo()) {
            // 如果生成了任意Vo，则需要增加Mappings属性
            Field mappings = new Field("mappings", entityMappings);
            mappings.setFinal(true);
            mappings.setVisibility(JavaVisibility.PRIVATE);
            conTopClazz.addField(mappings);
            conTopClazz.addImportedType(entityMappings);
            // 构造器中增加Mappings参数
            Parameter parameter = new Parameter(entityMappings, "mappings");
            method.addParameter(parameter);
            method.addBodyLine("this.mappings = mappings;");
            classComments.add(VStringUtil.format("利用'{'@link {0}'}'进行实体与Dto、Vo的映射转换。",entityMappings.getShortName()));
        }
        //增加构造器注释
        conTopClazz.addMethod(method);
        tc.getHtmlMapGeneratorConfigurations().stream()
                .filter(hc -> stringHasValue(hc.getViewPath()))
                .findFirst()
                .map(HtmlGeneratorConfiguration::getViewPath)
                .ifPresent(viewpath -> addViewElement(conTopClazz));
        addNewInstanceElement(conTopClazz);
        addGetElement(conTopClazz);
        addListElement(conTopClazz);
        addCreateElement(conTopClazz);
        addCreateBatchElement(conTopClazz);
        addUpdateElement(conTopClazz);
        addUpdateBatchElement(conTopClazz);
        addDeleteElement(conTopClazz);
        addDeleteBatchElement(conTopClazz);
        addSaveBatchElement(conTopClazz);
        if (introspectedTable.getRules().isGenerateRecycleBin()) {
            addRecycleElement(conTopClazz);
        }
        if (introspectedTable.getRules().isGenerateHideListBin()) {
            addHideBatchElement(conTopClazz);
        }
        if (introspectedTable.getRules().isGenerateViewVo()) {
            addGetDefaultViewConfigElement(conTopClazz);
            addGetDefaultViewElement(conTopClazz);
        }

        addUploadElement(conTopClazz);
        addDownloadElement(conTopClazz);

        boolean importWorkflow = introspectedTable.getRules().isGenerateExcelImportWorkflow();
        if (introspectedTable.getRules().isGenerateExcelVo() || importWorkflow) {
            addTemplateElement(conTopClazz);
        }
        if (introspectedTable.getRules().isGenerateExcelVo()) {
            if (isLegacyExcelImportEnabled()) {
                addImportElement(conTopClazz);
            }
            addExportElement(conTopClazz);
        }
        if (importWorkflow) {
            addImportWorkflowElement(conTopClazz);
        }

        if (!tc.getJavaControllerGeneratorConfiguration().getFormOptionGeneratorConfigurations().isEmpty()) {
            addOptionElement(conTopClazz);
        }
        addGetDictElement(conTopClazz);
        addSelectByColumnElement(conTopClazz);
        addSelectByTableElement(conTopClazz);
        addDeleteByTableElement(conTopClazz);
        addInsertByTableElement(conTopClazz);
        addGetTreeElement(conTopClazz);
        addGetLayuiTableElement(conTopClazz);
        addStatisticsTotalElement(conTopClazz);
        addStatisticsCustomElement(conTopClazz);
        //重写getListData，如果存在Vo的时候
        if (introspectedTable.getRules().isGenerateVoModel()) {
            Method getListData = new Method("getListData");
            getListData.setVisibility(JavaVisibility.PROTECTED);
            getListData.addAnnotation("@Override");
            FullyQualifiedJavaType returnType = new FullyQualifiedJavaType("com.github.pagehelper.Page");
            returnType.addTypeArgument(entityType);
            getListData.setReturnType(returnType);
            getListData.setReturnRemark("查询语句执行结果列表的PageHelper的Page封装对象");
            Parameter parameter1 = new Parameter(FullyQualifiedJavaType.getStringInstance(), "beanName");
            parameter1.setRemark("        操作服务类beanName。ioc中的beanId");
            getListData.addParameter(parameter1);
            Parameter parameter2 = new Parameter(new FullyQualifiedJavaType("com.vgosoft.mybatis.sqlbuilder.SelectSqlBuilder"), "selectSqlBuilder");
            parameter2.setRemark("列表查询sql builder，已经完成相关条件构建");
            getListData.addParameter(parameter2);
            FullyQualifiedJavaType listInstance = FullyQualifiedJavaType.getNewListInstance();
            listInstance.addTypeArgument(entityVoType);
            Parameter parameter3 = new Parameter(listInstance, "returnResult");
            parameter3.setRemark("    接口最终返回的数据列表");
            getListData.addParameter(parameter3);
            commentGenerator.addMethodJavaDocLine(getListData, "为了转换返回结果为Vo对象而重写父类的方法");
            getListData.addBodyLine("ServiceResult<List<{0}>> result = {1}.selectBySql(selectSqlBuilder);", entityType.getShortName(), introspectedTable.getControllerBeanName());
            getListData.addBodyLine("if (result.hasResult()) {");
            getListData.addBodyLine("returnResult.addAll(mappings.to{0}s(result.getResult()));", entityVoType.getShortName());
            getListData.addBodyLine("}else{");
            getListData.addBodyLine("returnResult.addAll(new ArrayList<>());");
            getListData.addBodyLine("}");
            getListData.addBodyLine("return (Page<{0}>) result.getResult();", entityType.getShortName());
            conTopClazz.addMethod(getListData);
            conTopClazz.addImportedType("java.util.List");
            conTopClazz.addImportedType("com.vgosoft.mybatis.sqlbuilder.SelectSqlBuilder");
            conTopClazz.addImportedType("com.github.pagehelper.Page");
        }
        //追加1、导入监听的工厂方法、2、构造导入Excel模板的样例数据方法
        if (introspectedTable.getRules().isGenerateExcelVo() || importWorkflow) {
            if (isLegacyExcelImportEnabled()) {
            //追加一个导入监听的工厂方法
            Method getImportReadListener = new Method("getImportReadListener");
            getImportReadListener.setVisibility(JavaVisibility.PROTECTED);

            Parameter param = new Parameter(new FullyQualifiedJavaType(entityExcelImportVoType.getFullyQualifiedName()), "param");
            param.setRemark("导入的初始化参数,用来接收需要引入的初始数据");
            getImportReadListener.addParameter(param);

            FullyQualifiedJavaType retListenerType = new FullyQualifiedJavaType("com.vgosoft.plugins.excel.listener.DefaultReadListener");
            retListenerType.addTypeArgument(new FullyQualifiedJavaType(entityExcelImportVoType.getFullyQualifiedName()));
            getImportReadListener.setReturnType(retListenerType);
            getImportReadListener.addBodyLine("return new DefaultReadListener<>();");
            conTopClazz.addMethod(getImportReadListener);
            conTopClazz.addImportedType("com.vgosoft.plugins.excel.listener.DefaultReadListener");
            }

            //追加一个导出的样式方法
            Method getDefaultColumnWidthStyleStrategy = new Method("getDefaultColumnWidthStyleStrategy");
            getDefaultColumnWidthStyleStrategy.setVisibility(JavaVisibility.PROTECTED);
            FullyQualifiedJavaType retCellWriteHandler = new FullyQualifiedJavaType("org.apache.fesod.sheet.write.handler.CellWriteHandler");
            getDefaultColumnWidthStyleStrategy.setReturnType(retCellWriteHandler);
            getDefaultColumnWidthStyleStrategy.addParameter(new Parameter(FullyQualifiedJavaType.getStringInstance(), "type"));
            getDefaultColumnWidthStyleStrategy.addBodyLine("return new DefaultColumnWidthStyleStrategy();");
            conTopClazz.addMethod(getDefaultColumnWidthStyleStrategy);
            conTopClazz.addImportedType("com.vgosoft.plugins.excel.listener.DefaultColumnWidthStyleStrategy");
            conTopClazz.addImportedType("org.apache.fesod.sheet.write.handler.CellWriteHandler");

            //追加一个构造导入Excel模板的样例数据方法
            Method buildTemplateSampleData = new Method("buildTemplateSampleData");
            buildTemplateSampleData.setVisibility(JavaVisibility.PROTECTED);
            FullyQualifiedJavaType retType = FullyQualifiedJavaType.getNewListInstance();
            retType.addTypeArgument(entityExcelImportVoType);
            method.setReturnRemark("模板数据列表对象");
            buildTemplateSampleData.setReturnType(retType);
            commentGenerator.addMethodJavaDocLine(buildTemplateSampleData,
                    "[请在子类中重写此方法]", "构造导入Excel模板中的样例数据，",
                    "当前方法根据类型生成，请重写该方法，以便于样例数据看起来更真实。");
            if (context.getJdkVersion() > JdkVersionEnum.V8.code()) {
                buildTemplateSampleData.addBodyLine("return  List.of(");
                conTopClazz.addImportedType(FullyQualifiedJavaType.getNewListInstance());
            } else {
                buildTemplateSampleData.addBodyLine("return Collections.singletonList(");
                conTopClazz.addImportedType("java.util.Collections");
            }
            buildTemplateSampleData.addBodyLine("        {0}.builder()", entityExcelImportVoType.getShortName());
            VoGeneratorConfiguration voConfiguration =
                    introspectedTable.getTableConfiguration().getVoGeneratorConfiguration();
            VoExcelImportWorkflowConfiguration workflowConfiguration =
                    voConfiguration.getVoExcelImportWorkflowConfiguration();
            VoExcelGeneratorConfiguration voExcelConfiguration = voConfiguration.getVoExcelConfiguration();
            List<String> importIncludeColumns = importWorkflow
                    ? workflowConfiguration.getImportIncludeColumns()
                    : voExcelConfiguration.getImportIncludeColumns();
            Set<String> importExcludeColumns = importWorkflow
                    ? workflowConfiguration.getImportExcludeColumns()
                    : voExcelConfiguration.getImportExcludeColumns();
            Set<String> importIgnoreFields = importWorkflow
                    ? workflowConfiguration.getImportIgnoreFields()
                    : voExcelConfiguration.getImportIgnoreFields();
            List<IntrospectedColumn> introspectedColumns = voGenService.getVoColumns(
                    new ArrayList<>(), importIncludeColumns, importExcludeColumns);
            for (IntrospectedColumn excelVoColumn : introspectedColumns) {
                if (importIgnoreFields.contains(excelVoColumn.getJavaProperty())) {
                    continue;
                }
                buildTemplateSampleData.addBodyLine("                .{0}({1})",
                        excelVoColumn.getJavaProperty(),
                        JavaBeansUtil.getColumnExampleValue(excelVoColumn));
                if (excelVoColumn.isJdbcDateColumn() || excelVoColumn.isJdbcTimeColumn() || excelVoColumn.isJdbcTimeStampColumn()
                        || excelVoColumn.isJava8TimeColumn()) {
                    conTopClazz.addImportedType("com.vgosoft.tool.core.VDateUtils");
                } else if (excelVoColumn.getJdbcType() == JDBCType.DECIMAL.getVendorTypeNumber()) {
                    conTopClazz.addImportedType("java.math.BigDecimal");
                } else if (excelVoColumn.getJdbcType() == JDBCType.BOOLEAN.getVendorTypeNumber()) {
                    conTopClazz.addImportedType("java.lang.Boolean");
                }
            }
            buildTemplateSampleData.addBodyLine("                .build());");
            conTopClazz.addMethod(buildTemplateSampleData);
            conTopClazz.addImportedType(entityExcelImportVoType);
        }

        //追加一个example构造方法
        Map<String, String> nameFragments = new HashMap<>(3);
        if (introspectedTable.getTableConfiguration().getVoGeneratorConfiguration() != null
                && introspectedTable.getTableConfiguration().getVoGeneratorConfiguration().getVoRequestConfiguration() != null
                && introspectedTable.getTableConfiguration().getVoGeneratorConfiguration().getVoRequestConfiguration().getVoNameFragmentGeneratorConfigurations() != null) {
            nameFragments = introspectedTable.getTableConfiguration().getVoGeneratorConfiguration().getVoRequestConfiguration().getVoNameFragmentGeneratorConfigurations()
                    .stream().collect(Collectors.toMap(VoNameFragmentGeneratorConfiguration::getColumn, VoNameFragmentGeneratorConfiguration::getFragment, (k1, k2) -> k2));
        }
        Method buildExample = new Method("buildExample");
        buildExample.setVisibility(JavaVisibility.PROTECTED);
        //对象参数
        FullyQualifiedJavaType paramType = introspectedTable.getRules().isGenerateRequestVo() ? entityRequestVoType : introspectedTable.getRules().isGenerateVoModel() ? entityVoType : entityType;
        Parameter parameter = new Parameter(paramType, paramType.getShortNameFirstLowCase());
        parameter.setRemark("传入的条件值");
        buildExample.setReturnRemark("查询对象");
        buildExample.addParameter(parameter);
        buildExample.setReturnType(exampleType);
        commentGenerator.addMethodJavaDocLine(buildExample, "[请在子类中重写此方法]", "根据actionType构造不同的查询条件");
        FullyQualifiedJavaType type = parameter.getType();
        List<IntrospectedColumn> columns;
        boolean isContainOrderByClause = false;
        if (introspectedTable.getTopLevelClassExampleFields().containsKey(type.getShortName())) {
            final List<String> fNames = introspectedTable.getTopLevelClassExampleFields().get(type.getShortName());
            isContainOrderByClause = fNames.contains("orderByClause");
            columns = introspectedTable.getNonBlobColumns().stream()
                    .filter(c -> fNames.contains(c.getJavaProperty()))
                    .collect(Collectors.toList());
        } else {
            columns = introspectedTable.getNonBlobColumns();
        }
        if (!columns.isEmpty()) {
            buildExample.addBodyLine("{0} example = new {0}();\n" +
                    "        {0}.Criteria criteria = example.createCriteria();", exampleType.getShortName());
            introspectedTable.getColumn(DefaultColumnNameEnum.DELETE_FLAG.columnName()).ifPresent(column -> buildExample.addBodyLine("if ({0}.isIgnoreDeleteFlag()) '{'example.setIgnoreDeleteFlag(true);'}'", paramType.getShortNameFirstLowCase()));
            buildExample.addBodyLine("if ({0}.isIgnorePermissionAnnotation()) '{'example.setIgnorePermissionAnnotation(true);'}'", paramType.getShortNameFirstLowCase());
            if (introspectedTable.getRules().isGenerateHideListBin()) {
                buildExample.addBodyLine("if ({0}.isHideIds()) '{'", paramType.getShortNameFirstLowCase());
                buildExample.addBodyLine("List<String> filterIds = sysPerFilterOutBinImpl.getCurrentUserFilterOutBinIds(\"{0}\");", entityType.getShortName().toLowerCase());
                buildExample.addBodyLine("if (!filterIds.isEmpty()) {");
                buildExample.addBodyLine("criteria.andIdNotIn(filterIds);");
                buildExample.addBodyLine("}");
                buildExample.addBodyLine("}");
            }
            // excludeIds 通用排除条件：选择式主子表弹窗下发的"表内已选源"主键集合，
            // 仅 RequestVo 携带该属性；子类 buildExample 重写时与 actionType 条件并存
            if (introspectedTable.getRules().isGenerateRequestVo() && !introspectedTable.getPrimaryKeyColumns().isEmpty()) {
                String pkNotInMethod = initializeAndMethodName(introspectedTable.getPrimaryKeyColumns().get(0)) + "NotIn";
                buildExample.addBodyLine("if (!VStringUtil.isBlank({0}.getExcludeIds())) '{'", paramType.getShortNameFirstLowCase());
                buildExample.addBodyLine("criteria.{0}(java.util.Arrays.asList({1}.getExcludeIds().split(\",\")));", pkNotInMethod, paramType.getShortNameFirstLowCase());
                buildExample.addBodyLine("}");
                conTopClazz.addImportedType(V_STRING_UTIL);
            }
            for (IntrospectedColumn column : columns) {
                String getterMethodName = JavaBeansUtil.getGetterMethodName(column.getJavaProperty(), column.getFullyQualifiedJavaType());
                boolean isBetween = nameFragments.containsKey(column.getActualColumnName()) && "between".equalsIgnoreCase(nameFragments.get(column.getActualColumnName()));
                if (column.isJdbcCharacterColumn()) {
                    if (isBetween) {
                        buildExample.addBodyLine("if (!VStringUtil.isBlank({0}.{1}())  && !VStringUtil.isBlank({0}.{1}Other())) '{'", type.getShortNameFirstLowCase(), getterMethodName);
                    } else {
                        buildExample.addBodyLine("if (!VStringUtil.isBlank({0}.{1}())) '{'", type.getShortNameFirstLowCase(), getterMethodName);
                    }
                    conTopClazz.addImportedType(V_STRING_UTIL);
                } else {
                    if (isBetween) {
                        buildExample.addBodyLine("if ({0}.{1}() != null  && {0}.{1}Other() != null) '{'", type.getShortNameFirstLowCase(), getterMethodName);
                    } else {
                        buildExample.addBodyLine("if ({0}.{1}() != null) '{'", type.getShortNameFirstLowCase(), getterMethodName);
                    }
                }
                String methodName = initializeAndMethodName(column) + nameFragments.getOrDefault(column.getActualColumnName(), "EqualTo");
                if (isBetween) {
                    buildExample.addBodyLine("criteria.{0}({1}.{2}(),{1}.{2}Other());"
                            , methodName
                            , type.getShortNameFirstLowCase()
                            , getterMethodName);
                } else {
                    if (column.isJdbcCharacterColumn()) {
                        addCharacterColumnCondition(buildExample, conTopClazz, column,
                                type.getShortNameFirstLowCase(), getterMethodName, methodName);
                    } else {
                        buildExample.addBodyLine("criteria.{0}({1}.{2}());"
                                , methodName
                                , type.getShortNameFirstLowCase()
                                , getterMethodName);
                    }
                }
                if (isBetween) {
                    if (column.isJdbcCharacterColumn()) {
                        buildExample.addBodyLine("'}'else if (!VStringUtil.isBlank({0}.{1}())) '{'", type.getShortNameFirstLowCase(), getterMethodName);
                    } else {
                        buildExample.addBodyLine("'}'else if ({0}.{1}() != null) '{'", type.getShortNameFirstLowCase(), getterMethodName);
                    }
                    buildExample.addBodyLine("criteria.{0}({1}.{2}());"
                            , initializeAndMethodName(column) + "EqualTo"
                            , type.getShortNameFirstLowCase()
                            , getterMethodName);
                }
                buildExample.addBodyLine("}");
            }

            //增加任意条件
            if (introspectedTable.getRules().isGenerateRequestVo()) {
                String alias = introspectedTable.getTableConfiguration().getAlias();
                String allowedColumns = introspectedTable.getNonBlobColumns().stream()
                        .map(column -> "\"" + escapeStringForJava(column.getActualColumnName()) + "\"")
                        .collect(Collectors.joining(", "));
                conTopClazz.addImportedType("com.vgosoft.web.utils.ParameterUtil");
                conTopClazz.addImportedType("java.util.Set");
                buildExample.addBodyLine("String safeCondition = ParameterUtil.parseCondition({0}.getAnyWhereCondition(), \"{1}\", Set.of({2}));",
                        type.getShortNameFirstLowCase(), escapeStringForJava(alias == null ? "" : alias), allowedColumns);
                buildExample.addBodyLine("if (!safeCondition.isEmpty()) {");
                buildExample.addBodyLine("criteria.andTrustedCondition(safeCondition);");
                buildExample.addBodyLine("}");
            }

            //排序语句
            if (isContainOrderByClause) {
                String orderByAlias = introspectedTable.getTableConfiguration().getAlias();
                String orderByAllowedColumns = introspectedTable.getNonBlobColumns().stream()
                        .map(column -> "\"" + escapeStringForJava(column.getActualColumnName()) + "\"")
                        .collect(Collectors.joining(", "));
                buildExample.addBodyLine("List<String> orderBy = new ArrayList<>();");
                buildExample.addBodyLine("String orderByClause = ParameterUtil.parseOrderByClause({0}.getOrderByClause(), \"{1}\", Set.of({2}));",
                        type.getShortNameFirstLowCase(), escapeStringForJava(orderByAlias == null ? "" : orderByAlias), orderByAllowedColumns);
                buildExample.addBodyLine("if (VStringUtil.stringHasValue(orderByClause)) {");
                buildExample.addBodyLine("orderBy.add(orderByClause);");
                buildExample.addBodyLine("}");
                if (introspectedTable.getColumn(DefaultColumnNameEnum.SORT.columnName()).isPresent()) {
                    buildExample.addBodyLine("if (!orderByClause.toLowerCase().contains(DefaultColumnNameEnum.SORT.columnName())) {");
                    buildExample.addBodyLine("orderBy.add(DefaultColumnNameEnum.SORT.columnName()+\" asc\");",DefaultColumnNameEnum.SORT.columnName());
                    buildExample.addBodyLine("}");
                }
                if (introspectedTable.getColumn(DefaultColumnNameEnum.CREATE_TIME.columnName()).isPresent()) {
                    buildExample.addBodyLine("if (!orderByClause.toLowerCase().contains(DefaultColumnNameEnum.CREATE_TIME.columnName())) {");
                    buildExample.addBodyLine("orderBy.add(DefaultColumnNameEnum.CREATE_TIME.columnName()+\" desc\");");
                    buildExample.addBodyLine("}");
                } else if (introspectedTable.getColumn(DefaultColumnNameEnum.UPDATE_TIME.fieldName()).isPresent()) {
                    buildExample.addBodyLine("if (!orderByClause.toLowerCase().contains(DefaultColumnNameEnum.UPDATE_TIME.fieldName())) {");
                    buildExample.addBodyLine("orderBy.add(DefaultColumnNameEnum.UPDATE_TIME.fieldName()+\" desc\");");
                    buildExample.addBodyLine("}");
                }
                buildExample.addBodyLine("if (!orderBy.isEmpty()) {");
                buildExample.addBodyLine("example.setOrderByClause(String.join(SymbolConstants.COMMA, orderBy));");
                buildExample.addBodyLine("}");
                conTopClazz.addImportedType("com.vgosoft.web.utils.ParameterUtil");
                conTopClazz.addImportedType("java.util.Set");
                conTopClazz.addImportedType(V_STRING_UTIL);
                conTopClazz.addImportedType("com.vgosoft.core.constant.SymbolConstants");
                conTopClazz.addImportedType("com.vgosoft.core.constant.enums.db.DefaultColumnNameEnum");
            }
            buildExample.addBodyLine("return example;");
        }
        if (buildExample.getBodyLines().isEmpty()) {
            buildExample.addBodyLine("return new {0}();", exampleType.getShortName());
        }
        conTopClazz.addMethod(buildExample);

        //追加一个获取example构造方法返回的Criteria的工具方法
        Method getCriteriaList = new Method("getCriteriaList");
        getCriteriaList.setVisibility(JavaVisibility.PROTECTED);
        getCriteriaList.addParameter(new Parameter(exampleType, "example"));
        FullyQualifiedJavaType criteria = new FullyQualifiedJavaType(exampleType.getFullyQualifiedName() + ".Criteria");
        FullyQualifiedJavaType listInstance = FullyQualifiedJavaType.getNewListInstance();
        listInstance.addTypeArgument(criteria);
        getCriteriaList.setReturnType(listInstance);
        //方法体内容
        getCriteriaList.addBodyLine("List<{0}.Criteria> criteriaList = new ArrayList<>(example.getOredCriteria());", exampleType.getShortName());
        getCriteriaList.addBodyLine("if (criteriaList.isEmpty()) {");
        getCriteriaList.addBodyLine("criteriaList.add(example.createCriteria());");
        getCriteriaList.addBodyLine("}");
        getCriteriaList.addBodyLine("return criteriaList;");
        conTopClazz.addImportedType("java.util.ArrayList");
        conTopClazz.addImportedType(listInstance);
        conTopClazz.addImportedType(criteria);
        conTopClazz.addMethod(getCriteriaList);

        // 增加类的javaDoc注释
        commentGenerator.addModelClassComment(conTopClazz,
                VStringUtil.format("{0} 控制器抽象类,提供了{0}的基本CRUD操作和其他相关功能。", introspectedTable.getRemarks(true)),
                true,
                classComments.toArray(new String[0]));

        //追加到列表
        boolean controllerGenerated = context.getPlugins().controllerGenerated(conTopClazz, introspectedTable);
        if (introspectedTable.getRules().isGenerateExcelImportWorkflow()) {
            if (!controllerGenerated) {
                throw new IllegalArgumentException("excelImport requires the generated Controller for "
                        + introspectedTable.getFullyQualifiedTable());
            }
            Method previewMethod = conTopClazz.getMethods().stream()
                    .filter(candidate -> ("importPreview" + entityType.getShortName()).equals(candidate.getName()))
                    .findFirst().orElse(null);
            Method importMethod = conTopClazz.getMethods().stream()
                    .filter(candidate -> ("import" + entityType.getShortName()).equals(candidate.getName()))
                    .findFirst().orElse(null);
            boolean preview = previewMethod != null
                    && previewMethod.getAnnotations().stream().anyMatch(annotation -> annotation.contains("import/preview"))
                    && previewMethod.getBodyLines().stream().anyMatch(line -> line.contains("previewExcelImport("));
            boolean directImport = importMethod != null
                    && importMethod.getAnnotations().stream().anyMatch(annotation ->
                            annotation.contains("RequestMethod.POST") || annotation.contains("PostMapping"))
                    && importMethod.getBodyLines().stream()
                    .anyMatch(line -> line.contains("parseExcelImport(file, param)"))
                    && importMethod.getBodyLines().stream()
                    .anyMatch(line -> line.contains("insertOrUpdate"));
            if (!preview || !directImport) {
                throw new IllegalArgumentException("excelImport Controller endpoints were removed by a plugin for "
                        + introspectedTable.getFullyQualifiedTable());
            }
        }
        if (controllerGenerated) {
            // 白名单可能配置了但未命中任何端点（如仅 relation 而表无关系端点），
            // 按方法上实际存在的注解决定是否引入 import，避免零权限输出残留未使用 import
            if (conTopClazz.getMethods().stream()
                    .flatMap(m -> m.getAnnotations().stream())
                    .anyMatch(annotation -> annotation.contains("@PreAuthorize"))) {
                conTopClazz.addImportedType("org.springframework.security.access.prepost.PreAuthorize");
            }
            answer.add(conTopClazz);
        }
        //生成子类
        String subControllerName = entityType.getShortName() + "Controller";
        sb.setLength(0);
        sb.append(javaControllerGeneratorConfiguration.getTargetPackage());
        sb.append(".").append(subControllerName);
        FullyQualifiedJavaType conSubClazzType = new FullyQualifiedJavaType(sb.toString());
        TopLevelClass conSubTopClazz = new TopLevelClass(conSubClazzType);
        commentGenerator.addJavaFileComment(conSubTopClazz,true);
        conSubTopClazz.setVisibility(JavaVisibility.PUBLIC);
        if (introspectedTable.getRules().isGenerateCachePo()) {
            addCacheConfig(conSubTopClazz);
        }
        conSubTopClazz.setSuperClass(conClazzType);
        conSubTopClazz.addImportedType(conClazzType);
        conSubTopClazz.addImportedType("org.springframework.web.bind.annotation.*");
        conSubTopClazz.addAnnotation("@RestController");
        conSubTopClazz.addAnnotation(new RequestMappingDesc(Mb3GenUtil.getControllerBaseMappingPath(introspectedTable)).toAnnotation());
        //构造器
        Method conMethod = new Method(subControllerName);
        conMethod.setConstructor(true);
        conMethod.setVisibility(JavaVisibility.PUBLIC);

        Parameter parameterSubBean = new Parameter(bizInfType, introspectedTable.getControllerBeanName());
        parameterSubBean.setRemark("业务服务类，提供对PO的操作");
        conMethod.addParameter(parameterSubBean);
        conSubTopClazz.addImportedType(bizInfType);

        if (introspectedTable.getRules().isGenerateAnyVo()) {
            conSubTopClazz.addImportedType(entityMappings);
            Parameter parameterMappings = new Parameter(entityMappings, "mappings");
            parameterMappings.setRemark("Vo的映射类，提供Vo与Po之间的转换");
            conMethod.addParameter(parameterMappings);
            conMethod.addBodyLine("super({0}, mappings);", introspectedTable.getControllerBeanName());
        } else {
            conMethod.addBodyLine("super({0});", introspectedTable.getControllerBeanName());
        }
        commentGenerator.addMethodJavaDocLine(conMethod);
        // 增加类的javaDoc注释
        commentGenerator.addModelClassComment(conSubTopClazz,
                VStringUtil.format("{0}控制器。", introspectedTable.getRemarks(true)),
                false,
                VStringUtil.format("该类继承自'{'@link {0}'}'，",conTopClazz.getType().getShortNameWithoutTypeArguments()),
                VStringUtil.format("用于扩展或重写{0}。",conTopClazz.getType().getShortNameWithoutTypeArguments()));
        conSubTopClazz.addMethod(conMethod);
        boolean overridable = Mb3GenUtil.fileOverridable(javaControllerGeneratorConfiguration.getTargetProject(), conSubClazzType.getPackageName(), subControllerName+ ".java");
        if (overridable) {
            boolean subControllerGenerated =
                    context.getPlugins().subControllerGenerated(conSubTopClazz, introspectedTable);
            if (introspectedTable.getRules().isGenerateExcelImportWorkflow() && !subControllerGenerated) {
                throw new IllegalArgumentException("excelImport requires the generated Controller extension for "
                        + introspectedTable.getFullyQualifiedTable());
            }
            if (subControllerGenerated) {
                answer.add(conSubTopClazz);
            }
        }
        return answer;
    }

    private void addRecycleElement(TopLevelClass conTopClazz) {
        AbstractControllerElementGenerator elementGenerator = new RecycleBatchElementGenerator();
        initializeAndExecuteGenerator(elementGenerator, conTopClazz);
    }

    private void addHideBatchElement(TopLevelClass conTopClazz) {
        AbstractControllerElementGenerator elementGenerator = new HideBatchElementGenerator();
        initializeAndExecuteGenerator(elementGenerator, conTopClazz);
    }

    private void addNewInstanceElement(TopLevelClass conTopClazz) {
        if (introspectedTable.getRules().isGenerateCreateVo()) {
            AbstractControllerElementGenerator elementGenerator = new NewInstanceElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, conTopClazz);
        }
    }

    private void addGetLayuiTableElement(TopLevelClass conTopClazz) {
        if (introspectedTable.getRules().isGenerateInnerTable()) {
            AbstractControllerElementGenerator elementGenerator = new GetLayuiTableElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, conTopClazz);
        }
    }

    private void addGetTreeElement(TopLevelClass parentElement) {
        Set<String> columnNames = introspectedTable.getTableConfiguration().getColumnNames();
        if (columnNames.contains(DefaultColumnNameEnum.PARENT_ID.columnName())
                && columnNames.contains(DefaultColumnNameEnum.ID.columnName())
                && columnNames.contains(DefaultColumnNameEnum.NAME.columnName())) {
            AbstractControllerElementGenerator elementGenerator = new FetchTreeDataElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addSelectByTableElement(TopLevelClass parentElement) {
        if (introspectedTable.getTableConfiguration().getSelectByTableGeneratorConfiguration().stream().anyMatch(c -> c.isEnableSplit() || c.isEnableUnion())) {
            AbstractControllerElementGenerator elementGenerator = new SelectByTableGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addDeleteByTableElement(TopLevelClass parentElement) {
        if (introspectedTable.getTableConfiguration().getSelectByTableGeneratorConfiguration().stream().anyMatch(SelectByTableGeneratorConfiguration::isEnableSplit)) {
            AbstractControllerElementGenerator elementGenerator = new DeleteByTableGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addInsertByTableElement(TopLevelClass parentElement) {
        if (introspectedTable.getTableConfiguration().getSelectByTableGeneratorConfiguration().stream().anyMatch(SelectByTableGeneratorConfiguration::isEnableUnion)) {
            AbstractControllerElementGenerator elementGenerator = new InsertByTableGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addViewElement(TopLevelClass parentElement) {
        List<HtmlGeneratorConfiguration> htmlGeneratorConfigurations = introspectedTable.getTableConfiguration().getHtmlMapGeneratorConfigurations();
        if (htmlGeneratorConfigurations.stream().anyMatch(h -> h.isGenerate() && stringHasValue(h.getViewPath()))) {
            AbstractControllerElementGenerator elementGenerator = new ViewElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addGetElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateSelectByPrimaryKey()) {
            AbstractControllerElementGenerator elementGenerator = new GetElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addGetDictElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateCachePo()) {
            AbstractControllerElementGenerator elementGenerator = new GetDictElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addListElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateRequestVo()) {
            AbstractControllerElementGenerator elementGenerator = new ListElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addCreateElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateCreateVo()) {
            AbstractControllerElementGenerator elementGenerator = new CreateElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addCreateBatchElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateInsertBatch() && introspectedTable.getRules().isGenerateCreateVo()) {
            AbstractControllerElementGenerator elementGenerator = new CreateBatchElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addSelectByColumnElement(TopLevelClass parentElement) {
        List<SelectByColumnGeneratorConfiguration> columnGeneratorConfigurations = introspectedTable.getTableConfiguration().getSelectByColumnGeneratorConfigurations();
        columnGeneratorConfigurations.stream()
                .filter(SelectByColumnGeneratorConfiguration::getGenControllerMethod)
                .forEach(c -> {
                            AbstractControllerElementGenerator elementGenerator = new SelectByColumnGenerator(c);
                            initializeAndExecuteGenerator(elementGenerator, parentElement);
                            if (c.isEnableDelete()) {
                                AbstractControllerElementGenerator deleteGenerator = new DeleteByColumnGenerator(c);
                                initializeAndExecuteGenerator(deleteGenerator, parentElement);
                            }
                        }
                );
    }

    private void addStatisticsTotalElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateStatisticsElement(StatTypeEnum.TOTAL)) {
            if (introspectedTable.getTableConfiguration().getJavaServiceImplGeneratorConfiguration().getStatisticsConfigurations().stream()
                    .anyMatch(StatisticsDateDimGeneratorConfiguration::getGenControllerMethod)) {
                AbstractControllerElementGenerator elementGenerator = new StatisticsTotalElementGenerator();
                initializeAndExecuteGenerator(elementGenerator, parentElement);
            }
        }
    }

    private void addStatisticsCustomElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateCustomStatisticsElement()) {
            if (introspectedTable.getTableConfiguration().getJavaServiceImplGeneratorConfiguration().getStatisticsCustomConfigurations().stream()
                    .anyMatch(StatisticsCustomGeneratorConfiguration::getGenControllerMethod)) {
                AbstractControllerElementGenerator elementGenerator = new StatisticsCustomElementGenerator();
                initializeAndExecuteGenerator(elementGenerator, parentElement);
            }
        }
    }

    private void addUpdateElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateUpdateByPrimaryKeySelective()) {
            AbstractControllerElementGenerator elementGenerator = new UpdateElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addUpdateBatchElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateUpdateBatch()) {
            AbstractControllerElementGenerator elementGenerator = new UpdateBatchElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addDeleteElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateDeleteByPrimaryKey()) {
            AbstractControllerElementGenerator elementGenerator = new DeleteElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addDeleteBatchElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateDeleteByExample()) {
            AbstractControllerElementGenerator elementGenerator = new DeleteBatchElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    /**
     * save-batch端点：三个批量写原语齐备且均未被停用时生成，
     * 权限注解与权限数据由白名单（apiPermissions）控制，匹配键为saveBatch。
     */
    private void addSaveBatchElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateInsertBatch()
                && introspectedTable.getRules().generateUpdateBatch()
                && introspectedTable.getRules().generateDeleteByExample()
                && !DisabledServiceEntries.isSaveBatchDelegationDisabled(introspectedTable)) {
            AbstractControllerElementGenerator elementGenerator = new SaveBatchElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addUploadElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateFileUpload()) {
            AbstractControllerElementGenerator elementGenerator = new UploadElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addDownloadElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateFileUpload()) {
            AbstractControllerElementGenerator elementGenerator = new DownloadElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addGetDefaultViewElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateViewVo()) {
            AbstractControllerElementGenerator elementGenerator = new GetDefaultViewElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addGetDefaultViewConfigElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateViewVo()) {
            AbstractControllerElementGenerator elementGenerator = new GetDefaultViewConfigElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addOptionElement(TopLevelClass parentElement) {
        for (FormOptionGeneratorConfiguration formOptionGeneratorConfiguration : introspectedTable.getTableConfiguration().getJavaControllerGeneratorConfiguration().getFormOptionGeneratorConfigurations()) {
            AbstractControllerElementGenerator elementGenerator = new OptionElementGenerator(formOptionGeneratorConfiguration);
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addTemplateElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateExcelVo()
                || introspectedTable.getRules().isGenerateExcelImportWorkflow()) {
            AbstractControllerElementGenerator elementGenerator = new TemplateElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addImportElement(TopLevelClass parentElement) {
        if (isLegacyExcelImportEnabled()) {
            AbstractControllerElementGenerator elementGenerator = new ImportElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private boolean isLegacyExcelImportEnabled() {
        return introspectedTable.getRules().isGenerateExcelVo()
                && !introspectedTable.getRules().isGenerateExcelImportWorkflow()
                && !SensitiveFieldResolver.isEnabled(introspectedTable);
    }

    private void addImportWorkflowElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateExcelImportWorkflow()) {
            AbstractControllerElementGenerator elementGenerator = new ImportWorkflowElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addExportElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateExcelVo()) {
            AbstractControllerElementGenerator elementGenerator = new ExportElementGenerator();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    protected void initializeAndExecuteGenerator(
            AbstractControllerElementGenerator elementGenerator,
            TopLevelClass parentElement) {
        elementGenerator.setContext(context);
        elementGenerator.setIntrospectedTable(introspectedTable);
        elementGenerator.setProgressCallback(progressCallback);
        elementGenerator.setWarnings(warnings);
        elementGenerator.initGenerator();
        elementGenerator.addElements(parentElement);
    }

    /**
     * buildExample 中单个字符列的条件发射：多值列恒走任一命中谓词；其余字符列按值含逗号与否
     * 分流（逗号集合任一命中/单值等值）。列限定名带表别名前缀，与 {@code parseFilter} 输出一致。
     */
    void addCharacterColumnCondition(Method buildExample, TopLevelClass conTopClazz,
                                     IntrospectedColumn column, String variableName,
                                     String getterMethodName, String methodName) {
        String tableAlias = introspectedTable.getTableConfiguration().getAlias();
        String qualifiedColumn = escapeStringForJava(stringHasValue(tableAlias)
                ? tableAlias + "." + column.getActualColumnName() : column.getActualColumnName());
        if (column.isMultiValue()) {
            buildExample.addBodyLine("criteria.andBoundCondition(MultiValueConditions.any(\"{0}\", {1}.{2}()));"
                    , qualifiedColumn
                    , variableName
                    , getterMethodName);
        } else {
            buildExample.addBodyLine("if (VStringUtil.indexOf({0}.{1}(), SymbolConstants.COMMA.charAt(0)) > -1) '{'", variableName, getterMethodName);
            buildExample.addBodyLine("criteria.andBoundCondition(MultiValueConditions.any(\"{0}\", {1}.{2}()));"
                    , qualifiedColumn
                    , variableName
                    , getterMethodName);
            buildExample.addBodyLine("}else{");
            buildExample.addBodyLine("criteria.{0}({1}.{2}());"
                    , methodName
                    , variableName
                    , getterMethodName);
            buildExample.addBodyLine("}");
            conTopClazz.addImportedType("com.vgosoft.core.constant.SymbolConstants");
        }
        conTopClazz.addImportedType("com.vgosoft.web.utils.MultiValueConditions");
    }

    /**
     * 生成andXXX方法的名称
     * @param introspectedColumn 内省列
     * @return andXXX方法名称
     */
    private String initializeAndMethodName(IntrospectedColumn introspectedColumn) {
        StringBuilder sb = new StringBuilder();
        sb.append(introspectedColumn.getJavaProperty());
        sb.setCharAt(0, Character.toUpperCase(sb.charAt(0)));
        sb.insert(0, "and");
        return sb.toString();
    }
}
