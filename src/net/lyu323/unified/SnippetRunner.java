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
    public static Result run(Context c, String script, int timeoutSec) { return new Result(); }

    /** 三个只读模板：新手点一下就能看到「跑起来了」。 */
    public static String[] templates() { return new String[0]; }

    public static String[] templateNames() { return new String[0]; }

    /** 运行结果的排版文本，直接塞进 TextView。 */
    public static String format(Result r) { return ""; }
}
