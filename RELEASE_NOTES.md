# 统一隧道启动器 v4.0.5 · 修「点完免责声明后全屏黑屏」

## 结论

**修复了安装新版本首次打开时，免责声明盖住 3D、点「同意」后全屏黑屏（无闪退）的问题。**
根因不是崩溃，是 v4.0.4 的 3D 启动容器播完没被移除，留了一层全屏黑 FrameLayout
盖住主界面。同时把「免责声明与 3D 互相覆盖」改成两者依次出现，并给三处启动层
都加了超时看门狗，任何异常都不会再残留覆盖层。

同包名可直接覆盖升级，令牌 / 配置 / 主题全部保留。

- 仓库：https://github.com/lyu323/unified-launcher
- Release：https://github.com/lyu323/unified-launcher/releases/tag/v4.0.5
- 历史归档：https://github.com/lyu323/unified-launcher/releases/tag/archive
- FAQ：https://github.com/lyu323/unified-launcher/blob/main/FAQ.md
- 任务清单：https://github.com/lyu323/unified-launcher/blob/main/TASKS.md

## ① 黑屏根因（确定性）

v4.0.4 把 `UnionSplash` 从 `extends View` 改成 `extends FrameLayout` 薄包装，
内部放 `SplashStage`，留下三个叠加问题：

| # | 问题 |
| --- | --- |
| ① | `UnionSplash` 自己 `setBackgroundColor(0xFF04070F)`，是 `MATCH_PARENT` 全屏黑底 |
| ② | 构造里 `s.start(null)` —— 播放结束回调传了 **null**，没人移除这个容器 |
| ③ | `SplashStage.finish()` 只把自己 `setVisibility(GONE)`，不动父容器 |

1.5 秒动画播完，内部舞台隐藏，但黑色 FrameLayout **永远留在统一壳 `frame`
里盖住 ScrollView 主界面**。免责声明是另一个 Window 的 Dialog，层级更高所以
能显示在黑层之上；点「同意」后 Dialog dismiss，剩下那层黑底就是截图里的
全屏深蓝黑。全程没有异常，所以不闪退、崩溃日志里也查不到。

同类隐患还有两处：`SplashStage.finish()` 自己先淡出 300ms 会先露出父容器黑底；
`Transition.enter()` 把 `decorView` 设成 `alpha=0` 再动画回 1，若被 Dialog /
权限弹窗打断停在 0，整个界面全透明 → 也是黑屏。

## ② 修复

**启动层改由容器统一收尾**：`SplashStage.finish()` 去掉自身淡出 + `GONE`，
直接回调 `onDone`，由外层容器淡出并**把自己整个从 parent 移除**；
`onDone == null` 时走 `dismissSelf()` 兜底。`start()` 额外挂
`DURATION+600ms` 超时强制 `finish()`，防止 `onAnimationEnd` 因窗口失焦没回调。

**`UnionSplash` 去黑底 + 自移除 + 双保险**：不再设背景色（夜空由舞台
`onDraw` 铺满画），`s.start(removeSelf)` 结束时摘掉自己，再加 2400ms
`postDelayed` 兜底。即使所有回调都失效，也不留任何全屏绘制层。

**免责声明与 3D 不再同时出现**：首次启动只弹免责声明、不加载 3D；
点同意、Dialog 完全消失后（延迟 140ms）再补播 3D。已同意过的启动直接播 3D。
两条路径都走同一个 `maybePlaySplash()`，3D 保留但不再被弹窗盖住。
chm / cpo 两个控制台同步，用 `pendingFirstSplash` + `playSplashOnce()` 保证
只补播一次，设置页手动重看声明不会莫名放动画。

**三处看门狗**：统一壳 2400ms；chm/cpo 的 `ov` 2600ms 无条件 `removeView`
（`ov` 是 clickable 全屏层，残留会挡住点击）；`Transition.enter()` 700ms
后无条件把 `alpha / scale / translation` 复位成 1/1/0。

**顺手修的流程漏洞**：统一壳点「查看域名清单」时 `Sheet.addButton` 会自动
dismiss 免责声明，但 `disclaimerAgreed` 没写 —— 等于没同意也能进主界面。
现在看完清单点「知道了」会延迟 140ms 重新弹声明（避开两个 Sheet 叠加的
双层遮罩问题）。声明标题与「三个开源仓库」里写死的 `v4.0.1` 改成读
`BuildInfo.VERSION`。

## ③ 启动路径验收

| 场景 | 期望 |
| --- | --- |
| 全新安装 / 清数据 | 只弹声明（无 3D）→ 同意 → Dialog 消失 → 3D 1.5s → 自动移除 → 主界面可交互 |
| 覆盖升级（已同意） | 直接 3D 1.5s → 自动移除 → 主界面可交互 |
| 设置里关掉 3D / 低端机 | 不挂任何覆盖层，直接主界面 |
| 首次点「查看域名清单」 | 清单关闭后重新弹声明，未同意不能进主界面 |
| 动画被 Dialog / 权限弹窗打断 | 看门狗超时移除，`Transition` 复位，不黑屏 |
| 点 3D 跳过 | 立即移除覆盖层，可点击下面主界面 |

## ④ 校验与边界

- javac **677 classes** → d8 → aapt2 → zipalign → **v1/v2/v3 签名全过**
- `aapt badging`：`net.lyu323.unified` · **v4.0.5 / versionCode 6** · minSdk 23 / targetSdk 35
- 安装包仍约 **29 MB**（v4.0.4 的瘦身成果保留），5 个 deflate ELF 内核
- 图标 22 个资源；权限仍 **7 项无新增**；`extractNativeLibs="true"`
- **没有真机**：完成本地全量编译、签名、静态断言，未做真机联网起隧道
- 首次启动现在会多等约 1.6 秒（声明 → 3D → 主界面）；不想要动画可在设置里关

## ⑤ 每轮都会同步 GitHub

已固化流程：`main` 推送 → `v4.0.5` tag → 正式 Release（APK / 源码 / 说明）
→ 归档 Release 追加资产 → 校验 `releases/latest` 与匿名可访问。不用再提醒。
