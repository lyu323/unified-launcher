# 更新日志

## v4.3.7 · 通知栏下载 / cpo 对齐 chm / 紧凑头部 / 文档详情页

### ① 检查更新：下载进度进通知栏，可暂停 / 继续 / 取消

以前下载只在弹窗里，关掉 App 啥也看不见。新增 **`DownloadNotify.java`**（5 份，
只换 package 与下载器引用），通知栏常驻一条：

```
Cpolar 启动器 更新包
68%  ·  8.4 MB / 12.4 MB  ·  ⚡ 1.2 MB/s  ·  约剩 0 分 4 秒
[██████████████░░░░░░]   [暂停] [继续] [取消]
```

- 百分比 / 已下大小 / 总大小 / **实时网速** / 预计剩余，全部异步刷新
- 三个通知按钮：**暂停**（保留 `.part` 分段）、**继续**（从断点续，不重下）、**取消**
- 下载完通知变成「✅ 下载完成 · 点此安装」，直接 `ACTION_INSTALL_PACKAGE`
- Android 13+ 首次下载引导 `POST_NOTIFICATIONS`（权限原本就在 Manifest 里）
- 架构上 `DownloadNotify` 持有**进程内唯一观察者**：既更新通知，也转发给当前弹窗
  （mirror）。弹窗关闭只是摘掉 mirror，后台线程与通知完全不依赖 Activity；
  通知上点「继续」能把已销毁的界面下的下载线程继续拉起来
- `ApkDownloader.snapshot(url)` 新增：不打断任务读 `{done,total,speed,eta}`
- 5 处下载弹窗统一接入；统一壳另加「▶ 继续下载」按钮，副标题写明通知栏可操作

### ② cpo 的 UI 与功能对齐 chm

图94 里 cpo 是玫红渐变头 + 白色卡片，和 chm / 统一壳的深色 统一版 完全不是一套。
这轮从根上统一：

- **4 份 `Ui.java` 合并成同一模板**（原来内嵌版少 65 行组件）。现在 cpo 与 chm 的
  `card()` / `section()` / `button()` / `heroCard()` / `chip()` 等**逐字一致**
- 4 个控制台仍共用 `ConsoleFrame` 新架构与同一份 `GlassDock`，功能入口布局一致
- 检查更新、本地下载、通知栏下载、免责、域名清单、内核体检、21 套主题全部对齐

**如实边界**：ChmlFrp 的签到中心 / 多账号 / 节点列表 / 模板库是 frp 服务端能力，
Cpolar 官方没有对应接口，不伪造。两个引擎的隧道与内核仍各自独立。

### ③ chm / cpo 顶部头部重做（图94）

原来 22sp 标题在窄屏被挤成「Cpolar 启动 / 器」两行，下面还叠副标题 / QQ 链接 /
运行时长三行，整体 ~104dp，且会被主题染成玫红。新版：

- **固定 统一版 深色玻璃** `0xE62A3C52 → 0xE6162436` + 蓝色描边，不再随主题变色
- 标题 **16sp 单行 ellipsize**，右上角一枚蓝色版本 chip（点开「联系作者」）
- 副标题与运行时长**合并一行**（10sp），头部只剩 2 行
- 主题按钮 38→32dp，状态胶囊更窄；整体 **~60dp**
- QQ 直达不丢：移到原来的「联系作者」弹窗里

### ④ 所有文档收进「文档详情页」

新增 **`AppDocs.java`**（5 份，只换 package / 应用名 / 版本），一个带目录的详情页，
8 段：① 这是什么 ② 快速开始 ③ 引擎与内核 ④ 功能一览 ⑤ 检查更新与下载
⑥ 版本与源码 ⑦ 免责与边界 ⑧ 常见问题。点目录 chip 直接跳到对应段落。

把 `about()` / `aboutDialog()` 里散落的「使用流程 / 实现要点 / 当前版本新增 /
历史更新 ×2 / v3.0.1 修复 / 三段 v1.3.0 说明」共 **~250 行全部删除**，
换成 19 行简洁入口（保留「免责声明 / 域名清单」按钮）。
设置页第一行 + 统一壳「关于 → 使用与边界」各加一个「📖 文档详情」入口。
功能性按钮（检查更新 / 仓库 / Star / 许可 / 免责）仍在原位，没丢。

### ⑤ 三仓库同步

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.7 / 21** |
| ChmlFrp arm64 + allarch | **v3.6.7 / 31** |
| Cpolar 单包 | **v1.7.7 / 19** |

javac **990 / 356 / 272 classes**，5 个 APK v1/v2/v3 签名，静态断言全过。
**仍无真机验证**：装上先随便点一个更新包下载，看通知栏有没有进度与三个按钮；
再点「📖 文档详情」看目录跳转；最后对比 cpo 与 chm 的头部是否一致。

## v4.3.6 · 版本信息归位 + 四控制台 UI 架构推倒重来

### ① 统一壳：「版本与关于」搬到「关于」Tab

图93 里「工具 → 版本与关于（8）」那一大块折叠组**整组删除**，8 个入口与关于页
原有 4 项去重后合并进「关于 → 源码与版本」一张卡（6 行）。现在：

| Tab | 放什么 |
| --- | --- |
| 工具 | 引擎总览 / 本机环境 / 诊断与自检（9 项）/ 外观与偏好（6 项） |
| 关于 | 版本信息卡 / 源码与版本（6 行）/ 使用与边界（3 行） |

工具页「诊断与自检」从 **15 项压到 9 项**：版本与包型自检 / 设备兼容 / 冲突自检 /
引擎能力对比合并成「本机体检」+「引擎能力对比」；连接测试 / 延迟趋势 / 健康分
合并成「连接测试」+「运行健康分」；配置摘要 / 快照 / 存储合并成「配置快照 / 存储 / 内核」。
方法本体保留（别处仍可调用），只是不再在工具页平铺重复入口。

### ② 四个控制台：新 UI 架构 ConsoleFrame

以前每个控制台都在自己的 `MainActivity.buildUi()` 里手搓 `LinearLayout` +
4 个 `ScrollView` + `header()` + `bottomBar()` + 状态栏适配，四份代码各写各的。
v4.3.6 新增 **`ConsoleFrame.java`**（4 份，只换 package），与统一壳 `UiFrame` 同构：

```
FrameLayout root
 ├ backdrop      最底层玻璃底纹（chm 的 GlassBackground 放这）
 └ LinearLayout column
    ├ appBarSlot     顶部标题栏
    ├ FrameLayout    4 个 ScrollView，切页只切 visibility、不重建 View
    ├ actionSlot     启动/停止，放在一张 统一版 玻璃卡里（不再贴底硬条）
    └ navSlot        GlassDock.wrap 悬浮玻璃胶囊
```

四个 Activity 的 `buildUi()` 全部改为 `ConsoleFrame.build(this)` 挂槽位，
**业务功能 100% 不动**：`statusCard()` / `configCard()` / `buildPage()` /
`bottomBar()` / `tabBar()` / `switchPage()` 全部保留，`pages = cf.scrolls`
让原切页逻辑继续生效，另加 `consoleFrame.select(page)` 走新骨架。

### ③ 卡片样式统一

- `ConsoleFrame` 自带 统一版 色板，与统一 `Design` / `GlassDock` 逐值一致
- `Ui.section()` 改成「▍ 蓝色竖条 + 白色加粗」，对齐统一 `UiFrame.groupTitle`
- `Ui.card()` 深色玻璃卡改成 `0xE62A3C52 → 0xE6162436` + `0x66B9E8FF` 描边
  （浅色主题仍保留原来的白玻璃卡，21 套主题机制不破坏）
- 底栏本来就是**同一份 `GlassDock.java`**（5 个 APK 各一份），悬浮胶囊天然一致
- 去掉 `bottomBar()` 自带的深蓝条背景，避免和 `actionSlot` 玻璃卡叠成双层

### ④ 删臃肿 / 修硬编码

- cpo（内嵌 + 独立）：删掉「实现要点」分组标题、把三处 `v1.3.0 新增` 合并成
  一个「更新记录」，分组从 6 个压到 3 个
- chm：联系作者页写死的 `v3.3.0` 改成读 `AppInfo.VERSION` / `EngineInfo.VERSION`
- 统一壳：工具页不再重复放版本/仓库/免责/引导入口

### ⑤ 三仓库同步

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.6 / 20** |
| ChmlFrp arm64 + allarch | **v3.6.6 / 30** |
| Cpolar 单包 | **v1.7.6 / 18** |

javac **968 / 349 / 265 classes**，5 个 APK v1/v2/v3 签名，静态断言全过。
**仍无真机验证**：装上先点「关于」看版本信息是否都在，再切四个控制台 Tab 看
输入是否保留、底栏玻璃是否和统一一致。

## v4.3.5 · 做减法：删终端、删浮层、UI 保持简洁

### ① 卡片样式长按/按住冒出大圈 —— 移除

图91/92 里那个带描边、盖住「一键启动」的浮层浮层，连同整套实现一起删：
浮层类、抓屏放大、长按计时器、拖拽拦截、回弹弹簧、RGB 色散、参数面板、
偏好读写。`DockFrame` 现在不拦截任何触摸，底栏只有两种行为：

- 点 tab → 切页
- 点中间＋ → 快捷菜单

**保留**悬浮胶囊视觉（四周留白 / 28dp 圆角 / 半透明透出 / 亮色描边 /
顶部高光 / 底部冷光 / 投影 / 选中浅灰小胶囊）。`GlassDock.java` 951 → **271 行**。

### ② 多语言终端 —— 整体删除

删掉 5 份终端实现、5 个 Activity 里的全部入口、＋菜单与「外观与偏好」里的
终端项，以及重复的两个动画设置项。不再有「代下载运行时 / 扫描本机 / 装库命令 /
JS 引擎」这些层层包装的功能。

如实说明为什么删：纯 Java APK 不能内置 CPython / JVM / Go / Clang
（几百 MB ELF + 标准库，W^X + noexec），之前能真跑的只有 Shell 和 WebView
里的 JS，功能收益远低于代码复杂度。

### ③ UI 简洁化

- 首页副标题、分区标题、公网地址长说明、状态卡副标题全部压短
- 「外观与偏好」10 项 → 6 项（去掉重复入口）
- ＋菜单 5 项 → 3 项
- 三仓库 README / FAQ / CODE_GUIDE 里的终端宣传与参数面板说明一并清理

### ④ 三仓库同步

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.5 / 19** |
| ChmlFrp arm64 + allarch | **v3.6.5 / 29** |
| Cpolar 单包 | **v1.7.5 / 17** |

javac **975 / 347 / 262 classes**（上一版 1123 / 395 / 310，明显变薄），
5 个 APK v1/v2/v3 签名。**仍无真机验证**：装上点几个 tab、
按住底栏拖一下（应该什么都不冒出来），再看首页是否清爽。

## v4.3.4（历史 · 实验功能已于 v4.3.5 全部移除）

多语言终端与卡片样式浮层的实验版本，详见归档 Release。


## v4.3.3 · 去掉长按弹窗 + 悬浮胶囊重做 + 能真跑的终端 + 多版本更新选择

### ① UI（图5 / 图81 / 图82）

- **彻底移除长按底栏弹参数面板**：用户明确「长按显示弹窗的问题不要」。
  底栏不再挂任何计时器，只做「点击切页 / 拖拽对齐」；参数面板仍从
  「工具 → 外观与偏好」或底栏「＋」菜单进。v4.3.2 的 dispatch 成对收发
  也不再需要。
- **Dock 参照图5 应用商店悬浮胶囊重做**：28dp 圆角、上下渐变玻璃、
  双层冷色描边、顶部高光 + 底部冷光、10dp elevation、选中项浅灰小胶囊
  提亮、中间＋改渐变 + 阴影。仍是 Canvas 近似，不是系统级折射。
- **图82 黑字糊深底修复**：语言 / 模式选择原来用系统
  `AlertDialog.setItems`，深色主题下文字被染成黑色。改成自定义深色
  TextView 列表，统一染 `TEXT` 亮色；历史、运行时下载页同样处理。
- 图79 按钮断行防截断保持；图84 关于页版本号改为运行时读常量。

### ② 终端：像图6 那样「能用」，而不是只给命令模板

用户手机装了 QPython（`org.qpython.plus`，图86），所以本机其实已有 Python。
新增**三种运行方式可随时切换**：

| 方式 | 行为 |
| --- | --- |
| **探查本地（默认）** | 扫 PATH 与 QPython / Termux 常见绝对路径，探到解释器就用绝对路径执行；装库命令自动改写成可执行形式（QPython：`qpython.sh qppyi.py install django`，照图86；普通 Python：`python3 -m pip install …`） |
| **连接 Termux（可选）** | 官方 `com.termux.RUN_COMMAND` Intent，把命令交给 Termux 终端真跑 Python/Node/Go。**默认不启用**，用户主动选才用；输出在 Termux 里看，如实说明本页拿不到回显 |
| **自己下载 / 指定路径** | 粘贴解释器或启动脚本绝对路径，App 用它前缀执行命令；「⬇ 获取运行时」列出 QPython / Termux / AIDE 与官方下载页，装完点「🔄 重探」 |

**如实边界**：纯 Java APK **不能内置** CPython / Node / JVM / Go / C 工具链
（几十~上百 MB 原生 ELF + 标准库，Android 对私有目录二进制有执行限制），
不代下载闭源运行时、不提权。`/system/bin/sh` 一定在，所以 Shell 是真终端；
其它语言靠本机已装或你填的路径。跨 App 私有目录可能无权执行，错误原样回显，
不假装成功。**识别 ≠ 执行**。

顺带：输出区改深黑等宽终端观感、加「↳ 实际执行命令」回显、运行模式行、
重新探测、最近 20 条历史、复制输出。

### ③ 检查更新：两个版本让用户自己选（图84）

之前只给一个「⬇ 本地下载」按钮，不知道下哪个。现在新增 `UpdateVariants`：

- 统一启动器：**主包 arm64（12 MB）** / **全 ABI 兼容包（30 MB）**
- ChmlFrp 独立启动器：**arm64（13 MB）** / **allarch（41 MB）**
- Cpolar：**单包（34 MB）**，注明「本项目只有一个包」
- 每张卡显示 **版本 tag · 架构 · 下载大小 · 适用说明**
- 两个徽章：**✅ 推荐**（按 `Build.SUPPORTED_ABIS` 判定，arm64 → 主包）
  / **当前就是这个包**（运行时打开自身 APK 数 `lib/` 下 ABI 目录）
- 资产名按远端 tag 动态拼（`UnifiedLauncher-%s.apk`），未来版本也正确

统一壳与 4 个控制台全部接入，点卡片直接交给各自下载器。

### ④ 覆盖与校验

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.3 / 17** |
| ChmlFrp arm64 + allarch | **v3.6.3 / 27** |
| Cpolar 单包 | **v1.7.3 / 15** |

`GlassDock.java` / `LangTerminal.java` / `UpdateVariants.java` 各 5 份同模板
生成。三仓库 javac **1087 / 383 / 298 classes**，5 个 APK v1/v2/v3 签名。
**仍无真机验证**：装上先点一下底栏（不弹窗）、拖一下看浮层、
进终端切 Python 跑示例、再点检查更新看两张卡。

## v4.3.2 · 点按误触修复 + 深色面板 + 多语言终端（5 个 APK 统一）

### ① 真机截图反馈的三个问题

| 现象 | 根因 | 修复 |
| --- | --- | --- |
| **点一下底栏就弹出「卡片样式 Dock」参数面板** | 长按计时器在 `onInterceptTouchEvent` 的 DOWN 里 `postDelayed(560ms)`，却指望 `onTouchEvent` 的 UP 去 `removeCallbacks`。普通点击时 DOWN 返回 false，事件被子 Tab 消费，**UP 根本不回父 View**，计时器照样触发 | 计时改在 `dispatchTouchEvent` 里成对收发（分发起点一定收到 DOWN/UP/CANCEL），`onTouchEvent` 保留双保险 |
| 普通点击会闪一下浮层 | DOWN 就 `lens.show()` | 只有 MOVE 超过 12dp、真正开始拖拽才冒出浮层；DOWN 先 `lens.hide()` |
| **参数面板白底 + 浅色字看不清**（图80） | 用系统 `AlertDialog` 默认浅色主题，自定义 View 却按深色 统一版 配了亮色文字 | 自定义 View 与 window 都铺 `0xFF0E1622` 深蓝玻璃底、蓝色描边、按钮染蓝色色；去掉系统 title，标题画在深色区。＋ 快捷菜单同样深色化 |

顺带修图79 的「进入 ChmlFrp 控制台」断行被裁：`btn()` 全局单行 + 末尾省略 + 长文案降字号，文案也缩短为「进 … 控制台」。

### ② 新增：💻 多语言终端（10 种语言随意切换）

入口：统一壳「工具 → 外观与偏好」、底栏「＋」菜单；四个控制台在「＋」菜单。

- **切换**：Shell / Python / Node.js / Go / Java / C / C++ / Rust / PHP / Ruby，选择记忆
- **探测**：子线程 `command -v` 查本机运行时，显示「✓ 可直接运行」或「✗ 给方案，不假装能跑」
- **真跑**：`/system/bin/sh -c` 用 `ProcessBuilder` 执行，stdout/stderr 合并、15 秒超时 destroy、输出回主线程
- **示例 / 历史 / 复制输出 / 清空**：每种语言带示例命令，最近 20 条历史可点回填
- **扩展包 / 库**：按语言生成 `pip install` / `npm install` / `go get` / `pkg install` / `gem install` / `composer require` / `cargo add` 等装包命令；每语言 5 个常用库 chip 一点即填；「🌐 官方下载/文档」打开官方站点
- **如实边界**：不内置 Python / Node / JVM / Go / C 编译器 / Docker / MySQL，**不联网下载二进制、不提权**；「识别 ≠ 执行」。要在本机跑多语言请装 Termux，或把服务放局域网/服务器再用隧道映射端口

### ③ 覆盖与校验

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.2 / 16** |
| ChmlFrp arm64 + allarch | **v3.6.2 / 26** |
| Cpolar 单包 | **v1.7.2 / 14** |

`GlassDock.java` 与新增 `LangTerminal.java` 各 5 份从同一模板重生成（只换 package）；三仓库 javac **1060 / 374 / 289 classes**，5 个 APK v1/v2/v3 签名。**仍无真机验证**，装上先点一下底栏确认不再弹面板，再拖一下看浮层，最后进终端跑 `echo hello`。

## v4.3.1 · 卡片样式底栏布局修复（5 个 APK 统一）

**这次是真机截图反馈驱动的修复**，不是新功能堆料。

### 根因（一个错误引发三个现象）

v4.3.0 把 `LensView` 当作 `MATCH_PARENT × MATCH_PARENT` 的子 View 放进了
`WRAP_CONTENT` 的 `DockFrame`（FrameLayout）。测量时父是 `AT_MOST 全屏`，
子 `MATCH_PARENT` 把父撑到**整屏高度**，于是：

| 现象 | 原因 |
| --- | --- |
| 底栏"跑到顶部"、下面一大片空 | 底栏容器占满全屏，Tab 条画在它顶部 |
| 内容区全空 | `weight=1` 的内容区被撑满的底栏挤成 0 高 |
| 浮层浮层拉成贯穿屏幕的巨柱 | `itemH = getHeight()` 拿到的是全屏高，`baseRy = itemH * 0.62` |

### 修了什么

1. **LensView 移到 Activity decor 的全屏 overlay**：能冒出胶囊上缘、
   能跟手画到任何位置，却完全不参与底栏测量。触摸点统一经
   `decorXY()` / `decorX()` 换算成 decor 坐标（含弹簧对齐目标点）。
2. **浮层基准固定 58dp**，不再读 `getHeight()`，任何父容器异常都不会
   再把它放大成巨柱。
3. **外层透明容器保住悬浮留白**：调用处 `root.addView(view)` 会用默认
   LayoutParams 覆盖子 View 自带的 margin，导致 14dp 四周留空失效；
   现在 margin 挂在 `outer → shell` 这一层，调用处覆盖的是 outer。
4. **AppBar 避开状态栏**：按 `status_bar_height` 加顶部 padding，
   Android 15+ edge-to-edge 下标题不再压到挖孔/状态栏上。
5. **独立控制台副标题动态化**：`v3.3.0` / `v1.3.0` 是写死的字面量，
   现在读 `AppInfo.VERSION`；内嵌控制台读 `EngineInfo.VERSION`。
   「v3.3.0 新增（本版）」这类历史标题改成中性文案。

### 覆盖 5 个 APK

统一主包 + 全 ABI 包（**v4.3.1 / 15**）、ChmlFrp arm64 + allarch
（**v3.6.1 / 25**）、Cpolar 单包（**v1.7.1 / 13**）。
`GlassDock.java` 五份同步重生成，`UiFrame` 与互链同步。

### 校验与边界

- 三仓库全量 javac + 5 个 APK v1/v2/v3 签名
- 静态断言覆盖：decor overlay / 固定 58dp / outer 容器 / 动态副标题 /
  AppBar 状态栏留白 / 五份类一致
- **依然没有真机验证**：底栏高度、浮层冒出上缘、拖拽对齐手感请装一次确认

## v4.3.0 · 卡片样式底栏（酷安式五件事）· 5 个 APK 全量同步

这一轮来自抖音短链 + 你补的文档拆解。**先说链接**：`v.douyin.com/DRn5mFFTgTc/`
抓取只返回页面壳和 `Loading CSS chunk failed`，拿不到视频正文，所以
**全部按你提供的文字文档实现**（五件事 + 开发规划 + 参数面板），没有凭空补细节。

**技术边界也必须讲清**：文档里的 `backdrop-filter` / WebGL Shader / SVG 滤镜
是前端方案，LSPosed / `UIGlassEffect` 是系统级方案。我们是纯 Java Canvas
绘制的 Android View，**拿不到底层已绘制像素做实时折射**，做的是等价观感：
半透明玻璃层 + RGB 三通道错位描边（描边）+ 图标放大重绘 + 左上高光弧 +
柔和阴影。不是系统级光学折射，不需要 Root / LSPosed / 系统 API，零第三方依赖。

### 五件事逐条落地

| # | 文档要求 | 实现 |
| --- | --- | --- |
| ① | 悬浮胶囊，四周留空，内容滚动可透出，选中项绿色图标 + 浅灰小胶囊 | 底栏改半透明 `0xCC101827` 圆角 26dp 胶囊，左右 14dp / 上下留白；页面底部 padding 加到 92dp，`clipChildren(false)`；选中项 `GlassDock.selectedPill()` 浅灰胶囊 + 蓝色图标 + 顶部指示条 |
| ② | 按住冒出超出底栏高度的浮层玻璃浮层，松手缩回 | `LensView` 用贝塞尔 Path 画上尖下圆的浮层，中心略高于手指；DOWN 显示、UP/CANCEL 隐藏 |
| ③ | 放大、折射、彩虹描边 | 浮层内按 `zoom%` 放大重绘图标；红/绿/蓝三次错位描边模拟色散；`RadialGradient` 玻璃主体 + 高光弧 + 阴影 |
| ④ | 跟手、快速滑动拉长、松手带回弹弹簧对齐到最近图标并切页 | `DockFrame.onInterceptTouchEvent` DOWN 不拦截（保住普通点击）、MOVE 超 12dp 接管；按速度 `stretch` 横向拉长；`ValueAnimator + OvershootInterpolator` 回弹对齐，结束触发 `acts[nearest]` 切页 |
| ⑤ | 中间＋仅点击，拖拽时被跳过、对齐到两侧最近图标 | 胶囊上缘正中悬浮 `＋`，点击弹快捷菜单；**不在 `items[]` 对齐候选里**，拖拽天然跳过 |

**参数面板**（长按底栏或设置/外观页进入，5 个 APK 通用）：5 个模块独立开关
+ 浮层大小 / 放大倍数 / 描边强度 / 弹簧刚度 4 个 SeekBar + 恢复默认。
`ActivityManager.isLowRamDevice()` 或 `maxMemory < 128MB` 时**默认关光学**，
用户仍可手动开。文档提到「背景要有滚动图片文字才能完整呈现折射」——
我们的页面内容会滚到胶囊下方透出，纯色背景下高光/阴影仍保留。

### 覆盖范围（5 个 APK）

| 包 | 仓库 | 版本 |
| --- | --- | --- |
| 统一主包 / 全 ABI 包 | unified-launcher | **v4.3.0 / 14** |
| ChmlFrp arm64 / allarch | chmlfrp-launcher | **v3.6.0 / 24** |
| Cpolar 单包 | cpolar-launcher | **v1.7.0 / 12** |

统一壳 `NavBar` 委托 `GlassDock.wrap`；两个内嵌控制台与两个独立控制台
各放一份同款 `GlassDock.java`（5 份，纯 package 替换，逻辑完全一致）。
`UiFrame` 补 `clipChildren(false)`、页面底部 92dp、去掉贴底硬分隔线。

### 校验与边界

- 三仓库全量 javac：统一壳 **993 classes** / chm **352** / cpo **267**
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项不变
- **没有真机验证**：完成本地编译、5 包签名与静态断言；浮层冒出上缘是否
  被 ROM 父容器裁剪、触摸拦截与回弹手感、4040 取地址仍建议装一次确认
- 每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档），不用提醒

## v4.2.0 · 4 Tab 导航架构 + 公网网址 + 后端语言识别

这一轮来自第二组真机截图（v4.1.0 装上去之后）：首屏还是太长、
「本地建站」弹窗按钮一屏塞不下、状态卡里看不到公网地址，以及一个很关键的
问题 —— **「为什么是 HTML？别的语言后端怎么办？」**

### ① UI 架构重做：从「一条长 ScrollView」到 4 个 Tab

v4.1.0 把颜色统一了，但所有东西仍堆在一个 `root` LinearLayout 里：
品牌条 + 状态卡 + 5 个行动卡 + 常用工具 + 引擎总览 + 本机环境 +
本地建站 + 27 个折叠按钮。真机上要滚很久。

新增 `UiFrame.java` + `NavBar.java`，把骨架抽出来：

```
FrameLayout（外层，启动动画仍可叠）
 └ LinearLayout
    ├ AppBar      统一隧道 + v4.2.0 chip + 状态点 + 随页变化的副标题
    ├ FrameLayout  4 个 ScrollView 叠放，只显示当前页（weight=1）
    └ NavBar       底部 4 Tab：首页 / 站点 / 工具 / 关于
```

- **首页**：公网地址大卡 + 当前状态 + **3 个**主行动 + 一行跳转，一屏能看完
- **站点**：本地站点 / 文件 / 模板 / 日志 + 后端识别 + 外部服务接入 + 创意工具
- **工具**：引擎总览 + 本机环境 + **3 个独立折叠分组**（诊断 / 外观 / 版本），
  不再是 27 个按钮一个大折叠；每组展开状态各自记忆
- **关于**：版本、源码核对、仓库、免责、引导，信息密度低

切页只切 `visibility`，不重建 View，计时器 / 输入内容 / 折叠状态都不丢。
`Design.java` 同步升级为 统一版：补了 `NAV_BG / NAV_ACTIVE / BAR_LINE`、
8pt 网格常量 `S4~S24`、三级圆角 `R_SM/R_MD/R_LG`，是唯一色板与唯一间距源。

### ② 当前状态加上公网网址（需求 2）

新增 `PublicUrl.java`，三路聚合，**全部只读本机、不联网上传**：

| 来源 | 怎么取 | 可信度 |
| --- | --- | --- |
| Cpolar | 本机 `127.0.0.1:4040/api/tunnels` → `public_url` | 隧道在线才有，最准 |
| ChmlFrp 配置 | 当前 `frpc.ini/toml` 的 `custom_domains` / `subdomain` / `remote_port` | 配置写了不等于已连接 |
| ChmlFrp 面板缓存 | `TunnelStore` 里缓存的隧道 `domain` | 配置没写域名时兜底 |

- 过滤 `127.0.0.1 / localhost / 192.168 / 10. / 172.16~31`，不把内网地址当公网
- 首页新增**公网地址大卡**：显示 URL、引擎、隧道名、→ 本地端口；
  「📋 复制 / 🌐 打开 / 📤 分享 / ⟳ 刷新」四个动作
- 状态卡新增「公网地址」行，并把「本地端口 / 访问协议」合并成一行，少一行不挤
- 每 10 秒（5 个 2s tick）异步刷新一次；`onResume` 与手动 ⟳ 也刷新
- **如实标注**：ChmlFrp 配置里的域名只是「可能会分配」，以控制台日志
  `login / proxy 成功` 为准；卡片里直接写出这个说明，不编造在线状态

### ③ 不再拥挤

- 首页行动卡从 5 个减到 3 个，其余全部移进对应 Tab
- 27 个高级功能拆成 3 个可折叠分组，默认收起
- 状态卡 5 行合并成 4 行；`menuRow` 加 300ms 防连点
- 顶部 AppBar 取代原来的大标题 + 3 个 chip + 品牌条 + 引导链接（4 行压成 2 行）
- 站点统计卡的计时器在 `onDestroy` 里移除，不再常驻

### ④ 创意功能与细节

| 新增 | 做什么 |
| --- | --- |
| 🧠 后端语言识别 | 扫描站点目录，按扩展名 + 特征文件识别 30+ 种语言 / 工程类型 |
| 📖 运行方案 | 按语言给具体步骤（Python / Node / Go / Java / C / C++ / Rust / PHP / sh…） |
| 🔌 外部服务接入 | 填端口 → 异步探测 → 生成该端口的隧道配置片段 → 复制 / 浏览器打开 |
| 🔎 本机端口速扫 | 一次扫 15 个常用端口，找出本机在跑的服务（异步、每个 260ms） |
| 📤 分享公网地址 | `ACTION_SEND` 文本分享，拿不到就回退复制 |
| 📊 站点实时统计 | 请求数 / 流量 / 错误 / 本机地址，2 秒刷新 |
| 🏷 站点 Tab「新」角标 | 标出本轮新功能，点进去自动清掉 |

### ⑤ 为什么是 HTML？别的语言后端怎么办？（需求 5，重点）

**先给结论**：HTML 只是「零依赖、一定跑得起来」的默认示例，**不是能力边界**。
隧道转发的是**本机端口**，不是文件。后端用任何语言写、跑在哪里都行，
只要它监听 `127.0.0.1:某个端口`，把同一个端口填进 ChmlFrp / Cpolar 隧道即可。

**本 App 内置只有两样**：

- `MiniWeb`：静态 HTTP 服务（HTML / CSS / JS / 图片 / 字体）+ `/api/health`
- `/system/bin/sh`：`/api/run` 与「代码速跑」，10 秒超时、32KB 上限、不提权

它**不内置** Python、Node、JVM、Go、C/C++ 编译器、Docker、MySQL、Redis，
也不联网下载二进制。所以「在 App 里直接跑 .py / .go / .java」这件事做不到，
我们也不假装能做到。

**怎么识别**（`BackendAdvisor.java`）：

- 扩展名：`.py .js .ts .go .java .kt .c .cc .cpp .h .hpp .rs .php .rb .cs .sh
  .wasm .jar .class .war .sql .db …`
- 特征工程文件：`requirements.txt / pyproject.toml / package.json / go.mod /
  pom.xml / build.gradle / Cargo.toml / CMakeLists.txt / Makefile /
  composer.json / Dockerfile / docker-compose.yml / .env`
- 输出「识别到了什么 + 依据 + 这一类该怎么办」，**识别 ≠ 能编译或执行**

**各语言具体方案**（App 内「按语言看具体方案」逐条可查）：

| 语言 | 怎么办 |
| --- | --- |
| Python | Termux `pkg install python` 或电脑/服务器上 `uvicorn main:app --host 127.0.0.1 --port 8000`，隧道填 8000 |
| Node / TS | Termux 或外部主机 `npm install && npm start` 监听 3000，隧道填 3000；纯前端 `.js` 可由 MiniWeb 静态托管 |
| Go | `GOOS=linux GOARCH=arm64 CGO_ENABLED=0 go build` 出 ELF，放进设备 `chmod +x` 后本机跑 |
| C / C++ | Android NDK clang 交叉编译成 `aarch64-linux-android` ELF，静态链接更省事；App 不内置编译器 |
| Java / Kotlin | Android 无标准 JVM，`java -jar` 跑不了；放电脑/服务器/容器跑（Spring Boot 内嵌 8080），或改写成 Android 原生代码 |
| Rust / PHP / Ruby / C# | 需运行时或交叉编译产物；外部主机起服务，隧道转发端口 |
| Shell | 本 App 唯一能直接执行的脚本；可做「胶水」调用设备上已有的可执行文件 |
| 静态前端 | MiniWeb 直接托管；需要动态接口就让外部后端同时提供页面，避免跨域与公网直连本机端口问题 |

**通用三步**：① 让后端在任意地方监听一个端口 → ② 「外部服务接入」探测
`127.0.0.1:端口` 能打开 → ③ 把同一端口填进隧道配置，启动，拿公网地址。

### ⑥ 校验与边界

- 三仓库全量 javac：统一壳 **909 classes** / chm 323 / cpo 238
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项不变
- **没有真机验证**：完成本地编译、5 包签名与静态断言；4 Tab 切换、
  Cpolar 4040 取地址、端口速扫仍建议装一次确认
- 版本：统一 **v4.2.0 / 13**，chm **v3.5.0 / 23**，cpo **v1.6.0 / 11**
- 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定
- 每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档），不用提醒

## v4.1.0 · 真机截图六连修 + UI 全部推倒重来

这一轮全部来自你发的 6 张真机截图，逐条对着改，不是凭感觉优化。

### ① 明明运行了却不显示（图 1 / 2 / 3）

**根因不是检测不到，是「只画了一次」**：

| 位置 | 原来 | 现在 |
| --- | --- | --- |
| 首屏「当前状态」 | `buildUi()` 时构造的静态快照，之后永远不刷新 | 持有 5 个 TextView 引用，`refresher` 每 2 秒 + `onResume` + 广播到达时 `refreshOverview()` |
| 引擎总览卡 | 只读本进程 `FrpService.isRunning()` | 改读 `LiveState`，综合本进程 / 独立控制台广播 / 端口探测 |
| 「一键部署」弹窗 | 一次性 `DeployStore.summary()`，启动后 dismiss 再重开（闪一下） | 原地每 1.5 秒刷新状态文本与运行行，不重开 |

**跨进程**：你在独立 `chmlfrp-launcher` / `cpolar-launcher` 里启动隧道时，
统一壳是另一个进程，静态变量读不到。现在 4 个 Service 启停都发
`net.lyu323.unified.STATE` 广播，统一壳用 `RECEIVER_EXPORTED` 动态接收；
再兜底每 3 秒异步探测本机 `9200` / `4040`，即使广播没到也能显示
「外部控制台运行中（来源）」。

### ② UI 全部推倒重来（统一壳 + 两个控制台 + 内嵌控制台）

新增 `Design.java`（统一壳）与 4 份 `Ui.java` / 4 份 `Theme.java` 共用
**统一版** 色板：浅色底 `#080C13`、单层卡片 `#121A27`、单一蓝色强调
`#5EE6C4`、语义色 OK/WARN/ERR/INFO，20dp 圆角、8pt 网格、清晰字号阶梯。
不再有满屏青绿渐变和层层描边。

- 统一壳：去掉 hero 大渐变卡与四宫格色块 → 品牌条 + 状态卡 +
  `actionRow` 大行卡；「常用工具 / 本地建站 / 更多功能」里 **32 个等高按钮
  全部换成 `menuRow` 行式菜单**（图标 + 标题 + 副标题 + `›` + 细分隔线）。
- 两个独立控制台：`Theme.base()` 与默认主题换成 统一版，卡片/按钮/tab/弹窗/
  日志/输入框全部跟随；`heroCard` 圆角 24。
- 两个内嵌控制台：同一套 `Ui.java` 色板，header 也换深色。
- 弹窗 `Sheet`：浅色底、26dp 级圆角、顶部步骤徽章保留、按钮栏固定。

### ③ 控制台只显示统一版本（图 5）

**连 GitHub 线上代码核对过，不是猜的**：

| 仓库 | 线上文件 | 核对时 L39 |
| --- | --- | --- |
| chmlfrp-launcher | [AppInfo.java](https://github.com/lyu323/chmlfrp-launcher/blob/main/src/net/lyu323/chmlfrp/AppInfo.java) | `VERSION = "3.3.4"` |
| cpolar-launcher | [AppInfo.java](https://github.com/lyu323/cpolar-launcher/blob/main/src/net/lyu323/cpolar/AppInfo.java) | `VERSION = "1.4.4"` |

而统一壳内嵌的 `chm/EngineInfo.java` 还停在 **3.3.0**、
`cpo/EngineInfo.java` 停在 **1.4.0**（图 3 那行 `ChmlFrp v3.3.0 × Cpolar v1.4.0`
就是这么来的）；header 副标题只拼了 `BuildInfo.label()`，它返回
「统一 v4.0.10」——所以你看不到控制台自己的版本。

修复：
- 两个 `EngineInfo` 同步，本轮三仓库统一升到 **v3.4.0 / v1.5.0 / v4.1.0**
- 内嵌 header 改成 `ChmlFrp 控制台 v3.4.0 · 统一 v4.1.0 · 安卓端 frpc · 免 Root`
- 新增「🌐 线上版本核对」页：列出本包 versionName/versionCode、两个控制台版本，
  三个按钮直接打开 `blob/main` 的 `AppInfo.java` / `BuildInfo.java`，不转述

### ④ 脚本运行器没效果 / 运行后自动关窗（图 6）

**根因**：`Sheet.add()` 里写死了 `real.onClick(v); d.dismiss();` ——
点「▶ 运行」弹窗立刻关掉，子线程的输出回来时 TextView 已经不可见，
看起来就是「没效果」。

- 新增 `Sheet.addStickyButton()`：点了**不关弹窗**；脚本运行 / 复制输出 /
  清空输出 / 站点刷新 / 日志清空全部改用它
- 运行中禁用按钮防重复，输出带耗时、退出码、成功与否
- `lastSnippetOut` 静态缓存：重开弹窗也保留上次输出
- `SnippetRunner` 输出读取 `join` 500ms → 1200ms，超时分支也先 drain 一次

### ⑤ 站点全部优化（图 2）

- 启动前**异步**端口占用探测（600ms 超时放子线程，不卡 UI），被占用给具体报告
- 部署弹窗与站点状态页都改成每 1.5 / 2 秒原地刷新，不再 dismiss 重开
- 新增「📁 站点文件」浏览器：列目录、按名排序、点文件进编辑器、
  长按复制完整路径、新建 HTML 文件（文件名白名单校验）
- 状态行显示请求数、运行时长、本机地址；「本机预览」未启动时不跳浏览器而是提示
- 模板库 / 端口速查 / 备份保持，入口统一收进行式菜单

### ⑥ 关弹窗要重新下载 + 下载速度（问题 6）

**根因**：`localDownload()` 每次开弹窗都 `ApkDownloader.start()` 起一条新线程，
回调挂旧弹窗的 TextView 上，新弹窗从 0 显示 → 观感就是「重新下载」。

- `ApkDownloader` 改成 **URL 单例任务表**：重复 `start()` 只换观察者 `t.cb`
  并回放 `state/progress/stats`，后台线程不依赖任何 UI 对象
- 弹窗「关闭（后台继续）」只 dismiss；只有显式「⏸ 取消下载」才暂停
- 已完成且校验通过的文件直接 `done()`，不重复下
- **4 连接分段并发**：先 `Range: bytes=0-0` 探总长，支持且 > 1MB 就分 4 段，
  每段独立 `.pN` 断点；完成后合并 + ZIP/Manifest 校验；不支持 Range 自动回退
  单连接 `.part` 断点
- 坏分段/坏 `.part` 一律删除，避免永远从坏断点续传
- 4 份下载器（统一壳 2 + 独立仓库 2）同步

### ⑦ 校验与边界

- 三仓库全量 javac：统一壳 **864 classes** / chm 323 / cpo 238
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项不变
- **没有真机验证**：完成本地编译、5 包签名与静态断言；
  `recreate()` 重绘、跨进程广播、4 段并发在你机型上仍建议确认一次
- 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定
- 每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档），不用提醒

## v4.0.10 · UI 设计系统化 + 五项实用功能

上一轮是「照着截图修 bug」，这一轮是**把观感做成可配置的系统**，并补齐几个
新手真正会用到的随身功能。三仓库同步。

### ① UI 设计：从「写死」变成「一处设置全 App 生效」

| 以前 | 现在 |
| --- | --- |
| 每个页面字号、间距写死，想调大字号要改几十处 | 新增 `UiPrefs`：`text()` / `mono()` / `btn()` 读 `sp()`，`dp()` / `lp()` 读 `density()`，`pulse()` 读 `motion()`。改一次偏好，主界面、弹窗、按钮、卡片全部同步 |
| 状态表达只有蓝色，看不懂好坏 | 四个语义色 `OK / WARN / ERR / INFO`，状态灯按语义上色 |
| 分区标题只有一个「▎」字符 + 一行蓝字 | `section()` 重做：渐变竖条 + 标题 + 细分隔线，长列表滚到哪都看得出分组 |
| 弹窗多步流程没有位置感 | `Sheet.step(cur,total)` 在标题右侧显示「2/5」徽章 |
| 首屏靠用户自己拼状态 | 新增「📊 当前状态」总览卡：本地站点 / 隧道进程 / 本地端口 / 访问协议四行状态灯，并按当前状态给「下一步该做什么」 |

**新页「🎨 外观与易用性」**：字号（标准 / 大字号 / 超大字号）、布局（舒适 / 紧凑）、
界面动效开关、4 色强调色，全部即时生效；点「立即重绘」重建主界面，也可「恢复默认」。
看不清字、嫌按钮太散、嫌呼吸灯晃眼，都有对应开关。

主界面新增「🎁 v4.0.10 新增」直达卡，5 个新功能不用翻到折叠区。

### ② 功能一：下载断点续传（4 份下载器同步）

网络断了、切 Wi-Fi、手动关掉再回来，已下载的 `.part` **不会丢**：
重试带 `Range: bytes=N-` 从断点继续，服务端回 `206` 就 append，
回 `200`（不支持 Range）才重头下。阶段播报会显示「↻ 从 5.2 MB 断点续传」。

配套收紧校验：文件过小 / 非 ZIP / 缺少 `AndroidManifest.xml` 时**删除坏的 `.part`**，
否则下次会一直从坏断点续传，永远下不完。超时文案也改成
「已保留进度，连上网可续传」。

### ③ 功能二：设置备份 / 恢复（`BackupStore`）

换机、重装、清数据前点「📤 导出并复制」得到一段 `UNIBAK1:` 开头的文本，
新设备点「📥 导入并恢复」粘贴即可还原观感、常用开关、部署端口与两个开关。

**隐私边界写死**：白名单导出，不含令牌 / API Token / 配置内容 / 运行日志 /
崩溃日志 / 站点文件 / 使用记录；只在剪贴板与本机 `SharedPreferences` 之间流转，
零权限、零联网、不上传。

### ④ 功能三：站点模板库（`SiteTemplates`）

不用会写 HTML 也能换个能跑的页面，4 套零外部依赖、离线可开：

| 模板 | 用途 |
| --- | --- |
| ① 简洁起始页 | 欢迎页 + 本机/公网地址说明 + 下一步三步指引 |
| ② JSON 迷你后端演示 | 演示 `fetch('/api/run')`，说明需先在部署设置开启脚本 API |
| ③ 服务状态页 | 端口、协议、两条最常见坑做成落地速查页 |
| ④ 维护中页面 | 临时维护提示，改完再换回来 |

写入前自动把当前 `index.html` 备份成 `index.html.bak`，随时「↩ 恢复上一版」。

### ⑤ 功能四：本机使用记录（`UsageStore`）

新手最常问「我刚才点了什么、哪一步没成功」。按时间记 60 条本地事件，
只记**动作与结论**（一键启动 / 端口探测 / 下载 / 外观 / 模板 / 备份 / 改端口），
不记令牌、配置、日志正文、站点文件。可一键复制、一键清空，数据只在本机。

### ⑥ 功能五：端口速查 + 一键改端口

把「我该填哪个端口」做成一页：8080（本 App 默认）/ 8000 / 3000 / 80 / 4040 / 9200
各自用途，1024~65535 规则，以及「改完这里还要同步改控制台隧道配置并重启隧道」的提醒。
可直接输入新端口保存，或跳「🔌 探测当前端口」。

### ⑦ 引导与三仓库

- 新手引导从 4 步扩到 **5 步**，新增「⑤ 进阶功能在哪」讲清主界面从上到下的排布
- 两个独立控制台同步：断点续传（下载器已重写）+「🆕 v4.0.10 同步了什么」说明入口
- 版本：统一 **v4.0.10 / code 11** · chm **v3.3.4 / 21** · cpo **v1.4.4 / 9**
- 5 个 APK 与 3 仓库互链常量同步到新 tag

### ⑧ 校验与边界

- 三仓库全量 javac：统一壳 **841 classes** / chm 322 / cpo 237
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项不变
- **没有真机验证**：完成本地编译、5 包签名与静态断言，`recreate()` 重绘与安装拉起
  仍需在你机型上确认一次
- 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定
- 每轮同步 GitHub（三个仓库 main + tag + 正式 Release + 归档），不用提醒

## v4.0.9 · 真机反馈三连修：下载 / UI / 启动与访问

这一轮是**真机截图驱动的修复**，不是凭空加功能。三张 App 截图 + 两张浏览器错误页
分别对应三个真问题，逐条落地。

### ① 下载：不显示实时网速 + 下载完没拉起安装

**根因（三个叠加）**

| # | 问题 | 原因 |
| --- | --- | --- |
| 1 | 只有一根光秃秃的进度条 | `ApkDownloader` 只在每 256 KB 回调一次 `progress(done,total)`，界面只 `setProgress`，没有网速、百分比、已下大小、剩余时间、阶段播报 |
| 2 | 下载完没弹安装 | 用的是 `Intent.ACTION_VIEW` + `application/vnd.android.package-archive`，部分国产 ROM（OriginOS / vivo 等）只认 `ACTION_INSTALL_PACKAGE`，`ACTION_VIEW` 会静默失败或跳浏览器 |
| 3 | 即使换了 action 也拉不起 | `targetSdk 35` 必须声明 `REQUEST_INSTALL_PACKAGES` 且用户开启「允许安装未知应用」；原来两样都没做，也没有授权引导 |

**修复**

- `ApkDownloader`（统一壳 2 份 + 独立仓库 2 份，共 4 份统一重写）：
  每 400 ms 采样瞬时速度 `stats(speedBps, etaSec)`，新增 `state(String)` 播报
  「连接中 / 开始下载 / 校验中 / 正在拉起安装」；下载完额外用 `ZipFile` 校验
  `AndroidManifest.xml` 条目，避免把截断文件当 APK
- 新增 `ApkInstaller`（3 份）：先 `canRequestPackageInstalls()` 检查 → 没授权跳
  `ACTION_MANAGE_UNKNOWN_APP_SOURCES` 并给明确文案 → 有授权走
  `ACTION_INSTALL_PACKAGE` → 失败降级 `ACTION_VIEW` → 再失败复制 APK 路径兜底
- 三个 `AndroidManifest.xml` 补 `REQUEST_INSTALL_PACKAGES`
- 下载弹窗重做（5 处）：`42% · 5.0 MB / 12.0 MB` + `⚡ 1.2 MB/s · 约剩 8 秒` +
  阶段状态 + 进度条着色 +「重新安装 / 复制路径 / 关闭」按钮。拉起成功显示
  「✅ 已拉起系统安装界面」，失败显示具体原因而不是一个 Toast 就没了

### ② UI：白底白字、内容被裁、30 个按钮压脸

**根因**

| 截图 | 现象 | 原因 |
| --- | --- | --- |
| 代码速跑 / 部署设置 | 输入框是**纯白底 + 浅色字**，端口 `8080` 和脚本模板几乎看不见 | `input()` 用了 `android.R.drawable.edit_text`（系统浅色九宫格），却把 `setTextColor` 写死成 `0xFFE4F0FB` |
| 代码速跑 | 底部「约束：不提权…」只剩半行 | `Sheet` 的 `MaxScroll` 在父容器 `WRAP` 下收到 `UNSPECIFIED`，ScrollView 把内容全部撑开 → Dialog 超高 → 底部被系统裁掉 |
| 主界面 | 30+ 按钮平铺，新手不知道点哪 | 没有层级、没有引导、没有分组 |

**修复**

- `input()` 自绘深色圆角底 + 强调色描边 + 浅色文字 / hint / 选中色，
  API 29+ 再给深色光标（`setTextCursorDrawable`）
- **`MaxScroll.onMeasure` 改成显式 `AT_MOST max`** —— 这是内容裁切的根治，
  短内容仍贴合，长内容自己滚，底部按钮栏永远可见
- `Sheet` 渐变底 / 圆角 22 / 标题渐变竖条 / 副标题徽章 / 内容与按钮之间的分隔线
- `btn()` 三档层级重做：主按钮渐变 + 次按钮细描边 + 危险按钮暗红描边，圆角 12、高度 44
- **主界面新手重构**：
  - hero 卡改成「👋 第一次用？3 分钟就能跑通」+ 一句话说清 App 边界 + 引导入口
  - 首屏「常用」四宫格：`🚀 一键启动` / `🌐 本地建站` / `🩺 访问排障` / `📦 下载中心`
  - 原来 30+ 个按钮收进「▼ 展开全部功能」，**默认折叠**，状态记在 sp
  - 首次启动自动弹 4 步引导（可跳过、可随时再看）
- 两个独立控制台同步加「📖 新手引导」「🩺 公网访问排障」入口与 `AccessTips`

### ③ 启动功能 / 无法访问（两张浏览器错误页）

| 截图 | 现象 | 诊断 |
| --- | --- | --- |
| 页面不存在 · Powered by ChmlFrp | 「请检查隧道是否正在运行，以及域名 DNS 设置和隧道配置是否正确后重试」 | 请求到了节点但找不到隧道/域名，或**隧道指向的本地端口上根本没有服务**。以前 App 不检查这一层 |
| 出错 -159 · `ERR_SSL_UNRECOGNIZED_NAME_ALERT` · `https://ltw.frp.one/` | DNS 解析正常、Wi-Fi 信号强、云端加速已开，但 TLS 握手断开 | **免费三级域名只有 HTTP，被用 `https://` 访问了**。节点没为该域名签证书，浏览器发 SNI 时服务端不认这个名字。地址栏自动补 https 或云端加速强制升级都会触发。修法就一句：**改用 `http://`** |

**修复**

- 新增 `PortProbe`：TCP + HTTP 两级探测 `127.0.0.1:port`（600 ms 超时），
  明确告诉用户「本地端口上有没有服务」，这是「页面不存在」最常见的原因
- 新增 `AccessDoctor` / `AccessTips`：5 类症状可点选（证书名不匹配 / 页面不存在 /
  本机通公网不通 / 超时 502 / DNS），每类给原因、逐条检查清单、具体做法、
  「🔌 探测本地端口」「🔒 把 https 改成 http」「📋 复制综合报告」按钮
- 新增「🚀 一键启动」串联页：预检 → 起站点 → 探测端口 → 复制隧道配置 → 提示用 http 访问
- `DeployStore.tunnelSnippets()` 明确写 **⚠️ 免费三级域名请用 `http://`，不要用 `https://`**，
  并解释 -159 不是隧道挂了
- `AccessDoctor.forceHttp()` 一键把 `https://ltw.frp.one/` 转成 `http://ltw.frp.one/`

### ④ 三个仓库同时更新

| 仓库 | 版本 | 这轮 |
| --- | --- | --- |
| `unified-launcher` | v4.0.7 → **v4.0.9** / code 10 | 上述全部 |
| `chmlfrp-launcher` | v3.3.2 → **v3.3.3** / code 20 | 下载修复 + 安装拉起 + 引导/排障 + 互链 |
| `cpolar-launcher` | v1.4.2 → **v1.4.3** / code 8 | 同 chm |

5 个 APK（统一 2 + chm 2 + cpo 1）与 3 个仓库互链常量同步更新到新 tag，
`📦 全版本下载中心` / `📦 相关版本` 不会再指向旧版。

### ⑤ 校验与边界

- 三仓库全量 javac：统一壳 **815 classes** / chm 321 / cpo 236
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项（新增 `REQUEST_INSTALL_PACKAGES`）
- 版本 4.0.9 / code 10；包名、签名、`extractNativeLibs="true"` 不变
- **没有真机验证**：完成本地编译、5 包签名、静态断言；安装拉起逻辑按 Android 官方
  `ACTION_INSTALL_PACKAGE` + `canRequestPackageInstalls()` 实现，仍需你在自己机型上确认一次
- 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定
- 每轮都会同步 GitHub（三个仓库 main + tag + 正式 Release + 归档），不用提醒

## v4.0.8 · 创意功能（本地建站 / 一键部署 / 代码速跑）+ 三处 UI 优化 + 三仓库互链

### ① 加其他功能和创意：能落地的都做了，跑不了的也如实写清楚

用户举例「后端代码运行 + 一键部署网站」。安卓上没有自带 Node / Python / Docker，
画饼不如做一套**零依赖、真的能跑**的：

| 新功能 | 实现 | 入口 |
| --- | --- | --- |
| **🌐 MiniWeb 本地网站服务器** | 纯 Java `ServerSocket` 写的 HTTP/1.1 服务，零第三方依赖、零 Root。静态文件 / MIME / 目录索引 / `index.html` / canonical 路径防穿越 | 「🚀 一键部署」→ 启动 |
| **🧩 轻量后端 `/api/run`** | 把一段 sh 脚本当接口跑，stdout 包成 JSON 返回。默认关闭、需一次性 token、8 秒超时、32 KB 输出上限、局域网模式强制拒绝 | 部署设置 → 开启脚本 API |
| **💻 代码速跑** | App 内粘贴脚本 → 子线程 `ProcessBuilder("/system/bin/sh","-c",...)` → 回主线程看输出。4 个只读模板，不提权、不 su | 「💻 代码速跑」 |
| **✏️ 站点编辑器** | 直接编辑 `index.html` / `style.css` / `api.sh`，保存即生效（服务器每次请求都读文件，无需重启） | 「✏️ 编辑站点文件」 |
| **🚀 一键部署网站** | ① 起本地端口 → ② 本机 / 局域网预览 → ③ 生成 `frpc.ini` / `cpolar.yml` 片段 → ④ 复制进对应控制台启动隧道 → ⑤ 拿公网地址。内置一套可直接看的示例站点 | 「🚀 一键部署网站」 |
| **🌐 状态与访问日志** | 运行时长、请求数、流量、错误数、最近 120 条访问日志 | 「🌐 本地站点状态」 |

**明确跑不了**（App 内「ℹ️ 能做什么 / 不能做什么」页也写了，不画饼）：
Node.js / Python / PHP / Docker / MySQL / Redis —— 都需要额外可执行二进制或运行时，
本 App 不内置、不下载、不提权。**公网访问靠你自己的 ChmlFrp / Cpolar 隧道，
本 App 不提供任何服务器、节点或域名**；MiniWeb 是进程内普通线程、不是前台服务，
不承诺 7×24 保活。

安全上：默认只绑 `127.0.0.1`；`/api/run` 默认关闭且带 token；开局域网（0.0.0.0）
时强制禁用脚本接口，避免别人远程执行脚本。

### ② 优化 UI 三个仓库

| 仓库 | 三处可感知的优化 |
| --- | --- |
| **统一壳** | ① 分区标题加左侧色条 + 渐变 `gradientCard` + 首屏 hero 卡，创意功能独立分组不再埋在 30 个按钮里；② `Sheet` 副标题改圆角徽章、主按钮加粗分级；③ 引擎卡片顶部加渐变高光条 |
| **chmlfrp-launcher** | ① `Ui.heroCard()` 渐变卡；② `Ui.chip()` 版本徽章；③ `Ui.sectionBar()` 带色条分区标题 + 设置页 hero 布局 |
| **cpolar-launcher** | 同上三个组件同步落地，设置页一致 |

（上一轮 v4.0.7 修的弹窗裁切 / 按钮断句 / 动态限高继续保留。）

### ③ 三个仓库同时更新 + 链接 5 个版本

三个仓库同一轮发版，App 内与 README 里都把 **统一 2 版 + chm 2 版 + cpo 1 版** 互链：

| 分组 | 产物 | 大小 | 直链 |
| --- | --- | --- | --- |
| 统一 2 版 | `UnifiedLauncher-v4.0.8.apk` 主包 | 12 MB | `unified-launcher/releases/download/v4.0.8/` |
| 统一 2 版 | `UnifiedLauncher-v4.0.8-allabi.apk` | 30 MB | 同 tag |
| chm 2 版 | `ChmlFrpLauncher-v3.3.2-arm64.apk` | 13 MB | `chmlfrp-launcher/releases/download/v3.3.2/` |
| chm 2 版 | `ChmlFrpLauncher-v3.3.2-allarch.apk` | 41 MB | 同 tag |
| cpo 1 版 | `CpolarLauncher-v1.4.2.apk` | 34 MB | `cpolar-launcher/releases/download/v1.4.2/` |

- 统一壳新增「📦 全版本下载中心」：5 个条目点开显示详情 / 打开直链 / 复制链接，
  外加 3 个仓库主页 + 归档 Release 入口，可一次复制全部链接
- 两个独立启动器各加「📦 相关版本 / 三仓库互链」页（各自 `RelatedLinks` 常量表）
- 三个仓库的 README / CHANGELOG / Release Notes 全部交叉链接
- 链接集中在 `ReleaseLinks.java` / `RelatedLinks.java` 单一来源，不会出现旧 tag

| 仓库 | 版本 | 这轮更新 |
| --- | --- | --- |
| `unified-launcher` | v4.0.7 → **v4.0.8** / code 9 | 上述全部 |
| `chmlfrp-launcher` | v3.3.1 → **v3.3.2** / code 19 | UI 三组件 + 互链页 + 文档 |
| `cpolar-launcher` | v1.4.1 → **v1.4.2** / code 7 | UI 三组件 + 互链页 + 文档 |

### ④ 校验与边界

- 三仓库全量 javac 通过：统一壳 **764 classes** / chm 312 / cpo 227
- 5 个 APK 均 v1/v2/v3 签名；统一两个 APK 的 dex 完全一致；权限 7 项无新增
- 版本 4.0.8 / code 9；包名、签名、`extractNativeLibs="true"` 不变
- 未做真机验证，完成本地编译 / 签名 / 静态断言
- **每轮都会同步 GitHub**（三个仓库 main + tag + 正式 Release + 归档），不用提醒

## v4.0.7 · 自动识别版本 / UI 修裁切 / 新手注释层 / 三个仓库同步

### ① UI 优化（对照两张截图）

| 截图里的问题 | 根因 | 修复 |
| --- | --- | --- |
| 版本历史弹窗顶部被切掉半行字 | 整个弹窗套在一层 `ScrollView` 里，内容一长系统把外层滚动一点，内部列表顶部就跟着上移 | **去掉外层 ScrollView**：标题 + 按钮固定不动，只有中间内容区能滚，且一律从顶部开始；版本历史的「最近 6 条」改成静态摘要，完整时间线交给「查看全部」页 |
| 「进 ChmlFrp 控制台」被挤成两行断句 | 3 个按钮无条件三等分，长标签塞不下 | `Sheet.show()` 按屏宽**贪心分组自动换行**；按钮改单行 + ellipsize + 字号自适应；特别长的标签用 `addWideButton()` 独占一行 |
| 内容区在小屏顶出屏幕 / 大屏留白 | 各处写死 `dp(320)` | 新增 `sheetBodyHeight()` = 屏高 58%（夹在 180~430dp），配 `MaxScroll` 有最大高度的 ScrollView |
| 弹窗视觉偏素 | 纯色标题行 | 标题前加强调色小圆点、圆角 20dp、描边跟随强调色 |
| 引擎卡片状态不醒目 | 裸文字 | 改成圆角**状态胶囊**（运行中 / 未运行），并加「⚡ 预检启动 / 📄 日志 / ℹ️ 详情」三个高频快捷按钮，不用再点「⋯」翻菜单 |

### ② 统一壳里的 chm / cpo 引擎优化 + 新功能

- **🧩 引擎能力对比**：两个引擎的功能清单全部读自各自的 `EngineInfo.FEATURES`，
  以后加功能只要在数组里加一行，对比页自动多一条，不用改布局
- **ℹ️ 引擎实时详情**：模块版本、内核路径、ELF 架构、文件大小、运行状态、
  运行时长、当前包型、系统 ABI，全部运行时读取
- **🔍 版本与包型自检**：见 ⑥
- 两个控制台的设置页也各加了「🔍 引擎 / 版本自检」入口，与统一壳同步

### ③ 代码加注释，让新手也能看懂

不是给 25,000 行机械地每行加注释，而是做**三层可读的导览**：

| 层 | 内容 |
| --- | --- |
| `CODE_GUIDE.md` | 20 分钟读码指南：目录地图、启动时序、最常改的 8 件事、两个包怎么来的、关键类速查、6 条「别踩」规矩、构建与排错 |
| `package-info.java` × 3 | 根包 / chm / cpo 的包级说明书，IDE 打开包就自动显示 |
| 源码「【新手导读 ①~⑦】」 | 给 8 个核心文件补类级教程式注释：`BuildInfo`、`VersionScan`、`EnginePanel`、`EngineInfo`×2、`KernelCompat`、`UnifiedActivity.Sheet`——解释「为什么这么写」而不只是「做了什么」 |

三个独立仓库（`chmlfrp-launcher` / `cpolar-launcher`）也各自加了 `CODE_GUIDE.md`、
`package-info.java` 和 `AppInfo` 注释。

### ④ allabi 和普通版有什么区别（App 内也能看到答案）

| | 主包 `UnifiedLauncher-v4.0.7.apk` | `-allabi.apk` 兼容包 |
| --- | --- | --- |
| 内核 ABI | 只有 `arm64-v8a` | `arm64-v8a` / `armeabi-v7a` / `x86_64` |
| 下载 | 约 12 MB | 约 30 MB |
| 安装后 | 约 43 MB | 约 62 MB |
| 适用 | 2020 年后的 arm64 安卓机 | 32 位 / x86_64 设备 |
| 代码 / 功能 / 签名 / 权限 | **完全相同** | **完全相同** |

**唯一区别就是多带了几份内核。** 系统安装时只会解压 primary ABI 那一份，
多带的在这台设备上永远不会被读取，所以主包把那 17 MB 省掉了。
App 内「🔍 版本与包型自检」会**运行时打开 APK 数 ABI 目录**，自动告诉你
现在装的是哪一种，并列出实测的 ELF 架构，不用自己猜。

### ⑤ cpo 和 chm 两个独立启动器同步更新

| 仓库 | 版本 | 同步内容 |
| --- | --- | --- |
| `chmlfrp-launcher` | v3.3.0 → **v3.3.1** | `AppInfo`（版本单一来源 + 能力清单 + 自检）、设置页「🔍 版本自检」、`CODE_GUIDE.md`、`package-info.java`、源码注释 |
| `cpolar-launcher` | v1.4.0 → **v1.4.1** | 同上，并**修了一个真 bug**：Manifest 是 1.4.0 但 `UpdateChecker.APP_VERSION` 还写着 1.3.0，界面上会显示两个不同版本号。现在 `APP_VERSION = AppInfo.VERSION` |

统一壳内嵌的两个控制台（`chm/MainActivity`、`cpo/MainActivity`）也同步加了自检入口，
共用根包的 `EnginePanel.report()`，逻辑一套、四处可用。

### ⑥ 自动识别 chm / cpo 当前版本

以前界面里写死 `ChmlFrp v3.3.0 × Cpolar v1.4.0`，升级模块就过期。现在：

- 两个模块各有一个 `EngineInfo`（版本 / 名称 / 内核 / 配置说明 / `FEATURES` 能力清单）
- `BuildInfo.engineLine()` / `repoLabels()` 运行时读它们，主界面副标题和「三个开源仓库」
  再也不会出现写死的版本号
- 新增 `VersionScan`：打开 APK（zip）数 ABI 目录 → 判断主包/兼容包；
  `PackageManager` 读系统实际装的版本；`Build.SUPPORTED_ABIS` 读设备架构；
  **读 ELF 文件头前 20 字节**判断每个内核的真实架构与位数
- 新增 `EnginePanel`：生成引擎自检报告，四个页面共用
- `KernelCompat` 的设备兼容报告里那句「APK 内含 3 个 ABI 目录」也改成运行时实测
  （主包只有 1 个，旧文案自相矛盾——用户截图里正好拍到了这条）

### ⑦ 校验与边界

- 版本 4.0.7 / versionCode 8；包名、签名、7 项权限、`extractNativeLibs="true"` 不变
- 两个 APK 的 dex 完全一致（同源码，只差内核）
- 未做真机验证，完成本地全量编译 / 双包签名 / 静态断言
- **每轮都会同步 GitHub**（main + tag + 正式 Release + 归档 Release + 两个独立仓库），不用提醒

## v4.0.6 · 体积再瘦身 + 启动顺序调整 + 4 项创意功能

### ① 下载 30 MB、安装后 62 MB —— 先说清楚这是什么，再给真实优化

**这 32 MB 不是缓存垃圾，也不是重复安装，是 Android 的硬性行为。**

| 段 | v4.0.5 实测 | 说明 |
| --- | --- | --- |
| 下载包（APK） | 30.45 MB | 5 个内核 so 用 deflate -9 压缩 |
| 系统解压的可执行内核 | 29.21 MB | `arm64-v8a/libfrpc.so` 12.75 + `libcpolar.so` 16.46 |
| odex / art 产物等 | ~2.3 MB | 系统编译 dex |
| **合计** | **62.35 MB** | 截图里的「应用 61.93 MB」 |

关键点：这两个内核是**可执行 ELF**，启动隧道时通过 `ProcessBuilder` 直接跑
`nativeLibraryDir` 里的真实文件路径。Manifest 声明
`android:extractNativeLibs="true"`，系统**必须在安装时把 primary ABI 那一份
解压出来**。而应用私有数据目录在 targetSdk 29+ 禁止执行二进制（W^X），
所以不能改成「运行时自己解压到 filesDir」来省掉这一步。
`extractNativeLibs="false"` 只适用于 `System.loadLibrary` 的 JNI 库，
对「把 .so 当进程 execve」无效——那条路根本没有真实文件路径。

**所以能优化的是「别为这台设备用不上的 ABI 白付钱」。** 实测 APK 里
**17.12 MB** 是 `armeabi-v7a` / `x86_64` 的内核压缩数据，而系统只解压
`arm64-v8a` 那一个目录——这 17 MB 在这台 vivo V2324HA 上永远不会被读取。

v4.0.6 做法：**主包只带 `arm64-v8a` 一套内核**，另外发布一个全 ABI 兼容包。

| | 下载包 | 安装后 |
| --- | --- | --- |
| v4.0.5 全 ABI | 30.45 MB | 62.35 MB |
| **v4.0.6 主包（arm64）** | **约 11.9 MB** | **约 43 MB** |
| v4.0.6 `-allabi` 兼容包 | 30.45 MB | 62.35 MB |

两个包同版本同签名，按设备选：2020 年后的安卓机（含你的 arm64-v8a）用主包；
32 位 / x86_64 设备用 `-allabi`，或在「🔬 内核体检」里导入对应架构客户端。
构建开关：`UNIFIED_LIBS_ABI=all OUT_SUFFIX=-allabi bash build.sh`。

**App 内新增「📦 存储占用 / 内核」页**：把上面四段数值实时读出来
（APK / nativeLibraryDir / filesDir / cacheDir），连同这段解释一起展示，
可一键复制报告、清理缓存、跳转内核体检。以后不用再猜「多出来的是什么」。

### ② 打开先 3D，再免责声明（你反馈的顺序）

v4.0.5 是「先弹免责声明 → 同意 → 补播 3D」，你截图里一打开就是一张声明，
后面才跟动画，观感割裂。v4.0.6 调整为：

| 场景 | 顺序 |
| --- | --- |
| 全新安装 / 清数据 | **3D 动画（可点跳过）→ 覆盖层完全移除 → 免责声明 → 同意 → 主界面** |
| 覆盖升级（已同意） | 3D 动画 → 直接主界面 |
| 关闭特效 / 低端机 | 直接免责声明 → 主界面 |

统一壳用 `maybePlaySplash(Runnable afterSplash)`，`UnionSplash` 移除自己后
回调 `showDisclaimer()`；chm / cpo 两个控制台同步，
`showPendingDisclaimer()` 带幂等标志，正常结束与 2600ms 看门狗都只会弹一次，
关掉 3D 或初始化失败也不会把声明吞掉。全程零重叠，且不会残留黑层。

### ③ 创意功能

- **📦 存储占用 / 内核**：四段实时数值 + 机制解释 + 复制报告 + 清缓存 + 内核体检入口
- **🎬 启动动画设置**：4 种样式（双引擎菱形 / 二十面体 / 隧道门 / 极简）、
  3 档时长（1.2 / 1.5 / 2.0 秒）、总开关；`SplashStage` 新增 `MODE_MIN`
  与可配 `durationMs`，右上角画「跳过 NN%」按钮并给全屏点击跳过
- **🎨 强调色**：4 色（深海蓝 / 统一青 / 星云紫 / 隧道绿），
  影响主按钮、卡片描边、版本 chip、启动舞台光弧与进度条，`recreate()` 立即生效
- **⏱ 运行时长**：两个引擎卡片实时显示「已运行 01:23」，
  复用 `FrpService.uptime()` / `CpolarService.startAt()`，零额外线程

### ④ UI 细节

- 启动舞台加「跳过 NN%」圆角按钮 + 百分比，进度条渐变跟随强调色
- 卡片描边 / 主按钮 / 版本 chip 统一跟随强调色，不再是各自写死的蓝色
- 引擎卡片描述行追加运行时长；底部版本行标注「轻量主包（仅 arm64-v8a）」
- `SplashStage` 极简模式下只画一层光环，低端机更省电
- 3 个新入口统一用现有 `Sheet` / `mono` 组件，风格与既有页面一致

### ⑤ 兼容与边界

- 版本 4.0.6 / versionCode 7；包名、签名、权限、`extractNativeLibs="true"` 不变，
  可直接覆盖安装
- 主包仅 arm64-v8a；其它设备请下 `-allabi` 包或导入内核，
  「内核体检」会给出明确提示
- 3D 关掉后首次启动仍会弹免责声明，流程不中断
- 未做真机验证，完成本地全量编译 / 双包签名 / 静态断言
- **每轮都会同步 GitHub**（main + tag + 正式 Release + 归档 Release），不用提醒

## v4.0.5 · 修「点完免责声明后全屏黑屏」（不闪退）

### 现象

安装新版本首次打开：免责声明弹出来，同时把 3D 启动界面盖住；点「我已阅读并同意」
之后弹窗消失，屏幕变成一片深蓝黑，什么都没有，状态栏还在 —— **进程没崩、没闪退**。

### 根因（确定性，不是玄学）

v4.0.4 统一 3D 启动层时把 `UnionSplash` 从 `extends View` 改成了
`extends FrameLayout` 薄包装，内部放 `SplashStage`，同时留下三个叠加问题：

| # | 问题 |
| --- | --- |
| ① | `UnionSplash` 自己 `setBackgroundColor(0xFF04070F)`，是 `MATCH_PARENT` 的**全屏黑底** |
| ② | 构造里 `s.start(null)` —— 播放结束回调传了 **null**，没人移除这个容器 |
| ③ | `SplashStage.finish()` 只把自己 `setVisibility(GONE)`，不动父容器 |

结果：1.5 秒动画播完，内部舞台隐藏，但那个黑色 FrameLayout **永远留在统一壳
`frame` 里，盖住 ScrollView 主界面**。免责声明是另一个 Window 的 Dialog，层级更高，
所以能显示在黑层之上；点「同意」后 Dialog dismiss，剩下的就是那层黑底 —— 正是截图。
它没有抛异常，所以不闪退、崩溃日志里也查不到。

同类隐患还有两处：
- `SplashStage.finish()` 自己先淡出 300ms 再 GONE，父容器黑底会先露出来，
  chm/cpo 虽然会 `removeView(ov)`，中间仍有一瞬黑闪；
- `Transition.enter()` 把 `decorView` 设成 `alpha=0` 再动画回 1，若动画被
  免责声明 Dialog / 权限弹窗 / 生命周期打断停在 0，整个界面全透明 → 也是黑屏。

### 修复

**① 启动层不再自己淡出，改由容器统一收尾**
`SplashStage.finish()` 去掉自身的 300ms 淡出 + `GONE`，改成直接回调 `onDone`，
由外层容器淡出并**把自己整个从 parent 移除**。`onDone == null` 时走
`dismissSelf()` 兜底。`start()` 额外挂 `DURATION+600ms` 超时强制 `finish()`，
防止 `AnimatorListenerAdapter.onAnimationEnd` 因窗口失焦没回调。

**② `UnionSplash` 去掉黑底 + 自移除 + 双保险**
不再设背景色（夜空由 `SplashStage.onDraw` 铺满绘制）；`s.start(removeSelf)`
在结束时摘掉自己；再加 2400ms `postDelayed` 兜底。即使所有回调都失效，
也不会留下任何全屏绘制层。

**③ 免责声明与 3D 不再同时出现**（你明确抱怨的那点）
首次启动改为：**先只弹免责声明，不加载 3D**；点同意、Dialog 完全消失后
（延迟 140ms）再补播 3D。已同意过的启动则直接播 3D。
两条路径都走同一个 `maybePlaySplash()`，3D 仍然保留，但不会再被弹窗盖住。
chm / cpo 两个控制台同步处理，用 `pendingFirstSplash` + `playSplashOnce()`
保证只补播一次，设置页手动重看声明不会莫名放动画。

**④ 三处看门狗，任何异常都不残留覆盖层**
- 统一壳：`UnionSplash` 2400ms 兜底
- chm / cpo：`ov` 2600ms 无条件 `removeView`（`ov` 是 clickable 全屏层，
  残留会挡住点击）
- `Transition.enter()`：700ms 后无条件把 `alpha / scale / translation` 复位成 1/1/0

**⑤ 顺手修的流程漏洞**
统一壳点「查看域名清单」时，`Sheet.addButton` 会自动 dismiss 免责声明，
但 `disclaimerAgreed` 没写 —— 等于没同意也能进主界面。现在看完清单点「知道了」
会延迟 140ms 重新弹声明（避开两个 Sheet 叠在一起的双层遮罩问题）。
另外把声明标题与「三个开源仓库」里写死的 `v4.0.1` 改成读 `BuildInfo.VERSION`。

### 兼容与边界

- 覆盖升级：已同意过的用户直接走 3D 分支；全新安装 / 清过数据的用户走
  「声明 → 同意 → 3D → 主界面」，两条路径都不会黑屏
- 3D 可在设置里关闭，关掉则不挂任何覆盖层
- `lowEnd()` 低端机自动跳过 3D，同样不挂层
- 版本 4.0.5 / versionCode 6；包名、签名、权限不变，可直接覆盖安装
- 未做真机验证，完成本地全量编译 / 签名 / 静态断言

## v4.0.4 · 瘦身 65% + 修连接测试闪退 + 统一 3D 启动 + 图标重设计

### ① 安装包从 94.76 MB 降到约 31 MB（你截图里那个数字）

原因很直白：APK 里 6 个内核二进制是 **stored（完全不压缩）** 塞进去的，
光 `lib/` 就 89.75 MB。实测 Go / 静态 ELF 的 deflate 压缩率 37~40%：

| 文件 | 原始 | deflate -9 |
| --- | --- | --- |
| `libcpolar.so` ×3（同一份 32 位 ARM） | 16.46 MB ×3 | 6.57 MB ×3 |
| `libfrpc.so` ×3（三个不同架构） | 12.75 / 13.06 / 14.54 MB | 4.74 / 5.01 / 5.50 MB |
| **合计** | **89.75 MB** | **34.97 MB** |

v4.0.4 做两件事：

1. `build.sh` 由 `zip -0` 改 **`zip -9`**。Manifest 早就声明了
   `android:extractNativeLibs="true"`，系统安装时会把压缩的 so 正常解压到
   `nativeLibraryDir`，运行时路径与可执行文件**完全没变**，不涉及 W^X、
   不涉及把二进制写进 `filesDir` 这种会被 targetSdk 29+ 禁止的做法。
2. 排除 `lib/x86_64/libcpolar.so`。它是 32 位 ARM ELF，x86_64 设备永远执行不了，
   放进去纯占 6.57 MB。`arm64-v8a` / `armeabi-v7a` 两份必须保留——系统只解压
   **primary ABI 那一个目录**，缺一份对应设备就找不到文件。x86_64 上现在由
   「🔬 内核体检」明确提示「请导入对应架构客户端，或只用 ChmlFrp 引擎」。

回退开关：极个别 ROM 安装器若不认压缩 lib，`UNIFIED_LIBS_STORE=1 bash build.sh`
可恢复旧 stored 打法。构建时会打印 raw / packed / 省了多少百分比。

### ② chm 连接测试闪退（你贴的日志，已修）

```
CalledFromWrongThreadException: Only the original thread that created a view
hierarchy can touch its views. Expected: main Calling: chm-conn-test
  at TextView.setText → MainActivity.refreshLog → MainActivity.log
  → MainActivity$210.run(Thread.java:1603)
```

根因：v4.0.3 新加的 `connectionTest()` 在子线程里调了 `log()`，
而 `log()` 内部直接 `refreshLog()` → `tvPill.setText()` / `tvGuard.setText()`。

**从根上修**，不是只改那一处调用：`log()` 现在把 UI 刷新做线程亲和判断，
非主线程一律 `h.post(...)`；`logOnce()` 走 `log()` 自动免疫；三个 Activity 的
`toast()` 也全部加了同样的保护，以后任何子线程调用都不会再炸。
`FrpService.append()` 是纯文件追加，留在子线程没问题。

顺手把 `CrashLog` 头部写死的 `v4.0.1` 改成 `BuildInfo.VERSION`——以前崩溃日志
里版本号是错的，排查时容易被误导。

### ③ 3D 启动界面统一 + 切换过渡

原来**三份** 3D 启动代码（统一壳 `UnionSplash` + chm/cpo 各一份 `SplashView`）
外加**两份**一模一样的 `Fx3d` 数学副本，时长还不一样（1800 / 2300 ms）。

v4.0.4 收拢成 `net.lyu323.unified.SplashStage` 一个渲染核心，三种模式：

| 模式 | 画面 |
| --- | --- |
| `MODE_UNION` | 双引擎交叠菱形 + 双层统一光环 |
| `MODE_CHM` | 旋转二十面体线框（三层描边辉光） |
| `MODE_CPO` | 三层同心菱形「隧道门」 |

改进：逐段插值的统一渐变光弧（不再是纯色线框）、入场淡入 + 缩放、
时长统一 **1500ms**（旧 2.3s 太拖）、点一下立即跳过、进度条、统一文字版式；
淡出后 `setVisibility(GONE)` + `setClickable(false)`，不再以透明 View 盖住界面
偷偷拦截点击；低端机自动降级粒子数与描边层数。旧的三个类改成薄包装，
MainActivity 零改动接入，两份 `Fx3d` 删除。

**切换界面**：`enterConsole()` 原本直接 `startActivity` 硬切一下，和 3D 特效割裂。
现在禁掉系统转场，目标页由 `Transition.enter()` 演 320ms「淡入 + 0.975→1 缩放
+ 上移归位」；点引擎卡片时 `Transition.press()` 先给按压缩放反馈再切，
不再有「点了没反应」的错觉。自动检查更新的延迟同步从 2900ms 降到 1800ms。

### ④ 图标重设计（你说不够细腻）

`make_icon.py` 重写，1536px 超采样：

- 深空蓝玻璃圆盘：对角渐变 + 中心径向微光 + 极细网格
- **逐段插值的统一光弧**（青 → 蓝 → 紫闭环），带三层高斯底纹，不再是一圈纯色线
- 60 格精细刻度环，颜色随角度渐变，状态外观
- 中心玻璃菱形：白色外描边 + 26 层内部蓝渐变 + 斜向高光 + 内阴影 + 顶点星芒
- 轨道光点带独立底纹，整体左右对称

兼容性四层（5 密度 / 方圆两套 / adaptive 66% 安全区 / SDK 23–25 回退）
保持不变，见 `ICON_COMPATIBILITY.md`。

### ⑤ UI：修图 54 弹窗「文字重影」

连接测试弹窗里，「启动预检 / 一键自检 / 所有隧道 / 连接测试 / 内核体检」这些
**背景按钮文字透过半透明卡片叠在正文上**，看起来像两层字。原因：卡片 alpha
`0xD2`、内容区 `0x00~0x30`、dim 只有 `0.52`。

修复：三档玻璃 alpha 上调到 `0xE2 / 0xF4 / 0xFC`，内容区统一给 `0xF6`
不透明底，dim 提到 `0.76 / 0.66`。卡片外观改由**底纹层 + 边缘描边 + 顶部高光**
承担，不靠「透出背景」——可读性优先。`chm` / `cpo` 两套 `GlassDialog` 同步处理。

### ⑥ 创意功能

- **📈 延迟趋势**：`NetProbe` 现在保留最近 12 次采样，通知栏那行变成
  `延迟 23 ms · 优 · ▂▃▅▃▂▇ · 抖动 18 ms`；统一壳可看两个引擎的迷你波形。
  波形用 Unicode `▁▂▃▄▅▆▇█` 按相对区间归一化，零依赖、通知栏也能显示。
- **🩺 运行健康分**：把延迟(40) / 抖动(20) / 内核(15) / ChmlFrp 登录(15) /
  Cpolar authtoken(10) 汇总成 0~100 分 + 一句人话建议，一键复制成诊断卡。
  纯读本机缓存，不联网、不上传。
- **📸 配置快照 / 一键回滚**：每次在控制台保存配置或 YAML 自动留一份，
  最多 5 份，改坏了能回到上一个能跑的状态。只存本机 SP，展示/复制时脱敏，
  回滚用原文（否则 token 会丢）。统一壳可查看、回滚、删除、手动存一份。
- 连接测试报告新增趋势行；`SelfTest` 仍覆盖 16 项通知字段全组合。

### ⑦ 其它细节

- 版本号统一 `BuildInfo.VERSION = "4.0.4"` / versionCode 5；
  统一壳底部写死的 `v4.0.1` 修掉
- `Config.write` / `CpolarConfig.write` 接入自动快照
- x86_64 缺内置内核时提示改为「导入对应架构 / 或只用 ChmlFrp 引擎」
- 删除两份无引用的 `Fx3d.java`，源码更干净
- 权限仍 7 项无新增；`extractNativeLibs="true"` 保持不变
- **每次都会同步 GitHub**（main 推送 + tag + 正式 Release + 归档 Release），
  已记住，不用再提醒

### 边界与风险

- 压缩的 `lib/*.so` 依赖系统按 `extractNativeLibs="true"` 解压，这是标准行为；
  仍提供 `UNIFIED_LIBS_STORE=1` 回退
- x86_64 设备不再内置 Cpolar 内核，需自行导入对应架构客户端
- 延迟是 TCP 握手往返，**不是 ICMP PING**（普通 App 无 raw socket 权限）
- 未做真机验证，完成本地全量编译 / 签名 / 静态断言

## v4.0.3 · 全新图标 + 令牌机制讲清 + Cpolar 登录/内核优化 + 连接测试

### ① 换了图标（含兼容性处理）

`make_icon.py` 重写：深空蓝渐变底 + 两条交错的发光隧道光环（青→蓝）+ 中心双层菱形节点
+ 轨道光点 + 淡网格，超采样 768px 后 LANCZOS 缩到 5 个密度。

兼容性按四层保证（详见 [ICON_COMPATIBILITY.md](ICON_COMPATIBILITY.md)）：

| 层 | 处理 |
| --- | --- |
| 密度 | `mipmap-mdpi/hdpi/xhdpi/xxhdpi/xxxhdpi` 各 48/72/96/144/192 px 四张图 |
| 形状 | `ic_launcher.png`（圆角方）+ `ic_launcher_round.png`（圆形），Manifest 加 `android:roundIcon` |
| 自适应 | `mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml`，前景缩到 66% 安全区，背景独立 |
| 回退 | SDK < 26 走各密度 PNG；`res/mipmap/ic_launcher.png` 仍存在，旧引用不会断 |

`aapt2 compile/link` 全部通过，`aapt dump badging` 能解析 icon / roundIcon；
不改包名、不改签名、versionCode 3→4，可直接覆盖安装。

### ② 令牌为什么会过期（图 46 的 toast）

新增 `chm/TokenCare`，App 内「🔐 令牌为什么会过期」把机制讲透：
access_token 由 ChmlFrp 授权服务器签发，`expires_in` 是服务端给的，App 无权延长；
短有效期是 OAuth2 的安全设计（bearer 凭证泄露窗口要小）；所谓「半永久登录」其实是
refresh_token 静默续期，本 App 一直在做；改密码 / 别处退出 / 服务端轮换 / 风控 /
refresh_token 自身到期都会让续期失败并回 `invalid_grant`。

另外把「令牌过期 · 隧道不受影响」的 toast 改成**状态变化时才提示一次**（记
`lastTokenState`，不再每次刷新都弹），并补上剩余时间、续期凭证状态、面板校验时间。

### ③ 图 3 / 图 4 的 UI 问题

**图 3 版本历史弹窗**
- 子弹窗叠在列表弹窗之上 → 两层 `dimAmount` 叠加导致背景发黑：打开子项前先 `dismiss()` 父弹窗
- 「打开归档 Release」在三等分按钮里断成两行：标签缩短为「打开归档 / 本版说明 / 关闭」，
  同时 `Sheet.addButton` 统一 11sp + 最多两行 + 48dp 高度、垂直居中
- 19 个版本全做成按钮、列表滚不到底：改为「最近 6 条 + 查看全部 20 条时间线 + 归档 + HISTORY.md」

**图 4 cpo 头部**（`cpo/MainActivity`）
- `Cpolar 启动器` 22sp 且没 `setSingleLine`，右侧还有「联系作者」胶囊和状态 chip，
  宽度不够就断成「Cpolar 启动 / 器」→ 对齐 chm：19sp + `setSingleLine(true)` + `ellipsize(END)`
- 标题顶到状态栏/挖孔：两个控制台的 `header()` 顶部 padding 改为
  `status_bar_height + 14dp`，渐变仍延伸到状态栏，文字落在安全区
- 写死的 `v3.3.0` / `v1.3.0` 统一为 `BuildInfo.label(...)`，合体包里不再出现三个版本号

### ④ Cpolar 为什么没有浏览器授权登录 / 控制台差异

新增 `cpo/BrowserLogin`，如实说明：Cpolar 官方没有开放第三方移动端 OAuth 授权页与回调
scheme，它的认证是「官网登录 → 后台验证页复制 authtoken → 粘贴到 cpolar.yml」。
App 不能凭空造授权端点，也不该代管账号密码。能补的官方流程是：

- 「🌐 打开官网登录 / 验证页」一键拉起浏览器
- 从浏览器回来时 `onResume` 自动识别剪贴板（兼容整行 `cpolar authtoken xxxx`），弹一键导入
- 「❓ 为什么没有 OAuth 登录」把差异讲清楚，不假装对齐

控制台差异分成两类，写进 [FAQ.md](FAQ.md)：
**已补齐** 连接测试 / 内核体检 / 看运行日志 / 打开公网地址 / 一键自检 / 启动预检 /
所有隧道多选 / 账号档案 / 每日提醒 / 通知字段 / 守护重连 / 主题 / 玻璃弹窗 / 隐藏后台。
**事实差异，不伪造** OAuth 授权登录、签到积分（ChmlFrp 面板有 `/sign`，Cpolar 没有公开端点）、
多节点自选（Cpolar 节点由服务端分配）、`-u/-p` 官方参数启动（是 ChmlFrp 魔改 frpc 特有）、
`v2 API 拉取配置`（Cpolar 用本机 YAML + 4040/9200）。

### ⑤ Cpolar 内核问题（图 6）

新增 `KernelInspector`：读真实 ELF 头的 class / machine，结合 `SUPPORTED_ABIS` 与
`SUPPORTED_32_BIT_ABIS` 给出「可执行 / 需导入」结论，在统一壳、cpo 配置页、兼容报告里都能看。

具体表现与优化见 [FAQ.md](FAQ.md)「Cpolar 内核」一节：内置是 2022 年官方 Linux ARM 客户端
（ELF32 / 静态 Go），被复制进 3 个 ABI 目录只保证能解压到文件，不等于能执行；
x86 与纯 64 位 ROM 无法运行；旧版可能与当前服务端 TLS/协议不兼容。
优化 = 导入官方 ARMv8 64bit 客户端 + 导入后自动校验架构 + 打开官方下载页入口
+ 免责声明改为准确描述。App 不内置未经核验的第三方二进制、不代下载、不代登录。

### ⑥ 连接测试 / 延迟 / 通知栏

新增 `NetProbe`（TCP 握手 ×4，min/avg/max/抖动/评级）与 `LatencyWorker`（20 秒一次后台定时、
daemon 线程、只写 sp 缓存）。通知字段从 15 项扩到 **16 项「连接延迟 · 评级」**：

- 两个引擎的通知展开区都新增「延迟」行，紧凑档也带
- `NotifyFields.read()` 兼容旧版 15 位全量掩码，升级后自动补第 16 位
- 通知构建**只读缓存**，主线程零网络（延续 v4.0.1/v4.0.2 的架构约束）
- 统一壳「📶 连接测试」一次测两个目标并刷新两侧通知；`SelfTest` 增加「峰值+延迟」组合

如实说明：普通 App 无 root 不能发原始 ICMP，这里测的是 TCP connect 往返，不是 ICMP PING；
延迟只反映链路快慢，不代表服务端一定接受隧道。

### 其它

- 版本 `4.0.3` / versionCode 4；`BuildInfo` 成为版本号单一来源
- 权限仍 7 项无新增；`foregroundServiceType="specialUse"` 两服务都声明
- 未做真机联网起隧道验证

## v4.0.2 · 修通知正文越界 + 自检三件套 + 历史归档

### 用户日志里的崩溃（已定位并修复）

```
java.lang.ArrayIndexOutOfBoundsException: length=0; index=1
  at CpolarService.buildNotificationInner(CpolarService.java:644)
java.lang.ArrayIndexOutOfBoundsException: length=0; index=0
  at CpolarService.buildNotificationInner(CpolarService.java:599)
```

**根因**：`Traffic.history()` 的契约是 `{上行序列, 下行序列}`（外层恒为 2，
内层长度 = 已采样点数，`begin()`/`reset()` 后为 0）。v4.0.1 的 `CpolarService`
把它当成时间序列 `[[up,down], ...]` 使用，写了 `hist[hist.length - 1][0/1]`，
即 `hist[1][0/1]`；空序列时 `hist[1]` 是 `double[0]`，下标必然越界。
而 `Traffic.history().length > 0` 恒为 true（外层恒 2），原来的三元判断完全没有保护。
`chm/MainActivity.java:2338` 用的是正确姿势 `sparkline.set(hist[0], hist[1])`，
所以只有 Cpolar 侧触发。异常被 v4.0.1 的通知兜底捕获（`CAUGHT`），没闪退，
但通知降级成极简样式，且守护循环每轮刷新都会写一条栈，几分钟刷满 `crash.log`。

**修复**

- 新增 `Traffic.latest()` / `peaks()`：语义明确、数组长度恒为 2、永不越界；
  `history()` 补上契约注释，禁止调用方自己下标
- 通知正文抽成纯静态 `CpolarService.composeBig()`，`buildNotificationInner()`
  与 App 内自检共用**同一份逻辑**，杜绝「通知一套、自检一套」的契约漂移
- 折叠行速度 / 紧凑速度 / 标准速度 / 峰值全部改用 `latest()` / `peaks()`；
  顺手修正「峰值」原来取的是最后一个采样而非真实峰值
- `grandTotal()` 只取一次（原来重复调用两次）
- `netType()` 改为 `static(Context)` 供纯函数复用
- **CrashLog 60 秒同签名去重**：同 tag + 同异常类 + 同栈顶行只写第一条，
  记 `lastCrashRepeats`，崩溃红条显示「同类合并 N 次」，不再刷屏

### 新增功能

| 功能 | 说明 |
| --- | --- |
| 🧪 通知体检 | 穷举 10 种字段掩码 × 4 种折叠行 × 3 档密度 × 2 种运行状态 × 3 种地址数量，再加 8 组 chm 数据源契约校验；复用真实 `composeBig()`，任何组合抛异常都出报告。不发通知、不联网 |
| 🧩 冲突自检 | 核对两套引擎的 SharedPreferences、通知 ID / 渠道 ID、Provider authority、广播 action 前缀、日志文件；运行时实测 sp 键串台、日志实体大小、双服务并存状态 |
| 📱 设备兼容报告 | 读真实 ELF 头判定 `libfrpc.so` / `libcpolar.so` 架构是否匹配当前 ABI，检查 `SUPPORTED_32_BIT_ABIS`，逐引擎给「可执行 / 需导入自定义内核」，并列出 SDK 26/31/33/34 各档系统限制 |
| 🕘 版本历史 | 19 个版本时间线，点条目看要点，一键进归档 Release 或仓库 `HISTORY.md` |
| 💾 脱敏配置摘要 | 只读导出登录态 / 隧道数 / 主题 / 守护开关，不含令牌明文、域名、日志 |
| 防连点 | 全局按钮 300ms 节流，避免重复拉起服务 / 重复下载 |
| 低端机降级 | RAM < 2GB 或单进程堆 < 96MB 或 SDK < 26 时自动跳过 3D 启动页 |
| 环境卡增强 | 32 位兼容层、两个内核的真实 ELF 类型与匹配结论、FGS 类型、通知权限 |
| 崩溃红条 | 显示同类异常合并次数 |

### 冲突 / 屎山代码排查结论

逐项核对，**未发现实质冲突**：`chmlfrp` / `cpolar` / `unified` 三份 sp 物理隔离；
通知 ID `1/2/3` 与 `11/12` 无交集；渠道 `frp*` / `cpolar*` 无交集；
两个 Provider authority 不同；广播 action 前缀不同；日志已拆成三个文件。
两套同名类（Traffic / Units / Theme / Ui / NotifyFields / ApkDownloader 等）
位于不同包，各自持有独立静态状态，合法且不共享单例。

清掉的屎山：通知正文里 `Traffic.history()` 一次构建被重复调用 4 次、
`grandTotal()` 重复 2 次、错误的「峰值」口径、通知与自检逻辑分裂。

补上的防御性检查：`ApkDownloader` ZIP 头必须读满 2 字节、
`CpolarUrls.deserialize` 空数组、`CpolarConfig.deserialize` null 字段、
chm `MainActivity` ZIP 头判断。

### 历史归档（仓库 + Release）

- 新增 `HISTORY.md`：三个仓库 19 个版本的完整时间线与归档说明
- 补打 `v4.0.0` tag（指向首个提交）
- 新建 **prerelease 归档 Release `archive`**：16 个历史 APK + 15 个历史源码 zip
  + 当前版资产。设 prerelease 是为了让 `releases/latest` 仍返回正式版 v4.0.2
- 早期源码包归档前脱敏：签名密码改 `${KS_PASS}`、剔除混入的 `libcpolar.so`；
  逐包扫描令牌 / 密码 / 私钥 / 二进制 **0 命中**
- KernelSU fork 与内核移植包属另一 GPL 项目，不混入本归档

### 「适配所有手机」的如实边界

不能靠一个 APK 承诺：`libcpolar.so` 只有 **ELF32 / ARM** 官方客户端，
被复制进 3 个 ABI 目录，因此 x86_64 设备与不再提供 32 位兼容层的纯 64 位 ROM
无法执行。这是第三方闭源二进制的限制，正解是「导入自定义内核」。
`libfrpc.so` 三个 ABI 目录架构都正确，ChmlFrp 引擎可覆盖 arm64 / armv7 / x86_64。
v4.0.2 用「设备兼容报告」把这件事摆到明面，不做假承诺。

### 其它

- 版本 `4.0.2` / versionCode 3；同包名可直接覆盖 v4.0.1
- 权限仍 7 项无新增；未做真机联网起隧道验证
- 交付前静态核对口径见 [CHECKLIST.md](CHECKLIST.md)

## v4.0.1 · 修复「启动隧道就闪退」+ UI / 功能优化

### 闪退根因（已定位并修复）

`CpolarService.buildNotification()` 里调用了 `CpolarApi.panelSummary(this)`，
后者**同步** `HttpURLConnection GET 127.0.0.1:4040`；而 `buildNotification()`
在 `Service.onCreate() → startForeground()` 的**主线程**被调用，且通知字段默认全开
（含「面板」字段）→ `NetworkOnMainThreadException` → 进程被杀，
表现就是「一点启动隧道就闪退」。

修复：

- 面板摘要改为**轮询子线程**算好写进 `sp("panelCache")`，通知构建只读缓存，主线程零网络
- 两个 Service 的 `buildNotification()` / `startForeground()` **全量兜底**：
  任何异常降级成极简通知，绝不让异常冒泡杀进程
- Android 12+ 后台 `startForegroundService` 抛 `ForegroundServiceStartNotAllowedException`
  的所有入口（网络恢复广播、开机自启、磁贴、通知动作、设置页刷新）全部 try/catch + 记录
- `chm ACTION_REFRESH` 不再用「构建完整通知 → startForeground → 立刻 stopForeground」
  的后台组合，改成极简通知满足 5 秒要求

### 新增 CrashLog · 全局异常可见

- 未捕获异常写 `filesDir/crash.log`（版本 / 设备 / ABI / 线程 / 完整栈，**自动脱敏**令牌与域名）
- 未捕获异常**先完整写日志再交回系统默认 handler**（不篡改系统行为、不留僵尸线程），
  下次打开壳显示红色「上次出现异常」条，可查看 / 复制 / 清空；真正会触发异常的同步网络已修掉
- 两个 Service 的 `onCreate` 都会安装捕获器，从广播 / 开机路径拉起也生效

另修掉 **Cpolar 控制台里另一类闪退点**：`CpolarApi.fetchLocal()` / `test()`
原先在「一键自检 / 面板状态 / 启动预检 / 登录校验」里被主线程直接调用，
同样会触发 `NetworkOnMainThreadException`。现在主线程一律只读缓存，
真实请求由轮询线程与「节点连通测试」的子线程完成。

### 启动前预检 · 不再盲拉服务

新增 `EnginePrecheck`：逐个读**真实 ELF 头**（ELF32/64 + ARM/AArch64/x86_64）、
检查内核是否存在、令牌是否保存、通知权限、电池白名单、Android 12+ 前台服务限制。
点「▶ 启动」先弹预检结果；有阻断项给具体原因，仍可「仍然启动」，不再直接黑屏。
壳上还有「全部启动 / 全部停止」和每个引擎的「⋯」菜单。

### 日志隔离（合体遗留问题）

v4.0.0 两个引擎都写同一个 `filesDir/runtime.log`，日志会互相混在一起、互相清空。
现在拆成 **`runtime_chm.log` / `runtime_cpo.log` / `crash.log`**，
并在首次启动把旧 `runtime.log` 归档复制成两份，历史不丢。

### UI 重做

- 深色玻璃卡片、左侧引擎色条、动画呼吸状态灯、版本 / 双引擎 / MIT 三枚 chip
- 崩溃红条（仅上次异常时出现）、引擎卡显示实时状态 + 内核 / 通知 ID 详情
- 新增**本机环境卡**：ABI、系统、原生库目录、两个 so 的真实 ELF 类型、权限、日志文件
- 新增**日志中心**：合并两个引擎运行日志 + 崩溃日志，脱敏、可复制、可清空
- 新增**安全模式**：一键关 3D / 关通知面板字段 / 守护上限归零 / 通知紧凑 / 关 3 秒刷新，
  并可「恢复默认」；内核、令牌、隧道配置一律不动
- 所有弹窗换成自绘深色玻璃面板（不再用系统白底 AlertDialog）
- 3D 启动页**点一下即可跳过**，时长 2.3s → 1.8s
- 「检查更新 / 免责声明 / 域名清单 / 三仓库 / QQ / 诊断」全部并入统一面板风格

### 其它

- 版本 `4.0.1` / versionCode 2；两个引擎的 `APP_VERSION` 同步，检查更新不会误报
- 包内更新源仍是 `lyu323/unified-launcher`，v4.0.0 用户会收到本次更新提示
- 权限仍是 7 项、无新增；日志只存本机、不上传
- **没有真机**：完成本地全量编译、签名与静态校验，未做真机联网起隧道

## v4.0.0 · 双引擎合体（重大更新）

把 **ChmlFrp v3.3.0（arm64 + 全架构两个版本）** 与 **Cpolar v1.4.0** 合并进
**一个 APK、一套源码、一个新仓库**。这是全新应用，不是旧版覆盖升级。

### 一个包里有什么

- **两套完整控制台 UI，一行未删**：`net.lyu323.unified.chm.*`（37 个类）与
  `net.lyu323.unified.cpo.*`（40 个类）原样保留，由统一壳 `UnifiedActivity`
  作为唯一 LAUNCHER 切换。进哪个控制台，就是原来那个 App 的全部功能与界面。
- **ChmlFrp 的两个架构版本合进同一个包**：`lib/arm64-v8a/libfrpc.so`（ChmlFrp 魔改
  0.51.2，只认 INI）、`lib/armeabi-v7a/libfrpc.so`、`lib/x86_64/libfrpc.so`
  （fatedier frp 0.61.1，支持 TOML）。`Kernel` 类仍按真实 ABI 自动判定格式并拦截不兼容配置。
- **Cpolar 内核**：`libcpolar.so`（官方 2022 年 32 位 ARM 客户端）在**每个 ABI 目录各放一份**，
  否则 64 位设备只解压 `arm64-v8a` 时会找不到 cpolar 内核。
- **两个引擎可同时运行**：服务、通知渠道、通知 ID（ChmlFrp 1/2/3、Cpolar 11/12）、
  SharedPreferences（`chmlfrp` / `cpolar`）、配置与令牌全部隔离，互不覆盖。
- **统一壳新增**：双引擎状态总览、可关闭的 3D 双线框启动特效、统一检查更新与
  App 内本地下载、一次同意覆盖两个引擎的免责声明、三个仓库入口、脱敏运行诊断。

### 功能清单（两套相加，不是二选一）

| 能力 | ChmlFrp 引擎 | Cpolar 引擎 |
| --- | --- | --- |
| 内核 / 配置 | frpc + INI（arm64 魔改）/ TOML（其它 ABI） | cpolar + cpolar.yml |
| 认证 | OAuth2+PKCE、refresh_token 续期、Token 直登、多账号 | authtoken、多账号本机档案、剪贴板导入 |
| 守护 | 单循环 + 代次 + 8 秒去抖 + 不可重连错误判定 | 同左（v1.4.0 对齐） |
| 通知栏 | 15 字段多选 / 三档密度 / 5 组动作 / 3 秒速度刷新 | 同左 |
| 更新 | 检查更新 / 本地下载 / 启动自动检查 / 更新日志 | 同左 |
| 其它 | 签到中心、节点连通评级、面板近七日流量、多隧道多选、架构说明、适配度、配置模板、启动预检、一键自检、隐藏后台、21 套主题、卡片样式、3D 特效、QQ 直达 | 每日提醒（本地打卡）、隧道 JSON 诊断卡、面板状态、配置模板、启动预检、一键自检、架构说明、适配度、节点连通、21 套主题、卡片样式、3D 特效、QQ 直达 |

两套控制台里原有的 **21 套主题、动态玻璃弹窗、四层架构说明、免责声明、
联系作者、快捷磁贴、开机自启、日志脱敏与搜索** 全部照常可用。


### 内核架构的精确事实（已逐个读 ELF 头核对）

| 文件 | EI_CLASS | 说明 |
| --- | --- | --- |
| `lib/arm64-v8a/libfrpc.so` | ELF64 | ChmlFrp 魔改 0.51.2，只认 INI |
| `lib/armeabi-v7a/libfrpc.so` | ELF32 | fatedier frp 0.61.1，支持 TOML |
| `lib/x86_64/libfrpc.so` | ELF64 | fatedier frp 0.61.1，支持 TOML |
| **每个 ABI 目录的 `libcpolar.so`** | **ELF32 (ARM)** | Cpolar 官方 2022 年 32 位 ARM 客户端 |

`libcpolar.so` 是 **32 位 ARM ELF**。Android 安装多 ABI 的 APK 时只解压设备对应的那一个
ABI 目录，所以在每个目录都放一份，保证 64 位设备也能读到实体文件；但它是 32 位程序，
**在纯 64 位 ROM 或 x86 / x86_64 设备上可能无法执行**（x86 设备还需 ARM 翻译层）。
两套控制台都有「导入自定义内核」，遇到这种情况请换成与设备匹配的版本。
这不是合体引入的缺陷，原来 Cpolar 单 APK 也只有这一个 32 位 ARM 内核。

### 统一更新源

三个入口（壳 / ChmlFrp 控制台 / Cpolar 控制台）现在都查
`https://api.github.com/repos/lyu323/unified-launcher/releases/latest`，
不再各查各的旧仓库；三个旧仓库链接在壳里都保留为只读展示入口。

### 如实说明的边界

1. **新包名 `net.lyu323.unified`**：与旧版不是同一个应用，**不能覆盖安装**，
   旧 App 的令牌 / authtoken / 配置 / 隧道缓存不会自动迁移，请重新登录；
   可与两个旧 App 同时安装（包名不同、互不冲突）。
2. **Cpolar 官方没有公开 OAuth / refresh_token / 签到 / 积分接口**，合体版仍然不伪造；
   `-u/-p`、`--strict-config` 是 frp 系内核特有参数，没有硬塞给 cpolar。
3. 内置内核全是**第三方闭源二进制**，不随源码分发；Cpolar 是 32 位 ARM，
   在纯 64 位 ROM 或 x86 设备上可能需要导入自定义内核。
4. 两个 `TrafficStats` 统计的是**同一个 UID**（同一个 App），
   两套控制台显示的流量数值都反映整个合体包的流量，可能与各自面板数字不同。
5. **没有真机**：本轮完成本地全量编译、签名与静态校验，未做真机联网起隧道。
6. 权限仍是 7 项、无新增；不申请任何隐私权限。


交付前的完整静态核对口径见 [CHECKLIST.md](CHECKLIST.md)。

---

## v5.0.0（统一版）

三个启动器统一到 `unified-launcher` 一个仓库、一个 APK、一个包名。
`chmlfrp-launcher` 与 `cpolar-launcher` 保留为历史仓库，不再单独发版。

界面：
- 统一壳、ChmlFrp 控制台、Cpolar 控制台收敛到同一套浅色系统风色板
- 去掉深色渐变底、玻璃底纹与底纹、长按浮层、描边与投影、装饰符号、口号式文案
- 底部导航改成白底细线卡片，弹窗改成白卡细线，图标改成简洁蓝底隧道线
- 主题入口保留，但渲染统一按浅色、非玻璃处理；老用户保存的主题 id 不会失效

功能：
- 业务类、方法、字段、Activity、Service 一个没删，两套引擎全部能力保留
- 只改颜色常量、装饰绘制与文案，未改动配置、网络、服务与内核调用逻辑

兼容：
- versionCode 22 / versionName 5.0.0，签名沿用原证书，v4.x 直接覆盖升级
- 包名 `net.lyu323.unified` 不变

构建：
- 仍需自备 `libfrpc.so` / `libcpolar.so` 与签名密钥，二者都不入库
