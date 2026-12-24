<template>
  <a-modal :footer="null" :open="visible" title="模板详情" width="860px" @cancel="onClose">
    <a-descriptions v-if="detail" :column="2" bordered size="small">
      <a-descriptions-item label="ID">{{ detail.id }}</a-descriptions-item>
      <a-descriptions-item label="模板标识">{{ detail.templateId }}</a-descriptions-item>
      <a-descriptions-item label="模板名称">{{ detail.name }}</a-descriptions-item>
      <a-descriptions-item label="纸张">
        {{ detail.paperWidth }} × {{ detail.paperHeight }} {{ detail.paperUnit }}
        <a-tag :color="detail.paperOrientation === 'PORTRAIT' ? 'blue' : 'green'">
          {{ detail.paperOrientation === 'PORTRAIT' ? '竖版' : '横版' }}
        </a-tag>
      </a-descriptions-item>
      <a-descriptions-item label="状态">
        <a-tag :color="detail.enabled ? 'green' : 'red'">{{ detail.enabled ? '启用' : '禁用' }}</a-tag>
      </a-descriptions-item>
      <a-descriptions-item label="实体类">{{ detail.rootEntityClass || '-' }}</a-descriptions-item>
      <a-descriptions-item :span="2" label="数据源">{{ detail.dataSource || '-' }}</a-descriptions-item>
      <a-descriptions-item :span="2" label="描述">{{ detail.description || '-' }}</a-descriptions-item>
      <a-descriptions-item :span="2" label="背景图配置">{{ detail.backgroundConfig || '无' }}</a-descriptions-item>
      <a-descriptions-item label="创建时间">{{ detail.createTime }}</a-descriptions-item>
      <a-descriptions-item label="更新时间">{{ detail.updateTime }}</a-descriptions-item>
    </a-descriptions>
    <div class="config-title">元素配置 JSON</div>
    <pre class="config-json">{{ prettyConfig }}</pre>
  </a-modal>
</template>

<script setup>
import { computed, reactive, ref } from 'vue';
import { message } from 'ant-design-vue';
import { labelApi } from '@/api/label';

const visible = ref(false);
const detail = reactive({
  id: undefined,
  templateId: '',
  name: '',
  description: '',
  paperOrientation: '',
  paperWidth: 0,
  paperHeight: 0,
  paperUnit: '',
  rootEntityClass: '',
  dataSource: '',
  templateConfig: '',
  backgroundConfig: '',
  enabled: true,
  createTime: '',
  updateTime: '',
});

const prettyConfig = computed(() => {
  if (!detail.templateConfig) {
    return '[]';
  }
  try {
    return JSON.stringify(JSON.parse(detail.templateConfig), null, 2);
  } catch (e) {
    return detail.templateConfig;
  }
});

async function showModal(row) {
  if (row && row.id) {
    try {
      const data = await labelApi.getTemplateDetail(row.id);
      Object.assign(detail, data || {});
    } catch (e) {
      message.error(e.message || '加载模板详情失败');
      return;
    }
  }
  visible.value = true;
}

function onClose() {
  visible.value = false;
}

defineExpose({ showModal });
</script>

<style scoped>
.config-title {
  margin: 18px 0 8px;
  color: #334155;
  font-weight: 600;
}

.config-json {
  max-height: 360px;
  margin: 0;
  padding: 12px 14px;
  overflow: auto;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  background: #0f172a;
  color: #e2e8f0;
  font-family: Consolas, Monaco, 'Courier New', monospace;
  font-size: 12px;
  line-height: 1.6;
}
</style>
