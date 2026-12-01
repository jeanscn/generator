package org.mybatis.generator.config;

import com.vgosoft.core.constant.enums.view.HtmlDocumentTypeEnum;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * @author cen_c
 */
@Getter
@Setter
public class HtmlGeneratorConfiguration extends AbstractGeneratorConfiguration {

    private HtmlDocumentTypeEnum type;

    private String viewPath;

    private String title;

    private String simpleViewPath;

    private String htmlFileName;

    private boolean overWriteHtmlFile;

    private boolean overWriteCssFile;

    private boolean overWriteJsFile;

    private boolean defaultConfig = true;

    /**
     * Vue 只读详情组件（*Detail.vue）的查看态展示风格：form-表单项布局（默认），descriptions-描述列表
     */
    private String displayMode = DISPLAY_MODE_FORM;

    public static final String DISPLAY_MODE_FORM = "form";

    public static final String DISPLAY_MODE_DESCRIPTIONS = "descriptions";
    /**
     *  指定页面表格不显示的列
     */
    private final Set<String> hiddenColumnNames = new HashSet<>();

    private final Set<String> hiddenFieldNames = new HashSet<>();

    private final Set<String> readonlyFields = new HashSet<>();

    private final Set<String> displayOnlyFields = new HashSet<>();

    private final Set<String> hiddenFields = new HashSet<>();

    /**
     * 指定页面表单不允许为空的字段
     */
    private final Set<String> elementRequired = new HashSet<>();

    private final List<HtmlElementDescriptor> elementDescriptors = new ArrayList<>();

    private HtmlLayoutDescriptor layoutDescriptor;

    private PageNavigatorConfiguration pageNavigator;

    private List<HtmlElementInnerListConfiguration> htmlElementInnerListConfiguration = new ArrayList<>();

    private String htmlBaseTargetPackage;

    private List<HtmlFileAttachmentConfiguration> htmlFileAttachmentConfiguration = new ArrayList<>();

    private final List<HtmlApprovalCommentConfiguration> htmlApprovalCommentConfigurations = new ArrayList<>();

    private final Set<HtmlButtonGeneratorConfiguration> htmlButtons = new HashSet<>();

    public HtmlGeneratorConfiguration(Context context, TableConfiguration tc) {
        super();
        overWriteHtmlFile = false;
        overWriteCssFile = false;
        overWriteJsFile = false;
        targetProject = "src/main/resources/templates";
        this.context = context;
        type = HtmlDocumentTypeEnum.EDITABLE;
    }

    @Override
    protected void validate(List<String> errors, String contextId) {
        super.validate(errors, contextId, "HtmlMapGeneratorConfiguration");
    }

    public List<HtmlElementDescriptor> addElementDescriptors(HtmlElementDescriptor htmlElementDescriptor) {
        this.elementDescriptors.add(htmlElementDescriptor);
        return this.elementDescriptors;
    }

    public void addHtmlApprovalCommentConfiguration(HtmlApprovalCommentConfiguration htmlApprovalCommentConfiguration) {
        this.htmlApprovalCommentConfigurations.add(htmlApprovalCommentConfiguration);
    }

    /**
     * 获取指定字段的HtmlElementDescriptor
     * @param columnName 字段名称
     * @return HtmlElementDescriptor
     */
    public HtmlElementDescriptor getHtmlElementDescriptor(String columnName) {
        for (HtmlElementDescriptor descriptor : this.elementDescriptors) {
            if (descriptor.getName().equalsIgnoreCase(columnName)) {
                return descriptor;
            }
        }
        return null;
    }

}
