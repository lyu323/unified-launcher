# v4.3.7 · 通知栏下载 / cpo 对齐 chm / 紧凑头部 / 文档详情页

## ① 检查更新：下载进度进通知栏，可暂停 / 继续 / 取消

新增 `DownloadNotify.java`（5 份），通知栏常驻：百分比 / 已下大小 / 总大小 /
实时网速 / 预计剩余 + 进度条，下面三个按钮「暂停 / 继续 / 取消」。
暂停保留 `.part` 分段，继续从断点续，取消清通知但保留进度；
下载完通知变成「点此安装」，直接 `ACTION_INSTALL_PACKAGE`。

架构上 `DownloadNotify` 持有进程内唯一观察者 `INTERNAL`：既更新通知，也转发给
当前弹窗（mirror）。弹窗关闭只是摘掉 mirror，后台线程与通知完全不依赖 Activity，
所以退到后台、甚至通知上点「继续」都能把下载继续跑起来。
`ApkDownloader.snapshot(url)` 新增，不打断任务读进度快照；Android 13+ 首次下载
引导通知权限。5 处下载弹窗统一接入，统一壳另加「▶ 继续下载」按钮。

## ② cpo 的 UI 与功能对齐 chm

图94 里 cpo 是玫红渐变头 + 白色卡片。这轮把 **4 份 `Ui.java` 合并成同一模板**
（原来内嵌版少 65 行组件），cpo 与 chm 的 `card()` / `section()` / `button()` /
`heroCard()` / `chip()` 现在逐字一致；4 个控制台仍共用 `ConsoleFrame` 与同一份
`GlassDock`。检查更新、本地下载、通知栏下载、免责、域名清单、内核体检、
21 套主题全部对齐。

**如实**：ChmlFrp 的签到 / 多账号 / 节点列表 / 模板库依赖 frp 服务端接口，
Cpolar 官方没有，不伪造。两个引擎的隧道与内核仍各自独立。

## ③ chm / cpo 头部重做

固定 Aurora 深色玻璃 `0xE62A3C52 → 0xE6162436` + 薄荷描边，不再随主题染成玫红；
标题 **16sp 单行 ellipsize**（原来 22sp 被挤成两行）+ 薄荷版本 chip；
副标题与运行时长合并一行；主题按钮 38→32dp；整体 **~104dp → ~60dp**。
QQ 直达不丢，移到「联系作者」弹窗。

## ④ 所有文档收进「文档详情页」

新增 `AppDocs.java`（5 份）：8 段带目录的详情页（是什么 / 快速开始 / 引擎与内核 /
功能一览 / 检查更新与下载 / 版本与源码 / 免责与边界 / 常见问题），点目录跳转。
把 `about()` / `aboutDialog()` 里散落的「使用流程 / 实现要点 / 当前版本新增 /
历史更新 ×2 / v3.0.1 修复 / 三段 v1.3.0 说明」共 **~250 行全部删除**，
换成 19 行简洁入口（保留免责 / 域名清单按钮）。设置页第一行 + 统一壳
「关于 → 使用与边界」各加一个「📖 文档详情」入口。
功能性按钮（检查更新 / 仓库 / Star / 许可 / 免责）仍在原位。

## ⑤ 三仓库同步

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.7 / 21** |
| ChmlFrp arm64 + allarch | **v3.6.7 / 31** |
| Cpolar 单包 | **v1.7.7 / 19** |

javac 990 / 356 / 272，5 个 APK v1/v2/v3 签名，静态断言全过。
**仍无真机验证**：装上点一个更新包下载看通知栏，再点「📖 文档详情」看目录跳转，
最后对比 cpo 与 chm 头部是否一致。

# v4.3.6 · 版本信息归位 + 四控制台 UI 架构推倒重来

## ① 统一壳：「版本与关于」搬到「关于」Tab

「工具 → 版本与关于（8）」整组删除，8 个入口与关于页原有 4 项去重后合并进
「关于 → 源码与版本」一张卡（6 行）。工具页「诊断与自检」15 → 9 项：
版本与包型自检 / 设备兼容 / 冲突自检 / 引擎能力对比合并成「本机体检」+
「引擎能力对比」；连接测试 / 延迟趋势 / 健康分合并成「连接测试」+「运行健康分」；
配置摘要 / 快照 / 存储合并成「配置快照 / 存储 / 内核」。方法本体保留，只收起重复入口。

## ② 四个控制台：新 UI 架构 ConsoleFrame

新增 `ConsoleFrame.java`（4 份，只换 package），与统一壳 `UiFrame` 同构：

```
FrameLayout root
 ├ backdrop      最底层玻璃光斑
 └ LinearLayout column
    ├ appBarSlot     顶部标题栏
    ├ FrameLayout    4 个 ScrollView，切页只切 visibility、不重建 View
    ├ actionSlot     启动/停止，放在 Aurora 玻璃卡里（不再贴底硬条）
    └ navSlot        GlassDock.wrap 悬浮玻璃胶囊
```

四个 `MainActivity.buildUi()` 全部改为挂槽位，**业务功能 100% 不动**：
`statusCard()` / `configCard()` / `buildPage()` / `bottomBar()` / `tabBar()` /
`switchPage()` 全部保留，`pages = cf.scrolls` 让原切页逻辑继续生效，
另加 `consoleFrame.select(page)` 走新骨架。

## ③ 玻璃主题统一

`ConsoleFrame` 自带 Aurora 2 色板，与统一 `Design` / `GlassDock` 逐值一致；
`Ui.section()` 改成「▍ 薄荷竖条 + 白色加粗」；`Ui.card()` 深色玻璃卡改成
`0xE62A3C52 → 0xE6162436` + `0x66B9E8FF` 描边（浅色主题仍保留白玻璃卡）；
底栏本来就是同一份 `GlassDock.java`；去掉 `bottomBar()` 双层背景。

## ④ 删臃肿 / 修硬编码

cpo 删「实现要点」分组标题、三处 `v1.3.0 新增` 合并为一个「更新记录」（分组 6→3）；
chm 联系作者页写死的 `v3.3.0` 改成读版本常量。

## ⑤ 三仓库同步

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.6 / 20** |
| ChmlFrp arm64 + allarch | **v3.6.6 / 30** |
| Cpolar 单包 | **v1.7.6 / 18** |

javac 968 / 349 / 265，5 个 APK v1/v2/v3 签名，静态断言全过。
**仍无真机验证**：装上先点「关于」看版本信息是否都在，再切四个控制台 Tab
看输入是否保留、底栏玻璃是否和统一一致。

# v4.3.5 · 做减法：删终端、删水滴、UI 保持简洁

## ① 液态玻璃底栏：不再冒东西

图91/92 里按住底栏冒出的带彩边大圈（盖住「一键启动」卡片）连同整套实现删除：

- 水滴透镜类、抓屏放大、RGB 色散、内边缘暗角
- 长按计时器、拖拽拦截、过冲弹簧吸附
- 参数面板（5 开关 + 4 滑杆）与整套偏好读写

`DockFrame` 现在不 setClickable、不覆写任何触摸方法，DOWN/MOVE/UP 全交给
tab 子 View。底栏只有两种行为：**点 tab 切页**、**点中间＋开快捷菜单**。

保留悬浮胶囊视觉：四周留白 / 28dp 圆角 / 半透明渐变（滚动内容透出）/
亮色描边 / 顶部高光 / 底部冷光 / 投影 / 选中项浅灰小胶囊。
`GlassDock.java` **951 → 271 行**。

## ② 多语言终端：整体删除

5 份实现、5 个 Activity 的全部入口、＋菜单项、「外观与偏好」里的终端项，
以及重复的两个动画设置入口，全部删除。不再有代下载运行时 / 扫描本机 /
装库命令 / WebView JS 引擎这些层层包装的功能。

**如实**：纯 Java APK 不能内置 CPython / JVM / Go / Clang（几百 MB 原生
ELF + 标准库，Android 10 起私有目录 W^X，公共存储 noexec）。之前能真跑的
只有 Shell 与 WebView 里的 JS，收益远低于代码复杂度，所以整体移除。

## ③ UI 简洁化

首页副标题 / 分区标题 / 公网地址长说明 / 状态卡副标题全部压短；
「外观与偏好」10 项 → 6 项；＋菜单 5 项 → 3 项；三仓库文档里的终端宣传
与参数面板说明一并清理（FAQ 54、CODE_GUIDE 18 改写）。

## ④ 三仓库同步

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.5 / 19** |
| ChmlFrp arm64 + allarch | **v3.6.5 / 29** |
| Cpolar 单包 | **v1.7.5 / 17** |

javac **975 / 347 / 262 classes**（上一版 1123 / 395 / 310），
5 个 APK v1/v2/v3 签名，静态断言全过。

**仍无真机验证**：装上点几个 tab、按住底栏拖一下（应该什么都不冒出来），
再看首页是否清爽。


# v4.3.4 · 终端真能跑 + 液态玻璃真放大 + 全部内置的物理边界

## 先如实说：全部语言内置做不到

CPython / Node / JVM / Go / Clang 是几百 MB 原生 ELF + 标准库，每 ABI 一份；
Android 10 起私有目录 W^X 禁止执行二进制；公共存储 `/storage/emulated/0`
是 noexec 挂载。图90 的 Python3.15 路径是**目录**，所以
`can't execute: Is a directory`。不塞假包、不伪造 ELF。

## 真内置真跑的两种

| 语言 | 机制 |
| --- | --- |
| Shell | `/system/bin/sh -c` + ProcessBuilder（一直都有） |
| JavaScript（新增第 11 种） | Android 系统 WebView 的 JS 引擎，`evaluateJavascript` 真执行，捕获 console.log/返回值，8s 超时。纯 ECMAScript，不是 Node，无 npm/fs |

## 修 3 个真 bug

- 图87：命令框存了改写后命令 → 再包一层 → `"/sh" "/sh" pkg install tmux`
  语法错误。现在只存原文，`stripWrapper()` 保证幂等，chip/历史回填原文
- 图90：`resolve()` 加 `isFile()` 校验，目录给可解释的 `exit 127`
- 图87/90：输出区最小 260dp + weight 2.2 + fillViewport，输入框 maxLines 6

## 代下载并运行（真的）

- 粘贴 URL → `HttpURLConnection` 真下载（进度/超时/60MB 上限）
- `.zip` → `ZipInputStream` 真解压（防穿越）
- `.sh` 本 App 跑；`.js` 内置引擎跑；`.py` 等写脚本 + `ACTION_SEND`
  应用选择器交给 QPython / Termux（文本 Intent，无 file:// 权限坑）
- 「仅生成脚本并运行」可不下载
- 🔎 扫描本机：扫公共存储 3 层找已解压运行时，如实提示 noexec

## 液态玻璃 Dock

`PixelCopy.request()` 抓 window 底层像素 → 水滴 `clipPath` 内按 zoom 倍
真局部放大 → RGB 通道错位色散 + 内边缘暗角 + 左上高光。软件层保证
clipPath 生效，抓图帧不画自己避免自反馈，低版本/失败降级。长按弹窗仍无。

## 覆盖与校验

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.4 / 18** |
| ChmlFrp arm64 + allarch | **v3.6.4 / 28** |
| Cpolar 单包 | **v1.7.4 / 16** |

三仓库 javac 1123 / 395 / 310，5 个 APK v1/v2/v3 签名，静态断言全过。
**仍无真机验证**：切 JavaScript 跑示例 → 点「⬇ 下载并运行」→ 拖底栏看
透镜里有没有真的放大内容。

液态玻璃仍是 Canvas 近似，非系统级 backdrop 折射，不需要 Root / LSPosed。
每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档）。

# v4.3.3 · 去长按弹窗 + 悬浮胶囊 + 能真跑的终端 + 多版本更新选择

## ① UI（图5 / 图81 / 图82）

- **彻底移除长按底栏弹参数面板**，底栏只保留点击切页 / 拖拽吸附；
  参数面板从设置页或「＋」菜单进
- Dock 按图5 应用商店悬浮胶囊重做：28dp 圆角、渐变玻璃、双层冷色描边、
  顶部高光 + 底部冷光、elevation、提亮选中胶囊、＋ 渐变阴影
- 修图82「黑字糊深底」：语言/模式列表改自定义深色 TextView，文字染亮色
- 按钮防截断、关于页版本动态读取保持

## ② 终端：像图6 一样真跑

用户手机装了 QPython（org.qpython.plus）。三种运行方式可切换：

| 方式 | 行为 |
| --- | --- |
| 探查本地（默认） | 扫 PATH 与 QPython / Termux 绝对路径，探到就用绝对路径执行；装库命令自动改写成 `qpython.sh qppyi.py install django` 这类可执行形式 |
| 连接 Termux（可选） | 官方 `RUN_COMMAND` Intent，默认不启用；输出在 Termux 里看 |
| 自己下载 / 指定路径 | 「⬇ 获取运行时」给 QPython / Termux / AIDE 与官方下载页；或粘贴解释器绝对路径，装完「🔄 重探」 |

另有终端观感输出区、↳ 实际执行命令回显、重新探测、历史、复制输出。

**如实边界**：纯 Java APK 不能内置 CPython / Node / JVM / Go / C 工具链，
不代下载闭源运行时、不提权。Shell 一定真跑；其它语言靠本机已装或用户填的路径。
跨 App 私有目录可能无权执行，错误原样回显。识别 ≠ 执行。

## ③ 检查更新：两个版本让用户自己选

`UpdateVariants` 列出本 App 全部 APK：

| 启动器 | 变体 |
| --- | --- |
| 统一 | 主包 arm64 12 MB / 全 ABI 30 MB |
| ChmlFrp | arm64 13 MB / allarch 41 MB |
| Cpolar | 单包 34 MB（注明只有一个包） |

每张卡：版本 tag · 架构 · 大小 · 适用说明；徽章 **✅ 推荐**（按
`Build.SUPPORTED_ABIS` 判定，arm64 → 主包）/ **当前就是这个包**
（运行时打开自身 APK 数 `lib/` ABI 目录）。资产名按远端 tag 动态拼。
统一壳与 4 个控制台全部接入。

## ④ 覆盖与校验

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.3 / 17** |
| ChmlFrp arm64 + allarch | **v3.6.3 / 27** |
| Cpolar 单包 | **v1.7.3 / 15** |

三份模板各生成 5 份 Java；三仓库 javac 1087 / 383 / 298 classes，
5 个 APK v1/v2/v3 签名，静态断言全过。**仍无真机验证**：装上先点底栏
（不弹窗）→ 拖一下看透镜 → 终端切 Python 跑示例 → 检查更新看两张卡。

液态玻璃仍是 Canvas 近似，非系统级 backdrop 折射，不需要 Root / LSPosed。
每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档）。

# v4.3.2 · 点击误触修复 + 深色面板 + 多语言终端（5 个 APK 统一）

## 真机截图反馈

图79：底栏「＋」与工具页按钮「进入 ChmlFrp 控制台」断行被裁。
图80：参数面板是系统白底，薄荷 / 浅灰文字几乎看不见。另反馈
「一点击底部导航栏就弹出 dock 参数面板」。

## 三个根因与修复

| 现象 | 根因 | 修复 |
| --- | --- | --- |
| 点一下就弹参数面板 | 长按计时在 `onInterceptTouchEvent` 的 DOWN `postDelayed`，`UP` 被子 Tab 消费后不回父 `onTouchEvent`，`removeCallbacks` 没执行 | 计时改到 `dispatchTouchEvent` 成对收发 |
| 点一下闪透镜 | DOWN 就 `lens.show()` | DOWN `hide()`，MOVE 超 12dp 才 `show()` |
| 面板白底字看不清 | 系统浅色 AlertDialog + 深色 Aurora 亮色文字 | 自定义 View 与 window 铺 `0xFF0E1622` 深蓝玻璃底、薄荷描边、按钮染色；＋ 菜单同步深色化 |

按钮断行：`btn()` 全局单行 + 末尾省略 + 长文案降字号，文案缩短。

## 新增 💻 多语言终端

- 10 种语言切换：Shell / Python / Node.js / Go / Java / C / C++ / Rust / PHP / Ruby
- 子线程 `command -v` 探测本机运行时，明确显示「可直接跑 / 给方案不假装跑」
- `/system/bin/sh -c` 用 `ProcessBuilder` 真跑，stdout+stderr 合并、15 秒超时 destroy
- 示例命令 / 最近 20 条历史 / 复制输出 / 清空
- 扩展包：pip / npm / go get / pkg / gem / composer / cargo / mvn 命令模板，
  每语言 5 个常用库 chip，官方下载/文档入口
- 入口：统一壳「工具 → 外观与偏好」+ 底栏「＋」；四个控制台底栏「＋」

**如实边界**：不内置 Python / Node / JVM / Go / C 编译器 / Docker / MySQL，
不联网下载二进制、不提权，识别 ≠ 执行。要本机跑多语言请装 Termux，
或把服务放局域网/服务器再用隧道映射端口。

## 覆盖与校验

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.2 / 16** |
| ChmlFrp arm64 + allarch | **v3.6.2 / 26** |
| Cpolar 单包 | **v1.7.2 / 14** |

`GlassDock.java` 与 `LangTerminal.java` 各 5 份同模板生成（只换 package）。
三仓库 javac 1060 / 374 / 289 classes，5 个 APK v1/v2/v3 签名，静态断言全过。

**仍无真机验证**：装上先点一下底栏（不应弹面板、不应闪透镜），
再按住拖动看水滴，最后进终端跑 `echo hello` 与切换语言。

液态玻璃本身仍是 Canvas 近似，非系统级 backdrop 折射，不需要 Root / LSPosed。
每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档）。

# v4.3.1 · 液态玻璃底栏布局修复（5 个 APK 统一）

## 真机截图反馈

统一壳与 ChmlFrp 独立控制台装上 v4.3.0 后：底栏"跑到顶部"、
页面主体一片空白、按住拖出的水滴透镜被拉成贯穿屏幕的巨柱。

## 根因

`LensView` 是 `MATCH_PARENT × MATCH_PARENT` 子 View，放进
`WRAP_CONTENT` 的 `DockFrame`（FrameLayout）→ 父被撑到整屏高：

| 现象 | 原因 |
| --- | --- |
| 底栏看似置顶 + 大圆角空框 | 底栏容器占满全屏，Tab 条画在其顶部 |
| 内容区全空 | `weight=1` 的内容区被挤成 0 高 |
| 水滴巨柱 | `itemH = getHeight()` 是整屏高，`baseRy = itemH*0.62` |

## 修复

1. LensView 挂 **Activity decor 全屏 overlay**，不参与底栏测量；
   触摸点用 `decorXY()` / `decorX()` 换算（含弹簧吸附目标点）。
2. 透镜基准**固定 58dp**，不再读 `getHeight()`。
3. **外层透明容器**保住 14dp 悬浮留白（`addView` 不带 params 会覆盖
   子 View 自带 margin）。
4. AppBar 按 `status_bar_height` 加顶部 padding，避开挖孔/状态栏。
5. 独立控制台副标题写死 `v3.3.0` / `v1.3.0` → 改读 `AppInfo.VERSION`；
   历史 section 标题中性化。

## 覆盖

| APK | 版本 |
| --- | --- |
| 统一主包 / 全 ABI 包 | **v4.3.1 / 15** |
| ChmlFrp arm64 / allarch | **v3.6.1 / 25** |
| Cpolar 单包 | **v1.7.1 / 13** |

5 份 `GlassDock.java` 从同一模板重生成（只换 package）；
`UiFrame` 状态栏留白作用于统一壳两包；副标题动态化作用于两个独立控制台。

## 校验与边界

- 三仓库全量 javac + 5 个 APK v1/v2/v3 签名
- 静态断言：decor overlay / 固定 58dp / outer 容器 / 动态副标题 /
  AppBar 状态栏留白 / 五份类一致
- **仍无真机验证**：装上先确认底栏回到屏幕底部、内容区有内容，
  再按住拖一下看透镜大小与吸附手感
- 液态玻璃本身仍是 **Canvas 近似**，不是系统级 backdrop 折射，
  不需要 Root / LSPosed；抖音短链只返回页面壳，实现依据是你给的文档
- 每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档）
# 统一隧道启动器 v4.3.0 · 液态玻璃底栏（5 个 APK 全量同步）

## 先说链接

`https://v.douyin.com/DRn5mFFTgTc/` 抓取只返回页面壳
（「在抖音记录美好生活」）和 `Loading CSS chunk failed`，**取不到视频正文**。
所以这一轮全部按你提供的拆解文档（五件事 + 开发规划 + 参数面板）实现，
没有凭空补细节。

## 技术边界（如实）

文档里的 `backdrop-filter` / WebGL Shader / SVG 滤镜是前端方案，
LSPosed / `UIGlassEffect` 是系统级方案。我们是纯 Java Canvas 的 Android View，
**拿不到底层已绘制像素做实时折射**，做的是等价观感：半透明玻璃层 +
RGB 三通道错位描边（彩边）+ 图标放大重绘 + 左上高光弧 + 柔和阴影。
零第三方依赖、**不是系统级实时折射**、不需要 Root / LSPosed / 系统 API、minSdk 23 可用。

## 五件事

| # | 效果 | 实现 |
| --- | --- | --- |
| ① | 悬浮胶囊：不贴底、四周留空、内容滚动透出、选中项薄荷图标 + 浅灰小胶囊 | `GlassDock.wrap()` 外壳 `0xCC101827` / 26dp 圆角 / 14dp 左右留空；页面底部 padding 92dp；`selectedPill()` |
| ② | 按压水滴透镜：超出胶囊上缘，松手缩回 | `LensView` 贝塞尔 Path 上尖下圆，DOWN 弹出、UP/CANCEL 隐藏 |
| ③ | 光学：放大、彩边、高光、阴影 | 图标按 `zoom%` 放大重绘；红/绿/蓝三次错位描边；`RadialGradient` + 高光弧 + 阴影 |
| ④ | 跟手 / 快速滑动拉长 / 过冲弹簧吸附到最近图标并切页 | `onInterceptTouchEvent` DOWN 不拦截、MOVE 超 12dp 接管；速度→`stretch`；`ValueAnimator + OvershootInterpolator(1.55)` |
| ⑤ | 中间＋仅点击，拖拽跳过、吸附到两侧 | `quickPlus()` 悬浮按钮，**不在 `items[]` 候选里**，拖拽天然跳过 |

**参数面板**：长按底栏 / 外观页 / ＋菜单进入，5 个模块独立开关 +
透镜大小(100~170%) / 放大(110~200%) / 彩边(0~100) / 刚度(120~400)
四个 SeekBar + 恢复默认。`isLowRamDevice()` 或 `maxMemory < 128MB`
默认关光学，可手动开。

## 覆盖范围

| APK | 版本 |
| --- | --- |
| 统一主包 / 全 ABI 包 | **v4.3.0 / 14** |
| ChmlFrp arm64 / allarch | **v3.6.0 / 24** |
| Cpolar 单包 | **v1.7.0 / 12** |

统一壳 `NavBar` 委托 `GlassDock.wrap`；两个内嵌控制台 + 两个独立控制台
各带一份同款 `GlassDock.java`（5 份，只换 package）。`UiFrame` 补
`clipChildren(false)`、页面底部 92dp、去掉贴底硬分隔线。

## 校验与边界

- 三仓库全量 javac：统一壳 **993 classes** / chm **352** / cpo **267**
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项不变
- **没有真机验证**：本地编译、5 包签名与静态断言都过了；透镜冒出上缘
  是否被 ROM 父容器裁剪、触摸拦截与过冲手感建议装一次确认
- 本 App 不提供任何服务器、节点、域名或证书
- 每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档），不用提醒
