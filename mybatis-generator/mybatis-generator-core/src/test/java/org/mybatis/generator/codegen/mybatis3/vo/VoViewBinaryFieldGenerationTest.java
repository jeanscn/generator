package org.mybatis.generator.codegen.mybatis3.vo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;

import java.sql.Types;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 ViewVo 对二进制列的生成识别规则。
 *
 * @author vgosoft-agent
 */
class VoViewBinaryFieldGenerationTest {

    @Test
    @DisplayName("byte 数组列应识别为二进制字段")
    void shouldRecognizeByteArrayColumnAsBinary() {
        IntrospectedColumn column = new IntrospectedColumn();
        column.setFullyQualifiedJavaType(new FullyQualifiedJavaType("byte[]"));

        assertThat(AbstractVoGenerator.isBinaryColumn(column)).isTrue();
    }

    @Test
    @DisplayName("BLOB JDBC 类型列应识别为二进制字段")
    void shouldRecognizeBlobJdbcColumnAsBinary() {
        IntrospectedColumn column = new IntrospectedColumn();
        column.setJdbcType(Types.BLOB);

        assertThat(AbstractVoGenerator.isBinaryColumn(column)).isTrue();
    }

    @Test
    @DisplayName("普通字符串列不应识别为二进制字段")
    void shouldNotRecognizeStringColumnAsBinary() {
        IntrospectedColumn column = new IntrospectedColumn();
        column.setFullyQualifiedJavaType(FullyQualifiedJavaType.getStringInstance());

        assertThat(AbstractVoGenerator.isBinaryColumn(column)).isFalse();
    }
}
