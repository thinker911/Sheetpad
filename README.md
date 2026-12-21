# 阅图 · Sheetpad

离线看图纸与 PDF 的 Android 应用。**不联网、不要权限、不要账号。**

> Offline DWG / DXF / PDF viewer for Android. No network, no permissions, no account.

当前版本 **v1.0.04**（适应屏幕稳健化 + PDF 连续画布 + 系统打开/分享入口）

> CAD 内核来自 **[虹图 CAD](https://github.com/wch887292/hongtu-cad)**，感谢原作者以 GPL-3.0 开源。

## 做什么

工地上、车里、机房里面看图纸，最怕打开慢、弹广告、要登录、图纸被传到别人服务器。
阅图只做四件事：

- **看图纸**：DWG / DXF 打开即看，自由缩放，**按图层显示隐藏**，**测量距离与面积**
- **看 PDF**：自由缩放、翻页，与图纸共用一套画布交互
- **导出 PDF**：整张图缩到一页，白底矢量，A4 / A3 / A2 / A1 / A0 可选
- **共享与打印**：系统分享面板、系统打印，打印时 PDF 字节流直传，不重绘不降质

不联网：应用不声明 `INTERNET` 权限，系统层面就没有联网能力。

功能边界与验收标准见 **[docs/SPEC.md](docs/SPEC.md)**，界面定稿见 **[docs/UI.md](docs/UI.md)**。

## 路线图

| 阶段 | 内容 | 状态 |
|---|---|---|
| M1 | DWG/DXF 查看、自由缩放 | **已上**：`app` 里点开即看 |
| M2 | PDF 查看与自由缩放 | **已上**：单页 + 自由缩放 + 翻页 |
| M3 | 导出 PDF、共享、打印 | **已上**：CAD 导出整图一页；PDF 走系统打印 / 分享 |
| M4 | 首页、收藏、最近记录、多选导入 | **已上**（图框页签仍未做） |
| — | 大图性能：空间索引 | **已做**，20 万实体视口查询 2.05ms → 0.15ms |

## 内核组成

只收解析与渲染能力，不含任何上游界面代码：

| 模块 | 内容 | 来源 |
|---|---|---|
| `libs/cadcore` | DWG（LibreDWG JNI，含预编译 so）、DXF 读写、图元与几何模型、画布 View、导出 PDF | 虹图 CAD + 自写导出 |
| `libs/pdfview` | PDF 查看、自由缩放、打印适配器、共享 | 自写，基于系统 `PdfRenderer` |
| `app` | 界面（Compose）、文件库、导入 / 多选 / 收藏、三个查看界面 | 自写 |

细节见 **[docs/kernel/INTEGRATION.md](docs/kernel/INTEGRATION.md)**。

## 技术栈

- Kotlin；界面用 Compose（Material3），两块画布（CAD / PDF）仍是原生 View —— 手感与性能要自己控
- DWG 走预编译的 LibreDWG JNI，不需要 NDK 重建
- PDF 走系统 `PdfRenderer`，PDF 导出走系统 `PdfDocument`，**不打包任何第三方 PDF 库**
- 打印走 `PrintManager`，共享走 `FileProvider`
- `minSdk 24`，ABI `arm64-v8a` / `armeabi-v7a`

## 构建

```bash
# 内核
./gradlew :libs:cadcore:assembleDebug :libs:pdfview:assembleDebug
# 应用（APK 落在 app/build/outputs/apk/release/）
./gradlew :app:assembleRelease
# 宿主机上能跑的部分（DXF 解析、压缩包索引、列表逻辑）
./gradlew :libs:cadcore:testDebugUnitTest :app:testDebugUnitTest
```

需要 Android SDK（compileSdk 36）。`app` 的 release 直接用 debug 签名 —— 这是侧装工具，
不上商店，省一个密钥文件要管。

## 致谢

- **[虹图 CAD / CadTouch](https://github.com/wch887292/hongtu-cad)**（`wch887292/hongtu-cad`）—— **本项目 CAD 内核的来源**。`libs/cadcore` 里的 DWG JNI 桥、自研 DXF 引擎、图元与几何模型、画布的平移缩放与捕捉，都是原作者写的；连划好 ABI、交叉编译好的 LibreDWG 原生库都是他留在仓库里的，省掉了整个 NDK 构建环节。GPL-3.0。
- **[GNU LibreDWG](https://www.gnu.org/software/libredwg/)** —— DWG 解析引擎，整个格式支持的地基。DWG 是闭源格式，能读它全靠这个项目二十多年的逆向工作。
- **[CleanCAD Viewer](https://github.com/june690602-blip/opendwg)**（`june690602-blip/opendwg`）—— 设计参照：空间索引、图框聚类、XCLIP 穿越填充的裁剪思路。M4 的图框页签与性能优化计划从这里借。
- **[Open CAD Studio](https://github.com/HakanSeven12/OpenCADStudio)** —— 交互与手势设计的参考，也证明了纯自研渲染在移动端可行。
- **[MJ PDF](https://gitlab.com/mudlej_android/mj_pdf_reader)** / **[barteksc/AndroidPdfViewer](https://github.com/barteksc/AndroidPdfViewer)** —— PDF 这条线最初评估过，最终因为"只看 PDF"用不上文字层、而打包 PDFium 需要自行编译 Chromium 树，改用了系统引擎。它们的渲染分层与手势处理仍是本项目的参考。
- **AndroidX / Material Components**、**Noto Sans CJK / Noto Serif CJK**。

还有那些把 DWG 二进制格式一点点写成文档的人，没有他们的笔记，上面这些代码都无从谈起。

## 许可

GNU General Public License v3.0，见 [LICENSE](LICENSE)。

本项目是 [hongtu-cad](https://github.com/wch887292/hongtu-cad) 的衍生作品，并使用 [GNU LibreDWG](https://www.gnu.org/software/libredwg/)；两者均为 GPL-3.0，因此本项目整体以 GPL-3.0 分发。二次分发时请保留同样的许可与源码可得性。

DWG 是 Autodesk 的商标，本项目与 Autodesk 无关。
