package com.labelprint.label.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 面单模板元素配置 DTO（存储于 templateConfig JSON 数组）。
 */
@Data
public class LabelElementDTO {

    /** 元素类型: TEXT / BARCODE / IMAGE / FIXED_TEXT */
    private String elementType;

    /** 绑定的数据字段名（TEXT/BARCODE 使用） */
    private String fieldName;

    /** X 坐标（mm） */
    private BigDecimal x;

    /** Y 坐标（mm） */
    private BigDecimal y;

    /** 宽度（mm） */
    private BigDecimal width;

    /** 高度（mm） */
    private BigDecimal height;

    // ===== 文本配置 =====
    /** 字体大小（pt） */
    private Integer fontSize;

    /** 文本对齐方式: LEFT / CENTER / RIGHT（默认 LEFT） */
    private String align;

    /** 字体名称 */
    private String fontName;

    /** 是否加粗 */
    private Boolean bold;

    /** 行间距（相对字体大小的倍率） */
    private BigDecimal lineSpacing;

    // ===== 条形码配置 =====
    /** 条码格式: CODE_128 / CODE_39 / EAN_13 */
    private String barcodeFormat;

    /** 条码高度（mm） */
    private BigDecimal barcodeHeight;

    /** 是否在条码上方显示文字（兼容字段，当前引擎不绘制条码文字） */
    private Boolean textAboveBarcode;

    // ===== 图片配置 =====
    /** 文件存储 Key（上传后回填） */
    private String fileKey;

    /** t_file 主键 id：PDF 生成时凭 id 查表并校验面单文件夹类型后读取图片 */
    private String imageFileId;

    /** 图片展示 URL（查询模板时由后端按 imageFileId 生成，仅供前端预览，不持久化） */
    private String imageUrl;

    // ===== 固定文字配置 =====
    /** 固定文字内容 */
    private String fixedText;

    // ===== 旋转配置 =====
    /** 旋转角度: 0 / 90 / 180 / 270 */
    private Integer rotation;
}
