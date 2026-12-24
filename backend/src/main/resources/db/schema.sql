-- H2 建表脚本（默认演示数据库，MySQL 兼容模式）
-- 生产环境使用 MySQL 时，请改用 backend/sql/mysql-schema.sql

CREATE TABLE IF NOT EXISTS t_label_template
(
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_id       VARCHAR(64)  NOT NULL,
    name              VARCHAR(128) NOT NULL,
    description       VARCHAR(512),
    paper_orientation VARCHAR(16)  NOT NULL DEFAULT 'PORTRAIT',
    paper_width       DECIMAL(10, 2) NOT NULL DEFAULT 100.00,
    paper_height      DECIMAL(10, 2) NOT NULL DEFAULT 100.00,
    paper_unit        VARCHAR(8)   NOT NULL DEFAULT 'mm',
    root_entity_class VARCHAR(256),
    data_source       VARCHAR(256),
    template_config   CLOB,
    background_config VARCHAR(512),
    enabled           TINYINT DEFAULT 1,
    deleted_flag      TINYINT NOT NULL DEFAULT 0,
    create_time       DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time       DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_label_template_template_id ON t_label_template (template_id);

CREATE TABLE IF NOT EXISTS t_file
(
    file_id     BIGINT AUTO_INCREMENT PRIMARY KEY,
    folder_type INT NOT NULL,
    file_name   VARCHAR(200),
    file_size   BIGINT,
    file_key    VARCHAR(200) NOT NULL,
    file_type   VARCHAR(50)  NOT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_file_key ON t_file (file_key);
CREATE INDEX IF NOT EXISTS idx_file_folder_type ON t_file (folder_type);
