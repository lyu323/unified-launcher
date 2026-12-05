package net.lyu323.unified;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * v4.0.4：统一壳启动舞台薄包装，渲染核心在 {@link SplashStage}。
 * 双引擎交叠菱形 + 极光光环；点一下立即跳过；1500ms 自动淡出并自行隐藏，
 * 不再像旧版那样淡出后仍以透明 View 盖在界面上拦截点击。
 */
public final class UnionSplash extends FrameLayout {
    public UnionSplash(Context c) {
        super(c);
        setBackgroundColor(0xFF04070F);
        SplashStage s = new SplashStage(c, SplashStage.MODE_UNION,
                "统一隧道启动器", "ChmlFrp  ×  Cpolar  ·  双引擎",
                "v" + BuildInfo.VERSION, 0xFF3D8BFF,
                android.os.Build.VERSION.SDK_INT < 26);
        addView(s, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        s.start(null);
    }
}
