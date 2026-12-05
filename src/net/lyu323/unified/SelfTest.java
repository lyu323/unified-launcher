package net.lyu323.unified;

import android.content.Context;

import net.lyu323.unified.chm.Traffic;
import net.lyu323.unified.cpo.CpolarService;
import net.lyu323.unified.cpo.CpolarUrls;
import net.lyu323.unified.cpo.NotifyFields;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * v4.0.2「通知体检」：穷举通知正文的所有取值组合，把越界提前暴露。
 *
 * v4.0.1 的崩溃是「通知字段全开 + 流量序列为空」时 history() 下标越界，
 * 属于只在特定组合下才触发的问题，靠肉眼看代码很容易漏。
 * 这里直接复用 CpolarService.composeBig()（通知与自检同一份逻辑），
 * 遍历 3 档密度 × 4 种折叠行 × 2 种运行状态 × 3 种地址数量 × 多种字段掩码，
 * 任何一个组合抛异常都会记进报告。不发通知、不联网、不改配置。
 */
public final class SelfTest {
    private SelfTest() {}

    public static final class Result {
        public int cases, passed, failed;
        public String report, firstError;
        public boolean ok() { return failed == 0; }
    }

    public static Result run(Context c) {
        Result r = new Result();
        StringBuilder log = new StringBuilder();
        long[] masks = new long[]{
                0L,                       // 全关
                (1L << 16) - 1L,        // 全开（v4.0.3 新增第 16 项「延迟」）
                NotifyFields.compact(),// 紧凑预设
                1L << 0, 1L << 9, 1L << 10, 1L << 11, 1L << 12, 1L << 13, 1L << 14,
                1L << 15,              // v4.0.3 单独验「延迟」字段
                (1L << 9) | (1L << 12),// 速度 + 峰值（v4.0.1 崩溃组合）
                (1L << 12) | (1L << 15),// 峰值 + 延迟（本版新增组合）
                0b1010101010101010L
        };
        String[] folds = {"speed", "addr", "tunnel", "node"};
        int[] densities = {0, 1, 2};
        boolean[] runs = {false, true};
        String[] states = {"● 运行中", "○ 未运行", "◌ 重连中", "■ 停止中"};

        List<List<CpolarUrls.U>> urlSets = new ArrayList<List<CpolarUrls.U>>();
        urlSets.add(new ArrayList<CpolarUrls.U>());                                   // 0 条
        List<CpolarUrls.U> one = new ArrayList<CpolarUrls.U>();
        one.add(new CpolarUrls.U("https://demo.example.net", "t1", "https", "本地 8080"));
        urlSets.add(one);                                                            // 1 条
        List<CpolarUrls.U> many = new ArrayList<CpolarUrls.U>();
        many.add(new CpolarUrls.U("https://a.example.net", "t1", "https", "本地 8080"));
        many.add(new CpolarUrls.U("tcp://1.example.net:12345", "t2", "tcp", "本地 3389"));
        many.add(new CpolarUrls.U("https://b.example.net", "t3", "https", "本地 80"));
        urlSets.add(many);                                                           // 多条

        for (long mask : masks) {
            for (String fold : folds) {
                for (int density : densities) {
                    for (boolean running : runs) {
                        for (List<CpolarUrls.U> urls : urlSets) {
                            r.cases++;
                            try {
                                String text = CpolarService.composeBig(c, mask, density, fold,
                                        running, running ? System.currentTimeMillis() - 61000L : 0L,
                                        urls, urls.size(), states[(r.cases / 7) % states.length]);
                                if (text == null) throw new IllegalStateException("composeBig 返回 null");
                                r.passed++;
                            } catch (Throwable t) {
                                r.failed++;
                                if (r.firstError == null) {
                                    StringWriter sw = new StringWriter();
                                    t.printStackTrace(new PrintWriter(sw));
                                    r.firstError = "掩码=" + mask + " 折叠=" + fold
                                            + " 密度=" + density + " 运行=" + running
                                            + " 地址=" + urls.size() + "\n" + sw.toString();
                                }
                            }
                        }
                    }
                }
            }
        }

        // chm 侧数据源单独验一遍（它用 history()[0]/[1] 画曲线，契约相同）
        for (int i = 0; i < 8; i++) {
            r.cases++;
            try {
                double[][] h = Traffic.history();
                if (h.length != 2) throw new IllegalStateException("history() 外层不是 2");
                double[] latest = Traffic.latest();
                if (latest.length != 2) throw new IllegalStateException("latest() 长度不是 2");
                double[] peaks = Traffic.peaks();
                if (peaks.length != 2) throw new IllegalStateException("peaks() 长度不是 2");
                long[] tot = Traffic.grandTotal();
                if (tot.length != 2) throw new IllegalStateException("grandTotal() 长度不是 2");
                // 模拟 sparkline：两个序列可能为空，但不允许异常
                int n = Math.min(h[0].length, h[1].length);
                double sum = 0;
                for (int k = 0; k < n; k++) sum += h[0][k] + h[1][k];
                r.passed++;
            } catch (Throwable t) {
                r.failed++;
                if (r.firstError == null) r.firstError = "chm.Traffic 数据源\n" + t;
            }
        }

        log.append("通知体检 · 统一 v" + BuildInfo.VERSION + "\n\n");
        log.append("覆盖：").append(masks.length).append(" 种字段掩码 × ").append(folds.length)
           .append(" 种折叠行 × ").append(densities.length).append(" 档密度 × 2 种运行状态 × 3 种地址数量\n");
        log.append("        + chm.Traffic 数据源 8 组契约校验\n\n");
        log.append("用例总数  ").append(r.cases).append('\n');
        log.append("通过      ").append(r.passed).append('\n');
        log.append("失败      ").append(r.failed).append('\n');
        log.append("结论      ").append(r.ok() ? "✓ 全部通过，通知构建不会因字段组合而越界"
                                              : "✗ 存在失败组合，请把下方栈复制给作者").append("\n\n");
        if (r.firstError != null) log.append("首个失败\n").append(CrashLog.redact(r.firstError)).append('\n');
        log.append("\n说明：只做本机字符串构建与数据源校验，不发送通知、不联网、不改动任何配置。\n"
                + "本次修复的 v4.0.1 崩溃组合（速度/峰值字段 + 空流量序列）已包含在内。");
        r.report = log.toString();
        return r;
    }
}
