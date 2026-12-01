package org.mybatis.generator.codegen.mybatis3.xmlmapper.elements;

import static org.mybatis.generator.internal.util.StringUtility.stringHasValue;

import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.xml.Attribute;
import org.mybatis.generator.api.dom.xml.TextElement;
import org.mybatis.generator.api.dom.xml.XmlElement;

/**
 * @author cen_c
 */
public class ExampleWhereClauseElementGenerator extends AbstractXmlElementGenerator {

    private final boolean isForUpdateByExample;

    public ExampleWhereClauseElementGenerator(boolean isForUpdateByExample) {
        super();
        this.isForUpdateByExample = isForUpdateByExample;
    }

    @Override
    public void addElements(XmlElement parentElement) {
        XmlElement answer = new XmlElement("sql");

        if (isForUpdateByExample) {
            answer.addAttribute(new Attribute(
                    "id", introspectedTable.getMyBatis3UpdateByExampleWhereClauseId()));
        } else {
            answer.addAttribute(new Attribute(
                    "id", introspectedTable.getExampleWhereClauseId()));
        }

        context.getCommentGenerator().addComment(answer);

        XmlElement whereElement = new XmlElement("where");
        answer.addElement(whereElement);

        XmlElement outerForEachElement = new XmlElement("foreach");
        if (isForUpdateByExample) {
            outerForEachElement.addAttribute(new Attribute(
                    "collection", "example.oredCriteria"));
        } else {
            outerForEachElement.addAttribute(new Attribute(
                    "collection", "oredCriteria"));
        }
        outerForEachElement.addAttribute(new Attribute("item", "criteria"));
        outerForEachElement.addAttribute(new Attribute("separator", "or"));
        whereElement.addElement(outerForEachElement);

        XmlElement ifElement = new XmlElement("if");
        ifElement.addAttribute(new Attribute("test", "criteria.valid"));
        outerForEachElement.addElement(ifElement);

        XmlElement trimElement = new XmlElement("trim");
        trimElement.addAttribute(new Attribute("prefix", "("));
        trimElement.addAttribute(new Attribute("suffix", ")"));
        trimElement.addAttribute(new Attribute("prefixOverrides", "and"));

        ifElement.addElement(trimElement);

        boolean optionConditions = introspectedTable.getTableConfiguration().hasOptionQueryConditions();
        if (optionConditions) {
            trimElement.addElement(getOptionAwareCriteriaForEach());
        } else {
            trimElement.addElement(getMiddleForEachElement(null));
        }

        for (IntrospectedColumn introspectedColumn : introspectedTable.getNonBlobColumns()) {
            if (stringHasValue(introspectedColumn.getTypeHandler())) {
                trimElement.addElement(getMiddleForEachElement(introspectedColumn));
            }
        }

        if (context.getPlugins().sqlMapExampleWhereClauseElementGenerated(answer, introspectedTable)) {
            parentElement.addElement(answer);
        }

        if (optionConditions && !isForUpdateByExample) {
            // 原子条件列表的共享渲染片段只登记一次；UpdateByExample 变体与外层组渲染按 refid 复用
            parentElement.addElement(buildCriterionChooseFragment());
        }
    }

    /**
     * 共享 {@code <sql>} 片段标识；顶层与嵌套 OR 组复用同一份原子条件 choose。
     */
    private String criterionChooseFragmentId() {
        return introspectedTable.getExampleWhereClauseId() + "_Criterion_Choose";
    }

    /**
     * 选项型条件的无类型谓词列表：分组谓词渲染为 {@code and ((内层 AND) or (内层 AND))}，
     * 原子谓词经共享片段渲染；嵌套列表只允许原子谓词，不产生二级分组。
     */
    private XmlElement getOptionAwareCriteriaForEach() {
        XmlElement middleForEachElement = new XmlElement("foreach");
        middleForEachElement.addAttribute(new Attribute("collection", "criteria.criteria"));
        middleForEachElement.addAttribute(new Attribute("item", "criterion"));

        XmlElement chooseElement = new XmlElement("choose");
        middleForEachElement.addElement(chooseElement);

        XmlElement groupWhen = new XmlElement("when");
        groupWhen.addAttribute(new Attribute("test", "criterion.groupValue"));
        groupWhen.addElement(new TextElement("and"));
        XmlElement orForEach = new XmlElement("foreach");
        orForEach.addAttribute(new Attribute("collection", "criterion.orGroups"));
        orForEach.addAttribute(new Attribute("item", "orGroup"));
        orForEach.addAttribute(new Attribute("open", "("));
        orForEach.addAttribute(new Attribute("close", ")"));
        orForEach.addAttribute(new Attribute("separator", "or "));
        XmlElement innerTrim = new XmlElement("trim");
        innerTrim.addAttribute(new Attribute("prefix", "("));
        innerTrim.addAttribute(new Attribute("suffix", ")"));
        innerTrim.addAttribute(new Attribute("prefixOverrides", "and"));
        XmlElement innerForEach = new XmlElement("foreach");
        innerForEach.addAttribute(new Attribute("collection", "orGroup"));
        innerForEach.addAttribute(new Attribute("item", "criterion"));
        innerForEach.addElement(buildCriterionChooseInclude());
        innerTrim.addElement(innerForEach);
        orForEach.addElement(innerTrim);
        groupWhen.addElement(orForEach);
        chooseElement.addElement(groupWhen);

        XmlElement otherwise = new XmlElement("otherwise");
        otherwise.addElement(buildCriterionChooseInclude());
        chooseElement.addElement(otherwise);
        return middleForEachElement;
    }

    private XmlElement buildCriterionChooseInclude() {
        XmlElement include = new XmlElement("include");
        include.addAttribute(new Attribute("refid", criterionChooseFragmentId()));
        return include;
    }

    private XmlElement buildCriterionChooseFragment() {
        XmlElement fragment = new XmlElement("sql");
        fragment.addAttribute(new Attribute("id", criterionChooseFragmentId()));
        context.getCommentGenerator().addComment(fragment);
        fragment.addElement(buildScalarCriterionChoose());
        return fragment;
    }

    /**
     * 无类型谓词列表的共享 choose：供共享 {@code <sql>} 片段与嵌套 OR 组引用。
     */
    private XmlElement buildScalarCriterionChoose() {
        return getCriterionChoose(false, null);
    }

    private XmlElement getMiddleForEachElement(IntrospectedColumn introspectedColumn) {
        StringBuilder sb = new StringBuilder();
        String criteriaAttribute;
        boolean typeHandled;
        String typeHandlerString;
        if (introspectedColumn == null) {
            criteriaAttribute = "criteria.criteria";
            typeHandled = false;
            typeHandlerString = null;
        } else {
            sb.setLength(0);
            sb.append("criteria.");
            sb.append(introspectedColumn.getJavaProperty());
            sb.append("Criteria");
            criteriaAttribute = sb.toString();

            typeHandled = true;

            sb.setLength(0);
            sb.append(",typeHandler=");
            sb.append(introspectedColumn.getTypeHandler());
            typeHandlerString = sb.toString();
        }

        XmlElement middleForEachElement = new XmlElement("foreach");
        middleForEachElement.addAttribute(new Attribute(
                "collection", criteriaAttribute));
        middleForEachElement.addAttribute(new Attribute("item", "criterion"));

        middleForEachElement.addElement(getCriterionChoose(typeHandled, typeHandlerString));

        return middleForEachElement;
    }

    private XmlElement getCriterionChoose(boolean typeHandled, String typeHandlerString) {
        StringBuilder sb = new StringBuilder();
        XmlElement chooseElement = new XmlElement("choose");

        XmlElement when = new XmlElement("when");
        when.addAttribute(new Attribute("test", "criterion.noValue"));
        when.addElement(new TextElement("and ${criterion.condition}"));
        chooseElement.addElement(when);

        if (!typeHandled && introspectedTable.getTableConfiguration().hasQueryConditions()) {
            // 组合条件 LIKE 分支：方言由执行语句所属 Configuration 的 _databaseId 选择，
            // 未支持方言经 otherwise 中的守卫在 SQL 构建时显式失败
            chooseElement.addElement(getLikeWhenElement("criterion.literalLikeValue",
                    "and ${criterion.condition} like #{criterion.value} escape '!'",
                    "and ${criterion.condition} like #{criterion.secondValue} escape '!'",
                    "LITERAL_LIKE"));
        }

        if (!typeHandled && introspectedTable.getTableConfiguration().hasTokenMatchConditions()) {
            // token 族匹配分支：逐项 LIKE 与多值 ANY/NONE/COUNT，未支持方言经守卫显式失败
            chooseElement.addElement(getLikeWhenElement("criterion.tokenLikeValue",
                    null, null, "TOKEN_LIKE"));
            chooseElement.addElement(getTokenAnyWhenElement());
            chooseElement.addElement(getTokenNoneWhenElement());
            chooseElement.addElement(getTokenCountWhenElement());
        }

        when = new XmlElement("when");
        when.addAttribute(new Attribute("test", "criterion.singleValue"));
        sb.setLength(0);
        sb.append("and ${criterion.condition} #{criterion.value");
        if (typeHandled) {
            sb.append(typeHandlerString);
        }
        sb.append('}');
        when.addElement(new TextElement(sb.toString()));
        chooseElement.addElement(when);

        when = new XmlElement("when");
        when.addAttribute(new Attribute("test", "criterion.betweenValue"));
        sb.setLength(0);
        sb.append("and ${criterion.condition} #{criterion.value");
        if (typeHandled) {
            sb.append(typeHandlerString);
        }
        sb.append("} and #{criterion.secondValue");
        if (typeHandled) {
            sb.append(typeHandlerString);
        }
        sb.append('}');
        when.addElement(new TextElement(sb.toString()));
        chooseElement.addElement(when);

        when = new XmlElement("when");
        when.addAttribute(new Attribute("test", "criterion.listValue"));
        when.addElement(new TextElement("and ${criterion.condition}"));
        XmlElement innerForEach = new XmlElement("foreach");
        innerForEach.addAttribute(new Attribute("collection", "criterion.value"));
        innerForEach.addAttribute(new Attribute("item", "listItem"));
        innerForEach.addAttribute(new Attribute("open", "("));
        innerForEach.addAttribute(new Attribute("close", ")"));
        innerForEach.addAttribute(new Attribute("separator", ","));
        sb.setLength(0);
        sb.append("#{listItem");
        if (typeHandled) {
            sb.append(typeHandlerString);
        }
        sb.append('}');
        innerForEach.addElement(new TextElement(sb.toString()));
        when.addElement(innerForEach);
        chooseElement.addElement(when);

        return chooseElement;
    }

    private static final String DIALECT_MYSQL = "_databaseId == 'mysql' or _databaseId == 'mariadb'";

    private static final String DIALECT_PIPE_CONCAT = "_databaseId == 'postgresql' or _databaseId == 'h2'"
            + " or _databaseId == 'oracle' or _databaseId == 'db2' or _databaseId == 'dm'";

    private static final String DIALECT_SQLSERVER = "_databaseId == 'sqlserver' or _databaseId == 'sqlserver2005'";

    /**
     * 组合条件 LIKE 类分支：按 _databaseId 选择谓词，固定输出 escape '!'，否则调用方言守卫。
     * literalSql 为空时表示 Token 模式，按方言分组输出定界拼接表达式。
     */
    private XmlElement getLikeWhenElement(String criterionFlag, String literalSql, String literalSqlServerSql, String kind) {
        XmlElement when = new XmlElement("when");
        when.addAttribute(new Attribute("test", criterionFlag));
        XmlElement choose = new XmlElement("choose");
        when.addElement(choose);
        boolean tokenLike = "TOKEN_LIKE".equals(kind);
        if (tokenLike) {
            choose.addElement(dialectWhen(DIALECT_MYSQL,
                    "and concat(',', ${criterion.condition}, ',') like #{criterion.value} escape '!'"));
            choose.addElement(dialectWhen(DIALECT_PIPE_CONCAT,
                    "and (',' || ${criterion.condition} || ',') like #{criterion.value} escape '!'"));
        } else {
            choose.addElement(dialectWhen(
                    "_databaseId == 'mysql' or _databaseId == 'mariadb' or _databaseId == 'postgresql' or _databaseId == 'h2' or _databaseId == 'oracle' or _databaseId == 'db2' or _databaseId == 'dm'",
                    literalSql));
        }
        choose.addElement(dialectWhen(DIALECT_SQLSERVER,
                tokenLike ? "and (',' + ${criterion.condition} + ',') like #{criterion.secondValue} escape '!'"
                        : literalSqlServerSql));
        choose.addElement(guardOtherwise(kind));
        return when;
    }

    /**
     * 多值 ANY 分支：逐项精确匹配以 OR 析取，渲染为 {@code and (T(v1) or T(v2) …)}。
     */
    private XmlElement getTokenAnyWhenElement() {
        XmlElement when = new XmlElement("when");
        when.addAttribute(new Attribute("test", "criterion.tokenAnyValue"));
        XmlElement choose = new XmlElement("choose");
        when.addElement(choose);
        choose.addElement(dialectForeachWhen(DIALECT_MYSQL,
                "concat(',', ${criterion.condition}, ',') like #{token.value} escape '!'"));
        choose.addElement(dialectForeachWhen(DIALECT_PIPE_CONCAT,
                "(',' || ${criterion.condition} || ',') like #{token.value} escape '!'"));
        choose.addElement(dialectForeachWhen(DIALECT_SQLSERVER,
                "(',' + ${criterion.condition} + ',') like #{token.sqlServerValue} escape '!'"));
        choose.addElement(guardOtherwise("TOKEN_ANY"));
        return when;
    }

    /**
     * 多值 NONE 分支：渲染为 {@code and (col is null or (NOT T(v1) and NOT T(v2) …))}，
     * 空字段恒命中，与各拼接方言的空值行为一致。
     */
    private XmlElement getTokenNoneWhenElement() {
        XmlElement when = new XmlElement("when");
        when.addAttribute(new Attribute("test", "criterion.tokenNoneValue"));
        XmlElement choose = new XmlElement("choose");
        when.addElement(choose);
        choose.addElement(dialectNoneWhen(DIALECT_MYSQL,
                "concat(',', ${criterion.condition}, ',')", "token.value"));
        choose.addElement(dialectNoneWhen(DIALECT_PIPE_CONCAT,
                "(',' || ${criterion.condition} || ',')", "token.value"));
        choose.addElement(dialectNoneWhen(DIALECT_SQLSERVER,
                "(',' + ${criterion.condition} + ',')", "token.sqlServerValue"));
        choose.addElement(guardOtherwise("TOKEN_NONE"));
        return when;
    }

    /**
     * 多值 COUNT 分支：元素个数表达式 {@code len(col)-len(replace(col,',','')) + 1} 与绑定值比较。
     */
    private XmlElement getTokenCountWhenElement() {
        XmlElement when = new XmlElement("when");
        when.addAttribute(new Attribute("test", "criterion.tokenCountValue"));
        XmlElement choose = new XmlElement("choose");
        when.addElement(choose);
        choose.addElement(dialectWhen(DIALECT_MYSQL,
                "and char_length(${criterion.condition}) - char_length(replace(${criterion.condition}, ',', '')) + 1 = #{criterion.value}"));
        choose.addElement(dialectWhen(DIALECT_PIPE_CONCAT,
                "and length(${criterion.condition}) - length(replace(${criterion.condition}, ',', '')) + 1 = #{criterion.value}"));
        choose.addElement(dialectWhen(DIALECT_SQLSERVER,
                "and len(${criterion.condition}) - len(replace(${criterion.condition}, ',', '')) + 1 = #{criterion.value}"));
        choose.addElement(guardOtherwise("TOKEN_COUNT"));
        return when;
    }

    /**
     * ANY 型逐项谓词：and (expr or expr …)，逐项值经 token.value/token.sqlServerValue 绑定。
     */
    private XmlElement dialectForeachWhen(String test, String matchExpression) {
        XmlElement when = new XmlElement("when");
        when.addAttribute(new Attribute("test", test));
        XmlElement forEach = new XmlElement("foreach");
        forEach.addAttribute(new Attribute("collection", "criterion.value"));
        forEach.addAttribute(new Attribute("item", "token"));
        forEach.addAttribute(new Attribute("open", "and ("));
        forEach.addAttribute(new Attribute("close", ")"));
        forEach.addAttribute(new Attribute("separator", " or "));
        forEach.addElement(new TextElement(matchExpression));
        when.addElement(forEach);
        return when;
    }

    /**
     * NONE 型逐项谓词：and (col is null or ((col is null or expr not like …) and …))。
     */
    private XmlElement dialectNoneWhen(String test, String matchExpression, String paramRef) {
        XmlElement when = new XmlElement("when");
        when.addAttribute(new Attribute("test", test));
        when.addElement(new TextElement("and (${criterion.condition} is null or "));
        XmlElement forEach = new XmlElement("foreach");
        forEach.addAttribute(new Attribute("collection", "criterion.value"));
        forEach.addAttribute(new Attribute("item", "token"));
        forEach.addAttribute(new Attribute("open", "("));
        forEach.addAttribute(new Attribute("close", ")"));
        forEach.addAttribute(new Attribute("separator", " and "));
        forEach.addElement(new TextElement("(${criterion.condition} is null or " + matchExpression
                + " not like #{" + paramRef + "} escape '!')"));
        when.addElement(forEach);
        when.addElement(new TextElement(")"));
        return when;
    }

    /**
     * 未支持方言守卫：SQL 构建期调用 QueryDialectGuard 显式失败。
     */
    private XmlElement guardOtherwise(String kind) {
        XmlElement otherwise = new XmlElement("otherwise");
        XmlElement bind = new XmlElement("bind");
        bind.addAttribute(new Attribute("name", "unsupportedDialect"));
        bind.addAttribute(new Attribute("value",
                "@com.vgosoft.mybatis.query.QueryDialectGuard@unsupported(_databaseId, '" + kind + "')"));
        otherwise.addElement(bind);
        return otherwise;
    }

    private XmlElement dialectWhen(String test, String sql) {
        XmlElement when = new XmlElement("when");
        when.addAttribute(new Attribute("test", test));
        when.addElement(new TextElement(sql));
        return when;
    }
}
