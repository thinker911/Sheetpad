# 阅图 · Sheetpad

离线看图纸与 PDF 的 Android 应用。**不联网、不要权限、不要账号。**

> Offline DWG / DXF / PDF viewer for Android. No network, no permissions, no account.

当前版本 **v1.3.0**（闪电多视口墙线缺失修复正式版 + 缓存菜单选中态美化：离线布局视口合成（普通渲染与放大交互两条路径）不再按视口冻结层隐藏模型图层，与导出端 `exportInvisibleLayers`（连不可见层一并固化）的策略一致，解决全屋智能等多视口图纸重进闪电包后户型墙线、家具与轴网被误隐藏的问题——该修复在 v1.2.46 试验包真机验证“墙线回来了”；极速包生成前继续沿用 v1.2.45 的完整显示稳定门（画面可绘制、非转换中，且实体数/drawCalls/三角形连续 5 秒不变才打包，最长等待 60 秒），避免外部参照与块实例异步灌入时导出半成品。看图页缓存菜单当前项改为淡青胶囊底 + 细描边 + 圆角线性勾（方案 C），通用单选菜单同步统一。缓存格式与取景不变；**已生成过闪电包的旧图纸升级后需在缓存菜单手动「重新生成」一次**（旧包内固化的是旧离线合成脚本），或清除应用缓存后重进）

上一版 **v1.2.46**（闪电多视口“视口冻结”验证性修复与双端视口诊断：1.2.45 已证明完整显示并稳定 5.6 秒后生成的包重进仍缺右框墙线，且分片、图层、GPU 批次/索引、加载时序均正常，故本版在离线布局视口合成（普通渲染与放大交互两条路径）中**暂不按视口冻结层隐藏模型图层**，与导出参数 `exportInvisibleLayers`（连不可见层一并固化）保持一致，用于验证是否为 `frozenLayerIds` 解析/串视口导致建筑层被视口级隐藏；同时新增必出诊断——打包端在快照完成后输出 `acex-vp-src`（每个图纸布局各视口的图纸盒/模型盒、twist、冻结层数量与层名），离线端在 3.5/9 秒由定时器直接输出 `acex-vp`（视口提前返回原因、实际裁剪/物理盒、模型相机、冻结层、场景子对象数），不再依赖渲染回调。若本版墙线回归即确诊视口冻结；若仍缺，日志将指向视口裁剪变换或墙线图元类型。缓存格式、取景与其他链路不变，旧包需手动「重新生成」一次）

上一版 **v1.2.45**（闪电缓存生成时机改为“完整显示并稳定 5 秒后”：导出极速包时，在原有几何稳定与停手判定之后新增 `acex-gate` 完整显示门——轮询打开状态与渲染统计，要求可绘制、非转换/处理中、实体计数有效，且阶段/实体数/drawCalls/三角形连续 5 秒无变化才开始序列化打包，最长等待 60 秒后 best-effort 继续并记 `acex-gate-timeout`，异常记 `acex-gate-err`；手动「重新生成」与后台自动固化走同一判定，避免在外部参照/块实例仍异步灌入时导出半成品。离线内核新增 `acex-vp` 多视口合成只读诊断：模型场景上传后约 2.5 秒上报每个布局视口的图纸盒、逻辑裁剪盒与物理像素盒、模型相机中心/缩放、视口冻结图层名与数量、twist 以及 model/paper 场景子对象数，用于区分“打包时未到齐”与“几何已在 GPU 但右框视口被裁剪/视口级冻结”。不改缓存格式、取景与实际绘制逻辑；已存在的旧闪电包需在缓存菜单手动「重新生成」一次，才会按新的稳定门重建）

上一版 **v1.2.44**（闪电重进缺几何的加载完成态与落盘核对：针对“生成当场正常、退出重进缺墙线”，离线探针在 200/700ms 基础上增加 3/8/15 秒延迟复测，新增 `ly`（被隐藏图层名）、`grp`（paper/model 图层组与子对象数）、`scn`（paper/model/视口场景的网格、线段、点、顶点与索引总量）、`man`（chunk 模式、声明分片数/字节、各布局 chunkIds、已加载布局与分片清单），并通过 `acex-rt-err/acex-rt-rej` 上报分片加载或解码的异步错误；命中闪电包时 Kotlin 额外输出 `acex-disk`（落盘文件数/总字节、manifest 声明 chunk 数、0 字节与最小文件）。全部只读，不改渲染、取景、缓存格式与启用逻辑）

上一版 **v1.2.43**（闪电快照批次级只读取证：`acex-geo` 已证明打包瞬间源渲染场景计数与完整 Web 完全一致（16684/7891/8103/8252/1256/880553），本版继续在序列化与离线还原两端数同一口径的几何批次——导出极速包前新增 `acex-batch` 日志，递归报告快照产物 `layouts` 上的 `lineBatches/meshBatches` 批次数与 `positions/indices` 总量、产物顶层键及源 `cadScene` 批次；离线 `probe` 新增 `bm`（GPU 批次管理器 7 类批次表的容器数/几何量/索引数）与 `db`（反序列化布局批次长度）。打包端就偏少即序列化丢实例批次，两端一致但画面缺即离线绘制/图层/视口问题。纯诊断，不改取景、渲染与缓存格式）

上一版 **v1.2.42**（紧急修复 v1.2.41 前端脚本语法错误：几何探针误写成一个 `try` 接两个 `catch`，导致整包 JS 解析失败、Web 图纸无法加载；现将 `acex-geo` 探针拆为独立 `try/catch`，并以 ESM 方式做语法校验。探针仍为只读，导出极速包前输出 `acex-geo` 几何计数）

上一版 **v1.2.41**（闪电快照几何取证探针：导出极速包前，把活动场景的对象数 / 网格数 / 实例数 / 带几何数 / 绘制调用与三角形数打到 `acex-geo` 日志，用于和完整 Web 基线（16684 对象 / 7891 网格 / 8103 实例 / 8252 带几何）对照，判定快照是打包时几何未到齐还是序列化丢块；纯只读诊断，不改画面与取景）

上一版 **v1.2.40**（闪电缓存取景改用内核智能紧包围盒：fitBox 优先 `resolveSmartFitBox()` 实体紧盒，回退活动布局 `fitExtents`；日志 `acex-fitbox` 标注 `src=smart|layout` 与盒宽高、缩放）

上一版 **v1.2.37**（闪电缓存命中优先级修正：只要本地存在可用极速包，从列表/外部普通进入一律默认走闪电线路，全局「完整显示优先」与按图「记住完整 Web」不再拦截已有闪电包，仅在该图尚无闪电包时决定完整 Web 解析与后台自动固化；坏包自动回退、菜单本次手动切 Web、重建过程的一次性 `disableAcex` 仍优先。闪电包写盘成功后，默认闪电模式下自动清除该图历史 Web 记忆，手动重建出正确新包后返回重进不再被旧选择留在 Web。缓存菜单重建入口改为「闪电显示异常？重新生成」，设置页说明同步为仅影响无包图纸）

上一版 **v1.2.36**（闪电缓存取景修正与异步导出治理：打包时不再抓取可能正处于动画/手势中的瞬时相机，改为按活动布局的完整 `fitExtents`（本例全屋图纸为超宽图框）与离线渲染器同款 fit 公式居中并留 8% 边距，同时把该框统一写入 `meta.viewExtents`、活动布局 `fitExtents/savedView` 与 `viewState.fitBox`，避免离线端异步布局恢复用脏 `savedView` 二次覆盖；离线 runtime 识别 `fitBox` 直接整体适配。修复 `exportAcexPackage` 为 async 却被同步 `evaluateJavascript` 当成 `{}`/`unknown` 并在已成功后继续重试的问题：Promise 经结果桥回传真实成败，新增 8 分钟看门狗，成功/放弃/切内核时取消待发重试。ACEX 视图派生键升级为 `acex-fitbox-v3`，旧取景异常的极速包不再命中，DXF 物化缓存不重建）

上一版 **v1.2.35**（闪电缓存生成治理与失败可诊断：全局「完整显示优先」或该图已记住走 Web、且本次不是显式选闪电/手动重建时，首帧后不再自动固化极速包（含全局“手动极速包”模式）与失败重试，避免后台反复导出抢资源；全局完整优先下缓存菜单切「极速缓存」仅本次临时进入，不再清掉该图长期 Web 记忆（默认闪电优先时手动切回仍取消该图特殊记忆）；缓存菜单新增「重新生成极速缓存」，快照壳内先删旧包再以完整 Web 重开并在首帧后重建，完整 Web 内直接删包重导；导出失败时落盘前端原始返回与原生写盘原因（缺入口文件/路径被过滤/存储空间/目录移动），修复此前只显示笼统 `unknown`）

上一版 **v1.2.34**（按图记住打开方式 + 诊断日志落盘：在看图页缓存菜单把某张图切到「Web 转换缓存」后，按稳定源键记住该选择，以后仅该图默认走完整 Web；全局「完整显示优先」开关与单图记忆为“或”关系，设置页可一键清除全部已记住图纸。诊断日志由内存 30 行提升到 500 行并追加落盘到 `filesDir/diagnostics/cad-log.txt`（按体积截断），诊断面板新增「分享文件」，可回传完整 `acex-frame/frame-check/refit` 时序。闪电快照多视口取景的内核级强制对齐待完整落盘日志后在后续版本精修）

上一版 **v1.2.33**（打开方式可选：缓存设置新增「打开图纸时 = 闪电缓存优先 / 完整显示优先」。选“完整显示优先”后，从列表进入不再自动命中闪电快照，改走已缓存 DXF 的完整 Web 实时渲染；已生成极速包不删除，缓存菜单显式选“极速缓存”可本次临时进入，坏包自动回退优先级最高；命中决策写入 `acex skipped by preference` 日志）

上一版 **v1.2.32**（闪电缓存取景对齐尝试：打包写入当前相机 `viewState` 并升 `acex-currentview-v2` 强制重建；文件列表时间改为固定 `yyyy-MM-dd`。真机反馈部分多布局图纸快照取景仍偏小，故 v1.2.33 增加可永久走完整 Web 的打开偏好兜底，快照取景精修待 `frame-check` 诊断后继续）

上一试验版 **v1.2.31**（闪电快照取景诊断探针：前端构建后回传 `acex-frame` 活动布局/extents/viewExtents/各布局 fitExtents 与视口数；据此定位到 Paper 多视口下快照包围盒退化，由 v1.2.32 改为复用当前相机）

上一试验版 **v1.2.30**（闪电缓存可见性修正：图纸完整显示后顶部显示生成进度条，落盘后图标即时切闪电，首页角标识别物化派生键）

上一试验版 **v1.2.29**（引线线型与极速缓存生成修正：补画引线多段线时透传实体线型比例 `48` 与标高、启用 PLINEGEN 连续线型，修复全局 `$LTSCALE=50` 下虚线间隔被放大导致的“引线断连”；手动指定极速缓存不再被自动失败退避压住，前端因持续操作/未就绪放弃打包时原生侧自动重试至多 3 次，并把 `exportAcexPackage` 的真实结果写入诊断日志；物化缓存升级到 v3 并清理旧版大文件与旧闪电键）

上一试验版 **v1.2.27**（native LibreDWG 0.15 转 DXF + 表格 INSERT 物化：真机左下角表格框线与彩色图例已恢复；当时为隔离 v1.2.26 坏包临时关闭了极速缓存写入，且引线仍缺失，由 v1.2.28 补齐）

上一试验版 **v1.2.26**（wasm 内置 DWG→DXF 直解：实测表格仍未展开且会丢失部分 Leader 引线，已被后续方案取代）

上一正式版 **v1.2.24**（原生看图页顶栏对齐 Web 查看页：诊断入口移到顶部胶囊、底部去掉诊断按钮、补顶栏分享；诊断面板新增绘制侧按类型计数——索引回调 / 布局滤除 / 图层滤除 / 路径生成失败 / 实际画出，用于定位大图缺墙线卡在绘制链路哪一步；正式功能不变）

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
| — | 大图完整性：块参照按引用画（v1.0.13） | **已做**，37MB 施工图 804 个块参照全部可见，块内按需绘制 |
| — | 大图可用性：转换容错 / 快照 v3 / 默认页 / 表格（v1.0.14） | **已做**，非致命转换错误不再判死，表格线与单元格文字按匿名块画出 |
| — | 原生库换 0.13.3 重编（v1.0.15） | **已做**，`libredwg_jni.so` 用 LibreDWG 0.13.3 重新交叉编译，38MB 天正图能写出 DXF |
| — | 导入改自扫（v1.0.15） | **已做**，「本地文件」页 CAD/PDF/ZIP 三段分类，不再走系统选择器 |

## 内核组成

只收解析与渲染能力，不含任何上游界面代码：

| 模块 | 内容 | 来源 |
|---|---|---|
| `libs/cadcore` | DWG（LibreDWG JNI，含预编译 so）、DXF 读写、图元与几何模型、画布 View、导出 PDF | 虹图 CAD + 自写导出 |
| `libs/pdfreader` | PDF 阅读与浏览、文本层/OCR 搜索、批注写回 | [MyPDF](https://github.com/g-o-d-v/MyPDF)（Apache-2.0）+ [android-pdf-search-engine](https://github.com/g-o-d-v/android-pdf-search-engine) |
| `app` | 界面（Compose）、文件库、导入 / 多选 / 收藏、三个查看界面 | 自写 |

细节见 **[docs/kernel/INTEGRATION.md](docs/kernel/INTEGRATION.md)**。

## 技术栈

- Kotlin；界面用 Compose（Material3），两块画布（CAD / PDF）仍是原生 View —— 手感与性能要自己控
- DWG 走预编译的 LibreDWG JNI，不需要 NDK 重建
- PDF 阅读走 **PDFium**（`AndroidPdfViewer`）渲染，文本层与 OCR 搜索走 `android-pdf-search-engine`
  （Paddle Lite + PP-OCRv4），批注写回用 **PDFBox-Android**；CAD 导出 PDF 仍走系统 `PdfDocument`
- 打印走 `PrintManager`，共享走 `FileProvider`
- `minSdk 24`，ABI `arm64-v8a` / `armeabi-v7a`

## 构建

```bash
# 内核
./gradlew :libs:cadcore:assembleDebug :libs:pdfreader:assembleDebug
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
- **[MyPDF](https://github.com/g-o-d-v/MyPDF)**（`g-o-d-v/MyPDF`，**Apache-2.0**）—— **v1.0.06 起 PDF 阅读页的来源**。`libs/pdfreader` 里的阅读与浏览、文本选择、搜索面板、批注层与批注写回，都是作者写的；我们只剥掉了它的 Firebase 诊断和首页/文件管理那些与看图无关的部分，并把「打印」「分享」通过 `PdfHost` 交回宿主导航。原项目的 LICENSE 保留在 `libs/pdfreader/LICENSE`。
- **[android-pdf-search-engine](https://github.com/g-o-d-v/android-pdf-search-engine)**（同作者，Apache-2.0）—— 施工图这类扫描件的关键词搜索靠它：文本层优先，无文字层时用 Paddle Lite 跑 PP-OCRv4。
- **[barteksc/AndroidPdfViewer](https://github.com/barteksc/AndroidPdfViewer)** / **[PdfiumAndroid](https://github.com/barteksc/PdfiumAndroid)** —— PDFium 的 Android 封装，页渲染与缩放手势的底座。
- **[PDFBox-Android](https://github.com/TomRoush/PdfBox-Android)** —— 批注写回 PDF 用的 PDF 读写库。
- **[MJ PDF](https://gitlab.com/mudlej_android/mj_pdf_reader)** —— PDF 这条路最早的评估对象，连续滚动的阅读手感参照过它。
- **AndroidX / Material Components**、**Noto Sans CJK / Noto Serif CJK**。

还有那些把 DWG 二进制格式一点点写成文档的人，没有他们的笔记，上面这些代码都无从谈起。

## 许可

GNU General Public License v3.0，见 [LICENSE](LICENSE)。

本项目是 [hongtu-cad](https://github.com/wch887292/hongtu-cad) 的衍生作品，并使用 [GNU LibreDWG](https://www.gnu.org/software/libredwg/)；两者均为 GPL-3.0，因此本项目整体以 GPL-3.0 分发。二次分发时请保留同样的许可与源码可得性。

DWG 是 Autodesk 的商标，本项目与 Autodesk 无关。
