package net.lyu323.unified.sakura;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Iterator;

/**
 * SakuraFrp OpenAPI v4（官方 openapi.yaml 4.1.0）业务层。
 *
 * 与文档对齐的返回形态：
 *   GET /tunnels          顶层数组，元素为 schemas/Tunnel.yaml
 *   GET /nodes            对象，键为节点 ID，值为 {name,host,description,vip,flag}
 *   GET /node/stats       对象 {time, nodes:[{id,online,uptime,load}]}
 *   POST /tunnel/config   必填 query + frpc，返回 text/plain 或 text/toml 配置文本
 *   认证                  HTTP Bearer（UserToken）或 query 参数 token（UserTokenPost）
 *   错误                  HTTP 500 + {code, msg}
 */
public final class SakuraApi {
    private SakuraApi() {}

    /** 官方 /user/info 直接返回用户信息对象；兼容部分部署外层包 data。 */
    public static JSONObject userInfo(String token) throws Exception {
        JSONObject o = new JSONObject(SakuraNet.get("/user/info", token));
        JSONObject d = o.optJSONObject("data");
        return d != null ? d : o;
    }

    /** GET /tunnels：文档明确 200 是 array，不是 {data:{list:[]}}。 */
    public static JSONArray tunnels(String token) throws Exception {
        return arrayOf(SakuraNet.get("/tunnels", token), "tunnels", "data", "list");
    }

    /**
     * GET /nodes：文档明确 200 是 object + additionalProperties，键是节点 ID。
     * 旧版按数组/ data.list 取，永远拿到空数组——节点页的 SAK 节点一条都不显示。
     * 这里把 map 摊平成数组并注入 id 与 flag 派生字段，供 nodeRow 消费。
     */
    public static JSONArray nodes(String token) throws Exception {
        String s = SakuraNet.get("/nodes", token);
        try {
            JSONObject top = new JSONObject(s);
            JSONArray out = new JSONArray();
            Iterator<String> it = top.keys();
            while (it.hasNext()) {
                String key = it.next();
                JSONObject o = top.optJSONObject(key);
                if (o == null) continue;
                JSONObject n = new JSONObject(o.toString());
                if (n.optString("id", "").length() == 0) n.put("id", key);
                int flag = 0;
                try { flag = Integer.parseInt(String.valueOf(n.opt("flag"))); }
                catch (Throwable ignored) {}
                n.put("allow_http", (flag & 0x3) != 0 ? "支持" : "—");
                n.put("allow_create", (flag & 0x4) != 0 ? "可创建" : "满载");
                n.put("mainland", (flag & 0x8) != 0 ? "内地" : "海外");
                n.put("no_defense", (flag & 0x10) != 0 ? "无防" : "");
                n.put("allow_udp", (flag & 0x20) != 0 ? "支持" : "—");
                n.put("private_node", (flag & 0x40) != 0 ? "私有" : "");
                n.put("force_auth", (flag & 0x100) != 0 ? "需访问认证" : "");
                n.put("offline_node", (flag & 0x200) != 0 ? "离线" : "在线");
                n.put("beta", (flag & 0x400) != 0 ? "BETA" : "");
                n.put("public_game", (flag & 0x800) != 0 ? "多线" : "");
                n.put("state", n.optString("offline_node", "在线"));
                out.put(n);
            }
            if (out.length() > 0) return out;
        } catch (Throwable ignored) {}
        // 未来若官方改成数组 / 包 data，仍留宽容兜底
        return arrayOf(s, "nodes", "data", "list");
    }

    /** GET /node/stats：文档明确 {time, nodes:[...]}；online 为 -1 离线、>=0 在线。 */
    public static JSONArray nodeStats(String token) throws Exception {
        String s = SakuraNet.get("/node/stats", token);
        try {
            JSONObject top = new JSONObject(s);
            JSONArray a = top.optJSONArray("nodes");
            if (a == null) return new JSONArray();
            JSONArray out = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                JSONObject n = new JSONObject(o.toString());
                int online = n.optInt("online", -1);
                double load = n.optDouble("load", -1);
                n.put("state", online >= 0
                        ? "在线" + (load >= 0 ? " · 负载 " + load + "%" : "")
                        : "离线");
                n.put("id", String.valueOf(n.opt("id")));
                out.put(n);
            }
            return out;
        } catch (Throwable ignored) {
            return arrayOf(s, "stats", "data", "list");
        }
    }

    /**
     * POST /tunnel/config：官方必填 query（启动目标，支持 `n` 前缀节点 ID）与 frpc（目标版本），
     * 返回可被 frpc 加载的 ini/toml 纯文本。旧版发的是 id=，官方必回 500。
     */
    public static String config(String token, String query, String frpc) throws Exception {
        return SakuraNet.post("/tunnel/config", token,
                "query=" + java.net.URLEncoder.encode(query, "UTF-8")
                        + "&frpc=" + java.net.URLEncoder.encode(frpc, "UTF-8"));
    }

    /** 便捷重载：frpc 用官方示例里的 SakuraFrp 分发版本。 */
    public static String config(String token, String query) throws Exception {
        return config(token, query, "0.51.0-sakura-7.2");
    }

    /** GET /tunnel/traffic：文档为 Timestamp[Traffic] 对象，原样带回供上层解析。 */
    public static String traffic(String token, String tunnelId) throws Exception {
        return SakuraNet.get("/tunnel/traffic?id=" + java.net.URLEncoder.encode(tunnelId, "UTF-8"), token);
    }

    /**
     * GET /user/traffic_history：官方每日流量历史。
     * 文档返回 [[时间段, 流量消耗, 流量剩余], ...]，type=day 时时间段为日期。
     */
    public static JSONArray trafficHistory(String token, String type) throws Exception {
        String s = SakuraNet.get("/user/traffic_history?type="
                + java.net.URLEncoder.encode(type, "UTF-8"), token);
        try { return new JSONArray(s); } catch (Throwable ignored) {}
        JSONArray a = arrayOf(s, "data", "history", "list");
        return a;
    }

    /** 把官方三元组解析成 日期 → [消耗, 剩余]；非 day 粒度丢弃，避免污染日期轴。 */
    public static java.util.LinkedHashMap<String, long[]> parseTrafficHistory(String raw) {
        java.util.LinkedHashMap<String, long[]> out = new java.util.LinkedHashMap<String, long[]>();
        if (raw == null || raw.length() == 0) return out;
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONArray p = a.optJSONArray(i);
                if (p == null || p.length() < 2) continue;
                String day = p.optString(0, "");
                // 只认 YYYY-MM-DD（官方 day 粒度），week/month 形式不进每日趋势
                if (!day.matches("\\d{4}-\\d{2}-\\d{2}.*")) continue;
                String key = day.substring(0, 10);
                long used = 0, left = 0;
                try { used = Long.parseLong(String.valueOf(p.opt(1))); }
                catch (Throwable ignored) { try { used = (long) p.optDouble(1, 0); } catch (Throwable ignored2) {} }
                if (p.length() > 2) try { left = Long.parseLong(String.valueOf(p.opt(2))); }
                catch (Throwable ignored) { try { left = (long) p.optDouble(2, 0); } catch (Throwable ignored2) {} }
                out.put(key, new long[]{Math.max(0, used), Math.max(0, left)});
            }
        } catch (Throwable ignored) {}
        return out;
    }

    /**
     * GET /tunnel/traffic 返回 Timestamp[Traffic] 对象（Unix 秒 → 流量字节）。
     * 当 /user/traffic_history 无可用日粒度数据时，按天聚合作为每日趋势兜底。
     */
    public static java.util.LinkedHashMap<String, long[]> parseTunnelTraffic(String raw) {
        java.util.LinkedHashMap<String, long[]> out = new java.util.LinkedHashMap<String, long[]>();
        if (raw == null || raw.length() == 0) return out;
        try {
            JSONObject o = new JSONObject(raw);
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA);
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String ts = it.next();
                long sec;
                try { sec = Long.parseLong(ts); } catch (Throwable t) { continue; }
                if (sec < 1000000000L && sec > 0) sec *= 1000L;  // 兼容毫秒/秒两种写法
                long bytes = 0;
                try { bytes = (long) o.optDouble(ts, 0); } catch (Throwable ignored) {}
                if (bytes <= 0) continue;
                String day = f.format(new java.util.Date(sec));
                long[] v = out.get(day);
                if (v == null) out.put(day, new long[]{bytes, 0});
                else v[0] += bytes;
            }
        } catch (Throwable ignored) {}
        return out;
    }

    /** GET /system/clients：官方客户端软件信息，用于核对内置内核版本。 */
    public static JSONObject systemClients() throws Exception {
        return new JSONObject(SakuraNet.get("/system/clients", null));
    }

    private static JSONArray arrayOf(String s, String... keys) {
        try {
            JSONObject o = new JSONObject(s);
            for (String k : keys) {
                JSONArray a = o.optJSONArray(k);
                if (a != null) return a;
                JSONObject d = o.optJSONObject(k);
                if (d != null) {
                    JSONArray ai = d.optJSONArray("list");
                    if (ai != null) return ai;
                }
            }
            Object d = o.opt("data");
            if (d instanceof JSONArray) return (JSONArray) d;
        } catch (Exception ignored) {}
        try { return new JSONArray(s); } catch (Exception ignored) {}
        return new JSONArray();
    }

    /** 隧道对象 → 统一字段，官方字段名以实际返回为准，全部走 opt 容错。 */
    public static String[] tunnelRow(JSONObject o) {
        String id = first(o, "id", "tunnel_id", "tunnelId", "tid");
        String name = first(o, "name", "remark", "note", "备注");
        String type = first(o, "type", "protocol", "proxy_type");
        String node = first(o, "node", "node_name", "nodeName", "node_id");
        if (node.length() == 0) node = "节点 " + first(o, "node_id", "nodeId");
        String lip = first(o, "local_ip", "local_addr", "localIp", "local_address");
        if (lip.length() == 0) lip = "127.0.0.1";
        String lport = first(o, "local_port", "localPort", "port");
        String remote = first(o, "remote", "remote_port", "remotePort", "dorp");
        String domain = first(o, "domain", "host", "bind_domain", "subdomain");
        String online = first(o, "online", "status", "state", "is_online", "isOnline");
        if (online.length() == 0) online = o.optBoolean("online", false) ? "true" : "false";
        String conn = first(o, "connections", "conn", "cur_conns", "connection", "online_conn");
        String local = lip + ":" + lport;
        String addr = domain.length() > 0 ? domain : remote;
        return new String[]{id, name, type, node, local, addr, online, remote, conn};
    }

    /**
     * v6.5.5：官方 online 字段可能是 boolean true/false、数字 1/0、中文「在线」或英文 up，
     * 旧版只认「在线」和「1」，导致 boolean true 被判成离线——隧道明明在跑却永远显示官方离线。
     */
    public static String onlineLabel(String raw) {
        if (raw == null) return "离线";
        String s = raw.trim().toLowerCase();
        if (s.length() == 0) return "离线";
        if ("true".equals(s) || "1".equals(s) || s.contains("在线") || s.contains("online")
                || "up".equals(s) || "connected".equals(s) || "running".equals(s)
                || "active".equals(s) || "yes".equals(s) || s.equals("2")) return "在线";
        if ("false".equals(s) || "0".equals(s) || s.contains("离线") || s.contains("offline")
                || "down".equals(s) || "stopped".equals(s) || "inactive".equals(s)) return "离线";
        try { return Double.parseDouble(s) > 0 ? "在线" : "离线"; }
        catch (NumberFormatException ignored) { return "离线"; }
    }

    /**
     * v6.5.8：官方 FAQ 明确「旧版 frpc 只能连接一个节点，但可开启多条隧道」，
     * 新版才无此限制。一次 -f 里混入不同节点的隧道 ID，会让内核反复拉配置失败 →
     * 一直「重连中 / 官方离线」。这里按第一条目标隧道所在节点收敛，
     * 拿不到节点信息时保守只保留第一条，宁可少起也不让整个进程崩。
     */
    public static String sameNodeIds(Context c, String ids) {
        if (ids == null || ids.length() == 0) return "";
        String[] arr = ids.split(",");
        if (arr.length <= 1) return ids.trim();
        String cache = SakuraStore.sp(c).getString("tunnels_cache", "");
        HashMap<String, String> nodeOf = new HashMap<String, String>();
        try {
            JSONArray a = new JSONArray(cache);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                String[] r = tunnelRow(o);
                if (r[0].length() > 0 && r[3].length() > 0) nodeOf.put(r[0], r[3]);
            }
        } catch (Throwable ignored) {}
        String base = nodeOf.get(arr[0].trim());
        if (base == null || base.length() == 0) return arr[0].trim();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            String id = arr[i].trim();
            if (id.length() == 0) continue;
            if (!base.equals(nodeOf.get(id))) continue;
            if (b.length() > 0) b.append(',');
            b.append(id);
        }
        return b.length() > 0 ? b.toString() : arr[0].trim();
    }

    /** 节点对象 → 统一字段；兼容官方 /nodes 的 flag 派生字段与 /node/stats 的实时状态。 */
    public static String[] nodeRow(JSONObject o) {
        String state = first(o, "state", "status", "load", "load1");
        if (state.length() == 0) state = first(o, "offline_node", "online");
        String area = first(o, "area", "region", "location", "mainland");
        String group = first(o, "group", "class", "type", "public_game", "beta",
                "private_node", "no_defense", "force_auth");
        return new String[]{
            String.valueOf(first(o, "id", "node_id", "nodeId")),
            first(o, "name", "node_name", "nodeName"),
            state,
            area,
            group,
            first(o, "web", "allow_web", "allow_http", "webAllow"),
            first(o, "udp", "allow_udp", "udpAllow"),
            first(o, "ip", "host", "addr", "server")
        };
    }

    private static String first(JSONObject o, String... keys) {
        for (String k : keys) {
            Object v = o.opt(k);
            if (v == null || JSONObject.NULL.equals(v)) continue;
            String s = String.valueOf(v);
            if (s.length() > 0 && !"null".equals(s)) return s;
        }
        return "";
    }
}
