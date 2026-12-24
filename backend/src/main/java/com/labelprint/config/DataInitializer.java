package com.labelprint.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.labelprint.label.dao.LabelTemplateDao;
import com.labelprint.label.domain.dto.LabelElementDTO;
import com.labelprint.label.domain.entity.LabelTemplateEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 首次启动时写入一张默认演示模板，保证项目启动后即可在打印页生成 PDF。
 * 若库中已有模板（包括用户自行创建或修改过的），不会重复写入。
 */
@Slf4j
@Component
public class DataInitializer implements CommandLineRunner {

    private static final String DEFAULT_FONT = "思源黑体（简体）";

    @Resource
    private LabelTemplateDao labelTemplateDao;

    @Resource
    private ObjectMapper objectMapper;

    @Override
    public void run(String... args) throws Exception {
        Long count = labelTemplateDao.selectCount(Wrappers.<LabelTemplateEntity>lambdaQuery()
                .eq(LabelTemplateEntity::getDeletedFlag, false));
        if (count != null && count > 0) {
            return;
        }

        LabelTemplateEntity entity = new LabelTemplateEntity();
        entity.setTemplateId("OrderLabel100x150");
        entity.setName("订单面单 100×150mm");
        entity.setDescription("开源演示模板：固定标题、订单字段、CODE128 条码、金额与备注");
        entity.setPaperOrientation("PORTRAIT");
        entity.setPaperWidth(new BigDecimal("100"));
        entity.setPaperHeight(new BigDecimal("150"));
        entity.setPaperUnit("mm");
        entity.setRootEntityClass("com.labelprint.demo.OrderLabelDTO");
        entity.setDataSource("orderLabelDataService.listByIds");
        entity.setTemplateConfig(objectMapper.writeValueAsString(buildDefaultElements()));
        entity.setBackgroundConfig("");
        entity.setEnabled(true);
        entity.setDeletedFlag(false);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        labelTemplateDao.insert(entity);
        log.info("已写入默认演示面单模板: OrderLabel100x150");
    }

    private List<LabelElementDTO> buildDefaultElements() {
        List<LabelElementDTO> elements = new ArrayList<>();

        elements.add(fixedText("DEMO WAYBILL / 演示面单", 8, 8, 84, 10, 14,
                true, "CENTER", 1.2, 0));
        elements.add(text("orderNo", 8, 24, 84, 8, 12, false, "LEFT", 1.2, 0));
        elements.add(barcode("orderNo", 8, 35, 84, 22));
        elements.add(text("receiverName", 8, 62, 50, 8, 12, false, "LEFT", 1.2, 0));
        elements.add(text("receiverPhone", 60, 62, 32, 8, 12, false, "LEFT", 1.2, 0));
        elements.add(text("receiverAddress", 8, 72, 84, 14, 10, false, "LEFT", 1.3, 0));
        elements.add(text("goodsName", 8, 90, 84, 12, 10, false, "LEFT", 1.2, 0));
        elements.add(text("totalAmount", 8, 106, 45, 10, 14, true, "LEFT", 1.2, 0));
        elements.add(text("senderName", 55, 106, 37, 10, 9, false, "RIGHT", 1.2, 0));
        elements.add(text("remark", 8, 120, 84, 10, 9, false, "LEFT", 1.2, 0));
        elements.add(fixedText("感谢惠顾 · THANK YOU", 8, 136, 84, 8, 9,
                false, "CENTER", 1.2, 0));

        return elements;
    }

    private LabelElementDTO text(String fieldName, double x, double y, double width, double height,
                                 int fontSize, boolean bold, String align, double lineSpacing, int rotation) {
        LabelElementDTO el = new LabelElementDTO();
        el.setElementType("TEXT");
        el.setFieldName(fieldName);
        fillLayout(el, x, y, width, height, fontSize, bold, align, lineSpacing, rotation);
        return el;
    }

    private LabelElementDTO fixedText(String fixedText, double x, double y, double width, double height,
                                      int fontSize, boolean bold, String align, double lineSpacing, int rotation) {
        LabelElementDTO el = new LabelElementDTO();
        el.setElementType("FIXED_TEXT");
        el.setFixedText(fixedText);
        fillLayout(el, x, y, width, height, fontSize, bold, align, lineSpacing, rotation);
        return el;
    }

    private void fillLayout(LabelElementDTO el, double x, double y, double width, double height,
                            int fontSize, boolean bold, String align, double lineSpacing, int rotation) {
        el.setX(BigDecimal.valueOf(x));
        el.setY(BigDecimal.valueOf(y));
        el.setWidth(BigDecimal.valueOf(width));
        el.setHeight(BigDecimal.valueOf(height));
        el.setFontSize(fontSize);
        el.setFontName(DEFAULT_FONT);
        el.setBold(bold);
        el.setAlign(align);
        el.setLineSpacing(BigDecimal.valueOf(lineSpacing));
        el.setRotation(rotation);
    }

    private LabelElementDTO barcode(String fieldName, double x, double y, double width, double height) {
        LabelElementDTO el = new LabelElementDTO();
        el.setElementType("BARCODE");
        el.setFieldName(fieldName);
        el.setX(BigDecimal.valueOf(x));
        el.setY(BigDecimal.valueOf(y));
        el.setWidth(BigDecimal.valueOf(width));
        el.setHeight(BigDecimal.valueOf(height));
        el.setBarcodeFormat("CODE_128");
        el.setRotation(0);
        return el;
    }
}
