package net.lyu323.unified;

/**
 * v4.0.2 版本历史：把散落在三个仓库 / 多次 Release 的迭代整理成一页。
 * 历史 APK 与各版本源码 zip 统一挂在 archive Release，避免逐个翻旧 Release。
 */
public final class VersionHistory {
    private VersionHistory() {}

    public static final String ARCHIVE =
            "https://github.com/lyu323/unified-launcher/releases/tag/archive";
    public static final String CHM_REPO = "https://github.com/lyu323/chmlfrp-launcher";
    public static final String UNI_REPO = "https://github.com/lyu323/unified-launcher";

    /** 版本|时间|要点|归档锚点 */
    public static final String[] ENTRIES = {
        "ChmlFrp 初版|2026-11-22|真编译 APK；OAuth+PKCE、/tunnel_config、前台服务、实时日志|chmlfrp-early",
        "ChmlFrp v2.0|2026-11-22|修 error=13；四页导航、状态卡、配置自检|chmlfrp-v2",
        "ChmlFrp v2.1|2026-11-22|修 --strict-config；内核徽章、守护代次、预检|chmlfrp-v2",
        "ChmlFrp v2.2|2026-11-22|隧道与流量卡、速度换算、60 秒曲线|chmlfrp-v2",
        "ChmlFrp v2.7|2026-11-23|第 21 套 OriginOS 玻璃、通知栏可运行、四层架构|chmlfrp-v2",
        "ChmlFrp v2.8|2026-11-23|多隧道、其他登录、免责声明、隐藏后台|chmlfrp-v2",
        "ChmlFrp v2.9|2026-11-23|隧道解析兼容、设备实时信息、联系作者 QQ|chmlfrp-v2",
        "ChmlFrp v3.0 / v3.0.1|2026-11-23|QQ 直达加好友页、修守护自杀循环、删自动复制|chmlfrp-v3",
        "ChmlFrp v3.1.0|2026-11-24|接 GitHub 检查更新、两仓库互链|chmlfrp-v3.1.0",
        "ChmlFrp v3.2.0|2026-11-24|包名 net.lyu323.chmlfrp、更新缓存、内联 MIT|chmlfrp-v3.2.0",
        "ChmlFrp v3.3.0|2026-11-24|App 内本地下载、启动自动检查、3D 启动特效|chmlfrp-v3.3.0",
        "统一隧道 v4.0.0|2026-12-05|两引擎合体成一个 APK；6 个内核 so；双控制台原样保留|unified-v4.0.0",
        "统一隧道 v4.0.1|2026-12-06|修启动闪退（主线程网络）；CrashLog、预检、日志隔离、全新壳|unified-v4.0.1",
        "统一隧道 v4.0.2|2026-12-06|修通知正文越界；通知体检 / 冲突自检 / 兼容报告 / 历史归档|unified-v4.0.2",
        "统一隧道 v4.0.3|2026-12-06|全新图标（自适应）；令牌机制说明；浏览器登录辅助；内核体检；连接测试与通知栏延迟字段；修弹窗与头部 UI|unified-v4.0.3",
        "统一隧道 v4.0.4|2026-12-06|APK 从 95MB 瘦到 ~31MB（内核压缩）；修连接测试线程崩溃；统一 3D 启动与切换动画；图标重设计；玻璃弹窗防透字；健康分/延迟波形/配置快照|unified-v4.0.4",
        "统一隧道 v4.0.5|2026-12-06|修首次启动点完免责声明全屏黑屏（3D 容器未移除）；声明与 3D 不再互相覆盖；启动层双保险自移除；过渡动画复位兜底|unified-v4.0.5",
        "统一隧道 v4.0.6|2026-12-06|主包仅 arm64-v8a（下载 29MB→12MB、安装后 62MB→41MB）并发布全 ABI 兼容包；打开先播 3D 再弹免责声明；存储占用说明页；启动动画 4 样式/3 时长/跳过按钮；4 色强调色；运行时长实时显示|unified-v4.0.6",
        "统一隧道 v4.0.9|2026-12-06|修下载：实时网速/百分比/已下大小/剩余时间/阶段播报，下载完用 ACTION_INSTALL_PACKAGE + 未知来源授权引导真正拉起系统安装；修白底白字输入框与弹窗内容裁切（ScrollView 高度改 AT_MOST）；主界面新手重构（常用四宫格+更多功能默认折叠+首次引导）；新增本地端口探测与公网访问排障（页面不存在 / ERR_SSL_UNRECOGNIZED_NAME_ALERT / -159 改用 http）；三仓库同步|unified-v4.0.9",
        "统一隧道 v4.0.10|2026-12-06|UI 全局观感系统（字号/密度/动效一处设置全 App 生效、语义状态色、首屏状态总览卡、分区层级与弹窗步骤指示）；新增设置备份恢复、站点模板库、本机使用记录、下载断点续传、端口速查与改端口；引导扩到 5 步；三仓库同步|unified-v4.0.10",
        "统一隧道 v4.1.0|2026-12-06|真机反馈六连修：① 状态总览/部署弹窗/引擎卡改实时刷新 + 跨进程广播与端口探测（明明运行却显示未运行）；② 全套 UI 推倒重来为 Aurora 设计语言（统一壳 + 两个控制台 + 内嵌控制台），主界面改品牌条 + 状态卡 + 行式菜单；③ 控制台 header 同时显示自身版本与统一版本，EngineInfo 与 GitHub 线上仓库对齐并加线上核对入口；④ 脚本运行器改 sticky 按钮不再自动关窗，输出保留/防重复/耗时退出码；⑤ 站点启动前端口占用预检、状态与日志实时刷新、文件浏览器；⑥ 下载任务单例化（关弹窗不重下）+ 4 连接分段并发加速|unified-v4.1.0",
        "统一隧道 v4.3.0|2026-12-06|液态玻璃底栏 5 个 APK 全量同步：按用户提供的酷安 Dock 拆解文档实现①悬浮胶囊（半透明透出/四周留空/选中浅灰小胶囊）②按住冒出超出胶囊上缘的水滴透镜③RGB 错位彩边+图标放大重绘+高光阴影④跟手/快滑拉长/OvershootInterpolator 过冲弹簧吸附切页⑤中间＋仅点击、拖拽跳过吸附到两侧；新增 5 份 GlassDock.java 与长按参数面板（5 开关+4 参数+低端机降级）；如实说明 Canvas 近似非系统级 backdrop 折射、抖音短链只返回页面壳故按文档实现|unified-v4.3.0",
        "统一隧道 v4.3.1|2026-12-06|修复液态玻璃底栏布局崩坏：LensView 从 DockFrame 移到 Activity decor 全屏 overlay，不再用 MATCH_PARENT 子 View 撑高底栏（旧版导致内容区全空、Tab 看似跑到顶部、水滴透镜按整屏高放大成巨柱）；新增局部坐标→decor 坐标换算与固定 58dp 透镜基准；外层透明容器保住 14dp 悬浮留白；AppBar 加 status_bar_height 避开挖孔/状态栏；独立控制台副标题改动态读版本不再写死 v3.3.0/v1.3.0；5 个 APK 统一修复|unified-v4.3.1",
        "统一隧道 v4.3.2|2026-12-06|修复「点一下底栏就弹参数面板」（长按计时改到 dispatchTouchEvent 成对收发，子 View 消费 UP 也能取消）、普通点击不再闪透镜（拖拽才冒出）；参数面板与＋菜单从系统白底改深色玻璃底；按钮单行省略防截断；新增💻多语言终端（10 种语言切换 / command -v 探测 / sh -c 真跑 / 15s 超时 / pip·npm·go get·pkg·cargo 等装库命令 / 官方下载入口 / 历史与复制输出），如实说明不内置运行时不代下载；5 个 APK 统一|unified-v4.3.2",
        "统一隧道 v4.3.4|2026-12-06|修终端真 bug：resolve 幂等化（图87 的嵌套引号语法错误）、运行时路径校验（图90 的目录/Is a directory）、输出区放大到 260dp；新增 JavaScript 第 11 种语言（系统 WebView 引擎真内置真跑，非 Node）；⬇ 下载并运行（App 真下载/解压/写脚本，.sh 与 .js 本 App 真跑，.py 等交给 QPython/Termux）；🔎 扫描本机（公共存储已解压运行时）；液态玻璃透镜升级为 PixelCopy 真抓底层像素做局部放大 + RGB 色散 + 内边缘暗角；如实说明全部语言无法内置（noexec/W^X）。5 个 APK 统一|unified-v4.3.4",
        "统一隧道 v4.3.5|2026-12-07|做减法：整体删除多语言终端（5 份实现 + 全部入口），移除长按/拖拽冒出的水滴透镜、抓屏放大、参数面板与偏好读写；底栏只剩点击切页 + ＋快捷菜单，GlassDock 951→271 行；首页与工具页文案精简、去掉重复入口；三仓库 5 个 APK 统一|unified-v4.3.5",
    };

    public static String text() { return ""; }

    /** 历史条目 → 对应 Release / 归档下载链接 */
    public static String urlFor(int index) { return ""; }
}
