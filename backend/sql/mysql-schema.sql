-- MySQL 5.7+ / 8.x 建库建表脚本
-- 首次启动后 DataInitializer 会自动写入一张默认演示模板（表为空时）

CREATE DATABASE IF NOT EXISTS `label_print`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;

USE `label_print`;

CREATE TABLE IF NOT EXISTS `t_label_template`
(
    `id`                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `template_id`       VARCHAR(64)  NOT NULL COMMENT '模板唯一标识',
    `name`              VARCHAR(128) NOT NULL COMMENT '模板名称',
    `description`       VARCHAR(512)          DEFAULT NULL COMMENT '模板描述',
    `paper_orientation` VARCHAR(16)  NOT NULL DEFAULT 'PORTRAIT' COMMENT '纸张方向: PORTRAIT竖版 LANDSCAPE横版',
    `paper_width`       DECIMAL(10, 2) NOT NULL DEFAULT 100.00 COMMENT '纸张宽',
    `paper_height`      DECIMAL(10, 2) NOT NULL DEFAULT 100.00 COMMENT '纸张高',
    `paper_unit`        VARCHAR(8)   NOT NULL DEFAULT 'mm' COMMENT '纸张单位: mm/pt',
    `root_entity_class` VARCHAR(256)          DEFAULT NULL COMMENT '根实体类全限定名',
    `data_source`       VARCHAR(256)          DEFAULT NULL COMMENT '数据源方法引用 beanName.methodName',
    `template_config`   LONGTEXT              DEFAULT NULL COMMENT '模板配置JSON: 元素列表',
    `background_config` VARCHAR(512)          DEFAULT NULL COMMENT '画布背景图配置JSON(fileId/fileKey/opacity),仅设计器展示',
    `enabled`           TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用',
    `deleted_flag`      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除:0未删除 1已删除',
    `create_time`       DATETIME              DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_template_id` (`template_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COMMENT = '面单模板';

CREATE TABLE IF NOT EXISTS `t_file`
(
    `file_id`     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `folder_type` INT          NOT NULL COMMENT '文件夹类型: 6=面单图片',
    `file_name`   VARCHAR(200)          DEFAULT NULL COMMENT '原始文件名',
    `file_size`   BIGINT                DEFAULT NULL COMMENT '文件大小(字节)',
    `file_key`    VARCHAR(200) NOT NULL COMMENT '存储Key(磁盘文件名)',
    `file_type`   VARCHAR(50)  NOT NULL COMMENT '文件类型(扩展名)',
    `create_time` DATETIME              DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`file_id`),
    UNIQUE KEY `uk_file_key` (`file_key`),
    KEY `idx_folder_type` (`folder_type`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COMMENT = '文件元数据';
