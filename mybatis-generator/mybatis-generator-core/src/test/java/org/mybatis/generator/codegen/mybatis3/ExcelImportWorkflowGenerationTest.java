package org.mybatis.generator.codegen.mybatis3;

import com.vgosoft.core.constant.enums.view.ViewDefaultToolBarsEnum;
import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.GeneratedFile;
import org.mybatis.generator.api.MyBatisGenerator;
import org.mybatis.generator.config.Configuration;
import org.mybatis.generator.config.xml.ConfigurationParser;
import org.mybatis.generator.internal.DefaultShellCallback;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证两阶段 Excel 导入配置及生成的 Controller、Service 契约。
 *
 * @author vgosoft-agent
 */
class ExcelImportWorkflowGenerationTest {

    private static final String EXCEL_IMPORT = "<excelImport generate=\"true\" "
            + "maxInputBytes=\"1048576\" maxExpandedBytes=\"8388608\" maxEntryBytes=\"4194304\" "
            + "maxZipEntries=\"100\" maxRows=\"100\" maxErrorMessages=\"50\"/>";

    /** 启用独立工作流后应生成预览端点、直写端点、共享有界解析与监听器工厂钩子。 */
    @Test
    void generatesPreviewAndDirectImportWithSharedParseAndListenerHook() throws Exception {
        Configuration configuration = parseWithWorkflow(false);
        Map<String, String> generated = generate(configuration);

        String controller = generated.values().stream()
                .filter(source -> source.contains("import/preview") && source.contains("parseExcelImport(file, param)"))
                .findFirst().orElseThrow();
        assertThat(controller)
                .contains("previewExcelImport(file)", "MediaType.MULTIPART_FORM_DATA_VALUE",
                        "@RequestPart(\"file\")",
                        "parseExcelImport(file, param)",
                        "parsed.errors()",
                        "insertOrUpdate(",
                        "saveMultipartFileToLocal(\"upload\", file)")
                .doesNotContain("import/confirm", "@RequestPart(\"request\")",
                        "confirmExcelImport", "VgoFesodSheet.read(");
        assertThat(controller)
                .contains("import com.vgosoft.core.adapter.web.respone.ResponseResult;")
                .doesNotContain("import com.vgosoft.core.adapter.ResponseResult;");

        String service = generated.values().stream()
                .filter(source -> source.contains("createExcelImportReadListener"))
                .findFirst().orElseThrow();
        assertThat(service)
                .contains("new VgoFesodSheet.ImportReadLimits(1048576L, 8388608L, 4194304L, 100, 100, 50)",
                        "createExcelImportReadListener(param)",
                        "createExcelImportPreview(parsed.rows(), parsed.errors())",
                        "preview.setRows(rows)",
                        "preview.setErrors(errors)",
                        "return new DefaultReadListener<>()")
                .doesNotContain("confirmExcelImport", "doConfirmExcelImport", "fileSha256");

        String serviceContract = generated.values().stream()
                .filter(source -> source.contains("previewExcelImport(MultipartFile file)")
                        && !source.contains("VgoFesodSheet.readBounded"))
                .findFirst().orElseThrow();
        assertThat(serviceContract)
                .contains("parseExcelImport(MultipartFile file, ")
                .doesNotContain("confirmExcelImport", "VgoExcelImportConfirmVo");
        for (String methodName : List.of("previewExcelImport", "parseExcelImport")) {
            String contractSignature = serviceContract.lines()
                    .map(String::trim)
                    .filter(line -> line.contains(" " + methodName + "(") && line.endsWith(";"))
                    .findFirst().orElseThrow();
            assertThat(service).contains("public "
                    + contractSignature.substring(0, contractSignature.length() - 1) + " {");
        }
        for (String source : List.of(serviceContract, service)) {
            assertThat(source).contains("import org.springframework.web.multipart.MultipartFile;",
                    "import java.io.IOException;",
                    "import java.util.List;",
                    "import com.vgosoft.plugins.excel.pojo.vo.VgoExcelImportPreviewVo;",
                    "previewExcelImport(MultipartFile file) throws IOException");
        }
    }

    /** 新工作流与旧 excelVo 同时启用时保留导出能力，直写端点按新契约生成（经共享解析）。 */
    @Test
    void keepsLegacyExportAndGeneratesDirectImportWhenBothFeaturesAreEnabled() throws Exception {
        Map<String, String> generated = generate(parseWithWorkflow(true));
        String controller = generated.values().stream()
                .filter(source -> source.contains("import/preview") && source.contains("parseExcelImport(file, param)"))
                .findFirst().orElseThrow();
        assertThat(controller)
                .contains("exportPost")
                .doesNotContain("VgoFesodSheet.read(");
    }

    /** Sensitive 启用时应只省略旧式逐行导入，保留导出和模板能力。 */
    @Test
    void suppressesLegacyImportForSensitiveTablesAndKeepsExport() throws Exception {
        Map<String, String> generated = generate(parse(
                enableLegacyExcelVo(enableSensitiveWordCheck(consumerXmlWithoutWorkflow()))));
        String controller = generated.values().stream()
                .filter(source -> source.contains("class AbstractSensitiveWordController"))
                .findFirst().orElseThrow();
        assertThat(controller)
                .contains("exportPost", "buildTemplateSampleData",
                        "return failure(ApiCodeEnum.FAIL_CUSTOM,serviceResult.getMessage());")
                .doesNotContain("VgoFesodSheet.read(", "insertOrUpdate(", "getImportReadListener(",
                        "ResponseResult<Integer> importSensitiveWord");
    }

    /** Sensitive 工作流显式启用后生成预览与新契约直写端点，不恢复旧式监听器钩子。 */
    @Test
    void keepsOnlyExplicitWorkflowImportForSensitiveTables() throws Exception {
        Map<String, String> generated = generate(parse(
                enableSensitiveWordCheck(workflowXml(true))));
        String controller = generated.values().stream()
                .filter(source -> source.contains("class AbstractSensitiveWordController"))
                .findFirst().orElseThrow();
        assertThat(controller)
                .contains("import/preview", "exportPost", "parseExcelImport(file, param)")
                .doesNotContain("import/confirm", "VgoFesodSheet.read(", "getImportReadListener(");
    }

    /** 非 Sensitive 表继续生成既有 excelVo 直接导入和 upsert 兜底，保持默认兼容。 */
    @Test
    void preservesLegacyImportAndCreateFallbackForNonSensitiveTables() throws Exception {
        Map<String, String> generated = generate(parse(enableLegacyExcelVo(consumerXmlWithoutWorkflow())));
        String controller = generated.values().stream()
                .filter(source -> source.contains("class AbstractSensitiveWordController"))
                .findFirst().orElseThrow();
        assertThat(controller)
                .contains("VgoFesodSheet.read(", "insertOrUpdate(", "getImportReadListener(", "exportPost");
    }

    /** 启用工作流但遗漏或误配必需资源限额时，生成校验必须失败并指出属性。 */
    @Test
    void rejectsEnabledWorkflowWithoutExplicitResourceLimits() throws Exception {
        Map<String, String> attributes = Map.of(
                "maxInputBytes", "1048576",
                "maxExpandedBytes", "8388608",
                "maxEntryBytes", "4194304",
                "maxZipEntries", "100",
                "maxRows", "100",
                "maxErrorMessages", "50");
        for (var entry : attributes.entrySet()) {
            String xml = workflowXml(false).replace(" " + entry.getKey() + "=\"" + entry.getValue() + "\"", "");
            assertThatThrownBy(() -> generate(parse(xml)))
                    .as("缺少限额属性 %s 时生成校验应失败", entry.getKey())
                    .hasMessageContaining(entry.getKey());
        }
        assertThatThrownBy(() -> generate(parse(workflowXml(false)
                .replace("maxInputBytes=\"1048576\"", "maxInputBytes=\"2147483648\""))))
                .hasMessageContaining("maxInputBytes");
        assertThatThrownBy(() -> generate(parse(workflowXml(false)
                .replace("maxExpandedBytes=\"8388608\"", "maxExpandedBytes=\"1\""))))
                .hasMessageContaining("maxEntryBytes");
    }

    /** excelImport 启用而表级 enableInsertOrUpdate 关闭时，配置校验必须快速失败。 */
    @Test
    void rejectsWorkflowWhenInsertOrUpdateDisabled() throws Exception {
        assertThatThrownBy(() -> generate(parse(disableInsertOrUpdate(workflowXml(false)))))
                .hasMessageContaining("excelImport requires enableInsertOrUpdate");
    }

    /** 旧版 excelVo 行级导入端点同样调用 insertOrUpdate，关闭时配置校验必须快速失败。 */
    @Test
    void rejectsLegacyExcelVoWhenInsertOrUpdateDisabled() throws Exception {
        assertThatThrownBy(() -> generate(parse(disableInsertOrUpdate(
                enableLegacyExcelVo(consumerXmlWithoutWorkflow())))))
                .hasMessageContaining("excelVo requires enableInsertOrUpdate");
    }

    /** sensitiveCheck 抑制旧导入端点时，enableInsertOrUpdate 关闭不得误报。 */
    @Test
    void toleratesDisabledInsertOrUpdateWhenSensitiveSuppressesLegacyImport() throws Exception {
        Map<String, String> generated = generate(parse(disableInsertOrUpdate(
                enableSensitiveCheckOnly(enableLegacyExcelVo(consumerXmlWithoutWorkflow())))));
        String controller = generated.values().stream()
                .filter(source -> source.contains("class AbstractSensitiveWordController"))
                .findFirst().orElseThrow();
        assertThat(controller)
                .contains("exportPost")
                .doesNotContain("getImportReadListener(");
    }

    /** 未配置新工作流时，旧生成输出不得出现预览或确认入口。 */
    @Test
    void leavesLegacyExcelImportDisabledWhenWorkflowIsNotConfigured() throws Exception {
        Map<String, String> generated = generate(parse(consumerXmlWithoutWorkflow()));
        assertThat(generated.values())
                .noneMatch(source -> source.contains("previewExcelImport")
                        || source.contains("parseExcelImport")
                        || source.contains("confirmExcelImport")
                        || source.contains("import/preview")
                        || source.contains("import/confirm"));
    }

    /** 固定枚举配置应生成真实导入值下拉，tips 优先于字段注释，动态数据源不得生成下拉。 */
    @Test
    void generatesTemplateInstructionsAndOnlyFixedEnumOptions() throws Exception {
        Map<String, String> generated = generate(parse(withTemplateDescriptors(workflowXml(false))));
        assertThat(generated.values()).anyMatch(source -> source.contains("externalReference"));
        String controller = generated.values().stream()
                .filter(source -> source.contains("SensitiveWordExcelImportVo")
                        && source.contains("import/preview") && source.contains("parseExcelImport(file, param)"))
                .findFirst().orElseThrow();

        assertThat(controller)
                .contains("VgoFesodSheet.writeTemplate")
                .contains("new VgoFesodSheet.TemplateColumn(\"state\", \"请选择启用状态\", List.of(\"1\", \"0\"))")
                .contains("new VgoFesodSheet.TemplateColumn(\"categoryId\", \"分类选项由服务端提供\", List.of())")
                .contains("new VgoFesodSheet.TemplateColumn(\"notes\", \"备注\", List.of())")
                .doesNotContain("TemplateColumn(\"externalReference\"", "TemplateColumn(\"manualState\"");
        int stateIndex = controller.indexOf("TemplateColumn(\"state\"");
        int wordIndex = controller.indexOf("TemplateColumn(\"word\"");
        int categoryIndex = controller.indexOf("TemplateColumn(\"categoryId\"");
        int notesIndex = controller.indexOf("TemplateColumn(\"notes\"");
        assertThat(stateIndex).isLessThan(wordIndex);
        assertThat(wordIndex).isLessThan(categoryIndex);
        assertThat(categoryIndex).isLessThan(notesIndex);
        assertThat(controller).doesNotContain("TemplateColumn(\"wordHash\"");
    }

    /** 旧 excelVo 导入模板也应使用统一的表头说明与固定选项生成规则。 */
    @Test
    void generatesTemplateMetadataForLegacyExcelVo() throws Exception {
        Map<String, String> generated = generate(parse(withPhysicalTemplateDescriptors(
                enableLegacyExcelVo(consumerXmlWithoutWorkflow()))));
        String controller = generated.values().stream()
                .filter(source -> source.contains("SensitiveWordExcelImportVo")
                        && source.contains("VgoFesodSheet.writeTemplate"))
                .findFirst().orElseThrow();

        assertThat(controller)
                .contains("new VgoFesodSheet.TemplateColumn(\"state\", \"请选择启用状态\", List.of(\"1\", \"0\"))")
                .contains("new VgoFesodSheet.TemplateColumn(\"notes\", \"备注\", List.of())");
    }

    /** 未配置工作流与显式关闭工作流时，所有生成文件的路径及内容必须完全一致。 */
    @Test
    void preservesAllLegacyOutputsWhenWorkflowIsDisabled() throws Exception {
        Map<String, String> legacyOutput = generate(parse(consumerXmlWithoutWorkflow()));
        Map<String, String> disabledWorkflowOutput = generate(parse(disabledWorkflowXml()));

        assertThat(disabledWorkflowOutput).isEqualTo(legacyOutput);
    }

    /** 两阶段导入操作应映射为可配置的主列表和内嵌列表默认按钮元数据。 */
    @Test
    void exposesWorkflowImportOperationsAsConfigurableButtons() {
        ViewDefaultToolBarsEnum tableButton = ViewDefaultToolBarsEnum.ofCode("WF_IMPORT");
        assertThat(tableButton).isNotNull();
        assertThat(tableButton.id()).isEqualTo("top-custom-wf-import");
        assertThat(tableButton.sort()).isEqualTo(9);
        assertThat(tableButton.handler()).isEqualTo("defaultDtCustomButtonAction");
        assertThat(tableButton.configurable()).isTrue();
        assertThat(tableButton.toHtmlButtonAnnotation()).contains("@HtmlButton(value = \"WF_IMPORT\"");

        ViewDefaultToolBarsEnum innerButton = ViewDefaultToolBarsEnum.ofCode("INNER_WF_IMPORT");
        assertThat(innerButton).isNotNull();
        assertThat(innerButton.id()).isEqualTo("inner-list-wf-import");
        assertThat(innerButton.sort()).isEqualTo(37);
        assertThat(innerButton.handler()).isEqualTo("defaultInnerListButtonAction");
        assertThat(innerButton.configurable()).isTrue();
        assertThat(innerButton.toHtmlButtonAnnotation()).contains("@HtmlButton(value = \"INNER_WF_IMPORT\"");
    }

    private static Configuration parseWithWorkflow(boolean legacyExcelVo) throws Exception {
        return parse(workflowXml(legacyExcelVo));
    }

    private static String workflowXml(boolean legacyExcelVo) throws Exception {
        String xml = consumerXmlWithoutWorkflow();
        String legacy = "<excelVo generate=\"false\"/>";
        String replacement = "<excelVo generate=\"" + legacyExcelVo + "\"/>" + EXCEL_IMPORT;
        if (!xml.contains(legacy)) {
            throw new IllegalStateException("Expected legacy Excel VO configuration was not found");
        }
        return xml.replace(legacy, replacement);
    }

    private static String consumerXmlWithoutWorkflow() throws Exception {
        return CasConsumerBaselineTest.consumerSnapshotXml()
                .replaceAll("(?s)<excelImport\\b[^>]*/>", "");
    }

    private static String disabledWorkflowXml() throws Exception {
        return workflowXml(false).replace(EXCEL_IMPORT, "<excelImport generate=\"false\"/>");
    }

    private static String disableInsertOrUpdate(String xml) {
        String target = "tableName=\"sensitive_word\" domainObjectName=\"SensitiveWord\"";
        if (!xml.contains(target)) {
            throw new IllegalStateException("Sensitive word table configuration was not found");
        }
        // insertOrUpdate 不再生成时，其 disabledMethod 停用条目一并移除以保持组合自身一致。
        return xml.replace(target, target + " enableInsertOrUpdate=\"false\"")
                .replaceAll("(?s)<disabledMethod signature=\"insertOrUpdate\\([^\"]*\\)\"[^>]*/>", "");
    }

    private static String enableSensitiveCheckOnly(String xml) {
        String tableStart = "<table ignore=\"false\" tableName=\"sensitive_word\"";
        int start = xml.indexOf(tableStart);
        int end = start < 0 ? -1 : xml.indexOf("</table>", start);
        if (end < 0) {
            throw new IllegalStateException("Sensitive word table configuration was not found");
        }
        String table = xml.substring(start, end);
        if (!table.contains("<sensitiveCheck")) {
            table += "<sensitiveCheck columns=\"word_\"/>\n";
        }
        return xml.substring(0, start) + table + xml.substring(end);
    }

    private static String withTemplateDescriptors(String xml) {
        String configuredExcelImport = EXCEL_IMPORT.replace("maxInputBytes",
                "importExcludeColumns=\"word_hash_\" maxInputBytes");
        String excelImportWithAdditionalFields = configuredExcelImport.substring(
                0, configuredExcelImport.length() - 2) + """
                    >
                        <additionalProperty name="externalReference" type="String" remark="无物理列说明"/>
                    </excelImport>
                """;
        if (!xml.contains(EXCEL_IMPORT)) {
            throw new IllegalStateException("Excel import configuration was not found");
        }
        xml = xml.replace(EXCEL_IMPORT, excelImportWithAdditionalFields);
        return withPhysicalTemplateDescriptors(xml);
    }

    private static String enableLegacyExcelVo(String xml) {
        String tableStart = "<table ignore=\"false\" tableName=\"sensitive_word\"";
        int start = xml.indexOf(tableStart);
        int end = start < 0 ? -1 : xml.indexOf("</table>", start);
        if (end < 0) {
            throw new IllegalStateException("Sensitive word table configuration was not found");
        }
        String table = xml.substring(start, end);
        String disabledExcelVo = "<excelVo generate=\"false\"/>";
        if (!table.contains(disabledExcelVo)) {
            throw new IllegalStateException("Sensitive word legacy Excel VO configuration was not found");
        }
        return xml.substring(0, start)
                + table.replace(disabledExcelVo, "<excelVo generate=\"true\"/>")
                + xml.substring(end);
    }

    private static String enableSensitiveWordCheck(String xml) {
        String tableStart = "<table ignore=\"false\" tableName=\"sensitive_word\"";
        int start = xml.indexOf(tableStart);
        int end = start < 0 ? -1 : xml.indexOf("</table>", start);
        if (end < 0) {
            throw new IllegalStateException("Sensitive word table configuration was not found");
        }
        String table = xml.substring(start, end);
        table = table.replace("tableName=\"sensitive_word\" domainObjectName=\"SensitiveWord\"",
                "tableName=\"sensitive_word\" domainObjectName=\"SensitiveWord\" "
                        + "enableInsertOrUpdate=\"true\" enableUpdateByExample=\"false\"");
        int serviceEnd = table.indexOf("</generateService>");
        if (serviceEnd < 0) {
            throw new IllegalStateException("Sensitive word service configuration was not found");
        }
        List<String> disabledMethods = List.of(
                "<disabledMethod signature=\"insertBatch(java.util.List)\" reason=\"敏感确认摘要不支持批量写入\"/>",
                "<disabledMethod signature=\"updateBatchByPrimaryKey(java.util.List)\" reason=\"敏感确认摘要不支持批量更新\"/>",
                "<disabledMethod signature=\"insertOrUpdate(com.vgosoft.sensitive.entity.SensitiveWord)\" reason=\"敏感确认摘要不支持 upsert\"/>",
                "<disabledMethod signature=\"insertOrUpdateSelective(com.vgosoft.sensitive.entity.SensitiveWord)\" reason=\"敏感确认摘要不支持 upsert\"/>");
        String service = table.substring(0, serviceEnd);
        StringBuilder additions = new StringBuilder();
        for (String disabledMethod : disabledMethods) {
            String signature = disabledMethod.substring(
                    disabledMethod.indexOf("signature=\"") + "signature=\"".length(),
                    disabledMethod.indexOf('"', disabledMethod.indexOf("signature=\"") + "signature=\"".length()));
            if (!service.contains("signature=\"" + signature + "\"")) {
                additions.append("\n").append(disabledMethod);
            }
        }
        table = table.substring(0, serviceEnd) + additions + "\n" + table.substring(serviceEnd);
        if (!table.contains("<sensitiveCheck")) {
            table += "<sensitiveCheck columns=\"word_\"/>\n";
        }
        return xml.substring(0, start) + table + xml.substring(end);
    }

    private static String withPhysicalTemplateDescriptors(String xml) {
        String categoryDescriptor = "<htmlElementDescriptor column=\"category_id\" tagType=\"select\" dataSource=\"Dict\"";
        if (!xml.contains(categoryDescriptor)) {
            throw new IllegalStateException("Sensitive word category descriptor was not found");
        }
        xml = xml.replace(categoryDescriptor,
                categoryDescriptor + " tips=\"分类选项由服务端提供\"");
        String tableStart = "<table ignore=\"false\" tableName=\"sensitive_word\"";
        int start = xml.indexOf(tableStart);
        int htmlStart = start < 0 ? -1 : xml.indexOf("<generateHtml", start);
        int htmlEnd = htmlStart < 0 ? -1 : xml.indexOf("</generateHtml>", htmlStart);
        if (htmlEnd < 0) {
            throw new IllegalStateException("Sensitive word table configuration was not found");
        }
        String descriptor = """
                    <htmlElementDescriptor column="state_" tagType="dropdownlist" dataSource="DictEnum"
                                           enumClassFullName="com.vgosoft.core.constant.enums.core.CommonStatusEnum"
                                           tips="请选择启用状态"/>
                """;
        return xml.substring(0, htmlEnd) + descriptor + xml.substring(htmlEnd);
    }

    private static Configuration parse(String xml) throws Exception {
        ConfigurationParser parser = new ConfigurationParser(new ArrayList<>());
        Configuration configuration = parser.parseConfiguration(new StringReader(xml));
        parser.customConfig(configuration);
        return configuration;
    }

    private static Map<String, String> generate(Configuration configuration) throws Exception {
        MyBatisGenerator generator = new MyBatisGenerator(
                configuration, new DefaultShellCallback(true), new ArrayList<>());
        generator.generate(null, null, null, false);
        List<GeneratedFile> output = new ArrayList<>(generator.getGeneratedJavaFiles());
        output.addAll(generator.getGeneratedXmlFiles());
        output.addAll(generator.getGeneratedKotlinFiles());
        output.addAll(generator.getGeneratedHtmlFiles());
        var otherGeneratedFiles = MyBatisGenerator.class.getDeclaredField("otherGeneratedFiles");
        otherGeneratedFiles.setAccessible(true);
        output.addAll((List<? extends GeneratedFile>) otherGeneratedFiles.get(generator));
        Map<String, String> generated = new TreeMap<>();
        for (GeneratedFile file : output) {
            String name = file.getTargetPackage() + "." + file.getFileName();
            generated.put(name, file.getFormattedContent());
        }
        return generated;
    }
}
