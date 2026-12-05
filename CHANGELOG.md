# 更新日志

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
| 其它 | 签到中心、节点连通评级、面板近七日流量、多隧道多选、架构说明、适配度、配置模板、启动预检、一键自检、隐藏后台、21 套主题、液态玻璃、3D 特效、QQ 直达 | 每日提醒（本地打卡）、隧道 JSON 诊断卡、面板状态、配置模板、启动预检、一键自检、架构说明、适配度、节点连通、21 套主题、液态玻璃、3D 特效、QQ 直达 |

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
