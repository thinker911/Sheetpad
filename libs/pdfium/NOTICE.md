# pdfium · 来源与边界

- 上游：MJ PDF 内置的 PdfiumAndroid（https://gitlab.com/mudlej_android/mj_pdf_reader），commit `0039d8556414a5231fcf0900101256f4f0ca8860`
- 上游血脉：barteksc/PdfiumAndroid → MJ PDF 增补（大纲、注释、表单、图像区域、分块渲染）
- 许可：见 LICENSE-upstream
- 收入范围：`src/main/java/com/shockwave/pdfium`（PdfiumCore / PdfDocument 等 JNI 绑定）、`src/main/jni`（C++ 桥与 fpdf*.h 头文件）
- **注意**：PDFium 本体（libmodpdfium.a / 生成的 so）不在源码里，上游要求用 depot_tools 按 SETUP.md 自行编译，产物放 `src/main/libs/<abi>/libmodpdfium.so`。未放之前本模块只能编译、运行会 UnsatisfiedLinkError。
