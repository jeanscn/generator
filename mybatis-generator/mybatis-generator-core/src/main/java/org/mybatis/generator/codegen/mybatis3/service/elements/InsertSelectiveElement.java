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

import static org.mybatis.generator.custom.ConstantsUtil.SERVICE_CODE_ENUM;

/**
 * selectByExampleWithRelation实现方法
 *
 * @author <a href="mailto:TechCenter@vgosoft.com">vgosoft</a>
 * 2022-09-23 23:57
 * @version 3.0
 */
public class InsertSelectiveElement extends AbstractServiceElementGenerator {

    public InsertSelectiveElement() {
        super();
    }

    @Override
    public void addElements(TopLevelClass parentElement) {
        boolean containsPreInsertEvent = this.serviceImplConfiguration.getEntityEvent().contains(EntityEventEnum.PRE_INSERT.name());
        boolean containsInsertedEvent = this.serviceImplConfiguration.getEntityEvent().contains(EntityEventEnum.INSERTED.name());

        Method insertSelectiveMethod = serviceMethods.getInsertMethod(parentElement, false, true,true);

        addMutationCacheEviction(insertSelectiveMethod, parentElement);

        insertSelectiveMethod.addAnnotation("@Override");
        if (containsPreInsertEvent || containsInsertedEvent) {
            Mb3GenUtil.addTransactionalAnnotation(parentElement,insertSelectiveMethod,"READ_COMMITTED");
            parentElement.addImportedType(new FullyQualifiedJavaType(EntityEventEnum.class.getCanonicalName()));
        }
        List<RelationGeneratorConfiguration> configs1 = introspectedTable.getTableConfiguration().getRelationGeneratorConfigurations().stream()
                .filter(RelationGeneratorConfiguration::isEnableInsert)
                .collect(Collectors.toList());
        if ((containsPreInsertEvent || containsInsertedEvent) && configs1.isEmpty() && canDelegateEventOnlyWrite()) {
            addEventDelegatingWrite(insertSelectiveMethod, "insertSelective",
                    EntityEventEnum.PRE_INSERT, EntityEventEnum.INSERTED, true);
            parentElement.addMethod(insertSelectiveMethod);
            return;
        }
        parentElement.addImportedType(new FullyQualifiedJavaType(SERVICE_CODE_ENUM));
        if (!configs1.isEmpty()) {
            Mb3GenUtil.addTransactionalAnnotation(parentElement,insertSelectiveMethod,"READ_COMMITTED");
            outSubBatchMethodBody(insertSelectiveMethod, "INSERT", "record", parentElement, configs1, false);
        }
        insertSelectiveMethod.addBodyLine("try {");
        //增加PRE_UPDATE事件发布
        if (containsPreInsertEvent) {

            insertSelectiveMethod.addBodyLine("if (publisher != null) {");
            insertSelectiveMethod.addBodyLine("    publisher.publishEvent(record, EntityEventEnum.{0});", EntityEventEnum.PRE_INSERT.name());
            insertSelectiveMethod.addBodyLine("}");
        }
        insertSelectiveMethod.addBodyLine("int i = mapper.insertSelective(record);");
        insertSelectiveMethod.addBodyLine("if (i > 0) {");
        //增加INSERTED事件发布
        if (containsInsertedEvent) {
            insertSelectiveMethod.addBodyLine("if (publisher != null) {");
            insertSelectiveMethod.addBodyLine("    publisher.publishEvent(record, EntityEventEnum.{0});", EntityEventEnum.INSERTED.name());
            insertSelectiveMethod.addBodyLine("}");
        }
        insertSelectiveMethod.addBodyLine("return ServiceResult.success(record, i);");
        insertSelectiveMethod.addBodyLine("} else {");
        insertSelectiveMethod.addBodyLine("return ServiceResult.failure(ServiceCodeEnum.WARN, \"插入失败\");");
        insertSelectiveMethod.addBodyLine("}");

        insertSelectiveMethod.addBodyLine("} catch (Exception e) {");
        insertSelectiveMethod.addBodyLine("throw new VgoException(e.getMessage(), e).setCode(ServiceCodeEnum.FAIL.code());");
        insertSelectiveMethod.addBodyLine("}");
        parentElement.addMethod(insertSelectiveMethod);
    }
}
