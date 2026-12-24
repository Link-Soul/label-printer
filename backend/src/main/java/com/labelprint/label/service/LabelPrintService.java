package com.labelprint.label.service;

import com.labelprint.common.BusinessException;
import com.labelprint.config.AppProperties;
import com.labelprint.label.annotation.LabelDataSource;
import com.labelprint.label.domain.dto.LabelTemplateDTO;
import com.labelprint.label.domain.entity.LabelFontEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URLEncoder;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 面单打印服务：编排「获取模板 → 通过 @LabelDataSource 解析数据 → 调用 PDF 引擎生成 → 写入响应」。
 */
@Slf4j
@Service
public class LabelPrintService {

    @Resource
    private LabelTemplateService labelTemplateService;

    @Resource
    private LabelPdfEngine labelPdfEngine;

    @Resource
    private ApplicationContext applicationContext;

    @Resource
    private AppProperties appProperties;

    /**
     * 核心接口：传入模板ID + 业务ID列表 → 生成多页 PDF 写入响应。
     */
    public void print(String templateId, List<String> ids, HttpServletResponse response) {
        LabelTemplateDTO template = labelTemplateService.getTemplate(templateId);
        if (template == null) {
            throw new BusinessException("模板不存在或已禁用: " + templateId);
        }

        // 批量数量上限，避免生成过多页面耗尽内存
        int maxPrintSize = appProperties.getMaxPrintSize();
        if (ids != null && ids.size() > maxPrintSize) {
            log.warn("单次打印数量超限: templateId={}, count={}, max={}", templateId, ids.size(), maxPrintSize);
            throw new BusinessException("单次打印数量超过上限(" + maxPrintSize + "): 当前 " + ids.size());
        }

        List<Map<String, Object>> dataList = resolveDataSourceData(template.getDataSource(), ids);
        byte[] pdfBytes = labelPdfEngine.generateBatch(template, dataList);

        String fileName = buildFileName(template);
        try {
            writePdfResponse(response, pdfBytes, fileName);
        } catch (IOException e) {
            log.error("写入PDF响应失败: {}", fileName, e);
            throw new BusinessException("PDF 响应写入失败: " + fileName, e);
        }
    }

    /**
     * 通过模板的 dataSource 字段解析并获取数据。
     * dataSource 格式: "beanName.methodName"。
     */
    private List<Map<String, Object>> resolveDataSourceData(String dataSource, List<String> ids) {
        if (dataSource == null || dataSource.trim().isEmpty()) {
            throw new BusinessException("模板未配置数据源");
        }
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("打印ID列表不能为空");
        }
        String[] parts = dataSource.split("\\.", 2);
        if (parts.length != 2) {
            throw new BusinessException("数据源格式错误，应为 beanName.methodName: " + dataSource);
        }
        String beanName = parts[0];
        String methodName = parts[1];

        Object bean;
        try {
            bean = applicationContext.getBean(beanName);
        } catch (BeansException e) {
            throw new BusinessException("数据源 Bean 不存在: " + dataSource);
        }

        Method targetMethod = findDataSourceMethod(bean.getClass(), methodName);
        if (targetMethod == null) {
            throw new BusinessException("数据源方法不存在或未标注 @LabelDataSource: " + dataSource);
        }

        try {
            Object result = targetMethod.invoke(bean, ids);
            if (!(result instanceof List)) {
                throw new BusinessException("数据源方法返回值不是 List: " + dataSource);
            }
            List<?> dtoList = (List<?>) result;
            if (dtoList == null || dtoList.isEmpty()) {
                throw new BusinessException("数据源未查询到数据: " + dataSource);
            }
            return convertToMaps(dtoList);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用数据源方法失败: {}", dataSource, e);
            throw new BusinessException("调用数据源方法失败: " + dataSource, e);
        }
    }

    /**
     * 在 Bean 类中查找被 @LabelDataSource 标注的数据源方法。
     * 要求：public、接收 List 参数、返回 List&lt;T&gt;（T 标注 @LabelData）。
     */
    private Method findDataSourceMethod(Class<?> beanClass, String methodName) {
        Class<?> searchClass = beanClass;
        while (searchClass != null && searchClass.getSimpleName().contains("$$")) {
            searchClass = searchClass.getSuperclass();
        }
        if (searchClass == null) {
            return null;
        }
        for (Method method : searchClass.getDeclaredMethods()) {
            if (method.getAnnotation(LabelDataSource.class) == null) {
                continue;
            }
            if (!method.getName().equals(methodName)) {
                continue;
            }
            if (!Modifier.isPublic(method.getModifiers())) {
                continue;
            }
            Class<?>[] paramTypes = method.getParameterTypes();
            if (paramTypes.length != 1 || !List.class.isAssignableFrom(paramTypes[0])) {
                continue;
            }
            if (labelTemplateService.extractWayBillDtoClass(method) == null) {
                continue;
            }
            return method;
        }
        log.warn("数据源方法 {} 未标注 @LabelDataSource 或签名不合法，拒绝调用: {}", methodName, searchClass.getName());
        return null;
    }

    /**
     * 将数据源 DTO 列表转换为 Map 列表，key 为字段名，value 为字段值的字符串形式。
     */
    private List<Map<String, Object>> convertToMaps(List<?> dtoList) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object dto : dtoList) {
            Map<String, Object> fieldData = new LinkedHashMap<>();
            Class<?> clazz = dto.getClass();
            while (clazz != null && clazz != Object.class) {
                for (Field field : clazz.getDeclaredFields()) {
                    if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())) {
                        continue;
                    }
                    try {
                        field.setAccessible(true);
                        Object value = field.get(dto);
                        fieldData.put(field.getName(), value != null ? value.toString() : "");
                    } catch (Exception ignored) {
                        // 单字段读取失败不影响其他字段
                    }
                }
                clazz = clazz.getSuperclass();
            }
            result.add(fieldData);
        }
        return result;
    }

    /**
     * 列出 classpath:/fonts/ 目录下的可用字体。
     */
    public List<String> listAvailableFonts() {
        return LabelFontEnum.listNames();
    }

    private String buildFileName(LabelTemplateDTO template) {
        String name = template.getName() != null ? template.getName() : "label";
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return name + "_" + timestamp;
    }

    private void writePdfResponse(HttpServletResponse response, byte[] pdfBytes, String fileName) throws IOException {
        response.setContentType("application/pdf");
        response.setCharacterEncoding("utf-8");
        // 注意：使用 String 编码重载，兼容 JDK 8（URLEncoder.encode(String, Charset) 需要 JDK 10+）
        String encodedName = URLEncoder.encode(fileName, "UTF-8").replaceAll("\\+", "%20");
        response.setHeader("Content-disposition", "attachment;filename=" + encodedName + ".pdf");
        response.setHeader("Access-Control-Expose-Headers", "Content-disposition");
        response.setContentLength(pdfBytes.length);
        response.getOutputStream().write(pdfBytes);
        response.getOutputStream().flush();
    }
}
