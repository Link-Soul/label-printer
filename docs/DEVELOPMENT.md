# 开发与扩展指南

本文面向需要二次开发、接入业务数据源或扩展模板能力的开发者。
只想先跑起来看效果请回到 [README](../README.md)；接口清单见 [API 文档](API.md)。

---

## 1. 模块结构

后端核心代码位于 `backend/src/main/java/com/labelprint/`：

| 包 | 职责 |
| --- | --- |
| `label/annotation` | `@LabelData`（DTO 标记）、`@LabelDataSource`（数据源方法标记）、`@LabelFieldDesc`（字段别名/排序/预览值） |
| `label/controller` | `LabelController`：模板管理、数据源发现、字体列表、PDF 生成接口 |
| `label/service/LabelTemplateService` | 模板 CRUD、模板 JSON 富化（图片预览 URL）、`@LabelDataSource` 扫描与字段推导 |
| `label/service/LabelPrintService` | 打印编排：读模板 → 解析数据源 → 调用 PDF 引擎 → 写响应 |
| `label/service/LabelPdfEngine` | PDF 引擎：PDFBox 底层内容流逐页绘制文本、条码、图片 |
| `label/domain` | DTO / Entity / Form / VO / Enum |
| `file` | 图片上传、元数据、预览（本地磁盘 + `t_file`） |
| `demo` | 内置演示数据源（订单 `1001`~`1006`） |
| `config` | 配置属性、跨域、分页插件、Jackson、默认模板初始化 |

前端核心代码位于 `frontend/src/`：

| 路径 | 职责 |
| --- | --- |
| `views/label-template/index.vue` | 模板列表页（搜索、分页、启停、删除、批量删除） |
| `views/label-template/components/LabelTemplateFormModal.vue` | 全屏可视化设计器（本项目的核心交互） |
| `views/label-template/components/LabelTemplateDetailModal.vue` | 模板详情弹窗 |
| `views/label-print/index.vue` | 批量打印页 |
| `api/label.js` | 面单相关接口封装与文件 URL 工具 |
| `api/request.js` | Axios 实例、统一响应处理、Blob 错误解析 |
| `utils/download.js` | PDF 下载（解析 `Content-Disposition` 文件名） |

---

## 2. 核心打印流程

```text
POST /api/label/print/generate/{templateId}  Body: ["1001","1002", ...]
        │
        ▼
LabelPrintService.print()
        │  1) 按业务 templateId 查启用且未删除的模板
        │  2) 校验批量上限 app.max-print-size（默认 1000）
        │  3) 解析模板 dataSource = "beanName.methodName"
        │  4) 反射调用带 @LabelDataSource 的 public 方法（入参 List<String>）
        │  5) 将返回的 List<DTO> 字段转成 Map<字段名, 字符串值>
        ▼
LabelPdfEngine.generateBatch(template, dataList)
        │  1) 按 paperWidth/paperHeight/paperUnit 计算纸张（横版交换宽高）
        │  2) 一个 PDDocument 内循环绘制每一页
        │  3) 字体/图片在文档内缓存复用
        │  4) 条码通过 ZXing 编码后用矩形矢量绘制
        ▼
application/pdf 字节流 → HttpServletResponse（带 Content-Disposition）
```

---

## 3. 接入自己的数据源

### 3.1 三步完成

```java
// 1. 定义面单数据对象
@Data
@LabelData("订单面单数据")
public class OrderLabelDTO {

    @LabelFieldDesc(value = "订单号", order = 1, previewValue = "ORD20260001")
    private String orderNo;

    @LabelFieldDesc(value = "收件人", order = 2, previewValue = "张三")
    private String receiverName;

    @LabelFieldDesc(value = "收件地址", order = 3, previewValue = "浙江省杭州市西湖区文三路 100 号")
    private String receiverAddress;

    // ... 其他字段
}

// 2. 编写数据源方法（必须是 Spring Bean 中的 public 方法）
@Service("orderLabelDataService")
public class OrderLabelDataService {

    @LabelDataSource("订单数据")
    public List<OrderLabelDTO> listByIds(List<String> ids) {
        // 这里换成自己的数据库查询 / 远程接口调用
        return orderMapper.selectBatchIds(ids);
    }
}
```

3. 重启后端，在设计器「数据源」下拉中选择 `orderLabelDataService.listByIds`，字段下拉会自动出现 `@LabelFieldDesc` 声明的字段。

### 3.2 契约与安全边界

- 方法必须是 `public`；
- 有且仅有一个参数，类型为 `List`（实际传入 `List<String>`）；
- 返回类型必须是 `List<T>`，且 `T` 标注了 `@LabelData`；
- 方法必须标注 `@LabelDataSource`；
- 打印时只允许反射调用同时满足以上条件的方法；
- 扫描包前缀由 `app.scan-package` 控制，默认 `com.labelprint`，改成自己的包名即可；
- 数据对象会被 `Field.setAccessible(true)` 读取字段（含父类字段，跳过 static / synthetic 字段），所以不需要为 DTO 提供 getter。

### 3.3 字段元信息说明

| `@LabelFieldDesc` 属性 | 作用 |
| --- | --- |
| `value` | 字段在页面上下拉中显示的中文别名 |
| `order` | 排序（当前返回列表按字段声明顺序输出，可按需扩展按 order 排序） |
| `previewValue` | 设计器文本/条码的预览示例值；同时用于计算 CODE128 模块数（非 ASCII 字符会返回 0，设计器跳过条码宽度换算） |

### 3.4 数据源发现结果结构

`GET /api/label/datasource/list` 每一项：

```json
{
  "beanName": "orderLabelDataService",
  "methodName": "listByIds",
  "dtoClassName": "com.labelprint.demo.OrderLabelDTO",
  "dtoSimpleName": "OrderLabelDTO",
  "description": "演示订单数据（内置订单号 1001-1006）"
}
```

`GET /api/label/datasource/fields?beanName=...&methodName=...` 每一项：

```json
{
  "fieldName": "orderNo",
  "alias": "订单号",
  "description": "订单号",
  "order": "1",
  "previewValue": "ORD20260001",
  "barcodeModules": "123"
}
```

---

## 4. 模板元素 JSON（`templateConfig`）

模板的元素列表以 JSON 数组存储在 `t_label_template.template_config` 中。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `elementType` | string | `TEXT` 动态文本 / `FIXED_TEXT` 固定文字 / `BARCODE` 条码 / `IMAGE` 图片 |
| `fieldName` | string | 绑定字段名（`TEXT` / `BARCODE` 使用） |
| `fixedText` | string | 固定文字内容（`FIXED_TEXT` 使用） |
| `x` / `y` | number | 元素左上角坐标（mm，原点为纸张左上角） |
| `width` / `height` | number | 元素宽高（mm） |
| `fontSize` | number | 字号（pt） |
| `fontName` | string | 字体枚举名称，如 `思源黑体（简体）` |
| `bold` | boolean | 是否加粗（优先加粗版字体，无则回退常规版） |
| `lineSpacing` | number | 行距倍率，默认 1.2 |
| `align` | string | `LEFT` / `CENTER` / `RIGHT` |
| `rotation` | number | 旋转角度 0 / 90 / 180 / 270 |
| `barcodeFormat` | string | `CODE_128` / `CODE_39` / `EAN_13` |
| `barcodeHeight` | number | 条码高度（mm），不设置则铺满元素高度 |
| `textAboveBarcode` | boolean | 兼容字段，当前引擎不在条码上方绘制文字 |
| `imageFileId` | string | 图片对应的 `t_file` 主键 ID（打印时按此读取） |
| `fileKey` | string | 上传返回的存储 Key（兼容字段） |
| `imageUrl` | string | 仅查询时后端回填的预览地址，**不写入存储** |

说明：

- 背景图配置独立存放在 `backgroundConfig` 字段，格式 `{"fileId":"...","fileKey":"...","opacity":0.5}`，仅设计器展示，不参与 PDF 绘制；
- 设计器保存条码元素时会把展示的“可见宽度”放大成包含左右各 10 模块静区的盒宽存储，读取时再还原为可见宽度展示（`deflateBarcodeWidth` / `inflatedBarcodeWidth`），保证**设计器看到的效果与 PDF 一致**；
- 字体文件位于 `backend/src/main/resources/fonts/`，字体枚举见 `LabelFontEnum`；新增字体方式见 [FONTS.md](../backend/src/main/resources/fonts/FONTS.md)。

---

## 5. 前端二次开发

- 设计器核心在 `LabelTemplateFormModal.vue`：
  - 画布单位换算：`canvasScale` 表示 1mm 对应多少像素，默认 3；
  - 元素拖拽/缩放/滚轮缩放均直接修改元素 mm 坐标，保存时序列化为 `templateConfig`；
  - 文本与条码的预览值来自数据源字段的 `previewValue`；
  - 图片/背景图上传调用 `POST /api/file/upload?folder=6`，返回 `fileId` 与 `fileUrl`。
- 开发环境 Vite 将 `/api` 代理到 `http://localhost:8080`，见 `frontend/vite.config.js`；
- 需要前后端不同源时，通过 `VITE_API_BASE` 指定后端地址（见 `frontend/.env.example`）；
- 前端仅依赖 Vue 3、Vue Router、Axios、Ant Design Vue，无状态管理库、无 UI 框架以外的重型依赖。

---

## 6. 默认模板初始化

`DataInitializer` 在启动时检查 `t_label_template` 是否存在未删除模板：

- 如果为空：写入默认演示模板 `OrderLabel100x150`（含固定文字、字段、条码、金额、备注）；
- 如果已有模板：不会覆盖用户数据。

---

## 7. 测试

```bash
cd backend
mvn test
```

集成测试 `LabelPrintIntegrationTest` 共 5 个用例，覆盖：

1. `@LabelDataSource` 数据源发现、字段元信息、字体列表、默认模板种子；
2. 多页 PDF 生成（页数、纸张尺寸、PDF 文本提取、响应头）；
3. 未知订单 / 未知模板的业务错误响应；
4. 图片上传与预览、带图片/旋转/横版的模板新增-查询-打印-禁用-启用-删除；
5. 批量删除与表单校验。

测试使用内存 H2 与独立上传目录 `target/test-uploads`，不影响开发数据。
