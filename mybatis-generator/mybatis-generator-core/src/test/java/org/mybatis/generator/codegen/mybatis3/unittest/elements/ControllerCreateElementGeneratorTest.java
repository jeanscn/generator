package org.mybatis.generator.codegen.mybatis3.unittest.elements;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.JavaModelGeneratorConfiguration;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.TableConfiguration;
import org.mybatis.generator.internal.rules.ConditionalModelRules;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证生成的 create 单测在表级 enableInsertOrUpdate 关闭时不再 mock 不存在的 insertOrUpdate。
 *
 * @author vgosoft-agent
 */
class ControllerCreateElementGeneratorTest {

    @Test
    void returnsFailureTestOmitsInsertOrUpdateMockWhenStatementDisabled() {
        String body = generate(true);
        assertThat(body).doesNotContain("insertOrUpdate(")
                .contains("when(mockSampleService.insert(any(Sample.class)))");
    }

    @Test
    void returnsFailureTestKeepsInsertOrUpdateMockWhenStatementEnabled() {
        String body = generate(false);
        assertThat(body).contains("when(mockSampleService.insertOrUpdate(any(Sample.class)))");
    }

    private String generate(boolean disableInsertOrUpdate) {
        Context context = new Context(ModelType.CONDITIONAL);
        JavaModelGeneratorConfiguration model = new JavaModelGeneratorConfiguration();
        model.setTargetPackage("sample.entity");
        context.setJavaModelGeneratorConfiguration(model);
        TableConfiguration table = new TableConfiguration(context, new ArrayList<>());
        table.setTableName("sample");
        table.setDomainObjectName("Sample");
        table.setJavaModelGeneratorConfiguration(model);
        table.setInsertOrUpdateStatementEnabled(!disableInsertOrUpdate);
        context.addTableConfiguration(table);
        TestIntrospectedTable introspectedTable = new TestIntrospectedTable();
        introspectedTable.setContext(context);
        introspectedTable.setTableConfiguration(table);
        introspectedTable.setRules(new ConditionalModelRules(introspectedTable));
        TestElement element = new TestElement();
        element.setContext(context);
        element.setIntrospectedTable(introspectedTable);
        element.initialize();
        TopLevelClass generated = new TopLevelClass("sample.codegen.SampleControllerTest");
        element.addElements(generated);
        org.mybatis.generator.api.dom.java.Method failure = generated.getMethods().stream()
                .filter(method -> "testCreateSample_ReturnsFailure".equals(method.getName()))
                .findFirst().orElseThrow();
        return String.join("\n", failure.getBodyLines());
    }

    private static final class TestElement extends ControllerCreateElementGenerator {
        private void initialize() {
            initGenerator();
        }
    }

    private static final class TestIntrospectedTable extends IntrospectedTableMyBatis3Impl {
        @Override
        public String getBaseRecordType() {
            return "sample.entity.Sample";
        }

        @Override
        public String getExampleType() {
            return "sample.entity.SampleExample";
        }

        @Override
        public String getControllerBeanName() {
            return "sampleService";
        }
    }
}
