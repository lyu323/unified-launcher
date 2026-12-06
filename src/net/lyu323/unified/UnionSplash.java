package net.lyu323.unified;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * 统一壳启动舞台薄包装，渲染核心在 {@link SplashStage}。
 *
 * v4.0.5 黑屏修复（安装后点完免责声明全屏黑）：
 *   v4.0.4 这里自己设了全屏黑底 0xFF04070F，内部 stage 播完只 GONE 自己，
 *   外层这个 MATCH_PARENT 黑 FrameLayout 永远留在统一壳 frame 里盖住主界面。
 *   现在：① 不设黑底（夜空由 stage 自己铺满画）；② stage 结束回调把**整个
 *   容器**从 parent 移除；③ 再加一个超时兜底，任何原因没收尾都会自动摘掉。
 */
public final class UnionSplash extends FrameLayout {
    private boolean removed;

    public UnionSplash(Context c) {
        super(c);
        // 不设背景色：SplashStage.onDraw 会 drawRect 铺满整个画布画夜空，
        // 这里再涂一层黑只会让「stage 消失但容器还在」时变成纯黑屏。
        final Runnable removeSelf = new Runnable() {
            @Override public void run() { removeSelf(); }
        };
        SplashStage s = new SplashStage(c, SplashStage.MODE_UNION,
                "统一隧道启动器", "ChmlFrp  ×  Cpolar  ·  双引擎",
                "v" + BuildInfo.VERSION, 0xFF3D8BFF,
                android.os.Build.VERSION.SDK_INT < 26);
        addView(s, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        s.start(removeSelf);
        // 双保险：即使 AnimatorListenerAdapter / 点击跳过都没走到，2.4s 后强制移除
        postDelayed(removeSelf, 2400L);
    }

    /** 幂等：把自己从父容器摘掉，露出下面的主界面。 */
    private void removeSelf() {
        if (removed) return;
        removed = true;
        try {
            setVisibility(GONE);
            android.view.ViewParent p = getParent();
            if (p instanceof ViewGroup) ((ViewGroup) p).removeView(this);
        } catch (Throwable ignored) {}
    }
}
