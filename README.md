# 阅图 · Sheetpad

离线打开图纸与 PDF 的 Android 阅读器。**不联网、不要权限、不要账号。**

> Offline DWG / DXF / PDF viewer for Android. No network, no permissions, no account.

> 本项目站在 **CleanCAD Viewer** 的肩膀上。没有原作者的 GPL-3.0 开源，就没有阅图。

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
| M1 | DWG/DXF 只读查看、双指缩放、图框分页、深色模式 | 规划中 |
| M2 | PDF 打开与翻页，与图纸共用阅读器交互 | 规划中 |
| M3 | 缩略图首页、最近记录、批量打开 | 规划中 |
| M4 | 测量、图层开关（只读语义内） | 待定 |

## 技术栈

- Kotlin + 原生 View（不做 Compose，保持包体和启动速度）
- C/C++ 通过 NDK 桥接 LibreDWG 解析 DWG
- Canvas 2D 绘制，空间索引做视口裁剪
- 目标：`minSdk 24`，ABI 覆盖 `arm64-v8a` / `armeabi-v7a` / `x86_64`

## 构建

```bash
git submodule update --init --recursive   # LibreDWG
./gradlew :app:assembleDebug
```

需要 Android SDK、NDK 与 CMake，以及 PATH 上的 Perl（LibreDWG 构建用）。

## 致谢

这个项目不是从零开始的，大部分难啃的骨头是别人先啃下来的：

- **[CleanCAD Viewer](https://github.com/june690602-blip/opendwg)**（`june690602-blip/opendwg`）——**本项目的起点与原 CAD 内核来源**。DWG 解码与 JNI 序列化、空间索引、图框聚类、XCLIP 部分穿越填充的几何裁剪，这些都是原作者一个人写完并以 GPL-3.0 开源的。感谢他，也感谢他愿意让后来者直接站上去。
- **[GNU LibreDWG](https://www.gnu.org/software/libredwg/)** —— DWG 解析引擎，整个格式支持的地基。DWG 是闭源格式，能读它全靠这个项目二十多年的逆向工作。
- **[Open CAD Studio](https://github.com/HakanSeven12/OpenCADStudio)**（HakanSeven12）—— 交互与手势设计、安卓端工程组织上的重要参考，也证明了纯 Rust/Kotlin 方案在移动端是可行的。
- **AndroidX / Material Components** —— 基础框架与控件。
- **Noto Sans CJK / Noto Serif CJK**（思源黑体 / 思源宋体）—— 应用字体与图标字标。

还有那些把 DWG 二进制格式一点点写成文档的人，没有他们的笔记，上面这些代码都无从谈起。

## 许可

GNU General Public License v3.0，见 [LICENSE](LICENSE)。

本项目是 [june690602-blip/opendwg](https://github.com/june690602-blip/opendwg)（CleanCAD Viewer）的衍生作品，
并使用 [GNU LibreDWG](https://www.gnu.org/software/libredwg/)；两者均为 GPL-3.0，
因此本项目整体以 GPL-3.0 分发。二次分发时请保留同样的许可与源码可得性。

DWG 是 Autodesk 的商标，本项目与 Autodesk 无关。
