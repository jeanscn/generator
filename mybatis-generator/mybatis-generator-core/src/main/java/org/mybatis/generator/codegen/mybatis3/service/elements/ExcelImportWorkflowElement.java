package org.mybatis.generator.codegen.mybatis3.service.elements;

import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.JavaVisibility;
import org.mybatis.generator.api.dom.java.Method;
import org.mybatis.generator.api.dom.java.Parameter;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.service.AbstractServiceElementGenerator;
import org.mybatis.generator.config.VoExcelImportWorkflowConfiguration;

/**
 * 生成 Excel 导入工作流的服务方法与业务扩展钩子：共享有界解析、监听器工厂钩子与预览组装钩子。
 *
 * @author vgosoft
 */
public class ExcelImportWorkflowElement extends AbstractServiceElementGenerator {

    @Override
    public void addElements(TopLevelClass parentElement) {
        VoExcelImportWorkflowConfiguration configuration =
                tc.getVoGeneratorConfiguration().getVoExcelImportWorkflowConfiguration();
        FullyQualifiedJavaType importVo = configuration.getExcelImportType();
        FullyQualifiedJavaType previewType =
                new FullyQualifiedJavaType("com.vgosoft.plugins.excel.pojo.vo.VgoExcelImportPreviewVo");
        previewType.addTypeArgument(importVo);
        FullyQualifiedJavaType listenerType =
                new FullyQualifiedJavaType("com.vgosoft.plugins.excel.listener.DefaultReadListener");
        listenerType.addTypeArgument(importVo);
        FullyQualifiedJavaType parseResultType =
                new FullyQualifiedJavaType("com.vgosoft.plugins.excel.service.VgoFesodSheet.BoundedReadResult");
        parseResultType.addTypeArgument(importVo);
        FullyQualifiedJavaType listType = FullyQualifiedJavaType.getNewListInstance();
        listType.addTypeArgument(importVo);
        FullyQualifiedJavaType rowErrorType =
                new FullyQualifiedJavaType("com.vgosoft.plugins.excel.pojo.vo.VgoExcelImportRowErrorVo");
        FullyQualifiedJavaType rowErrorListType = FullyQualifiedJavaType.getNewListInstance();
        rowErrorListType.addTypeArgument(rowErrorType);

        addParseMethod(parentElement, configuration, importVo, listenerType, parseResultType);
        addReadListenerHook(parentElement, importVo, listenerType);
        addPreviewMethod(parentElement, configuration, importVo, previewType, parseResultType);
        addPreviewHook(parentElement, listType, rowErrorListType, previewType);

        parentElement.addImportedType(importVo);
        parentElement.addImportedType(previewType);
        parentElement.addImportedType(rowErrorType);
        parentElement.addImportedType(listType);
        parentElement.addImportedType(parseResultType);
        parentElement.addImportedType("com.vgosoft.plugins.excel.service.VgoFesodSheet");
        parentElement.addImportedType("com.vgosoft.plugins.excel.listener.DefaultReadListener");
        parentElement.addImportedType("org.springframework.web.multipart.MultipartFile");
        parentElement.addImportedType("java.io.IOException");
    }

    /**
     * 预览与直写共用的有界解析入口：经监听器钩子产物按配置限额解析文件，
     * 结构化行错误随结果返回，行错误不抛出、由调用端点决策。
     */
    private void addParseMethod(TopLevelClass parentElement,
                                VoExcelImportWorkflowConfiguration configuration,
                                FullyQualifiedJavaType importVo,
                                FullyQualifiedJavaType listenerType,
                                FullyQualifiedJavaType parseResultType) {
        Method parse = serviceMethods.getParseExcelImportMethod(parentElement, false);
        parse.addAnnotation("@Override");
        parse.addBodyLine("if (file == null || file.isEmpty()) {");
        parse.addBodyLine("throw new IllegalArgumentException(\"Excel 文件不能为空\");");
        parse.addBodyLine("}");
        parse.addBodyLine("return VgoFesodSheet.readBounded(");
        parse.addBodyLine("        file, " + importVo.getShortName() + ".class, createExcelImportReadListener(param),");
        parse.addBodyLine("        new VgoFesodSheet.ImportReadLimits("
                + configuration.getMaxInputBytes() + "L, "
                + configuration.getMaxExpandedBytes() + "L, "
                + configuration.getMaxEntryBytes() + "L, "
                + configuration.getMaxZipEntries() + ", "
                + configuration.getMaxRows() + ", "
                + configuration.getMaxErrorMessages() + "));");
        parentElement.addMethod(parse);
    }

    /**
     * 导入行读取监听器工厂钩子：默认返回无业务校验的裸监听器，业务子类重写
     * 注入自定义监听器即可同时作用于 import/preview 与 import 两个端点。
     */
    private void addReadListenerHook(TopLevelClass parentElement,
                                     FullyQualifiedJavaType importVo,
                                     FullyQualifiedJavaType listenerType) {
        Method hook = new Method("createExcelImportReadListener");
        hook.setVisibility(JavaVisibility.PROTECTED);
        hook.setReturnType(listenerType);
        Parameter param = new Parameter(importVo, "param");
        param.setRemark("导入初始化参数（如主表关联标识），预览端点传入空对象");
        hook.addParameter(param);
        commentGenerator.addMethodJavaDocLine(hook,
                "由业务子类重写以注入带校验/转换逻辑的导入监听器，默认使用无业务处理的裸监听器");
        hook.addBodyLine("return new DefaultReadListener<>();");
        parentElement.addMethod(hook);
    }

    private void addPreviewMethod(TopLevelClass parentElement,
                                  VoExcelImportWorkflowConfiguration configuration,
                                  FullyQualifiedJavaType importVo,
                                  FullyQualifiedJavaType previewType,
                                  FullyQualifiedJavaType parseResultType) {
        Method preview = serviceMethods.getPreviewExcelImportMethod(parentElement, false);
        preview.addAnnotation("@Override");
        preview.addBodyLine(parseResultType.getShortName()
                + " parsed = parseExcelImport(file, new " + importVo.getShortName() + "());");
        preview.addBodyLine(previewType.getShortName()
                + " result = createExcelImportPreview(parsed.rows(), parsed.errors());");
        preview.addBodyLine("if (result == null || result.getRowCount() < 0 || result.getRowCount() > "
                + configuration.getMaxRows());
        preview.addBodyLine("        || result.getRows() == null || result.getRows().size() > "
                + configuration.getMaxRows());
        preview.addBodyLine("        || result.getErrors() == null || result.getErrors().size() > "
                + configuration.getMaxErrorMessages() + ") {");
        preview.addBodyLine("throw new IllegalStateException(\"Excel 导入预览结果超过配置限额或未返回有效结果\");");
        preview.addBodyLine("}");
        preview.addBodyLine("return result;");
        parentElement.addMethod(preview);
    }

    /**
     * 预览结果组装钩子：默认直接以解析行与结构化行错误构建预览结果（不写库、
     * 不签发凭证），业务子类仅在有额外预览加工需求时重写。
     */
    private void addPreviewHook(TopLevelClass parentElement,
                               FullyQualifiedJavaType listType,
                               FullyQualifiedJavaType rowErrorListType,
                               FullyQualifiedJavaType previewType) {
        Method previewHook = new Method("createExcelImportPreview");
        previewHook.setVisibility(JavaVisibility.PROTECTED);
        previewHook.setReturnType(previewType);
        Parameter rows = new Parameter(listType, "rows");
        rows.setRemark("有界解析得到的导入行");
        previewHook.addParameter(rows);
        Parameter errors = new Parameter(rowErrorListType, "errors");
        errors.setRemark("解析期收集的结构化行错误");
        previewHook.addParameter(errors);
        commentGenerator.addMethodJavaDocLine(previewHook,
                "默认以解析行与行错误组装预览结果，业务子类可重写扩展预览加工，不得在此执行业务数据提交");
        previewHook.addBodyLine(previewType.getShortName() + " preview = new " + previewType.getShortName() + "();");
        previewHook.addBodyLine("preview.setRows(rows);");
        previewHook.addBodyLine("preview.setRowCount(rows == null ? 0 : rows.size());");
        previewHook.addBodyLine("preview.setErrors(errors);");
        previewHook.addBodyLine("return preview;");
        parentElement.addMethod(previewHook);
    }
}
