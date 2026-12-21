# 阅图 · Sheetpad

离线打开图纸与 PDF 的 Android 阅读器。**不联网、不要权限、不要账号。**

> Offline DWG / DXF / PDF viewer for Android. No network, no permissions, no account.

> 本项目的 CAD 内核来自 **[虹图 CAD](https://github.com/wch887292/hongtu-cad)**，PDF 内核来自 **[MJ PDF](https://gitlab.com/mudlej_android/mj_pdf_reader)**。感谢两位作者以 GPL-3.0 开源。

## 定位

工地上、车里、机房里面看图纸，最怕的是：打开慢、弹广告、要登录、图纸被传到别人服务器。
Sheetpad 只做一件事——把本地的一张图纸、一页 PDF，立刻画出来。

- **完全离线**：应用不声明 `INTERNET` 权限，系统层面就没有联网能力
- **图纸与 PDF 通吃**：DWG / DXF 走 LibreDWG 解析，PDF 走独立渲染管线
- **按图框翻页**：自动识别图纸里的图框，像 PDF 页一样切换
- **大图不卡**：空间索引 + 视口裁剪，几十万实体的总图也能拖动

## 路线图

| 阶段 | 内容 | 状态 |
|---|---|---|
| M1 | DWG/DXF 只读查看、双指缩放、图框分页、深色模式 | 内核已就位，界面待写 |
| M2 | PDF 打开与翻页，与图纸共用阅读器交互 | 内核已就位，PDFium 待编译 |
| M3 | 缩略图首页、最近记录、批量打开 | 规划中 |
| M4 | 测量、图层开关（只读语义内） | 待定 |

## 内核组成

仓库只收解析与渲染能力，**不含任何上游界面代码**，界面全部自写：

| 模块 | 内容 | 来源 |
|---|---|---|
| `libs/cadcore` | DWG（LibreDWG JNI，含预编译 so）、DXF 读写、图元与几何模型、画布 View | 虹图 CAD |
| `libs/pdfium` | PDFium 的 JNI 绑定 | MJ PDF |
| `libs/pdfcore` | PDF 渲染视图、手势、文字选中与搜索、缩略预览 | MJ PDF |

取舍清单、已知缺口与待补项见 **[docs/kernel/INTEGRATION.md](docs/kernel/INTEGRATION.md)**。

## 技术栈

- Kotlin + 原生 View（不做 Compose，保持包体和启动速度）
- DWG 由预编译的 LibreDWG JNI 解析，不需要 NDK 重建
- Canvas 2D 绘制，视口裁剪
- 目标：`minSdk 24`，ABI `arm64-v8a` / `armeabi-v7a`

## 构建

```bash
./gradlew :libs:cadcore:assembleDebug :libs:pdfcore:assembleDebug
```

需要 Android SDK（compileSdk 36）。PDF 部分要先把 PDFium 的 `libmodpdfium.so` 放进 `libs/pdfium/src/main/libs/<abi>/`，见集成说明。

## 致谢

这个项目不是从零开始的，大部分难啃的骨头是别人先啃下来的：

- **[虹图 CAD / CadTouch](https://github.com/wch887292/hongtu-cad)**（`wch887292/hongtu-cad`）——**本项目 CAD 内核的来源**。`libs/cadcore` 里的 DWG JNI 桥、自研 DXF 引擎、图元与几何模型、画布上的平移缩放与捕捉，都是原作者写的；连划好 ABI、交叉编译好的 LibreDWG 原生库都是他留在仓库里的，省掉了整个 NDK 构建环节。GPL-3.0。
- **[MJ PDF](https://gitlab.com/mudlej_android/mj_pdf_reader)**（Mudlej）——**本项目 PDF 内核的来源**。`libs/pdfcore` 与 `libs/pdfium` 取自它的 `AndroidPdfViewer` 与 `PdfiumAndroid` 两个模块：分页装载、渲染队列与缓存、手势、文字选中、缩略预览都是它重写过的版本。GPL-3.0。
- **[barteksc/AndroidPdfViewer](https://github.com/barteksc/AndroidPdfViewer)** 与 **[barteksc/PdfiumAndroid](https://github.com/barteksc/PdfiumAndroid)** —— PDF 这条线最早的地基，MJ PDF 的模块也是从它们长出来的。Apache-2.0。
- **[GNU LibreDWG](https://www.gnu.org/software/libredwg/)** —— DWG 解析引擎，整个格式支持的地基。DWG 是闭源格式，能读它全靠这个项目二十多年的逆向工作。
- **[CleanCAD Viewer](https://github.com/june690602-blip/opendwg)**（`june690602-blip/opendwg`）—— 最初的内核起点与设计参照：空间索引、图框聚类、XCLIP 穿越填充的裁剪思路都值得学。M1 的"按图框翻页"计划从这里借聚类逻辑。GPL-3.0。
- **[Open CAD Studio](https://github.com/HakanSeven12/OpenCADStudio)**（HakanSeven12）—— 交互与手势设计、安卓端工程组织上的重要参考，也证明了纯自研渲染方案在移动端是可行的。
- **AndroidX / Material Components** —— 基础框架与控件。
- **Noto Sans CJK / Noto Serif CJK**（思源黑体 / 思源宋体）—— 应用字体与图标字标。

还有那些把 DWG 二进制格式一点点写成文档的人，没有他们的笔记，上面这些代码都无从谈起。

## 许可

GNU General Public License v3.0，见 [LICENSE](LICENSE)。

本项目是 [hongtu-cad](https://github.com/wch887292/hongtu-cad)（CAD 内核）与 [mj_pdf_reader](https://gitlab.com/mudlej_android/mj_pdf_reader)（PDF 内核）的衍生作品，
并使用 [GNU LibreDWG](https://www.gnu.org/software/libredwg/)；三者均为 GPL-3.0（PDF 上游血脉含 Apache-2.0 部分），
因此本项目整体以 GPL-3.0 分发。二次分发时请保留同样的许可与源码可得性。

DWG 是 Autodesk 的商标，本项目与 Autodesk 无关。
