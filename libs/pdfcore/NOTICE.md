# pdfcore · 来源与边界

- 上游：MJ PDF 的 `AndroidPdfViewer/android-pdf-viewer` 模块（https://gitlab.com/mudlej_android/mj_pdf_reader），commit `0039d8556414a5231fcf0900101256f4f0ca8860`
- 上游血脉：barteksc/AndroidPdfViewer（Apache-2.0）→ MJ PDF 重写（GPL-3.0）
- 许可：见 LICENSE-upstream（以 GPL-3.0 发布）
- 收入范围：全部 152 个 Java 源文件，即 `PDFView` 画布、分页装载、渲染队列与缓存、手势（平移/捏合/双击）、文字选中与搜索、缩略预览、自动裁边、夜间模式、链接跳转
- 明确未收入：MJ PDF 的 `app` 模块（书架、阅读器 Activity、设置、注释与签名的界面流程）——这部分阅图全部自写
- 说明：本模块本身没有 Activity，`PDFView` 只是一个 View，界面外壳由宿主决定
