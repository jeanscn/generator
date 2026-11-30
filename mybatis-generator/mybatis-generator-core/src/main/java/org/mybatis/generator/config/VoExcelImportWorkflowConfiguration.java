package org.mybatis.generator.config;

import lombok.Getter;
import lombok.Setter;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 配置独立的 Excel 两阶段导入工作流及其资源限制。
 *
 * @author vgosoft-agent
 */
@Getter
@Setter
public class VoExcelImportWorkflowConfiguration extends AbstractModelGeneratorConfiguration {

    private List<String> importIncludeColumns = new ArrayList<>();

    private Set<String> importExcludeColumns = new HashSet<>();

    private Set<String> importIgnoreFields = new HashSet<>();

    private long maxInputBytes;

    private long maxExpandedBytes;

    private long maxEntryBytes;

    private int maxZipEntries;

    private int maxRows;

    private int maxErrorMessages;

    private Set<String> importRequiredParams = new LinkedHashSet<>();

    private final FullyQualifiedJavaType excelImportType;

    private final Context context;

    private final TableConfiguration tableConfiguration;

    public VoExcelImportWorkflowConfiguration(Context context, TableConfiguration tableConfiguration) {
        super(context);
        this.context = context;
        this.tableConfiguration = tableConfiguration;
        generate = false;
        targetPackage = String.join(".", baseTargetPackage, "vo");
        excelImportType = new FullyQualifiedJavaType(
                String.join(".", targetPackage, tableConfiguration.getDomainObjectName() + "ExcelImportVo"));
        fullyQualifiedJavaType = excelImportType;
    }

    @Override
    public void validate(List<String> errors, String contextId) {
        super.validate(errors, contextId, "VoExcelImportWorkflowConfiguration");
        if (!isGenerate()) {
            return;
        }
        if (maxInputBytes < 1 || maxInputBytes > Integer.MAX_VALUE) {
            errors.add("excelImport.maxInputBytes 必须在 1 至 Integer.MAX_VALUE 之间，context " + contextId);
        }
        if (maxExpandedBytes < 1) {
            errors.add("excelImport.maxExpandedBytes 必须大于 0，context " + contextId);
        }
        if (maxEntryBytes < 1 || maxEntryBytes > maxExpandedBytes) {
            errors.add("excelImport.maxEntryBytes 必须大于 0 且不超过 maxExpandedBytes，context " + contextId);
        }
        if (maxZipEntries < 1) {
            errors.add("excelImport.maxZipEntries 必须大于 0，context " + contextId);
        }
        if (maxRows < 1) {
            errors.add("excelImport.maxRows 必须大于 0，context " + contextId);
        }
        if (maxErrorMessages < 1) {
            errors.add("excelImport.maxErrorMessages 必须大于 0，context " + contextId);
        }
    }

    /**
     * 计算直写导入端点必填的关联参数（Java 属性名）：显式配置优先；未配置时从全局
     * {@code htmlElementInnerList} 引用推导——凡以本表服务为 {@code sourceBeanName} 的
     * 内嵌子表声明，其 {@code relationField} 即该实体行必须携带的关联标识。
     */
    public Set<String> getEffectiveImportRequiredParams() {
        if (!importRequiredParams.isEmpty()) {
            return importRequiredParams;
        }
        if (context == null || tableConfiguration == null) {
            return Set.of();
        }
        String beanName = ConfigUtil.getIntrospectedTableBeanName(tableConfiguration);
        Set<String> derived = new LinkedHashSet<>();
        for (TableConfiguration otherTable : context.getTableConfigurations()) {
            for (HtmlGeneratorConfiguration html : otherTable.getHtmlGeneratorConfigurations()) {
                for (HtmlElementInnerListConfiguration innerList : html.getHtmlElementInnerListConfiguration()) {
                    if (beanName.equals(innerList.getSourceBeanName())
                            && innerList.getRelationField() != null
                            && !innerList.getRelationField().isBlank()) {
                        derived.add(innerList.getRelationField());
                    }
                }
            }
        }
        return derived;
    }
}
