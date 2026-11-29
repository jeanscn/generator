package org.mybatis.generator.internal.util;

import com.vgosoft.core.constant.GlobalConstant;
import com.vgosoft.core.constant.SymbolConstants;
import com.vgosoft.core.constant.enums.IBaseEnum;
import com.vgosoft.core.constant.enums.db.DefaultColumnNameEnum;
import com.vgosoft.core.constant.enums.view.ViewDefaultToolBarsEnum;
import com.vgosoft.mybatis.generate.GenerateSqlTemplate;
import com.vgosoft.mybatis.sqlbuilder.InsertSqlBuilder;
import com.vgosoft.tool.core.ObjectFactory;
import com.vgosoft.tool.core.VMD5Util;
import com.vgosoft.tool.core.VStringUtil;
import org.apache.commons.lang3.StringUtils;
import org.mybatis.generator.api.AbstractIntrospectedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.*;
import org.mybatis.generator.codegen.mybatis3.AbstractGeneratedFile;
import org.mybatis.generator.codegen.mybatis3.htmlmapper.GenerateUtils;
import org.mybatis.generator.config.*;
import org.mybatis.generator.custom.ConstantsUtil;
import org.mybatis.generator.custom.FieldItem;
import org.mybatis.generator.custom.annotations.HtmlButtonDesc;
import org.mybatis.generator.exception.ShellException;
import org.mybatis.generator.internal.DefaultShellCallback;

import jakarta.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.vgosoft.tool.core.VStringUtil.stringHasValue;
import static com.vgosoft.tool.core.VStringUtil.toHyphenCase;
import static org.mybatis.generator.custom.ConstantsUtil.ANNOTATION_TRANSACTIONAL;
import static org.mybatis.generator.internal.util.StringUtility.packageToDir;
import static org.mybatis.generator.internal.util.messages.Messages.getString;

/**
 * @author <a href="mailto:TechCenter@vgosoft.com">vgosoft</a>
 * 2023-04-03 14:53
 * @version 3.0
 */
public class Mb3GenUtil {

    private Mb3GenUtil() {
    }

    public static String getParentMenuId(AbstractIntrospectedTable introspectedTable, VoViewGeneratorConfiguration voViewGeneratorConfiguration) {
        String parentMenuId = voViewGeneratorConfiguration != null ? voViewGeneratorConfiguration.getParentMenuId() : null;
        String contextParentMenuId = introspectedTable.getContext().getParentMenuId();
        return VStringUtil.stringHasValue(parentMenuId)?parentMenuId:VStringUtil.stringHasValue(contextParentMenuId)?contextParentMenuId:null;
    }

    public static String getControllerBaseMappingPath(AbstractIntrospectedTable introspectedTable) {
        String beanName = ConfigUtil.getIntrospectedTableBeanName(introspectedTable.getTableConfiguration());
        String basePath = introspectedTable.getTableConfiguration().getServiceApiBasePath();
        if (StringUtility.stringHasValue(basePath)) {
            return basePath + "/" + toHyphenCase(beanName);
        } else {
            return toHyphenCase(beanName);
        }
    }

    public static String getModelCateId(Context context) {
        String aCase = StringUtils.lowerCase(context.getModuleKeyword());
        if (VStringUtil.stringHasValue(aCase)) {
            return VMD5Util.MD5_15(aCase);
        }
        return null;
    }

    public static String getModelKey(AbstractIntrospectedTable introspectedTable) {
        return StringUtils.lowerCase(introspectedTable.getContext().getModuleKeyword() + SymbolConstants.UNDERLINE + introspectedTable.getTableConfiguration().getDomainObjectName());
    }

    public static String getModelId(AbstractIntrospectedTable introspectedTable) {
        String modelKey = getModelKey(introspectedTable);
        return VMD5Util.MD5_15(modelKey);
    }


    public static String getDefaultViewId(AbstractIntrospectedTable introspectedTable) {
        String aCase = StringUtils.lowerCase(introspectedTable.getControllerBeanName() + GlobalConstant.DEFAULT_VIEW_ID_SUFFIX);
        if (VStringUtil.stringHasValue(aCase)) {
            return VMD5Util.MD5_15(aCase);
        }
        return null;
    }

    public static String getDefaultHtmlKey(AbstractIntrospectedTable introspectedTable) {
        String controllerBaseMappingPath = Mb3GenUtil.getControllerBaseMappingPath(introspectedTable);
        return controllerBaseMappingPath.replace("/", "-");
    }

    public static boolean isRequiredColumn(IntrospectedColumn introspectedColumn) {
        return !introspectedColumn.isNullable() && introspectedColumn.getDefaultValue() == null && !introspectedColumn.isAutoIncrement() && !introspectedColumn.isGeneratedColumn() && !introspectedColumn.isSequenceColumn();
    }

    public static boolean isInDefaultFields(AbstractIntrospectedTable introspectedTable, String fieldName) {
        if (GenerateUtils.isWorkflowInstance(introspectedTable) && ConstantsUtil.DEFAULT_WORKFLOW_FIELDS.contains(fieldName)) {
            return true;
        } else {
            return ConstantsUtil.DEFAULT_CORE_FIELDS.contains(fieldName);
        }
    }

    public static String getInnerListFragmentFileName(@Nullable HtmlElementInnerListConfiguration listConfiguration, AbstractIntrospectedTable introspectedTable) {
        if (listConfiguration != null) {
            String listKey = stringHasValue(listConfiguration.getListKey()) ? "_" + listConfiguration.getListKey() : "";
            return listConfiguration.getSourceViewPath() + listKey + "_" + ConstantsUtil.SUFFIX_INNER_LIST_FRAGMENTS + ".html";
        } else {
            return introspectedTable.getTableConfiguration().getTableName() + "_" + ConstantsUtil.SUFFIX_INNER_LIST_FRAGMENTS + ".html";
        }
    }

    public static String getHtmlInnerListFragmentFileName(@Nullable InnerListViewConfiguration innerListViewConfiguration, AbstractIntrospectedTable introspectedTable) {
        if (innerListViewConfiguration != null) {
            String listKey = stringHasValue(innerListViewConfiguration.getListKey()) ? "_" + innerListViewConfiguration.getListKey() : "";
            return innerListViewConfiguration.getEditExtendsForm() + listKey + "_" + ConstantsUtil.SUFFIX_INNER_LIST_FRAGMENTS + ".html";
        } else {
            return introspectedTable.getTableConfiguration().getTableName() + "_" + ConstantsUtil.SUFFIX_INNER_LIST_FRAGMENTS + ".html";
        }
    }

    public static String getDateType(@Nullable HtmlElementDescriptor htmlElementDescriptor, IntrospectedColumn introspectedColumn) {
        String dateType = htmlElementDescriptor != null && htmlElementDescriptor.getDataFormat() != null ? htmlElementDescriptor.getDataFormat() : null;
        if (introspectedColumn.getJdbcType() == 93) {
            dateType = "datetime";
        } else if (introspectedColumn.getJdbcType() == 91) {
            dateType = "date";
        } else if (introspectedColumn.getJdbcType() == 92) {
            dateType = "time";
        } else {
            if (StringUtility.stringHasValue(dateType)) {
                //年|年月|日期|日期时间|时间
                switch (dateType) {
                    case "年":
                        dateType = "year";
                        break;
                    case "年月":
                        dateType = "month";
                        break;
                    case "年周":
                        dateType = "week";
                        break;
                    case "日期时间":
                        dateType = "datetime";
                        break;
                    case "时间":
                        dateType = "time";
                        break;
                    case "日期":
                    default:
                        dateType = "date";
                        break;
                }
            } else {
                dateType = "date";
            }
        }
        return dateType;
    }

    public static String getDateFormat(@Nullable HtmlElementDescriptor htmlElementDescriptor, IntrospectedColumn introspectedColumn) {
        if (htmlElementDescriptor != null && StringUtility.stringHasValue(htmlElementDescriptor.getDataFmt())) {
            return htmlElementDescriptor.getDataFmt();
        } else {
            if (introspectedColumn.getJdbcType() == 93) {
                return "yyyy-MM-dd HH:mm:ss";
            } else if (introspectedColumn.getJdbcType() == 91) {
                return "yyyy-MM-dd";
            } else if (introspectedColumn.getJdbcType() == 92) {
                return "HH:mm:ss";
            } else {
                return "yyyy-MM-dd";
            }
        }
    }

    /**
     * PostgreSQL CASE 表达式下，部分时间类型参数需要显式 cast，避免驱动按 text 推断导致类型不匹配。
     */
    public static boolean requiresPostgreCaseCast(IntrospectedColumn introspectedColumn) {
        String jdbcTypeName = introspectedColumn.getJdbcTypeName();
        return "TIMESTAMP".equalsIgnoreCase(jdbcTypeName)
                || "DATETIME".equalsIgnoreCase(jdbcTypeName)
                || "DATE".equalsIgnoreCase(jdbcTypeName)
                || "TIME".equalsIgnoreCase(jdbcTypeName);
    }

    public static String resolvePostgreCaseCastType(IntrospectedColumn introspectedColumn) {
        String jdbcTypeName = introspectedColumn.getJdbcTypeName();
        if ("DATE".equalsIgnoreCase(jdbcTypeName)) {
            return "date";
        }
        if ("TIME".equalsIgnoreCase(jdbcTypeName)) {
            return "time";
        }
        return "timestamp";
    }

    public static String getEnumClassNameByDataFmt(String dataFormat) {
        switch (dataFormat) {
            case "exist":
            case "有":
            case "有无":
                return "com.vgosoft.core.constant.enums.core.ExistOrNotEnum";
            case "yes":
            case "true":
            case "是":
            case "是否":
                return "com.vgosoft.core.constant.enums.core.YesNoEnum";
            case "sex":
            case "性别":
                return "com.vgosoft.core.constant.enums.core.GenderEnum";
            case "启停":
            case "启用停用":
            case "state":
                return "com.vgosoft.core.constant.enums.core.CommonStatusEnum";
            case "急":
            case "缓急":
                return "com.vgosoft.core.constant.enums.core.UrgencyEnum";
            case "level":
            case "级别":
                return "com.vgosoft.core.constant.enums.core.LevelListEnum";
            default:
                return null;
        }
    }

    /**
     * 根据dataFormat获取switch的lay-text属性值
     * @param dataFormat 数据格式
     * @return switch的lay-text属性值
     */
    public static String getSwitchTextByDataFmt(String dataFormat) {
        return getSwitchTextByEnumClassName(getEnumClassNameByDataFmt(dataFormat));
    }

    public static String getSwitchTextByEnumClassName(String enumClassName) {
        if (enumClassName != null) {
            Class<?> aClass = ObjectFactory.internalClassForName(enumClassName);
            if (aClass.isEnum() && IBaseEnum.class.isAssignableFrom(aClass)) {
                Object[] enumConstants = aClass.getEnumConstants();
                if (enumConstants.length > 1) {
                    return ((IBaseEnum<?>) enumConstants[0]).codeName() + "|" + ((IBaseEnum<?>) enumConstants[1]).codeName();
                }
            }
        }
        return null;
    }

    public static Map<String,String> getColumnRenderFunMap(AbstractIntrospectedTable introspectedTable) {
        // 列渲染
        Map<String, String> columnRenderFunMap = new HashMap<>();
        if (introspectedTable.getRules().isGenerateViewVo()) {
            VoViewGeneratorConfiguration viewConfiguration = introspectedTable.getTableConfiguration().getVoGeneratorConfiguration().getVoViewConfiguration();
            viewConfiguration.getVoColumnRenderFunGeneratorConfigurations()
                    .forEach(config -> config.getFieldNames().forEach(fieldName -> columnRenderFunMap.putIfAbsent(fieldName, config.getRenderFun())));        }
        return columnRenderFunMap;
    }

    /**
     * 添加事务注解
     *
     * @param parentElement 类
     * @param method        方法
     * @param isolation     事务隔离级别：DEFAULT，READ_UNCOMMITTED，READ_COMMITTED，REPEATABLE_READ,SERIALIZABLE
     */
    public static void addTransactionalAnnotation(TopLevelClass parentElement, Method method, @Nullable String isolation) {
        parentElement.addImportedType(ANNOTATION_TRANSACTIONAL);
        parentElement.addImportedType("java.lang.Exception");
        if (isolation != null && !"DEFAULT".equals(isolation)) {
            parentElement.addImportedType("org.springframework.transaction.annotation.Isolation");
            method.addAnnotation("@Transactional(rollbackFor = Exception.class, isolation = Isolation." + isolation + ")");
        } else {
            method.addAnnotation("@Transactional(rollbackFor = Exception.class)" );
        }

    }

    /**
     * 设置权限数据sql脚本
     * 指定 parentMenuId 且本表有视图菜单（viewMenuId）时，视图菜单镜像行兼作表级
     * 模块节点，不单独产出表级模块行，末级权限行直挂 viewMenuId 下，树形为
     * menu→permissionCode，与菜单树逐层一致；有 parentMenuId 但无视图菜单时保留
     * 表级模块行直挂目录菜单；同一表多接口重复产出时按 id 去重仅保留首行。
     * 未指定 parentMenuId 时按 module→bean→action 逐级产出：首级 moduleKeyword
     * 根节点（parent_id='0'）归入目录菜单体系，存入 context 级集合按 id 去重、
     * 全 context 仅产出一次，避免逐表文件重复插入同 id 行。
     * @param introspectedTable IntrospectedTable 内省表对象
     * @param levels 权限数据
     * @param parentMenuId 父级菜单ID，可为空
     */
    public static void setPermissionSqlData(AbstractIntrospectedTable introspectedTable, Map<String, String> levels, String parentMenuId) {
        int index = 0;
        boolean menuRooted = VStringUtil.stringHasValue(parentMenuId);
        // 视图菜单镜像行兼作表级模块节点：有视图菜单时模块行不单独产出
        boolean viewMenuAsModule = introspectedTable.getViewMenuId() != null;
        List<String> keys = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, String> entry : levels.entrySet()) {
            String code = index == 0 ? entry.getKey() : keys.get(index - 1) + ":" + entry.getKey();
            keys.add(code);
            String name = index == 0 ? entry.getValue() : names.get(index - 1) + ":" + entry.getValue();
            names.add(name);
            // 菜单挂接模式下首级 module 分类行不产出；有视图菜单时表级模块行（index==1）
            // 由菜单镜像行兼作，亦不产出
            if (menuRooted && (index == 0 || (viewMenuAsModule && index == 1))) {
                index++;
                continue;
            }
            String id = VMD5Util.MD5_15(code);
            // 表级模块行随每个接口循环重复到达，重复时保留首个产出（含 sort_ 序号）
            if (menuRooted && index == 1
                    && introspectedTable.getPermissionDataScriptLines().containsKey(id)) {
                index++;
                continue;
            }
            InsertSqlBuilder sqlBuilder = GenerateSqlTemplate.insertSqlForPermission();
            sqlBuilder.updateStringValues("id_", id);
            if (index == 0) {
                // moduleKeyword 根节点归入目录菜单体系：context 级去重仅保留首行，
                // 逐表文件不再重复产出同 id 根节点
                sqlBuilder.updateValues("sort_", String.valueOf(introspectedTable.getContext().getPermissionRootDataScriptLines().size() + 1));
            } else {
                sqlBuilder.updateValues("sort_", String.valueOf(introspectedTable.getPermissionDataScriptLines().size() + 1));
            }
            if (viewMenuAsModule) {
                // 菜单镜像行兼作表级模块节点，权限行直挂视图菜单
                sqlBuilder.updateStringValues("parent_id", introspectedTable.getViewMenuId());
            } else if (menuRooted && index == 1) {
                // 无视图菜单时表级模块行直挂目录菜单
                sqlBuilder.updateStringValues("parent_id", parentMenuId);
            } else if (index > 0) {
                sqlBuilder.updateStringValues("parent_id", VMD5Util.MD5_15(keys.get(index - 1)));
            } else {
                sqlBuilder.updateStringValues("parent_id", "0");
            }
            sqlBuilder.updateStringValues("code_", code);
            sqlBuilder.updateStringValues("name_", name);
            sqlBuilder.updateStringValues("created_id", GlobalConstant.DEFAULT_SYSTEM_ADMIN_ID);
            sqlBuilder.updateStringValues("modified_id", GlobalConstant.DEFAULT_SYSTEM_ADMIN_ID);
            if (index == 0) {
                introspectedTable.getContext().addPermissionRootDataScriptLines(id, sqlBuilder.toSql()+";");
            } else {
                introspectedTable.addPermissionDataScriptLines(id, sqlBuilder.toSql()+";");
            }
            index++;
        }
    }

    /**
     * 通过操作的id集合，生成HtmlButtonDesc注解
     * @param buttonIds 操作id集合
     * @param htmlButtonGeneratorConfigurations HtmlButtonGeneratorConfiguration 按钮生成配置集合
     * @return List<String> 按钮注解字符串的集合
     */
    public static List<String> genHtmlButtonAnnotationDescFromKeys(AbstractIntrospectedTable introspectedTable, List<String> buttonIds, Set<HtmlButtonGeneratorConfiguration> htmlButtonGeneratorConfigurations, @Nullable String parentMenuId){
        return buttonIds.stream().filter(VStringUtil::stringHasValue).map(buttonId -> {
           // 先检查配置中是否存在
            HtmlButtonGeneratorConfiguration htmlButtonGeneratorConfiguration = htmlButtonGeneratorConfigurations.stream()
                    .filter(configuration -> buttonId.equals(configuration.getId()))
                    .findFirst().orElse(null);
            if (htmlButtonGeneratorConfiguration != null) {
                HtmlButtonDesc htmlButtonDesc = HtmlButtonDesc.create(htmlButtonGeneratorConfiguration);
                if (htmlButtonDesc.isConfigurable() && VStringUtil.stringHasValue(parentMenuId)) {
                    addActionPermissionSqlData(introspectedTable, htmlButtonDesc,parentMenuId);
                }
                return "\n                                "+htmlButtonDesc.toAnnotation();
            }
            ViewDefaultToolBarsEnum viewDefaultToolBarsEnum = ViewDefaultToolBarsEnum.ofCode(buttonId);
            if (viewDefaultToolBarsEnum != null) {
                HtmlButtonDesc htmlButtonDesc = new HtmlButtonDesc(viewDefaultToolBarsEnum);
                if (StringUtility.stringHasValue(viewDefaultToolBarsEnum.elIcon())) {
                    htmlButtonDesc.setIcon(viewDefaultToolBarsEnum.elIcon());
                }else{
                    htmlButtonDesc.setIcon(viewDefaultToolBarsEnum.icon());
                }
                if (htmlButtonDesc.isConfigurable() && VStringUtil.stringHasValue(parentMenuId)) {
                    addActionPermissionSqlData(introspectedTable, htmlButtonDesc,parentMenuId);
                }
                return "\n                                "+htmlButtonDesc.toAnnotation();
            }
            return null;
        }).filter(Objects::nonNull).collect(Collectors.toList());

    }

    /**
     * 添加操作权限数据
     * @param introspectedTable IntrospectedTable 内省表对象
     * @param htmlButtonDesc HtmlButtonDesc 按钮描述对象
     * @param parentMenuId 父级菜单ID
     */
    private static void addActionPermissionSqlData(AbstractIntrospectedTable introspectedTable, HtmlButtonDesc htmlButtonDesc, String parentMenuId) {
        String l2 = introspectedTable.getControllerBeanName().toLowerCase();
        String l3 = htmlButtonDesc.getId().toLowerCase();
        Map<String, String> mapAction = new LinkedHashMap<>();
        mapAction.put(l2, introspectedTable.getRemarks(true));
        mapAction.put(l3, htmlButtonDesc.getTitle()!=null?htmlButtonDesc.getTitle():htmlButtonDesc.getLabel());
        setPermissionActionSqlData(introspectedTable, mapAction,parentMenuId);
    }

    /**
     * 表级模块权限节点 code（moduleKeyword:beanName 小写，moduleKeyword 为空时退化为
     * beanName）。接口权限树与按钮操作树共用同一表级模块节点标识，前端 permissionKey
     * 亦取该节点 id。
     * @param introspectedTable IntrospectedTable 内省表对象
     * @return 表级模块权限节点 code
     */
    public static String getPermissionModuleCode(AbstractIntrospectedTable introspectedTable) {
        String beanName = introspectedTable.getControllerBeanName().toLowerCase();
        String moduleKeyword = introspectedTable.getContext().getModuleKeyword();
        return VStringUtil.stringHasValue(moduleKeyword)
                ? moduleKeyword.toLowerCase() + ":" + beanName
                : beanName;
    }

    /**
     * 表级模块权限节点 id（节点 code 的 MD5_15）。
     * @param introspectedTable IntrospectedTable 内省表对象
     * @return 表级模块权限节点 id
     */
    public static String getPermissionModuleId(AbstractIntrospectedTable introspectedTable) {
        return VMD5Util.MD5_15(getPermissionModuleCode(introspectedTable));
    }

    /**
     * 前端 permissionKey：本表操作权限叶子的实际父节点 id。
     * 菜单挂接表的视图菜单镜像行兼作表级模块节点，permissionKey 取视图菜单 id
     * （viewMenuId，镜像行同 id）；无视图菜单时回退表级模块节点 id。与前端
     * get-current-user-permission-action 按父节点过滤操作资源的口径一致。
     * @param introspectedTable IntrospectedTable 内省表对象
     * @return 前端 permissionKey
     */
    public static String getPermissionKey(AbstractIntrospectedTable introspectedTable) {
        return introspectedTable.getViewMenuId() != null
                ? introspectedTable.getViewMenuId() : getPermissionModuleId(introspectedTable);
    }

    /**
     * 表级模块权限节点显示名（moduleName:beanRemark），与接口权限 module:bean 行保持一致。
     * @param introspectedTable IntrospectedTable 内省表对象
     * @return 表级模块权限节点显示名
     */
    public static String getPermissionModuleName(AbstractIntrospectedTable introspectedTable) {
        String beanName = introspectedTable.getRemarks(true);
        String moduleName = introspectedTable.getContext().getModuleName();
        return VStringUtil.stringHasValue(moduleName) ? moduleName + ":" + beanName : beanName;
    }

    /**
     * 设置权限操作数据sql脚本。
     * 本表有视图菜单（viewMenuId）时视图菜单镜像行兼作表级模块节点，首级（bean）
     * 模块行不产出，末级操作行直挂 viewMenuId 下；无视图菜单时首级行产出表级
     * 模块节点（code/name/id 与接口权限 module:bean 行一致），直挂 parentMenuId
     * 目录菜单，同一表多按钮重复产出时按 id 去重仅保留首行；其余级行 code 仍按
     * bean:button 累计，父级指向表级模块节点。
     * @param introspectedTable IntrospectedTable 内省表对象
     * @param levels 权限数据
     * @param parentMenuId 父级菜单ID
     */
    private static void setPermissionActionSqlData(AbstractIntrospectedTable introspectedTable, Map<String, String> levels, String parentMenuId) {
        int index = 0;
        List<String> keys = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, String> entry : levels.entrySet()) {
            String code = index == 0 ? entry.getKey() : keys.get(index - 1) + ":" + entry.getKey();
            keys.add(code);
            String name = index == 0 ? entry.getValue() : names.get(index - 1) + ":" + entry.getValue();
            names.add(name);
            String rowCode = code;
            String rowName = name;
            String parentId;
            if (index == 0) {
                // 视图菜单镜像行兼作表级模块节点：有视图菜单时模块行不产出
                if (introspectedTable.getViewMenuId() != null) {
                    index++;
                    continue;
                }
                // 与接口权限共用表级模块节点标识（module:bean），直挂目录菜单
                rowCode = getPermissionModuleCode(introspectedTable);
                rowName = getPermissionModuleName(introspectedTable);
                parentId = parentMenuId;
            } else {
                // 有视图菜单时操作行直挂视图菜单，否则挂表级模块节点
                parentId = introspectedTable.getViewMenuId() != null
                        ? introspectedTable.getViewMenuId()
                        : (index == 1 ? getPermissionModuleId(introspectedTable)
                                : VMD5Util.MD5_15(keys.get(index - 1)));
            }
            String id = VMD5Util.MD5_15(rowCode);
            // 表级模块行随每个 configurable 按钮重复到达，重复时保留首个产出
            if (index == 0 && introspectedTable.getPermissionActionDataScriptLines().containsKey(id)) {
                index++;
                continue;
            }
            InsertSqlBuilder sqlBuilder = GenerateSqlTemplate.insertSqlForPermissionAction();
            sqlBuilder.updateStringValues("id_", id);
            sqlBuilder.updateValues("sort_", String.valueOf(introspectedTable.getPermissionActionDataScriptLines().size() + 1));
            sqlBuilder.updateStringValues("parent_id", parentId);
            sqlBuilder.updateStringValues("code_", rowCode);
            sqlBuilder.updateStringValues("name_", rowName);
            sqlBuilder.updateStringValues("created_id", GlobalConstant.DEFAULT_SYSTEM_ADMIN_ID);
            sqlBuilder.updateStringValues("modified_id", GlobalConstant.DEFAULT_SYSTEM_ADMIN_ID);
            introspectedTable.addPermissionActionDataScriptLines(id, sqlBuilder.toSql()+";");
            index++;
        }
    }

    /**
     * 生成菜单节点在 sys_permission / sys_permission_action 中的镜像数据行。
     * 角色操作/权限配置树的父级与菜单树保持一致：镜像行 id_、parent_id 取菜单
     * 自身的 id_ 与 parent_id，name_ 取菜单标题，code_ 取菜单 name_（domainObjectName，
     * 与平台期初数据既有约定一致；菜单名为空时回退 id_，避免 code_ 为空导致权限
     * 判断异常），sort_ 取菜单序号。镜像行存入独立脚本行集合，不影响既有模块/
     * 权限行的 sort_ 编号；按菜单 id 去重。
     * @param introspectedTable IntrospectedTable 内省表对象
     * @param menuId 菜单节点 id_
     * @param parentMenuId 菜单 parent_id
     * @param title 菜单标题（镜像行 name_）
     * @param sort 菜单 sort_（镜像行 sort_）
     */
    public static void addMenuMirrorPermissionSqlData(AbstractIntrospectedTable introspectedTable, String menuId, String parentMenuId, String title, int sort) {
        String menuName = introspectedTable.getTableConfiguration().getDomainObjectName();
        String code = stringHasValue(menuName) ? menuName : menuId;

        InsertSqlBuilder permissionBuilder = GenerateSqlTemplate.insertSqlForPermission();
        permissionBuilder.updateStringValues("id_", menuId);
        permissionBuilder.updateStringValues("parent_id", parentMenuId);
        permissionBuilder.updateValues("sort_", String.valueOf(sort));
        permissionBuilder.updateStringValues("code_", code);
        permissionBuilder.updateStringValues("name_", title);
        permissionBuilder.updateStringValues("created_id", GlobalConstant.DEFAULT_SYSTEM_ADMIN_ID);
        permissionBuilder.updateStringValues("modified_id", GlobalConstant.DEFAULT_SYSTEM_ADMIN_ID);
        introspectedTable.addPermissionMenuDataScriptLines(menuId, permissionBuilder.toSql() + ";");

        InsertSqlBuilder actionBuilder = GenerateSqlTemplate.insertSqlForPermissionAction();
        actionBuilder.updateStringValues("id_", menuId);
        actionBuilder.updateStringValues("parent_id", parentMenuId);
        actionBuilder.updateValues("sort_", String.valueOf(sort));
        actionBuilder.updateStringValues("code_", code);
        actionBuilder.updateStringValues("name_", title);
        actionBuilder.updateStringValues("created_id", GlobalConstant.DEFAULT_SYSTEM_ADMIN_ID);
        actionBuilder.updateStringValues("modified_id", GlobalConstant.DEFAULT_SYSTEM_ADMIN_ID);
        introspectedTable.addPermissionActionMenuDataScriptLines(menuId, actionBuilder.toSql() + ";");
    }

    public static VoAdditionalPropertyGeneratorConfiguration generateAdditionalPropertyFromDefaultColumnNameEnum(AbstractIntrospectedTable introspectedTable,
                                                                                                                 DefaultColumnNameEnum defaultColumnNameEnum,
                                                                                                                 String initializationString,
                                                                                                                 List<String> annotations) {
        VoAdditionalPropertyGeneratorConfiguration leafAdditionalPropertyConfiguration = new VoAdditionalPropertyGeneratorConfiguration(introspectedTable.getContext(), introspectedTable.getTableConfiguration());
        leafAdditionalPropertyConfiguration.setName(defaultColumnNameEnum.fieldName());
        leafAdditionalPropertyConfiguration.setRemark(defaultColumnNameEnum.comment());
        if (initializationString != null) {
            leafAdditionalPropertyConfiguration.setInitializationString(initializationString);
        }
        leafAdditionalPropertyConfiguration.setType(FullyQualifiedJavaType.getBooleanPrimitiveInstance().getFullyQualifiedName());
        if (annotations != null) {
            leafAdditionalPropertyConfiguration.setAnnotations(annotations);
        }
        return leafAdditionalPropertyConfiguration;
    }

    public static void injectionMappingsInstance(TopLevelClass parentElement, FullyQualifiedJavaType mappingsInterface) {
        if (mappingsInterface!=null) {
            String fieldName = mappingsInterface.getShortNameFirstLowCase() + "Impl";
            if (parentElement.isNotContainField(fieldName)) {
                Field mappings = new Field(fieldName, mappingsInterface);
                mappings.setVisibility(JavaVisibility.PROTECTED);
                mappings.addAnnotation("@Resource");
                parentElement.addImportedType(mappingsInterface);
                parentElement.addImportedType(new FullyQualifiedJavaType("jakarta.annotation.Resource"));
                mappings.addJavaDocLine("/**");
                mappings.addJavaDocLine(" * 注入" + mappingsInterface.getShortName() + " 实例");
                mappings.addJavaDocLine(" */");
                parentElement.addField(mappings);
            }
        }
    }

    public static boolean fileOverridable(String targetProject, String targetPackage, String fileName){
        File file = getFile(targetProject, targetPackage, fileName);
        if (file != null && file.exists()) {
            return isContainOverridableMarker(targetProject, targetPackage, fileName);
        } else {
            return true;
        }
    }

    public static boolean fileOverridable(AbstractGeneratedFile generatedFile) {
        return fileOverridable(generatedFile.getTargetProject(), generatedFile.getTargetPackage(), generatedFile.getFileName());
    }

    public static File getFile(String targetProject, String targetPackage, String fileName) {
        File project = new File(targetProject);
        if (!project.isDirectory()) {
            return null;
        }
        File directory = new File(project, packageToDir(targetPackage));
        if (!directory.isDirectory()) {
            return null;
        }
        File file = new File(directory, fileName);
        if (file.exists()) {
            return file;
        }
        return null;
    }

    public static boolean isContainOverridableMarker(String targetProject,String targetPackage,String fileName) {
        boolean hasPath = stringHasValue(targetProject) || stringHasValue(targetPackage);
        if (!(hasPath && stringHasValue(fileName))) {
            return false;
        }
        try {
            DefaultShellCallback defaultShellCallback = new DefaultShellCallback(false);
            File directory = defaultShellCallback.getDirectory(targetProject, targetPackage);
            if (!directory.exists() && !directory.mkdirs()) {
                return false;
            }
            File file = new File(directory, fileName);
            if (file.exists()) {
                try (Stream<String> lines = Files.lines(file.toPath())) {
                    return lines.limit(10).anyMatch(line -> line.contains(ConstantsUtil.OVERRIDABLE_FLAG));
                }
            }
            return false;
        }  catch (IOException | ShellException e) {
            return false;
        }
    }

    public static boolean isContainOverridableMarker(AbstractGeneratedFile generatedFile) {
        return isContainOverridableMarker(generatedFile.getTargetProject(), generatedFile.getTargetPackage(), generatedFile.getFileName());
    }

    public static  void addTypeScriptTypeDescriptor(AbstractIntrospectedTable introspectedTable,TopLevelClass topLevelClass, FieldItem property, @Nullable String superName) {
        String typeName = topLevelClass.getType().getShortName();
        TypeScriptTypeDescriptor typeScriptTypeDescriptor = introspectedTable.getTypeScriptTypeDescriptors().stream()
                .filter(descriptor -> typeName.equals(descriptor.getName()))
                .findFirst().orElse(null);
        if (typeScriptTypeDescriptor == null) {
            typeScriptTypeDescriptor = new TypeScriptTypeDescriptor(typeName,"interface", introspectedTable.getRemarks(true));
            introspectedTable.getTypeScriptTypeDescriptors().add(typeScriptTypeDescriptor);
            if (VStringUtil.stringHasValue(superName)) {
                typeScriptTypeDescriptor.setExtendsName(superName);
            }
        }
        typeScriptTypeDescriptor.addProperty(property);
    }
}
