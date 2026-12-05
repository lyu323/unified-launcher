# 版本历史与归档

本页把 **ChmlFrp 启动器 → Cpolar 启动器 → 统一隧道启动器** 三个开源仓库的全部迭代
整理成一条线。历史 APK 与各版本源码 zip 统一挂在归档 Release：

**⬇ https://github.com/lyu323/unified-launcher/releases/tag/archive**

归档 Release 标记为 **prerelease**，因此 `releases/latest` 始终返回当前正式版
（v4.0.2），App 内「检查更新」不会被历史包干扰。

## 三个仓库

| 项目 | 仓库 | 许可 | 状态 |
| --- | --- | --- | --- |
| 统一隧道启动器 | https://github.com/lyu323/unified-launcher | MIT | 当前主线 v4.0.2 |
| ChmlFrp 启动器 | https://github.com/lyu323/chmlfrp-launcher | MIT | 独立线停在 v3.3.0 |
| Cpolar 启动器 | https://github.com/lyu323/cpolar-launcher | MIT | 独立线停在 v1.4.0 |

## 迭代时间线

| 版本 | 时间 | 主要变化 |
| --- | --- | --- |
| ChmlFrp 初版 | 2026-11-22 | 真编译 APK；OAuth2+PKCE、`/tunnel_config`、前台服务、实时日志 |
| ChmlFrp v2.0 | 2026-11-22 | 修 `error=13`；四页导航、状态卡、配置自检、节点连通 |
| ChmlFrp v2.1 | 2026-11-22 | 修 `--strict-config`；内核徽章、守护代次、启动预检 |
| ChmlFrp v2.2 | 2026-11-22 | 隧道与流量卡、B→KB→MB→GB 换算、60 秒曲线 |
| ChmlFrp v2.3~v2.6 | 2026-11-23 | 主题/液态玻璃、通知栏 15 字段、权限引导、四层玻璃弹窗 |
| ChmlFrp v2.7 | 2026-11-23 | 第 21 套 OriginOS 玻璃、通知栏可运行、四层架构说明 |
| ChmlFrp v2.8 | 2026-11-23 | 多隧道、其他登录方式、免责声明、隐藏后台 |
| ChmlFrp v2.9 | 2026-11-23 | 隧道解析兼容、设备实时信息、联系作者 QQ 链接 |
| ChmlFrp v3.0 | 2026-11-23 | 修 QQ 跳浏览器、修守护自杀循环、一键自检 |
| ChmlFrp v3.0.1 | 2026-11-23 | QQ 直达加好友页、删除自动复制 |
| ChmlFrp v3.1.0 | 2026-11-24 | 接 GitHub 检查更新、两仓库互链 |
| ChmlFrp v3.2.0 | 2026-11-24 | 包名 `net.lyu323.chmlfrp`、更新缓存、内联 MIT |
| ChmlFrp v3.3.0 | 2026-11-24 | App 内本地下载、启动自动检查、3D 启动特效 |
| Cpolar v1.0 | 2026-11-23 | 从零构建；`cpolar.yml` 多隧道、4040 地址抓取、导入自定义内核 |
| Cpolar v1.1.0 | 2026-11-24 | 接 GitHub 检查更新 |
| Cpolar v1.2.0 | 2026-11-24 | 包名 `net.lyu323.cpolar`、修 QQ 跳浏览器 |
| Cpolar v1.3.0 | 2026-11-24 | 本地下载、自动检查、3D 启动特效 |
| Cpolar v1.4.0 | 2026-12-05 | 补齐守护重连 / 通知 15 字段 / 预检 / 多账号等 chm 特性 |
| 统一隧道 v4.0.0 | 2026-12-05 | 两引擎合体成一个 APK；6 个内核 so；双控制台原样保留 |
| 统一隧道 v4.0.1 | 2026-12-06 | 修启动闪退（主线程网络）；CrashLog、预检、日志隔离、全新壳 |
| 统一隧道 v4.0.2 | 2026-12-06 | 修通知正文越界；通知体检 / 冲突自检 / 兼容报告 / 历史归档 |
| 统一隧道 v4.0.3 | 2026-12-06 | 全新自适应图标；令牌机制说明；Cpolar 浏览器登录辅助 / 内核体检；连接测试与通知栏延迟字段；修弹窗与头部 UI |
| **统一隧道 v4.0.4** | **2026-12-06** | **APK 95MB→31MB；修连接测试线程崩溃；统一 3D 启动与切换动画；图标重设计（极光光弧+玻璃菱形）；玻璃弹窗防透字；健康分/延迟波形/配置快照** |

## 归档里有什么

**APK（16 个历史包 + 当前版）**：ChmlFrp 初版～v3.3.0 的 arm64 / 全架构、
Cpolar v1.0～v1.4.0、统一隧道 v4.0.0～v4.0.2。

**源码 zip（15 个历史包 + 当前版）**：每个可考版本的完整源码。
早期几个包在归档前做过脱敏与清理：

- 构建脚本里硬编码的签名密码改成 `${KS_PASS}` 环境变量；
- 早期 `Cpolar启动器-源码.zip` 里混入的 `libcpolar.so` 已剔除；
- 所有源码包均不含 `.apk` / `.so` / `.jks` / `.dex` / `.class` / `.png`；
- 归档前逐包扫描：GitHub 令牌、签名密码、私钥 0 命中。

第三方内核二进制（ChmlFrp 魔改 frpc、fatedier frp、Cpolar 官方客户端）是各自作者的
闭源产物，**不随源码分发**；它们只存在于已编译的 APK 里。签名密钥同样不入库。

## 关于「适配所有手机」（如实说明）

一个 APK 无法承诺适配所有手机，原因不在代码而在二进制：

| ABI 目录 | `libfrpc.so` | `libcpolar.so` |
| --- | --- | --- |
| `arm64-v8a` | ELF64 / AArch64 ✓ | ELF32 / ARM（需系统 32 位兼容层） |
| `armeabi-v7a` | ELF32 / ARM ✓ | ELF32 / ARM ✓ |
| `x86_64` | ELF64 / x86_64 ✓ | ELF32 / ARM ✗ 无法执行 |

v4.0.2 新增「设备兼容报告」，会读真实 ELF 头、检查 `SUPPORTED_32_BIT_ABIS`，
逐引擎给出「可执行 / 需导入自定义内核」的客观结论。x86 设备与纯 64 位 ROM
上 Cpolar 引擎需要用户自行导入对应架构的官方内核；这不是 App 能绕过的限制。

其余兼容性已按系统版本分级处理：minSdk 23（Android 6.0+）、SDK 26+ 通知渠道、
SDK 31+ 后台启动前台服务兜底、SDK 33+ `POST_NOTIFICATIONS`、SDK 34+
`foregroundServiceType="specialUse"`（已在 Manifest 声明并授权）。

## 不在此归档的内容

KernelSU fork、4.9 / 4.19 内核移植包属于**另一个独立项目**（GPL 双许可），
有各自的仓库与 Release，不放进本启动器归档，避免许可与用途混淆。

## 边界

1. 历史 APK 均为当时构建的原样编译产物，**未做真机联网验证**。
2. v3.2.0 / v1.2.0 起改过包名，比它们更旧的版本与新版不共用数据目录。
3. 归档 Release 是 prerelease，正式版永远看 `releases/latest`。
4. 所有源码包为 MIT；第三方内核二进制权利归各自原作者。
