package net.lyu323.unified.mef;

import org.json.JSONObject;

/** ME Frp 5.0 开放 API 端点（对照 apidoc.mefrp.com 与官方 Go/Python SDK）。 */
public final class MefApi {
    private MefApi() {}

    // 隧道相关（文档目录明确列出的 7 个）
    public static final String PROXY_LIST       = "/auth/proxy/list";
    public static final String PROXY_CREATE     = "/auth/proxy/create";
    public static final String PROXY_UPDATE     = "/auth/proxy/update";   // 将废弃
    public static final String PROXY_DELETE     = "/auth/proxy/delete";
    public static final String PROXY_KICK       = "/auth/proxy/kick";
    public static final String PROXY_TOGGLE     = "/auth/proxy/toggle";
    public static final String PROXY_CONFIG     = "/auth/proxy/config";
    public static final String PROXY_CONFIG_MULTI = "/auth/proxy/config/multiple";
    public static final String CREATE_PROXY_DATA = "/auth/createProxyData";

    // 用户相关
    public static final String USER_INFO        = "/auth/user/info";
    public static final String USER_SIGN        = "/auth/user/sign";
    public static final String USER_TOKEN_RESET = "/auth/user/tokenReset";
    public static final String USER_FRP_TOKEN   = "/auth/user/frpToken";

    // 节点相关
    public static final String NODE_STATUS      = "/auth/node/status";
    public static final String NODE_LIST        = "/auth/node/list";
    public static final String NODE_NAME_LIST   = "/auth/node/nameList";
    public static final String NODE_SECRET      = "/auth/node/secret";

    // 公开入口（人机验证接口不自行猜测，登录一律走访问密钥 / 官网）
    public static final String SITE            = "https://www.mefrp.com/";
    public static final String PANEL           = "https://mefrp.com/dashboard/home";
    public static final String DOWNLOADS       = "https://mefrp.com/dashboard/downloads";
    public static final String DOCS            = "https://docs.mefrp.com/";
    public static final String API_DOC         = "https://apidoc.mefrp.com/";
    public static final String STATISTICS      = "/public/statistics";
    public static final String SYSTEM_STATUS   = "/auth/system/status";

    public static String userInfo(String token) throws Exception {
        return MefNet.get(USER_INFO, token);
    }
    public static String proxyList(String token) throws Exception {
        return MefNet.get(PROXY_LIST, token);
    }
    public static String nodeStatus(String token) throws Exception {
        return MefNet.get(NODE_STATUS, token);
    }
    public static String nodeList(String token) throws Exception {
        return MefNet.get(NODE_LIST, token);
    }
    public static String statistics() throws Exception {
        return MefNet.get(STATISTICS, null);
    }
    public static String systemStatus(String token) throws Exception {
        return MefNet.get(SYSTEM_STATUS, token);
    }
    public static String createProxyData(String token) throws Exception {
        return MefNet.get(CREATE_PROXY_DATA, token);
    }
    public static String nodeNameList(String token) throws Exception {
        return MefNet.get(NODE_NAME_LIST, token);
    }

    /** 单一隧道配置：官方当前仅支持 toml；ini 作为老服务端兼容回落。 */
    public static String proxyConfig(String token, int proxyId, String format) throws Exception {
        JSONObject b = new JSONObject();
        b.put("proxyId", proxyId);
        b.put("format", format);
        return MefNet.post(PROXY_CONFIG, token, b.toString());
    }
    /** 多隧道配置（Beta）：仅同一节点可用，不支持 YAML。 */
    public static String proxyConfigMulti(String token, int[] ids, String format) throws Exception {
        JSONObject b = new JSONObject();
        org.json.JSONArray a = new org.json.JSONArray();
        for (int id : ids) a.put(id);
        b.put("proxyIds", a);
        b.put("format", format);
        return MefNet.post(PROXY_CONFIG_MULTI, token, b.toString());
    }
    /** 官方「更新隧道」(/auth/proxy/update，文档标注将废弃)：Body 用官方字段名，并带 proxyId 定位。 */
    public static String update(String token, JSONObject body) throws Exception {
        return MefNet.post(PROXY_UPDATE, token, body.toString());
    }
    public static String kick(String token, int proxyId) throws Exception {
        return MefNet.post(PROXY_KICK, token, new JSONObject().put("proxyId", proxyId).toString());
    }
    public static String toggle(String token, int proxyId, boolean disabled) throws Exception {
        return MefNet.post(PROXY_TOGGLE, token,
                new JSONObject().put("proxyId", proxyId).put("isDisabled", disabled).toString());
    }
    public static String delete(String token, int proxyId) throws Exception {
        return MefNet.post(PROXY_DELETE, token, new JSONObject().put("proxyId", proxyId).toString());
    }
    public static String nodeSecret(String token, int nodeId) throws Exception {
        return MefNet.post(NODE_SECRET, token, new JSONObject().put("nodeId", nodeId).toString());
    }
    public static String sign(String token, String captchaToken) throws Exception {
        JSONObject b = new JSONObject();
        if (captchaToken != null && captchaToken.length() > 0) b.put("captchaToken", captchaToken);
        return MefNet.post(USER_SIGN, token, b.toString());
    }

    /** 截断长文本用于错误提示，不泄露完整响应体。 */
    public static String clipText(String s) {
        if (s == null) return "";
        String q = s.replace('\n', ' ').replace('\r', ' ').trim();
        return q.length() > 180 ? q.substring(0, 180) + "…" : q;
    }

    /** 从 {code,data,message} 里取 data（对象或数组），失败返回 null。 */
    public static Object data(String body) {
        try {
            JSONObject o = new JSONObject(body);
            return o.opt("data");
        } catch (Throwable t) { return null; }
    }
    public static JSONObject dataObject(String body) {
        Object d = data(body);
        if (d instanceof JSONObject) return (JSONObject) d;
        try {
            JSONObject o = new JSONObject(body).optJSONObject("data");
            if (o != null && o.opt("data") instanceof JSONObject) return o.optJSONObject("data");
        } catch (Throwable ignored) {}
        return null;
    }
    public static org.json.JSONArray dataArray(String body) {
        Object d = data(body);
        if (d instanceof org.json.JSONArray) return (org.json.JSONArray) d;
        if (d instanceof JSONObject) {
            java.util.Iterator<String> it = ((JSONObject) d).keys();
            while (it.hasNext()) {
                Object v = ((JSONObject) d).opt(it.next());
                if (v instanceof org.json.JSONArray) return (org.json.JSONArray) v;
            }
        }
        try { return new org.json.JSONArray(body); } catch (Throwable ignored) {}
        return null;
    }
}
