package org.mybatis.generator.codegen.mybatis3;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.GeneratedJavaFile;
import org.mybatis.generator.api.MyBatisGenerator;
import org.mybatis.generator.config.Configuration;
import org.mybatis.generator.config.xml.ConfigurationParser;
import org.mybatis.generator.internal.DefaultShellCallback;

import java.io.StringReader;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * orderByClause 防注入生成验收：buildExample 中的客户端排序串必须经
 * {@code ParameterUtil.parseOrderByClause} 白名单解析后再拼入 Example，
 * 不再原样透传；其列白名单与 anyWhereCondition 的 parseCondition 保持同一字面量。
 *
 * @author vgosoft-agent
 */
class OrderByClauseSanitizationGenerationTest {

    @Test
    void shouldSanitizeClientOrderByClauseThroughWhitelistParser() throws Exception {
        String controller = controllerSource();
        assertThat(controller).contains(
                "String orderByClause = ParameterUtil.parseOrderByClause(sensitiveCategoryRequestVo.getOrderByClause(), \"sc\", Set.of(");
        assertThat(controller).doesNotContain(
                "String orderByClause = sensitiveCategoryRequestVo.getOrderByClause();",
                "orderBy.add(sensitiveCategoryRequestVo.getOrderByClause())");
        // 列白名单与 anyWhereCondition 的 parseCondition 为同一份物理列字面量
        int condition = controller.indexOf("ParameterUtil.parseCondition(sensitiveCategoryRequestVo.getAnyWhereCondition(), \"sc\", Set.of(");
        int orderBy = controller.indexOf("ParameterUtil.parseOrderByClause(sensitiveCategoryRequestVo.getOrderByClause(), \"sc\", Set.of(");
        assertThat(condition).as("anyWhereCondition 白名单调用缺失").isNotNegative();
        assertThat(columnSetLiteral(controller, condition)).isEqualTo(columnSetLiteral(controller, orderBy));
    }

    private static String columnSetLiteral(String source, int call) {
        int start = source.indexOf("Set.of(", call) + "Set.of(".length();
        return source.substring(start, source.indexOf("))", start));
    }

    private static String controllerSource() throws Exception {
        var parser = new ConfigurationParser(new ArrayList<>());
        Configuration config = parser.parseConfiguration(new StringReader(CasConsumerBaselineTest.consumerSnapshotXml()));
        parser.customConfig(config);
        var generator = new MyBatisGenerator(config, new DefaultShellCallback(true), new ArrayList<>());
        generator.generate(null, null, null, false);
        return generator.getGeneratedJavaFiles().stream()
                .filter(file -> file.getFileName().equals("AbstractSensitiveCategoryController.java"))
                .findFirst()
                .map(GeneratedJavaFile::getFormattedContent)
                .orElseThrow(() -> new IllegalStateException("基线缺少 AbstractSensitiveCategoryController 产物"));
    }
}
