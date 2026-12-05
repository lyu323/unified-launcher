# 统一隧道启动器 v4.0.1 · 修复启动闪退 + UI 优化

## 结论

**「启动隧道就闪退」已定位并修复**，同时重做了统一壳 UI、加了崩溃日志与启动预检。
源码同步到同一个新仓库，Release 已发布。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.1
- APK：https://github.com/lyu323/unified-launcher/releases/download/v4.0.1/UnifiedLauncher-v4.0.1.apk
- 源码：https://github.com/lyu323/unified-launcher/releases/download/v4.0.1/UnifiedLauncher-v4.0.1-source.zip

## 闪退根因

`CpolarService.buildNotification()` 里调用 `CpolarApi.panelSummary(this)`，
后者**同步** `HttpURLConnection GET 127.0.0.1:4040`；而 `buildNotification()`
在 `Service.onCreate() → startForeground()` 的**主线程**被调用，通知字段默认全开
（含「面板」）→ `NetworkOnMainThreadException` → 进程被杀。
这是 v4.0.0 合体时把 v1.4.0 的 CpolarService 原样搬进来带入的缺陷。

**同类闪退点也一并修掉**：`CpolarApi.fetchLocal()` / `test()` 原先在 Cpolar 控制台的
一键自检 / 面板状态 / 启动预检 / 登录校验里被主线程直接调用，同样会触发
`NetworkOnMainThreadException`；现在主线程一律只读缓存。

**修复**：面板摘要改由轮询子线程写 `panelCache`，通知只读缓存；
两个 Service 的通知构建与 `startForeground` 全部兜底降级为极简通知；
Android 12+ 后台 `startForegroundService` 的所有入口（网络恢复 / 开机 / 磁贴 /
通知动作 / 设置页刷新）加 try/catch；`chm ACTION_REFRESH` 不再在后台构建完整通知。

## 新增能力

| 能力 | 说明 |
| --- | --- |
| CrashLog | 异常写 `crash.log`（版本/设备/ABI/栈，自动脱敏），交回系统默认处理，下次启动红条可查看/复制/清空 |
| EnginePrecheck | 启动前读真实 ELF 头，检查内核存在性、32/64 位与架构、令牌、通知权限、电池白名单、前台服务限制；给原因而不是黑屏 |
| 日志隔离 | `runtime_chm.log` / `runtime_cpo.log` / `crash.log` 互不覆盖；旧 `runtime.log` 首次启动自动归档 |
| 日志中心 | 合并两个引擎日志 + 崩溃日志，脱敏、可复制、可清空 |
| 安全模式 | 一键关 3D / 关通知面板字段 / 守护上限归零 / 通知紧凑 / 关 3 秒刷新，可恢复默认；不动内核与令牌 |
| 全部启动 / 停止 | 壳上一键控制两个引擎，各自预检 |
| 全新 UI | 玻璃卡片、引擎色条、呼吸状态灯、版本 chip、崩溃条、本机环境卡、自绘深色弹窗 |
| 3D 启动页 | 点一下即可跳过，2.3s → 1.8s |

两套原控制台（chm 37 类 / cpo 40 类）**依旧一行未删**，21 套主题、液态玻璃、
通知栏 15 字段、守护重连、预检、自检、签到中心 / 每日提醒、模板、诊断卡等全部照常可用。

## 如实边界

1. 新包名 `net.lyu323.unified`，**不能覆盖安装旧版**，可与两个旧 App 并存；
   旧令牌 / 配置不会自动迁移。v4.0.0 → v4.0.1 是同包名，**可以覆盖升级**。
2. Cpolar 官方没有公开 OAuth / refresh_token / 签到 / 积分接口，合体版不伪造。
3. 6 个内核全是真 ELF；`libcpolar.so` 是 **ELF32 ARM**，纯 64 位 ROM / x86 设备可能
   无法执行，请用「导入自定义内核」替换。第三方二进制与签名密钥不随源码分发。
4. APK 约 90 MB；两套 `TrafficStats` 统计同一个 UID，显示的是合体包总流量。
5. 权限仍是 7 项、无新增；crash.log 只存本机、已脱敏、可清空、不上传。
6. **没有真机**：完成本地全量编译、v1/v2/v3 签名、静态校验与离线断言，未做真机联网起隧道。
