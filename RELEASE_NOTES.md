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
