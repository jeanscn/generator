package org.mybatis.generator.codegen.mybatis3;

import org.mybatis.generator.api.AbstractIntrospectedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.xml.Document;
import org.mybatis.generator.api.dom.xml.XmlElement;
import org.mybatis.generator.config.ColumnOverride;

import javax.lang.model.SourceVersion;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 解析并校验允许显式置空的物理列。
 *
 * @author vgosoft-agent
 */
public final class ExplicitNullSupport {
    private ExplicitNullSupport() {
    }

    public static boolean isEnabled(AbstractIntrospectedTable table) {
        return table.getTableConfiguration().getColumnOverrides().stream().anyMatch(ColumnOverride::isExplicitNull);
    }

    public static List<IntrospectedColumn> columns(AbstractIntrospectedTable table) {
        List<IntrospectedColumn> result = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (ColumnOverride override : table.getTableConfiguration().getColumnOverrides()) {
            if (!override.isExplicitNull()) {
                continue;
            }
            String name = override.getColumnName();
            List<IntrospectedColumn> matches = table.getAllColumns().stream()
                    .filter(column -> name.equals(column.getActualColumnName())).toList();
            if (!names.add(name) || matches.size() != 1) {
                throw failure(table, name, "配置重复或物理列不存在");
            }
            IntrospectedColumn column = matches.get(0);
            if (!column.isNullable() || column.isPrimaryKey() || column.isGeneratedAlways()
                    || column.isGeneratedColumn() || column.isIdentity() || column.isAutoIncrement()
                    || column.getFullyQualifiedJavaType().isPrimitive()
                    || ListUtilities.removeImmutableAuditColumns(List.of(column)).isEmpty()
                    || ListUtilities.isModifiedAuditColumn(column) || ListUtilities.isVersionColumn(column)) {
                throw failure(table, name, "仅支持可空、可写的普通非主键列");
            }
            String property = column.getJavaProperty();
            if (property == null || !SourceVersion.isIdentifier(property) || SourceVersion.isKeyword(property)
                    || table.getAllColumns().stream().filter(other -> property.equals(other.getJavaProperty())).count() != 1) {
                throw failure(table, name, "Java 属性名非法或重复");
            }
            result.add(column);
        }
        return result;
    }

    public static boolean isEnabledFor(AbstractIntrospectedTable table, IntrospectedColumn column) {
        return columns(table).stream().anyMatch(item -> item == column);
    }

    public static String markerProperty(IntrospectedColumn column) {
        String property = column.getJavaProperty();
        return "explicitNull" + Character.toUpperCase(property.charAt(0)) + property.substring(1);
    }

    public static String snapshot(AbstractIntrospectedTable table, XmlElement element) {
        if (!isEnabled(table)) {
            return null;
        }
        Document document = new Document();
        document.setRootElement(element);
        return table.getContext().getXmlFormatter().getFormattedContent(document);
    }

    public static void requireUnchanged(AbstractIntrospectedTable table, String before, XmlElement after, boolean accepted) {
        if (isEnabled(table) && (!accepted || after == null || !before.equals(snapshot(table, after)))) {
            throw failure(table, "*", "插件禁止生成或修改了受保护的 SQL 产物");
        }
    }

    public static String snapshotDocument(AbstractIntrospectedTable table, XmlElement root) {
        if (!isEnabled(table)) {
            return null;
        }
        if (root == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(root.getName());
        root.getAttributes().stream().filter(attribute -> "namespace".equals(attribute.getName()))
                .forEach(attribute -> result.append(attribute.getValue()));
        Set<String> ids = Set.of(table.getUpdateByPrimaryKeySelectiveStatementId(),
                table.getUpdateBatchStatementId(), table.getInsertOrUpdateStatementId());
        root.getElements().stream().filter(XmlElement.class::isInstance).map(XmlElement.class::cast)
                .filter(element -> element.getAttributes().stream()
                        .anyMatch(attribute -> "id".equals(attribute.getName()) && ids.contains(attribute.getValue())))
                .forEach(element -> result.append(snapshot(table, element)));
        return result.toString();
    }

    public static void requireDocumentUnchanged(AbstractIntrospectedTable table, String before, XmlElement after, boolean accepted) {
        if (isEnabled(table) && (!accepted || after == null || !before.equals(snapshotDocument(table, after)))) {
            throw failure(table, "*", "插件禁止生成或修改了显式置空 SQL 产物");
        }
    }

    public static void validate(AbstractIntrospectedTable table) {
        if (!isEnabled(table)) {
            return;
        }
        List<IntrospectedColumn> columns = columns(table);
        if (!(table instanceof IntrospectedTableMyBatis3Impl) || table.isImmutable()
                || !table.getRules().generateBaseRecordClass()
                || table.getTableConfiguration().getJavaModelGeneratorConfiguration() == null
                || !table.getTableConfiguration().getJavaModelGeneratorConfiguration().isGenerate()
                || table.getContext().getJavaClientGeneratorConfiguration() == null
                || !"XMLMAPPER".equalsIgnoreCase(table.getContext().getJavaClientGeneratorConfiguration().getConfigurationType())
                || table.getTableConfiguration().getSqlMapGeneratorConfiguration() == null
                || !table.getTableConfiguration().getSqlMapGeneratorConfiguration().isGenerate()
                || !table.getRules().generateUpdateByPrimaryKeySelective()) {
            throw failure(table, "*", "仅支持可变基础实体及 XMLMAPPER");
        }
        if (table.getRules().generateRecordWithBlobsClass()
                && columns.stream().anyMatch(table.getBlobColumns()::contains)) {
            throw failure(table, "*", "分层模型中的 BLOB 列不能启用显式置空");
        }
        if (table.getRules().generateUpdateBatch()
                && (table.getPrimaryKeyColumns().size() != 1
                || !"id_".equalsIgnoreCase(table.getPrimaryKeyColumns().get(0).getActualColumnName())
                || !"id".equals(table.getPrimaryKeyColumns().get(0).getJavaProperty()))) {
            throw failure(table, "*", "批量更新仅支持 id_ 主键及 id 属性");
        }
    }

    private static IllegalArgumentException failure(AbstractIntrospectedTable table, String column, String message) {
        return new IllegalArgumentException("表 " + table.getTableConfiguration().getTableName()
                + "，列 " + column + "：显式置空" + message);
    }
}
