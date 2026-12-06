package net.lyu323.unified;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * 统一壳启动舞台薄包装，渲染核心在 {@link SplashStage}。
 *
 * 历史：v4.0.4 这里设了全屏黑底、且 stage 播完只 GONE 自己，导致点完免责
 * 声明后残留一层黑 FrameLayout（v4.0.5 已修）。现在容器自己淡出/移除，
 * 并带超时看门狗；v4.0.6 起支持「样式 / 时长 / 强调色」与播完回调。
 */
public final class UnionSplash extends FrameLayout {
    private boolean removed;
    private final Runnable onGone;
    private final long durationMs;

    /** 兼容旧调用。 */
    public UnionSplash(Context c) {
        this(c, null, 0, 1500L, 0xFF3D8BFF);
    }

    /**
     * @param onGone 舞台完全移除后回调（v4.0.6：首次启动在这里弹免责声明）
     * @param style  0 双引擎 / 1 二十面体 / 2 隧道门 / 3 极简
     */
    public UnionSplash(Context c, final Runnable onGone, int style,
                       long durationMs, int accent) {
        super(c);
        this.onGone = onGone;
        this.durationMs = durationMs > 0L ? durationMs : 1500L;

        // 不设背景色：SplashStage.onDraw 会 drawRect 铺满整个画布画夜空，
        // 这里再涂一层黑只会让「stage 消失但容器还在」时变成纯黑屏。
        final Runnable removeSelf = new Runnable() {
            @Override public void run() { removeSelf(); }
        };
        int mode = style == 1 ? SplashStage.MODE_CHM
                : style == 2 ? SplashStage.MODE_CPO
                : style == 3 ? SplashStage.MODE_MIN
                : SplashStage.MODE_UNION;
        SplashStage s = new SplashStage(c, mode,
                "统一隧道启动器", "ChmlFrp  ×  Cpolar  ·  双引擎",
                "v" + BuildInfo.VERSION, accent,
                android.os.Build.VERSION.SDK_INT < 26, this.durationMs);
        addView(s, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        s.start(removeSelf);
        // 双保险：即使所有回调都失效，也绝不把覆盖层留在屏上
        postDelayed(removeSelf, this.durationMs + 900L);
    }

    /** 幂等：把自己从父容器摘掉，露出主界面，再通知外面。 */
    private void removeSelf() {
        if (removed) return;
        removed = true;
        try {
            setVisibility(GONE);
            android.view.ViewParent p = getParent();
            if (p instanceof ViewGroup) ((ViewGroup) p).removeView(this);
        } catch (Throwable ignored) {}
        if (onGone != null) {
            // 等界面稳定一帧再弹窗 / 做后续动作，避免与退场动画叠在一起
            postDelayed(new Runnable() {
                @Override public void run() {
                    try { onGone.run(); } catch (Throwable ignored) {}
                }
            }, 120L);
        }
    }
}
