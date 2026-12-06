# 统一隧道启动器 v4.1.0 · 真机六连修 + UI 全部推倒重来

## 结论

这一轮全部来自 6 张真机截图，逐条对着改。同包名可直接覆盖升级，
令牌、配置、主题与站点文件全部保留。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.1.0
- 源码导读：https://github.com/lyu323/unified-launcher/blob/main/CODE_GUIDE.md

## ① 明明运行了却不显示

「当前状态」原来是启动时的一次性快照；独立控制台在别的进程跑，统一壳也读不到。

- 状态总览 / 部署弹窗 / 引擎卡 / 站点状态页全部改成**实时刷新**
- 新增 `LiveState`：4 个 Service 启停发广播，统一壳 `RECEIVER_EXPORTED` 接收；
  每 3 秒异步探测本机 9200 / 4040 兜底，状态行写明来源

## ② UI 全部推倒重来

全新 **Aurora** 设计语言：墨黑底 + 单层卡片 + 单一薄荷强调 + 语义色，
20dp 圆角、8pt 网格。统一壳、两个独立控制台、两个内嵌控制台共用同一套色板。

- 去掉 hero 大渐变卡、四宫格色块、30 多个等高按钮
- 改品牌条 + 状态卡 + `actionRow` 大行卡 + `menuRow` 行式菜单
- 卡片 / 按钮 / Tab / 弹窗 / 日志 / 输入框全部跟随

## ③ 控制台版本（连 GitHub 核对过）

核对时线上：
[chmlfrp-launcher AppInfo.java](https://github.com/lyu323/chmlfrp-launcher/blob/main/src/net/lyu323/chmlfrp/AppInfo.java) `3.3.4`、
[cpolar-launcher AppInfo.java](https://github.com/lyu323/cpolar-launcher/blob/main/src/net/lyu323/cpolar/AppInfo.java) `1.4.4`；
而统一壳内嵌 `EngineInfo` 还是 `3.3.0` / `1.4.0`，header 只拼「统一 v4.0.10」。

- 两个 EngineInfo 同步，本轮三仓库统一升到 **v4.1.0 / v3.4.0 / v1.5.0**
- header 同时显示「控制台 v… · 统一 v…」
- 新增「🌐 线上版本核对」页：三个按钮直开 `blob/main` 源码，不转述

## ④ 脚本运行器

根因：`Sheet.add()` 无条件 `d.dismiss()`，点「运行」弹窗立刻关，输出看不见。

- 新增 `addStickyButton()`：运行 / 复制 / 清空 / 刷新都不关窗
- 输出保留、运行中防重复、带耗时与退出码；`SnippetRunner` 读取更完整

## ⑤ 站点

- 启动前**异步**端口占用探测，被占用给具体报告
- 部署页与状态页原地实时刷新（1.5 / 2 秒），不再闪一下重开
- 新增站点文件浏览器：列目录 / 编辑 / 长按复制路径 / 新建 HTML

## ⑥ 下载

- **任务单例**：关掉弹窗后台继续，重开自动回放进度接着下；已完成文件直接给「重新安装」
- 只有「⏸ 取消下载」才暂停，进度保留
- **4 连接分段并发**：探 `Range` → 4 段各自断点 → 合并校验；不支持自动回退单连接
- 坏分段自动删除，不会永远续传坏数据
- 4 份下载器同步（统一壳 2 + 独立仓库 2）

## ⑦ 三个仓库 / 5 个 APK

| 仓库 | 版本 |
| --- | --- |
| unified-launcher | v4.0.10 → **v4.1.0** / code 12 |
| chmlfrp-launcher | v3.3.4 → **v3.4.0** / code 22 |
| cpolar-launcher | v1.4.4 → **v1.5.0** / code 10 |

5 个 APK 互链同步到新 tag：统一 2 版（12 MB / 29 MB）、chm 2 版（13 / 41 MB）、
cpo 1 版（34 MB）。

## ⑧ 校验与边界

- 三仓库全量 javac：统一壳 **864 classes** / chm 323 / cpo 238
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项不变
- **没有真机验证**：完成本地编译、5 包签名与静态断言；
  `recreate()` 重绘、跨进程广播、4 段并发仍建议在你机型上确认一次
- 本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定
- 每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档），不用提醒
