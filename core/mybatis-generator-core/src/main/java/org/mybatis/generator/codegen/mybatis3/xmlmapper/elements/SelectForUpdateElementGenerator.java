package org.mybatis.generator.codegen.mybatis3.xmlmapper.elements;

import com.vgosoft.core.db.query.DatabaseType;
import org.mybatis.generator.api.dom.xml.Attribute;
import org.mybatis.generator.api.dom.xml.TextElement;
import org.mybatis.generator.api.dom.xml.XmlElement;
import org.mybatis.generator.codegen.mybatis3.SelectForUpdateGeneration;

/**
 * 生成不影响普通查询的数据库方言锁定查询及执行前门禁。
 *
 * @author vgosoft
 */
public class SelectForUpdateElementGenerator extends AbstractXmlElementGenerator {
    @Override
    public void addElements(XmlElement parentElement) {
        if (!SelectForUpdateGeneration.enabled(introspectedTable)) {
            return;
        }
        SelectForUpdateGeneration.validate(introspectedTable);
        for (DatabaseType database : introspectedTable.getTableConfiguration().getAdditionalDbTypes()) {
            if (SelectForUpdateGeneration.primaryKey(introspectedTable)) {
                parentElement.addElement(select(database, false));
            }
            if (SelectForUpdateGeneration.example(introspectedTable)) {
                parentElement.addElement(select(database, true));
            }
        }
    }

    private XmlElement select(DatabaseType database, boolean example) {
        XmlElement answer = new XmlElement("select");
        answer.addAttribute(new Attribute("id", example ? "selectByExampleForUpdate" : "selectByPrimaryKeyForUpdate"));
        answer.addAttribute(new Attribute("databaseId", database.getCode()));
        answer.addAttribute(new Attribute("useCache", "false"));
        answer.addAttribute(new Attribute("flushCache", "true"));
        answer.addAttribute(new Attribute("resultMap", introspectedTable.getRules().generateResultMapWithBlobs()
                ? introspectedTable.getResultMapWithBlobsId() : introspectedTable.getBaseResultMapId()));
        String parameterType = example ? introspectedTable.getExampleType()
                : introspectedTable.getRules().generatePrimaryKeyClass() ? introspectedTable.getPrimaryKeyType()
                : introspectedTable.getPrimaryKeyColumns().size() > 1 ? "map"
                : introspectedTable.getPrimaryKeyColumns().get(0).getFullyQualifiedJavaType().getFullyQualifiedName();
        answer.addAttribute(new Attribute("parameterType", parameterType));
        context.getCommentGenerator().addComment(answer);
        XmlElement guard = new XmlElement("bind");
        guard.addAttribute(new Attribute("name", "_selectForUpdateGuard"));
        guard.addAttribute(new Attribute("value", "@" + SelectForUpdateGeneration.mapperType(introspectedTable)
                + "@" + (example ? "requireSelectForUpdateExample(_parameter)" : "requireSelectForUpdateTransaction()")));
        answer.addElement(guard);
        answer.addElement(new TextElement("select"));
        answer.addElement(getBaseColumnListElement());
        if (introspectedTable.hasBlobColumns()) {
            answer.addElement(new TextElement(","));
            answer.addElement(getBlobColumnListElement());
        }
        boolean hint = SelectForUpdateGeneration.sqlServer(database);
        answer.addElement(new TextElement("from " + introspectedTable.getAliasedFullyQualifiedTableNameAtRuntime()
                + (hint ? " with (updlock, holdlock)" : "")));
        if (example) {
            XmlElement include = new XmlElement("include");
            include.addAttribute(new Attribute("refid", introspectedTable.getExampleWhereClauseId()));
            answer.addElement(include);
        } else {
            buildPrimaryKeyWhereClause().forEach(answer::addElement);
        }
        if (!hint) {
            answer.addElement(new TextElement("for update"));
        }
        return answer;
    }
}
