package net.lyu323.unified;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v5.0.0 日志降噪：把「启动后第 N 次回查」「访问 /favicon.ico 第 N 次」
 * 这类高频进度/静态资源消息聚合成一行，避免真日志被刷屏；
 * 用户主动操作、错误、状态变化一律原样保留。
 */
public final class LogPulse {
    private LogPulse() {}

    private static final long PROGRESS_WINDOW = 120000L;   // 进度型 2 分钟聚合
    private static final long REPEAT_WINDOW = 6000L;       // 普通重复 6 秒合并

    private static final class Ent {
        String sample = "";
        String tag = "", level = "";
        int count = 0;
        long first, last;
        boolean progress;
    }
    private static final LinkedHashMap<String, Ent> MAP = new LinkedHashMap<String, Ent>();
    private static int noise = 0;
    private static long noiseAt = 0;

    /** 页面自动发起的静态资源请求，不具诊断价值，只计数。 */
    public static boolean quiet(String msg) {
        if (msg == null) return false;
        String s = msg.toLowerCase();
        return s.contains("/favicon.ico") || s.contains("/sw.js") || s.contains("/build.json")
                || s.contains("/props?") || s.contains("/v1/models") || s.contains("/favicon")
                || s.contains("访问 /__launcher_ping");
    }

    /** 进度型回查：不需要逐次看，聚合后写一条带次数即可。 */
    public static boolean progress(String msg) {
        if (msg == null) return false;
        return msg.contains("启动后第") && msg.contains("次回查官方在线状态")
                || msg.contains("校准回查")
                || msg.contains("正在检查")
                || msg.contains("访问 /favicon");
    }

    /** 把动态序号/时间抹掉，让同类消息落到同一个 key。 */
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
     * 返回本次应写入的完整文本（可能包含一条聚合行 + 当前行）；
     * 返回 "" 表示本次不写。
     */
    public static synchronized String feed(String ts, String level, String tag, String msg, long now) {
        if (msg == null) return "";
        if (quiet(msg)) {
            noise++;
            if (noiseAt == 0) noiseAt = now;
            if (now - noiseAt >= 120000L) {
                String out = header(ts, "I", "日志", "已合并 " + noise + " 条静态资源/探活访问（不逐条刷屏）");
                noise = 0; noiseAt = now;
                return out;
            }
            return "";
        }
        String key = tag + "|" + normalize(msg);
        boolean prog = progress(msg);
        long window = prog ? PROGRESS_WINDOW : REPEAT_WINDOW;
        Ent e = MAP.get(key);
        if (e == null) {
            e = new Ent(); e.sample = msg; e.tag = tag; e.level = level;
            e.first = now; e.last = now; e.count = 0; e.progress = prog;
            MAP.put(key, e);
            return header(ts, level, tag, msg);
        }
        if (now - e.last > window) {
            StringBuilder out = new StringBuilder();
            if (e.count > 0)
                out.append(header(ts, prog ? "I" : e.level, tag,
                        e.sample + "  ·  " + (window / 1000) + " 秒内重复 " + (e.count + 1) + " 次，已合并"));
            out.append(header(ts, level, tag, msg));
            e.sample = msg; e.level = level; e.first = now; e.count = 0;
            e.last = now; e.progress = prog;
            return out.toString();
        }
        e.count++; e.last = now; e.sample = msg;
        // 错误始终落盘，不能被合并吞掉
        if ("E".equals(level)) return header(ts, level, tag, msg);
        return "";
    }

    /** 退出页面 / 清空日志前把还挂着的聚合行补写，别丢信息。 */
    public static synchronized String drain(String ts, long now) {
        StringBuilder out = new StringBuilder();
        ArrayList<String> dead = new ArrayList<String>();
        for (Map.Entry<String, Ent> en : MAP.entrySet()) {
            Ent e = en.getValue();
            if (e.count > 0) out.append(header(ts, e.progress ? "I" : e.level, e.tag,
                    e.sample + "  ·  重复 " + (e.count + 1) + " 次，已合并"));
            dead.add(en.getKey());
        }
        for (int i = 0; i < dead.size(); i++) MAP.remove(dead.get(i));
        if (noise > 0) {
            out.append(header(ts, "I", "日志", "已合并 " + noise + " 条静态资源/探活访问（不逐条刷屏）"));
            noise = 0; noiseAt = 0;
        }
        return out.toString();
    }

    public static synchronized void reset() { MAP.clear(); noise = 0; noiseAt = 0; }

    /** 诊断用：当前挂起的聚合组数。 */
    public static synchronized int pending() { return MAP.size(); }

    /** 供单测：构造一批消息，返回最终写出的行数。 */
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
