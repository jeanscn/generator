package org.mybatis.generator.codegen.mybatis3;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.FullyQualifiedTable;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.api.dom.java.render.TopLevelClassRenderer;
import org.mybatis.generator.codegen.mybatis3.model.ExampleGenerator;
import org.mybatis.generator.config.ColumnOverride;
import org.mybatis.generator.config.ConditionOptionConfiguration;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.JavaControllerGeneratorConfiguration;
import org.mybatis.generator.config.JavaModelGeneratorConfiguration;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.QueryColumnConfiguration;
import org.mybatis.generator.config.TableConfiguration;
import org.mybatis.generator.config.VoGeneratorConfiguration;
import org.mybatis.generator.config.VoViewGeneratorConfiguration;
import org.mybatis.generator.internal.PluginAggregator;

import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URI;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 多值匹配 token 族生成验收：生成 Example 内存编译（含上游契约替身
 * {@code BoundCondition}，其 Kind 覆盖全部六种类型），并反射断言
 * {@code andBoundCondition(BoundCondition)} 的六种分派与分组 switch 的新类型。
 *
 * @author vgosoft-agent
 */
class ExampleTokenMatchGenerationTest {

    /**
     * 上游契约替身：与 vgosoft-web2 {@code BoundCondition} 冻结形状一致，
     * Kind 覆盖 VALUE/LITERAL_LIKE/TOKEN_LIKE/TOKEN_ANY/TOKEN_NONE/TOKEN_COUNT。
     * 本地仓已安装 jar 尚无新类型，替身随生成源码同批编译、子优先加载。
     */
    private static final String BOUND_CONDITION_SOURCE = """
            package com.vgosoft.web.utils;
            public record BoundCondition(Kind kind, String condition, Object value, String sqlServerValue) {
                public enum Kind { VALUE, LITERAL_LIKE, TOKEN_LIKE, TOKEN_ANY, TOKEN_NONE, TOKEN_COUNT }
            }
            """;

    @Test
    void shouldGenerateTokenFamilyOnlyForMultiValueGate() {
        String source = exampleSource(multiValueTable());
        assertThat(source).contains("tokenLikeValue", "tokenAnyValue", "tokenNoneValue",
                "tokenCountValue", "andBoundCondition(BoundCondition bound)");
        assertThat(source).doesNotContain("literalLikeValue", "andLiteralLike", "andTokenLike");
    }

    @Test
    void shouldKeepLiteralFamilyAndDispatchAllKindsForQueryConditions() {
        String source = exampleSource(queryTable(false));
        assertThat(source).contains("literalLikeValue", "tokenLikeValue", "tokenAnyValue",
                "andBoundCondition(BoundCondition bound)",
                "case LITERAL_LIKE -> addLikeCriterion");
    }

    @Test
    void shouldExtendGroupSwitchForTokenKinds() {
        String source = exampleSource(queryTable(true));
        assertThat(source).contains(
                "case TOKEN_LIKE, TOKEN_ANY, TOKEN_NONE, TOKEN_COUNT -> atoms.add(new Criterion(bound));");
    }

    @Test
    void shouldNotGenerateTokenMembersWhenGateNotSatisfied() {
        String source = exampleSource(tableWithoutGate());
        assertThat(source).doesNotContain("tokenAnyValue", "tokenNoneValue", "tokenCountValue",
                "tokenLikeValue", "literalLikeValue", "BoundCondition");
    }

    @Test
    void shouldCompileAndDispatchSixKinds() throws Exception {
        ClassLoader loader = compile(exampleSource(queryTable(true)));
        Object criteria = createCriteria(loader);
        Class<?> boundClass = loader.loadClass("com.vgosoft.web.utils.BoundCondition");
        Method dispatch = criteria.getClass().getMethod("andBoundCondition", boundClass);
        java.lang.reflect.Constructor<?> ctor = boundClass.getDeclaredConstructor(
                loader.loadClass("com.vgosoft.web.utils.BoundCondition$Kind"),
                String.class, Object.class, String.class);

        for (String kindName : new String[]{"VALUE", "LITERAL_LIKE", "TOKEN_LIKE",
                "TOKEN_ANY", "TOKEN_NONE", "TOKEN_COUNT"}) {
            Object kind = enumConstant(loader, kindName);
            Object bound = ctor.newInstance(kind, "t.tags_",
                    kindName.equals("VALUE") ? 7 : List.of("p1"), null);
            dispatch.invoke(criteria, bound);
        }
        List<?> criteria1 = (List<?>) criteria.getClass().getMethod("getCriteria").invoke(criteria);
        assertThat(criteria1).hasSize(6);
        assertThat(flag(criteria1.get(0), "isSingleValue")).isTrue();
        assertThat(flag(criteria1.get(1), "isLiteralLikeValue")).isTrue();
        assertThat(flag(criteria1.get(2), "isTokenLikeValue")).isTrue();
        assertThat(flag(criteria1.get(3), "isTokenAnyValue")).isTrue();
        assertThat(flag(criteria1.get(4), "isTokenNoneValue")).isTrue();
        assertThat(flag(criteria1.get(5), "isTokenCountValue")).isTrue();
    }

    @Test
    void shouldDispatchTokenKindsUnderMultiValueOnlyGate() throws Exception {
        ClassLoader loader = compile(exampleSource(multiValueTable()));
        Object criteria = createCriteria(loader);
        Class<?> boundClass = loader.loadClass("com.vgosoft.web.utils.BoundCondition");
        Method dispatch = criteria.getClass().getMethod("andBoundCondition", boundClass);
        java.lang.reflect.Constructor<?> ctor = boundClass.getDeclaredConstructor(
                loader.loadClass("com.vgosoft.web.utils.BoundCondition$Kind"),
                String.class, Object.class, String.class);

        dispatch.invoke(criteria, ctor.newInstance(enumConstant(loader, "TOKEN_ANY"),
                "t.tags_", List.of("p"), null));
        dispatch.invoke(criteria, ctor.newInstance(enumConstant(loader, "TOKEN_COUNT"),
                "t.tags_", 2, null));
        List<?> criteria1 = (List<?>) criteria.getClass().getMethod("getCriteria").invoke(criteria);
        assertThat(flag(criteria1.get(0), "isTokenAnyValue")).isTrue();
        assertThat(flag(criteria1.get(1), "isTokenCountValue")).isTrue();

        // 字面 LIKE 在无组合条件门控下无构造路径：经统一入口显式失败而非静默吞掉
        Object literal = ctor.newInstance(enumConstant(loader, "LITERAL_LIKE"), "t.tags_", "p", "p");
        assertThatThrownBy(() -> dispatch.invoke(criteria, literal))
                .isInstanceOf(InvocationTargetException.class)
                .cause().isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("LITERAL_LIKE");
    }

    @Test
    void shouldAssembleTokenAtomInsideGroup() throws Exception {
        ClassLoader loader = compile(exampleSource(queryTable(true)));
        Object criteria = createCriteria(loader);
        Class<?> boundClass = loader.loadClass("com.vgosoft.web.utils.BoundCondition");
        java.lang.reflect.Constructor<?> ctor = boundClass.getDeclaredConstructor(
                loader.loadClass("com.vgosoft.web.utils.BoundCondition$Kind"),
                String.class, Object.class, String.class);
        Object bound = ctor.newInstance(enumConstant(loader, "TOKEN_ANY"),
                "t.tags_", List.of("p"), null);
        Method group = criteria.getClass().getMethod("andBoundConditionGroup", List.class);
        group.invoke(criteria, List.of(List.of(bound)));

        List<?> criteria1 = (List<?>) criteria.getClass().getMethod("getCriteria").invoke(criteria);
        assertThat(criteria1).hasSize(1);
        List<?> orGroups = (List<?>) criteria1.get(0).getClass().getMethod("getOrGroups")
                .invoke(criteria1.get(0));
        Object atom = ((List<?>) orGroups.get(0)).get(0);
        assertThat(flag(atom, "isTokenAnyValue")).isTrue();
    }

    // ===== 生成与编译 =====

    private String exampleSource(IntrospectedTableMyBatis3Impl table) {
        ExampleGenerator generator = new ExampleGenerator("src");
        generator.setContext(table.getContext());
        generator.setIntrospectedTable(table);
        generator.setProgressCallback(new SilentProgress());
        generator.setWarnings(new ArrayList<>());
        TopLevelClass topLevel = (TopLevelClass) generator.getCompilationUnits().get(0);
        return new TopLevelClassRenderer().render(topLevel);
    }

    private ClassLoader compile(String generatedSource) throws Exception {
        Map<String, String> sources = Map.of(
                "sample.pojo.RecordExample", generatedSource,
                "com.vgosoft.web.utils.BoundCondition", BOUND_CONDITION_SOURCE);
        var compiler = ToolProvider.getSystemJavaCompiler();
        assertThat(compiler).as("必须使用完整 JDK 验证生成代码").isNotNull();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        Map<String, ByteArrayOutputStream> bytes = new HashMap<>();
        try (var manager = new ForwardingJavaFileManager<StandardJavaFileManager>(
                compiler.getStandardFileManager(diagnostics, null, null)) {
            @Override
            public JavaFileObject getJavaFileForOutput(Location location, String name,
                                                       JavaFileObject.Kind kind, FileObject sibling) {
                var output = new ByteArrayOutputStream();
                bytes.put(name, output);
                return new SimpleJavaFileObject(
                        URI.create("memory:///" + name.replace('.', '/') + kind.extension), kind) {
                    @Override
                    public OutputStream openOutputStream() {
                        return output;
                    }
                };
            }
        }) {
            List<JavaFileObject> files = new ArrayList<>();
            sources.forEach((name, source) -> files.add(new SimpleJavaFileObject(
                    URI.create("string:///" + name.replace('.', '/') + JavaFileObject.Kind.SOURCE.extension),
                    JavaFileObject.Kind.SOURCE) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return source;
                }
            }));
            assertThat(compiler.getTask(null, manager, diagnostics,
                    List.of("-proc:none", "-classpath", System.getProperty("java.class.path")),
                    null, files).call())
                    .withFailMessage("生成代码编译失败：%s", diagnostics.getDiagnostics()).isTrue();
        }
        // 契约替身须先于父加载器中的滞后 jar 生效：编译产物中的类优先返回；
        // record 嵌套类经解析已定义时直接复用，避免重复定义 LinkageError
        return new ClassLoader(getClass().getClassLoader()) {
            @Override
            public Class<?> loadClass(String name) throws ClassNotFoundException {
                if (bytes.containsKey(name)) {
                    Class<?> loaded = findLoadedClass(name);
                    return loaded != null ? loaded : findClass(name);
                }
                return super.loadClass(name);
            }

            @Override
            protected Class<?> findClass(String name) throws ClassNotFoundException {
                var output = bytes.get(name);
                if (output == null) {
                    return super.findClass(name);
                }
                var content = output.toByteArray();
                return defineClass(name, content, 0, content.length);
            }
        };
    }

    private Object createCriteria(ClassLoader loader) throws Exception {
        Object example = loader.loadClass("sample.pojo.RecordExample").getDeclaredConstructor().newInstance();
        return example.getClass().getMethod("createCriteria").invoke(example);
    }

    private Object enumConstant(ClassLoader loader, String name) throws Exception {
        @SuppressWarnings({"unchecked", "rawtypes"})
        Class<? extends Enum> kindClass = (Class<? extends Enum>)
                loader.loadClass("com.vgosoft.web.utils.BoundCondition$Kind");
        return Enum.valueOf(kindClass, name);
    }

    private boolean flag(Object criterion, String getter) throws Exception {
        return (boolean) criterion.getClass().getMethod(getter).invoke(criterion);
    }

    // ===== 夹具 =====

    private Context context() {
        Context context = new Context(ModelType.CONDITIONAL);
        try {
            var plugins = Context.class.getDeclaredField("pluginAggregator");
            plugins.setAccessible(true);
            plugins.set(context, new PluginAggregator());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return context;
    }

    /**
     * 多值列门控夹具：columnOverride.multiValue + 字符列，无组合条件。
     */
    private IntrospectedTableMyBatis3Impl multiValueTable() {
        Context context = context();
        TableConfiguration tc = baseTableConfiguration(context);
        ColumnOverride override = new ColumnOverride("tags_");
        override.setMultiValue(true);
        tc.addColumnOverride(override);
        IntrospectedTableMyBatis3Impl table = baseTable(context, tc);
        tc.updateMultiValueColumns(table);
        return table;
    }

    /**
     * 组合条件门控夹具：paramType 组合条件，可选附加选项分组。
     */
    private IntrospectedTableMyBatis3Impl queryTable(boolean options) {
        Context context = context();
        TableConfiguration tc = baseTableConfiguration(context);
        VoGeneratorConfiguration vo = new VoGeneratorConfiguration(context, tc);
        VoViewGeneratorConfiguration view = new VoViewGeneratorConfiguration(context, tc);
        view.getQueryColumns().add("tags_condition");
        QueryColumnConfiguration condition = new QueryColumnConfiguration(tc);
        condition.setQueryType("condition");
        condition.setKey("tags_condition");
        if (options) {
            ConditionOptionConfiguration clear = new ConditionOptionConfiguration();
            clear.setValue("all");
            clear.setClear(true);
            ConditionOptionConfiguration done = new ConditionOptionConfiguration();
            done.setValue("done");
            condition.getConditionOptionConfigurations().add(clear);
            condition.getConditionOptionConfigurations().add(done);
        }
        view.addQueryColumnConfigurations(condition);
        vo.setVoViewConfiguration(view);
        tc.setVoGeneratorConfiguration(vo);
        IntrospectedTableMyBatis3Impl table = baseTable(context, tc);
        tc.updateMultiValueColumns(table);
        return table;
    }

    /**
     * 门控不成立夹具：无组合条件、无多值列；Controller 关闭时字符列不构成条件。
     */
    private IntrospectedTableMyBatis3Impl tableWithoutGate() {
        Context context = context();
        TableConfiguration tc = baseTableConfiguration(context);
        IntrospectedTableMyBatis3Impl table = baseTable(context, tc);
        tc.updateMultiValueColumns(table);
        return table;
    }

    private TableConfiguration baseTableConfiguration(Context context) {
        JavaModelGeneratorConfiguration model = new JavaModelGeneratorConfiguration(context);
        model.setTargetPackage("sample.pojo");
        model.setTargetProject("target/test-project");
        model.setGenerate(true);
        context.setJavaModelGeneratorConfiguration(model);
        TableConfiguration tc = new TableConfiguration(context, new ArrayList<>());
        tc.setTableName("record_");
        tc.setDomainObjectName("Record");
        tc.setJavaModelGeneratorConfiguration(model);
        return tc;
    }

    private IntrospectedTableMyBatis3Impl baseTable(Context context, TableConfiguration tc) {
        IntrospectedTableMyBatis3Impl table = new IntrospectedTableMyBatis3Impl();
        table.setContext(context);
        table.setTableConfiguration(tc);
        table.setFullyQualifiedTable(new FullyQualifiedTable(null, null, "record_", "Record", null,
                false, null, null, null, false, null, context));
        table.setExampleWhereClauseId("Example_Where_Clause");
        table.setMyBatis3UpdateByExampleWhereClauseId("Update_By_Example_Where_Clause");
        table.addColumn(characterColumn(context));
        table.initialize();
        return table;
    }

    private IntrospectedColumn characterColumn(Context context) {
        IntrospectedColumn column = new IntrospectedColumn();
        column.setContext(context);
        column.setActualColumnName("tags_");
        column.setJavaProperty("tags");
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());
        column.setJdbcTypeName("VARCHAR");
        column.setJdbcType(Types.VARCHAR);
        return column;
    }

    /**
     * 静默进度回调。
     */
    private static final class SilentProgress implements org.mybatis.generator.api.ProgressCallback {
    }
}
