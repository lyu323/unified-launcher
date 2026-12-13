package net.lyu323.unified.mef;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 官方 Cap.js 人机验证（工作量证明）的等价实现。
 *
 * 逐字对照官方启动器 ME-Frp-v5-TauriLauncher 的 public/capjs/widget.js：
 *   POST {endpoint}challenge -> {challenge:{c,s,d}, token}
 *   用 FNV-1a + xorshift32 按官方规则生成 c 组 [salt, target]
 *   每个 salt 求 nonce 使 SHA-256(salt + nonce) 的前 target 字节命中
 *   POST {endpoint}redeem {token, solutions} -> {success, token, expires}
 * redeem 的 token 即官方接口要的 captchaToken。
 *
 * siteId 来自官方 CapVerify.vue 的默认值 2bf50e050d，端点 https://captcha.mefrp.com/{siteId}/。
 */
public final class MefCap {
    private MefCap() {}

    public static final String SITE_ID = "2bf50e050d";
    public static final String ENDPOINT = "https://captcha.mefrp.com/" + SITE_ID + "/";
    private static final int MAX_NONCE = 50000000;

    /** 返回官方 captchaToken；被网关拒绝或超出时限时抛异常，由调用方决定回落通道。 */
    public static String solve() throws Exception {
        String body = MefNet.request("POST", ENDPOINT + "challenge", null, null);
        JSONObject o;
        try { o = new JSONObject(body); }
        catch (Throwable t) { throw new IllegalStateException("人机验证挑战响应异常：" + MefApi.clipText(body)); }

        String token = o.optString("token", "");
        if (token.length() == 0) throw new IllegalStateException("人机验证未返回挑战令牌");

        JSONArray tasks = new JSONArray();
        Object raw = o.opt("challenge");
        if (raw instanceof JSONArray) {
            tasks = (JSONArray) raw;
        } else if (raw instanceof JSONObject) {
            JSONObject ch = (JSONObject) raw;
            int c = ch.optInt("c", 0);
            int saltLen = ch.optInt("s", 0);
            int diffLen = ch.optInt("d", 0);
            if (c <= 0 || c > 256 || saltLen <= 0 || diffLen <= 0)
                throw new IllegalStateException("人机验证挑战参数异常");
            for (int l = 1; l <= c; l++) {
                JSONArray pair = new JSONArray();
                pair.put(prng(token + l, saltLen));
                pair.put(prng(token + l + "d", diffLen));
                tasks.put(pair);
            }
        } else {
            throw new IllegalStateException("人机验证挑战格式无法识别");
        }
        if (tasks.length() == 0) throw new IllegalStateException("人机验证挑战为空");

        final List<String> salts = new ArrayList<String>();
        final List<String> targets = new ArrayList<String>();
        for (int i = 0; i < tasks.length(); i++) {
            Object p = tasks.opt(i);
            if (p instanceof JSONArray && ((JSONArray) p).length() >= 2) {
                salts.add(((JSONArray) p).optString(0, ""));
                targets.add(((JSONArray) p).optString(1, ""));
            } else {
                salts.add(""); targets.add("");
            }
        }

        int n = salts.size();
        int threads = Math.max(1, Math.min(n, Math.min(Runtime.getRuntime().availableProcessors(), 8)));
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        JSONArray solutions = new JSONArray();
        try {
            List<Future<Integer>> fs = new ArrayList<Future<Integer>>();
            for (int i = 0; i < n; i++) {
                final String salt = salts.get(i), target = targets.get(i);
                fs.add(pool.submit(new Callable<Integer>() {
                    @Override public Integer call() throws Exception { return solveOne(salt, target); }
                }));
            }
            for (int i = 0; i < n; i++) solutions.put(fs.get(i).get(30, TimeUnit.SECONDS).intValue());
        } finally {
            pool.shutdownNow();
        }

        JSONObject req = new JSONObject();
        req.put("token", token);
        req.put("solutions", solutions);
        String r = MefNet.request("POST", ENDPOINT + "redeem", null, req.toString());
        JSONObject ro;
        try { ro = new JSONObject(r); }
        catch (Throwable t) { throw new IllegalStateException("人机验证兑换响应异常：" + MefApi.clipText(r)); }
        if (!ro.optBoolean("success", false)) {
            String msg = ro.optString("message", "");
            throw new IllegalStateException("人机验证未通过" + (msg.length() > 0 ? " · " + msg : ""));
        }
        String cap = ro.optString("token", "");
        if (cap.length() == 0) {
            JSONObject d = ro.optJSONObject("data");
            if (d != null) cap = d.optString("token", "");
        }
        if (cap.length() == 0) throw new IllegalStateException("人机验证未返回令牌");
        return cap;
    }

    /** 官方 widget 的 d(e,t)：FNV-1a 种子 + xorshift32，输出 t 位小写 hex。 */
    static String prng(String seed, int len) {
        long r = 2166136261L; // uint32
        for (int i = 0; i < seed.length(); i++) {
            int v = (int) (r & 0xffffffffL);
            v ^= seed.charAt(i);
            // JS 里 (v<<k) 是 int32 溢出的 Number 值，相加后 >>>0 取 uint32
            r = ((long) v + (long) (v << 1) + (long) (v << 4) + (long) (v << 7)
                    + (long) (v << 8) + (long) (v << 24)) & 0xffffffffL;
        }
        StringBuilder sb = new StringBuilder();
        while (sb.length() < len) {
            int x = (int) r;
            x ^= x << 13;
            x ^= x >>> 17;
            x ^= x << 5;
            r = x & 0xffffffffL;
            sb.append(String.format("%08x", x & 0xffffffffL));
        }
        return sb.substring(0, len);
    }

    /** 官方 worker：SHA-256(UTF8(salt + nonce)) 的前 target 字节 == target。 */
    static int solveOne(String salt, String target) throws Exception {
        byte[] want = hexBytes(target);
        if (want.length == 0) throw new IllegalStateException("人机验证目标为空");
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (int nonce = 0; nonce < MAX_NONCE; nonce++) {
            byte[] in = (salt + nonce).getBytes("UTF-8");
            byte[] h = md.digest(in);
            boolean ok = true;
            for (int i = 0; i < want.length; i++) if (h[i] != want[i]) { ok = false; break; }
            if (ok) return nonce;
        }
        throw new IllegalStateException("人机验证求解超时");
    }

    private static byte[] hexBytes(String s) {
        int n = s.length() / 2;
        byte[] out = new byte[n];
        for (int i = 0; i < n; i++)
            out[i] = (byte) ((Character.digit(s.charAt(2 * i), 16) << 4)
                    | Character.digit(s.charAt(2 * i + 1), 16));
        return out;
    }
}
