package net.lyu323.unified.mef;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import org.json.JSONObject;

/**
 * Magic Link 浏览器一键授权回跳。
 *
 * 邮件里的登录链接形如 unified://mefrp/mverify?mid=xxx，点开后回到本 Activity，
 * 用 /public/mlogin/verify?mid=xxx 换取官方访问密钥并写入本机，然后回到统一壳主界面。
 * 与官方前端 VerifyMagicLink.vue 的验证流程一致，只是把 callback 指回 App。
 */
public class MefAuthActivity extends Activity {

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String mid = mid(getIntent());
        if (mid.length() == 0) {
            fail("链接里没有找到 mid 参数", "请从邮箱里重新打开登录链接；或复制整条链接，在 App 的「ME Frp 登录」里用「粘贴登录链接」完成。");
            return;
        }
        Toast.makeText(this, "正在完成 ME Frp 一键授权…", Toast.LENGTH_SHORT).show();
        final String m = mid;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String body = MefAuthApi.magicVerify(m);
                    final String token = MefAuthApi.loginToken(body);
                    if (token.length() < 8) throw new IllegalStateException("官方未返回访问密钥");
                    JSONObject d = MefApi.dataObject(body);
                    if (d != null) {
                        MefStore.sp(MefAuthActivity.this).edit()
                                .putString("mef_username", d.optString("username", ""))
                                .putString("mef_group", d.optString("group", "")).commit();
                    }
                    MefStore.saveToken(MefAuthActivity.this, token);
                    MefStore.markLogin(MefAuthActivity.this);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            Toast.makeText(MefAuthActivity.this, "ME Frp 一键授权成功", Toast.LENGTH_LONG).show();
                            try {
                                startActivity(new Intent(MefAuthActivity.this,
                                        net.lyu323.unified.UnifiedActivity.class)
                                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                        .putExtra("mef_authorized", true));
                            } catch (Throwable ignored) {}
                            finish();
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            fail("官方验证失败：" + t.getMessage(),
                                    "登录链接可能已被使用或过期。可复制邮件里的整条链接，在 App 的「ME Frp 登录」里用「粘贴登录链接」重试。");
                        }
                    });
                }
            }
        }, "mef-magic-verify").start();
    }

    /** 从 unified://mefrp/mverify?mid=xxx 或普通 https://...mverify?mid=xxx 里取 mid。 */
    public static String mid(Intent i) {
        if (i == null) return "";
        Uri u = i.getData();
        if (u == null) return "";
        String q = u.getQueryParameter("mid");
        if (q != null && q.length() > 0) return q.trim();
        return "";
    }

    /** 从任意粘贴的链接 / 纯 mid 里提取 mid（给 App 内兜底入口用）。 */
    public static String midFromText(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.length() == 0) return "";
        int p = t.indexOf("mid=");
        if (p >= 0) {
            String v = t.substring(p + 4);
            int e = v.indexOf('&');
            if (e >= 0) v = v.substring(0, e);
            int h = v.indexOf('#');
            if (h >= 0) v = v.substring(0, h);
            try { return java.net.URLDecoder.decode(v.trim(), "UTF-8"); }
            catch (Throwable ignored) { return v.trim(); }
        }
        // 纯 mid：只允许常见的安全字符，避免把一整段说明文字当成 mid
        if (t.matches("[A-Za-z0-9_\\-=.]{6,200}")) return t;
        return "";
    }

    private void fail(String title, String msg) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg)
                .setPositiveButton("打开 ME Frp 面板", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try { startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse(MefAuthApi.PANEL_ORIGIN + "/"))); } catch (Throwable ignored) {}
                        finish();
                    }
                })
                .setNegativeButton("关闭", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { finish(); }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override public void onCancel(DialogInterface d) { finish(); }
                }).show();
    }
}
