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
        public String shortText() { return ""; }

        public String shortText(String history) { return ""; }

        /** 给弹窗的详细报告。 */
        public String report() { return ""; }
    }

    /** 最近 N 次采样 → Unicode 迷你趋势图。数据不足返回空串。 */
    public static String sparkline(String history) { return ""; }

    /** 历史采样极差（ms）；样本不足返回 -1。 */
    public static int jitterOf(String history) { return 0; }

    public static int countOf(String history) { return 0; }

    public static String grade(long ms) { return ""; }

    /** 同步测量，必须在子线程调用。 */
    public static Result measure(String host, int port) { return new Result(); }

    public static Result measure(String host, int port, int times) { return new Result(); }

    /** 把结果写进指定引擎的 sp（chmlfrp / cpolar）。 */
    public static void save(Context c, String spName, Result r) {}

    /** 通知栏读缓存：绝不做网络。 */
    public static String cached(Context c, String spName) { return ""; }

    public static long lastAt(Context c, String spName) { return 0; }
}
