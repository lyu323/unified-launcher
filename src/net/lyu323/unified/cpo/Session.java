package net.lyu323.unified.cpo;

import android.content.Context;
import android.content.SharedPreferences;

import net.lyu323.unified.Vault;

/**
 * 登录会话（对齐 ChmlFrp 的「登录一次，下次不用再登录」）。
 *
 * 与 ChmlFrp 不同：Cpolar 官方没有公开 OAuth / refresh_token 端点，
 * 所以这里不伪造续期请求，做的是「本机 authtoken 档案 + 启动时静默校验」：
 *  · 令牌只存本机 sp("cpolar")，与旧版 key 完全兼容，覆盖安装不丢；
 *  · 启动时读一次本地 4040 状态，能连上就标记「校验通过」；连不上也不清令牌，
 *    因为隧道没启动时 4040 本来就不存在，不能据此判令牌失效；
 *  · 状态文案明确区分「本机已保持登录」与「面板接口是否可达」，不自相矛盾。
 */
public final class Session {
    private Session() {}

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("cpolar", Context.MODE_PRIVATE);
    }

    /** 保存/更新当前档案；label 为空时自动用短令牌做名字。 */
    public static void save(Context c, String token, String label) {
        String t = token == null ? "" : token.trim();
        String l = (label == null || label.trim().length() == 0)
                ? shortLabel(t) : label.trim();
        // v6.7：authtoken 进 Keystore 加密档案，SP 不再留明文
        Vault.migrate(c);
        Vault.putCurrent(c, "cpo", t, "", l, "", "");
        p(c).edit().putBoolean("loggedIn", t.length() > 0)
                .putLong("loginAt", System.currentTimeMillis()).commit();
    }

    /** 短标签：只显示令牌前 8 位，绝不写完整令牌到 UI / 日志。 */
    public static String shortLabel(String t) {
        String s = t == null ? "" : t.trim();
        return s.length() > 8 ? s.substring(0, 8) + "…" : s;
    }

    /** 兼容旧版：MainActivity 直接写 sp("token") 也认。 */
    public static String token(Context c) {
        Vault.migrate(c);
        return Vault.token(c, "cpo");
    }

    public static boolean loggedIn(Context c) {
        // v6.8：只看加密档案里的真实令牌。旧版还认一个独立 SP 标志，
        // 退出/删除账号后标志残留，会把「已退出」继续显示成「已登录」。
        return token(c).length() > 0;
    }

    public static String label(Context c) {
        String l = Vault.label(c, "cpo");
        return l.length() > 0 ? l : shortLabel(token(c));
    }

    public static long since(Context c) {
        return p(c).getLong("loginAt", 0L);
    }

    /** 启动时静默校验：只在本机做，不向任何第三方发令牌。 */
    public static boolean ensure(Context c) {
        if (!loggedIn(c)) return false;
        String s = CpolarApi.fetchLocal(c);
        boolean apiUp = s.length() > 0;
        p(c).edit().putBoolean("lastVerifyOk", apiUp)
                .putLong("lastVerifyAt", System.currentTimeMillis()).commit();
        return true;
    }

    public static boolean lastVerifyOk(Context c) {
        return p(c).getBoolean("lastVerifyOk", false);
    }

    public static String statusText(Context c) {
        if (!loggedIn(c)) return "未登录 · 请粘贴 authtoken";
        boolean ok = lastVerifyOk(c);
        return "✓ 已保持登录 · 本机令牌" + (ok ? " · 本地接口可达" : " · 隧道未启动，接口不可达（不影响令牌）");
    }

    public static String expiryLabel(Context c) {
        long t = since(c);
        if (t <= 0) return "从未保存";
        long d = (System.currentTimeMillis() - t) / 86400000L;
        return d == 0 ? "今天保存" : d + " 天前保存";
    }

    /** 退出登录：清令牌与档案标记，但保留隧道配置（与 ChmlFrp 行为一致）。 */
    public static void clear(Context c) {
        Vault.logout(c, "cpo");
        p(c).edit().putBoolean("loggedIn", false).putBoolean("lastVerifyOk", false)
                .remove("loginAt").commit();
    }
}
