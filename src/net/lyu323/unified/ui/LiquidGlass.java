package net.lyu323.unified.ui;

/*
 * 液态玻璃 · 参数与层级规范
 * ============================================================================
 * 数值与交互层级参考 Kyant0/AndroidLiquidGlass（Compose Multiplatform，
 * Apache-2.0，https://github.com/Kyant0/AndroidLiquidGlass）：
 *   · 容器色 #FAFAFA / #121212 各 0.4f
 *   · vibrancy + blur(8dp) + lens(24dp, 24dp)
 *   · 按钮 blur(2dp) + lens(12dp, 24dp)
 *   · spring(1f, 300f, 0.5f) / 拖动 spring(1f, 1000f, ...)
 *   · 64dp / 56dp 双层胶囊、4dp 跟手位移、选中块 1→1.2 缩放
 *   · 高光 / 内外阴影 / 色散全部随 pressProgress 渐显
 *
 * 开源边界：只借鉴上述数值与「效果随按压进度渐显」的层级规范，
 * 未引入该项目的任何源码、二进制、AGSL shader 或 Compose 依赖。
 * 本项目是纯 Java View（minSdk 23），这里用零分配自绘实现同等层级。
 */

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import net.lyu323.unified.Theme;

public final class LiquidGlass {
    private LiquidGlass() {}

    // ---- 上游参数（本项目按 35% 强制玻璃约束折算）----
    public static final float CONTAINER_ALPHA = 0.4f;
    public static final float BLUR_DP = 8f;
    public static final float LENS_DP = 24f;
    public static final float BUTTON_BLUR_DP = 2f;
    public static final float BUTTON_LENS_DP = 12f;
    public static final float SPRING_STIFFNESS = 300f;
    public static final float SPRING_DAMPING = 1f;
    public static final float DRAG_STIFFNESS = 1000f;
    public static final float TAB_SCALE = 1.2f;
    public static final float PANEL_OFFSET_DP = 4f;
    public static final float DOCK_H_DP = 64f;
    public static final float INNER_H_DP = 56f;
    public static final int HIGHLIGHT_ALPHA = 0x70;
    public static final int EDGE_PX = 2;

    private static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static float lerp(float a, float b, float f) { return a + (b - a) * f; }

    /** 胶囊容器：中性灰、35% 通透、2px 深描边；不改主玻璃材质的观感。 */
    public static GradientDrawable container(Context c) {
        boolean dark = Theme.of(c).darkSkin;
        int tint = dark ? 0xFF121212 : 0xFFFAFAFA;
        int edge = dark ? 0xFFDDE6F4 : 0xFF8592A6;
        float pct = Math.min(CONTAINER_ALPHA, Theme.effectiveAlpha(c) / 100f);
        int a = (int) (255 * pct);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Theme.alpha(tint, Math.min(255, a + 8)),
                          Theme.alpha(tint, a),
                          Theme.alpha(tint, Math.max(0, a - 6))});
        g.setCornerRadius(dp(c, 32));
        g.setStroke(EDGE_PX, Theme.alpha(edge, 0xE6));
        return g;
    }

    /** 色散三色：淡紫 / 淡蓝 / 暖橙，液态玻璃模式下用于边缘折射。 */
    public static int[] chromaticColors(Context c) {
        Theme.Palette p = Theme.of(c);
        return Theme.rim(c) == 1
                ? new int[]{p.accent, p.info, p.warn}
                : new int[]{0xFF9B86FF, 0xFF7FB8FF, 0xFFD9A6FF};
    }

    /** 阻尼弹簧：纯 Java 数值积分，零外部依赖、每帧零分配。 */
    public interface OnUpdate { void onUpdate(float value); }

    public static final class Spring {
        private final float k, c;
        private final OnUpdate cb;
        private final Handler h = new Handler(Looper.getMainLooper());
        private final Runnable tick = new Runnable() {
            @Override public void run() { step(); }
        };
        private float x, v, target;
        private long last;
        private boolean running;

        public Spring(float stiffness, float dampingRatio, OnUpdate cb) {
            k = stiffness;
            c = 2f * dampingRatio * (float) Math.sqrt(stiffness);
            this.cb = cb;
        }

        public void to(float t) {
            target = t;
            if (running) return;
            running = true;
            last = SystemClock.uptimeMillis();
            h.post(tick);
        }

        private void step() {
            long now = SystemClock.uptimeMillis();
            float dt = Math.min(0.032f, (now - last) / 1000f);
            last = now;
            // 半隐式欧拉：稳定性好于显式积分，不会在 300f 刚度下发散
            v += (-k * (x - target) - c * v) * dt;
            x += v * dt;
            if (Math.abs(x - target) < 0.001f && Math.abs(v) < 0.01f) {
                x = target; v = 0f; running = false;
                cb.onUpdate(x);
                return;
            }
            cb.onUpdate(x);
            h.post(tick);
        }
    }

    /**
     * 按压反馈：高光、内阴影、色散、选中块缩放全部绑同一个进度。
     * 触摸监听返回 false，不消费事件，tab 原点击逻辑不受影响。
     */
    public static void bindPress(final View tab, final LiquidLayer layer,
                                 final int index, final int count) {
        if (tab == null || layer == null || count <= 0) return;
        final Spring sp = new Spring(SPRING_STIFFNESS, SPRING_DAMPING, new OnUpdate() {
            @Override public void onUpdate(float p) {
                layer.setPress(p);
                layer.setLensFraction((index + 0.5f) / count);
                float s = lerp(1f, TAB_SCALE, p);
                tab.setScaleX(s);
                tab.setScaleY(s);
            }
        });
        tab.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getAction();
                if (a == MotionEvent.ACTION_DOWN) sp.to(1f);
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) sp.to(0f);
                return false;
            }
        });
    }

    /** 给任意胶囊面板挂一层按压透镜；返回 null 表示当前不是玻璃模式。 */
    public static LiquidLayer attach(Context c, FrameLayout host) {
        if (host == null || Theme.navMaterial(c) == 0) return null;
        LiquidLayer layer = new LiquidLayer(c);
        host.addView(layer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        layer.bringToFront();
        return layer;
    }

    /** 只画在胶囊内部，不会冒出去盖住页面内容。onDraw 全程零分配。 */
    public static final class LiquidLayer extends View {
        private final Paint mHi = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mLo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mGlass = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mRimA = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mRimB = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mRimC = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path mClip = new Path();
        private final Path mLens = new Path();
        private final RectF mBox = new RectF();
        private final RectF mLensBox = new RectF();
        private final int[] mColors;
        private float mPress, mLensFraction = 0.125f;
        private int mW, mH;

        public LiquidLayer(Context c) {
            super(c);
            setClickable(false);
            mHi.setStyle(Paint.Style.FILL);
            mLo.setStyle(Paint.Style.FILL);
            mGlass.setStyle(Paint.Style.FILL);
            mRimA.setStyle(Paint.Style.STROKE);
            mRimB.setStyle(Paint.Style.STROKE);
            mRimC.setStyle(Paint.Style.STROKE);
            float w = dp(c, 2.2f);
            mRimA.setStrokeWidth(w); mRimB.setStrokeWidth(w); mRimC.setStrokeWidth(w);
            mColors = chromaticColors(c);
            mRimA.setColor(mColors[0]);
            mRimB.setColor(mColors[1]);
            mRimC.setColor(mColors[2]);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            mW = w; mH = h;
            mBox.set(0, 0, w, h);
            float r = h / 2f;
            mClip.reset();
            mClip.addRoundRect(mBox, r, r, Path.Direction.CW);
            mHi.setShader(new LinearGradient(0, 0, 0, dp(getContext(), 18),
                    Color.argb(0x3A, 0xFF, 0xFF, 0xFF),
                    Color.argb(0, 0xFF, 0xFF, 0xFF), Shader.TileMode.CLAMP));
            mLo.setShader(new LinearGradient(0, h, 0, h - dp(getContext(), 14),
                    Color.argb(0x28, 0x1A, 0x22, 0x2B),
                    Color.argb(0, 0x1A, 0x22, 0x2B), Shader.TileMode.CLAMP));
            updateLens();
        }

        private void updateLens() {
            if (mW <= 0) return;
            float tabW = mTabW > 0 ? mTabW : mW / (float) mTabCount;
            float cx = mLensFraction * mW;
            float hw = tabW * 0.46f;
            float hh = Math.min(mH * 0.42f, dp(getContext(), INNER_H_DP) / 2f);
            mLensBox.set(cx - hw, mH / 2f - hh, cx + hw, mH / 2f + hh);
            mLens.reset();
            mLens.addRoundRect(mLensBox, hh, hh, Path.Direction.CW);
        }

        private float mTabW;
        private int mTabCount = 4;
        public void setTabWidth(float px) { mTabW = px; updateLens(); }
        public void setTabCount(int n) { if (n > 0) { mTabCount = n; updateLens(); } }

        public void setPress(float p) {
            mPress = Math.max(0f, Math.min(1f, p));
            invalidate();
        }

        public void setLensFraction(float f) {
            mLensFraction = Math.max(0f, Math.min(1f, f));
            updateLens();
            invalidate();
        }

        @Override protected void onDraw(Canvas cv) {
            if (mW <= 0 || mH <= 0) return;
            int save = cv.save();
            cv.clipPath(mClip);
            // 常驻层：顶部高光 + 底部冷光，与上游 Highlight.Default 对应
            mHi.setAlpha((int) (255 * (0.45f + 0.55f * mPress)));
            mLo.setAlpha(255);
            cv.drawRect(mBox, mHi);
            cv.drawRect(mBox, mLo);
            if (mPress > 0.002f) {
                float p = mPress;
                // 透镜内部提亮：近似 vibrancy + refraction，不抓屏、不读后台像素
                int a = (int) (0x30 * p);
                mGlass.setColor(Color.argb(a, 0xFF, 0xFF, 0xFF));
                cv.drawPath(mLens, mGlass);
                // 色散只在按压时出现，三层错位模拟 chromatic aberration
                mRimA.setAlpha((int) (0x9A * p));
                mRimB.setAlpha((int) (0x80 * p));
                mRimC.setAlpha((int) (0x66 * p));
                float off = dp(getContext(), 1.5f) * p;
                cv.drawPath(mLens, mRimC);
                cv.save();
                cv.translate(off, 0);
                cv.drawPath(mLens, mRimB);
                cv.translate(off, 0);
                cv.drawPath(mLens, mRimA);
                cv.restore();
            }
            cv.restoreToCount(save);
        }
    }
}
