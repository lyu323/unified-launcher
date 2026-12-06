# 统一隧道启动器 v4.0.6 · 双包瘦身 + 启动顺序 + 4 项创意功能

## 结论

第四轮 3 条全部落地：**主包下载从 30.45 MB 降到约 12 MB、安装后从
62.35 MB 降到约 43 MB**，同时发布全 ABI 兼容包；**打开先看 3D 动画，
播完才弹免责声明**；新增存储占用说明、启动动画自定义、4 色强调色、
运行时长实时显示。

同包名可直接覆盖升级，令牌 / 配置 / 主题全部保留。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.6
- 历史归档：https://github.com/lyu323/unified-launcher/releases/tag/archive
- FAQ：https://github.com/lyu323/unified-launcher/blob/main/FAQ.md
- 任务清单：https://github.com/lyu323/unified-launcher/blob/main/TASKS.md

## ① 下载 30 MB → 安装后 62 MB：机制 + 真实优化

**这 32 MB 不是缓存垃圾，也不是重复安装。** 拆开看（v4.0.5 实测）：

| 段 | 大小 |
| --- | --- |
| 下载包 APK（内核 deflate 压缩） | 30.45 MB |
| 系统解压的可执行内核（arm64 两个 so） | 29.21 MB |
| odex / art 产物等 | 约 2.3 MB |
| 合计 | 62.35 MB |

`libfrpc.so` / `libcpolar.so` 是**完整可执行 ELF**，启动隧道时用
`ProcessBuilder` 直接跑 `nativeLibraryDir` 里的真实文件路径。
Manifest 声明 `extractNativeLibs="true"`，系统必须在安装时把 primary ABI
那一份解压出来。应用私有数据目录在 targetSdk 29+ 禁止执行二进制（W^X），
不能改成运行时自己解压；`extractNativeLibs="false"` 只对
`System.loadLibrary` 的 JNI 库有效，对「把 .so 当进程 execve」没有真实
文件路径可用。**这一份解压无法消除，只能减小。**

能减小的是「别为这台设备用不上的 ABI 白付钱」：APK 里 **17.12 MB** 是
`armeabi-v7a` / `x86_64` 的内核压缩数据，而系统只解压 `arm64-v8a` 一个目录，
这些在 arm64 设备上永远不会被读取。

**v4.0.6 发两个包**：

| 包 | 适用 | 下载 | 安装后 |
| --- | --- | --- | --- |
| `UnifiedLauncher-v4.0.6.apk`（主包） | arm64-v8a | **约 12 MB** | **约 43 MB** |
| `UnifiedLauncher-v4.0.6-allabi.apk` | 32 位 / x86_64 | 30 MB | 62 MB |

构建：`UNIFIED_LIBS_ABI=all OUT_SUFFIX=-allabi bash build.sh`。
其它架构也可以不下兼容包，直接在「🔬 内核体检」里导入对应架构客户端。

**App 内新增「📦 存储占用 / 内核」页**：实时读出 APK / 解压内核 / 数据 /
缓存四段数值，连同这段解释一起展示，可复制报告、清缓存、跳内核体检。
以后不用再猜「多出来的是什么」。

## ② 打开先 3D，再免责声明

v4.0.5 是「先弹声明 → 同意 → 补播 3D」，一打开就是一张弹窗。现在：

| 场景 | 顺序 |
| --- | --- |
| 全新安装 / 清数据 | **3D（可点跳过）→ 覆盖层完全移除 → 免责声明 → 同意 → 主界面** |
| 覆盖升级（已同意） | 3D → 直接主界面 |
| 关闭特效 / 低端机 | 直接免责声明 → 主界面 |

统一壳用 `maybePlaySplash(Runnable afterSplash)`，`UnionSplash` 移除自己后
回调 `showDisclaimer()`；chm / cpo 同步，`showPendingDisclaimer()` 带幂等
标志，正常结束与 2600ms 看门狗都只弹一次，关掉 3D 或初始化失败也不会
把声明吞掉。

## ③ 创意功能与 UI

- **🎬 启动动画设置**：4 种样式（双引擎菱形 / 二十面体 / 隧道门 / 极简）、
  3 档时长（1.2 / 1.5 / 2.0 秒）、总开关；右上角「跳过 NN%」按钮
- **🎨 强调色**：深海蓝 / 极光青 / 星云紫 / 隧道绿，主按钮、卡片描边、
  版本 chip、启动光弧与进度条一起变，立即生效
- **⏱ 运行时长**：两个引擎卡片实时显示「已运行 01:23」
- **📦 存储占用 / 内核**：见上
- UI 细节：进度条渐变跟随强调色、卡片描边统一、底部标注轻量主包、
  极简模式只画一层光环更省电

## ④ 校验与边界

- javac **687 classes** → d8 → aapt2 → zipalign → **两个 APK 均 v1/v2/v3 签名全过**
- `aapt badging`：`net.lyu323.unified` · **v4.0.6 / versionCode 7** · minSdk 23 / targetSdk 35
- 主包 2 个 DEFLATE ELF；兼容包 5 个；权限仍 **7 项无新增**；
  `extractNativeLibs="true"`
- 图标 22 个资源；`BuildInfo` 单一版本来源
- **没有真机**：完成本地全量编译、双包签名、静态断言，未做真机联网起隧道
- 主包仅 arm64-v8a，其它设备请用 `-allabi` 包或导入内核
- 3D 关掉后首次启动仍会弹免责声明，流程不中断

## ⑤ 每轮都会同步 GitHub

已固化流程：`main` 推送 → `v4.0.6` tag → 正式 Release（主包 / 兼容包 /
源码 / 说明）→ 归档 Release 追加资产 → 校验 `releases/latest` 与匿名可访问。
不用再提醒。
