package net.lyu323.unified;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * v4.0.4：三处启动特效的**统一渲染核心**（原来统一壳 / chmlfrp / cpolar
 * 各写了一份 3D 代码，样式不一致、时长不一致、还各有一份 Fx3d 数学副本）。
 *
 * 三种模式：
 *   MODE_UNION  双引擎交叠环（统一隧道启动器）
 *   MODE_CHM    单引擎 + 二十面体（ChmlFrp）
 *   MODE_CPO    单引擎 + 隧道光弧（Cpolar）
 *
 * 改进：
 *   · 时长统一 1500ms（旧 2300/1800），点一下立即跳过
 *   · 逐段渐变的极光光弧，不再是纯色线框
 *   · 入场淡入 + 缩放，退场 300ms 淡出，过渡更顺
 *   · 标题 / 副标题 / 版本 / 进度条统一版式
 *   · 低端机自动降级（少粒子、少 pass）
 */
public final class SplashStage extends View {
    public static final int MODE_UNION = 0;
    public static final int MODE_CHM = 1;
    public static final int MODE_CPO = 2;
    /** v4.0.6：极简样式 —— 只留光环 + 粒子 + 一个细菱形，最省电最快。 */
    public static final int MODE_MIN = 3;

    private static final long DEFAULT_DURATION = 1500L;
    private static final int CYAN = 0xFF46EAD2;
    private static final int BLUE = 0xFF5C9EFF;
    private static final int VIOLET = 0xFF9B7AFF;

    private final int mode, accent;
    private final long durationMs;
    private final String title, sub, version;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] seed = new float[180];
    private final boolean lite;
    private float t = 0f;
    private int w, h;
    private RadialGradient sky;
    private ValueAnimator anim;
    private Runnable onDone;
    private boolean done;

    private static final float[][] ICO = {
        {0, 1, 1.618f}, {0, -1, 1.618f}, {0, 1, -1.618f}, {0, -1, -1.618f},
        {1, 1.618f, 0}, {-1, 1.618f, 0}, {1, -1.618f, 0}, {-1, -1.618f, 0},
        {1.618f, 0, 1}, {-1.618f, 0, 1}, {1.618f, 0, -1}, {-1.618f, 0, -1},
    };
    private static final int[][] ICO_E = buildEdges();

    private static int[][] buildEdges() {
        java.util.ArrayList<int[]> a = new java.util.ArrayList<int[]>();
        for (int i = 0; i < ICO.length; i++)
            for (int j = i + 1; j < ICO.length; j++) {
                float dx = ICO[i][0] - ICO[j][0],
                      dy = ICO[i][1] - ICO[j][1],
                      dz = ICO[i][2] - ICO[j][2];
                float d2 = dx * dx + dy * dy + dz * dz;
                if (d2 > 3.5f && d2 < 4.5f) a.add(new int[]{i, j});
            }
        int[][] e = new int[a.size()][];
        for (int i = 0; i < e.length; i++) e[i] = a.get(i);
        return e;
    }

    /** 兼容 chm / cpo 两个薄包装的旧调用（默认 1500ms）。 */
    public SplashStage(Context c, int mode, String title, String sub,
                       String version, int accent, boolean lite) {
        this(c, mode, title, sub, version, accent, lite, DEFAULT_DURATION);
    }

    /** v4.0.6：时长可配（1200 / 1500 / 2000ms）。 */
    public SplashStage(Context c, int mode, String title, String sub,
                       String version, int accent, boolean lite, long durationMs) {
        super(c);
        this.mode = mode; this.title = title; this.sub = sub;
        this.version = version; this.accent = accent; this.lite = lite;
        this.durationMs = durationMs > 0L ? durationMs : DEFAULT_DURATION;
        for (int i = 0; i < seed.length; i++) seed[i] = (float) Math.random();
        line.setStyle(Paint.Style.STROKE);
        txt.setTextAlign(Paint.Align.CENTER);
        setClickable(true);
        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        setAlpha(0f);
        animate().alpha(1f).setDuration(220).setInterpolator(
                new DecelerateInterpolator()).start();
    }

    /** 兼容三处旧调用：播放结束后回调（主线程）。 */
    public void start(final Runnable done) {
        this.onDone = done;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(durationMs);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                t = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) { finish(); }
        });
        anim.start();
        // v4.0.5 双保险：ValueAnimator 的 onAnimationEnd 在窗口失焦 / 被 Dialog
        // 覆盖 / 硬件加速异常时可能不回调。超时强制收尾，绝不把启动层留在屏上。
        postDelayed(new Runnable() {
            @Override public void run() { finish(); }
        }, durationMs + 600L);
    }

    /** 外部（点击跳过 / 超时兜底）主动收尾。幂等。 */
    public void skip() { finish(); }

    /**
     * v4.0.5：舞台不再自己淡出 / GONE。
     * 原因：v4.0.4 里 stage 先淡出 300ms 再 GONE，父容器（黑底 FrameLayout）
     * 却还在，瞬间露出纯黑；统一壳那个父容器更是永远没被移除，导致点完
     * 免责声明后全屏黑屏。现在统一交给「容器」淡出 + 移除，一步到位。
     */
    private void finish() {
        if (done) return;
        done = true;
        if (anim != null) anim.cancel();
        setClickable(false);
        if (onDone != null) {
            try { onDone.run(); } catch (Throwable ignored) { dismissSelf(); }
        } else {
            // 兜底：没人管容器时至少把自己摘掉，绝不留全屏绘制层
            dismissSelf();
        }
    }

    private void dismissSelf() {
        try {
            setVisibility(GONE);
            android.view.ViewParent p = getParent();
            if (p instanceof android.view.ViewGroup)
                ((android.view.ViewGroup) p).removeView(this);
        } catch (Throwable ignored) {}
    }

    @Override protected void onSizeChanged(int x, int y, int ox, int oy) {
        w = x; h = y;
        sky = new RadialGradient(w * 0.5f, h * 0.42f, Math.max(w, h) * 0.82f,
                new int[]{mix(0xFF0B1A30, accent, 0.18f), 0xFF081226, 0xFF04070F},
                new float[]{0f, 0.56f, 1f}, Shader.TileMode.CLAMP);
    }

    @Override protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas c) {
        float cx = w * 0.5f, cy = h * 0.40f;
        float R = Math.min(w, h) * 0.25f;
        float focal = R * 2.7f, camera = R * 3.2f;
        float ease = 1f - (1f - t) * (1f - t);   // easeOutQuad
        int alpha = (int) (255 * Math.min(1f, t / 0.12f));

        // ① 夜空
        fill.setShader(sky); fill.setAlpha(alpha);
        c.drawRect(0, 0, w, h, fill);
        fill.setShader(null);

        // ② 粒子
        int particles = lite ? 22 : 60;
        for (int i = 0; i < particles; i++) {
            float a = seed[i * 3] * 6.283f + t * (0.45f + seed[i * 3 + 1]);
            float rr = R * (1.10f + seed[i * 3 + 1] * 1.30f);
            float yy = (seed[i * 3 + 2] - 0.5f) * R * 2.2f;
            float[] q = project((float) Math.cos(a) * rr, yy,
                    (float) Math.sin(a) * rr * 0.5f, focal, camera,
                    0.30f, t * 1.1f, 0f);
            if (q == null) continue;
            fill.setColor(i % 3 == 0 ? CYAN : (i % 3 == 1 ? accent : VIOLET));
            fill.setAlpha((int) (alpha * (0.18f + 0.48f * (1f - Math.min(1f, q[3] / (camera * 1.6f))))));
            c.drawCircle(cx + q[0], cy + q[1], 0.8f + 2.1f * q[2] / 90f, fill);
        }

        // ③ 极光光弧（逐段渐变）
        int arcs = mode == MODE_UNION ? 2 : (mode == MODE_MIN ? 1 : 1);
        for (int ring = 0; ring < arcs; ring++) {
            float rr = R * (1.06f + ring * 0.26f);
            float tilt = 0.42f + ring * 0.38f;
            int steps = lite ? 60 : 120;
            for (int k = 0; k < steps; k++) {
                float f0 = k / (float) steps, f1 = (k + 1) / (float) steps;
                float a0 = (float) (Math.PI * 2 * f0);
                float a1 = (float) (Math.PI * 2 * f1);
                float[] q0 = project((float) Math.cos(a0) * rr, 0f,
                        (float) Math.sin(a0) * rr, focal, camera,
                        tilt, t * (ring == 0 ? 1.5f : -1.1f), 0f);
                float[] q1 = project((float) Math.cos(a1) * rr, 0f,
                        (float) Math.sin(a1) * rr, focal, camera,
                        tilt, t * (ring == 0 ? 1.5f : -1.1f), 0f);
                if (q0 == null || q1 == null) continue;
                line.setColor(aurora(f0 + ring * 0.18f));
                line.setStrokeWidth(lite ? 1.6f : 2.4f);
                line.setAlpha((int) (alpha * (0.42f + 0.20f * ring)));
                c.drawLine(cx + q0[0], cy + q0[1], cx + q1[0], cy + q1[1], line);
            }
        }

        // ④ 中心几何体
        if (mode == MODE_CHM) {
            drawIco(c, cx, cy, R * 0.78f, focal, camera, ease, alpha);
        } else if (mode == MODE_CPO) {
            drawGate(c, cx, cy, R * 0.62f, alpha, ease);
        } else if (mode == MODE_MIN) {
            // v4.0.6 极简：一个细描边菱形 + 光环，粒子已由②绘制
            drawDiamond(c, cx, cy, R * 0.46f, accent, alpha, ease);
        } else {
            // 双引擎：两个交叠菱形，代表 ChmlFrp × Cpolar
            drawDiamond(c, cx - R * 0.20f, cy, R * 0.52f, CYAN, alpha, ease);
            drawDiamond(c, cx + R * 0.20f, cy, R * 0.52f, VIOLET, alpha, ease);
        }

        // ⑤ 中心光晕
        fill.setShader(new RadialGradient(cx, cy, R * 1.15f,
                new int[]{mix(accent, Color.WHITE, 0.30f), Color.TRANSPARENT},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        fill.setAlpha((int) (alpha * (0.12f + 0.05f * (float) Math.sin(t * 6f))));
        c.drawCircle(cx, cy, R * 1.15f, fill);
        fill.setShader(null);

        // ⑥ 扫描光带
        float sy = (t * 1.4f % 1f) * h;
        fill.setColor(0x142288FF); fill.setAlpha(alpha);
        c.drawRect(0, sy - dp(18), w, sy + dp(18), fill);
        fill.setColor(0x5599DDFF);
        c.drawRect(0, sy, w, sy + dp(1), fill);

        // ⑦ 文字版式（统一）
        float ty = cy + Math.min(w, h) * 0.33f;
        txt.setColor(Color.WHITE); txt.setFakeBoldText(true);
        txt.setTextSize(Math.min(w, h) * 0.046f); txt.setAlpha(alpha);
        c.drawText(title, cx, ty, txt);
        txt.setFakeBoldText(false);
        txt.setColor(0xFFA8C2DC); txt.setTextSize(Math.min(w, h) * 0.021f);
        c.drawText(sub, cx, ty + dp(20), txt);
        txt.setColor(0xFF6C9BD0); txt.setTextSize(Math.min(w, h) * 0.018f);
        c.drawText(version, cx, ty + dp(38), txt);

        // ⑧ 进度条
        float pw = Math.min(w * 0.44f, dp(220));
        float py = ty + dp(52);
        fill.setColor(0x33FFFFFF); fill.setAlpha(alpha);
        c.drawRoundRect(cx - pw / 2, py, cx + pw / 2, py + dp(3),
                dp(2), dp(2), fill);
        LinearGradient lg = new LinearGradient(cx - pw / 2, 0, cx + pw / 2, 0,
                new int[]{CYAN, accent, VIOLET}, null, Shader.TileMode.CLAMP);
        fill.setShader(lg); fill.setAlpha(alpha);
        c.drawRoundRect(cx - pw / 2, py, cx - pw / 2 + pw * ease, py + dp(3),
                dp(2), dp(2), fill);
        fill.setShader(null);

        // ⑨ v4.0.6：右上角「跳过 · 百分比」按钮（全屏本来就能点，这里给视觉提示）
        float bw = dp(76), bh = dp(30);
        float l = w - dp(16) - bw, r = w - dp(16), top = dp(30), bot = top + bh;
        fill.setColor(0x28FFFFFF); fill.setAlpha(alpha);
        c.drawRoundRect(l, top, r, bot, dp(15), dp(15), fill);
        line.setColor(0x55FFFFFF); line.setStrokeWidth(dp(1)); line.setAlpha(alpha);
        c.drawRoundRect(l, top, r, bot, dp(15), dp(15), line);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setFakeBoldText(false);
        txt.setColor(0xFFDCEBFF);
        txt.setTextSize(dp(11.5f));
        txt.setAlpha(alpha);
        c.drawText("跳过 " + (int) (t * 100f) + "%",
                (l + r) / 2f, (top + bot) / 2f + dp(4), txt);
    }

    private void drawIco(Canvas c, float cx, float cy, float R,
                         float focal, float camera, float ease, int alpha) {
        float ax = t * 1.9f, ay = t * 2.6f;
        int passes = lite ? 1 : 3;
        for (int pass = 0; pass < passes; pass++) {
            line.setColor(pass == passes - 1 ? Color.WHITE
                    : pass == 0 ? CYAN : accent);
            line.setStrokeWidth(pass == passes - 1 ? dp(1.2f)
                    : pass == 0 ? dp(6) : dp(2.6f));
            line.setAlpha((int) (alpha * (pass == passes - 1 ? 0.88f
                    : pass == 0 ? 0.16f : 0.48f)));
            for (int[] e : ICO_E) {
                float[] A = project(ICO[e[0]][0] / 1.9f * R, ICO[e[0]][1] / 1.9f * R,
                        ICO[e[0]][2] / 1.9f * R, focal, camera, ax, ay, 0f);
                float[] B = project(ICO[e[1]][0] / 1.9f * R, ICO[e[1]][1] / 1.9f * R,
                        ICO[e[1]][2] / 1.9f * R, focal, camera, ax, ay, 0f);
                if (A == null || B == null) continue;
                c.drawLine(cx + A[0], cy + A[1], cx + B[0], cy + B[1], line);
            }
        }
    }

    private void drawGate(Canvas c, float cx, float cy, float R,
                          int alpha, float ease) {
        // 三层同心菱形「隧道门」，向内收缩
        for (int k = 0; k < 3; k++) {
            float s = R * (1f - k * 0.26f) * (0.86f + 0.14f * ease);
            int col = k == 0 ? CYAN : k == 1 ? BLUE : VIOLET;
            line.setColor(col);
            line.setStrokeWidth(k == 0 ? dp(3) : dp(1.6f));
            line.setAlpha((int) (alpha * (0.70f - k * 0.16f)));
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(cx, cy - s);
            p.lineTo(cx + s * 0.72f, cy);
            p.lineTo(cx, cy + s);
            p.lineTo(cx - s * 0.72f, cy);
            p.close();
            c.drawPath(p, line);
        }
    }

    private void drawDiamond(Canvas c, float cx, float cy, float R,
                             int col, int alpha, float ease) {
        float s = R * (0.88f + 0.12f * ease);
        android.graphics.Path p = new android.graphics.Path();
        p.moveTo(cx, cy - s);
        p.lineTo(cx + s * 0.70f, cy);
        p.lineTo(cx, cy + s);
        p.lineTo(cx - s * 0.70f, cy);
        p.close();
        line.setColor(col); line.setStrokeWidth(dp(2.2f));
        line.setAlpha((int) (alpha * 0.85f));
        c.drawPath(p, line);
        fill.setColor(col); fill.setAlpha((int) (alpha * 0.14f));
        c.drawPath(p, fill);
    }

    private static float[] project(float x, float y, float z, float focal,
                                   float camera, float ax, float ay, float az) {
        float cx = (float) Math.cos(ax), sx = (float) Math.sin(ax);
        float cy = (float) Math.cos(ay), sy = (float) Math.sin(ay);
        float cz = (float) Math.cos(az), sz = (float) Math.sin(az);
        float y1 = y * cx - z * sx, z1 = y * sx + z * cx;
        float x2 = x * cy + z1 * sy, z2 = -x * sy + z1 * cy;
        float x3 = x2 * cz - y1 * sz, y3 = x2 * sz + y1 * cz;
        float d = camera + z2;
        if (d < 0.25f) d = 0.25f;
        float s = focal / d;
        float[] r = {x3 * s, y3 * s, s, d};
        for (float v : r) if (Float.isNaN(v) || Float.isInfinite(v)) return null;
        return r;
    }

    private static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8)
                | (int) (ab + (bb - ab) * t);
    }

    private static int aurora(float t) {
        t = t % 1f;
        if (t < 0.34f) return mix(CYAN, BLUE, t / 0.34f);
        if (t < 0.67f) return mix(BLUE, VIOLET, (t - 0.34f) / 0.33f);
        return mix(VIOLET, CYAN, (t - 0.67f) / 0.33f);
    }

    /** 真实 dp，保证不同密度屏上文字间距与线宽一致。 */
    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
