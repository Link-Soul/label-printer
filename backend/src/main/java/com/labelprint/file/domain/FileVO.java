package com.labelprint.file.domain;

import lombok.Data;

/**
 * 文件上传/预览返回对象。
 */
@Data
public class FileVO {

    private Long fileId;

    private String fileName;

    private Long fileSize;

    private String fileKey;

    private String fileType;

    /** 文件预览 URL（/api/file/view/{fileId}） */
    private String fileUrl;
}
