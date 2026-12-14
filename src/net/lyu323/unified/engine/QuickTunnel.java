package net.lyu323.unified.engine;

import android.content.Context;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Cloudflare Quick Tunnel：从内核输出里抓官方下发的 trycloudflare.com 地址。 */
public final class QuickTunnel {
    private QuickTunnel() {}
    private static final Pattern URL = Pattern.compile("https://[a-z0-9-]+\\.trycloudflare\\.com");

    public static void observe(Context c, String line) {
        if (line == null) return;
        Matcher m = URL.matcher(line);
        if (m.find()) EngineStore.put(c, "CFD", "url", m.group());
    }
    public static String url(Context c) { return EngineStore.get(c, "CFD", "url"); }
    public static String[] argv(int port) {
        return new String[]{"tunnel", "--no-autoupdate", "--url", "http://127.0.0.1:" + port};
    }
}
