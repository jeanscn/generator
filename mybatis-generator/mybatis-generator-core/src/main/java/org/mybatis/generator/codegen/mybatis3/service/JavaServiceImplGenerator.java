package org.mybatis.generator.codegen.mybatis3.service;

import com.vgosoft.core.constant.enums.core.EntityEventEnum;
import com.vgosoft.core.constant.enums.data.StatTypeEnum;
import com.vgosoft.core.constant.enums.db.DefaultColumnNameEnum;
import com.vgosoft.tool.core.VStringUtil;
import org.mybatis.generator.api.CommentGenerator;
import org.mybatis.generator.api.FullyQualifiedTable;
import org.mybatis.generator.api.AbstractIntrospectedTable;
import org.mybatis.generator.api.Plugin;
import org.mybatis.generator.api.dom.java.*;
import org.mybatis.generator.codegen.mybatis3.htmlmapper.GenerateUtils;
import org.mybatis.generator.codegen.mybatis3.service.elements.*;
import org.mybatis.generator.config.*;
import org.mybatis.generator.internal.util.JavaBeansUtil;
import org.mybatis.generator.internal.util.Mb3GenUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import static org.mybatis.generator.custom.ConstantsUtil.ANNOTATION_SERVICE;
import static org.mybatis.generator.internal.util.messages.Messages.getString;

/**
 * @author cen_c
 */
public class JavaServiceImplGenerator extends AbstractServiceGenerator {

    public static final String SUFFIX_INSERT_UPDATE_BATCH = "InsertUpdateBatch";
    private static final String APPLICATION_EVENT_PUBLISHER = "com.vgosoft.core.event.entity.EntityEventPublisher";

    TableConfiguration tc;
    FullyQualifiedJavaType entityType;
    FullyQualifiedJavaType exampleType;
    TreeSet<RelationGeneratorConfiguration> relationConfigurations;

    private JavaServiceImplGeneratorConfiguration javaServiceImplGeneratorConfiguration;

    public JavaServiceImplGenerator(String project) {
        super(project);
    }

    @Override
    public List<CompilationUnit> getCompilationUnits() {
        tc = introspectedTable.getTableConfiguration();
        javaServiceImplGeneratorConfiguration = tc.getJavaServiceImplGeneratorConfiguration();
        FullyQualifiedTable table = introspectedTable.getFullyQualifiedTable();
        progressCallback.startTask(getString("Progress.38", table.toString()));
        CommentGenerator commentGenerator = context.getCommentGenerator();
        List<String> classComments = new ArrayList<>();
        Plugin plugins = context.getPlugins();

        relationConfigurations = introspectedTable.getTableConfiguration().getRelationGeneratorConfigurations();
        String targetPackage = tc.getJavaClientGeneratorConfiguration().getTargetPackage();
        FullyQualifiedJavaType mapperType = new FullyQualifiedJavaType(targetPackage + "." + tc.getDomainObjectName() + "Mapper");
        entityType = new FullyQualifiedJavaType(introspectedTable.getBaseRecordType());
        exampleType = new FullyQualifiedJavaType(introspectedTable.getExampleType());
        FullyQualifiedJavaType importAnnotation = new FullyQualifiedJavaType(ANNOTATION_SERVICE);
        FullyQualifiedJavaType implSuperType = getServiceSupperType(mapperType, entityType, exampleType, introspectedTable);
        classComments.add(VStringUtil.format("该类继承自'{'@link {0}'}'，",implSuperType.getShortNameWithoutTypeArguments()));
        String interfaceClassShortName = getGenInterfaceClassShortName(tc.getJavaServiceGeneratorConfiguration().getTargetPackageGen(), entityType.getShortName());

        Interface bizInf = new Interface(interfaceClassShortName);
        String implGenClazzName = JavaBeansUtil.getFirstCharacterUppercase("Abstract" + tc.getDomainObjectName() + "Impl");
        FullyQualifiedJavaType bizGenClazzImplType = new FullyQualifiedJavaType(javaServiceImplGeneratorConfiguration.getTargetPackageGen() + "." + implGenClazzName);
        TopLevelClass bizGenClazzImpl = new TopLevelClass(bizGenClazzImplType);
        bizGenClazzImpl.setVisibility(JavaVisibility.PUBLIC);
        bizGenClazzImpl.setAbstract(true);
        commentGenerator.addJavaFileComment(bizGenClazzImpl,false);
        bizGenClazzImpl.setSuperClass(implSuperType);
        bizGenClazzImpl.addSuperInterface(bizInf.getType());
        bizGenClazzImpl.addImportedType(entityType);
        bizGenClazzImpl.addImportedType(exampleType);
        bizGenClazzImpl.addImportedType(mapperType);
        bizGenClazzImpl.addImportedType(implSuperType);
        bizGenClazzImpl.addImportedType(bizInf.getType());

        if (bizGenClazzImpl.getFields().stream().noneMatch(f -> "mapper".equalsIgnoreCase(f.getName()))) {
            Field mapperProperty = getMapperProperty();
            bizGenClazzImpl.addField(mapperProperty);
            bizGenClazzImpl.addImportedType(mapperProperty.getType());
        }

        //注入publisher
        if (!javaServiceImplGeneratorConfiguration.getEntityEvent().isEmpty()) {
            Field publisher = new Field(PUBLISHER_FIELD_NAME, new FullyQualifiedJavaType(APPLICATION_EVENT_PUBLISHER));
            publisher.setVisibility(JavaVisibility.PROTECTED);
            publisher.addAnnotation("@Resource");
            bizGenClazzImpl.addField(publisher);
            bizGenClazzImpl.addImportedType(publisher.getType());
            bizGenClazzImpl.addImportedType("jakarta.annotation.Resource");
        }

        //增加构造器
        Method constructor = new Method(bizGenClazzImpl.getType().getShortName());
        constructor.setVisibility(JavaVisibility.PUBLIC);
        constructor.setConstructor(true);
        constructor.addParameter(new Parameter(mapperType, "mapper"));
        constructor.addBodyLine("super(mapper);");
        constructor.addBodyLine("this.mapper = mapper;");
        bizGenClazzImpl.addMethod(constructor);

        if (introspectedTable.getRules().isGenerateExcelImportWorkflow()) {
            initializeAndExecuteGenerator(new ExcelImportWorkflowElement(), bizGenClazzImpl);
        }

        /*
         * insertBatch
         * */
        addInsertBatchElement(bizGenClazzImpl);
        /*
         * UpdateBatch
         * */
        addUpdateBatchElement(bizGenClazzImpl);
        /*
         * saveBatch（变更集统一保存）
         * */
        addSaveBatchElement(bizGenClazzImpl);
        addAtomicIncrementElement(bizGenClazzImpl);
        org.mybatis.generator.codegen.mybatis3.SelectForUpdateValidator.validate(introspectedTable);
        if (introspectedTable.getRules().generateSelectByPrimaryKeyForUpdate()) {
            initializeAndExecuteGenerator(new SelectByPrimaryKeyForUpdateElement(), bizGenClazzImpl);
        }
        if (introspectedTable.getRules().generateSelectByExampleForUpdate()) {
            initializeAndExecuteGenerator(new SelectByExampleForUpdateElement(), bizGenClazzImpl);
        }

        addUpdateDeleteFlagElement(bizGenClazzImpl);
        /*
         * insertOrUpdate
         * */
        addInsertOrUpdateElement(bizGenClazzImpl);

        //selectByExampleWithRelation
        addSelectByExampleWithRelationElement(bizGenClazzImpl);

        addSelectByExampleWithChildrenCountElement(bizGenClazzImpl);

        //SelectByColumnXXX
        addSelectByColumnElement(bizGenClazzImpl);

        addDeleteByColumnElement(bizGenClazzImpl);

        addStatisticsTotalElement(bizGenClazzImpl);
        addStatisticsCustomElement(bizGenClazzImpl);
        //增加selectTreeByParentId
        addSelectBySqlMethodElement(bizGenClazzImpl);

        //增加selectByTable方法
        addSelectByTableElement(bizGenClazzImpl);

        addSelectByKeysDictElement(bizGenClazzImpl);

        addDeleteByTableElement(bizGenClazzImpl);

        addInsertByTableElement(bizGenClazzImpl);

        addSelectByPrimaryKeysElement(bizGenClazzImpl);

        /*
         *  以下是重写的方法
         * */
        //insert
        addInsertElement(bizGenClazzImpl);
        //insertSelective
        addInsertSelectiveElement(bizGenClazzImpl);
        //deleteByExample
        addDeleteByExampleElement(bizGenClazzImpl);
        addDeleteByPrimaryKeyElement(bizGenClazzImpl);
        /* updateByExampleSelective */
        addUpdateByExampleElement(bizGenClazzImpl);
        /* updateByPrimaryKeySelective */
        addUpdateByPrimaryKeyElement(bizGenClazzImpl);
        /* updateBySql */
        addUpdateBySqlElement(bizGenClazzImpl);
        /*
         * 如果javaCollection生成属性中包括支持更新和插入，需要实现内部方法
         * */
        addInnerMethodInsertUpdateElement(bizGenClazzImpl);

        addCleanupInvalidRecordsMethod(bizGenClazzImpl);
        boolean cacheOperations = addCacheAwareBaseMethodsAndConfig(bizGenClazzImpl);
        SensitiveWriteMethodsElement.addInheritedWriteMethods(bizGenClazzImpl, introspectedTable);
        ManagedRelationGeneration.addEntityMutationAnnotations(bizGenClazzImpl, introspectedTable);
        initializeAndExecuteGenerator(new DisabledServiceEntriesElement(), bizGenClazzImpl);

        // 增加类的javaDoc注释
        commentGenerator.addModelClassComment(bizGenClazzImpl,
                VStringUtil.format("{0} 服务实现抽象类，该类提供了{0}的基本业务逻辑方法的实现。", introspectedTable.getRemarks(true)),
                true,
                classComments.toArray(new String[0]));

        List<CompilationUnit> answer = new ArrayList<>();
        boolean serviceImplGenerated = plugins.serviceImplGenerated(bizGenClazzImpl, introspectedTable);
        if (introspectedTable.getRules().isGenerateExcelImportWorkflow()) {
            if (!serviceImplGenerated) {
                throw new IllegalArgumentException("excelImport requires the generated Service implementation for "
                        + introspectedTable.getFullyQualifiedTable());
            }
            validateExcelImportWorkflowMethods(bizGenClazzImpl);
        }
        if (serviceImplGenerated) {
            if (org.mybatis.generator.codegen.mybatis3.SensitiveFieldResolver.isEnabled(introspectedTable)) {
                initializeAndExecuteGenerator(new SensitiveWriteMethodsElement(), bizGenClazzImpl);
            }
            /*
             * 兜底：DisabledServiceEntries.apply 已在替换方法时同步回收孤儿 import，
             * 此处仅在全部装配和插件回调结束后再核对一次最终内容，
             * 兜住插件回调等登记侧无法预见的孤儿。未配置停用时不改变既有 import 范围，
             * 避免影响其它消费者的既有产物。vgosoft.audit.skipReconciler 仅供审计诊断
             * 测量登记侧纯净度，正常生成不得设置。
             * */
            if (!DisabledServiceEntries.configurations(introspectedTable).isEmpty()
                    && !Boolean.getBoolean("vgosoft.audit.skipReconciler")) {
                ServiceImportReconciler.retainReferenced(bizGenClazzImpl);
            }
            answer.add(bizGenClazzImpl);
        } else {
            SensitiveWriteMethodsElement.requireServiceGenerated(introspectedTable);
        }

        //生成子类
        String interfaceSubShortName = getInterfaceClassShortName(tc.getJavaServiceGeneratorConfiguration().getTargetPackage(), entityType.getShortName());
        Interface superInf = new Interface(interfaceSubShortName);
        String implClazzName = JavaBeansUtil.getFirstCharacterUppercase(introspectedTable.getControllerBeanName());
        FullyQualifiedJavaType bizClazzImplType = new FullyQualifiedJavaType(javaServiceImplGeneratorConfiguration.getTargetPackage() + "." + implClazzName);
        TopLevelClass bizClazzImpl = new TopLevelClass(bizClazzImplType);
        commentGenerator.addJavaFileComment(bizClazzImpl,true);
        // 增加类的javaDoc注释
        commentGenerator.addModelClassComment(bizClazzImpl,
                VStringUtil.format("可重写的{0}的服务实现。", introspectedTable.getRemarks(true)),
                false,
                VStringUtil.format("该类继承自 '{'@link {0}'}'，",bizGenClazzImpl.getType().getShortNameWithoutTypeArguments()),
                VStringUtil.format("用于扩展或重写 {0}。",bizGenClazzImpl.getType().getShortNameWithoutTypeArguments()));
        bizClazzImpl.addImportedType(bizGenClazzImpl.getType());
        bizClazzImpl.addImportedType(superInf.getType());
        bizClazzImpl.addImportedType(mapperType);
        bizClazzImpl.setVisibility(JavaVisibility.PUBLIC);
        bizClazzImpl.setSuperClass(bizGenClazzImpl.getType());
        bizClazzImpl.addSuperInterface(superInf.getType());
        if (cacheOperations) {
            addCacheConfig(bizClazzImpl);
        }
        StringBuilder sb = new StringBuilder();
        /*是否添加@Service注解*/
        boolean noServiceAnnotation = introspectedTable.getRules().isNoServiceAnnotation();
        if (!noServiceAnnotation) {
            bizClazzImpl.addImportedType(importAnnotation);
            sb.setLength(0);
            sb = new StringBuilder("@Service(\"").append(getTableBeanName(introspectedTable)).append("\")");
            bizClazzImpl.addAnnotation(sb.toString());
            bizClazzImpl.addImportedType("org.springframework.context.annotation.Primary");
            bizClazzImpl.addAnnotation("@Primary");
        }
        //构造器
        Method conMethod = new Method(implClazzName);
        conMethod.addParameter(new Parameter(mapperType, "mapper"));
        bizClazzImpl.addImportedType(mapperType);
        conMethod.setConstructor(true);
        conMethod.setVisibility(JavaVisibility.PUBLIC);
        conMethod.addBodyLine("super(mapper);");
        bizClazzImpl.addMethod(conMethod);
        boolean overridable = Mb3GenUtil.fileOverridable(javaServiceImplGeneratorConfiguration.getTargetProject(), javaServiceImplGeneratorConfiguration.getTargetPackage(), implClazzName+".java");
        if (overridable) {
            boolean subServiceImplGenerated = plugins.subServiceImplGenerated(bizClazzImpl, introspectedTable);
            if (introspectedTable.getRules().isGenerateExcelImportWorkflow() && !subServiceImplGenerated) {
                throw new IllegalArgumentException("excelImport requires the generated Service extension implementation for "
                        + introspectedTable.getFullyQualifiedTable());
            }
            if (subServiceImplGenerated) {
                answer.add(bizClazzImpl);
            }
        }

        return answer;
    }

    private void validateExcelImportWorkflowMethods(TopLevelClass service) {
        Method preview = service.getMethods().stream()
                .filter(method -> "previewExcelImport".equals(method.getName()))
                .findFirst().orElse(null);
        Method confirm = service.getMethods().stream()
                .filter(method -> "confirmExcelImport".equals(method.getName()))
                .findFirst().orElse(null);
        boolean validPreview = preview != null && preview.getBodyLines().stream()
                .anyMatch(line -> line.contains("VgoFesodSheet.readBounded"))
                && preview.getBodyLines().stream().anyMatch(line -> line.contains("createExcelImportPreview"));
        boolean validConfirm = confirm != null && confirm.getBodyLines().stream()
                .anyMatch(line -> line.contains("doConfirmExcelImport(request, rows, fileSha256)"))
                && confirm.getBodyLines().stream().anyMatch(line -> line.contains("fileSha256.matches"))
                && confirm.getAnnotations().stream().anyMatch(annotation ->
                        annotation.startsWith("@Transactional(rollbackFor = Exception.class"));
        boolean hasHooks = service.getMethods().stream().anyMatch(method ->
                        "createExcelImportPreview".equals(method.getName()))
                && service.getMethods().stream().anyMatch(method ->
                        "doConfirmExcelImport".equals(method.getName())
                                && method.getParameters().size() == 3);
        if (!validPreview || !validConfirm || !hasHooks) {
            throw new IllegalArgumentException("excelImport Service implementation contract was changed by a plugin for "
                    + introspectedTable.getFullyQualifiedTable());
        }
    }

    private void addUpdateDeleteFlagElement(TopLevelClass bizGenClazzImpl) {
        introspectedTable.getColumn(DefaultColumnNameEnum.DELETE_FLAG.columnName()).ifPresent(column -> {
            AbstractServiceElementGenerator elementGenerator = new UpdateDeleteFlagElement();
            initializeAndExecuteGenerator(elementGenerator, bizGenClazzImpl);
        });
    }

    private void addSelectByExampleWithChildrenCountElement(TopLevelClass bizGenClazzImpl) {
        if (introspectedTable.getColumn(DefaultColumnNameEnum.PARENT_ID.columnName()).isPresent()) {
            if (introspectedTable.getTableConfiguration().getJavaModelGeneratorConfiguration().isEnableChildren()) {
                AbstractServiceElementGenerator elementGenerator = new SelectByExampleWithChildrenCountElement();
                initializeAndExecuteGenerator(elementGenerator, bizGenClazzImpl);
            }
            SelectByKeysWithAllParentElement selectByKeysWithAllParentElement = new SelectByKeysWithAllParentElement();
            initializeAndExecuteGenerator(selectByKeysWithAllParentElement, bizGenClazzImpl);
            SelectByKeysWithAllChildrenElement selectByKeysWithAllChildrenElement = new SelectByKeysWithAllChildrenElement();
            initializeAndExecuteGenerator(selectByKeysWithAllChildrenElement, bizGenClazzImpl);
        }
    }

    private void addCleanupInvalidRecordsMethod(TopLevelClass bizGenClazzImpl) {
        if (GenerateUtils.isWorkflowInstance(introspectedTable)) {
            AbstractServiceElementGenerator cleanupInvalidRecordsElement = new CleanupInvalidRecordsElement();
            initializeAndExecuteGenerator(cleanupInvalidRecordsElement, bizGenClazzImpl);
        }
    }

    private void addSelectByPrimaryKeysElement(TopLevelClass bizGenClazzImpl) {
        AbstractServiceElementGenerator elementGenerator = new SelectByPrimaryKeysElement();
        initializeAndExecuteGenerator(elementGenerator, bizGenClazzImpl);
    }

    private void addDeleteByTableElement(TopLevelClass parentElement) {
        if (introspectedTable.getTableConfiguration().getSelectByTableGeneratorConfiguration().stream().anyMatch(SelectByTableGeneratorConfiguration::isEnableSplit)) {
            AbstractServiceElementGenerator elementGenerator = new DeleteByTableElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addInsertByTableElement(TopLevelClass parentElement) {
        if (introspectedTable.getTableConfiguration().getSelectByTableGeneratorConfiguration().stream().anyMatch(SelectByTableGeneratorConfiguration::isEnableUnion)) {
            AbstractServiceElementGenerator elementGenerator = new InsertByTableElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addInsertBatchElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateInsertBatch()) {
            AbstractServiceElementGenerator elementGenerator = new InsertBatchElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addUpdateBatchElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateUpdateBatch()) {
            AbstractServiceElementGenerator elementGenerator = new UpdateBatchElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    /**
     * saveBatch（变更集统一保存）：三个批量写原语齐备且均未被停用时生成。
     */
    private void addSaveBatchElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateInsertBatch()
                && introspectedTable.getRules().generateUpdateBatch()
                && introspectedTable.getRules().generateDeleteByExample()
                && !DisabledServiceEntries.isSaveBatchDelegationDisabled(introspectedTable)) {
            AbstractServiceElementGenerator elementGenerator = new SaveBatchElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addAtomicIncrementElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateAtomicIncrement()) {
            AbstractServiceElementGenerator elementGenerator = new AtomicIncrementElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addInsertOrUpdateElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateInsertOrUpdate()) {
            AbstractServiceElementGenerator elementGenerator = new InsertOrUpdateElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addSelectByExampleWithRelationElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateRelationWithSubSelected()) {
            AbstractServiceElementGenerator elementGenerator = new SelectByExampleWithRelationElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }


    private void addSelectBySqlMethodElement(TopLevelClass parentElement) {
        for (SelectBySqlMethodGeneratorConfiguration configuration : introspectedTable.getTableConfiguration().getSelectBySqlMethodGeneratorConfigurations()) {
            AbstractServiceElementGenerator elementGenerator = new SelectBySqlMethodElement(configuration);
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addSelectByColumnElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateSelectByColumn()) {
            AbstractServiceElementGenerator elementGenerator = new SelectByColumnElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addStatisticsTotalElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateStatisticsElement(StatTypeEnum.TOTAL)) {
            AbstractServiceElementGenerator elementGenerator = new StatisticsTotalElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addStatisticsCustomElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateCustomStatisticsElement()) {
            AbstractServiceElementGenerator elementGenerator = new StatisticsCustomElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addDeleteByColumnElement(TopLevelClass parentElement) {
        introspectedTable.getTableConfiguration().getSelectByColumnGeneratorConfigurations().stream()
                .filter(SelectByColumnGeneratorConfiguration::isEnableDelete).forEach(c -> {
                    AbstractServiceElementGenerator elementGenerator = new DeleteByColumnElement(c);
                    initializeAndExecuteGenerator(elementGenerator, parentElement);
                });
    }

    private void addSelectByTableElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateSelectByTable()) {
            AbstractServiceElementGenerator elementGenerator = new SelectByTableElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    /**
     *  getSelectByKeysDictMethod
     * */
    private void addSelectByKeysDictElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().isGenerateCachePo()) {
            parentElement.addImportedType("org.springframework.cache.annotation.Cacheable");
            parentElement.addImportedType("org.springframework.cache.annotation.CacheEvict");
            AbstractServiceElementGenerator elementGenerator = new SelectByKeysDictElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    /**
     * * 以下是重写的方法
     * *
     */
    private void addInsertElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateInsert()
                && (hasMutationCacheTargets()
                || org.mybatis.generator.codegen.mybatis3.SensitiveFieldResolver.isEnabled(introspectedTable)
                || relationConfigurations.stream().anyMatch(RelationGeneratorConfiguration::isEnableInsert)
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.PRE_INSERT.name())
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.INSERTED.name()))) {
            AbstractServiceElementGenerator elementGenerator = new InsertElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addInsertSelectiveElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateInsert()
                && (hasMutationCacheTargets()
                || org.mybatis.generator.codegen.mybatis3.SensitiveFieldResolver.isEnabled(introspectedTable)
                || relationConfigurations.stream().anyMatch(RelationGeneratorConfiguration::isEnableInsert)
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.PRE_INSERT.name())
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.INSERTED.name()))) {
            AbstractServiceElementGenerator elementGenerator = new InsertSelectiveElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addDeleteByExampleElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateDeleteByExample()
                && (hasMutationCacheTargets()
                || relationConfigurations.stream().anyMatch(RelationGeneratorConfiguration::isEnableDelete)
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.PRE_DELETE.name())
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.DELETED.name()))) {
            AbstractServiceElementGenerator elementGenerator = new DeleteByExampleElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addDeleteByPrimaryKeyElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateDeleteByPrimaryKey()
                && (hasMutationCacheTargets()
                || relationConfigurations.stream().anyMatch(RelationGeneratorConfiguration::isEnableDelete)
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.DELETED.name())
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.PRE_DELETE.name()))) {
            AbstractServiceElementGenerator elementGenerator = new DeleteByPrimaryKeyElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addUpdateByExampleElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateUpdateByExampleSelective()
                && (hasMutationCacheTargets()
                || relationConfigurations.stream().anyMatch(RelationGeneratorConfiguration::isEnableUpdate))) {
            AbstractServiceElementGenerator elementGenerator = new UpdateByExampleElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addUpdateByPrimaryKeyElement(TopLevelClass parentElement) {
        if (introspectedTable.getRules().generateUpdateByPrimaryKeySelective()
                && (hasMutationCacheTargets()
                || org.mybatis.generator.codegen.mybatis3.SensitiveFieldResolver.isEnabled(introspectedTable)
                || org.mybatis.generator.codegen.mybatis3.VersionCheckGenerationValidator.isEnabled(introspectedTable)
                || relationConfigurations.stream().anyMatch(RelationGeneratorConfiguration::isEnableUpdate)
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.PRE_UPDATE.name())
                || javaServiceImplGeneratorConfiguration.getEntityEvent().contains(EntityEventEnum.UPDATED.name()))) {
            AbstractServiceElementGenerator elementGenerator = new UpdateByPrimaryKeyElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private void addInnerMethodInsertUpdateElement(TopLevelClass parentElement) {
        AbstractServiceElementGenerator elementGenerator = new InnerMethodInsertUpdateElement();
        initializeAndExecuteGenerator(elementGenerator, parentElement);
    }

    private void addUpdateBySqlElement(TopLevelClass parentElement) {
        if (hasMutationCacheTargets()) {
            AbstractServiceElementGenerator elementGenerator = new UpdateBySqlElement();
            initializeAndExecuteGenerator(elementGenerator, parentElement);
        }
    }

    private boolean hasMutationCacheTargets() {
        return introspectedTable.getRules().isGenerateCachePo()
                || !CacheConfigurationResolver.mutationCacheNames(context, tc, entityType.getShortName(), false).isEmpty();
    }

    boolean addCacheAwareBaseMethodsAndConfig(TopLevelClass parentElement) {
        boolean mutationCaches = hasMutationCacheTargets();
        if (mutationCaches) {
            initializeAndExecuteGenerator(new CacheAwareBaseMethodsElement(), parentElement);
        }
        boolean cacheOperations = introspectedTable.getRules().isGenerateCachePo()
                || CacheConfigurationResolver.hasEnabledQueryCache(tc)
                || mutationCaches;
        if (cacheOperations) {
            addCacheConfig(parentElement);
        }
        return cacheOperations;
    }

    protected void initializeAndExecuteGenerator(AbstractServiceElementGenerator elementGenerator, TopLevelClass parentElement) {
        elementGenerator.setContext(context);
        elementGenerator.setIntrospectedTable(introspectedTable);
        elementGenerator.setProgressCallback(progressCallback);
        elementGenerator.setWarnings(warnings);
        elementGenerator.initGenerator();
        elementGenerator.addElements(parentElement);
    }

    /**
     * 内部类
     * 获得Service抽象类父类
     */
    private FullyQualifiedJavaType getServiceSupperType(FullyQualifiedJavaType mapperType, FullyQualifiedJavaType entityType, FullyQualifiedJavaType exampleType, AbstractIntrospectedTable introspectedTable) {
        FullyQualifiedJavaType supperType = new FullyQualifiedJavaType(getAbstractService(introspectedTable));
        supperType.addTypeArgument(mapperType);
        supperType.addTypeArgument(entityType);
        supperType.addTypeArgument(exampleType);
        return supperType;
    }

    private Field getMapperProperty() {
        String targetPackage = tc.getJavaClientGeneratorConfiguration().getTargetPackage();
        FullyQualifiedJavaType mapperType = new FullyQualifiedJavaType(String.join(".", targetPackage, tc.getDomainObjectName() + "Mapper"));
        Field mapper = new Field("mapper", mapperType);
        mapper.setFinal(true);
        mapper.setVisibility(JavaVisibility.PRIVATE);
        return mapper;
    }

    /**
     * 获得对应的操作Bean的名称
     */
    private String getTableBeanName(AbstractIntrospectedTable abstractIntrospectedTable) {
        String implClazzName = abstractIntrospectedTable.getControllerBeanName();
        return JavaBeansUtil.getFirstCharacterLowercase(implClazzName);
    }
}
