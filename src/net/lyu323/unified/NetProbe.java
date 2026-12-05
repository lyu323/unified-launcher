package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;

import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * v4.0.3「连接测试 / 延迟」：TCP 握手延迟采样。
 *
 * 如实说明：Android 普通应用没有 root 权限，不能发原始 ICMP 包，
 * 所以这里测的是 **TCP connect 握手往返时间**，不是 ICMP PING。
 * 它反映「到节点/公网的链路延迟」，足够用来判断游戏联机/远程桌面是否卡。
 *
 * 全程由调用方放在子线程执行；结果写进各自引擎的 SharedPreferences 缓存，
 * 通知栏只读缓存（延续 v4.0.1 起「主线程零网络」的架构）。
 */
public final class NetProbe {
    private NetProbe() {}

    public static final int TIMES = 4;
    public static final String KEY_TEXT = "latencyCache";
    public static final String KEY_MS = "latencyMs";
    public static final String KEY_AT = "latencyAt";
    /** v4.0.4：最近 12 次成功采样的 avg（逗号分隔），供 sparkline / 抖动 / 健康分用。 */
    public static final String KEY_HISTORY = "latencyHistory";
    public static final int HISTORY_MAX = 12;
    private static final String BARS = "▁▂▃▄▅▆▇█";

    public static final class Result {
        public boolean ok;
        public String target = "";
        public int tried, success;
        public long min, avg, max, jitter;   // ms
        public String grade = "未检测";
        public String error = "";
        /** v4.0.4：save() 回填，report() 用它画趋势。 */
        public String lastHistory = "";

        /** 给通知栏的一行短文本（v4.0.4 带历史 sparkline，调用方可传入缓存串）。 */
        public String shortText() { return shortText(""); }

        public String shortText(String history) {
            if (!ok || success == 0) return "延迟  — · 未检测/不可达";
            String spark = sparkline(history);
            return "延迟  " + avg + " ms · " + grade
                    + (spark.length() > 0 ? " · " + spark : "")
                    + (jitter > 0 ? " · 抖动 " + jitter + " ms" : "");
        }

        /** 给弹窗的详细报告。 */
        public String report() {
            StringBuilder b = new StringBuilder("连接测试 · TCP 握手延迟\n\n");
            b.append("目标      ").append(target).append('\n');
            b.append("说明      普通 App 无 root，不能发 ICMP；这里测 TCP connect 往返，非 ICMP PING\n\n");
            if (!ok || success == 0) {
                b.append("结果      ✗ 不可达\n");
                b.append("原因      ").append(error.length() > 0 ? error : "连接超时或被拒绝").append('\n');
                b.append("建议      检查网络 / 节点地址 / 是否欠费，或换一个节点重试。\n");
                return b.toString();
            }
            b.append("成功      ").append(success).append(" / ").append(tried).append(" 次\n");
            b.append("最小      ").append(min).append(" ms\n");
            b.append("平均      ").append(avg).append(" ms\n");
            b.append("最大      ").append(max).append(" ms\n");
            b.append("抖动      ").append(jitter).append(" ms（max − min）\n");
            b.append("评级      ").append(grade).append('\n');
            String spark = sparkline(lastHistory);
            if (spark.length() > 0)
                b.append("趋势      ").append(spark)
                 .append("（最近 ").append(countOf(lastHistory)).append(" 次采样）\n");
            b.append("\n评级口径：优 <200 ms · 良 <500 ms · 一般 <1500 ms · 偏差 ≥1500 ms。\n");
            b.append("延迟只代表链路快慢，不代表服务端一定接受隧道。");
            return b.toString();
        }
    }

    /** 最近 N 次采样 → Unicode 迷你趋势图。数据不足返回空串。 */
    public static String sparkline(String history) {
        if (history == null || history.length() == 0) return "";
        String[] a = history.split(",");
        if (a.length < 2) return "";
        long[] v = new long[a.length];
        long lo = Long.MAX_VALUE, hi = Long.MIN_VALUE;
        int n = 0;
        for (String x : a) {
            try { v[n] = Long.parseLong(x.trim()); } catch (Exception e) { continue; }
            if (v[n] < lo) lo = v[n];
            if (v[n] > hi) hi = v[n];
            n++;
        }
        if (n < 2) return "";
        long span = hi - lo;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int idx = span <= 0 ? 3 : (int) ((v[i] - lo) * 7L / span);
            b.append(BARS.charAt(Math.max(0, Math.min(7, idx))));
        }
        return b.toString();
    }

    /** 历史采样极差（ms）；样本不足返回 -1。 */
    public static int jitterOf(String history) {
        if (history == null || history.length() == 0) return -1;
        String[] a = history.split(",");
        long lo = Long.MAX_VALUE, hi = Long.MIN_VALUE;
        int n = 0;
        for (String x : a) {
            try {
                long v = Long.parseLong(x.trim());
                if (v < lo) lo = v;
                if (v > hi) hi = v;
                n++;
            } catch (Exception ignored) {}
        }
        return n < 3 ? -1 : (int) (hi - lo);
    }

    public static int countOf(String history) {
        if (history == null || history.length() == 0) return 0;
        return history.split(",").length;
    }

    public static String grade(long ms) {
        if (ms < 200) return "优（游戏联机够用）";
        if (ms < 500) return "良";
        if (ms < 1500) return "一般";
        return "偏差（建议换近节点）";
    }

    /** 同步测量，必须在子线程调用。 */
    public static Result measure(String host, int port) {
        return measure(host, port, TIMES);
    }

    public static Result measure(String host, int port, int times) {
        Result r = new Result();
        r.target = host + ":" + port;
        if (host == null || host.length() == 0) {
            r.error = "未解析到目标地址";
            return r;
        }
        long[] v = new long[times];
        int n = 0;
        long lo = Long.MAX_VALUE, hi = 0, sum = 0;
        for (int i = 0; i < times; i++) {
            Socket s = new Socket();
            try {
                long t0 = System.currentTimeMillis();
                s.connect(new InetSocketAddress(host, port), 2500);
                long ms = System.currentTimeMillis() - t0;
                v[n++] = ms;
                sum += ms;
                if (ms < lo) lo = ms;
                if (ms > hi) hi = ms;
            } catch (Exception e) {
                if (r.error.length() == 0)
                    r.error = e.getClass().getSimpleName()
                            + (e.getMessage() == null ? "" : "：" + e.getMessage());
            } finally {
                try { s.close(); } catch (Exception ignored) {}
            }
        }
        r.tried = times;
        r.success = n;
        r.ok = n > 0;
        if (r.ok) {
            r.min = lo; r.max = hi; r.avg = sum / n;
            r.jitter = hi - lo;
            r.grade = grade(r.avg);
        }
        return r;
    }

    /** 把结果写进指定引擎的 sp（chmlfrp / cpolar）。 */
    public static void save(Context c, String spName, Result r) {
        try {
            SharedPreferences p = c.getSharedPreferences(spName, Context.MODE_PRIVATE);
            String hist = p.getString(KEY_HISTORY, "");
            if (r.ok && r.success > 0) {
                String[] arr = hist.length() > 0 ? hist.split(",") : new String[0];
                StringBuilder b = new StringBuilder();
                int from = Math.max(0, arr.length - (HISTORY_MAX - 1));
                for (int i = from; i < arr.length; i++) {
                    if (b.length() > 0) b.append(',');
                    b.append(arr[i]);
                }
                if (b.length() > 0) b.append(',');
                b.append(r.avg);
                hist = b.toString();
            }
            r.lastHistory = hist;
            p.edit()
             .putString(KEY_TEXT, r.shortText(hist))
             .putLong(KEY_MS, r.ok ? r.avg : -1L)
             .putLong(KEY_AT, System.currentTimeMillis())
             .putString(KEY_HISTORY, hist)
             .commit();
        } catch (Throwable ignored) {}
    }

    /** 通知栏读缓存：绝不做网络。 */
    public static String cached(Context c, String spName) {
        try {
            return c.getSharedPreferences(spName, Context.MODE_PRIVATE)
                    .getString(KEY_TEXT, "延迟  — · 点「连接测试」测一次");
        } catch (Throwable t) {
            return "延迟  — · 未检测";
        }
    }

    public static long lastAt(Context c, String spName) {
        try {
            return c.getSharedPreferences(spName, Context.MODE_PRIVATE)
                    .getLong(KEY_AT, 0L);
        } catch (Throwable t) { return 0L; }
    }
}
