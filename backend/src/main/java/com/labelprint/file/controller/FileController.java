package com.labelprint.file.controller;

import com.labelprint.common.BusinessException;
import com.labelprint.common.Result;
import com.labelprint.file.domain.FileEntity;
import com.labelprint.file.domain.FileVO;
import com.labelprint.file.service.FileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.util.concurrent.TimeUnit;

/**
 * 文件上传与预览接口（面单设计器背景图 / 图片元素使用）。
 */
@Slf4j
@RestController
@RequestMapping("/file")
public class FileController {

    @Resource
    private FileService fileService;

    @PostMapping("/upload")
    public Result<FileVO> upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam(value = "folder", defaultValue = "6") Integer folder) {
        return Result.ok(fileService.upload(file, folder));
    }

    @GetMapping("/view/{fileId}")
    public ResponseEntity<byte[]> view(@PathVariable Long fileId) {
        FileEntity file = fileService.getFileById(fileId);
        if (file == null) {
            return ResponseEntity.notFound().build();
        }
        try {
            byte[] bytes = fileService.readBytes(file);
            HttpHeaders headers = new HttpHeaders();
            MediaType mediaType = MediaType.parseMediaType(fileService.resolveContentType(file.getFileType()));
            headers.setContentType(mediaType);
            headers.setCacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).getHeaderValue());
            return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
        } catch (BusinessException e) {
            log.warn("预览文件失败: fileId={}, msg={}", fileId, e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }
}
