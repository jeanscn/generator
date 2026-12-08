package org.mybatis.generator.config;

import com.vgosoft.tool.core.VStringUtil;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.internal.util.Mb3GenUtil;

import java.util.*;

/**
 * @author cen_c
 */
@Getter
@Setter
@NoArgsConstructor
public class HtmlElementDescriptor  extends AbstractHtmlElementDescriptor{

    private IntrospectedColumn column;

    private HtmlGeneratorConfiguration htmlGeneratorConfiguration;

    private String name;

    private String tagType;

    private String dataFormat;

    private String otherFieldName;

    private String dataSource;

    private String beanName;

    private String applyProperty;

    private String applyPropertyKey;

    //行内表格选择器排除"表内已选源"声明：本列选择回写时行内存放源数据主键的字段名（如budgetId、prePlanApprovalId、mainPlanId），
    // 未配置表示非独占源选择列，不启用排除
    private String sourceKeyField;

    //源数据表主键字段名，仅在sourceKeyField已配置时有效，排除键按该字段与源行比对
    private String sourceRowKeyField = "id";

    private List<String> verify = new ArrayList<>();

    private String enumClassName;

    private String switchText;

    private String dictCode;

    private String callback;

    private String labelCss;

    private String elementCss;

    private String dataFmt;

    private boolean dateRange = false;

    private String listViewClass;

    private boolean multiple;

    private boolean remoteApiParse = false;

    private boolean remoteToTree = false;

    private String remoteValueType;

    private boolean remoteAsync = false;

    private String keyMapLabel;

    private String keyMapValue;
    //是否排除自己
    private boolean excludeSelf = false;

    private String parentFormKey;

    private String designIdField;

    private String configJsonfield = "jsonContent";

    private Set<String> watchFields = new HashSet<>();

    private String dateRangeSeparator;

    private boolean renderHref;

    private String hrefDataKeyField;

    private String tips;

    private boolean readonly = false;

    private String uploadUrl;

    private String extraData;

    private String height;

    private String minHeight;

    private String maxHeight;

    private String mode;

    private String cdn;

    private String placeholder;

    private final List<HtmlHrefElementConfiguration> htmlHrefElementConfigurations = new ArrayList<>();

    private final List<HtmlValidatorElementConfiguration> htmlValidatorElementConfigurations = new ArrayList<>();

    public HtmlElementDescriptor(HtmlGeneratorConfiguration htmlGeneratorConfiguration) {
        this.htmlGeneratorConfiguration = htmlGeneratorConfiguration;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HtmlElementDescriptor)) return false;
        HtmlElementDescriptor that = (HtmlElementDescriptor) o;
        return Objects.equals(getName(), that.getName());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getName());
    }

    public String getEnumClassName() {
        if (enumClassName != null) {
            return enumClassName;
        } else  if(VStringUtil.stringHasValue(this.dataFormat)){
            return Mb3GenUtil.getEnumClassNameByDataFmt(this.dataFormat);
        }
        return null;
    }

    public String getSwitchText() {
        if (VStringUtil.stringHasValue(switchText)) {
            return switchText;
        }else if(VStringUtil.stringHasValue(this.dataFormat)){
            return Mb3GenUtil.getSwitchTextByDataFmt(this.dataFormat);
        }
        return null;
    }
}
