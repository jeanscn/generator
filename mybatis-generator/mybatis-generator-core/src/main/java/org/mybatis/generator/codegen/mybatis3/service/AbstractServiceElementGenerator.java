package org.mybatis.generator.codegen.mybatis3.service;

import com.vgosoft.core.constant.enums.core.EntityEventEnum;
import org.mybatis.generator.api.CommentGenerator;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.Method;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.codegen.AbstractGenerator;
import org.mybatis.generator.codegen.mybatis3.SensitiveFieldResolver;
import org.mybatis.generator.custom.annotations.CacheAnnotationDesc;
import org.mybatis.generator.config.JavaServiceImplGeneratorConfiguration;
import org.mybatis.generator.config.RelationGeneratorConfiguration;
import org.mybatis.generator.config.TableConfiguration;
import org.mybatis.generator.custom.enums.RelationTypeEnum;
import org.mybatis.generator.internal.util.JavaBeansUtil;
import org.mybatis.generator.internal.util.Mb3GenUtil;
import org.mybatis.generator.internal.util.StringUtility;

import java.util.List;

import static org.mybatis.generator.codegen.mybatis3.service.JavaServiceImplGenerator.SUFFIX_INSERT_UPDATE_BATCH;
import static org.mybatis.generator.custom.ConstantsUtil.SERVICE_RESULT;

/**
 * @author cen_c
 */
public abstract class AbstractServiceElementGenerator extends AbstractGenerator {

    protected JavaServiceImplGeneratorConfiguration serviceImplConfiguration;

    protected FullyQualifiedJavaType entityType;

    protected FullyQualifiedJavaType exampleType;

    protected CommentGenerator commentGenerator;

    protected String serviceBeanName;

    protected FullyQualifiedJavaType entityMappings;

    protected FullyQualifiedJavaType entityVoType;

    protected FullyQualifiedJavaType entityViewVoType;

    protected FullyQualifiedJavaType entityCreateVoType;

    protected FullyQualifiedJavaType entityRequestVoType;

    protected FullyQualifiedJavaType entityUpdateVoType;

    protected FullyQualifiedJavaType entityCachePoType;

    protected FullyQualifiedJavaType entityExcelVoType;

    protected FullyQualifiedJavaType serviceResult;

    protected TableConfiguration tc;

    protected ServiceMethods serviceMethods;

    /**
     * 添加到父元素
     * @param parentElement 父元素
     */
    public abstract void addElements(TopLevelClass parentElement);

    public AbstractServiceElementGenerator() {
        super();
    }

    protected void initGenerator() {
        tc = introspectedTable.getTableConfiguration();
        serviceImplConfiguration = tc.getJavaServiceImplGeneratorConfiguration();
        entityType = new FullyQualifiedJavaType(introspectedTable.getBaseRecordType());
        exampleType = new FullyQualifiedJavaType(introspectedTable.getExampleType());
        commentGenerator = context.getCommentGenerator();
        serviceBeanName = introspectedTable.getControllerBeanName();
        serviceResult = new FullyQualifiedJavaType(SERVICE_RESULT);
        String voTargetPackage = StringUtility.substringBeforeLast(context.getJavaModelGeneratorConfiguration().getTargetPackage(), ".") + ".pojo";
        entityMappings = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "maps", entityType.getShortName() + "Mappings"));
        entityVoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "vo", entityType.getShortName() + "Vo"));
        entityViewVoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "vo", entityType.getShortName() + "ViewVo"));
        entityCachePoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "po", entityType.getShortName() + "CachePo"));
        entityExcelVoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "vo", entityType.getShortName() + "ExcelVo"));
        entityRequestVoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "vo", entityType.getShortName() + "RequestVo"));
        entityCreateVoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "vo", entityType.getShortName() + "CreateVo"));
        entityUpdateVoType = new FullyQualifiedJavaType(String.join(".", voTargetPackage, "vo", entityType.getShortName() + "UpdateVo"));
        serviceMethods = new ServiceMethods(context, introspectedTable);
    }

    protected void outSubBatchMethodBody(Method method, String actionType, String entityVar, TopLevelClass parent, List<RelationGeneratorConfiguration> configs, boolean resultInt) {
        for (RelationGeneratorConfiguration config : configs) {
            boolean isCollection = config.getType().equals(RelationTypeEnum.collection);
            if (isCollection) {
                method.addBodyLine("if ({0}({1}, {1}.{2}(), ActionCateEnum.{3})"
                        , config.getPropertyName() + SUFFIX_INSERT_UPDATE_BATCH
                        , entityVar
                        , JavaBeansUtil.getGetterMethodName(config.getPropertyName(), FullyQualifiedJavaType.getStringInstance())
                        , actionType);
                method.addBodyLine("        .stream()");
                method.addBodyLine("        .anyMatch(r -> !r.isSuccess())) {");
            } else {
                method.addBodyLine("if (!{0}({1}, {1}.{2}(), ActionCateEnum.{3})"
                        , config.getPropertyName() + SUFFIX_INSERT_UPDATE_BATCH
                        , entityVar
                        , JavaBeansUtil.getGetterMethodName(config.getPropertyName(), FullyQualifiedJavaType.getStringInstance())
                        , actionType);
                method.addBodyLine(".isSuccess()) {");
            }
            method.addBodyLine("TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();");
            if (resultInt) {
                method.addBodyLine("return 0;");
            } else {
                method.addBodyLine("return ServiceResult.failure(ServiceCodeEnum.WARN);");
            }
            method.addBodyLine("}");
        }
        parent.addImportedType("org.springframework.transaction.interceptor.TransactionAspectSupport");
    }

    protected void addCacheEnableAnnotations(List<String> cacheAnnotationList, Method method, TopLevelClass parentElement) {
        List<String> uniqueAnnotations = cacheAnnotationList.stream().distinct().toList();
        if (uniqueAnnotations.size() == 1) {
            method.addAnnotation(uniqueAnnotations.get(0));
            parentElement.addImportedType("org.springframework.cache.annotation.Cacheable");
        } else if (uniqueAnnotations.size() > 1) {
            method.addAnnotation("@Caching(cacheable = {\n" +
                    String.join(",\n", uniqueAnnotations) + "\n" +
                    "})");
            parentElement.addImportedType("org.springframework.cache.annotation.Caching");
            parentElement.addImportedType("org.springframework.cache.annotation.Cacheable");
        }
    }

    protected void addCacheCacheEvictAnnotations(List<String> cacheAnnotationList, Method method, TopLevelClass parentElement) {
        List<String> uniqueAnnotations = cacheAnnotationList.stream().distinct().toList();
        if (uniqueAnnotations.size() == 1) {
            method.addAnnotation(uniqueAnnotations.get(0));
            parentElement.addImportedType("org.springframework.cache.annotation.CacheEvict");
        } else if (uniqueAnnotations.size() > 1) {
            method.addAnnotation("@Caching(evict = {\n              " +
                    String.join(",\n            ", uniqueAnnotations) + "\n" +
                    "   })");
            parentElement.addImportedType("org.springframework.cache.annotation.Caching");
            parentElement.addImportedType("org.springframework.cache.annotation.CacheEvict");
        }
    }

    protected List<String> mutationCacheNames() {
        return CacheConfigurationResolver.mutationCacheNames(context, tc, entityType.getShortName(),
                introspectedTable.getRules().isGenerateCachePo());
    }

    protected boolean canDelegateEventOnlyWrite() {
        return mutationCacheNames().isEmpty() && !SensitiveFieldResolver.isEnabled(introspectedTable);
    }

    protected void addEntityEvent(Method method, EntityEventEnum event) {
        if (serviceImplConfiguration.getEntityEvent().contains(event.name())) {
            method.addBodyLine("if (publisher != null) {");
            method.addBodyLine("    publisher.publishEvent(record, EntityEventEnum.{0});", event.name());
            method.addBodyLine("}");
        }
    }

    protected void addSuccessfulEntityEvent(Method method, EntityEventEnum event, boolean requireAffectedRows) {
        if (serviceImplConfiguration.getEntityEvent().contains(event.name())) {
            method.addBodyLine(requireAffectedRows
                    ? "if (result.isSuccess() && result.getAffectedRows() > 0) {"
                    : "if (result.isSuccess()) {");
            addEntityEvent(method, event);
            method.addBodyLine("}");
        }
    }

    protected void addEventDelegatingWrite(Method method, String methodName,
                                           EntityEventEnum before, EntityEventEnum after,
                                           boolean requireAffectedRows) {
        addEntityEvent(method, before);
        method.addBodyLine("ServiceResult<{0}> result = super.{1}(record);", entityType.getShortName(), methodName);
        addSuccessfulEntityEvent(method, after, requireAffectedRows);
        method.addBodyLine("return result;");
    }

    protected void addMutationCacheEviction(Method method, TopLevelClass parentElement) {
        addMutationCacheEviction(method, parentElement, null);
    }

    protected void addMutationCacheEviction(Method method, TopLevelClass parentElement, String condition) {
        List<String> cacheNames = mutationCacheNames();
        if (!cacheNames.isEmpty()) {
            CacheAnnotationDesc cacheAnnotationDesc = new CacheAnnotationDesc();
            cacheAnnotationDesc.setCacheNames(cacheNames);
            cacheAnnotationDesc.setCondition(condition);
            method.addAnnotation(cacheAnnotationDesc.toCacheEvictAnnotation(true));
            parentElement.addImportedType("org.springframework.cache.annotation.CacheEvict");
        }
    }

    protected String cacheMethodIdentity(String methodName) {
        return entityType.getFullyQualifiedName() + "#" + methodName;
    }

    protected void injectionMappingsInstance(TopLevelClass parentElement) {
        Mb3GenUtil.injectionMappingsInstance(parentElement, entityMappings);
    }
}
