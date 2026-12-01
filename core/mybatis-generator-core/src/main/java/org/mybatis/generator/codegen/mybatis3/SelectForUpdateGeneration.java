package org.mybatis.generator.codegen.mybatis3;

import com.vgosoft.core.db.query.DatabaseType;
import org.mybatis.generator.api.AbstractIntrospectedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.*;
import org.mybatis.generator.codegen.mybatis3.MyBatis3FormattingUtilities;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.mybatis.generator.custom.ConstantsUtil.SERVICE_RESULT;

/**
 * 独立锁定查询的配置预检、方法签名和运行时门禁生成。
 *
 * @author vgosoft
 */
public final class SelectForUpdateGeneration {
    private SelectForUpdateGeneration() {
    }

    /** 返回是否启用锁定查询。 */
    public static boolean enabled(AbstractIntrospectedTable table) {
        return table.getTableConfiguration().isSelectForUpdateEnabled();
    }

    /** 返回按主键锁定方法是否可生成。 */
    public static boolean primaryKey(AbstractIntrospectedTable table) {
        return enabled(table) && table.getRules().generateSelectByPrimaryKey();
    }

    /** 返回按例锁定方法是否可生成。 */
    public static boolean example(AbstractIntrospectedTable table) {
        return enabled(table) && (table.getRules().generateSelectByExampleWithoutBlobs()
                || table.getRules().generateSelectByExampleWithBlobs());
    }

    /**
     * 判定已核对的锁语法分组，未知方言显式拒绝，不借用受管关系的前置写锁。
     *
     * @param database 目标方言
     * @return 是否使用 SQL Server 表锁提示
     */
    public static boolean sqlServer(DatabaseType database) {
        return switch (database) {
            case MYSQL, MARIADB, POSTGRE_SQL, ORACLE, H2 -> false;
            case SQL_SERVER, SQL_SERVER2005 -> true;
            default -> throw new IllegalArgumentException("enableSelectForUpdate 不支持方言 " + database
                    + "：通用锁定查询尚未验证，不能提供等价兜底");
        };
    }

    /**
     * 在输出任一生成物之前校验完整配置和全部方言。
     *
     * @param table 已内省的表
     */
    public static void validate(AbstractIntrospectedTable table) {
        if (!enabled(table)) {
            return;
        }
        var tc = table.getTableConfiguration();
        if (!"MyBatis3".equals(table.getContext().getTargetRuntime())
                || !(table instanceof IntrospectedTableMyBatis3Impl)
                || tc.getJavaClientGeneratorConfiguration() == null
                || table.getContext().getJavaClientGeneratorConfiguration() == null
                || !"XMLMAPPER".equalsIgnoreCase(table.getContext().getJavaClientGeneratorConfiguration().getConfigurationType())
                || !tc.getJavaClientGeneratorConfiguration().isGenerate()
                || tc.getSqlMapGeneratorConfiguration() == null || !tc.getSqlMapGeneratorConfiguration().isGenerate()
                || tc.getJavaModelGeneratorConfiguration() == null || !tc.getJavaModelGeneratorConfiguration().isGenerate()
                || tc.getJavaServiceGeneratorConfiguration() == null || !tc.getJavaServiceGeneratorConfiguration().isGenerate()
                || tc.getJavaServiceImplGeneratorConfiguration() == null || !tc.getJavaServiceImplGeneratorConfiguration().isGenerate()
                || "true".equalsIgnoreCase(tc.getProperty("modelOnly"))
                || table.isImmutable()) {
            throw failure(table, "要求 MyBatis3/XMLMAPPER、可变模型以及 Mapper/XML/Service 接口和实现同时生成");
        }
        if (tc.isSelectByPrimaryKeyStatementEnabled() && !primaryKey(table)) {
            throw failure(table, "enableSelectByPrimaryKey 已开启但模型没有可查询主键");
        }
        if (tc.isSelectByExampleStatementEnabled()
                && (!example(table) || !table.getRules().generateExampleClass())) {
            throw failure(table, "enableSelectByExample 已开启但模型不支持 Example");
        }
        if (!primaryKey(table) && !example(table)) {
            throw failure(table, "普通查询开关均关闭，没有可生成的锁定方法");
        }
        if (tc.getAdditionalDbTypes().isEmpty()) {
            throw failure(table, "additionalDbTypes 为空，无法可靠预检锁语法");
        }
        for (DatabaseType database : tc.getAdditionalDbTypes()) {
            try {
                sqlServer(database);
            } catch (IllegalArgumentException exception) {
                throw failure(table, exception.getMessage());
            }
        }
    }

    private static IllegalArgumentException failure(AbstractIntrospectedTable table, String reason) {
        return new IllegalArgumentException("表 " + table.getTableConfiguration().getTableName()
                + " enableSelectForUpdate：" + reason);
    }

    /** 返回生成 Mapper 的全限定名，供 XML 静态门禁和 Service 共用。 */
    public static String mapperType(AbstractIntrospectedTable table) {
        return table.getTableConfiguration().getJavaClientGeneratorConfiguration().getTargetPackageGen()
                + ".Gen" + table.getTableConfiguration().getDomainObjectName() + "Mapper";
    }

    private static FullyQualifiedJavaType recordType(AbstractIntrospectedTable table) {
        return new FullyQualifiedJavaType(table.getRules().generateRecordWithBlobsClass()
                ? table.getRecordWithBlobsType() : table.getRules().generateBaseRecordClass()
                ? table.getBaseRecordType() : table.getPrimaryKeyType());
    }

    /**
     * 创建与模型能力一致的锁定方法；主键类或复合主键不退化为单列主键。
     *
     * @param table 表信息
     * @param unit 接口或实现
     * @param byExample 是否按例查询
     * @param service 是否生成 ServiceResult 包装
     * @param abstractMethod 是否为抽象方法
     * @return 带中文契约注释的方法
     */
    public static Method method(AbstractIntrospectedTable table, CompilationUnit unit, boolean byExample,
                                boolean service, boolean abstractMethod) {
        Method method = new Method(byExample ? "selectByExampleForUpdate" : "selectByPrimaryKeyForUpdate");
        method.setVisibility(JavaVisibility.PUBLIC);
        method.setAbstract(abstractMethod);
        FullyQualifiedJavaType result = recordType(table);
        unit.addImportedType(result);
        if (byExample) {
            FullyQualifiedJavaType list = FullyQualifiedJavaType.getNewListInstance();
            list.addTypeArgument(result);
            result = list;
            unit.addImportedType(list);
            var type = new FullyQualifiedJavaType(table.getExampleType());
            unit.addImportedType(type);
            method.addParameter(new Parameter(type, "example"));
        } else if (table.getRules().generatePrimaryKeyClass()) {
            var type = new FullyQualifiedJavaType(table.getPrimaryKeyType());
            unit.addImportedType(type);
            method.addParameter(new Parameter(type, "key"));
        } else {
            for (IntrospectedColumn column : table.getPrimaryKeyColumns()) {
                Parameter parameter = new Parameter(column);
                if (!service && table.getPrimaryKeyColumns().size() > 1) {
                    unit.addImportedType(new FullyQualifiedJavaType("org.apache.ibatis.annotations.Param"));
                    parameter.addAnnotation("@Param(\"" + parameter.getName() + "\")");
                }
                unit.addImportedType(parameter.getType());
                method.addParameter(parameter);
            }
        }
        if (service) {
            FullyQualifiedJavaType wrapper = new FullyQualifiedJavaType(SERVICE_RESULT);
            wrapper.addTypeArgument(result);
            result = wrapper;
            unit.addImportedType(wrapper);
        }
        method.setReturnType(result);
        method.addJavaDocLine("/**");
        method.addJavaDocLine(byExample ? " * 根据明确条件锁定并查询记录，禁止全表、去重、动态排序和分页。"
                : " * 根据完整主键锁定并查询记录。");
        method.addJavaDocLine(" * 必须在非只读既有事务中调用；锁持有至事务结束，数据库异常直接向外传播。");
        method.addJavaDocLine(" * 不经过查询缓存；可见版本取决于数据库和事务隔离级别。");
        for (Parameter parameter : method.getParameters()) {
            method.addJavaDocLine(" * @param " + parameter.getName() + (byExample ? " 非空白名单查询条件" : " 完整主键值"));
        }
        method.addJavaDocLine(" * @return " + (service ? "锁定查询结果的服务包装" : "锁定查询的实体" + (byExample ? "列表" : "，不存在时为空")));
        method.addJavaDocLine(" * @throws IllegalStateException 未开启事务、只读事务或存在分页上下文");
        method.addJavaDocLine(" * @throws IllegalArgumentException 查询条件不符合锁定查询约束");
        method.addJavaDocLine(" */");
        return method;
    }

    /** 装配 Mapper 锁定签名和 XML/Service 共用的静态门禁。 */
    public static void addMapper(Interface unit, AbstractIntrospectedTable table) {
        if (!enabled(table)) {
            return;
        }
        validate(table);
        addMethods(unit, table, false);
        Method guard = new Method("requireSelectForUpdateTransaction");
        guard.setVisibility(JavaVisibility.PUBLIC);
        guard.setStatic(true);
        guard.setReturnType(FullyQualifiedJavaType.getBooleanPrimitiveInstance());
        guard.addJavaDocLine("/** 验证非只读既有事务及无分页上下文，禁止绕过 Service 的直接 Mapper 调用。 */");
        guard.addBodyLine("if (!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()");
        guard.addBodyLine("        || org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {");
        guard.addBodyLine("throw new IllegalStateException(\"锁定查询必须在非只读既有事务中执行\");");
        guard.addBodyLine("}");
        guard.addBodyLine("if (com.github.pagehelper.PageHelper.getLocalPage() != null) {");
        guard.addBodyLine("throw new IllegalStateException(\"锁定查询禁止 PageHelper 分页或排序上下文\");");
        guard.addBodyLine("}");
        guard.addBodyLine("return true;");
        unit.addMethod(guard);
        if (example(table)) {
            addExampleGuard(unit, table);
        }
    }

    /** 装配 Service 接口独立锁定方法。 */
    public static void addMethods(Interface unit, AbstractIntrospectedTable table, boolean service) {
        if (primaryKey(table)) {
            unit.addMethod(method(table, unit, false, service, true));
        }
        if (example(table)) {
            unit.addMethod(method(table, unit, true, service, true));
        }
    }

    /** 装配不带缓存注解且不吞数据库异常的强制既有事务实现。 */
    public static void addService(TopLevelClass unit, AbstractIntrospectedTable table) {
        if (!enabled(table)) {
            return;
        }
        validate(table);
        for (boolean byExample : List.of(false, true)) {
            if (byExample ? !example(table) : !primaryKey(table)) {
                continue;
            }
            Method method = method(table, unit, byExample, true, false);
            method.addAnnotation("@Override");
            method.addAnnotation("@org.springframework.transaction.annotation.Transactional("
                    + "propagation = org.springframework.transaction.annotation.Propagation.MANDATORY, rollbackFor = Exception.class)");
            method.addBodyLine(mapperType(table) + ".requireSelectForUpdateTransaction();");
            if (byExample) {
                method.addBodyLine(mapperType(table) + ".requireSelectForUpdateExample(example);");
            }
            String parameters = method.getParameters().stream().map(Parameter::getName).collect(Collectors.joining(", "));
            method.addBodyLine("return ServiceResult.success(mapper." + method.getName() + "(" + parameters + "));");
            unit.addMethod(method);
        }
    }

    private static void addExampleGuard(Interface unit, AbstractIntrospectedTable table) {
        var type = new FullyQualifiedJavaType(table.getExampleType());
        unit.addImportedType(type);
        Method guard = new Method("requireSelectForUpdateExample");
        guard.setVisibility(JavaVisibility.PUBLIC);
        guard.setStatic(true);
        guard.setReturnType(FullyQualifiedJavaType.getBooleanPrimitiveInstance());
        guard.addParameter(new Parameter(type, "example"));
        guard.addJavaDocLine("/** 校验非空条件及内省列操作符白名单，拒绝原始 SQL、去重和任意排序。 */");
        guard.addBodyLine("requireSelectForUpdateTransaction();");
        guard.addBodyLine("if (example == null || example.isDistinct() || example.getOrderByClause() != null");
        guard.addBodyLine("        || example.getOredCriteria() == null || example.getOredCriteria().isEmpty()) {");
        guard.addBodyLine("throw new IllegalArgumentException(\"锁定查询要求非空条件，禁止 DISTINCT 和动态排序\");");
        guard.addBodyLine("}");
        List<String> conditions = new ArrayList<>();
        for (IntrospectedColumn column : table.getNonBlobColumns()) {
            String name = MyBatis3FormattingUtilities.getAliasedActualColumnName(column);
            for (String operator : List.of("is null", "is not null", "=", "<>", ">", ">=", "<", "<=",
                    "like", "not like", "in", "not in", "between", "not between")) {
                conditions.add("\"" + (name + " " + operator).replace("\\", "\\\\").replace("\"", "\\\"") + "\"");
            }
        }
        guard.addBodyLine("java.util.Set<String> allowed = new java.util.HashSet<>(java.util.Arrays.asList("
                + String.join(", ", conditions) + "));");
        guard.addBodyLine("boolean valid = false;");
        guard.addBodyLine("for (" + type.getShortName() + ".Criteria criteria : example.getOredCriteria()) {");
        guard.addBodyLine("if (criteria == null) { throw new IllegalArgumentException(\"锁定查询条件组不能为空\"); }");
        guard.addBodyLine("if (!criteria.isValid()) { continue; }");
        guard.addBodyLine("for (" + type.getShortName() + ".Criterion criterion : criteria.getAllCriteria()) {");
        guard.addBodyLine("if (criterion == null || !allowed.contains(criterion.getCondition())) {");
        guard.addBodyLine("throw new IllegalArgumentException(\"锁定查询只允许内省列的标准条件，禁止原始 SQL\");");
        guard.addBodyLine("}");
        guard.addBodyLine("if (criterion.isListValue() && (!(criterion.getValue() instanceof java.util.List)");
        guard.addBodyLine("        || ((java.util.List<?>) criterion.getValue()).isEmpty())) {");
        guard.addBodyLine("throw new IllegalArgumentException(\"锁定查询的集合条件不能为空\");");
        guard.addBodyLine("}");
        guard.addBodyLine("valid = true;");
        guard.addBodyLine("}");
        guard.addBodyLine("}");
        guard.addBodyLine("if (!valid) { throw new IllegalArgumentException(\"锁定查询禁止无条件整表查询\"); }");
        guard.addBodyLine("return true;");
        unit.addMethod(guard);
    }
}
