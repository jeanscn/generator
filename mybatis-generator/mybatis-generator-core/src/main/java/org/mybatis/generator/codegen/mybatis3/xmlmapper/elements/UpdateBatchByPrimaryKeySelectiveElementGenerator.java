package org.mybatis.generator.codegen.mybatis3.xmlmapper.elements;

import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.xml.Attribute;
import org.mybatis.generator.api.dom.xml.TextElement;
import org.mybatis.generator.api.dom.xml.XmlElement;
import org.mybatis.generator.codegen.mybatis3.ListUtilities;
import org.mybatis.generator.codegen.mybatis3.MyBatis3FormattingUtilities;
import org.mybatis.generator.codegen.mybatis3.ExplicitNullSupport;
import org.mybatis.generator.internal.util.Mb3GenUtil;

/**
 * @author cen_c
 */
public class UpdateBatchByPrimaryKeySelectiveElementGenerator extends AbstractXmlElementGenerator {

    public UpdateBatchByPrimaryKeySelectiveElementGenerator() {
        super();
    }

    @Override
    public void addElements(XmlElement parentElement) {
        XmlElement answer = new XmlElement("update");
        answer.addAttribute(new Attribute("id", introspectedTable.getUpdateBatchStatementId()));

        String parameterType;
        if (introspectedTable.getRules().generateRecordWithBlobsClass()) {
            parameterType = introspectedTable.getRecordWithBlobsType();
        } else {
            parameterType = introspectedTable.getBaseRecordType();
        }
        answer.addAttribute(new Attribute("parameterType", parameterType));
        context.getCommentGenerator().addComment(answer);

        StringBuilder sb = new StringBuilder();
        sb.append("update ");
        sb.append(introspectedTable.getFullyQualifiedTableNameAtRuntime());
        answer.addElement(new TextElement(sb.toString()));

        XmlElement trimSetElement = new XmlElement("trim");
        trimSetElement.addAttribute(new Attribute("prefix", "set"));
        trimSetElement.addAttribute(new Attribute("suffixOverrides", ","));
        answer.addElement(trimSetElement);

        for (IntrospectedColumn introspectedColumn : ListUtilities.removeGeneratedAlwaysColumns(
                ListUtilities.removeImmutableAuditColumns(introspectedTable.getNonPrimaryKeyColumns()))) {
            boolean versionColumn = ListUtilities.isVersionColumn(introspectedColumn);
            boolean modifiedAuditColumn = ListUtilities.isModifiedAuditColumn(introspectedColumn);
            boolean explicitNull = ExplicitNullSupport.isEnabledFor(introspectedTable, introspectedColumn);

            XmlElement fieldSetTrimElement = new XmlElement("trim");
            fieldSetTrimElement.addAttribute(new Attribute("prefix", introspectedColumn.getActualColumnName()+" = case id_"));
            String suffix = "end,";
            if (ExplicitNullSupport.isEnabled(introspectedTable) && !versionColumn && !modifiedAuditColumn) {
                suffix = "else " + MyBatis3FormattingUtilities.getEscapedColumnName(introspectedColumn) + " end,";
            }
            fieldSetTrimElement.addAttribute(new Attribute("suffix", suffix));
            trimSetElement.addElement(fieldSetTrimElement);

            XmlElement foreachListField = new XmlElement("foreach");
            foreachListField.addAttribute(new Attribute("collection", "list"));
            foreachListField.addAttribute(new Attribute("item", "item"));
            foreachListField.addAttribute(new Attribute("index", "index"));
            foreachListField.addAttribute(new Attribute("separator", " "));
            foreachListField.addAttribute(new Attribute("open", ""));
            foreachListField.addAttribute(new Attribute("close", ""));
            fieldSetTrimElement.addElement(foreachListField);

            XmlElement testItemIf = new XmlElement("if");
            String test = "item != null";
            if (!versionColumn && !modifiedAuditColumn && !explicitNull) {
                test += " and item." + introspectedColumn.getJavaProperty() + " != null";
            }
            testItemIf.addAttribute(new Attribute("test", test));
            foreachListField.addElement(testItemIf);

            String parameterClause = MyBatis3FormattingUtilities.getParameterClause(introspectedColumn,"item.");
            if (versionColumn) {
                testItemIf.addElement(new TextElement("when #{item.id} then "
                        + introspectedColumn.getActualColumnName() + " + 1"));
            } else if (modifiedAuditColumn) {
                testItemIf.addElement(new TextElement("when #{item.id} then " + parameterClause));
            } else if (explicitNull) {
                testItemIf.addElement(new TextElement("when #{item.id} then"));
                XmlElement choose = new XmlElement("choose");
                XmlElement marked = new XmlElement("when");
                marked.addAttribute(new Attribute("test", "item." + ExplicitNullSupport.markerProperty(introspectedColumn)));
                marked.addElement(new TextElement("null"));
                choose.addElement(marked);
                XmlElement present = new XmlElement("when");
                present.addAttribute(new Attribute("test", "item." + introspectedColumn.getJavaProperty() + " != null"));
                if (Mb3GenUtil.requiresPostgreCaseCast(introspectedColumn)) {
                    XmlElement dialect = new XmlElement("choose");
                    XmlElement pg = new XmlElement("when");
                    pg.addAttribute(new Attribute("test", "_databaseId == 'postgresql'"));
                    pg.addElement(new TextElement("cast(" + parameterClause + " as " + Mb3GenUtil.resolvePostgreCaseCastType(introspectedColumn) + ")"));
                    XmlElement other = new XmlElement("otherwise");
                    other.addElement(new TextElement(parameterClause));
                    dialect.addElement(pg);
                    dialect.addElement(other);
                    present.addElement(dialect);
                } else {
                    present.addElement(new TextElement(parameterClause));
                }
                choose.addElement(present);
                XmlElement unchanged = new XmlElement("otherwise");
                unchanged.addElement(new TextElement(MyBatis3FormattingUtilities.getEscapedColumnName(introspectedColumn)));
                choose.addElement(unchanged);
                testItemIf.addElement(choose);
            } else if (Mb3GenUtil.requiresPostgreCaseCast(introspectedColumn)) {
                XmlElement chooseElement = new XmlElement("choose");
                testItemIf.addElement(chooseElement);

                XmlElement postgreWhenElement = new XmlElement("when");
                postgreWhenElement.addAttribute(new Attribute("test", "_databaseId == 'postgresql'"));
                postgreWhenElement.addElement(new TextElement("when #{item.id} then cast(" + parameterClause + " as " + Mb3GenUtil.resolvePostgreCaseCastType(introspectedColumn) + ")"));
                chooseElement.addElement(postgreWhenElement);

                XmlElement otherwiseElement = new XmlElement("otherwise");
                otherwiseElement.addElement(new TextElement("when #{item.id} then " + parameterClause));
                chooseElement.addElement(otherwiseElement);
            } else {
                testItemIf.addElement(new TextElement("when #{item.id} then " + parameterClause));
            }
        }

        if (org.mybatis.generator.codegen.mybatis3.VersionCheckGenerationValidator.isEnabled(introspectedTable)) {
            XmlElement foreachVersionedRows = new XmlElement("foreach");
            foreachVersionedRows.addAttribute(new Attribute("collection", "list"));
            foreachVersionedRows.addAttribute(new Attribute("item", "item"));
            foreachVersionedRows.addAttribute(new Attribute("separator", " or "));
            foreachVersionedRows.addAttribute(new Attribute("open", "where ("));
            foreachVersionedRows.addAttribute(new Attribute("close", ")"));
            for (IntrospectedColumn primaryKeyColumn : introspectedTable.getPrimaryKeyColumns()) {
                String condition = MyBatis3FormattingUtilities.getEscapedColumnName(primaryKeyColumn)
                        + " = " + MyBatis3FormattingUtilities.getParameterClause(primaryKeyColumn, "item.")
                        + " and ";
                foreachVersionedRows.addElement(new TextElement(condition));
            }
            IntrospectedColumn versionColumn = introspectedTable.getAllColumns().stream()
                    .filter(ListUtilities::isVersionColumn)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("versionCheck 校验通过后仍缺少 version_ 列"));
            foreachVersionedRows.addElement(new TextElement(
                    MyBatis3FormattingUtilities.getEscapedColumnName(versionColumn) + " = "
                            + MyBatis3FormattingUtilities.getParameterClause(versionColumn, "item.")));
            answer.addElement(foreachVersionedRows);
        } else {
            answer.addElement(new TextElement("where id_ in"));
            XmlElement foreachListId = new XmlElement("foreach");
            foreachListId.addAttribute(new Attribute("collection", "list"));
            foreachListId.addAttribute(new Attribute("item", "item"));
            foreachListId.addAttribute(new Attribute("index", "index"));
            foreachListId.addAttribute(new Attribute("separator", ","));
            foreachListId.addAttribute(new Attribute("open", "("));
            foreachListId.addAttribute(new Attribute("close", ")"));
            foreachListId.addElement(new TextElement("#{item.id}"));
            answer.addElement(foreachListId);
        }

        String before = ExplicitNullSupport.snapshot(introspectedTable, answer);
        boolean accepted = context.getPlugins().sqlMapUpdateBatchElementGenerated(answer, introspectedTable);
        ExplicitNullSupport.requireUnchanged(introspectedTable, before, answer, accepted);
        if (accepted) {
            parentElement.addElement(answer);
        }
    }
}
