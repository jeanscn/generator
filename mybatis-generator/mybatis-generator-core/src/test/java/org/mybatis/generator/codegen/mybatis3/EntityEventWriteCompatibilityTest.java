package org.mybatis.generator.codegen.mybatis3;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.vgosoft.core.adapter.ServiceResult;
import com.vgosoft.core.constant.enums.core.EntityEventEnum;
import com.vgosoft.core.constant.enums.core.ServiceCodeEnum;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mybatis.generator.api.MyBatisGenerator;
import org.mybatis.generator.config.xml.ConfigurationParser;
import org.mybatis.generator.internal.DefaultShellCallback;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.StringReader;
import java.net.URI;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证单实体写事件不改变原父类持久化结果，并检查事务内事件失败的回滚。
 *
 * @author vgosoft-agent
 */
public class EntityEventWriteCompatibilityTest {
    @TempDir
    static Path classes;
    private static Class<?> generated;
    private Harness target;
    private Operations service;
    private JdbcTemplate jdbc;

    @BeforeAll
    static void compileGeneratedMethods() throws Exception {
        var type = StaticJavaParser.parse(generateService(true, false))
                .getClassByName("AbstractSensitiveCategoryImpl").orElseThrow();
        List<MethodDeclaration> methods = List.of("insert", "insertSelective",
                        "updateByPrimaryKey", "updateByPrimaryKeySelective").stream()
                .map(name -> type.getMethodsByName(name).stream().findFirst().orElseThrow()).toList();
        methods.forEach(method -> method.getAnnotations()
                .removeIf(annotation -> !annotation.getNameAsString().equals("Transactional")));
        String source = """
                package generated;
                import org.springframework.transaction.annotation.*;
                import com.vgosoft.core.adapter.ServiceResult;
                import com.vgosoft.core.constant.enums.core.EntityEventEnum;
                import org.springframework.jdbc.core.JdbcTemplate;
                import org.mybatis.generator.codegen.mybatis3.EntityEventWriteCompatibilityTest.*;
                public class GeneratedWriteHarness extends Harness {
                    public GeneratedWriteHarness(JdbcTemplate jdbc) { super(jdbc); }
                    %s
                }
                """.formatted(String.join("\n", methods.stream().map(MethodDeclaration::toString).toList()));
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        JavaFileObject file = new SimpleJavaFileObject(URI.create("string:///generated/GeneratedWriteHarness.java"),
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
                EntityEventWriteCompatibilityTest.class.getClassLoader());
        generated = loader.loadClass("generated.GeneratedWriteHarness");
    }

    private static String generateService(boolean events, boolean cache) throws Exception {
        String xml = CasConsumerBaselineTest.consumerSnapshotTestXml();
        if (events) {
            xml = xml.replaceFirst("(<generateService generate=\"true\" noServiceAnnotation=\"false\" generateUnitTest=\"false\">)",
                    "$1<property name=\"entityEvent\" value=\"PRE_INSERT,INSERTED,PRE_UPDATE,UPDATED\"/>");
        }
        if (!cache) {
            xml = xml.replaceFirst("<generateCachePo generate=\"true\" valueColumn=\"name_\"/>",
                    "<generateCachePo generate=\"false\" valueColumn=\"name_\"/>");
        }
        var warnings = new ArrayList<String>();
        var parser = new ConfigurationParser(warnings);
        var configuration = parser.parseConfiguration(new StringReader(xml));
        parser.customConfig(configuration);
        var generator = new MyBatisGenerator(configuration, new DefaultShellCallback(true), warnings);
        generator.generate(null, null, null, false);
        return generator.getGeneratedJavaFiles().stream()
                .filter(file -> file.getFileName().equals("AbstractSensitiveCategoryImpl.java"))
                .findFirst().orElseThrow().getFormattedContent();
    }

    @BeforeEach
    void createService() throws Exception {
        var dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table sample_record (id varchar(32) primary key, value_ integer not null)");
        target = (Harness) generated.getConstructor(JdbcTemplate.class).newInstance(jdbc);
        var proxy = new ProxyFactory(target);
        proxy.addInterface(Operations.class);
        proxy.addAdvice(new TransactionInterceptor(new DataSourceTransactionManager(dataSource),
                new AnnotationTransactionAttributeSource()));
        service = (Operations) proxy.getProxy();
    }

    /** 新增成功和零行均沿用父类成功结果，仅有实际插入时发布后置事件。 */
    @Test
    void insertAndSelectiveInsertPreserveSuccessAndZeroRows() {
        for (String method : List.of("insert", "insertSelective")) {
            target.calls.clear();
            SensitiveCategory record = new SensitiveCategory(method);
            ServiceResult<SensitiveCategory> inserted = invoke(method, record);
            assertThat(inserted.isSuccess()).isTrue();
            assertThat(inserted.getResult()).isSameAs(record);
            assertThat(inserted.getAffectedRows()).isEqualTo(1);
            assertThat(target.calls).containsExactly("PRE_INSERT", method, "INSERTED");
            target.calls.clear();
            target.zeroRows = true;
            ServiceResult<SensitiveCategory> zero = invoke(method, new SensitiveCategory(method + "-zero"));
            assertThat(zero.isSuccess()).isTrue();
            assertThat(zero.getAffectedRows()).isZero();
            assertThat(target.calls).containsExactly("PRE_INSERT", method);
            target.zeroRows = false;
        }
    }

    /** 两种主键更新的零行仍为成功，前后事件依次执行。 */
    @Test
    void updatesPreserveSuccessAndZeroRows() {
        for (String method : List.of("updateByPrimaryKey", "updateByPrimaryKeySelective")) {
            jdbc.update("insert into sample_record values (?, 0)", method);
            target.calls.clear();
            ServiceResult<SensitiveCategory> updated = invoke(method, new SensitiveCategory(method));
            assertThat(updated.isSuccess()).isTrue();
            assertThat(updated.getAffectedRows()).isEqualTo(1);
            assertThat(target.calls).containsExactly("PRE_UPDATE", method, "UPDATED");
            target.calls.clear();
            ServiceResult<SensitiveCategory> missing = invoke(method, new SensitiveCategory(method + "-missing"));
            assertThat(missing.isSuccess()).isTrue();
            assertThat(missing.getAffectedRows()).isZero();
            assertThat(target.calls).containsExactly("PRE_UPDATE", method, "UPDATED");
        }
    }

    /** 模拟 Mapper 抛错时，四种方法保留父类的失败码和原始异常，不发布后置事件。 */
    @Test
    void mapperFailuresRetainParentResultAndCause() {
        for (String method : List.of("insert", "insertSelective", "updateByPrimaryKey", "updateByPrimaryKeySelective")) {
            target.calls.clear();
            target.mapperFailure = new IllegalStateException("模拟持久化异常");
            ServiceResult<SensitiveCategory> result = invoke(method, new SensitiveCategory(method));
            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getCode()).isEqualTo(ServiceCodeEnum.RUNTIME_ERROR);
            assertThat(result.getException()).isSameAs(target.mapperFailure);
            assertThat(target.calls).containsExactly(method.startsWith("insert") ? "PRE_INSERT" : "PRE_UPDATE", method);
        }
    }

    /** 前置监听器异常显式传播且不调用父类，事务方法的后置异常回滚已执行的写入。 */
    @Test
    void listenerFailuresPropagateAndTransactionalWritesRollBack() {
        target.failEvent = EntityEventEnum.PRE_INSERT;
        assertThatThrownBy(() -> service.insert(new SensitiveCategory("pre"))).hasMessage("模拟事件异常");
        assertThat(target.calls).containsExactly("PRE_INSERT");
        target.calls.clear();
        target.failEvent = EntityEventEnum.INSERTED;
        assertThatThrownBy(() -> service.insertSelective(new SensitiveCategory("post"))).hasMessage("模拟事件异常");
        assertThat(jdbc.queryForObject("select count(*) from sample_record where id = 'post'", Integer.class)).isZero();
        jdbc.update("insert into sample_record values ('update', 0)");
        target.failEvent = EntityEventEnum.UPDATED;
        assertThatThrownBy(() -> service.updateByPrimaryKeySelective(new SensitiveCategory("update")))
                .hasMessage("模拟事件异常");
        assertThat(jdbc.queryForObject("select value_ from sample_record where id = 'update'", Integer.class)).isZero();
    }

    /** 缓存配置原本就需要生成写方法，开启事件不能移除其既有处理。 */
    @Test
    void existingCachePathsRemainGenerated() throws Exception {
        var cached = StaticJavaParser.parse(generateService(true, true))
                .getClassByName("AbstractSensitiveCategoryImpl").orElseThrow();
        for (String name : List.of("insert", "insertSelective", "updateByPrimaryKey", "updateByPrimaryKeySelective")) {
            String method = cached.getMethodsByName(name).get(0).toString();
            assertThat(method).contains("@CacheEvict", "mapper.", "VgoException");
        }
    }

    /** 未配置事件时，纯基础写入继续继承父类；已有缓存路径仍保留原 Mapper 调用。 */
    @Test
    void noEventKeepsExistingGenerationPaths() throws Exception {
        var plain = StaticJavaParser.parse(generateService(false, false))
                .getClassByName("AbstractSensitiveCategoryImpl").orElseThrow();
        var cached = StaticJavaParser.parse(generateService(false, true))
                .getClassByName("AbstractSensitiveCategoryImpl").orElseThrow();
        for (String name : List.of("insert", "insertSelective", "updateByPrimaryKey", "updateByPrimaryKeySelective")) {
            assertThat(plain.getMethodsByName(name)).isEmpty();
            assertThat(cached.getMethodsByName(name).get(0).toString())
                    .contains("mapper.", "VgoException").doesNotContain("publisher.publishEvent");
        }
    }

    private ServiceResult<SensitiveCategory> invoke(String name, SensitiveCategory record) {
        return switch (name) {
            case "insert" -> service.insert(record);
            case "insertSelective" -> service.insertSelective(record);
            case "updateByPrimaryKey" -> service.updateByPrimaryKey(record);
            case "updateByPrimaryKeySelective" -> service.updateByPrimaryKeySelective(record);
            default -> throw new IllegalArgumentException(name);
        };
    }

    /**
     * 生成方法使用的最小实体替身。
     *
     * @author vgosoft-agent
     */
    public static class SensitiveCategory {
        final String id;
        SensitiveCategory(String id) { this.id = id; }
    }

    /**
     * 供事务代理调用的写入口。
     *
     * @author vgosoft-agent
     */
    public interface Operations {
        ServiceResult<SensitiveCategory> insert(SensitiveCategory record);
        ServiceResult<SensitiveCategory> insertSelective(SensitiveCategory record);
        ServiceResult<SensitiveCategory> updateByPrimaryKey(SensitiveCategory record);
        ServiceResult<SensitiveCategory> updateByPrimaryKeySelective(SensitiveCategory record);
    }

    /**
     * 以 H2 模拟基础 Service 的成功、零行和异常返回契约。
     *
     * @author vgosoft-agent
     */
    public static class Harness implements Operations {
        final JdbcTemplate jdbc;
        final List<String> calls = new ArrayList<>();
        protected final Publisher publisher = new Publisher();
        boolean zeroRows;
        IllegalStateException mapperFailure;
        EntityEventEnum failEvent;

        public Harness(JdbcTemplate jdbc) { this.jdbc = jdbc; }
        @Override public ServiceResult<SensitiveCategory> insert(SensitiveCategory record) { return write("insert", record); }
        @Override public ServiceResult<SensitiveCategory> insertSelective(SensitiveCategory record) { return write("insertSelective", record); }
        @Override public ServiceResult<SensitiveCategory> updateByPrimaryKey(SensitiveCategory record) { return write("updateByPrimaryKey", record); }
        @Override public ServiceResult<SensitiveCategory> updateByPrimaryKeySelective(SensitiveCategory record) { return write("updateByPrimaryKeySelective", record); }

        private ServiceResult<SensitiveCategory> write(String method, SensitiveCategory record) {
            calls.add(method);
            try {
                if (mapperFailure != null) {
                    throw mapperFailure;
                }
                int rows = zeroRows ? 0 : method.startsWith("insert")
                        ? jdbc.update("insert into sample_record values (?, 0)", record.id)
                        : jdbc.update("update sample_record set value_ = value_ + 1 where id = ?", record.id);
                return ServiceResult.success(record, rows);
            } catch (Exception exception) {
                return ServiceResult.failure(ServiceCodeEnum.RUNTIME_ERROR, exception);
            }
        }

        /**
         * 同步事件替身，可模拟监听器失败。
         *
         * @author vgosoft-agent
         */
        public class Publisher {
            public void publishEvent(SensitiveCategory record, EntityEventEnum event) {
                calls.add(event.name());
                if (event == failEvent) {
                    throw new IllegalStateException("模拟事件异常");
                }
            }
        }
    }
}
