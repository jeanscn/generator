package org.mybatis.generator.codegen.mybatis3.controller;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.codegen.mybatis3.sqlschema.SqlDataPermissionActionScriptGenerator;
import org.mybatis.generator.codegen.mybatis3.sqlschema.SqlDataPermissionScriptGenerator;
import org.mybatis.generator.config.HtmlButtonGeneratorConfiguration;
import org.mybatis.generator.custom.db.DatabaseDDLDialects;
import org.mybatis.generator.internal.util.Mb3GenUtil;
import org.mybatis.generator.offline.ManagedRelationOfflineRegenerator;
import org.mybatis.generator.plugins.GenerateAdditionalFilesPlugin;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 菜单节点在 sys_permission / sys_permission_action 中的镜像数据行形态：
 * 镜像行 id_、parent_id 与菜单一致，name_ 取菜单标题，code_ 取菜单 name_
 * （domainObjectName，为空回退 id_），sort_ 取菜单序号；
 * 镜像行存入独立集合，不影响既有模块/权限行的 sort_ 编号与树形
 * （菜单→权限/操作），文件在无权限/操作行时也应随镜像行产出。
 * 有视图菜单时菜单镜像行兼作表级模块节点、权限/操作行直挂视图菜单；无视图菜单
 * 时保留表级模块行直挂 parentMenuId 目录菜单；无菜单归属的 moduleKeyword 根节点归入目录菜单体系，
 * 存 context 级集合按 id 去重仅产一次。
 */
class MenuMirrorPermissionDataTest {

    private static final String MENU_ID = "100000001938947762";
    private static final String PARENT_MENU_ID = "1100000011698652000";
    private static final String MENU_TITLE = "年度预算主数据";
    private static final String MENU_NAME = "TmriMainBudget";
    private static final int MENU_SORT = 20;

    @Test
    void menuMirrorRowsShareMenuIdAndParentIdWithMenuNameCode() {
        IntrospectedTableMyBatis3Impl table = fixture();
        Mb3GenUtil.addMenuMirrorPermissionSqlData(table, MENU_ID, PARENT_MENU_ID, MENU_TITLE, MENU_SORT);

        assertThat(table.getPermissionMenuDataScriptLines()).containsOnlyKeys(MENU_ID);
        assertThat(table.getPermissionActionMenuDataScriptLines()).containsOnlyKeys(MENU_ID);
        // sys_permission 镜像行：id_/parent_id 与菜单一致，name_ 取菜单标题，code_ 取菜单 name_
        assertThat(table.getPermissionMenuDataScriptLines().get(MENU_ID))
                .startsWith("INSERT INTO sys_permission")
                .contains("'" + MENU_ID + "'")
                .contains("'" + PARENT_MENU_ID + "'")
                .contains("'" + MENU_TITLE + "'")
                .contains(", '" + MENU_NAME + "', '" + PARENT_MENU_ID + "',")
                .contains(", " + MENU_SORT + ",");
        // sys_permission_action 镜像行同形
        assertThat(table.getPermissionActionMenuDataScriptLines().get(MENU_ID))
                .startsWith("INSERT INTO sys_permission_action")
                .contains("'" + MENU_ID + "'")
                .contains("'" + PARENT_MENU_ID + "'")
                .contains("'" + MENU_TITLE + "'")
                .contains(", '" + MENU_NAME + "', '" + PARENT_MENU_ID + "',")
                .contains(", " + MENU_SORT + ",");
    }

    @Test
    void mirrorCodeFallsBackToMenuIdWhenMenuNameBlank() {
        IntrospectedTableMyBatis3Impl table = fixture();
        table.getTableConfiguration().setDomainObjectName(null);
        Mb3GenUtil.addMenuMirrorPermissionSqlData(table, MENU_ID, PARENT_MENU_ID, MENU_TITLE, MENU_SORT);

        assertThat(table.getPermissionMenuDataScriptLines().get(MENU_ID))
                .contains(", '" + MENU_ID + "', '" + PARENT_MENU_ID + "',")
                .doesNotContain("NULL");
        assertThat(table.getPermissionActionMenuDataScriptLines().get(MENU_ID))
                .contains(", '" + MENU_ID + "', '" + PARENT_MENU_ID + "',")
                .doesNotContain("NULL");
    }

    @Test
    void mirrorRowsDoNotShiftModuleAndLeafSorts() {
        IntrospectedTableMyBatis3Impl table = fixture();
        Mb3GenUtil.addMenuMirrorPermissionSqlData(table, MENU_ID, PARENT_MENU_ID, MENU_TITLE, MENU_SORT);

        Map<String, String> levels = new LinkedHashMap<>();
        levels.put("system", "基础平台");
        levels.put("sysmenuimpl", "菜单管理");
        levels.put("list", "数据列表");
        Mb3GenUtil.setPermissionSqlData(table, levels, PARENT_MENU_ID);

        // 镜像行不占 permissionDataScriptLines 名额：模块行 sort_ 仍为 1，末级行为 2
        assertThat(table.getPermissionDataScriptLines().values())
                .anySatisfy(sql -> assertThat(sql)
                        .contains("'system:sysmenuimpl'")
                        .contains(", 1, 1,")
                        .contains("'" + PARENT_MENU_ID + "'"))
                .anySatisfy(sql -> assertThat(sql)
                        .contains("'system:sysmenuimpl:list'")
                        .contains(", 2, 1,"));
        // 文件输出：镜像行先于模块/权限行
        String script = new SqlDataPermissionScriptGenerator(table, DatabaseDDLDialects.MYSQL).getSqlScript();
        assertThat(script).contains("INSERT INTO sys_permission");
        assertThat(script.indexOf(MENU_ID))
                .isLessThan(script.indexOf("system:sysmenuimpl"));
    }

    @Test
    void leafRowsHangUnderViewMenuWhenViewMenuModelled() {
        IntrospectedTableMyBatis3Impl table = fixture();
        // 视图菜单模型节点：镜像行兼作表级模块节点，viewMenuId 为叶子实际父节点
        table.setViewMenuId(MENU_ID);

        Map<String, String> levels = new LinkedHashMap<>();
        levels.put("main", "采购模块");
        levels.put("tmrimainbudgetimpl", "年度预算主数据");
        levels.put("list", "数据列表");
        Mb3GenUtil.setPermissionSqlData(table, levels, PARENT_MENU_ID);

        // 不产独立表级模块行，权限叶直挂视图菜单（parent=viewMenuId）
        String moduleRowId = com.vgosoft.tool.core.VMD5Util.MD5_15("main:tmrimainbudgetimpl");
        assertThat(table.getPermissionDataScriptLines()).hasSize(1).doesNotContainKey(moduleRowId);
        assertThat(table.getPermissionDataScriptLines().values())
                .allSatisfy(sql -> assertThat(sql)
                        .contains("'main:tmrimainbudgetimpl:list'")
                        .contains(", '" + MENU_ID + "',"));
        // 前端 permissionKey 取视图菜单 id
        assertThat(Mb3GenUtil.getPermissionKey(table)).isEqualTo(MENU_ID);
        // 无视图菜单时保留表级模块行直挂目录菜单，permissionKey 回退模块 id
        IntrospectedTableMyBatis3Impl tableNoMenu = fixture();
        Map<String, String> levels2 = new LinkedHashMap<>();
        levels2.put("main", "采购模块");
        levels2.put("tmrimainbudgetimpl", "年度预算主数据");
        Mb3GenUtil.setPermissionSqlData(tableNoMenu, levels2, PARENT_MENU_ID);
        assertThat(tableNoMenu.getPermissionDataScriptLines().get(moduleRowId))
                .contains(", '" + PARENT_MENU_ID + "',");
        assertThat(Mb3GenUtil.getPermissionKey(tableNoMenu)).isEqualTo(moduleRowId);
    }

    @Test
    void actionLeafRowsHangUnderViewMenuWhenViewMenuModelled() {
        IntrospectedTableMyBatis3Impl table = fixture();
        table.setViewMenuId(MENU_ID);

        Set<HtmlButtonGeneratorConfiguration> buttons = new LinkedHashSet<>();
        buttons.add(button("top-custom", "自定义按钮"));
        Mb3GenUtil.genHtmlButtonAnnotationDescFromKeys(table,
                List.of("top-custom"), buttons, PARENT_MENU_ID);

        // 不产表级模块行，操作叶直挂视图菜单（parent=viewMenuId）
        String moduleRowId = Mb3GenUtil.getPermissionModuleId(table);
        assertThat(table.getPermissionActionDataScriptLines()).hasSize(1).doesNotContainKey(moduleRowId);
        assertThat(table.getPermissionActionDataScriptLines().values())
                .allSatisfy(sql -> assertThat(sql).contains(", '" + MENU_ID + "',"));
    }

    @Test
    void moduleRootRowDeduplicatesAcrossTablesSharingContext() {
        IntrospectedTableMyBatis3Impl table1 = fixture();
        IntrospectedTableMyBatis3Impl table2 = fixture();
        // 两表共享 context：同一 moduleKeyword 根节点只产一次
        table2.setContext(table1.getContext());

        Map<String, String> levels1 = new LinkedHashMap<>();
        levels1.put("main", "采购模块");
        levels1.put("tmrimainbudgetimpl", "年度预算主数据");
        levels1.put("list", "数据列表");
        Map<String, String> levels2 = new LinkedHashMap<>();
        levels2.put("main", "采购模块");
        levels2.put("otherbeanimpl", "其他表");
        levels2.put("view", "查看");

        Mb3GenUtil.setPermissionSqlData(table1, levels1, null);
        Mb3GenUtil.setPermissionSqlData(table2, levels2, null);

        // 根节点进 context 级集合且按 id 去重，逐表集合不含根行
        String rootId = com.vgosoft.tool.core.VMD5Util.MD5_15("main");
        assertThat(table1.getContext().getPermissionRootDataScriptLines())
                .containsOnlyKeys(rootId);
        assertThat(table1.getPermissionDataScriptLines()).doesNotContainKey(rootId);
        assertThat(table2.getPermissionDataScriptLines()).doesNotContainKey(rootId);
        // 两表模块行均挂同一根节点
        assertThat(table1.getPermissionDataScriptLines().values())
                .anySatisfy(sql -> assertThat(sql).contains("'" + rootId + "'"));
        assertThat(table2.getPermissionDataScriptLines().values())
                .anySatisfy(sql -> assertThat(sql).contains("'" + rootId + "'"));
    }

    @Test
    void filesAreEmittedWhenOnlyMirrorRowsExist() {
        IntrospectedTableMyBatis3Impl table = fixture();
        assertThat(table.getGeneratedPermissionSqlDataFiles()).isEmpty();
        assertThat(table.getGeneratedPermissionActionSqlDataFiles()).isEmpty();

        Mb3GenUtil.addMenuMirrorPermissionSqlData(table, MENU_ID, PARENT_MENU_ID, MENU_TITLE, MENU_SORT);

        assertThat(table.getGeneratedPermissionSqlDataFiles()).hasSize(1);
        assertThat(table.getGeneratedPermissionActionSqlDataFiles()).hasSize(1);
        assertThat(new SqlDataPermissionActionScriptGenerator(table, DatabaseDDLDialects.MYSQL).getSqlScript())
                .contains("INSERT INTO sys_permission_action")
                .contains("'" + MENU_ID + "'");
    }

    @Test
    void aggregateFilesAreSkippedUnderOnlyTablesLimitedGeneration() {
        IntrospectedTableMyBatis3Impl table = fixture();
        // 产生 context 级聚合行（根节点归入 permission-root 集合）
        Map<String, String> levels = new LinkedHashMap<>();
        levels.put("main", "采购模块");
        levels.put("tmrimainbudgetimpl", "年度预算主数据");
        Mb3GenUtil.setPermissionSqlData(table, levels, null);
        assertThat(table.getContext().getPermissionRootDataScriptLines()).isNotEmpty();

        GenerateAdditionalFilesPlugin plugin = new GenerateAdditionalFilesPlugin();
        plugin.setContext(table.getContext());
        // 全量生成：聚合产物正常产出
        assertThat(plugin.contextGenerateAdditionalFiles()).isNotEmpty();
        // 限定生成（onlyTables 非空）：聚合产物整体跳过，避免截断未生成表脚本行与排序漂移
        table.getContext().setOnlyTablesGenerate(List.of("tmri_main_budget"));
        assertThat(plugin.contextGenerateAdditionalFiles()).isEmpty();
    }

    private static IntrospectedTableMyBatis3Impl fixture() {
        IntrospectedTableMyBatis3Impl table =
                ManagedRelationOfflineRegenerator.fixture("main", "TmriMainBudget", "tmri_main_budget", null);
        // 离线 fixture 不走完整 initialize，反射补齐 controllerBeanName 内部属性
        try {
            java.lang.reflect.Method method =
                    org.mybatis.generator.api.AbstractIntrospectedTable.class.getDeclaredMethod("calculateControllerAttributes");
            method.setAccessible(true);
            method.invoke(table);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return table;
    }

    private static HtmlButtonGeneratorConfiguration button(String id, String title) {
        HtmlButtonGeneratorConfiguration configuration = new HtmlButtonGeneratorConfiguration(id);
        configuration.setTitle(title);
        configuration.setConfigurable(true);
        return configuration;
    }
}
