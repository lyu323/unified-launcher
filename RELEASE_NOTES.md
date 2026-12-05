# 统一隧道启动器 v4.0.0 · 交付说明

## 结论

把 **ChmlFrp v3.3.0（arm64 + 全架构两个版本）** 和 **Cpolar v1.4.0**
合并成**一个 APK**，源码开源到**新仓库**，并发布 Release。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.0
- APK：https://github.com/lyu323/unified-launcher/releases/download/v4.0.0/UnifiedLauncher-v4.0.0.apk
- 源码：https://github.com/lyu323/unified-launcher/releases/download/v4.0.0/UnifiedLauncher-v4.0.0-source.zip

## 安装

**新包名 `net.lyu323.unified`，不能覆盖安装旧版**，是全新应用。
可与两个旧 App 同时安装（包名不同、互不冲突）。
旧 App 的令牌 / authtoken / 配置 / 隧道缓存**不会自动迁移**，请在对应控制台重新登录。

## 一个包里有什么

- 两套完整控制台 UI **一行未删**：`net.lyu323.unified.chm.*`（37 类）+ `net.lyu323.unified.cpo.*`（40 类），
  统一壳 `UnifiedActivity` 作为唯一 LAUNCHER 切换。进哪个就是原来那个 App 的全部功能与界面。
- ChmlFrp 两个架构版本的内核合进一个包：`arm64-v8a`（魔改 0.51.2 / INI）、
  `armeabi-v7a` 与 `x86_64`（frp 0.61.1 / TOML），`Kernel` 按真实 ABI 自动判定格式。
- Cpolar 的 `libcpolar.so` 在**每个 ABI 目录各放一份**（否则 64 位机只解压 arm64 目录会找不到）。
- 统一壳新增：双引擎状态总览、可关闭的 3D 双线框启动特效、统一检查更新 + App 内本地下载、
  一次同意覆盖两个引擎的免责声明、三个仓库入口、脱敏运行诊断。
- 两个引擎可**同时运行**：服务、通知渠道、通知 ID（1/2/3 与 11/12）、
  SharedPreferences（`chmlfrp` / `cpolar`）、配置与令牌全部隔离。

## 功能不是二选一，是相加

21 套主题（各自独立）、液态玻璃弹窗、通知栏 15 字段 / 三档密度 / 5 组动作 / 3 秒速度刷新、
守护自动重连（代次 + 8 秒去抖 + 可配上限 + 不可重连错误判定）、启动预检、一键自检与适配度、
四层架构说明、多账号本机档案、签到中心（ChmlFrp）/ 每日提醒与本地打卡（Cpolar）、
节点连通测试与延迟评级、配置模板 / 自检 / 导出、隧道 JSON 诊断卡与多选启动、
面板状态、日志脱敏与搜索、隐藏后台、快捷磁贴、开机自启、QQ 加好友直达、
3D 启动特效（各自可关）、检查更新 / 本地下载 / 更新日志 —— 全部保留。

## 如实边界

1. Cpolar 官方**没有公开 OAuth / refresh_token / 签到 / 积分接口**，合体版不伪造；
   `-u/-p`、`--strict-config` 是 frp 系内核特有参数，没硬塞给 cpolar。
2. 内置内核全是**第三方闭源二进制，不随源码分发**；Cpolar 是 32 位 ARM ELF，
   纯 64 位 ROM / x86 设备可能需要导入自定义内核。
3. 两套 `TrafficStats` 统计同一个 UID，显示的是合体包总流量，可能与各自面板不同。
4. 权限仍是 7 项、无新增，不申请任何隐私权限。
5. **没有真机**：完成本地全量编译、v1/v2/v3 签名、静态校验与离线断言，未做真机联网起隧道。


## 内核 ELF 头实测（6 个文件）

- `lib/arm64-v8a/libfrpc.so` → ELF64；`lib/armeabi-v7a/libfrpc.so` → ELF32；
  `lib/x86_64/libfrpc.so` → ELF64
- **三个 ABI 目录里的 `libcpolar.so` 全是 ELF32 (ARM)**：Cpolar 官方只有 2022 年
  32 位 ARM 客户端。多 ABI APK 在每个目录都放一份，保证 64 位设备也能解压出实体文件；
  但它仍是 32 位程序，**纯 64 位 ROM / x86 设备可能无法执行**，请用「导入自定义内核」替换。
  这与原 Cpolar 单 APK 的限制一致，不是合体引入的问题。
- 6 个文件全部是真 ELF（`7f 45 4c 46`），不是占位壳。

## 合规与隐私

- 仓库只收录自写 Java 源码与资源（MIT），不含内核二进制、签名密钥、令牌、
  authtoken、私有域名、设备标识或个人信息。
- 检查更新 / 连通测试 / 面板状态 / 本地下载的口径都写进免责声明与域名清单。
