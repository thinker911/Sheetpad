# cadcore · 来源与边界

- 上游：https://github.com/wch887292/hongtu-cad（虹图 CAD / CadTouch），commit `9afa203703a439c51934d6bea56d6126bc05b812`
- 许可：GPL-3.0（见 LICENSE-upstream）
- 收入范围：`io/`（DWG JNI 桥、DXF 读、文件与压缩包 IO、PDF 底图）、`model/`（图元与几何）、`render/`（ACI 调色板、渲染器）、`view/CadView.kt`（画布：绘制、平移缩放、捕捉、命中测试）
- 明确未收入：`MainActivity.kt`、`ui/ArchiveBrowserDialog.kt`、`ui/LayerDialog.kt`、`res/layout`、`res/menu`、`res/values` —— 全部界面与交互外壳由阅图自己实现
- `src/main/jniLibs/**/libredwg_jni.so` 是上游交叉编译好的 LibreDWG 0.13.3 + JNI，直接沿用，本仓库不需要 NDK 重建
