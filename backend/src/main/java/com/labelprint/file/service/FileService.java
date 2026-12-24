package com.labelprint.file.service;

import com.labelprint.common.BusinessException;
import com.labelprint.config.AppProperties;
import com.labelprint.file.dao.FileDao;
import com.labelprint.file.domain.FileEntity;
import com.labelprint.file.domain.FileVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 最小文件服务：本地磁盘存储 + t_file 元数据。
 *
 * <p>面单图片只接受 jpg/jpeg/png/gif，最大 5MB；PDF 引擎与模板富化只信任文件 ID，
 * 不接受外部 URL，避免 SSRF。</p>
 */
@Slf4j
@Service
public class FileService {

    /** 面单图片文件夹类型，与前端 FILE_FOLDER_TYPE_ENUM.LABEL 保持一致 */
    public static final int FOLDER_TYPE_LABEL = 6;

    /** 单张图片最大字节数 5MB */
    private static final long MAX_IMAGE_BYTES = 5L * 1024L * 1024L;

    private static final Set<String> ALLOWED_IMAGE_EXT =
            new HashSet<>(Arrays.asList("jpg", "jpeg", "png", "gif"));

    @Resource
    private FileDao fileDao;

    @Resource
    private AppProperties appProperties;

    /**
     * 上传面单图片。
     */
    public FileVO upload(MultipartFile file, Integer folderType) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.trim().isEmpty()) {
            originalName = "image";
        }
        // 去掉浏览器可能带上的路径部分，只保留文件名
        int slash = Math.max(originalName.lastIndexOf('/'), originalName.lastIndexOf('\\'));
        if (slash >= 0) {
            originalName = originalName.substring(slash + 1);
        }
        String ext = extractExtension(originalName);
        if (!ALLOWED_IMAGE_EXT.contains(ext)) {
            throw new BusinessException("仅支持 jpg / jpeg / png / gif 图片");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new BusinessException("单张图片不能超过 5MB");
        }

        String fileKey = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path root = uploadRoot();
        try {
            Files.createDirectories(root);
            Path target = root.resolve(fileKey).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("非法的文件路径");
            }
            file.transferTo(target.toFile());
        } catch (IOException e) {
            log.error("保存上传文件失败: {}", fileKey, e);
            throw new BusinessException("保存文件失败", e);
        }

        FileEntity entity = new FileEntity();
        entity.setFolderType(folderType != null ? folderType : FOLDER_TYPE_LABEL);
        entity.setFileName(originalName);
        entity.setFileSize(file.getSize());
        entity.setFileKey(fileKey);
        entity.setFileType(ext);
        entity.setCreateTime(LocalDateTime.now());
        fileDao.insert(entity);

        return toVO(entity);
    }

    public FileEntity getFileById(Long fileId) {
        if (fileId == null) {
            return null;
        }
        return fileDao.selectById(fileId);
    }

    public FileVO getFileVO(Long fileId) {
        FileEntity entity = getFileById(fileId);
        return entity == null ? null : toVO(entity);
    }

    /**
     * 读取文件字节（仅按 fileKey 从上传根目录读取，禁止路径穿越）。
     */
    public byte[] readBytes(FileEntity file) {
        if (file == null || file.getFileKey() == null) {
            throw new BusinessException("文件不存在");
        }
        Path root = uploadRoot();
        Path target = root.resolve(file.getFileKey()).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException("非法的文件路径");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException e) {
            log.error("读取文件失败: fileId={}, fileKey={}", file.getFileId(), file.getFileKey(), e);
            throw new BusinessException("读取文件失败", e);
        }
    }

    /**
     * 文件预览地址：/api/file/view/{fileId}。
     */
    public String getViewUrl(Long fileId) {
        String prefix = appProperties.getFileViewPrefix();
        if (prefix == null || prefix.isEmpty()) {
            prefix = "/api/file/view/";
        }
        return prefix.endsWith("/") ? prefix + fileId : prefix + "/" + fileId;
    }

    public String resolveContentType(String ext) {
        if (ext == null) {
            return "application/octet-stream";
        }
        String lower = ext.toLowerCase(Locale.ROOT);
        if ("jpg".equals(lower) || "jpeg".equals(lower)) {
            return "image/jpeg";
        }
        if ("png".equals(lower)) {
            return "image/png";
        }
        if ("gif".equals(lower)) {
            return "image/gif";
        }
        return "application/octet-stream";
    }

    private FileVO toVO(FileEntity entity) {
        FileVO vo = new FileVO();
        vo.setFileId(entity.getFileId());
        vo.setFileName(entity.getFileName());
        vo.setFileSize(entity.getFileSize());
        vo.setFileKey(entity.getFileKey());
        vo.setFileType(entity.getFileType());
        vo.setFileUrl(getViewUrl(entity.getFileId()));
        return vo;
    }

    private Path uploadRoot() {
        String dir = appProperties.getUploadDir();
        if (dir == null || dir.trim().isEmpty()) {
            dir = "./data/uploads";
        }
        return Paths.get(dir).toAbsolutePath().normalize();
    }

    private String extractExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
