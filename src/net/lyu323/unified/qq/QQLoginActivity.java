package net.lyu323.unified.qq;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * v6.5.6：QQ 互联授权改在 App 内 WebView 完成。
 * 之前用外部浏览器打开 response_type=token 的授权页，token 在 URL fragment 里，
 * 浏览器既不会把 fragment 交给自定义 scheme，也不会自动切回 App——
 * 表现就是「登录后留在浏览器，App 不显示登录」。WebView 能直接读到完整 URL，
 * 授权一完成就在 App 内接住 token，无需外部回跳。
 */
public class QQLoginActivity extends Activity {
    private WebView web;
    private boolean done = false;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 外部浏览器若确实回跳进来，直接接住 token，不再开一次授权页
        Uri back = getIntent() == null ? null : getIntent().getData();
        if (back != null) {
            done = true;
            QQLogin.handleCallback(getApplicationContext(), back, new QQLogin.Callback() {
                @Override public void onDone(final boolean ok, final String msg) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            try { Toast.makeText(QQLoginActivity.this, msg, Toast.LENGTH_LONG).show(); }
                            catch (Throwable ignored) {}
                            finish();
                        }
                    });
                }
            });
            return;
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF7FAFF);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(24, 18, 24, 18);
        bar.setBackgroundColor(0xFFFFFFFF);
        TextView t = new TextView(this);
        t.setText("QQ 互联授权登录");
        t.setTextSize(16);
        t.setTextColor(0xFF1F2937);
        t.getPaint().setFakeBoldText(true);
        bar.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView close = new TextView(this);
        close.setText("关闭");
        close.setTextSize(14);
        close.setTextColor(0xFF12B7F5);
        close.setPadding(20, 8, 4, 8);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        bar.addView(close);
        root.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setUserAgentString(web.getSettings().getUserAgentString()
                + " UnifiedLauncher/QQConnect");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (capture(url)) return true;
                // QQ / 腾讯系 deep link 交给系统，别在 WebView 里空转
                if (url.startsWith("mqq") || url.startsWith("wtloginmqq")
                        || url.startsWith("qqlogin") || url.startsWith("tencent")) {
                    try { startActivity(new android.content.Intent(
                            android.content.Intent.ACTION_VIEW, Uri.parse(url))); }
                    catch (Throwable ignored) {}
                    return true;
                }
                return false;
            }
            @Override public void onPageFinished(WebView v, String url) {
                // fragment 不发给服务器，但 WebView 的最终 URL 里保留着，授权完成后补一次判定
                capture(url);
                String frag = web.getUrl() == null ? "" : Uri.parse(web.getUrl()).getFragment();
                if (frag != null && frag.length() > 0) capture("http://callback/?" + frag);
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        String url = QQLogin.authUrl(getApplicationContext());
        try { web.loadUrl(url); } catch (Throwable ignored) { finish(); }
    }

    /** 接住 access_token：无论落在自定义 scheme、http 回调页还是 fragment 都能识别。 */
    private boolean capture(String url) {
        if (done || url == null) return false;
        Uri u = Uri.parse(url);
        String all = (u.getFragment() == null ? "" : u.getFragment() + "&")
                + (u.getQuery() == null ? "" : u.getQuery());
        if (!all.contains("access_token=") && !all.contains("error=")) return false;
        done = true;
        QQLogin.handleCallback(getApplicationContext(), u, new QQLogin.Callback() {
            @Override public void onDone(final boolean ok, final String msg) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        try { Toast.makeText(QQLoginActivity.this, msg, Toast.LENGTH_LONG).show(); }
                        catch (Throwable ignored) {}
                        finish();
                    }
                });
            }
        });
        return true;
    }

    @Override protected void onDestroy() {
        try { if (web != null) web.destroy(); } catch (Throwable ignored) {}
        super.onDestroy();
    }
}
