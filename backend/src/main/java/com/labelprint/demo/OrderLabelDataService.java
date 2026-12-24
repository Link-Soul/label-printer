package com.labelprint.demo;

import com.labelprint.label.annotation.LabelDataSource;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 演示数据源：内置 6 条订单数据（订单号 1001 ~ 1006），零数据库依赖，开箱即可打印。
 *
 * <p>接入真实业务时，照此写法新建自己的 Service 即可：
 * 方法必须是 public、入参 List&lt;String&gt;、返回 List&lt;T&gt;，方法上加 @LabelDataSource，
 * 返回类型 T 上加 @LabelData。设计器会自动发现它。</p>
 */
@Service("orderLabelDataService")
public class OrderLabelDataService {

    private static final Map<String, OrderLabelDTO> ORDERS = new LinkedHashMap<>();

    static {
        ORDERS.put("1001", order("ORD20260001", "张三", "13800138000",
                "浙江省杭州市西湖区文三路 100 号", "演示发货仓", "无线蓝牙耳机 × 2", "¥ 199.00",
                "易碎品，请轻拿轻放", "2026-12-24"));
        ORDERS.put("1002", order("ORD20260002", "李四", "13900139000",
                "上海市浦东新区世纪大道 200 号", "演示发货仓", "机械键盘 × 1", "¥ 329.00",
                "工作日送货", "2026-12-24"));
        ORDERS.put("1003", order("ORD20260003", "王五", "13700137000",
                "广东省深圳市南山区科技南路 18 号", "演示发货仓", "智能手表 × 1", "¥ 899.00",
                "贵重物品，请当面签收", "2026-12-24"));
        ORDERS.put("1004", order("ORD20260004", "赵六", "13600136000",
                "北京市朝阳区建国路 88 号", "演示发货仓", "移动电源 × 3", "¥ 267.00",
                "需要签收", "2026-12-24"));
        ORDERS.put("1005", order("ORD20260005", "孙七", "13500135000",
                "四川省成都市武侯区人民南路 66 号", "演示发货仓", "蓝牙音箱 × 1", "¥ 149.00",
                "送货前请电话联系", "2026-12-24"));
        ORDERS.put("1006", order("ORD20260006", "周八", "13400134000",
                "江苏省南京市鼓楼区中山北路 12 号", "演示发货仓", "运动手环 × 2", "¥ 398.00",
                "周末派送", "2026-12-24"));
    }

    /**
     * 根据订单 ID 列表返回面单数据；未知 ID 会被忽略。
     */
    @LabelDataSource("演示订单数据（内置订单号 1001-1006）")
    public List<OrderLabelDTO> listByIds(List<String> ids) {
        List<OrderLabelDTO> result = new ArrayList<>();
        if (ids == null) {
            return result;
        }
        for (String id : ids) {
            if (id == null) {
                continue;
            }
            OrderLabelDTO dto = ORDERS.get(id.trim());
            if (dto != null) {
                result.add(dto);
            }
        }
        return result;
    }

    private static OrderLabelDTO order(String orderNo, String receiverName, String receiverPhone,
                                       String receiverAddress, String senderName, String goodsName,
                                       String totalAmount, String remark, String shipDate) {
        OrderLabelDTO dto = new OrderLabelDTO();
        dto.setOrderNo(orderNo);
        dto.setReceiverName(receiverName);
        dto.setReceiverPhone(receiverPhone);
        dto.setReceiverAddress(receiverAddress);
        dto.setSenderName(senderName);
        dto.setGoodsName(goodsName);
        dto.setTotalAmount(totalAmount);
        dto.setRemark(remark);
        dto.setShipDate(shipDate);
        return dto;
    }
}
