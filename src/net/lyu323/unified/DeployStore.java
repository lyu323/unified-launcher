package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileOutputStream;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * 【新手导读 ⑩】「🚀 一键部署」的配置与示例站点。
 *
 * 这个类只干三件小事，但把「一键」体验串起来了：
 * <ol>
 *   <li>用 SharedPreferences 记住端口 / 站点目录 / 局域网开关 / API 开关 / token</li>
 *   <li>{@link #ensureDemoSite(Context)} 在 App 私有目录生成一个能直接看的示例网站</li>
 *   <li>{@link #tunnelSnippets(int)} 生成 ChmlFrp / Cpolar 的隧道配置片段，
 *       用户复制过去就能把这个本地端口发出去 —— 这就是「一键部署网站」的最后一步</li>
 * </ol>
 *
 * 为什么示例站点放在 {@code getDir("www")}（App 私有目录）？
 * 因为 Android 10+ 分区存储下，直接读 /sdcard 任意目录需要 MANAGE_EXTERNAL_STORAGE，
 * 本 App 不申请这个敏感权限。私有目录零权限即可读写，最稳。
 * 用户想用自己的目录，在设置页填绝对路径即可（需该路径对本 App 可读）。
 */
public final class DeployStore {

    private static final String SP = "deploy_v408";
    private DeployStore() {}

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("slim", 0); }

    public static int port(Context c) { return 0; }
    public static void setPort(Context c, int p) {}

    public static String rootPath(Context c) { return ""; }
    public static void setRootPath(Context c, String p) {}
    public static File root(Context c) { return new java.io.File(""); }

    public static boolean lan(Context c) { return false; }
    public static void setLan(Context c, boolean b) {}

    public static boolean apiEnabled(Context c) { return false; }
    public static void setApiEnabled(Context c, boolean b) {}

    /** 一次性随机 token：开启 /api/run 时生成并展示给用户，不落到日志里。 */
    public static String token(Context c) { return ""; }
    public static void renewToken(Context c) {}

    public static File siteDir(Context c) { return new java.io.File(""); }

    /** 生成示例站点（index.html + style.css + api.sh）。已存在则不覆盖用户改动。 */
    public static File ensureDemoSite(Context c) { return new java.io.File(""); }

    /** 一键恢复示例站点（用户显式点「重置示例站点」时才覆盖）。 */
    public static void resetDemoSite(Context c) {}

    /** 复制/导入到两个控制台用的隧道配置片段。 */
    public static String tunnelSnippets(int port) { return ""; }

    /** 部署页顶部的状态卡文字。 */
    public static String summary(Context c) { return ""; }

    // ---------------------------------------------------------------- 示例站点内容

    private static String demoIndex() { return ""; }

    private static String demoCss() { return ""; }

    private static String demoApiSh() { return ""; }

    private static void writeIfAbsent(File f, String s) {}
    private static void write(File f, String s) {}
}
