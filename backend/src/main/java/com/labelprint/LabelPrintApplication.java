package com.labelprint;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 面单打印服务启动类。
 *
 * <p>独立开源版本：Spring Boot 2.7.x + Java 8 字节码，可在 JDK 8 ~ 21 上运行。</p>
 */
@SpringBootApplication
@MapperScan("com.labelprint.**.dao")
public class LabelPrintApplication {

    public static void main(String[] args) {
        SpringApplication.run(LabelPrintApplication.class, args);
    }
}
