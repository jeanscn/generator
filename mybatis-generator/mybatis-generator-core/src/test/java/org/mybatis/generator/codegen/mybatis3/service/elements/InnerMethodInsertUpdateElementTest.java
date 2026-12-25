package org.mybatis.generator.codegen.mybatis3.service.elements;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.IntrospectedTableMyBatis3Impl;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.JavaModelGeneratorConfiguration;
import org.mybatis.generator.config.JavaServiceImplGeneratorConfiguration;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.RelationGeneratorConfiguration;
import org.mybatis.generator.config.TableConfiguration;
import org.mybatis.generator.custom.enums.RelationTypeEnum;
import org.mybatis.generator.internal.rules.ConditionalModelRules;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证级联内部写入方法的 INSERTORUPDATE 分支仅在 relation 声明 enableInsertOrUpdate 时生成，
 * 未声明时不产生对子表 bean.insertOrUpdate 的调用。
 *
 * @author vgosoft-agent
 */
class InnerMethodInsertUpdateElementTest {

    @Test
    void collectionBranchOmitsInsertOrUpdateCaseWhenRelationDisablesIt() {
        TopLevelClass generated = generate(RelationTypeEnum.collection, true, false);
        String body = methodBody(generated);
        assertThat(body).contains("case \"INSERT\"").contains("case \"UPDATE\"").contains("case \"DELETE\"")
                .doesNotContain("INSERTORUPDATE", "insertOrUpdate(");
    }

    @Test
    void collectionBranchEmitsInsertOrUpdateCaseWhenRelationEnablesIt() {
        TopLevelClass generated = generate(RelationTypeEnum.collection, false, true);
        String body = methodBody(generated);
        assertThat(body).contains("case \"INSERTORUPDATE\"", "bean.insertOrUpdate(item)");
    }

    @Test
    void associationBranchOmitsInsertOrUpdateCaseWhenRelationDisablesIt() {
        TopLevelClass generated = generate(RelationTypeEnum.association, false, true);
        String body = methodBody(generated);
        assertThat(body).contains("case \"INSERTORUPDATE\"", "serviceResult = bean.insertOrUpdate(item);");
    }

    @Test
    void associationBranchOmitsInsertOrUpdateCaseWhenRelationNotEnabled() {
        TopLevelClass generated = generate(RelationTypeEnum.association, true, false);
        String body = methodBody(generated);
        assertThat(body).doesNotContain("INSERTORUPDATE", "insertOrUpdate(");
    }

    private TopLevelClass generate(RelationTypeEnum type, boolean enableInsert, boolean enableInsertOrUpdate) {
        Context context = new Context(ModelType.CONDITIONAL);
        JavaModelGeneratorConfiguration model = new JavaModelGeneratorConfiguration();
        model.setTargetPackage("sample.entity");
        context.setJavaModelGeneratorConfiguration(model);
        TableConfiguration table = new TableConfiguration(context, new ArrayList<>());
        table.setTableName("sample");
        table.setDomainObjectName("Sample");
        table.setJavaModelGeneratorConfiguration(model);
        table.setJavaServiceImplGeneratorConfiguration(new JavaServiceImplGeneratorConfiguration(context));
        context.addTableConfiguration(table);
        RelationGeneratorConfiguration relation = new RelationGeneratorConfiguration();
        relation.setColumn("id_");
        relation.setPropertyName("details");
        relation.setType(type);
        relation.setModelTye("sample.entity.Detail");
        relation.setBeanClassFullName("sample.service.DetailService");
        relation.setRelationProperty("parentId");
        relation.setEnableInsert(enableInsert);
        relation.setEnableInsertOrUpdate(enableInsertOrUpdate);
        table.addRelationGeneratorConfiguration(relation);
        TestIntrospectedTable introspectedTable = new TestIntrospectedTable();
        introspectedTable.setContext(context);
        introspectedTable.setTableConfiguration(table);
        introspectedTable.setRules(new ConditionalModelRules(introspectedTable));
        TestElement element = new TestElement();
        element.setContext(context);
        element.setIntrospectedTable(introspectedTable);
        element.initialize();
        TopLevelClass generated = new TopLevelClass("sample.codegen.AbstractSampleImpl");
        element.addElements(generated);
        return generated;
    }

    private String methodBody(TopLevelClass generated) {
        assertThat(generated.getMethods()).hasSize(1);
        return String.join("\n", generated.getMethods().get(0).getBodyLines());
    }

    private static final class TestElement extends InnerMethodInsertUpdateElement {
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
