package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * v4.0.4 创意功能：**运行健康分**（0~100）。
 *
 * 把散落在各页的「延迟 / 抖动 / 内核 / 令牌 / 通知权限」汇总成一个分数和
 * 一段人话，点一下就能复制成诊断卡发给别人排障。全部读本机缓存，
 * 不发任何网络请求。
 */
public final class HealthScore {
    private HealthScore() {}

    public static final class Line {
        public String name, value, note;
        public int points, max;
        public Line(String n, String v, String note, int p, int m) {
            this.name = n; this.value = v; this.note = note;
            this.points = p; this.max = m;
        }
    }

    public static final class Report {
        public int score;
        public String grade, advice;
        public java.util.List<Line> lines = new java.util.ArrayList<Line>();

        public String text() {
            StringBuilder b = new StringBuilder("🩺 运行健康分 · 统一隧道 v"
                    + BuildInfo.VERSION + "\n\n");
            b.append("得分  ").append(score).append(" / 100  ·  ").append(grade).append('\n');
            b.append("建议  ").append(advice).append("\n\n");
            b.append("── 分项 ──\n");
            for (Line l : lines) {
                b.append(l.name).append("  ").append(l.value)
                 .append("  ").append(l.points).append('/').append(l.max).append('\n');
                if (l.note.length() > 0) b.append("      ").append(l.note).append('\n');
            }
            b.append("\n说明：全部读本机缓存与系统状态，不联网、不上传。"
                    + "延迟为 TCP 握手往返，非 ICMP PING；健康分是排障参考，"
                    + "不代表服务端一定接受隧道。");
            return b.toString();
        }
    }

    private static SharedPreferences p(Context c, String n) {
        return c.getSharedPreferences(n, Context.MODE_PRIVATE);
    }

    public static Report evaluate(Context c) {
        Report r = new Report();
        int total = 0;

        // ① 延迟（40 分）：两个引擎取较差的那个
        long[] ms = { p(c, "chmlfrp").getLong(NetProbe.KEY_MS, -1L),
                      p(c, "cpolar").getLong(NetProbe.KEY_MS, -1L) };
        long worst = -1;
        for (long x : ms) if (x > worst) worst = x;
        if (worst < 0) {
            r.lines.add(new Line("链路延迟", "未检测", "点任意控制台「📶 连接测试」测一次", 0, 40));
        } else {
            int pt = worst < 100 ? 40 : worst < 200 ? 36 : worst < 500 ? 28
                    : worst < 1000 ? 16 : worst < 1500 ? 8 : 2;
            total += pt;
            r.lines.add(new Line("链路延迟", worst + " ms", NetProbe.grade(worst), pt, 40));
        }

        // ② 抖动（20 分）
        String hist = p(c, "cpolar").getString(NetProbe.KEY_HISTORY, "");
        int jit = NetProbe.jitterOf(hist);
        if (jit < 0) {
            r.lines.add(new Line("延迟抖动", "样本不足", "后台测速跑一会儿会更有参考价值", 10, 20));
            total += 10;
        } else {
            int pt = jit < 20 ? 20 : jit < 50 ? 16 : jit < 100 ? 10 : jit < 200 ? 5 : 1;
            total += pt;
            r.lines.add(new Line("延迟抖动", jit + " ms", "最近 12 次采样的极差", pt, 20));
        }

        // ③ 内核可执行性（15 分）
        KernelInspector.Info ki = KernelInspector.inspect(c);
        boolean kernelOk = ki.verdict.startsWith("✓");
        int kp = kernelOk ? 15 : 3;
        total += kp;
        r.lines.add(new Line("Cpolar 内核", ki.detail(), ki.verdict, kp, 15));

        // ④ 令牌 / 登录态（15 分）
        SharedPreferences ch = p(c, "chmlfrp");
        String tk = ch.getString("token", "");
        boolean tokenOk = tk.length() > 0 && !ch.getBoolean("refreshInvalid", false);
        int tp = tk.length() == 0 ? 4 : tokenOk ? 15 : 7;
        total += tp;
        r.lines.add(new Line("ChmlFrp 登录", tk.length() == 0 ? "未登录" : "已保存",
                tokenOk ? "可静默续期" : "续期凭证失效，需重新 OAuth 授权", tp, 15));

        // ⑤ Cpolar authtoken（10 分）
        String at = p(c, "cpolar").getString("token", "");
        int ap = at.length() >= 8 ? 10 : 2;
        total += ap;
        r.lines.add(new Line("Cpolar authtoken", at.length() >= 8 ? "已保存" : "未粘贴",
                "只写入本机 cpolar.yml", ap, 10));

        r.score = Math.max(0, Math.min(100, total));
        if (r.score >= 85) { r.grade = "优秀 ✓"; r.advice = "各项正常，直接启动隧道即可。"; }
        else if (r.score >= 70) { r.grade = "良好"; r.advice = "可用；想更稳可补一下未检测项。"; }
        else if (r.score >= 50) { r.grade = "一般"; r.advice = "建议按下面低分项逐条处理再启动。"; }
        else { r.grade = "待优化"; r.advice = "先处理内核与登录态，否则启动容易反复重连。"; }
        return r;
    }
}
