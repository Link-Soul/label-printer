import axios from 'axios';

/**
 * 后端 API 根路径：默认 /api（开发环境由 Vite 代理，生产环境由 Nginx 等反向代理）。
 * 可通过 VITE_API_BASE 环境变量覆盖，例如 http://localhost:8080/api。
 */
export const API_BASE = (import.meta.env.VITE_API_BASE || '/api').replace(/\/+$/, '');

const service = axios.create({
  baseURL: API_BASE,
  timeout: 60000,
});

service.interceptors.response.use(
  async (response) => {
    const config = response.config || {};
    if (config.responseType === 'blob') {
      const contentType = response.headers['content-type'] || '';
      // 下载接口失败时后端返回 JSON（被包装成 Blob），解析出真实错误信息
      if (contentType.includes('application/json')) {
        let msg = '请求失败';
        try {
          const text = await response.data.text();
          const json = JSON.parse(text);
          msg = json.msg || msg;
        } catch (e) {
          // ignore parse error
        }
        return Promise.reject(new Error(msg));
      }
      return response;
    }
    const res = response.data;
    if (res && res.code === 1) {
      return res.data;
    }
    const msg = (res && res.msg) || '请求失败';
    return Promise.reject(new Error(msg));
  },
  async (error) => {
    let msg = error.message || '网络错误';
    const data = error.response && error.response.data;
    if (data instanceof Blob) {
      // 下载接口 HTTP 非 2xx 时，错误体也可能是 JSON Blob
      try {
        const text = await data.text();
        const json = JSON.parse(text);
        if (json && json.msg) {
          msg = json.msg;
        }
      } catch (e) {
        // ignore
      }
    } else if (data && data.msg) {
      msg = data.msg;
    }
    return Promise.reject(new Error(msg));
  }
);

export default service;
