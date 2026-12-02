package org.mybatis.generator.config;

import com.vgosoft.core.constant.GlobalConstant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.custom.enums.ViewVoUiFrameEnum;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * @author cen_c
 */
@Getter
@Setter
@NoArgsConstructor
public class VoViewGeneratorConfiguration extends AbstractTableListCommonConfiguration {

    private List<String> includeColumns = new ArrayList<>();

    private String viewMenuIcon;

    private Boolean enableShortcut;

    /**
     * 是否允许列表使用行数据预览模式，仅注解来源视图生效，缺省 false
     */
    private boolean enablePreview = false;

    private Set<HtmlButtonGeneratorConfiguration> htmlButtons = new HashSet<>();

    private List<InnerListViewConfiguration> innerListViewConfigurations = new ArrayList<>();

    private final List<QueryColumnConfiguration> queryColumnConfigurations = new ArrayList<>();

    private final List<FilterColumnConfiguration> filterColumnsConfigurations = new ArrayList<>();

    private List<ViewFieldOverrideConfiguration> viewFieldOverrideConfigurations = new ArrayList<>();

    private TableConfiguration tableConfiguration;

    {
        this.listKey = "";
        this.size = "mg";
        this.actionColumn = new ArrayList<>();
        this.toolbar = new ArrayList<>();
        this.queryColumns = new ArrayList<>();
        this.fuzzyColumns = new ArrayList<>();
        this.filterColumns = new ArrayList<>();
        this.totalRow = false;
        this.totalFields = new HashSet<>();
        this.defaultDisplayFields = new ArrayList<>();
        this.defaultHiddenFields = new HashSet<>();
        this.defaultToolbar = new ArrayList<>();
        this.viewMenuElIcon = GlobalConstant.VIEW_VO_DEFAULT_EL_ICON;
        this.categoryTreeMultiple = false;
        this.uiFrameType = ViewVoUiFrameEnum.EL_PLUS_TABLE;
        this.tableType = "default";
        this.actionColumnFixed = "right";
        this.indexColumnFixed = "left";
        this.enableShortcut = false;
    }

    public VoViewGeneratorConfiguration(Context context) {
        super(context);
    }

    public VoViewGeneratorConfiguration(Context context, TableConfiguration tc) {
        super(context);
        this.generate = false;
        targetPackage = String.join(".", baseTargetPackage, "vo");
        fullyQualifiedJavaType = new FullyQualifiedJavaType(String.join(".", targetPackage, tc.getDomainObjectName() + "ViewVo"));
        this.tableConfiguration = tc;
    }

    @Override
    public void validate(List<String> errors, String contextId) {
        super.validate(errors, contextId, "VoViewGeneratorConfiguration");
    }

    public void addQueryColumnConfigurations(QueryColumnConfiguration queryColumnConfiguration) {
        this.queryColumnConfigurations.add(queryColumnConfiguration);
    }

    public void addViewFieldOverrideConfiguration(ViewFieldOverrideConfiguration viewFieldOverrideConfiguration) {
        this.viewFieldOverrideConfigurations.add(viewFieldOverrideConfiguration);
    }

    public void addFilterColumnsConfigurations(FilterColumnConfiguration filterColumnConfiguration) {
        this.filterColumnsConfigurations.add(filterColumnConfiguration);
    }
}
