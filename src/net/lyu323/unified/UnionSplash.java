package net.lyu323.unified;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

/**
 * 统一壳的 3D 动态启动特效：纯 Canvas 手写透视投影，零第三方依赖。
 * 双环 + 双线框多面体（代表两套引擎）+ 粒子 + 扫描光，约 2.3 秒淡出。
 * 设置里可关闭（关掉启动更快、更省电）。
 */
public final class UnionSplash extends View {
    private static final long DURATION = 1800L;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long t0 = System.currentTimeMillis();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (System.currentTimeMillis() - t0 < DURATION && getAlpha() > 0.1f) {
                invalidate(); h.postDelayed(this, 16);
            } else finish();
        }
    };

    // 二十面体顶点（归一化）
    private static final float[][] V = {
        {-1, 1.618f, 0}, {1, 1.618f, 0}, {-1, -1.618f, 0}, {1, -1.618f, 0},
        {0, -1, 1.618f}, {0, 1, 1.618f}, {0, -1, -1.618f}, {0, 1, -1.618f},
        {1.618f, 0, -1}, {1.618f, 0, 1}, {-1.618f, 0, -1}, {-1.618f, 0, 1},
    };
    private static final int[][] E = {
        {0,11},{0,5},{0,1},{0,7},{0,10},{1,5},{1,9},{1,8},{1,7},
        {2,11},{2,10},{2,6},{2,3},{2,4},{3,9},{3,8},{3,4},{3,6},
        {4,5},{4,9},{4,11},{5,11},{5,9},{6,7},{6,10},{6,8},{6,3},
        {7,10},{7,8},{8,9},{8,10},{9,11},{10,11},
    };

    public UnionSplash(Context c) {
        super(c);
        setBackgroundColor(0xFF0A1220);
        // v4.0.1：点一下就跳过，不再强制等 2.3 秒
        setClickable(true);
        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        h.post(tick);
    }

    private float[] project(float x, float y, float z, float a, float b, float scale, float cx, float cy) {
        double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
        float x1 = (float) (x * ca - z * sa);
        float z1 = (float) (x * sa + z * ca);
        float y1 = (float) (y * cb - z1 * sb);
        float z2 = (float) (y * sb + z1 * cb);
        float k = 1f / (1f + z2 * 0.055f);
        return new float[]{cx + x1 * scale * k, cy + y1 * scale * k, k};
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        long el = System.currentTimeMillis() - t0;
        float t = el / 1000f;
        float cx = getWidth() / 2f, cy = getHeight() / 2f - 20;
        float scale = Math.min(getWidth(), getHeight()) / 12f;

        // 中心光晕
        RadialGradient g = new RadialGradient(cx, cy, Math.min(getWidth(), getHeight()) * 0.42f,
                0x5533AAFF, 0x00000000, RadialGradient.TileMode.CLAMP);
        p.setShader(g); p.setStyle(Paint.Style.FILL);
        c.drawRect(0, 0, getWidth(), getHeight(), p);
        p.setShader(null);

        // 双环（两套引擎）
        for (int ring = 0; ring < 2; ring++) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.2f);
            p.setColor(ring == 0 ? 0x8866CCFF : 0x8844FFCC);
            float r = Math.min(getWidth(), getHeight()) * (ring == 0 ? 0.30f : 0.38f);
            float tilt = (ring == 0 ? 0.42f : -0.30f) + t * (ring == 0 ? 0.22f : -0.18f);
            for (int i = 0; i < 72; i++) {
                float a0 = (float) (i * Math.PI * 2 / 72), a1 = (float) ((i + 1) * Math.PI * 2 / 72);
                float[] q0 = project((float) Math.cos(a0) * 4, (float) Math.sin(a0) * 4, 0,
                        tilt, t * 0.3f, scale, cx, cy);
                float[] q1 = project((float) Math.cos(a1) * 4, (float) Math.sin(a1) * 4, 0,
                        tilt, t * 0.3f, scale, cx, cy);
                c.drawLine(q0[0], q0[1], q1[0], q1[1], p);
            }
        }

        // 两个反向旋转的线框二十面体
        for (int obj = 0; obj < 2; obj++) {
            float a = t * (obj == 0 ? 0.9f : -0.7f) + obj * 1.1f;
            float b = t * 0.45f + obj * 0.8f;
            float s = scale * (obj == 0 ? 1.0f : 0.62f);
            float ox = obj == 0 ? 0 : Math.min(getWidth(), getHeight()) * 0.16f;
            float oy = obj == 0 ? 0 : Math.min(getWidth(), getHeight()) * 0.13f;
            for (int pass = 0; pass < 2; pass++) {
                p.setStrokeWidth(pass == 0 ? 5f : 1.4f);
                p.setColor(pass == 0
                        ? (obj == 0 ? 0x333399FF : 0x3322CC99)
                        : (obj == 0 ? 0xCC99DDFF : 0xCC88FFDD));
                for (int[] e : E) {
                    float[] A = project(V[e[0]][0], V[e[0]][1] / 1.8f, V[e[0]][2],
                            a, b, s, cx + ox, cy + oy);
                    float[] B = project(V[e[1]][0], V[e[1]][1] / 1.8f, V[e[1]][2],
                            a, b, s, cx + ox, cy + oy);
                    c.drawLine(A[0], A[1], B[0], B[1], p);
                }
            }
        }

        // 60 个环绕粒子
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 60; i++) {
            double ang = i * 0.618 + t * (0.4 + (i % 5) * 0.06);
            float rad = Math.min(getWidth(), getHeight()) * (0.14f + (i % 9) * 0.028f);
            float x = cx + (float) Math.cos(ang) * rad;
            float y = cy + (float) Math.sin(ang) * rad * 0.55f;
            p.setColor(i % 2 == 0 ? 0x6688CCFF : 0x6655FFCC);
            c.drawCircle(x, y, 1.2f + (i % 4) * 0.55f, p);
        }

        // 扫描光带
        p.setStyle(Paint.Style.FILL);
        int sy = (int) ((el % 1400) / 1400f * getHeight());
        p.setColor(0x142288FF);
        c.drawRect(0, sy - 26, getWidth(), sy + 26, p);
        p.setColor(0x5588CCFF);
        c.drawRect(0, sy, getWidth(), sy + 1.5f, p);

        // 文字
        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(34); p.setFakeBoldText(true);
        c.drawText("统一隧道", cx, cy + Math.min(getWidth(), getHeight()) * 0.34f, p);
        p.setColor(0xFF9AB4CC); p.setTextSize(15); p.setFakeBoldText(false);
        c.drawText("ChmlFrp  ×  Cpolar", cx, cy + Math.min(getWidth(), getHeight()) * 0.34f + 26, p);
        p.setColor(0xFF66CCFF);
        float frac = Math.min(1f, el / (float) DURATION);
        c.drawRect(cx - 110, cy + Math.min(getWidth(), getHeight()) * 0.34f + 46,
                cx - 110 + 220 * frac, cy + Math.min(getWidth(), getHeight()) * 0.34f + 49, p);
        p.setColor(Color.TRANSPARENT);
    }

    private void finish() {
        ObjectAnimator.ofFloat(this, "alpha", 1f, 0f).setDuration(420).start();
        h.postDelayed(new Runnable() {
            @Override public void run() { setVisibility(GONE); }
        }, 440);
    }
}
