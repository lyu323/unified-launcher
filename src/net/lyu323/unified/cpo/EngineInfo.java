package net.lyu323.unified.cpo;

/**
 * 【新手导读 ②】Cpolar 引擎的「身份证」，和 chm 包里的 EngineInfo 是成对设计。
 *
 * 两套引擎各有自己的版本、内核、能力清单，统一壳不写死任何一条，
 * 全部运行时从这里读。这样以后单独升级某一套控制台时，
 * 只要改对应包里的 VERSION，统一壳界面上的版本号会自动认出来。
 *
 * 关于那个 32 位内核：Cpolar 官方 2022 年只发布过 32 位 ARM 客户端，
 * 我们拿到的 libcpolar.so 是 ELF32 / ARM。它被复制进各个 ABI 目录里，
 * 但只有 armeabi-v7a（且系统带 32 位兼容层）才真的能跑。
 * 这是第三方闭源二进制的限制，不是本 App 的代码能绕过去的，
 * 所以「内核体检」页会如实提示导入对应架构的自定义客户端。
 */
public final class EngineInfo {

    private EngineInfo() {}

    public static final String VERSION = "1.7.7";
    public static final int VERSION_CODE = 11;
    public static final String NAME = "Cpolar 启动器";
    public static final String REPO = "https://github.com/lyu323/cpolar-launcher";
    public static final String KERNEL = "libcpolar.so";
    public static final String CONFIG_HINT = "cpolar.yml · 一条 start-all 启动全部隧道";

    public static final String[] FEATURES = {
        "cpolar.yml 可视化增删改多条隧道",
        "start-all 单进程启动全部",
        "公网地址双通道（stdout + 4040 接口）",
        "守护重连 / 重连次数上限",
        "Web UI 9200 / 通知栏启停",
        "authtoken 多账号管理",
        "浏览器登录辅助 / 内核体检",
        "21 套主题 / 卡片样式弹窗",
        "隐藏后台 / 开机自启 / 快捷磁贴",
    };

    public static String line() { return NAME + " v" + VERSION; }
}
