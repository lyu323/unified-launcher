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
    public static final String CPO_REPO = "https://github.com/lyu323/cpolar-launcher";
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
        "Cpolar v1.0|2026-11-23|从零做；cpolar.yml 多隧道、4040 地址抓取、导入内核|cpolar-v1.0",
        "Cpolar v1.1.0|2026-11-24|接 GitHub 检查更新|cpolar-v1.1.0",
        "Cpolar v1.2.0|2026-11-24|包名 net.lyu323.cpolar、修 QQ 跳浏览器|cpolar-v1.2.0",
        "Cpolar v1.3.0|2026-11-24|本地下载、自动检查、3D 启动特效|cpolar-v1.3.0",
        "Cpolar v1.4.0|2026-12-05|补齐守护重连 / 通知 15 字段 / 预检 / 多账号等 chm 特性|cpolar-v1.4.0",
        "统一隧道 v4.0.0|2026-12-05|两引擎合体成一个 APK；6 个内核 so；双控制台原样保留|unified-v4.0.0",
        "统一隧道 v4.0.1|2026-12-06|修启动闪退（主线程网络）；CrashLog、预检、日志隔离、全新壳|unified-v4.0.1",
        "统一隧道 v4.0.2|2026-12-06|修通知正文越界；通知体检 / 冲突自检 / 兼容报告 / 历史归档|unified-v4.0.2",
        "统一隧道 v4.0.3|2026-12-06|全新图标（自适应）；令牌机制说明；浏览器登录辅助；内核体检；连接测试与通知栏延迟字段；修弹窗与头部 UI|unified-v4.0.3",
        "统一隧道 v4.0.4|2026-12-06|APK 从 95MB 瘦到 ~31MB（内核压缩）；修连接测试线程崩溃；统一 3D 启动与切换动画；图标重设计；卡片弹窗防透字；健康分/延迟波形/配置快照|unified-v4.0.4",
        "统一隧道 v4.0.5|2026-12-06|修首次启动点完免责声明全屏黑屏（3D 容器未移除）；声明与 3D 不再互相覆盖；启动层双保险自移除；过渡动画复位兜底|unified-v4.0.5",
        "统一隧道 v4.0.6|2026-12-06|主包仅 arm64-v8a（下载 29MB→12MB、安装后 62MB→41MB）并发布全 ABI 兼容包；打开先播 3D 再弹免责声明；存储占用说明页；启动动画 4 样式/3 时长/跳过按钮；4 色强调色；运行时长实时显示|unified-v4.0.6",
        "统一隧道 v4.0.7|2026-12-06|自动识别 chm/cpo 当前版本与包型（主包/全ABI）；版本与包型自检页、引擎能力对比与实时详情；Sheet 弹窗动态高度与按钮智能换行修裁切断行；引擎卡片加状态胶囊与快捷行；CODE_GUIDE 新手注释层；两个独立启动器仓库同步|unified-v4.0.7",
        "统一隧道 v4.0.8|2026-12-06|创意功能：内置零依赖 MiniWeb 本地网站服务器、/api/run 轻量后端、代码速跑、站点编辑器、一键部署（隧道配置片段）；全版本下载中心链接统一2版+chm2版+cpo1版共5个APK与3个仓库互链；三个仓库同步 UI 优化（渐变分区卡/hero 卡/弹窗徽章/按钮分级）|unified-v4.0.8",
        "统一隧道 v4.0.9|2026-12-06|修下载：实时网速/百分比/已下大小/剩余时间/阶段播报，下载完用 ACTION_INSTALL_PACKAGE + 未知来源授权引导真正拉起系统安装；修白底白字输入框与弹窗内容裁切（ScrollView 高度改 AT_MOST）；主界面新手重构（常用四宫格+更多功能默认折叠+首次引导）；新增本地端口探测与公网访问排障（页面不存在 / ERR_SSL_UNRECOGNIZED_NAME_ALERT / -159 改用 http）；三仓库同步|unified-v4.0.9",
        "统一隧道 v4.0.10|2026-12-06|UI 全局观感系统（字号/密度/动效一处设置全 App 生效、语义状态色、首屏状态总览卡、分区层级与弹窗步骤指示）；新增设置备份恢复、站点模板库、本机使用记录、下载断点续传、端口速查与改端口；引导扩到 5 步；三仓库同步|unified-v4.0.10",
        "统一隧道 v4.1.0|2026-12-06|真机反馈六连修：① 状态总览/部署弹窗/引擎卡改实时刷新 + 跨进程广播与端口探测（明明运行却显示未运行）；② 全套 UI 推倒重来为 统一版 设计语言（统一壳 + 两个控制台 + 内嵌控制台），主界面改品牌条 + 状态卡 + 行式菜单；③ 控制台 header 同时显示自身版本与统一版本，EngineInfo 与 GitHub 线上仓库对齐并加线上核对入口；④ 脚本运行器改 sticky 按钮不再自动关窗，输出保留/防重复/耗时退出码；⑤ 站点启动前端口占用预检、状态与日志实时刷新、文件浏览器；⑥ 下载任务单例化（关弹窗不重下）+ 4 连接分段并发加速|unified-v4.1.0",
        "统一隧道 v4.2.0|2026-12-06|真机第二轮五连修：① UI 架构重做为 4 Tab（UiFrame + NavBar + 统一版），首页只留公网地址大卡 / 状态卡 / 3 个主行动，27 项高级功能拆 3 个独立折叠分组；② PublicUrl 三路聚合把公网网址写进状态卡与首页大卡（Cpolar 4040 + ChmlFrp 配置 + 面板缓存，过滤内网段）；③ BackendAdvisor 扫描站点识别 30+ 语言与工程文件并给逐语言运行方案，如实说明隧道转发端口不转发文件、App 不内置任何运行时；④ 新增外部服务接入 / 本机端口速扫 / 分享公网地址 / 站点实时统计 / Tab 新角标；⑤ menuRow 防连点、状态卡减行、AppBar 压成 2 行、统计计时器随 Activity 销毁|unified-v4.2.0",
        "统一隧道 v4.3.0|2026-12-06|卡片样式底栏 5 个 APK 全量同步：按用户提供的酷安 Dock 拆解文档实现①悬浮胶囊（半透明透出/四周留空/选中浅灰小胶囊）②按住冒出超出胶囊上缘的浮层浮层③RGB 错位描边+图标放大重绘+高光阴影④跟手/快滑拉长/OvershootInterpolator 回弹弹簧对齐切页⑤中间＋仅点击、拖拽跳过对齐到两侧；新增 5 份 GlassDock.java 与长按参数面板（5 开关+4 参数+低端机降级）；如实说明 Canvas 近似非系统级 backdrop 折射、抖音短链只返回页面壳故按文档实现|unified-v4.3.0",
        "统一隧道 v4.3.1|2026-12-06|修复卡片样式底栏布局崩坏：LensView 从 DockFrame 移到 Activity decor 全屏 overlay，不再用 MATCH_PARENT 子 View 撑高底栏（旧版导致内容区全空、Tab 看似跑到顶部、浮层浮层按整屏高放大成巨柱）；新增局部坐标→decor 坐标换算与固定 58dp 浮层基准；外层透明容器保住 14dp 悬浮留白；AppBar 加 status_bar_height 避开挖孔/状态栏；独立控制台副标题改动态读版本不再写死 v3.3.0/v1.3.0；5 个 APK 统一修复|unified-v4.3.1",
        "统一隧道 v4.3.2|2026-12-06|修复「点一下底栏就弹参数面板」（长按计时改到 dispatchTouchEvent 成对收发，子 View 消费 UP 也能取消）、普通点击不再闪浮层（拖拽才冒出）；参数面板与＋菜单从系统白底改深色玻璃底；按钮单行省略防截断；新增多语言终端（10 种语言切换 / command -v 探测 / sh -c 真跑 / 15s 超时 / pip·npm·go get·pkg·cargo 等装库命令 / 官方下载入口 / 历史与复制输出），如实说明不内置运行时不代下载；5 个 APK 统一|unified-v4.3.2",
        "统一隧道 v4.3.3|2026-12-06|移除长按底栏弹参数面板（只保留设置页/＋菜单入口）；按图5 商店悬浮胶囊重做 Dock（28dp 圆角/双层描边/顶部高光/底部冷光/提亮选中胶囊）；多语言终端修图82 黑字深底（自定义深色列表），新增三种运行方式（探查本地 / 可选连 Termux / 自己下载并指定路径）、QPython 与 Termux 路径探测、装库命令按运行时改写成可执行形式、⬇获取运行时入口；检查更新改为列出本 App 全部 APK 变体（版本 tag / 架构 / 大小 / 推荐 / 当前包型），统一与 chm 两版、cpo 单包；5 个 APK 统一|unified-v4.3.3",
        "统一隧道 v4.3.4|2026-12-06|修终端真 bug：resolve 幂等化（图87 的嵌套引号语法错误）、运行时路径校验（图90 的目录/Is a directory）、输出区放大到 260dp；新增 JavaScript 第 11 种语言（系统 WebView 引擎真内置真跑，非 Node）；⬇ 下载并运行（App 真下载/解压/写脚本，.sh 与 .js 本 App 真跑，.py 等交给 QPython/Termux）； 扫描本机（公共存储已解压运行时）；卡片样式浮层升级为 PixelCopy 真抓底层像素做局部放大 + RGB 色散 + 内边缘暗角；如实说明全部语言无法内置（noexec/W^X）。5 个 APK 统一|unified-v4.3.4",
        "统一隧道 v4.3.5|2026-12-07|做减法：整体删除多语言终端（5 份实现 + 全部入口），移除长按/拖拽冒出的浮层浮层、抓屏放大、参数面板与偏好读写；底栏只剩点击切页 + ＋快捷菜单，GlassDock 951→271 行；首页与工具页文案精简、去掉重复入口；三仓库 5 个 APK 统一|unified-v4.3.5",
        "统一隧道 v4.3.6|2026-12-07|统一壳「版本与关于」整组移到「关于」Tab、工具页诊断 15→9 项去重；四个控制台（内嵌 chm/cpo + 独立 chm/cpo）UI 架构推倒重来，新增 ConsoleFrame 与统一 UiFrame 同构（AppBar 槽 / 4 页切 visibility / 玻璃操作条 / GlassDock 悬浮胶囊），统一版 色板与分组标题对齐统一；删除 cpo 重复更新说明分组、chm 硬编码版本号；5 个 APK 统一|unified-v4.3.6",
        "统一隧道 v4.3.7|2026-12-07|新增 DownloadNotify 通知栏下载控制器（百分比 / 已下大小 / 总大小 / 实时网速 / 预计剩余 + 暂停 / 继续 / 取消三个通知按钮，后台与关弹窗都不断）；4 份 Ui.java 统一成同一模板，cpo 组件与 chm 逐字一致；4 个控制台头部重做为紧凑 统一版 深色玻璃（固定深色不再随主题染成玫红、16sp 单行标题、高度 104→60dp）；新增 AppDocs 文档详情页（8 段带目录），about/aboutDialog 里 ~250 行散乱说明全部收敛，设置页与关于页各留一个入口；5 个 APK 统一|unified-v4.3.7",
        "三仓库同步 v5.1.0|2026-12-09|按参考图重排为系统原生浅色：白底大卡片、加大字号、加深文字、足留白、细线按钮、干净底栏；统一壳 5.1.0 / ChmlFrp 3.7.0 / Cpolar 1.8.0 三个仓库同批次发版，App 内下载中心与检查更新链接同步到本批次；业务类、组件与权限零删除|unified-v5.1.0",
    };

    public static String text() {
        StringBuilder b = new StringBuilder("版本历史 · 三个开源仓库\n\n");
        for (String e : ENTRIES) {
            String[] p = e.split("\\|", 4);
            b.append("● ").append(p[0]).append("  ·  ").append(p[1]).append('\n')
             .append("   ").append(p[2]).append('\n');
        }
        b.append("\n历史 APK 与各版本源码 zip 统一挂在归档 Release：\n")
         .append(ARCHIVE).append("\n\n")
         .append("仓库：\n  ChmlFrp  ").append(CHM_REPO).append('\n')
         .append("  Cpolar    ").append(CPO_REPO).append('\n')
         .append("  统一隧道  ").append(UNI_REPO).append('\n');
        return b.toString();
    }

    /** 历史条目 → 对应 Release / 归档下载链接 */
    public static String urlFor(int index) {
        if (index < 0 || index >= ENTRIES.length) return ARCHIVE;
        String[] p = ENTRIES[index].split("\\|", 4);
        String tag = p[3];
        if (tag.startsWith("unified-v")) return UNI_REPO + "/releases/tag/" + tag.substring(8);
        if (tag.startsWith("chmlfrp-v3.")) return CHM_REPO + "/releases/tag/" + tag.substring(8);
        if (tag.startsWith("cpolar-v1.")) return CPO_REPO + "/releases/tag/" + tag.substring(7);
        return ARCHIVE;
    }
}
