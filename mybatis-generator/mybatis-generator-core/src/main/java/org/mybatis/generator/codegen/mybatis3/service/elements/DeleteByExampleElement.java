package org.mybatis.generator.codegen.mybatis3.service.elements;

import com.vgosoft.core.constant.enums.core.EntityEventEnum;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.Method;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.mybatis3.service.AbstractServiceElementGenerator;
import org.mybatis.generator.config.RelationGeneratorConfiguration;
import org.mybatis.generator.internal.util.Mb3GenUtil;

import java.util.List;
import java.util.stream.Collectors;

/**
 * selectByExampleWithRelation实现方法
 *
 * @author <a href="mailto:TechCenter@vgosoft.com">vgosoft</a>
 * 2022-09-23 23:57
 * @version 3.0
 */
public class DeleteByExampleElement extends AbstractServiceElementGenerator {

    public DeleteByExampleElement() {
        super();
    }

    @Override
    public void addElements(TopLevelClass parentElement) {
        boolean containPreDeleteEvent = this.serviceImplConfiguration.getEntityEvent().contains(EntityEventEnum.PRE_DELETE.name());
        boolean containDeletedEvent = this.serviceImplConfiguration.getEntityEvent().contains(EntityEventEnum.DELETED.name());

        Method deleteByExampleMethod = serviceMethods.getDeleteByExampleMethod(parentElement, false);
        deleteByExampleMethod.addAnnotation("@Override");
        if(containPreDeleteEvent || containDeletedEvent) {
            Mb3GenUtil.addTransactionalAnnotation(parentElement,deleteByExampleMethod,"DEFAULT");
            parentElement.addImportedType(new FullyQualifiedJavaType(EntityEventEnum.class.getCanonicalName()));
        }

        addMutationCacheEviction(deleteByExampleMethod, parentElement);
        List<RelationGeneratorConfiguration> collect = introspectedTable.getTableConfiguration().getRelationGeneratorConfigurations().stream()
                .filter(RelationGeneratorConfiguration::isEnableDelete)
                .collect(Collectors.toList());
        if (introspectedTable.getTableConfiguration().isSelectForUpdateEnabled()
                && introspectedTable.getRules().generateSelectByExampleForUpdate()) {
            deleteByExampleMethod.addBodyLine("ServiceResult<List<{0}>> result = this.selectByExampleForUpdate(example);", entityType.getShortName(), entityType.getShortNameFirstLowCase());
        } else {
            deleteByExampleMethod.addBodyLine("ServiceResult<List<{0}>> result = this.selectByExample(example);", entityType.getShortName(), entityType.getShortNameFirstLowCase());
        }
        if (containPreDeleteEvent || containDeletedEvent || !collect.isEmpty()) {
            deleteByExampleMethod.addBodyLine("if (!result.isSuccess() || result.getResult() == null) {");
            deleteByExampleMethod.addBodyLine("throw new IllegalStateException(\"删除前查询失败：\" + result.getMessage(), result.getException());");
            deleteByExampleMethod.addBodyLine("}");
        }
        deleteByExampleMethod.addBodyLine("List<{0}> items = result.getResult();", entityType.getShortName());
        if (containPreDeleteEvent) {
            deleteByExampleMethod.addBodyLine("if (items != null && !items.isEmpty() && publisher != null) {");
            deleteByExampleMethod.addBodyLine("publisher.publishEvent(items, EntityEventEnum.{0});", EntityEventEnum.PRE_DELETE.name());
            deleteByExampleMethod.addBodyLine("}");
        }
        if (!collect.isEmpty()) {
            if (!containPreDeleteEvent && !containDeletedEvent) {
                Mb3GenUtil.addTransactionalAnnotation(parentElement,deleteByExampleMethod,"DEFAULT");
            }
            deleteByExampleMethod.addBodyLine("if (result.getResult() != null && !result.getResult().isEmpty()) {");
            deleteByExampleMethod.addBodyLine("for ({0} {1} : result.getResult()) '{'", entityType.getShortName(), entityType.getShortNameFirstLowCase());
            outSubBatchMethodBody(deleteByExampleMethod, "DELETE", entityType.getShortNameFirstLowCase(), parentElement, collect, false);
            deleteByExampleMethod.addBodyLine("}");
            deleteByExampleMethod.addBodyLine("}");
        }
        deleteByExampleMethod.addBodyLine("int affectedRows = mapper.deleteByExample(example);");
        if (containPreDeleteEvent || containDeletedEvent || !collect.isEmpty()) {
            deleteByExampleMethod.addBodyLine("if (affectedRows != items.size()) {");
            deleteByExampleMethod.addBodyLine("throw new IllegalStateException(\"删除记录数与预读取数量不一致\");");
            deleteByExampleMethod.addBodyLine("}");
        }
        deleteByExampleMethod.addBodyLine("if (affectedRows > 0) {");
        if (containDeletedEvent) {
            deleteByExampleMethod.addBodyLine("if (items != null && !items.isEmpty() && publisher != null) {");
            deleteByExampleMethod.addBodyLine("publisher.publishEvent(items, EntityEventEnum.{0});", EntityEventEnum.DELETED.name());
            deleteByExampleMethod.addBodyLine("}");
        }
        deleteByExampleMethod.addBodyLine("return ServiceResult.success(affectedRows,affectedRows);");
        deleteByExampleMethod.addBodyLine("}");
        deleteByExampleMethod.addBodyLine("return ServiceResult.failure(ServiceCodeEnum.FAIL);");

        parentElement.addMethod(deleteByExampleMethod);
    }
}
