<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>面单模板</h2>
        <p>可视化拖拽设计，元素坐标单位为 mm；保存后即可在「面单打印」页批量生成 PDF。</p>
      </div>
      <a-button type="primary" size="large" @click="openForm()">
        <template #icon><PlusOutlined /></template>
        新建模板
      </a-button>
    </div>

    <a-card :bordered="false" class="filter-card">
      <a-form layout="inline" :model="queryForm" @submit.prevent="onSearch">
        <a-form-item label="模板标识">
          <a-input
            v-model:value="queryForm.templateId"
            allow-clear
            placeholder="如 OrderLabel"
            style="width: 200px"
            @press-enter="onSearch"
          />
        </a-form-item>
        <a-form-item label="模板名称">
          <a-input
            v-model:value="queryForm.name"
            allow-clear
            placeholder="如 订单面单"
            style="width: 200px"
            @press-enter="onSearch"
          />
        </a-form-item>
        <a-form-item>
          <a-space>
            <a-button type="primary" html-type="submit">
              <template #icon><SearchOutlined /></template>
              查询
            </a-button>
            <a-button @click="resetQuery">
              <template #icon><ReloadOutlined /></template>
              重置
            </a-button>
          </a-space>
        </a-form-item>
      </a-form>
    </a-card>

    <a-card :bordered="false" class="table-card">
      <div class="table-toolbar">
        <span class="table-title">
          模板列表
          <a-tag color="blue" style="margin-left: 6px">{{ total }}</a-tag>
        </span>
        <a-button danger :disabled="selectedRowKeys.length === 0" @click="confirmBatchDelete">
          <template #icon><DeleteOutlined /></template>
          批量删除（{{ selectedRowKeys.length }}）
        </a-button>
      </div>
      <a-table
        :columns="columns"
        :data-source="tableData"
        :loading="tableLoading"
        :pagination="false"
        :row-selection="{ selectedRowKeys, onChange: onSelectChange }"
        :scroll="{ x: 1150 }"
        row-key="id"
        size="middle"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'paper'">
            <span>{{ record.paperWidth }} × {{ record.paperHeight }} {{ record.paperUnit }}</span>
            <a-tag :color="record.paperOrientation === 'LANDSCAPE' ? 'green' : 'blue'" style="margin-left: 6px">
              {{ record.paperOrientation === 'LANDSCAPE' ? '横版' : '竖版' }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'dataSource'">
            <code v-if="record.dataSource">{{ record.dataSource }}</code>
            <span v-else class="muted">未配置</span>
          </template>
          <template v-else-if="column.key === 'enabled'">
            <a-switch
              :checked="record.enabled"
              :loading="toggleLoadingId === record.id"
              size="small"
              @change="toggleEnabled(record)"
            />
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space :size="2">
              <a-button size="small" type="link" @click="openForm(record)">编辑</a-button>
              <a-button size="small" type="link" @click="showDetail(record)">详情</a-button>
              <a-popconfirm
                :title="`确定${record.enabled ? '禁用' : '启用'}模板「${record.name}」吗？`"
                cancel-text="取消"
                ok-text="确定"
                @confirm="toggleEnabled(record)"
              >
                <a-button size="small" type="link">{{ record.enabled ? '禁用' : '启用' }}</a-button>
              </a-popconfirm>
              <a-popconfirm
                :title="`确定删除模板「${record.name}」吗？`"
                cancel-text="取消"
                ok-text="删除"
                ok-type="danger"
                @confirm="handleDelete(record)"
              >
                <a-button danger size="small" type="link">删除</a-button>
              </a-popconfirm>
            </a-space>
          </template>
        </template>
      </a-table>
      <div class="pager">
        <a-pagination
          v-model:current="queryForm.pageNum"
          v-model:page-size="queryForm.pageSize"
          :page-size-options="['10', '20', '50']"
          :total="total"
          show-less-items
          show-quick-jumper
          show-size-changer
          :show-total="(t) => `共 ${t} 条`"
          @change="handlePageChange"
        />
      </div>
    </a-card>

    <LabelTemplateFormModal ref="formModal" @saved="resetQuery" />
    <LabelTemplateDetailModal ref="detailModal" />
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue';
import { message, Modal } from 'ant-design-vue';
import { DeleteOutlined, PlusOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue';
import { labelApi } from '@/api/label';
import LabelTemplateFormModal from './components/LabelTemplateFormModal.vue';
import LabelTemplateDetailModal from './components/LabelTemplateDetailModal.vue';

const columns = [
  { title: 'ID', dataIndex: 'id', key: 'id', width: 72 },
  { title: '模板标识', dataIndex: 'templateId', key: 'templateId', width: 190, ellipsis: true },
  { title: '模板名称', dataIndex: 'name', key: 'name', width: 190, ellipsis: true },
  { title: '纸张', key: 'paper', width: 200 },
  { title: '数据源', key: 'dataSource', width: 240, ellipsis: true },
  { title: '状态', key: 'enabled', width: 82, align: 'center' },
  { title: '创建时间', dataIndex: 'createTime', key: 'createTime', width: 170 },
  { title: '操作', key: 'action', width: 230, fixed: 'right' },
];

const queryForm = reactive({
  templateId: '',
  name: '',
  pageNum: 1,
  pageSize: 10,
});
const tableData = ref([]);
const total = ref(0);
const tableLoading = ref(false);
const selectedRowKeys = ref([]);
const toggleLoadingId = ref(null);

const formModal = ref();
const detailModal = ref();

async function ajaxQuery() {
  tableLoading.value = true;
  try {
    const data = await labelApi.queryTemplatePage(queryForm);
    tableData.value = (data && data.list) || [];
    total.value = (data && data.total) || 0;
  } catch (e) {
    message.error(e.message || '查询失败');
  } finally {
    tableLoading.value = false;
  }
}

function onSearch() {
  queryForm.pageNum = 1;
  selectedRowKeys.value = [];
  ajaxQuery();
}

function resetQuery() {
  queryForm.templateId = '';
  queryForm.name = '';
  queryForm.pageNum = 1;
  selectedRowKeys.value = [];
  ajaxQuery();
}

function handlePageChange(page, pageSize) {
  queryForm.pageNum = page;
  queryForm.pageSize = pageSize;
  ajaxQuery();
}

function onSelectChange(keys) {
  selectedRowKeys.value = keys;
}

function openForm(row) {
  formModal.value.showModal(row);
}

function showDetail(row) {
  detailModal.value.showModal(row);
}

async function toggleEnabled(record) {
  toggleLoadingId.value = record.id;
  try {
    // 仅提交元信息，不带上 templateConfig/backgroundConfig，避免把富化后的预览 URL 写回数据库
    await labelApi.updateTemplate({
      id: record.id,
      templateId: record.templateId,
      name: record.name,
      description: record.description,
      paperOrientation: record.paperOrientation,
      paperWidth: record.paperWidth,
      paperHeight: record.paperHeight,
      paperUnit: record.paperUnit,
      rootEntityClass: record.rootEntityClass,
      dataSource: record.dataSource,
      enabled: !record.enabled,
    });
    message.success(record.enabled ? '已禁用' : '已启用');
    await ajaxQuery();
  } catch (e) {
    message.error(e.message || '操作失败');
  } finally {
    toggleLoadingId.value = null;
  }
}

async function handleDelete(record) {
  try {
    await labelApi.deleteTemplate(record.id);
    message.success('删除成功');
    selectedRowKeys.value = selectedRowKeys.value.filter((id) => id !== record.id);
    await ajaxQuery();
  } catch (e) {
    message.error(e.message || '删除失败');
  }
}

function confirmBatchDelete() {
  const count = selectedRowKeys.value.length;
  if (count === 0) {
    message.warning('请先选择要删除的模板');
    return;
  }
  Modal.confirm({
    title: '确认批量删除',
    content: `确定要删除选中的 ${count} 个模板吗？删除后不可在列表中恢复。`,
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      try {
        await labelApi.batchDeleteTemplate(selectedRowKeys.value);
        message.success('批量删除成功');
        selectedRowKeys.value = [];
        await ajaxQuery();
      } catch (e) {
        message.error(e.message || '批量删除失败');
      }
    },
  });
}

onMounted(ajaxQuery);
</script>
