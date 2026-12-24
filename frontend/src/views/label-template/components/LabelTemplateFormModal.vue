<!--
  * 面单模板表单弹窗（可视化拖拽设计器）
  * 功能：纸张/数据源配置、标尺网格画布、元素拖拽移动、缩放手柄、滚轮缩放、
  *      文本/固定文字/条码/图片元素属性编辑、背景图上传与透明度、条码宽度所见即所得换算。
-->
<template>
  <a-modal
    :body-style="{ padding: '10px 16px' }"
    :confirm-loading="saving"
    :destroy-on-close="true"
    :ok-text="form.id ? '保存修改' : '保存模板'"
    :open="visible"
    :title="form.id ? '编辑面单模板' : '新建面单模板'"
    cancel-text="取消"
    width="100vw"
    wrap-class-name="label-fullscreen-modal"
    @cancel="onClose"
    @ok="onSubmit"
  >
    <div class="designer-root">
      <!-- ========== 顶部配置栏 ========== -->
      <div class="designer-topbar">
        <a-row :gutter="[12, 6]">
          <a-col :span="4">
            <div class="field-label">模板标识</div>
            <a-input
              v-model:value="form.templateId"
              :disabled="!!form.id"
              placeholder="如 OrderLabel100x150"
              size="small"
            />
          </a-col>
          <a-col :span="5">
            <div class="field-label">模板名称</div>
            <a-input v-model:value="form.name" placeholder="如 订单面单 100×150mm" size="small" />
          </a-col>
          <a-col :span="3">
            <div class="field-label">纸张方向</div>
            <a-radio-group v-model:value="form.paperOrientation" button-style="solid" size="small">
              <a-radio-button value="PORTRAIT">竖版</a-radio-button>
              <a-radio-button value="LANDSCAPE">横版</a-radio-button>
            </a-radio-group>
          </a-col>
          <a-col :span="2">
            <div class="field-label">纸宽(mm)</div>
            <a-input-number v-model:value="form.paperWidth" :max="500" :min="10" size="small" style="width: 100%" />
          </a-col>
          <a-col :span="2">
            <div class="field-label">纸高(mm)</div>
            <a-input-number v-model:value="form.paperHeight" :max="500" :min="10" size="small" style="width: 100%" />
          </a-col>
          <a-col :span="4">
            <div class="field-label">描述</div>
            <a-input v-model:value="form.description" placeholder="模板用途说明" size="small" />
          </a-col>
          <a-col :span="4">
            <div class="field-label">数据源</div>
            <a-select
              v-model:value="form.dataSource"
              :filter-option="filterDataSource"
              :options="dataSourceOptions"
              allow-clear
              placeholder="选择 @LabelDataSource"
              show-search
              size="small"
              @change="onDataSourceChange"
            />
          </a-col>
        </a-row>
      </div>

      <!-- ========== 工具栏 ========== -->
      <div class="designer-toolbar">
        <a-space :size="8" wrap>
          <a-button size="small" type="primary" @click="addElement">
            <PlusOutlined />
            添加元素
          </a-button>
          <a-tag v-if="selectedIndex !== -1" color="blue">当前: {{ selectedElementLabel }}</a-tag>
          <a-divider type="vertical" />
          <span class="toolbar-label">格线</span>
          <a-switch v-model:checked="showGrid" size="small" />
          <a-divider type="vertical" />
          <span class="toolbar-label">缩放</span>
          <a-button :type="canvasZoom === 1 ? 'primary' : 'default'" size="small" @click="setZoom(1)">1x</a-button>
          <a-button :type="canvasZoom === 2 ? 'primary' : 'default'" size="small" @click="setZoom(2)">2x</a-button>
          <a-button :type="canvasZoom === 3 ? 'primary' : 'default'" size="small" @click="setZoom(3)">3x</a-button>
          <a-button :type="canvasZoom === 5 ? 'primary' : 'default'" size="small" @click="setZoom(5)">5x</a-button>
          <a-button :type="canvasZoom === 8 ? 'primary' : 'default'" size="small" @click="setZoom(8)">8x</a-button>
          <a-button :type="canvasZoom === 10 ? 'primary' : 'default'" size="small" @click="setZoom(10)">10x</a-button>
          <a-button size="small" @click="setZoom(0)">适应</a-button>
          <a-divider type="vertical" />
          <span class="toolbar-label">背景</span>
          <!-- 同时只允许一张背景图：有背景时隐藏上传按钮，仅保留透明度 + 清除 -->
          <a-upload
            v-if="!background.fileId"
            :accept="IMAGE_ACCEPT"
            :custom-request="handleBackgroundUpload"
            :show-upload-list="false"
          >
            <a-button size="small">
              <UploadOutlined />
              上传背景图
            </a-button>
          </a-upload>
          <template v-else>
            <a-slider
              v-model:value="background.opacity"
              :max="1"
              :min="0"
              :step="0.05"
              :tooltip="{ formatter: (v) => Math.round(v * 100) + '%' }"
              style="width: 110px"
            />
            <a-button size="small" @click="clearBackground">清除背景</a-button>
          </template>
        </a-space>
        <span class="toolbar-hint">
          {{ paperDisplayW }}×{{ paperDisplayH }}mm | 滚轮{{ selectedIndex === -1 ? '缩放画布' : '缩放元素' }}
        </span>
      </div>

      <!-- ========== 主区域: 画布 + 属性面板 ========== -->
      <div class="designer-main">
        <!-- 左侧画布 -->
        <div class="designer-canvas-col">
          <div ref="canvasOuter" class="canvas-outer" @wheel.prevent="onCanvasWheel">
            <div class="ruler-corner" />
            <div class="ruler-h">
              <span v-for="m in rulerMarksH" :key="'rh' + m.val" :style="{ left: m.pos + 'px' }" class="ruler-mark-h">
                <span v-if="m.major" class="ruler-label-h">{{ m.val / 10 }}</span>
                <span :class="{ major: m.major }" class="ruler-tick-h" />
              </span>
            </div>
            <div class="ruler-v">
              <span v-for="m in rulerMarksV" :key="'rv' + m.val" :style="{ top: m.pos + 'px' }" class="ruler-mark-v">
                <span v-if="m.major" class="ruler-label-v">{{ m.val / 10 }}</span>
                <span :class="{ major: m.major }" class="ruler-tick-v" />
              </span>
            </div>
            <div class="canvas-area" @mousedown="onCanvasMouseDown">
              <div ref="canvasPaper" :style="canvasPaperStyle" class="canvas-paper">
                <!-- 画布背景图：仅设计器展示，不随模板打印；拉伸到画布大小，不拦截鼠标 -->
                <img
                  v-if="backgroundPreviewUrl"
                  :src="backgroundPreviewUrl"
                  :style="{ opacity: background.opacity }"
                  class="canvas-background"
                />
                <template v-if="showGrid">
                  <div
                    v-for="i in gridLinesV"
                    :key="'gv' + i"
                    :style="{
                      position: 'absolute',
                      left: gridToPx(i) + 'px',
                      top: 0,
                      width: '1px',
                      height: '100%',
                      borderLeft: '1px dashed #e8e8e8',
                    }"
                  />
                  <div
                    v-for="i in gridLinesH"
                    :key="'gh' + i"
                    :style="{
                      position: 'absolute',
                      top: gridToPx(i) + 'px',
                      left: 0,
                      width: '100%',
                      height: '1px',
                      borderTop: '1px dashed #e8e8e8',
                    }"
                  />
                </template>
                <!-- 元素渲染 -->
                <div
                  v-for="(el, idx) in elements"
                  :key="el.key"
                  :class="{ selected: idx === selectedIndex }"
                  :style="elementStyle(el)"
                  class="canvas-element"
                  @mousedown.stop="selectElement(idx, $event)"
                >
                  <div v-if="el.elementType === 'BARCODE'" class="barcode-preview">
                    <div :style="{ height: barcodeBarHeightPx(el) + 'px' }" class="barcode-lines">
                      <span
                        v-for="(bar, i) in barcodeBars(el)"
                        :key="i"
                        :style="{
                          width: bar.px + 'px',
                          height: '100%',
                          background: bar.dark ? '#222' : '#fff',
                          display: 'inline-block',
                          flexShrink: 0,
                        }"
                        class="barcode-bar"
                      />
                    </div>
                  </div>
                  <div v-else-if="el.elementType === 'IMAGE'" class="image-preview">
                    <img
                      v-if="elementImageUrl(el)"
                      :src="elementImageUrl(el)"
                      style="width: 100%; height: 100%; object-fit: contain"
                    />
                    <span v-else class="image-placeholder">图片</span>
                  </div>
                  <div
                    v-else
                    :style="{
                      fontSize: ptToCanvasPx(el.fontSize || 12) + 'px',
                      fontWeight: el.bold ? 'bold' : 'normal',
                      lineHeight: (el.lineSpacing || 1.2) + 'em',
                      textAlign: alignCss(el.align),
                    }"
                    class="text-preview"
                  >
                    {{
                      el.elementType === 'FIXED_TEXT'
                        ? el.fixedText || '固定文字'
                        : fieldPreview(el) || el.fieldName || '文本'
                    }}
                  </div>
                  <div v-if="idx === selectedIndex" class="resize-handle br" @mousedown.stop="startResize(idx, $event)" />
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 右侧属性面板 -->
        <div class="designer-props-col">
          <div v-if="selectedIndex !== -1 && elements[selectedIndex]" class="props-panel">
            <a-card :title="'元素属性 - ' + selectedElementLabel" size="small">
              <a-form layout="vertical" size="small">
                <a-form-item label="类型">
                  <a-radio-group
                    v-model:value="elements[selectedIndex].elementType"
                    button-style="solid"
                    size="small"
                    @change="onElementTypeChange(selectedIndex)"
                  >
                    <a-radio-button value="TEXT">文本</a-radio-button>
                    <a-radio-button value="FIXED_TEXT">固定文字</a-radio-button>
                    <a-radio-button value="BARCODE">条码</a-radio-button>
                    <a-radio-button value="IMAGE">图片</a-radio-button>
                  </a-radio-group>
                </a-form-item>

                <a-form-item
                  v-if="elements[selectedIndex].elementType === 'TEXT' || elements[selectedIndex].elementType === 'BARCODE'"
                  label="绑定字段"
                >
                  <a-select
                    v-model:value="elements[selectedIndex].fieldName"
                    :filter-option="filterFieldOption"
                    :options="fieldSelectOptions"
                    placeholder="选择实体字段"
                    show-search
                    size="small"
                  />
                </a-form-item>

                <a-form-item v-if="elements[selectedIndex].elementType === 'FIXED_TEXT'" label="文字内容">
                  <a-textarea
                    v-model:value="elements[selectedIndex].fixedText"
                    :rows="2"
                    placeholder="输入固定显示的文字"
                    size="small"
                  />
                </a-form-item>

                <a-form-item v-if="elements[selectedIndex].elementType === 'IMAGE'" label="图片上传">
                  <a-upload
                    :accept="IMAGE_ACCEPT"
                    :custom-request="handleImageUpload"
                    :max-count="1"
                    :show-upload-list="false"
                  >
                    <a-button size="small">
                      <UploadOutlined />
                      {{ elements[selectedIndex].imageFileId ? '重新上传图片' : '上传图片' }}
                    </a-button>
                  </a-upload>
                  <div v-if="elements[selectedIndex].imageFileId" class="upload-tip">
                    已关联文件 fileId={{ elements[selectedIndex].imageFileId }}
                  </div>
                </a-form-item>

                <a-row :gutter="8">
                  <a-col :span="12">
                    <a-form-item label="X(mm)">
                      <a-input-number v-model:value="elements[selectedIndex].x" :min="0" size="small" style="width: 100%" />
                    </a-form-item>
                  </a-col>
                  <a-col :span="12">
                    <a-form-item label="Y(mm)">
                      <a-input-number v-model:value="elements[selectedIndex].y" :min="0" size="small" style="width: 100%" />
                    </a-form-item>
                  </a-col>
                  <a-col :span="12">
                    <a-form-item label="宽(mm)">
                      <a-input-number v-model:value="elements[selectedIndex].width" :min="1" size="small" style="width: 100%" />
                    </a-form-item>
                  </a-col>
                  <a-col :span="12">
                    <a-form-item label="高(mm)">
                      <a-input-number v-model:value="elements[selectedIndex].height" :min="1" size="small" style="width: 100%" />
                    </a-form-item>
                  </a-col>
                </a-row>

                <template
                  v-if="
                    elements[selectedIndex].elementType !== 'IMAGE' && elements[selectedIndex].elementType !== 'BARCODE'
                  "
                >
                  <a-row :gutter="8">
                    <a-col :span="12">
                      <a-form-item label="字号(pt)">
                        <a-input-number
                          v-model:value="elements[selectedIndex].fontSize"
                          :max="72"
                          :min="6"
                          size="small"
                          style="width: 100%"
                        />
                      </a-form-item>
                    </a-col>
                    <a-col :span="6">
                      <a-form-item label="加粗">
                        <a-switch v-model:checked="elements[selectedIndex].bold" size="small" />
                      </a-form-item>
                    </a-col>
                    <a-col :span="6">
                      <a-form-item label="行距">
                        <a-input-number
                          v-model:value="elements[selectedIndex].lineSpacing"
                          :min="0.5"
                          :step="0.1"
                          size="small"
                          style="width: 100%"
                        />
                      </a-form-item>
                    </a-col>
                  </a-row>
                  <a-form-item label="字体">
                    <a-select v-model:value="elements[selectedIndex].fontName" placeholder="选择字体" size="small">
                      <a-select-option v-for="f in fontList" :key="f" :value="f">{{ f }}</a-select-option>
                    </a-select>
                  </a-form-item>
                </template>

                <a-form-item
                  v-if="
                    elements[selectedIndex].elementType === 'TEXT' || elements[selectedIndex].elementType === 'FIXED_TEXT'
                  "
                  label="对齐"
                >
                  <a-radio-group v-model:value="elements[selectedIndex].align" button-style="solid" size="small">
                    <a-radio-button value="LEFT">左</a-radio-button>
                    <a-radio-button value="CENTER">中</a-radio-button>
                    <a-radio-button value="RIGHT">右</a-radio-button>
                  </a-radio-group>
                </a-form-item>

                <template v-if="elements[selectedIndex].elementType === 'BARCODE'">
                  <a-form-item label="条码格式">
                    <a-select v-model:value="elements[selectedIndex].barcodeFormat" size="small">
                      <a-select-option value="CODE_128">CODE128</a-select-option>
                      <a-select-option value="CODE_39">CODE39</a-select-option>
                      <a-select-option value="EAN_13">EAN13</a-select-option>
                    </a-select>
                  </a-form-item>
                  <div class="props-tip">
                    条码高度自适应元素高度（不显示文字）；宽度即条码可见宽度（静区已计入），所见即打印。
                  </div>
                </template>

                <a-form-item label="旋转角度">
                  <a-select v-model:value="elements[selectedIndex].rotation" size="small" style="width: 100%">
                    <a-select-option :value="0">0°</a-select-option>
                    <a-select-option :value="90">90°</a-select-option>
                    <a-select-option :value="180">180°</a-select-option>
                    <a-select-option :value="270">270°</a-select-option>
                  </a-select>
                </a-form-item>
              </a-form>
            </a-card>
            <a-button danger size="small" style="margin-top: 6px" type="link" @click="removeElement(selectedIndex)">
              <DeleteOutlined />
              删除此元素
            </a-button>
          </div>
          <div v-else class="props-empty">
            <a-empty description="点击画布中的元素进行编辑" />
          </div>
        </div>
      </div>
    </div>
  </a-modal>
</template>

<script setup>
import { computed, reactive, ref } from 'vue';
import { message } from 'ant-design-vue';
import { DeleteOutlined, PlusOutlined, UploadOutlined } from '@ant-design/icons-vue';
import { fileViewUrl, labelApi, resolveFileUrl } from '@/api/label';

const IMAGE_ACCEPT = '.jpg,.jpeg,.png,.gif';
const MAX_IMAGE_MB = 5;

const emit = defineEmits(['saved']);

const formDefault = {
  id: undefined,
  templateId: '',
  name: '',
  description: '',
  paperOrientation: 'PORTRAIT',
  paperWidth: 100,
  paperHeight: 150,
  paperUnit: 'mm',
  rootEntityClass: '',
  dataSource: '',
  enabled: true,
  templateConfig: '',
};
const form = reactive({ ...formDefault });
const elements = ref([]);
const visible = ref(false);
const saving = ref(false);
const selectedIndex = ref(-1);
let elementKey = 0;

// ====== 画布缩放 ======
const canvasScale = ref(3);
const canvasZoom = ref(3);
const canvasPaper = ref(null);
const canvasOuter = ref(null);
const showGrid = ref(true);

// ====== 画布背景图（仅设计器展示，不随模板打印） ======
const background = reactive({ fileId: '', fileKey: '', opacity: 1, imageUrl: '' });
const backgroundPreviewUrl = computed(() =>
  background.fileId ? fileViewUrl(background.fileId) : resolveFileUrl(background.imageUrl)
);

function resetBackground() {
  Object.assign(background, { fileId: '', fileKey: '', opacity: 1, imageUrl: '' });
}

function clearBackground() {
  resetBackground();
}

function setZoom(level) {
  if (level === 0) {
    const w = form.paperOrientation === 'LANDSCAPE' ? form.paperHeight : form.paperWidth;
    canvasScale.value = Math.max(1, Math.floor(500 / Math.max(Number(w) || 10, 10)));
  } else {
    canvasScale.value = level;
  }
  canvasZoom.value = canvasScale.value;
}

const paperDisplayW = computed(() => {
  const w = form.paperOrientation === 'LANDSCAPE' ? form.paperHeight : form.paperWidth;
  return Number(w) || 10;
});
const paperDisplayH = computed(() => {
  const h = form.paperOrientation === 'LANDSCAPE' ? form.paperWidth : form.paperHeight;
  return Number(h) || 10;
});

const canvasPaperStyle = computed(() => {
  const w = Math.max(paperDisplayW.value, 10);
  const h = Math.max(paperDisplayH.value, 10);
  return {
    width: w * canvasScale.value + 'px',
    height: h * canvasScale.value + 'px',
    position: 'relative',
    background: '#fff',
    border: '1px solid #b0b0b0',
    borderRadius: '2px',
    overflow: 'hidden',
  };
});

// ====== 标尺 ======
const rulerMarksH = computed(() => {
  const w = Math.max(paperDisplayW.value, 10);
  const totalMm = Math.ceil(w / 10) * 10;
  const marks = [];
  for (let mm = 0; mm <= totalMm; mm++) {
    marks.push({ val: mm, pos: mm * canvasScale.value, major: mm % 10 === 0 });
  }
  return marks;
});
const rulerMarksV = computed(() => {
  const h = Math.max(paperDisplayH.value, 10);
  const totalMm = Math.ceil(h / 10) * 10;
  const marks = [];
  for (let mm = 0; mm <= totalMm; mm++) {
    marks.push({ val: mm, pos: mm * canvasScale.value, major: mm % 10 === 0 });
  }
  return marks;
});
// ====== 网格线 ======
const gridLinesV = computed(() => {
  const w = Math.max(paperDisplayW.value, 10);
  const lines = [];
  for (let mm = 10; mm < w; mm += 10) lines.push(mm);
  return lines;
});
const gridLinesH = computed(() => {
  const h = Math.max(paperDisplayH.value, 10);
  const lines = [];
  for (let mm = 10; mm < h; mm += 10) lines.push(mm);
  return lines;
});

function gridToPx(mm) {
  return mm * canvasScale.value;
}

// ====== 选中元素标签文本 ======
const selectedElementLabel = computed(() => {
  if (selectedIndex.value === -1) return '';
  const el = elements.value[selectedIndex.value];
  if (!el) return '';
  if (el.elementType === 'IMAGE') return '图片';
  if (el.elementType === 'FIXED_TEXT') return el.fixedText ? '固定文字: ' + el.fixedText.slice(0, 10) : '固定文字';
  return el.fieldName || '未命名';
});

// ====== 元素样式 ======
function elementStyle(el) {
  const x = (el.x || 0) * canvasScale.value;
  const y = (el.y || 0) * canvasScale.value;
  const w = Math.max((el.width || 10) * canvasScale.value, 30);
  const h = Math.max((el.height || 8) * canvasScale.value, 20);
  const rot = el.rotation || 0;
  return {
    position: 'absolute',
    left: x + 'px',
    top: y + 'px',
    width: w + 'px',
    height: h + 'px',
    cursor: 'move',
    overflow: 'hidden',
    border: '1px dashed #1890ff',
    background: 'rgba(24,144,255,0.04)',
    borderRadius: '2px',
    transform: rot ? `rotate(${rot}deg)` : '',
  };
}

/**
 * 计算旋转后元素 (x,y) 的合法范围。
 * CSS transform: rotate() 围绕元素中心旋转，90°/270° 时视觉位置会偏移。
 */
function rotationBounds(el) {
  const w = el.width || 10;
  const h = el.height || 8;
  const rot = el.rotation || 0;
  const pw = paperDisplayW.value;
  const ph = paperDisplayH.value;
  if (rot % 180 === 0) {
    return { minX: 0, maxX: Math.max(0, pw - w), minY: 0, maxY: Math.max(0, ph - h) };
  }
  // 90°/270°: 视觉偏移 offset = (w - h) / 2
  const offset = (w - h) / 2;
  return {
    minX: -offset,
    maxX: pw - (w + h) / 2,
    minY: offset,
    maxY: ph - (w + h) / 2,
  };
}

function ptToCanvasPx(pt) {
  return Math.round((pt * canvasScale.value * 25.4) / 72);
}

/**
 * 条码预览：内容优先用字段示例值；条纹铺满元素宽度（静区已透过"宽=条码宽"的换算藏起），所见即打印。
 */
function barcodeBars(el) {
  const text = (fieldPreview(el) || el.fieldName || 'BARCODE').toUpperCase();
  const pxW = Math.max((el.width || 10) * canvasScale.value, 30);
  const bars = [];
  // 起始符: 211232 (bar, space, bar, space, bar, space)
  bars.push(...[2, 1, 1, 2, 3, 2].map((w, i) => ({ w, dark: i % 2 === 0 })));
  // 每个字符编码为 6 个条纹 (3条 + 3空), 共 11 模块
  for (let ci = 0; ci < text.length; ci++) {
    const code = text.charCodeAt(ci);
    const widths = [];
    let sum = 0;
    for (let j = 0; j < 5; j++) {
      const w = ((code >> (j * 2)) & 3) + 1;
      widths.push(w);
      sum += w;
    }
    widths.push(11 - sum);
    for (let j = 0; j < 6; j++) {
      bars.push({ w: widths[j], dark: j % 2 === 0 });
    }
  }
  // 终止符: 2331112 (bar, space, bar, space, bar, space, bar)
  bars.push(...[2, 3, 3, 1, 1, 1, 2].map((w, i) => ({ w, dark: i % 2 === 0 })));
  const totalUnits = bars.reduce((s, b) => s + b.w, 0);
  const pxPerUnit = pxW / totalUnits;
  return bars.map((b) => ({
    ...b,
    px: Math.max(1, Math.round(b.w * pxPerUnit)),
  }));
}

/**
 * 条码预览条高（px）：与引擎一致 —— 优先 barcodeHeight，未设则铺满元素高度，并夹取到盒内。
 */
function barcodeBarHeightPx(el) {
  const elHpx = Math.max((el.height || 8) * canvasScale.value, 20);
  const barPx = el.barcodeHeight ? el.barcodeHeight * canvasScale.value : elHpx;
  return Math.max(1, Math.min(barPx, elHpx));
}

/** 文本对齐方式转 CSS text-align */
function alignCss(align) {
  if (align === 'CENTER') return 'center';
  if (align === 'RIGHT') return 'right';
  return 'left';
}

// ====== 数据源 / 字段 / 字体 ======
const allDataSources = ref([]);
const fieldOptions = ref([]);
const fontList = ref([]);

const dataSourceOptions = computed(() =>
  allDataSources.value.map((ds) => ({
    value: ds.beanName + '.' + ds.methodName,
    label: `${ds.dtoSimpleName}（${ds.beanName}.${ds.methodName}）`,
  }))
);

const fieldSelectOptions = computed(() =>
  fieldOptions.value.map((f) => ({
    value: f.fieldName,
    label: `${f.alias}（${f.fieldName}）`,
  }))
);

function filterDataSource(input, option) {
  return (option.label || '').toLowerCase().includes((input || '').toLowerCase());
}

function filterFieldOption(input, option) {
  return `${option.label || ''} ${option.value || ''}`.toLowerCase().includes((input || '').toLowerCase());
}

const fieldMetaMap = computed(() => {
  const m = {};
  for (const f of fieldOptions.value) {
    m[f.fieldName] = f;
  }
  return m;
});

function fieldMeta(el) {
  return (el && fieldMetaMap.value[el.fieldName]) || {};
}

/** 文本/条码预览优先用字段示例值 */
function fieldPreview(el) {
  return fieldMeta(el).previewValue || '';
}

/**
 * 条码宽度换算用的模块数 L：
 *  - CODE128：取字段示例值的真实模块数（后端用与印刷引擎相同的 ZXing 算出）；
 *  - 其余一维格式：引擎用固定宽 500 的 BitMatrix，静区占比 ≈ 0（近似取 500）。
 * 返回 0 表示不可换算（跳过归一化，保持原宽）。
 */
function barcodeL(el) {
  if (!el || el.elementType !== 'BARCODE') return 0;
  const fmt = el.barcodeFormat || 'CODE_128';
  if (fmt !== 'CODE_128') return 500;
  const modules = Number(fieldMeta(el).barcodeModules);
  return modules > 0 ? modules : 0;
}

function round1(n) {
  return Math.round(n * 10) / 10;
}

/**
 * 条码宽度可逆换算（让"宽"字段=条码可见宽度、无白边、显示=打印）：
 * 保存时把可见宽度放大成"含静区盒宽"存储；读取时再正算回可见宽度。
 */
function deflateBarcodeWidth(el) {
  const L = barcodeL(el);
  if (!L) return;
  el.width = round1(((el.width || 0) * L) / (L + 20));
}

function inflatedBarcodeWidth(el) {
  const L = barcodeL(el);
  if (!L) return el.width;
  return round1(((el.width || 0) * (L + 20)) / L);
}

async function loadDataSources() {
  try {
    const data = await labelApi.getDataSources();
    allDataSources.value = data || [];
  } catch (e) {
    allDataSources.value = [];
  }
}

async function loadFonts() {
  try {
    const data = await labelApi.getFontList();
    fontList.value = data || [];
  } catch (e) {
    fontList.value = [];
  }
}

async function onDataSourceChange(methodRef) {
  if (!methodRef) {
    fieldOptions.value = [];
    form.rootEntityClass = '';
    return;
  }
  const ds = allDataSources.value.find((i) => i.beanName + '.' + i.methodName === methodRef);
  if (!ds) {
    fieldOptions.value = [];
    return;
  }
  form.rootEntityClass = ds.dtoClassName || '';
  try {
    const data = await labelApi.getDataSourceFields(ds.beanName, ds.methodName);
    fieldOptions.value = data || [];
  } catch (e) {
    fieldOptions.value = [];
    message.error(e.message || '加载数据源字段失败');
  }
}

// ====== 图片上传 ======
function validateImage(file) {
  const name = (file && file.name ? file.name : '').toLowerCase();
  if (!/\.(jpe?g|png|gif)$/.test(name)) {
    throw new Error('仅支持 jpg / jpeg / png / gif 图片');
  }
  if (file.size > MAX_IMAGE_MB * 1024 * 1024) {
    throw new Error(`单张图片不能超过 ${MAX_IMAGE_MB}MB`);
  }
}

async function handleBackgroundUpload(options) {
  try {
    validateImage(options.file);
    const data = await labelApi.uploadImage(options.file, 6);
    background.fileId = data.fileId != null ? String(data.fileId) : '';
    background.fileKey = data.fileKey || '';
    background.imageUrl = data.fileUrl || '';
    background.opacity = background.opacity || 1;
    message.success('背景图上传成功');
    options.onSuccess && options.onSuccess(data);
  } catch (e) {
    message.error(e.message || '背景图上传失败');
    options.onError && options.onError(e);
  }
}

async function handleImageUpload(options) {
  const idx = selectedIndex.value;
  if (idx < 0 || !elements.value[idx]) {
    message.warning('请先选中图片元素');
    options.onError && options.onError(new Error('请先选中图片元素'));
    return;
  }
  try {
    validateImage(options.file);
    const data = await labelApi.uploadImage(options.file, 6);
    const el = elements.value[idx];
    if (!el) return;
    el.fileKey = data.fileKey || '';
    // imageFileId 存 t_file 主键 id，打印时后端凭 id 查表并校验面单文件夹类型
    el.imageFileId = data.fileId != null ? String(data.fileId) : '';
    el.imageUrl = data.fileUrl || fileViewUrl(el.imageFileId);
    message.success('图片上传成功');
    options.onSuccess && options.onSuccess(data);
  } catch (e) {
    message.error(e.message || '图片上传失败');
    options.onError && options.onError(e);
  }
}

function elementImageUrl(el) {
  if (!el) return '';
  if (el.imageFileId) {
    return fileViewUrl(el.imageFileId);
  }
  return resolveFileUrl(el.imageUrl || '');
}

// ====== 元素操作 ======
function addElement() {
  const el = {
    key: `${++elementKey}`,
    elementType: 'TEXT',
    fieldName: '',
    fixedText: '',
    x: 5,
    y: 5,
    width: 40,
    height: 10,
    fontSize: 12,
    fontName: fontList.value[0] || '',
    bold: false,
    lineSpacing: 1.2,
    align: 'LEFT',
    barcodeFormat: 'CODE_128',
    imageFileId: '',
    imageUrl: '',
    fileKey: '',
    rotation: 0,
  };
  elements.value.push(el);
  selectedIndex.value = elements.value.length - 1;
}

function removeElement(idx) {
  if (idx < 0 || idx >= elements.value.length) return;
  elements.value.splice(idx, 1);
  selectedIndex.value = -1;
}

function selectElement(idx, event) {
  selectedIndex.value = idx;
  if (event && event.target) startDrag(idx, event);
}

function onElementTypeChange(idx) {
  const el = elements.value[idx];
  if (!el) return;
  // 条码高度自适应元素高度，不再单独设置 barcodeHeight
  if (el.elementType !== 'IMAGE' && !el.fontSize) el.fontSize = 12;
}

// ====== 拖拽移动 ======
let draggingIdx = -1;
let dragStartX = 0;
let dragStartY = 0;
let dragOrigX = 0;
let dragOrigY = 0;

function startDrag(idx, event) {
  if (idx < 0) return;
  draggingIdx = idx;
  dragStartX = event.clientX;
  dragStartY = event.clientY;
  dragOrigX = elements.value[idx].x || 0;
  dragOrigY = elements.value[idx].y || 0;
  document.addEventListener('mousemove', onDragMove);
  document.addEventListener('mouseup', onDragEnd);
  event.preventDefault();
}

function onDragMove(event) {
  if (draggingIdx < 0) return;
  const dx = (event.clientX - dragStartX) / canvasScale.value;
  const dy = (event.clientY - dragStartY) / canvasScale.value;
  const el = elements.value[draggingIdx];
  if (!el) return;
  const b = rotationBounds(el);
  el.x = Math.round(Math.min(b.maxX, Math.max(b.minX, dragOrigX + dx)) * 10) / 10;
  el.y = Math.round(Math.min(b.maxY, Math.max(b.minY, dragOrigY + dy)) * 10) / 10;
}

function onDragEnd() {
  draggingIdx = -1;
  document.removeEventListener('mousemove', onDragMove);
  document.removeEventListener('mouseup', onDragEnd);
}

// ====== 缩放手柄 ======
let resizingIdx = -1;
let resizeStartX = 0;
let resizeStartY = 0;
let resizeOrigW = 0;
let resizeOrigH = 0;

function startResize(idx, event) {
  resizingIdx = idx;
  resizeStartX = event.clientX;
  resizeStartY = event.clientY;
  resizeOrigW = elements.value[idx].width || 10;
  resizeOrigH = elements.value[idx].height || 8;
  document.addEventListener('mousemove', onResizeMove);
  document.addEventListener('mouseup', onResizeEnd);
  event.preventDefault();
  event.stopPropagation();
}

function onResizeMove(event) {
  if (resizingIdx < 0) return;
  const el = elements.value[resizingIdx];
  if (!el) return;
  const dw = (event.clientX - resizeStartX) / canvasScale.value;
  const dh = (event.clientY - resizeStartY) / canvasScale.value;
  const rot = el.rotation || 0;
  let newW = Math.max(5, resizeOrigW + dw);
  let newH = Math.max(3, resizeOrigH + dh);
  if (rot % 180 !== 0) {
    // 90°/270°: width 是视觉高度，height 是视觉宽度
    newW = Math.min(newW, 2 * (paperDisplayH.value - el.y) - resizeOrigH);
    newH = Math.min(newH, 2 * (paperDisplayW.value - el.x) - resizeOrigW);
    newW = Math.max(5, newW);
    newH = Math.max(3, newH);
  } else {
    newW = Math.min(newW, paperDisplayW.value - (el.x || 0));
    newH = Math.min(newH, paperDisplayH.value - (el.y || 0));
  }
  el.width = Math.round(newW * 10) / 10;
  el.height = Math.round(newH * 10) / 10;
}

function onResizeEnd() {
  resizingIdx = -1;
  document.removeEventListener('mousemove', onResizeMove);
  document.removeEventListener('mouseup', onResizeEnd);
}

// ====== 滚轮缩放 ======
function onCanvasWheel(event) {
  const delta = event.deltaY > 0 ? -1 : 1;
  if (selectedIndex.value === -1) {
    canvasScale.value = Math.max(1, Math.min(10, canvasScale.value + delta));
    canvasZoom.value = canvasScale.value;
  } else {
    const el = elements.value[selectedIndex.value];
    if (!el) return;
    const scaleFactor = delta > 0 ? 1.08 : 0.926;
    const rot = el.rotation || 0;
    const curW = el.width || 10;
    const curH = el.height || 8;
    let newW = Math.max(5, curW * scaleFactor);
    let newH = Math.max(3, curH * scaleFactor);
    if (rot % 180 !== 0) {
      newW = Math.min(newW, 2 * (paperDisplayH.value - el.y) - curH);
      newH = Math.min(newH, 2 * (paperDisplayW.value - el.x) - curW);
      newW = Math.max(5, newW);
      newH = Math.max(3, newH);
    } else {
      newW = Math.min(newW, paperDisplayW.value - (el.x || 0));
      newH = Math.min(newH, paperDisplayH.value - (el.y || 0));
    }
    el.width = Math.round(newW * 10) / 10;
    el.height = Math.round(newH * 10) / 10;
  }
}

function onCanvasMouseDown() {
  selectedIndex.value = -1;
}

// ====== 弹窗生命周期 ======
function resetForm() {
  Object.assign(form, formDefault);
  elements.value = [];
  selectedIndex.value = -1;
  elementKey = 0;
  showGrid.value = true;
  resetBackground();
  fieldOptions.value = [];
  canvasScale.value = 3;
  canvasZoom.value = 3;
}

async function showModal(row) {
  resetForm();
  await Promise.all([loadDataSources(), loadFonts()]);
  if (row && row.id) {
    let data = row;
    try {
      data = await labelApi.getTemplateDetail(row.id);
    } catch (e) {
      message.error(e.message || '加载模板详情失败');
      return;
    }
    Object.assign(form, {
      id: data.id,
      templateId: data.templateId,
      name: data.name,
      description: data.description || '',
      paperOrientation: data.paperOrientation || 'PORTRAIT',
      paperWidth: data.paperWidth != null ? Number(data.paperWidth) : 100,
      paperHeight: data.paperHeight != null ? Number(data.paperHeight) : 150,
      paperUnit: data.paperUnit || 'mm',
      rootEntityClass: data.rootEntityClass || '',
      dataSource: data.dataSource || '',
      enabled: data.enabled !== false,
      templateConfig: data.templateConfig || '',
    });
    if (data.templateConfig) {
      try {
        const parsed = JSON.parse(data.templateConfig);
        elements.value = Array.isArray(parsed) ? parsed.map((e) => ({ ...e, key: `${++elementKey}` })) : [];
      } catch (e) {
        elements.value = [];
      }
    }
    if (data.backgroundConfig) {
      try {
        const bg = JSON.parse(data.backgroundConfig);
        Object.assign(background, {
          fileId: bg.fileId != null ? String(bg.fileId) : '',
          fileKey: bg.fileKey || '',
          opacity: bg.opacity != null ? bg.opacity : 1,
          imageUrl: '',
        });
      } catch (e) {
        resetBackground();
      }
    }
    if (data.dataSource) await onDataSourceChange(data.dataSource);
    // 条码宽度正算：把存储的"含静区盒宽"换算成设计器展示的"条码可见宽"
    elements.value.forEach(deflateBarcodeWidth);
  }
  visible.value = true;
}

function onClose() {
  visible.value = false;
  resetForm();
}

function onSubmit() {
  if (!form.templateId || !form.templateId.trim()) {
    message.error('请填写模板标识');
    return;
  }
  if (!form.name || !form.name.trim()) {
    message.error('请填写模板名称');
    return;
  }
  if (!form.paperWidth || !form.paperHeight) {
    message.error('请填写纸张宽高');
    return;
  }
  const serializedElements = elements.value.map((e) => ({
    elementType: e.elementType,
    fieldName: e.fieldName,
    x: e.x,
    y: e.y,
    width: e.elementType === 'BARCODE' ? inflatedBarcodeWidth(e) : e.width,
    height: e.height,
    fontSize: e.fontSize,
    fontName: e.fontName,
    bold: e.bold,
    lineSpacing: e.lineSpacing,
    align: e.align,
    barcodeFormat: e.barcodeFormat,
    barcodeHeight: e.barcodeHeight,
    textAboveBarcode: e.textAboveBarcode,
    imageFileId: e.imageFileId,
    fileKey: e.fileKey,
    fixedText: e.fixedText,
    rotation: e.rotation || 0,
  }));
  // templateConfig 始终保持纯数组（打印元素）；背景图是独立字段 backgroundConfig，仅设计器展示。
  const payload = {
    ...form,
    paperWidth: Number(form.paperWidth),
    paperHeight: Number(form.paperHeight),
    templateConfig: JSON.stringify(serializedElements),
    backgroundConfig: background.fileId
      ? JSON.stringify({ fileId: background.fileId, fileKey: background.fileKey, opacity: background.opacity })
      : '',
  };

  saving.value = true;
  const promise = form.id ? labelApi.updateTemplate(payload) : labelApi.addTemplate(payload);
  promise
    .then(() => {
      message.success(form.id ? '修改成功' : '添加成功');
      emit('saved');
      onClose();
    })
    .catch((err) => message.error(err.message || '保存失败'))
    .finally(() => {
      saving.value = false;
    });
}

defineExpose({ showModal });
</script>

<style lang="less" scoped>
.designer-root {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 150px);
  gap: 8px;
}

.designer-topbar {
  flex-shrink: 0;
  padding: 8px 10px;
  background: #fafafa;
  border: 1px solid #e8e8e8;
  border-radius: 6px;

  .field-label {
    margin-bottom: 2px;
    color: #666;
    font-size: 11px;
    line-height: 1.4;
  }
}

.designer-toolbar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 0;

  .toolbar-label {
    color: #666;
    font-size: 12px;
  }

  .toolbar-hint {
    margin-left: auto;
    color: #94a3b8;
    font-size: 11px;
    white-space: nowrap;
  }
}

.designer-main {
  flex: 1;
  min-height: 0;
  display: flex;
  gap: 10px;
}

.designer-canvas-col {
  flex: 1;
  min-width: 0;
  display: flex;
}

.designer-props-col {
  width: 280px;
  flex-shrink: 0;
  overflow-y: auto;

  .props-empty {
    margin-top: 60px;
  }

  .upload-tip {
    margin-top: 6px;
    color: #16a34a;
    font-size: 11px;
    line-height: 1.4;
    word-break: break-all;
  }
}

.canvas-outer {
  flex: 1;
  display: grid;
  grid-template-columns: 22px 1fr;
  grid-template-rows: 22px 1fr;
  overflow: auto;
  position: relative;
  background: #f5f5f5;
  border: 1px solid #d9d9d9;
  border-radius: 6px;
  user-select: none;
}

.ruler-corner {
  background: #f0f0f0;
  border-right: 1px solid #d9d9d9;
  border-bottom: 1px solid #d9d9d9;
}

.ruler-h {
  position: relative;
  overflow: hidden;
  background: #fafafa;
  border-bottom: 1px solid #d9d9d9;

  .ruler-mark-h {
    position: absolute;
    bottom: 0;

    .ruler-tick-h {
      display: block;
      width: 1px;
      height: 10px;
      background: #aaa;

      &.major {
        height: 16px;
        background: #666;
      }
    }

    .ruler-label-h {
      position: absolute;
      bottom: 20px;
      color: #333;
      font-size: 12px;
      font-weight: 600;
      white-space: nowrap;
      transform: translateX(-50%);
    }
  }
}

.ruler-v {
  position: relative;
  overflow: hidden;
  background: #fafafa;
  border-right: 1px solid #d9d9d9;

  .ruler-mark-v {
    position: absolute;
    right: 0;

    .ruler-tick-v {
      display: block;
      width: 10px;
      height: 1px;
      background: #aaa;

      &.major {
        width: 16px;
        background: #666;
      }
    }

    .ruler-label-v {
      position: absolute;
      right: 20px;
      color: #333;
      font-size: 12px;
      font-weight: 600;
      white-space: nowrap;
      transform: translateY(-50%);
    }
  }
}

.canvas-area {
  display: flex;
  align-items: flex-start;
  justify-content: flex-start;
  padding: 8px;
}

.canvas-background {
  position: absolute;
  left: 0;
  top: 0;
  width: 100%;
  height: 100%;
  object-fit: fill;
  pointer-events: none;
}

.canvas-element {
  transition: box-shadow 0.15s;

  &:hover {
    box-shadow: 0 0 4px rgba(24, 144, 255, 0.4);
  }

  &.selected {
    border-color: #1890ff !important;
    background: rgba(24, 144, 255, 0.08) !important;
    box-shadow: 0 0 6px rgba(24, 144, 255, 0.5);
  }

  .text-preview {
    overflow: hidden;
    color: #333;
    white-space: pre-wrap;
    word-break: break-all;
  }

  .barcode-preview {
    width: 100%;
    height: 100%;
  }

  .barcode-lines {
    display: flex;
    align-items: stretch;
    width: 100%;
    height: 100%;
    overflow: hidden;
  }

  .barcode-bar {
    flex-shrink: 0;
  }

  .image-preview {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 100%;
    height: 100%;
  }

  .image-placeholder {
    color: #bbb;
    font-size: 10px;
  }

  .resize-handle {
    position: absolute;
    width: 10px;
    height: 10px;
    background: #1890ff;
    border-radius: 50%;

    &.br {
      right: -5px;
      bottom: -5px;
      cursor: nwse-resize;
    }
  }
}

.props-panel {
  .props-tip {
    margin: -4px 0 8px;
    color: #999;
    font-size: 12px;
    line-height: 1.4;
  }
}
</style>
