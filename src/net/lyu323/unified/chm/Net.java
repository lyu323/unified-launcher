package net.lyu323.unified.chm;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.SecureRandom;

/** ChmlFrp v2 API + OAuth2 PKCE 网络工具，零第三方依赖。 */
public final class Net {
    public static final String API = "https://cf-v2.uapis.cn/";
    /** 官方 v2 API 的账号密码登录（docs.chmlfrp.net/API/v2/User_Actions/login.html）。 */
    public static final String LOGIN = "https://cf-v2.uapis.cn/login";
    /** 轻爪账号（OAuth2 登录页 / 账号中心）。 */
    public static final String ACCOUNT_SITE = "https://account.qzhua.net";
    /** 官网登录页：账号密码由官网校验；开启双重验证后会进入「安全验证」。 */
    public static final String ACCOUNT_LOGIN = "https://account.qzhua.net";
    /** 官网安全验证可选：邮箱验证码 / WebAuthn 安全密钥（指纹、面容或物理密钥）。 */
    public static final String[] SECURITY_METHODS = {
        "邮箱验证码|发送验证码到你的邮箱",
        "WebAuthn 安全密钥|使用指纹、面容或物理密钥"
    };
    public static final String AUTHORIZE = "https://account-api.qzhua.net/oauth2/authorize";
    public static final String TOKEN_URL = "https://account-api.qzhua.net/oauth2/token";
    // v6.5.7：控制台「我的客户端 → 统一隧道启动器」实际审批通过的 ID
    public static final String CLIENT_ID = "01a26f64d3977112825274c6b930e4cc";
    public static final String REDIRECT_URI = "chmlfrp://oauth/callback";
    public static final String SCOPE = "openid profile email phone offline_access chmlfrp_api";

    private Net() {}

    /** 返回 {code_verifier, code_challenge}，S256。 */
    public static String[] pkce() throws Exception {
        byte[] r = new byte[32];
        new SecureRandom().nextBytes(r);
        String verifier = Base64.encodeToString(r, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes("US-ASCII"));
        String challenge = Base64.encodeToString(digest, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
        return new String[]{verifier, challenge};
    }

    public static String authorizeUrl(String challenge, String state) throws Exception {
        return AUTHORIZE + "?response_type=code"
                + "&client_id=" + URLEncoder.encode(CLIENT_ID, "UTF-8")
                + "&redirect_uri=" + URLEncoder.encode(REDIRECT_URI, "UTF-8")
                + "&scope=" + URLEncoder.encode(SCOPE, "UTF-8")
                + "&state=" + URLEncoder.encode(state, "UTF-8")
                + "&code_challenge=" + URLEncoder.encode(challenge, "UTF-8")
                + "&code_challenge_method=S256";
    }

    /** form 为 null 时发 GET，否则发 POST 表单。 */
    public static String request(String url, String bearer, String form) throws Exception {
        return requestWith(url, bearer, form,
                form != null ? "application/x-www-form-urlencoded" : null, form != null);
    }

    /** 统一 HTTP 层：body 为空且 post=true 时发不带 Content-Type 的空体 POST。 */
    public static String requestWith(String url, String bearer, String body,
                                     String contentType, boolean post) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        c.setRequestProperty("Accept", "application/json");
        c.setRequestProperty("User-Agent", "ChmlFrp-Mobile-Launcher/1.0");
        if (bearer != null && bearer.length() > 0) {
            c.setRequestProperty("Authorization", "Bearer " + bearer);
        }
        if (body != null) {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            if (contentType != null) c.setRequestProperty("Content-Type", contentType);
            OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.close();
        } else if (post) {
            c.setRequestMethod("POST");
            c.setFixedLengthStreamingMode(0);
        } else {
            c.setRequestMethod("GET");
        }
        int code = c.getResponseCode();
        InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String resp = readAll(is);
        c.disconnect();
        if (code >= 400) throw new IllegalStateException("HTTP " + code + "  " + resp);
        return resp;
    }

    private static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        is.close();
        return new String(bos.toByteArray(), "UTF-8");
    }

    /**
     * 账号密码登录：官方 v2 /login 在不同部署上接受不同的提交形态，
     * 真机出现过 POST 表单被回 HTTP 415 Unsupported Media Type。
     * 这里按「POST JSON → POST 空体+URL 参数 → GET URL 参数 → POST 表单」依次试，
     * 只有媒体类型 / 方法 / 网关层面的拒绝才换下一种，业务错误（密码错、需二次验证）直接交给上层。
     */
    public static String passwordLogin(String username, String password) throws Exception {
        String u = URLEncoder.encode(username, "UTF-8");
        String p = URLEncoder.encode(password, "UTF-8");
        String query = "?username=" + u + "&password=" + p;
        String json = new org.json.JSONObject()
                .put("username", username).put("password", password).toString();
        String[] labels = {"POST JSON", "POST 空体+URL 参数", "GET URL 参数", "POST 表单"};
        StringBuilder tried = new StringBuilder();
        Throwable last = null;
        for (int mode = 0; mode < 4; mode++) {
            try {
                String r;
                if (mode == 0) r = requestWith(LOGIN, null, json, "application/json", true);
                else if (mode == 1) r = requestWith(LOGIN + query, null, null, null, true);
                else if (mode == 2) r = requestWith(LOGIN + query, null, null, null, false);
                else r = request(LOGIN, null, "username=" + u + "&password=" + p);
                try { new org.json.JSONObject(r); }
                catch (Throwable t) { throw new IllegalStateException("响应不是 JSON：" + clip(r)); }
                return r;
            } catch (Throwable e) {
                last = e;
                String m = String.valueOf(e.getMessage());
                if (tried.length() > 0) tried.append("；");
                tried.append(labels[mode]).append("→").append(clip(m));
                if (!mediaRejected(m) && !m.contains("响应不是 JSON")) throw e;
            }
        }
        throw new IllegalStateException("官方 /login 的 4 种提交方式都未被接受（"
                + tried + "）。请改用轻爪账号官网 OAuth 授权，或在面板复制长期令牌粘贴登录。");
    }

    private static boolean mediaRejected(String m) {
        if (m == null) return false;
        return m.contains("415") || m.contains("Unsupported Media") || m.contains("405")
                || m.contains("404") || m.contains("Request denied") || m.contains("No policy rule")
                || (m.contains("403") && m.contains("policy"));
    }
    private static String clip(String s) {
        if (s == null) return "";
        String q = s.replace('\n', ' ').replace('\r', ' ').trim();
        return q.length() > 160 ? q.substring(0, 160) + "…" : q;
    }

    /** 把 /login 的网关/鉴权错误翻成能照做的一句话，不再糊一包英文 JSON。 */
    public static String friendlyLoginError(String m) {
        if (m == null || m.length() == 0) return "未知原因，请查看日志";
        String s = m.trim();
        if (needsSecurityCheck(s))
            return securityHint(s) + "：账号密码已通过，但官网还要在安全验证页确认身份。"
                    + "可直接用「官网登录（含安全验证）」打开轻爪账号，选邮箱验证码或 WebAuthn 安全密钥完成，"
                    + "再复制登录令牌回本 App 自动识别；也可走 OAuth 授权或粘贴长期令牌。"
                    + "App 不代填官网验证码。";
        if (s.contains("415") || s.contains("Unsupported Media"))
            return "官方登录接口不接受表单格式（HTTP 415）。本版已自动改用 JSON / URL 参数 / 表单四种方式重试；若仍失败说明该接口形态已变，请改用 OAuth 授权或粘贴长期令牌。";
        if (s.contains("Request denied") || s.contains("No policy rule") || s.contains("403"))
            return "官方网关拒绝了这次登录请求（接口策略或风控），账号密码没有被提交到登录服务。请改用 OAuth 授权或粘贴长期令牌。";
        if (s.contains("404") || s.contains("405"))
            return "官方 /login 接口已下线或不再允许该请求方式，请改用 OAuth 授权或粘贴长期令牌。";
        if (s.contains("401") || s.contains("密码错误") || s.contains("账号或密码")
                || s.contains("未返回 usertoken"))
            return "账号或密码未被官方接受" + (s.contains("：") || s.contains("·")
                    ? "（" + clip(s) + "）" : "") + "。若开启了双重验证，请改用 OAuth 授权或粘贴长期令牌。";
        if (s.contains("timeout") || s.contains("超时") || s.contains("failed to connect"))
            return "连接官方登录接口超时，请检查网络后重试。";
        if (s.contains("4 种提交方式都未被接受"))
            return "官方登录接口当前不接受任何一种提交形态（JSON / URL 参数 / 表单都被网关拦下），"
                    + "账号密码没有被送到登录服务。请改用 OAuth 授权或粘贴长期令牌；"
                    + "可点「复制原因」把四种尝试结果带去排查。";
        return clip(s);
    }

    /**
     * 官网开启双重验证时，/login 不会返回 usertoken，而是要求进入「安全验证」
     * （邮箱验证码 / WebAuthn 安全密钥）。这里识别这类返回，让上层给出对应引导，
     * 不再把它误判成「账号或密码错误」。
     */
    public static boolean needsSecurityCheck(String s) {
        if (s == null) return false;
        String x = s.toLowerCase(java.util.Locale.US);
        return s.contains("安全验证") || s.contains("双重验证") || s.contains("二次验证")
                || s.contains("邮箱验证码") || s.contains("WebAuthn") || s.contains("安全密钥")
                || x.contains("mfa") || x.contains("two_factor") || x.contains("twofactor")
                || x.contains("2fa") || x.contains("verification_required")
                || x.contains("requires_verification") || x.contains("challenge");
    }

    /** 官方 msg 里与安全验证有关的说明，给人话弹窗用。 */
    public static String securityHint(String s) {
        if (!needsSecurityCheck(s)) return "";
        if (s.contains("邮箱验证码")) return "官网要求「邮箱验证码」二次验证";
        if (s.contains("WebAuthn") || s.contains("安全密钥")) return "官网要求「WebAuthn 安全密钥」二次验证";
        return "官网要求进入「安全验证」页面完成二次验证";
    }

    /** 从 /login 的 {code,state,msg,data:{usertoken,...}} 里取长期令牌；失败抛带官方原因的异常。 */
    public static String userTokenOf(String body) throws Exception {
        org.json.JSONObject o = new org.json.JSONObject(body);
        org.json.JSONObject d = o.optJSONObject("data");
        if (d == null) d = o;
        String t = d.optString("usertoken", "");
        if (t.length() == 0) t = o.optString("usertoken", "");
        if (t.length() == 0) {
            String why = o.optString("msg", "");
            if (why.length() == 0) why = o.optString("message", "");
            String tail = why.length() > 0 ? " · " + why
                    : " · 请核对账号密码或到轻爪账号官网确认登录方式";
            if (needsSecurityCheck(why) || needsSecurityCheck(o.toString()))
                tail += " · 官网安全验证（邮箱验证码 / WebAuthn 安全密钥）";
            throw new IllegalStateException("官方未返回 usertoken" + tail);
        }
        return t;
    }

    public static String exchangeCode(String code, String verifier) throws Exception {
        String form = "grant_type=authorization_code"
                + "&code=" + URLEncoder.encode(code, "UTF-8")
                + "&redirect_uri=" + URLEncoder.encode(REDIRECT_URI, "UTF-8")
                + "&client_id=" + URLEncoder.encode(CLIENT_ID, "UTF-8")
                + "&code_verifier=" + URLEncoder.encode(verifier, "UTF-8");
        return request(TOKEN_URL, null, form);
    }

    /** 用 refresh_token 静默换新的 access_token，无需用户再点授权。 */
    public static String refreshAccess(String refreshToken) throws Exception {
        String form = "grant_type=refresh_token"
                + "&refresh_token=" + URLEncoder.encode(refreshToken, "UTF-8")
                + "&client_id=" + URLEncoder.encode(CLIENT_ID, "UTF-8");
        return request(TOKEN_URL, null, form);
    }

    public static String configUrl(String node, String tunnels) throws Exception {
        String u = Net.API + "tunnel_config?node=" + URLEncoder.encode(node, "UTF-8");
        if (tunnels != null && tunnels.trim().length() > 0) {
            u += "&tunnel_names=" + URLEncoder.encode(tunnels.trim(), "UTF-8");
        }
        return u;
    }
}
