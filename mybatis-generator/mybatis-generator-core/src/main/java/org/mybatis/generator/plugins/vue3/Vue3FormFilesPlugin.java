package org.mybatis.generator.plugins.vue3;

import com.vgosoft.core.constant.enums.core.EntityAbstractParentEnum;
import com.vgosoft.core.constant.enums.db.JavaTypeMapEnum;
import com.vgosoft.core.constant.enums.view.HtmlDocumentTypeEnum;
import org.mybatis.generator.api.AbstractIntrospectedTable;
import org.mybatis.generator.api.GeneratedFile;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.PluginAdapter;
import org.mybatis.generator.api.dom.java.Field;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.VueFormLayoutValidator;
import org.mybatis.generator.codegen.mybatis3.freemaker.vue3.GeneratedVueFile;
import org.mybatis.generator.codegen.mybatis3.htmlmapper.GenerateUtils;
import org.mybatis.generator.config.HtmlGeneratorConfiguration;
import org.mybatis.generator.config.HtmlGroupContainerConfiguration;
import org.mybatis.generator.config.PageNavigatorConfiguration;
import org.mybatis.generator.config.PropertyRegistry;
import org.mybatis.generator.config.TypeScriptTypeDescriptor;
import org.mybatis.generator.config.VoModelGeneratorConfiguration;
import org.mybatis.generator.config.VoViewGeneratorConfiguration;
import org.mybatis.generator.custom.ConstantsUtil;
import org.mybatis.generator.custom.FieldItem;
import org.mybatis.generator.internal.util.Mb3GenUtil;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;

import static com.vgosoft.tool.core.VStringUtil.stringHasValue;
import static org.mybatis.generator.internal.util.Mb3GenUtil.isContainOverridableMarker;

/**
 * @author <a href="mailto:TechCenter@vgosoft.com">vgosoft</a>
 * 2023-04-06 15:44
 * @version 3.0
 */
public class Vue3FormFilesPlugin extends PluginAdapter {

    @Override
    public List<GeneratedFile> contextGenerateAdditionalWebFiles(AbstractIntrospectedTable introspectedTable, HtmlGeneratorConfiguration htmlGeneratorConfiguration) {
        List<GeneratedFile> answer = new ArrayList<>();
        if (!this.isGenerateVueFile(introspectedTable)) {
            return answer;
        }

        Map<String, Object> freeMakerContext = getContextProps(introspectedTable, htmlGeneratorConfiguration);
        if (htmlGeneratorConfiguration != getFormHtmlConfiguration(introspectedTable)) {
            return answer;
        }
        String modulesPath = getVueEndProjectBasePath(introspectedTable);
        String modelPath = introspectedTable.getTableConfiguration().getDomainObjectName().toLowerCase();

        boolean generateEditHtml = introspectedTable.getRules().isGenerateEditHtml();
        //生成edit组件
        String vuePath = String.join(File.separator, (modulesPath + "/" + modelPath + "/components").split("/"));
        if (generateEditHtml) {
            String projectEdit = this.properties.getProperty("targetProject", vuePath);
            String fileNameEdit = introspectedTable.getTableConfiguration().getDomainObjectName() + "Edit";
            String vueEditFileName = fileNameEdit + ".vue";
            GeneratedVueFile generatedVueEditFile = new GeneratedVueFile(
                    vueEditFileName,
                    projectEdit,
                    "",
                    introspectedTable,
                    "vue_module_edit.vue.ftl", freeMakerContext);
            generatedVueEditFile.setOverWriteFile(isContainOverridableMarker(generatedVueEditFile));
            answer.add(generatedVueEditFile);
        }

        //生成detail组件
        boolean generateViewHtml = introspectedTable.getRules().isGenerateViewOnlyHtml();
        if (generateEditHtml || generateViewHtml) {
            String projectEdit = this.properties.getProperty("targetProject", vuePath);
            String fileNameDetail = introspectedTable.getTableConfiguration().getDomainObjectName() + "Detail";
            String vueDetailFileName = fileNameDetail + ".vue";
            GeneratedVueFile generatedVueDetailFile = new GeneratedVueFile(
                    vueDetailFileName,
                    projectEdit,
                    "",
                    introspectedTable,
                    "vue_module_detail.vue.ftl", freeMakerContext);
            generatedVueDetailFile.setOverWriteFile(isContainOverridableMarker(generatedVueDetailFile));
            answer.add(generatedVueDetailFile);
        }
        return answer;
    }

    private Map<String, Object> getContextProps(AbstractIntrospectedTable introspectedTable, HtmlGeneratorConfiguration htmlGeneratorConfiguration) {
        Map<String, Object> freeMakerContext = new HashMap<>();
        // 是否工作流业务模块
        boolean workflowInstance = GenerateUtils.isWorkflowInstance(introspectedTable);
        freeMakerContext.put("workflowEnabled", workflowInstance);
        // Vue组件名称
        String objectName = introspectedTable.getTableConfiguration().getDomainObjectName();
        freeMakerContext.put("componentName", objectName);
        freeMakerContext.put("modelName", objectName);
        String modelPath = objectName.toLowerCase();
        freeMakerContext.put("modelPath", modelPath);
        freeMakerContext.put("restBasePath", Mb3GenUtil.getControllerBaseMappingPath(introspectedTable));
        freeMakerContext.put("tableName", introspectedTable.getTableConfiguration().getTableName());
        // 表注释
        String tableRemark = introspectedTable.getRemarks(true);
        freeMakerContext.put("tableRemark", tableRemark);
        // 权限关键字（本表操作权限叶子的父节点 id：菜单挂接表取视图菜单 id，
        // 无视图菜单回退表级模块节点 id；前端按 parent_id 拉取该节点按钮动作）
        freeMakerContext.put("permissionKey", Mb3GenUtil.getPermissionKey(introspectedTable));
        freeMakerContext.put("isHideAction", introspectedTable.getRules().isGenerateHideListBin());
        // 列渲染
        Map<String, String> columnRenderFunMap = Mb3GenUtil.getColumnRenderFunMap(introspectedTable);
        freeMakerContext.put("columnRenderFunMap", columnRenderFunMap);
        if (introspectedTable.getRules().isGenerateViewVo()) {
            addVoViewProps(freeMakerContext, introspectedTable.getTableConfiguration().getVoGeneratorConfiguration().getVoViewConfiguration(), introspectedTable);
        }
        freeMakerContext.put("moduleId", Mb3GenUtil.getModelId(introspectedTable));
        // innerList
        freeMakerContext.put("hasInnerList", htmlGeneratorConfiguration != null && !htmlGeneratorConfiguration.getHtmlElementInnerListConfiguration().isEmpty());
        // 详情组件查看态展示风格
        freeMakerContext.put("displayMode", htmlGeneratorConfiguration != null
                ? htmlGeneratorConfiguration.getDisplayMode() : HtmlGeneratorConfiguration.DISPLAY_MODE_FORM);

        addPageNavigatorProps(freeMakerContext, introspectedTable, htmlGeneratorConfiguration);

        freeMakerContext.put("OVERRIDABLE_FLAG", ConstantsUtil.OVERRIDABLE_FLAG);

        return freeMakerContext;
    }

    private void addPageNavigatorProps(
            Map<String, Object> freeMakerContext,
            AbstractIntrospectedTable introspectedTable,
            HtmlGeneratorConfiguration htmlGeneratorConfiguration) {
        if (htmlGeneratorConfiguration == null || htmlGeneratorConfiguration.getPageNavigator() == null) {
            return;
        }

        PageNavigatorConfiguration pageNavigator = htmlGeneratorConfiguration.getPageNavigator();
        HtmlGeneratorConfiguration formConfiguration = getFormHtmlConfiguration(introspectedTable);
        if (htmlGeneratorConfiguration != formConfiguration) {
            throw new IllegalArgumentException(
                    "generateHtml.pageNavigator 必须配置在 Vue 表单元数据使用的 default 页面配置上");
        }
        if (!introspectedTable.getRules().isGenerateVoModel()) {
            throw new IllegalArgumentException("generateHtml.pageNavigator 要求 generateVo.model=\"true\"");
        }

        Map<String, HtmlGroupContainerConfiguration> containers = new LinkedHashMap<>();
        Set<String> paneKeys = new HashSet<>();
        indexContainers(formConfiguration.getLayoutDescriptor().getGroupContainerConfigurations(),
                null, containers, paneKeys);
        Map<String, String> componentLabels =
                VueFormLayoutValidator.componentElementLabels(introspectedTable, formConfiguration);

        List<Map<String, Object>> items = new ArrayList<>();
        Set<String> selectedElementIds = new HashSet<>();
        for (String element : pageNavigator.getIncludeElements()) {
            Map<String, Object> item;
            if (containers.containsKey(element)) {
                if (paneKeys.contains(element)) {
                    throw new IllegalArgumentException(
                            "generateHtml.pageNavigator.includeElements 不支持 tab/collapse 的页签或折叠项：" + element);
                }
                HtmlGroupContainerConfiguration container = containers.get(element);
                item = navItem(element, firstNonBlank(container.getTitle(), container.getName(), element));
            } else if (componentLabels.containsKey(element)) {
                if (!isIncludedInLayout(formConfiguration, Set.of(element))) {
                    throw new IllegalArgumentException(
                            "generateHtml.pageNavigator.includeElements 指定的组件未包含在静态页面布局中：" + element);
                }
                item = navItem(element, firstNonBlank(componentLabels.get(element), element));
            } else {
                item = columnNavItem(element, introspectedTable, htmlGeneratorConfiguration, formConfiguration);
            }
            if (!selectedElementIds.add((String) item.get("elementId"))) {
                throw new IllegalArgumentException(
                        "generateHtml.pageNavigator.includeElements 重复指向页面元素：" + item.get("elementId"));
            }
            items.add(item);
        }

        Map<String, Object> pageNavigatorProps = new LinkedHashMap<>();
        pageNavigatorProps.put("title", pageNavigator.getTitle());
        pageNavigatorProps.put("trigger", pageNavigator.getTrigger());
        pageNavigatorProps.put("placement", pageNavigator.getPlacement());
        pageNavigatorProps.put("offset", pageNavigator.getOffset());
        pageNavigatorProps.put("width", pageNavigator.getWidth());
        pageNavigatorProps.put("railWidth", pageNavigator.getRailWidth());
        pageNavigatorProps.put("tickGap", pageNavigator.getTickGap());
        if (pageNavigator.getMaxHeight() != null) {
            pageNavigatorProps.put("maxHeight", pageNavigator.getMaxHeight());
        }
        pageNavigatorProps.put("edge", pageNavigator.getEdge());
        pageNavigatorProps.put("theme", pageNavigator.getTheme());
        pageNavigatorProps.put("showTitle", pageNavigator.isShowTitle());
        if (pageNavigator.getScrollContainer() != null) {
            pageNavigatorProps.put("scrollContainer", pageNavigator.getScrollContainer());
        }
        pageNavigatorProps.put("zIndex", pageNavigator.getZIndex());
        freeMakerContext.put("pageNavigator", pageNavigatorProps);
        freeMakerContext.put("pageNavItems", items);
    }

    /** 导航项：elementId 与运行时表单项/容器 id 一致，作为锚点映射的键。 */
    private Map<String, Object> navItem(String elementId, String title) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", "nav-" + elementId);
        item.put("title", title);
        item.put("level", 1);
        item.put("elementId", elementId);
        return item;
    }

    private Map<String, Object> columnNavItem(
            String element,
            AbstractIntrospectedTable introspectedTable,
            HtmlGeneratorConfiguration htmlGeneratorConfiguration,
            HtmlGeneratorConfiguration formConfiguration) {
        IntrospectedColumn column = introspectedTable.getColumn(element)
                .orElseThrow(() -> new IllegalArgumentException(
                        "generateHtml.pageNavigator.includeElements 指定了未知的列或元素：" + element));
        String actualColumnName = column.getActualColumnName();
        if (introspectedTable.getNonBlobColumns().stream()
                .noneMatch(nonBlobColumn -> nonBlobColumn.getActualColumnName().equals(actualColumnName))) {
            throw new IllegalArgumentException(
                    "generateHtml.pageNavigator.includeElements 指定的列未生成表单字段：" + actualColumnName);
        }
        if (GenerateUtils.isHiddenColumn(introspectedTable, column, htmlGeneratorConfiguration)) {
            throw new IllegalArgumentException(
                    "generateHtml.pageNavigator.includeElements 指定了静态隐藏字段：" + actualColumnName);
        }
        if (isIgnoredVoField(introspectedTable, column)) {
            throw new IllegalArgumentException(
                    "generateHtml.pageNavigator.includeElements 指定了未生成到表单元数据的 VO 字段：" + actualColumnName);
        }
        if (!isIncludedInLayout(formConfiguration, Set.of(actualColumnName, column.getJavaProperty()))) {
            throw new IllegalArgumentException(
                    "generateHtml.pageNavigator.includeElements 指定的列未包含在静态页面布局中：" + actualColumnName);
        }
        return navItem(actualColumnName, firstNonBlank(column.getRemarks(true), actualColumnName));
    }

    /** 建立 elementKey 到容器的索引，并记录 tab/collapse 的直接子容器（页签、折叠项）。 */
    private void indexContainers(
            List<HtmlGroupContainerConfiguration> containers,
            HtmlGroupContainerConfiguration parent,
            Map<String, HtmlGroupContainerConfiguration> index,
            Set<String> paneKeys) {
        boolean paneParent = parent != null
                && ("tab".equals(parent.getType()) || "collapse".equals(parent.getType()));
        for (HtmlGroupContainerConfiguration container : containers) {
            if (stringHasValue(container.getElementKey())) {
                index.putIfAbsent(container.getElementKey(), container);
                if (paneParent) {
                    paneKeys.add(container.getElementKey());
                }
            }
            indexContainers(container.getGroupContainerConfigurations(), container, index, paneKeys);
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (stringHasValue(value)) {
                return value;
            }
        }
        return "";
    }

    private HtmlGeneratorConfiguration getFormHtmlConfiguration(AbstractIntrospectedTable introspectedTable) {
        List<HtmlGeneratorConfiguration> configurations =
                introspectedTable.getTableConfiguration().getHtmlMapGeneratorConfigurations();
        return configurations.stream()
                .filter(HtmlGeneratorConfiguration::isDefaultConfig)
                .findFirst()
                .orElse(configurations.get(0));
    }

    private boolean isIgnoredVoField(AbstractIntrospectedTable introspectedTable, IntrospectedColumn column) {
        VoModelGeneratorConfiguration configuration = introspectedTable.getTableConfiguration()
                .getVoGeneratorConfiguration().getVoModelConfiguration();
        String ignoredColumns = configuration.getProperty(PropertyRegistry.ELEMENT_IGNORE_COLUMNS);
        boolean ignored = stringHasValue(ignoredColumns)
                && Arrays.stream(ignoredColumns.split(",")).map(String::trim)
                .anyMatch(column.getActualColumnName()::equals);
        boolean inherited = EntityAbstractParentEnum.ABSTRACT_PERSISTENCE_LOCK_ENTITY.fields()
                .contains(column.getJavaProperty());
        return (ignored || inherited) && !column.isPrimaryKey()
                && !"version_".equalsIgnoreCase(column.getActualColumnName());
    }

    private boolean isIncludedInLayout(HtmlGeneratorConfiguration configuration, Set<String> elementIds) {
        List<HtmlGroupContainerConfiguration> containers =
                configuration.getLayoutDescriptor().getGroupContainerConfigurations();
        return containers.isEmpty()
                || containers.stream().anyMatch(container -> isIncludedInContainer(container, elementIds));
    }

    private boolean isIncludedInContainer(HtmlGroupContainerConfiguration container, Set<String> elementIds) {
        List<String> includeElements = container.getIncludeElements();
        if (includeElements.isEmpty() || includeElements.stream().anyMatch(elementIds::contains)) {
            return true;
        }
        return container.getGroupContainerConfigurations().stream()
                .filter(child -> includeElements.contains(child.getElementKey()))
                .anyMatch(child -> isIncludedInContainer(child, elementIds));
    }

    private void addVoViewProps(Map<String, Object> freeMakerContext, VoViewGeneratorConfiguration viewConfiguration, AbstractIntrospectedTable introspectedTable) {
        if (viewConfiguration == null) {
            return;
        }
        freeMakerContext.put("modelType", viewConfiguration.getTableType());
        if (stringHasValue(viewConfiguration.getDefaultSort())) {
            String defaultSort = viewConfiguration.getDefaultSort();
            String[] split = defaultSort.split(",");
            String[] sort = split[0].toLowerCase().split(" ");
            introspectedTable.getColumn(sort[0]).ifPresent(column -> {
                freeMakerContext.put("defaultSortColumn", column.getActualColumnName());
                freeMakerContext.put("defaultSortProp", column.getJavaProperty());
            });
            if (sort.length > 1) {
                if ("asc".equals(sort[1])) {
                    freeMakerContext.put("defaultSortOrder", "ascending");
                } else if ("desc".equals(sort[1])) {
                    freeMakerContext.put("defaultSortOrder", "descending");
                } else {
                    freeMakerContext.put("defaultSortOrder", "ascending");
                }
            } else {
                freeMakerContext.put("defaultSortOrder", "ascending");
            }
        } else if (introspectedTable.getColumn("created_").isPresent()) {
            freeMakerContext.put("defaultSortColumn", "created_");
            freeMakerContext.put("defaultSortProp", "created");
            freeMakerContext.put("defaultSortOrder", "descending");
        }
    }

    @Override
    public boolean voModelFieldGenerated(Field field, TopLevelClass topLevelClass, IntrospectedColumn introspectedColumn, AbstractIntrospectedTable introspectedTable) {
        if (this.isGenerateVueFile(introspectedTable)) {
            FieldItem fieldItem = new FieldItem(field.getName(), field.getType().getShortName());
            if (introspectedColumn != null) {
                fieldItem.setRemarks(introspectedColumn.getRemarks(false));
                if (introspectedColumn.isRequired()) {
                    fieldItem.setRequired(true);
                }
            } else {
                fieldItem.setRemarks(field.getRemark());
            }
            introspectedTable.getVoModelFields().add(fieldItem);
        }
        return true;
    }

    @Override
    public boolean voAbstractFieldGenerated(Field field, TopLevelClass topLevelClass, IntrospectedColumn introspectedColumn, AbstractIntrospectedTable introspectedTable) {
        if (this.isGenerateVueFile(introspectedTable)) {
            FieldItem fieldItem = new FieldItem(field.getName(), field.getType().getShortName());
            if (introspectedColumn != null) {
                fieldItem.setRemarks(introspectedColumn.getRemarks(false));
                if (introspectedColumn.isRequired()) {
                    fieldItem.setRequired(true);
                }
            } else {
                fieldItem.setRemarks(field.getRemark());
            }
            introspectedTable.getVoModelFields().add(fieldItem);
        }
        return true;
    }

    private boolean isOptionalTypeField(IntrospectedColumn introspectedColumn) {
        if (introspectedColumn == null || introspectedColumn.isNullable()) {
            return true;
        } else {
            return EntityAbstractParentEnum.ABSTRACT_WORKFLOW_BUSINESS_NUMBERABLE.fields().stream().anyMatch(f -> f.equals(introspectedColumn.getJavaProperty()));
        }
    }

    private boolean isGenerateVueFile(AbstractIntrospectedTable introspectedTable) {
        return stringHasValue(introspectedTable.getContext().getVueEndProjectPath());
    }

    private String getVueEndProjectBasePath(AbstractIntrospectedTable introspectedTable) {
        String vueEndProjectPath = introspectedTable.getContext().getVueEndProjectPath();
        String replace = vueEndProjectPath.replace("\\", "/").replace("//", "/");
        return replace + "/src/modules/" + introspectedTable.getContext().getModuleKeyword();
    }

    @Override
    public boolean validate(List<String> warnings) {
        return true;
    }
}
