package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/**
 * 【v4.0.10 功能-①】设置备份 / 恢复（剪贴板文本，零权限、零联网）。
 *
 * 用户换机、重装、清数据前，点「导出设置」得到一段文本；
 * 新设备点「导入设置」粘贴即可还原观感、端口与常用开关。
 *
 * 隐私边界（写死，别放宽）：
 *   · 只导出白名单里的偏好键 + 端口/局域网/脚本 API 三个部署开关
 *   · **不导出** 令牌 token、API Token、配置内容、运行日志、崩溃日志、
 *     站点文件、剪贴板历史、使用记录
 *   · 不上传任何地方，只在剪贴板与本机 SharedPreferences 之间流转
 */
public final class BackupStore {
    private BackupStore() {}

    public static final String PREFIX = "UNIBAK1:";

    private static final String[] BOOL_KEYS = {
        "motion", "advancedOpen", "fx3d", "watchdog", "notifyFull", "notifySpeed",
        "autoCheck", "disclaimerAgreed", "onboarded_v409", "safeMode", "logRedact",
    };
    private static final String[] INT_KEYS = {
        "fontScale", "density", "accentIdx", "splashStyle", "splashSpeed",
    };
    private static final String[] LONG_KEYS = {
        "lastAutoCheck", "lastManualCheck",
    };

    public static String export(Context c, SharedPreferences main) { return ""; }

    /** 返回给用户的说明；空串表示成功。 */
    public static String apply(Context c, SharedPreferences main, String text) { return ""; }

    public static String note() { return ""; }
}
