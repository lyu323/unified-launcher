# 第三方组件与开源边界

本项目（统一隧道启动器）自身源码与下列组件**相互独立**。App 内 `lib/<abi>/*.so`
仅是各上游官方 Release 中**未修改的客户端可执行文件**，由 Release 工作流从上游
官方下载后注入并改名放进 APK；本项目不复制上游源码、不静态链接、不修改许可、
不使用上游商标作为本项目标识。

## 一、随 APK 分发的官方客户端二进制

| 引擎 | 上游仓库 | 许可 | 官方资产 |
|---|---|---|---|
| rathole | `rathole-org/rathole` | Apache-2.0 | `rathole-*-unknown-linux-*.zip` |
| chisel | `jpillora/chisel` | MIT | `chisel_*_linux_*.gz` |
| bore | `ekzhang/bore` | MIT | `bore-v*-*-unknown-linux-*.tar.gz` |
| gost | `ginuerzh/gost` | MIT | `gost_*_linux_*.tar.gz` |
| zrok | `openziti/zrok` | Apache-2.0 | `zrok_*_linux_*.tar.gz` |
| burrow | `CharlesNg35/burrow` | MIT | `burrow-*-linux-*.tar.gz` |
| fatedier frp | `fatedier/frp` | Apache-2.0 | `frp_*_*.tar.gz`（SELF 引擎） |
| cloudflared | `cloudflare/cloudflared` | Apache-2.0 | `cloudflared-linux-*`（CFD 引擎） |
| OpenFrp frpc | OpenFrp 官方 software feed | 以上游公告为准 | `frpc_android_arm64.tar.gz` |

每家的许可全文、源码获取地址与版本，见其仓库 `LICENSE` 与 Release 页。
本仓库不托管这些二进制的源码，也不提供修改版；需要源码请到上表仓库获取。

## 二、只登记参考、不随 APK 分发

| 组件 | 许可 | 原因 |
|---|---|---|
| `ehang-io/nps`（npc） | GPL-3.0 | 避免把 GPL 的源码提供义务带进本 APK 交付包；仅在「未收拢清单」里登记官方仓库与面板参数 |
| `fosrl/pangolin` | 自定义许可（GitHub 标 NOASSERTION） | 许可需自行确认，不注入、不静态链接 |
| `fosrl/newt` | AGPL-3.0 | 强著佐权，客户端不注入，仅作自备服务端方案登记 |
| `Kyant0/AndroidLiquidGlass`（backdrop） | Apache-2.0 | Compose Multiplatform + AGSL `RuntimeShader`，需高版本 API 与 Compose 运行时；本项目是纯 Java View（minSdk 23），**不引入其源码、二进制、shader 或依赖**，只在 `ui/LiquidGlass.java` 借鉴容器色 / 模糊与透镜尺寸 / 弹簧刚度 / 高光与色散随按压进度渐显的层级规范，用零分配自绘实现同等观感 |
| `luckjiawei/frpc-desktop` | MIT | 桌面 Tauri GUI，Android 不能内置；只借鉴可视化配置与多版本管理交互 |
| `koho/frpmgr` | Apache-2.0 | Windows 桌面 GUI，同上，只借鉴自启与配置管理交互 |
| 各家 server 端 / `frps` | 同上表 | 本 App 只跑客户端，服务端由用户部署 |
| Cpolar / natapp / 花生壳 / 神卓 | 闭源 | 无可嵌入内核，Android 无 root 无法合规内置 |
| Tailscale / ZeroTier / EasyTier | 各异 | Mesh 组网，与「把本地端口发布成公网」不是一类目标 |

## 三、使用约定

1. 自托管引擎均为**客户端 + 自备服务端**：App 只负责生成参数 / 配置文本、启动
   官方客户端进程、记录内核输出；服务端不在包内，也不由本项目托管。
2. 启动前做同类互斥（一次只留一个自托管内核），避免多进程抢同一本地端口被
   服务端互踢；凭据只存本机 `EngineStore`，不写进日志与 argv 记录。
3. 内核是否注入成功，以设置页「内核矩阵」逐格显示为准；未注入的格子给出
   官方资产名或「上游未发布该 ABI」，不假装有。
4. 各引擎的商标、名称仅用于指代其自身，与本项目无隶属或背书关系。
