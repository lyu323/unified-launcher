package net.lyu323.unified;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 【v4.2.0】底部导航栏（4 个 Tab）。
 *
 * 纯代码绘制、零依赖、不引 Fragment / BottomNavigationView：
 *   · 每个 Tab 是「图标 + 文字」的竖直胶囊，选中态用 Design.ACCENT +
 *     暗薄荷底 + 顶部 2dp 指示条，未选中完全透明
 *   · 提供 {@link #setBadge(int, String)} 让「工具」页显示待办数量
 *   · 点击只回调，不自己切页面（切页由 UiFrame 统一管）
 *
 * 这是把 v4.1.0 那个「一屏堆 40 多个按钮」拆开的骨架之一。
 */
public final class NavBar {
    private NavBar() {}

    private static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static final class Item {
        public final View root;
        public final TextView icon, label, badge;
        public final View indicator;
        Item(View r, TextView i, TextView l, TextView b, View ind) {
            root = r; icon = i; label = l; badge = b; indicator = ind;
        }
    }

    /** 生成整条导航栏；tabs 顺序即页码顺序。 */
    public static LinearLayout build(Context c, String[] icons, String[] labels,
                                     View.OnClickListener[] acts, final Item[] out) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Design.NAV_BG);
        bar.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 10));
        bar.setGravity(Gravity.CENTER_VERTICAL);

        View topLine = new View(c);
        topLine.setBackgroundColor(Design.BAR_LINE);
        // 顶部分隔线由外层 FrameLayout 画（见 UiFrame），这里只做栏体

        for (int i = 0; i < labels.length; i++) {
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(c, 4), dp(c, 6), dp(c, 4), dp(c, 5));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, dp(c, 58), 1f);
            item.setLayoutParams(ilp);

            View ind = new View(c);
            GradientDrawable ig = new GradientDrawable();
            ig.setColor(Design.ACCENT); ig.setCornerRadius(dp(c, 2));
            ind.setBackground(ig);
            item.addView(ind, new LinearLayout.LayoutParams(dp(c, 22), dp(c, 2)));

            TextView ic = new TextView(c);
            ic.setText(icons[i]); ic.setTextSize(19);
            ic.setGravity(Gravity.CENTER);
            ic.setTextColor(Design.FAINT);
            LinearLayout.LayoutParams iclp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            iclp.topMargin = dp(c, 3);
            item.addView(ic, iclp);

            TextView lb = new TextView(c);
            lb.setText(labels[i]); lb.setTextSize(10.5f);
            lb.setGravity(Gravity.CENTER);
            lb.setSingleLine(true);
            lb.setTextColor(Design.FAINT);
            item.addView(lb, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            TextView badge = new TextView(c);
            badge.setText(""); badge.setTextSize(9);
            badge.setTextColor(Design.BG);
            badge.setGravity(Gravity.CENTER);
            badge.setVisibility(View.GONE);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Design.ACCENT); bg.setCornerRadius(dp(c, 8));
            badge.setBackground(bg);
            badge.setPadding(dp(c, 5), dp(c, 1), dp(c, 5), dp(c, 1));
            item.addView(badge, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            final int idx = i;
            item.setOnClickListener(acts[i]);
            bar.addView(item);
            out[i] = new Item(item, ic, lb, badge, ind);
        }
        return bar;
    }

    /** 刷新选中态。 */
    public static void select(Item[] items, int active) {
        for (int i = 0; i < items.length; i++) {
            Item it = items[i];
            if (it == null) continue;
            boolean on = i == active;
            GradientDrawable g = new GradientDrawable();
            g.setColor(on ? Design.NAV_ACTIVE : Design.NAV_IDLE);
            float dens = it.root.getResources().getDisplayMetrics().density;
            g.setCornerRadius((int) (14 * dens + 0.5f));
            it.root.setBackground(g);
            it.icon.setTextColor(on ? Design.ACCENT : Design.FAINT);
            it.label.setTextColor(on ? Design.ACCENT : Design.FAINT);
            it.label.setTypeface(null, on ? android.graphics.Typeface.BOLD
                    : android.graphics.Typeface.NORMAL);
            it.indicator.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        }
    }

    public static void setBadge(Item it, String s) {
        if (it == null) return;
        if (s == null || s.length() == 0) { it.badge.setVisibility(View.GONE); return; }
        it.badge.setText(s); it.badge.setVisibility(View.VISIBLE);
    }
}
