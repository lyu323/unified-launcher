package net.lyu323.unified.ai;

/*
 * 功能页 AI 面板 · v6.7.2
 * ============================================================================
 * 取代原先两个「未知」分段与「正在开发中，敬请期待」占位卡：
 *   功能 → AI 助手   四种形态切换 + 输入 + 结果
 *   功能 → AI 设置   云端 / 本机模型连接配置
 *
 * 不碰底栏、不碰签名、不碰引擎注册表；配色走 Theme，玻璃模式下沿用
 * LiquidGlass 的 2px 描边与高光层级，零外部依赖。
 */

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import net.lyu323.unified.LogPulse;
import net.lyu323.unified.Theme;

public final class AiPanel {
    private final Context c;
    private final Theme.Palette p;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final int edge;

    public AiPanel(Context ctx) {
        c = ctx;
        p = Theme.of(ctx);
        edge = p.darkSkin ? 0xFFDDE6F4 : 0xFF8592A6;
    }

    private int dp(float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }
    private LinearLayout.LayoutParams lp(int top) {
        LinearLayout.LayoutParams x = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        x.topMargin = dp(top);
        return x;
    }
    private GradientDrawable cardBg(float rad) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(p.card); g.setCornerRadius(dp(rad));
        g.setStroke(2, Theme.alpha(edge, 0x55));
        return g;
    }
    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }
    private EditText input(String hint, String value, boolean secret) {
        EditText e = new EditText(c);
        e.setHint(hint); e.setHintTextColor(p.muted); e.setTextColor(p.text);
        e.setTextSize(12.5f); e.setText(value == null ? "" : value);
        e.setSingleLine(true);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        if (secret) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Theme.alpha(p.line, 0x28)); g.setCornerRadius(dp(12));
        g.setStroke(1, Theme.alpha(edge, 0x40));
        e.setBackground(g);
        return e;
    }
    private TextView button(String s, final View.OnClickListener act) {
        TextView t = text(s, 13, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(11), dp(16), dp(11));
        GradientDrawable g = new GradientDrawable();
        g.setColor(p.accent); g.setCornerRadius(dp(14));
        t.setBackground(g);
        t.setOnClickListener(act);
        return t;
    }
    private LinearLayout card() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(14), dp(14), dp(14), dp(14));
        l.setBackground(cardBg(18));
        return l;
    }
    private void log(String msg) {
        try {
            String ts = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss",
                    java.util.Locale.getDefault()).format(new java.util.Date());
            String out = LogPulse.feed(ts, "I", "AI", msg, System.currentTimeMillis());
            if (out.length() == 0) return;
            java.io.FileOutputStream os = new java.io.FileOutputStream(
                    new java.io.File(c.getFilesDir(), "runtime.log"), true);
            os.write(out.getBytes("UTF-8")); os.close();
        } catch (Throwable ignored) {}
    }
    private String clip(String s, int n) {
        if (s == null) return "";
        s = s.replace('\n', ' ').trim();
        return s.length() > n ? s.substring(0, n) + "…" : s;
    }

    // ------------------------------------------------------------------ AI 助手
    public View assistant() {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView intro = text("四种形态共用一套入口：本地排障不联网，云端与本机模型只在你点运行时发起，选节点只给草稿不自动执行。",
                11.5f, p.muted, false);
        intro.setLineSpacing(dp(3), 1f);
        root.addView(intro, lp(0));

        // 模式分段
        final LinearLayout seg = new LinearLayout(c);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setPadding(dp(5), dp(5), dp(5), dp(5));
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(p.card); sg.setCornerRadius(dp(16)); sg.setStroke(2, Theme.alpha(edge, 0x55));
        seg.setBackground(sg);
        final TextView[] tabs = new TextView[AiEngine.MODE_NAMES.length];
        final int[] mode = {AiEngine.MODE_LOCAL};
        final EditText[] inputRef = new EditText[1];
        final TextView[] statusRef = new TextView[1];
        final TextView[] resultRef = new TextView[1];

        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            TextView t = text(AiEngine.MODE_NAMES[i], 11.5f, p.muted, i == 0);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(4), dp(9), dp(4), dp(9));
            GradientDrawable g = new GradientDrawable();
            g.setColor(i == 0 ? p.accent : 0x00000000); g.setCornerRadius(dp(12));
            t.setBackground(g);
            t.setTextColor(i == 0 ? Color.WHITE : p.muted);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mode[0] = idx;
                    for (int k = 0; k < tabs.length; k++) {
                        boolean on = k == idx;
                        GradientDrawable x = new GradientDrawable();
                        x.setColor(on ? p.accent : 0x00000000); x.setCornerRadius(dp(12));
                        tabs[k].setBackground(x);
                        tabs[k].setTextColor(on ? Color.WHITE : p.muted);
                        tabs[k].setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
                    }
                    inputRef[0].setHint(hintOf(mode[0]));
                    statusRef[0].setText("已切到「" + AiEngine.MODE_NAMES[idx] + "」");
                    log("切换 AI 形态 · " + AiEngine.MODE_NAMES[idx]);
                }
            });
            tabs[i] = t;
            seg.addView(t, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(seg, lp(12));

        // 输入卡
        LinearLayout inCard = card();
        inCard.addView(text("想问什么", 13, p.text, true), lp(0));
        final EditText et = new EditText(c);
        et.setHint(hintOf(0)); et.setHintTextColor(p.muted); et.setTextColor(p.text);
        et.setTextSize(12.5f); et.setGravity(Gravity.TOP);
        et.setMinLines(2); et.setMaxLines(4);
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable eg = new GradientDrawable();
        eg.setColor(Theme.alpha(p.line, 0x28)); eg.setCornerRadius(dp(12));
        eg.setStroke(1, Theme.alpha(edge, 0x40));
        et.setBackground(eg);
        inputRef[0] = et;
        inCard.addView(et, lp(10));
        final TextView status = text("就绪 · 选一种形态再点运行", 11, p.muted, false);
        statusRef[0] = status;
        inCard.addView(status, lp(8));
        root.addView(inCard, lp(12));

        // 按钮行
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final TextView[] resultHolder = new TextView[1];
        TextView go = button("运行", new View.OnClickListener() {
            @Override public void onClick(View v) {
                final int m = mode[0];
                final String q = et.getText().toString();
                status.setText("正在执行「" + AiEngine.MODE_NAMES[m] + "」…");
                log("发起 AI · " + AiEngine.MODE_NAMES[m] + " · 问题长度 " + q.length());
                new Thread(new Runnable() {
                    @Override public void run() {
                        AiEngine.ask(c, m, q, new AiEngine.Callback() {
                            @Override public void onResult(final String r) {
                                h.post(new Runnable() {
                                    @Override public void run() {
                                        resultHolder[0].setText(r);
                                        // v6.7.3：失败结果不能报「完成」
                                        boolean bad = r.startsWith("执行失败")
                                                || r.startsWith("云端返回 HTTP")
                                                || r.startsWith("云端返回了空内容")
                                                || r.startsWith("本机模型没连上")
                                                || r.startsWith("本机模型返回了空内容")
                                                || r.startsWith("连不上云端地址")
                                                || r.startsWith("HTTPS 握手失败");
                                        status.setText((bad ? "未完成 · " : "完成 · ")
                                                + AiEngine.MODE_NAMES[m] + " · 结果 " + r.length() + " 字");
                                        log((bad ? "AI 未完成 · " : "AI 完成 · ")
                                                + AiEngine.MODE_NAMES[m] + " · 结果长度 " + r.length());
                                    }
                                });
                            }
                        });
                    }
                }, "ai-ask").start();
            }
        });
        row.addView(go);
        TextView copy = text("复制结果", 12, p.accent, true);
        copy.setPadding(dp(16), dp(11), dp(8), dp(11));
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String s = resultHolder[0].getText().toString();
                if (s.length() == 0) { status.setText("还没有结果可复制"); return; }
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            c.getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("AI 结果", s));
                    status.setText("已复制结果");
                } catch (Throwable t) { status.setText("复制失败"); }
            }
        });
        row.addView(copy);
        root.addView(row, lp(10));

        // 结果卡
        LinearLayout out = card();
        out.addView(text("结果", 13, p.text, true), lp(0));
        ScrollView sv = new ScrollView(c);
        final TextView res = text("点上面的「运行」开始。\n\n本地排障会读最近的运行日志给中文归因；云端对话与本机模型需要先在「AI 设置」里配置；智能选节点只给推荐与配置草稿。",
                12, p.muted, false);
        res.setLineSpacing(dp(3), 1f);
        res.setTextIsSelectable(true);
        resultHolder[0] = res; resultRef[0] = res;
        sv.addView(res);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
        sp.topMargin = dp(8);
        out.addView(sv, sp);
        root.addView(out, lp(12));
        // v6.7.3：连接配置收进 AI 助手，顶部「AI 设置」分段让位给新功能
        root.addView(configSection(), lp(12));
        return root;
    }

    private static String hintOf(int m) {
        switch (m) {
            case AiEngine.MODE_CLOUD:  return "问点什么，例如：为什么隧道启动后官方还是离线";
            case AiEngine.MODE_OLLAMA: return "问点什么，走本机 127.0.0.1 的 ollama";
            case AiEngine.MODE_NODE:   return "可填引擎名（SELF / CHM / SAK / OFR / CFD），留空按 SELF 给草稿";
            default:                   return "可补充现象，留空则直接按最近日志给诊断";
        }
    }

    // ------------------------------------------------------------------ 连接配置（折叠，收在 AI 助手里）
    public View configSection() {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(View.GONE);
        final TextView head = text("连接配置  ⌄", 13, p.text, true);
        head.setPadding(dp(14), dp(12), dp(14), dp(12));
        head.setBackground(cardBg(16));
        head.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean open = body.getVisibility() != View.VISIBLE;
                body.setVisibility(open ? View.VISIBLE : View.GONE);
                head.setText(open ? "连接配置  ⌃" : "连接配置  ⌄");
                log(open ? "展开 AI 连接配置" : "收起 AI 连接配置");
            }
        });
        root.addView(head, lp(0));

        final TextView status = text("配置只存本机私有存储，不进 APK、不写日志、不随源码分发。",
                11.5f, p.muted, false);
        status.setLineSpacing(dp(3), 1f);
        body.addView(status, lp(8));

        // 云端
        LinearLayout cloud = card();
        cloud.addView(text("云端大模型（OpenAI 兼容）", 13, p.text, true), lp(0));
        final EditText base = input("Base URL，如 https://api.example.com/v1",
                AiEngine.cfg(c, "cloud_base", ""), false);
        final EditText key = input("API Key", AiEngine.cfg(c, "cloud_key", ""), true);
        final EditText model = input("模型名", AiEngine.cfg(c, "cloud_model", "gpt-4o-mini"), false);
        cloud.addView(base, lp(10)); cloud.addView(key, lp(8)); cloud.addView(model, lp(8));
        cloud.addView(button("保存云端配置", new View.OnClickListener() {
            @Override public void onClick(View v) {
                String u = base.getText().toString().trim();
                boolean fixed = false;
                if (u.toLowerCase().startsWith("http://")
                        && !u.toLowerCase().startsWith("http://127.0.0.1")
                        && !u.toLowerCase().startsWith("http://localhost")) {
                    u = "https://" + u.substring("http://".length());
                    base.setText(u);
                    fixed = true;
                }
                AiEngine.setCfg(c, "cloud_base", u);
                AiEngine.setCfg(c, "cloud_key", key.getText().toString());
                AiEngine.setCfg(c, "cloud_model", model.getText().toString());
                status.setText(fixed ? "已保存 · 明文 http 已自动改为 https（系统只允许回环明文）"
                        : "云端配置已保存到本机");
                log("保存云端 AI 配置（不含密钥）" + (fixed ? " · 明文地址已升级 HTTPS" : ""));
            }
        }), lp(12));
        body.addView(cloud, lp(12));

        // 本机模型
        LinearLayout local = card();
        local.addView(text("本机模型（ollama / llama-server）", 13, p.text, true), lp(0));
        final EditText port = input("端口，默认 11434", AiEngine.cfg(c, "ollama_port", "11434"), false);
        final EditText lmodel = input("模型名", AiEngine.cfg(c, "ollama_model", "qwen2.5:0.5b"), false);
        local.addView(port, lp(10)); local.addView(lmodel, lp(8));
        local.addView(button("保存本机配置", new View.OnClickListener() {
            @Override public void onClick(View v) {
                AiEngine.setCfg(c, "ollama_port", port.getText().toString());
                AiEngine.setCfg(c, "ollama_model", lmodel.getText().toString());
                status.setText("本机模型配置已保存");
                log("保存本机 AI 配置");
            }
        }), lp(12));
        body.addView(local, lp(12));

        LinearLayout note = card();
        note.addView(text("使用边界", 13, p.text, true), lp(0));
        note.addView(text("· 本地排障与智能选节点完全不联网，不产生任何外部请求\n"
                + "· 云端只在你点「运行」时向填写的 Base URL 发一次 /chat/completions\n"
                + "· 明文 HTTP 仅允许 127.0.0.1，其余一律 TLS；填了外部 http 会自动改用 https\n"
                + "· 结果可复制，日志只记形态名与长度，不记密钥、URL 与问题全文\n"
                + "· 智能选节点只给推荐与草稿，不会自动改配置或启动内核",
                11.5f, p.muted, false), lp(8));
        body.addView(note, lp(12));
        root.addView(body, lp(8));
        return root;
    }
}
