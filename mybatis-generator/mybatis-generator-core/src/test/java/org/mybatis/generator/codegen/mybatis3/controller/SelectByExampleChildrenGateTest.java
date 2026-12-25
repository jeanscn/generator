package org.mybatis.generator.codegen.mybatis3.controller;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.dom.java.Method;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.JavaModelGeneratorConfiguration;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.RelationGeneratorConfiguration;
import org.mybatis.generator.config.TableConfiguration;
import org.mybatis.generator.config.VoGeneratorConfiguration;
import org.mybatis.generator.config.VoRequestGeneratorConfiguration;
import org.mybatis.generator.internal.rules.ConditionalModelRules;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 addSelectByExample 的 isCountChildren 分支与 RequestVo 字段、selectByExampleWithChildrenCount
 * 服务方法同一生成谓词（enableChildren + parentId），enableChildren=false 时不再生成缺失方法的调用。
 *
 * @author vgosoft-agent
 */
class SelectByExampleChildrenGateTest {

    @Test
    void countChildrenBranchFollowsModelEnableChildren() {
        assertThat(selectByExampleBody(false))
                .doesNotContain("isCountChildren", "selectByExampleWithChildrenCount")
                .contains("isCascadeResult()", "selectByExampleWithRelation(example)");
    }

    @Test
    void countChildrenBranchPresentWhenChildrenEnabled() {
        assertThat(selectByExampleBody(true))
                .contains("isCountChildren", "selectByExampleWithChildrenCount(example)");
    }

    private String selectByExampleBody(boolean enableChildren) {
        Context context = new Context(ModelType.CONDITIONAL);
        JavaModelGeneratorConfiguration model = new JavaModelGeneratorConfiguration();
        model.setTargetPackage("sample.entity");
        model.setEnableChildren(enableChildren);
        context.setJavaModelGeneratorConfiguration(model);
        TableConfiguration table = new TableConfiguration(context, new ArrayList<>());
        table.setTableName("sample");
        table.setDomainObjectName("Sample");
        table.setJavaModelGeneratorConfiguration(model);
        table.getFieldNames().add("parentId");
        VoGeneratorConfiguration voConfiguration = new VoGeneratorConfiguration(context, table);
        voConfiguration.setGenerate(true);
        voConfiguration.setVoRequestConfiguration(new VoRequestGeneratorConfiguration(context, table));
        table.setVoGeneratorConfiguration(voConfiguration);
        RelationGeneratorConfiguration relation = new RelationGeneratorConfiguration();
        relation.setColumn("id_");
        relation.setSelect("selectByPrimaryKey");
        relation.setPropertyName("parent");
        table.addRelationGeneratorConfiguration(relation);
        context.addTableConfiguration(table);
        TestIntrospectedTable introspectedTable = new TestIntrospectedTable();
        introspectedTable.setContext(context);
        introspectedTable.setTableConfiguration(table);
        introspectedTable.setRules(new ConditionalModelRules(introspectedTable));
        TestElement element = new TestElement();
        element.setContext(context);
        element.setIntrospectedTable(introspectedTable);
        element.initialize();
        Method method = new Method("listSample");
        element.selectByExample(method, "sampleRequestVo");
        return String.join("\n", method.getBodyLines());
    }

    private static final class TestElement extends AbstractControllerElementGenerator {
        private void initialize() {
            initGenerator();
        }

        @Override
        public void addElements(TopLevelClass parentElement) {
        }

        private void selectByExample(Method method, String requestVoVar) {
            addSelectByExample(method, requestVoVar);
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
