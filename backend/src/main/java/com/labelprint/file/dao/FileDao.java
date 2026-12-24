package com.labelprint.file.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.labelprint.file.domain.FileEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 文件元数据 DAO。
 */
@Mapper
public interface FileDao extends BaseMapper<FileEntity> {
}
