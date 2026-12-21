# 内核集成说明

阅图的仓库里只放**解析与渲染能力**，不放任何上游的界面。界面（首页、顶栏、工具条、页签、面板）全部由本项目自己写。

```
libs/
├─ cadcore/   DWG + DXF + 几何模型 + 画布      来源：虹图 CAD
├─ pdfium/    PDFium 的 JNI 绑定              来源：MJ PDF（上游血脉 barteksc/PdfiumAndroid）
└─ pdfcore/   PDF 渲染视图 / 手势 / 文字层     来源：MJ PDF（上游血脉 barteksc/AndroidPdfViewer）
```

## 一、来源与版本

| 模块 | 上游 | commit | 许可 |
|---|---|---|---|
| `cadcore` | https://github.com/wch887292/hongtu-cad | `9afa2037` | GPL-3.0 |
| `pdfium` | https://gitlab.com/mudlej_android/mj_pdf_reader | `0039d855` | GPL-3.0 |
| `pdfcore` | 同上（`AndroidPdfViewer` 模块） | `0039d855` | GPL-3.0 |

三者都是 GPL-3.0，与本项目一致，可以合并分发；各自的原始许可文本保留在模块目录下的 `LICENSE-upstream`。

## 二、收入了什么

### cadcore（11 个 Kotlin 文件 + 预编译 LibreDWG）

| 文件 | 作用 | 阅图怎么用 |
|---|---|---|
| `io/DwgBridge.kt` | LibreDWG 的 JNI 入口 | 打开 `.dwg` |
| `io/DxfReader.kt` / `DxfWriter.kt` | 自研 DXF 读写 | 打开 `.dxf`；导出留给 M4 |
| `io/CadFileIo.kt` | 从 `Uri` 取流、判定格式、分派解析 | 接 SAF 选择器 |
| `io/ArchiveBook.kt` | ZIP / RAR / 7Z 内逐层浏览，只解点到的那一张 | 工程图打包分发场景 |
| `io/PdfUnderlay.kt` | PDF 当底图 | 描图 / 对照 |
| `model/CadModel.kt`、`model/Geometry.kt` | 图元、图层、包围盒、几何工具 | 全项目的基础数据结构 |
| `render/CadRenderer.kt`、`render/AciColors.kt` | 画布绘制与 ACI 调色 | 画图 |
| `view/CadView.kt` | 画布 View：绘制、平移缩放、捕捉、命中测试、绘图工具状态机 | 直接当看图控件用；绘图工具不暴露入口即可 |

`src/main/jniLibs/{arm64-v8a,armeabi-v7a}/libredwg_jni.so` 是上游交叉编译好的 LibreDWG 0.13.3 + JNI（13MB / 11MB），**本仓库不需要 NDK 重建 DWG 部分**。

### pdfcore（152 个 Java 文件）

`PDFView` 是纯 View，没有 Activity。收入的是：分页装载、渲染队列与位图缓存、平移/捏合/双击手势、文字选中与全文搜索、页面缩略预览、自动裁边、夜间反色、链接跳转。

### pdfium（7 个 Java + C++ 桥）

`PdfiumCore` / `PdfDocument` 与 `src/main/jni/*.cpp`，含上游增补的大纲、注释、表单、图像区域、分块渲染。

## 三、明确丢掉了什么

| 丢弃 | 原因 |
|---|---|
| 虹图 `MainActivity.kt` | 蓝色 Toolbar + 14 个文字按钮的整条工具条、菜单、状态栏拼装，全部不要 |
| 虹图 `ui/LayerDialog.kt`、`ui/ArchiveBrowserDialog.kt` | BottomSheet 图层面板与压缩包浏览器，交互由阅图重做 |
| 虹图 `res/layout`、`res/menu`、`res/values` | 布局、菜单、蓝色主题与配色 |
| MJ PDF `app` 模块 | 书架首页、阅读器 Activity、设置页、注释/签名/表单的整套流程 |
| MJ PDF `macrobenchmark` | 性能基准，跟产品无关 |

## 四、已知缺口（动手写界面前必须知道）

1. **PDFium 的 `.so` 还没有。** MJ 的仓库只提交了 JNI 桥与头文件，PDFium 本体要用 depot_tools 按上游 `SETUP.md` 编译（数小时、约 20GB），产物放 `libs/pdfium/src/main/libs/<abi>/libmodpdfium.so`。在补上之前，`pdfcore` 能编译通过，但一打开 PDF 就 `UnsatisfiedLinkError`。
   - 备选：先用系统 `PdfRenderer` 顶一层同签名实现跑通界面，等 PDFium 编好再替换。
2. **没有 `app` 模块。** 界面我们自己写，现在是空仓库状态，`./gradlew` 只会产出三个 aar。
3. **未做编译验证。** 搭建这次集成的机器上没有 Android SDK/NDK，`libs/*` 的 build.gradle 是按上游的参数（AGP 9.1.0 / Kotlin 2.4.0 / Gradle 9.5.0 / compileSdk 36 / minSdk 23–24）照抄的，第一次真机构建大概率还要修几处依赖与 namespace 冲突。
4. **图框分页没有。** 虹图没有 CleanCAD 那种 `SheetClusterer`，M1 的"按图框翻页"得自己实现，或从 CleanCAD（GPL-3.0）借聚类逻辑。
5. **画布带了绘图能力。** `CadView` 里存着直线/多段线/矩形/圆/圆弧/文字/移动/复制/旋转/偏移的整套状态机。只读定位下不暴露入口即可，但要注意撤销栈与文档脏标记别在只读路径里被触发。

## 五、致谢顺序

代码来源是本文件第一节的两家：**虹图 CAD** 提供了 DWG 与 DXF 这条线，**MJ PDF** 提供了 PDF 这条线；再往前是 GNU LibreDWG 与 barteksc 的两个库。CleanCAD Viewer 是原计划的内核起点，现在退为设计参照——README 里已经按这个关系改写。
