<!--
* ${ OVERRIDABLE_FLAG }
* @description ${ tableRemark }显示详情
* @version: detail template version 1.0.11
-->
<template>
    <vgoForm v-if="formConfigReady" v-model="_formData" ref="vgoFormRef"
             :formConfig="_formConfig"
             <#if pageNavigator??>
             :pageNavigator="pageNavigator"
             </#if>
             :showBlankRow="showBlankRow"
             :viewStatus="viewStatus"
             <#if displayMode == "descriptions">
             displayMode="descriptions"
             </#if>
             :hideRequiredAsterisk="true"
             labelSuffix=":"
        <#if hasInnerList>
        @inner-list-data-all-ready="innerListDataAllReady"
        @vxe-button-click="defaultInnerListButtonActionHandler"
        </#if>
    >
        <template #default = "{ data }"><slot :data = data></slot></template>
    </vgoForm>
</template>

<script lang="ts" setup name="${ modelName }Detail">
    import { onMounted, onUnmounted, PropType, <#if workflowEnabled >provide,</#if> ref, Ref, watch } from 'vue';
    import { EMPTY_OBJECT } from '@vgosoft/framework/utils/constant';
    import { TFormConfig } from '@vgosoft/framework/components/vgoForm/types';
    import { T${ modelName } } from '../types/T${ modelName }';
    import { useFormConfigStore } from '@vgosoft/framework/store/formConfig';
    <#if hasInnerList>
    import * as extMethod from '@/hooks/useCustomHandle';
    import * as useExtentHooks from '../PrivateUseFormHooks';
    import { TVxeTableActionsParams } from '@vgosoft/framework/components/VgoVxeTable/types';
    </#if>
    <#if workflowEnabled >
    import { useCurrentTaskAttributesStore } from '@vgosoft/framework/workflow/store/currentTaskAttributes';
    import { showError } from '@vgosoft/framework/utils/actionFeedback';
    import { useI18n } from 'vue-i18n';

    const currentTaskAttributesStore = useCurrentTaskAttributesStore();
    const i18n = useI18n();
    </#if>
    const formConfigStore = useFormConfigStore();

    type DetailModel = T${ modelName }<#if workflowEnabled > & { workflowEnabled?: number }</#if>;

    const props = defineProps({
        modelValue: { type: Object as PropType<DetailModel>, default: EMPTY_OBJECT },
        formConfig: { type: Object as PropType<TFormConfig>, default: EMPTY_OBJECT },       //允许父级组件缓存formConfig
        viewStatus: { type: Number as PropType<number>, default: 1 },                       //是否为查看状态
        dataId: { type: String as PropType<string>, default: null },                       //数据id
        showBlankRow: { type: Boolean as PropType<boolean>, default: false },
    })

    <#if hasInnerList>
    const moduleKey = "${ modelPath }";
    </#if>
    const _restBasePath = '${ restBasePath }';
    <#if pageNavigator??>
    const pageNavigator = {
        items: [
            <#list pageNavItems as item>
            { id: "${item.id?js_string}", title: "${item.title?js_string}", level: ${item.level} }<#if item_has_next>,</#if>
            </#list>
        ],
        anchors: {
            <#list pageNavItems as item>
            "${item.elementId?js_string}": "${item.id?js_string}"<#if item_has_next>,</#if>
            </#list>
        },
        options: {
            title: "${pageNavigator.title?js_string}",
            trigger: "${pageNavigator.trigger?js_string}",
            placement: "${pageNavigator.placement?js_string}",
            offset: ${pageNavigator.offset},
            width: ${pageNavigator.width},
            railWidth: ${pageNavigator.railWidth},
            tickGap: ${pageNavigator.tickGap},
            <#if pageNavigator.maxHeight??>
            maxHeight: ${pageNavigator.maxHeight?c},
            </#if>
            edge: ${pageNavigator.edge},
            theme: "${pageNavigator.theme?js_string}",
            showTitle: ${pageNavigator.showTitle?c},
            <#if pageNavigator.scrollContainer??>
            scrollContainer: "${pageNavigator.scrollContainer?js_string}",
            </#if>
            zIndex: ${pageNavigator.zIndex}
        }
    };
    </#if>
    const vgoFormRef = ref();
    const _formConfig = ref<TFormConfig>(props.formConfig);
    const _formData = ref<DetailModel>(props.modelValue);
    const formConfigReady = ref(false);

    const emit = defineEmits([
        'update:modelValue',
    <#if hasInnerList>
        'inner-list-data-all-ready',
        'vxe-button-click',
    </#if>
    ]);

    watch(() => props.modelValue, (val) => {
        _formData.value = val;
    });

    watch(() => _formData.value, (val) => {
        emit('update:modelValue', val);
    });

    <#if hasInnerList>
    const innerListDataAllReady = (data: any, grid: any, listKey: string, formData: T${ modelName }) => {
        if (typeof useExtentHooks.default[`innerListDataAllReady`] === 'function') {
            useExtentHooks.default[`innerListDataAllReady`](data, grid, listKey, formData);
        }else{
            emit('inner-list-data-all-ready', data, grid, listKey, formData);
        }
    };
    const defaultInnerListButtonActionHandler = (params: TVxeTableActionsParams) => {
        params = {
            moduleKey: moduleKey,
            ...params,
        };
        if (extMethod.defaultInnerListButtonActionHandler && typeof extMethod.defaultInnerListButtonActionHandler === 'function') {
            extMethod.defaultInnerListButtonActionHandler(params);
        } else {
            emit('vxe-button-click', params);
        };
    };
    </#if>

    const fetchFormConfigAsync = async (_formConfig:Ref<TFormConfig>) => {
        if (Object.keys(_formConfig.value).length === 0) {
            let formKey = _restBasePath.replace(/\//g, '-');
            _formConfig.value = formConfigStore.hasFormConfig(formKey) ? formConfigStore.getFormConfig(formKey) : await formConfigStore.fetchFormConfigAsync(formKey);
            formConfigReady.value = true;
        } else {
            formConfigReady.value = true;
        }
    };

    <#if workflowEnabled >
    const isTaskAttributesLoaded = ref(false);
    provide('isTaskAttributesLoaded', isTaskAttributesLoaded);

    watch([_formData, () => _formData.value?.id, () => _formData.value?.workflowEnabled],
        async ([data, businessKey, workflowEnabled], _previous, onCleanup) => {
            isTaskAttributesLoaded.value = false;
            if (!data) return;
            data['actionList'] = [];
            data['taskAttributes'] = null;
            if (workflowEnabled !== 1 || !businessKey) {
                isTaskAttributesLoaded.value = true;
                return;
            }
            let active = true;
            onCleanup(() => {
                active = false;
                currentTaskAttributesStore.deleteCurrentTaskAttributes(businessKey);
            });
            try {
                const taskAttributes = await currentTaskAttributesStore.getCurrentTaskAttributesWithFetchOrThrow(businessKey);
                if (!active) return;
                data['actionList'] = taskAttributes?.taskExtAttributes?.actionList || [];
                data['taskAttributes'] = taskAttributes;
                isTaskAttributesLoaded.value = true;
            } catch (error) {
                if (active) showError(error instanceof Error ? error : undefined, i18n.t('vxeTable.actionWarning.fetchFail', [businessKey]));
            }
        }
    , { immediate: true, flush: 'sync' });
    </#if>

    onMounted(() => {
        fetchFormConfigAsync(_formConfig);
    });

    onUnmounted(() => {
        <#if workflowEnabled >
        if(_formData.value){
            _formData.value['actionList'] = [];
            _formData.value['taskAttributes'] = {};
        }
        </#if>
    });

    const getFormRef = () => {
        return vgoFormRef.value;
    };

    defineExpose({
        getFormRef,
    })

</script>

<style lang="scss" scoped>
    :deep(.el-form-item) {
        --font-size: 1em;
        --el-form-label-font-size: 1em;
        /* 纵向间距取密度基准的一半（默认档 15px/2=7.5px）；末位 -1px 为相邻边框合并，不随密度变化 */
        margin: calc(var(--vgo-space-base, 15px) / 2) 0 -1px 0;
        border-bottom: 1px solid var(--el-border-color);
        height: 100%;
    }

    :deep(.el-form-item__label) {
        min-height: 32px;
        line-height: 32px;
        height: 100%;
        font-size: var(--el-form-label-font-size);
        .main-label {
            font-weight: 500;

            &::after {
                content: '：';
                margin-right: 8px;
            }
        }
    }
    :deep(a:link) {
        text-decoration: underline !important;
        color: var(--el-color-primary-dark-3);
    }

    :deep(.vgo-editor) {
        min-height: 120px;
        img {
            max-width: 100%;
            height: auto;
        }
    }
</style>