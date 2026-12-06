# 统一隧道启动器 v4.0.8 · 创意功能（本地建站 / 一键部署）+ UI 优化 + 三仓库互链

## 结论

第六轮 3 条全部落地：加了一套**零依赖、真的能跑**的本地建站 / 轻量后端 / 一键部署；
三个仓库的 UI 各做三处优化；三个仓库同一轮发版，并把 **统一 2 版 + chm 2 版 + cpo 1 版
共 5 个 APK** 与 3 个仓库全部互链。

同包名可直接覆盖升级，令牌 / 配置 / 主题全部保留。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.8
- 新手指南：https://github.com/lyu323/unified-launcher/blob/main/CODE_GUIDE.md
- 归档 Release：https://github.com/lyu323/unified-launcher/releases/tag/archive

## ① 加其他功能和创意：能跑的做了，跑不了的如实说

| 新功能 | 实现 |
| --- | --- |
| **🌐 MiniWeb 本地网站服务器** | 纯 Java `ServerSocket` 写的 HTTP/1.1 服务，零第三方依赖、零 Root。静态文件 / MIME / 目录索引 / `index.html` / canonical 路径防穿越 |
| **🧩 轻量后端 `/api/run`** | 把一段 sh 脚本当接口跑，stdout 包成 JSON 返回；另有 `/api/health`、`/api/info` |
| **💻 代码速跑** | App 内粘贴脚本 → 子线程 `ProcessBuilder("/system/bin/sh","-c",...)` → 看输出；4 个只读模板 |
| **✏️ 站点编辑器** | 直接改 `index.html` / `style.css` / `api.sh`，保存即生效，无需重启 |
| **🚀 一键部署网站** | 起本地端口 → 本机/局域网预览 → 生成 `frpc.ini` / `cpolar.yml` 片段 → 复制进控制台启动隧道 → 拿公网地址。内置示例站点，点「启动」就能看 |
| **🌐 状态与访问日志** | 运行时长 / 请求数 / 流量 / 错误数 / 最近 120 条访问日志 |

**明确跑不了**：Node.js / Python / PHP / Docker / MySQL / Redis —— 需要额外可执行二进制，
本 App 不内置、不下载、不提权。**公网访问靠你自己的 ChmlFrp / Cpolar 隧道，
本 App 不提供任何服务器、节点或域名**；MiniWeb 是进程内普通线程、不是前台服务，
不承诺 7×24 保活。App 内「ℹ️ 能做什么 / 不能做什么」页写得更细。

安全：默认只绑 `127.0.0.1`；`/api/run` 默认关闭、需一次性 token、8 秒超时、
32 KB 输出上限；开局域网时脚本接口强制禁用。

## ② 优化 UI 三个仓库

| 仓库 | 三处优化 |
| --- | --- |
| **统一壳** | ① 分区色条 + 渐变 `gradientCard` + 首屏 hero 卡，创意功能独立分组；② `Sheet` 副标题圆角徽章 + 主按钮加粗分级；③ 引擎卡片顶部渐变高光条 |
| **chmlfrp-launcher** | ① `Ui.heroCard()` 渐变卡；② `Ui.chip()` 版本徽章；③ `Ui.sectionBar()` 带色条分区标题 + 设置页 hero 布局 |
| **cpolar-launcher** | 同 chm 三组件，设置页视觉一致 |

（v4.0.7 修的弹窗裁切 / 按钮断句 / 动态限高继续保留。）

## ③ 三个仓库同时更新 + 链接 5 个版本

| 分组 | APK | 大小 | 适用 |
| --- | --- | --- | --- |
| 统一 2 版 | `UnifiedLauncher-v4.0.8.apk` 主包 | 12 MB | arm64 手机（推荐） |
| 统一 2 版 | `UnifiedLauncher-v4.0.8-allabi.apk` | 30 MB | 32 位 / x86_64 |
| chm 2 版 | `ChmlFrpLauncher-v3.3.2-arm64.apk` | 13 MB | 只想单独用 ChmlFrp |
| chm 2 版 | `ChmlFrpLauncher-v3.3.2-allarch.apk` | 41 MB | 32 位 / x86_64 |
| cpo 1 版 | `CpolarLauncher-v1.4.2.apk` | 34 MB | 只想单独用 Cpolar |

- 统一壳新增「📦 全版本下载中心」：5 个条目可看详情 / 打开直链 / 复制链接，
  另有 3 个仓库主页 + 归档 Release，可一次复制全部
- 两个独立启动器各加「📦 相关版本 / 三仓库互链」页
- 三个仓库 README / CHANGELOG / Release 说明全部交叉链接
- 链接集中在 `ReleaseLinks.java` / `RelatedLinks.java` 单一来源，不会出现旧 tag

| 仓库 | 版本 | 这轮更新 |
| --- | --- | --- |
| `unified-launcher` | v4.0.7 → **v4.0.8** / code 9 | 上述全部 |
| `chmlfrp-launcher` | v3.3.1 → **v3.3.2** / code 19 | UI 三组件 + 互链页 + 文档 |
| `cpolar-launcher` | v1.4.1 → **v1.4.2** / code 7 | UI 三组件 + 互链页 + 文档 |

## ④ 校验与边界

- 三仓库全量 javac：统一壳 **764 classes** / chm 312 / cpo 227
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 7 项无新增
- 版本 4.0.8 / code 9；包名、签名、`extractNativeLibs="true"` 不变
- **没有真机**：完成本地编译、5 包签名、静态断言，未做真机联网起隧道
- 每轮都会同步 GitHub（三个仓库 main + tag + 正式 Release + 归档），不用提醒
