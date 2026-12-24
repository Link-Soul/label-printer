# 部署与配置

## 1. 环境要求

- **JDK 21（默认）**；同一份核心代码兼容 JDK 8 / 17 / 21（详见 [兼容性报告](COMPATIBILITY.md)）
- **Maven 3.6+**
- **Node.js 18+**（仅前端构建需要；开发使用 Node 26 验证）

## 2. 本地开发

```bash
# 后端（默认 8080，context-path=/api，嵌入式 H2）
cd backend
mvn spring-boot:run

# 前端（http://localhost:5173，/api 代理到 8080）
cd ../frontend
npm install
npm run dev
```

首次启动后端会自动：

1. 在 `backend/data/` 创建 H2 文件库 `label-print.mv.db`；
2. 写入默认演示模板 `OrderLabel100x150`；
3. 使用 `backend/data/uploads/` 存放上传图片。

## 3. 打包与生产部署

### 3.1 后端打包

```bash
cd backend
mvn clean package -DskipTests
java -jar target/label-print-backend.jar
```

可用启动参数覆盖配置，例如：

```bash
java -jar target/label-print-backend.jar \
  --server.port=8080 \
  --app.upload-dir=/data/label-print/uploads \
  --spring.datasource.url="jdbc:h2:file:/data/label-print/db/label-print;MODE=MySQL;DB_CLOSE_ON_EXIT=FALSE;DATABASE_TO_LOWER=TRUE"
```

### 3.2 前端构建

```bash
cd frontend
npm install
npm run build
# 产物：frontend/dist/
```

### 3.3 Nginx 同源部署示例

```nginx
server {
    listen 80;
    server_name your-domain.com;

    root /path/to/label-print/frontend/dist;
    index index.html;

    # SPA 路由回退
    location / {
        try_files $uri $uri/ /index.html;
    }

    # 后端 API（保留 /api 前缀，和后端 context-path 一致）
    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

### 3.4 前后端不同源部署

复制 `frontend/.env.example` 为 `.env.production`：

```bash
VITE_API_BASE=http://api.example.com/api
```

后端已通过 `WebConfig` 放开跨域并暴露 `Content-Disposition` 响应头；前端根据 `fileId` 拼接图片预览地址（`${VITE_API_BASE}/file/view/{fileId}`），不依赖后端返回的绝对路径。

## 4. 配置项

`backend/src/main/resources/application.yml`：

```yaml
server:
  port: 8080
  servlet:
    context-path: /api

spring:
  datasource:
    url: jdbc:h2:file:./data/label-print;MODE=MySQL;DB_CLOSE_ON_EXIT=FALSE;DATABASE_TO_LOWER=TRUE
    driver-class-name: org.h2.Driver
    username: sa
    password: ""
  sql:
    init:
      mode: always
      encoding: UTF-8
      schema-locations: classpath:db/schema.sql
  servlet:
    multipart:
      max-file-size: 10MB
      max-request-size: 20MB

mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
  global-config:
    banner: false
    db-config:
      id-type: auto

app:
  upload-dir: ./data/uploads            # 上传图片本地目录
  file-view-prefix: /api/file/view/     # 返回给调用方的文件预览 URL 前缀
  scan-package: com.labelprint          # @LabelDataSource 扫描包
  max-print-size: 1000                  # 单次批量打印上限
```

## 5. 切换 MySQL

1. 执行建库建表脚本：

   ```bash
   mysql -uroot -p < backend/sql/mysql-schema.sql
   ```

2. 按实际环境修改 `backend/src/main/resources/application-mysql.yml` 中的地址、账号、密码；
3. 使用 `mysql` profile 启动：

   ```bash
   java -jar target/label-print-backend.jar --spring.profiles.active=mysql
   # 或
   mvn spring-boot:run -Dspring-boot.run.profiles=mysql
   ```

`application-mysql.yml` 已将 `spring.sql.init.mode` 设为 `never`，不会执行 H2 的 `schema.sql`；表为空时 `DataInitializer` 仍会自动写入默认演示模板。

## 6. 字体管理

内置字体位于 `backend/src/main/resources/fonts/`，均为 SIL Open Font License 1.1：

| 枚举名称 | 普通版 | 加粗版 |
| --- | --- | --- |
| 思源黑体（简体） | `SourceHanSansSC-Regular.ttf` | `SourceHanSansSC-Bold.ttf` |
| Noto Sans KR | `NotoSansKR.ttf` | `NotoSansKR-Bold.ttf` |
| Nanum Gothic | `NanumGothic.ttf` | `NanumGothic-Bold.ttf` |

新增字体：

1. 把 `.ttf` 文件放入 `backend/src/main/resources/fonts/`；
2. 在 `LabelFontEnum` 中登记名称与文件名（无加粗版填 `null`，会自动回退普通版）；
3. 重启后端，设计器字体下拉自动出现。

注意：该字体必须授权允许再分发；PDFBox 推荐使用 TrueType `.ttf` 字体。

## 7. 安全与生产注意事项

- 本 Demo **不包含登录与权限体系**，请勿直接暴露公网；生产环境应在网关或拦截器中接入鉴权（原脚手架中的 `label:*` 权限点可按需恢复）。
- 上传接口只接受图片扩展名并限制 5MB；PDF 仅按 `fileId` 查库读取并校验面单文件夹类型，不接受外部 URL，避免 SSRF。
- 如部署在公网，建议同时对 `multipart` 配置、`app.max-print-size` 和反向代理请求体大小做限制。
- 数据库账号应使用最小权限；`t_label_template` 的 `template_config` 为长文本，MySQL 会自动保留 JSON 字符串。
- 如需 HTTPS，请在 Nginx/网关层终止 TLS。

## 8. 已知限制

- 仅支持一维条码（CODE128 / CODE39 / EAN13）；二维码（QR/DataMatrix）会被明确拒绝而不是错误绘制；
- 背景图仅用于设计器辅助对齐，不会打印；需要打印图片请使用「图片」元素；
- 单次批量打印上限默认 1000 页；
- 数据源 Bean 如使用 JDK 动态代理（接口代理）而非 CGLIB 类代理，可能无法通过类上的 `@LabelDataSource` 被发现；Spring Boot 默认 CGLIB，不受影响。
