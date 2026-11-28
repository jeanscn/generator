package org.mybatis.generator.codegen.mybatis3.sqlschema;

import com.vgosoft.tool.core.VStringUtil;
import org.mybatis.generator.api.AbstractIntrospectedTable;
import org.mybatis.generator.custom.db.DatabaseDDLDialects;

/**
 * sql脚本生成器
 *
 * @author <a href="mailto:TechCenter@vgosoft.com">vgosoft</a>
 * 2022-06-21 18:53
 * @version 3.0
 */
public class SqlDataPermissionActionScriptGenerator extends AbstractSqlScriptGenerator {

    private final DatabaseDDLDialects databaseDDLDialects;

    public SqlDataPermissionActionScriptGenerator(AbstractIntrospectedTable introspectedTable, DatabaseDDLDialects databaseDDLDialects) {
        this.introspectedTable = introspectedTable;
        this.databaseDDLDialects = databaseDDLDialects;
        lines.add("-- ----------------------------");
        lines.add(VStringUtil.format("-- Permission Action Data for {0}", introspectedTable.getTableConfiguration().getTableName()));
        lines.add("-- ----------------------------");
        lines.add("");
    }

    @Override
    public String getSqlScript() {
        //菜单镜像行先行输出，保持 菜单→模块→操作 的阅读顺序
        if (!introspectedTable.getPermissionActionMenuDataScriptLines().isEmpty()) {
            lines.addAll(introspectedTable.getPermissionActionMenuDataScriptLines().values());
        }
        if (!introspectedTable.getPermissionActionDataScriptLines().isEmpty()) {
            lines.addAll(introspectedTable.getPermissionActionDataScriptLines().values());
        }
        return String.join("\n", getLines());
    }

}
