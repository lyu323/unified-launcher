# 统一隧道启动器 v4.0.4 · 瘦身 65% + 修闪退 + 统一 3D + 图标重设计

## 结论

第二轮 9 条要求全部落地：**安装包从 94.76 MB 降到约 31 MB**、**修掉
chm 连接测试的线程闪退**、**三处 3D 启动统一并加切换动画**、**图标重新
设计**、**修图 54 弹窗文字重影**、**新增延迟波形 / 健康分 / 配置快照**、
**同步 GitHub（已固化为每轮必做）**。

v4.0.3 用户**同包名可直接覆盖升级**，令牌 / 配置 / 主题全部保留。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.4
- 历史归档：https://github.com/lyu323/unified-launcher/releases/tag/archive
- FAQ：https://github.com/lyu323/unified-launcher/blob/main/FAQ.md
- 任务清单：https://github.com/lyu323/unified-launcher/blob/main/TASKS.md

## ① 安装包太大 → 约 31 MB（省 65%）

APK 里 6 个内核二进制原本是 **stored（完全不压缩）**，`lib/` 就占 **89.75 MB**。
实测 Go / 静态 ELF 的 deflate 压缩率 37~40%，压完 34.97 MB。

| 文件 | 原始 | deflate -9 |
| --- | --- | --- |
| `libcpolar.so` ×3（同一份 32 位 ARM） | 16.46 MB ×3 | 6.57 MB ×3 |
| `libfrpc.so` ×3 | 12.75 / 13.06 / 14.54 MB | 4.74 / 5.01 / 5.50 MB |
| 合计 | **89.75 MB** | **34.97 MB** |

做法：`build.sh` 由 `zip -0` 改 **`zip -9`**；排除 `lib/x86_64/libcpolar.so`
（它是 32 位 ARM，x86_64 永远跑不了）。`arm64-v8a` / `armeabi-v7a` 两份
必须保留——系统只解压 primary ABI 那一个目录。

**为什么压了不会坏**：Manifest 一直声明 `android:extractNativeLibs="true"`，
系统安装时会把压缩 so 正常解压到 `nativeLibraryDir`，运行时路径与可执行文件
完全不变；不涉及把二进制写进 `filesDir`（targetSdk 29+ 禁止从数据目录执行）。
回退：`UNIFIED_LIBS_STORE=1 bash build.sh` 恢复旧 stored 打法。
x86_64 用户现在由「内核体检」明确提示导入对应架构客户端或只用 ChmlFrp 引擎。

## ② chm 连接测试闪退（你贴的日志）

```
CalledFromWrongThreadException ... Expected: main Calling: chm-conn-test
  TextView.setText → MainActivity.refreshLog → MainActivity.log
  → MainActivity$210.run(Thread.java:1603)
```

根因：v4.0.3 的 `connectionTest()` 在子线程调 `log()`，而 `log()` 直接
`refreshLog()` → `tvPill.setText()`。

**从根上修**：`log()` 判断线程，非主线程把 UI 刷新 `h.post(...)`；
`logOnce()` 自动免疫；三个 Activity 的 `toast()` 全部加同样保护。
`FrpService.append()` 是纯文件追加，留子线程没问题。
`CrashLog` 头部写死的 `v4.0.1` 改成读 `BuildInfo.VERSION`。

## ③ 3D 启动界面统一 + 切换过渡

原来三份 3D 代码（UnionSplash + 两个 SplashView）+ 两份一模一样的 `Fx3d`，
时长还不一样（1800 / 2300ms）。现在收拢到 **`SplashStage`** 一个渲染核心：

| 模式 | 画面 |
| --- | --- |
| `MODE_UNION` | 双引擎交叠菱形 + 双层极光光环 |
| `MODE_CHM` | 旋转二十面体线框（三层描边辉光） |
| `MODE_CPO` | 三层同心菱形「隧道门」 |

逐段插值的极光渐变光弧、入场淡入缩放、统一 **1500ms**、点一下跳过、
淡出后 `GONE` 不再拦截点击、低端机降级。旧三个类改薄包装，两份 `Fx3d` 删除。

`enterConsole()` 原本硬切，现在禁掉系统转场，目标页由 `Transition.enter()`
演 320ms 淡入 + 缩放 + 上移归位；点引擎卡片先给按压反馈。自动检查更新
延迟同步从 2900ms 降到 1800ms。

## ④ 图标重设计（你说不够细腻）

1536px 超采样：深空蓝玻璃圆盘（对角渐变 + 径向微光 + 极细网格）、
**逐段插值的极光光弧**（青→蓝→紫）带三层高斯光晕、60 格渐变刻度环、
**26 层内部渐变的玻璃菱形**（白描边 / 斜向高光 / 内阴影 / 顶点星芒）、
带光晕的轨道光点。旧版是两个纯色椭圆环 + 平涂菱形。

兼容性四层不变：5 密度 ×4 PNG、方圆两套 + `android:roundIcon`、
adaptive 前景缩到 66% 安全区、SDK 23–25 静态回退；包名 / 签名 /
versionCode 递增，可直接覆盖安装。

## ⑤ UI：图 54 弹窗「两层字」修复

玻璃卡片太透（alpha `0xD2`、内容区近全透明、dim `0.52`），控制台按钮文字
透过卡片叠在正文上。v4.0.4 三档 alpha 提到 `0xE2 / 0xF4 / 0xFC`，
内容区统一 `0xF6` 不透明底，dim 提到 `0.76 / 0.66`；玻璃感改由光斑层 +
边缘描边 + 顶部高光承担。两套 `GlassDialog` 同步处理。

## ⑥ 创意功能

- **📈 延迟趋势**：`NetProbe` 保留最近 12 次采样，通知栏变成
  `延迟 23 ms · 优 · ▂▃▅▃▂▇ · 抖动 18 ms`；统一壳可看双引擎波形。
- **🩺 运行健康分**：延迟 40 + 抖动 20 + 内核 15 + ChmlFrp 登录 15 +
  Cpolar authtoken 10 → 0~100 分 + 一句建议，一键复制诊断卡。纯本机缓存。
- **📸 配置快照 / 回滚**：每次保存配置或 YAML 自动留一份，最多 5 份；
  展示脱敏、回滚用原文，只存本机 SP。

## ⑦ 校验与边界

- javac **666 classes** → d8 → aapt2 → zipalign → **v1/v2/v3 签名全过**
- `aapt badging`：`net.lyu323.unified` · **v4.0.4 / versionCode 5** · minSdk 23 / targetSdk 35
- 图标资源 22 个；权限仍 **7 项无新增**；`extractNativeLibs="true"`
- **没有真机**：完成本地全量编译、签名、静态断言，未做真机联网起隧道
- 压缩 so 依赖系统按 `extractNativeLibs="true"` 解压，提供 stored 回退
- x86_64 设备不再内置 Cpolar 内核，需自行导入对应架构客户端
- 延迟是 TCP 握手往返，**不是 ICMP PING**；健康分只是排障参考

## ⑧ 每轮都会同步 GitHub

已固化流程：`main` 推送 → `v4.0.4` tag → 正式 Release（APK / 源码 / 说明）
→ 归档 Release 追加资产 → 校验 `releases/latest` 与匿名可访问。以后不用再提醒。
