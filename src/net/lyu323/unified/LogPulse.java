package net.lyu323.unified;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v6.6.3 全量日志：任何一条都不丢弃。
 *
 * 旧版把静态资源访问直接吞掉、把重复消息在 6 秒 / 2 分钟窗口里合并成一行，
 * 导致「为什么掉线」这类关键过程只剩结论。现在每条都原样落盘，
 * 只额外附加「同类第 N 次」计数与类别标记，供日志页筛选，不替换、不吞条。
 */
public final class LogPulse {
    private LogPulse() {}

    /** 类别：仅作为附加标记，不参与丢弃判定。 */
    public static final String CAT_ACCESS = "访问";
    public static final String CAT_PROGRESS = "进度";
    public static final String CAT_EVENT = "事件";

    private static final class Ent {
        int count = 0;
        long last;
    }
    private static final LinkedHashMap<String, Ent> MAP = new LinkedHashMap<String, Ent>();

    /** 页面自动发起的静态资源请求：仍写入日志，只打类别标记。 */
    public static boolean quiet(String msg) {
        if (msg == null) return false;
        String s = msg.toLowerCase();
        return s.contains("/favicon.ico") || s.contains("/sw.js") || s.contains("/build.json")
                || s.contains("/props?") || s.contains("/v1/models") || s.contains("/favicon")
                || s.contains("访问 /__launcher_ping");
    }

    /** 进度型回查：仍逐条写入，只打类别标记。 */
    public static boolean progress(String msg) {
        if (msg == null) return false;
        return msg.contains("启动后第") && msg.contains("次回查官方在线状态")
                || msg.contains("校准回查")
                || msg.contains("正在检查")
                || msg.contains("访问 /favicon");
    }

    /** 把动态序号/时间抹掉，让同类消息落到同一个计数 key（只计数，不去重）。 */
    public static String normalize(String msg) {
        if (msg == null) return "";
        return msg.replaceAll("第\\s*\\d+\\s*次", "第 N 次")
                .replaceAll("第\\s*\\d+\\s*/\\s*\\d+\\s*次", "第 N/M 次")
                .replaceAll("同步于\\s*\\d{1,2}:\\d{2}:\\d{2}", "同步于 HH:mm:ss")
                .replaceAll("\\d{4}-\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}", "时间")
                .trim();
    }

    private static String header(String ts, String level, String tag, String msg) {
        return ts + "  " + level + "  " + (tag == null || tag.length() == 0 ? "" : tag + "  ") + msg + "\n";
    }

    /**
     * 返回本次应写入的完整文本；每条必定至少写一行。
     * 类别与同类次数作为附加信息拼在行尾，不替换原文。
     */
    public static synchronized String feed(String ts, String level, String tag, String msg, long now) {
        if (msg == null) return "";
        String cat = quiet(msg) ? CAT_ACCESS : (progress(msg) ? CAT_PROGRESS : CAT_EVENT);
        String key = tag + "|" + normalize(msg);
        Ent e = MAP.get(key);
        if (e == null) { e = new Ent(); MAP.put(key, e); }
        e.count++;
        e.last = now;
        // 同类计数只作补充，原文一律保留
        StringBuilder out = new StringBuilder();
        if (e.count > 1) out.append(header(ts, level, tag, msg + "  ·  同类第 " + e.count + " 次 · " + cat));
        else out.append(header(ts, level, tag, msg + (quiet(msg) ? "  ·  " + cat : "")));
        return out.toString();
    }

    /** 全量模式下没有挂起的聚合组，仅返回一次说明，不补写也不丢条。 */
    public static synchronized String drain(String ts, long now) {
        int n = 0;
        for (Map.Entry<String, Ent> en : MAP.entrySet()) n += en.getValue().count;
        if (n == 0) return "";
        return header(ts, "I", "日志", "全量模式 · 本次会话已记录 " + n + " 条（无合并、无截断）");
    }

    public static synchronized void reset() { MAP.clear(); }

    /** 诊断用：当前参与计数的消息类别数。 */
    public static synchronized int pending() { return MAP.size(); }

    /** 供单测：构造一批消息，返回最终写出的行数；全量模式应等于输入条数。 */
    public static int simulate(List<String> msgs, long step) {
        reset();
        long now = 1000000L;
        int lines = 0;
        for (int i = 0; i < msgs.size(); i++) {
            String s = feed("t", "I", "状态", msgs.get(i), now);
            if (s.length() > 0) lines += s.split("\n").length;
            now += step;
        }
        String tail = drain("t", now);
        if (tail.length() > 0) lines += tail.split("\n").length;
        reset();
        return lines;
    }
}
