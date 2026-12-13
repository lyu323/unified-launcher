package net.lyu323.unified.sakura;

import org.json.JSONArray;
import org.json.JSONObject;

/** SakuraFrp OpenAPI v4 业务层：宽容解析官方返回，字段缺失不崩。 */
public final class SakuraApi {
    private SakuraApi() {}

    public static JSONObject userInfo(String token) throws Exception {
        return asObject(SakuraNet.get("/user/info", token));
    }
    public static JSONArray tunnels(String token) throws Exception {
        return arrayOf(SakuraNet.get("/tunnels", token), "tunnels", "data", "list");
    }
    public static JSONArray nodes(String token) throws Exception {
        return arrayOf(SakuraNet.get("/nodes", token), "nodes", "data", "list");
    }
    public static JSONArray nodeStats(String token) throws Exception {
        return arrayOf(SakuraNet.get("/node/stats", token), "stats", "data", "list");
    }
    /** 官方 POST /tunnel/config 返回配置文件文本或 JSON，原样带回供日志/展示。 */
    public static String config(String token, String tunnelId) throws Exception {
        return SakuraNet.post("/tunnel/config", token, "id=" + java.net.URLEncoder.encode(tunnelId, "UTF-8"));
    }
    public static String traffic(String token, String tunnelId) throws Exception {
        return SakuraNet.get("/tunnel/traffic?id=" + java.net.URLEncoder.encode(tunnelId, "UTF-8"), token);
    }

    private static JSONObject asObject(String s) throws Exception {
        JSONObject o = new JSONObject(s);
        return o.optJSONObject("data") != null ? o : o;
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
            // data 本身可能就是数组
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
        String online = first(o, "online", "status", "state", "is_online");
        if (online.length() == 0) online = o.optBoolean("online", false) ? "在线" : "离线";
        String local = lip + ":" + lport;
        String addr = domain.length() > 0 ? domain : remote;
        return new String[]{id, name, type, node, local, addr, online, remote};
    }

    /** 节点对象 → 统一字段。 */
    public static String[] nodeRow(JSONObject o) {
        return new String[]{
            first(o, "id", "node_id", "nodeId"),
            first(o, "name", "node_name", "nodeName"),
            first(o, "state", "status", "load", "load1"),
            first(o, "area", "region", "location"),
            first(o, "group", "class", "type"),
            first(o, "web", "allow_web", "webAllow"),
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
