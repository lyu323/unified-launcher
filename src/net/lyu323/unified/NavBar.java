package net.lyu323.unified;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.lyu323.unified.ui.LiquidGlass;

/**
 * 【v4.3.0】底部导航 = 液态玻璃 Dock（委托 {@link GlassDock} 实现）。
 *
 * 这一版把用户给的「酷安液态玻璃底栏」五件事接进来了：
 *  ① 悬浮胶囊（四周留空 / 半透明 / 内容透出 / 选中项浅灰小胶囊）
 *  ② 按住冒出水滴玻璃透镜，松手缩回
 *  ③ 透镜内放大图标 + RGB 错位彩边 + 高光 + 阴影
 *  ④ 跟手移动、快速滑动拉长、松手过冲弹簧吸附到最近 Tab 并切页
 *  ⑤ 胶囊上缘中间「＋」仅点击（快捷菜单），拖拽吸附时不在候选里
 *
 * 保留 v4.2.0 的全部公开 API（Item / build / select / setBadge），
 * 所以 UiFrame 与既有断言不用改结构。长按底栏可打开参数面板。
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

    /** 兼容旧调用的 5 参重载（无中间＋）。 */
    public static LinearLayout build(Context c, String[] icons, String[] labels,
                                     View.OnClickListener[] acts, Item[] out) {
        return build(c, icons, labels, acts, out, null);
    }

    /** 生成整条液态玻璃 Dock；tabs 顺序即页码顺序。 */
    public static LinearLayout build(Context c, String[] icons, String[] labels,
                                     View.OnClickListener[] acts, final Item[] out,
                                     View.OnClickListener onPlus) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        final View[] roots = new View[labels.length];

        for (int i = 0; i < labels.length; i++) {
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(c, 4), dp(c, 6), dp(c, 4), dp(c, 5));
            item.setClipChildren(false);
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

            // 普通点击仍由子 View 处理；拖拽由 DockFrame 拦截后统一吸附
            item.setOnClickListener(acts[i]);
            row.addView(item);
            roots[i] = item;
            out[i] = new Item(item, ic, lb, badge, ind);
        }
        LinearLayout dock = GlassDock.wrap(c, row, roots, acts, onPlus, null);
        // v6.7.1：按压透镜 + 选中块弹簧缩放，全部不消费触摸事件
        LiquidGlass.LiquidLayer layer = GlassDock.layer(dock);
        for (int i = 0; i < roots.length; i++)
            LiquidGlass.bindPress(roots[i], layer, i, roots.length);
        return dock;
    }

    /** 刷新选中态：薄荷图标 + 浅灰小胶囊 + 顶部指示条。 */
    public static void select(Item[] items, int active) {
        if (items != null && items.length > 0 && items[0] != null) {
            LiquidGlass.LiquidLayer l = GlassDock.layer(items[0].root);
            if (l != null) l.setLensFraction((active + 0.5f) / items.length);
        }
        for (int i = 0; i < items.length; i++) {
            Item it = items[i];
            if (it == null) continue;
            boolean on = i == active;
            it.root.setBackground(on ? GlassDock.selectedPill(it.root.getContext())
                                     : null);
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
