# v4.0.1 自检清单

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
