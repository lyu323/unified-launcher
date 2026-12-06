package net.lyu323.unified;

/**
 * 【新手导读 ⑪】「📦 全版本下载中心」的**链接单一来源**。
 *
 * 用户要求「链接 chm 两个版本、cpo 一个仓库、统一两个版本」——
 * 也就是把三个仓库、五个 APK 全部互相关联起来。做法是把它们集中放在这一个
 * 常量类里，App 内下载中心、三个仓库的 README、Release 说明都引用同一份事实，
 * 不会出现某个链接还指向旧 tag 的情况。
 *
 * 五个产物（这一轮 v4.0.10 同步发的）：
 * <pre>
 *   统一隧道启动器   v4.0.10        主包（arm64）        ← 本 App
 *   统一隧道启动器   v4.0.10        -allabi 兼容包
 *   ChmlFrp 启动器   v3.3.4        arm64 版             ← 两个版本
 *   ChmlFrp 启动器   v3.3.4        allarch 全架构版
 *   Cpolar 启动器    v1.4.4        单包                 ← 一个仓库
 * </pre>
 *
 * 三个仓库互相在 README / Release / App 内下载页里交叉链接，
 * 从任意一个入口都能走到另外两个。
 */
public final class ReleaseLinks {

    private ReleaseLinks() {}

    public static final String UNI_TAG = "v4.0.10";
    public static final String CHM_TAG = "v3.3.4";
    public static final String CPO_TAG = "v1.4.4";

    public static final String UNI_REPO = "https://github.com/lyu323/unified-launcher";
    public static final String CHM_REPO = "https://github.com/lyu323/chmlfrp-launcher";
    public static final String CPO_REPO = "https://github.com/lyu323/cpolar-launcher";
    public static final String ARCHIVE = UNI_REPO + "/releases/tag/archive";

    public static final String UNI_APK = "UnifiedLauncher-v4.0.10.apk";
    public static final String UNI_ALLABI = "UnifiedLauncher-v4.0.10-allabi.apk";
    public static final String CHM_ARM = "ChmlFrpLauncher-v3.3.4-arm64.apk";
    public static final String CHM_ALL = "ChmlFrpLauncher-v3.3.4-allarch.apk";
    public static final String CPO_APK = "CpolarLauncher-v1.4.4.apk";

    /** 一个下载条目。字段全 public final，界面直接读，新手不用写 getter。 */
    public static final class Item {
        public final String group, name, tag, repo, asset, size, device, note, url;
        Item(String g, String n, String t, String r, String a,
             String s, String d, String no) {
            group = g; name = n; tag = t; repo = r; asset = a;
            size = s; device = d; note = no;
            url = "https://github.com/lyu323/" + r + "/releases/download/" + t + "/" + a;
        }
        public String line() {
            return "  " + name + "  " + tag + "\n"
                    + "    " + asset + "  ·  约 " + size + "\n"
                    + "    适用：" + device + "\n"
                    + "    " + note + "\n"
                    + "    " + url;
        }
    }

    /** 5 个 APK：统一 2 + chm 2 + cpo 1。顺序就是下载中心的展示顺序。 */
    public static final Item[] ITEMS = {
        new Item("统一隧道启动器 · 2 个版本", "主包（推荐）", UNI_TAG, "unified-launcher",
                UNI_APK, "12 MB", "2020 年后的 arm64 安卓机（含 vivo / 主流国产机）",
                "只带 arm64-v8a 内核；代码 / 功能 / 签名与兼容包完全相同"),
        new Item("统一隧道启动器 · 2 个版本", "全 ABI 兼容包", UNI_TAG, "unified-launcher",
                UNI_ALLABI, "30 MB", "32 位 / x86_64 设备，或不确定架构时",
                "带齐 3 套 ABI；多带的内核在当前设备上永远不会被读取"),
        new Item("ChmlFrp 启动器 · 2 个版本", "arm64 独立版", CHM_TAG, "chmlfrp-launcher",
                CHM_ARM, "13 MB", "arm64 手机，只想单独用 ChmlFrp 控制台",
                "包名 net.lyu323.chmlfrp；与统一壳内嵌控制台功能同步"),
        new Item("ChmlFrp 启动器 · 2 个版本", "allarch 独立版", CHM_TAG, "chmlfrp-launcher",
                CHM_ALL, "41 MB", "32 位 / x86_64 设备",
                "三套 frpc 内核全带；其余与 arm64 版完全相同"),
        new Item("Cpolar 启动器 · 1 个仓库", "独立版（单包）", CPO_TAG, "cpolar-launcher",
                CPO_APK, "34 MB", "需要单独使用 Cpolar 控制台的设备",
                "包名 net.lyu323.cpolar；内置 32 位 ARM 官方客户端，纯 64 位 ROM 需导入内核"),
    };

    public static final String[] REPO_ITEMS = {
        "🏠  统一隧道启动器（本仓库 · " + UNI_TAG + "）|" + UNI_REPO,
        "📦  ChmlFrp 启动器（" + CHM_TAG + " · 2 个 APK）|" + CHM_REPO,
        "🌐  Cpolar 启动器（" + CPO_TAG + " · 1 个仓库）|" + CPO_REPO,
        "🗄  归档 Release（历史 APK + 全部源码）|" + ARCHIVE,
    };

    /** 生成可复制的完整清单，也给三个仓库的 README 用。 */
    public static String report() {
        StringBuilder b = new StringBuilder();
        b.append("📦 全版本下载中心 · 三仓库互链\n");
        b.append("统一 2 版 + chm 2 版 + cpo 1 版 = 5 个 APK，同一轮同步发布\n\n");
        String last = "";
        for (Item i : ITEMS) {
            if (!i.group.equals(last)) {
                b.append("── ").append(i.group).append(" ──\n");
                last = i.group;
            }
            b.append(i.line()).append('\n');
        }
        b.append("\n── 三个仓库（互相链接）──\n");
        for (String r : REPO_ITEMS) {
            String[] q = r.split("\\|", 2);
            b.append("  ").append(q[0]).append('\n').append("    ").append(q[1]).append('\n');
        }
        b.append("\n主包 / -allabi 的唯一区别是多带几份内核；\n")
         .append("代码、dex、功能、签名、权限、版本号完全相同。\n")
         .append("App 内「🔍 版本与包型自检」会运行时打开 APK 数 ABI 目录，自动告诉你装的是哪种。\n");
        return b.toString();
    }

    /** 给「三个开源仓库」页用的短标签（版本自动读，不写死）。 */
    public static String[] repoLabels() {
        return new String[]{
            "统一隧道启动器（" + UNI_TAG + "）",
            "ChmlFrp 启动器（" + CHM_TAG + "）",
            "Cpolar 启动器（" + CPO_TAG + "）",
        };
    }
}
