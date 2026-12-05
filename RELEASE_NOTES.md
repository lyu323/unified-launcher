# 统一隧道启动器 v4.0.2 · 修通知越界 + 自检三件套 + 历史归档

## 结论

用户日志里的 `ArrayIndexOutOfBoundsException: length=0; index=0/1` **已定位并修复**。
这一轮同时做了通知体检、冲突自检、设备兼容报告、版本历史归档，并把历史 APK 与
全版本源码统一挂到归档 Release。v4.0.1 用户**同包名可直接覆盖升级**。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.2
- 历史归档：https://github.com/lyu323/unified-launcher/releases/tag/archive
- 版本时间线：https://github.com/lyu323/unified-launcher/blob/main/HISTORY.md

## 崩溃根因

`Traffic.history()` 的契约是 `{上行序列, 下行序列}`：外层长度恒为 2，
内层长度 = 已采样点数（`begin()` / `reset()` 后为 0）。
v4.0.1 的 `CpolarService.buildNotificationInner()` 却把它当成时间序列
`[[up,down], ...]`，写成 `hist[hist.length - 1][0/1]` 即 `hist[1][0/1]`；
空序列时 `hist[1]` 是 `double[0]`，下标必然越界。
而 `Traffic.history().length > 0` 恒为 true（外层恒 2），原三元判断完全没有保护。
`chm/MainActivity.java` 用的是正确姿势 `sparkline.set(hist[0], hist[1])`，所以只有 Cpolar 侧触发。

异常被 v4.0.1 的通知兜底捕获（`CAUGHT`，未闪退），但通知降级成极简样式，
且守护循环每轮刷新都写一条完整栈，几分钟就能刷满 `crash.log`。

**修复**：新增 `Traffic.latest()` / `peaks()`（长度恒 2、永不越界）；
通知正文抽成纯静态 `composeBig()`，通知与自检共用同一份逻辑；
`CrashLog` 60 秒同签名去重并记重复次数；
`netType()` 改 `static(Context)`；顺手修正「峰值」原先取最后一个采样的错误口径、
`grandTotal()` 重复调用、一次构建里 `history()` 被调 4 次。

## 新增功能

| 功能 | 说明 |
| --- | --- |
| 🧪 通知体检 | 穷举 10 种字段掩码 × 4 种折叠行 × 3 档密度 × 2 种运行状态 × 3 种地址数量，另加 8 组 chm 数据源契约校验；复用真实 `composeBig()`，任何组合抛异常都出报告。不发通知、不联网 |
| 🧩 冲突自检 | 核对 sp / 通知 ID / 渠道 / authority / action / 日志文件，运行时实测键串台、日志实体、双服务并存 |
| 📱 设备兼容报告 | 读真实 ELF 头判定两个内核架构是否匹配当前 ABI，检查 32 位兼容层，逐引擎给结论；列出 SDK 26/31/33/34 各档限制 |
| 🕘 版本历史 | 19 个版本时间线，点条目看要点，一键进归档 Release 或 `HISTORY.md` |
| 💾 脱敏配置摘要 | 只读导出登录态 / 隧道数 / 主题 / 守护开关，不含令牌、域名、日志 |
| 细节 | 按钮 300ms 防连点、低端机自动跳过 3D、崩溃红条显示同类合并次数、环境卡加 ELF 匹配与系统限制 |

两套原控制台（chm 37 类 / cpo 40 类）**依旧一行未删**，21 套主题、液态玻璃、
通知栏 15 字段、守护重连、签到中心 / 每日提醒、模板、诊断卡等全部照常可用。

## 冲突 / 屎山代码排查结论

逐项核对**未发现实质冲突**：`chmlfrp` / `cpolar` / `unified` 三份 sp 物理隔离；
通知 ID `1/2/3` 与 `11/12` 无交集；渠道 `frp*` / `cpolar*` 无交集；
两个 Provider authority 不同；广播 action 前缀不同；日志已拆成三个文件。
同名类（Traffic / Units / Theme / Ui / NotifyFields / ApkDownloader 等）位于不同包，
各自持有独立静态状态，合法且不共享单例。

清掉的屎山：一次通知构建里 `history()` 重复调用 4 次、`grandTotal()` 重复 2 次、
错误的峰值口径、通知与自检逻辑分裂。补上的防御：ZIP 头必须读满 2 字节、
`CpolarUrls` 空数组、`CpolarConfig` null 字段、chm ZIP 判断。

## 历史归档

归档 Release（`archive`，**prerelease**）挂 16 个历史 APK + 15 个历史源码 zip +
当前版资产；设 prerelease 是为了让 `releases/latest` 仍返回正式版 v4.0.2，
App 内检查更新不会被历史包干扰。仓库新增 `HISTORY.md` 记录三个仓库 19 个版本。

早期源码包归档前脱敏：硬编码签名密码改 `${KS_PASS}`、剔除混入的 `libcpolar.so`；
逐包扫描令牌 / 密码 / 私钥 / 二进制 **0 命中**。第三方内核二进制与签名密钥不随源码分发。
KernelSU fork 与内核移植包属另一 GPL 项目，不混入本归档。

## 「适配所有手机」的如实边界

一个 APK 不能承诺适配所有手机：`libcpolar.so` 只有 **ELF32 / ARM** 官方客户端，
被复制进 3 个 ABI 目录，因此 x86_64 设备与不再提供 32 位兼容层的纯 64 位 ROM
无法执行，正解是「导入自定义内核」。`libfrpc.so` 三个 ABI 目录架构都正确。
v4.0.2 用设备兼容报告把这件事摆到明面，不做假承诺。

## 校验与边界

- javac 全量编译 → d8 → aapt2 → zipalign → **v1/v2/v3 签名全过**
- 权限仍 **7 项无新增**；`foregroundServiceType="specialUse"` 两个 Service 都声明
- 源码 zip 与仓库逐文件一致；仓库 / 归档包令牌、密钥、二进制 0 命中
- **没有真机**：完成本地编译、签名、静态断言与离线校验，未做真机联网起隧道
- APK 约 90 MB；两套 `TrafficStats` 统计同一 UID，显示合体包总流量
- Cpolar 官方没有公开 OAuth / refresh_token / 签到 / 积分接口，不伪造
