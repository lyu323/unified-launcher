package net.lyu323.unified.cpo;

import android.content.Context;

/** 内置 cpolar.yml 模板（对齐 ChmlFrp 的 Templates，改成 YAML 版）。 */
public final class Templates {
    private Templates() {}

    private static final String[] NAMES = {
        "Web 服务 · 本地 8080",
        "HTTPS 站点 · 本地 443",
        "SSH / TCP · 本地 22",
        "远程桌面 · 本地 3389",
        "多隧道示例 · Web + SSH",
    };

    private static final String[] BODIES = {
        "authtoken: <你的Token>\n"
        + "tunnels:\n"
        + "  web:\n"
        + "    proto: http\n"
        + "    addr: 8080\n",

        "authtoken: <你的Token>\n"
        + "tunnels:\n"
        + "  site:\n"
        + "    proto: http\n"
        + "    addr: 443\n"
        + "    hostname: <你的保留域名>\n",

        "authtoken: <你的Token>\n"
        + "tunnels:\n"
        + "  ssh:\n"
        + "    proto: tcp\n"
        + "    addr: 22\n",

        "authtoken: <你的Token>\n"
        + "tunnels:\n"
        + "  rdp:\n"
        + "    proto: tcp\n"
        + "    addr: 3389\n",

        "authtoken: <你的Token>\n"
        + "tunnels:\n"
        + "  web:\n"
        + "    proto: http\n"
        + "    addr: 8080\n"
        + "  ssh:\n"
        + "    proto: tcp\n"
        + "    addr: 22\n",
    };

    public static String[] names() { return NAMES.clone(); }
    public static String get(int i) { return BODIES[Math.max(0, Math.min(i, BODIES.length - 1))]; }

    /** 用当前 token 替换占位符，可直接写入 cpolar.yml。 */
    public static String fill(Context c, int i) {
        String t = Session.token(c);
        return get(i).replace("<你的Token>", t.length() > 0 ? t : "<你的Token>");
    }
}
