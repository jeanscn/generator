package org.mybatis.generator.codegen.mybatis3.xmlmapper.elements;

import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.xml.Attribute;
import org.mybatis.generator.api.dom.xml.TextElement;
import org.mybatis.generator.api.dom.xml.XmlElement;
import org.mybatis.generator.codegen.mybatis3.ListUtilities;
import org.mybatis.generator.codegen.mybatis3.MyBatis3FormattingUtilities;
import org.mybatis.generator.codegen.mybatis3.ExplicitNullSupport;

/**
 * @author cen_c
 */
public class UpdateByPrimaryKeySelectiveElementGenerator extends AbstractXmlElementGenerator {

    public UpdateByPrimaryKeySelectiveElementGenerator() {
        super();
    }

    @Override
    public void addElements(XmlElement parentElement) {
        XmlElement answer = new XmlElement("update");

        answer.addAttribute(new Attribute(
                "id", introspectedTable.getUpdateByPrimaryKeySelectiveStatementId()));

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

        XmlElement dynamicElement = new XmlElement("set");
        answer.addElement(dynamicElement);

        for (IntrospectedColumn introspectedColumn : ListUtilities.removeGeneratedAlwaysColumns(
                ListUtilities.removeImmutableAuditColumns(introspectedTable.getNonPrimaryKeyColumns()))) {
            if (ListUtilities.isVersionColumn(introspectedColumn)) {
                dynamicElement.addElement(new TextElement(
                        MyBatis3FormattingUtilities.getEscapedColumnName(introspectedColumn) + " = "
                                + MyBatis3FormattingUtilities.getEscapedColumnName(introspectedColumn) + " + 1,"));
                continue;
            }
            if (ListUtilities.isModifiedAuditColumn(introspectedColumn)) {
                dynamicElement.addElement(new TextElement(
                        MyBatis3FormattingUtilities.getEscapedColumnName(introspectedColumn) + " = "
                                + MyBatis3FormattingUtilities.getParameterClause(introspectedColumn) + ","));
                continue;
            }
            sb.setLength(0);
            sb.append(introspectedColumn.getJavaProperty());
            sb.append(" != null");
            boolean explicitNull = ExplicitNullSupport.isEnabledFor(introspectedTable, introspectedColumn);
            if (explicitNull) {
                sb.append(" or ").append(ExplicitNullSupport.markerProperty(introspectedColumn));
            }
            XmlElement isNotNullElement = new XmlElement("if");
            isNotNullElement.addAttribute(new Attribute("test", sb.toString()));
            dynamicElement.addElement(isNotNullElement);

            sb.setLength(0);
            sb.append(MyBatis3FormattingUtilities.getEscapedColumnName(introspectedColumn));
            sb.append(" = ");
            sb.append(MyBatis3FormattingUtilities.getParameterClause(introspectedColumn));
            sb.append(',');

            if (explicitNull) {
                XmlElement choose = new XmlElement("choose");
                XmlElement marked = new XmlElement("when");
                marked.addAttribute(new Attribute("test", ExplicitNullSupport.markerProperty(introspectedColumn)));
                marked.addElement(new TextElement(MyBatis3FormattingUtilities.getEscapedColumnName(introspectedColumn) + " = null,"));
                XmlElement otherwise = new XmlElement("otherwise");
                otherwise.addElement(new TextElement(sb.toString()));
                choose.addElement(marked);
                choose.addElement(otherwise);
                isNotNullElement.addElement(choose);
            } else {
                isNotNullElement.addElement(new TextElement(sb.toString()));
            }
        }

        buildPrimaryKeyWhereClause().forEach(answer::addElement);
        addVersionCheckWhereClause(answer);

        String before = ExplicitNullSupport.snapshot(introspectedTable, answer);
        boolean accepted = context.getPlugins().sqlMapUpdateByPrimaryKeySelectiveElementGenerated(answer, introspectedTable);
        ExplicitNullSupport.requireUnchanged(introspectedTable, before, answer, accepted);
        if (accepted) {
            parentElement.addElement(answer);
        }
    }
}
