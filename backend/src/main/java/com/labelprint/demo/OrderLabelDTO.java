package com.labelprint.demo;

import com.labelprint.label.annotation.LabelData;
import com.labelprint.label.annotation.LabelFieldDesc;
import lombok.Data;

/**
 * 演示订单面单数据对象。
 *
 * <p>标注 @LabelData 才会被识别为合法的面单数据源返回类型；
 * 字段上的 @LabelFieldDesc 定义设计器字段下拉的别名、排序与预览示例值。</p>
 */
@Data
@LabelData("演示订单面单数据")
public class OrderLabelDTO {

    @LabelFieldDesc(value = "订单号", order = 1, previewValue = "ORD20260001")
    private String orderNo;

    @LabelFieldDesc(value = "收件人", order = 2, previewValue = "张三")
    private String receiverName;

    @LabelFieldDesc(value = "收件电话", order = 3, previewValue = "13800138000")
    private String receiverPhone;

    @LabelFieldDesc(value = "收件地址", order = 4, previewValue = "浙江省杭州市西湖区文三路 100 号")
    private String receiverAddress;

    @LabelFieldDesc(value = "寄件人", order = 5, previewValue = "演示发货仓")
    private String senderName;

    @LabelFieldDesc(value = "商品名称", order = 6, previewValue = "无线蓝牙耳机 × 2")
    private String goodsName;

    @LabelFieldDesc(value = "订单金额", order = 7, previewValue = "¥ 199.00")
    private String totalAmount;

    @LabelFieldDesc(value = "备注", order = 8, previewValue = "易碎品，请轻拿轻放")
    private String remark;

    @LabelFieldDesc(value = "发货日期", order = 9, previewValue = "2026-12-24")
    private String shipDate;
}
