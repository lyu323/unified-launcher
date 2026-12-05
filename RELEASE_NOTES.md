# 统一隧道启动器 v4.0.3 · 全新图标 + 令牌机制 + Cpolar 优化 + 连接测试

## 结论

两轮需求全部落地：**换了新图标并做了完整兼容性处理**、**把令牌为什么会过期讲清楚**、
**修了图 3 弹窗与图 4 头部 UI**、**补了 Cpolar 浏览器登录辅助与内核体检**、
**加了连接测试 / 延迟并在通知栏常驻显示**、**同步了 GitHub 仓库与归档 Release**。

v4.0.2 用户**同包名可直接覆盖升级**，令牌 / 配置 / 主题全部保留。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.3
- 历史归档：https://github.com/lyu323/unified-launcher/releases/tag/archive
- 任务清单：https://github.com/lyu323/unified-launcher/blob/main/TASKS.md
- FAQ：https://github.com/lyu323/unified-launcher/blob/main/FAQ.md

## ① 换图标，以及兼容性怎么保证

`make_icon.py` 重写：深空蓝渐变底 + 两条交错发光隧道光环（青→蓝）+ 中心双层菱形节点
+ 轨道光点 + 淡网格，768px 超采样后 LANCZOS 缩到 5 个密度。

四层兼容（详见 `ICON_COMPATIBILITY.md`）：

| 层 | 处理 |
| --- | --- |
| 密度 | `mipmap-mdpi/hdpi/xhdpi/xxhdpi/xxxhdpi` 各 48/72/96/144/192 px，每档 4 张 PNG |
| 形状 | 圆角方 `ic_launcher.png` + 圆形 `ic_launcher_round.png`，Manifest 加 `android:roundIcon` |
| 自适应 | `mipmap-anydpi-v26` 两个 XML；前景只画图形、透明底、缩到 66% 安全区；背景独立纯渐变 |
| 回退 | SDK 23–25 走静态 PNG；历史路径 `res/mipmap/ic_launcher.png` 保留 |

包名、签名密钥不变，versionCode 3→4，可直接覆盖安装。
`aapt2 compile/link` 全过，`aapt dump badging` 可解析 icon / roundIcon，
`apksigner verify` v1/v2/v3 全过。

## ② 令牌为什么会过期

新增 `chm/TokenCare`，App 内「🔐 令牌为什么会过期」讲透五件事：

1. `access_token` 由 ChmlFrp 授权服务器签发，`expires_in` 是服务端给的，App 无权延长；
2. 短有效期是 OAuth2 的安全设计（bearer 凭证泄露窗口要小，无状态 JWT 到期前难吊销）；
3. 「半永久登录」其实是 `refresh_token` 静默续期，本 App 一直在做，不是令牌永生；
4. 改密码 / 别处退出 / 服务端轮换 / 风控 / refresh_token 到期都会让续期失败（`invalid_grant`）；
5. 「令牌过期但隧道还跑」是因为启动隧道用本机配置，拉取配置走 v2 API，两条路径不同。

同时把「令牌过期 · 隧道不受影响」的 toast 改成**状态变化才提示一次**，
状态页补上剩余时间、续期凭证、面板校验时间。

## ③ 图 3 / 图 4 的 UI 修复

**图 3 版本历史弹窗**：子弹窗叠在列表上导致两层遮罩发黑 → 打开子项前先 `dismiss()`；
「打开归档 Release」被三等分挤成两行 → 标签缩短 + `addButton` 统一 11sp/两行/48dp；
19 个版本全做成按钮滚不到底 → 改为「最近 6 条 + 查看全部 20 条 + 归档 + HISTORY.md」；
另加 `addWideButton()` 供长标签整行使用。

**图 4 cpo 头部**：标题 22sp 未限制单行，被挤成「Cpolar 启动 / 器」→ 19sp +
`setSingleLine(true)` + `ellipsize(END)`；标题顶到状态栏 → 两个控制台 `header()`
顶部 padding 改为 `status_bar_height + 14/16dp`，渐变仍延伸、文字落安全区。
写死的 v3.3.0 / v1.3.0 统一为 `BuildInfo.VERSION` 单一来源。

## ④ Cpolar 为什么没有 OAuth 登录 / 控制台差异

新增 `cpo/BrowserLogin`，如实说明：官方没有开放第三方移动端 OAuth 授权页与回调 scheme，
认证是「官网登录 → 验证页复制 authtoken → 粘贴到 cpolar.yml」。App 不伪造授权端点，
不代管账号密码。补的是官方流程：

- 「🌐 打开官网登录 / 验证页」一键拉起浏览器
- 回来时 `onResume` 自动识别剪贴板（兼容整行 `cpolar authtoken xxxx`），弹一键导入
- 「❓ 为何没有 OAuth」把差异讲清楚

控制台差异分两类，写进 `FAQ.md`：**已补齐**（连接测试 / 内核体检 / 看运行日志 /
打开公网地址 / 预检 / 自检 / 所有隧道 / 多账号 / 每日提醒 / 通知字段 / 守护 / 主题 /
玻璃弹窗 / 隐藏后台）；**事实差异不伪造**（OAuth 登录、签到积分、多节点自选、
`-u/-p` 参数、v2 API 拉配置、服务端在线状态）。

## ⑤ Cpolar 内核问题的表现与优化

新增 `KernelInspector`：读真实 ELF class / machine，结合 `SUPPORTED_ABIS` 与
`SUPPORTED_32_BIT_ABIS` 给可执行判定。

内置的是 2022 年官方 Linux ARM 客户端（ELF32 / 静态 Go / 约 16 MB），
被复制进 3 个 ABI 目录只保证能解压到文件，不等于能执行：
纯 64 位 ROM、x86 设备会 `Exec format error` / 进程立刻退出 / 守护反复重连；
旧版还可能与当前服务端 TLS/协议不兼容；导入错架构旧版也不校验。

优化 = 导入官方 ARMv8 64bit 客户端 + 导入后自动校验架构 + 「⬇ 官方下载页」入口
+ 免责声明改为准确描述。App 不内置未经核验的第三方二进制、不代下载、不代登录。
**一个 APK 不能承诺适配所有手机**，这件事在设备兼容报告里也如实写明。

## ⑥ 连接测试 / 延迟 / 通知栏

`NetProbe` 做 4 次 TCP 握手（min/avg/max/抖动/评级），`LatencyWorker` 20 秒一次后台定时、
daemon 线程、只写 sp 缓存。通知字段 15→**16 项「连接延迟 · 评级」**：

- 两个引擎通知展开区与紧凑档都新增「延迟」行
- `NotifyFields.read()` 兼容旧版 15 位全量掩码，升级自动补第 16 位
- 通知构建只读缓存，主线程零网络
- 统一壳「📶 连接测试」一次测两个目标并刷新两侧通知；`SelfTest` 增加「峰值+延迟」组合

如实说明：普通 App 无 root 不能发原始 ICMP，这里测的是 TCP connect 往返，
**不是 ICMP PING**；延迟不代表服务端一定接受隧道。

## ⑦ 校验与边界

- javac **649 classes** → d8 → aapt2 → zipalign → **v1/v2/v3 签名全过**
- `aapt badging`：`net.lyu323.unified` · **v4.0.3 / versionCode 4** · minSdk 23 / targetSdk 35
- 图标资源 22 个（5 密度 ×4 PNG + 2 adaptive XML），`aapt2` 编译链接全过
- 静态断言全过；仓库 / 源码包 / 归档包令牌、密钥、二进制 0 命中
- 权限仍 **7 项无新增**；`foregroundServiceType="specialUse"` 两个 Service 都声明
- **没有真机**：完成本地编译、签名、静态断言，未做真机联网起隧道
- Cpolar 官方没有公开 OAuth / refresh_token / 签到 / 积分接口，不伪造

