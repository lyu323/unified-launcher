package net.lyu323.unified.chm;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import net.lyu323.unified.BuildInfo;
import net.lyu323.unified.SplashStage;

/**
 * v4.0.5：启动特效薄包装（渲染核心在 {@link SplashStage}）。
 * 不设黑底 —— 夜空由 stage 自己铺满绘制；再加超时兜底，保证覆盖层
 * 一定会被 MainActivity 的 ov 淡出移除，不会留下全屏黑层。
 */
public final class SplashView extends FrameLayout {
    private final SplashStage stage;

    public SplashView(Context c, String appName, String version, int accent) {
        super(c);
        stage = new SplashStage(c, SplashStage.MODE_CHM, appName,
                "安卓端 frpc · v2 API · 免 Root",
                "统一 v" + BuildInfo.VERSION, accent,
                android.os.Build.VERSION.SDK_INT < 26);
        addView(stage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        // 双保险：外部 onDone 没走到时，舞台自己也会收尾
        postDelayed(new Runnable() {
            @Override public void run() { stage.skip(); }
        }, 2400L);
    }

    public void start(Runnable onDone) { stage.start(onDone); }
}
