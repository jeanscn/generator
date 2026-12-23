package org.mybatis.generator.codegen.mybatis3.model;

import org.mybatis.generator.api.AbstractIntrospectedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.Field;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.JavaVisibility;
import org.mybatis.generator.api.dom.java.Method;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.ExplicitNullSupport;
import org.mybatis.generator.internal.ObjectFactory;
import org.mybatis.generator.internal.util.JavaBeansUtil;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;

/**
 * 为实体装配不参与客户端绑定或持久化的显式置空标记。
 *
 * @author vgosoft-agent
 */
public final class ExplicitNullModel {
    private ExplicitNullModel() {
    }

    public static void addMarkers(TopLevelClass model, AbstractIntrospectedTable table) {
        if (!ExplicitNullSupport.isEnabled(table)) {
            return;
        }
        ExplicitNullSupport.validate(table);
        for (IntrospectedColumn column : ExplicitNullSupport.columns(table)) {
            String property = column.getJavaProperty();
            String marker = ExplicitNullSupport.markerProperty(column);
            String suffix = marker.substring("explicitNull".length());
            String markerSuffix = Character.toUpperCase(marker.charAt(0)) + marker.substring(1);
            List<String> reservedMethods = List.of("is" + markerSuffix, "get" + markerSuffix,
                    "set" + markerSuffix, "mark" + suffix + "Null", "clear" + suffix + "Null");
            List<Field> fields = model.getFields().stream().filter(field -> property.equals(field.getName())).toList();
            if (fields.size() != 1 || fields.get(0).isStatic() || fields.get(0).isFinal()
                    || !fields.get(0).getType().equals(column.getFullyQualifiedJavaType())
                    || model.getFields().stream().anyMatch(field -> marker.equals(field.getName()))
                    || model.getMethods().stream().anyMatch(method -> reservedMethods.contains(method.getName()))
                    || inheritedMethodConflict(table, reservedMethods)) {
                throw new IllegalStateException("表 " + table.getTableConfiguration().getTableName()
                        + "，列 " + column.getActualColumnName() + "：实体字段缺失、不可写或标记方法冲突");
            }
            Field flag = new Field(marker, FullyQualifiedJavaType.getBooleanPrimitiveInstance());
            flag.setVisibility(JavaVisibility.PRIVATE);
            flag.setTransient(true);
            flag.addAnnotation("@com.fasterxml.jackson.annotation.JsonIgnore");
            flag.addAnnotation("@lombok.Setter(lombok.AccessLevel.NONE)");
            if (table.getContext().isIntegrateMybatisPlus()) {
                flag.addAnnotation("@com.baomidou.mybatisplus.annotation.TableField(exist = false)");
            }
            model.addField(flag);

            Method marked = new Method("is" + markerSuffix);
            marked.addJavaDocLine("/**");
            marked.addJavaDocLine(" * 判断该字段是否已标记为显式置空。");
            marked.addJavaDocLine(" * @return 已标记时返回 true");
            marked.addJavaDocLine(" */");
            marked.setVisibility(JavaVisibility.PUBLIC);
            marked.setReturnType(FullyQualifiedJavaType.getBooleanPrimitiveInstance());
            marked.addAnnotation("@com.fasterxml.jackson.annotation.JsonIgnore");
            marked.addBodyLine("return " + marker + ";");
            model.addMethod(marked);

            Method mark = new Method("mark" + suffix + "Null");
            mark.addJavaDocLine("/**");
            mark.addJavaDocLine(" * 标记在选择性更新时将该字段置空。");
            mark.addJavaDocLine(" */");
            mark.setVisibility(JavaVisibility.PUBLIC);
            mark.addBodyLine("this." + property + " = null;");
            mark.addBodyLine("this." + marker + " = true;");
            model.addMethod(mark);

            Method clear = new Method("clear" + suffix + "Null");
            clear.addJavaDocLine("/**");
            clear.addJavaDocLine(" * 取消该字段的显式置空标记。");
            clear.addJavaDocLine(" */");
            clear.setVisibility(JavaVisibility.PUBLIC);
            clear.addBodyLine("this." + marker + " = false;");
            model.addMethod(clear);
        }
    }

    public static void requireModelGenerated(AbstractIntrospectedTable table) {
        if (ExplicitNullSupport.isEnabled(table)) {
            throw new IllegalStateException("表 " + table.getTableConfiguration().getTableName()
                    + "：插件禁止生成实体，无法装配显式置空标记");
        }
    }

    private static boolean inheritedMethodConflict(AbstractIntrospectedTable table, List<String> names) {
        String rootClass = JavaBeansUtil.getRootClass(table);
        if (rootClass == null || rootClass.isBlank()) {
            return false;
        }
        try {
            Class<?> type = ObjectFactory.externalClassForName(new FullyQualifiedJavaType(rootClass)
                    .getFullyQualifiedNameWithoutTypeParameters());
            while (type != null) {
                if (Arrays.stream(type.getDeclaredMethods())
                        .anyMatch(method -> !Modifier.isPrivate(method.getModifiers()) && names.contains(method.getName()))) {
                    return true;
                }
                type = type.getSuperclass();
            }
            return false;
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("表 " + table.getTableConfiguration().getTableName()
                    + "：无法检查显式置空标记的父类方法：" + rootClass, exception);
        }
    }
}
