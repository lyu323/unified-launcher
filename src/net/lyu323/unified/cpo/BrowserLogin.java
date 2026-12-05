package net.lyu323.unified.cpo;

import android.app.Activity;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;

/**
 * v4.0.3「浏览器登录辅助」。
 *
 * 如实说明：Cpolar 官方没有给第三方移动端用的 OAuth 授权页 / 回调 scheme，
 * 它的登录是「官网账号 → 后台验证页复制 authtoken → 粘贴到客户端」。
 * 因此本 App **不能**像 ChmlFrp 那样弹浏览器授权再自动回调拿令牌，
 * 也不能伪造一个授权端点。能做的、也是官方流程的是：
 *   一键打开官网登录/验证页 → 用户自己登录并复制 → 回到 App 自动识别剪贴板 → 一键导入。
 * 全程不代管账号、不碰密码、不上传任何东西。
 */
public final class BrowserLogin {
    private BrowserLogin() {}

    public static final String LOGIN_URL = "https://dashboard.cpolar.com/login";
    public static final String VERIFY_URL = "https://dashboard.cpolar.com/verification";
    public static final String DOWNLOAD_URL = "https://www.cpolar.com/download";

    public static String guide() {
        return "为什么 Cpolar 没有「浏览器授权登录」\n\n"
             + "ChmlFrp 提供 v2 API 的 OAuth2 授权端点，所以能拉起浏览器授权后回调拿令牌；\n"
             + "Cpolar 官方移动/命令行客户端的认证方式是：\n"
             + "  ① 在官网登录账号 → ② 后台「验证」页复制 authtoken → ③ 粘贴进 cpolar.yml。\n"
             + "官方没有开放第三方 OAuth 授权页/回调，App 不能凭空造一个，"
             + "也不该代管你的账号密码。\n\n"
             + "本版补的是「浏览器登录辅助」：\n"
             + "  点「🌐 打开官网登录」→ 浏览器里登录 → 在验证页复制 authtoken → 回到本 App，\n"
             + "  会自动识别剪贴板并弹出一键导入，不用手动长按粘贴。\n\n"
             + "authtoken 只写入本机 cpolar.yml，不在命令行参数里、不上传、不出现在日志。\n"
             + "免费版随机域名约 24 小时变化，与登录方式无关。";
    }

    /** 从剪贴板提取 authtoken，兼容整行「cpolar authtoken xxxx」与纯 token。 */
    public static String readTokenFromClipboard(Context c) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || cm.getPrimaryClip() == null
                    || cm.getPrimaryClip().getItemCount() == 0) return "";
            CharSequence cs = cm.getPrimaryClip().getItemAt(0).getText();
            if (TextUtils.isEmpty(cs)) return "";
            String s = cs.toString().trim();
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(?i)authtoken\\s+([A-Za-z0-9_\\-]{8,})").matcher(s);
            if (m.find()) return m.group(1);
            if (s.length() >= 8 && s.matches("[A-Za-z0-9_\\-]+")) return s;
            return "";
        } catch (Throwable t) { return ""; }
    }

    public static void open(Activity a, String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {}
    }
}
