package net.lyu323.unified.chm;

/**
 * 【新手导读 ①】ChmlFrp 引擎的「身份证」。
 *
 * 以前统一壳里到处写死 "ChmlFrp v3.3.0" 这种字符串，改一次版本要翻好几个
 * 文件，漏改一处界面上就会出现两个不同的版本号。现在把「这个引擎叫什么、
 * 什么版本、有哪些能力、跑哪个内核」全放在这一个小小的常量类里，
 * 统一壳想显示时直接读 {@link #VERSION}，永远不会对不上。
 *
 * 为什么要放在 chm 包里？因为合体 APK 里两套控制台是各自独立的包
 * （net.lyu323.unified.chm / .cpo），把身份证放在各自的包里，
 * 以后单独拆出去做成独立 App 时也能原样带走。
 *
 * 这个类里只有常量和静态方法，没有任何 Android 对象，
 * 所以不会内存泄漏、不需要 Context、随时可以读。
 */
public final class EngineInfo {

    /** 私有构造：这个类只当「字典」用，不允许 new。 */
    private EngineInfo() {}

    /** 模块版本号。界面上所有 ChmlFrp 版本文字都应该读它。 */
    public static final String VERSION = "3.6.6";

    /** 模块内部版本号（整数，方便比较大小）。 */
    public static final int VERSION_CODE = 30;

    /** 显示名。 */
    public static final String NAME = "ChmlFrp 启动器";

    /** 独立仓库地址（统一壳里「三个开源仓库」入口用）。 */
    public static final String REPO = "https://github.com/lyu323/chmlfrp-launcher";

    /** 可执行内核文件名。注意：它是 ELF 可执行文件，不是 JNI 的 .so 库。 */
    public static final String KERNEL = "libfrpc.so";

    /** 配置文件格式说明（给用户看的，不是代码逻辑）。 */
    public static final String CONFIG_HINT = "frpc.ini / frpc.toml，按 ABI 自动判定";

    /**
     * 能力矩阵：这个引擎支持哪些功能。
     * 统一壳的「引擎能力对比」页直接读这个数组，新增功能只要在这里加一行，
     * 界面自动跟着变，不用去改布局代码。
     */
    public static final String[] FEATURES = {
        "多隧道批量启动 / 多选",
        "面板 OAuth 授权登录",
        "节点列表与延迟探测",
        "每日签到与积分提醒",
        "守护进程 / 断线自动重连",
        "配置快照与一键回滚",
        "启动前预检（ELF / 令牌 / 权限）",
        "通知栏 15 字段 / 快捷磁贴",
        "3D 启动特效 / 21 套主题",
    };

    /** 一行式摘要，给统一壳副标题用。 */
    public static String line() { return NAME + " v" + VERSION; }
}
