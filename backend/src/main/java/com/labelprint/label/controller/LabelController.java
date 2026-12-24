package com.labelprint.label.controller;

import com.labelprint.common.PageResult;
import com.labelprint.common.Result;
import com.labelprint.label.domain.form.LabelTemplateAddForm;
import com.labelprint.label.domain.form.LabelTemplateQueryForm;
import com.labelprint.label.domain.form.LabelTemplateUpdateForm;
import com.labelprint.label.domain.vo.LabelTemplateVO;
import com.labelprint.label.service.LabelPrintService;
import com.labelprint.label.service.LabelTemplateService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.util.List;
import java.util.Map;

/**
 * 面单打印 Controller。
 *
 * <p>说明：开源最小演示版不包含登录与权限体系；生产环境请自行在网关或拦截器中接入鉴权。</p>
 */
@RestController
@RequestMapping("/label")
public class LabelController {

    @Resource
    private LabelTemplateService labelTemplateService;

    @Resource
    private LabelPrintService labelPrintService;

    // ==================== 模板管理 ====================

    @PostMapping("/template/query")
    public Result<PageResult<LabelTemplateVO>> queryTemplatePage(@RequestBody(required = false) LabelTemplateQueryForm queryForm) {
        return labelTemplateService.queryPage(queryForm);
    }

    @GetMapping("/template/detail/{id}")
    public Result<LabelTemplateVO> getTemplateDetail(@PathVariable Long id) {
        return Result.ok(labelTemplateService.getTemplateVO(id));
    }

    @PostMapping("/template/add")
    public Result<String> addTemplate(@RequestBody @Valid LabelTemplateAddForm addForm) {
        return labelTemplateService.add(addForm);
    }

    @PostMapping("/template/update")
    public Result<String> updateTemplate(@RequestBody @Valid LabelTemplateUpdateForm updateForm) {
        return labelTemplateService.update(updateForm);
    }

    @GetMapping("/template/delete/{id}")
    public Result<String> deleteTemplate(@PathVariable Long id) {
        return labelTemplateService.delete(id);
    }

    @PostMapping("/template/batchDelete")
    public Result<String> batchDeleteTemplate(@RequestBody List<Long> idList) {
        return labelTemplateService.batchDelete(idList);
    }

    @GetMapping("/template/list")
    public Result<List<Map<String, Object>>> listTemplates() {
        return Result.ok(labelTemplateService.listForSelect());
    }

    // ==================== 数据源（@LabelDataSource） ====================

    @GetMapping("/datasource/list")
    public Result<List<Map<String, Object>>> listDataSources() {
        return Result.ok(labelTemplateService.getDataSources());
    }

    @GetMapping("/datasource/fields")
    public Result<List<Map<String, String>>> getDataSourceFields(@RequestParam String beanName,
                                                                 @RequestParam String methodName) {
        return Result.ok(labelTemplateService.getDataSourceFields(beanName, methodName));
    }

    // ==================== 字体 ====================

    @GetMapping("/font/list")
    public Result<List<String>> listFonts() {
        return Result.ok(labelPrintService.listAvailableFonts());
    }

    // ==================== 打印 ====================

    /**
     * 批量生成面单 PDF：请求体为业务 ID 字符串数组，响应为 application/pdf 文件流。
     */
    @PostMapping("/print/generate/{templateId}")
    public void generate(@PathVariable String templateId,
                         @RequestBody(required = false) List<String> ids,
                         HttpServletResponse response) {
        labelPrintService.print(templateId, ids, response);
    }
}
