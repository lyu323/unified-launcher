package net.lyu323.unified;

import android.content.Context;

import java.io.File;
import java.io.InputStream;
import java.util.Locale;

/**
 * 【新手导读 ⑨】「💻 代码速跑」：在 App 里跑一段脚本并看输出。
 *
 * 和 {@link MiniWebServer} 的 /api/run 是同一套思路，区别是这里不需要网络、
 * 不需要 token，直接在界面里粘贴 → 点运行 → 看 stdout。
 * 本质就是 {@code ProcessBuilder("/system/bin/sh","-c", script)}，
 * 和本 App 跑 frpc / cpolar 内核用的是同一个机制。
 *
 * 三条安全约束：
 * <ol>
 *   <li>超时默认 10 秒，到点 {@code destroy()}</li>
 *   <li>输出上限 32 KB，防止死循环脚本把内存撑爆</li>
 *   <li>不提权、不 su、不改系统分区；脚本权限就是本 App 自己的权限</li>
 * </ol>
 *
 * 内置模板见 {@link #templates()}：都是只读的系统信息查询，
 * 不会删文件、不会联网、不会写系统目录，新手可以放心点。
 */
public final class SnippetRunner {

    private SnippetRunner() {}

    public static final class Result {
        public boolean ok;
        public String output = "";
        public long ms;
        public int code = -1;
    }

    /** 主线程不许调用（会卡 UI）；调用方负责丢到子线程再回主线程刷新。 */
    public static Result run(Context c, String script, int timeoutSec) {
        Result r = new Result();
        long t0 = System.currentTimeMillis();
        if (script == null || script.trim().length() == 0) {
            r.output = "（脚本为空，先写点什么或点一个模板）";
            return r;
        }
        if (script.length() > 8192) {
            r.output = "脚本过长（上限 8192 字符）";
            return r;
        }
        if (timeoutSec < 1) timeoutSec = 1;
        if (timeoutSec > 60) timeoutSec = 60;

        final StringBuilder sb = new StringBuilder();
        Process p = null;
        Thread reader = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("/system/bin/sh", "-c", script);
            pb.redirectErrorStream(true);          // stdout + stderr 合并，避免两流互锁
            File home = c.getFilesDir();
            pb.directory(home);
            pb.environment().put("HOME", home.getAbsolutePath());
            pb.environment().put("TMPDIR", c.getCacheDir().getAbsolutePath());
            pb.environment().put("PATH", "/system/bin:/system/xbin:/sbin:/vendor/bin");
            p = pb.start();

            final InputStream is = p.getInputStream();
            reader = new Thread(new Runnable() {
                @Override public void run() {
                    byte[] buf = new byte[2048];
                    try {
                        int n;
                        while (sb.length() < 32 * 1024 && (n = is.read(buf)) > 0)
                            sb.append(new String(buf, 0, n, "UTF-8"));
                    } catch (Throwable ignored) {}
                }
            }, "snippet-out");
            reader.setDaemon(true);
            reader.start();

            long deadline = System.currentTimeMillis() + timeoutSec * 1000L;
            boolean done = false;
            while (System.currentTimeMillis() < deadline) {
                try { r.code = p.exitValue(); done = true; break; }
                catch (IllegalThreadStateException e) {
                    try { Thread.sleep(40); } catch (Throwable ignored) {}
                }
            }
            if (!done) {
                try { reader.join(300); } catch (Throwable ignored) {}
                p.destroy();
                r.ok = false;
                r.output = "[超时] 超过 " + timeoutSec + " 秒已终止\n" + sb;
            } else {
                try { reader.join(1200); } catch (Throwable ignored) {}
                r.ok = r.code == 0;
                r.output = sb.length() > 0 ? sb.toString() : "(无输出，退出码 " + r.code + ")";
            }
        } catch (Throwable t) {
            r.ok = false;
            r.output = "[执行失败] " + t.getClass().getSimpleName() + ": "
                    + String.valueOf(t.getMessage());
        } finally {
            if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
            if (reader != null) try { reader.interrupt(); } catch (Throwable ignored) {}
            r.ms = System.currentTimeMillis() - t0;
        }
        return r;
    }

    /** 三个只读模板：新手点一下就能看到「跑起来了」。 */
    public static String[] templates() {
        return new String[]{
            "echo 'Hello from 统一隧道启动器 🚀'\n"
                + "echo \"时间: $(date '+%Y-%m-%d %H:%M:%S')\"\n"
                + "echo \"用户: $(id -un)  工作目录: $PWD\"",

            "echo '===== 设备信息（只读）====='\n"
                + "getprop ro.product.model 2>/dev/null | sed 's/^/型号: /'\n"
                + "getprop ro.build.version.release 2>/dev/null | sed 's/^/Android: /'\n"
                + "getprop ro.product.cpu.abi 2>/dev/null | sed 's/^/ABI: /'\n"
                + "echo \"可用内存: $(grep MemAvailable /proc/meminfo 2>/dev/null)\"",

            "echo '===== 本 App 私有目录 ====='\n"
                + "pwd\nls -la . | head -20\n"
                + "echo '===== 内核文件 ====='\n"
                + "ls -lh \"$HOME/../lib\" 2>/dev/null || echo '（由系统管理，App 不可直接列出）'",

            "echo '===== 一个返回 JSON 的迷你后端 ====='\n"
                + "printf '{\"ok\":true,\"msg\":\"来自 sh 的 JSON\",\"ts\":%s}\\n' \"$(date +%s)\"",
        };
    }

    public static String[] templateNames() {
        return new String[]{"👋 Hello / 环境", "📱 设备信息（只读）",
                "📂 目录列表", "🧩 返回 JSON 的迷你后端"};
    }

    /** 运行结果的排版文本，直接塞进 TextView。 */
    public static String format(Result r) {
        return "退出码 " + r.code + " · 耗时 " + r.ms + " ms · "
                + String.format(Locale.CHINA, "%.1f", r.ms / 1000.0) + " s\n"
                + "────────────────────────\n" + r.output;
    }
}
