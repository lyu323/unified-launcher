package net.lyu323.unified.qzhua;

import android.app.Activity;
import android.content.Intent;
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
 * v6.5.6：轻爪账号 OAuth 授权在 App 内 WebView 完成。
 * 已审核通过的客户端回调是 chmlfrp://oauth/callback；外置浏览器不会把这个
 * 自定义 scheme 交还给 App，所以这里直接拦截回跳并转发给统一壳换 token。
 */
public class QzhuaAuthActivity extends Activity {
    private WebView web;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF7FAFF);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(24, 18, 24, 18);
        bar.setBackgroundColor(0xFFFFFFFF);
        TextView t = new TextView(this);
        t.setText("轻爪账号 · 授权登录");
        t.setTextSize(16);
        t.setTextColor(0xFF1F2937);
        t.getPaint().setFakeBoldText(true);
        bar.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView close = new TextView(this);
        close.setText("关闭");
        close.setTextSize(14);
        close.setTextColor(0xFF2F80ED);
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
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (url == null) return false;
                if (isCallback(url)) { forward(url); return true; }
                if (isError(url)) {
                    Toast.makeText(QzhuaAuthActivity.this,
                            "授权服务器返回 400：核对客户端 ID 与回调地址", Toast.LENGTH_LONG).show();
                    return false;
                }
                return false;
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        String url = getIntent().getStringExtra("authUrl");
        if (url == null || url.length() == 0) { finish(); return; }
        try { web.loadUrl(url); } catch (Throwable ignored) { finish(); }
    }

    private boolean isCallback(String url) {
        Uri u = Uri.parse(url);
        String s = u.getScheme();
        return ("chmlfrp".equals(s) || "chmlerp".equals(s))
                && "oauth".equals(u.getHost()) && u.getQueryParameter("code") != null;
    }

    private boolean isError(String url) {
        Uri u = Uri.parse(url);
        return "/error".equals(u.getPath()) || url.contains("Whitelabel Error");
    }

    private void forward(String url) {
        try {
            Intent i = new Intent(this, net.lyu323.unified.UnifiedActivity.class);
            i.setData(Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            Toast.makeText(this, "授权完成，正在写入永久登录", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "回跳失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
        finish();
    }

    @Override protected void onDestroy() {
        try { if (web != null) web.destroy(); } catch (Throwable ignored) {}
        super.onDestroy();
    }
}
