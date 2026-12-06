# v4.3.2 · 点击误触修复 + 深色面板 + 多语言终端（5 个 APK 统一）

## 真机截图反馈

图79：底栏「＋」与工具页按钮「进入 ChmlFrp 控制台」断行被裁。
图80：参数面板是系统白底，薄荷 / 浅灰文字几乎看不见。另反馈
「一点击底部导航栏就弹出 dock 参数面板」。

## 三个根因与修复

| 现象 | 根因 | 修复 |
| --- | --- | --- |
| 点一下就弹参数面板 | 长按计时在 `onInterceptTouchEvent` 的 DOWN `postDelayed`，`UP` 被子 Tab 消费后不回父 `onTouchEvent`，`removeCallbacks` 没执行 | 计时改到 `dispatchTouchEvent` 成对收发 |
| 点一下闪透镜 | DOWN 就 `lens.show()` | DOWN `hide()`，MOVE 超 12dp 才 `show()` |
| 面板白底字看不清 | 系统浅色 AlertDialog + 深色 Aurora 亮色文字 | 自定义 View 与 window 铺 `0xFF0E1622` 深蓝玻璃底、薄荷描边、按钮染色；＋ 菜单同步深色化 |

按钮断行：`btn()` 全局单行 + 末尾省略 + 长文案降字号，文案缩短。

## 新增 💻 多语言终端

- 10 种语言切换：Shell / Python / Node.js / Go / Java / C / C++ / Rust / PHP / Ruby
- 子线程 `command -v` 探测本机运行时，明确显示「可直接跑 / 给方案不假装跑」
- `/system/bin/sh -c` 用 `ProcessBuilder` 真跑，stdout+stderr 合并、15 秒超时 destroy
- 示例命令 / 最近 20 条历史 / 复制输出 / 清空
- 扩展包：pip / npm / go get / pkg / gem / composer / cargo / mvn 命令模板，
  每语言 5 个常用库 chip，官方下载/文档入口
- 入口：统一壳「工具 → 外观与偏好」+ 底栏「＋」；四个控制台底栏「＋」

**如实边界**：不内置 Python / Node / JVM / Go / C 编译器 / Docker / MySQL，
不联网下载二进制、不提权，识别 ≠ 执行。要本机跑多语言请装 Termux，
或把服务放局域网/服务器再用隧道映射端口。

## 覆盖与校验

| APK | 版本 |
| --- | --- |
| 统一主包 + 全 ABI 包 | **v4.3.2 / 16** |
| ChmlFrp arm64 + allarch | **v3.6.2 / 26** |
| Cpolar 单包 | **v1.7.2 / 14** |

`GlassDock.java` 与 `LangTerminal.java` 各 5 份同模板生成（只换 package）。
三仓库 javac 1060 / 374 / 289 classes，5 个 APK v1/v2/v3 签名，静态断言全过。

**仍无真机验证**：装上先点一下底栏（不应弹面板、不应闪透镜），
再按住拖动看水滴，最后进终端跑 `echo hello` 与切换语言。

液态玻璃本身仍是 Canvas 近似，非系统级 backdrop 折射，不需要 Root / LSPosed。
每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档）。

# v4.3.1 · 液态玻璃底栏布局修复（5 个 APK 统一）

## 真机截图反馈

统一壳与 ChmlFrp 独立控制台装上 v4.3.0 后：底栏"跑到顶部"、
页面主体一片空白、按住拖出的水滴透镜被拉成贯穿屏幕的巨柱。

## 根因

`LensView` 是 `MATCH_PARENT × MATCH_PARENT` 子 View，放进
`WRAP_CONTENT` 的 `DockFrame`（FrameLayout）→ 父被撑到整屏高：

| 现象 | 原因 |
| --- | --- |
| 底栏看似置顶 + 大圆角空框 | 底栏容器占满全屏，Tab 条画在其顶部 |
| 内容区全空 | `weight=1` 的内容区被挤成 0 高 |
| 水滴巨柱 | `itemH = getHeight()` 是整屏高，`baseRy = itemH*0.62` |

## 修复

1. LensView 挂 **Activity decor 全屏 overlay**，不参与底栏测量；
   触摸点用 `decorXY()` / `decorX()` 换算（含弹簧吸附目标点）。
2. 透镜基准**固定 58dp**，不再读 `getHeight()`。
3. **外层透明容器**保住 14dp 悬浮留白（`addView` 不带 params 会覆盖
   子 View 自带 margin）。
4. AppBar 按 `status_bar_height` 加顶部 padding，避开挖孔/状态栏。
5. 独立控制台副标题写死 `v3.3.0` / `v1.3.0` → 改读 `AppInfo.VERSION`；
   历史 section 标题中性化。

## 覆盖

| APK | 版本 |
| --- | --- |
| 统一主包 / 全 ABI 包 | **v4.3.1 / 15** |
| ChmlFrp arm64 / allarch | **v3.6.1 / 25** |
| Cpolar 单包 | **v1.7.1 / 13** |

5 份 `GlassDock.java` 从同一模板重生成（只换 package）；
`UiFrame` 状态栏留白作用于统一壳两包；副标题动态化作用于两个独立控制台。

## 校验与边界

- 三仓库全量 javac + 5 个 APK v1/v2/v3 签名
- 静态断言：decor overlay / 固定 58dp / outer 容器 / 动态副标题 /
  AppBar 状态栏留白 / 五份类一致
- **仍无真机验证**：装上先确认底栏回到屏幕底部、内容区有内容，
  再按住拖一下看透镜大小与吸附手感
- 液态玻璃本身仍是 **Canvas 近似**，不是系统级 backdrop 折射，
  不需要 Root / LSPosed；抖音短链只返回页面壳，实现依据是你给的文档
- 每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档）
# 统一隧道启动器 v4.3.0 · 液态玻璃底栏（5 个 APK 全量同步）

## 先说链接

`https://v.douyin.com/DRn5mFFTgTc/` 抓取只返回页面壳
（「在抖音记录美好生活」）和 `Loading CSS chunk failed`，**取不到视频正文**。
所以这一轮全部按你提供的拆解文档（五件事 + 开发规划 + 参数面板）实现，
没有凭空补细节。

## 技术边界（如实）

文档里的 `backdrop-filter` / WebGL Shader / SVG 滤镜是前端方案，
LSPosed / `UIGlassEffect` 是系统级方案。我们是纯 Java Canvas 的 Android View，
**拿不到底层已绘制像素做实时折射**，做的是等价观感：半透明玻璃层 +
RGB 三通道错位描边（彩边）+ 图标放大重绘 + 左上高光弧 + 柔和阴影。
零第三方依赖、**不是系统级实时折射**、不需要 Root / LSPosed / 系统 API、minSdk 23 可用。

## 五件事

| # | 效果 | 实现 |
| --- | --- | --- |
| ① | 悬浮胶囊：不贴底、四周留空、内容滚动透出、选中项薄荷图标 + 浅灰小胶囊 | `GlassDock.wrap()` 外壳 `0xCC101827` / 26dp 圆角 / 14dp 左右留空；页面底部 padding 92dp；`selectedPill()` |
| ② | 按压水滴透镜：超出胶囊上缘，松手缩回 | `LensView` 贝塞尔 Path 上尖下圆，DOWN 弹出、UP/CANCEL 隐藏 |
| ③ | 光学：放大、彩边、高光、阴影 | 图标按 `zoom%` 放大重绘；红/绿/蓝三次错位描边；`RadialGradient` + 高光弧 + 阴影 |
| ④ | 跟手 / 快速滑动拉长 / 过冲弹簧吸附到最近图标并切页 | `onInterceptTouchEvent` DOWN 不拦截、MOVE 超 12dp 接管；速度→`stretch`；`ValueAnimator + OvershootInterpolator(1.55)` |
| ⑤ | 中间＋仅点击，拖拽跳过、吸附到两侧 | `quickPlus()` 悬浮按钮，**不在 `items[]` 候选里**，拖拽天然跳过 |

**参数面板**：长按底栏 / 外观页 / ＋菜单进入，5 个模块独立开关 +
透镜大小(100~170%) / 放大(110~200%) / 彩边(0~100) / 刚度(120~400)
四个 SeekBar + 恢复默认。`isLowRamDevice()` 或 `maxMemory < 128MB`
默认关光学，可手动开。

## 覆盖范围

| APK | 版本 |
| --- | --- |
| 统一主包 / 全 ABI 包 | **v4.3.0 / 14** |
| ChmlFrp arm64 / allarch | **v3.6.0 / 24** |
| Cpolar 单包 | **v1.7.0 / 12** |

统一壳 `NavBar` 委托 `GlassDock.wrap`；两个内嵌控制台 + 两个独立控制台
各带一份同款 `GlassDock.java`（5 份，只换 package）。`UiFrame` 补
`clipChildren(false)`、页面底部 92dp、去掉贴底硬分隔线。

## 校验与边界

- 三仓库全量 javac：统一壳 **993 classes** / chm **352** / cpo **267**
- 5 个 APK 均 v1/v2/v3 签名；统一两包 dex 完全一致；权限 8 项不变
- **没有真机验证**：本地编译、5 包签名与静态断言都过了；透镜冒出上缘
  是否被 ROM 父容器裁剪、触摸拦截与过冲手感建议装一次确认
- 本 App 不提供任何服务器、节点、域名或证书
- 每轮同步 GitHub（三仓库 main + tag + 正式 Release + 归档），不用提醒
