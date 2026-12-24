package com.labelprint.label.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.labelprint.label.domain.entity.LabelTemplateEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 面单模板 DAO。
 */
@Mapper
public interface LabelTemplateDao extends BaseMapper<LabelTemplateEntity> {
}
