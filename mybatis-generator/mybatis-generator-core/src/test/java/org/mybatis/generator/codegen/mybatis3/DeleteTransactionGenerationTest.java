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
 * 在隔离的 H2 事务中执行实际生成的删除及变更集方法。
 *
 * @author vgosoft-agent
 */
public class DeleteTransactionGenerationTest {
    @TempDir
    static Path classes;
    private static Class<?> generated;
    private static Class<?> failureGenerated;
    private JdbcTemplate jdbc;
    private DataSourceTransactionManager transactionManager;
    private Harness target;
    private Operations service;

    @BeforeAll
    static void compileGeneratedMethods() throws Exception {
        String source = generateService("PRE_DELETE,DELETED");
        var type = StaticJavaParser.parse(source).getClassByName("AbstractSensitiveCategoryImpl").orElseThrow();
        var methods = List.of("deleteByPrimaryKey", "deleteByExample", "deleteByColumnIdAndVersion", "saveBatch")
                .stream().map(name -> type.getMethodsByName(name).stream().findFirst().orElseThrow()).toList();
        for (MethodDeclaration method : methods) {
            assertThat(method.getAnnotations()).as("%s 的事务注解", method.getNameAsString())
                    .anyMatch(annotation -> annotation.getNameAsString().equals("Transactional"));
            method.getAnnotations().removeIf(annotation -> !annotation.getNameAsString().equals("Transactional"));
        }
        String code = """
                package generated;
                import java.util.*;
                import org.springframework.transaction.annotation.*;
                import org.springframework.transaction.interceptor.TransactionAspectSupport;
                import com.vgosoft.core.adapter.ServiceResult;
                import com.vgosoft.core.constant.enums.core.*;
                import com.vgosoft.core.exception.VgoException;
                import org.springframework.jdbc.core.JdbcTemplate;
                import org.mybatis.generator.codegen.mybatis3.DeleteTransactionGenerationTest.*;
                public class GeneratedDeleteHarness extends Harness {
                    public GeneratedDeleteHarness(JdbcTemplate jdbc) { super(jdbc); }
                    %s
                    public static class FailureHarness extends GeneratedDeleteHarness {
                        public FailureHarness(JdbcTemplate jdbc) { super(jdbc); }
                        @Override
                        public ServiceResult<Integer> deleteByExample(SensitiveCategoryExample example) {
                            jdbc.update("update source_record set apply_state = 0 where id = 'a'");
                            return ServiceResult.failure(ServiceCodeEnum.FAIL, "模拟删除失败",
                                    new IllegalStateException("模拟原因"));
                        }
                    }
                }
                """.formatted(String.join("\n", methods.stream().map(MethodDeclaration::toString).toList()));
        var compiler = ToolProvider.getSystemJavaCompiler();
        assertThat(compiler).as("必须使用完整 JDK").isNotNull();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        JavaFileObject file = new SimpleJavaFileObject(URI.create("string:///generated/GeneratedDeleteHarness.java"),
                JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return code;
            }
        };
        assertThat(compiler.getTask(null, null, diagnostics,
                List.of("-proc:none", "-classpath", System.getProperty("java.class.path"), "-d", classes.toString()),
                null, List.of(file)).call())
                .withFailMessage("生成方法编译失败：%s", diagnostics.getDiagnostics()).isTrue();
        var loader = new URLClassLoader(new java.net.URL[]{classes.toUri().toURL()},
                DeleteTransactionGenerationTest.class.getClassLoader());
        generated = loader.loadClass("generated.GeneratedDeleteHarness");
        failureGenerated = loader.loadClass("generated.GeneratedDeleteHarness$FailureHarness");
    }

    private static String generateService(String events) throws Exception {
        String xml = CasConsumerBaselineTest.consumerSnapshotTestXml()
                .replaceFirst("(<generateService generate=\"true\" noServiceAnnotation=\"false\" generateUnitTest=\"false\">)",
                        "$1<property name=\"entityEvent\" value=\"" + events + "\"/>")
                .replaceFirst("<property name=\"isLogicalDelete\" value=\"true\"/>", "")
                .replaceFirst("<generateCachePo generate=\"true\" valueColumn=\"name_\"/>",
                        "<generateCachePo generate=\"false\" valueColumn=\"name_\"/>");
        List<String> warnings = new ArrayList<>();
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
    void createDatabase() throws Exception {
        var dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table parent_record (id varchar(32) primary key, version integer not null)");
        jdbc.execute("create table child_record (id varchar(32) primary key, parent_id varchar(32) not null)");
        jdbc.execute("create table source_record (id varchar(32) primary key, apply_state integer not null)");
        transactionManager = new DataSourceTransactionManager(dataSource);
        target = (Harness) generated.getConstructor(JdbcTemplate.class).newInstance(jdbc);
        service = proxy(target);
    }

    @Test
    void primaryDeleteCommitsCascadeAndNoMatchIsIdempotent() {
        seed("a");
        assertThat(service.deleteByPrimaryKey("a").isSuccess()).isTrue();
        assertState("a", 0, 0, 0);
        assertThat(target.preEvents).isEqualTo(1);
        assertThat(target.deletedEvents).isEqualTo(1);
        ServiceResult<Integer> missing = service.deleteByPrimaryKey("missing");
        assertThat(missing.isSuccess()).isTrue();
        assertThat(missing.getAffectedRows()).isZero();
        assertThat(target.preEvents).isEqualTo(1);
    }

    @Test
    void primaryDeleteRollsBackWhenEventOrMapperFailsOrRowCountChanges() {
        seed("a");
        target.failPreEvent = true;
        assertThat(service.deleteByPrimaryKey("a").isSuccess()).isFalse();
        assertState("a", 1, 1, 1);
        target.failPreEvent = false;
        target.failMapper = true;
        assertThat(service.deleteByPrimaryKey("a").isSuccess()).isFalse();
        assertState("a", 1, 1, 1);
        target.failMapper = false;
        target.partialDelete = true;
        assertThat(service.deleteByPrimaryKey("a").isSuccess()).isFalse();
        assertState("a", 1, 1, 1);
        target.partialDelete = false;
        target.failDeletedEvent = true;
        assertThat(service.deleteByPrimaryKey("a").isSuccess()).isFalse();
        assertState("a", 1, 1, 1);
    }

    @Test
    void deleteMethodsPreferGeneratedLockQueriesWhenEnabled() throws Exception {
        var type = StaticJavaParser.parse(generateService("PRE_DELETE,DELETED"))
                .getClassByName("AbstractSensitiveCategoryImpl").orElseThrow();
        String primary = type.getMethodsByName("deleteByPrimaryKey").get(0).toString();
        String example = type.getMethodsByName("deleteByExample").get(0).toString();
        String column = type.getMethodsByName("deleteByColumnIdAndVersion").get(0).toString();
        String saveBatch = type.getMethodsByName("saveBatch").get(0).toString();
        assertThat(primary).contains("selectByPrimaryKeyForUpdate");
        assertThat(example).contains("selectByExampleForUpdate");
        assertThat(column).contains("selectByExampleForUpdate", "andIdEqualTo", "andVersionEqualTo");
        assertThat(saveBatch).contains("mapper.selectByExampleForUpdate(example)");
    }

    @Test
    void deletedOnlyStillGeneratesExampleEventAndPrimaryLookup() throws Exception {
        var type = StaticJavaParser.parse(generateService("DELETED"))
                .getClassByName("AbstractSensitiveCategoryImpl").orElseThrow();
        String example = type.getMethodsByName("deleteByExample").get(0).toString();
        String primary = type.getMethodsByName("deleteByPrimaryKey").get(0).toString();
        assertThat(example).contains("@Transactional", "EntityEventEnum.DELETED", "affectedRows != items.size()");
        assertThat(primary).contains("SensitiveCategory item =", "EntityEventEnum.DELETED",
                "TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()");
    }

    @Test
    void failedSelectStopsDeletionAndRetainsFailureDetails() {
        seed("a");
        target.failSelect = true;
        ServiceResult<Integer> primary = service.deleteByPrimaryKey("a");
        assertThat(primary.isSuccess()).isFalse();
        assertThat(primary.getException()).hasMessageContaining("模拟查询失败");
        assertThatThrownBy(() -> service.saveBatch(List.of(), List.of(), List.of("a")))
                .hasMessageContaining("模拟查询失败");
        assertThat(target.preEvents).isZero();
        assertState("a", 1, 1, 1);
    }

    @Test
    void exampleDeleteRollsBackPartialRowsAndPreservesEmptyResultContract() {
        seed("a");
        seed("b");
        target.partialDelete = true;
        var example = new SensitiveCategoryExample();
        example.createCriteria().andIdIn(List.of("a", "b"));
        assertThatThrownBy(() -> service.deleteByExample(example))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("数量不一致");
        assertState("a", 1, 1, 1);
        assertState("b", 1, 1, 1);
        target.partialDelete = false;
        var missing = new SensitiveCategoryExample();
        missing.createCriteria().andIdIn(List.of("missing"));
        assertThat(service.deleteByExample(missing).isSuccess()).isFalse();
        assertThat(service.deleteByExample(example).isSuccess()).isTrue();
        assertState("a", 0, 0, 0);
        assertState("b", 0, 0, 0);
    }

    @Test
    void columnDeleteUsesTransactionForEventsAndCountMismatch() {
        seed("a");
        target.partialDelete = true;
        assertThatThrownBy(() -> service.deleteByColumnIdAndVersion("a", 1))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("数量不一致");
        assertState("a", 1, 1, 1);
        target.partialDelete = false;
        assertThat(service.deleteByColumnIdAndVersion("a", 1)).isEqualTo(1);
        assertState("a", 0, 0, 0);
        assertThat(service.deleteByColumnIdAndVersion("missing", 1)).isZero();
    }

    @Test
    void saveBatchKeepsMissingDeletesIdempotentAndRejectsRealFailure() throws Exception {
        seed("a");
        ServiceResult<List<SensitiveCategory>> emptyDelete =
                service.saveBatch(List.of(new SensitiveCategory("new")), List.of(), List.of("missing"));
        assertThat(emptyDelete.isSuccess()).isTrue();
        assertThat(count("parent_record", "new")).isEqualTo(1);

        Harness failureTarget = (Harness) failureGenerated.getConstructor(JdbcTemplate.class).newInstance(jdbc);
        Operations failureService = proxy(failureTarget);
        ServiceResult<List<SensitiveCategory>> failure =
                failureService.saveBatch(List.of(new SensitiveCategory("not-inserted")), List.of(), List.of("a"));
        assertThat(failure.isSuccess()).isFalse();
        assertThat(failure.getMessage()).isEqualTo("模拟删除失败");
        assertThat(failure.getException()).hasMessage("模拟原因");
        assertState("a", 1, 1, 1);
        assertThat(count("parent_record", "not-inserted")).isZero();
    }

    @Test
    void saveBatchRollsBackWhenGeneratedDeleteChangesFewerRows() {
        seed("a");
        seed("b");
        target.partialDelete = true;
        assertThatThrownBy(() -> service.saveBatch(List.of(new SensitiveCategory("not-inserted")),
                List.of(), List.of("a", "b"))).hasMessageContaining("数量不一致");
        assertState("a", 1, 1, 1);
        assertState("b", 1, 1, 1);
        assertThat(count("parent_record", "not-inserted")).isZero();
    }

    private Operations proxy(Harness harness) {
        var interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(transactionManager);
        interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        var factory = new ProxyFactory(harness);
        factory.addAdvice(interceptor);
        return (Operations) factory.getProxy();
    }

    private void seed(String id) {
        jdbc.update("insert into parent_record values (?, 1)", id);
        jdbc.update("insert into child_record values (?, ?)", id, id);
        jdbc.update("insert into source_record values (?, 1)", id);
    }

    private int count(String table, String id) {
        return jdbc.queryForObject("select count(*) from " + table + " where id = ?", Integer.class, id);
    }

    private void assertState(String id, int parents, int children, int state) {
        assertThat(count("parent_record", id)).isEqualTo(parents);
        assertThat(count("child_record", id)).isEqualTo(children);
        assertThat(jdbc.queryForObject("select apply_state from source_record where id = ?", Integer.class, id))
                .isEqualTo(state);
    }

    public interface Operations {
        ServiceResult<Integer> deleteByPrimaryKey(String id);
        ServiceResult<Integer> deleteByExample(SensitiveCategoryExample example);
        int deleteByColumnIdAndVersion(String id, Integer version);
        ServiceResult<List<SensitiveCategory>> saveBatch(List<SensitiveCategory> inserts,
                List<SensitiveCategory> updates, List<String> deleteIds);
    }

    public record SensitiveCategory(String id) {
    }

    public static class SensitiveCategoryExample {
        private List<String> ids = List.of();

        public SensitiveCategoryExample createCriteria() {
            return this;
        }

        public void andIdIn(List<String> ids) {
            this.ids = ids;
        }

        public void andIdEqualTo(String id) {
            this.ids = List.of(id);
        }

        public void andVersionEqualTo(Integer version) {
        }
    }

    public abstract static class Harness implements Operations {
        public final JdbcTemplate jdbc;
        public final Mapper mapper = new Mapper();
        public final Publisher publisher = new Publisher();
        public boolean failPreEvent;
        public boolean failDeletedEvent;
        public boolean failSelect;
        public boolean failMapper;
        public boolean partialDelete;
        public int preEvents;
        public int deletedEvents;

        protected Harness(JdbcTemplate jdbc) {
            this.jdbc = jdbc;
        }

        public ServiceResult<SensitiveCategory> selectByPrimaryKey(String id) {
            if (failSelect) {
                return ServiceResult.failure(ServiceCodeEnum.RUNTIME_ERROR, new IllegalStateException("模拟查询失败"));
            }
            List<SensitiveCategory> rows = rows(List.of(id));
            return ServiceResult.success(rows.isEmpty() ? null : rows.get(0));
        }

        public ServiceResult<List<SensitiveCategory>> selectByExample(SensitiveCategoryExample example) {
            if (failSelect) {
                return ServiceResult.failure(ServiceCodeEnum.RUNTIME_ERROR, new IllegalStateException("模拟查询失败"));
            }
            return ServiceResult.success(rows(example.ids));
        }

        public ServiceResult<SensitiveCategory> selectByPrimaryKeyForUpdate(String id) {
            return selectByPrimaryKey(id);
        }

        public ServiceResult<List<SensitiveCategory>> selectByExampleForUpdate(SensitiveCategoryExample example) {
            return selectByExample(example);
        }

        public ServiceResult<List<SensitiveCategory>> updateBatchByPrimaryKey(List<SensitiveCategory> items) {
            return ServiceResult.success(items, items.size());
        }

        public ServiceResult<List<SensitiveCategory>> insertBatch(List<SensitiveCategory> items) {
            items.forEach(item -> jdbc.update("insert into parent_record values (?, 1)", item.id()));
            return ServiceResult.success(items, items.size());
        }

        private List<SensitiveCategory> rows(List<String> ids) {
            List<SensitiveCategory> rows = new ArrayList<>();
            for (String id : ids) {
                rows.addAll(jdbc.query("select id from parent_record where id = ?",
                        (result, row) -> new SensitiveCategory(result.getString(1)), id));
            }
            return rows;
        }

        public class Mapper {
            public List<SensitiveCategory> selectByExample(SensitiveCategoryExample example) {
                if (failSelect) {
                    throw new IllegalStateException("模拟查询失败");
                }
                return rows(example.ids);
            }

            public List<SensitiveCategory> selectByExampleForUpdate(SensitiveCategoryExample example) {
                return selectByExample(example);
            }

            public int deleteByPrimaryKey(String id) {
                if (failMapper) {
                    throw new IllegalStateException("模拟删除异常");
                }
                return partialDelete ? 0 : jdbc.update("delete from parent_record where id = ?", id);
            }

            public int deleteByExample(SensitiveCategoryExample example) {
                int deleted = 0;
                for (String id : example.ids) {
                    deleted += jdbc.update("delete from parent_record where id = ?", id);
                    if (partialDelete) {
                        break;
                    }
                }
                return deleted;
            }

            public List<SensitiveCategory> selectByColumnIdAndVersion(String id, Integer version) {
                return jdbc.query("select id from parent_record where id = ? and version = ?",
                        (result, row) -> new SensitiveCategory(result.getString(1)), id, version);
            }

            public int deleteByColumnIdAndVersion(String id, Integer version) {
                return partialDelete ? 0
                        : jdbc.update("delete from parent_record where id = ? and version = ?", id, version);
            }
        }

        public class Publisher {
            public void publishEvent(SensitiveCategory item, EntityEventEnum event) {
                publishEvent(List.of(item), event);
            }

            public void publishEvent(List<SensitiveCategory> items, EntityEventEnum event) {
                if (event == EntityEventEnum.PRE_DELETE) {
                    preEvents++;
                    for (SensitiveCategory item : items) {
                        jdbc.update("delete from child_record where parent_id = ?", item.id());
                        jdbc.update("update source_record set apply_state = 0 where id = ?", item.id());
                    }
                    if (failPreEvent) {
                        throw new IllegalStateException("模拟监听器异常");
                    }
                } else if (event == EntityEventEnum.DELETED) {
                    deletedEvents++;
                    if (failDeletedEvent) {
                        throw new IllegalStateException("模拟删除后监听器异常");
                    }
                }
            }
        }
    }
}
