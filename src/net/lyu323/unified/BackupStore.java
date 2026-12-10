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

    public static String export(Context c, SharedPreferences main) {
        try {
            JSONObject o = new JSONObject();
            o.put("app", "unified-launcher");
            o.put("ver", BuildInfo.VERSION);
            o.put("at", System.currentTimeMillis());
            JSONObject p = new JSONObject();
            for (String k : BOOL_KEYS) if (main.contains(k)) p.put(k, main.getBoolean(k, false));
            for (String k : INT_KEYS)  if (main.contains(k)) p.put(k, main.getInt(k, 0));
            for (String k : LONG_KEYS) if (main.contains(k)) p.put(k, main.getLong(k, 0L));
            o.put("prefs", p);
            JSONObject d = new JSONObject();
            d.put("port", DeployStore.port(c));
            d.put("lan", DeployStore.lan(c));
            d.put("api", DeployStore.apiEnabled(c));
            o.put("deploy", d);
            return PREFIX + o.toString();
        } catch (Throwable t) { return ""; }
    }

    /** 返回给用户的说明；空串表示成功。 */
    public static String apply(Context c, SharedPreferences main, String text) {
        if (text == null) return "内容为空";
        String s = text.trim();
        if (!s.startsWith(PREFIX)) return "不是本 App 的备份文本（缺少 UNIBAK1: 前缀）";
        try {
            JSONObject o = new JSONObject(s.substring(PREFIX.length()));
            JSONObject p = o.optJSONObject("prefs");
            SharedPreferences.Editor e = main.edit();
            int n = 0;
            if (p != null) {
                for (String k : BOOL_KEYS) if (p.has(k)) { e.putBoolean(k, p.optBoolean(k)); n++; }
                for (String k : INT_KEYS)  if (p.has(k)) { e.putInt(k, p.optInt(k)); n++; }
                for (String k : LONG_KEYS) if (p.has(k)) { e.putLong(k, p.optLong(k)); n++; }
            }
            e.apply();
            JSONObject d = o.optJSONObject("deploy");
            if (d != null && d.has("port")) {
                int port = d.optInt("port", DeployStore.port(c));
                if (port >= 1024 && port <= 65535) DeployStore.setPort(c, port);
                if (d.has("lan")) DeployStore.setLan(c, d.optBoolean("lan"));
                if (d.has("api")) DeployStore.setApiEnabled(c, d.optBoolean("api"));
                n += 3;
            }
            // 恢复后立即让全局观感生效，不用重启 App
            UiPrefs.load(main);
            return n == 0 ? "备份里没有可恢复的设置" : "";
        } catch (Throwable t) {
            return "解析失败：" + t.getClass().getSimpleName();
        }
    }

    public static String note() {
        return "备份只含：观感（字号 / 密度 / 动效 / 强调色 / 启动特效）、常用开关、"
             + "部署端口与两个开关。\n"
             + "不含：令牌、API Token、配置内容、日志、崩溃记录、站点文件、使用记录。\n"
             + "文本只经过剪贴板，不联网、不上传。";
    }
}
