package org.mybatis.generator.codegen.mybatis3;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.codegen.mybatis3.freemaker.vue3.GeneratedVueFile;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 无数据库内省的详情模板渲染回归：按 id 刷新流程任务属性（1.0.10）。
 *
 * @author vgosoft-agent
 */
class VueDetailTemplateTest {

    @Test
    void rendersTaskAttributeRefreshOnlyForWorkflow() {
        for (boolean workflow : new boolean[] {false, true}) {
            var file = new GeneratedVueFile("SampleDetail.vue", "", "", null,
                    "vue_module_detail.vue.ftl", Map.of(
                            "OVERRIDABLE_FLAG", "@VCF.overridable",
                            "tableRemark", "示例",
                            "modelName", "Sample",
                            "modelPath", "sample",
                            "restBasePath", "sample-impl",
                            "workflowEnabled", workflow,
                            "hasInnerList", false,
                            "displayMode", "form"));
            String output = file.getFormattedContent();
            assertThat(output).isNotBlank()
                    .contains("@VCF.overridable", "name=\"SampleDetail\"",
                            "detail template version 1.0.10")
                    .doesNotContain("<#if", "${ modelName }");
            assertThat(output.contains("loadTaskAttributes")).isEqualTo(workflow);
            assertThat(output.contains("watch(() => _formData.value?.id")).isEqualTo(workflow);
            if (workflow) {
                assertThat(output)
                        .contains("await loadTaskAttributes(_formData.value?.id ?? '')")
                        .contains("currentTaskAttributesStore.deleteCurrentTaskAttributes(oldId)")
                        .contains("isTaskAttributesLoaded.value = false");
            }
        }
    }
}
