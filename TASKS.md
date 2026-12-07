# 统一隧道启动器 · 可执行任务清单（v4.2.0）

> 把两轮需求（7 条原始 + 4 条本轮）拆成可验收的任务。
> 状态：✅ 已完成并交付 / ⚠️ 部分完成（有客观限制，见备注） / 📌 需你操作。
> 所有「已完成」项均可在仓库 `main` 分支与 `v4.0.3` Release 里逐项核对。

## A. 原始 7 条要求

| # | 任务 | 状态 | 验收标准 / 产物 |
| --- | --- | --- | --- |
| 1 | 加上其他功能 | ✅ | v4.0.2：通知体检 / 冲突自检 / 设备兼容报告 / 版本历史 / 脱敏配置摘要；v4.0.3：连接测试与延迟评级、令牌机制说明、Cpolar 浏览器登录辅助、内核体检 |
| 2 | 仓库加历史 APK + 全版本源码，适配所有手机 | ⚠️ | 归档 Release 16 个历史 APK + 15 个源码 zip（脱敏，0 密钥命中）；**「适配所有手机」不能承诺**：`libcpolar.so` 只有 32 位 ARM，x86 与纯 64 位 ROM 无法执行，正解是导入对应架构内核，见 `FAQ.md` |
| 3 | 优化其他功能和细节 | ✅ | 按钮 300ms 防连点、低端机跳过 3D、崩溃红条显示合并次数、弹窗按钮防断行、去双层遮罩、状态栏安全区、版本号单一来源 |
| 4 | 排查 bug / 冲突代码 / 屎山代码 | ✅ | 定位并修复 `ArrayIndexOutOfBoundsException: length=0; index=0/1`（`history()` 契约被误用）；逐项核对 sp / 通知 ID / 渠道 / authority / action / 日志无串台；清理重复调用与错误峰值口径 |
| 5 | 日志里的崩溃 | ✅ | `Traffic.latest()` / `peaks()` 永不越界；`composeBig()` 纯函数供通知与自检共用；`CrashLog` 60 秒同签名去重 |
| 6 | 日志中心 / 崩溃红条 | ✅ | 三份日志隔离（`runtime_chm` / `runtime_cpo` / `crash`），红条显示同类合并次数 |
| 7 | 同步 GitHub 仓库 | ✅ | `main` 推送、tag `v4.0.3`、正式 Release、归档 Release 追加资产，`releases/latest` 返回 v4.0.3 |

## B. 本轮 4 条要求

| # | 任务 | 状态 | 验收标准 / 产物 |
| --- | --- | --- | --- |
| B1 | 整理所有要求成可执行任务清单 | ✅ | 本文件 `TASKS.md` |
| B2 | 换图标 + 确保兼容性 | ✅ | 全新图标 5 密度 ×4 张 PNG + 2 个 adaptive XML；`android:roundIcon`；`aapt2` 编译链接通过；见 `ICON_COMPATIBILITY.md` |
| B3 | Cpolar 内核问题具体表现与优化 | ✅ | `KernelInspector` 读真实 ELF 头给结论；配置页/统一壳可看报告 + 官方下载页；见 `FAQ.md`「Cpolar 内核」 |
| B4 | 弄好发给我 + 更新 GitHub | ✅ | APK / 源码 zip / 文档交付；GitHub `main` + `v4.0.3` Release + 归档 Release 更新 |

## C. 逐项可执行子任务（含做法）

### C1 图标（B2）

| 子任务 | 做法 | 验收 |
| --- | --- | --- |
| 设计 | `make_icon.py` 重写：深空蓝渐变 + 双隧道光环 + 中心菱形 + 轨道光点，768px 超采样 | 预览图 `UnifiedLauncher-icon-v4.0.3.png` |
| 多密度 | LANCZOS 缩到 48/72/96/144/192 px | `res/mipmap-*/` 各 4 张 PNG |
| 圆形图标 | 单独出 `ic_launcher_round.png`，Manifest 加 `android:roundIcon` | `aapt dump badging` 可解析 |
| 自适应 | `mipmap-anydpi-v26/ic_launcher.xml` + `_round.xml`，前景缩到 66% 安全区 | SDK 26+ 由系统按形状裁切 |
| 回退 | 保留 `res/mipmap/ic_launcher.png` 与各密度 PNG | SDK 23–25 用静态图 |
| 不改身份 | 包名 `net.lyu323.unified`、签名密钥、versionCode 递增 3→4 | 可直接覆盖安装，数据保留 |

### C2 令牌过期（A3 / 原始截图 46）

| 子任务 | 做法 | 验收 |
| --- | --- | --- |
| 讲清机制 | 新增 `chm/TokenCare.explain()`：服务端签 `expires_in`、短有效期的安全理由、refresh_token 才是「长期登录」 | App 内「🔐 令牌为什么会过期」 |
| 状态可见 | 剩余时间 / 续期凭证 / 面板校验时间 / 当前状态四行 | `TokenCare.statusText()` |
| 少打扰 | toast 只在「正常 → 失效」时弹一次（`lastTokenToastState`），续期成功重置 | 不再每次刷新都弹 |
| 不伪造 | 不本地造「永久凭证」 | 源码无硬编码长期 token |

### C3 图 3 弹窗 UI

| 子任务 | 做法 | 验收 |
| --- | --- | --- |
| 去双层遮罩 | 打开子项前 `Sheet.dismiss()` 父弹窗 | 背景不再叠暗 |
| 按钮防断行 | `addButton` 11sp / 最多 2 行 / 48dp；标签改「打开归档 / 本版说明 / 关闭」 | 三等分也不折成难看断句 |
| 列表瘦身 | 只列最近 6 条 + 「查看全部 20 条」+ 归档 + HISTORY.md | 弹窗不再滚不到底 |
| 新增整行按钮 | `addWideButton()` 供长标签使用 | 代码可复用 |

### C4 图 4 头部 UI

| 子任务 | 做法 | 验收 |
| --- | --- | --- |
| 标题不换行 | cpo 标题 19sp + `setSingleLine(true)` + `ellipsize(END)`，对齐 chm | 不再出现「Cpolar 启动 / 器」 |
| 状态栏安全区 | 两个 `header()` 顶部 padding = `status_bar_height + 14/16dp` | Android 15+ edge-to-edge 下文字不被挖孔压住 |
| 版本号统一 | `BuildInfo.VERSION` 单一来源，两个 `UpdateChecker` 与两个控制台都读它 | 合体包里不再同时出现 v3.3.0 / v1.3.0 / v4.0.x |

### C5 Cpolar 登录与控制台差异

| 子任务 | 做法 | 验收 |
| --- | --- | --- |
| 不伪造 OAuth | 文档说明官方无第三方授权端点/回调 scheme | `BrowserLogin.guide()` |
| 浏览器登录辅助 | 「🌐 打开官网登录 / 验证页」+ `onResume` 识别剪贴板 authtoken 一键导入 | 兼容整行 `cpolar authtoken xxxx` |
| 补齐快捷操作 | 连接测试 / 内核体检 / 看运行日志 / 打开官网登录 | cpo 控制台页 |
| 差异对照 | 已补齐清单 vs 事实差异清单 | `FAQ.md`「控制台差异」 |

### C6 Cpolar 内核

| 子任务 | 做法 | 验收 |
| --- | --- | --- |
| 真实架构判定 | `KernelInspector` 读 ELF class + machine，结合 `SUPPORTED_32_BIT_ABIS` | 统一壳 / cpo 配置页显示结论 |
| 导入校验 | 导入后本页自动显示新文件架构与是否匹配 | 不再「导入了却不知道能不能跑」 |
| 官方入口 | 「⬇ 官方下载页」直达 cpolar 下载页 | App 不代下载、不代登录 |
| 文案纠正 | 免责声明说明 3 个 ABI 目录都是同一份 32 位 ARM | 不再误导 |

### C7 连接测试 / 延迟 / 通知栏

| 子任务 | 做法 | 验收 |
| --- | --- | --- |
| 采样 | `NetProbe` TCP 握手 ×4 → min / avg / max / 抖动 / 评级 | 弹窗报告 |
| 后台定时 | `LatencyWorker` daemon 线程、20s、只写 sp 缓存 | 主线程零网络 |
| 通知字段 | 两套 `NotifyFields` 15→16 项，加「连接延迟 · 评级」 | 展开区与紧凑档都有「延迟」行 |
| 旧配置兼容 | `read()` 把 15 位旧全量掩码自动补成 16 位 | 升级后不用重新勾 |
| 自检覆盖 | `SelfTest` 全开掩码改 16 位，新增「峰值+延迟」组合 | 穷举组合全通过 |

## D. 交付与校验清单

| 子任务 | 验收 |
| --- | --- |
| 全量编译 | javac 649 classes → d8 → aapt2 → zipalign → v1/v2/v3 签名全过 |
| 静态断言 | 版本 / 图标 / 通知字段 / 零网络 / 弹窗 / 头部 / 令牌 / 登录 / 内核 / 文档，全过 |
| 源码包 | 与仓库逐文件一致，无 APK / so / jks / 密钥 |
| GitHub | `main` 推送、`v4.0.3` tag、正式 Release 3 资产、归档 Release 追加 3 资产、`releases/latest = v4.0.3` |
| 匿名可访问 | 仓库 public + MIT，Release 与归档 Release 匿名 200 |

## E. 需要你操作 / 客观限制

| # | 事项 | 说明 |
| --- | --- | --- |
| E1 | 📌 真机验证 | 本轮完成本地全量编译、签名、静态断言，**未做真机联网起隧道**。装上先点「🧪 通知体检」应显示「✓ 全部通过」 |
| E2 | 📌 撤销 GitHub 令牌 | 推送用过的令牌明文出现过多次且权限较大，请去 https://github.com/settings/tokens 撤销重生成 |
| E3 | ⚠️ x86 / 纯 64 位 ROM | Cpolar 引擎需要自行导入对应架构官方内核，App 无法绕过 |
| E4 | ⚠️ ICMP PING | 普通 App 无 root，延迟测的是 TCP 握手往返，不是 ICMP PING |
| E5 | ⚠️ 未备案提示 | vivo 安装页「该应用存在未备案问题」是系统对侧载 APK 的通用提示，不影响签名与功能 |



## F. 第二轮反馈（9 条）· v4.0.4

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| F1 | 安装包太大，优化体积 | ✅ | 94.76 MB → 约 31 MB；`zip -9` + 排除 x86_64/libcpolar.so；提供 stored 回退开关 |
| F2 | chm ping 延迟测试闪退 | ✅ | `log()` 线程亲和 + 三个 `toast()` 保护；CrashLog 版本不再写死 |
| F3 | 3D 启动界面（统一 / 切换 chm·cpo） | ✅ | `SplashStage` 三模式收拢 3 份代码；`Transition` 切换动画 + 卡片按压反馈 |
| F4 | 优化其他功能细节 | ✅ | 自动快照、x86_64 提示、删 2 份 Fx3d、统一壳底部版本号、检查更新延迟 |
| F5 | 优化 UI | ✅ | 两套 GlassDialog 卡片/内容区/dim 上调，修图 54 文字重影 |
| F6 | 图标不够美观细腻，重新设计 | ✅ | 1536px 极光光弧 + 刻度环 + 玻璃菱形；兼容四层不变 |
| F7 | 加其他功能和创意功能 | ✅ | 延迟 sparkline / 运行健康分 / 配置快照回滚 |
| F8 | 同步 GitHub（每轮必做，不用提醒） | ✅ | 已固化为流程：main + tag + 正式 Release + 归档 Release |
| F9 | 崩溃日志分析 | ✅ | 定位到 `refreshLog()` 在子线程改 TextView，已从根修复 |

## G. 第二轮校验清单

| 项 | 期望 |
| --- | --- |
| 体积 | APK < 35 MB；lib 5 个文件且全部 deflate；`extractNativeLibs=true` |
| 编译 | javac 全过 → d8 → aapt2 → zipalign → v1/v2/v3 签名 |
| 线程 | `grep` 确认 `log()` / `toast()` 有主线程判断；无 `CalledFromWrongThreadException` 路径 |
| 3D | `SplashStage` 存在；三个旧类为薄包装；两份 `Fx3d.java` 已删 |
| 图标 | 22 个资源；`aapt dump badging` 解析 adaptive icon |
| 弹窗 | 两套 GlassDialog 的 `bodyBase` / `glassAlpha` / `dimAmount` 均已上调 |
| 创意 | `KEY_HISTORY` / `HealthScore` / `ConfigSnapshot` 在 dex 中 |
| GitHub | `releases/latest = v4.0.4`；归档 Release 追加 3 资产 |


## H. 第三轮反馈（启动黑屏）· v4.0.5

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| H1 | 修「免责声明 + 3D 互相覆盖」 | ✅ | 首次启动只弹声明；同意后 Dialog 消失再延迟 140ms 补播 3D |
| H2 | 修「点同意后全屏黑屏，无闪退」 | ✅ | `UnionSplash` 去黑底 + 结束回调整体移除；根因是黑色 FrameLayout 残留 |
| H3 | 启动层任何异常都不残留 | ✅ | `SplashStage` 超时收尾 / UnionSplash 2400ms / chm·cpo ov 2600ms 三处看门狗 |
| H4 | 过渡动画不把界面停在 alpha=0 | ✅ | `Transition.enter()` 700ms 强制复位 |
| H5 | 声明流程漏洞 | ✅ | 看完域名清单自动回到声明；标题 / 仓库列表版本号读 `BuildInfo.VERSION` |
| H6 | 同步 GitHub | ✅ | 每轮必做：main + tag + 正式 Release + 归档 Release |

## I. 启动路径验收矩阵

| 场景 | 期望 |
| --- | --- |
| 全新安装 / 清数据 | 只弹免责声明，**无 3D** → 同意 → Dialog 消失 → 3D 1.5s → 自动移除 → 主界面可交互 |
| 覆盖升级（已同意） | 直接 3D 1.5s → 自动移除 → 主界面可交互 |
| 设置里关掉 3D | 不挂任何覆盖层，直接主界面 |
| 低端机 | 自动跳过 3D，不挂层 |
| 首次点「查看域名清单」 | 清单关闭后重新弹免责声明，未同意不能进主界面 |
| 动画被 Dialog / 权限弹窗打断 | 看门狗超时移除覆盖层，`Transition` 复位 decorView，不黑屏 |
| 点 3D 跳过 | 立即移除覆盖层，可点击下面的主界面 |


## J. 第四轮反馈（体积 / 启动顺序 / 创意）· v4.0.6

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| J1 | 下载 30 MB / 安装后 62 MB 优化 | ✅ | 主包仅 arm64-v8a，去掉 17.12 MB 无用 ABI；下载 ~12 MB / 安装后 ~43 MB；同时发 `-allabi` 兼容包 |
| J2 | 说清「为什么变大」 | ✅ | App 内「📦 存储占用」四段实时数值 + 完整机制解释；CHANGELOG / FAQ 专章 |
| J3 | 打开先 3D、再免责声明 | ✅ | 统一壳 `maybePlaySplash(after)`；chm/cpo `showPendingDisclaimer()` 幂等；关特效也弹声明 |
| J4 | 创意功能 | ✅ | 启动动画 4 样式/3 时长/跳过按钮、4 色强调色、运行时长、存储占用页 |
| J5 | UI 细节 | ✅ | 跳过 NN% 按钮、进度条/描边/按钮/chip 跟随强调色、底部轻量包标注 |
| J6 | 同步 GitHub | ✅ | 每轮必做：main + tag + 正式 Release（4 资产）+ 归档 Release |

## K. 第四轮校验清单

| 项 | 期望 |
| --- | --- |
| 版本 | 4.0.6 / versionCode 7；`BuildInfo` 单一来源 |
| 主包 lib | 仅 `lib/arm64-v8a/{libfrpc.so,libcpolar.so}`，2 个 DEFLATE ELF |
| 兼容包 lib | 5 个 DEFLATE ELF，排除 `x86_64/libcpolar.so` |
| 构建 | `UNIFIED_LIBS_ABI` / `OUT_SUFFIX` / `UNIFIED_LIBS_STORE` 三开关 |
| 启动顺序 | 首次：3D → 移除 → 声明 → 同意 → 主界面；已同意：3D → 主界面 |
| 无残留 | `UnionSplash` 超时 + `onGone`；chm/cpo `ov` 2600ms 看门狗 |
| 声明不丢 | `fx3d=false` / 初始化异常 / 看门狗 均会调 `showPendingDisclaimer()` |
| 创意 | `MODE_MIN`、可配 `durationMs`、`storageInfo()`、`splashSettings()`、`accentSheet()`、`uptimeOf()` |
| GitHub | `releases/latest = v4.0.6`，4 个资产；归档 Release 追加 4 资产 |


## L. 第五轮反馈（UI / 引擎 / 注释 / 包型 / 同步 / 版本识别）· v4.0.7

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| L1 | 优化 UI | ✅ | Sheet 去外层 ScrollView 修顶部裁切、按钮按屏宽自动换行修断句、动态限高、标题色点、引擎卡片状态胶囊 + 3 个快捷按钮 |
| L2 | 统一壳里 chm/cpo 优化 + 加功能 | ✅ | 引擎能力对比 / 实时详情 / 版本自检三页；两个控制台设置页同步加入口 |
| L3 | 源码加注释让新手看懂 | ✅ | `CODE_GUIDE.md` + `package-info.java`×3 + 8 个核心文件「【新手导读】」注释；三个仓库都有 |
| L4 | 讲清 allabi 与普通版区别 | ✅ | FAQ 第十二问 + App 内「🔍 版本与包型自检」运行时数 ABI 目录自动判断 |
| L5 | cpo / chm 两个独立启动器同步 | ✅ | `chmlfrp-launcher` v3.3.1 / `cpolar-launcher` v1.4.1，各加 `AppInfo` + 自检 + 注释；修 Cpolar 版本号不一致 |
| L6 | 自动识别 chm/cpo 当前版本 | ✅ | `EngineInfo`×2 + `BuildInfo.engineLine()/repoLabels()` + `VersionScan` + `EnginePanel`；兼容报告 ABI 数量动态化 |
| L7 | 同步 GitHub | ✅ | 每轮必做：main + tag + 正式 Release + 归档 Release + 两个独立仓库 |

## M. 第五轮验收清单

| 项 | 期望 |
| --- | --- |
| 版本 | 4.0.7 / versionCode 8；`BuildInfo` 单一来源；4 处一致 |
| 界面无写死版本 | 副标题 / 仓库列表 / 兼容报告全部运行时读取 |
| 包型识别 | `VersionScan.abis()` 打开 APK 数 `lib/` 目录；主包=1 / allabi=3 |
| ELF 实测 | 读前 20 字节判断 32/64 位与 AArch64 / ARM / x86_64 |
| 弹窗不裁切 | `Sheet` 无外层 ScrollView；`MaxScroll` 限高；内容从顶部开始 |
| 按钮不断句 | `reflow()` 贪心分组；单行 + ellipsize |
| 三个新页面 | `versionScanSheet()` / `engineCompare()` / `engineDetail()` |
| 四个自检入口 | 统一壳 + chm/cpo 控制台 + 两个独立仓库 |
| 新手注释 | `CODE_GUIDE.md`、`package-info.java`×3、8 处「【新手导读】」 |
| 独立仓库 | javac 通过；版本号 Manifest / build.sh / AppInfo / UpdateChecker 四处一致 |
| GitHub | `releases/latest = v4.0.7`；归档 Release 追加；两个独立仓库 pushed |


## N. 第六轮反馈（创意功能 / UI 三个 / 三仓库互链）· v4.0.8

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| N1 | 加其他功能和创意（后端代码运行 / 一键部署网站） | ✅ | `MiniWebServer` 零依赖本地 HTTP 站 + `/api/run` 轻量后端；`SnippetRunner` 代码速跑；`DeployStore` 示例站点 + 隧道配置片段；站点编辑器；状态/访问日志；「ℹ️ 能做什么」如实说明跑不了 Node/Python/Docker |
| N2 | 优化 UI 三个仓库 | ✅ | 统一壳：色条分区 + 渐变 hero 卡 + 创意分组 / Sheet 徽章 + 主按钮分级 / 引擎卡渐变高光；chm + cpo：`Ui.heroCard()` / `Ui.chip()` / `Ui.sectionBar()` + 设置页 hero 布局 |
| N3 | 三个仓库同时更新 | ✅ | `unified-launcher` v4.0.8 / `chmlfrp-launcher` v3.3.2 / `cpolar-launcher` v1.4.2，代码 + 文档 + tag + Release 同一轮 |
| N4 | 链接 chm 2 版 + cpo 1 版 + 统一 2 版 | ✅ | `ReleaseLinks` 5 个 APK 直链 + 3 仓库互链；统一壳「📦 全版本下载中心」；两个独立仓库 `RelatedLinks` 页；三仓库 README 交叉链接表 |
| N5 | 同步 GitHub | ✅ | 每轮必做：三个仓库 main + tag + 正式 Release + 归档 Release |

## O. 第六轮验收清单

| 项 | 期望 |
| --- | --- |
| 版本 | 统一 4.0.8 / code 9；chm 3.3.2 / 19；cpo 1.4.2 / 7；各自四处一致 |
| 创意功能 6 页 | `deployHub` / `deploySettings` / `siteEditor` / `snippetRunner` / `siteStatus` / `downloadHub` |
| 核心类 | `MiniWebServer`（安全：默认本机 / token / 超时 / 防穿越）、`SnippetRunner`、`DeployStore`、`ReleaseLinks` |
| 能力边界 | App 内与文档都写明跑不了 Node/Python/PHP/Docker/MySQL；不提供服务器；不承诺保活 |
| UI 三组件 | `Ui.heroCard` / `Ui.chip` / `Ui.sectionBar` 在两个独立仓库；统一壳 `gradientCard` / 徽章 / 高光条 |
| 互链 | 5 个 APK 直链 + 3 个仓库 + 归档，单一来源常量类 |
| javac | 统一壳 764 / chm 312 / cpo 227 classes |
| APK | 5 个，均 v1/v2/v3 签名；统一两包 dex 一致；权限 7 项无新增 |
| GitHub | 三个仓库 releases/latest 分别为 v4.0.8 / v3.3.2 / v1.4.2；归档追加 |


## P. 第七轮反馈（真机截图：下载 / UI / 启动与访问）· v4.0.9

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| P1 | 下载显示实时网速 | ✅ | `ApkDownloader` 每 400ms `stats(speed,eta)`；弹窗显示百分比 / 已下 / 总大小 / 网速 / 剩余时间 / 阶段播报 |
| P2 | 下载完成拉起安装 | ✅ | `ApkInstaller`：`canRequestPackageInstalls()` → 授权引导 → `ACTION_INSTALL_PACKAGE` → 降级 `ACTION_VIEW` → 复制路径；3 个 Manifest 补 `REQUEST_INSTALL_PACKAGES` |
| P3 | 修白底白字输入框 | ✅ | `input()` 自绘深色背景，不再用系统 `edit_text` |
| P4 | 修弹窗内容裁切 | ✅ | `MaxScroll.onMeasure` 改 `AT_MOST max` |
| P5 | 主界面新手友好 | ✅ | 常用四宫格 + 高级功能默认折叠 + 首次 4 步引导 + 三档按钮 + 渐变 Sheet |
| P6 | 三个仓库 UI 同步 | ✅ | chm / cpo 加新手引导、访问排障、`AccessTips` |
| P7 | 启动功能串联 | ✅ | `quickStart()` 一键启动四步流程 + `PortProbe` 本地端口探测 |
| P8 | 无法访问排障 | ✅ | `AccessDoctor` 5 症状（含「页面不存在」与「-159 证书名不匹配」）+ `forceHttp()` + 隧道片段 http 警告 |
| P9 | 三仓库同时更新 | ✅ | v4.0.9 / v3.3.3 / v1.4.3，互链常量同步到新 tag |
| P10 | 同步 GitHub | ✅ | 每轮必做 |

## Q. 第七轮验收清单

| 项 | 期望 |
| --- | --- |
| 下载器 | 4 份统一重写，`Callback` 含 `progress/stats/state/done/error`；ZipFile 校验 |
| 安装 | 3 份 `ApkInstaller` + 3 份 `REQUEST_INSTALL_PACKAGES`；5 个下载弹窗显示网速 |
| 输入框 | 统一壳 `input()` 深色自绘；独立仓库 `Ui.edit()` 主题自适应（本来就正常） |
| 滚动 | `MaxScroll` 用 `AT_MOST`；`sheetBodyHeight()` 0.54 屏 |
| 新手 | `bigCard()` 四宫格、`advanced` 折叠、`onboarding(0~3)`、sp 记忆 |
| 排障 | `PortProbe` TCP+HTTP；`AccessDoctor.CASES` 5 条；`AccessTips` 4 条；`forceHttp` |
| 文档 | CHANGELOG/HISTORY/README/FAQ/TASKS/CHECKLIST/RELEASE_NOTES/CODE_GUIDE 全含 v4.0.9 |
| 互链 | `ReleaseLinks` / 两份 `RelatedLinks` 指向 v4.0.9 / v3.3.3 / v1.4.3 |
| javac | 815 / 321 / 236 classes |
| GitHub | 三仓库 main + tag + Release；统一 `releases/latest = v4.0.9`；归档 66 项 |


## R. 第八轮（UI 系统化 + 五项随身功能）· v4.0.10

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| R1 | 全局观感可配置 | ✅ | `UiPrefs`；`text/mono/btn` 用 `sp()`，`dp/lp` 用 `density()`，`pulse` 用 `motion()` |
| R2 | 分区标题 / 弹窗步骤重做 | ✅ | `section()` 返回带渐变竖条+分隔线的 View；`Sheet.step(cur,total)` |
| R3 | 首屏状态总览 | ✅ | `statusOverview()` 四行语义状态灯 + 下一步建议 |
| R4 | 外观设置页 | ✅ | `appearanceHub()` 字号/密度/动效/强调色 + 立即重绘 + 恢复默认 |
| R5 | 下载断点续传 | ✅ | 4 份 `ApkDownloader`：`Range`/`206`/append/坏 part 删除 |
| R6 | 设置备份恢复 | ✅ | `BackupStore` 白名单导出、`UNIBAK1:` 前缀、脱敏 |
| R7 | 站点模板库 | ✅ | `SiteTemplates` 4 套 + `.bak` 备份 + 恢复 |
| R8 | 本机使用记录 | ✅ | `UsageStore` 60 条时间线 + `usageHub()` |
| R9 | 端口速查与改端口 | ✅ | `portCheatSheet()` 6 个端口说明 + 范围校验 |
| R10 | 引导扩到 5 步 | ✅ | 新增「进阶功能在哪」，Sheet 显示「n/5」 |
| R11 | 三仓库同步 | ✅ | v4.0.10 / v3.3.4 / v1.4.4；独立仓库断点续传 + 新功能说明 |
| R12 | 同步 GitHub | ✅ | 每轮必做 |

## S. 第八轮验收清单

| 项 | 期望 |
| --- | --- |
| 版本 | 统一 4.0.10 / 11；chm 3.3.4 / 21；cpo 1.4.4 / 9；各自四处一致 |
| 观感 | 4 个新类齐全；javac 841 / 322 / 237 |
| 续传 | 4 份下载器含 `Range`、`206`、`part.delete()` |
| 文档 | CHANGELOG/HISTORY/README/FAQ/TASKS/CHECKLIST/CODE_GUIDE/RELEASE_NOTES 全含 v4.0.10 |
| 互链 | 5 个 APK 文件名与 tag 全为 v4.0.10 / v3.3.4 / v1.4.4 |
| 边界 | 备份不含令牌/日志；模板零外部依赖；记录只记动作与结论 |


## T. 第九轮（真机六连修 + Aurora）· v4.1.0

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| T1 | 状态实时化 | ✅ | `LiveState` + `refreshOverview()` 进入 refresher / onResume / 广播 |
| T2 | 跨进程状态 | ✅ | 4 个 Service 发 `net.lyu323.unified.STATE`；统一壳 RECEIVER_EXPORTED |
| T3 | UI 推倒重来 | ✅ | `Design.java`；4 份 Ui + 4 份 Theme 改 Aurora；`menuRow` / `actionRow` |
| T4 | 控制台版本 | ✅ | 两个 EngineInfo 同步；header 双版本；`onlineVersionCheck()` 直开 GitHub |
| T5 | 脚本运行器 | ✅ | `addStickyButton`；输出缓存 / 防重复 / 耗时退出码 |
| T6 | 站点 | ✅ | 端口预检（异步）/ 实时刷新 / `siteFiles()` 文件浏览器 |
| T7 | 下载 | ✅ | 4 份下载器单例 + 4 段并发 + 分段断点 + 坏分段删除 |
| T8 | 同步 GitHub | ✅ | 每轮必做 |

## U. 第九轮验收清单

| 项 | 期望 |
| --- | --- |
| 版本 | 统一 4.1.0 / 12；chm 3.4.0 / 22；cpo 1.5.0 / 10 |
| 编译 | javac 864 / 323 / 238 |
| 状态 | `LiveState.java` 存在；refresher 含 `refreshOverview()` |
| UI | 4 份 Ui.java 含 `0xFF5EE6C4`；4 份 Theme.java base 为 Aurora |
| 下载 | 4 份下载器含 `TASKS` / `SEGMENTS = 4` / `Range: bytes=0-0` / `.p"` |
| 文档 | 8 份全含 v4.1.0；互链 5 个 APK 指向新 tag |


## V. 第十轮（4 Tab 架构 + 公网地址 + 后端识别）· v4.2.0

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| V1 | UI 架构重做 | ✅ | `UiFrame.java` / `NavBar.java`；`buildUi()` 拆 4 页；`Design` 补导航色与网格 |
| V2 | 公网网址 | ✅ | `PublicUrl.java` 三路聚合；首页大卡 + `ovPublic` 状态行；10s 异步刷新 |
| V3 | 减拥挤 | ✅ | 首页 3 个 actionRow；`foldGroup` 3 组；状态卡 4 行；AppBar 2 行 |
| V4 | 创意功能 | ✅ | 端口速扫 / 分享 / 站点统计 / Tab 新角标 / menuRow 防连点 |
| V5 | 后端语言识别 | ✅ | `BackendAdvisor.java` 30+ 扩展名 + 14 特征文件；逐语言 `guide()` |
| V6 | 外部服务接入 | ✅ | `externalServiceHub()` 填端口 → 探测 → 隧道片段 |
| V7 | 文档与发布 | ✅ | 8 份文档 + 3 仓库 main/tag/Release |

## W. 第十轮验收清单

| 项 | 期望 |
| --- | --- |
| 版本 | 统一 4.2.0 / 13；chm 3.5.0 / 23；cpo 1.6.0 / 11 |
| 编译 | javac 909 / 323 / 238 |
| 架构 | `UiFrame.TAB_HOME/SITE/TOOLS/ABOUT`；`NavBar.build/select/setBadge` |
| 公网 | `PublicUrl` 含 4040 / endpoints / TunnelStore；`isPublic()` 过滤内网 |
| 后端 | `BackendAdvisor` 含 `.py/.go/.java/.c/.cpp` 与 `quickAnswer()` / `guide()` |
| 文档 | 8 份全含 v4.2.0；FAQ 第 34~39 问 |


## X. 第十一轮（液态玻璃 Dock）· v4.3.0

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| X1 | 分析抖音链接 | ⚠️ | 短链只返回页面壳 + CSS 错误；按用户提供的文档实现，已如实说明 |
| X2 | ① 悬浮胶囊 | ✅ | `wrap()` 半透明圆角 + margin；页面底部 92dp；`selectedPill()` |
| X3 | ② 按压水滴透镜 | ✅ | `LensView.show/hide` 贝塞尔 Path |
| X4 | ③ 光学彩边 + 放大 | ✅ | RGB 错位描边 + 放大重绘 + 高光 + 阴影 |
| X5 | ④ 跟手 / 拉长 / 过冲吸附 | ✅ | `onInterceptTouchEvent` + `OvershootInterpolator` |
| X6 | ⑤ 中间＋仅点击 | ✅ | `quickPlus()`，不在吸附候选 |
| X7 | 参数面板 + 低端机降级 | ✅ | 5 开关 + 4 SeekBar + `isLowRamDevice` |
| X8 | 5 个 APK / 三仓库发布 | ✅ | 5 份 GlassDock.java + main/tag/Release |

## Y. 第十一轮验收清单

| 项 | 期望 |
| --- | --- |
| 版本 | 统一 4.3.0/14；chm 3.6.0/24；cpo 1.7.0/12 |
| 编译 | javac 993 / 352 / 267 |
| 新类 | 5 份 `GlassDock.java`，均含 `LensView` / `DockFrame` / `showSettings` |
| 接线 | `NavBar` 调 `GlassDock.wrap`；4 个 MainActivity 调 `wrap` + `quickPlus` |
| 架构 | `UiFrame` clipChildren=false / 92dp / 传 onPlus |
| 文档 | 8 份全含 v4.3.0；FAQ 第 40~43 问 |


## Z. 第十二轮（真机截图反馈 · 布局修复）· v4.3.1

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| Z1 | 排查底栏置顶 / 内容空白 / 巨型水滴 | ✅ | 根因：LensView MATCH_PARENT 撑高 WRAP_CONTENT 父 |
| Z2 | LensView 移 decor overlay + 坐标换算 | ✅ | `decorXY()` / `decorX()` / `decor.addView` |
| Z3 | 透镜基准固定 58dp | ✅ | `dp(getContext(), 58)`，不再 `getHeight()` |
| Z4 | 外层容器保住 14dp 留白 | ✅ | `outer.addView(built, slp)` |
| Z5 | AppBar 避开状态栏 | ✅ | `status_bar_height` |
| Z6 | 独立控制台副标题动态版本 | ✅ | `AppInfo.VERSION` |
| Z7 | 5 APK / 三仓库 / 文档同轮发布 | ✅ | v4.3.1 / v3.6.1 / v1.7.1 |


## AA. 第十三轮（点击误触 + 多语言终端）· v4.3.2

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| AA1 | 点击底栏误弹参数面板 | ✅ | `dispatchTouchEvent` 成对收发计时 |
| AA2 | 普通点击闪透镜 / DOWN 不显示 | ✅ | MOVE 超 12dp 才 `show()` |
| AA3 | 参数面板白底字看不清 | ✅ | `GradientDialogBg` + `styleDialog` |
| AA4 | ＋ 菜单深色化 | ✅ | 自定义 TextView 列表 |
| AA5 | 按钮断行被裁 | ✅ | `setSingleLine` + ellipsize + 降字号 |
| AA6 | 10 语言终端切换 / 探测 / 真跑 | ✅ | `LangTerminal.java` ×5 |
| AA7 | 扩展包 / 库命令 + 官方下载 | ✅ | 7 类包管理器 + 50 个常用库 |
| AA8 | 5 APK / 三仓库 / 文档发布 | ✅ | v4.3.2 / v3.6.2 / v1.7.2 |


## AB. 第十四轮（去长按 / 悬浮胶囊 / 真终端 / 多版本更新）· v4.3.3

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| AB1 | 移除长按弹参数面板 | ✅ | 5 份 GlassDock 无 `longPress` / `postDelayed` |
| AB2 | Dock 按图5 悬浮胶囊重做 | ✅ | 28dp 圆角 / 双层描边 / 顶部高光 / 底部冷光 |
| AB3 | 终端列表黑字糊深底 | ✅ | `darkList()` 自定义 TextView 染 TEXT |
| AB4 | 三种运行方式可切换 | ✅ | LOCAL / TERMUX / CUSTOM |
| AB5 | QPython / Termux 路径探测 + 可执行装库命令 | ✅ | `resolve()` / `QPY_PIP` |
| AB6 | ⬇ 获取运行时（用户自己下载哪个语言） | ✅ | `RUNTIME_SOURCES` 6 项 |
| AB7 | 检查更新列出全部 APK 变体 | ✅ | `UpdateVariants` 5 份 |
| AB8 | tag / 架构 / 大小 / 推荐 / 当前包型 | ✅ | `isArm64()` + `installedAbis()` |
| AB9 | 5 APK / 三仓库 / 文档发布 | ✅ | v4.3.3 / v3.6.3 / v1.7.3 |


## AC. 第十五轮（终端真跑 / 代下载 / 液态玻璃真放大）· v4.3.4

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| AC1 | 修 `"/sh" "/sh"` 嵌套引号 | ✅ | `stripWrapper()` + 原文回填 |
| AC2 | 修目录路径 `Is a directory` | ✅ | `resolve()` 校验 `isFile()` |
| AC3 | 输出区太小 | ✅ | 260dp minHeight + weight 2.2 |
| AC4 | JavaScript 真内置真跑 | ✅ | `evalJs()` / WebView / 第 11 种语言 |
| AC5 | App 代下载并运行 | ✅ | `fetchAndRun` / `unzip` / `runScript` |
| AC6 | 扫描公共存储运行时 | ✅ | `scanPublicRuntime()` |
| AC7 | 液态玻璃真放大 | ✅ | `PixelCopy` / `clipPath` / RGB 色散 |
| AC8 | 如实说明不能全部内置 | ✅ | FAQ 54 + 终端 note |
| AC9 | 5 APK / 三仓库 / 文档发布 | ✅ | v4.3.4 / v3.6.4 / v1.7.4 |


## AD. 第十六轮（做减法）· v4.3.5

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| AD1 | 移除长按/拖拽水滴透镜 | ✅ | 5 份 GlassDock 无透镜/无长按/无抓屏 |
| AD2 | 删除全部终端代码与入口 | ✅ | 5 份 LangTerminal.java 已删、无 show 调用 |
| AD3 | 删除参数面板与偏好读写 | ✅ | 无 showSettings / 无 SharedPreferences 开关 |
| AD4 | UI 保持简洁 | ✅ | 首页文案压短、工具页 10→6、＋菜单 5→3 |
| AD5 | 删除重复/臃肿入口 | ✅ | 去掉重复动画设置项 |
| AD6 | 三仓库 5 个 APK 同步 | ✅ | v4.3.5 / v3.6.5 / v1.7.5 |
| AD7 | 文档清理终端宣传 | ✅ | FAQ 54 / CODE_GUIDE 18 改写 |


## AE. 第十七轮（版本归位 / 四控制台新架构）· v4.3.6

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| AE1 | 「版本与关于」移到关于 Tab | ✅ | 工具页无 `toolAbout`，关于页 6 行合并卡 |
| AE2 | 删统一臃肿入口 | ✅ | 诊断组 15→9，重复项合并 |
| AE3 | 四控制台 UI 推倒重来 | ✅ | 4 份 `ConsoleFrame.java` + 4 个 `buildUi` 接入 |
| AE4 | 保持原功能 | ✅ | 业务方法零删除，`pages = cf.scrolls` |
| AE5 | 玻璃主题与统一一致 | ✅ | Aurora 色板 / `Ui.section` / `Ui.card` / 同一 GlassDock |
| AE6 | 独立启动器精简 | ✅ | cpo 冗余分组合并、chm 硬编码版本修 |
| AE7 | 三仓库 5 APK 同步 | ✅ | v4.3.6 / v3.6.6 / v1.7.6 |
| AE8 | 文档 | ✅ | FAQ 58~60 / CODE_GUIDE 19 |


## AF. 第十八轮（下载通知 / cpo 对齐 / 紧凑头部 / 文档详情）· v4.3.7

| # | 任务 | 状态 | 验收 |
| --- | --- | --- | --- |
| AF1 | cpo UI 与功能对齐 chm | ✅ | 4 份 `Ui.java` 同一模板；如实说明 frp 专属能力不伪造 |
| AF2 | chm/cpo 头部紧凑美观 | ✅ | 固定 Aurora 深色、16sp 单行、104→60dp |
| AF3 | 检查更新加通知栏进度/网速 | ✅ | 5 份 `DownloadNotify` + `snapshot()` |
| AF4 | 通知栏暂停 / 继续 / 取消 | ✅ | 3 个 Action + Receiver + 4 份 Manifest 注册 |
| AF5 | 所有文档移到关于/设置 | ✅ | 5 份 `AppDocs`，about ~250 行说明删除 |
| AF6 | 新建文档详情页 | ✅ | 8 段带目录，点目录跳转 |
| AF7 | 三仓库 5 APK 同步 | ✅ | v4.3.7 / v3.6.7 / v1.7.7 |
