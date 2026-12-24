package com.labelprint.file.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件元数据实体，对应表 t_file。
 */
@Data
@TableName("t_file")
public class FileEntity {

    @TableId(type = IdType.AUTO)
    private Long fileId;

    /** 文件夹类型：6 = 面单图片 */
    private Integer folderType;

    /** 原始文件名 */
    private String fileName;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 存储 Key（磁盘文件名，UUID + 扩展名） */
    private String fileKey;

    /** 文件类型（扩展名，小写不带点） */
    private String fileType;

    private LocalDateTime createTime;
}
