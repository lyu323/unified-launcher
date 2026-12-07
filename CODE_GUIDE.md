# 新手读码指南 · CODE_GUIDE

> 目标：**没写过 Android、也没看过这个仓库的人，照着这份文档能在 20 分钟内
> 找到「我想改的地方」并安全地改掉。** 全文不讲术语黑话，每节都有「改哪里」。

---

## 0. 先建立一个整体印象

这是一个**纯 Java、零第三方依赖、界面全部用代码画**的安卓 App。
没有 XML 布局、没有 Gradle、没有 Kotlin、没有 Jetpack。
`TextView`、`Button`、`LinearLayout` 都是在 Java 里 `new` 出来再 `addView` 的。

所以它看起来文件很多，其实套路非常统一：

```
找一个 xxx() 方法
  → Sheet s = sheet("标题", "副标题");     // 建一个深色弹窗
  → s.box.addView(mono("正文...", 12, ...)); // 往弹窗里塞文字
  → s.addButton("按钮", 0, 点击回调);       // 塞按钮
  → s.show();                              // 显示
```

**想加一个新功能页？照抄上面四行就够了**，不用懂 Dialog、不用懂 XML。

---

## 1. 目录地图（只记这 6 个）

| 路径 | 是什么 | 什么时候改它 |
| --- | --- | --- |
| `src/net/lyu323/unified/UnifiedActivity.java` | 打开 App 的「大厅」 | 加大厅按钮、弹窗、卡片、启动流程 |
| `src/net/lyu323/unified/BuildInfo.java` | **全 App 唯一版本号** | 每次发新版 |
| `src/net/lyu323/unified/chm/` | ChmlFrp 控制台 + 后台服务 | 改 ChmlFrp 功能 |
| `src/net/lyu323/unified/cpo/` | Cpolar 控制台 + 后台服务 | 改 Cpolar 功能 |
| `src/net/lyu323/unified/*Info.java` | 版本号 / 能力清单字典 | 改引擎介绍、版本 |
| `src/net/lyu323/unified/MiniWebServer.java` | v4.0.8 内置本地 HTTP 网站服务器 | 改建站 / 后端 API |
| `src/net/lyu323/unified/DeployStore.java` | 部署配置 + 示例站点 + 隧道配置片段 | 改端口 / 目录 / 模板 |
| `src/net/lyu323/unified/SnippetRunner.java` | 代码速跑 | 改脚本模板 / 超时 |
| `src/net/lyu323/unified/ReleaseLinks.java` | 5 个 APK + 3 仓库互链单一来源 | 发新版时改 tag 与文件名 |
| `src/net/lyu323/unified/ApkInstaller.java` | 下载完拉起系统安装界面 | 改安装 Intent / 授权引导 |
| `src/net/lyu323/unified/PortProbe.java` | 本地端口 TCP + HTTP 探测 | 改排障第一步 |
| `src/net/lyu323/unified/AccessDoctor.java` | 公网访问 5 类症状诊断 | 加新症状 / 改修法 |
| `src/net/lyu323/unified/UiPrefs.java` | 全局字号 / 密度 / 动效 / 语义色 | 加新观感开关 |
| `src/net/lyu323/unified/BackupStore.java` | 设置备份恢复白名单 | 加新导出字段（脱敏边界别放宽） |
| `src/net/lyu323/unified/SiteTemplates.java` | 4 套站点模板 | 加新模板 |
| `src/net/lyu323/unified/UsageStore.java` | 本机使用记录 | 加新埋点 |
| `src/net/lyu323/unified/Design.java` | **v4.1.0 Aurora 唯一色板** | 改观感只改这里 |
| `src/net/lyu323/unified/LiveState.java` | 跨进程状态桥 + 端口探测 | 加新状态源 |
| `src/net/lyu323/unified/UiFrame.java` | **v4.2.0 页面骨架**（AppBar + 4 页 + NavBar） | 加页面 / 改导航 |
| `src/net/lyu323/unified/NavBar.java` | 底部 4 Tab 组件 | 改导航样式 / 角标 |
| `src/net/lyu323/unified/PublicUrl.java` | 公网地址三路聚合 | 加新地址来源 |
| `src/net/lyu323/unified/BackendAdvisor.java` | 后端语言识别与运行方案 | 加新语言规则 |
| `src/net/lyu323/unified/GlassDock.java` | **v4.3.0 液态玻璃 Dock**（5 份同款） | 改底栏效果 / 参数 |
| `AndroidManifest.xml` | 包名、权限、版本、入口 Activity | 加权限 / 改版本 |

另外三个 `package-info.java`（根包 / chm / cpo）是**包级说明书**，
用 IDE 打开对应包时会自动显示，比翻 README 快。

---

## 2. 一次启动到底发生了什么（时序）

```
点图标
  ↓
UnifiedActivity.onCreate()                    ← 【入口，从这行开始读】
  ├─ CrashLog.install(this)                  第一行：装崩溃捕获，后面出错才记得到
  ├─ prefs() / applyAccent()                 读配置与主题色
  ├─ 用代码搭出 FrameLayout + ScrollView     ← 主界面骨架
  ├─ buildUi()                              把卡片、按钮一个个加进去
  ├─ maybePlaySplash(after)                  ← 先播 3D，播完回调 after
  │     └─ UnionSplash → SplashStage        纯 Canvas 动画，播完自己移除
  ├─ after.run() → showDisclaimer()          ← 3D 完全消失后才弹免责声明
  └─ h.post(refresher)                      每 2 秒刷一次两张卡片的状态
```

**为什么是这个顺序？** 用户反馈过「一打开就是一张声明弹窗，后面才跟 3D，
观感割裂」。v4.0.6 起改成 3D 先行。历史上有过一次事故：3D 容器播完没被
移除，留下一层全屏黑 FrameLayout，点完同意就黑屏（不闪退）。
所以现在 `UnionSplash` 带**两个保险**：结束回调移除自己 + 超时看门狗强制移除。
**任何时候都不要删掉那两个兜底。**

两个控制台（chm/cpo 的 `MainActivity`）用的是同一套顺序，
对应方法叫 `attachSplash()` / `showPendingDisclaimer()`。

---

## 3. 最常改的 8 件事

| 我想… | 去改哪里 |
| --- | --- |
| 发新版本 | `BuildInfo.VERSION` + `VERSION_CODE` + `AndroidManifest.xml` + `build.sh` 四处保持 4.0.7 / 8 |
| 改大厅某个按钮文字 | `UnifiedActivity.buildUi()` 里搜按钮字符串 |
| 加一个新弹窗页 | 在 `buildUi()` 加 `q.addView(btn(...))`，再照第 0 节写一个 `xxx()` 方法 |
| 改引擎版本号显示 | `chm/EngineInfo.VERSION` 或 `cpo/EngineInfo.VERSION`（**不要**在界面里写死） |
| 给引擎加一条能力说明 | 对应 `EngineInfo.FEATURES` 加一行，对比页自动出现 |
| 改 3D 动画 | `SplashStage.java`（画）、`UnionSplash.java`（容器）、`splashSettings()`（开关） |
| 改主题色 | `UnifiedActivity.ACCENTS` 数组 / `chm/Ui.java` / `cpo/Ui.java` 的色板 |
| 改构建出的包 | `build.sh` 的 `UNIFIED_LIBS_ABI` / `OUT_SUFFIX` 两个环境变量 |
| 改本地网站端口 / 目录 | `DeployStore`（默认 8080 + App 私有 `www` 目录） |
| 加一个代码速跑模板 | `SnippetRunner.templates()` / `templateNames()` 各加一行 |

---

## 4. 两个包是怎么来的（重要，别搞混）

同一份源码，用不同参数跑两次 `build.sh`，出两个 APK：

```bash
bash build.sh                                             # 主包：只带 arm64-v8a
UNIFIED_LIBS_ABI=all OUT_SUFFIX=-allabi bash build.sh      # 兼容包：带全部 ABI
```

- **主包**：下载约 12 MB、安装后约 43 MB，给 2020 年后的 arm64 手机
- **`-allabi`**：下载约 30 MB、安装后约 62 MB，给 32 位 / x86_64 设备
- 两者 **代码、dex、功能、签名、权限完全相同**，只有多带几份内核的区别

内核是第三方闭源二进制，**不随源码分发**，构建时从
`UNIFIED_LIBS_DIR`（默认 `/data/workspace/unified_libs`）取 `lib/<abi>/`。

### 为什么安装后一定比下载包大？

APK 里的内核是 deflate 压缩的，但它们是**可执行 ELF**，
启动隧道时用 `ProcessBuilder` 跑 `nativeLibraryDir` 里的真实文件。
Manifest 写了 `extractNativeLibs="true"`，系统安装时必须解压一份出来。
应用私有目录在 targetSdk 29+ 被 W^X 禁止执行二进制，
`extractNativeLibs="false"` 只对 `System.loadLibrary` 的 JNI 库有效。
**这份解压省不掉，清缓存也清不掉** —— 这是系统行为，不是 bug。
App 内「📦 存储占用 / 内核」页会把四段数值实时读出来给你看。

---

## 5. 关键类速查（按阅读顺序）

| 类 | 一句话 | 新手友好度 |
| --- | --- | --- |
| `BuildInfo` | 版本号单一来源，30 行 | ⭐ 先读这个 |
| `chm/EngineInfo` / `cpo/EngineInfo` | 两个引擎的身份证 | ⭐ 先读这个 |
| `VersionScan` | 运行时自动识别版本 / 包型 / ABI / ELF | ⭐⭐ 有逐行注释 |
| `UnifiedActivity` | 大厅；内部类 `Sheet` 是万能弹窗容器 | ⭐⭐⭐ 大但套路统一 |
| `SplashStage` | 纯 Canvas 画 3D，看 `onDraw()` 就行 | ⭐⭐⭐ 数学多，可跳过 |
| `UnionSplash` | 3D 的容器，负责「播完把自己摘掉」 | ⭐⭐ |
| `Transition` | 页面切换的淡入动画 | ⭐ |
| `chm/FrpService` / `cpo/CpolarService` | 真正跑内核的前台服务 | ⭐⭐⭐ 涉及进程，最后读 |
| `KernelInspector` / `KernelCompat` | 读 ELF 头判断架构、生成兼容报告 | ⭐⭐ |
| `VersionHistory` | 版本时间线，纯字符串数组 | ⭐ |
| `MiniWebServer` | 纯 Java ServerSocket 写的 HTTP 服务，看 `Handler.run()` | ⭐⭐ |
| `DeployStore` | 部署配置 + 示例站点 + 隧道配置片段 | ⭐ |
| `ReleaseLinks` | 5 个 APK / 3 仓库互链常量 | ⭐ |
| `ApkInstaller` | ACTION_INSTALL_PACKAGE + 未知来源授权 | ⭐⭐ |
| `PortProbe` | 两级端口探测，看 `probe()` | ⭐ |
| `AccessDoctor` | 5 类症状诊断树，看 `CASES` | ⭐ |
| `UiPrefs` | 全局观感，看 `load()` / `sp()` / `density()` | ⭐⭐ |
| `BackupStore` | 备份白名单与脱敏边界 | ⭐⭐ |
| `SiteTemplates` | 模板正文在 `content(int)` | ⭐ |
| `UsageStore` | 事件时间线，看 `add()` | ⭐ |

---

## 6. 代码里几条「别踩」的规矩

1. **版本号只写在一个地方。** 界面里出现 `"v3.3.0"` 这种字面量就是 bug，
   一律读 `EngineInfo.VERSION`。`VersionScan` 会去核对系统实际装的版本。
2. **全屏覆盖层一定要有移除兜底。** 历史上黑屏就是这么来的。
   新增任何 `MATCH_PARENT` 的 overlay，都要写「结束回调 + 超时 postDelayed」两道。
3. **弹窗别叠弹窗。** `Sheet.addButton` 会自动 dismiss；
   要开子页先在回调里 `holder[0].dismiss()` 再开，否则两层遮罩叠成全黑。
4. **主线程不许联网。** `NetworkOnMainThreadException` 曾导致启动即闪退，
   网络请求一律丢线程 / 用缓存。
5. **别把密钥、内核二进制提交进仓库。** 源码包里只有 `.java` / `.md` / 图标。
6. **所有 IO 都要 try/catch。** 国产 ROM 各种不给读，失败要退化成「未知」而不是崩。

---

## 7. 构建与自检（照抄即可）

```bash
cd /data/workspace/unified_build
bash build.sh                                             # 主包
UNIFIED_LIBS_ABI=all OUT_SUFFIX=-allabi bash build.sh      # 兼容包

# 看签名 / 版本 / 权限
$BT/apksigner verify --verbose ../UnifiedLauncher-v4.0.7.apk
$BT/aapt dump badging ../UnifiedLauncher-v4.0.7.apk | head -6
```

构建脚本做了什么（顺序固定）：
`make_icon.py 画图标 → aapt2 compile 资源 → javac 编全部 java → d8 转 dex
→ aapt2 link 成 base.apk → 塞内核 → zipalign → apksigner v1/v2/v3 签名`。

---

## 8. 我改坏了怎么办

- 编译报错：先跑 `javac -bootclasspath android.jar -d /tmp/classes $(find src -name '*.java')`
  单独看 Java 语法错，比跑完整构建快得多。
- 界面黑屏 / 点不动：99% 是某层 overlay 没移除，搜 `addView(...MATCH, MATCH)`
  检查有没有对应的 `removeView` 和超时兜底。
- 弹窗文字被切：看 `Sheet` 的内容区高度是不是写死了 `dp(320)`，
  v4.0.7 起改成按屏幕高度动态算。
- 版本号对不上：读 `VersionScan.run(this).report`，它会把代码版本、
  系统已装版本、两个模块版本并排列出来。

---

*这份指南和 `package-info.java`、源码里的「【新手导读】」注释是一套。
改了架构记得顺手更新这里。*


---

## 9. v4.0.8 创意功能速读（本地建站 / 一键部署）

**一句话**：`MiniWebServer` 是一个只用 `java.net.ServerSocket` 写出来的 HTTP 服务，
把手机上一个文件夹变成网站；公网访问靠已有的 frpc / cpolar 隧道，本 App 不提供服务器。

```
「🚀 一键部署」
   ├─ DeployStore.ensureDemoSite()   生成示例 index.html / style.css / api.sh
   ├─ MiniWebServer.start(root, port, lan, api, token)
   │     └─ accept 线程 → 每个连接一个 Handler 线程
   │           ├─ /api/health、/api/info     内置 JSON 接口
   │           ├─ /api/run?token=…&cmd=…    sh 脚本 → JSON（默认关 + token + 超时）
   │           └─ 静态文件（canonical 防穿越 + MIME + 目录索引）
   ├─ 本机 / 局域网预览
   └─ DeployStore.tunnelSnippets(port)  → 复制 frpc.ini / cpolar.yml 片段 → 进控制台发公网
```

**改端口 / 目录**去 `DeployStore`；**改网站内容**在 App 里点「✏️ 编辑站点文件」，
保存即生效（服务器每次请求都读文件，不用重启）；**加脚本模板**去 `SnippetRunner.templates()`。

四条安全底线（**别删**）：
1. 默认只绑 `127.0.0.1`
2. `/api/run` 默认关闭、带一次性 token、8 秒超时、32 KB 输出上限
3. 局域网模式（`0.0.0.0`）下 `/api/run` 强制 403
4. 静态路径 canonical 校验，杜绝 `../`

能力边界要如实讲：**跑不了 Node / Python / PHP / Docker / MySQL**（没有对应二进制），
也不承诺 7×24 保活（进程内普通线程，不是前台服务）。App 内「ℹ️ 能做什么 / 不能做什么」
页和 FAQ 第十七问都写了，别在注释或文案里把它吹成全能后端。


---

## 10. v4.0.9 三个真机 bug 的根因（改代码前先读这段）

**① 下载弹窗只有进度条、下载完不弹安装**

```
ApkDownloader.fetch()  每 256KB → progress(done,total)   ← 没有速度、没有阶段
        ↓
localDownload()  pb.setProgress(...)                     ← 只有一根条
        ↓
done(File) → Intent.ACTION_VIEW + content://             ← ROM 不认
             且 Manifest 没 REQUEST_INSTALL_PACKAGES     ← 系统直接拒绝
```

修法：`stats()` 每 400 ms 采样速度、`state()` 播报阶段；
`ApkInstaller` 走 `ACTION_INSTALL_PACKAGE` + `canRequestPackageInstalls()` +
`ACTION_MANAGE_UNKNOWN_APP_SOURCES` 授权引导；三个 Manifest 补权限。

**② 白底白字 + 弹窗底部裁半行**

```
input()  → android.R.drawable.edit_text（系统浅色九宫格）
         + setTextColor(0xFFE4F0FB)（浅蓝白）  ⇒ 白底白字

Sheet.MaxScroll 父容器 WRAP → 收到 heightSpec=UNSPECIFIED
         → ScrollView 把内容全部撑开 → Dialog 超高 → 底部被系统裁掉
```

修法：`input()` 自绘深色 `GradientDrawable`；
`MaxScroll.onMeasure()` 忽略传入 spec，改用
`MeasureSpec.makeMeasureSpec(max, AT_MOST)`。**这一行是裁切的根治，别删。**

**③ 公网打不开的两类根因（别混为一谈）**

| 现象 | 层 | 根因 |
| --- | --- | --- |
| 页面不存在 / Powered by ChmlFrp | 转发层 | 隧道没连上，或 `127.0.0.1:port` 上根本没有服务 → 用 `PortProbe` |
| -159 / `ERR_SSL_UNRECOGNIZED_NAME_ALERT` | 协议层 | 免费三级域名只有 HTTP，被用 `https://` 访问 → `AccessDoctor.forceHttp()` |

「先本机 127.0.0.1 能开，再谈公网」是所有排障的第一原则。
本 App 不提供服务器、节点、域名、证书，文案里别把它写成「一键公网部署免配置」。


---

## 11. v4.0.10 的两条设计约束（改代码前先读）

**① 观感不要再写死**

所有文字必须经过 `text()` / `mono()`（内部调 `UiPrefs.sp()`），
所有间距必须经过 `dp()` / `lp()`（内部调 `UiPrefs.density()`），
动效入口统一 `pulse()`（内部查 `UiPrefs.motion()`）。
新增页面时如果直接 `new TextView(this).setTextSize(14)`，
大字号模式在这一页就会失效——别这么写。

语义色用 `UiPrefs.OK / WARN / ERR / INFO`，不要用「成功也是蓝、警告也是蓝」。

**② 隐私边界不要放宽**

`BackupStore` 是**白名单导出**，新增字段前先问：它含令牌、配置内容、
日志正文、站点文件或用户私人路径吗？含就不导。
`UsageStore` 只记动作与结论，别把 `text` 参数换成日志正文。
`SiteTemplates` 的模板不许引用外部 CDN，离线也要能开。

**③ 断点续传的坏文件必须删**

`ApkDownloader.fetch()` 里三处校验失败都调了 `part.delete()`。
如果只抛异常不删，下次重试会带着坏断点继续 append，永远校验不过、
永远下不完。改这段时别把 `delete()` 优化掉。


---

## 12. v4.1.0 四条硬约束（改代码前先读）

**① 状态不要再画一次性快照**

任何「运行中 / 未运行」的 TextView 都必须持有引用，并在 `refresher`、
`onResume`、状态广播到达时刷新。直接 `addView(text(isRunning() ? ... : ...))`
就会复现「明明运行了却不显示」。跨进程一律走 `LiveState`，不要直接读
`FrpService.isRunning()`。

**② 观感只改 Design / Ui，不要在页面里写死颜色**

统一壳读 `Design.*`，两个控制台读各自 `Ui.*` 的 Aurora 静态色板与
`Theme.base()`。页面里出现 `0xFF111E30` 这类字面量，Aurora 就会破相。

**③ 弹窗按钮别再无条件 dismiss**

需要「运行 / 刷新 / 复制后继续看结果」的按钮一律用
`Sheet.addStickyButton()`。原来 `Sheet.add()` 写死 `d.dismiss()`，
是脚本运行器「没效果」的根因。

**④ 下载任务必须单例，观察者可替换**

`ApkDownloader` 按 URL 只许有一个后台 Task；所有回调通过 `emit()` 读
`t.cb`，不许把 TextView / Sheet 直接传进线程。弹窗关闭不取消任务，
只有用户点「取消下载」才停。分段文件损坏必须删除，否则永远续传坏数据。


---

## 13. v4.2.0 架构约定（改主界面前先读）

**① 不要再往一个 `root` 里堆东西**

`UiFrame` 提供 4 个页面容器：`uiFrame.page(UiFrame.TAB_HOME/SITE/TOOLS/ABOUT)`。
新功能先想清楚它属于哪一页，再往对应容器里加。首页只放
「公网地址 + 当前状态 + 最多 3 个主行动」，多一个都要有理由。
切页只切 `visibility`，不 `recreate()`、不重建 View。

**② 高级功能用 `foldGroup(key, title, labels, acts)`**

每组独立记忆展开状态（sp key 不同），默认收起。不要再把 27 个
`menuRow` 平铺，也不要一个大折叠包全部。

**③ 公网地址只能从 `PublicUrl` 取**

Cpolar 走本机 4040 API，ChmlFrp 走当前配置 + 面板缓存。
不要在 UI 里自己拼域名，也不要把 `127.0.0.1` / 内网段当公网地址。
ChmlFrp 配置里的域名**只是候选**，必须在文案里注明「以控制台
login / proxy 成功为准」。刷新入口统一 `refreshPublicUrls()`。

**④ 后端识别只识别，不执行**

`BackendAdvisor` 只看扩展名与特征文件，输出「是什么 + 怎么办」。
App 内置只有 MiniWeb 和 `/system/bin/sh`，**不内置任何语言运行时**，
文档与 UI 都不许写「支持运行 Python / Java / Go」这类话。
任意语言后端的正确答案是「它自己监听端口 → 隧道转发端口」，
入口是 `externalServiceHub()`。

**⑤ 异步任务都要能停**

`deployTicker` / `statsTicker` / 站点状态弹窗的 tick 都在
`onDestroy` 或 `OnDismissListener` 里 `removeCallbacks`。
端口探测 / 公网地址刷新一律丢子线程，主线程不许做网络 IO。


---

## 14. v4.3.0 液态玻璃 Dock（改底栏前先读）

**① 五个包各有一份同款 `GlassDock.java`**

```
unified_repo/src/net/lyu323/unified/GlassDock.java       统一壳
unified_repo/src/net/lyu323/unified/chm/GlassDock.java   内嵌 ChmlFrp
unified_repo/src/net/lyu323/unified/cpo/GlassDock.java   内嵌 Cpolar
github_repo/src/net/lyu323/chmlfrp/GlassDock.java       独立 ChmlFrp
cpolar_gh/src/net/lyu323/cpolar/GlassDock.java          独立 Cpolar
```

五份**只差 package 行**，逻辑完全一致。改效果时**五份都要改**
（或重新从 `GlassDock.java.tpl` 生成），否则 5 个 APK 会不一样。

**② 触摸为什么这么写**

`DockFrame.onInterceptTouchEvent`：
- `DOWN` 返回 `false` → 子 View 的普通点击仍生效，同时 `postDelayed` 长按面板
- `MOVE` 超过 12dp 才返回 `true` 接管 → 跟手 + 拉长 + 吸附
- 拦截后子 View 收到 `CANCEL`，不会重复触发 click；`UP` 由 `springTo()`
  统一调用 `acts[nearest].onClick()`

不要改成「DOWN 就拦截」，那会吃掉所有普通点击。

**③ 中间＋不在吸附候选里**

`items[]` 只有 4 个 Tab，`nearest()` 只遍历它。＋ 是 `quickPlus()`
生成的悬浮按钮，**不进 items**，所以拖拽天然跳过、吸附到两侧最近图标。
这正是文档第 5 条要的效果，不需要额外写「跳过加号」的分支。

**④ 如实边界，别写过头**

放大是「把图标按倍率重绘」，彩边是「RGB 三次错位描边」，
都**不是** `backdrop-filter` / WebGL 的实时像素折射；不需要 Root /
LSPosed / 系统 API。文档、README、FAQ、UI 文案都不许写成「真实折射」。

**⑤ 父容器必须允许超出**

`UiFrame` 的 `root`、4 个控制台的 `root`、外壳 `shell`、`DockFrame`
都设了 `setClipChildren(false)`，页面底部留白 92dp。新增页面时别把
这些去掉，否则水滴透镜冒不出胶囊上缘。


---

## 15. v4.3.1 布局修复（改玻璃 Dock 前必读）

**透镜为什么挂在 decor 上，而不是 DockFrame 里？**

FrameLayout 里放一个 `MATCH_PARENT × MATCH_PARENT` 子 View，而父是
`WRAP_CONTENT` 时，测量规格是 `AT_MOST 全屏`，子会把父**撑成整屏高**。
v4.3.0 就是这么把底栏撑爆的：内容区被挤成 0 高、Tab 看似置顶、
`getHeight()` 拿到整屏高让水滴变成巨柱。

现在 `LensView` 由 `wrap()` 加到 `Activity.getWindow().getDecorView()`
的全屏 overlay，不参与底栏测量；触摸点用 `decorXY()` / `decorX()`
从 DockFrame 局部坐标换算过去。改代码时**不要把 lens 再 addView 回
DockFrame**。

**另外两个容易踩的坑**

- 调用处 `root.addView(view)` 不带 LayoutParams 时，会用默认 params
  **覆盖** view 自己设的 margin。所以 14dp 悬浮留白挂在 `outer → shell`
  这一层，别直接设到会被 addView 的那个 View 上。
- 透镜半径基准固定 58dp，**永远不要**用 `getHeight()` 之类随父容器
  浮动的数值去算，否则任何布局异常都会把它放大成巨柱。


---

## 16. v4.3.2 触摸计时与多语言终端（改底栏 / 加功能前读）

**为什么长按计时必须放 `dispatchTouchEvent`？**

`onInterceptTouchEvent` 的 `DOWN` 返回 `false` 后，事件交给子 View，
之后的 `UP` **不会再经过父 View 的 `onTouchEvent`**（子 View 消费了点击）。
所以在 `onIntercept` 里 `postDelayed`、在 `onTouchEvent` 里
`removeCallbacks` 是错的 —— 计时器没取消，普通点击半秒后照样弹面板。

`dispatchTouchEvent` 是分发起点，完整事件序列都会先经过它。把
「DOWN 发 / UP+CANCEL 收」都放这里才可靠。改触摸逻辑时别把计时
挪回 `onIntercept`/`onTouchEvent` 的某一侧。

**透镜为什么只在拖拽时显示？**

`DOWN` 立刻 `show()` 会让每次点 Tab 都闪一下水滴。文档②的「按住冒出」
在 Android 上用「按住并拖动」近似：MOVE 超过 12dp 才 `show()`，
`DOWN` 先 `hide()`。长按（560ms 无拖动）留给参数面板，两者不打架。

**`LangTerminal` 的边界，别写过头**

- `exec()` 真跑的是 `/system/bin/sh -c`，其它语言靠 `command -v` 探测，
  **探测不到就给方案，不要假装执行**。
- 不内置任何语言运行时、不联网下载二进制、不提权。
- 「下载扩展包」只是生成包管理器命令 + 打开官方站点。
- 检测和运行都在子线程，15 秒 watchdog `destroy()`，输出
  `runOnUiThread` 回主线程 —— 别改成主线程跑进程。
- 5 份 `LangTerminal.java` 与 5 份 `GlassDock.java` 一样只差 package，
  改逻辑要同步 5 份（或从 `.tpl` 重新生成）。


---

## 17. v4.3.3（改底栏 / 终端 / 更新弹窗前读）

**底栏为什么没有长按了？** 用户明确要求去掉。现在 `DockFrame` 里
**没有** `longPress` Runnable，也没有 `postDelayed`。`dispatchTouchEvent`
直接 `super`。参数面板入口只剩「工具 → 外观与偏好」与底栏「＋」菜单。
别再把计时器加回来 —— 普通点击时 DOWN 返回 false，子 Tab 消费事件后
UP 不回父 View，任何「在 A 处 post、在 B 处 remove」的写法都会误触发。

**`LangTerminal` 的三种模式** 在 `MODE_NAMES` 里。`resolve(raw, L, found,
custom, mode)` 是关键：把 `pip install flask` 这类命令按探测到的运行时
改写成**可执行的绝对路径形式**（QPython 用 `qpython.sh qppyi.py`）。
改这个函数时保持「没探到运行时就原样执行、错误如实回显」，不要伪造成功。

**不要试图内置 CPython / Node / JVM**：纯 Java APK 做不到，且有 Android
执行限制。`Termux` 通道只是**可选**，用官方 `RUN_COMMAND` Intent，默认关。

**`UpdateVariants` 的资产名**用 `UnifiedLauncher-%s.apk` 这种模板，
`%s` 由远端 `info.tag` 替换 —— 别写死版本号，否则下个版本就 404。
`installedAbis()` 打开 `getPackageCodePath()` 数 `lib/<abi>/` 目录判断
已装包型；`isArm64()` 只决定「推荐」徽章，不阻止用户选另一个包。

三份模板（`GlassDock.java.tpl` / `LangTerminal.java.tpl` /
`UpdateVariants.java.tpl`）各生成 5 份 Java，改逻辑要同步 5 份。


---

## 18. v4.3.5 · 移除清单（改底栏前必读）

**这一节是「不要再加回来」的清单。**

已删除，别再引用：

- `LangTerminal.java`（5 份）与所有 `LangTerminal.show(...)` 入口
- 水滴透镜类、抓屏放大、长按计时器、拖拽吸附、过冲弹簧、RGB 色散
- 参数面板方法与整套偏好读写

现在 `GlassDock.java` 只有 271 行，对外只暴露 4 个方法：

| 方法 | 用途 |
| --- | --- |
| `wrap(c, inner, items, acts, onPlus, onSwitch)` | 把 tab 栏包成悬浮胶囊 |
| `selectedPill(c)` | 选中项的浅灰小胶囊 |
| `quickPlus(c, names, actions)` | 中间＋的快捷菜单 |
| `mint()` / `faint()` | 取色 |

关键约束：`DockFrame` **不 setClickable、不覆写任何触摸方法**，
DOWN/MOVE/UP 全部交给 tab 子 View。一旦在这里加拦截或计时器，
「按住冒出东西盖住内容」的问题就会回来。

三份模板各生成 5 份 Java（只换 package），改逻辑要同步 5 份。



---

## 19. v4.3.6 · ConsoleFrame（改控制台 UI 前必读）

**四个控制台共用一份骨架。** 内嵌 chm/cpo 在 `unified_repo`，独立 chm/cpo 在
`github_repo` / `cpolar_gh`，四份 `ConsoleFrame.java` 只有 package 不同，
改逻辑记得同步 4 份。

`ConsoleFrame.build(c)` 返回 `Frame`，暴露 6 个槽位：

```java
ConsoleFrame.Frame cf = ConsoleFrame.build(this);
pages = cf.scrolls;                 // 让旧 switchPage() 继续切 visibility
cf.appBarSlot.addView(header());    // 顶部标题栏
buildPage(i, cf.pages[i]);          // 或 c0.addView(statusCard(), ...)
cf.actionSlot.addView(bottomBar()); // 启动/停止
cf.navSlot.addView(GlassDock.wrap(...));
setContentView(cf.root);
```

**三条硬约束**：

1. **切页不重建 View**。`Frame.select(i)` 只切 `scrolls[k].setVisibility(...)`，
   绝不 `removeAllViews()`。状态卡、输入框、日志、计时器都在各自 ScrollView 里，
   切回来必须还在。
2. **不要给 `bottomBar()` 再设背景**。`actionSlot` 已经是一张 Aurora 玻璃卡，
   双层的旧深蓝条已删；`tabBar()` 的背景会被 `GlassDock.wrap` 清成透明，
   也不用自己画。
3. **色板只从 `ConsoleFrame` 取**。`BG / CARD / CARD_HI / TEXT / MUTED /
   ACCENT / FAINT / LINE` 与统一 `Design` 逐值一致；需要新组件用
   `card() / section() / row() / pageTitle() / pageSub() / tip()`。

旧页面继续走 `Ui.*`：`section()` 与 `card()` 已对齐 Aurora，21 套主题机制保留。


---

## 20. v4.3.7 · 下载通知与文档详情（改之前必读）

### DownloadNotify（5 份）

```
Activity 下载弹窗 ──attach(mirror)──┐
                                    ├─→ DownloadNotify.INTERNAL ─→ 通知栏
通知按钮 Receiver ──resume──────────┘        └─→ mirror（弹窗，可空）
                                             └─→ ApkDownloader.start()
```

- `INTERNAL` 是**唯一观察者**，弹窗只是 `mirror`。关弹窗 `detach` 后下载与通知继续。
- 通知三个 action 走 `PendingIntent.getBroadcast` → `DownloadNotify$Receiver`
  （Manifest 里 `exported=false` 注册，action 前缀 `包名.DLN.`）。
- `ApkDownloader.snapshot(url)` 不打断任务读 `{done,total,speed,eta}`。
- 注意：在匿名 `Callback` 内部调本类静态方法必须写全限定
  `DownloadNotify.progress(...)`，否则会被解析成接口的 `progress(long,long)`。

### AppDocs（5 份）

`AppDocs.show(c)` 是唯一文档详情页，`AppDocs.entry(c)` 是设置页第一行的入口行。
`about()` / `aboutDialog()` 只保留「打开文档详情 / 免责声明 / 域名清单」三个按钮。

**别再把长说明塞回设置页**：要加文档就改 `AppDocs.sections()`，一次改 5 份模板。

### 4 份 Ui.java

已从 chm 独立版生成 4 份（只换 package）。改组件请改模板思路：**4 份同步改**，
否则 cpo 又会和 chm 长得不一样。
