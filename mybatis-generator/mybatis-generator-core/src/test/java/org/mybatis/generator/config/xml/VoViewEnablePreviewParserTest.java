package org.mybatis.generator.config.xml;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.config.Context;
import org.mybatis.generator.config.ModelType;
import org.mybatis.generator.config.VoViewGeneratorConfiguration;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code <viewVo enablePreview="...">} 配置解析测试：显式开启、显式关闭与缺省。
 *
 * @author vgosoft-agent
 */
class VoViewEnablePreviewParserTest {

    @Test
    void shouldParseEnablePreviewTrue() throws Exception {
        assertThat(parseViewVo("<viewVo generate=\"true\" enablePreview=\"true\"/>").isEnablePreview())
                .isTrue();
    }

    @Test
    void shouldParseEnablePreviewFalse() throws Exception {
        assertThat(parseViewVo("<viewVo generate=\"true\" enablePreview=\"false\"/>").isEnablePreview())
                .isFalse();
    }

    @Test
    void shouldDefaultEnablePreviewToFalse() throws Exception {
        assertThat(parseViewVo("<viewVo generate=\"true\"/>").isEnablePreview())
                .isFalse();
    }

    private VoViewGeneratorConfiguration parseViewVo(String viewVoXml) throws Exception {
        String xml = "<table tableName=\"record_\" ignore=\"false\">"
                + "<generateModel generate=\"true\"/>"
                + "<generateVo generate=\"true\">" + viewVoXml + "</generateVo></table>";
        Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)));
        MyBatisGeneratorConfigurationParser parser =
                new MyBatisGeneratorConfigurationParser(new Properties(), new ArrayList<>());
        Context context = new Context(ModelType.CONDITIONAL);
        parser.parseTable(context, document.getDocumentElement());
        return context.getTableConfigurations().get(0)
                .getVoGeneratorConfiguration().getVoViewConfiguration();
    }
}
