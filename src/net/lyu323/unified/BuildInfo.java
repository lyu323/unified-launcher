package net.lyu323.unified;

/**
 * v4.0.3：统一版本号单一来源。
 *
 * 之前两个控制台各自写死 v3.3.0 / v1.3.0，合体后用户图里看到的版本号
 * 与安装包版本不一致。现在所有「显示给用户」的版本都读这里，
 * 不再出现三个不同版本号。
 */
public final class BuildInfo {
    private BuildInfo() {}
    public static final String VERSION = "4.0.5";
    public static final int VERSION_CODE = 6;
    public static final String BUILD_DATE = "2026-12-06";

    /** 引擎标签，用于副标题区分两套控制台。 */
    public static String label(String engine) {
        return "统一 v" + VERSION + " · " + engine;
    }
}
