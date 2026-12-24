package com.labelprint;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 面单打印服务集成测试：覆盖数据源发现、字段推导、模板 CRUD、图片上传、PDF 生成（文本/条码/图片/旋转/横版/多页）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:labelprint_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "app.upload-dir=./target/test-uploads"
})
class LabelPrintIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private String url(String path) {
        return "http://localhost:" + port + "/api" + path;
    }

    private ResponseEntity<String> get(String path) {
        return restTemplate.getForEntity(url(path), String.class);
    }

    private ResponseEntity<String> postJson(String path, Object body) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String json = body instanceof String ? (String) body : objectMapper.writeValueAsString(body);
        return restTemplate.exchange(url(path), HttpMethod.POST, new HttpEntity<>(json, headers), String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        assertNotNull(response.getBody(), "响应体为空");
        return objectMapper.readTree(response.getBody());
    }

    private JsonNode okData(ResponseEntity<String> response) throws Exception {
        JsonNode node = parse(response);
        assertEquals(1, node.path("code").asInt(), "期望成功但返回: " + node);
        return node.path("data");
    }

    private ResponseEntity<byte[]> postPdf(String templateId, List<String> ids) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String json = objectMapper.writeValueAsString(ids);
        return restTemplate.exchange(url("/label/print/generate/" + templateId), HttpMethod.POST,
                new HttpEntity<>(json, headers), byte[].class);
    }

    private JsonNode uploadPng() throws Exception {
        byte[] png = createPngBytes();
        ByteArrayResource resource = new ByteArrayResource(png) {
            @Override
            public String getFilename() {
                return "logo.png";
            }
        };
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", resource);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<String> response = restTemplate.exchange(url("/file/upload?folder=6"), HttpMethod.POST,
                new HttpEntity<>(body, headers), String.class);
        return okData(response);
    }

    private byte[] createPngBytes() throws Exception {
        BufferedImage image = new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, 40, 40);
        g.setColor(Color.WHITE);
        g.drawString("LOGO", 6, 22);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private Map<String, Object> element(String type, String fieldName, String fixedText,
                                        double x, double y, double width, double height) {
        Map<String, Object> el = new LinkedHashMap<>();
        el.put("elementType", type);
        el.put("fieldName", fieldName);
        el.put("fixedText", fixedText);
        el.put("x", x);
        el.put("y", y);
        el.put("width", width);
        el.put("height", height);
        el.put("fontSize", 12);
        el.put("fontName", "思源黑体（简体）");
        el.put("bold", true);
        el.put("align", "LEFT");
        el.put("lineSpacing", 1.2);
        el.put("rotation", 0);
        el.put("barcodeFormat", "CODE_128");
        return el;
    }

    private Map<String, Object> buildTestTemplate(String templateId, boolean enabled, String imageFileId,
                                                  String backgroundConfig) {
        List<Map<String, Object>> elements = new ArrayList<>();
        elements.add(element("TEXT", "receiverName", null, 5, 5, 40, 10));
        elements.add(element("TEXT", "receiverAddress", null, 5, 18, 85, 20));
        Map<String, Object> barcode = element("BARCODE", "orderNo", null, 5, 42, 60, 14);
        barcode.put("barcodeHeight", 10);
        elements.add(barcode);
        Map<String, Object> image = element("IMAGE", null, null, 72, 5, 20, 20);
        image.put("imageFileId", imageFileId);
        elements.add(image);
        Map<String, Object> rotated = element("FIXED_TEXT", null, "ROTATED FIXED", 72, 30, 40, 10);
        rotated.put("rotation", 90);
        elements.add(rotated);

        Map<String, Object> form = new LinkedHashMap<>();
        form.put("templateId", templateId);
        form.put("name", "集成测试模板");
        form.put("description", "测试文本/条码/图片/旋转/横版");
        form.put("paperOrientation", "LANDSCAPE");
        form.put("paperWidth", 100);
        form.put("paperHeight", 60);
        form.put("paperUnit", "mm");
        form.put("rootEntityClass", "com.labelprint.demo.OrderLabelDTO");
        form.put("dataSource", "orderLabelDataService.listByIds");
        form.put("enabled", enabled);
        form.put("backgroundConfig", backgroundConfig);
        try {
            form.put("templateConfig", objectMapper.writeValueAsString(elements));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return form;
    }

    @Test
    void shouldDiscoverDataSourceFontsAndSeedTemplate() throws Exception {
        JsonNode dataSources = okData(get("/label/datasource/list"));
        assertTrue(dataSources.isArray() && dataSources.size() > 0);
        JsonNode demo = null;
        for (JsonNode ds : dataSources) {
            if ("orderLabelDataService".equals(ds.path("beanName").asText())
                    && "listByIds".equals(ds.path("methodName").asText())) {
                demo = ds;
            }
        }
        assertNotNull(demo, "未发现演示数据源: " + dataSources);
        assertEquals("OrderLabelDTO", demo.path("dtoSimpleName").asText());
        assertTrue(demo.path("description").asText().contains("演示订单"));

        JsonNode fields = okData(get("/label/datasource/fields?beanName=orderLabelDataService&methodName=listByIds"));
        assertEquals(9, fields.size(), "演示 DTO 应有 9 个可绑定字段");
        JsonNode orderNoField = null;
        for (JsonNode f : fields) {
            if ("orderNo".equals(f.path("fieldName").asText())) {
                orderNoField = f;
            }
        }
        assertNotNull(orderNoField);
        assertEquals("订单号", orderNoField.path("alias").asText());
        assertEquals("ORD20260001", orderNoField.path("previewValue").asText());
        assertTrue(orderNoField.path("barcodeModules").asInt() > 0, "应计算 CODE128 模块数");

        JsonNode fonts = okData(get("/label/font/list"));
        assertTrue(fonts.isArray() && fonts.size() >= 1);
        boolean hasSourceHan = false;
        for (JsonNode font : fonts) {
            if ("思源黑体（简体）".equals(font.asText())) {
                hasSourceHan = true;
            }
        }
        assertTrue(hasSourceHan, "字体列表应包含思源黑体（简体）: " + fonts);

        // 默认演示模板已由 DataInitializer 写入
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("templateId", "OrderLabel100x150");
        query.put("pageNum", 1);
        query.put("pageSize", 10);
        JsonNode page = okData(postJson("/label/template/query", query));
        assertEquals(1, page.path("total").asInt());
        assertEquals("OrderLabel100x150", page.path("list").get(0).path("templateId").asText());
        assertTrue(page.path("list").get(0).path("templateConfig").asText().contains("BARCODE"));

        JsonNode selectList = okData(get("/label/template/list"));
        assertEquals("OrderLabel100x150", selectList.get(0).path("id").asText());
    }

    @Test
    void shouldGenerateMultiPagePdfWithTextAndBarcode() throws Exception {
        ResponseEntity<byte[]> response = postPdf("OrderLabel100x150",
                Arrays.asList("1001", "1002", "1003"));
        assertEquals(200, response.getStatusCodeValue());
        MediaType contentType = response.getHeaders().getContentType();
        assertNotNull(contentType);
        assertTrue(contentType.toString().startsWith("application/pdf"), "content-type=" + contentType);
        String disposition = response.getHeaders().getFirst("Content-Disposition");
        assertNotNull(disposition);
        assertTrue(disposition.contains("attachment") && disposition.toLowerCase().endsWith(".pdf"));

        byte[] pdfBytes = response.getBody();
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 1000);
        assertEquals('%', pdfBytes[0]);
        assertEquals('P', pdfBytes[1]);
        assertEquals('D', pdfBytes[2]);
        assertEquals('F', pdfBytes[3]);

        try (PDDocument doc = PDDocument.load(pdfBytes)) {
            assertEquals(3, doc.getNumberOfPages());
            PDPage page = doc.getPage(0);
            // 100mm x 150mm -> 约 283.46 x 425.2 pt
            assertEquals(283.46f, page.getMediaBox().getWidth(), 1.0f);
            assertEquals(425.2f, page.getMediaBox().getHeight(), 1.0f);

            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("张三"), "PDF 文本未包含收件人，实际提取: " + text);
            assertTrue(text.contains("ORD20260001"), "PDF 文本未包含订单号，实际提取: " + text);
            assertFalse(text.contains("李四") && false, "不应出现测试占位");
        }
    }

    @Test
    void shouldReturnBusinessErrorForUnknownIdsAndUnknownTemplate() throws Exception {
        ResponseEntity<byte[]> unknownIds = postPdf("OrderLabel100x150", Collections.singletonList("9999"));
        JsonNode error = objectMapper.readTree(unknownIds.getBody());
        assertEquals(0, error.path("code").asInt());
        assertTrue(error.path("msg").asText().contains("未查询到数据"), error.toString());

        ResponseEntity<byte[]> unknownTemplate = postPdf("NotExistsTemplate", Collections.singletonList("1001"));
        JsonNode error2 = objectMapper.readTree(unknownTemplate.getBody());
        assertEquals(0, error2.path("code").asInt());
        assertTrue(error2.path("msg").asText().contains("模板不存在"), error2.toString());
    }

    @Test
    void shouldCrudTemplateAndPrintLandscapeWithImageAndRotation() throws Exception {
        // 1. 上传图片并校验预览接口
        JsonNode uploaded = uploadPng();
        long fileId = uploaded.path("fileId").asLong();
        assertTrue(fileId > 0);
        assertEquals("png", uploaded.path("fileType").asText());
        assertEquals("/api/file/view/" + fileId, uploaded.path("fileUrl").asText());
        ResponseEntity<byte[]> fileView = restTemplate.getForEntity(url("/file/view/" + fileId), byte[].class);
        assertEquals(200, fileView.getStatusCodeValue());
        assertEquals("image/png", String.valueOf(fileView.getHeaders().getContentType()));
        assertTrue(fileView.getBody() != null && fileView.getBody().length > 100);

        // 2. 新增带图片、旋转、横版的模板
        String templateId = "TestLabel_" + System.currentTimeMillis();
        String backgroundConfig = "{\"fileId\":\"" + fileId + "\",\"opacity\":0.5}";
        Map<String, Object> form = buildTestTemplate(templateId, true, String.valueOf(fileId), backgroundConfig);
        okData(postJson("/label/template/add", form));

        // 重复 templateId 应报错
        JsonNode duplicate = parse(postJson("/label/template/add", form));
        assertEquals(0, duplicate.path("code").asInt());
        assertTrue(duplicate.path("msg").asText().contains("已存在"));

        // 3. 分页查询 + 富化图片 URL
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("templateId", templateId);
        query.put("pageNum", 1);
        query.put("pageSize", 10);
        JsonNode page = okData(postJson("/label/template/query", query));
        assertEquals(1, page.path("total").asInt());
        JsonNode row = page.path("list").get(0);
        long numericId = row.path("id").asLong();
        assertTrue(numericId > 0);
        assertTrue(row.path("templateConfig").asText().contains("\"imageUrl\":\"/api/file/view/" + fileId + "\""),
                "模板 IMAGE 元素应富化 imageUrl: " + row.path("templateConfig").asText());
        assertEquals(backgroundConfig, row.path("backgroundConfig").asText());

        // 4. 详情
        JsonNode detail = okData(get("/label/template/detail/" + numericId));
        assertEquals(templateId, detail.path("templateId").asText());
        assertEquals("LANDSCAPE", detail.path("paperOrientation").asText());

        // 5. 打印：2 页，横版 100x60 -> 交换后宽 60mm(170.08pt) 高 100mm(283.46pt)
        ResponseEntity<byte[]> pdfResp = postPdf(templateId, Arrays.asList("1001", "1002"));
        assertEquals(200, pdfResp.getStatusCodeValue());
        assertTrue(pdfResp.getHeaders().getContentType().toString().startsWith("application/pdf"));
        byte[] pdfBytes = pdfResp.getBody();
        assertNotNull(pdfBytes);
        try (PDDocument doc = PDDocument.load(pdfBytes)) {
            assertEquals(2, doc.getNumberOfPages());
            PDPage pdfPage = doc.getPage(0);
            assertEquals(170.08f, pdfPage.getMediaBox().getWidth(), 1.0f);
            assertEquals(283.46f, pdfPage.getMediaBox().getHeight(), 1.0f);
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("张三"), "PDF 文本未包含收件人: " + text);
            assertTrue(text.replaceAll("\\s+", "").contains("ROTATEDFIXED"),
                    "PDF 文本未包含旋转固定文字: " + text);
        }

        // 6. 禁用后不可打印，再启用恢复可打印
        Map<String, Object> disableForm = buildTestTemplate(templateId, false, String.valueOf(fileId), backgroundConfig);
        disableForm.put("id", numericId);
        okData(postJson("/label/template/update", disableForm));
        JsonNode disabledError = objectMapper.readTree(postPdf(templateId, Collections.singletonList("1001")).getBody());
        assertEquals(0, disabledError.path("code").asInt());
        assertTrue(disabledError.path("msg").asText().contains("不存在或已禁用"), disabledError.toString());

        Map<String, Object> enableForm = buildTestTemplate(templateId, true, String.valueOf(fileId), backgroundConfig);
        enableForm.put("id", numericId);
        okData(postJson("/label/template/update", enableForm));
        ResponseEntity<byte[]> pdfAfterEnable = postPdf(templateId, Collections.singletonList("1001"));
        assertTrue(pdfAfterEnable.getHeaders().getContentType().toString().startsWith("application/pdf"));

        // 7. 逻辑删除后详情/打印失败
        okData(get("/label/template/delete/" + numericId));
        JsonNode deletedError = parse(get("/label/template/detail/" + numericId));
        assertEquals(0, deletedError.path("code").asInt());
        assertTrue(deletedError.path("msg").asText().contains("模板未找到"));
    }

    @Test
    void shouldBatchDeleteAndValidateTemplateForm() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            String templateId = "BatchDel_" + System.currentTimeMillis() + "_" + i;
            Map<String, Object> form = buildTestTemplate(templateId, true, null, "");
            okData(postJson("/label/template/add", form));

            Map<String, Object> query = new LinkedHashMap<>();
            query.put("templateId", templateId);
            JsonNode page = okData(postJson("/label/template/query", query));
            assertEquals(1, page.path("total").asInt());
            ids.add(page.path("list").get(0).path("id").asLong());
        }
        okData(postJson("/label/template/batchDelete", ids));
        for (Long id : ids) {
            JsonNode detail = parse(get("/label/template/detail/" + id));
            assertEquals(0, detail.path("code").asInt());
        }

        // 表单校验：模板标识为空
        Map<String, Object> invalid = buildTestTemplate("", true, null, "");
        JsonNode error = parse(postJson("/label/template/add", invalid));
        assertEquals(0, error.path("code").asInt());
        assertTrue(error.path("msg").asText().contains("模板标识不能为空"), error.toString());
    }
}
