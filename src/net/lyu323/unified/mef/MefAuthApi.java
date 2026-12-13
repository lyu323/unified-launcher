package net.lyu323.unified.mef;

import org.json.JSONObject;

/**
 * ME Frp 账号认证与官方扩展接口。
 *
 * 端点与请求体逐项对照官方 ME-Frp-v5-TauriLauncher 前端
 * （src/shared/api/public.ts、auth.ts、cdk.ts、order.ts、cash.ts）
 * 以及官方 ME-Frp-v5-GolangSdk / ME-Frp-v5-PythonSdk。
 * 一律返回官方原始 {code,data,message} 字符串，由 UI 层按真实字段解析。
 */
public final class MefAuthApi {
    private MefAuthApi() {}

    /** 官方 Magic Link 用的面板域名；官方前端 callback 为 https://mefrp.com/mverify?mid=%s。 */
    public static final String PANEL_ORIGIN = "https://mefrp.com";
    public static final String OFFICIAL_CALLBACK = PANEL_ORIGIN + "/mverify?mid=%s";
    /** App 内一键回跳：浏览器点邮件链接后直接把 mid 送回本 App。 */
    public static final String APP_CALLBACK = "unified://mefrp/mverify?mid=%s";

    // ---------------------------------------------------------------- 登录 / 注册 / 找回
    public static String login(String user, String password, String cap) throws Exception {
        JSONObject b = new JSONObject().put("username", user).put("password", password);
        putCap(b, cap);
        return MefNet.post("/public/login", null, b.toString());
    }
    public static String registerCode(String email, String cap) throws Exception {
        JSONObject b = new JSONObject().put("email", email);
        putCap(b, cap);
        return MefNet.post("/public/register/emailCode", null, b.toString());
    }
    public static String register(String user, String email, String code, String password) throws Exception {
        return MefNet.post("/public/register", null, new JSONObject()
                .put("username", user).put("email", email)
                .put("emailCode", code).put("password", password).toString());
    }
    public static String iforgotCode(String email, String cap) throws Exception {
        JSONObject b = new JSONObject().put("email", email);
        putCap(b, cap);
        return MefNet.post("/public/iforgot/emailCode", null, b.toString());
    }
    public static String iforgot(String email, String code, String password) throws Exception {
        return MefNet.post("/public/iforgot", null, new JSONObject()
                .put("email", email).put("emailCode", code).put("password", password).toString());
    }
    /** 发送 Magic Link 登录邮件；callback 用 %s 占位 mid，与官方前端一致。 */
    public static String magicLink(String user, String callback, String cap) throws Exception {
        JSONObject b = new JSONObject().put("user", user).put("callback", callback);
        putCap(b, cap);
        return MefNet.post("/public/mlogin/link", null, b.toString());
    }
    public static String magicVerify(String mid) throws Exception {
        return MefNet.get("/public/mlogin/verify?mid=" + java.net.URLEncoder.encode(mid, "UTF-8"), null);
    }
    /** 官方 {code,data:{token,username,group}} 里取访问密钥。 */
    public static String loginToken(String body) {
        JSONObject d = MefApi.dataObject(body);
        return d == null ? "" : d.optString("token", "");
    }

    // ---------------------------------------------------------------- 账号工具
    public static String sign(String token, String cap) throws Exception {
        JSONObject b = new JSONObject();
        putCap(b, cap);
        return MefNet.post("/auth/user/sign", token, b.toString());
    }
    public static String tokenReset(String token) throws Exception {
        return MefNet.get("/auth/user/tokenReset", token);
    }
    public static String tokenResetCaptcha(String token, String cap) throws Exception {
        JSONObject b = new JSONObject();
        putCap(b, cap);
        return MefNet.post("/auth/user/tokenReset", token, b.toString());
    }
    public static String frpToken(String token) throws Exception {
        return MefNet.get("/auth/user/frpToken", token);
    }
    public static String passwordReset(String token, String oldP, String newP) throws Exception {
        return MefNet.post("/auth/user/passwordReset", token, new JSONObject()
                .put("oldPassword", oldP).put("newPassword", newP).toString());
    }
    public static String groups(String token) throws Exception {
        return MefNet.get("/auth/user/groups", token);
    }
    public static String realname(String token) throws Exception {
        return MefNet.get("/auth/user/info/realname", token);
    }
    public static String trafficStats(String token, int days) throws Exception {
        return MefNet.post("/auth/user/trafficStats", token,
                new JSONObject().put("datePeriod", days).toString());
    }
    public static String kickAll(String token) throws Exception {
        return MefNet.get("/auth/user/kickAllProxies", token);
    }
    public static String icpDomains(String token) throws Exception {
        return MefNet.get("/auth/user/icpDomain/list", token);
    }
    public static String purchaseStatus(String token) throws Exception {
        return MefNet.get("/auth/user/purchase-status", token);
    }
    public static String notice(String token) throws Exception {
        return MefNet.get("/auth/notice", token);
    }
    public static String popupNotice(String token) throws Exception {
        return MefNet.get("/auth/popupNotice", token);
    }
    public static String operationLogs(String token, int page, int size) throws Exception {
        return MefNet.get("/auth/operationLog/list?page=" + page + "&pageSize=" + size, token);
    }
    public static String operationStats(String token) throws Exception {
        return MefNet.get("/auth/operationLog/stats", token);
    }
    public static String orders(String token, int page, int size) throws Exception {
        return MefNet.get("/auth/orders?page=" + page + "&pageSize=" + size, token);
    }
    public static String cdkRedeem(String token, String code, String cap) throws Exception {
        JSONObject b = new JSONObject().put("code", code);
        putCap(b, cap);
        return MefNet.post("/auth/cdk/redeem", token, b.toString());
    }
    public static String cdkUsage(String token) throws Exception {
        return MefNet.get("/auth/cdk/usage", token);
    }
    public static String products(String token) throws Exception {
        return MefNet.get("/auth/products", token);
    }
    public static String storeProducts() throws Exception {
        return MefNet.get("/public/store/products", null);
    }
    public static String downloadSources(String token) throws Exception {
        return MefNet.get("/auth/downloadSources", token);
    }
    public static String adCredits(String token) throws Exception {
        return MefNet.get("/auth/ads/credits", token);
    }
    public static String nodeDonates(String token) throws Exception {
        return MefNet.get("/auth/node/donate/list", token);
    }
    public static String freePort(String token, int nodeId, String protocol) throws Exception {
        return MefNet.post("/auth/node/freePort", token, new JSONObject()
                .put("nodeId", nodeId).put("protocol", protocol).toString());
    }
    /** 创建隧道：字段按官方 Go SDK CreateProxyRequest / 前端 CreateProxyArgs。 */
    public static String createProxy(String token, JSONObject args) throws Exception {
        return MefNet.post("/auth/proxy/create", token, args.toString());
    }
    public static String easyStartup(String token, int proxyId) throws Exception {
        return MefNet.post("/auth/easyStartup", token,
                new JSONObject().put("proxyId", proxyId).toString());
    }

    /** 优先按官方 Cap.js 拿令牌；拿不到就返回空串，让调用方走免验证通道。 */
    public static String captchaOrEmpty() {
        try { return MefCap.solve(); } catch (Throwable t) { return ""; }
    }

    private static void putCap(JSONObject b, String cap) throws org.json.JSONException {
        if (cap != null && cap.length() > 0) b.put("captchaToken", cap);
    }
}
