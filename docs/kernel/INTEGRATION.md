# 内核说明

需求只有"看图纸 + 看 PDF + 导出 + 打印"，所以内核也只留这些。功能边界与验收标准见 [../SPEC.md](../SPEC.md)。

```
libs/
├─ cadcore/   DWG/DXF 解析 + 几何模型 + 画布 + 导出 PDF     来源：虹图 CAD
└─ pdfview/   PDF 查看 + 自由缩放 + 打印 + 共享             自写（系统 PdfRenderer）
```

## 一、cadcore

- 上游：https://github.com/wch887292/hongtu-cad，commit `9afa2037`，GPL-3.0
- 收入：`io/`（DWG JNI 桥、DXF 读、压缩包 IO、PDF 底图）、`model/`、`render/`、`view/CadView.kt`，以及自己写的 `export/PdfExporter.kt`
- 未收入：`MainActivity`、`ui/*`、`res/*` —— 界面全部自写
- `src/main/jniLibs/**/libredwg_jni.so` 是上游编好的 LibreDWG 0.13.3 + JNI，**不需要 NDK 重建**

已满足的需求：图层 `visible/locked`、测量（两点距离、三点面积）、对象捕捉、自由缩放。

## 二、pdfview

自写模块，不依赖任何第三方 PDF 库：

| 文件 | 作用 |
|---|---|
| `PdfSource.kt` | 数据源接口：页数、页面尺寸、把某页的某矩形画进位图 |
| `SystemPdfSource.kt` | 基于系统 `PdfRenderer`；处理"provider 给的是管道不是文件"的情况 |
| `PdfPageView.kt` | 画布：自由缩放（0.6×～20×）、双击切换、两层位图保证放大清晰 |
| `PdfPrinter.kt` | `PrintDocumentAdapter`，PDF 字节流直传打印目标，矢量不降质 |
| `PdfShare.kt` | `FileProvider` + `ACTION_SEND`，不需要存储权限 |

不再打包 PDFium：`libs/pdfium`、`libs/pdfcore` 已移除（历史提交里还有）。原因记录在 SPEC：只看 PDF 用不上文字层，而 PDFium 要自己编 20GB，收益不成比例。

## 三、待验证

- **没有编译过。** 搭建环境无 Android SDK，第一次真机构建需要修依赖。
- **性能未达标。** `CadView` 目前每帧全量遍历图元 + 每帧现算包围盒，20 万实体会掉帧，需要加空间索引与包围盒缓存（见 SPEC 的性能条目）。
- 打印服务检测、FileProvider 授权只能真机验证。
