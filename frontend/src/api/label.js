import service, { API_BASE } from './request';

/**
 * 面单模板 / 数据源 / 字体 / 打印 / 上传 API。
 */
export const labelApi = {
  // ===== 模板管理 =====
  queryTemplatePage: (param) => service.post('/label/template/query', param),
  getTemplateDetail: (id) => service.get(`/label/template/detail/${id}`),
  addTemplate: (param) => service.post('/label/template/add', param),
  updateTemplate: (param) => service.post('/label/template/update', param),
  deleteTemplate: (id) => service.get(`/label/template/delete/${id}`),
  batchDeleteTemplate: (idList) => service.post('/label/template/batchDelete', idList),
  getTemplateList: () => service.get('/label/template/list'),

  // ===== 数据源（@LabelDataSource 扫描） =====
  getDataSources: () => service.get('/label/datasource/list'),
  getDataSourceFields: (beanName, methodName) =>
    service.get('/label/datasource/fields', { params: { beanName, methodName } }),

  // ===== 字体 =====
  getFontList: () => service.get('/label/font/list'),

  // ===== 打印（返回 PDF Blob 响应） =====
  generatePdf: (templateId, ids) =>
    service.post(`/label/print/generate/${templateId}`, ids, { responseType: 'blob' }),

  // ===== 图片上传（folder=6 表示面单图片） =====
  uploadImage: (file, folder = 6) => {
    const formData = new FormData();
    formData.append('file', file);
    return service.post('/file/upload', formData, { params: { folder } });
  },
};

/**
 * 根据文件 ID 构造预览地址（优先使用 fileId，避免前后端不同源时的路径问题）。
 */
export function fileViewUrl(fileId) {
  if (fileId === undefined || fileId === null || fileId === '') {
    return '';
  }
  return `${API_BASE}/file/view/${fileId}`;
}

/**
 * 兼容后端返回的相对/绝对 URL。
 */
export function resolveFileUrl(url) {
  if (!url) {
    return '';
  }
  if (/^(https?:)?\/\//i.test(url)) {
    return url;
  }
  if (url.startsWith('/')) {
    return url;
  }
  return `${API_BASE}/${url.replace(/^\/+/, '')}`;
}
