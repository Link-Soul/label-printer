/**
 * 将后端返回的 PDF Blob 响应保存为文件，文件名优先取 Content-Disposition。
 */
export function downloadPdfResponse(response, fallbackName = 'labels.pdf') {
  const disposition =
    response.headers['content-disposition'] || response.headers['Content-Disposition'] || '';
  let filename = fallbackName;
  const match = /filename=([^;]+)/i.exec(disposition);
  if (match && match[1]) {
    try {
      filename = decodeURIComponent(match[1].trim().replace(/^"|"$/g, '').replace(/\+/g, ' '));
    } catch (e) {
      filename = match[1].trim();
    }
  }
  const blob = new Blob([response.data], { type: 'application/pdf' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
