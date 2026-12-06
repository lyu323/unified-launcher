# 统一隧道启动器 v4.0.7 · 自动识别版本 + UI 修裁切 + 新手注释 + 三仓库同步

## 结论

第五轮 6 条全部落地：弹窗**顶部切半行 / 按钮断成两行**修好了，引擎卡片加了
状态胶囊和快捷操作；新增**自动识别 chm/cpo 当前版本**与主包/全 ABI 包型；
`CODE_GUIDE.md` + 包级说明 + 8 个核心文件的教程式注释让新手能上手；
`chmlfrp-launcher` v3.3.1 / `cpolar-launcher` v1.4.1 两个独立仓库同步更新。

同包名可直接覆盖升级，令牌 / 配置 / 主题全部保留。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.7
- 新手指南：https://github.com/lyu323/unified-launcher/blob/main/CODE_GUIDE.md
- 独立仓库：https://github.com/lyu323/chmlfrp-launcher · https://github.com/lyu323/cpolar-launcher
- FAQ：https://github.com/lyu323/unified-launcher/blob/main/FAQ.md

## ① UI 优化（对着截图改）

| 截图问题 | 根因 | 修复 |
| --- | --- | --- |
| 版本历史顶部切半行 | 整个弹窗套外层 ScrollView，内容一长系统把外层滚动一点 | 去掉外层 ScrollView，标题/按钮固定，只有内容区滚且从顶部开始；最近 6 条改静态摘要 |
| 「进 ChmlFrp 控制 / 台」断句 | 3 按钮无条件三等分 | `Sheet.show()` 按屏宽贪心分组自动换行，单行 + ellipsize + 字号自适应 |
| 内容区高度写死 | 各处 `dp(320)` | `sheetBodyHeight()` = 屏高 58%（180~430dp）+ `MaxScroll` |
| 视觉偏素 | 纯色标题 | 强调色圆点、圆角 20dp、描边跟随主题色 |
| 状态不醒目 | 裸文字 | 引擎卡片改圆角状态胶囊 |

## ② 引擎优化 + 新功能

- **🧩 引擎能力对比**：两边 `FEATURES` 清单并排，加功能只改数组
- **ℹ️ 引擎实时详情**：版本 / 内核路径 / ELF 架构 / 大小 / 运行状态 / 运行时长 / 包型
- **🔍 版本与包型自检**：见 ④⑥
- 卡片新增「⚡ 预检启动 / 📄 日志 / ℹ️ 详情」快捷行；两个控制台设置页同步加入口

## ③ 新手注释层

不是给 25,000 行机械加注释，而是三层导览：
`CODE_GUIDE.md`（目录地图 / 启动时序 / 最常改的 8 件事 / 别踩的 6 条规矩 / 排错）、
`package-info.java` × 3、8 个核心文件的「【新手导读 ①~⑦】」教程式注释
（`BuildInfo` / `VersionScan` / `EnginePanel` / 两个 `EngineInfo` / `KernelCompat` / `Sheet`）。
三个仓库都有一份。

## ④ allabi 和普通版有什么区别（App 内也能看到答案）

| | 主包 | `-allabi.apk` |
| --- | --- | --- |
| ABI | 只有 `arm64-v8a` | 三套全带 |
| 下载 / 安装后 | 约 12 MB / 43 MB | 约 30 MB / 62 MB |
| 适用 | arm64 手机 | 32 位 / x86_64 |
| 代码 / 功能 / 签名 / 权限 | 完全相同 | 完全相同 |

**唯一区别就是多带几份内核。** 系统只解压 primary ABI 那一份，多带的在这台
设备上永远读不到。App 内「🔍 版本与包型自检」会运行时打开 APK 数 `lib/`
目录，自动告诉你装的是哪一种，并列出实测 ELF 架构。

## ⑤ 两个独立启动器同步

| 仓库 | 版本 | 同步内容 |
| --- | --- | --- |
| `chmlfrp-launcher` | v3.3.0 → **v3.3.1** | `AppInfo` + 设置页「🔍 版本自检」+ `CODE_GUIDE.md` + `package-info.java` + 注释 |
| `cpolar-launcher` | v1.4.0 → **v1.4.1** | 同上，并修 Manifest 1.4.0 / `UpdateChecker.APP_VERSION` 1.3.0 版本号不一致 |

统一壳内嵌的两个控制台共用根包 `EnginePanel.report()`，四处逻辑一套。

## ⑥ 自动识别 chm / cpo 当前版本

以前界面写死 `ChmlFrp v3.3.0 × Cpolar v1.4.0`。现在：

- 两个模块各一个 `EngineInfo`（版本 / 名称 / 内核 / 配置 / `FEATURES`）
- `BuildInfo.engineLine()` / `repoLabels()` 运行时读取，副标题与仓库列表不再写死
- `VersionScan`：`PackageManager` 读系统已装版本、打开 APK 数 ABI 目录判包型、
  `Build.SUPPORTED_ABIS` 读设备架构、**读 ELF 头前 20 字节**判内核架构与位数
- `EnginePanel` 生成引擎自检报告，四个页面共用
- 设备兼容报告里「内含 3 个 ABI 目录」改成运行时实测（主包只有 1 个，
  旧文案自相矛盾——用户截图里正好拍到）

## ⑦ 校验与边界

- javac **706 classes** → 两个 APK 均 v1/v2/v3 签名全过；两包 dex 完全一致
- `aapt badging`：`net.lyu323.unified` · **v4.0.7 / versionCode 8** · minSdk 23 / targetSdk 35
- 主包 2 个 DEFLATE ELF、兼容包 5 个；权限 7 项无新增；`extractNativeLibs="true"`
- 两个独立仓库各自 javac 通过、版本号四处一致
- **没有真机**：完成本地编译、双包签名、静态断言，未做真机联网起隧道
- 每轮都会同步 GitHub（main + tag + 正式 Release + 归档 + 两个独立仓库），不用提醒
