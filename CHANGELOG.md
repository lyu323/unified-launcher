# 更新日志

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

