# API 接口文档

后端服务根路径：`http://localhost:8080/api`（`server.servlet.context-path: /api`）。

## 1. 统一响应格式

除 PDF 下载接口和文件预览接口外，其余接口均返回 JSON：

```json
{
  "code": 1,
  "msg": "success",
  "data": {}
}
```

- `code = 1`：成功；
- `code = 0`：业务失败，`msg` 为错误原因；
- 参数校验失败、业务异常统一以 HTTP 200 + `Result` 返回，前端拦截器会根据 `code` 抛出错误。

> PDF 生成接口成功时返回 `application/pdf` 二进制流；失败时返回上述 JSON（HTTP 200），前端会解析 Blob 中的 JSON 并提示。

## 2. 接口一览

### 模板管理

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/label/template/query` | 分页查询模板 |
| GET | `/label/template/detail/{id}` | 模板详情（数值主键） |
| POST | `/label/template/add` | 新增模板 |
| POST | `/label/template/update` | 更新模板（`templateId` 不可修改） |
| GET | `/label/template/delete/{id}` | 逻辑删除 |
| POST | `/label/template/batchDelete` | 批量逻辑删除（Body 为 Long 数组） |
| GET | `/label/template/list` | 启用模板下拉列表（`id` 为业务 `templateId`） |

#### 2.1 分页查询

`POST /label/template/query`

```json
{
  "templateId": "",
  "name": "",
  "enabled": null,
  "pageNum": 1,
  "pageSize": 10
}
```

- `templateId` / `name` 为模糊匹配；
- `enabled` 可选；
- 返回：

```json
{
  "code": 1,
  "msg": "success",
  "data": {
    "list": [
      {
        "id": 1,
        "templateId": "OrderLabel100x150",
        "name": "订单面单 100×150mm",
        "description": "...",
        "paperOrientation": "PORTRAIT",
        "paperWidth": 100.00,
        "paperHeight": 150.00,
        "paperUnit": "mm",
        "rootEntityClass": "com.labelprint.demo.OrderLabelDTO",
        "dataSource": "orderLabelDataService.listByIds",
        "templateConfig": "[...]",
        "backgroundConfig": "",
        "enabled": true,
        "createTime": "2026-12-24 16:00:00",
        "updateTime": "2026-12-24 16:00:00"
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10
  }
}
```

#### 2.2 新增 / 更新模板

`POST /label/template/add`

```json
{
  "templateId": "OrderLabel100x150",
  "name": "订单面单 100×150mm",
  "description": "模板说明",
  "paperOrientation": "PORTRAIT",
  "paperWidth": 100,
  "paperHeight": 150,
  "paperUnit": "mm",
  "rootEntityClass": "com.labelprint.demo.OrderLabelDTO",
  "dataSource": "orderLabelDataService.listByIds",
  "enabled": true,
  "templateConfig": "[{\"elementType\":\"TEXT\",\"fieldName\":\"orderNo\",...}]",
  "backgroundConfig": "{\"fileId\":\"1\",\"fileKey\":\"xxx.png\",\"opacity\":0.5}"
}
```

- `templateId`、`name`、`paperOrientation` 必填；
- 新增时 `templateId` 不能与未删除模板重复；
- 更新时需要在 Body 中额外带 `id`（数值主键）；
- 更新时会忽略前端传入的 `templateId`，保持原值；
- 不传的字段（如只更新启停时未传 `templateConfig`）不会覆盖数据库中的原值（MyBatis-Plus 默认忽略 null）。

### 数据源

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/label/datasource/list` | 所有被 `@LabelDataSource` 标注的数据源方法 |
| GET | `/label/datasource/fields?beanName=&methodName=` | 数据源返回 DTO 的可绑定字段 |

字段结构详见 [开发指南](DEVELOPMENT.md#34-数据源发现结果结构)。

### 字体

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/label/font/list` | 当前可用字体名称数组 |

### 打印

`POST /label/print/generate/{templateId}`

- `{templateId}`：业务模板标识（不是数值主键），如 `OrderLabel100x150`；
- Body：业务 ID 字符串数组，如 `["1001","1002","1003"]`（保持字符串，避免字母数字混合 ID 被转成数字丢失精度）；
- 成功响应：`Content-Type: application/pdf`，`Content-Disposition: attachment;filename=<URL 编码文件名>.pdf`；
- 单次请求最多生成 `app.max-print-size` 页（默认 1000）；
- 未知模板/模板已禁用/未查询到数据/条码为空等业务错误返回 JSON `{code:0, msg:"..."}`。

```bash
curl -X POST 'http://localhost:8080/api/label/print/generate/OrderLabel100x150' \
  -H 'Content-Type: application/json' \
  -d '["1001","1002","1003"]' \
  --output labels.pdf
```

### 文件

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/file/upload?folder=6` | 上传图片，`multipart/form-data`，字段名 `file` |
| GET | `/file/view/{fileId}` | 返回图片字节流（带缓存头） |

上传响应：

```json
{
  "code": 1,
  "msg": "success",
  "data": {
    "fileId": 1,
    "fileName": "logo.png",
    "fileSize": 12345,
    "fileKey": "a1b2c3d4....png",
    "fileType": "png",
    "fileUrl": "/api/file/view/1"
  }
}
```

限制：仅支持 `jpg / jpeg / png / gif`，单张不超过 5MB；打印图片和模板富化时仅允许面单文件夹类型（`folder=6`）。

## 3. 调用示例（模板查询）

```bash
curl -X POST 'http://localhost:8080/api/label/template/query' \
  -H 'Content-Type: application/json' \
  -d '{"pageNum":1,"pageSize":10}'
```

```bash
curl 'http://localhost:8080/api/label/datasource/fields?beanName=orderLabelDataService&methodName=listByIds'

curl 'http://localhost:8080/api/label/font/list'
```
