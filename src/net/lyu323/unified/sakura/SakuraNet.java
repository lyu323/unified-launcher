package net.lyu323.unified.sakura;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import org.json.JSONObject;

/**
 * SakuraFrp OpenAPI v4 的 HTTP 层。
 * 基址 https://api.natfrp.com/v4 ，Bearer Token 认证（即官网「访问密钥」）。
 * 官方口径：无效 token 返回 {"code":401,"msg":"访问密钥无效"}，HTTP 状态可能为 500。
 */
public final class SakuraNet {
    private SakuraNet() {}

    public static final String BASE = "https://api.natfrp.com/v4";
    public static final String UA = "UnifiedLauncher/6.5.11 contact@lyu323.local";
    private static final int TIMEOUT = 15000;

    public static String get(String path, String token) throws Exception {
        return request("GET", path, token, null);
    }
    public static String post(String path, String token, String form) throws Exception {
        return request("POST", path, token, form);
    }

    public static String request(String method, String path, String token, String body) throws Exception {
        String url = path.startsWith("http") ? path : BASE + (path.startsWith("/") ? path : "/" + path);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(TIMEOUT);
            c.setReadTimeout(TIMEOUT);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "application/json");
            if (token != null && token.length() > 0)
                c.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                OutputStream os = c.getOutputStream();
                os.write(body.getBytes("UTF-8"));
                os.close();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = readAll(in);
            if (text.length() > 0 && text.charAt(0) == '<')
                throw new IllegalStateException("被 CDN / WAF 拦截（HTTP " + code + "），请稍后重试");
            // 官方 ErrorResponse：HTTP 500 + {code, msg}，取人类友好的 msg 给日志与卡片
            int ec = 0; String em = "";
            try {
                JSONObject o = new JSONObject(text);
                ec = o.optInt("code", 0);
                em = o.optString("msg", "");
            } catch (Throwable ignored) {}
            if (ec == 401 || text.contains("访问密钥无效"))
                throw new IllegalStateException("访问密钥无效，请到官网用户信息页重新复制");
            if (text.contains("Token length error"))
                throw new IllegalStateException("访问密钥长度不正确，请复制完整密钥");
            if (code >= 400 && ec != 200)
                throw new IllegalStateException("官方返回 " + (ec > 0 ? ec : code)
                        + (em.length() > 0 ? "：" + em : "：" + brief(text)));
            return text;
        } finally {
            if (c != null) try { c.disconnect(); } catch (Throwable ignored) {}
        }
    }

    private static String brief(String s) {
        String t = s.replaceAll("\\s+", " ").trim();
        return t.length() > 120 ? t.substring(0, 120) + "…" : t;
    }
    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        try { in.close(); } catch (Throwable ignored) {}
        return new String(o.toByteArray(), "UTF-8");
    }
}
