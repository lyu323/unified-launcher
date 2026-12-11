## 第二十四步：只优化 CPO 侧（统一壳里的 CPO + Cpolar 单包）

**范围**：chm 仓库、chm 源码、chm APK、CHM 业务逻辑、社区帖子、日志、节点、Dock、Manifest、资源、图标、内核二进制、证书 —— 全部零改动。

### 一、按官方 get-started 页补齐 CPO 真实信息

新增 `CpolarOfficial.java`（统一壳在 `net.lyu323.unified.cpo`，单包在 `net.lyu323.cpolar`），只提供**官方公开地址 + 本机真实数据**，不伪造节点/账号/在线状态接口：

| 内容 | 来源 |
| --- | --- |
| 设置与安装四步 | 官方页「下载 / 解压 / 连接您的账户 / 燃烧起来动起来」，**Android 适配版**：App 已内置内核，不要求用户执行 `./cpolar http 80` |
| 官方入口 | 官网、控制台、安装与验证（get-started）、使用文档、实名认证/升级、团队邀请（付费） |
| 我能做什么… 10 项 | 官方页原文（公开本地 Web、固定 URL、SSH、webhook、聊天机器人等），逐项标注免费/付费，并明确「这是官方能力说明，不代表本 App 已实现」 |
| 探索 cpolar | 4040 检查与重播请求、9200 本地 Web UI、查看本机 `cpolar.yml` |
| 在线隧道口径 | 「以官网后台 状态 → 在线隧道列表 为准」；免费随机域名 24 小时变化，固定子域名需付费 |

**我的页 CPO 卡**不再是孤零零一行「authtoken 已保存」，改为真实四行：打码后的 authtoken、`cpolar.yml` 隧道条数/协议/本地端口/地区（含 YAML 校验结果）、本机 4040 在线条数、官网状态口径；下方新增「CPO · 官方信息与工具」圆角卡弹窗（可滚动、78% 屏高）。

**登录弹窗**：加入官方四步引导、打开控制台复制 authtoken、查看本机 yml、实名认证/升级；「打开 cpolar 官网」改指真正官网 `www.cpolar.com`，`get-started` 只留给「安装与验证」。cpo 单包社区「官方入口」里从 CHM 模板复制过来的 ChmlFrp 官网 / 管理面板 / 使用文档错链一并纠正。

### 二、修两处真 bug

1. **本机 4040 读不到**：原 `HttpURLConnection` 访问 `http://127.0.0.1:4040/api/tunnels`，targetSdk 35 默认禁明文 HTTP，请求被系统直接拦掉（就是上一版公网探活那个 `ERR:Cleartext HTTP traffic not permitted` 的同一类问题）。改为**裸 Socket 手写 HTTP/1.1**（带 chunked 解析），并给两个包都补上「主线程只读缓存、绝不在主线程联网」保护，避免 `NetworkOnMainThreadException`。
2. **authtoken 可能没写进 yml**：原逻辑在非空 `cpolar.yml` 里用 `replaceAll("(?m)^\\s*authtoken\\s*:.*$", ...)`，若文件里本来没有 authtoken 行则完全不命中，令牌只存进 SP、没进配置，启动认证会失败。改为行级替换 / 顶层追加、TAB 转空格（官方明确 YAML 缩进敏感且禁用 TAB），写后用 `CpolarConfig.tokenOf()` 回读校验，不一致会明确提示。

### 三、保留不动

底部六页 Dock、功能页三段导航、社区帖子广场/我的/发现、访客留言、只读下载站、内置网站、绑定隧道、单隧道单通知、链路真相、多 Host 探活与去抖、凭据保险箱与自动续期、ROM 保活引导、检查更新、联系作者 QQ、CHM 全部逻辑。**Manifest 组件数与权限逐字节不变**，资源图标 / 内核二进制 / 签名证书逐字节不变。

### 边界（如实说）

- cpolar 没有公开的账号资料 / 节点列表 REST API；CPO 侧只显示本机 `cpolar.yml` 与本机 4040 的真实内容，官网「在线」与隧道放行由服务端判定，客户端只做同步与展示。
- 9200 / 4040 是 cpolar 本机界面，隧道未启动时打不开属正常；Android 用 `127.0.0.1` 而非 `localhost`，避开 IPv6 `::1` 解析失败。
- 「我能做什么」是官方能力说明，不是本版新增功能；固定域名、团队邀请等需付费套餐。
- **未做联网真机回归**：装上先进「我的」看 CPO 卡四行真值，再点「CPO · 官方信息与工具」试各入口，最后保存一次 authtoken 看 yml 回读是否正常。

版本 4.3.29（versionCode 43）。
