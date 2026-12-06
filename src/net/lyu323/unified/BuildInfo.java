package net.lyu323.unified;

/**
 * 【新手导读 ④】全 App **唯一**的版本号来源。
 *
 * 一句话记住：界面上任何地方要显示版本号，都来读这里的 {@link #VERSION}，
 * 绝对不要在别的文件里写 "v4.0.7" 这种字面量。
 * 以前三个地方各写一份，改版本时漏改一处，用户就会在同一个界面看到两个
 * 不同的版本号（v4.0.3 专门修过这个问题）。
 *
 * 版本号一共要在 **4 个地方** 保持一致，发新版时照这个清单改：
 * <ol>
 *   <li>这里 VERSION / VERSION_CODE</li>
 *   <li>AndroidManifest.xml 的 versionName / versionCode</li>
 *   <li>build.sh 的 --version-name / --version-code</li>
 *   <li>VersionHistory.java 里追加一条时间线</li>
 * </ol>
 *
 * 而「两个引擎各自是什么版本」不归这里管，分别在
 * {@link net.lyu323.unified.chm.EngineInfo} 和
 * {@link net.lyu323.unified.cpo.EngineInfo} 里；
 * 统一壳通过 {@link #engineLine()} 自动把它们读出来拼成一行，
 * 所以升级某个控制台时不用改这个文件。
 */
public final class BuildInfo {

    /** 私有构造：只当常量字典用，不许 new。 */
    private BuildInfo() {}

    public static final String VERSION = "4.0.10";
    public static final int VERSION_CODE = 11;
    public static final String BUILD_DATE = "2026-12-06";

    /** 引擎标签，用于副标题区分两套控制台。 */
    public static String label(String engine) {
        return "统一 v" + VERSION + " · " + engine;
    }

    /**
     * v4.0.7：自动识别两个控制台的当前版本，返回主界面副标题那一整行。
     * 以前这里写死 "ChmlFrp v3.3.0 × Cpolar v1.4.0"，升级模块就过期了。
     */
    public static String engineLine() {
        return "ChmlFrp v" + net.lyu323.unified.chm.EngineInfo.VERSION
                + "  ×  Cpolar v" + net.lyu323.unified.cpo.EngineInfo.VERSION
                + "  ·  两套完整控制台，一个 APK";
    }

    /** 给「三个开源仓库」用：版本也是自动读的。 */
    public static String[] repoLabels() {
        return new String[]{
                "统一隧道（本仓库 · v" + VERSION + "）",
                net.lyu323.unified.chm.EngineInfo.NAME + "（v"
                        + net.lyu323.unified.chm.EngineInfo.VERSION + "）",
                net.lyu323.unified.cpo.EngineInfo.NAME + "（v"
                        + net.lyu323.unified.cpo.EngineInfo.VERSION + "）",
        };
    }
}
