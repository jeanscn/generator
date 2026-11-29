package org.mybatis.generator.codegen.mybatis3.sqlschema;

import com.vgosoft.core.db.query.DatabaseType;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.custom.db.DatabaseDDLDialects;

import com.vgosoft.tool.core.VStringUtil;

import java.util.Map;

/**
 * 权限/操作模块根节点 sql 脚本生成器。
 * 输出无菜单归属模块的 moduleKeyword 根节点（parent_id='0'，归入目录菜单体系），
 * 根节点集合由 context 级去重维护，每个 moduleKeyword 全 context 仅产出一次。
 *
 * @author <a href="mailto:TechCenter@vgosoft.com">vgosoft</a>
 * @version 3.0
 */
public class SqlDataPermissionRootScriptGenerator extends AbstractSqlScriptGenerator {

    private final Map<String, String> rootDataScriptLines;

    private final String dataTitle;

    public SqlDataPermissionRootScriptGenerator(Context context, DatabaseDDLDialects databaseDdlDialects,
                                                Map<String, String> rootDataScriptLines, String dataTitle) {
        this.context = context;
        this.rootDataScriptLines = rootDataScriptLines;
        this.dataTitle = dataTitle;
        DatabaseType databaseType = DatabaseType.valueOf(databaseDdlDialects.name());
        lines.add("/**");
        lines.add(VStringUtil.format(" * Database Type    :{0}  {1}", databaseType.getCode().toUpperCase(), databaseType.getDesc()));
        lines.add(VStringUtil.format(" * {0} Root Data for {1}", this.dataTitle, this.context.getModuleKeyword()));
        lines.add("*/");
        lines.add("");
    }

    @Override
    public String getSqlScript() {
        if (!this.rootDataScriptLines.isEmpty()) {
            lines.addAll(this.rootDataScriptLines.values());
        }
        return String.join("\n", getLines());
    }

}
