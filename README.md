# 统一隧道启动器 · Unified Tunnel Launcher

## v4.3.7 · 液态玻璃底栏（5 个 APK 全量同步）

抖音短链只返回页面壳 + CSS 加载错误，**取不到视频正文**，
所以全部按你提供的拆解文档实现，没有凭空补细节：

| # | 效果 | 位置 |
| --- | --- | --- |
| ① | 悬浮胶囊 · 四周留空 · 内容透出 · 选中浅灰小胶囊 | `GlassDock.wrap()` |
| ② | 按住冒出超出胶囊上缘的水滴透镜 | `GlassDock.LensView.show()` |
| ③ | 放大图标 + RGB 错位彩边 + 高光 + 阴影 | `LensView.onDraw()` |
| ④ | 跟手 / 快速滑动拉长 / 过冲弹簧吸附并切页 | `GlassDock.DockFrame` |
| ⑤ | 中间＋仅点击，拖拽跳过 | `GlassDock.quickPlus()` |

长按底栏（或外观页）打开参数面板：5 个模块独立开关 + 透镜大小 / 放大 /
彩边 / 刚度 4 个参数，低端机默认关光学。**纯 Java Canvas 近似，
不是系统级 backdrop 折射**；不需要 Root / LSPosed / 系统 API。
5 个 APK 各带一份同款 `GlassDock.java`。

**一个 APK，同时装下 ChmlFrp v3.6.7（arm64 + 全架构两个版本）与 Cpolar v1.7.7。**

第三方本地启动器：两套引擎、两套控制台 UI、两套配置与令牌**全部原样保留**，
由统一壳切换，可同时运行。本仓库不提供任何服务器、节点或穿透服务；
账号、令牌、节点、套餐规则均由 ChmlFrp / Cpolar 官方决定。

> 非官方项目，与 ChmlFrp、Cpolar 官方无隶属关系。采用 [MIT](LICENSE) 许可。
> 仓库只收录本 App 自己写的 Java 代码与资源；**第三方内核二进制与签名密钥不随源码分发**。

**当前版本 v4.3.7** · 包名 `net.lyu323.unified` · public / MIT

## 下载

[Releases](https://github.com/lyu323/unified-launcher/releases) · 当前版本 **v4.0.10**

| 文件 | 说明 |
| --- | --- |
| `UnifiedLauncher-v4.0.8.apk` | **主包**：仅 arm64-v8a，约 12 MB（推荐） |
| `UnifiedLauncher-v4.0.8-allabi.apk` | 全 ABI 兼容包，约 30 MB（32 位 / x86_64 设备） |
| `UnifiedLauncher-v4.0.8-source.zip` | 与本仓库一致的源码快照 |
| `UnifiedLauncher-v4.0.8-notes.md` | 交付说明与已知限制 |


## v4.0.1 · 历史（修复启动闪退）

**这一版修掉了「一点启动隧道就闪退」**：根因是 Cpolar 通知构建在主线程同步请求
`127.0.0.1:4040` 触发 `NetworkOnMainThreadException`。现在面板摘要走轮询缓存，
两个 Service 的通知与前台启动全部有兜底，并新增：

- **CrashLog**：异常写 `crash.log`（脱敏），下次启动显示红色提示条；另修掉 Cpolar 控制台
  一键自检 / 面板状态 / 预检里的主线程网络请求（同类闪退点）
- **EnginePrecheck**：启动前读真实 ELF 头、检查内核 / 令牌 / 权限，给原因而不是黑屏
- **日志隔离**：`runtime_chm.log` / `runtime_cpo.log` / `crash.log` 互不覆盖，旧日志自动归档
- **日志中心 / 安全模式 / 全新玻璃 UI / 3D 启动页可点击跳过**

详见 [CHANGELOG.md](CHANGELOG.md)。v4.0.0 用户装上新包后，App 内检查更新会提示本版。


## v4.0.8 · 当前版本（双包瘦身 + 启动顺序 + 创意功能）

**两个安装包，按设备选**：

| 包 | 适用 | 下载 | 安装后 |
| --- | --- | --- | --- |
| `UnifiedLauncher-v4.0.8.apk`（主包） | arm64-v8a（2020 年后绝大多数安卓机） | 约 12 MB | 约 43 MB |
| `UnifiedLauncher-v4.0.8-allabi.apk` | 32 位 / x86_64 设备 | 30 MB | 62 MB |

下载 30 MB、安装后 62 MB 不是 bug：内核是压缩进 APK 的可执行 ELF，
系统必须解压一份到 `nativeLibraryDir` 才能跑（targetSdk 29+ 禁止从应用
数据目录执行）。主包去掉了这台设备永远用不到的另外两个 ABI，省 17 MB。
App 内「📦 存储占用 / 内核」页会实时显示四段数值与完整解释。

**启动顺序**：打开先看 3D 动画（可点跳过），播完并完全移除后才弹免责声明；
已同意过的启动直接进主界面。新增启动动画 4 样式 / 3 时长、4 色强调色、
运行时长实时显示、配置快照与健康分。历史 APK 与各版本源码统一挂在
[归档 Release](https://github.com/lyu323/unified-launcher/releases/tag/archive)，
完整时间线见 [HISTORY.md](HISTORY.md)。

详见 [CHANGELOG.md](CHANGELOG.md) 与 [FAQ.md](FAQ.md)。同包名可直接覆盖升级。

## v4.3.7 · 4 Tab 导航架构 + 公网网址 + 后端语言识别

| 反馈 | 这轮 |
| --- | --- |
| UI 重新设计、要导航栏 | 新增 `UiFrame` + `NavBar`：顶部 AppBar、底部 4 Tab（首页 / 站点 / 工具 / 关于），切页只切 visibility |
| 当前状态加公网网址 | `PublicUrl` 三路聚合（Cpolar 4040 API / ChmlFrp 配置 / 面板缓存），首页大卡 + 状态行，可复制 / 打开 / 分享 |
| 太拥挤、东西太多 | 首页 5 个行动卡减到 3 个，27 项高级功能拆成 3 个独立折叠分组，状态卡 5 行并成 4 行 |
| 加创意功能 | 后端语言识别、逐语言运行方案、外部服务接入、本机端口速扫、分享公网地址、站点实时统计 |
| 为什么是 HTML？别的语言怎么办？ | **如实答**：隧道转发端口不转发文件，任意语言后端监听本机端口即可；App 内置只有 MiniWeb 和 sh，不内置任何语言运行时 |

⚠️ 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定。
HTML 只是零依赖示例，不是能力边界。

## v4.3.7 · 真机六连修 + UI 推倒重来

| 你的反馈 | 这轮 |
| --- | --- |
| 明明运行了却不显示 | 状态总览 / 部署弹窗 / 引擎卡全部实时刷新；独立控制台状态经广播 + 端口探测同步 |
| UI 不好看，全部重来 | 全新 **Aurora** 色板，统一壳 + 两个控制台 + 内嵌控制台共用；主界面改品牌条 + 状态卡 + 行式菜单 |
| 控制台只显示统一版本 | header 同时显示「控制台 v… · 统一 v…」；新增线上版本核对页，直开 GitHub `AppInfo.java` |
| 脚本运行器没效果 / 自动关窗 | `Sheet` 加 sticky 按钮；输出保留、防重复、耗时退出码 |
| 站点全部优化 | 端口占用预检、状态/日志实时刷新、文件浏览器、模板与预览 |
| 关弹窗要重新下载 / 速度慢 | 下载任务单例（关窗继续、重开接着看）+ 4 连接分段并发 |

⚠️ 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定。

## v4.0.10 · UI 可配置 + 五项随身功能

**UI 设计系统化**：新增 `UiPrefs`，字号（标准/大/超大）、布局密度（舒适/紧凑）、
动效开关、强调色**一处设置全 App 生效**；分区标题改成「渐变竖条 + 细分隔线」；
弹窗多步流程显示「2/5」徽章；首屏加「📊 当前状态」四行状态灯与下一步建议；
新页「🎨 外观与易用性」可即时重绘。

| 新功能 | 一句话 |
| --- | --- |
| ↻ 下载断点续传 | 断网/重试从 `.part` 断点继续，坏文件自动删除，不用重头下几十 MB |
| 📋 设置备份 / 恢复 | `UNIBAK1:` 文本走剪贴板，脱敏、零权限、零联网，换机带走偏好 |
| 📑 站点模板库 | 4 套零依赖页面一键写入，自动备份旧 `index.html`，可换回 |
| 🕘 本机使用记录 | 只记动作与结论，60 条时间线，可复制可清空 |
| 🔢 端口速查 | 8080/8000/3000/80/4040/9200 用途 + 一键改端口提醒 |

新手引导扩到 5 步；主界面加「🎁 v4.0.10 新增」直达卡。

⚠️ 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定。

## v4.0.9 · 真机反馈三连修

**① 下载**：进度条之外补齐 `42% · 5.0 MB / 12.0 MB`、`⚡ 1.2 MB/s · 约剩 8 秒`、
阶段播报（连接中 / 下载中 / 校验中 / 正在拉起安装）。下载完改用
`ACTION_INSTALL_PACKAGE` + `REQUEST_INSTALL_PACKAGES` + 「允许安装未知应用」授权引导，
**真正拉起系统安装界面**；失败给「重新安装 / 复制路径」兜底。

**② UI**：修掉截图里**白底白字输入框**（端口和脚本几乎看不见）和**弹窗底部内容被裁半行**
（ScrollView 在 UNSPECIFIED 下撑满 → 改 `AT_MOST`）；主界面重做成
「👋 新手引导 + 常用四宫格 + 30 个高级功能默认折叠」，按钮三档层级、渐变卡片、圆角描边。

**③ 启动与访问**：新增 `🔌 探测本地端口`（TCP + HTTP 两级）和
`🩺 公网访问排障`，把两张真机错误页做成可点选诊断：

| 现象 | 根因 | 修法 |
| --- | --- | --- |
| 页面不存在 / Powered by ChmlFrp | 隧道没连上，或**本地端口上根本没有服务** | 先探测本地端口，再确认控制台隧道「已连接」 |
| -159 / `ERR_SSL_UNRECOGNIZED_NAME_ALERT` / `https://ltw.frp.one/` | 免费三级域名只有 HTTP，被用 `https://` 访问，SNI 证书名不匹配 | **改用 `http://`**，关掉浏览器「安全升级 HTTPS」 |

`🚀 一键启动` 把「预检 → 起站点 → 探测端口 → 复制隧道配置 → 用 http 访问」串成一条线；
生成的隧道片段里也写明了协议坑。

⚠️ 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定。

## 怎么进两个控制台

打开 App 是**统一壳**：显示两个引擎的运行状态、版本、内置内核 ABI，
点「进入 ChmlFrp 控制台」或「进入 Cpolar 控制台」即可分别进入原来的四页 UI。
两个引擎的服务、通知渠道、通知 ID、SharedPreferences、配置与令牌互相隔离，
**可以同时运行**，按返回键随时回壳。

**这不是简化版**：两套控制台里 21 套主题、液态玻璃弹窗、通知栏 15 字段、
3D 启动特效（各自设置里可关）、启动预检、一键自检、多账号、签到 / 每日提醒、
架构说明与适配度、配置模板、守护自动重连、App 内检查更新与本地下载、
QQ 加好友直达等全部照常可用。

## 一个包里的内核

| ABI 目录 | 文件 | 来源 |
| --- | --- | --- |
| `arm64-v8a` | `libfrpc.so` | ChmlFrp 官方魔改 0.51.2（只认 INI） |
| `armeabi-v7a` | `libfrpc.so` | fatedier frp 0.61.1（支持 TOML） |
| `x86_64` | `libfrpc.so` | fatedier frp 0.61.1（支持 TOML） |
| 每个 ABI 目录 | `libcpolar.so` | Cpolar 官方 2022 年 32 位 ARM 客户端 |

`libcpolar.so` 在**每个 ABI 目录各放一份**：Android 只解压设备对应的那一个 ABI 目录，
若只放在 `armeabi-v7a`，64 位设备就找不到 cpolar 内核。`Kernel` 类仍按真实 ABI
自动判定配置格式并拦截 TOML / INI 不兼容的情况。

> Cpolar 客户端是 32 位 ARM ELF。在纯 64 位 ROM 或 x86 设备上可能跑不起来，
> 两套控制台的「导入自定义内核」都可替换成匹配的内核。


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

## 检查更新 · 本地下载

三个入口（壳 / ChmlFrp 控制台 / Cpolar 控制台）统一查
`https://api.github.com/repos/lyu323/unified-launcher/releases/latest`：

- 启动后自动检查一次，**有新版本才弹窗**，没有完全静默；非强制，同一版本只提醒一次，6 小时节流
- 手动检查带本机缓存，可强制刷新；App 内「⬇ 本地下载」带进度条，下完调起系统安装界面，
  **是否安装由你确认**，不静默安装
- 下载地址只接受 `github.com` 与 GitHub 资产 CDN，重定向后再校验域名、文件长度与 ZIP 魔数
- 只 GET 版本信息，**不上传**任何设备、账号、令牌或日志，不带令牌

## 历史仓库（只读展示）

| 项目 | 地址 | 最后版本 |
| --- | --- | --- |
| 统一隧道（本仓库） | https://github.com/lyu323/unified-launcher | v4.0.8 |
| ChmlFrp 启动器 | https://github.com/lyu323/chmlfrp-launcher | v3.6.7 |
| Cpolar 启动器 | https://github.com/lyu323/cpolar-launcher | v1.7.7 |

## 必须如实说的边界

1. **新包名 `net.lyu323.unified`，不能覆盖安装旧版**：旧 App 的令牌 / authtoken /
   配置 / 隧道缓存不会自动迁移，请重新登录；可与两个旧 App 同时安装（包名不同）。
2. Cpolar 官方**没有公开 OAuth / refresh_token / 签到 / 积分接口**，合体版不伪造；
   `-u/-p`、`--strict-config` 是 frp 系内核特有参数，没有硬塞给 cpolar。
3. 内置内核全是第三方闭源二进制，**不随源码分发**。
4. 两套 `TrafficStats` 统计的是**同一个 UID**（同一个 App），显示的流量是合体包总量，
   可能与各自面板数字不同；面板状态读本机 `127.0.0.1:4040/api/tunnels`，不是服务端统计。
5. 权限仍是 7 项、无新增；不申请定位 / 通讯录 / 电话 / 存储 / 相机 / 短信等隐私权限。
6. **没有真机**：完成本地全量编译、v1/v2/v3 签名与静态校验，未做真机联网起隧道。

## 构建

```bash
export JH=/path/to/jdk17
export BT=/path/to/android-build-tools
export AJ=/path/to/android-35/android.jar
export UNIFIED_LIBS_DIR=/path/to/libs   # 含 lib/<abi>/libfrpc.so 与 libcpolar.so
export KS_PASS=... KEY_PASS=... KS_FILE=/path/to/unified.jks
bash build.sh
```

缺内核或密钥时脚本会明确报错 / 输出未签名调试包，不会硬编码任何凭据。


## 🔗 三仓库互链 · 5 个版本（同一轮发布）

| 分组 | APK | 大小 | 直链 |
| --- | --- | --- | --- |
| 统一 2 版 | `UnifiedLauncher-v4.3.7.apk` 主包 | 12 MB | https://github.com/lyu323/unified-launcher/releases/download/v4.3.7/UnifiedLauncher-v4.3.7.apk |
| 统一 2 版 | `UnifiedLauncher-v4.3.7-allabi.apk` | 30 MB | https://github.com/lyu323/unified-launcher/releases/download/v4.3.7/UnifiedLauncher-v4.3.7-allabi.apk |
| chm 2 版 | `ChmlFrpLauncher-v3.6.7-arm64.apk` | 13 MB | https://github.com/lyu323/chmlfrp-launcher/releases/download/v3.6.7/ChmlFrpLauncher-v3.6.7-arm64.apk |
| chm 2 版 | `ChmlFrpLauncher-v3.6.7-allarch.apk` | 41 MB | https://github.com/lyu323/chmlfrp-launcher/releases/download/v3.6.7/ChmlFrpLauncher-v3.6.7-allarch.apk |
| cpo 1 版 | `CpolarLauncher-v1.7.7.apk` | 34 MB | https://github.com/lyu323/cpolar-launcher/releases/download/v1.7.7/CpolarLauncher-v1.7.7.apk |

- 🏠 [统一隧道启动器 · v4.3.7（2 个 APK）](https://github.com/lyu323/unified-launcher)
- 📦 [ChmlFrp 启动器 · v3.6.7（2 个 APK）](https://github.com/lyu323/chmlfrp-launcher)
- 🌐 [Cpolar 启动器 · v1.7.7（1 个仓库）](https://github.com/lyu323/cpolar-launcher)
- 🗄 [归档 Release（历史 APK + 全部源码）](https://github.com/lyu323/unified-launcher/releases/tag/archive)

三个仓库同一轮同步发版，App 内也有「📦 全版本下载中心 / 相关版本」页可直接打开直链。
主包 / `-allabi` 的唯一区别是多带几份内核，代码、dex、功能、签名、权限完全相同。

## v4.3.7 · 布局修复（见上方 v4.3.0 实现说明）

真机截图反馈：v4.3.0 的 `LensView` 被当作 `MATCH_PARENT` 子 View 塞进
`WRAP_CONTENT` 的 DockFrame，把底栏撑成全屏 → 内容区被挤空、Tab 看似
置顶、水滴透镜按整屏高放大成巨柱。已改为挂在 **Activity decor 全屏
overlay**，透镜基准固定 58dp，坐标统一换算；外层容器保住 14dp 悬浮留白；
AppBar 按 `status_bar_height` 避开挖孔。5 个 APK 同步。


## v4.3.7 · 点按误触修复 + 深色面板 + 多语言终端

- 长按计时改到 `dispatchTouchEvent` 成对收发，**普通点击不再误弹参数面板**；
  透镜只在拖拽时冒出，点一下不再闪
- 参数面板 / ＋ 菜单从系统白底改深色玻璃底，薄荷描边 + 按钮染色
- 按钮单行省略防截断
- 新增 **💻 多语言终端**：10 种语言切换、`command -v` 探测、`/system/bin/sh -c`
  真跑（15s 超时）、示例 / 历史 / 复制输出、pip·npm·go get·pkg·cargo 装库命令、
  官方下载入口。不内置运行时、不代下载二进制、不提权，识别 ≠ 执行
- 5 个 APK 统一：v4.3.7 / v3.6.7 / v1.7.7


## v4.3.7 · 去掉长按弹窗 / 悬浮胶囊 / 能真跑的终端 / 多版本更新

- 底栏**不再长按弹参数面板**，只保留点击切页与拖拽吸附；面板从设置页/＋菜单进
- Dock 参照应用商店悬浮胶囊：28dp 圆角、渐变玻璃、双层描边、顶部高光、
  底部冷光、提亮选中胶囊、＋ 渐变阴影
- 终端修「黑字糊深底」；三种运行方式：探查本地（默认，含 QPython / Termux
  路径探测与可执行装库命令）、连接 Termux（可选）、自己下载 / 指定路径
- 检查更新列出本 App 全部 APK：版本 tag / 架构 / 大小 / ✅推荐 / 当前包型，
  统一与 chm 两版、cpo 单包
- 如实：纯 Java APK 不能内置 CPython 等工具链，不代下载、不提权，识别 ≠ 执行
- 5 个 APK：v4.3.7 / v3.6.7 / v1.7.7


## v4.3.7 · 终端真能跑 + 液态玻璃真放大

- **真内置真跑**：Shell（`/system/bin/sh`）、JavaScript（系统 WebView JS 引擎，不是 Node）
- **修 3 个真 bug**：`resolve()` 幂等化（不再出现 `"/sh" "/sh"` 嵌套引号语法错误）、
  运行时路径校验（目录不再报 `Is a directory` 而是给可解释提示）、输出区 260dp 最小高度
- **⬇ 代下载并运行**：真下载 zip/脚本 → 真解压 → `.sh`/`.js` 本 App 跑，`.py` 等
  写脚本 + 应用选择器交给 QPython / Termux
- **🔎 扫描本机**：扫公共存储已解压的运行时（对应图90 的 Python3.15 目录），如实说明 noexec
- **液态玻璃 Dock**：`PixelCopy` 抓 window 像素，水滴内真局部放大 + RGB 色散 + 内边缘暗角，
  软件层保证 `clipPath` 生效；长按弹窗仍然没有
- **如实**：纯 Java APK 不能内置 CPython / JVM / Go / Clang（几百 MB ELF + 标准库，
  Android 10 起私有目录 W^X 禁止执行），不伪造任何语言二进制
- 5 个 APK：v4.3.7 / v3.6.7 / v1.7.7


## v4.3.7 · 做减法

- **删终端**：5 份终端实现 + 所有菜单入口全部移除，不再有代下载 / 扫描运行时 / 装库 / JS 引擎
- **删水滴**：按住底栏不再冒出带彩边的大圈；连带删除抓屏放大、长按计时器、拖拽吸附、弹簧动画、参数面板、偏好读写
- **底栏保留**：悬浮玻璃胶囊（留白 / 圆角 / 半透明 / 描边 / 高光 / 选中浅灰小胶囊）＋ 中间＋仅点击
- **UI 简洁**：首页文案压短、工具页 10 项→6 项、＋菜单 5 项→3 项，去掉重复入口
- 版本：统一 **v4.3.7/19**、chm **v3.6.7/29**、cpo **v1.7.7/17**
- 如实：纯 Java APK 不能内置 CPython / JVM / Go / Clang（W^X + noexec），不伪造运行时


## v4.3.7 · 版本信息归位 + 四控制台架构统一

- **统一壳**：「工具 → 版本与关于」整组移到「关于」Tab，与原有项去重合并；工具页诊断 15→9 项
- **新架构**：四个控制台（内嵌 chm/cpo + 独立 chm/cpo）新增 `ConsoleFrame.java`，
  与统一 `UiFrame` 同构：AppBar 槽 + 4 页切 visibility 不重建 + 玻璃操作条 + 悬浮玻璃 Dock
- **玻璃主题统一**：Aurora 2 色板、`Ui.section()` 薄荷竖条、`Ui.card()` 深色玻璃、
  底栏同一份 `GlassDock`；去掉 bottomBar 双层背景
- **删臃肿**：cpo 三处 `v1.3.0 新增` 合并为一个「更新记录」、删「实现要点」分组；
  chm 联系作者写死版本改成读常量
- 业务功能 100% 保留；版本：统一 **v4.3.7/20**、chm **v3.6.7/30**、cpo **v1.7.7/18**


## v4.3.7 · 通知栏下载 / cpo 对齐 / 紧凑头部 / 文档详情页

- **通知栏下载**：进度、百分比、已下/总大小、实时网速、预计剩余；暂停 / 继续 / 取消三个按钮；
  完成直接拉起安装。关弹窗、退后台都不断（`DownloadNotify` 持有进程内唯一观察者）
- **cpo = chm**：4 份 `Ui.java` 合并成同一模板，组件逐字一致；如实说明 frp 服务端专属能力不伪造
- **头部重做**：固定 Aurora 深色玻璃（不再玫红）、16sp 单行标题、副标题与运行时长合一行，104→60dp
- **文档详情页**：8 段带目录，散落在 about 里的 ~250 行说明全部删除，设置页/关于页各留一个入口
- 版本：统一 **v4.3.7/21**、chm **v3.6.7/31**、cpo **v1.7.7/19**
