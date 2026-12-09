# v4.2.0 自检清单

本文件记录交付前逐项核对的口径，便于复现与二次验证。全部为本机静态校验，
**不代表真机联网起隧道已验证**。

## 编译链

- `javac -source 8 -target 8 -bootclasspath android-35/android.jar` 全量编译
- `d8 --min-api 23` → `classes.dex`
- `aapt2 compile / link`（minSdk 23 / targetSdk 35 / versionCode 2 / versionName 4.0.1）
- 6 个 `.so` 以 `zip -0`（stored、不压缩）放入 `lib/<abi>/`
- `zipalign 4`
- `apksigner` v1 + v2 + v3 签名，`apksigner verify --verbose` 全过
- 90MB 大包在某些虚拟磁盘上会因 apksig 的多线程 chunk digest 读返回 EIO，
  `build.sh` 支持 `SIGN_TMPDIR` 把签名临时放到 tmpfs

## 闪退修复核对

| 项 | 期望 |
| --- | --- |
| `CpolarService.buildNotificationInner()` | 不含 `CpolarApi.panelSummary()` / 任何网络调用，只读 `sp("panelCache")` |
| `CpolarService.onCreate()` | `startForeground` 在 try/catch 内，失败降级 `minimalNotification()` |
| `FrpService.buildNotification()` | try/catch 包裹，失败降级 |
| `FrpService.ACTION_REFRESH` | 用极简通知满足 5 秒前台要求，不构建完整通知 |
| `CpolarApi.fetchLocal()` | 主线程只读 `panelRawCache`；子线程请求后写缓存；非 200 也写空 |
| `CpolarApi.test()` | 主线程只读 `sTestCache` 静态缓存；子线程真测后写缓存 |
| 所有 `startForegroundService` 入口 | 广播 / 开机 / 磁贴 / 通知动作 / 刷新 全部 try/catch + CrashLog |
| `CrashLog.install()` | 壳与两个 Service 的 `onCreate` 都安装；写日志后交回系统默认 handler |

## 已知仍在主线程但**不联网**的调用（安全）

- `Config.readCurrent` / `CpolarConfig.read`：读本机文件
- `Kernel.cached()` / `Traffic.*` / `Theme.*` / `NotifyFields.read`：内存或 SharedPreferences
- `EnginePrecheck.run()`：读 `nativeLibraryDir` 下 ELF 头、读 sp、查权限，全部本机

## 子线程网络（保留，不改动）

- `chm Diagnose.check` / `FrpService.probe`：由 `bg(new Job(){...})` 包着
- `cpo CpolarApi.allTests`：由 `new Thread` 包着
- `cpo CpolarService` 轮询：读 4040 后写 `panelCache` + `panelRawCache`
- `UpdateChecker.fetch` / `ApkDownloader.start`：各自线程
- `QqHelper.resolveNetwork()`：仅由用户主动触发的 QQ 直达流程调用

## 隔离

- 日志：`runtime_chm.log` / `runtime_cpo.log` / `crash.log`，互不覆盖；旧 `runtime.log` 归档
- 通知 ID：ChmlFrp 1/2/3，Cpolar 11/12
- Provider authority：`net.lyu323.unified.chm.apkprovider` / `.cpo.apkprovider`
- action 前缀：`net.lyu323.unified.chm.*` / `.cpo.*`
- SharedPreferences：`chmlfrp` / `cpolar` / `unified`

## 如实边界

1. 未做真机联网起隧道验证。
2. `libcpolar.so` 是 ELF32 ARM，纯 64 位 ROM / x86 设备可能无法执行。
3. 权限 7 项、无新增；crash.log 只存本机、已脱敏、可清空。
4. v4.0.0 → v4.0.1 同包名可覆盖升级；与两个旧 App 包名不同，不冲突。


## v4.0.2 追加核对

| 项 | 期望 |
| --- | --- |
| `Traffic.latest()` / `peaks()` | 两个包都有，返回长度恒为 2 的数组，空序列不抛异常 |
| `CpolarService` 里 `history()[...][...]` | **0 处**（已全部替换为 `latest()` / `peaks()`） |
| `CpolarService.composeBig()` | public static，通知与 `SelfTest` 共用同一份逻辑 |
| `netType` | `static(Context)`，纯函数可调用 |
| `CrashLog.record` | 60 秒同签名去重，`repeats()` 可读，红条显示合并次数 |
| `SelfTest` | 穷举 ≥ 720 组合，含 v4.0.1 的「速度+峰值+空序列」崩溃组合 |
| `ConflictAudit` | sp / 通知 ID / 渠道 / authority / action / 日志逐项核对 |
| `KernelCompat` | 读 ELF class+machine、检查 32 位 ABI 兼容层、不承诺「所有手机」 |
| 归档源码包 | 逐包扫描：令牌 / 签名密码 / 私钥 / `.so`/`.apk`/`.jks` **0 命中** |
| 归档 Release | `prerelease=true`，`releases/latest` 仍返回 v4.0.2 |
| 版本 | `versionName 4.0.2` / `versionCode 3`，两个 `UpdateChecker.APP_VERSION` 同步 |
| 权限 | 仍 7 项，`foregroundServiceType="specialUse"` 两个 Service 都声明 |

## 子线程 / 主线程边界（v4.0.2 复核）

- `SelfTest.run()` 放在 `new Thread` 里跑（组合多，避免卡 UI），结果 `h.post` 回主线程
- `ConflictAudit` / `KernelCompat` / `configDigest()` 只做本机文件与 sp 读取，主线程安全
- 通知构建（`composeBig`）仍在主线程，但已无任何网络 / 越界下标
- 网络请求仍只在：轮询、节点连通测试子线程、更新检查、下载器、QQ 解析


## v4.0.3 追加核对

| 项 | 期望 |
| --- | --- |
| 图标资源 | 5 个 `mipmap-*` × 4 张 PNG + 2 个 `mipmap-anydpi-v26` XML，共 22 个资源 |
| Manifest | `android:icon` + `android:roundIcon` 都存在，`versionCode=4` / `versionName=4.0.3` |
| aapt2 | `compile --dir res` / `link` 全过，`aapt dump badging` 可解析 icon 与 roundIcon |
| 版本单一来源 | `BuildInfo.VERSION` 被 `UnifiedActivity` / 两个 `UpdateChecker` 引用，源码里无写死 4.0.2 |
| 通知字段 | 两套 `NotifyFields.KEYS` 长度 16，含 `latency`；`read()` 兼容 15 位旧掩码 |
| 通知零网络 | `composeBig()` / chm `buildNotification()` 只调 `NetProbe.cached()`，无 `Socket` / `HttpURLConnection` |
| 后台测速 | `LatencyWorker` daemon 线程、20s 间隔、stop() 可停，两个服务启动/停止都接上 |
| 弹窗 UI | `Sheet.addButton` 11sp/两行/48dp；`versionHistory` 打开子项先 `dismiss()`；列表只列最近 6 条 |
| 头部 UI | 两个 `header()` 顶部 padding = status_bar_height + 14dp；cpo 标题 19sp + singleLine + ellipsize |
| 令牌 | `TokenCare.explain()` 完整；toast 只在状态变化时提示一次 |
| Cpolar 登录 | `BrowserLogin` 提供官网/验证页入口 + 剪贴板识别；onResume 自动导入；不伪造 OAuth 端点 |
| 内核 | `KernelInspector` 读 ELF class+machine；cpo 配置页与统一壳都能看结论与官方下载页 |
| SelfTest | 全开掩码改为 16 位，新增「峰值+延迟」与单「延迟」组合 |
| 归档 | archive Release 追加 v4.0.3 APK / source / notes，`releases/latest` 仍返回 v4.0.3 |


## v4.0.4 追加核对

| 项 | 期望 |
| --- | --- |
| 版本号 | `BuildInfo.VERSION=4.0.4` / manifest versionCode 5 / versionName 4.0.4 |
| APK 体积 | 约 31 MB（v4.0.3 为 94.76 MB），lib 由 stored 改 deflate |
| lib 清单 | 5 个 so：frpc×3 + cpolar×2（x86_64/libcpolar.so 已排除） |
| extractNativeLibs | `true`（压缩 so 由系统解压，运行时路径不变） |
| 线程安全 | `chm.log()` 非主线程 post 到主线程；三个 `toast()` 同样保护；CrashLog 版本读 BuildInfo |
| 3D 统一 | `SplashStage` 三模式；`UnionSplash` / 两个 `SplashView` 均为薄包装；两份 Fx3d 已删 |
| 切换动画 | `Transition.noSystem()` + 两个 MainActivity `Transition.enter()`；卡片 press 反馈 |
| 图标 | 1536px 超采样、统一渐变光弧、60 格刻度、26 层玻璃菱形；仍 22 个资源 |
| 弹窗 | 两套 GlassDialog：卡片 alpha E2/F4/FC、内容区 F6 不透明底、dim 0.76/0.66 |
| 创意功能 | `NetProbe.KEY_HISTORY` 12 点 sparkline、`HealthScore`、`ConfigSnapshot` 三个入口 |
| 自动快照 | `Config.write` / `CpolarConfig.write` 写入前各存一份 |
| 文档 | CHANGELOG / HISTORY / README / FAQ / TASKS / ICON_COMPATIBILITY / RELEASE_NOTES 全更新 |
| GitHub | main 推送 + `v4.0.4` tag + 正式 Release + 归档 Release 追加（每轮必做） |


## v4.0.5 追加核对

| 项 | 期望 |
| --- | --- |
| 版本号 | `BuildInfo.VERSION=4.0.5` / versionCode 6 / versionName 4.0.5 |
| UnionSplash | **无 `setBackgroundColor`**；`s.start(removeSelf)`；2400ms 兜底；`removeSelf()` 幂等 |
| SplashStage | `finish()` 不自己淡出/GONE；`start()` 有 `DURATION+600` 超时；`onDone==null` 走 `dismissSelf()`；有 `skip()` |
| 薄包装 | `UnionSplash` / 两个 `SplashView` 均无黑底、均有超时兜底 |
| 统一壳首次 | `disclaimerAgreed=false` → 只 `showDisclaimer()`，**不加载 3D**；同意回调 `maybePlaySplash()` |
| 统一壳已同意 | 直接 `maybePlaySplash()`；用 `contentFrame` 字段，延迟 140ms 挂层 |
| chm/cpo 首次 | `pendingFirstSplash=true` + `showDisclaimer(true)`，**不 attachSplash**；同意回调 `playSplashOnce()` |
| 幂等 | `splashPlayed` + `pendingFirstSplash` 双标志，设置页重看声明不补播 |
| 看门狗 | chm/cpo `ov.postDelayed(removeView, 2600)`；`Transition.enter` 700ms 复位 |
| 流程漏洞 | `hosts()` 的「知道了」延迟 140ms 重新弹声明 |
| 文案 | 声明标题 / 仓库列表无写死 `v4.0.1` |
| GitHub | `releases/latest = v4.0.5`；归档 Release 追加 3 资产 |


## v4.0.6 追加核对

| 项 | 期望 |
| --- | --- |
| 版本 | `BuildInfo.VERSION=4.0.6` / versionCode 7 / versionName 4.0.6 |
| 主包体积 | APK < 14 MB；仅 2 个 so，均 DEFLATE 且真 ELF |
| 兼容包 | `-allabi.apk` 存在，5 个 so，与 v4.0.5 体积相近 |
| 构建开关 | `UNIFIED_LIBS_ABI=all` / `OUT_SUFFIX=-allabi` / `UNIFIED_LIBS_STORE=1` |
| 启动顺序 | `onCreate` → `maybePlaySplash(after)`；同意回调**不再**二次播 3D |
| 声明回调 | `UnionSplash.onGone` → `showDisclaimer()`；chm/cpo `showPendingDisclaimer()` 幂等 |
| 关特效兜底 | `attachSplash` 早退 / catch 分支都调 `showPendingDisclaimer()` |
| 存储页 | `storageInfo()` 读 `sourceDir` / `nativeLibraryDir` / `filesDir` / `cacheDir`；含机制解释 |
| 动画设置 | `MODE_MIN`、8 参数构造、`splashStyle()` / `splashMs()`、跳过 NN% 按钮 |
| 强调色 | `ACCENTS` 4 色、`applyAccent()`、`accentSheet()`、`card()`/`btn()`/chip 跟随 |
| 运行时长 | `uptimeOf()` 接入 `refreshStates()` 两个 detail |
| GitHub | `releases/latest = v4.0.6`；归档 Release 追加 4 资产 |


## v4.0.7 追加核对

| 项 | 期望 |
| --- | --- |
| 版本 | `BuildInfo.VERSION=4.0.7` / versionCode 8 / versionName 4.0.7 / build.sh 一致 |
| EngineInfo×2 | 版本 / 名称 / 内核 / 配置 / FEATURES 齐全；`BuildInfo.engineLine()` 读取它们 |
| VersionScan | 读 PackageInfo、APK zip 的 ABI 目录、SUPPORTED_ABIS、ELF 头；`abis()` 公开 |
| EnginePanel | `report(Context,boolean)` 生成报告，四个页面共用 |
| Sheet | 无外层 ScrollView；`MaxScroll` + `sheetBodyHeight()`；`reflow()` 按钮自动换行 |
| 版本历史 | 最近 6 条改静态摘要，不再嵌 150dp 滚动长文 |
| 三新页面 | `versionScanSheet` / `engineCompare` / `engineDetail` 均在快捷区有入口 |
| 引擎卡片 | 状态胶囊 +「⚡ 预检启动 / 📄 日志 / ℹ️ 详情」快捷行 |
| 兼容报告 | ABI 数量运行时读，不写死「3 个目录」 |
| 新手注释 | `CODE_GUIDE.md` + 3 个 `package-info.java` + 8 处「【新手导读】」 |
| 独立仓库 | `AppInfo` / `package-info.java` / `CODE_GUIDE.md`；`APP_VERSION = AppInfo.VERSION`；javac 通过 |
| GitHub | `releases/latest = v4.0.7`；归档追加；两个独立仓库 pushed |


## v4.0.8 追加核对

| 项 | 期望 |
| --- | --- |
| 版本 | 统一 `BuildInfo.VERSION=4.0.8` / code 9 / Manifest / build.sh 一致；chm 3.3.2/19；cpo 1.4.2/7 |
| MiniWebServer | 默认 127.0.0.1；`/api/run` 默认关 + token + 8s 超时 + 32KB 上限 + 局域网强制拒绝；canonical 防穿越；`/api/health`、`/api/info` |
| SnippetRunner | `/system/bin/sh -c`，10s 超时，4 个只读模板，输出回主线程 |
| DeployStore | SP 配置 + 示例站点（index.html/style.css/api.sh）+ `tunnelSnippets(port)` |
| ReleaseLinks | 5 个 `Item`（统一 2 / chm 2 / cpo 1）+ 4 条仓库/归档入口 + `report()` |
| 统一壳 6 页 | 依次能在「创意功能」分组进到；`deployHub` 启停/预览/设置/编辑/复制/日志/重置 |
| UI | 统一壳 `gradientCard` / `section` 色条 / Sheet 副标题徽章 / 主按钮 bold / 引擎卡高光；独立仓库 `Ui.heroCard/chip/sectionBar` |
| 独立仓库 | 各自 `RelatedLinks.java` + `relatedVersions()` + 设置页按钮 + hero 卡 |
| 文档 | CHANGELOG/HISTORY/README/FAQ/TASKS/CHECKLIST/RELEASE_NOTES/CODE_GUIDE 全部含 v4.0.8 与 5 版本互链表 |
| 能力边界 | 明确不提供 Node/Python/PHP/Docker/MySQL、不提供服务器、不承诺 7×24 保活 |
| GitHub | 三个仓库 main + tag + 正式 Release；统一 `releases/latest = v4.0.8`；归档追加 7 项 |


## v4.0.10 追加核对（含上轮）

| 项 | 期望 |
| --- | --- |
| 版本 | 统一 4.0.9 / 10；chm 3.3.3 / 20；cpo 1.4.3 / 8；各自四处一致 |
| 下载 | `Callback.stats()/state()` 存在；5 个弹窗显示网速与阶段；`ApkInstaller` 3 份 |
| 权限 | 三个 Manifest 均有 `REQUEST_INSTALL_PACKAGES`（权限 8 项） |
| 安装 | `ACTION_INSTALL_PACKAGE` 优先 + `canRequestPackageInstalls()` + 授权跳转 + 兜底复制路径 |
| 输入框 | `input()` 不含 `android.R.drawable.edit_text`；深色 `GradientDrawable` |
| 滚动 | `MaxScroll.onMeasure` 含 `MeasureSpec.AT_MOST` |
| 新手 | `bigCard` / `advancedOpen` / `onboarded_v409` / 四宫格 / 折叠按钮 |
| 排障 | `PortProbe.probe()`、`AccessDoctor.CASES.length==5`、`forceHttp()`、隧道片段含 http 警告 |
| 独立仓库 | `AccessTips` + `showNewbieGuide()` / `showAccessDoctor()` / `showAccessCase()` |
| 互链 | 5 个 APK 文件名与 tag 全为 v4.0.9 / v3.3.3 / v1.4.3 |
| 边界 | FAQ 明确「页面不存在」与「-159」两种不同根因；不提供服务器/证书 |


## v4.0.10 核对

| 项 | 期望 |
| --- | --- |
| 新类 | `UiPrefs` / `BackupStore` / `SiteTemplates` / `UsageStore` 四个 |
| 全局观感 | `text()/mono()/btn()` 含 `UiPrefs.sp`；`dp()` 含 `UiPrefs.density()`；`pulse()` 含 `UiPrefs.motion()` |
| 分区/步骤 | `section()` 返回 View 且含 `GradientDrawable`；`Sheet.step()` 存在；引导 `5 步` / `titles.length` |
| 状态总览 | `statusOverview()` 被 buildUi 调用，含 `UiPrefs.OK` 与 `FrpService.isRunning()` |
| 新页面 | `appearanceHub` / `backupHub` / `templatesHub` / `usageHub` / `portCheatSheet` 各 1 |
| 断点续传 | 4 份下载器含 `bytes=" + resume`、`code != 200 && code != 206`、`new FileOutputStream(part, appending)`、`part.delete()` |
| 备份 | 白名单 11 bool / 5 int / 2 long；`PREFIX`；`note()` 明确不含令牌 |
| 模板 | `NAMES.length == 4`；`backupFile` / `restore` |
| 记录 | `MAX == 60`；`add/text/clear` |
| 独立仓库 | `showWhatsNew410()` + 设置页入口 |
| 归档 | 追加 7 项（5 APK + source + notes） |


## v4.1.0 核对

| 项 | 期望 |
| --- | --- |
| 新类 | `Design.java` / `LiveState.java` |
| 状态 | `refresher` 含 `LiveState.tick()` + `refreshOverview()`；`onResume` 含 `refreshOverview()` |
| 跨进程 | 4 个 Service 含 `net.lyu323.unified.STATE`；`onCreate` 含 `RECEIVER_EXPORTED` |
| UI | `Design.ACCENT = 0xFF5EE6C4`；`menuRow` / `actionRow`；32 个 `menuRow` |
| 控制台版本 | 两个 `EngineInfo` 为 3.4.0 / 1.5.0；header 含 `控制台 v`；`onlineVersionCheck()` 含 3 个 blob/main 链接 |
| 脚本 | `addStickyButton` 存在；`snippetRunner` 用它；`lastSnippetOut` 存在 |
| 站点 | `PortProbe.probe(port)` 在子线程；`siteFiles()` 存在；部署/状态弹窗含 `OnDismissListener` |
| 下载 | 4 份下载器含 `HashMap<String, Task>`、`SEGMENTS = 4`、`bytes=0-0`、`.p"`、`deleteParts` |
| 弹窗 | `localDownload` 含 `isActive(url)` 与 `cancel(url)`，无无条件 dismiss 取消 |


## v4.2.0 核对

| 项 | 期望 |
| --- | --- |
| 新类 | `UiFrame.java` / `NavBar.java` / `PublicUrl.java` / `BackendAdvisor.java` |
| Design | 含 `NAV_BG` / `NAV_ACTIVE` / `S4~S24` / `R_SM~R_LG` |
| 根布局 | `UiFrame.build(...)` → `frame.addView(uiFrame.root)`，无单一长 `root` ScrollView |
| 页面 | `buildHomePage` / `buildSitePage` / `buildToolsPage` / `buildAboutPage` 四个方法 |
| 折叠 | `foldGroup` 三个 key：`toolDiag` / `toolLook` / `toolAbout` |
| 公网 | `ovPublic` 行、`publicUrlCard()`、`refreshPublicUrls()`、`sharePublicUrl()` |
| 刷新 | `refresher` 含 `refreshTick % 5 == 0`；`onResume` 含 `refreshPublicUrls()` |
| 后端 | `BackendAdvisor.scan()` 在 `backendHub()`；`guide()` 覆盖 py/node/go/java/c/cpp/rust/php/sh |
| 接入 | `externalServiceHub()` 含 `PortProbe.probe(p)` 与 `DeployStore.tunnelSnippets(p)` |
| 创意 | `portScanHub()` / `siteStatsCard()` / `NavBar.setBadge(..., "新")` |
| 生命周期 | `statsTicker` 在 `onDestroy` 中 `removeCallbacks` |


## v4.3.0 卡片样式 Dock 核对

| 项 | 期望 |
| --- | --- |
| 5 份类 | `unified/GlassDock.java`、`unified/chm/`、`unified/cpo/`、`chmlfrp/`、`cpolar/` |
| 五件事 | `GLASS_BG` 半透明 / `LensView` 浮层 Path / RGB 三次描边 / `OvershootInterpolator` / `quickPlus` |
| 参数面板 | `Prefs` 含 capsule/lens/optics/spring/plus + lensScale/zoom/rainbow/stiffness；`isLowEnd` |
| 统一壳 | `NavBar.build` 调 `GlassDock.wrap`；`UiFrame.build` 带 onPlus、clipChildren、92dp |
| 4 控制台 | 各含 `GlassDock.wrap(this, tabBar(), tabs, ...)` 与 `quickPlus` |
| 选中态 | 4 份 switchPage 用 `GlassDock.selectedPill(this)` |
| 入口 | 长按 DockFrame / 统一壳外观页 / 工具页 / ＋ 快捷菜单 |


## v4.3.1 布局修复核对

| 项 | 期望 |
| --- | --- |
| 5 份 GlassDock | 均含 `decor.addView(lens` / `decorXY` / `decorX` / `dp(getContext(), 58)` |
| 无 MATCH_PARENT 浮层子项 | 不含 `dock.addView(lens` |
| 外层留白 | `outer.addView(built, slp)` 且 `slp.setMargins(dp(c, 14)` |
| AppBar | `status_bar_height` 出现在 `UiFrame.java` |
| 副标题 | 独立 chm/cpo 不含写死的 `v3.3.0` / `v1.3.0` 于副标题 |
| 版本 | 统一 4.3.1/15；chm 3.6.1/25；cpo 1.7.1/13 |


## v4.3.2 核对

| 项 | 期望 |
| --- | --- |
| 长按计时 | `dispatchTouchEvent` 里 DOWN post / UP+CANCEL remove |
| 浮层 | `lens.hide()` 在 DOWN；`lens.show` 在 MOVE 超阈值分支 |
| 深色面板 | `GradientDialogBg` / `styleDialog` / 无 `b.setTitle("卡片样式 Dock")` |
| ＋ 菜单 | 自定义 TextView 列表 + `GradientDialogBg` |
| 按钮 | `setSingleLine(true)` + `TruncateAt.END` |
| 终端 | 5 份 `LangTerminal.java`，含 `LANGS[10]` / `LIBS` / `exec()` / `probeCmd()` |
| 如实边界 | 「不内置」「不代下载」「识别 ≠ 执行」 |
| 版本 | 4.3.2/16；3.6.2/26；1.7.2/14 |


## v4.3.3 核对

| 项 | 期望 |
| --- | --- |
| 无长按 | 5 份 GlassDock 不含 `longPress` / `postDelayed(longPress` |
| 悬浮胶囊 | `setCornerRadius(dp(c, 28)` / `setElevation` / `0x66B9E8FF` |
| 深色列表 | `darkList(` 出现在 5 份 LangTerminal |
| 三模式 | `MODE_LOCAL` / `MODE_TERMUX` / `MODE_CUSTOM` / `MODE_NAMES` |
| 真跑 | `resolve(` / `QPY` / `runTermux(` / `exec(` |
| 如实边界 | 「不能内置」「不代下载」「识别 ≠ 执行」 |
| 版本选择 | 5 份 `UpdateVariants.java`；5 处 `UpdateVariants.choices(` |
| 徽章 | `✅ 推荐` / `当前就是这个包` / `installedAbis(` |
| 版本 | 4.3.3/17；3.6.3/27；1.7.3/15 |


## v4.3.4 核对

| 项 | 期望 |
| --- | --- |
| 幂等 | `stripWrapper(` 在 5 份 LangTerminal；chip/历史写原文 |
| 路径校验 | `new File(p).isFile()` 与 `exit 127` 提示 |
| 输出区 | `setMinimumHeight(dp(a, 260))` / weight 2.2f |
| JS 引擎 | `evalJs(` / `evaluateJavascript` / `ValueCallback` / 8 秒超时 |
| 代下载 | `fetchAndRun(` / `HttpURLConnection` / `unzip(` / `ACTION_SEND` |
| 扫描 | `scanPublicRuntime(` / `noexec` 提示 |
| 真玻璃 | `PixelCopy.request` / `clipPath(drop)` / `ColorMatrix` / `LAYER_TYPE_SOFTWARE` |
| 如实 | 「不能内置」「noexec」「不是 Node」「不伪造」 |
| 版本 | 4.3.4/18；3.6.4/28；1.7.4/16 |


## v4.3.5 核对

| 项 | 期望 |
| --- | --- |
| 终端 | 无 `LangTerminal.java`、无 `LangTerminal.show(` |
| 浮层 | 无 `LensView` / `PixelCopy` / `showSettings` / `longPress` / `springTo` |
| 底栏 | `DockFrame` 不 setClickable、不覆写触摸；只 wrap / selectedPill / quickPlus |
| 简洁 | 首页副标题「公网地址 · 运行状态」、工具页 6 项、＋菜单 3 项 |
| 版本 | 4.3.5/19；3.6.5/29；1.7.5/17 |
| 瘦身 | GlassDock 271 行；classes 975/347/262 |


## v4.3.6 核对

| 项 | 期望 |
| --- | --- |
| 版本归位 | 无 `foldGroup(p, "toolAbout"`；关于页含「版本历史 · 归档下载」「复制脱敏运行诊断」 |
| 精简 | 工具页诊断组 9 项；副标题「诊断 · 外观（按需展开）」 |
| 新架构 | 4 份 `ConsoleFrame.java`；4 个 `buildUi` 含 `ConsoleFrame.build(this)` |
| 切页不重建 | `Frame.select(` 只 `setVisibility`；`pages = cf.scrolls` |
| 玻璃统一 | `Ui.section` 含 `▍ ` + `0xFF5EE6C4`；`Ui.card` 含 `0xE62A3C52` |
| 去双层 | `bottomBar` 不再 `setBackground(Ui.roundStroke` / `setBackground(line)` |
| 删冗余 | cpo 无 `v1.3.0 新增`；chm 无 `v3.3.0` 硬编码 |
| 版本 | 4.3.6/20；3.6.6/30；1.7.6/18 |


## v4.3.7 核对

| 项 | 期望 |
| --- | --- |
| 下载通知 | 5 份 `DownloadNotify.java`；含 `ACT_PAUSE/RESUME/CANCEL`、`setProgress`、`Notification.Action` |
| 快照 | 4 份 `ApkDownloader` 含 `snapshot(String url)` |
| 接入 | 5 处 `DownloadNotify.start(`；4 份 Manifest 有 `DownloadNotify$Receiver` |
| Ui 统一 | 4 份 `Ui.java` 除 package 外逐字一致 |
| 头部 | 4 份含 `0xE62A3C52`、`t.setTextSize(16)`、`t.setSingleLine(true)`；无 `HEADER_START` 背景 |
| 文档 | 5 份 `AppDocs.java`；about/aboutDialog ≤ 20 行；无「使用流程/历史更新/v1.3.0 新增」 |
| 版本 | 4.3.7/21；3.6.7/31；1.7.7/19 |
