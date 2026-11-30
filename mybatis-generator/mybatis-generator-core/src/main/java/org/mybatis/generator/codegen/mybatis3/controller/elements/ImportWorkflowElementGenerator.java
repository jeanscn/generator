package org.mybatis.generator.codegen.mybatis3.controller.elements;

import com.vgosoft.core.constant.enums.core.RequestMethodEnum;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.Method;
import org.mybatis.generator.api.dom.java.Parameter;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.controller.AbstractControllerElementGenerator;
import org.mybatis.generator.config.VoExcelImportWorkflowConfiguration;
import org.mybatis.generator.custom.annotations.RequestMappingDesc;
import org.mybatis.generator.custom.annotations.swagger3.OperationDesc;
import org.mybatis.generator.custom.enums.ReturnTypeEnum;
import org.mybatis.generator.internal.util.JavaBeansUtil;

import static org.mybatis.generator.custom.ConstantsUtil.MULTIPART_FILE;
import static org.mybatis.generator.custom.ConstantsUtil.RESPONSE_RESULT;

/**
 * 生成 Excel 导入工作流接口：预览端点与一次性直写端点共存，共用服务侧有界解析与监听器钩子。
 *
 * @author vgosoft-agent
 * @author vgosoft
 */
public class ImportWorkflowElementGenerator extends AbstractControllerElementGenerator {

    @Override
    public void addElements(TopLevelClass parentElement) {
        addPreviewElement(parentElement);
        addImportElement(parentElement);
    }

    private void addPreviewElement(TopLevelClass parentElement) {
        FullyQualifiedJavaType multipartFile = new FullyQualifiedJavaType(MULTIPART_FILE);
        FullyQualifiedJavaType previewType =
                new FullyQualifiedJavaType("com.vgosoft.plugins.excel.pojo.vo.VgoExcelImportPreviewVo");
        previewType.addTypeArgument(entityExcelImportVoType);
        Method method = createMethod("importPreview");
        method.setReturnType(getResponseResult(ReturnTypeEnum.RESPONSE_RESULT_MODEL, previewType, parentElement));
        method.addException(new FullyQualifiedJavaType("java.io.IOException"));

        Parameter file = new Parameter(multipartFile, "file");
        file.addAnnotation("@RequestPart(\"file\")");
        file.setRemark("待预览的 Excel 文件");
        method.addParameter(file);
        addSystemLogAnnotation(method, parentElement, "Excel 导入预览", "import");
        RequestMappingDesc mapping = new RequestMappingDesc("import/preview", RequestMethodEnum.POST);
        mapping.addConsumes("MediaType.MULTIPART_FORM_DATA_VALUE");
        mapping.addProduces("MediaType.APPLICATION_JSON_VALUE");
        method.addAnnotation(mapping, parentElement);
        addSecurityPreAuthorize(method, "import", "导入");
        method.addAnnotation(new OperationDesc("Excel 导入预览", "解析并校验 Excel 导入内容"), parentElement);
        commentGenerator.addMethodJavaDocLine(method, "预览 Excel 导入内容");

        method.addBodyLine("if (file == null || file.isEmpty()) {");
        method.addBodyLine("return ResponseResult.failure(ApiCodeEnum.FAIL_VALIDATION, \"请选择有效的 Excel 文件\");");
        method.addBodyLine("}");
        method.addBodyLine("{0} preview = {1}.previewExcelImport(file);",
                previewType.getShortName(), serviceBeanName);
        method.addBodyLine("if (preview == null) {");
        method.addBodyLine("return ResponseResult.failure(ApiCodeEnum.FAIL_VALIDATION, \"Excel 导入预览未返回结果\");");
        method.addBodyLine("}");
        method.addBodyLine("return ResponseResult.success(preview);");

        parentElement.addImportedType(multipartFile);
        parentElement.addImportedType("org.springframework.http.MediaType");
        parentElement.addImportedType(RESPONSE_RESULT);
        parentElement.addImportedType("com.vgosoft.core.constant.enums.core.ApiCodeEnum");
        parentElement.addImportedType("com.vgosoft.plugins.excel.pojo.vo.VgoExcelImportPreviewVo");
        parentElement.addImportedType(entityExcelImportVoType);
        parentElement.addMethod(method);
    }

    /**
     * 一次性直写端点：与预览共用 {@code parseExcelImport} 解析；必填关联参数缺失或
     * 行错误非空时整体失败不写库，通过后逐行 insertOrUpdate，保持旧直导响应契约。
     */
    private void addImportElement(TopLevelClass parentElement) {
        FullyQualifiedJavaType multipartFile = new FullyQualifiedJavaType(MULTIPART_FILE);
        FullyQualifiedJavaType importVo = entityExcelImportVoType;
        FullyQualifiedJavaType responseResult = new FullyQualifiedJavaType(RESPONSE_RESULT);
        VoExcelImportWorkflowConfiguration configuration = introspectedTable.getTableConfiguration()
                .getVoGeneratorConfiguration().getVoExcelImportWorkflowConfiguration();

        String listEntityVar = entityType.getShortNameFirstLowCase() + "s";
        Method method = createMethod("import");
        Parameter file = new Parameter(multipartFile, "file");
        file.addAnnotation("@RequestPart(\"file\")");
        file.setRemark("文件上传对象");
        method.addParameter(file);
        Parameter param = new Parameter(importVo, "param");
        param.setRemark("导入的通用初始化参数");
        method.addParameter(param);
        responseResult.addTypeArgument(new FullyQualifiedJavaType("java.lang.Integer"));
        method.setReturnType(responseResult);
        method.setReturnRemark("成功导入行数");
        method.addException(new FullyQualifiedJavaType("java.lang.Exception"));
        method.setExceptionRemark("导入处理异常，含IO读写异常");

        addSystemLogAnnotation(method, parentElement, "数据导入", "import");
        RequestMappingDesc mapping = new RequestMappingDesc("import", RequestMethodEnum.POST);
        mapping.addConsumes("MediaType.MULTIPART_FORM_DATA_VALUE");
        mapping.addProduces("MediaType.APPLICATION_JSON_VALUE");
        method.addAnnotation(mapping, parentElement);
        addSecurityPreAuthorize(method, "import", "导入");
        method.addAnnotation(new OperationDesc("Excel数据导入", "Excel数据导入接口"), parentElement);
        commentGenerator.addMethodJavaDocLine(method, "Excel数据导入");

        method.addBodyLine("int ret = 0;");
        method.addBodyLine("try {");
        method.addBodyLine("saveMultipartFileToLocal(\"upload\", file);");
        for (String requiredParam : configuration.getEffectiveImportRequiredParams()) {
            IntrospectedColumn column = introspectedTable.getAllColumns().stream()
                    .filter(candidate -> candidate.getJavaProperty().equals(requiredParam))
                    .findFirst().orElse(null);
            if (column == null) {
                continue;
            }
            String getter = "param.get" + JavaBeansUtil.getFirstCharacterUppercase(requiredParam) + "()";
            String label = column.getRemarks(true) != null && !column.getRemarks(true).isBlank()
                    ? column.getRemarks(true) : requiredParam;
            if (FullyQualifiedJavaType.getStringInstance().equals(column.getFullyQualifiedJavaType())) {
                method.addBodyLine("if (param == null || {0} == null || {0}.trim().isEmpty()) '{'", getter);
            } else {
                method.addBodyLine("if (param == null || {0} == null) '{'", getter);
            }
            method.addBodyLine("return ResponseResult.failure(ApiCodeEnum.FAIL_VALIDATION, \"缺少必填导入参数：{0}，请通过主表单据执行导入或携带关联标识\");", label);
            method.addBodyLine("}");
        }
        method.addBodyLine("VgoFesodSheet.BoundedReadResult<{0}> parsed = {1}.parseExcelImport(file, param);",
                importVo.getShortName(), serviceBeanName);
        method.addBodyLine("if (parsed.errors() != null && !parsed.errors().isEmpty()) {");
        method.addBodyLine("return ResponseResult.failure(ApiCodeEnum.FAIL_VALIDATION, \"导入数据存在 \" + parsed.errors().size() + \" 行错误：\" + parsed.errors().get(0).getMessage());");
        method.addBodyLine("}");
        method.addBodyLine("List<{0}> {1} = mappings.from{2}s(parsed.rows());",
                entityType.getShortName(), listEntityVar, importVo.getShortName());
        method.addBodyLine("for ({0} {1} : {1}s) '{'", entityType.getShortName(), entityType.getShortNameFirstLowCase());
        method.addBodyLine("ServiceResult<{0}> insert = {1}Impl.insertOrUpdate({1});",
                entityType.getShortName(), entityType.getShortNameFirstLowCase());
        method.addBodyLine("if (insert.isSuccess()) {");
        method.addBodyLine("ret++;");
        method.addBodyLine("}");
        method.addBodyLine("}");
        method.addBodyLine("return ResponseResult.success(ret, \"导入成功\"+ret+\"/\"+parsed.rows().size());");
        method.addBodyLine("} catch (VgoExcelValidationException e) {");
        method.addBodyLine("return ResponseResult.failure(ApiCodeEnum.FAIL_VALIDATION, e.getMessage());");
        method.addBodyLine("}");

        parentElement.addImportedType(multipartFile);
        parentElement.addImportedType(responseResult);
        parentElement.addImportedType(importVo);
        parentElement.addImportedType(FullyQualifiedJavaType.getNewListInstance());
        parentElement.addImportedType("org.springframework.http.MediaType");
        parentElement.addImportedType("com.vgosoft.plugins.excel.service.VgoFesodSheet");
        parentElement.addImportedType("com.vgosoft.plugins.excel.exception.VgoExcelValidationException");
        parentElement.addImportedType("com.vgosoft.core.adapter.ServiceResult");
        parentElement.addImportedType("com.vgosoft.core.constant.enums.core.ApiCodeEnum");
        parentElement.addMethod(method);
    }
}
