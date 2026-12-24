package org.mybatis.generator.config;

import lombok.Getter;
import lombok.Setter;
import org.mybatis.generator.api.*;
import org.mybatis.generator.codegen.mybatis3.htmlmapper.GeneratedHtmlFile;
import org.mybatis.generator.custom.db.ValidateDatabaseTable;
import org.mybatis.generator.internal.JDBCConnectionFactory;
import org.mybatis.generator.internal.ObjectFactory;
import org.mybatis.generator.internal.PluginAggregator;
import org.mybatis.generator.internal.db.DatabaseIntrospector;

import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;

import static org.mybatis.generator.internal.util.StringUtility.*;
import static org.mybatis.generator.internal.util.messages.Messages.getString;

/**
 * The Class Context.
 * <p>
 * @author ''
 *
 */
public class Context extends PropertyHolder {
    /**
     * -- GETTER --
     *  指示内省后是否允许按根实体注解同步数据库结构。
     * -- SETTER --
     *  设置根实体结构同步许可，不改变元数据内省或生成模型的继承关系。
     *
     */
    @Setter
    @Getter
    private boolean rootClassSchemaSynchronizationEnabled = true;

    /** 根实体结构同步 DDL 失败时是否立即终止后续生成。 */
    @Setter
    @Getter
    private boolean rootClassSchemaSynchronizationFailFast;

    @Setter
    @Getter
    private String id;

    @Setter
    @Getter
    private String appKeyword;

    @Setter
    @Getter
    private String moduleKeyword;

    @Setter
    @Getter
    private String moduleName;

    @Setter
    @Getter
    private boolean integrateMybatisPlus = true;

    @Setter
    @Getter
    private boolean integrateSpringSecurity;

    @Setter
    @Getter
    private boolean forceUpdateScalableElement;

    @Setter
    @Getter
    private List<String> forceUpdateElementList = new ArrayList<>();

    @Setter
    @Getter
    private List<String> onlyTablesGenerate = new ArrayList<>();

    @Setter
    @Getter
    private boolean updateModuleData;

    @Setter
    @Getter
    private boolean updateMenuData;

    @Setter
    @Getter
    private String vueEndProjectPath;

    @Setter
    @Getter
    private JDBCConnectionConfiguration jdbcConnectionConfiguration;

    @Setter
    @Getter
    private ConnectionFactoryConfiguration connectionFactoryConfiguration;

    @Setter
    @Getter
    private SqlMapGeneratorConfiguration sqlMapGeneratorConfiguration;

    @Setter
    @Getter
    private JavaTypeResolverConfiguration javaTypeResolverConfiguration;

    @Setter
    @Getter
    private JavaModelGeneratorConfiguration javaModelGeneratorConfiguration;

    @Setter
    @Getter
    private JavaClientGeneratorConfiguration javaClientGeneratorConfiguration;

    private final ArrayList<TableConfiguration> tableConfigurations;

    @Getter
    private final ModelType defaultModelType;

    @Getter
    private String beginningDelimiter = "\"";

    @Getter
    private String endingDelimiter = "\"";

    @Setter
    @Getter
    private CommentGeneratorConfiguration commentGeneratorConfiguration;

    private CommentGenerator commentGenerator;

    private PluginAggregator pluginAggregator;

    private final List<PluginConfiguration> pluginConfigurations;

    @Getter
    private final ReusableElementsConfiguration reusableElementsConfiguration;

    @Setter
    @Getter
    private String targetRuntime;

    /**
     * 获取工厂实际使用的运行时，未配置或仅含空白时使用 MyBatis3。
     *
     * @return 有效运行时名称或原样保留的自定义实现类名
     */
    public String getEffectiveTargetRuntime() {
        String configuredRuntime = getTargetRuntime();
        return stringHasValue(configuredRuntime) && stringHasValue(configuredRuntime.trim())
                ? configuredRuntime : "MyBatis3";
    }

    @Setter
    @Getter
    private String introspectedColumnImpl;

    private Boolean autoDelimitKeywords;

    private JavaFormatter javaFormatter;

    private KotlinFormatter kotlinFormatter;

    private XmlFormatter xmlFormatter;

    private HtmlFormatter htmlFormatter;

    @Getter
    @Setter
    private boolean isJava8Targeted = true;

    @Setter
    @Getter
    private boolean isSqlServe;

    @Setter
    @Getter
    private String parentMenuId;

    @Setter
    @Getter
    private int jdkVersion;

    @Getter
    protected Map<String, String> sysMenuDataScriptLines = new LinkedHashMap<>();

    @Getter
    protected Map<String, String> moduleCateDataScriptLines = new LinkedHashMap<>();

    @Getter
    protected Map<String, String> moduleDataScriptLines = new LinkedHashMap<>();

    @Getter
    protected Map<String, String> wfProcTypeDataScriptLines = new LinkedHashMap<>();

    /**
     * sys_permission 模块根节点脚本行（moduleKeyword 顶层节点，parent_id='0'）。
     * 无菜单归属的表的表级模块行统一挂到该根节点；按根节点 id 去重，全 context
     * 仅产出一次，避免逐表文件重复插入同 id 行。
     */
    @Getter
    protected Map<String, String> permissionRootDataScriptLines = new LinkedHashMap<>();

    /**
     * sys_permission_action 模块根节点脚本行，语义同 permissionRootDataScriptLines。
     */
    @Getter
    protected Map<String, String> permissionActionRootDataScriptLines = new LinkedHashMap<>();

    public Context(ModelType defaultModelType) {
        super();
        this.defaultModelType = Objects.requireNonNullElse(defaultModelType, ModelType.CONDITIONAL);
        tableConfigurations = new ArrayList<>();
        pluginConfigurations = new ArrayList<>();
        reusableElementsConfiguration = new ReusableElementsConfiguration();
    }

    public void addTableConfiguration(TableConfiguration tc) {
        tableConfigurations.add(tc);
    }

    public void addPluginConfiguration(PluginConfiguration pluginConfiguration) {
        pluginConfigurations.add(pluginConfiguration);
    }

    /**
     * This method does a simple validate, it makes sure that all required fields have been filled in. It does not do
     * any more complex operations such as validating that database tables exist or validating that named columns exist
     *
     * @param errors the errors
     */
    public void validate(List<String> errors) {
        if (!stringHasValue(id)) {
            errors.add(getString("ValidationError.16"));
        }

        if (jdbcConnectionConfiguration == null && connectionFactoryConfiguration == null) {
            // must specify one
            errors.add(getString("ValidationError.10", id));
        } else if (jdbcConnectionConfiguration != null && connectionFactoryConfiguration != null) {
            // must not specify both
            errors.add(getString("ValidationError.10", id));
        } else if (jdbcConnectionConfiguration != null) {
            jdbcConnectionConfiguration.validate(errors);
        } else {
            connectionFactoryConfiguration.validate(errors);
        }

        if (javaModelGeneratorConfiguration == null) {
            errors.add(getString("ValidationError.8", id));
        } else {
            javaModelGeneratorConfiguration.validate(errors, id);
        }

        if (javaClientGeneratorConfiguration != null) {
            javaClientGeneratorConfiguration.validate(errors, id);
        }

        AbstractIntrospectedTable it = null;
        try {
            it = ObjectFactory.createIntrospectedTableForValidation(this);
        } catch (Exception e) {
            errors.add(getString("ValidationError.25", id));
        }

        if (it != null && it.requiresXmlGenerator()) {
            if (sqlMapGeneratorConfiguration == null) {
                errors.add(getString("ValidationError.9", id));
            } else {
                sqlMapGeneratorConfiguration.validate(errors, id);
            }
        }

        if (tableConfigurations.isEmpty()) {
            errors.add(getString("ValidationError.3", id));
        } else {
            for (int i = 0; i < tableConfigurations.size(); i++) {
                TableConfiguration tc = tableConfigurations.get(i);

                tc.validate(errors, i);
            }
        }

        for (PluginConfiguration pluginConfiguration : pluginConfigurations) {
            pluginConfiguration.validate(errors, id);
        }
    }

    public List<TableConfiguration> getTableConfigurations() {
        return tableConfigurations;
    }

    @Override
    public void addProperty(String name, String value) {
        super.addProperty(name, value);

        if (PropertyRegistry.CONTEXT_BEGINNING_DELIMITER.equals(name)) {
            beginningDelimiter = value;
        } else if (PropertyRegistry.CONTEXT_ENDING_DELIMITER.equals(name)) {
            endingDelimiter = value;
        } else if (PropertyRegistry.CONTEXT_AUTO_DELIMIT_KEYWORDS.equals(name)
                && stringHasValue(value)) {
            autoDelimitKeywords = isTrue(value);
        } else if (PropertyRegistry.CONTEXT_TARGET_JAVA8.equals(name)
                && stringHasValue(value)) {
            isJava8Targeted = isTrue(value);
        }
    }

    public CommentGenerator getCommentGenerator() {
        if (commentGenerator == null) {
            commentGenerator = ObjectFactory.createCommentGenerator(this);
        }
        return commentGenerator;
    }

    public JavaFormatter getJavaFormatter() {
        if (javaFormatter == null) {
            javaFormatter = ObjectFactory.createJavaFormatter(this);
        }

        return javaFormatter;
    }

    public KotlinFormatter getKotlinFormatter() {
        if (kotlinFormatter == null) {
            kotlinFormatter = ObjectFactory.createKotlinFormatter(this);
        }

        return kotlinFormatter;
    }

    public XmlFormatter getXmlFormatter() {
        if (xmlFormatter == null) {
            xmlFormatter = ObjectFactory.createXmlFormatter(this);
        }

        return xmlFormatter;
    }

    public HtmlFormatter getHtmlFormatter() {
        if (htmlFormatter == null) {
            htmlFormatter = ObjectFactory.createHtmlFormatter(this);
        }

        return htmlFormatter;
    }

    public Plugin getPlugins() {
        return pluginAggregator;
    }

    // methods related to code generation.
    //
    // Methods should be called in this order:
    //
    // 1. getIntrospectionSteps()
    // 2. introspectTables()
    // 3. getGenerationSteps()
    // 4. generateFiles()
    //

    /**
     * -- GETTER --
     *  This method could be useful for users that use the library for introspection only
     *  and not for code generation.
     *
     */
    @Getter
    private final List<AbstractIntrospectedTable> introspectedTables = new ArrayList<>();

    public int getIntrospectionSteps() {
        int steps = 0;

        steps++; // connect to database

        // for each table:
        //
        // 1. Create introspected table implementation

        steps += tableConfigurations.size();

        return steps;
    }

    /**
     * Introspect tables based on the configuration specified in the
     * constructor. This method is long-running.
     *
     * @param callback                 a progress callback if progress information is desired, or
     *                                 <code>null</code>
     * @param warnings                 any warning generated from this method will be added to the
     *                                 List. Warnings are always Strings.
     * @param fullyQualifiedTableNames a set of table names to generate. The elements of the set must
     *                                 be Strings that exactly match what's specified in the
     *                                 configuration. For example, if table name = "foo" and schema =
     *                                 "bar", then the fully qualified table name is "foo.bar". If
     *                                 the Set is null or empty, then all tables in the configuration
     *                                 will be used for code generation.
     * @throws SQLException         if some error arises while introspecting the specified
     *                              database tables.
     * @throws InterruptedException if the progress callback reports a cancel
     */
    public void introspectTables(ProgressCallback callback, List<String> warnings, Set<String> fullyQualifiedTableNames)
            throws SQLException, InterruptedException {

        introspectedTables.clear();
        JavaTypeResolver javaTypeResolver = ObjectFactory.createJavaTypeResolver(this, warnings);

        Connection connection = null;

        try {
            callback.startTask(getString("Progress.0"));
            connection = getConnection();

            DatabaseIntrospector databaseIntrospector = new DatabaseIntrospector(
                    this, connection.getMetaData(), javaTypeResolver, warnings);

            for (TableConfiguration tc : tableConfigurations) {
                String tableName = composeFullyQualifiedTableName(tc.getCatalog(), tc.getSchema(), tc.getTableName(), '.');

                if (fullyQualifiedTableNames != null
                        && !fullyQualifiedTableNames.isEmpty()
                        && !fullyQualifiedTableNames.contains(tableName)) {
                    continue;
                }

                if (!tc.areAnyStatementsEnabled()) {
                    warnings.add(getString("Warning.0", tableName));
                    continue;
                }

                callback.startTask(getString("Progress.1", tableName));
                List<AbstractIntrospectedTable> tables = databaseIntrospector.introspectTables(tc);

                if (tables != null) {
                    introspectedTables.addAll(tables);
                    for (AbstractIntrospectedTable table : tables) {
                        if (rootClassSchemaSynchronizationEnabled && !table.getTableConfiguration().isIgnore()) {
                            ValidateDatabaseTable validateDatabaseTables = new ValidateDatabaseTable(table, connection, warnings,
                                    rootClassSchemaSynchronizationFailFast);
                            validateDatabaseTables.executeUpdate();
                        }
                    }
                }
                callback.checkCancel();
            }
        } finally {
            closeConnection(connection);
        }
    }

    public int getGenerationSteps() {
        int steps = 0;

        for (AbstractIntrospectedTable introspectedTable : introspectedTables) {
            steps += introspectedTable.getGenerationSteps();
        }

        return steps;
    }

    public void generateFiles(ProgressCallback callback,
                              List<GeneratedJavaFile> generatedJavaFiles,
                              List<GeneratedXmlFile> generatedXmlFiles,
                              List<GeneratedHtmlFile> generatedHtmlFiles,
                              List<GeneratedKotlinFile> generatedKotlinFiles,
                              List<GeneratedFile> otherGeneratedFiles,
                              List<String> warnings)
            throws InterruptedException {

        pluginAggregator = new PluginAggregator();
        for (PluginConfiguration pluginConfiguration : pluginConfigurations) {
            Plugin plugin = ObjectFactory.createPlugin(this, pluginConfiguration);
            if (plugin.validate(warnings)) {
                pluginAggregator.addPlugin(plugin);
            } else {
                warnings.add(getString("Warning.24", pluginConfiguration.getConfigurationType(), id));
            }
        }

        // initialize everything first before generating. This allows plugins to know about other
        // items in the configuration.
        for (AbstractIntrospectedTable introspectedTable : introspectedTables) {
            callback.checkCancel();
            try {
                introspectedTable.initialize();
                introspectedTable.calculateCustom(warnings, callback);
                introspectedTable.calculateGenerators(warnings, callback);
            } catch (RuntimeException exception) {
                throw tableScopedException(introspectedTable, exception);
            }
        }

        for (AbstractIntrospectedTable introspectedTable : introspectedTables) {
            callback.checkCancel();
            try {
                generatedJavaFiles.addAll(introspectedTable.getGeneratedJavaFiles());
                generatedXmlFiles.addAll(introspectedTable.getGeneratedXmlFiles());
                generatedHtmlFiles.addAll(introspectedTable.getGeneratedHtmlFiles());
                generatedKotlinFiles.addAll(introspectedTable.getGeneratedKotlinFiles());

                otherGeneratedFiles.addAll(introspectedTable.getGeneratedSqlSchemaFiles());
                otherGeneratedFiles.addAll(introspectedTable.getGeneratedPermissionSqlDataFiles());
                otherGeneratedFiles.addAll(introspectedTable.getGeneratedPermissionActionSqlDataFiles());

                generatedJavaFiles.addAll(pluginAggregator.contextGenerateAdditionalJavaFiles(introspectedTable));
                generatedXmlFiles.addAll(pluginAggregator.contextGenerateAdditionalXmlFiles(introspectedTable));

                List<HtmlGeneratorConfiguration> htmlMapGeneratorConfigurations = introspectedTable.getTableConfiguration().getHtmlMapGeneratorConfigurations();
                if (!htmlMapGeneratorConfigurations.isEmpty()) {
                    htmlMapGeneratorConfigurations.forEach(htmlMapGeneratorConfiguration -> otherGeneratedFiles.addAll(pluginAggregator.contextGenerateAdditionalWebFiles(introspectedTable,htmlMapGeneratorConfiguration)));
                    otherGeneratedFiles.addAll(pluginAggregator.contextGenerateVue3OtherFiles(introspectedTable));
                }

                generatedKotlinFiles.addAll(pluginAggregator.contextGenerateAdditionalKotlinFiles(introspectedTable));
                otherGeneratedFiles.addAll(pluginAggregator.contextGenerateAdditionalFiles(introspectedTable));
            } catch (RuntimeException exception) {
                throw tableScopedException(introspectedTable, exception);
            }
        }
        generatedJavaFiles.addAll(pluginAggregator.contextGenerateAdditionalJavaFiles());
        generatedXmlFiles.addAll(pluginAggregator.contextGenerateAdditionalXmlFiles());
        generatedHtmlFiles.addAll(pluginAggregator.contextGenerateAdditionalHtmlFiles());
        generatedKotlinFiles.addAll(pluginAggregator.contextGenerateAdditionalKotlinFiles());
        otherGeneratedFiles.addAll(pluginAggregator.contextGenerateAdditionalFiles());
        for (var table : introspectedTables) {
            try {
                org.mybatis.generator.codegen.mybatis3.service.DisabledServiceEntries.validateFinal(table, generatedJavaFiles);
            } catch (RuntimeException exception) {
                throw tableScopedException(table, exception);
            }
        }


    }

    /**
     * 逐表生成失败时补充表名上下文，便于在 generatorConfig 中定位配置错误的表；
     * 消息已含表名的异常（如各 GenerationValidator）原样抛出。
     */
    private static RuntimeException tableScopedException(AbstractIntrospectedTable table,
            RuntimeException exception) {
        String tableName = table.getTableConfiguration().getTableName();
        String message = exception.getMessage();
        if (message != null && message.contains(tableName)) {
            return exception;
        }
        String detail = message == null || message.isBlank()
                ? exception.getClass().getSimpleName()
                : message;
        return new IllegalStateException("表 " + tableName + " 生成失败：" + detail, exception);
    }


    /**
     * This method creates a new JDBC connection from the values specified in the configuration file.
     * If you call this method, then you are responsible
     * for closing the connection (See {@link Context#closeConnection(Connection)}). If you do not
     * close the connection, then there could be connection leaks.
     *
     * @return a new connection created from the values in the configuration file
     * @throws SQLException if any error occurs while creating the connection
     */
    public Connection getConnection() throws SQLException {
        ConnectionFactory connectionFactory;
        if (jdbcConnectionConfiguration != null) {
            connectionFactory = new JDBCConnectionFactory(jdbcConnectionConfiguration);
        } else {
            connectionFactory = ObjectFactory.createConnectionFactory(this);
        }
        if (connectionFactory.getConnection() != null) {
            this.setSqlServe(connectionFactory.getConnection().getMetaData().getDriverName().toUpperCase().contains("SQL SERVER"));
        }
        return connectionFactory.getConnection();
    }

    /**
     * This method closes a JDBC connection and ignores any errors. If the passed connection is null,
     * then the method does nothing.
     *
     * @param connection a JDBC connection to close, may be null
     */
    public void closeConnection(Connection connection) {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                // ignore
            }
        }
    }

    public boolean autoDelimitKeywords() {
        return autoDelimitKeywords != null
                && autoDelimitKeywords;
    }

    public boolean getAnyPropertyBoolean(String propertyName, String defaultVale, PropertyHolder... propertyHolder) {
        return Boolean.parseBoolean(getAnyPropertyValue(propertyName, defaultVale, propertyHolder));
    }

    public String getAnyPropertyValue(String propertyName, String defaultVale, PropertyHolder... propertyHolder) {
        for (PropertyHolder holder : propertyHolder) {
            if (holder.getProperties().containsKey(propertyName)) {
                return holder.getProperty(propertyName);
            }
        }
        return defaultVale;
    }


    public void addSysMenuDataScriptLines(String id, String sysMenuDataScriptLine) {
        this.sysMenuDataScriptLines.put(id, sysMenuDataScriptLine);
    }

    public void addModuleDataScriptLine(String id, String moduleDataScriptLine) {
        this.moduleDataScriptLines.put(id, moduleDataScriptLine);
    }

    public void addModuleCateDataScriptLine(String id, String moduleCateDataScriptLine) {
        this.moduleCateDataScriptLines.put(id, moduleCateDataScriptLine);
    }

    public void addWfProcTypeDataScriptLines(String id,String wfProcTypeDataScriptLine) {
        this.wfProcTypeDataScriptLines.put(id, wfProcTypeDataScriptLine);
    }

    public void addPermissionRootDataScriptLines(String id, String permissionRootDataScriptLine) {
        this.permissionRootDataScriptLines.putIfAbsent(id, permissionRootDataScriptLine);
    }

    public void addPermissionActionRootDataScriptLines(String id, String permissionActionRootDataScriptLine) {
        this.permissionActionRootDataScriptLines.putIfAbsent(id, permissionActionRootDataScriptLine);
    }

    public String getPermissionRootDataFileName() {
        return "data-permission-root-" + this.getModuleKeyword().toLowerCase() + ".sql";
    }

    public String getPermissionActionRootDataFileName() {
        return "data-permission-action-root-" + this.getModuleKeyword().toLowerCase() + ".sql";
    }

    public String getModuleDataFileName() {
        return "data-module-" + this.getModuleKeyword().toLowerCase() + ".sql";
    }

    public File getModuleDataSqlFile() {
        return new File("src/main/resources/sql/init/" + getModuleDataFileName());
    }

    public String getMenuDataFileName() {
        return "data-menu-" + this.getModuleKeyword().toLowerCase() + ".sql";
    }

    public File getMenuDataSqlFile() {
        return new File("src/main/resources/sql/init/" + getMenuDataFileName());
    }

    public void validateTableConfig(ProgressCallback callback, List<String> warnings, Context context) {
        if (tableConfigurations == null || this.getIntrospectedTables().isEmpty()) {
            return;
        }
        this.getIntrospectedTables().forEach(introspectedTable -> introspectedTable.getTableConfiguration().reprocessConfiguration(warnings, introspectedTable,context));
    }

    public void initDefault() {
        String basePackage = String.join(".", "com.vgosoft", this.appKeyword, this.moduleKeyword);
        //设置默认的javaModelGenerator
        if (this.getJavaModelGeneratorConfiguration()==null) {
            JavaModelGeneratorConfiguration javaModelGeneratorConfiguration = new JavaModelGeneratorConfiguration();
            javaModelGeneratorConfiguration.setTargetPackage(String.join(".", basePackage,"entity"));
            javaModelGeneratorConfiguration.setTargetProject("src/main/java");
            javaModelGeneratorConfiguration.setBaseTargetPackage(basePackage);
            javaModelGeneratorConfiguration.setTargetPackageGen(String.join(".", basePackage,"codegen.entity"));
            this.setJavaModelGeneratorConfiguration(javaModelGeneratorConfiguration);
        }
        //设置默认的sqlMapGenerator
        if (this.getSqlMapGeneratorConfiguration()==null) {
            SqlMapGeneratorConfiguration sqlMapGeneratorConfiguration = new SqlMapGeneratorConfiguration();
            sqlMapGeneratorConfiguration.setTargetPackage("mappers");
            sqlMapGeneratorConfiguration.setTargetProject("src/main/resources");
            this.setSqlMapGeneratorConfiguration(sqlMapGeneratorConfiguration);
        }
        //设置默认的javaClientGenerator
        if (this.getJavaClientGeneratorConfiguration()==null) {
            JavaClientGeneratorConfiguration javaClientGeneratorConfiguration = new JavaClientGeneratorConfiguration();
            javaClientGeneratorConfiguration.setTargetPackage(String.join(".", basePackage,"dao"));
            javaClientGeneratorConfiguration.setTargetProject("src/main/java");
            javaClientGeneratorConfiguration.setBaseTargetPackage(basePackage);
            javaClientGeneratorConfiguration.setTargetPackageGen(String.join(".", basePackage,"codegen.dao"));
            javaClientGeneratorConfiguration.setConfigurationType("XMLMAPPER");
            this.setJavaClientGeneratorConfiguration(javaClientGeneratorConfiguration);
        }
    }


}
