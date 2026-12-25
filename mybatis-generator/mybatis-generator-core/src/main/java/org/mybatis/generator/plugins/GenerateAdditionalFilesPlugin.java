package org.mybatis.generator.plugins;

import org.mybatis.generator.api.GeneratedFile;
import org.mybatis.generator.api.PluginAdapter;
import org.mybatis.generator.codegen.mybatis3.sqlschema.GeneratedSqlSchemaFile;
import org.mybatis.generator.codegen.mybatis3.sqlschema.SqlDataPermissionRootScriptGenerator;
import org.mybatis.generator.codegen.mybatis3.sqlschema.SqlDataSysMenuScriptGenerator;
import org.mybatis.generator.codegen.mybatis3.sqlschema.SqlDataSysModuleScriptGenerator;
import org.mybatis.generator.codegen.mybatis3.sqlschema.SqlDataWfProcTypeScriptGenerator;
import org.mybatis.generator.custom.db.DatabaseDDLDialects;
import org.mybatis.generator.dbstrategy.DatabaseIntrospectorFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 生成附件文件的插件
 *
 * @author <a href="mailto:TechCenter@vgosoft.com">vgosoft</a>
 * 2022-04-19 14:51
 * @version 3.0
 */
public class GenerateAdditionalFilesPlugin extends PluginAdapter {

    public GenerateAdditionalFilesPlugin() {
        super();
    }

    /**
     * 生成菜单期初数据sql脚本文件
     *
     */
    @Override
    public List<GeneratedFile> contextGenerateAdditionalFiles() {
        List<GeneratedFile> answer = new ArrayList<>();
        // 限定生成（context onlyTables 非空）时聚合脚本仍按全量集合整体重写，
        // 会截断未生成表的脚本行并漂移菜单/权限排序编号；此时跳过全部聚合产物，
        // 保留磁盘既有文件，逐表产物不受影响。
        if (!context.getOnlyTablesGenerate().isEmpty()) {
            return answer;
        }
        DatabaseDDLDialects currentDialect = resolveContextDialect();

        //menu data
        if (!this.context.getSysMenuDataScriptLines().isEmpty() && context.isUpdateMenuData()) {
            String menuDataFileName = context.getMenuDataFileName();
            GeneratedSqlSchemaFile generatedMenuDataFile = new GeneratedSqlSchemaFile(menuDataFileName,
                    "init",
                    "src/main/resources/sql",
                    null,
                    new SqlDataSysMenuScriptGenerator(this.context, currentDialect));
            answer.add(generatedMenuDataFile);
        }

        //module data
        if (!this.context.getModuleDataScriptLines().isEmpty() && context.isUpdateModuleData()) {
            String moduleDataFileName = context.getModuleDataFileName();
            GeneratedSqlSchemaFile generatedModuleDataFile = new GeneratedSqlSchemaFile(moduleDataFileName,
                    "init",
                    "src/main/resources/sql",
                    null,
                    new SqlDataSysModuleScriptGenerator(this.context, currentDialect));
            answer.add(generatedModuleDataFile);
        }

        //permission module root data（无菜单归属模块的根节点，归入目录菜单体系，按 moduleKeyword 去重产出一次）
        if (!this.context.getPermissionRootDataScriptLines().isEmpty()) {
            answer.add(new GeneratedSqlSchemaFile(context.getPermissionRootDataFileName(),
                    "init",
                    "src/main/resources/sql",
                    null,
                    new SqlDataPermissionRootScriptGenerator(this.context, currentDialect,
                            this.context.getPermissionRootDataScriptLines(), "Permission")));
        }

        //permission action module root data
        if (!this.context.getPermissionActionRootDataScriptLines().isEmpty()) {
            answer.add(new GeneratedSqlSchemaFile(context.getPermissionActionRootDataFileName(),
                    "init",
                    "src/main/resources/sql",
                    null,
                    new SqlDataPermissionRootScriptGenerator(this.context, currentDialect,
                            this.context.getPermissionActionRootDataScriptLines(), "Permission Action")));
        }

        //WF ProcType data
        if (!this.context.getWfProcTypeDataScriptLines().isEmpty()) {
            String wfProcTypeDataFileName = "data-wf-proc-type-" + this.context.getModuleKeyword().toLowerCase() + ".sql";
            GeneratedSqlSchemaFile generatedWfProcTypeDataFile = new GeneratedSqlSchemaFile(wfProcTypeDataFileName,
                    "init",
                    "src/main/resources/sql",
                    null,
                    new SqlDataWfProcTypeScriptGenerator(this.context, currentDialect));
            answer.add(generatedWfProcTypeDataFile);
        }
        return answer;
    }

    private DatabaseDDLDialects resolveContextDialect() {
        String jdbcUrl = context.getJdbcConnectionConfiguration() == null
                ? null
                : context.getJdbcConnectionConfiguration().getConnectionURL();
        DatabaseDDLDialects dialect = DatabaseIntrospectorFactory.createProfile(null, jdbcUrl).ddlDialect();
        return dialect == null ? DatabaseDDLDialects.OTHER : dialect;
    }

    @Override
    public boolean validate(List<String> warnings) {
        return true;
    }



}
