package net.lyu323.unified.qq;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * QQ 互联（QQ Connect）登录：APP ID 取自开发者「应用管理 → 统一隧道启动器」。
 *
 * 走官方 OAuth 2.0 客户端流程（Client-side Flow / response_type=token），
 * 由浏览器完成授权后带 access_token 回跳；再用 /oauth2.0/me?unionid=1 取 openid、unionid，
 * 用 get_user_info 取昵称。这条链路不需要 APP Key，所以 APP Key 不进 APK：
 * 官方 API 列表页的 get_user_info 属于「访问用户资料」，适用网站与移动。
 */
public final class QQLogin {
    private QQLogin() {}

    public static final String APP_ID = "1906686916";
    public static final String SCOPE = "get_user_info";
    public static final String DOC = "https://wiki.connect.qq.com/api%E5%88%97%E8%A1%A8/";
    public static final String DEFAULT_REDIRECT = "unified://qqconnect/callback";

    private static final String P = "qqconnect";
    /** v6.5.8：官方要求「用户同意协议后」才能声明设备信息已授权，本机记住选择。 */
    private static final String K_AGREED = "device_info_agreed";
    public static boolean agreed(Context c) { return sp(c).getBoolean(K_AGREED, false); }
    public static void setAgreed(Context c, boolean on) {
        sp(c).edit().putBoolean(K_AGREED, on).commit();
    }
    private static final String AUTHORIZE = "https://graph.qq.com/oauth2.0/authorize";
    private static final String ME = "https://graph.qq.com/oauth2.0/me";
    private static final String USER_INFO = "https://graph.qq.com/user/get_user_info";

    public interface Callback {
        void onDone(boolean ok, String msg);
    }
    private static volatile Callback listener;
    public static void setListener(Callback c) { listener = c; }
    private static void fire(boolean ok, String msg) {
        Callback c = listener;
        if (c != null) try { c.onDone(ok, msg); } catch (Throwable ignored) {}
    }

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(P, Context.MODE_PRIVATE);
    }
    public static String redirect(Context c) {
        String s = sp(c).getString("redirect", DEFAULT_REDIRECT);
        return s == null || s.trim().length() == 0 ? DEFAULT_REDIRECT : s.trim();
    }
    public static void setRedirect(Context c, String s) {
        sp(c).edit().putString("redirect", s == null ? DEFAULT_REDIRECT : s.trim()).commit();
    }

    public static String token(Context c) { return sp(c).getString("access_token", ""); }
    public static String openId(Context c) { return sp(c).getString("openid", ""); }
    public static String unionId(Context c) { return sp(c).getString("unionid", ""); }
    public static String nickname(Context c) { return sp(c).getString("nickname", ""); }
    /** v6.5.10：get_user_info 的扩展资料，全部来自官方返回，缺字段显示「—」。 */
    public static String profile(Context c, String key) {
        String v = sp(c).getString("p_" + key, "");
        return v.length() == 0 ? "—" : v;
    }
    public static String avatar(Context c) { return sp(c).getString("avatar", ""); }
    public static long loginAt(Context c) { return sp(c).getLong("login_at", 0); }
    public static String scope(Context c) { return sp(c).getString("scope", SCOPE); }
    public static String detailText(Context c) {
        StringBuilder b = new StringBuilder();
        b.append("昵称：").append(nickname(c).length() > 0 ? nickname(c) : "—").append('\n');
        b.append("性别：").append("男".equals(profile(c, "gender")) ? "男"
                : "女".equals(profile(c, "gender")) ? "女" : profile(c, "gender")).append('\n');
        String area = (profile(c, "province") + " " + profile(c, "city")).trim();
        b.append("地区：").append(area.length() > 0 ? area : "—").append('\n');
        b.append("等级：").append(profile(c, "level")).append("  ·  VIP：").append(profile(c, "vip")).append('\n');
        b.append("QQ 会员：").append("1".equals(profile(c, "is_yellow_vip")) ? "是" : "否").append('\n');
        b.append("openid：").append(openId(c)).append('\n');
        b.append("unionid：").append(unionId(c)).append('\n');
        b.append("授权范围：").append(scope(c)).append('\n');
        long at = loginAt(c);
        if (at > 0) b.append("登录时间：").append(new java.text.SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new java.util.Date(at))).append('\n');
        long exp = expiresAt(c);
        b.append("access_token：").append(exp == 0 ? "长期有效" : new java.text.SimpleDateFormat(
                "yyyy-MM-dd HH:mm", Locale.getDefault()).format(new java.util.Date(exp)));
        return b.toString();
    }
    public static long expiresAt(Context c) { return sp(c).getLong("expires_at", 0); }
    public static boolean logged(Context c) {
        String t = token(c);
        return t.length() > 0 && (expiresAt(c) == 0 || expiresAt(c) > System.currentTimeMillis());
    }
    public static void logout(Context c) {
        android.content.SharedPreferences.Editor e = sp(c).edit();
        for (String k : new String[]{"access_token", "openid", "unionid", "nickname",
                "expires_at", "state", "avatar", "login_at", "scope"}) e.remove(k);
        for (String k : new String[]{"gender", "province", "city", "level", "vip",
                "is_yellow_vip", "figureurl", "msg"}) e.remove("p_" + k);
        e.commit();
    }

    /** 生成授权页地址，state 存本机用于回跳校验。 */
    public static String authUrl(Context c) {
        String state = Long.toHexString(System.currentTimeMillis())
                + Long.toHexString((long) (Math.random() * 0xFFFFFF));
        sp(c).edit().putString("state", state).commit();
        try {
            return AUTHORIZE + "?response_type=token"
                    + "&client_id=" + APP_ID
                    + "&redirect_uri=" + URLEncoder.encode(redirect(c), "UTF-8")
                    + "&scope=" + URLEncoder.encode(SCOPE, "UTF-8")
                    + "&state=" + URLEncoder.encode(state, "UTF-8")
                    + "&display=mobile";
        } catch (Exception e) { return AUTHORIZE + "?response_type=token&client_id=" + APP_ID; }
    }

    /**
     * 处理 unified://qqconnect/callback 回跳。
     * 客户端流程把参数放在 URL fragment；部分浏览器改为 query，两种都兼容。
     */
    public static void handleCallback(final Context c, Uri u, final Callback cb) {
        if (u == null) { if (cb != null) cb.onDone(false, "回跳地址为空"); return; }
        String frag = u.getFragment();
        String params = (frag != null && frag.length() > 0 ? frag + "&" : "")
                + (u.getQuery() == null ? "" : u.getQuery());
        String access = get(params, "access_token");
        String err = get(params, "error_description");
        if (err.length() == 0) err = get(params, "error");
        if (err.length() > 0) {
            if (cb != null) cb.onDone(false, "QQ 授权未完成：" + err);
            return;
        }
        if (access.length() == 0) {
            if (cb != null) cb.onDone(false, "回跳未携带 access_token（检查回调地址是否与控制台一致）");
            return;
        }
        String state = get(params, "state");
        String expect = sp(c).getString("state", "");
        if (expect.length() > 0 && state.length() > 0 && !expect.equals(state)) {
            if (cb != null) cb.onDone(false, "state 校验失败，已忽略本次回跳");
            return;
        }
        long sec = 0;
        try { sec = Long.parseLong(get(params, "expires_in")); } catch (Exception ignored) {}
        final SharedPreferences.Editor e = sp(c).edit();
        e.putString("access_token", access);
        e.putLong("expires_at", sec > 0 ? System.currentTimeMillis() + sec * 1000L : 0);
        e.putLong("login_at", System.currentTimeMillis());
        e.putString("scope", SCOPE);
        e.remove("state");
        e.commit();
        fetchProfile(c, cb);
    }

    /**
     * v6.5.7：官方 Android SDK 的登录回调直接给 JSONObject，
     * 不用再走浏览器 fragment。写入同一份登录态后复用资料拉取链。
     */
    public static void saveFromSdk(Context c, JSONObject o, Callback cb) {
        String access = o == null ? "" : o.optString("access_token", "");
        if (access.length() == 0) {
            if (cb != null) cb.onDone(false, "SDK 未返回 access_token");
            return;
        }
        long sec = 0;
        try { sec = Long.parseLong(o.optString("expires_in", "0")); } catch (Exception ignored) {}
        if (sec == 0) {
            long et = o.optLong("expires_time", 0);
            if (et > 0) sec = (et - System.currentTimeMillis()) / 1000L;
        }
        SharedPreferences.Editor e = sp(c).edit();
        e.putLong("login_at", System.currentTimeMillis());
        e.putString("scope", SCOPE);
        e.putString("access_token", access);
        e.putLong("expires_at", sec > 0 ? System.currentTimeMillis() + sec * 1000L : 0);
        String oid = o.optString("openid", "");
        String uid = o.optString("unionid", "");
        if (oid.length() > 0) e.putString("openid", oid);
        if (uid.length() > 0) e.putString("unionid", uid);
        e.remove("state").commit();
        fetchProfile(c, cb);
    }

    /** 后台拿 openid / unionid / 昵称，Activity 立刻 finish 也不影响。 */
    public static void refreshProfile(final Context c, Callback cb) { fetchProfile(c, cb); }
    private static void fetchProfile(final Context c, Callback cb) {
        final Callback f = cb != null ? cb : new Callback() {
            @Override public void onDone(boolean ok, String msg) {}
        };
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String me = httpGet(ME + "?access_token=" + URLEncoder.encode(token(c), "UTF-8")
                            + "&unionid=1");
                    String json = me.trim();
                    int l = json.indexOf('('), r = json.lastIndexOf(')');
                    if (l >= 0 && r > l) json = json.substring(l + 1, r).trim();
                    JSONObject o = new JSONObject(json);
                    String oid = o.optString("openid", "");
                    String uid = o.optString("unionid", "");
                    if (oid.length() == 0) oid = openId(c);
                    if (uid.length() == 0) uid = unionId(c);
                    String nick = "";
                    if (oid.length() > 0) {
                        String ui = httpGet(USER_INFO + "?access_token="
                                + URLEncoder.encode(token(c), "UTF-8")
                                + "&oauth_consumer_key=" + APP_ID
                                + "&openid=" + URLEncoder.encode(oid, "UTF-8")
                                + "&format=json");
                        JSONObject d = new JSONObject(ui);
                        if (d.optInt("ret", -1) == 0) {
                            nick = d.optString("nickname", "");
                            SharedPreferences.Editor pe = sp(c).edit();
                            for (String k : new String[]{"gender", "province", "city", "level",
                                    "vip", "is_yellow_vip", "figureurl", "msg"})
                                pe.putString("p_" + k, d.optString(k, ""));
                            String av = d.optString("figureurl_qq_2", "");
                            if (av.length() == 0) av = d.optString("figureurl_qq_1", "");
                            if (av.length() == 0) av = d.optString("figureurl_1", "");
                            pe.putString("avatar", av);
                            pe.commit();
                        }
                    }
                    sp(c).edit().putString("openid", oid).putString("unionid", uid)
                            .putString("nickname", nick).commit();
                    String msg = "QQ 登录成功" + (nick.length() > 0 ? " · " + nick : "")
                            + " · openid " + mask(oid) + (uid.length() > 0 ? " · unionid " + mask(uid) : "");
                    f.onDone(true, msg);
                    fire(true, msg);
                } catch (Exception ex) {
                    String msg = "已获取 token，资料拉取失败：" + shortErr(ex.getMessage());
                    f.onDone(true, msg);
                    fire(true, msg);
                }
            }
        }, "qq-profile").start();
    }

    private static String mask(String s) {
        if (s.length() <= 8) return s;
        return s.substring(0, 4) + "…" + s.substring(s.length() - 4);
    }
    private static String shortErr(String s) {
        if (s == null) return "";
        return s.length() > 60 ? s.substring(0, 60) + "…" : s;
    }
    private static String get(String params, String key) {
        for (String kv : params.split("&")) {
            int i = kv.indexOf('=');
            if (i < 0) continue;
            if (kv.substring(0, i).equals(key)) {
                try { return Uri.decode(kv.substring(i + 1)); }
                catch (Exception e) { return kv.substring(i + 1); }
            }
        }
        return "";
    }
    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000); c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "UnifiedLauncher/QQConnect");
            c.setRequestProperty("Accept", "application/json");
            InputStream in = c.getResponseCode() >= 400 ? c.getErrorStream() : c.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[4096]; int n;
            while (in != null && (n = in.read(b)) > 0) o.write(b, 0, n);
            if (in != null) in.close();
            return new String(o.toByteArray(), "UTF-8");
        } finally { if (c != null) try { c.disconnect(); } catch (Throwable ignored) {} }
    }

    /** v6.5.11：卡面只要 QQ 号（官方 openid）、登录时间、过期时间。 */
    public static String shortLine(Context c) {
        String oid = openId(c);
        return oid.length() > 0 ? "QQ 号 " + mask(oid) + "  ·  openid" : "QQ 号 —（官方返回 openid）";
    }
    public static String timeLine(Context c) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
        long at = loginAt(c), exp = expiresAt(c);
        String login = at > 0 ? f.format(new java.util.Date(at)) : "—";
        String until = exp == 0 ? "长期有效" : f.format(new java.util.Date(exp));
        return "登录 " + login + "  ·  有效至 " + until;
    }

    public static String statusLine(Context c) {
        if (!logged(c)) return "未授权  ·  APP ID " + APP_ID;
        String nick = nickname(c);
        long exp = expiresAt(c);
        String t = exp == 0 ? "长期有效" : new java.text.SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                .format(new java.util.Date(exp));
        String g = profile(c, "gender");
        String area = (profile(c, "province") + " " + profile(c, "city")).trim();
        return (nick.length() > 0 ? nick + "  ·  " : "")
                + ("—".equals(g) ? "" : ("男".equals(g) ? "男" : "女".equals(g) ? "女" : g) + "  ·  ")
                + (area.length() > 0 ? area + "  ·  " : "")
                + "openid " + mask(openId(c))
                + (unionId(c).length() > 0 ? "  ·  unionid " + mask(unionId(c)) : "")
                + "  ·  有效至 " + t;
    }
}
