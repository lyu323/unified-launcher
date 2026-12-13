package net.lyu323.unified;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * 【v4.2.0】页面骨架：顶部 AppBar 区 + 4 个可切换页面 + 底部 NavBar。
 *
 * 之前所有内容塞进一个 {@code root} LinearLayout 再套一层 ScrollView，
 * 一屏要滚很久、按钮 40 多个。现在：
 *
 * <pre>
 *  FrameLayout（外层，启动动画仍可叠在这里）
 *   └ LinearLayout(VERTICAL)
 *      ├ appBarSlot     顶部标题栏（每页自己换内容）
 *      ├ FrameLayout     内容区 weight=1，里面 4 个 ScrollView，只显示当前页
 *      └ NavBar          底部 4 Tab，固定高度
 * </pre>
 *
 * 切页只切 visibility，不重建 View：状态卡、计时器、输入内容都不会丢。
 * 用 Fragment 会更重，这里是纯 View 方案，零依赖、零生命周期坑。
 */
public final class UiFrame {
    private UiFrame() {}

    public static final int TAB_HOME  = 0;
    public static final int TAB_SITE  = 1;
    public static final int TAB_TOOLS = 2;
    public static final int TAB_ABOUT = 3;
    public static final String[] ICONS  = {"⌂", "◈", "⚙", "ⓘ"};
    public static final String[] LABELS = {"首页", "站点", "工具", "关于"};

    private static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static final class Frame {
        public final LinearLayout root;         // 整页根（交给 setContentView）
        public final LinearLayout appBarSlot;   // 顶部标题栏容器
        public final FrameLayout content;       // 内容区（4 个 ScrollView 叠放）
        public final ScrollView[] scrolls = new ScrollView[4];
        public final LinearLayout[] pages = new LinearLayout[4];
        public final NavBar.Item[] items = new NavBar.Item[4];
        public LinearLayout nav;
        public int current = TAB_HOME;
        private final OnTab onTab;
        Frame(LinearLayout r, LinearLayout a, FrameLayout c, LinearLayout n, OnTab t) {
            root = r; appBarSlot = a; content = c; nav = n; onTab = t;
        }

        public void select(int i) {
            if (i < 0 || i > 3) return;
            current = i;
            for (int k = 0; k < 4; k++) scrolls[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            NavBar.select(items, i);
            if (onTab != null) onTab.onTab(i);
        }
        public int current() { return current; }
        public LinearLayout page(int i) { return pages[i]; }
    }

    public interface OnTab { void onTab(int index); }

    public static Frame build(Context c, OnTab onTab,
                              View.OnClickListener onPlus) {
        final Frame f;
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Design.BG);
        // v4.3.0：允许水滴透镜冒出悬浮胶囊上缘（父容器不能裁剪子 View）
        root.setClipChildren(false);

        // ---- 顶部 AppBar 槽 ----
        LinearLayout appBar = new LinearLayout(c);
        appBar.setOrientation(LinearLayout.VERTICAL);
        // v4.3.1：Android 15+ 强制 edge-to-edge，标题不能再压到状态栏/挖孔上
        int sbH = 0;
        try {
            int rid = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (rid > 0) sbH = c.getResources().getDimensionPixelSize(rid);
        } catch (Throwable ignored) {}
        appBar.setPadding(dp(c, 18), sbH + dp(c, 8), dp(c, 18), dp(c, 10));
        root.addView(appBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        View abLine = new View(c);
        abLine.setBackgroundColor(Design.BAR_LINE);
        root.addView(abLine, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 1)));

        // ---- 内容区（weight=1）----
        FrameLayout content = new FrameLayout(c);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(content, clp);

        f = new Frame(root, appBar, content, null, onTab);
        for (int i = 0; i < 4; i++) {
            ScrollView sv = new ScrollView(c);
            sv.setFillViewport(true);
            sv.setVisibility(i == TAB_HOME ? View.VISIBLE : View.GONE);
            LinearLayout page = new LinearLayout(c);
            page.setOrientation(LinearLayout.VERTICAL);
            // 底部留够空间：滚动内容可以从半透明玻璃胶囊下面透出来
            page.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 92));
            sv.addView(page, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            content.addView(sv, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            f.scrolls[i] = sv; f.pages[i] = page;
        }

        // ---- 底部分隔线 + NavBar ----
        // v4.3.0：悬浮胶囊不需要贴底硬分隔线
        final Frame holder = f;
        View.OnClickListener[] acts = new View.OnClickListener[4];
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            acts[i] = new View.OnClickListener() {
                @Override public void onClick(View v) { holder.select(idx); }
            };
        }
        LinearLayout nav = NavBar.build(c, ICONS, LABELS, acts, f.items, onPlus);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        nlp.setMargins(0, 0, 0, 0);   // 胶囊自身带 14/6/14/12dp 外边距
        root.addView(nav, nlp);
        holder.nav = nav;
        NavBar.select(f.items, TAB_HOME);
        return f;
    }

    /** 8pt 网格：给任意 View 设置标准外边距。 */
    public static void margin(View v, int dpValue, Context c) {
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) v.getLayoutParams();
        if (p == null) return;
        p.topMargin = dp(c, dpValue); v.setLayoutParams(p);
    }

    /** 页面大标题（每页第一眼）。 */
    public static android.widget.TextView pageTitle(Context c, String s) {
        android.widget.TextView t = new android.widget.TextView(c);
        t.setText(s); t.setTextSize(21);
        t.setTextColor(Design.TEXT);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    /** 页面副标题。 */
    public static android.widget.TextView pageSub(Context c, String s) {
        android.widget.TextView t = new android.widget.TextView(c);
        t.setText(s); t.setTextSize(11.5f);
        t.setTextColor(Design.MUTED);
        t.setLineSpacing(dp(c, 2), 1f);
        return t;
    }

    /** 分组标题：左侧 3dp 色条 + 文字，替代满屏按钮之间的空隙。 */
    public static LinearLayout groupTitle(Context c, String s) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(c);
        android.graphics.drawable.GradientDrawable g =
                new android.graphics.drawable.GradientDrawable();
        g.setColor(Design.ACCENT); g.setCornerRadius(dp(c, 2));
        bar.setBackground(g);
        l.addView(bar, new LinearLayout.LayoutParams(dp(c, 3), dp(c, 15)));
        android.widget.TextView t = new android.widget.TextView(c);
        t.setText("  " + s); t.setTextSize(13);
        t.setTextColor(Design.TEXT);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        l.addView(t);
        return l;
    }
}
