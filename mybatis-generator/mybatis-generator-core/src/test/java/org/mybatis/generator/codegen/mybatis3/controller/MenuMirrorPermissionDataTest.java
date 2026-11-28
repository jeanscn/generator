package org.mybatis.generator.codegen.mybatis3.controller;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.codegen.mybatis3.sqlschema.SqlDataPermissionActionScriptGenerator;
import org.mybatis.generator.codegen.mybatis3.sqlschema.SqlDataPermissionScriptGenerator;
import org.mybatis.generator.custom.db.DatabaseDDLDialects;
import org.mybatis.generator.internal.util.Mb3GenUtil;
import org.mybatis.generator.offline.ManagedRelationOfflineRegenerator;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 菜单节点在 sys_permission / sys_permission_action 中的镜像数据行形态：
 * 镜像行 id_、parent_id 与菜单一致，name_ 取菜单标题，code_ 取菜单 name_
 * （domainObjectName，为空回退 id_），sort_ 取菜单序号；
 * 镜像行存入独立集合，不影响既有模块/权限行的 sort_ 编号与树形
 * （菜单→模块→权限/操作），文件在无权限/操作行时也应随镜像行产出。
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

    private static IntrospectedTableMyBatis3Impl fixture() {
        return ManagedRelationOfflineRegenerator.fixture("main", "TmriMainBudget", "tmri_main_budget", null);
    }
}
