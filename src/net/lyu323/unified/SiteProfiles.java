package net.lyu323.unified;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * v5.0.0 站点方案池：一次把多条隧道批量绑定成多个站点（各自独立端口），
 * 支持一键启动 / 停止 / 测试全部，不再需要一条一条绑定、一条一条点开测。
 */
public final class SiteProfiles {
    private SiteProfiles() {}

    public static final int MAX_SITES = 8;
    public static final int DEFAULT_PORT = 8080;

    public static final class Site {
        public String name = "";
        public String title = "";
        public String bindKey = "";   // src|id|name，和置顶同源
        public String domain = "";
        public String node = "";
        public String local = "";
        public int port = DEFAULT_PORT;

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("name", name).put("title", title).put("bindKey", bindKey)
                 .put("domain", domain).put("node", node).put("local", local).put("port", port);
            } catch (Throwable ignored) {}
            return o;
        }
        public String label() {
            return name.length() > 0 ? name : ("端口 " + port);
        }
        public String line() {
            return label() + "  ·  " + port + "  ·  "
                    + (domain.length() > 0 ? domain : (local.length() > 0 ? local : "未绑定公网"));
        }
    }

    private static String s(JSONObject o, String k) {
        try { String v = o.optString(k, ""); return v == null ? "" : v; } catch (Throwable t) { return ""; }
    }
    private static int i(JSONObject o, String k, int def) {
        try { return o.optInt(k, def); } catch (Throwable t) { return def; }
    }
    public static Site of(JSONObject o) {
        Site s = new Site();
        if (o == null) return s;
        s.name = s(o, "name"); s.title = s(o, "title"); s.bindKey = s(o, "bindKey");
        s.domain = s(o, "domain"); s.node = s(o, "node"); s.local = s(o, "local");
        s.port = i(o, "port", DEFAULT_PORT);
        if (s.port < 1 || s.port > 65535) s.port = DEFAULT_PORT;
        return s;
    }

    public static ArrayList<Site> parse(String raw) {
        ArrayList<Site> out = new ArrayList<Site>();
        if (raw == null || raw.trim().length() == 0) return out;
        try {
            JSONArray a = new JSONArray(raw.trim());
            for (int i = 0; i < a.length() && out.size() < MAX_SITES; i++) {
                Site s = of(a.optJSONObject(i));
                if (s.name.length() > 0) out.add(s);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static String encode(List<Site> list) {
        JSONArray a = new JSONArray();
        if (list != null) for (int i = 0; i < list.size() && i < MAX_SITES; i++) a.put(list.get(i).toJson());
        return a.toString();
    }

    public static Site byName(List<Site> list, String name) {
        if (list == null) return null;
        for (int i = 0; i < list.size(); i++) if (list.get(i).name.equals(name)) return list.get(i);
        return null;
    }
    public static Site byPort(List<Site> list, int port) {
        if (list == null) return null;
        for (int i = 0; i < list.size(); i++) if (list.get(i).port == port) return list.get(i);
        return null;
    }

    public static ArrayList<Site> upsert(List<Site> list, Site site) {
        ArrayList<Site> out = new ArrayList<Site>();
        if (list != null) for (int i = 0; i < list.size(); i++) out.add(list.get(i));
        if (site == null || site.name.length() == 0) return out;
        int at = -1;
        for (int i = 0; i < out.size(); i++)
            if (out.get(i).name.equals(site.name) || out.get(i).port == site.port) { at = i; break; }
        if (at >= 0) out.set(at, site); else if (out.size() < MAX_SITES) out.add(site);
        return out;
    }
    public static ArrayList<Site> remove(List<Site> list, String name) {
        ArrayList<Site> out = new ArrayList<Site>();
        if (list != null) for (int i = 0; i < list.size(); i++)
            if (!list.get(i).name.equals(name)) out.add(list.get(i));
        return out;
    }

    public static LinkedHashSet<Integer> ports(List<Site> list) {
        LinkedHashSet<Integer> out = new LinkedHashSet<Integer>();
        if (list != null) for (int i = 0; i < list.size(); i++) out.add(list.get(i).port);
        return out;
    }
    /** 下一个空闲端口：优先沿用隧道本地端口，被占用则顺延。 */
    public static int freePort(List<Site> list, int want) {
        if (want < 1 || want > 65535) want = DEFAULT_PORT;
        LinkedHashSet<Integer> used = ports(list);
        int p = want;
        int guard = 0;
        while (used.contains(p) && guard++ < 200) p = p >= 65535 ? 1024 : p + 1;
        return p;
    }
    public static int portOf(String local) {
        if (local == null) return DEFAULT_PORT;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(":(\\d+)").matcher(local);
        if (m.find()) { try { return Integer.parseInt(m.group(1)); } catch (Throwable ignored) {} }
        return DEFAULT_PORT;
    }

    /**
     * 批量绑定：tunnels 每项 {src,id,name,node,domain,local}，
     * 每条隧道生成一个站点，端口自动避让，最多 MAX_SITES 条。
     * 返回新生成的站点列表（不与已有方案合并，由调用方决定是否追加）。
     */
    public static ArrayList<Site> fromTunnels(List<String[]> tunnels, List<Site> existing) {
        ArrayList<Site> out = new ArrayList<Site>();
        ArrayList<Site> pool = new ArrayList<Site>();
        if (existing != null) pool.addAll(existing);
        if (tunnels == null) return out;
        for (int i = 0; i < tunnels.size() && out.size() < MAX_SITES; i++) {
            String[] t = tunnels.get(i);
            if (t == null || t.length < 6) continue;
            Site s = new Site();
            s.bindKey = PinnedStore.key(t[0], t[1], t[2]);
            s.name = (t[1].length() > 0 ? "#" + t[1] + " " : "") + (t[2].length() > 0 ? t[2] : "站点");
            s.title = s.name + " · 内置网站";
            s.node = t[3]; s.domain = t[4]; s.local = t[5];
            s.port = freePort(pool, portOf(t[5]));
            pool.add(s); out.add(s);
        }
        return out;
    }

    /** 一键测试计划：去重后的 {名称, 本机地址, 公网地址}。 */
    public static ArrayList<String[]> testPlan(List<Site> list) {
        ArrayList<String[]> out = new ArrayList<String[]>();
        LinkedHashSet<String> seen = new LinkedHashSet<String>();
        if (list == null) return out;
        for (int i = 0; i < list.size(); i++) {
            Site s = list.get(i);
            if (seen.contains(s.name)) continue;
            seen.add(s.name);
            String pub = s.domain.length() > 0
                    ? (s.domain.contains(".") ? "http://" + s.domain : s.domain) : "";
            out.add(new String[]{s.name, "http://127.0.0.1:" + s.port, pub, String.valueOf(s.port)});
        }
        return out;
    }

    public static String summary(List<Site> list) {
        if (list == null || list.isEmpty()) return "暂无站点方案";
        StringBuilder s = new StringBuilder();
        s.append(list.size()).append(" 个站点 · 端口 ");
        LinkedHashSet<Integer> p = ports(list);
        int n = 0;
        for (int v : p) { if (n++ > 0) s.append("/"); s.append(v); }
        return s.toString();
    }
}
