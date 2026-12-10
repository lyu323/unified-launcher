package net.lyu323.unified;

import android.app.Activity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * v4.0.4：统一壳 ⇄ 两个控制台的切换过渡。
 *
 * 原来 enterConsole() 直接 startActivity，系统默认硬切一下，和 3D 启动特效
 * 割裂。现在：源页面禁掉系统转场，目标页面对 decorView 做
 * 「淡入 + 轻微放大 + 上移归位」320ms，与启动舞台的退场节奏对齐。
 */
public final class Transition {
    private Transition() {}

    /** 进入目标 Activity 后调用（onCreate 末尾）。 */
    public static void enter(Activity a) {
        try {
            final View v = a.getWindow().getDecorView();
            v.setAlpha(0f);
            v.setScaleX(0.975f);
            v.setScaleY(0.975f);
            v.setTranslationY(18f);
            v.animate()
             .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
             .setDuration(320)
             .setInterpolator(new DecelerateInterpolator())
             .start();
            // v4.0.5 黑屏兜底：decorView 一开始被设成 alpha=0，若 animate 被
            // 免责声明 Dialog / 权限弹窗 / 生命周期打断而没跑完，整个界面会
            // 全透明露出 window 黑底。700ms 后无条件复位一次。
            v.postDelayed(new Runnable() {
                @Override public void run() {
                    v.setAlpha(1f);
                    v.setScaleX(1f); v.setScaleY(1f);
                    v.setTranslationY(0f);
                }
            }, 700L);
        } catch (Throwable ignored) {}
    }

    /** 点按反馈：先缩一下再切，避免「点了没反应」的错觉。 */
    public static void press(final View v, final Runnable after) {
        if (v == null) { if (after != null) after.run(); return; }
        try {
            v.animate().scaleX(0.965f).scaleY(0.965f).setDuration(90)
             .withEndAction(new Runnable() {
                 @Override public void run() {
                     v.animate().scaleX(1f).scaleY(1f).setDuration(110).start();
                     if (after != null) after.run();
                 }
             }).start();
        } catch (Throwable t) {
            if (after != null) after.run();
        }
    }

    /** 关掉系统默认转场，交给 enter() 自己演。 */
    public static void noSystem(Activity a) {
        try { a.overridePendingTransition(0, 0); } catch (Throwable ignored) {}
    }
}
