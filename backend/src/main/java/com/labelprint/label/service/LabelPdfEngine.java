package com.labelprint.label.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;
import com.labelprint.common.BusinessException;
import com.labelprint.file.domain.FileEntity;
import com.labelprint.file.service.FileService;
import com.labelprint.label.domain.OrientationEnum;
import com.labelprint.label.domain.entity.LabelFontEnum;
import com.labelprint.label.domain.dto.LabelElementDTO;
import com.labelprint.label.domain.dto.LabelTemplateDTO;
import com.labelprint.label.domain.entity.LabelElementTypeEnum;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.util.Matrix;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.awt.Color;
import java.awt.geom.AffineTransform;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 面单 PDF 生成引擎：基于 PDFBox 2.x + ZXing，单文档多页串行绘制，条码使用矢量矩形。
 */
@Slf4j
@Service
public class LabelPdfEngine {

    /**
     * 1 mm = 72 / 25.4 points
     */
    private static final float MM_TO_PT = 72f / 25.4f;

    /**
     * Code128 矢量编码器
     */
    private static final Code128Writer CODE128_WRITER = new Code128Writer();

    /**
     * 一维条码标准静区：左右各 10 个模块
     */
    private static final int BARCODE_QUIET_MODULES = 10;

    @Resource
    private FileService fileService;

    /**
     * 批量生成（单文档多页，串行绘制，字体缓存复用）。
     *
     * @param template      模板定义
     * @param labelDataList 面单数据列表（每项是一个面单的字段值 Map）
     * @return PDF 字节数组
     */
    public byte[] generateBatch(LabelTemplateDTO template, List<Map<String, Object>> labelDataList) {
        long startTime = System.currentTimeMillis();
        if (template == null) {
            throw new BusinessException("模板不存在");
        }
        List<Map<String, Object>> dataList = labelDataList == null
                ? new ArrayList<Map<String, Object>>() : labelDataList;
        int total = dataList.size();
        log.info("开始串行生成面单PDF, 模板={}, 页数={}", template.getId(), total);

        float widthPt = toPoints(template.getPaperWidth(), template.getPaperUnit());
        float heightPt = toPoints(template.getPaperHeight(), template.getPaperUnit());
        // 如为横屏，交换宽度和高度
        if (OrientationEnum.LANDSCAPE.getValue().equalsIgnoreCase(template.getPaperOrientation())) {
            float tmp = widthPt;
            widthPt = heightPt;
            heightPt = tmp;
        }

        List<LabelElementDTO> elements = template.getElements();

        // 字体和图片缓存（在同一文档内复用，避免每页重复解析字体文件）
        Map<String, PDType0Font> fontCache = new HashMap<>();
        Map<String, PDImageXObject> imageCache = new HashMap<>();

        try (PDDocument doc = new PDDocument()) {
            for (int i = 0; i < total; i++) {
                Map<String, Object> data = dataList.get(i);
                if (log.isDebugEnabled()) {
                    log.debug("绘制面单 {}/{}", i + 1, total);
                }

                PDPage page = new PDPage(new PDRectangle(widthPt, heightPt));
                doc.addPage(page);

                try (PDPageContentStream cs = new PDPageContentStream(doc, page,
                        PDPageContentStream.AppendMode.OVERWRITE, true)) {

                    if (elements != null) {
                        for (LabelElementDTO element : elements) {
                            String value = getFieldValue(data, element.getFieldName());
                            drawElement(doc, cs, element, value, heightPt, fontCache, imageCache);
                        }
                    }
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.save(baos);
            log.info("面单PDF生成完成, 总页数={}, 耗时: {}ms, 缓存字体数={}, 缓存图片数={}",
                    doc.getNumberOfPages(), (System.currentTimeMillis() - startTime),
                    fontCache.size(), imageCache.size());
            return baos.toByteArray();
        } catch (IOException e) {
            log.error("生成PDF失败", e);
            throw new BusinessException("PDF 生成失败: " + e.getMessage(), e);
        }
    }

    // ==================== 元素绘制 ====================

    private void drawElement(PDDocument doc, PDPageContentStream cs, LabelElementDTO element,
                             String value, float pageHeightPt,
                             Map<String, PDType0Font> fontCache,
                             Map<String, PDImageXObject> imageCache) throws IOException {
        if (value == null) {
            value = "";
        }
        // 元素类型校验，未知类型直接报错，避免 switch(null) 触发 NPE
        String elementTypeStr = element.getElementType();
        LabelElementTypeEnum elementTypeEnum = getElementType(elementTypeStr);
        if (elementTypeEnum == null) {
            throw new BusinessException("元素类型配置错误: " + elementTypeStr);
        }
        float x = mmToPoints(element.getX());
        float y = pageHeightPt - mmToPoints(element.getY()); // PDF 坐标系原点在左下
        float w = mmToPoints(element.getWidth());
        float h = mmToPoints(element.getHeight());
        float bx = x;
        float by = y - h;

        Integer rotation = element.getRotation();
        boolean needRotation = rotation != null && rotation != 0 && rotation % 360 != 0;

        if (needRotation) {
            cs.saveGraphicsState();
            float cx = bx + w / 2f;
            float cy = by + h / 2f;
            double rad = Math.toRadians(-(rotation % 360));
            AffineTransform at = AffineTransform.getRotateInstance(rad, cx, cy);
            cs.transform(new Matrix(at));
        }

        switch (elementTypeEnum) {
            case BARCODE:
                drawBarcode(cs, element, value, bx, by, w, h);
                break;
            case IMAGE:
                drawImage(doc, cs, element, bx, by, w, h, imageCache);
                break;
            case FIXED_TEXT:
                drawText(doc, cs, element,
                        element.getFixedText() != null ? element.getFixedText() : "",
                        x, y, w, h, fontCache);
                break;
            case TEXT:
            default:
                drawText(doc, cs, element, value, x, y, w, h, fontCache);
                break;
        }

        if (needRotation) {
            cs.restoreGraphicsState();
        }
    }

    private void drawText(PDDocument doc, PDPageContentStream cs, LabelElementDTO element,
                          String text, float x, float y, float w, float h,
                          Map<String, PDType0Font> fontCache) throws IOException {
        if (text == null || text.isEmpty()) {
            return;
        }

        int fontSize = element.getFontSize() != null ? element.getFontSize() : 10;
        PDType0Font font = loadFont(doc, element.getFontName(), element.getBold(), fontCache);
        // 文本对齐方式：LEFT / CENTER / RIGHT，默认左对齐
        String align = element.getAlign();

        float lineHeightPt = fontSize * (element.getLineSpacing() != null
                ? element.getLineSpacing().floatValue() : 1.2f);

        // 先按换行符拆分，再对每行按宽度自动换行
        String[] rawLines = text.split("\n");
        List<String> wrappedLines = new ArrayList<>();
        for (String rawLine : rawLines) {
            wrapLine(rawLine, font, fontSize, w, wrappedLines);
        }

        // 计算实际需要的总高度，超出元素范围则裁剪行数
        float neededHeight = wrappedLines.size() * lineHeightPt;
        int maxLines = wrappedLines.size();
        if (neededHeight > h && h > 0) {
            maxLines = Math.max(1, (int) (h / lineHeightPt));
        }

        for (int i = 0; i < Math.min(maxLines, wrappedLines.size()); i++) {
            String line = wrappedLines.get(i);
            float lineY = y - fontSize - (i * lineHeightPt);
            // 按对齐方式计算该行的起始 x：左对齐 x 起点，居中/右对齐用行宽偏移
            float lineWidth = font.getStringWidth(line) / 1000f * fontSize;
            float lineX = x;
            if ("CENTER".equals(align)) {
                lineX = x + (w - lineWidth) / 2f;
            } else if ("RIGHT".equals(align)) {
                lineX = x + (w - lineWidth);
            }
            cs.beginText();
            cs.setFont(font, fontSize);
            cs.setNonStrokingColor(Color.BLACK);
            cs.newLineAtOffset(lineX, lineY);
            try {
                cs.showText(line);
            } catch (IllegalArgumentException e) {
                log.debug("字符渲染失败: {}", e.getMessage());
            }
            cs.endText();
        }
    }

    /**
     * 将单行文本按元素宽度自动换行。
     */
    private void wrapLine(String text, PDType0Font font, int fontSize, float maxWidthPt,
                          List<String> result) throws IOException {
        if (text.isEmpty()) {
            result.add("");
            return;
        }
        StringBuilder currentLine = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            String ch = text.substring(i, i + 1);
            String candidate = currentLine + ch;
            float candidateWidth = font.getStringWidth(candidate) / 1000f * fontSize;
            if (candidateWidth > maxWidthPt && currentLine.length() > 0) {
                result.add(currentLine.toString());
                currentLine = new StringBuilder(ch);
            } else {
                currentLine.append(ch);
            }
        }
        if (currentLine.length() > 0) {
            result.add(currentLine.toString());
        }
    }

    private void drawBarcode(PDPageContentStream cs, LabelElementDTO element,
                             String text, float x, float y, float w, float h) throws IOException {
        if (isBlank(text)) {
            // 不伪造可扫描的假条码，空内容直接报错，由模板/数据侧保证条码值有效
            log.warn("条码内容为空: field={}, format={}", element.getFieldName(), element.getBarcodeFormat());
            throw new BusinessException("条码内容为空");
        }

        String format = element.getBarcodeFormat();
        BarcodeFormat barcodeFormat;
        try {
            barcodeFormat = BarcodeFormat.valueOf(format);
        } catch (Exception e) {
            log.warn("暂不支持的条码格式: {}", format);
            throw new BusinessException("暂不支持的条码格式: " + format);
        }

        // 二维条码（QR/DataMatrix 等）暂不支持，避免被一维渲染逻辑压成错误条形码
        if (isMatrixBarcode(barcodeFormat)) {
            log.error("暂不支持的二维条码格式: {}", format);
            throw new BusinessException("暂不支持的条码格式: " + format);
        }

        boolean[] code;
        try {
            code = encodeBarcode(text, barcodeFormat);
        } catch (Exception e) {
            log.error("条码生成失败: text={}, format={}", text, format, e);
            throw new BusinessException("条码生成失败", e);
        }

        // 一维条码标准静区：左右各 10 个模块，条码画在盒内并居中，左右留白（与前端预览同一逻辑）
        int totalModules = code.length + 2 * BARCODE_QUIET_MODULES;
        // 条码不显示文字：条高优先 barcodeHeight，未设置铺满元素高度；并夹取到盒内，避免溢出
        float barHeight = element.getBarcodeHeight() != null ? mmToPoints(element.getBarcodeHeight()) : h;
        barHeight = Math.max(0, Math.min(barHeight, h));
        float moduleWidth = w / totalModules;

        cs.setNonStrokingColor(Color.BLACK);

        // 条码从元素顶边向下排列，高度设置直观生效，不再溢出盒子
        float barTop = y + h;
        float barY = barTop - barHeight;

        int i = 0;
        while (i < code.length) {
            if (code[i]) {
                int start = i;
                while (i < code.length && code[i]) {
                    i++;
                }
                cs.addRect(x + (BARCODE_QUIET_MODULES + start) * moduleWidth, barY,
                        (i - start) * moduleWidth, barHeight);
            } else {
                i++;
            }
        }
        cs.fill();
    }

    /**
     * 是否二维条码（需一维渲染外的特殊处理）。
     */
    private boolean isMatrixBarcode(BarcodeFormat format) {
        return format == BarcodeFormat.QR_CODE
                || format == BarcodeFormat.DATA_MATRIX
                || format == BarcodeFormat.AZTEC
                || format == BarcodeFormat.PDF_417;
    }

    /**
     * 获取条码的模块级黑白序列（true=黑条, false=白空）。
     */
    private boolean[] encodeBarcode(String text, BarcodeFormat format) throws Exception {
        if (format == BarcodeFormat.CODE_128) {
            return CODE128_WRITER.encode(text);
        }
        // 其他一维格式：用 BitMatrix 提取第一行作为模块序列
        int width = 500;
        BitMatrix bitMatrix = new MultiFormatWriter().encode(text, format, width, 1);
        boolean[] code = new boolean[bitMatrix.getWidth()];
        for (int col = 0; col < bitMatrix.getWidth(); col++) {
            code[col] = bitMatrix.get(col, 0);
        }
        return code;
    }

    private void drawImage(PDDocument doc, PDPageContentStream cs, LabelElementDTO element,
                           float x, float y, float w, float h,
                           Map<String, PDImageXObject> imageCache) throws IOException {
        // imageFileId 存 t_file 主键 id，杜绝外部全路径 URL 造成的 SSRF
        String imageFileId = element.getImageFileId();
        if (imageFileId == null || imageFileId.trim().isEmpty()) {
            throw new BusinessException("图片文件ID不能为空");
        }
        long fileId;
        try {
            fileId = Long.parseLong(imageFileId);
        } catch (NumberFormatException e) {
            log.warn("面单图片ID不合法: {}", imageFileId);
            throw new BusinessException("面单图片ID不合法: " + imageFileId);
        }

        PDImageXObject pdImage = imageCache.get(imageFileId);
        if (pdImage == null) {
            FileEntity file = fileService.getFileById(fileId);
            if (file == null) {
                log.error("面单图片记录不存在: fileId={}", fileId);
                throw new BusinessException("图片记录不存在: " + fileId);
            }
            // 仅允许面单文件夹类型，防止读取其他目录文件
            if (!Integer.valueOf(FileService.FOLDER_TYPE_LABEL).equals(file.getFolderType())) {
                log.error("面单图片文件夹类型不合法: fileId={}, folderType={}", fileId, file.getFolderType());
                throw new BusinessException("图片类型不合法，仅允许面单文件夹图片");
            }
            byte[] imageBytes = fileService.readBytes(file);
            pdImage = PDImageXObject.createFromByteArray(doc, imageBytes, "labelImage");
            imageCache.put(imageFileId, pdImage);
        }
        cs.drawImage(pdImage, x, y, w, h);
    }

    // ==================== 工具方法 ====================

    private String getFieldValue(Map<String, Object> data, String fieldName) {
        if (data == null || fieldName == null) {
            return "";
        }
        Object val = data.get(fieldName);
        return val != null ? val.toString() : "";
    }

    private float mmToPoints(BigDecimal mm) {
        if (mm == null) {
            return 0;
        }
        return mm.floatValue() * MM_TO_PT;
    }

    private float toPoints(BigDecimal value, String unit) {
        if (value == null) {
            return 100 * MM_TO_PT;
        }
        if ("pt".equalsIgnoreCase(unit)) {
            return value.floatValue();
        }
        return value.floatValue() * MM_TO_PT;
    }

    /**
     * 加载字体（带缓存）。先解析字体文件名，缓存命中直接返回，否则加载并缓存。
     */
    private PDType0Font loadFont(PDDocument doc, String fontName, Boolean bold,
                                 Map<String, PDType0Font> fontCache) {
        if (isBlank(fontName)) {
            throw new BusinessException("字体名称不能为空");
        }
        String resolved = resolveFontFile(fontName, Boolean.TRUE.equals(bold));
        if (resolved == null) {
            throw new BusinessException("字体不存在: " + fontName);
        }
        PDType0Font cached = fontCache.get(resolved);
        if (cached != null) {
            return cached;
        }
        PDType0Font font = loadFromClasspath(doc, resolved);
        if (font == null) {
            throw new BusinessException("字体加载失败: " + fontName);
        }
        fontCache.put(resolved, font);
        return font;
    }

    /**
     * 解析字体文件：按字体名 + 是否加粗，返回实际资源文件名。
     */
    private String resolveFontFile(String name, boolean bold) {
        if (isBlank(name)) {
            throw new BusinessException("字体名称不能为空");
        }
        LabelFontEnum font = LabelFontEnum.getByName(name);
        if (font == null) {
            font = LabelFontEnum.getByValue(name);
        }
        if (font == null) {
            throw new BusinessException("字体不存在: " + name);
        }
        if (bold) {
            return font.getBoldFile() != null ? font.getBoldFile() : font.getNormalFile();
        }
        return font.getNormalFile();
    }

    private PDType0Font loadFromClasspath(PDDocument doc, String fileName) {
        ClassPathResource resource = new ClassPathResource("fonts/" + fileName);
        if (!resource.exists()) {
            log.warn("字体文件不存在: {}", fileName);
            return null;
        }
        try (InputStream in = resource.getInputStream()) {
            return PDType0Font.load(doc, in);
        } catch (IOException e) {
            log.warn("字体加载失败: {}", fileName, e);
            return null;
        }
    }

    private LabelElementTypeEnum getElementType(String value) {
        if (value == null) {
            return null;
        }
        for (LabelElementTypeEnum type : LabelElementTypeEnum.values()) {
            if (type.getValue().equals(value)) {
                return type;
            }
        }
        return null;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
