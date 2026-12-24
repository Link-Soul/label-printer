package com.labelprint.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 面单服务自有配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    /** 上传图片本地存储目录 */
    private String uploadDir = "./data/uploads";

    /** 返回给前端/第三方调用方的文件预览 URL 前缀 */
    private String fileViewPrefix = "/api/file/view/";

    /** 扫描 @LabelDataSource 的包前缀 */
    private String scanPackage = "com.labelprint";

    /** 单次批量打印上限 */
    private int maxPrintSize = 1000;
}
