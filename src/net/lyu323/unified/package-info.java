/**
 * 【新手导读 · 根包】统一壳（Unified Launcher）。
 *
 * 整个 App 的结构可以想象成一栋楼：
 *
 * <pre>
 *   UnifiedActivity        ← 你打开 App 第一眼看到的「大厅」
 *     ├── engineCard(true)  → ChmlFrp 引擎卡片
 *     ├── engineCard(false) → Cpolar  引擎卡片
 *     └── 一堆 Sheet 弹窗   → 日志中心 / 健康分 / 版本自检 / ...
 *
 *   chm/MainActivity  ← 点卡片进去的「ChmlFrp 控制台」（四页 UI）
 *   cpo/MainActivity  ← 点卡片进去的「Cpolar  控制台」（四页 UI）
 *
 *   chm/FrpService    ← 真正跑 libfrpc.so 的后台服务
 *   cpo/CpolarService ← 真正跑 libcpolar.so 的后台服务
 *
 *   BuildInfo         ← 全 App 唯一版本号来源
 *   chm/EngineInfo    ← ChmlFrp 模块自己的版本 / 能力清单
 *   cpo/EngineInfo    ← Cpolar  模块自己的版本 / 能力清单
 *   VersionScan       ← 运行时「自动识别」装了什么包、有哪些 ABI
 * </pre>
 *
 * 一句话记住数据流：
 * 「界面只读常量类 → 常量类不碰 Android → 服务只管跑内核」。
 * 想改版本号去 {@link net.lyu323.unified.BuildInfo}；
 * 想改某个引擎的介绍去各自的 EngineInfo；
 * 想加一个弹窗，照着 UnifiedActivity 里任意 xxx() 方法抄一份即可，
 * 弹窗容器统一是内部类 Sheet，不用自己写 Dialog。
 *
 * 构建方式：见仓库根目录 CODE_GUIDE.md 与 build.sh。
 */
package net.lyu323.unified;
