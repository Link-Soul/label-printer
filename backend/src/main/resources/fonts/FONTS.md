# 内置字体说明

为让最小演示版开箱即可生成中文面单，仓库内置了以下开源字体（均为 SIL Open Font License 1.1 授权）：

| 枚举名称 | 普通版文件 | 加粗版文件 | 上游项目 |
| --- | --- | --- | --- |
| 思源黑体（简体） | `SourceHanSansSC-Regular.ttf` | `SourceHanSansSC-Bold.ttf` | [Source Han Sans](https://github.com/adobe-fonts/source-han-sans) |
| Noto Sans KR | `NotoSansKR.ttf` | `NotoSansKR-Bold.ttf` | [Noto CJK](https://github.com/notofonts/noto-cjk) |
| Nanum Gothic | `NanumGothic.ttf` | `NanumGothic-Bold.ttf` | [Nanum Fonts](https://github.com/naver/nanumfont) |

## 如何新增字体

1. 将 `.ttf` 字体文件放入本目录（`backend/src/main/resources/fonts/`）；
2. 在 `LabelFontEnum` 中登记字体名称、普通版文件名、加粗版文件名（无加粗版可填 `null`，会回退普通版）；
3. 重启后端，设计器字体下拉会自动出现新字体。

> 请确保新增字体的授权允许再分发；并注意 PDFBox 对字体的要求（推荐 TrueType `.ttf`）。
