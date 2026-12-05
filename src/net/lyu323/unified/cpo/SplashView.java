package net.lyu323.unified.cpo;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import net.lyu323.unified.BuildInfo;
import net.lyu323.unified.SplashStage;

/**
 * v4.0.4：启动特效统一到 {@link SplashStage}。
 * 这里只保留旧构造签名与 start(Runnable)，让 MainActivity 零改动接入新渲染核心。
 * 旧版此处有 300+ 行纯 Canvas 3D 代码，与统一壳 / cpo 各重复一份，已删除。
 */
public final class SplashView extends FrameLayout {
    private final SplashStage stage;

    public SplashView(Context c, String appName, String version, int accent) {
        super(c);
        setBackgroundColor(0xFF04070F);
        stage = new SplashStage(c, SplashStage.MODE_CPO, appName,
                "本地启动 cpolar 官方客户端 · 免 Root",
                "统一 v" + BuildInfo.VERSION, accent,
                android.os.Build.VERSION.SDK_INT < 26);
        addView(stage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void start(Runnable onDone) { stage.start(onDone); }
}
