package com.labelprint.label.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.oned.Code128Writer;
import com.labelprint.common.BusinessException;
import com.labelprint.common.PageResult;
import com.labelprint.common.Result;
import com.labelprint.config.AppProperties;
import com.labelprint.file.domain.FileEntity;
import com.labelprint.file.service.FileService;
import com.labelprint.label.annotation.LabelData;
import com.labelprint.label.annotation.LabelDataSource;
import com.labelprint.label.annotation.LabelFieldDesc;
import com.labelprint.label.domain.dto.LabelElementDTO;
import com.labelprint.label.domain.dto.LabelTemplateDTO;
import com.labelprint.label.domain.entity.LabelElementTypeEnum;
import com.labelprint.label.domain.entity.LabelTemplateEntity;
import com.labelprint.label.dao.LabelTemplateDao;
import com.labelprint.label.domain.form.LabelTemplateAddForm;
import com.labelprint.label.domain.form.LabelTemplateQueryForm;
import com.labelprint.label.domain.form.LabelTemplateUpdateForm;
import com.labelprint.label.domain.vo.LabelTemplateVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 面单模板服务：模板 CRUD、模板 JSON 富化、@LabelDataSource 数据源扫描与字段推导。
 */
@Slf4j
@Service
public class LabelTemplateService {

    private static final long MAX_PAGE_SIZE = 200L;

    @Resource
    private LabelTemplateDao labelTemplateDao;

    @Resource
    private ApplicationContext applicationContext;

    @Resource
    private FileService fileService;

    @Resource
    private AppProperties appProperties;

    @Resource
    private ObjectMapper objectMapper;

    // ==================== DB CRUD ====================

    public Result<PageResult<LabelTemplateVO>> queryPage(LabelTemplateQueryForm queryForm) {
        LabelTemplateQueryForm query = queryForm == null ? new LabelTemplateQueryForm() : queryForm;
        long pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 10L : query.getPageSize();
        if (pageSize > MAX_PAGE_SIZE) {
            pageSize = MAX_PAGE_SIZE;
        }

        LambdaQueryWrapper<LabelTemplateEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(LabelTemplateEntity::getDeletedFlag, false);
        if (hasText(query.getTemplateId())) {
            wrapper.like(LabelTemplateEntity::getTemplateId, query.getTemplateId().trim());
        }
        if (hasText(query.getName())) {
            wrapper.like(LabelTemplateEntity::getName, query.getName().trim());
        }
        if (query.getEnabled() != null) {
            wrapper.eq(LabelTemplateEntity::getEnabled, query.getEnabled());
        }
        wrapper.orderByDesc(LabelTemplateEntity::getId);

        Page<LabelTemplateEntity> page = new Page<>(pageNum, pageSize);
        Page<LabelTemplateEntity> resultPage = labelTemplateDao.selectPage(page, wrapper);

        List<LabelTemplateVO> voList = new ArrayList<>();
        for (LabelTemplateEntity entity : resultPage.getRecords()) {
            voList.add(toVO(entity));
        }
        return Result.ok(new PageResult<>(voList, resultPage.getTotal(), pageNum, pageSize));
    }

    public LabelTemplateVO getTemplateVO(Long id) {
        LabelTemplateEntity entity = labelTemplateDao.selectById(id);
        if (entity == null || Boolean.TRUE.equals(entity.getDeletedFlag())) {
            throw new BusinessException("模板未找到");
        }
        return toVO(entity);
    }

    public Result<String> add(LabelTemplateAddForm addForm) {
        LabelTemplateEntity exist = selectByTemplateId(addForm.getTemplateId());
        if (exist != null) {
            return Result.error("templateId 已存在");
        }
        LabelTemplateEntity entity = new LabelTemplateEntity();
        BeanUtils.copyProperties(addForm, entity);
        applyDefaults(entity);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        labelTemplateDao.insert(entity);
        return Result.ok();
    }

    public Result<String> update(LabelTemplateUpdateForm updateForm) {
        LabelTemplateEntity entity = labelTemplateDao.selectById(updateForm.getId());
        if (entity == null || Boolean.TRUE.equals(entity.getDeletedFlag())) {
            return Result.error("数据不存在");
        }
        LabelTemplateEntity updateEntity = new LabelTemplateEntity();
        BeanUtils.copyProperties(updateForm, updateEntity);
        // templateId 是打印调用唯一引用，不允许修改
        updateEntity.setId(entity.getId());
        updateEntity.setTemplateId(entity.getTemplateId());
        updateEntity.setCreateTime(entity.getCreateTime());
        updateEntity.setUpdateTime(LocalDateTime.now());
        // deletedFlag 不由前端传入，避免误改
        updateEntity.setDeletedFlag(null);
        labelTemplateDao.updateById(updateEntity);
        return Result.ok();
    }

    public Result<String> delete(Long id) {
        LabelTemplateEntity entity = labelTemplateDao.selectById(id);
        if (entity == null || Boolean.TRUE.equals(entity.getDeletedFlag())) {
            return Result.error("数据不存在");
        }
        // 逻辑删除，保留记录以便审计/恢复
        LabelTemplateEntity updateEntity = new LabelTemplateEntity();
        updateEntity.setId(id);
        updateEntity.setDeletedFlag(true);
        updateEntity.setUpdateTime(LocalDateTime.now());
        labelTemplateDao.updateById(updateEntity);
        return Result.ok();
    }

    public Result<String> batchDelete(List<Long> idList) {
        if (idList == null || idList.isEmpty()) {
            return Result.ok();
        }
        labelTemplateDao.update(null, Wrappers.<LabelTemplateEntity>lambdaUpdate()
                .in(LabelTemplateEntity::getId, idList)
                .eq(LabelTemplateEntity::getDeletedFlag, false)
                .set(LabelTemplateEntity::getDeletedFlag, true)
                .set(LabelTemplateEntity::getUpdateTime, LocalDateTime.now()));
        return Result.ok();
    }

    // ==================== 查询 ====================

    public List<LabelTemplateDTO> listAllTemplates() {
        List<LabelTemplateEntity> dbTemplates = selectEnabledTemplates();
        List<LabelTemplateDTO> all = new ArrayList<>();
        for (LabelTemplateEntity entity : dbTemplates) {
            all.add(entityToDTO(entity));
        }
        return all;
    }

    /**
     * 供前端打印页下拉选择使用（轻量，不含元素配置）。
     */
    public List<Map<String, Object>> listForSelect() {
        List<LabelTemplateEntity> templates = selectEnabledTemplates();
        List<Map<String, Object>> result = new ArrayList<>();
        for (LabelTemplateEntity t : templates) {
            Map<String, Object> m = new LinkedHashMap<>();
            // 注意：打印接口的 templateId 是业务标识（字符串），不是数据库主键
            m.put("id", t.getTemplateId());
            m.put("name", t.getName());
            m.put("paperOrientation", t.getPaperOrientation());
            m.put("paperWidth", t.getPaperWidth());
            m.put("paperHeight", t.getPaperHeight());
            m.put("paperUnit", t.getPaperUnit());
            m.put("rootEntityClass", t.getRootEntityClass());
            result.add(m);
        }
        return result;
    }

    public LabelTemplateDTO getTemplate(String templateId) {
        if (templateId == null) {
            return null;
        }
        LabelTemplateEntity entity = selectByTemplateId(templateId);
        if (entity == null || Boolean.FALSE.equals(entity.getEnabled()) || Boolean.TRUE.equals(entity.getDeletedFlag())) {
            return null;
        }
        return entityToDTO(entity);
    }

    // ==================== 模板 JSON 富化 ====================

    /**
     * 解析模板配置 JSON，为每个 IMAGE 元素按 imageFileId 反查 t_file 并回填展示 URL。
     * 仅用于返回前端预览，不写回存储（存储里只保留 imageFileId）。
     */
    private String enrichTemplateConfig(String templateConfig) {
        if (!hasText(templateConfig)) {
            return templateConfig;
        }
        try {
            List<LabelElementDTO> elements = parseElements(templateConfig);
            boolean changed = false;
            for (LabelElementDTO element : elements) {
                if (LabelElementTypeEnum.IMAGE.getValue().equals(element.getElementType())
                        && hasText(element.getImageFileId())) {
                    String url = resolveImageUrl(element.getImageFileId());
                    if (url != null) {
                        element.setImageUrl(url);
                        changed = true;
                    }
                }
            }
            return changed ? objectMapper.writeValueAsString(elements) : templateConfig;
        } catch (Exception e) {
            log.warn("富化模板图片URL失败: {}", templateConfig, e);
            return templateConfig;
        }
    }

    /**
     * 按 t_file 主键 id 反查文件并生成展示 URL；仅允许面单文件夹类型，维持 SSRF 边界。
     */
    private String resolveImageUrl(String imageFileId) {
        try {
            Long fileId = Long.valueOf(imageFileId);
            FileEntity file = fileService.getFileById(fileId);
            if (file == null) {
                return null;
            }
            if (!Integer.valueOf(FileService.FOLDER_TYPE_LABEL).equals(file.getFolderType())) {
                return null;
            }
            return fileService.getViewUrl(file.getFileId());
        } catch (Exception e) {
            log.warn("解析图片URL失败: fileId={}", imageFileId, e);
            return null;
        }
    }

    private LabelTemplateVO toVO(LabelTemplateEntity entity) {
        LabelTemplateVO vo = new LabelTemplateVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setTemplateConfig(enrichTemplateConfig(vo.getTemplateConfig()));
        return vo;
    }

    private LabelTemplateDTO entityToDTO(LabelTemplateEntity entity) {
        LabelTemplateDTO dto = new LabelTemplateDTO();
        dto.setId(entity.getTemplateId());
        dto.setName(entity.getName());
        dto.setDescription(entity.getDescription());
        dto.setPaperOrientation(entity.getPaperOrientation());
        dto.setPaperWidth(entity.getPaperWidth());
        dto.setPaperHeight(entity.getPaperHeight());
        dto.setPaperUnit(entity.getPaperUnit());
        dto.setRootEntityClass(entity.getRootEntityClass());
        dto.setDataSource(entity.getDataSource());
        if (hasText(entity.getTemplateConfig())) {
            try {
                dto.setElements(parseElements(entity.getTemplateConfig()));
            } catch (Exception e) {
                log.warn("解析模板元素JSON失败: {}", entity.getTemplateId(), e);
                dto.setElements(Collections.<LabelElementDTO>emptyList());
            }
        } else {
            dto.setElements(Collections.<LabelElementDTO>emptyList());
        }
        return dto;
    }

    private List<LabelElementDTO> parseElements(String templateConfig) throws Exception {
        return objectMapper.readValue(templateConfig, new TypeReference<List<LabelElementDTO>>() {
        });
    }

    // ==================== 数据源（@LabelDataSource）扫描 ====================

    /**
     * 扫描所有标注了 @LabelDataSource 的方法，返回可用数据源列表。
     * 只收 public、方法上带 @LabelDataSource、返回 List&lt;T&gt; 且 T 标注 @LabelData 的方法。
     */
    public List<Map<String, Object>> getDataSources() {
        List<Map<String, Object>> result = new ArrayList<>();
        String scanPackage = appProperties.getScanPackage();
        for (String beanName : applicationContext.getBeanDefinitionNames()) {
            Class<?> beanClass;
            try {
                beanClass = resolveBeanClass(beanName);
            } catch (Exception e) {
                continue;
            }
            if (beanClass == null || !beanClass.getName().startsWith(scanPackage)) {
                continue;
            }
            for (Method method : beanClass.getDeclaredMethods()) {
                if (method.getAnnotation(LabelDataSource.class) == null) {
                    continue;
                }
                if (!Modifier.isPublic(method.getModifiers())) {
                    continue;
                }
                Class<?> dtoClass = extractWayBillDtoClass(method);
                if (dtoClass == null) {
                    continue;
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("beanName", beanName);
                m.put("methodName", method.getName());
                m.put("dtoClassName", dtoClass.getName());
                m.put("dtoSimpleName", dtoClass.getSimpleName());
                m.put("description", method.getAnnotation(LabelDataSource.class).value());
                result.add(m);
            }
        }
        result.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                String ka = a.get("beanName") + "." + a.get("methodName");
                String kb = b.get("beanName") + "." + b.get("methodName");
                return ka.compareTo(kb);
            }
        });
        return result;
    }

    /**
     * 从方法返回类型 List&lt;T&gt; 中提取 T；T 上必须标注 @LabelData 才生效。
     * 打印路径（LabelPrintService）与字段推导路径共用此校验，保证双方契约一致。
     */
    public Class<?> extractWayBillDtoClass(Method method) {
        if (method == null || !Modifier.isPublic(method.getModifiers())) {
            return null;
        }
        Type genericReturnType = method.getGenericReturnType();
        if (!(genericReturnType instanceof ParameterizedType)) {
            return null;
        }
        ParameterizedType paramType = (ParameterizedType) genericReturnType;
        if (!(paramType.getRawType() instanceof Class)) {
            return null;
        }
        if (!List.class.isAssignableFrom((Class<?>) paramType.getRawType())) {
            return null;
        }
        Type[] actualArgs = paramType.getActualTypeArguments();
        if (actualArgs.length > 0 && actualArgs[0] instanceof Class) {
            Class<?> dtoClass = (Class<?>) actualArgs[0];
            if (dtoClass.isAnnotationPresent(LabelData.class)) {
                return dtoClass;
            }
        }
        return null;
    }

    /**
     * 根据数据源方法（beanName.methodName）返回其 DTO 的字段列表，作为可绑定字段。
     * 字段集合直接由被 @LabelDataSource 标注方法的返回类型推导，不信任前端传入的类名。
     */
    public List<Map<String, String>> getDataSourceFields(String beanName, String methodName) {
        List<Map<String, String>> fields = new ArrayList<>();
        Method method = findAnnotatedMethod(beanName, methodName);
        if (method == null) {
            log.warn("未找到数据源方法: {}.{}", beanName, methodName);
            return fields;
        }
        Class<?> dtoClass = extractWayBillDtoClass(method);
        if (dtoClass == null) {
            log.warn("数据源方法返回类型非法: {}.{}", beanName, methodName);
            return fields;
        }
        for (Field field : dtoClass.getDeclaredFields()) {
            if (field.isSynthetic()) {
                continue;
            }
            LabelFieldDesc desc = field.getAnnotation(LabelFieldDesc.class);
            Map<String, String> m = new LinkedHashMap<>();
            m.put("fieldName", field.getName());
            m.put("alias", desc != null ? desc.value() : field.getName());
            m.put("description", desc != null ? desc.value() : "");
            m.put("order", String.valueOf(desc != null ? desc.order() : 0));
            // 示例值：设计器里文本/条码展示优先用，让预览与真实数据约一致
            String previewValue = desc != null ? desc.previewValue() : "";
            m.put("previewValue", previewValue);
            // 该示例值的 CODE128 模块数（与打印引擎同用 ZXing），供前端做条码宽度"可逆换算"
            m.put("barcodeModules", String.valueOf(computeBarcodeModules(previewValue)));
            fields.add(m);
        }
        return fields;
    }

    /**
     * 计算示例值的 CODE128 模块数（含起始 / 编码 / 校验 / 终止符，不含静区）。
     */
    private int computeBarcodeModules(String value) {
        if (!hasText(value)) {
            return 0;
        }
        try {
            return new Code128Writer().encode(value).length;
        } catch (Exception e) {
            // 预览值不是合法的 CODE128 字符（如中文）时跳过换算，设计器保持原宽即可
            log.debug("示例值无法编码为 CODE128，跳过模块数计算: value={}", value);
            return 0;
        }
    }

    /**
     * 按 beanName + methodName 找到被 @LabelDataSource 标注的 public 数据源方法。
     */
    private Method findAnnotatedMethod(String beanName, String methodName) {
        Class<?> beanClass;
        try {
            beanClass = resolveBeanClass(beanName);
        } catch (Exception e) {
            return null;
        }
        if (beanClass == null) {
            return null;
        }
        for (Method method : beanClass.getDeclaredMethods()) {
            if (method.getAnnotation(LabelDataSource.class) == null) {
                continue;
            }
            if (!Modifier.isPublic(method.getModifiers())) {
                continue;
            }
            if (method.getName().equals(methodName)) {
                return method;
            }
        }
        return null;
    }

    /**
     * 解析 Bean 的原始类：剥离 Spring CGLIB 代理。
     */
    private Class<?> resolveBeanClass(String beanName) {
        Class<?> beanClass = applicationContext.getType(beanName);
        while (beanClass != null && beanClass.getSimpleName().contains("$$")) {
            beanClass = beanClass.getSuperclass();
        }
        return beanClass;
    }

    // ==================== 基础查询/默认值 ====================

    private LabelTemplateEntity selectByTemplateId(String templateId) {
        if (templateId == null) {
            return null;
        }
        return labelTemplateDao.selectOne(Wrappers.<LabelTemplateEntity>lambdaQuery()
                .eq(LabelTemplateEntity::getTemplateId, templateId)
                .eq(LabelTemplateEntity::getDeletedFlag, false)
                .last("LIMIT 1"));
    }

    private List<LabelTemplateEntity> selectEnabledTemplates() {
        return labelTemplateDao.selectList(Wrappers.<LabelTemplateEntity>lambdaQuery()
                .eq(LabelTemplateEntity::getEnabled, true)
                .eq(LabelTemplateEntity::getDeletedFlag, false)
                .orderByDesc(LabelTemplateEntity::getId));
    }

    private void applyDefaults(LabelTemplateEntity entity) {
        if (entity.getEnabled() == null) {
            entity.setEnabled(true);
        }
        if (entity.getPaperOrientation() == null) {
            entity.setPaperOrientation("PORTRAIT");
        }
        if (entity.getPaperUnit() == null) {
            entity.setPaperUnit("mm");
        }
        if (entity.getPaperWidth() == null) {
            entity.setPaperWidth(new BigDecimal("100"));
        }
        if (entity.getPaperHeight() == null) {
            entity.setPaperHeight(new BigDecimal("100"));
        }
        if (entity.getDeletedFlag() == null) {
            entity.setDeletedFlag(false);
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
