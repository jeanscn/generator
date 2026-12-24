package org.mybatis.generator.config.xml;

import com.vgosoft.core.constant.GlobalConstant;
import com.vgosoft.core.constant.SymbolConstants;
import com.vgosoft.core.constant.enums.core.QueryConditionContainsModeEnum;
import com.vgosoft.core.constant.enums.core.QueryConditionOperatorEnum;
import com.vgosoft.core.constant.enums.core.QueryConditionValueTypeEnum;
import com.vgosoft.core.constant.enums.core.QueryModesEnum;
import com.vgosoft.core.constant.enums.db.DefaultColumnNameEnum;
import com.vgosoft.core.constant.enums.db.FieldTypeEnum;
import com.vgosoft.core.constant.enums.view.HtmlDocumentTypeEnum;
import com.vgosoft.core.constant.enums.view.HtmlElementDataFormat;
import com.vgosoft.core.constant.enums.view.HtmlElementDataSourceEnum;
import com.vgosoft.core.constant.enums.view.HtmlElementTagTypeEnum;
import com.vgosoft.core.db.query.DatabaseType;
import com.vgosoft.tool.core.VBigDecimalUtil;
import com.vgosoft.tool.core.VCollectionUtil;
import com.vgosoft.tool.core.VStringUtil;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.config.*;
import org.mybatis.generator.custom.enums.RelationTypeEnum;
import org.mybatis.generator.custom.enums.ViewVoUiFrameEnum;
import org.mybatis.generator.exception.XMLParserException;
import org.mybatis.generator.internal.ObjectFactory;
import org.mybatis.generator.internal.util.JavaBeansUtil;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

import static com.vgosoft.tool.core.VBooleanUtil.isTrue;
import static com.vgosoft.tool.core.VStringUtil.*;
import static org.apache.commons.lang3.StringUtils.substringAfterLast;
import static org.apache.commons.lang3.StringUtils.substringBeforeLast;
import static org.mybatis.generator.internal.util.StringUtility.getTargetProject;
import static org.mybatis.generator.internal.util.messages.Messages.getString;

/**
 * This class parses configuration files into the new Configuration API.
 *
 * @author Jeff Butler
 */
@Slf4j
public class MyBatisGeneratorConfigurationParser {
    private final Properties extraProperties;
    /**
     * 选项型组合条件支持的控件集合，与 vgosoft-web2 的 resolveOptionControl 保持一致。
     */
    private static final Set<HtmlElementTagTypeEnum> OPTION_CONTROL_TAGS = Set.of(
            HtmlElementTagTypeEnum.RADIO, HtmlElementTagTypeEnum.SWITCH,
            HtmlElementTagTypeEnum.SELECT, HtmlElementTagTypeEnum.DROPDOWN_LIST,
            HtmlElementTagTypeEnum.CHECKBOX);

    private final Properties configurationProperties;
    private final List<String> warnings;
    private final String configurationSystemId;

    public MyBatisGeneratorConfigurationParser(Properties extraProperties,List<String> warnings) {
        this(extraProperties, warnings, null);
    }

    public MyBatisGeneratorConfigurationParser(Properties extraProperties, List<String> warnings,
                                               String configurationSystemId) {
        super();
        this.extraProperties = Objects.requireNonNullElseGet(extraProperties, Properties::new);
        configurationProperties = new Properties();
        this.warnings = warnings;
        this.configurationSystemId = configurationSystemId;
    }

    public Configuration parseConfiguration(Element rootNode)
            throws XMLParserException {

        Configuration configuration = new Configuration();

        NodeList nodeList = rootNode.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);

            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            switch (childNode.getNodeName()) {
                case "properties":
                    parseProperties(childNode);
                    break;
                case "classPathEntry":
                    parseClassPathEntry(configuration, childNode);
                    break;
                case "context":
                    parseContext(configuration, childNode);
                    break;
                default:
                    break;
            }
        }

        return configuration;
    }

    protected void parseProperties(Node node)
            throws XMLParserException {
        Properties attributes = parseAttributes(node);
        String resource = attributes.getProperty("resource");
        String url = attributes.getProperty("url");
        String path = attributes.getProperty("path");
        int sourceCount = (stringHasValue(resource) ? 1 : 0)
                + (stringHasValue(url) ? 1 : 0)
                + (stringHasValue(path) ? 1 : 0);

        if (sourceCount != 1) {
            throw new XMLParserException("The <properties> element must specify exactly one of resource, url, or path.");
        }

        ExternalPropertiesSource source;
        try {
            if (stringHasValue(resource)) {
                URL resourceUrl = ObjectFactory.getResource(resource);
                if (resourceUrl == null) {
                    throw new XMLParserException(getString(
                            "RuntimeError.15", resource));
                }
                source = new ExternalPropertiesSource(resourceUrl, resource, resource);
            } else if (stringHasValue(url)) {
                URL propertiesUrl = new URL(url);
                source = new ExternalPropertiesSource(
                        propertiesUrl, fileName(propertiesUrl.getPath()), fileName(propertiesUrl.getPath()));
            } else {
                Path propertiesPath = Path.of(path);
                if (!propertiesPath.isAbsolute()) {
                    if (!stringHasValue(configurationSystemId)) {
                        throw new XMLParserException(
                                "A relative properties path requires a file-based generator configuration.");
                    }
                    URI configurationUri = URI.create(configurationSystemId);
                    if (!"file".equalsIgnoreCase(configurationUri.getScheme())) {
                        throw new XMLParserException(
                                "A relative properties path requires a file-based generator configuration.");
                    }
                    Path configurationPath = Path.of(configurationUri);
                    Path configurationDirectory = configurationPath.getParent();
                    if (configurationDirectory == null) {
                        throw new XMLParserException(
                                "Cannot determine the generator configuration directory for a relative properties path.");
                    }
                    propertiesPath = configurationDirectory.resolve(propertiesPath);
                }
                propertiesPath = propertiesPath.normalize().toAbsolutePath();
                URL propertiesUrl = propertiesPath.toUri().toURL();
                String name = propertiesPath.getFileName().toString();
                source = new ExternalPropertiesSource(propertiesUrl, name, name);
            }

            PropertiesFileFormat format = getPropertiesFileFormat(source.fileName());
            try (InputStream inputStream = source.url().openStream()) {
                if (format == PropertiesFileFormat.YAML) {
                    parseYamlProperties(inputStream, source.description());
                } else {
                    configurationProperties.load(inputStream);
                }
            }
        } catch (XMLParserException e) {
            throw e;
        } catch (MalformedURLException | IllegalArgumentException e) {
            throw new XMLParserException("Invalid external properties source.");
        } catch (IOException e) {
            throw new XMLParserException(
                    "Could not read external properties file: " + sourceDescription(resource, url, path));
        }
    }

    private PropertiesFileFormat getPropertiesFileFormat(String fileName) throws XMLParserException {
        String normalized = fileName.toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".properties")) {
            return PropertiesFileFormat.PROPERTIES;
        }
        if (normalized.endsWith(".yml") || normalized.endsWith(".yaml")) {
            return PropertiesFileFormat.YAML;
        }
        throw new XMLParserException(
                "Unsupported external properties file extension. Use .properties, .yml, or .yaml.");
    }

    private void parseYamlProperties(InputStream inputStream, String sourceDescription) throws XMLParserException {
        Properties yamlProperties = new Properties();
        try {
            LoaderOptions loaderOptions = new LoaderOptions();
            loaderOptions.setAllowDuplicateKeys(false);
            Object yamlDocument = new Yaml(new SafeConstructor(loaderOptions)).load(inputStream);
            if (!(yamlDocument instanceof Map<?, ?> yamlMap)) {
                throw new XMLParserException("YAML properties file must contain a mapping: " + sourceDescription);
            }
            Set<Object> ancestors = Collections.newSetFromMap(new IdentityHashMap<>());
            flattenYamlProperties(yamlMap, "", yamlProperties, sourceDescription, ancestors);
        } catch (YAMLException e) {
            throw new XMLParserException("Invalid YAML properties file: " + sourceDescription);
        }
        configurationProperties.putAll(yamlProperties);
    }

    private void flattenYamlProperties(Map<?, ?> yamlMap, String prefix, Properties properties,
                                       String sourceDescription, Set<Object> ancestors) throws XMLParserException {
        if (!ancestors.add(yamlMap)) {
            throw new XMLParserException("Recursive YAML aliases are not supported: " + sourceDescription);
        }
        try {
            for (Map.Entry<?, ?> entry : yamlMap.entrySet()) {
                if (!(entry.getKey() instanceof String key) || key.isBlank()) {
                    throw new XMLParserException("YAML property keys must be non-empty strings: " + sourceDescription);
                }
                String propertyName = prefix.isEmpty() ? key : prefix + "." + key;
                Object value = entry.getValue();
                if (value instanceof Map<?, ?> childMap) {
                    flattenYamlProperties(childMap, propertyName, properties, sourceDescription, ancestors);
                } else if (value instanceof List<?> values) {
                    flattenYamlList(values, propertyName, properties, sourceDescription, ancestors);
                } else {
                    putYamlProperty(properties, propertyName, value, sourceDescription);
                }
            }
        } finally {
            ancestors.remove(yamlMap);
        }
    }

    private void flattenYamlValue(Object value, String propertyName, Properties properties,
                                  String sourceDescription, Set<Object> ancestors) throws XMLParserException {
        if (value instanceof Map<?, ?> childMap) {
            flattenYamlProperties(childMap, propertyName, properties, sourceDescription, ancestors);
        } else if (value instanceof List<?> values) {
            flattenYamlList(values, propertyName, properties, sourceDescription, ancestors);
        } else {
            putYamlProperty(properties, propertyName, value, sourceDescription);
        }
    }

    private void flattenYamlList(List<?> values, String propertyName, Properties properties,
                                 String sourceDescription, Set<Object> ancestors) throws XMLParserException {
        if (!ancestors.add(values)) {
            throw new XMLParserException("Recursive YAML aliases are not supported: " + sourceDescription);
        }
        try {
            for (int i = 0; i < values.size(); i++) {
                flattenYamlValue(values.get(i), propertyName + "[" + i + "]", properties, sourceDescription, ancestors);
            }
        } finally {
            ancestors.remove(values);
        }
    }

    private void putYamlProperty(Properties properties, String propertyName, Object value,
                                 String sourceDescription) throws XMLParserException {
        if (properties.containsKey(propertyName)) {
            throw new XMLParserException("YAML property keys resolve to a duplicate name: " + sourceDescription);
        }
        properties.setProperty(propertyName, value == null ? "" : String.valueOf(value));
    }

    private String sourceDescription(String resource, String url, String path) {
        String source = stringHasValue(path) ? path : stringHasValue(resource) ? resource : url;
        return stringHasValue(source) ? fileName(source) : "external properties source";
    }

    private String fileName(String source) {
        String normalized = source.replace('\\', '/');
        int queryIndex = normalized.indexOf('?');
        if (queryIndex >= 0) {
            normalized = normalized.substring(0, queryIndex);
        }
        int separator = normalized.lastIndexOf('/');
        return separator >= 0 ? normalized.substring(separator + 1) : normalized;
    }

    /**
     * 外部属性文件支持的内容格式。
     *
     * @author vgosoft-agent
     */
    private enum PropertiesFileFormat {
        PROPERTIES,
        YAML
    }

    /**
     * 外部属性文件的读取位置与格式识别名称。
     *
     * @author vgosoft-agent
     */
    private record ExternalPropertiesSource(URL url, String fileName, String description) {
    }

    private void parseContext(Configuration configuration, Node node) throws XMLParserException {

        Properties attributes = parseAttributes(node);
        String defaultModelType = attributes.getProperty("defaultModelType");
        String targetRuntime = attributes.getProperty("targetRuntime");
        String introspectedColumnImpl = attributes
                .getProperty("introspectedColumnImpl");
        String id = attributes.getProperty("id");

        ModelType mt = defaultModelType == null ? null : ModelType
                .getModelType(defaultModelType);

        Context context = new Context(mt);
        context.setId(id);
        if (stringHasValue(introspectedColumnImpl)) {
            context.setIntrospectedColumnImpl(introspectedColumnImpl);
        }
        if (stringHasValue(targetRuntime)) {
            context.setTargetRuntime(targetRuntime);
        }

        String appKeyword = attributes.getProperty(PropertyRegistry.CONTEXT_APPLICATION_KEYWORD);
        context.setAppKeyword(appKeyword);

        String moduleKeyword = attributes.getProperty(PropertyRegistry.CONTEXT_MODULE_KEYWORD);
        context.setModuleKeyword(moduleKeyword);

        String moduleName = attributes.getProperty(PropertyRegistry.CONTEXT_MODULE_NAME);
        context.setModuleName(moduleName);

        context.setParentMenuId(attributes.getProperty("parentMenuId"));
        String integrateSpringSecurity = attributes.getProperty(PropertyRegistry.CONTEXT_INTEGRATE_SPRING_SECURITY);
        context.setIntegrateSpringSecurity(!stringHasValue(integrateSpringSecurity) || Boolean.parseBoolean(integrateSpringSecurity));
        String forceUpdateScalableElement = attributes.getProperty(PropertyRegistry.CONTEXT_FORCE_UPDATE_SCALABLE_ELEMENT);
        context.setForceUpdateScalableElement(stringHasValue(forceUpdateScalableElement) && Boolean.parseBoolean(forceUpdateScalableElement));
        String jdkVersion = attributes.getProperty("jdkVersion", "11");
        context.setJdkVersion(Integer.parseInt(jdkVersion));

        String vueEndProjectPath = attributes.getProperty("vueEndProjectPath");
        if (stringHasValue(vueEndProjectPath)) {
            context.setVueEndProjectPath(vueEndProjectPath);
        }

        String onlyTables = attributes.getProperty("onlyTables");
        if (stringHasValue(onlyTables)) {
            context.setOnlyTablesGenerate(splitToList(onlyTables));
        }

        String updateModuleData = attributes.getProperty("updateModuleData", "false");
        context.setUpdateModuleData(Boolean.parseBoolean(updateModuleData));

        String updateMenuData = attributes.getProperty("updateMenuData", "false");
        context.setUpdateMenuData(Boolean.parseBoolean(updateMenuData));

        configuration.addContext(context);

        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);

            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(context, childNode);
                    break;
                case "plugin":
                    parsePlugin(context, childNode);
                    break;
                case "commentGenerator":
                    parseCommentGenerator(context, childNode);
                    break;
                case "jdbcConnection":
                    parseJdbcConnection(context, childNode);
                    break;
                case "connectionFactory":
                    parseConnectionFactory(context, childNode);
                    break;
                case "javaModelGenerator":
                    parseJavaModelGenerator(context, childNode);
                    break;
                case "javaTypeResolver":
                    parseJavaTypeResolver(context, childNode);
                    break;
                case "sqlMapGenerator":
                    parseSqlMapGenerator(context, childNode);
                    break;
                case "javaClientGenerator":
                    parseJavaClientGenerator(context, childNode);
                    break;
                case "reusableElements":
                    parseReusableElementsConfiguration(context, childNode);
                    break;
                case "table":
                    parseTable(context, childNode);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName(), context.getId()));
                    log.warn(getString("Warning.21", childNode.getNodeName(), context.getId()));
                    break;
            }
        }

        String failFast = context.getProperty(PropertyRegistry.CONTEXT_ROOT_CLASS_SCHEMA_SYNCHRONIZATION_FAIL_FAST);
        if (stringHasValue(failFast)) {
            if (!"true".equalsIgnoreCase(failFast) && !"false".equalsIgnoreCase(failFast)) {
                throw new XMLParserException(PropertyRegistry.CONTEXT_ROOT_CLASS_SCHEMA_SYNCHRONIZATION_FAIL_FAST
                        + " 属性仅支持 true 或 false，当前值：" + failFast);
            }
            context.setRootClassSchemaSynchronizationFailFast(Boolean.parseBoolean(failFast));
        }
    }

    private void parseReusableElementsConfiguration(Context context, Node node) {
        ReusableElementsConfiguration reusableElementsConfiguration = context.getReusableElementsConfiguration();
        Properties attributes = parseAttributes(node);
        String excludedTables = attributes.getProperty("excludedTables");
        if (stringHasValue(excludedTables)) {
            reusableElementsConfiguration.setExcludedTables(splitToSet(excludedTables));
        }

        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);

            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(reusableElementsConfiguration, childNode);
                    break;
                case "htmlElementDescriptor":
                case "htmlSwitchDescriptor":
                case "htmlTableSelectDescriptor":
                case PropertyRegistry.ELEMENT_HTML_MARKDOWN_DESCRIPTOR:
                    HtmlElementDescriptor htmlElementDescriptor = parseHtmlElementDescriptor(childNode);
                    if (htmlElementDescriptor != null) {
                        // switch/tableSelect/markDown 描述元素没有 tagType 属性时按元素类型补默认值
                        if (!stringHasValue(htmlElementDescriptor.getTagType())) {
                            if ("htmlSwitchDescriptor".equals(childNode.getNodeName())) {
                                htmlElementDescriptor.setTagType(HtmlElementTagTypeEnum.SWITCH.codeName());
                            } else if ("htmlTableSelectDescriptor".equals(childNode.getNodeName())) {
                                htmlElementDescriptor.setTagType(HtmlElementTagTypeEnum.TABLE_SELECT.codeName());
                            } else if (PropertyRegistry.ELEMENT_HTML_MARKDOWN_DESCRIPTOR.equals(childNode.getNodeName())) {
                                htmlElementDescriptor.setTagType(HtmlElementTagTypeEnum.MARKDOWN.codeName());
                            }
                        }
                        reusableElementsConfiguration.getHtmlElementDescriptors().add(htmlElementDescriptor);
                    }
                    break;
                case "overridePropertyValue":
                    OverridePropertyValueGeneratorConfiguration overrideConfiguration = parseVoOverrideColumn(context, null, childNode);
                    if (overrideConfiguration != null){
                        reusableElementsConfiguration.getOverridePropertyValues().add(overrideConfiguration);
                    }
                    break;
                case "listColumnDescriptor":
                    List<ListColumnConfiguration> listColumnConfigurations = parseListColumnDescriptor(childNode);
                    reusableElementsConfiguration.getListColumnDescriptors().addAll(listColumnConfigurations);
                    break;
                case "fieldOverrides":
                    ViewFieldOverrideConfiguration viewFieldOverrideConfiguration = parseFieldOverrides(childNode);
                    reusableElementsConfiguration.getFieldOverrides().add(viewFieldOverrideConfiguration);
                    break;
                case "filterColumn":
                    FilterColumnConfiguration filterColumnConfiguration = parseFilterColumn(null,childNode);
                    reusableElementsConfiguration.getFilterColumnDescriptors().add(filterColumnConfiguration);
                    break;
                default:
                    break;
            }
        }


    }

    protected void parseSqlMapGenerator(Context context, Node node) {
        SqlMapGeneratorConfiguration sqlMapGeneratorConfiguration = new SqlMapGeneratorConfiguration();

        context.setSqlMapGeneratorConfiguration(sqlMapGeneratorConfiguration);

        Properties attributes = parseAttributes(node);
        String targetPackage = attributes.getProperty(PropertyRegistry.ANY_TARGET_PACKAGE);
        String targetProject = attributes.getProperty(PropertyRegistry.ANY_TARGET_PROJECT);

        sqlMapGeneratorConfiguration.setTargetPackage(targetPackage);
        sqlMapGeneratorConfiguration.setTargetProject(targetProject);

        parseChildNodeOnlyProperty(sqlMapGeneratorConfiguration, node);
    }

    protected void parseTable(Context context, Node node) {
        //未配置的context的必须项目，使用默认值
        context.initDefault();

        TableConfiguration tc = new TableConfiguration(context,warnings);
        Properties attributes = parseAttributes(node);
        String tableName = attributes.getProperty("tableName");
        String relationKeyColumns = attributes.getProperty("relationKeyColumns");
        if (stringHasValue(relationKeyColumns)) {
            tc.setRelationKeyColumns(splitToList(relationKeyColumns));
        }
        if (stringHasValue(tableName)) {
            tableName = removeSpaces(tableName);
        } else {
            return;
        }
        String ignore = attributes.getProperty("ignore");
        String domainObjectName = attributes.getProperty("domainObjectName");
        if (!stringHasValue(domainObjectName)) {
            domainObjectName = JavaBeansUtil.getCamelCaseString(tableName, true);
        } else {
            domainObjectName = JavaBeansUtil.getFirstCharacterUppercase(removeSpaces(domainObjectName));
        }
        //先确认是否指定了生成范围
        List<String> tables = context.getOnlyTablesGenerate();
        //未指定生成范围
        if (tables.isEmpty()) {
            //未指定忽略 则判断是否已经生成过
            if (!stringHasValue(ignore)) {
                JavaModelGeneratorConfiguration gc = context.getJavaModelGeneratorConfiguration();
                if (JavaBeansUtil.javaFileExist(gc.getTargetProject(), gc.getTargetPackage(), domainObjectName)) {
                    tc.setIgnore(true);
                    return;
                }
                tc.setIgnore(false);
            } else {
                tc.setIgnore(isTrue(ignore));
                if (Boolean.parseBoolean(ignore)) {
                    return;
                }
            }
        } else if (!tables.contains(tableName)) {
            //指定了生成范围但是未不包含当前表
            return;
        }
        context.addTableConfiguration(tc);
        //表名相关
        String catalog = attributes.getProperty("catalog");
        if (stringHasValue(catalog)) {
            tc.setCatalog(catalog);
        }
        String schema = attributes.getProperty("schema");
        if (stringHasValue(schema)) {
            tc.setSchema(schema);
        }
        if (stringHasValue(tableName)) {
            tc.setTableName(tableName);
        }
        if (stringHasValue(domainObjectName)) {
            tc.setDomainObjectName(domainObjectName);
        }
        String alias = attributes.getProperty("alias");
        if (stringHasValue(alias)) {
            tc.setAlias(removeSpaces(alias));
        }

        String tableType = attributes.getProperty("tableType");
        if (stringHasValue(tableType)) {
            tc.setTableType(tableType);
        }
        String isModules = attributes.getProperty("isModules");
        if (stringHasValue(isModules)) {
            tc.setModules(isTrue(isModules));
        }

        String validateIgnoreColumns = attributes.getProperty("validateIgnoreColumns");
        if (validateIgnoreColumns != null) {
            if (VStringUtil.isEmpty(validateIgnoreColumns)) {
                tc.setValidateIgnoreColumns(new HashSet<>());
            } else {
                tc.setValidateIgnoreColumns(splitToSet(validateIgnoreColumns));
            }
        } else {
            tc.setValidateIgnoreColumns(new HashSet<>(Arrays.asList("delete_flag", "version_", "created_", "modified_", "created_id", "modified_id")));
        }

        //service及HTML根路径
        String serviceApiBasePath = Optional.ofNullable(context.getModuleKeyword())
                .orElse(Optional.ofNullable(context.getProperty(PropertyRegistry.CONTEXT_HTML_TARGET_PACKAGE)).orElse("app"));
        tc.setServiceApiBasePath(VStringUtil.toHyphenCase(serviceApiBasePath));
        String htmlBasePath = Optional.ofNullable(context.getProperty(PropertyRegistry.CONTEXT_HTML_TARGET_PACKAGE))
                .orElse(Optional.ofNullable(context.getModuleKeyword()).orElse("html"));
        tc.setHtmlBasePath(htmlBasePath.toLowerCase());

        String enableInsert = attributes.getProperty("enableInsert");
        if (stringHasValue(enableInsert)) {
            tc.setInsertStatementEnabled(isTrue(enableInsert));
        }

        String enableSelectByPrimaryKey = attributes
                .getProperty("enableSelectByPrimaryKey");
        if (stringHasValue(enableSelectByPrimaryKey)) {
            tc.setSelectByPrimaryKeyStatementEnabled(
                    isTrue(enableSelectByPrimaryKey));
        }

        String enableSelectByExample = attributes
                .getProperty("enableSelectByExample");
        String enableSelectForUpdate = attributes.getProperty("enableSelectForUpdate");
        if (enableSelectForUpdate != null) {
            if (!"true".equals(enableSelectForUpdate) && !"false".equals(enableSelectForUpdate)) {
                throw new IllegalArgumentException("表 " + tc.getTableName()
                        + " enableSelectForUpdate 仅允许 true 或 false");
            }
            tc.setSelectForUpdateEnabled(Boolean.parseBoolean(enableSelectForUpdate));
        }
        if (stringHasValue(enableSelectByExample)) {
            tc.setSelectByExampleStatementEnabled(
                    isTrue(enableSelectByExample));
        }

        String enableUpdateByPrimaryKey = attributes
                .getProperty("enableUpdateByPrimaryKey");
        if (stringHasValue(enableUpdateByPrimaryKey)) {
            tc.setUpdateByPrimaryKeyStatementEnabled(
                    isTrue(enableUpdateByPrimaryKey));
        }

        String enableDeleteByPrimaryKey = attributes
                .getProperty("enableDeleteByPrimaryKey");
        if (stringHasValue(enableDeleteByPrimaryKey)) {
            tc.setDeleteByPrimaryKeyStatementEnabled(
                    isTrue(enableDeleteByPrimaryKey));
        }

        String enableDeleteByExample = attributes
                .getProperty("enableDeleteByExample");
        if (stringHasValue(enableDeleteByExample)) {
            tc.setDeleteByExampleStatementEnabled(
                    isTrue(enableDeleteByExample));
        }

        String enableCountByExample = attributes
                .getProperty("enableCountByExample");
        if (stringHasValue(enableCountByExample)) {
            tc.setCountByExampleStatementEnabled(
                    isTrue(enableCountByExample));
        }

        String enableUpdateByExample = attributes
                .getProperty("enableUpdateByExample");
        if (stringHasValue(enableUpdateByExample)) {
            tc.setUpdateByExampleStatementEnabled(
                    isTrue(enableUpdateByExample));
        }

        String enableUpdateBatch = attributes.getProperty(PropertyRegistry.TABLE_ENABLE_UPDATE_BATCH);
        if (stringHasValue(enableUpdateBatch)) {
            tc.setUpdateBatchStatementEnabled(Boolean.parseBoolean(enableUpdateBatch));
        }

        String enableInsertBatch = attributes.getProperty(PropertyRegistry.TABLE_ENABLE_INSERT_BATCH);
        if (stringHasValue(enableInsertBatch)) {
            tc.setInsertBatchStatementEnabled(Boolean.parseBoolean(enableInsertBatch));
        }

        String enableInsertOrUpdate = attributes.getProperty(PropertyRegistry.TABLE_ENABLE_INSERT_OR_UPDATE);
        if (stringHasValue(enableInsertOrUpdate)) {
            tc.setInsertOrUpdateStatementEnabled(Boolean.parseBoolean(enableInsertOrUpdate));
        }

        String enableFileUpload = attributes.getProperty(PropertyRegistry.TABLE_ENABLE_FILE_UPLOAD);
        if (stringHasValue(enableFileUpload)) {
            tc.setFileUploadStatementEnabled(Boolean.parseBoolean(enableFileUpload));
        }

        String enableAtomicIncrement = attributes.getProperty(PropertyRegistry.TABLE_ENABLE_ATOMIC_INCREMENT);
        if (stringHasValue(enableAtomicIncrement)) {
            tc.setAtomicIncrementStatementEnabled(Boolean.parseBoolean(enableAtomicIncrement));
        }

        String selectByPrimaryKeyQueryId = attributes
                .getProperty("selectByPrimaryKeyQueryId");
        if (stringHasValue(selectByPrimaryKeyQueryId)) {
            tc.setSelectByPrimaryKeyQueryId(selectByPrimaryKeyQueryId);
        }

        String selectByExampleQueryId = attributes
                .getProperty("selectByExampleQueryId");
        if (stringHasValue(selectByExampleQueryId)) {
            tc.setSelectByExampleQueryId(selectByExampleQueryId);
        }

        String modelType = attributes.getProperty("modelType");
        if (stringHasValue(modelType)) {
            tc.setConfiguredModelType(modelType);
        }

        //避免通配符，设置为true可以帮助抵御SQL注入
        String escapeWildcards = attributes.getProperty("escapeWildcards");
        if (stringHasValue(escapeWildcards)) {
            tc.setWildcardEscapingEnabled(isTrue(escapeWildcards));
        }

        String delimitIdentifiers = attributes
                .getProperty("delimitIdentifiers");
        if (stringHasValue(delimitIdentifiers)) {
            tc.setDelimitIdentifiers(isTrue(delimitIdentifiers));
        }

        String delimitAllColumns = attributes.getProperty("delimitAllColumns");
        if (stringHasValue(delimitAllColumns)) {
            tc.setAllColumnDelimitingEnabled(isTrue(delimitAllColumns));
        }

        String mapperName = attributes.getProperty("mapperName");
        if (stringHasValue(mapperName)) {
            tc.setMapperName(mapperName);
        }

        String sqlProviderName = attributes.getProperty("sqlProviderName");
        if (stringHasValue(sqlProviderName)) {
            tc.setSqlProviderName(sqlProviderName);
        }

        String enableDropTables = attributes.getProperty("enableDropTables");
        if (stringHasValue(enableDropTables)) {
            tc.setEnableDropTables(splitToSet(enableDropTables));
        }

        String cleanAllGeneratedElements = attributes.getProperty("cleanAllGeneratedElements");
        if (stringHasValue(cleanAllGeneratedElements)) {
            tc.setCleanAllGeneratedElements(Boolean.parseBoolean(cleanAllGeneratedElements));
        }


        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);

            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(tc, childNode);
                    break;
                case "columnOverride":
                    parseColumnOverride(tc, childNode);
                    break;
                case "sensitiveCheck":
                    Properties sensitiveAttributes = parseAttributes(childNode);
                    try {
                        tc.getSensitiveCheckConfigurations().add(new SensitiveCheckConfiguration(
                                sensitiveAttributes.getProperty("columns"),
                                sensitiveAttributes.getProperty("enable"),
                                sensitiveAttributes.getProperty("strategy"),
                                sensitiveAttributes.getProperty("contentType")));
                    } catch (IllegalArgumentException exception) {
                        throw new IllegalArgumentException("表 " + tc.getTableName() + "：" + exception.getMessage(), exception);
                    }
                    break;
                case "ignoreColumn":
                    parseIgnoreColumn(tc, childNode);
                    break;
                case "ignoreColumnsByRegex":
                    parseIgnoreColumnByRegex(tc, childNode);
                    break;
                case "generatedKey":
                    parseGeneratedKey(tc, childNode);
                    break;
                case "domainObjectRenamingRule":
                    parseDomainObjectRenamingRule(tc, childNode);
                    break;
                case "columnRenamingRule":
                    parseColumnRenamingRule(tc, childNode);
                    break;
                case ("overridePropertyValue"):
                    tc.addOverridePropertyConfigurations(parseVoOverrideColumn(context, tc, childNode));
                    break;
                case ("additionalProperty"):
                    tc.addAdditionalPropertyConfigurations(parseAdditionalProperty(context, tc, childNode));
                    break;
                case "selectByTable":
                    parseSelectByTable(tc, childNode);
                    break;
                case "selectByColumn":
                    parseSelectByColumn(tc, childNode);
                    break;
                case "selectBySqlMethod":
                    parseSelectBySqlMethod(tc, childNode);
                    break;
                case "javaModelAssociation":
                    parseJavaModelRelation(tc, childNode, RelationTypeEnum.association);
                    break;
                case "javaModelCollection":
                    parseJavaModelRelation(tc, childNode, RelationTypeEnum.collection);
                    break;
                case "generateHtml":
                    parseHtml(context, tc, childNode);
                    break;
                case "generateService":
                    parseGenerateService(context, tc, childNode);
                    break;
                case "generateController":
                    parseGenerateController(context, tc, childNode);
                    break;
                case "generateDao":
                    parseGenerateDao(context, tc, childNode);
                    break;
                case "generateModel":
                    parseGenerateModel(context, tc, childNode);
                    break;
                case "generateSqlMap":
                    parseGenerateSqlMap(context, tc, childNode);
                    break;
                case "generateSqlSchema":
                    parseGenerateSqlSchema(context, tc, childNode);
                    break;
                case "generateVo":
                    parseVo(context, tc, childNode);
                    break;
                case "generateCachePo":
                    parseGenerateCachePo(context, tc, childNode);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName(), context.getId()));
                    log.warn(getString("Warning.21", childNode.getNodeName(), context.getId()));
                    break;
            }
        }
        // 计算目标数据方言配置
        String contextProperty = context.getProperty(PropertyRegistry.ANY_PROPERTY_ADDITIONAL_DB_TYPES);
        String currentProperty = tc.getProperty(PropertyRegistry.ANY_PROPERTY_ADDITIONAL_DB_TYPES);
        if (VStringUtil.stringHasValue(contextProperty)|| VStringUtil.stringHasValue(currentProperty)) {
            if (VStringUtil.stringHasValue(contextProperty)) {
                contextProperty = contextProperty.toLowerCase();
            } else {
                contextProperty = "";
            }
            if (VStringUtil.stringHasValue(currentProperty)) {
                currentProperty = currentProperty.toLowerCase();
            } else {
                currentProperty = "";
            }
            Set<String> dbTypes = splitToSet(currentProperty + SymbolConstants.COMMA + contextProperty);
            dbTypes.forEach(dbType -> {
                if (VStringUtil.stringHasValue(dbType)) {
                    DatabaseType type = DatabaseType.getType(dbType);
                    if (type != null) {
                        tc.getAdditionalDbTypes().add(type);
                    }
                }
            });
        }
        //如果未指定，则设置缺省父类
        if (tc.getProperty("rootClass") == null) {
            tc.addProperty("rootClass", "com.vgosoft.core.entity.abs.AbstractEntity");
        }
        //如果未指定，则设置JavaModelGenerator默认值
        if (tc.getJavaModelGeneratorConfiguration() == null) {
            JavaModelGeneratorConfiguration modelConfiguration = getJavaModelGeneratorConfiguration(context);
            tc.setJavaModelGeneratorConfiguration(modelConfiguration);
        }
        //如果未指定，则设置JavaClientGenerator默认值
        if (tc.getSqlMapGeneratorConfiguration() == null) {
            SqlMapGeneratorConfiguration sqlMapGeneratorConfiguration = getSqlMapGeneratorConfiguration(context);
            tc.setSqlMapGeneratorConfiguration(sqlMapGeneratorConfiguration);
        }

        //如果未指定，则设置SqlSchemaGenerator默认值
        if (tc.getSqlSchemaGeneratorConfiguration() == null) {
            SqlSchemaGeneratorConfiguration configuration = new SqlSchemaGeneratorConfiguration(context, tc);
            configuration.setGenerate(true);
            configuration.setBaseTargetPackage(context.getJavaModelGeneratorConfiguration().getBaseTargetPackage());
            tc.setSqlSchemaGeneratorConfiguration(configuration);
        }
        //如果未指定，则设置JavaModelGenerator默认值
        if (tc.getJavaServiceGeneratorConfiguration() == null) {
            JavaServiceGeneratorConfiguration config = new JavaServiceGeneratorConfiguration(context);
            config.setGenerate(true);
            config.setSubTargetPackage("service");
            config.setBaseTargetPackage(context.getJavaModelGeneratorConfiguration().getBaseTargetPackage());
            JavaServiceImplGeneratorConfiguration configImpl = new JavaServiceImplGeneratorConfiguration(context);
            configImpl.setGenerate(true);
            configImpl.setSubTargetPackage("service.impl");
            configImpl.setGenerateUnitTest(false);
            configImpl.setBaseTargetPackage(context.getJavaModelGeneratorConfiguration().getBaseTargetPackage());
            if (context.getJavaModelGeneratorConfiguration().getTargetPackage() != null) {
                String baseTargetPackage = substringBeforeLast(context.getJavaModelGeneratorConfiguration().getTargetPackage(), ".");
                config.setBaseTargetPackage(baseTargetPackage);
                configImpl.setBaseTargetPackage(baseTargetPackage);
            }
            configImpl.setNoServiceAnnotation(false);
            if (context.getJavaModelGeneratorConfiguration().getTargetProject() != null) {
                String targetProject = context.getJavaModelGeneratorConfiguration().getTargetProject();
                config.setTargetProject(getTargetProject(targetProject));
                configImpl.setTargetProject(getTargetProject(targetProject));
            }
            tc.setJavaServiceGeneratorConfiguration(config);
            tc.setJavaServiceImplGeneratorConfiguration(configImpl);
        }
        //如果未指定，则设置generateDao默认值
        if (tc.getJavaClientGeneratorConfiguration() == null) {
            JavaClientGeneratorConfiguration configuration = new JavaClientGeneratorConfiguration(context);
            configuration.setGenerate(true);
            tc.setJavaClientGeneratorConfiguration(configuration);
        }
        //如果未指定，则设置generateController默认值
        if (tc.getJavaControllerGeneratorConfiguration() == null) {
            JavaControllerGeneratorConfiguration configuration = new JavaControllerGeneratorConfiguration(context, tc);
            configuration.setGenerate(tc.getHtmlMapGeneratorConfigurations().stream().anyMatch(c -> stringHasValue(c.getViewPath())));
            configuration.setGenerateUnitTest(false);
            tc.setJavaControllerGeneratorConfiguration(configuration);
        }
        //如果未指定，则设置generateVo默认值
        if (tc.getVoGeneratorConfiguration() == null) {
            VoGeneratorConfiguration configuration = new VoGeneratorConfiguration(context, tc);
            configuration.setGenerate(false);
            tc.setVoGeneratorConfiguration(configuration);
        }
        //如果未指定，则设置generateCachePo默认值
        if (tc.getVoCacheGeneratorConfiguration() == null) {
            VoCacheGeneratorConfiguration configuration = new VoCacheGeneratorConfiguration(context, tc);
            configuration.setGenerate(false);
            tc.setVoCacheGeneratorConfiguration(configuration);
        }
    }

    private static SqlMapGeneratorConfiguration getSqlMapGeneratorConfiguration(Context context) {
        SqlMapGeneratorConfiguration sqlMapGeneratorConfiguration = new SqlMapGeneratorConfiguration();
        sqlMapGeneratorConfiguration.setGenerate(true);
        sqlMapGeneratorConfiguration.setTargetPackage(context.getSqlMapGeneratorConfiguration().getTargetPackage());
        sqlMapGeneratorConfiguration.setTargetProject(context.getSqlMapGeneratorConfiguration().getTargetProject());
        sqlMapGeneratorConfiguration.setBaseTargetPackage(context.getJavaModelGeneratorConfiguration().getBaseTargetPackage());
        return sqlMapGeneratorConfiguration;
    }

    private static JavaModelGeneratorConfiguration getJavaModelGeneratorConfiguration(Context context) {
        JavaModelGeneratorConfiguration modelConfiguration = new JavaModelGeneratorConfiguration();
        //继承context的配置
        JavaModelGeneratorConfiguration contextConfiguration = context.getJavaModelGeneratorConfiguration();
        modelConfiguration.setTargetPackage(contextConfiguration.getTargetPackage());
        modelConfiguration.setTargetProject(contextConfiguration.getTargetProject());
        modelConfiguration.setBaseTargetPackage(contextConfiguration.getBaseTargetPackage());
        modelConfiguration.setTargetPackageGen(contextConfiguration.getTargetPackageGen());
        modelConfiguration.setGenerate(true);
        modelConfiguration.setBaseTargetPackage(context.getJavaModelGeneratorConfiguration().getBaseTargetPackage());
        return modelConfiguration;
    }

    private void parseColumnOverride(TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        String column = attributes.getProperty("column");

        ColumnOverride co = new ColumnOverride(column);

        String property = attributes.getProperty("property");
        if (stringHasValue(property)) {
            co.setJavaProperty(property);
        }

        String javaType = attributes.getProperty("javaType");
        if (stringHasValue(javaType)) {
            co.setJavaType(javaType);
        }

        String jdbcType = attributes.getProperty("jdbcType");
        if (stringHasValue(jdbcType)) {
            co.setJdbcType(jdbcType);
        }

        String typeHandler = attributes.getProperty("typeHandler");
        if (stringHasValue(typeHandler)) {
            co.setTypeHandler(typeHandler);
        }

        String delimitedColumnName = attributes
                .getProperty("delimitedColumnName");
        if (stringHasValue(delimitedColumnName)) {
            co.setColumnNameDelimited(isTrue(delimitedColumnName));
        }

        String isGeneratedAlways = attributes.getProperty("isGeneratedAlways");
        if (stringHasValue(isGeneratedAlways)) {
            co.setGeneratedAlways(Boolean.parseBoolean(isGeneratedAlways));
        }
        boolean required = isTrue(attributes.getProperty("required"));
        co.setRequired(required);
        String maxLength = attributes.getProperty("maxLength");
        if (stringHasValue(maxLength)) {
            co.setMaxLength(Integer.parseInt(maxLength));
        }
        String minLength = attributes.getProperty("minLength");
        if (stringHasValue(minLength)) {
            co.setMinLength(Integer.parseInt(minLength));
        }

        String columnComment = attributes.getProperty("columnComment");
        if (stringHasValue(columnComment)) {
            co.setColumnComment(columnComment);
        }
        String columnSubComment = attributes.getProperty("columnSubComment");
        if (stringHasValue(columnSubComment)) {
            co.setColumnSubComment(columnSubComment);
        }
        String multiValue = attributes.getProperty("multiValue");
        if (stringHasValue(multiValue)) {
            co.setMultiValue(isTrue(multiValue));
        }
        String explicitNull = attributes.getProperty("explicitNull");
        if (explicitNull != null) {
            if (!"true".equals(explicitNull) && !"false".equals(explicitNull)) {
                throw new IllegalArgumentException("列 " + column + " 的 explicitNull 只能为 true 或 false");
            }
            co.setExplicitNull(Boolean.parseBoolean(explicitNull));
        }
        String headerAlign = attributes.getProperty("headerAlign");
        if (stringHasValue(headerAlign)) {
            co.setHeaderAlign(headerAlign);
        }
        String align = attributes.getProperty("align");
        if (stringHasValue(align)) {
            co.setAlign(align);
        }
        parseChildNodeOnlyProperty(co, node);
        tc.addColumnOverride(co);
    }

    private void parseGeneratedKey(TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        String column = attributes.getProperty("column");
        boolean identity = isTrue(attributes.getProperty("identity"));
        String sqlStatement = attributes.getProperty("sqlStatement");
        String type = attributes.getProperty("type");
        GeneratedKey gk = new GeneratedKey(column, sqlStatement, identity, type);

        tc.setGeneratedKey(gk);
    }

    private void parseIgnoreColumn(TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        String column = attributes.getProperty("column");
        String delimitedColumnName = attributes
                .getProperty("delimitedColumnName");

        IgnoredColumn ic = new IgnoredColumn(column);

        if (stringHasValue(delimitedColumnName)) {
            ic.setColumnNameDelimited(isTrue(delimitedColumnName));
        }

        tc.addIgnoredColumn(ic);
    }

    private void parseIgnoreColumnByRegex(TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        String pattern = attributes.getProperty("pattern");

        IgnoredColumnPattern icPattern = new IgnoredColumnPattern(pattern);

        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);

            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            if ("except".equals(childNode.getNodeName())) {
                parseException(icPattern, childNode);
            }
        }

        tc.addIgnoredColumnPattern(icPattern);
    }

    private void parseException(IgnoredColumnPattern icPattern, Node node) {
        Properties attributes = parseAttributes(node);
        String column = attributes.getProperty("column");
        String delimitedColumnName = attributes
                .getProperty("delimitedColumnName");

        IgnoredColumnException exception = new IgnoredColumnException(column);

        if (stringHasValue(delimitedColumnName)) {
            exception.setColumnNameDelimited(isTrue(delimitedColumnName));
        }

        icPattern.addException(exception);
    }

    private void parseDomainObjectRenamingRule(TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        String searchString = attributes.getProperty("searchString");
        String replaceString = attributes.getProperty("replaceString");

        DomainObjectRenamingRule dorr = new DomainObjectRenamingRule();

        dorr.setSearchString(searchString);

        if (stringHasValue(replaceString)) {
            dorr.setReplaceString(replaceString);
        }

        tc.setDomainObjectRenamingRule(dorr);
    }

    private void parseColumnRenamingRule(TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        String searchString = attributes.getProperty("searchString");
        String replaceString = attributes.getProperty("replaceString");

        ColumnRenamingRule crr = new ColumnRenamingRule();

        crr.setSearchString(searchString);

        if (stringHasValue(replaceString)) {
            crr.setReplaceString(replaceString);
        }

        tc.setColumnRenamingRule(crr);
    }

    private void parseSelectByTable(TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        String table = attributes.getProperty("table");
        String thisColumn = attributes.getProperty("thisColumn");
        String otherColumn = attributes.getProperty("otherColumn");
        String methodSuffix = attributes.getProperty("methodSuffix");
        String returnType = attributes.getProperty("returnType");
        SelectByTableGeneratorConfiguration selectByTableGeneratorConfiguration = new SelectByTableGeneratorConfiguration();
        selectByTableGeneratorConfiguration.setTableName(table);
        selectByTableGeneratorConfiguration.setPrimaryKeyColumn(thisColumn);
        selectByTableGeneratorConfiguration.setOtherPrimaryKeyColumn(otherColumn);
        selectByTableGeneratorConfiguration.setMethodSuffix(methodSuffix);
        selectByTableGeneratorConfiguration.setRelationIdKey(attributes.getProperty("relationIdKey"));

        String orderByClause = attributes.getProperty("orderByClause");
        if (stringHasValue(orderByClause)) {
            selectByTableGeneratorConfiguration.setOrderByClause(orderByClause);
        }
        String additionClause = attributes.getProperty("additionClause");
        if (stringHasValue(additionClause)) {
            selectByTableGeneratorConfiguration.setAdditionCondition(additionClause);
        }
        if (stringHasValue(returnType)) {
            selectByTableGeneratorConfiguration.setReturnTypeParam(returnType);
        }
        String enableSplit = attributes.getProperty("enableSplit");
        if (stringHasValue(enableSplit)) {
            selectByTableGeneratorConfiguration.setEnableSplit(Boolean.parseBoolean(enableSplit));
        }
        String enableUnion = attributes.getProperty("enableUnion");
        if (stringHasValue(enableUnion)) {
            selectByTableGeneratorConfiguration.setEnableUnion(Boolean.parseBoolean(enableUnion));
        }

        String parameterType = attributes.getProperty("parameterType");
        if (stringHasValue(parameterType)) {
            selectByTableGeneratorConfiguration.setParameterType(parameterType);
        }

        //计算子元素
        NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node childNode = childNodes.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            if (childNode.getNodeName().equals(PropertyRegistry.ELEMENT_ENABLE_CACHE)) {
                EnableCacheConfiguration enableCacheConfiguration = parseEnableCache(childNode);
                selectByTableGeneratorConfiguration.getCacheConfigurationList().add(enableCacheConfiguration);
            }
        }
        tc.addSelectByTableGeneratorConfiguration(selectByTableGeneratorConfiguration);
    }

    private EnableCacheConfiguration parseEnableCache(Node node) {
        EnableCacheConfiguration enableCacheConfiguration = new EnableCacheConfiguration();
        Properties attributes = parseAttributes(node);
        String enableCache = attributes.getProperty("enableCache", attributes.getProperty("enable"));
        if (stringHasValue(enableCache)) {
            enableCacheConfiguration.setEnableCache(Boolean.parseBoolean(enableCache));
        }
        String cacheNames = attributes.getProperty("cacheNames");
        if (stringHasValue(cacheNames)) {
            enableCacheConfiguration.setCacheNames(splitToList(cacheNames));
        }
        return enableCacheConfiguration;
    }

    private void parseSelectByColumn(TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        String column = attributes.getProperty("column");
        String orderByClause = attributes.getProperty("orderByClause");
        String returnType = attributes.getProperty("returnType");
        SelectByColumnGeneratorConfiguration selectByColumnGeneratorConfiguration = new SelectByColumnGeneratorConfiguration();
        selectByColumnGeneratorConfiguration.setColumnNames(splitToList(column));
        selectByColumnGeneratorConfiguration.setOrderByClause(orderByClause);
        if (stringHasValue(returnType)) {
            selectByColumnGeneratorConfiguration.setReturnTypeParam(returnType);
        }
        String parameterType = attributes.getProperty("parameterType");
        if (stringHasValue(parameterType)) {
            selectByColumnGeneratorConfiguration.setParameterType(parameterType);
        }
        String enableDelete = attributes.getProperty("enableDelete", "false");
        selectByColumnGeneratorConfiguration.setEnableDelete(Boolean.parseBoolean(enableDelete));
        String genControllerMethod = attributes.getProperty("genControllerMethod", "false");
        selectByColumnGeneratorConfiguration.setGenControllerMethod(Boolean.parseBoolean(genControllerMethod));
        parseChildNodeOnlyProperty(selectByColumnGeneratorConfiguration, node);
        selectByColumnGeneratorConfiguration.isLogicalDelete();
        tc.addSelectByColumnGeneratorConfiguration(selectByColumnGeneratorConfiguration);
    }

    private void parseSelectBySqlMethod(TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        SelectBySqlMethodGeneratorConfiguration configuration = new SelectBySqlMethodGeneratorConfiguration();
        String sqlMethod = attributes.getProperty("sqlMethod");
        configuration.setSqlMethod(sqlMethod);
        String parentIdColumn = attributes.getProperty("parentIdColumn");
        if (stringHasValue(parentIdColumn)) {
            configuration.setParentIdColumnName(parentIdColumn);
        } else {
            configuration.setParentIdColumnName(DefaultColumnNameEnum.PARENT_ID.columnName());
        }
        String idColumnName = attributes.getProperty("primaryKeyColumn");
        if (stringHasValue(idColumnName)) {
            configuration.setPrimaryKeyColumnName(idColumnName);
        } else {
            configuration.setPrimaryKeyColumnName(DefaultColumnNameEnum.ID.columnName());
        }
        tc.addSelectBySqlMethodGeneratorConfiguration(configuration);
    }

    private void parseJavaModelRelation(TableConfiguration tc, Node node, RelationTypeEnum relationTypeEnum) {
        RelationGeneratorConfiguration relationGeneratorConfiguration = new RelationGeneratorConfiguration();
        Properties attributes = parseAttributes(node);
        String fieldName = attributes.getProperty("fieldName");
        relationGeneratorConfiguration.setPropertyName(fieldName);
        String modelType = attributes.getProperty("modelType");
        relationGeneratorConfiguration.setModelTye(modelType);

        String voModelType = attributes.getProperty("voModelType");
        if (stringHasValue(voModelType)) {
            relationGeneratorConfiguration.setVoModelTye(voModelType);
        }
        String whereColumn = attributes.getProperty("whereColumn");
        if (stringHasValue(whereColumn)) {
            relationGeneratorConfiguration.setColumn(whereColumn);
        }
        String mapperMethod = attributes.getProperty("mapperMethod");
        if (stringHasValue(mapperMethod)) {
            relationGeneratorConfiguration.setSelect(mapperMethod);
        }
        relationGeneratorConfiguration.setType(relationTypeEnum);
        String enableInsert = attributes.getProperty("enableInsert");
        if (stringHasValue(enableInsert)) {
            relationGeneratorConfiguration.setEnableInsert(Boolean.parseBoolean(enableInsert));
        }
        String enableUpdate = attributes.getProperty("enableUpdate");
        if (stringHasValue(enableUpdate)) {
            relationGeneratorConfiguration.setEnableUpdate(Boolean.parseBoolean(enableUpdate));
        }
        String enableDelete = attributes.getProperty("enableDelete");
        if (stringHasValue(enableDelete)) {
            relationGeneratorConfiguration.setEnableDelete(Boolean.parseBoolean(enableDelete));
        }
        String enableInsertOrUpdate = attributes.getProperty("enableInsertOrUpdate");
        if (stringHasValue(enableInsertOrUpdate)) {
            relationGeneratorConfiguration.setEnableInsertOrUpdate(Boolean.parseBoolean(enableInsertOrUpdate));
        }

        String beanClass = attributes.getProperty("beanClassFullName");
        if (stringHasValue(beanClass)) {
            relationGeneratorConfiguration.setBeanClassFullName(beanClass);
        }
        String relationProperty = attributes.getProperty("relationProperty");
        if (stringHasValue(relationProperty)) {
            relationGeneratorConfiguration.setRelationProperty(relationProperty);
        }
        String relationPropertyIsBoolean = attributes.getProperty("relationPropertyIsBoolean");
        if (stringHasValue(relationPropertyIsBoolean)) {
            relationGeneratorConfiguration.setRelationPropertyIsBoolean(Boolean.parseBoolean(relationPropertyIsBoolean));
        }
        String remark = attributes.getProperty(PropertyRegistry.ELEMENT_FIELD_REMARK);
        if (stringHasValue(remark)) {
            relationGeneratorConfiguration.setRemark(remark);
        }
        String initalString = attributes.getProperty(PropertyRegistry.ELEMENT_INITIALIZATION_STRING);
        if (stringHasValue(initalString)) {
            relationGeneratorConfiguration.setInitializationString(initalString);
        }
        String importType = attributes.getProperty(PropertyRegistry.ELEMENT_IMPORT_TYPE);
        if (stringHasValue(importType)) {
            relationGeneratorConfiguration.addImportTypes(importType);
        }
        tc.addRelationGeneratorConfiguration(relationGeneratorConfiguration);
    }

    private void parseHtml(Context context, TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        HtmlGeneratorConfiguration htmlGeneratorConfiguration = new HtmlGeneratorConfiguration(context, tc);
        htmlGeneratorConfiguration.setGenerate(Boolean.parseBoolean(attributes.getProperty(PropertyRegistry.ANY_GENERATE)));
        String targetProject = Optional.ofNullable(attributes.getProperty(PropertyRegistry.ANY_TARGET_PROJECT)).orElse(
                Optional.ofNullable(context.getProperty(PropertyRegistry.CONTEXT_HTML_TARGET_PROJECT))
                        .orElse("src/main/resources/templates"));
        htmlGeneratorConfiguration.setTargetProject(targetProject);
        // 生成的viewPath路径及模板文件名
        String viewPath = attributes.getProperty(PropertyRegistry.TABLE_VIEW_PATH);
        String fullViewPath;
        String htmlTargetPackage = Optional.ofNullable(attributes.getProperty(PropertyRegistry.ANY_TARGET_PACKAGE))
                .orElse(Optional.ofNullable(context.getProperty(PropertyRegistry.CONTEXT_HTML_TARGET_PACKAGE))
                        .orElse(Optional.ofNullable(context.getModuleKeyword()).orElse("html")));
        htmlGeneratorConfiguration.setBaseTargetPackage(htmlTargetPackage);
        if (!stringHasValue(viewPath)) {
            viewPath = tc.getTableName().toLowerCase();
        }
        htmlGeneratorConfiguration.setSimpleViewPath(viewPath);
        fullViewPath = htmlTargetPackage + "/" + viewPath;
        htmlGeneratorConfiguration.setViewPath(fullViewPath);
        htmlGeneratorConfiguration.setTargetPackage(substringBeforeLast(fullViewPath, "/"));
        htmlGeneratorConfiguration.setHtmlFileName(
                String.join(".", substringAfterLast(fullViewPath, "/"), PropertyRegistry.TABLE_HTML_FIE_SUFFIX));
        String type = attributes.getProperty("type");
        if (stringHasValue(type)) {
            htmlGeneratorConfiguration.setType(HtmlDocumentTypeEnum.ofCode(type));
        }
        String title = attributes.getProperty("title");
        if (stringHasValue(title)) {
            htmlGeneratorConfiguration.setTitle(title);
        }
        String overWriteHtmlFile = attributes.getProperty(PropertyRegistry.TABLE_OVERRIDE_HTML_FILE);
        if (stringHasValue(overWriteHtmlFile)) {
            htmlGeneratorConfiguration.setOverWriteHtmlFile(Boolean.parseBoolean(overWriteHtmlFile));
        }
        String overWriteJsFile = attributes.getProperty(PropertyRegistry.TABLE_OVERRIDE_JS_FILE);
        if (stringHasValue(overWriteJsFile)) {
            htmlGeneratorConfiguration.setOverWriteJsFile(Boolean.parseBoolean(overWriteJsFile));
        }
        String overWriteCssFile = attributes.getProperty(PropertyRegistry.TABLE_OVERRIDE_CSS_FILE);
        if (stringHasValue(overWriteCssFile)) {
            htmlGeneratorConfiguration.setOverWriteCssFile(Boolean.parseBoolean(overWriteCssFile));
        }

        String aDefault = attributes.getProperty("default");
        if (stringHasValue(aDefault)) {
            htmlGeneratorConfiguration.setDefaultConfig(Boolean.parseBoolean(aDefault));
        }
        String displayMode = attributes.getProperty("displayMode");
        if (stringHasValue(displayMode)) {
            if (!HtmlGeneratorConfiguration.DISPLAY_MODE_FORM.equals(displayMode)
                    && !HtmlGeneratorConfiguration.DISPLAY_MODE_DESCRIPTIONS.equals(displayMode)) {
                throw new IllegalArgumentException("generateHtml.displayMode 仅支持 form 或 descriptions：" + displayMode);
            }
            htmlGeneratorConfiguration.setDisplayMode(displayMode);
        }

        //计算属性及子元素
        NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node childNode = childNodes.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseHtmlGeneratorProperty(htmlGeneratorConfiguration, childNode);
                    parseProperty(htmlGeneratorConfiguration, childNode);
                    break;
                case PropertyRegistry.HTML_FORM_EXTEND_DESCRIPTOR:
                case PropertyRegistry.ELEMENT_HTML_ELEMENT_DESCRIPTOR:
                    HtmlElementDescriptor htmlElementDescriptor = parseHtmlElementDescriptor(childNode);
                    htmlElementDescriptor.setHtmlGeneratorConfiguration(htmlGeneratorConfiguration);
                    if (HtmlElementTagTypeEnum.MARKDOWN.codeName().equals(htmlElementDescriptor.getTagType())
                            && HtmlDocumentTypeEnum.PRINT.equals(htmlGeneratorConfiguration.getType())) {
                        throw new IllegalArgumentException("generateHtml.type=\"print\" 不支持 tagType=\"markdown\"");
                    }
                    if (stringHasValue(htmlElementDescriptor.getName()) && stringHasValue(htmlElementDescriptor.getTagType())) {
                        htmlGeneratorConfiguration.getElementDescriptors().add(htmlElementDescriptor);
                    }
                    break;
                case PropertyRegistry.ELEMENT_HTML_TABLE_SELECT_DESCRIPTOR:
                    HtmlElementDescriptor htmlTableSelectDescriptor = parseHtmlElementDescriptor(childNode);
                    if (!stringHasValue(htmlTableSelectDescriptor.getTagType())) {
                        htmlTableSelectDescriptor.setTagType(HtmlElementTagTypeEnum.TABLE_SELECT.codeName());
                    } else {
                        htmlTableSelectDescriptor.setTagType(HtmlElementTagTypeEnum.ofCodeName(htmlTableSelectDescriptor.getTagType()).codeName());
                    }
                    htmlTableSelectDescriptor.setDataSource(HtmlElementDataSourceEnum.DICT.codeName());
                    htmlTableSelectDescriptor.setHtmlGeneratorConfiguration(htmlGeneratorConfiguration);
                    if (stringHasValue(htmlTableSelectDescriptor.getName()) && stringHasValue(htmlTableSelectDescriptor.getTagType())) {
                        htmlGeneratorConfiguration.getElementDescriptors().add(htmlTableSelectDescriptor);
                    }
                    break;
                case PropertyRegistry.ELEMENT_HTML_SWITCH_DESCRIPTOR:
                    HtmlElementDescriptor htmlSwitchDescriptor = parseHtmlElementDescriptor(childNode);
                    if (!stringHasValue(htmlSwitchDescriptor.getTagType())) {
                        htmlSwitchDescriptor.setTagType(HtmlElementTagTypeEnum.SWITCH.codeName());
                    } else {
                        htmlSwitchDescriptor.setTagType(HtmlElementTagTypeEnum.ofCodeName(htmlSwitchDescriptor.getTagType()).codeName());
                    }
                    htmlSwitchDescriptor.setHtmlGeneratorConfiguration(htmlGeneratorConfiguration);
                    if (stringHasValue(htmlSwitchDescriptor.getName()) && stringHasValue(htmlSwitchDescriptor.getTagType())) {
                        htmlGeneratorConfiguration.getElementDescriptors().add(htmlSwitchDescriptor);
                    }
                    break;
                case PropertyRegistry.ELEMENT_HTML_MARKDOWN_DESCRIPTOR:
                    HtmlElementDescriptor htmlMarkDownDescriptor = parseHtmlElementDescriptor(childNode);
                    htmlMarkDownDescriptor.setTagType(HtmlElementTagTypeEnum.MARKDOWN.codeName());
                    htmlMarkDownDescriptor.setHtmlGeneratorConfiguration(htmlGeneratorConfiguration);
                    if (HtmlDocumentTypeEnum.PRINT.equals(htmlGeneratorConfiguration.getType())) {
                        throw new IllegalArgumentException("generateHtml.type=\"print\" 不支持 htmlMarkDownDescriptor");
                    }
                    if (stringHasValue(htmlMarkDownDescriptor.getName())) {
                        htmlGeneratorConfiguration.getElementDescriptors().add(htmlMarkDownDescriptor);
                    }
                    break;
                case PropertyRegistry.ELEMENT_HTML_LAYOUT:
                    parseHtmlLayout(htmlGeneratorConfiguration, childNode);
                    break;
                case PropertyRegistry.ELEMENT_HTML_FILE_ATTACHMENT:
                    parseHtmlFileAttachment(htmlGeneratorConfiguration, childNode);
                    break;
                case PropertyRegistry.ELEMENT_APPROVAL_COMMENT:
                    parseHtmlApprovalComment(htmlGeneratorConfiguration, childNode);
                    break;
                case PropertyRegistry.ELEMENT_HTML_ELEMENT_INNER_LIST:
                    parseHtmlElementInnerList(htmlGeneratorConfiguration, childNode);
                    break;
                case (PropertyRegistry.ELEMENT_HTML_BUTTON):
                    HtmlButtonGeneratorConfiguration htmlButton = parseHtmlButton(childNode);
                    htmlGeneratorConfiguration.getHtmlButtons().add(htmlButton);
                    break;
                case "pageNavigator":
                    if (htmlGeneratorConfiguration.getPageNavigator() != null) {
                        throw new IllegalArgumentException("generateHtml 不允许重复声明 pageNavigator");
                    }
                    htmlGeneratorConfiguration.setPageNavigator(parsePageNavigator(context, htmlGeneratorConfiguration, childNode));
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName(), context.getId()));
                    log.warn(getString("Warning.21", childNode.getNodeName(), context.getId()));
                    break;
            }
        }
        if (htmlGeneratorConfiguration.getLayoutDescriptor() == null) {
            htmlGeneratorConfiguration.setLayoutDescriptor(new HtmlLayoutDescriptor());
        }
        tc.addHtmlMapGeneratorConfigurations(htmlGeneratorConfiguration);
    }

    private PageNavigatorConfiguration parsePageNavigator(
            Context context,
            HtmlGeneratorConfiguration htmlConfiguration,
            Node node) {
        if (!htmlConfiguration.isGenerate()) {
            throw new IllegalArgumentException("generateHtml.pageNavigator 要求 generate=\"true\"");
        }
        if (!stringHasValue(context.getVueEndProjectPath())) {
            throw new IllegalArgumentException("generateHtml.pageNavigator 要求 Context 配置 vueEndProjectPath");
        }
        if (HtmlDocumentTypeEnum.PRINT.equals(htmlConfiguration.getType())) {
            throw new IllegalArgumentException("generateHtml.type=\"print\" 不支持 pageNavigator");
        }

        Properties attributes = parseAttributes(node);
        if (attributes.getProperty("columns") != null) {
            throw new IllegalArgumentException("generateHtml.pageNavigator 已移除 columns 属性，请改用 includeElements");
        }
        String includeElements = attributes.getProperty("includeElements");
        if (!stringHasValue(includeElements)) {
            throw new IllegalArgumentException("generateHtml.pageNavigator 的 includeElements 不能为空");
        }

        List<String> elements = new ArrayList<>();
        Set<String> uniqueElements = new HashSet<>();
        for (String value : includeElements.split(",", -1)) {
            String element = value.trim();
            if (!stringHasValue(element)) {
                throw new IllegalArgumentException("generateHtml.pageNavigator.includeElements 含有空元素");
            }
            if (!uniqueElements.add(element)) {
                throw new IllegalArgumentException("generateHtml.pageNavigator.includeElements 不允许重复元素：" + element);
            }
            elements.add(element);
        }

        PageNavigatorConfiguration configuration = new PageNavigatorConfiguration();
        configuration.setIncludeElements(elements);

        String title = attributes.getProperty("title");
        if (title != null) {
            configuration.setTitle(title);
        }

        String trigger = attributes.getProperty("trigger", configuration.getTrigger());
        if (!Set.of("auto", "hover", "click").contains(trigger)) {
            throw new IllegalArgumentException("generateHtml.pageNavigator.trigger 仅支持 auto、hover、click");
        }
        configuration.setTrigger(trigger);

        String placement = attributes.getProperty("placement", configuration.getPlacement());
        if (!Set.of("left", "right").contains(placement)) {
            throw new IllegalArgumentException("generateHtml.pageNavigator.placement 仅支持 left、right");
        }
        configuration.setPlacement(placement);

        String theme = attributes.getProperty("theme", configuration.getTheme());
        if (!Set.of("auto", "light", "dark").contains(theme)) {
            throw new IllegalArgumentException("generateHtml.pageNavigator.theme 仅支持 auto、light、dark");
        }
        configuration.setTheme(theme);

        configuration.setOffset(parsePageNavigatorInteger(attributes, "offset", configuration.getOffset()));
        configuration.setWidth(parsePageNavigatorInteger(attributes, "width", configuration.getWidth()));
        configuration.setRailWidth(parsePageNavigatorInteger(attributes, "railWidth", configuration.getRailWidth()));
        configuration.setTickGap(parsePageNavigatorInteger(attributes, "tickGap", configuration.getTickGap()));
        if (attributes.getProperty("maxHeight") != null) {
            configuration.setMaxHeight(parsePageNavigatorInteger(attributes, "maxHeight", 0));
        }
        configuration.setEdge(parsePageNavigatorInteger(attributes, "edge", configuration.getEdge()));
        configuration.setZIndex(parsePageNavigatorInteger(attributes, "zIndex", configuration.getZIndex()));

        if (configuration.getWidth() <= 0 || configuration.getRailWidth() <= 0
                || configuration.getTickGap() <= 0
                || (configuration.getMaxHeight() != null && configuration.getMaxHeight() <= 0)
                || configuration.getEdge() < 0 || configuration.getZIndex() < 0) {
            throw new IllegalArgumentException("generateHtml.pageNavigator 的宽度、高度和间距必须为正数，edge 与 zIndex 不得小于零");
        }

        String showTitle = attributes.getProperty("showTitle");
        if (showTitle != null) {
            if (!"true".equals(showTitle) && !"false".equals(showTitle)) {
                throw new IllegalArgumentException("generateHtml.pageNavigator.showTitle 仅支持 true 或 false");
            }
            configuration.setShowTitle(Boolean.parseBoolean(showTitle));
        }

        String scrollContainer = attributes.getProperty("scrollContainer");
        if (scrollContainer != null) {
            if (!stringHasValue(scrollContainer)) {
                throw new IllegalArgumentException("generateHtml.pageNavigator.scrollContainer 不能为空白");
            }
            configuration.setScrollContainer(scrollContainer.trim());
        }

        return configuration;
    }

    private int parsePageNavigatorInteger(Properties attributes, String name, int defaultValue) {
        String value = attributes.getProperty(name);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("generateHtml.pageNavigator." + name + " 必须是整数", exception);
        }
    }

    private void parseHtmlApprovalComment(HtmlGeneratorConfiguration htmlGeneratorConfiguration, Node childNode) {
        Properties attributes = parseAttributes(childNode);
        HtmlApprovalCommentConfiguration approvalCommentConfiguration = new HtmlApprovalCommentConfiguration();
        String generate = attributes.getProperty(PropertyRegistry.ANY_GENERATE);
        if (stringHasValue(generate)) {
            approvalCommentConfiguration.setGenerate(Boolean.parseBoolean(generate));
        }
        String elementKey = attributes.getProperty("elementKey");
        if (stringHasValue(elementKey)) {
            approvalCommentConfiguration.setElementKey(elementKey);
        }
        String afterColumn = attributes.getProperty("afterColumn");
        if (stringHasValue(afterColumn)) {
            approvalCommentConfiguration.setAfterColumn(afterColumn);
        }
        String label = attributes.getProperty("label");
        if (stringHasValue(label) && !"审批意见".equals(label)) {
            approvalCommentConfiguration.setLabel(label);
        }
        String placeholder = attributes.getProperty("placeholder");
        if (stringHasValue(placeholder) && !"请输入审批意见".equals(placeholder)) {
            approvalCommentConfiguration.setPlaceholder(placeholder);
        }
        String locationTag = attributes.getProperty("locationTag");
        if (stringHasValue(locationTag) && !"审批意见".equals(locationTag)) {
            approvalCommentConfiguration.setLocationTag(locationTag);
        }
        String rows = attributes.getProperty("rows");
        if (stringHasValue(rows) && !"3".equals(rows)) {
            approvalCommentConfiguration.setRows(Integer.parseInt(rows));
        }
        String span = attributes.getProperty("span");
        if (stringHasValue(span) && !"24".equals(span)) {
            approvalCommentConfiguration.setSpan(Integer.parseInt(span));
        }
        String tips = attributes.getProperty("tips");
        if (stringHasValue(tips)) {
            approvalCommentConfiguration.setTips(tips);
        }
        htmlGeneratorConfiguration.addHtmlApprovalCommentConfiguration(approvalCommentConfiguration);
    }

    private void parseHtmlFileAttachment(HtmlGeneratorConfiguration htmlGeneratorConfiguration, Node childNode) {
        List<HtmlFileAttachmentConfiguration> attachmentConfigurations = htmlGeneratorConfiguration.getHtmlFileAttachmentConfiguration();

        HtmlFileAttachmentConfiguration htmlFileAttachmentConfiguration = new HtmlFileAttachmentConfiguration();

        Properties attributes = parseAttributes(childNode);
        String generate = attributes.getProperty(PropertyRegistry.ANY_GENERATE);

        if (stringHasValue(generate)) {
            htmlFileAttachmentConfiguration.setGenerate(Boolean.parseBoolean(generate));
        }

        String elementKey = attributes.getProperty("elementKey");
        if (stringHasValue(elementKey)) {
            htmlFileAttachmentConfiguration.setElementKey(elementKey);
        } else {
            htmlFileAttachmentConfiguration.setElementKey("upload_tmp_field" + attachmentConfigurations.size() + 1);
        }

        String multiple = attributes.getProperty("multiple");
        if (stringHasValue(multiple)) {
            htmlFileAttachmentConfiguration.setMultiple(Boolean.parseBoolean(multiple));
        }
        String type = attributes.getProperty("type");
        if (stringHasValue(type)) {
            htmlFileAttachmentConfiguration.setType(type);
        }
        String location = attributes.getProperty("location");
        if (stringHasValue(location)) {
            htmlFileAttachmentConfiguration.setLocation(location);
        }
        String limit = attributes.getProperty("limit");
        if (stringHasValue(limit)) {
            htmlFileAttachmentConfiguration.setLimit(Integer.parseInt(limit));
        }

        String tips = attributes.getProperty("tips");
        if (stringHasValue(tips)) {
            htmlFileAttachmentConfiguration.setTips(tips);
        }

        String basePath = attributes.getProperty("restBasePath");
        if (stringHasValue(basePath)) {
            htmlFileAttachmentConfiguration.setRestBasePath(basePath);
        }
        String exclusive = attributes.getProperty("exclusive");
        if (stringHasValue(exclusive)) {
            htmlFileAttachmentConfiguration.setExclusive(Boolean.parseBoolean(exclusive));
        }
        String afterColumn = attributes.getProperty("afterColumn");
        if (stringHasValue(afterColumn)) {
            htmlFileAttachmentConfiguration.setAfterColumn(afterColumn);
        }
        String label = attributes.getProperty("label");
        if (stringHasValue(label)) {
            htmlFileAttachmentConfiguration.setLabel(label);
        }
        String order = attributes.getProperty("order");
        if (stringHasValue(order)) {
            htmlFileAttachmentConfiguration.setOrder(Integer.parseInt(order));
        }
        String hideExpression = attributes.getProperty("hideExpression");
        if (stringHasValue(hideExpression)) {
            htmlFileAttachmentConfiguration.setHideExpression(hideExpression);
        }
        String disableExpression = attributes.getProperty("disableExpression");
        if (stringHasValue(disableExpression)) {
            htmlFileAttachmentConfiguration.setDisableExpression(disableExpression);
        }

        htmlGeneratorConfiguration.getHtmlFileAttachmentConfiguration().add(htmlFileAttachmentConfiguration);
    }

    private void parseHtmlElementInnerList(HtmlGeneratorConfiguration htmlGeneratorConfiguration, Node node) {
        HtmlElementInnerListConfiguration htmlElementInnerList = new HtmlElementInnerListConfiguration();
        Properties attributes = parseAttributes(node);
        String elementKey = attributes.getProperty("elementKey");
        if (stringHasValue(elementKey)) {
            htmlElementInnerList.setElementKey(elementKey);
        }
        String listKey = attributes.getProperty("listKey");
        if (stringHasValue(listKey)) {
            htmlElementInnerList.setListKey(listKey);
        }
        String label = attributes.getProperty("label");
        if (stringHasValue(label)) {
            htmlElementInnerList.setLabel(label);
        }
        String  showTitle = attributes.getProperty("showTitle");
        if (stringHasValue(showTitle)) {
            htmlElementInnerList.setShowTitle(Boolean.parseBoolean(showTitle));
        }
        String moduleKeyword = attributes.getProperty(PropertyRegistry.CONTEXT_MODULE_KEYWORD);
        if (stringHasValue(moduleKeyword)) {
            htmlElementInnerList.setModuleKeyword(moduleKeyword.toLowerCase());
        } else {
            htmlElementInnerList.setModuleKeyword(htmlGeneratorConfiguration.getContext().getModuleKeyword().toLowerCase());
        }
        String sourceBeanName = attributes.getProperty("sourceBeanName");
        if (stringHasValue(sourceBeanName)) {
            htmlElementInnerList.setSourceBeanName(sourceBeanName);
            htmlElementInnerList.setSourceBeanNameKebabCase(VStringUtil.toHyphenCase(sourceBeanName));
        }
        htmlElementInnerList.setRelationField(attributes.getProperty("relationField"));
        String sourceViewVoClass = attributes.getProperty("sourceListViewClass");
        if (stringHasValue(sourceViewVoClass)) {
            htmlElementInnerList.setSourceListViewClass(sourceViewVoClass);
        }
        String relationKey = attributes.getProperty("relationKey");
        if (stringHasValue(relationKey)) {
            htmlElementInnerList.setRelationKey(relationKey);
        }
        String sourceKeyField = attributes.getProperty("sourceKeyField");
        if (stringHasValue(sourceKeyField)) {
            htmlElementInnerList.setSourceKeyField(sourceKeyField);
        }
        String sourceRowKeyField = attributes.getProperty("sourceRowKeyField");
        if (stringHasValue(sourceRowKeyField)) {
            htmlElementInnerList.setSourceRowKeyField(sourceRowKeyField);
        }
        String tagId = attributes.getProperty("tagId");
        htmlElementInnerList.setTagId(tagId);
        String dataField = attributes.getProperty("dataField");
        if (stringHasValue(dataField)) {
            htmlElementInnerList.setDataField(dataField);
        }
        String dataUrl = attributes.getProperty("dataUrl");
        if (stringHasValue(dataUrl)) {
            htmlElementInnerList.setDataUrl(dataUrl);
        }
        String span = attributes.getProperty("span");
        if (stringHasValue(span)) {
            htmlElementInnerList.setSpan(Integer.parseInt(span));
        } else {
            htmlElementInnerList.setSpan(24);
        }
        String afterColumn = attributes.getProperty("afterColumn");
        if (stringHasValue(afterColumn)) {
            htmlElementInnerList.setAfterColumn(afterColumn);
        }
        String containerType = attributes.getProperty("containerType");
        if (stringHasValue(containerType)) {
            htmlElementInnerList.setContainerType(containerType);
        }
        String order = attributes.getProperty("order");
        if (stringHasValue(order)) {
            htmlElementInnerList.setOrder(Integer.parseInt(order));
        }
        String editMode = attributes.getProperty("editMode");
        if (stringHasValue(editMode)) {
            htmlElementInnerList.setEditMode(editMode);
        }
        String editableFields = attributes.getProperty("editableFields");
        if (stringHasValue(editableFields)) {
            htmlElementInnerList.setEditableFields(splitToSet(editableFields));
        }
        String enablePager = attributes.getProperty("enablePager");
        if (stringHasValue(enablePager)) {
            htmlElementInnerList.setEnablePager(Boolean.parseBoolean(enablePager));
        }
        String actionColumn = attributes.getProperty(PropertyRegistry.ELEMENT_ACTION_COLUMN);
        if (stringHasValue(actionColumn)) {
            htmlElementInnerList.setActionColumn(splitToList(actionColumn));
        }
        String vxeListButtons = attributes.getProperty(PropertyRegistry.ELEMENT_VXE_LIST_BUTTONS);
        if (stringHasValue(vxeListButtons)) {
            htmlElementInnerList.setVxeListButtons(splitToList(vxeListButtons));
        }
        String defaultFilterExpr = attributes.getProperty("defaultFilterExpr");
        if (stringHasValue(defaultFilterExpr)) {
            htmlElementInnerList.setDefaultFilterExpr(defaultFilterExpr);
        }
        String batchUpdateColumns = attributes.getProperty("batchUpdateColumns");
        if (stringHasValue(batchUpdateColumns)) {
            htmlElementInnerList.setBatchUpdateColumns(splitToSet(batchUpdateColumns));
        }
        String defaultSort = attributes.getProperty("defaultSort");
        if (stringHasValue(defaultSort)) {
            htmlElementInnerList.setDefaultSort(defaultSort);
        }
        String showRowNumber = attributes.getProperty("showRowNumber");
        if (stringHasValue(showRowNumber)) {
            htmlElementInnerList.setShowRowNumber(Boolean.parseBoolean(showRowNumber));
        }
        String enableEdit = attributes.getProperty("enableEdit");
        if (stringHasValue(enableEdit)) {
            htmlElementInnerList.setEnableEdit(enableEdit);
        }
        String totalRow = attributes.getProperty("totalRow");
        if (stringHasValue(totalRow)) {
            htmlElementInnerList.setTotalRow(Boolean.parseBoolean(totalRow));
        }
        String totalFields = attributes.getProperty("totalFields");
        if (stringHasValue(totalFields)) {
            htmlElementInnerList.setTotalFields(splitToSet(totalFields));
        }
        String totalText = attributes.getProperty("totalText");
        if (stringHasValue(totalText)) {
            htmlElementInnerList.setTotalText(totalText);
        }
        String editFormIn = attributes.getProperty("editFormIn");
        if (stringHasValue(editFormIn)) {
            htmlElementInnerList.setEditFormIn(editFormIn);
        }
        String detailFormIn = attributes.getProperty("detailFormIn");
        if (stringHasValue(detailFormIn)) {
            htmlElementInnerList.setDetailFormIn(detailFormIn);
        }
        String hideExpression = attributes.getProperty("hideExpression");
        if (stringHasValue(hideExpression)) {
            htmlElementInnerList.setHideExpression(hideExpression);
        }
        String restBasePath = attributes.getProperty("restBasePath");
        if (stringHasValue(restBasePath) && sourceBeanName != null) {
            htmlElementInnerList.setRestBasePath(moduleKeyword + "/" + VStringUtil.toHyphenCase(sourceBeanName));
        } else {
            htmlElementInnerList.setRestBasePath(restBasePath);
        }
        String sourceViewPath = attributes.getProperty("sourceViewPath");
        if (stringHasValue(sourceViewPath)) {
            htmlElementInnerList.setSourceViewPath(sourceViewPath.toLowerCase());
        }
        String printMode = attributes.getProperty("printMode");
        if (stringHasValue(printMode)) {
            htmlElementInnerList.setPrintMode(printMode);
        }

        String printFormColumnsNum = attributes.getProperty("printFormColumnsNum");
        if (stringHasValue(printFormColumnsNum)) {
            htmlElementInnerList.setPrintFormColumnsNum(Integer.parseInt(printFormColumnsNum));
        }

        String printFields = attributes.getProperty("printFields");
        if (stringHasValue(printFields)) {
            htmlElementInnerList.setPrintFields(splitToList(printFields));
        }
        String verify = attributes.getProperty("verify");
        if (stringHasValue(verify)) {
            htmlElementInnerList.setVerify(splitToList(verify));
        }
        String showActionColumn = attributes.getProperty("showActionColumn");
        if (stringHasValue(showActionColumn)) {
            htmlElementInnerList.setShowActionColumn(showActionColumn);
        }
        String actionColumnWidth = attributes.getProperty("actionColumnWidth");
        if (stringHasValue(actionColumnWidth)) {
            htmlElementInnerList.setActionColumnWidth(actionColumnWidth);
        }
        String dataUrlParams = attributes.getProperty("dataUrlParams");
        if (stringHasValue(dataUrlParams)) {
            htmlElementInnerList.setDataUrlParams(dataUrlParams);
        }
        String disabledExpression = attributes.getProperty("disabledExpression");
        if (stringHasValue(disabledExpression)) {
            htmlElementInnerList.setDisabledExpression(disabledExpression);
        }

        //计算属性及子元素
        NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node childNode = childNodes.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(htmlElementInnerList, childNode);
                    break;
                case (PropertyRegistry.ELEMENT_HTML_BUTTON):
                    HtmlButtonGeneratorConfiguration htmlButton = parseHtmlButton(childNode);
                    htmlElementInnerList.getHtmlButtons().add(htmlButton);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }

        htmlGeneratorConfiguration.getHtmlElementInnerListConfiguration().add(htmlElementInnerList);
    }

    private void parseHtmlLayout(HtmlGeneratorConfiguration htmlGeneratorConfiguration, Node node) {
        Properties attributes = parseAttributes(node);
        HtmlLayoutDescriptor htmlLayoutDescriptor = new HtmlLayoutDescriptor();
        String loadingFrameType = attributes.getProperty("loadingFrameType");
        if (stringHasValue(loadingFrameType)) {
            htmlLayoutDescriptor.setLoadingFrameType(loadingFrameType);
        }
        String barPosition = attributes.getProperty("barPosition");
        if (stringHasValue(barPosition)) {
            htmlLayoutDescriptor.setBarPosition(barPosition);
        }
        String uiFrameType = attributes.getProperty("uiFrameType");
        if (stringHasValue(uiFrameType)) {
            htmlLayoutDescriptor.setUiFrameType(uiFrameType);
        }
        String pageColumnsNum = attributes.getProperty("pageColumnsNum");
        if (stringHasValue(pageColumnsNum)) {
            htmlLayoutDescriptor.setPageColumnsNum(Integer.parseInt(pageColumnsNum));
        }
        String exclusiveColumns = attributes.getProperty("exclusiveColumns");
        if (stringHasValue(exclusiveColumns)) {
            htmlLayoutDescriptor.setExclusiveColumns(splitToList(exclusiveColumns));
        }
        String borderWidth = attributes.getProperty("borderWidth");
        if (stringHasValue(borderWidth)) {
            htmlLayoutDescriptor.setBorderWidth(Integer.parseInt(borderWidth));
        }
        String borderColor = attributes.getProperty("borderColor");
        if (stringHasValue(borderColor)) {
            htmlLayoutDescriptor.setBorderColor(borderColor);
        }
        String labelWidth = attributes.getProperty("labelWidth");
        if (stringHasValue(labelWidth)) {
            htmlLayoutDescriptor.setLabelWidth(labelWidth);
        }
        String labelPosition = attributes.getProperty("labelPosition");
        if (stringHasValue(labelPosition)) {
            htmlLayoutDescriptor.setLabelPosition(labelPosition);
        }
        String size = attributes.getProperty("size");
        if (stringHasValue(size)) {
            htmlLayoutDescriptor.setSize(size);
        }
        String popSize = attributes.getProperty("popSize");
        if (stringHasValue(popSize)) {
            htmlLayoutDescriptor.setPopSize(popSize);
        }
        String popDraggable = attributes.getProperty("popDraggable");
        if (stringHasValue(popDraggable)) {
            htmlLayoutDescriptor.setPopDraggable(Boolean.parseBoolean(popDraggable));
        }

        //计算属性及子元素
        NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node childNode = childNodes.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(htmlLayoutDescriptor, childNode);
                    break;
                case "groupContainer":
                    HtmlGroupContainerConfiguration htmlGroupContainerConfiguration = parseHtmlGroupContainerConfiguration(childNode);
                    if (htmlGroupContainerConfiguration != null) {
                        htmlLayoutDescriptor.getGroupContainerConfigurations().add(htmlGroupContainerConfiguration);
                    }
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }

        htmlGeneratorConfiguration.setLayoutDescriptor(htmlLayoutDescriptor);
    }

    private HtmlGroupContainerConfiguration parseHtmlGroupContainerConfiguration(Node node) {
        Properties attributes = parseAttributes(node);
        HtmlGroupContainerConfiguration htmlGroupContainerConfiguration = new HtmlGroupContainerConfiguration();
        String elementKey = attributes.getProperty("elementKey");
        if (stringHasValue(elementKey)) {
            htmlGroupContainerConfiguration.setElementKey(elementKey);
        }
        String name = attributes.getProperty("name");
        if (stringHasValue(name)) {
            htmlGroupContainerConfiguration.setName(name);
        }
        String type = attributes.getProperty("type");
        if (stringHasValue(type)) {
            htmlGroupContainerConfiguration.setType(type);
        } else {
            return null;
        }
        String title = attributes.getProperty("title");
        if (stringHasValue(title)) {
            htmlGroupContainerConfiguration.setTitle(title);
        }
        String span = attributes.getProperty("span");
        if (stringHasValue(span)) {
            htmlGroupContainerConfiguration.setSpan(Integer.parseInt(span));
        }
        String columnNum = attributes.getProperty("columnNum");
        if (stringHasValue(columnNum)) {
            htmlGroupContainerConfiguration.setColumnNum(Integer.parseInt(columnNum));
        }
        String includeElements = attributes.getProperty("includeElements");
        if (stringHasValue(includeElements)) {
            htmlGroupContainerConfiguration.setIncludeElements(splitToList(includeElements));
        }
        String afterColumn = attributes.getProperty("afterColumn");
        if (stringHasValue(afterColumn)) {
            htmlGroupContainerConfiguration.setAfterColumn(afterColumn);
        }
        String noBorder = attributes.getProperty("noBorder");
        if (stringHasValue(noBorder)) {
            htmlGroupContainerConfiguration.setNoBorder(Boolean.parseBoolean(noBorder));
        }
        String hideExpression = attributes.getProperty("hideExpression");
        if (stringHasValue(hideExpression)) {
            htmlGroupContainerConfiguration.setHideExpression(hideExpression);
        }
        String className = attributes.getProperty("className");
        if (stringHasValue(className)) {
            htmlGroupContainerConfiguration.setClassName(className);
        }
        //计算属性及子元素
        NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node childNode = childNodes.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(htmlGroupContainerConfiguration, childNode);
                    break;
                case "groupContainer":
                    HtmlGroupContainerConfiguration subGroupContainerConfiguration = parseHtmlGroupContainerConfiguration(childNode);
                    if (subGroupContainerConfiguration != null) {
                        htmlGroupContainerConfiguration.getGroupContainerConfigurations().add(subGroupContainerConfiguration);
                    }
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }
        return htmlGroupContainerConfiguration;
    }

    protected void parseHtmlGeneratorProperty(HtmlGeneratorConfiguration htmlGeneratorConfiguration, Node node) {
        Properties properties = parseAttributes(node);
        String propertyName = properties.get("name").toString();
        switch (propertyName) {
            case PropertyRegistry.ANY_HTML_HIDDEN_FIELDS:
                String htmlHiddenFields = properties.get("value").toString();
                if (stringHasValue(htmlHiddenFields)) {
                    htmlGeneratorConfiguration.getHiddenFieldNames().addAll(splitToSet(htmlHiddenFields));
                }
                break;
            case PropertyRegistry.ELEMENT_REQUIRED_COLUMNS:
                String required = properties.get("value").toString();
                if (stringHasValue(required)) {
                    htmlGeneratorConfiguration.getElementRequired().addAll(splitToSet(required));
                }
                break;
            case PropertyRegistry.ANY_HTML_READONLY_FIELDS:
                String readonly = properties.get("value").toString();
                if (stringHasValue(readonly)) {
                    htmlGeneratorConfiguration.getReadonlyFields().addAll(splitToSet(readonly));
                }
                break;
            case PropertyRegistry.ANY_HTML_DISPLAY_ONLY_FIELDS:
                String displayOnly = properties.get("value").toString();
                if (stringHasValue(displayOnly)) {
                    htmlGeneratorConfiguration.getDisplayOnlyFields().addAll(splitToSet(displayOnly));
                }
                break;
            default:
                break;
        }
    }

    protected HtmlElementDescriptor parseHtmlElementDescriptor(Node node) {
        Properties attributes = parseAttributes(node);
        String column = attributes.getProperty("column");
        String tagType = attributes.getProperty("tagType");
        HtmlElementDescriptor htmlElementDescriptor = new HtmlElementDescriptor();
        htmlElementDescriptor.setName(column);
        htmlElementDescriptor.setTagType(tagType);
        String dataSource = attributes.getProperty("dataSource");
        htmlElementDescriptor.setDataSource(dataSource);
        String dataUrl = attributes.getProperty("dataUrl");
        htmlElementDescriptor.setDataUrl(dataUrl);
        String dataFormat = attributes.getProperty("dataFormat");
        htmlElementDescriptor.setDataFormat(dataFormat);
        String otherFieldName = attributes.getProperty("otherFieldName");
        if (stringHasValue(otherFieldName)) {
            htmlElementDescriptor.setOtherFieldName(otherFieldName);
        }
        String beanName = attributes.getProperty("beanName");
        htmlElementDescriptor.setBeanName(beanName);
        String applyProperty = attributes.getProperty("applyProperty");
        htmlElementDescriptor.setApplyProperty(applyProperty);
        String applyPropertyKey = attributes.getProperty("applyPropertyKey");
        if (stringHasValue(applyPropertyKey)) {
            htmlElementDescriptor.setApplyPropertyKey(applyPropertyKey);
        }
        String enumClassName = attributes.getProperty(PropertyRegistry.ELEMENT_ENUM_CLASS_FULL_NAME);
        if (stringHasValue(enumClassName)) {
            htmlElementDescriptor.setEnumClassName(enumClassName);
        }
        String switchText = attributes.getProperty(PropertyRegistry.ELEMENT_SWITCH_TEXT);
        if (stringHasValue(switchText)) {
            htmlElementDescriptor.setSwitchText(switchText);
        }
        String dictCode = attributes.getProperty(PropertyRegistry.ELEMENT_DICT_CODE);
        if (stringHasValue(dictCode)) {
            htmlElementDescriptor.setDictCode(dictCode);
        }
        String callback = attributes.getProperty("callback");
        if (stringHasValue(callback)) {
            htmlElementDescriptor.setCallback(callback);
        }
        String labelCss = attributes.getProperty("labelCss");
        if (stringHasValue(labelCss)) {
            htmlElementDescriptor.setLabelCss(labelCss);
        }
        String elementCss = attributes.getProperty("elementCss");
        if (stringHasValue(elementCss)) {
            htmlElementDescriptor.setElementCss(elementCss);
        }
        String dataFmt = attributes.getProperty("dataFmt");
        if (stringHasValue(dataFmt)) {
            htmlElementDescriptor.setDataFmt(dataFmt);
        }
        String dateRange = attributes.getProperty("dateRange");
        if (stringHasValue(dateRange) && "true".equals(dateRange)) {
            htmlElementDescriptor.setDateRange(true);
        }
        String listKey = attributes.getProperty("listKey");
        if (stringHasValue(listKey)) {
            htmlElementDescriptor.setListKey(listKey);
        }
        String listViewClass = attributes.getProperty("listViewClass");
        if (stringHasValue(listViewClass)) {
            htmlElementDescriptor.setListViewClass(listViewClass);
        }

        String multiple = attributes.getProperty("multiple");
        if (stringHasValue(multiple) && "true".equals(multiple)) {
            htmlElementDescriptor.setMultiple(true);
        }

        String remoteApiParse = attributes.getProperty("remoteApiParse");
        if (stringHasValue(remoteApiParse) && "true".equals(remoteApiParse)) {
            htmlElementDescriptor.setRemoteApiParse(true);
        }
        String remoteToTree = attributes.getProperty("remoteToTree");
        if (stringHasValue(remoteToTree) && "true".equalsIgnoreCase(remoteToTree)) {
            htmlElementDescriptor.setRemoteToTree(true);
        }
        String remoteAsync = attributes.getProperty("remoteAsync");
        if (stringHasValue(remoteAsync) && "true".equalsIgnoreCase(remoteAsync)) {
            htmlElementDescriptor.setRemoteAsync(true);
        }

        String keyMapLabel = attributes.getProperty("keyMapLabel");
        if (stringHasValue(keyMapLabel)) {
            htmlElementDescriptor.setKeyMapLabel(keyMapLabel);
        }
        String keyMapValue = attributes.getProperty("keyMapValue");
        if (stringHasValue(keyMapValue)) {
            htmlElementDescriptor.setKeyMapValue(keyMapValue);
        }
        String parentFormKey = attributes.getProperty("parentFormKey");
        if (stringHasValue(parentFormKey)) {
            htmlElementDescriptor.setParentFormKey(parentFormKey);
        }
        String designIdField = attributes.getProperty("designIdField");
        if (stringHasValue(designIdField)) {
            htmlElementDescriptor.setDesignIdField(designIdField);
        }
        String designRestBasePath = attributes.getProperty("designRestBasePath");
        if (stringHasValue(designRestBasePath)) {
            htmlElementDescriptor.setDataUrl(designRestBasePath);
        }
        String configJsonfield = attributes.getProperty("configJsonfield");
        if (stringHasValue(configJsonfield)) {
            htmlElementDescriptor.setConfigJsonfield(configJsonfield);
        }
        String enablePager = attributes.getProperty("enablePager");
        if (stringHasValue(enablePager)) {
            htmlElementDescriptor.setEnablePager(Boolean.parseBoolean(enablePager));
        }
        String actionColumn = attributes.getProperty(PropertyRegistry.ELEMENT_ACTION_COLUMN);
        if (stringHasValue(actionColumn)) {
            htmlElementDescriptor.setActionColumn(splitToList(actionColumn));
        }
        String vxeListButtons = attributes.getProperty(PropertyRegistry.ELEMENT_VXE_LIST_BUTTONS);
        if (stringHasValue(vxeListButtons)) {
            htmlElementDescriptor.setVxeListButtons(splitToList(vxeListButtons));
        }
        String defaultFilterExpr = attributes.getProperty("defaultFilterExpr");
        if (stringHasValue(defaultFilterExpr)) {
            htmlElementDescriptor.setDefaultFilterExpr(defaultFilterExpr);
        }
        String hideExpression = attributes.getProperty("hideExpression");
        if (stringHasValue(hideExpression)) {
            htmlElementDescriptor.setHideExpression(hideExpression);
        }
        String disabledExpression = attributes.getProperty("disabledExpression");
        if (stringHasValue(disabledExpression)) {
            htmlElementDescriptor.setDisabledExpression(disabledExpression);
        }
        String dataUrlParams = attributes.getProperty("dataUrlParams");
        if (stringHasValue(dataUrlParams)) {
            htmlElementDescriptor.setDataUrlParams(dataUrlParams);
        }
        String sourceKeyField = attributes.getProperty("sourceKeyField");
        if (stringHasValue(sourceKeyField)) {
            htmlElementDescriptor.setSourceKeyField(sourceKeyField);
        }
        String sourceRowKeyField = attributes.getProperty("sourceRowKeyField");
        if (stringHasValue(sourceRowKeyField)) {
            htmlElementDescriptor.setSourceRowKeyField(sourceRowKeyField);
        }
        String watchFields = attributes.getProperty("watchFields");
        if (stringHasValue(watchFields)) {
            htmlElementDescriptor.setWatchFields(splitToSet(watchFields));
        }
        String renderHref = attributes.getProperty("renderHref");
        if (stringHasValue(renderHref)) {
            htmlElementDescriptor.setRenderHref(Boolean.parseBoolean(renderHref));
        }
        String hrefDataKeyField = attributes.getProperty("hrefDataKeyField");
        if (stringHasValue(hrefDataKeyField)) {
            htmlElementDescriptor.setHrefDataKeyField(hrefDataKeyField);
        }
        String tips = attributes.getProperty("tips");
        if (stringHasValue(tips)) {
            htmlElementDescriptor.setTips(tips);
        }
        String readonly = attributes.getProperty("readonly");
        if (stringHasValue(readonly)) {
            htmlElementDescriptor.setReadonly(Boolean.parseBoolean(readonly));
        }
        String uploadUrl = attributes.getProperty("uploadUrl");
        if (stringHasValue(uploadUrl)) {
            htmlElementDescriptor.setUploadUrl(uploadUrl);
        }
        String extraData = attributes.getProperty("extraData");
        if (stringHasValue(extraData)) {
            htmlElementDescriptor.setExtraData(extraData);
        }
        String height = attributes.getProperty("height");
        if (stringHasValue(height)) {
            htmlElementDescriptor.setHeight(height);
        }
        String minHeight = attributes.getProperty("minHeight");
        if (stringHasValue(minHeight)) {
            htmlElementDescriptor.setMinHeight(minHeight);
        }
        String maxHeight = attributes.getProperty("maxHeight");
        if (stringHasValue(maxHeight)) {
            htmlElementDescriptor.setMaxHeight(maxHeight);
        }
        String mode = attributes.getProperty("mode");
        if (stringHasValue(mode)) {
            htmlElementDescriptor.setMode(mode);
        }
        String cdn = attributes.getProperty("cdn");
        if (stringHasValue(cdn)) {
            htmlElementDescriptor.setCdn(cdn);
        }
        String placeholder = attributes.getProperty("placeholder");
        if (stringHasValue(placeholder)) {
            htmlElementDescriptor.setPlaceholder(placeholder);
        }

        //计算属性及子元素
        NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node childNode = childNodes.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(htmlElementDescriptor, childNode);
                    break;
                case "hrefElement":
                    HtmlHrefElementConfiguration htmlHrefElementConfiguration = parseHtmlHrefElementConfiguration(childNode);
                    if (htmlHrefElementConfiguration != null) {
                        htmlElementDescriptor.getHtmlHrefElementConfigurations().add(htmlHrefElementConfiguration);
                    }
                    break;
                case (PropertyRegistry.ELEMENT_HTML_BUTTON):
                    HtmlButtonGeneratorConfiguration htmlButton = parseHtmlButton(childNode);
                    htmlElementDescriptor.getHtmlButtons().add(htmlButton);
                    break;
                case "validator":
                    HtmlValidatorElementConfiguration htmlValidator = parseHtmlValidatorElementConfiguration(childNode);
                    htmlValidator.setColumn(column);
                    htmlElementDescriptor.getHtmlValidatorElementConfigurations().add(htmlValidator);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }
        // verify 属性已移除：layui lay-verify 由 validator 配置统一派生
        htmlElementDescriptor.setVerify(deriveVerifyTokens(htmlElementDescriptor));
        return htmlElementDescriptor;
    }

    /**
     * validator 配置值 -> layui lay-verify token 的映射（仅命名不一致项）。
     * email/url/mobile/tel 等原名即 token；money 映射 layui 约定的 amount，
     * idCard 映射 identity，数值族验证器统一映射 number。
     */
    private static final Map<String, String> VALIDATOR_TO_VERIFY_TOKEN = Map.ofEntries(
            Map.entry("money", "amount"),
            Map.entry("idcard", "identity"),
            Map.entry("digits", "number"),
            Map.entry("positiveinteger", "number"),
            Map.entry("integer", "number"),
            Map.entry("float", "number"),
            Map.entry("number", "number"));

    /** async-validator 纯值类型（非校验语义），不派生 lay-verify token */
    private static final Set<String> VERIFY_SKIP_TYPES = Set.of(
            "string", "boolean", "method", "regexp", "array", "object", "enum", "hex");

    /**
     * 由 descriptor 的 validator 配置派生 lay-verify token 列表。
     * required/类型名/自定义 validator 名经映射或原样透传；len/min/max 无需派生
     * （layui 的 limit 由列长度自动补充），pattern/enum 等无对应 token 跳过。
     */
    private List<String> deriveVerifyTokens(HtmlElementDescriptor descriptor) {
        Set<String> tokens = new LinkedHashSet<>();
        for (HtmlValidatorElementConfiguration config : descriptor.getHtmlValidatorElementConfigurations()) {
            if (Boolean.TRUE.equals(config.getRequired())) {
                tokens.add("required");
            }
            addVerifyToken(tokens, config.getType());
            addVerifyToken(tokens, config.getValidator());
        }
        return new ArrayList<>(tokens);
    }

    private void addVerifyToken(Set<String> tokens, String configuredName) {
        if (!stringHasValue(configuredName)) {
            return;
        }
        String name = configuredName.trim();
        if (name.isEmpty() || VERIFY_SKIP_TYPES.contains(name.toLowerCase())) {
            return;
        }
        tokens.add(VALIDATOR_TO_VERIFY_TOKEN.getOrDefault(name.toLowerCase(), name));
    }

    private HtmlValidatorElementConfiguration parseHtmlValidatorElementConfiguration(Node node) {
        Properties attributes = parseAttributes(node);
        HtmlValidatorElementConfiguration htmlValidatorElementConfiguration = new HtmlValidatorElementConfiguration();
        String type = attributes.getProperty("type");
        if (stringHasValue(type)) {
            htmlValidatorElementConfiguration.setType(type);
        }
        String required = attributes.getProperty("required");
        if (stringHasValue(required)) {
            htmlValidatorElementConfiguration.setRequired(Boolean.parseBoolean(required));
        }
        String message = attributes.getProperty("message");
        if (stringHasValue(message)) {
            htmlValidatorElementConfiguration.setMessage(message);
        }
        String trigger = attributes.getProperty("trigger");
        if (stringHasValue(trigger)) {
            htmlValidatorElementConfiguration.setTrigger(trigger);
        }
        String min = attributes.getProperty("min");
        if (stringHasValue(min)) {
            if (VBigDecimalUtil.isBigDecimal(min)) {
                htmlValidatorElementConfiguration.setMin(min);
            } else {
                warnings.add("min 值不合法");
            }
        }
        String max = attributes.getProperty("max");
        if (stringHasValue(max)) {
            if (VBigDecimalUtil.isBigDecimal(max)) {
                htmlValidatorElementConfiguration.setMax(max);
            } else {
                warnings.add("max 值不合法");
            }
        }
        String len = attributes.getProperty("len");
        if (stringHasValue(len)) {
            htmlValidatorElementConfiguration.setLen(Integer.parseInt(len));
        }
        String pattern = attributes.getProperty("pattern");
        if (stringHasValue(pattern)) {
            htmlValidatorElementConfiguration.setPattern(pattern);
        }
        String whitespace = attributes.getProperty("whitespace");
        if (stringHasValue(whitespace)) {
            htmlValidatorElementConfiguration.setWhitespace(Boolean.parseBoolean(whitespace));
        }
        String enumList = attributes.getProperty("enum");
        if (stringHasValue(enumList)) {
            htmlValidatorElementConfiguration.setEnumList(enumList);
        }
        String transform = attributes.getProperty("transform");
        if (stringHasValue(transform)) {
            htmlValidatorElementConfiguration.setTransform(transform);
        }
        String validator = attributes.getProperty("validator");
        if (stringHasValue(validator)) {
            htmlValidatorElementConfiguration.setValidator(validator);
        }
        String compareField = attributes.getProperty("compareField");
        if (stringHasValue(compareField)) {
            htmlValidatorElementConfiguration.setCompareField(compareField);
        }
        String compareLabel = attributes.getProperty("compareLabel");
        if (stringHasValue(compareLabel)) {
            htmlValidatorElementConfiguration.setCompareLabel(compareLabel);
        }
        String compareValue = attributes.getProperty("compareValue");
        if (stringHasValue(compareValue)) {
            htmlValidatorElementConfiguration.setCompareValue(compareValue);
        }
        String allowEqual = attributes.getProperty("allowEqual");
        if (stringHasValue(allowEqual)) {
            htmlValidatorElementConfiguration.setAllowEqual(Boolean.parseBoolean(allowEqual));
        }
        String precision = attributes.getProperty("precision");
        if (stringHasValue(precision)) {
            if (VBigDecimalUtil.isBigDecimal(precision)) {
                htmlValidatorElementConfiguration.setPrecision(precision);
            } else {
                warnings.add("precision 值不合法");
            }
        }
        String allowNegative = attributes.getProperty("allowNegative");
        if (stringHasValue(allowNegative)) {
            htmlValidatorElementConfiguration.setAllowNegative(Boolean.parseBoolean(allowNegative));
        }
        String requireSpecial = attributes.getProperty("requireSpecial");
        if (stringHasValue(requireSpecial)) {
            htmlValidatorElementConfiguration.setRequireSpecial(Boolean.parseBoolean(requireSpecial));
        }
        String scope = attributes.getProperty("scope");
        if (stringHasValue(scope)) {
            htmlValidatorElementConfiguration.setScope(Integer.parseInt(scope));
        }
        //计算属性及子元素
        NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node childNode = childNodes.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            if ("property".equals(childNode.getNodeName())) {
                parseProperty(htmlValidatorElementConfiguration, childNode);
            }
        }
        return htmlValidatorElementConfiguration;
    }

    private HtmlHrefElementConfiguration parseHtmlHrefElementConfiguration(Node node) {
        Properties attributes = parseAttributes(node);
        String href = attributes.getProperty("href");
        if (!stringHasValue(href)) {
            return null;
        }
        HtmlHrefElementConfiguration htmlHrefElementConfiguration = new HtmlHrefElementConfiguration();
        htmlHrefElementConfiguration.setHref(href);
        String target = attributes.getProperty("target");
        if (stringHasValue(target)) {
            htmlHrefElementConfiguration.setTarget(target);
        }
        String text = attributes.getProperty("text");
        if (stringHasValue(text)) {
            htmlHrefElementConfiguration.setText(text);
        }
        String icon = attributes.getProperty("icon");
        if (stringHasValue(icon)) {
            htmlHrefElementConfiguration.setIcon(icon);
        }
        String type = attributes.getProperty("type");
        if (stringHasValue(type)) {
            htmlHrefElementConfiguration.setType(type);
        }
        String title = attributes.getProperty("title");
        if (stringHasValue(title)) {
            htmlHrefElementConfiguration.setTitle(title);
        }
        String keySelector = attributes.getProperty("keySelector");
        if (stringHasValue(keySelector)) {
            htmlHrefElementConfiguration.setKeySelector(keySelector);
        }
        String hideExpression = attributes.getProperty("hideExpression");
        if (stringHasValue(hideExpression)) {
            htmlHrefElementConfiguration.setHideExpression(hideExpression);
        }
        return htmlHrefElementConfiguration;
    }

    protected void parseJavaTypeResolver(Context context, Node node) {
        JavaTypeResolverConfiguration javaTypeResolverConfiguration = new JavaTypeResolverConfiguration();

        context.setJavaTypeResolverConfiguration(javaTypeResolverConfiguration);

        Properties attributes = parseAttributes(node);
        String type = attributes.getProperty("type");

        if (stringHasValue(type)) {
            javaTypeResolverConfiguration.setConfigurationType(type);
        }
        parseChildNodeOnlyProperty(javaTypeResolverConfiguration, node);
    }

    private void parsePlugin(Context context, Node node) {
        PluginConfiguration pluginConfiguration = new PluginConfiguration();
        context.addPluginConfiguration(pluginConfiguration);
        Properties attributes = parseAttributes(node);
        String type = attributes.getProperty("type");
        pluginConfiguration.setConfigurationType(type);
        parseChildNodeOnlyProperty(pluginConfiguration, node);
    }

    protected void parseJavaModelGenerator(Context context, Node node) {
        Properties attributes = parseAttributes(node);
        JavaModelGeneratorConfiguration javaModelGeneratorConfiguration = new JavaModelGeneratorConfiguration();
        javaModelGeneratorConfiguration.setTargetPackage(attributes.getProperty(PropertyRegistry.ANY_TARGET_PROJECT));
        String targetPackage = attributes.getProperty(PropertyRegistry.ANY_TARGET_PACKAGE);
        javaModelGeneratorConfiguration.setTargetPackage(targetPackage);
        String baseTargetPackage = substringBeforeLast(targetPackage, ".");
        javaModelGeneratorConfiguration.setBaseTargetPackage(baseTargetPackage);
        javaModelGeneratorConfiguration.setTargetPackageGen(String.join(baseTargetPackage, "codegen.entity"));
        context.setJavaModelGeneratorConfiguration(javaModelGeneratorConfiguration);
        parseAbstractConfigAttributes(attributes, javaModelGeneratorConfiguration, node);
    }

    private void parseJavaClientGenerator(Context context, Node node) {
        JavaClientGeneratorConfiguration javaClientGeneratorConfiguration = new JavaClientGeneratorConfiguration();

        context.setJavaClientGeneratorConfiguration(javaClientGeneratorConfiguration);

        Properties attributes = parseAttributes(node);
        String type = attributes.getProperty("type");
        javaClientGeneratorConfiguration.setConfigurationType(type);
        parseAbstractConfigAttributes(attributes, javaClientGeneratorConfiguration, node);
    }

    /**
     * -----------------------------------
     * 解析table
     */
    protected void parseGenerateService(Context context, TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);

        JavaServiceGeneratorConfiguration javaServiceGeneratorConfiguration = new JavaServiceGeneratorConfiguration(context);
        javaServiceGeneratorConfiguration.setSubTargetPackage("service");
        tc.setJavaServiceGeneratorConfiguration(javaServiceGeneratorConfiguration);

        JavaServiceImplGeneratorConfiguration javaServiceImplGeneratorConfiguration = new JavaServiceImplGeneratorConfiguration(context);
        javaServiceImplGeneratorConfiguration.setSubTargetPackage("service.impl");

        String generateUnitTest = attributes.getProperty("generateUnitTest");
        if (stringHasValue(generateUnitTest)) {
            javaServiceImplGeneratorConfiguration.setGenerateUnitTest(Boolean.parseBoolean(generateUnitTest));
        } else {
            javaServiceImplGeneratorConfiguration.setGenerateUnitTest(true);
        }

        String noServiceAnnotation = attributes.getProperty(PropertyRegistry.SERVICE_NO_SERVICE_ANNOTATION);
        if (stringHasValue(noServiceAnnotation)) {
            javaServiceImplGeneratorConfiguration.setNoServiceAnnotation(Boolean.parseBoolean(noServiceAnnotation));
        }


        tc.setJavaServiceImplGeneratorConfiguration(javaServiceImplGeneratorConfiguration);

        if (context.getJavaModelGeneratorConfiguration().getTargetPackage() != null) {
            String baseTargetPackage = substringBeforeLast(context.getJavaModelGeneratorConfiguration().getTargetPackage(), ".");
            javaServiceGeneratorConfiguration.setBaseTargetPackage(baseTargetPackage);
            javaServiceImplGeneratorConfiguration.setBaseTargetPackage(baseTargetPackage);
        }
        if (context.getJavaModelGeneratorConfiguration().getTargetProject() != null) {
            String targetProject = context.getJavaModelGeneratorConfiguration().getTargetProject();
            javaServiceGeneratorConfiguration.setTargetProject(getTargetProject(targetProject));
            javaServiceImplGeneratorConfiguration.setTargetProject(getTargetProject(targetProject));
        }
        parseAbstractConfigAttributes(attributes, javaServiceGeneratorConfiguration, node);
        parseAbstractConfigAttributes(attributes, javaServiceImplGeneratorConfiguration, node);
        //更新javaServiceImplGeneratorConfiguration的entityEvent
        String entityEvent = javaServiceImplGeneratorConfiguration.getProperty("entityEvent");
        if (stringHasValue(entityEvent)) {
            javaServiceImplGeneratorConfiguration.setEntityEvent(splitToSet(entityEvent));
        }

        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(javaServiceImplGeneratorConfiguration, childNode);
                    break;
                case "generateDateDimStatistics":
                    parseGenerateStatistics(javaServiceImplGeneratorConfiguration, childNode);
                    break;
                case "disabledMethod":
                    Properties disabled = parseAttributes(childNode);
                    javaServiceGeneratorConfiguration.addDisabledMethod(
                            new org.mybatis.generator.config.DisabledServiceMethodConfiguration(
                                    disabled.getProperty("signature"), disabled.getProperty("reason"),
                                    disabled.getProperty("internalMethod")));
                    break;
                case "generateCustomStatistics":
                    parseGenerateCustomStatistics(javaServiceImplGeneratorConfiguration, childNode);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }
    }

    private void parseGenerateCustomStatistics(JavaServiceImplGeneratorConfiguration javaServiceImplGeneratorConfiguration, Node node) {
        Properties attributes = parseAttributes(node);
        StatisticsCustomGeneratorConfiguration statisticsCustomGeneratorConfiguration = new StatisticsCustomGeneratorConfiguration();
        String statType = attributes.getProperty("statType");
        if (stringHasValue(statType)) {
            statisticsCustomGeneratorConfiguration.setStatType(statType);
        } else {
            statisticsCustomGeneratorConfiguration.setStatType("total");
        }
        String statColumns = attributes.getProperty("statColumns");
        if (stringHasValue(statColumns)) {
            statisticsCustomGeneratorConfiguration.setStatColumns(splitToList(statColumns));
        }
        String customAggregationExpr = attributes.getProperty("customAggregationExpr");
        if (stringHasValue(customAggregationExpr)) {
            statisticsCustomGeneratorConfiguration.setCustomAggregationExpr(splitToList(customAggregationExpr, "|"));
        }
        String defaultFilterExpr = attributes.getProperty("defaultFilterExpr");
        if (stringHasValue(defaultFilterExpr)) {
            statisticsCustomGeneratorConfiguration.setDefaultFilterExpr(defaultFilterExpr);
        }
        String orderByClause = attributes.getProperty("orderByClause");
        if (stringHasValue(orderByClause)) {
            statisticsCustomGeneratorConfiguration.setOrderByClause(splitToList(orderByClause));
        }
        String nameSuffix = attributes.getProperty("nameSuffix");
        if (stringHasValue(nameSuffix)) {
            statisticsCustomGeneratorConfiguration.setNameSuffix(nameSuffix);
        }
        String genControllerMethod = attributes.getProperty("genControllerMethod");
        if (stringHasValue(genControllerMethod)) {
            statisticsCustomGeneratorConfiguration.setGenControllerMethod(Boolean.parseBoolean(genControllerMethod));
        } else {
            statisticsCustomGeneratorConfiguration.setGenControllerMethod(false);
        }
        String dateDimension = attributes.getProperty("dateDimension");
        if (stringHasValue(dateDimension)) {
            statisticsCustomGeneratorConfiguration.setDateDimension(dateDimension);
        }
        String dateDimColumn = attributes.getProperty("dateDimColumn");
        if (stringHasValue(dateDimColumn)) {
            statisticsCustomGeneratorConfiguration.setDateDimColumn(dateDimColumn);
        }
        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(statisticsCustomGeneratorConfiguration, childNode);
                    break;
                case "joinTableClause":
                    parseJoinTableClause(statisticsCustomGeneratorConfiguration, childNode);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }
        javaServiceImplGeneratorConfiguration.addStatisticsCustomConfiguration(statisticsCustomGeneratorConfiguration);
    }

    private void parseJoinTableClause(StatisticsCustomGeneratorConfiguration statisticsCustomGeneratorConfiguration, Node node) {
        Properties attributes = parseAttributes(node);
        JoinTableClauseGeneratorConfiguration joinTableClause = new JoinTableClauseGeneratorConfiguration();
        String joinType = attributes.getProperty("joinType");
        if (stringHasValue(joinType)) {
            joinTableClause.setJoinType(joinType);
        }
        String joinTable = attributes.getProperty("joinTable");
        if (stringHasValue(joinTable)) {
            joinTableClause.setJoinTable(joinTable);
        }
        String tableAlias = attributes.getProperty("tableAlias");
        if (stringHasValue(tableAlias)) {
            joinTableClause.setTableAlias(tableAlias);
        }
        String onSearchConditionExpr = attributes.getProperty("onSearchConditionExpr");
        if (stringHasValue(onSearchConditionExpr)) {
            joinTableClause.setOnSearchConditionExpr(onSearchConditionExpr);
        }
        String clauseColumns = attributes.getProperty("clauseColumns");
        if (stringHasValue(clauseColumns)) {
            joinTableClause.setClauseColumns(splitToList(clauseColumns));
        }
        //计算属性及子元素
        NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node childNode = childNodes.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            if ("property".equals(childNode.getNodeName())) {
                parseProperty(joinTableClause, childNode);
            }
        }
        statisticsCustomGeneratorConfiguration.addJoinTableClauseGeneratorConfiguration(joinTableClause);
    }

    private void parseGenerateStatistics(JavaServiceImplGeneratorConfiguration javaServiceImplGeneratorConfiguration, Node node) {
        Properties attributes = parseAttributes(node);
        StatisticsDateDimGeneratorConfiguration statisticsDateDimGeneratorConfiguration = new StatisticsDateDimGeneratorConfiguration();
        String statType = attributes.getProperty("statType");
        if (stringHasValue(statType)) {
            statisticsDateDimGeneratorConfiguration.setStatType(statType);
        } else {
            statisticsDateDimGeneratorConfiguration.setStatType("total");
        }
        String statColumns = attributes.getProperty("statColumns");
        if (stringHasValue(statColumns)) {
            statisticsDateDimGeneratorConfiguration.setStatColumns(splitToList(statColumns));
        }
        String dateDimColumn = attributes.getProperty("dateDimColumn");
        if (stringHasValue(dateDimColumn)) {
            statisticsDateDimGeneratorConfiguration.setDateDimColumn(dateDimColumn);
        }
        String dateDimension = attributes.getProperty("dateDimension");
        if (stringHasValue(dateDimension)) {
            statisticsDateDimGeneratorConfiguration.setDateDimension(dateDimension);
        } else {
            statisticsDateDimGeneratorConfiguration.setDateDimension("month");
        }
        String customAggregationExpr = attributes.getProperty("customAggregationExpr");
        if (stringHasValue(customAggregationExpr)) {
            statisticsDateDimGeneratorConfiguration.setCustomAggregationExpr(splitToList(customAggregationExpr,"|"));
        }
        String defaultFilterExpr = attributes.getProperty("defaultFilterExpr");
        if (stringHasValue(defaultFilterExpr)) {
            statisticsDateDimGeneratorConfiguration.setDefaultFilterExpr(defaultFilterExpr);
        }
        String orderByClause = attributes.getProperty("orderByClause");
        if (stringHasValue(orderByClause)) {
            statisticsDateDimGeneratorConfiguration.setOrderByClause(splitToList(orderByClause));
        }
        String nameSuffix = attributes.getProperty("nameSuffix");
        if (stringHasValue(nameSuffix)) {
            statisticsDateDimGeneratorConfiguration.setNameSuffix(nameSuffix);
        }
        String genControllerMethod = attributes.getProperty("genControllerMethod");
        if (stringHasValue(genControllerMethod)) {
            statisticsDateDimGeneratorConfiguration.setGenControllerMethod(Boolean.parseBoolean(genControllerMethod));
        } else {
            statisticsDateDimGeneratorConfiguration.setGenControllerMethod(false);
        }
        javaServiceImplGeneratorConfiguration.addStatisticsConfiguration(statisticsDateDimGeneratorConfiguration);
    }

    protected void parseGenerateController(Context context, TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);

        JavaControllerGeneratorConfiguration javaControllerGeneratorConfiguration = new JavaControllerGeneratorConfiguration(context, tc);

        String property = context.getProperty(PropertyRegistry.CONTEXT_SPRING_BOOT_APPLICATION_CLASS);
        if (stringHasValue(property)) {
            javaControllerGeneratorConfiguration.setSpringBootApplicationClass(property);
        }

        String generateUnitTest = attributes.getProperty("generateUnitTest");
        if (stringHasValue(generateUnitTest)) {
            javaControllerGeneratorConfiguration.setGenerateUnitTest(Boolean.parseBoolean(generateUnitTest));
        } else {
            javaControllerGeneratorConfiguration.setGenerateUnitTest(true);
        }

        String enableSelectByPrimaryKeys = attributes.getProperty("enableSelectByPrimaryKeys");
        if (stringHasValue(enableSelectByPrimaryKeys)) {
            javaControllerGeneratorConfiguration.setEnableSelectByPrimaryKeys(Boolean.parseBoolean(enableSelectByPrimaryKeys));
        } else {
            javaControllerGeneratorConfiguration.setEnableSelectByPrimaryKeys(true);
        }

        String noSwaggerAnnotation = attributes.getProperty(PropertyRegistry.ANY_NO_SWAGGER_ANNOTATION);
        if (stringHasValue(noSwaggerAnnotation)) {
            javaControllerGeneratorConfiguration.setNoSwaggerAnnotation(Boolean.parseBoolean(noSwaggerAnnotation));
        }
        parseAbstractConfigAttributes(attributes, javaControllerGeneratorConfiguration, node);
        if (!stringHasValue(javaControllerGeneratorConfiguration.getSubTargetPackage())) {
            javaControllerGeneratorConfiguration.setSubTargetPackage("controller");
        }
        if (!stringHasValue(javaControllerGeneratorConfiguration.getTargetPackage())
                && context.getJavaModelGeneratorConfiguration().getTargetPackage() != null) {
            String baseTargetPackage = substringBeforeLast(context.getJavaModelGeneratorConfiguration().getTargetPackage(), ".");
            javaControllerGeneratorConfiguration.setBaseTargetPackage(baseTargetPackage);
            javaControllerGeneratorConfiguration.setTargetPackage(javaControllerGeneratorConfiguration.getBaseTargetPackage()
                    + "."
                    + javaControllerGeneratorConfiguration.getSubTargetPackage());
        }
        if (!stringHasValue(javaControllerGeneratorConfiguration.getTargetProject())
                && context.getJavaModelGeneratorConfiguration().getTargetProject() != null) {
            javaControllerGeneratorConfiguration.setTargetProject(context.getJavaModelGeneratorConfiguration().getTargetProject());
        }

        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);

            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(javaControllerGeneratorConfiguration, childNode);
                    break;
                case "generateOptions":
                    parseGenerateOptions(javaControllerGeneratorConfiguration, childNode);
                    break;
                case "generateTreeViewCate":
                    parseGenerateTreeViewCate(javaControllerGeneratorConfiguration, childNode);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }

        tc.setJavaControllerGeneratorConfiguration(javaControllerGeneratorConfiguration);
    }

    private void parseGenerateTreeViewCate(JavaControllerGeneratorConfiguration javaControllerGeneratorConfiguration, Node node) {
        TreeViewCateGeneratorConfiguration viewCateGeneratorConfiguration = new TreeViewCateGeneratorConfiguration();
        Properties attributes = parseAttributes(node);
        String expression = attributes.getProperty(PropertyRegistry.ELEMENT_SPEL_EXPRESSION);
        if (stringHasValue(expression)) {
            viewCateGeneratorConfiguration.setSPeL(expression);
        }
        String pathKeyWord = attributes.getProperty(PropertyRegistry.ELEMENT_PATH_KEYWORD);
        if (stringHasValue(pathKeyWord)) {
            viewCateGeneratorConfiguration.setPathKeyWord(pathKeyWord);
        }
        String idColumn = attributes.getProperty(PropertyRegistry.ELEMENT_ID_PROPERTY);
        if (stringHasValue(idColumn)) {
            viewCateGeneratorConfiguration.setIdProperty(idColumn);
        }
        String nameColumn = attributes.getProperty(PropertyRegistry.ELEMENT_NAME_PROPERTY);
        if (stringHasValue(nameColumn)) {
            viewCateGeneratorConfiguration.setNameProperty(nameColumn);
        }
        if (javaControllerGeneratorConfiguration.getTreeViewCateGeneratorConfigurations()
                .stream()
                .noneMatch(config -> config.getPathKeyWord().equals(viewCateGeneratorConfiguration.getPathKeyWord()))) {
            javaControllerGeneratorConfiguration.getTreeViewCateGeneratorConfigurations().add(viewCateGeneratorConfiguration);
        }
    }

    private void parseGenerateOptions(JavaControllerGeneratorConfiguration javaControllerGeneratorConfiguration, Node node) {
        Properties attributes = parseAttributes(node);
        String nameColumn = attributes.getProperty("nameColumn");
        FormOptionGeneratorConfiguration formOptionGeneratorConfiguration = new FormOptionGeneratorConfiguration(nameColumn);
        String type = attributes.getProperty("type");
        formOptionGeneratorConfiguration.setDataType("tree".equalsIgnoreCase(type) ? 1 : 0);
        String idColumn = attributes.getProperty("idColumn");
        if (stringHasValue(idColumn)) {
            formOptionGeneratorConfiguration.setIdColumn(idColumn);
        }
        javaControllerGeneratorConfiguration.addFormOptionGeneratorConfigurations(formOptionGeneratorConfiguration);
    }

    private void parseGenerateDao(Context context, TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        JavaClientGeneratorConfiguration javaClientGeneratorConfiguration = new JavaClientGeneratorConfiguration(context);
        if (context.getJavaClientGeneratorConfiguration().getTargetPackage() != null) {
            javaClientGeneratorConfiguration.setBaseTargetPackage(context.getJavaClientGeneratorConfiguration().getTargetPackage());
            javaClientGeneratorConfiguration.setTargetProject(context.getJavaClientGeneratorConfiguration().getTargetProject());
        } else if (context.getJavaModelGeneratorConfiguration().getTargetPackage() != null) {
            javaClientGeneratorConfiguration.setBaseTargetPackage(substringBeforeLast(context.getJavaModelGeneratorConfiguration().getTargetPackage(), "."));
            javaClientGeneratorConfiguration.setTargetProject(context.getJavaModelGeneratorConfiguration().getTargetProject());
        }
        tc.setJavaClientGeneratorConfiguration(javaClientGeneratorConfiguration);

        parseAbstractConfigAttributes(attributes, javaClientGeneratorConfiguration, node);
    }

    private void parseGenerateSqlMap(Context context, TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        SqlMapGeneratorConfiguration sqlMapGeneratorConfiguration = new SqlMapGeneratorConfiguration();
        sqlMapGeneratorConfiguration.setTargetPackage(context.getSqlMapGeneratorConfiguration().getTargetPackage());
        sqlMapGeneratorConfiguration.setTargetProject(context.getSqlMapGeneratorConfiguration().getTargetProject());
        tc.setSqlMapGeneratorConfiguration(sqlMapGeneratorConfiguration);
        parseAbstractConfigAttributes(attributes, sqlMapGeneratorConfiguration, node);
    }

    private void parseGenerateSqlSchema(Context context, TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        SqlSchemaGeneratorConfiguration sqlSchemaGeneratorConfiguration = new SqlSchemaGeneratorConfiguration(context, tc);
        String generate = attributes.getProperty(PropertyRegistry.ANY_GENERATE);
        sqlSchemaGeneratorConfiguration.setGenerate(Boolean.parseBoolean(generate));
        parseChildNodeOnlyProperty(sqlSchemaGeneratorConfiguration, node);
        tc.setSqlSchemaGeneratorConfiguration(sqlSchemaGeneratorConfiguration);
    }

    private void parseVo(Context context, TableConfiguration tc, Node node) {
        VoGeneratorConfiguration configuration = new VoGeneratorConfiguration(context, tc);
        Properties attributes = parseAttributes(node);
        String generate = attributes.getProperty(PropertyRegistry.ANY_GENERATE);
        configuration.setGenerate(Boolean.parseBoolean(generate));
        String columnsName = attributes.getProperty(PropertyRegistry.ELEMENT_EXCLUDE_COLUMNS);
        if (stringHasValue(columnsName)) {
            configuration.setExcludeColumns(splitToSet(columnsName));
        }

        String property = attributes.getProperty(PropertyRegistry.ELEMENT_VALIDATE_IGNORE_COLUMNS);
        if (stringHasValue(property)) {
            configuration.setValidateIgnoreColumns(splitToSet(property));
        }

        String ehAttr = attributes.getProperty(PropertyRegistry.ANY_EQUALS_AND_HASH_CODE);
        if (stringHasValue(ehAttr)) {
            configuration.setEqualsAndHashCodeColumns(splitToList(ehAttr));
        }

        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(configuration, childNode);
                    break;
                case ("mapstructMapping"):
                    parseMapstructMapping(childNode, configuration);
                    break;
                case ("overridePropertyValue"):
                    configuration.addOverrideColumnConfigurations(parseVoOverrideColumn(context, tc, childNode));
                    break;
                case ("additionalProperty"):
                    configuration.addAdditionalPropertyConfigurations(parseAdditionalProperty(context, tc, childNode));
                    break;
                case "modelVo":
                    parseVoModel(context, tc, childNode, configuration);
                    break;
                case "createVo":
                    parseVoCreate(context, tc, childNode, configuration);
                    break;
                case "updateVo":
                    parseVoUpdate(context, tc, childNode, configuration);
                    break;
                case "viewVo":
                    parseVoView(context, tc, childNode, configuration);
                    break;
                case "excelVo":
                    parseVoExcel(context, tc, childNode, configuration);
                    break;
                case "excelImport":
                    parseVoExcelImportWorkflow(context, tc, childNode, configuration);
                    break;
                case "requestVo":
                    parseVoRequest(context, tc, childNode, configuration);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }
        //继承table的附件属性
        VCollectionUtil.addAllIfNotContains(configuration.getAdditionalPropertyConfigurations(), tc.getAdditionalPropertyConfigurations());
        VCollectionUtil.addAllIfNotContains(configuration.getOverridePropertyConfigurations(), tc.getJavaModelGeneratorConfiguration().getOverridePropertyConfigurations());
        tc.setVoGeneratorConfiguration(configuration);
    }

    private void parseMapstructMapping(Node node, VoGeneratorConfiguration configuration) {
        Properties attributes = parseAttributes(node);
        String source = attributes.getProperty("sourceType");
        String target = attributes.getProperty("targetType");
        MapstructMappingConfiguration mapstructMappingConfiguration = new MapstructMappingConfiguration(source, target);
        String type = attributes.getProperty("type");
        if (stringHasValue(type)) {
            mapstructMappingConfiguration.setType(type);
        }
        String sourceArguments = attributes.getProperty("sourceArguments");
        if (stringHasValue(sourceArguments)) {
            mapstructMappingConfiguration.setSourceArguments(splitToList(sourceArguments));
        }
        String targetArguments = attributes.getProperty("targetArguments");
        if (stringHasValue(targetArguments)) {
            mapstructMappingConfiguration.setTargetArguments(splitToList(targetArguments));
        }
        String ignoreFields = attributes.getProperty("ignoreFields");
        if (stringHasValue(ignoreFields)) {
            mapstructMappingConfiguration.setIgnoreFields(splitToSet(ignoreFields));
        }
        String ignoreDefault = attributes.getProperty("ignoreDefault");
        if (stringHasValue(ignoreDefault)) {
            mapstructMappingConfiguration.setIgnoreDefault(Boolean.parseBoolean(ignoreDefault));
        }
        String ignoreBusiness = attributes.getProperty("ignoreBusiness");
        if (stringHasValue(ignoreBusiness)) {
            mapstructMappingConfiguration.setIgnoreBusiness(Boolean.parseBoolean(ignoreBusiness));
        }

        String additionalMappings = attributes.getProperty("additionalMappings");
        if (stringHasValue(additionalMappings)) {
            mapstructMappingConfiguration.setAdditionalMappings(splitToList(additionalMappings));
        }
        configuration.addMappingConfigurations(mapstructMappingConfiguration);
    }

    private OverridePropertyValueGeneratorConfiguration parseVoOverrideColumn(Context context, TableConfiguration tc, Node node) {
        Properties attributes = parseAttributes(node);
        String sourceColumn = attributes.getProperty(PropertyRegistry.ELEMENT_SOURCE_COLUMN);
        OverridePropertyValueGeneratorConfiguration overrideColumnGeneratorConfiguration = new OverridePropertyValueGeneratorConfiguration(context, tc, sourceColumn);
        String targetColumn = attributes.getProperty(PropertyRegistry.ELEMENT_TARGET_COLUMN);
        if (stringHasValue(targetColumn)) {
            overrideColumnGeneratorConfiguration.setTargetColumnName(targetColumn);
        }
        String targetProperty = attributes.getProperty(PropertyRegistry.ELEMENT_TARGET_PROPERTY);
        if (stringHasValue(targetProperty)) {
            overrideColumnGeneratorConfiguration.setTargetPropertyName(targetProperty);
        }
        String targetPropertyType = attributes.getProperty(PropertyRegistry.ELEMENT_TARGET_PROPERTY_TYPE
                , FullyQualifiedJavaType.getStringInstance().getFullyQualifiedName());
        overrideColumnGeneratorConfiguration.setTargetPropertyType(targetPropertyType);

        String typeValue = attributes.getProperty(PropertyRegistry.ELEMENT_TYPE_VALUE);
        if (stringHasValue(typeValue)) {
            overrideColumnGeneratorConfiguration.setTypeValue(typeValue);
        }

        String annotationType = attributes.getProperty(PropertyRegistry.ELEMENT_ANNOTATION_TYPE);
        if (stringHasValue(annotationType)) {
            overrideColumnGeneratorConfiguration.setAnnotationType(annotationType);
        }

        String beanName = attributes.getProperty(PropertyRegistry.ELEMENT_ANNOTATION_BEAN_NAME);
        if (stringHasValue(beanName)) {
            overrideColumnGeneratorConfiguration.setBeanName(beanName);
        }

        String applyProperty = attributes.getProperty(PropertyRegistry.ELEMENT_APPLY_PROPERTY_VALUE);
        if (stringHasValue(applyProperty)) {
            overrideColumnGeneratorConfiguration.setApplyProperty(applyProperty);
        }

        String initializationString = attributes.getProperty(PropertyRegistry.ELEMENT_INITIALIZATION_STRING);
        if (stringHasValue(initializationString)) {
            overrideColumnGeneratorConfiguration.setInitializationString(initializationString);
        }

        String importType = attributes.getProperty(PropertyRegistry.ELEMENT_IMPORT_TYPE);
        if (stringHasValue(importType)) {
            overrideColumnGeneratorConfiguration.addImportTypes(importType);
        }

        String remark = attributes.getProperty(PropertyRegistry.ELEMENT_FIELD_REMARK);
        if (stringHasValue(remark)) {
            overrideColumnGeneratorConfiguration.setRemark(remark);
        }
        String enumClassName = attributes.getProperty(PropertyRegistry.ELEMENT_ENUM_CLASS_FULL_NAME);
        if (stringHasValue(enumClassName)) {
            overrideColumnGeneratorConfiguration.setEnumClassName(enumClassName);
        }
        if (stringHasValue(sourceColumn)) {
            if ("Dict".equals(annotationType)) {
                if (stringHasValue(beanName)) {
                    return overrideColumnGeneratorConfiguration;
                }
            } else {
                return overrideColumnGeneratorConfiguration;
            }
        }
        return null;
    }

    private VoAdditionalPropertyGeneratorConfiguration parseAdditionalProperty(Context context, TableConfiguration tc, Node childNode) {
        VoAdditionalPropertyGeneratorConfiguration voAdditionalPropertyConfiguration = new VoAdditionalPropertyGeneratorConfiguration(context, tc);
        Properties attributes = parseAttributes(childNode);
        String name = attributes.getProperty("name");
        String type = attributes.getProperty("type");
        if (!stringHasValue(type)) {
            type = FullyQualifiedJavaType.getStringInstance().getFullyQualifiedName();
        }
        if (stringHasValue(name)) {
            voAdditionalPropertyConfiguration.setName(name);
            voAdditionalPropertyConfiguration.setType(type);
            String typeArguments = attributes.getProperty("typeArguments");
            if (stringHasValue(typeArguments)) {
                voAdditionalPropertyConfiguration.setTypeArguments(splitToList(typeArguments));
            }
            String annotations = attributes.getProperty("annotations");
            if (stringHasValue(annotations)) {
                voAdditionalPropertyConfiguration.setAnnotations(new ArrayList<>(Arrays.asList(annotations.split("\\|"))));
            }
            String initializationString = attributes.getProperty(PropertyRegistry.ELEMENT_INITIALIZATION_STRING);
            if (stringHasValue(initializationString)) {
                voAdditionalPropertyConfiguration.setInitializationString(initializationString);
            }

            String isFinal = attributes.getProperty("isFinal");
            if (stringHasValue(isFinal)) {
                voAdditionalPropertyConfiguration.setFinal(Boolean.parseBoolean(isFinal));
            }

            String visibility = attributes.getProperty("visibility");
            if (stringHasValue(visibility)) {
                voAdditionalPropertyConfiguration.setVisibility(visibility);
            }
            String importedType = attributes.getProperty("importedType");
            if (stringHasValue(importedType)) {
                voAdditionalPropertyConfiguration.getImportedTypes().add(importedType);
            }
            String importedTypes = attributes.getProperty("importedTypes");
            if (stringHasValue(importedTypes)) {
                voAdditionalPropertyConfiguration.getImportedTypes().addAll(splitToList(importedTypes));
            }
            String remark = attributes.getProperty(PropertyRegistry.ELEMENT_FIELD_REMARK);
            if (stringHasValue(remark)) {
                voAdditionalPropertyConfiguration.setRemark(remark);
            }
            return voAdditionalPropertyConfiguration;
        }
        return null;

    }

    private void parseNameFragment(Context context, TableConfiguration tc, Node childNode, AbstractModelGeneratorConfiguration configuration) {
        Properties attributes = parseAttributes(childNode);
        List<String> columnNames = splitToList(attributes.getProperty("column"));
        String fragment = attributes.getProperty("fragment");
        columnNames.forEach(columnName -> {
            VoNameFragmentGeneratorConfiguration voNameFragmentGeneratorConfiguration = new VoNameFragmentGeneratorConfiguration(context, tc);
            voNameFragmentGeneratorConfiguration.setColumn(columnName);
            if (stringHasValue(fragment)) {
                voNameFragmentGeneratorConfiguration.setFragment(fragment);
            }
            configuration.addVoNameFragmentGeneratorConfiguration(voNameFragmentGeneratorConfiguration);
        });
    }

    private void parseModelChildNodeProperty(Context context, TableConfiguration tc, Node node, AbstractModelGeneratorConfiguration configuration) {
        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);

            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(configuration, childNode);
                    break;
                case ("overridePropertyValue"):
                    configuration.addOverrideColumnConfigurations(parseVoOverrideColumn(context, tc, childNode));
                    break;
                case ("additionalProperty"):
                    configuration.addAdditionalPropertyConfigurations(parseAdditionalProperty(context, tc, childNode));
                    break;
                case ("nameFragment"):
                    parseNameFragment(context, tc, childNode, configuration);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }
    }

    private void parseInnerListView(TableConfiguration tc, Node node, VoViewGeneratorConfiguration configuration) {
        InnerListViewConfiguration innerListViewGeneratorConfiguration = new InnerListViewConfiguration();
        Properties attributes = parseAttributes(node);
        parseTableListCommon(attributes, innerListViewGeneratorConfiguration);
        String height = attributes.getProperty("height");
        if (stringHasValue(height)) {
            innerListViewGeneratorConfiguration.setHeight(height);
        }
        String width = attributes.getProperty("width");
        if (stringHasValue(width)) {
            innerListViewGeneratorConfiguration.setWidth(width);
        }
        String evenRow = attributes.getProperty("evenRow");
        if (stringHasValue(evenRow)) {
            innerListViewGeneratorConfiguration.setEven(Boolean.parseBoolean(evenRow));
        }
        String editExtendsForm = attributes.getProperty("editExtendsForm");
        if (stringHasValue(editExtendsForm)) {
            if (!"none".equals(editExtendsForm)) {
                innerListViewGeneratorConfiguration.setEditExtendsForm(editExtendsForm);
            }
        } else {
            if (!tc.getHtmlMapGeneratorConfigurations().isEmpty()) {
                String simpleViewPath = tc.getHtmlMapGeneratorConfigurations().get(0).getSimpleViewPath();
                String fileName = substringAfterLast(substringAfterLast(simpleViewPath, "/"), "\\");
                innerListViewGeneratorConfiguration.setEditExtendsForm(fileName);
            }
        }
        String vxeListButtons = attributes.getProperty(PropertyRegistry.ELEMENT_VXE_LIST_BUTTONS);
        if (stringHasValue(vxeListButtons)) {
            innerListViewGeneratorConfiguration.setVxeListButtons(splitToList(vxeListButtons));
        }
        //计算属性及子元素
        NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node childNode = childNodes.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(innerListViewGeneratorConfiguration, childNode);
                    break;
                case PropertyRegistry.ELEMENT_HTML_ELEMENT_DESCRIPTOR:
                    HtmlElementDescriptor htmlElementDescriptor = parseHtmlElementDescriptor(childNode);
                    if (htmlElementDescriptor != null) {
                        innerListViewGeneratorConfiguration.getHtmlElements().add(htmlElementDescriptor);
                    }
                    break;
                case "listColumnDescriptor":
                    List<ListColumnConfiguration> listColumnDescriptors = parseListColumnDescriptor(childNode);
                    innerListViewGeneratorConfiguration.getListColumnConfigurations().addAll(listColumnDescriptors);
                    break;
                case (PropertyRegistry.ELEMENT_HTML_BUTTON):
                    HtmlButtonGeneratorConfiguration htmlButton = parseHtmlButton(childNode);
                    innerListViewGeneratorConfiguration.getHtmlButtons().add(htmlButton);
                    break;
                case ("queryColumn"):
                    QueryColumnConfiguration queryColumnConfiguration = parseQueryColumn(tc, childNode);
                    innerListViewGeneratorConfiguration.getQueryColumnConfigurations().add(queryColumnConfiguration);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }
        //根据属性赋值
        String htmlHiddenFields = innerListViewGeneratorConfiguration.getProperty("htmlHiddenFields");
        if (stringHasValue(htmlHiddenFields)) {
            innerListViewGeneratorConfiguration.getDefaultHiddenFields().addAll(splitToSet(htmlHiddenFields));
        }
        String htmlReadonlyFields = innerListViewGeneratorConfiguration.getProperty(PropertyRegistry.ANY_HTML_READONLY_FIELDS);
        if (stringHasValue(htmlReadonlyFields)) {
            innerListViewGeneratorConfiguration.getReadonlyFields().addAll(splitToList(htmlReadonlyFields));
        }
        String requiredColumns = innerListViewGeneratorConfiguration.getProperty(PropertyRegistry.ELEMENT_REQUIRED_COLUMNS);
        if (stringHasValue(requiredColumns)) {
            innerListViewGeneratorConfiguration.getRequiredColumns().addAll(splitToList(requiredColumns));
        }
        configuration.getInnerListViewConfigurations().add(innerListViewGeneratorConfiguration);
    }

    private List<ListColumnConfiguration> parseListColumnDescriptor(Node node) {
        Properties attributes = parseAttributes(node);
        String fieldStr = attributes.getProperty("field");
        Set<String> fields = splitToSet(fieldStr);
        List<ListColumnConfiguration> listColumnConfigurations = new ArrayList<>();
        for (String field : fields) {
            ListColumnConfiguration listColumnConfiguration = new ListColumnConfiguration();
            if (stringHasValue(field)) {
                listColumnConfiguration.setField(field);
            }
            String width = attributes.getProperty("width");
            if (stringHasValue(width)) {
                listColumnConfiguration.setWidth(width);
            }
            String minWidth = attributes.getProperty("minWidth");
            if (stringHasValue(minWidth)) {
                listColumnConfiguration.setMinWidth(Integer.parseInt(minWidth));
            }
            String fixed = attributes.getProperty("fixed");
            if (stringHasValue(fixed)) {
                listColumnConfiguration.setFixed(fixed);
            }
            String templet = attributes.getProperty("templet");
            if (stringHasValue(templet)) {
                listColumnConfiguration.setTemplet(templet);
            }
            String style = attributes.getProperty("style");
            if (stringHasValue(style)) {
                listColumnConfiguration.setStyle(style);
            }
            String label = attributes.getProperty("label");
            if (stringHasValue(label)) {
                listColumnConfiguration.setLabel(label);
            }
            String align = attributes.getProperty("align");
            if (stringHasValue(align)) {
                listColumnConfiguration.setAlign(align);
            }
            parseChildNodeOnlyProperty(listColumnConfiguration, node);
            listColumnConfigurations.add(listColumnConfiguration);
        }
        return listColumnConfigurations;
    }

    private void parseColumnRenderFun(Context context, TableConfiguration tc, AbstractModelGeneratorConfiguration configuration, Node childNode) {
        VoColumnRenderFunGeneratorConfiguration voColumnRenderFunGeneratorConfiguration = new VoColumnRenderFunGeneratorConfiguration(context, tc);
        Properties attributes = parseAttributes(childNode);
        String fieldNames = attributes.getProperty(PropertyRegistry.ELEMENT_FIELD_NAMES);
        if (stringHasValue(fieldNames)) {
            voColumnRenderFunGeneratorConfiguration.setFieldNames(splitToList(fieldNames));
        }
        String renderFun = attributes.getProperty(PropertyRegistry.ELEMENT_RENDER_FUN);
        if (stringHasValue(renderFun)) {
            if (PropertyRegistry.ELEMENT_EXTEND_FUNC_OTHER.equals(renderFun)) {
                String extendFuncOther = attributes.getProperty(PropertyRegistry.ELEMENT_EXTEND_FUNC_OTHER);
                if (stringHasValue(extendFuncOther)) {
                    voColumnRenderFunGeneratorConfiguration.setRenderFun(extendFuncOther);
                } else {
                    voColumnRenderFunGeneratorConfiguration.setRenderFun(renderFun);
                }
            } else {
                voColumnRenderFunGeneratorConfiguration.setRenderFun(renderFun);
            }
        }
        configuration.addVoColumnRenderFunGeneratorConfiguration(voColumnRenderFunGeneratorConfiguration);
    }


    private void parseVoModel(Context context, TableConfiguration tc, Node node, VoGeneratorConfiguration voGeneratorConfiguration) {
        Properties attributes = parseAttributes(node);
        VoModelGeneratorConfiguration voModelGeneratorConfiguration = new VoModelGeneratorConfiguration(context, tc);
        parseColumnsList(attributes, voModelGeneratorConfiguration, voGeneratorConfiguration);
        String includeColumns = attributes.getProperty(PropertyRegistry.ELEMENT_INCLUDE_COLUMNS);
        if (stringHasValue(includeColumns)) {
            voModelGeneratorConfiguration.setIncludeColumns(splitToList(includeColumns));
        }
        String excludeColumns = attributes.getProperty(PropertyRegistry.ELEMENT_EXCLUDE_COLUMNS);
        if (stringHasValue(excludeColumns)) {
            voModelGeneratorConfiguration.setExcludeColumns(splitToSet(excludeColumns));
        }
        //EqualsAndHashCodeColumns
        String ehAttr = attributes.getProperty(PropertyRegistry.ANY_EQUALS_AND_HASH_CODE);
        if (stringHasValue(ehAttr)) {
            voModelGeneratorConfiguration.setEqualsAndHashCodeColumns(splitToList(ehAttr));
        } else {
            voModelGeneratorConfiguration.getEqualsAndHashCodeColumns().addAll(voGeneratorConfiguration.getEqualsAndHashCodeColumns());
        }
        if (!voModelGeneratorConfiguration.getEqualsAndHashCodeColumns().isEmpty()) {
            List<String> distinct = voModelGeneratorConfiguration.getEqualsAndHashCodeColumns().stream().distinct().collect(Collectors.toList());
            voModelGeneratorConfiguration.setEqualsAndHashCodeColumns(distinct);
        }

        // 继承model的javaModelCollection创建的属性
        tc.getRelationGeneratorConfigurations().forEach(relationConfiguration -> {
            VoAdditionalPropertyGeneratorConfiguration additionalPropertyGeneratorConfiguration = new VoAdditionalPropertyGeneratorConfiguration(context, tc);
            additionalPropertyGeneratorConfiguration.setName(relationConfiguration.getPropertyName());
            additionalPropertyGeneratorConfiguration.setRemark(relationConfiguration.getRemark());
            String type = relationConfiguration.getVoModelTye() != null ? relationConfiguration.getVoModelTye() : relationConfiguration.getJavaType();
            if (relationConfiguration.getType().equals(RelationTypeEnum.collection)) {
                additionalPropertyGeneratorConfiguration.setType("java.util.List<" + type + ">");
                additionalPropertyGeneratorConfiguration.getImportedTypes().add("java.util.List");
            } else {
                additionalPropertyGeneratorConfiguration.setType(type);
            }
            additionalPropertyGeneratorConfiguration.getImportedTypes().add(type);
        });
        parseModelChildNodeProperty(context, tc, node, voModelGeneratorConfiguration);
        //继承vo的附加属性
        VCollectionUtil.addAllIfNotContains(voModelGeneratorConfiguration.getAdditionalPropertyConfigurations(), voGeneratorConfiguration.getAdditionalPropertyConfigurations());
        //添加到vo配置
        voGeneratorConfiguration.setVoModelConfiguration(voModelGeneratorConfiguration);
    }

    private void parseVoCreate(Context context, TableConfiguration tc, Node node, VoGeneratorConfiguration voGeneratorConfiguration) {
        Properties attributes = parseAttributes(node);
        VoCreateGeneratorConfiguration configuration = new VoCreateGeneratorConfiguration(context, tc);
        parseColumnsList(attributes, configuration, voGeneratorConfiguration);
        String includeColumns = attributes.getProperty(PropertyRegistry.ELEMENT_INCLUDE_COLUMNS);
        if (stringHasValue(includeColumns)) {
            configuration.setIncludeColumns(splitToList(includeColumns));
        }
        String requiredColumns = attributes.getProperty(PropertyRegistry.ELEMENT_REQUIRED_COLUMNS);
        if (stringHasValue(requiredColumns)) {
            configuration.setRequiredColumns(splitToSet(requiredColumns));
        }

        Set<String> validateIgnoreColumns = splitToSet(attributes.getProperty(PropertyRegistry.ELEMENT_VALIDATE_IGNORE_COLUMNS));
        if (validateIgnoreColumns.isEmpty()) {
            validateIgnoreColumns.add(DefaultColumnNameEnum.ID.columnName());
        }

        String isSelective = attributes.getProperty(PropertyRegistry.ELEMENT_ENABLE_SELECTIVE);
        if (stringHasValue(isSelective)) {
            configuration.setEnableSelective(Boolean.parseBoolean(isSelective));
        }

        //EqualsAndHashCodeColumns
        String ehAttr = attributes.getProperty(PropertyRegistry.ANY_EQUALS_AND_HASH_CODE);
        if (stringHasValue(ehAttr)) {
            configuration.setEqualsAndHashCodeColumns(splitToList(ehAttr));
        } else {
            configuration.getEqualsAndHashCodeColumns().addAll(voGeneratorConfiguration.getEqualsAndHashCodeColumns());
        }
        if (!configuration.getEqualsAndHashCodeColumns().isEmpty()) {
            List<String> distinct = configuration.getEqualsAndHashCodeColumns().stream().distinct().collect(Collectors.toList());
            configuration.setEqualsAndHashCodeColumns(distinct);
        }

        validateIgnoreColumns.addAll(tc.getValidateIgnoreColumns());
        configuration.setValidateIgnoreColumns(validateIgnoreColumns);

        parseModelChildNodeProperty(context, tc, node, configuration);
        //继承vo的附加属性
        VCollectionUtil.addAllIfNotContains(configuration.getAdditionalPropertyConfigurations(), voGeneratorConfiguration.getAdditionalPropertyConfigurations());
        //添加到vo配置
        voGeneratorConfiguration.setVoCreateConfiguration(configuration);
    }

    private void parseVoUpdate(Context context, TableConfiguration tc, Node node, VoGeneratorConfiguration voGeneratorConfiguration) {
        Properties attributes = parseAttributes(node);
        VoUpdateGeneratorConfiguration configuration = new VoUpdateGeneratorConfiguration(context, tc);
        parseColumnsList(attributes, configuration, voGeneratorConfiguration);
        String includeColumns = attributes.getProperty(PropertyRegistry.ELEMENT_INCLUDE_COLUMNS);
        if (stringHasValue(includeColumns)) {
            configuration.setIncludeColumns(splitToList(includeColumns));
        }
        String requiredColumns = attributes.getProperty(PropertyRegistry.ELEMENT_REQUIRED_COLUMNS);
        if (stringHasValue(requiredColumns)) {
            configuration.setRequiredColumns(splitToList(requiredColumns));
        }

        Set<String> validateIgnoreColumns = splitToSet(attributes.getProperty(PropertyRegistry.ELEMENT_VALIDATE_IGNORE_COLUMNS));
        validateIgnoreColumns.addAll(tc.getValidateIgnoreColumns());
        configuration.setValidateIgnoreColumns(validateIgnoreColumns);

        String isSelective = attributes.getProperty(PropertyRegistry.ELEMENT_ENABLE_SELECTIVE);
        if (stringHasValue(isSelective)) {
            configuration.setEnableSelective(Boolean.parseBoolean(isSelective));
        }

        //EqualsAndHashCodeColumns
        String ehAttr = attributes.getProperty(PropertyRegistry.ANY_EQUALS_AND_HASH_CODE);
        if (stringHasValue(ehAttr)) {
            configuration.setEqualsAndHashCodeColumns(splitToList(ehAttr));
        } else {
            configuration.getEqualsAndHashCodeColumns().addAll(voGeneratorConfiguration.getEqualsAndHashCodeColumns());
        }
        if (!configuration.getEqualsAndHashCodeColumns().isEmpty()) {
            List<String> distinct = configuration.getEqualsAndHashCodeColumns().stream().distinct().collect(Collectors.toList());
            configuration.setEqualsAndHashCodeColumns(distinct);
        }

        parseModelChildNodeProperty(context, tc, node, configuration);
        //继承vo的附加属性
        VCollectionUtil.addAllIfNotContains(configuration.getAdditionalPropertyConfigurations(), voGeneratorConfiguration.getAdditionalPropertyConfigurations());
        //添加到vo配置
        voGeneratorConfiguration.setVoUpdateConfiguration(configuration);
    }

    private void parseVoExcel(Context context, TableConfiguration tc, Node node, VoGeneratorConfiguration voGeneratorConfiguration) {
        Properties attributes = parseAttributes(node);
        VoExcelGeneratorConfiguration voExcelGeneratorConfiguration = new VoExcelGeneratorConfiguration(context, tc);
        parseColumnsList(attributes, voExcelGeneratorConfiguration, voGeneratorConfiguration);
        String includeFields = attributes.getProperty(PropertyRegistry.ELEMENT_INCLUDE_FIELDS);
        if (stringHasValue(includeFields)) {
            voExcelGeneratorConfiguration.setExportIncludeFields(splitToList(includeFields));
        }
        String excludeFields = attributes.getProperty(PropertyRegistry.ELEMENT_EXCLUDE_FIELDS);
        if (stringHasValue(excludeFields)) {
            voExcelGeneratorConfiguration.setExportExcludeFields(splitToSet(excludeFields));
        }
        String ignoreFields = attributes.getProperty(PropertyRegistry.ELEMENT_IGNORE_FIELDS);
        if (stringHasValue(ignoreFields)) {
            voExcelGeneratorConfiguration.setExportIgnoreFields(splitToSet(ignoreFields));
        }

        String importInclude = attributes.getProperty(PropertyRegistry.ELEMENT_IMPORT_INCLUDE_COLUMNS);
        if (stringHasValue(importInclude)) {
            voExcelGeneratorConfiguration.setImportIncludeColumns(splitToList(importInclude));
        }
        String importExclude = attributes.getProperty(PropertyRegistry.ELEMENT_IMPORT_EXCLUDE_COLUMNS);
        if (stringHasValue(importExclude)) {
            voExcelGeneratorConfiguration.setImportExcludeColumns(splitToSet(importExclude));
        }
        String importIgnoreFields = attributes.getProperty(PropertyRegistry.ELEMENT_IMPORT_IGNORE_FIELDS);
        if (stringHasValue(importIgnoreFields)) {
            voExcelGeneratorConfiguration.setImportIgnoreFields(splitToSet(importIgnoreFields));
        }

        //EqualsAndHashCodeColumns
        String ehAttr = attributes.getProperty(PropertyRegistry.ANY_EQUALS_AND_HASH_CODE);
        if (stringHasValue(ehAttr)) {
            voExcelGeneratorConfiguration.setEqualsAndHashCodeColumns(splitToList(ehAttr));
        } else {
            voExcelGeneratorConfiguration.getEqualsAndHashCodeColumns().addAll(voGeneratorConfiguration.getEqualsAndHashCodeColumns());
        }
        if (!voExcelGeneratorConfiguration.getEqualsAndHashCodeColumns().isEmpty()) {
            List<String> distinct = voExcelGeneratorConfiguration.getEqualsAndHashCodeColumns().stream().distinct().collect(Collectors.toList());
            voExcelGeneratorConfiguration.setEqualsAndHashCodeColumns(distinct);
        }

        parseModelChildNodeProperty(context, tc, node, voExcelGeneratorConfiguration);
        //继承vo的附加属性
        VCollectionUtil.addAllIfNotContains(voExcelGeneratorConfiguration.getAdditionalPropertyConfigurations(), voGeneratorConfiguration.getAdditionalPropertyConfigurations());
        //添加到vo配置
        voGeneratorConfiguration.setVoExcelConfiguration(voExcelGeneratorConfiguration);
    }

    private void parseVoExcelImportWorkflow(Context context, TableConfiguration tc, Node node,
                                            VoGeneratorConfiguration voGeneratorConfiguration) {
        Properties attributes = parseAttributes(node);
        VoExcelImportWorkflowConfiguration configuration =
                new VoExcelImportWorkflowConfiguration(context, tc);
        configuration.setGenerate(Boolean.parseBoolean(attributes.getProperty("generate", "false")));

        String includeColumns = attributes.getProperty("importIncludeColumns");
        if (stringHasValue(includeColumns)) {
            configuration.setImportIncludeColumns(splitToList(includeColumns));
        }
        String excludeColumns = attributes.getProperty("importExcludeColumns");
        if (stringHasValue(excludeColumns)) {
            configuration.setImportExcludeColumns(splitToSet(excludeColumns));
        }
        String ignoreFields = attributes.getProperty("importIgnoreFields");
        if (stringHasValue(ignoreFields)) {
            configuration.setImportIgnoreFields(splitToSet(ignoreFields));
        }
        String requiredParams = attributes.getProperty("importRequiredParams");
        if (stringHasValue(requiredParams)) {
            configuration.setImportRequiredParams(splitToSet(requiredParams));
        }

        if (configuration.isGenerate()) {
            configuration.setMaxInputBytes(parseRequiredPositiveLong(attributes, "maxInputBytes"));
            configuration.setMaxExpandedBytes(parseRequiredPositiveLong(attributes, "maxExpandedBytes"));
            configuration.setMaxEntryBytes(parseRequiredPositiveLong(attributes, "maxEntryBytes"));
            configuration.setMaxZipEntries(parseRequiredPositiveInt(attributes, "maxZipEntries"));
            configuration.setMaxRows(parseRequiredPositiveInt(attributes, "maxRows"));
            configuration.setMaxErrorMessages(parseRequiredPositiveInt(attributes, "maxErrorMessages"));
            if (configuration.getMaxInputBytes() > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("excelImport maxInputBytes must not exceed " + Integer.MAX_VALUE);
            }
            if (configuration.getMaxEntryBytes() > configuration.getMaxExpandedBytes()) {
                throw new IllegalArgumentException("excelImport maxEntryBytes must not exceed maxExpandedBytes");
            }
        }

        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);
            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(configuration, childNode);
                    break;
                case "additionalProperty":
                    configuration.addAdditionalPropertyConfigurations(
                            parseAdditionalProperty(context, tc, childNode));
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }
        VCollectionUtil.addAllIfNotContains(configuration.getAdditionalPropertyConfigurations(),
                voGeneratorConfiguration.getAdditionalPropertyConfigurations());
        voGeneratorConfiguration.setVoExcelImportWorkflowConfiguration(configuration);
    }

    private long parseRequiredPositiveLong(Properties attributes, String name) {
        String value = attributes.getProperty(name);
        if (!stringHasValue(value)) {
            throw new IllegalArgumentException("excelImport requires an explicit " + name);
        }
        try {
            long parsed = Long.parseLong(value);
            if (parsed < 1) {
                throw new IllegalArgumentException("excelImport requires a positive " + name);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("excelImport " + name + " must be a positive integer", e);
        }
    }

    private int parseRequiredPositiveInt(Properties attributes, String name) {
        String value = attributes.getProperty(name);
        if (!stringHasValue(value)) {
            throw new IllegalArgumentException("excelImport requires an explicit " + name);
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 1) {
                throw new IllegalArgumentException("excelImport requires a positive " + name);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("excelImport " + name + " must be a positive integer", e);
        }
    }

    private void parseVoView(Context context, TableConfiguration tc, Node node, VoGeneratorConfiguration voGeneratorConfiguration) {
        VoViewGeneratorConfiguration voViewGeneratorConfiguration = new VoViewGeneratorConfiguration(context, tc);
        Properties attributes = parseAttributes(node);
        parseColumnsList(attributes, voViewGeneratorConfiguration, voGeneratorConfiguration);
        parseTableListCommon(attributes, voViewGeneratorConfiguration);
        String includeColumns = attributes.getProperty(PropertyRegistry.ELEMENT_INCLUDE_COLUMNS);
        if (stringHasValue(includeColumns)) {
            voViewGeneratorConfiguration.setIncludeColumns(splitToList(includeColumns));
        }
        String viewIcon = attributes.getProperty("viewMenuIcon");
        if (stringHasValue(viewIcon)) {
            voViewGeneratorConfiguration.setViewMenuIcon(viewIcon);
        } else {
            voViewGeneratorConfiguration.setViewMenuIcon(GlobalConstant.VIEW_VO_DEFAULT_ICON);
        }
        String enableShortcut = attributes.getProperty("enableShortcut");
        if (stringHasValue(enableShortcut)) {
            voViewGeneratorConfiguration.setEnableShortcut(Boolean.parseBoolean(enableShortcut));
        }
        String enablePreview = attributes.getProperty("enablePreview");
        if (stringHasValue(enablePreview)) {
            voViewGeneratorConfiguration.setEnablePreview(Boolean.parseBoolean(enablePreview));
        }
        //EqualsAndHashCodeColumns
        String equalsHashCode = attributes.getProperty(PropertyRegistry.ANY_EQUALS_AND_HASH_CODE);
        if (stringHasValue(equalsHashCode)) {
            voViewGeneratorConfiguration.setEqualsAndHashCodeColumns(splitToList(equalsHashCode));
        } else {
            voViewGeneratorConfiguration.getEqualsAndHashCodeColumns().addAll(voGeneratorConfiguration.getEqualsAndHashCodeColumns());
        }
        if (!voViewGeneratorConfiguration.getEqualsAndHashCodeColumns().isEmpty()) {
            List<String> distinct = voViewGeneratorConfiguration.getEqualsAndHashCodeColumns().stream().distinct().collect(Collectors.toList());
            voViewGeneratorConfiguration.setEqualsAndHashCodeColumns(distinct);
        }

        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);

            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            switch (childNode.getNodeName()) {
                case "property":
                    parseProperty(voViewGeneratorConfiguration, childNode);
                    break;
                case ("overridePropertyValue"):
                    voViewGeneratorConfiguration.addOverrideColumnConfigurations(parseVoOverrideColumn(context, tc, childNode));
                    break;
                case ("additionalProperty"):
                    //继承vo的附件属性
                    voViewGeneratorConfiguration.addAdditionalPropertyConfigurations(parseAdditionalProperty(context, tc, childNode));
                    break;
                case ("columnRenderFun"):
                    parseColumnRenderFun(context, tc, voViewGeneratorConfiguration, childNode);
                    break;
                case ("innerListView"):
                    parseInnerListView(tc, childNode, voViewGeneratorConfiguration);
                    break;
                case (PropertyRegistry.ELEMENT_HTML_BUTTON):
                    HtmlButtonGeneratorConfiguration htmlButton = parseHtmlButton(childNode);
                    voViewGeneratorConfiguration.getHtmlButtons().add(htmlButton);
                    break;
                case ("queryColumn"):
                    QueryColumnConfiguration queryColumnConfiguration = parseQueryColumn(tc, childNode);
                    voViewGeneratorConfiguration.addQueryColumnConfigurations(queryColumnConfiguration);
                    break;
                case ("filterColumn"):
                    FilterColumnConfiguration filterColumnConfiguration = parseFilterColumn(tc, childNode);
                    voViewGeneratorConfiguration.addFilterColumnsConfigurations(filterColumnConfiguration);
                    break;
                case ("fieldOverrides"):
                    ViewFieldOverrideConfiguration viewFieldOverrideConfiguration = parseFieldOverrides(childNode);
                    voViewGeneratorConfiguration.addViewFieldOverrideConfiguration(viewFieldOverrideConfiguration);
                    break;
                default:
                    warnings.add(getString("Warning.21", childNode.getNodeName()));
                    log.warn(getString("Warning.21", childNode.getNodeName()));
                    break;
            }
        }
        //继承vo的附件属性
        VCollectionUtil.addAllIfNotContains(voViewGeneratorConfiguration.getAdditionalPropertyConfigurations(), voGeneratorConfiguration.getAdditionalPropertyConfigurations());
        voGeneratorConfiguration.setVoViewConfiguration(voViewGeneratorConfiguration);
    }

    private void parseTableListCommon(Properties attributes, AbstractTableListCommonConfiguration voViewGeneratorConfiguration) {

        String title = attributes.getProperty("title");
        if (stringHasValue(title)) {
            voViewGeneratorConfiguration.setTitle(title);
        }
        String  showTitle = attributes.getProperty("showTitle");
        if (stringHasValue(showTitle)) {
            voViewGeneratorConfiguration.setShowTitle(Boolean.parseBoolean(showTitle));
        }
        String size = attributes.getProperty("size");
        if (stringHasValue(size)) {
            voViewGeneratorConfiguration.setSize(size);
        }
        String listKey = attributes.getProperty("listKey");
        if (stringHasValue(listKey)) {
            voViewGeneratorConfiguration.setListKey(listKey);
        }
        String indexColumn = attributes.getProperty("indexColumn");
        if (stringHasValue(indexColumn)) {
            voViewGeneratorConfiguration.setIndexColumn(indexColumn);
        }
        String actionColumnFixed = attributes.getProperty("actionColumnFixed");
        if (stringHasValue(actionColumnFixed)) {
            voViewGeneratorConfiguration.setActionColumnFixed(actionColumnFixed);
        }
        String toolbar = attributes.getProperty("toolbar");
        if (stringHasValue(toolbar)) {
            voViewGeneratorConfiguration.setToolbar(splitToList(toolbar));
        }
        String actionColumn = attributes.getProperty(PropertyRegistry.ELEMENT_ACTION_COLUMN);
        if (stringHasValue(actionColumn)) {
            voViewGeneratorConfiguration.setActionColumn(splitToList(actionColumn));
        }
        String indexColumnFixed = attributes.getProperty("indexColumnFixed");
        if (stringHasValue(indexColumnFixed)) {
            voViewGeneratorConfiguration.setIndexColumnFixed(indexColumnFixed);
        }
        String actionColumnWidth = attributes.getProperty("actionColumnWidth");
        if (stringHasValue(actionColumnWidth)) {
            voViewGeneratorConfiguration.setActionColumnWidth(actionColumnWidth);
        }
        String queryColumns = attributes.getProperty("queryColumns");
        if (stringHasValue(queryColumns)) {
            voViewGeneratorConfiguration.setQueryColumns(splitToList(queryColumns));
        }
        String fuzzyColumns = attributes.getProperty("fuzzyColumns");
        if (stringHasValue(fuzzyColumns)) {
            voViewGeneratorConfiguration.setFuzzyColumns(splitToList(fuzzyColumns));
        }
        String filterColumns = attributes.getProperty("filterColumns");
        if (stringHasValue(filterColumns)) {
            voViewGeneratorConfiguration.setFilterColumns(splitToList(filterColumns));
        }
        String defaultDisplayFields = attributes.getProperty("defaultDisplayFields");
        if (stringHasValue(defaultDisplayFields)) {
            voViewGeneratorConfiguration.setDefaultDisplayFields(splitToList(defaultDisplayFields));
        }

        String defaultHiddenFields = attributes.getProperty("defaultHiddenFields");
        if (stringHasValue(defaultHiddenFields)) {
            voViewGeneratorConfiguration.setDefaultHiddenFields(splitToSet(defaultHiddenFields));
        }
        String enablePager = attributes.getProperty("enablePager");
        if (stringHasValue(enablePager)) {
            voViewGeneratorConfiguration.setEnablePager(Boolean.parseBoolean(enablePager));
        }
        String defaultToolbar = attributes.getProperty("defaultToolbar");
        if (stringHasValue(defaultToolbar)) {
            voViewGeneratorConfiguration.setDefaultToolbar(splitToList(defaultToolbar));
        }
        String parentMenuId = attributes.getProperty("parentMenuId");
        if (stringHasValue(parentMenuId)) {
            voViewGeneratorConfiguration.setParentMenuId(parentMenuId);
        }
        String viewMenuElIcon = attributes.getProperty("viewMenuElIcon");
        if (stringHasValue(viewMenuElIcon)) {
            voViewGeneratorConfiguration.setViewMenuElIcon(viewMenuElIcon);
        }
        String categoryTreeUrl = attributes.getProperty("categoryTreeUrl");
        if (stringHasValue(categoryTreeUrl)) {
            voViewGeneratorConfiguration.setCategoryTreeUrl(categoryTreeUrl);
        }

        String multiple = attributes.getProperty("categoryTreeMultiple");
        if (stringHasValue(multiple)) {
            voViewGeneratorConfiguration.setCategoryTreeMultiple(Boolean.parseBoolean(multiple));
        }

        String uiFrameType = attributes.getProperty("uiFrameType");
        if (stringHasValue(uiFrameType)) {
            voViewGeneratorConfiguration.setUiFrameType(ViewVoUiFrameEnum.getEnum(uiFrameType));
        }
        String tableType = attributes.getProperty("tableType");
        if (stringHasValue(tableType)) {
            voViewGeneratorConfiguration.setTableType(tableType);
        }
        String totalRow = attributes.getProperty("totalRow");
        if (stringHasValue(totalRow)) {
            voViewGeneratorConfiguration.setTotalRow(Boolean.parseBoolean(totalRow));
        }
        String totalFields = attributes.getProperty("totalFields");
        if (stringHasValue(totalFields)) {
            voViewGeneratorConfiguration.setTotalFields(splitToSet(totalFields));
        }
        String totalText = attributes.getProperty("totalText");
        if (stringHasValue(totalText)) {
            voViewGeneratorConfiguration.setTotalText(totalText);
        }
        String defaultFilterExpr = attributes.getProperty("defaultFilterExpr");
        if (stringHasValue(defaultFilterExpr)) {
            voViewGeneratorConfiguration.setDefaultFilterExpr(defaultFilterExpr);
        }
        String showRowNumber = attributes.getProperty("showRowNumber");
        if (stringHasValue(showRowNumber)) {
            voViewGeneratorConfiguration.setShowRowNumber(Boolean.parseBoolean(showRowNumber));
        }
        String defaultSort = attributes.getProperty("defaultSort");
        if (stringHasValue(defaultSort)) {
            voViewGeneratorConfiguration.setDefaultSort(defaultSort);
        }
        String showActionColumn = attributes.getProperty("showActionColumn");
        if (stringHasValue(showActionColumn)) {
            voViewGeneratorConfiguration.setShowActionColumn(showActionColumn);
        }
        String editFormIn = attributes.getProperty("editFormIn");
        if (stringHasValue(editFormIn)) {
            voViewGeneratorConfiguration.setEditFormIn(editFormIn);
        }
        String detailFormIn = attributes.getProperty("detailFormIn");
        if (stringHasValue(detailFormIn)) {
            voViewGeneratorConfiguration.setDetailFormIn(detailFormIn);
        }
    }

    private ViewFieldOverrideConfiguration parseFieldOverrides(Node childNode) {
        ViewFieldOverrideConfiguration viewFieldOverrideConfiguration = new ViewFieldOverrideConfiguration();
        Properties attributes = parseAttributes(childNode);
        String fields = attributes.getProperty("fields");
        if (stringHasValue(fields)) {
            viewFieldOverrideConfiguration.setFields(splitToList(fields));
        }
        String label = attributes.getProperty("label");
        if (stringHasValue(label)) {
            viewFieldOverrideConfiguration.setLabel(label);
        }
        String width = attributes.getProperty("width");
        if (stringHasValue(width)) {
            viewFieldOverrideConfiguration.setWidth(width);
        }
        String minWidth = attributes.getProperty("minWidth");
        if (stringHasValue(minWidth)) {
            viewFieldOverrideConfiguration.setMinWidth(minWidth);
        }
        String align = attributes.getProperty("align");
        if (stringHasValue(align)) {
            viewFieldOverrideConfiguration.setAlign(align);
        }
        String fixed = attributes.getProperty("fixed");
        if (stringHasValue(fixed)) {
            viewFieldOverrideConfiguration.setFixed(fixed);
        }
        String headerAlign = attributes.getProperty("headerAlign");
        if (stringHasValue(headerAlign)) {
            viewFieldOverrideConfiguration.setHeaderAlign(headerAlign);
        }
        String sort = attributes.getProperty("sort");
        if (stringHasValue(sort)) {
            viewFieldOverrideConfiguration.setSort(Boolean.parseBoolean(sort));
        }
        String hide = attributes.getProperty("hide");
        if (stringHasValue(hide)) {
            viewFieldOverrideConfiguration.setHide(Boolean.parseBoolean(hide));
        }
        String edit = attributes.getProperty("edit");
        if (stringHasValue(edit)) {
            viewFieldOverrideConfiguration.setEdit(Boolean.parseBoolean(edit));
        }
        return viewFieldOverrideConfiguration;
    }

    QueryColumnConfiguration parseQueryColumn(TableConfiguration tc, Node childNode) {
        QueryColumnConfiguration queryColumnConfiguration = new QueryColumnConfiguration(tc);
        Properties attributes = parseAttributes(childNode);
        String column = attributes.getProperty("column");
        if (stringHasValue(column)) {
            queryColumnConfiguration.setColumn(column);
        }
        String tagName = attributes.getProperty("tagType");
        if (stringHasValue(tagName)) {
            queryColumnConfiguration.setTagName(HtmlElementTagTypeEnum.ofCodeName(tagName));
        }
        String remark = attributes.getProperty("remark");
        if (stringHasValue(remark)) {
            queryColumnConfiguration.setRemark(remark);
        }
        String queryMode = attributes.getProperty("queryMode");
        if (stringHasValue(queryMode)) {
            queryColumnConfiguration.setQueryMode(QueryModesEnum.ofCodeName(queryMode));
        }
        String fieldType = attributes.getProperty("fieldType");
        if (stringHasValue(fieldType)) {
            queryColumnConfiguration.setFieldType(FieldTypeEnum.of(fieldType));
        }
        String order = attributes.getProperty("order");
        if (stringHasValue(order)) {
            queryColumnConfiguration.setOrder(Integer.parseInt(order));
        }
        String dataFormat = attributes.getProperty("dataFormat");
        if (stringHasValue(dataFormat)) {
            queryColumnConfiguration.setDataFormat(HtmlElementDataFormat.ofCodeName(dataFormat));
        }
        String dataSource = attributes.getProperty("dataSource");
        if (stringHasValue(dataSource)) {
            queryColumnConfiguration.setDataSource(HtmlElementDataSourceEnum.getEnum(dataSource));
        }
        String enumClassFullName = attributes.getProperty("enumClassFullName");
        if (stringHasValue(enumClassFullName)) {
            queryColumnConfiguration.setEnumClassFullName(enumClassFullName);
        }
        String dictCode = attributes.getProperty("dictCode");
        if (stringHasValue(dictCode)) {
            queryColumnConfiguration.setDictCode(dictCode);
        }
        String switchText = attributes.getProperty("switchText");
        if (stringHasValue(switchText)) {
            queryColumnConfiguration.setSwitchText(switchText);
        }
        String dataUrl = attributes.getProperty("dataUrl");
        if (stringHasValue(dataUrl)) {
            queryColumnConfiguration.setDataUrl(dataUrl);
        }
        String multiple = attributes.getProperty("multiple");
        boolean multipleWasSpecified = stringHasValue(multiple);
        if (stringHasValue(multiple)) {
            queryColumnConfiguration.setMultiple(Boolean.parseBoolean(multiple));
        }
        String queryType = attributes.getProperty("queryType");
        if (stringHasValue(queryType)) {
            if (!"field".equals(queryType) && !"condition".equals(queryType)) {
                throw new IllegalArgumentException("queryColumn 的 queryType 仅允许 field 或 condition: " + queryType);
            }
            queryColumnConfiguration.setQueryType(queryType);
        }
        String key = attributes.getProperty("key");
        if (stringHasValue(key)) {
            queryColumnConfiguration.setKey(key);
        }
        NodeList queryColumnChildren = childNode.getChildNodes();
        for (int i = 0; i < queryColumnChildren.getLength(); i++) {
            Node conditionChild = queryColumnChildren.item(i);
            if (conditionChild.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            switch (conditionChild.getNodeName()) {
                case "conditionParam":
                    queryColumnConfiguration.getConditionParamConfigurations().add(parseConditionParam(conditionChild));
                    break;
                case "conditionTerm":
                    queryColumnConfiguration.getConditionTermConfigurations().add(parseConditionTerm(conditionChild));
                    break;
                case "conditionOption":
                    queryColumnConfiguration.getConditionOptionConfigurations().add(parseConditionOption(conditionChild));
                    break;
                case "property":
                    parseProperty(queryColumnConfiguration, conditionChild);
                    break;
                default:
                    warnings.add(getString("Warning.21", conditionChild.getNodeName()));
                    log.warn(getString("Warning.21", conditionChild.getNodeName()));
                    break;
            }
        }
        validateQueryColumn(tc, queryColumnConfiguration, multipleWasSpecified);
        return queryColumnConfiguration;
    }

    /**
     * 解析 {@code <conditionOption>} 选项及其常量条件。
     */
    private ConditionOptionConfiguration parseConditionOption(Node childNode) {
        ConditionOptionConfiguration configuration = new ConditionOptionConfiguration();
        Properties attributes = parseAttributes(childNode);
        configuration.setValue(attributes.getProperty("value"));
        String remark = attributes.getProperty("remark");
        if (stringHasValue(remark)) {
            configuration.setRemark(remark);
        }
        String clear = attributes.getProperty("clear");
        if (stringHasValue(clear)) {
            configuration.setClear(Boolean.parseBoolean(clear));
        }
        NodeList children = childNode.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node conditionChild = children.item(i);
            if (conditionChild.getNodeType() == Node.ELEMENT_NODE
                    && "conditionTerm".equals(conditionChild.getNodeName())) {
                configuration.getConditionTermConfigurations().add(parseConditionTerm(conditionChild));
            }
        }
        return configuration;
    }

    /**
     * 解析 {@code <conditionParam>} 组合条件参数声明。
     */
    private ConditionParamConfiguration parseConditionParam(Node childNode) {
        ConditionParamConfiguration configuration = new ConditionParamConfiguration();
        Properties attributes = parseAttributes(childNode);
        String name = attributes.getProperty("name");
        if (stringHasValue(name)) {
            configuration.setName(name);
        }
        String remark = attributes.getProperty("remark");
        if (stringHasValue(remark)) {
            configuration.setRemark(remark);
        }
        String column = attributes.getProperty("column");
        if (stringHasValue(column)) {
            configuration.setColumn(column);
        }
        String tagName = attributes.getProperty("tagType");
        if (stringHasValue(tagName)) {
            configuration.setTagName(HtmlElementTagTypeEnum.ofCodeName(tagName));
        }
        String fieldType = attributes.getProperty("fieldType");
        if (stringHasValue(fieldType)) {
            configuration.setFieldType(FieldTypeEnum.of(fieldType));
        }
        String dataUrl = attributes.getProperty("dataUrl");
        if (stringHasValue(dataUrl)) {
            configuration.setDataUrl(dataUrl);
        }
        String multiple = attributes.getProperty("multiple");
        if (stringHasValue(multiple)) {
            configuration.setMultiple(Boolean.parseBoolean(multiple));
        }
        String required = attributes.getProperty("required");
        if (stringHasValue(required)) {
            configuration.setRequired(Boolean.parseBoolean(required));
        }
        return configuration;
    }

    /**
     * 解析 {@code <conditionTerm>} 原子条件；操作符命名沿用 DTD 的查询表达式风格，
     * 映射为 {@link QueryConditionOperatorEnum}。
     */
    private ConditionTermConfiguration parseConditionTerm(Node childNode) {
        ConditionTermConfiguration configuration = new ConditionTermConfiguration();
        Properties attributes = parseAttributes(childNode);
        String column = attributes.getProperty("column");
        if (stringHasValue(column)) {
            configuration.setColumn(column);
        }
        String operator = attributes.getProperty("operator");
        if (stringHasValue(operator)) {
            configuration.setOperator(ConditionTermConfiguration.operatorOf(operator));
        }
        String param = attributes.getProperty("param");
        if (stringHasValue(param)) {
            configuration.setParam(param);
        }
        String value = attributes.getProperty("value");
        if (stringHasValue(value)) {
            configuration.setValue(value);
        }
        String valueType = attributes.getProperty("valueType");
        if (stringHasValue(valueType)) {
            configuration.setValueType(switch (valueType) {
                case "string" -> QueryConditionValueTypeEnum.STRING;
                case "number" -> QueryConditionValueTypeEnum.NUMBER;
                case "boolean" -> QueryConditionValueTypeEnum.BOOLEAN;
                default -> throw new IllegalArgumentException("conditionTerm 不支持的 valueType: " + valueType);
            });
        }
        String containsMode = attributes.getProperty("containsMode");
        if (stringHasValue(containsMode)) {
            configuration.setContainsMode(switch (containsMode) {
                case "Token" -> QueryConditionContainsModeEnum.TOKEN;
                case "Text" -> QueryConditionContainsModeEnum.TEXT;
                default -> throw new IllegalArgumentException("conditionTerm 不支持的 containsMode: " + containsMode);
            });
        }
        return configuration;
    }

    /**
     * 校验 {@code <queryColumn>} 结构约束（生成时失败即报错，不生成残缺注解）；
     * 涉及真实列存在性、列名冲突与 typeHandler 的校验由 ViewMetaAnnotationPlugin 在生成阶段执行。
     */
    private void validateQueryColumn(TableConfiguration tc, QueryColumnConfiguration configuration,
                                     boolean multipleWasSpecified) {
        String location = "表 " + tc.getTableName() + " 的 queryColumn";
        if (configuration.isCondition()) {
            if (!stringHasValue(configuration.getKey())) {
                throw new IllegalArgumentException(location + "：queryType=condition 时 key 必填");
            }
            if (stringHasValue(configuration.getColumn())) {
                throw new IllegalArgumentException(location + "[" + configuration.getKey() + "]：condition 项不配置 column");
            }
            List<ConditionTermConfiguration> terms = configuration.getConditionTermConfigurations();
            List<ConditionOptionConfiguration> options = configuration.getConditionOptionConfigurations();
            Map<String, ConditionParamConfiguration> params = new HashMap<>();
            for (ConditionParamConfiguration param : configuration.getConditionParamConfigurations()) {
                if (!stringHasValue(param.getName()) || params.put(param.getName(), param) != null) {
                    throw new IllegalArgumentException(location + "[" + configuration.getKey() + "]：conditionParam 的 name 为空或重复: "
                            + param.getName());
                }
            }
            String conditionLocation = location + "[" + configuration.getKey() + "]";
            if (options.isEmpty()) {
                if (terms.isEmpty()) {
                    throw new IllegalArgumentException(conditionLocation + "：至少需要一个 conditionTerm 或 conditionOption");
                }
                for (ConditionTermConfiguration term : terms) {
                    validateConditionTerm(conditionLocation, term, params);
                }
            } else {
                if (!params.isEmpty() || !terms.isEmpty()) {
                    throw new IllegalArgumentException(conditionLocation
                            + "：conditionOption 与 conditionParam、直接 conditionTerm 互斥");
                }
                validateConditionOptions(conditionLocation, configuration, options, multipleWasSpecified);
            }
        } else {
            if (!stringHasValue(configuration.getColumn())) {
                throw new IllegalArgumentException(location + "：queryType=field 时 column 必填");
            }
            if (!configuration.getConditionParamConfigurations().isEmpty()
                    || !configuration.getConditionTermConfigurations().isEmpty()
                    || !configuration.getConditionOptionConfigurations().isEmpty()) {
                throw new IllegalArgumentException(location + "[" + configuration.getColumn()
                        + "]：field 项不支持 conditionParam/conditionTerm/conditionOption 子节点");
            }
            if (stringHasValue(configuration.getKey())) {
                throw new IllegalArgumentException(location + "[" + configuration.getColumn() + "]：key 仅 queryType=condition 有效");
            }
        }
    }

    private void validateConditionOptions(String location, QueryColumnConfiguration configuration,
                                          List<ConditionOptionConfiguration> options,
                                          boolean multipleWasSpecified) {
        Set<String> values = new HashSet<>();
        int clearCount = 0;
        int ordinaryCount = 0;
        for (ConditionOptionConfiguration option : options) {
            if (!stringHasValue(option.getValue())) {
                throw new IllegalArgumentException(location + "：conditionOption 的 value 必填且不能为空");
            }
            if (!values.add(option.getValue())) {
                throw new IllegalArgumentException(location + "：conditionOption 的 value 重复: " + option.getValue());
            }
            List<ConditionTermConfiguration> optionTerms = option.getConditionTermConfigurations();
            if (option.isClear()) {
                clearCount++;
                if (!optionTerms.isEmpty()) {
                    throw new IllegalArgumentException(location + "：clear=true 的 conditionOption 不得配置 conditionTerm");
                }
            } else {
                ordinaryCount++;
                if (optionTerms.isEmpty()) {
                    throw new IllegalArgumentException(location + "：普通 conditionOption 至少需要一个 conditionTerm: "
                            + option.getValue());
                }
                for (ConditionTermConfiguration term : optionTerms) {
                    if (term.hasParam()) {
                        throw new IllegalArgumentException(location + "：conditionOption 的 conditionTerm 必须使用常量 value，不能使用 param");
                    }
                    validateConditionTerm(location + " 的 conditionOption[" + option.getValue() + "]", term,
                            Collections.emptyMap());
                }
            }
        }
        if (clearCount != 1) {
            throw new IllegalArgumentException(location + "：conditionOption 必须恰好配置一个 clear=true 选项");
        }
        if (ordinaryCount > 20) {
            throw new IllegalArgumentException(location + "：普通 conditionOption 最多允许 20 个");
        }

        HtmlElementTagTypeEnum tagName = configuration.getTagName();
        if (tagName == null || tagName == HtmlElementTagTypeEnum.UNKNOWN) {
            configuration.setTagName(HtmlElementTagTypeEnum.SELECT);
            tagName = HtmlElementTagTypeEnum.SELECT;
        }
        // 控件支持集合与 vgosoft-web2 的 resolveOptionControl 保持一致，非法控件在配置期显式失败
        if (!OPTION_CONTROL_TAGS.contains(tagName)) {
            throw new IllegalArgumentException(location + "：选项型条件不支持的 tagType: " + tagName.codeName());
        }
        if ((tagName == HtmlElementTagTypeEnum.RADIO || tagName == HtmlElementTagTypeEnum.SWITCH)
                && configuration.isMultiple()) {
            throw new IllegalArgumentException(location + "：tagType=" + tagName.codeName() + " 不支持 multiple=true");
        }
        if (tagName == HtmlElementTagTypeEnum.CHECKBOX) {
            if (multipleWasSpecified && !configuration.isMultiple()) {
                throw new IllegalArgumentException(location + "：tagType=checkbox 不支持 multiple=false");
            }
            configuration.setMultiple(true);
        }
        if (tagName == HtmlElementTagTypeEnum.SWITCH
                && (options.size() != 2 || clearCount != 1 || ordinaryCount != 1)) {
            throw new IllegalArgumentException(location + "：tagType=switch 必须恰好包含一个 clear 选项和一个普通选项");
        }
    }

    private void validateConditionTerm(String location, ConditionTermConfiguration term,
                                       Map<String, ConditionParamConfiguration> params) {
        if (!stringHasValue(term.getColumn())) {
            throw new IllegalArgumentException(location + "：conditionTerm 的 column 必填");
        }
        if (term.getOperator() == null) {
            throw new IllegalArgumentException(location + "：conditionTerm 的 operator 必填");
        }
        boolean multipleOperator = term.getOperator() == QueryConditionOperatorEnum.IN
                || term.getOperator() == QueryConditionOperatorEnum.CONTAINS_ALL;
        if (term.hasParam() == term.hasValue()) {
            throw new IllegalArgumentException(location + "：conditionTerm[" + term.getColumn() + "] 的 param 与 value 必须且只能配置一个");
        }
        if (term.getContainsMode() != QueryConditionContainsModeEnum.TOKEN
                && term.getOperator() != QueryConditionOperatorEnum.CONTAINS_ALL) {
            throw new IllegalArgumentException(location + "：containsMode 仅 operator=ContainsAll 有效");
        }
        if (term.hasValue()) {
            if (multipleOperator) {
                throw new IllegalArgumentException(location + "：常量值不支持多值操作符 " + term.getOperator());
            }
            if (!term.hasValueType()) {
                throw new IllegalArgumentException(location + "：常量值必须声明 valueType: " + term.getColumn());
            }
            switch (term.getValueType()) {
                case NUMBER -> {
                    try {
                        new java.math.BigDecimal(term.getValue());
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException(location + "：常量不是合法数值: " + term.getValue());
                    }
                }
                case BOOLEAN -> {
                    if (!"true".equals(term.getValue()) && !"false".equals(term.getValue())) {
                        throw new IllegalArgumentException(location + "：常量不是合法布尔值: " + term.getValue());
                    }
                }
                default -> {
                }
            }
            return;
        }
        if (term.hasValueType()) {
            throw new IllegalArgumentException(location + "：引用参数时不得配置 valueType: " + term.getParam());
        }
        ConditionParamConfiguration param = params.get(term.getParam());
        if (param == null) {
            throw new IllegalArgumentException(location + "：conditionTerm 引用了未声明的参数: " + term.getParam());
        }
        if (param.isMultiple() != multipleOperator) {
            throw new IllegalArgumentException(location + "：参数多值设置与操作符不匹配: " + term.getParam() + " " + term.getOperator());
        }
        boolean likeOperator = term.getOperator() == QueryConditionOperatorEnum.LA
                || term.getOperator() == QueryConditionOperatorEnum.CONTAINS_ALL;
        if (likeOperator && param.getFieldType() != null && Set.of(
                FieldTypeEnum.NUMBER, FieldTypeEnum.DATE, FieldTypeEnum.DATETIME, FieldTypeEnum.TIME)
                .contains(param.getFieldType())) {
            throw new IllegalArgumentException(location + "：包含类操作符只允许文本参数: " + term.getParam());
        }
    }

    private FilterColumnConfiguration parseFilterColumn(TableConfiguration tc, Node childNode) {
        FilterColumnConfiguration filterColumnConfiguration;
        if (tc == null) {
            filterColumnConfiguration = new FilterColumnConfiguration();
        } else {
            filterColumnConfiguration = new FilterColumnConfiguration(tc);
        }
        Properties attributes = parseAttributes(childNode);
        String column = attributes.getProperty("column");
        if (stringHasValue(column)) {
            filterColumnConfiguration.setColumn(column);
        }
        String tagName = attributes.getProperty("tagType");
        if (stringHasValue(tagName)) {
            filterColumnConfiguration.setTagName(HtmlElementTagTypeEnum.ofCodeName(tagName));
        }
        String remark = attributes.getProperty("remark");
        if (stringHasValue(remark)) {
            filterColumnConfiguration.setRemark(remark);
        }
        String queryMode = attributes.getProperty("queryMode");
        if (stringHasValue(queryMode)) {
            filterColumnConfiguration.setQueryMode(QueryModesEnum.ofCodeName(queryMode));
        }
        String order = attributes.getProperty("order");
        if (stringHasValue(order)) {
            filterColumnConfiguration.setOrder(Integer.parseInt(order));
        }
        String repeat = attributes.getProperty("repeat");
        if (stringHasValue(repeat)) {
            filterColumnConfiguration.setRepeat(Boolean.parseBoolean(repeat));
        }
        String operators = attributes.getProperty("operators");
        if (stringHasValue(operators)) {
            filterColumnConfiguration.setOperators(splitToList(operators));
        }
        String multiple = attributes.getProperty("multiple");
        if (stringHasValue(multiple)) {
            filterColumnConfiguration.setMultiple(Boolean.parseBoolean(multiple));
        }
        String range = attributes.getProperty("range");
        if (stringHasValue(range)) {
            filterColumnConfiguration.setRange(Boolean.parseBoolean(range));
        }
        return filterColumnConfiguration;
    }

    private HtmlButtonGeneratorConfiguration parseHtmlButton(Node childNode) {
        HtmlButtonGeneratorConfiguration htmlButtonConfiguration = new HtmlButtonGeneratorConfiguration();
        Properties attributes = parseAttributes(childNode);
        String id = attributes.getProperty("id");
        htmlButtonConfiguration.setId(id);
        String label = attributes.getProperty("label");
        if (stringHasValue(label)) {
            htmlButtonConfiguration.setLabel(label);
        }
        String title = attributes.getProperty("title");
        if (stringHasValue(title)) {
            htmlButtonConfiguration.setTitle(title);
        }
        String icon = attributes.getProperty("icon");
        if (stringHasValue(icon)) {
            htmlButtonConfiguration.setIcon(icon);
        }
        String elIcon = attributes.getProperty("elIcon");
        if (stringHasValue(elIcon)) {
            htmlButtonConfiguration.setElIcon(elIcon);
        }
        String type = attributes.getProperty("type");
        if (stringHasValue(type)) {
            htmlButtonConfiguration.setType(type);
        }
        String classes = attributes.getProperty("classes");
        if (stringHasValue(classes)) {
            htmlButtonConfiguration.setClasses(classes);
        }
        String handler = attributes.getProperty("handler");
        if (stringHasValue(handler)) {
            htmlButtonConfiguration.setHandler(handler);
        }
        String isLink = attributes.getProperty("isLink");
        if (stringHasValue(isLink)) {
            htmlButtonConfiguration.setLink(Boolean.parseBoolean(isLink));
        }
        String isRound = attributes.getProperty("isRound");
        if (stringHasValue(isRound)) {
            htmlButtonConfiguration.setRound(Boolean.parseBoolean(isRound));
        }
        String isCircle = attributes.getProperty("isCircle");
        if (stringHasValue(isCircle)) {
            htmlButtonConfiguration.setCircle(Boolean.parseBoolean(isCircle));
        }
        String isPlain = attributes.getProperty("isPlain");
        if (stringHasValue(isPlain)) {
            htmlButtonConfiguration.setPlain(Boolean.parseBoolean(isPlain));
        }
        String css = attributes.getProperty("css");
        if (stringHasValue(css)) {
            htmlButtonConfiguration.setCss(css);
        }
        String showCondition = attributes.getProperty("showCondition");
        if (stringHasValue(showCondition)) {
            htmlButtonConfiguration.setShowCondition(showCondition);
        }
        String disabledCondition = attributes.getProperty("disabledCondition");
        if (stringHasValue(disabledCondition)) {
            htmlButtonConfiguration.setDisabledCondition(disabledCondition);
        }
        String text = attributes.getProperty("text");
        if (stringHasValue(text)) {
            htmlButtonConfiguration.setText(Boolean.parseBoolean(text));
        }
        String configurable = attributes.getProperty("configurable");
        if (stringHasValue(configurable)) {
            htmlButtonConfiguration.setConfigurable(Boolean.parseBoolean(configurable));
        }
        String localeKey = attributes.getProperty("localeKey");
        if (stringHasValue(localeKey)) {
            htmlButtonConfiguration.setLocaleKey(localeKey);
        }
        String componentType = attributes.getProperty("componentType");
        if (stringHasValue(componentType)) {
            htmlButtonConfiguration.setComponentType(componentType);
        }
        return htmlButtonConfiguration;
    }


    private void parseVoRequest(Context context, TableConfiguration tc, Node node, VoGeneratorConfiguration voGeneratorConfiguration) {
        VoRequestGeneratorConfiguration voRequestGeneratorConfiguration = new VoRequestGeneratorConfiguration(context, tc);
        Properties attributes = parseAttributes(node);
        parseColumnsList(attributes, voRequestGeneratorConfiguration, voGeneratorConfiguration);
        String includePageParam = attributes.getProperty("includePageParam");
        voRequestGeneratorConfiguration.setIncludePageParam(Boolean.parseBoolean(includePageParam));

        //EqualsAndHashCodeColumns
        String ehAttr = attributes.getProperty(PropertyRegistry.ANY_EQUALS_AND_HASH_CODE);
        if (stringHasValue(ehAttr)) {
            voRequestGeneratorConfiguration.setEqualsAndHashCodeColumns(splitToList(ehAttr));
        } else {
            voRequestGeneratorConfiguration.getEqualsAndHashCodeColumns().addAll(voGeneratorConfiguration.getEqualsAndHashCodeColumns());
        }
        if (!voRequestGeneratorConfiguration.getEqualsAndHashCodeColumns().isEmpty()) {
            List<String> distinct = voRequestGeneratorConfiguration.getEqualsAndHashCodeColumns().stream().distinct().collect(Collectors.toList());
            voRequestGeneratorConfiguration.setEqualsAndHashCodeColumns(distinct);
        }

        parseModelChildNodeProperty(context, tc, node, voRequestGeneratorConfiguration);
        //继承vo的附加属性
        VCollectionUtil.addAllIfNotContains(voRequestGeneratorConfiguration.getAdditionalPropertyConfigurations(), voGeneratorConfiguration.getAdditionalPropertyConfigurations());
        //添加到vo配置
        voGeneratorConfiguration.setVoRequestConfiguration(voRequestGeneratorConfiguration);
    }

    /**
     * 解析CachePO子节点属性
     *
     * @param context 上下文
     * @param tc      表配置
     * @param node    节点
     */
    private void parseGenerateCachePo(Context context, TableConfiguration tc, Node node) {
        VoCacheGeneratorConfiguration voCacheGeneratorConfiguration = new VoCacheGeneratorConfiguration(context, tc);
        Properties attributes = parseAttributes(node);
        String generate = attributes.getProperty(PropertyRegistry.ANY_GENERATE, "false");
        voCacheGeneratorConfiguration.setGenerate(Boolean.parseBoolean(generate));
        String includeColumns = attributes.getProperty(PropertyRegistry.ELEMENT_INCLUDE_COLUMNS);
        if (stringHasValue(includeColumns)) {
            voCacheGeneratorConfiguration.setIncludeColumns(splitToSet(includeColumns));
        }
        String typeColumn = attributes.getProperty(PropertyRegistry.ELEMENT_TYPE_COLUMN);
        if (stringHasValue(typeColumn)) {
            voCacheGeneratorConfiguration.setTypeColumn(typeColumn);
        }
        String keyColumn = attributes.getProperty(PropertyRegistry.ELEMENT_KEY_COLUMN);
        if (stringHasValue(keyColumn)) {
            voCacheGeneratorConfiguration.setKeyColumn(keyColumn);
        } else {
            voCacheGeneratorConfiguration.setKeyColumn(DefaultColumnNameEnum.ID.columnName());
        }
        String nameColumn = attributes.getProperty(PropertyRegistry.ELEMENT_VALUE_COLUMN);
        if (stringHasValue(nameColumn)) {
            voCacheGeneratorConfiguration.setValueColumn(nameColumn);
        }
        String dictCacheOrderColumns = attributes.getProperty(PropertyRegistry.ELEMENT_DICT_CACHE_ORDER_COLUMNS);
        if (stringHasValue(dictCacheOrderColumns)) {
            voCacheGeneratorConfiguration.setDictCacheOrderColumns(splitToList(dictCacheOrderColumns));
        }
        tc.setVoCacheGeneratorConfiguration(voCacheGeneratorConfiguration);

    }

    /**
     * 解析PO Model子节点属性
     *
     * @param context 上下文
     * @param tc      表配置
     * @param node    节点
     */
    private void parseGenerateModel(Context context, TableConfiguration tc, Node node) {
        JavaModelGeneratorConfiguration modelConfiguration = new JavaModelGeneratorConfiguration();
        //继承context的配置
        JavaModelGeneratorConfiguration contextConfiguration = context.getJavaModelGeneratorConfiguration();
        modelConfiguration.setTargetPackage(contextConfiguration.getTargetPackage());
        modelConfiguration.setTargetProject(contextConfiguration.getTargetProject());
        modelConfiguration.setBaseTargetPackage(contextConfiguration.getBaseTargetPackage());
        modelConfiguration.setTargetPackageGen(contextConfiguration.getTargetPackageGen());
        //解析子节点属性
        Properties attributes = parseAttributes(node);
        String generate = attributes.getProperty(PropertyRegistry.ANY_GENERATE);
        modelConfiguration.setGenerate(Boolean.parseBoolean(generate));
        String noMetaAnnotation = attributes.getProperty(PropertyRegistry.ANY_NO_META_ANNOTATION);
        if (stringHasValue(noMetaAnnotation)) {
            modelConfiguration.setNoMetaAnnotation(Boolean.parseBoolean(noMetaAnnotation));
        }
        String ehAttr = attributes.getProperty(PropertyRegistry.ANY_EQUALS_AND_HASH_CODE);
        if (stringHasValue(ehAttr)) {
            modelConfiguration.setEqualsAndHashCodeColumns(splitToList(ehAttr));
        }
        //判断enableChildren
        modelConfiguration.setEnableChildren(Boolean.parseBoolean(attributes.getProperty("enableChildren")));

        String ignoreTenant = attributes.getProperty("ignoreTenant");
        if (stringHasValue(ignoreTenant)) {
            modelConfiguration.setIgnoreTenant(Boolean.parseBoolean(ignoreTenant));
        }

        parseModelChildNodeProperty(context, tc, node, modelConfiguration);
        //继承tc的附加属性
        VCollectionUtil.addAllIfNotContains(modelConfiguration.getAdditionalPropertyConfigurations(), tc.getAdditionalPropertyConfigurations());
        //添加到tc配置
        tc.setJavaModelGeneratorConfiguration(modelConfiguration);
        parseAbstractConfigAttributes(attributes, modelConfiguration, node);
    }

    /**
     * 解析Vo子节点通用属性
     */
    private void parseColumnsList(Properties attributes, AbstractModelGeneratorConfiguration abstractModelGeneratorConfiguration, VoGeneratorConfiguration voGeneratorConfiguration) {
        if (!voGeneratorConfiguration.isGenerate()) {
            abstractModelGeneratorConfiguration.setGenerate(false);
        } else {
            String generate = attributes.getProperty(PropertyRegistry.ANY_GENERATE);
            abstractModelGeneratorConfiguration.setGenerate(Boolean.parseBoolean(generate));
        }
        String excludeColumns = attributes.getProperty(PropertyRegistry.ELEMENT_EXCLUDE_COLUMNS);
        if (stringHasValue(excludeColumns)) {
            abstractModelGeneratorConfiguration.setExcludeColumns(splitToSet(excludeColumns));
        }
    }

    /**
     * 解析通用属性
     *
     * @param attributes    节点属性
     * @param configuration 配置
     * @param node          节点
     */
    private void parseAbstractConfigAttributes(Properties attributes, AbstractGeneratorConfiguration configuration, Node node) {

        String generate = attributes.getProperty(PropertyRegistry.ANY_GENERATE);
        String targetProject = attributes.getProperty(PropertyRegistry.ANY_TARGET_PROJECT);
        String targetPackage = attributes.getProperty(PropertyRegistry.ANY_TARGET_PACKAGE);
        String targetSubPackage = attributes.getProperty(PropertyRegistry.ANY_TARGET_SUB_PACKAGE);

        if (stringHasValue(generate)) {
            configuration.setGenerate(Boolean.parseBoolean(generate));
        }

        if (stringHasValue(targetProject)) {
            configuration.setTargetProject(getTargetProject(targetProject));
        }
        if (stringHasValue(targetPackage)) {
            configuration.setTargetPackage(targetPackage);
        } else if (stringHasValue(targetSubPackage) && stringHasValue(configuration.getBaseTargetPackage())) {
            configuration.setTargetPackage(String.join(".", configuration.getBaseTargetPackage(), targetSubPackage));
        }
        parseChildNodeOnlyProperty(configuration, node);
    }

    private void parseChildNodeOnlyProperty(PropertyHolder propertyHolder, Node node) {
        NodeList nodeList = node.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node childNode = nodeList.item(i);

            if (childNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            if ("property".equals(childNode.getNodeName())) {
                parseProperty(propertyHolder, childNode);
            }
        }
    }

    protected void parseJdbcConnection(Context context, Node node) {
        JDBCConnectionConfiguration jdbcConnectionConfiguration = new JDBCConnectionConfiguration();

        context.setJdbcConnectionConfiguration(jdbcConnectionConfiguration);

        Properties attributes = parseAttributes(node);
        String driverClass = attributes.getProperty("driverClass");
        String connectionUrl = attributes.getProperty("connectionURL");

        jdbcConnectionConfiguration.setDriverClass(driverClass);
        jdbcConnectionConfiguration.setConnectionURL(connectionUrl);

        String userId = attributes.getProperty("userId");
        if (stringHasValue(userId)) {
            jdbcConnectionConfiguration.setUserId(userId);
        }

        String password = attributes.getProperty("password");
        if (stringHasValue(password)) {
            jdbcConnectionConfiguration.setPassword(password);
        }
        parseChildNodeOnlyProperty(jdbcConnectionConfiguration, node);
    }

    protected Properties parseAttributes(Node node) {
        Properties attributes = new Properties();
        NamedNodeMap nnm = node.getAttributes();
        for (int i = 0; i < nnm.getLength(); i++) {
            Node attribute = nnm.item(i);
            String value = parsePropertyTokens(attribute.getNodeValue());
            attributes.put(attribute.getNodeName(), value);
        }
        return attributes;
    }

    protected void parseClassPathEntry(Configuration configuration, Node node) {
        Properties attributes = parseAttributes(node);

        configuration.addClasspathEntry(attributes.getProperty("location"));
    }

    protected void parseProperty(PropertyHolder propertyHolder, Node node) {
        Properties attributes = parseAttributes(node);

        String name = attributes.getProperty("name");
        String value = attributes.getProperty("value");
        propertyHolder.addProperty(name, value);
    }

    String parsePropertyTokens(String s) {
        final String open = "${";
        final String close = "}";
        int currentIndex = 0;

        List<String> answer = new ArrayList<>();

        int markerStartIndex = s.indexOf(open);
        if (markerStartIndex < 0) {
            // no parameter markers
            answer.add(s);
            currentIndex = s.length();
        }

        while (markerStartIndex > -1) {
            if (markerStartIndex > currentIndex) {
                // add the characters before the next parameter marker
                answer.add(s.substring(currentIndex, markerStartIndex));
                currentIndex = markerStartIndex;
            }

            int markerEndIndex = s.indexOf(close, currentIndex);
            int nestedStartIndex = s.indexOf(open, markerStartIndex + open.length());
            while (nestedStartIndex > -1 && markerEndIndex > -1 && nestedStartIndex < markerEndIndex) {
                nestedStartIndex = s.indexOf(open, nestedStartIndex + open.length());
                markerEndIndex = s.indexOf(close, markerEndIndex + close.length());
            }

            if (markerEndIndex < 0) {
                // no closing delimiter, just move to the end of the string
                answer.add(s.substring(markerStartIndex));
                currentIndex = s.length();
                break;
            }

            // we have a valid property marker...
            String property = s.substring(markerStartIndex + open.length(), markerEndIndex);
            String propertyValue = resolveProperty(parsePropertyTokens(property));
            if (propertyValue == null) {
                // add the property marker back into the stream
                answer.add(s.substring(markerStartIndex, markerEndIndex + 1));
            } else {
                answer.add(propertyValue);
            }

            currentIndex = markerEndIndex + close.length();
            markerStartIndex = s.indexOf(open, currentIndex);
        }

        if (currentIndex < s.length()) {
            answer.add(s.substring(currentIndex));
        }

        return String.join("", answer);
    }

    protected void parseCommentGenerator(Context context, Node node) {
        CommentGeneratorConfiguration commentGeneratorConfiguration = new CommentGeneratorConfiguration();

        context.setCommentGeneratorConfiguration(commentGeneratorConfiguration);

        Properties attributes = parseAttributes(node);
        String type = attributes.getProperty("type");

        if (stringHasValue(type)) {
            commentGeneratorConfiguration.setConfigurationType(type);
        }
        parseChildNodeOnlyProperty(commentGeneratorConfiguration, node);
    }

    protected void parseConnectionFactory(Context context, Node node) {
        ConnectionFactoryConfiguration connectionFactoryConfiguration = new ConnectionFactoryConfiguration();

        context.setConnectionFactoryConfiguration(connectionFactoryConfiguration);

        Properties attributes = parseAttributes(node);
        String type = attributes.getProperty("type");

        if (stringHasValue(type)) {
            connectionFactoryConfiguration.setConfigurationType(type);
        }
        parseChildNodeOnlyProperty(connectionFactoryConfiguration, node);
    }

    /**
     * This method resolve a property from one of the three sources: system properties,
     * properties loaded from the &lt;properties&gt; configuration element, and
     * "extra" properties that may be supplied by the Maven or Ant environments.
     *
     * <p>If there is a name collision, system properties take precedence, followed by
     * configuration properties, followed by extra properties.
     *
     * @param key property key
     * @return the resolved property.  This method will return null if the property is
     * undefined in any of the sources.
     */
    private String resolveProperty(String key) {
        String property = System.getProperty(key);

        if (property == null) {
            property = configurationProperties.getProperty(key);
        }

        if (property == null) {
            property = extraProperties.getProperty(key);
        }

        return property;
    }
}
