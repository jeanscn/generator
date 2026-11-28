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
public class SqlDataPermissionScriptGenerator extends AbstractSqlScriptGenerator {

    private final AbstractIntrospectedTable introspectedTable;
    private final DatabaseDDLDialects databaseDDLDialects;

    public SqlDataPermissionScriptGenerator(AbstractIntrospectedTable introspectedTable, DatabaseDDLDialects databaseDDLDialects) {
        this.introspectedTable = introspectedTable;
        this.databaseDDLDialects = databaseDDLDialects;
        lines.add("-- ----------------------------");
        lines.add(VStringUtil.format("-- Permission Data for {0}", introspectedTable.getTableConfiguration().getTableName()));
        lines.add("-- ----------------------------");
        lines.add("");
    }

    @Override
    public String getSqlScript() {
        //菜单镜像行先行输出，保持 菜单→模块→权限 的阅读顺序
        if (!introspectedTable.getPermissionMenuDataScriptLines().isEmpty()) {
            lines.addAll(introspectedTable.getPermissionMenuDataScriptLines().values());
        }
        if (!introspectedTable.getPermissionDataScriptLines().isEmpty()) {
            lines.addAll(introspectedTable.getPermissionDataScriptLines().values());
        }
        return String.join("\n", getLines());
    }

}
