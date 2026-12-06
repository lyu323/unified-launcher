# 统一隧道启动器 v4.0.9 · 真机反馈三连修：下载 / UI / 启动与访问

## 结论

这轮是**照着你发的 5 张真机截图改的**：三张 App 截图 + 两张浏览器错误页，
对应三个真问题全部落地。同包名可直接覆盖升级，令牌、配置、主题全部保留。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.9
- 新手指南：https://github.com/lyu323/unified-launcher/blob/main/CODE_GUIDE.md
- 归档 Release：https://github.com/lyu323/unified-launcher/releases/tag/archive

## ① 下载：实时网速 + 真正拉起安装

**以前**：只有一根光秃秃的进度条；下载完没弹安装界面。

三个叠加原因：
1. 下载器每 256 KB 才回调一次进度，没有网速、百分比、已下大小、剩余时间
2. 用的是 `ACTION_VIEW` + `package-archive`，部分国产 ROM（OriginOS / vivo 等）
   只认 `ACTION_INSTALL_PACKAGE`，会静默失败
3. `targetSdk 35` 必须声明 `REQUEST_INSTALL_PACKAGES` 并开启「允许安装未知应用」，
   原来两样都没做，也没有授权引导

**现在**：

```
42%   ·   5.0 MB / 12.0 MB
⚡ 1.2 MB/s   ·   约剩 8 秒
连接中 → 开始下载 → 校验中 → ✅ 已拉起系统安装界面
```

- 每 400 ms 采样瞬时速度，新增阶段播报
- 下载完用 `ZipFile` 校验 `AndroidManifest.xml`，避免截断文件当 APK
- `ApkInstaller`：检查授权 → 没授权**自动跳系统设置页**并提示 →
  `ACTION_INSTALL_PACKAGE` → 失败降级 `ACTION_VIEW` → 再失败复制 APK 路径
- 弹窗留「重新安装 / 复制路径」兜底，失败显示具体原因而不是一个 Toast 就没了
- 三个仓库都补了 `REQUEST_INSTALL_PACKAGES`

## ② UI：修两个真 bug + 主界面新手重构

| 截图现象 | 根因 | 修复 |
| --- | --- | --- |
| 输入框**白底白字**，端口 `8080`、脚本模板几乎看不见 | `input()` 用系统 `android.R.drawable.edit_text`（浅色），却写死浅色文字 | 自绘深色圆角底 + 强调色描边 + 浅色字/hint/选中色，API 29+ 深色光标 |
| 弹窗底部「约束：不提权…」**只剩半行** | `MaxScroll` 在父容器 `WRAP` 下收到 `UNSPECIFIED`，ScrollView 撑满 → Dialog 超高被裁 | `onMeasure` 改显式 `AT_MOST max`：短内容贴合、长内容自己滚，标题与按钮栏永远可见 |
| 30+ 按钮平铺，新手不知道点哪 | 没有层级与引导 | 首屏改成「👋 新手引导 + 常用四宫格」，高级功能**默认折叠** |

- 常用四宫格：`🚀 一键启动` / `🌐 本地建站` / `🩺 访问排障` / `📦 下载中心`
- 首次启动 4 步引导（可跳过、可随时再看）
- `Sheet` 渐变底 / 圆角 22 / 标题渐变竖条 / 副标题徽章 / 内容分隔线
- `btn()` 三档层级：主按钮渐变、次按钮细描边、危险按钮暗红描边
- 两个独立控制台同步加「📖 新手引导」「🩺 公网访问排障」

## ③ 启动功能与无法访问（两张浏览器错误页）

| 你看到 | 真正的根因 | 修法 |
| --- | --- | --- |
| **页面不存在 / Powered by ChmlFrp** | 请求到了节点，但**隧道指向的本地端口上根本没有服务**（最常见），或隧道根本没连上 | 先「🔌 探测本地端口」，再确认控制台隧道「已连接」 |
| **出错 -159 / `ERR_SSL_UNRECOGNIZED_NAME_ALERT` / `https://ltw.frp.one/`** | 免费三级域名**只有 HTTP**，被用 `https://` 访问；节点没为该域名签证书，SNI 不匹配，TLS 握手断开。浏览器自动补 https、云端加速强制升级都会触发 | **改用 `http://`**，关掉「安全升级 HTTPS」。这不是隧道挂了 |

- 新增 `PortProbe`：TCP + HTTP 两级探测 `127.0.0.1:port`
- 新增 `AccessDoctor` / `AccessTips`：5 类症状可点选（证书名不匹配 / 页面不存在 /
  本机通公网不通 / 超时 502 / DNS），给检查清单与具体做法
- `🔒 把 https 改成 http` 一键转换并复制地址
- `🚀 一键启动`：预检 → 起站点 → 探测端口 → 复制隧道配置 → 提示用 http 访问
- 生成的 `frpc.ini` / `cpolar.yml` 片段里明确写了协议坑

⚠️ **本 App 不提供任何服务器、节点、域名或证书**；公网可用性由 ChmlFrp / Cpolar 官方决定。
先本机 `127.0.0.1` 能开，再谈公网。

## ④ 三个仓库同时更新 + 5 个版本互链

| 仓库 | 版本 | 这轮 |
| --- | --- | --- |
| `unified-launcher` | v4.0.8 → **v4.0.9** / code 10 | 上述全部 |
| `chmlfrp-launcher` | v3.3.2 → **v3.3.3** / code 20 | 下载修复 + 安装拉起 + 引导/排障 |
| `cpolar-launcher` | v1.4.2 → **v1.4.3** / code 8 | 同 chm |

**统一 2 版 + chm 2 版 + cpo 1 版 = 5 个 APK**，互链常量同步到新 tag，
App 内「📦 全版本下载中心 / 相关版本」不会再指向旧版。

| 分组 | APK | 大小 |
| --- | --- | --- |
| 统一 2 版 | `UnifiedLauncher-v4.0.9.apk` 主包 | 12 MB |
| 统一 2 版 | `UnifiedLauncher-v4.0.9-allabi.apk` | 30 MB |
| chm 2 版 | `ChmlFrpLauncher-v3.3.3-arm64.apk` | 13 MB |
| chm 2 版 | `ChmlFrpLauncher-v3.3.3-allarch.apk` | 41 MB |
| cpo 1 版 | `CpolarLauncher-v1.4.3.apk` | 34 MB |

## ⑤ 校验与边界

- 三仓库全量 javac：统一壳 **815 classes** / chm 321 / cpo 236
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项（新增安装权限）
- **没有真机验证**：完成本地编译、5 包签名与静态断言；安装拉起按 Android 官方
  `ACTION_INSTALL_PACKAGE` + `canRequestPackageInstalls()` 实现，仍需你在自己机型上确认一次
- 每轮都会同步 GitHub（三个仓库 main + tag + 正式 Release + 归档），不用提醒
