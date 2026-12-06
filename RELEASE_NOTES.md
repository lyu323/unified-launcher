# 统一隧道启动器 v4.2.0 · 4 Tab 导航架构 + 公网网址 + 后端语言识别

## 结论

第二组真机截图反馈的五件事全部落地。同包名可直接覆盖升级，
令牌、配置、主题、站点文件、折叠偏好全部保留。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.2.0
- 源码导读：https://github.com/lyu323/unified-launcher/blob/main/CODE_GUIDE.md

## ① UI 架构重做：4 个 Tab

新增 `UiFrame.java` + `NavBar.java`：顶部 AppBar、4 个页面容器、
底部 4 Tab（首页 / 站点 / 工具 / 关于）。切页只切 visibility，不重建 View。

- 首页：公网地址大卡 + 当前状态 + **3 个**主行动（原来 5 个）
- 工具：27 项高级功能拆成 3 个独立折叠分组，默认收起
- AppBar 把原来 4 行标题区压成 2 行；状态卡 5 行并成 4 行
- `Design.java` 升级 Aurora 2：导航色、8pt 网格、三级圆角

## ② 当前状态加上公网网址

新增 `PublicUrl.java`，三路聚合、全部只读本机：

| 来源 | 说明 |
| --- | --- |
| Cpolar `127.0.0.1:4040/api/tunnels` | 隧道在线才有，最准 |
| ChmlFrp 当前配置 `custom_domains / subdomain / remote_port` | 配置写了不等于已连接 |
| ChmlFrp 面板缓存 `TunnelStore.domain` | 配置没写域名时兜底 |

过滤内网段；首页大卡支持复制 / 打开 / 分享 / 手动刷新；
状态卡新增「公网地址」行；每 10 秒异步刷新一次。
**如实标注**：ChmlFrp 配置里的域名只是候选，以控制台 login / proxy 成功为准。

## ③ 为什么是 HTML？别的语言后端怎么办？

**HTML 只是零依赖示例，不是限制。隧道转发的是端口，不是文件。**

后端用任何语言写、跑在手机 / Termux / 局域网电脑 / 服务器上都行，
只要监听 `127.0.0.1:端口`，把同一端口填进隧道配置即可。
本 App 内置只有 MiniWeb（静态 HTTP）和 `/system/bin/sh`，
**不内置 Python / Node / JVM / Go / C 编译器 / Docker / MySQL**，
也不联网下载二进制。

新增 `BackendAdvisor.java`：按扩展名 + 14 种特征工程文件识别 30+ 语言 /
工程类型，给出「识别依据 + 逐语言运行方案」（Python / Node / Go / Java /
C / C++ / Rust / PHP / Ruby / C# / Shell / 静态前端）。
新增「🔌 外部服务接入」：填端口 → 异步探测 → 生成该端口的隧道片段 → 复制 / 打开。
**识别 ≠ 能执行**，App 不替你编译或运行。

## ④ 创意功能与细节

- 🔎 本机端口速扫（15 个常用端口，异步）
- 📤 分享公网地址（`ACTION_SEND`，失败回退复制）
- 📊 站点实时统计（请求 / 流量 / 错误 / 本机地址）
- 🏷 站点 Tab「新」角标
- `menuRow` 300ms 防连点；统计计时器随 Activity 销毁

## ⑤ 三个仓库 / 5 个 APK

| 仓库 | 版本 |
| --- | --- |
| unified-launcher | v4.1.0 → **v4.2.0** / code 13 |
| chmlfrp-launcher | v3.4.0 → **v3.5.0** / code 23 |
| cpolar-launcher | v1.5.0 → **v1.6.0** / code 11 |

## ⑥ 校验与边界

- 三仓库全量 javac：统一壳 **909 classes** / chm 323 / cpo 238
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项不变
- **没有真机验证**：完成本地编译、5 包签名与静态断言；4 Tab 切换、
  Cpolar 4040 取地址、端口速扫仍建议装一次确认
- 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定
- 每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档），不用提醒
