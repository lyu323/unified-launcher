package net.lyu323.unified;

/*
 * 液态玻璃 Dock · v4.3.5 精简版
 * ============================================================================
 * 给「新手」的一句话：这个类只做一件事 —— 把任意一条横向 tab 栏包成
 * 一颗悬浮的玻璃胶囊，点哪个 tab 就切哪一页。
 *
 * v4.3.5 删掉的（挡内容又难维护）：会冒出胶囊盖住页面的大水滴圈、
 * 抓整屏像素的放大逻辑、长按计时器 / 拖拽吸附 / 参数面板 / 偏好读写。
 *
 * v6.7.1 按 AndroidLiquidGlass 的层级规范恢复「按压透镜」，但换了做法：
 *   · 透镜只在胶囊内部绘制（clipPath），不会冒出去盖住内容
 *   · 高光 / 内阴影 / 色散 / 选中块缩放全绑同一个按压进度，阻尼弹簧驱动
 *   · onDraw 零分配，不抓屏、不读后台像素、不引入 Compose 或 AGSL
 *   · 触摸监听不消费事件，原点击逻辑完全不变
 *
 * 底栏行为仍是两种：
 *   ① 点 tab    → 切页（由传入的 tab 自己处理，本类不拦任何触摸）
 *   ② 点中间＋  → 打开快捷菜单（quickPlus）
 *
 * 保留的视觉（参照应用商店那种悬浮胶囊）：
 *   · 四周留白 + 28dp 圆角 + 半透明渐变，下面滚动的内容能透出来
 *   · 亮色描边、顶部高光、底部冷光、轻微投影
 *   · 选中项一枚浅灰小胶囊（selectedPill）
 *   · 中间＋只响应点击
 *
 * 5 个 APK 各一份同款文件，只有第一行 package 不同。
 * 改这里的逻辑请记得同步 5 份。
 */

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import net.lyu323.unified.ui.LiquidGlass;
import java.util.WeakHashMap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class GlassDock {
    private GlassDock() {}

    // ---- Aurora 色板（与统一壳 Design / 各控制台 Ui 一致）----
    private static final int GLASS_LINE = 0x33FFFFFF;
    private static final int MINT       = 0xFF5EE6C4;
    private static final int TEXT       = 0xFFEAF2FF;
    private static final int FAINT      = 0xFF627A96;

    /** dp → px。所有尺寸都走这里，不同分辨率不会变形。 */
    private static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    /**
     * ① 悬浮胶囊的容器。
     *
     * 它就是个普通 FrameLayout：不 setClickable、不覆写任何触摸方法，
     * 所以 DOWN/MOVE/UP 全部原样交给里面的 tab 子 View。
     * 以前这里挂了长按计时器和拖拽拦截，正是「按住冒出大圈」的根源。
     */
    public static final class DockFrame extends FrameLayout {
        public DockFrame(Context c) {
            super(c);
            setClipChildren(false);   // 让中间＋能冒出胶囊上缘
            setClipToPadding(false);
        }
    }

    /**
     * 把横向 tab 栏包成玻璃胶囊。
     *
     * @param inner    原 tabBar（背景会被清成透明，由玻璃接管）
     * @param items    每个 tab 的根 View（保留参数兼容旧调用；本版不再算吸附中心）
     * @param acts     每个 tab 的点击回调（同上，tab 自带监听即可）
     * @param onPlus   中间「＋」点击；传 null 则不显示＋
     * @param onSwitch 保留兼容，本版不使用
     */
    public static LinearLayout wrap(final Context c, View inner, final View[] items,
                                    final View.OnClickListener[] acts,
                                    final View.OnClickListener onPlus,
                                    final Runnable onSwitch) {
        // ① 悬浮胶囊：四周留空 + 半透明玻璃
        final LinearLayout shell = new LinearLayout(c);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setClipChildren(false);
        shell.setClipToPadding(false);

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        // 注意：margin 必须挂在「外层容器 -> shell」这一层。
        // 调用处 root.addView(...) 不带 LayoutParams 时会用默认 params 覆盖
        // shell 自己，所以 shell 直接持有 margin 会失效（v4.3.1 踩过）。
        slp.setMargins(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 12));
        shell.setPadding(dp(c, 7), dp(c, 6), dp(c, 7), dp(c, 6));

        // v6.7.1：与全局玻璃共用同一套中性灰 / 35% / 2px 深描边参数
        shell.setBackground(LiquidGlass.container(c));
        shell.setElevation(dp(c, 10));

        if (inner != null) {
            inner.setBackground(null);
            if (inner instanceof LinearLayout) ((LinearLayout) inner).setClipChildren(false);
        }

        LiquidGlass.LiquidLayer layer = buildReal(c, shell, inner, onPlus);
        if (layer != null) layer.setTabCount(items == null ? 4 : items.length);

        // 外层透明容器，保住 14dp 留白，同时不参与测量干扰
        final LinearLayout outer = new LinearLayout(c);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setClipChildren(false);
        outer.setClipToPadding(false);
        outer.addView(shell, slp);
        return outer;
    }

    private static LiquidGlass.LiquidLayer buildReal(final Context c, final LinearLayout shell,
                                  View inner, final View.OnClickListener onPlus) {
        final DockFrame dock = new DockFrame(c);

        if (inner != null) {
            if (inner.getParent() instanceof ViewGroup)
                ((ViewGroup) inner.getParent()).removeView(inner);
            dock.addView(inner, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // 高光与冷光改由 LiquidLayer 按按压进度绘制，避免两层静态 View 叠加抢对比度

        // 中间「＋」：只点击，不参与任何拖拽（本版已无拖拽）
        if (onPlus != null) {
            final Button plus = new Button(c);
            plus.setText("＋");
            plus.setTextSize(17);
            plus.setTextColor(0xFF08131C);
            plus.setAllCaps(false);
            GradientDrawable pg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF7CF3D6, MINT});
            pg.setCornerRadius(dp(c, 22));
            pg.setStroke(dp(c, 2), 0x99FFFFFF);
            plus.setBackground(pg);
            plus.setPadding(0, 0, 0, dp(c, 2));
            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                    dp(c, 40), dp(c, 40), Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            plp.topMargin = -dp(c, 20);
            dock.addView(plus, plp);
            plus.bringToFront();
            plus.setElevation(dp(c, 8));
            plus.setOnClickListener(onPlus);
        }

        shell.addView(dock, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        shell.setTag("glass_dock");
        LiquidGlass.LiquidLayer layer = LiquidGlass.attach(c, dock);
        if (layer != null) sLayers.put(dock, layer);
        return layer;
    }

    private static final WeakHashMap<View, LiquidGlass.LiquidLayer> sLayers = new WeakHashMap<>();

    /** 取某条 Dock 的按压透镜层；非玻璃模式返回 null。 */
    public static LiquidGlass.LiquidLayer layer(View dockOrShell) {
        if (dockOrShell == null) return null;
        LiquidGlass.LiquidLayer l = sLayers.get(dockOrShell);
        if (l != null) return l;
        // 向下找（传入 shell / outer 时）
        if (dockOrShell instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) dockOrShell;
            for (int i = 0; i < vg.getChildCount(); i++) {
                l = sLayers.get(vg.getChildAt(i));
                if (l != null) return l;
            }
        }
        // 向上找（传入某个 tab 根 View 时）
        android.view.ViewParent p = dockOrShell.getParent();
        int guard = 0;
        while (p instanceof View && guard++ < 8) {
            l = sLayers.get(p);
            if (l != null) return l;
            p = p.getParent();
        }
        return null;
    }

    /** 选中项那枚浅灰小胶囊，各控制台 switchPage 调用。 */
    public static GradientDrawable selectedPill(Context c) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF4A6180, 0xFF2E4159});
        g.setCornerRadius(dp(c, 14));
        g.setStroke(dp(c, 1), 0x55B9E8FF);
        return g;
    }

    /**
     * 中间「＋」的快捷菜单：纯点击触发，深色玻璃底。
     * names 与 actions 一一对应，数组长度自己对齐即可。
     */
    public static View.OnClickListener quickPlus(final Context c,
            final String[] names, final Runnable[] actions) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                LinearLayout menu = new LinearLayout(c);
                menu.setOrientation(LinearLayout.VERTICAL);
                menu.setPadding(dp(c, 12), dp(c, 14), dp(c, 12), dp(c, 8));
                GradientDialogBg(menu, c);
                for (int i = 0; i < names.length; i++) {
                    final int w = i;
                    TextView it = new TextView(c);
                    it.setText("   " + names[i]);
                    it.setTextSize(14);
                    it.setTextColor(TEXT);
                    it.setPadding(dp(c, 10), dp(c, 13), dp(c, 10), dp(c, 13));
                    GradientDrawable row = new GradientDrawable();
                    row.setColor(0x00182638); row.setCornerRadius(dp(c, 12));
                    it.setBackground(row);
                    it.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (actions != null && w < actions.length && actions[w] != null)
                                try { actions[w].run(); } catch (Throwable ignored) {}
                            Object tag = menu.getTag();
                            if (tag instanceof AlertDialog) ((AlertDialog) tag).dismiss();
                        }
                    });
                    menu.addView(it, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                ScrollView sv = new ScrollView(c);
                sv.addView(menu);
                AlertDialog.Builder b = new AlertDialog.Builder(c);
                b.setView(sv);
                b.setNegativeButton("关闭", null);
                final AlertDialog dlg = b.show();
                menu.setTag(dlg);
                styleDialog(dlg);
            }
        };
    }

    /** 弹窗统一铺深色玻璃底，浅色系统主题下文字也清晰。 */
    private static void GradientDialogBg(View box, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF0E1622);
        g.setCornerRadius(dp(c, 20));
        g.setStroke(dp(c, 1), 0x335EE6C4);
        box.setBackground(g);
    }
    private static void styleDialog(final AlertDialog dlg) {
        if (dlg == null || dlg.getWindow() == null) return;
        dlg.getWindow().setBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(0xFF0E1622));
        dlg.getWindow().setDimAmount(0.72f);
        dlg.getWindow().getDecorView().post(new Runnable() {
            @Override public void run() {
                try {
                    tint(dlg.getButton(DialogInterface.BUTTON_NEGATIVE));
                    tint(dlg.getButton(DialogInterface.BUTTON_POSITIVE));
                    tint(dlg.getButton(DialogInterface.BUTTON_NEUTRAL));
                } catch (Throwable ignored) {}
            }
        });
    }
    private static void tint(Button b) {
        if (b != null) { b.setTextColor(MINT); b.setAllCaps(false); b.setTextSize(13); }
    }

    public static int mint()  { return MINT; }
    public static int faint() { return FAINT; }
}
