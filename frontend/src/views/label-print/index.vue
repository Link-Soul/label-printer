<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>面单打印</h2>
        <p>选择模板 → 输入业务 ID（演示订单号 1001 ~ 1006）→ 批量生成多页 PDF，浏览器自动下载。</p>
      </div>
      <a-button @click="loadTemplates">
        <template #icon><ReloadOutlined /></template>
        刷新模板
      </a-button>
    </div>

    <a-row :gutter="16">
      <a-col :lg="15" :xs="24">
        <a-card :bordered="false" class="print-card" title="生成面单">
          <a-form layout="vertical">
            <a-form-item label="选择模板">
              <a-select
                v-model:value="templateId"
                :options="templateOptions"
                placeholder="请选择面单模板"
                show-search
                style="width: 100%"
                @change="onTemplateChange"
              />
            </a-form-item>

            <a-form-item label="订单号 / 业务 ID（多个用逗号、空格或换行分隔）">
              <a-textarea
                v-model:value="idsText"
                :rows="4"
                placeholder="如：1001,1002,1003"
                style="font-family: Consolas, Monaco, monospace"
              />
              <div class="id-hint">
                <span class="hint-label">内置演示数据：</span>
                <a-tag v-for="id in demoIds" :key="id" class="demo-id" color="blue" @click="appendDemoId(id)">
                  {{ id }}
                </a-tag>
                <a-button size="small" type="link" @click="fillAllDemoIds">全部填入</a-button>
              </div>
            </a-form-item>

            <a-form-item style="margin-bottom: 0">
              <a-space>
                <a-button :disabled="!canPrint" :loading="printing" size="large" type="primary" @click="onGenerate">
                  <template #icon><PrinterOutlined /></template>
                  批量生成 PDF
                </a-button>
                <a-button size="large" @click="resetForm">清空</a-button>
              </a-space>
            </a-form-item>
          </a-form>

          <a-alert
            v-if="lastResult"
            :description="lastResult"
            message="生成成功"
            show-icon
            style="margin-top: 16px"
            type="success"
          />
        </a-card>
      </a-col>

      <a-col :lg="9" :xs="24">
        <a-card :bordered="false" class="print-card" title="模板信息">
          <template v-if="currentTemplate">
            <a-descriptions :column="1" bordered size="small">
              <a-descriptions-item label="模板名称">{{ currentTemplate.name }}</a-descriptions-item>
              <a-descriptions-item label="模板标识">{{ currentTemplate.id }}</a-descriptions-item>
              <a-descriptions-item label="纸张尺寸">
                {{ currentTemplate.paperWidth }} × {{ currentTemplate.paperHeight }} {{ currentTemplate.paperUnit }}
              </a-descriptions-item>
              <a-descriptions-item label="纸张方向">
                <a-tag :color="currentTemplate.paperOrientation === 'LANDSCAPE' ? 'green' : 'blue'">
                  {{ currentTemplate.paperOrientation === 'LANDSCAPE' ? '横版' : '竖版' }}
                </a-tag>
              </a-descriptions-item>
              <a-descriptions-item label="数据对象">
                {{ currentTemplate.rootEntityClass || '-' }}
              </a-descriptions-item>
            </a-descriptions>
            <a-alert
              description="后端根据模板绑定的 @LabelDataSource 方法，把业务 ID 列表解析成面单字段数据，再渲染为多页 PDF；演示数据源内置了 1001 ~ 1006 六条订单。"
              message="数据从哪来？"
              show-icon
              style="margin-top: 12px"
              type="info"
            />
          </template>
          <a-empty v-else description="请先选择模板" />
        </a-card>
      </a-col>
    </a-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { message } from 'ant-design-vue';
import { PrinterOutlined, ReloadOutlined } from '@ant-design/icons-vue';
import { labelApi } from '@/api/label';
import { downloadPdfResponse } from '@/utils/download';

const templateList = ref([]);
const templateId = ref(undefined);
const idsText = ref('');
const printing = ref(false);
const lastResult = ref('');
const demoIds = ['1001', '1002', '1003', '1004', '1005', '1006'];

const templateOptions = computed(() =>
  templateList.value.map((t) => ({
    value: t.id,
    label: `${t.name}（${t.paperWidth}×${t.paperHeight}${t.paperUnit}）`,
  }))
);

const currentTemplate = computed(() => templateList.value.find((t) => t.id === templateId.value));

function parseIds() {
  return idsText.value
    .split(/[,，\s]+/)
    .map((s) => s.trim())
    .filter(Boolean);
}

const canPrint = computed(() => !!templateId.value && parseIds().length > 0);

async function loadTemplates() {
  try {
    const data = await labelApi.getTemplateList();
    templateList.value = data || [];
    if (templateId.value && !templateList.value.some((t) => t.id === templateId.value)) {
      templateId.value = undefined;
    }
    if (!templateId.value && templateList.value.length > 0) {
      // 默认选中第一个可用模板，方便直接体验
      templateId.value = templateList.value[0].id;
    }
  } catch (e) {
    message.error(e.message || '加载模板列表失败');
  }
}

function onTemplateChange() {
  lastResult.value = '';
}

function appendDemoId(id) {
  const current = parseIds();
  if (current.includes(id)) {
    return;
  }
  idsText.value = current.length > 0 ? `${current.join(', ')}, ${id}` : id;
}

function fillAllDemoIds() {
  idsText.value = demoIds.join(', ');
}

function resetForm() {
  idsText.value = '';
  lastResult.value = '';
}

async function onGenerate() {
  const ids = parseIds();
  if (!templateId.value) {
    message.warning('请选择面单模板');
    return;
  }
  if (ids.length === 0) {
    message.warning('请输入有效的订单号');
    return;
  }
  printing.value = true;
  lastResult.value = '';
  try {
    // 后端返回 application/pdf 流；若业务失败会返回 JSON，request 拦截器已转换为 Error
    const response = await labelApi.generatePdf(templateId.value, ids);
    downloadPdfResponse(response, `${templateId.value}_${Date.now()}.pdf`);
    lastResult.value = `已按模板「${currentTemplate.value ? currentTemplate.value.name : templateId.value}」生成 ${ids.length} 页面单，浏览器已开始下载 PDF。`;
    message.success('PDF 生成成功');
  } catch (e) {
    message.error(e.message || '生成失败');
  } finally {
    printing.value = false;
  }
}

onMounted(loadTemplates);
</script>

<style scoped>
.id-hint {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
  margin-top: 8px;
}

.hint-label {
  color: #64748b;
  font-size: 12px;
}

.demo-id {
  margin: 0;
  cursor: pointer;
  user-select: none;
}
</style>
