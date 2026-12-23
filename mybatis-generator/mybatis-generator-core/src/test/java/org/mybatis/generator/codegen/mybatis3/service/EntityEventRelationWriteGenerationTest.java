package org.mybatis.generator.codegen.mybatis3.service;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.vgosoft.core.adapter.ServiceResult;
import com.vgosoft.core.constant.enums.core.ActionCateEnum;
import com.vgosoft.core.constant.enums.core.EntityEventEnum;
import com.vgosoft.core.constant.enums.core.ServiceCodeEnum;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.DefaultJavaFormatter;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.codegen.mybatis3.service.elements.UpdateByPrimaryKeyElement;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.JavaModelGeneratorConfiguration;
import org.mybatis.generator.config.JavaServiceImplGeneratorConfiguration;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.RelationGeneratorConfiguration;
import org.mybatis.generator.config.TableConfiguration;
import org.mybatis.generator.custom.enums.RelationTypeEnum;
import org.mybatis.generator.internal.rules.ConditionalModelRules;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.net.URI;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证关联更新装配事件后仍使用原父类路径，且父类返回失败时回滚关联写入。
 *
 * @author vgosoft-agent
 */
public class EntityEventRelationWriteGenerationTest {
    @TempDir
    static Path classes;
    private static Class<?> generated;
    private Harness target;
    private Operations service;
    private JdbcTemplate jdbc;

    @BeforeAll
    static void compileGeneratedMethods() throws Exception {
        var type = StaticJavaParser.parse(generateRelationMethods(true))
                .getClassByName("AbstractSampleImpl").orElseThrow();
        List<MethodDeclaration> methods = List.of("updateByPrimaryKey", "updateByPrimaryKeySelective").stream()
                .map(name -> type.getMethodsByName(name).get(0)).toList();
        methods.forEach(method -> method.getAnnotations()
                .removeIf(annotation -> !annotation.getNameAsString().equals("Transactional")));
        String source = """
                package generated;
                import org.springframework.transaction.annotation.*;
                import org.springframework.transaction.interceptor.TransactionAspectSupport;
                import com.vgosoft.core.adapter.ServiceResult;
                import com.vgosoft.core.constant.enums.core.*;
                import org.springframework.jdbc.core.JdbcTemplate;
                import org.mybatis.generator.codegen.mybatis3.service.EntityEventRelationWriteGenerationTest.*;
                public class GeneratedRelationHarness extends Harness {
                    public GeneratedRelationHarness(JdbcTemplate jdbc) { super(jdbc); }
                    %s
                }
                """.formatted(String.join("\n", methods.stream().map(MethodDeclaration::toString).toList()));
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        JavaFileObject file = new SimpleJavaFileObject(URI.create("string:///generated/GeneratedRelationHarness.java"),
                JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };
        var compiler = ToolProvider.getSystemJavaCompiler();
        assertThat(compiler).as("必须使用完整 JDK").isNotNull();
        assertThat(compiler.getTask(null, null, diagnostics,
                List.of("-proc:none", "-classpath", System.getProperty("java.class.path"), "-d", classes.toString()),
                null, List.of(file)).call())
                .withFailMessage("生成方法编译失败：%s%n%s", diagnostics.getDiagnostics(), source).isTrue();
        var loader = new URLClassLoader(new java.net.URL[]{classes.toUri().toURL()},
                EntityEventRelationWriteGenerationTest.class.getClassLoader());
        generated = loader.loadClass("generated.GeneratedRelationHarness");
    }

    private static String generateRelationMethods(boolean events) {
        Context context = new Context(ModelType.CONDITIONAL);
        JavaModelGeneratorConfiguration model = new JavaModelGeneratorConfiguration();
        model.setTargetPackage("sample.entity");
        context.setJavaModelGeneratorConfiguration(model);
        TableConfiguration table = new TableConfiguration(context, new ArrayList<>());
        table.setTableName("sample");
        table.setDomainObjectName("Sample");
        table.setJavaModelGeneratorConfiguration(model);
        JavaServiceImplGeneratorConfiguration configuration = new JavaServiceImplGeneratorConfiguration(context);
        if (events) {
            configuration.getEntityEvent().addAll(List.of("PRE_UPDATE", "UPDATED"));
        }
        table.setJavaServiceImplGeneratorConfiguration(configuration);
        context.addTableConfiguration(table);
        RelationGeneratorConfiguration relation = new RelationGeneratorConfiguration();
        relation.setColumn("id_");
        relation.setPropertyName("details");
        relation.setType(RelationTypeEnum.association);
        relation.setEnableUpdate(true);
        table.addRelationGeneratorConfiguration(relation);
        IntrospectedTableMyBatis3Impl introspected = new IntrospectedTableMyBatis3Impl();
        introspected.setContext(context);
        introspected.setTableConfiguration(table);
        introspected.setBaseRecordType("sample.entity.Sample");
        introspected.setExampleType("sample.entity.SampleExample");
        introspected.setUpdateByPrimaryKeyStatementId("updateByPrimaryKey");
        introspected.setUpdateByPrimaryKeySelectiveStatementId("updateByPrimaryKeySelective");
        IntrospectedColumn id = new IntrospectedColumn();
        id.setActualColumnName("id_");
        id.setJavaProperty("id");
        id.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());
        introspected.getPrimaryKeyColumns().add(id);
        introspected.setRules(new ConditionalModelRules(introspected));
        JavaServiceImplGenerator generator = new JavaServiceImplGenerator(".");
        generator.setContext(context);
        generator.setIntrospectedTable(introspected);
        TopLevelClass output = new TopLevelClass("sample.codegen.AbstractSampleImpl");
        generator.initializeAndExecuteGenerator(new UpdateByPrimaryKeyElement(), output);
        return new DefaultJavaFormatter().getFormattedContent(output);
    }

    @BeforeEach
    void createService() throws Exception {
        var dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table relation_record (id varchar(32) primary key)");
        target = (Harness) generated.getConstructor(JdbcTemplate.class).newInstance(jdbc);
        var proxy = new ProxyFactory(target);
        proxy.addInterface(Operations.class);
        proxy.addAdvice(new TransactionInterceptor(new DataSourceTransactionManager(dataSource),
                new AnnotationTransactionAttributeSource()));
        service = (Operations) proxy.getProxy();
    }

    /** 两种关联更新在成功和零行时保留父类结果并依次发布事件。 */
    @Test
    void relationUpdatesPreserveParentSuccessAndEventOrder() {
        for (boolean selective : List.of(false, true)) {
            target.calls.clear();
            target.rows = selective ? 0 : 1;
            Sample record = new Sample(selective ? "selective" : "full");
            ServiceResult<Sample> result = selective
                    ? service.updateByPrimaryKeySelective(record) : service.updateByPrimaryKey(record);
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getResult()).isSameAs(record);
            assertThat(result.getAffectedRows()).isEqualTo(target.rows);
            assertThat(target.calls).containsExactly("relation", "PRE_UPDATE",
                    selective ? "updateByPrimaryKeySelective" : "updateByPrimaryKey", "UPDATED");
            assertThat(jdbc.queryForObject("select count(*) from relation_record where id = ?",
                    Integer.class, record.id)).isEqualTo(1);
        }
    }

    /** 父类返回失败时保留既有 WARN 映射，不发送后置事件并回滚先前的关联写入。 */
    @Test
    void relationUpdatesRollbackWhenParentReturnsFailure() {
        target.failParent = true;
        for (boolean selective : List.of(false, true)) {
            target.calls.clear();
            Sample record = new Sample(selective ? "selective" : "full");
            ServiceResult<Sample> result = selective
                    ? service.updateByPrimaryKeySelective(record) : service.updateByPrimaryKey(record);
            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getCode()).isEqualTo(ServiceCodeEnum.WARN);
            assertThat(result.getMessage()).contains("模拟父类异常");
            assertThat(target.calls).containsExactly("relation", "PRE_UPDATE",
                    selective ? "updateByPrimaryKeySelective" : "updateByPrimaryKey");
            assertThat(jdbc.queryForObject("select count(*) from relation_record where id = ?",
                    Integer.class, record.id)).isZero();
        }
    }

    /** 事件监听器失败必须向调用方传播，事务回滚已执行的关联写入。 */
    @Test
    void relationUpdatesRollbackWhenListenerFails() {
        for (EntityEventEnum event : List.of(EntityEventEnum.PRE_UPDATE, EntityEventEnum.UPDATED)) {
            target.calls.clear();
            target.failEvent = event;
            Sample record = new Sample(event.name());
            assertThatThrownBy(() -> service.updateByPrimaryKeySelective(record)).hasMessage("模拟事件异常");
            assertThat(jdbc.queryForObject("select count(*) from relation_record where id = ?",
                    Integer.class, record.id)).isZero();
        }
    }

    /** 未开启事件时，关联更新继续调用父类并保留原有失败结果映射。 */
    @Test
    void noEventKeepsOriginalRelationUpdatePath() {
        var type = StaticJavaParser.parse(generateRelationMethods(false))
                .getClassByName("AbstractSampleImpl").orElseThrow();
        for (String name : List.of("updateByPrimaryKey", "updateByPrimaryKeySelective")) {
            String method = type.getMethodsByName(name).get(0).toString();
            assertThat(method).contains("super." + name, "ServiceResult.failure(ServiceCodeEnum.WARN, result.getMessage())")
                    .doesNotContain("publisher.publishEvent", "if (!result.isSuccess())");
        }
    }

    /**
     * 关联更新的实体替身。
     *
     * @author vgosoft-agent
     */
    public static class Sample {
        final String id;
        Sample(String id) { this.id = id; }
        public String getDetails() { return id; }
    }

    /**
     * 供事务代理调用的关联更新入口。
     *
     * @author vgosoft-agent
     */
    public interface Operations {
        ServiceResult<Sample> updateByPrimaryKey(Sample record);
        ServiceResult<Sample> updateByPrimaryKeySelective(Sample record);
    }

    /**
     * 用 H2 关联写入及父类结果替身验证事务边界。
     *
     * @author vgosoft-agent
     */
    public static class Harness implements Operations {
        final JdbcTemplate jdbc;
        final List<String> calls = new ArrayList<>();
        protected final Publisher publisher = new Publisher();
        boolean failParent;
        int rows;
        EntityEventEnum failEvent;

        public Harness(JdbcTemplate jdbc) { this.jdbc = jdbc; }
        protected ServiceResult<String> detailsInsertUpdateBatch(Sample record, String details, ActionCateEnum action) {
            calls.add("relation");
            jdbc.update("insert into relation_record values (?)", details);
            return ServiceResult.success(details);
        }
        @Override public ServiceResult<Sample> updateByPrimaryKey(Sample record) {
            return update("updateByPrimaryKey", record);
        }
        @Override public ServiceResult<Sample> updateByPrimaryKeySelective(Sample record) {
            return update("updateByPrimaryKeySelective", record);
        }
        private ServiceResult<Sample> update(String method, Sample record) {
            calls.add(method);
            return failParent
                    ? ServiceResult.failure(ServiceCodeEnum.RUNTIME_ERROR, new IllegalStateException("模拟父类异常"))
                    : ServiceResult.success(record, rows);
        }

        /**
         * 同步事件替身，可模拟监听器失败。
         *
         * @author vgosoft-agent
         */
        public class Publisher {
            public void publishEvent(Sample record, EntityEventEnum event) {
                calls.add(event.name());
                if (event == failEvent) {
                    throw new IllegalStateException("模拟事件异常");
                }
            }
        }
    }
}
