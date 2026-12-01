package org.mybatis.generator.config.xml;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.TableConfiguration;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code <columnOverride multiValue="...">} 配置解析测试：合法声明、缺省与显式关闭。
 *
 * @author vgosoft-agent
 */
class ColumnOverrideMultiValueParserTest {

    @Test
    void shouldParseMultiValueDeclaration() throws Exception {
        TableConfiguration tc = parse("<table tableName=\"record_\" ignore=\"false\">"
                + "<columnOverride column=\"tags_\" multiValue=\"true\"/></table>");
        assertThat(tc.getColumnOverride("tags_").isMultiValue()).isTrue();
    }

    @Test
    void shouldDefaultMultiValueToFalse() throws Exception {
        TableConfiguration tc = parse("<table tableName=\"record_\" ignore=\"false\">"
                + "<columnOverride column=\"tags_\"/></table>");
        assertThat(tc.getColumnOverride("tags_").isMultiValue()).isFalse();
    }

    @Test
    void shouldParseExplicitFalseDeclaration() throws Exception {
        TableConfiguration tc = parse("<table tableName=\"record_\" ignore=\"false\">"
                + "<columnOverride column=\"tags_\" multiValue=\"false\"/></table>");
        assertThat(tc.getColumnOverride("tags_").isMultiValue()).isFalse();
    }

    private TableConfiguration parse(String xml) throws Exception {
        Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)));
        Element element = document.getDocumentElement();
        MyBatisGeneratorConfigurationParser parser =
                new MyBatisGeneratorConfigurationParser(new Properties(), new ArrayList<>());
        Context context = new Context(ModelType.CONDITIONAL);
        parser.parseTable(context, element);
        assertThat(context.getTableConfigurations()).hasSize(1);
        return context.getTableConfigurations().get(0);
    }
}
