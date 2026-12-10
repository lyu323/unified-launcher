package net.lyu323.unified.chm;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * v4.0.3「令牌为什么过期」——把机制讲清楚，而不是只弹一句「令牌过期」。
 *
 * 结论：令牌不是本 App 生成的，是 ChmlFrp 授权服务器签发的；
 * 有效期由服务端在 OAuth2 响应的 expires_in 里给，App 无权延长。
 * 所谓「半永久登录」本质是 refresh_token 静默续期，本 App 从 v2.7 起一直在做。
 */
public final class TokenCare {
    private TokenCare() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("chmlfrp", Context.MODE_PRIVATE);
    }

    public static String remaining(Context c) {
        long exp = sp(c).getLong("tokenExpires", 0);
        if (exp <= 0) return "未知（接口未返回 expires_in）";
        long d = exp - System.currentTimeMillis();
        if (d <= 0) return "已到期（本机令牌仍可用于启动隧道）";
        long min = d / 60000L;
        if (min < 60) return "约 " + min + " 分钟";
        long h = min / 60;
        if (h < 24) return "约 " + h + " 小时 " + (min % 60) + " 分";
        return "约 " + (h / 24) + " 天 " + (h % 24) + " 小时";
    }

    public static String state(Context c) {
        SharedPreferences p = sp(c);
        if (p.getString("token", "").length() == 0) return "未登录";
        if (p.getBoolean("refreshInvalid", false)) return "续期凭证已失效 · 需重新授权";
        if ("stale".equals(p.getString("tokenVerify", ""))) return "面板接口需重新授权";
        long exp = p.getLong("tokenExpires", 0);
        if (exp > 0 && System.currentTimeMillis() > exp) return "访问令牌已到期 · 可静默续期";
        return "正常";
    }

    public static String explain() {
        return "为什么令牌会过期、为什么不能「永久 / 半永久」\n\n"
             + "① 令牌不是本 App 造的\n"
             + "ChmlFrp 用 OAuth2 授权：授权服务器签发 access_token，并在响应里用 "
             + "expires_in 写明有效期（常见几分钟到几小时）。客户端只能保存，不能改有效期。\n\n"
             + "② 为什么故意设得短\n"
             + "access_token 是「持有即生效」的 bearer 凭证，谁拿到都能用。短有效期把泄露后的"
             + "可用窗口压到最小；若做成永不过期，一旦被复制就等于账号长期失守，且服务端无法"
             + "即时吊销。\n\n"
             + "③ 那「长期登录」怎么来的\n"
             + "靠 refresh_token（通常几天到几周）在后台换新 access_token，这就是本 App 的"
             + "「登录一次、下次免登录 / 静默续期」。所谓半永久其实是自动续期，不是令牌永生。\n\n"
             + "④ 为什么有时还是失效\n"
             + "改密码、在别处退出登录、服务端轮换 refresh_token、风控、授权被撤销、"
             + "refresh_token 自身到期（返回 invalid_grant）都会让续期失败。这些全由服务端决定，"
             + "App 无法阻止，也不该本地伪造一个「永久凭证」——那等于把长期密码明文留在手机里。\n\n"
             + "⑤ 为什么「令牌过期」隧道还能跑\n"
             + "两条路径不同：启动隧道用已拉到本机的配置文件（认证写在配置里，由 frpc 到节点"
             + "校验）；拉取配置 / 隧道列表走 v2 API 的 access_token。令牌过期时后者先失败，"
             + "前者不受影响。重新 OAuth 登录一次即可全部恢复。\n\n"
             + "本版做法：到期前 5 分钟自动续期、续期失败按状态去重提示、令牌状态页显示剩余"
             + "时间与一键重新授权，不再每次刷新都弹「令牌过期」打扰你。";
    }

    public static String statusText(Context c) {
        SharedPreferences p = sp(c);
        StringBuilder b = new StringBuilder("🔐 令牌状态\n\n");
        b.append("当前状态  ").append(state(c)).append('\n');
        b.append("剩余时间  ").append(remaining(c)).append('\n');
        b.append("续期凭证  ").append(p.getBoolean("refreshInvalid", false) ? "已失效"
                : p.getString("refreshToken", "").length() > 0 ? "已保存 · 可静默续期" : "未保存").append('\n');
        b.append("面板校验  ").append("ok".equals(p.getString("tokenVerify", "")) ? "通过"
                : "stale".equals(p.getString("tokenVerify", "")) ? "未通过" : "未校验").append('\n');
        long at = p.getLong("tokenVerifyAt", 0);
        b.append("上次校验  ").append(at > 0
                ? new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA)
                        .format(new java.util.Date(at)) : "—").append('\n');
        b.append('\n').append(explain());
        return b.toString();
    }
}
