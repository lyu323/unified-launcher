package net.lyu323.unified.mef;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * MEF 引擎内核。
 *
 * APK 里内置两套 frpc：
 *  - lib/&lt;abi&gt;/libmefrpc.so：随设备 ABI 复制的 libfrpc.so，arm64 上这是
 *    ChmlFrp-0.51.2 魔改内核（只认 INI，带 ChmlFrp 专有登录握手），
 *    拿它连 ME Frp 的 0.6x 服务端会在登录阶段 connection write timeout。
 *  - lib/armeabi-v7a/libmefrpc.so：fatedier/frp 0.61.1 官方原版（静态 Go，
 *    原生支持 TOML/YAML/JSON）。armeabi-v7a 目录在 arm64 设备上不会被系统安装，
 *    但 APK 是可读的 zip，可以把它提取到 filesDir 直接执行。
 *
 * 因此 ME Frp 优先用官方原版内核 + 官方 TOML 配置；
 * 设备不支持 32 位 ELF 时才回落魔改内核 + TOML→INI 转换。
 */
public final class MefKernel {
    private MefKernel() {}

    public static final String NAME = "libmefrpc.so";
    private static final String OFFICIAL_ENTRY = "lib/armeabi-v7a/libmefrpc.so";
    private static final String OFFICIAL_FILE = "frpc_official";

    /** 本次进程内缓存：-1 未探测，1 官方原版可用，0 只能回落魔改内核。 */
    private static volatile int officialState = -1;
    private static volatile String version = null;
    private static volatile String modeNote = "未探测";
    private static volatile net.lyu323.unified.KernelHub.Cand chosen = null;
    private static volatile net.lyu323.unified.KernelHub.Cand fallback = null;

    public static File file(Context c) {
        return new File(c.getApplicationInfo().nativeLibraryDir, NAME);
    }
    public static boolean exists(Context c) { return file(c).isFile(); }

    /** 提取官方原版内核到 filesDir/mef/frpc_official，返回可执行路径。 */
    public static String officialPath(Context c) throws Exception {
        File dir = new File(c.getFilesDir(), "mef");
        if (!dir.isDirectory()) dir.mkdirs();
        File out = new File(dir, OFFICIAL_FILE);
        if (!out.isFile() || out.length() < 1000000L) {
            String apk = c.getApplicationInfo().sourceDir;
            ZipFile z = new ZipFile(apk);
            try {
                ZipEntry e = z.getEntry(OFFICIAL_ENTRY);
                if (e == null) throw new IllegalStateException("APK 内缺少官方原版内核 " + OFFICIAL_ENTRY);
                InputStream in = z.getInputStream(e);
                OutputStream os = new FileOutputStream(out);
                byte[] b = new byte[65536];
                int n;
                while ((n = in.read(b)) > 0) os.write(b, 0, n);
                os.close(); in.close();
            } finally { z.close(); }
        }
        if (!out.canExecute() && !out.setExecutable(true, false))
            throw new IllegalStateException("官方内核无法设置可执行位");
        return out.getAbsolutePath();
    }

    /**
     * v5.0.0：不再写死 armeabi-v7a 那一个内核，改为扫描 APK 内全部 6 个条目，
     * 逐个真实探测后由 KernelHub 自动挑「可执行 + 非魔改 + 吃 TOML」的最优内核。
     */
    public static boolean officialAvailable(Context c) {
        if (officialState >= 0) return officialState == 1;
        try {
            java.util.ArrayList<net.lyu323.unified.KernelHub.Cand> all =
                    net.lyu323.unified.KernelHub.scan(c);
            net.lyu323.unified.KernelHub.Cand k =
                    net.lyu323.unified.KernelHub.pick(all, "MEF", true);
            boolean ok = k != null && k.runnable && k.toml && !k.chmlfrp;
            officialState = ok ? 1 : 0;
            chosen = ok ? k : null;
            fallback = net.lyu323.unified.KernelHub.pick(all, "MEF", false);
            modeNote = ok
                    ? "自动适配 " + k.label() + " · " + k.version + "（官方 TOML）"
                    : "内核池里没有可执行的官方原版内核，回落 "
                            + (fallback == null ? "本机 libmefrpc.so（INI）" : fallback.label() + "（INI）");
            if (ok) version = k.version;
        } catch (Throwable t) {
            officialState = 0;
            modeNote = "内核池探测失败（" + (t.getMessage() == null ? "未知" : t.getMessage())
                    + "），回落本机 libmefrpc.so（INI）";
        }
        return officialState == 1;
    }

    /** 内核池完整诊断，供设置页「内核池」弹窗展示。 */
    public static String poolDiag(Context c) {
        java.util.ArrayList<net.lyu323.unified.KernelHub.Cand> all =
                net.lyu323.unified.KernelHub.scan(c);
        officialAvailable(c);
        return net.lyu323.unified.KernelHub.diag(all, chosen);
    }

    /** true 表示直接吃官方 TOML；false 表示必须转成 INI。 */
    public static boolean tomlCapable(Context c) { return officialAvailable(c); }
    public static String modeNote() { return modeNote; }

    public static String commandPath(Context c) throws Exception {
        if (officialAvailable(c) && chosen != null) return chosen.path;
        if (fallback != null && fallback.runnable) return fallback.path;
        File f = file(c);
        if (!f.isFile()) throw new IllegalStateException("内核池为空且缺少 " + NAME + " 二进制");
        if (!f.canExecute()) try { f.setExecutable(true, false); } catch (Throwable ignored) {}
        return f.getAbsolutePath();
    }
    public static String[] command(Context c, String configPath) throws Exception {
        return new String[]{commandPath(c), "-c", configPath};
    }

    /** 当前内核版本串（用于详细日志）。 */
    public static String version(Context c) {
        if (version != null) return version;
        officialAvailable(c);
        if (version != null) return version;
        try { version = exec(c, "-v"); } catch (Throwable t) { version = "未知"; }
        return version;
    }

    public static String exec(Context c, String... args) throws Exception {
        return execPath(commandPath(c), args);
    }
    private static String execPath(String path, String... args) throws Exception {
        java.util.ArrayList<String> cmd = new java.util.ArrayList<String>();
        cmd.add(path);
        for (String a : args) cmd.add(a);
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        InputStream in = p.getInputStream();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[4096];
        int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        try { in.close(); } catch (Throwable ignored) {}
        try { p.waitFor(); } catch (InterruptedException ignored) {}
        return new String(o.toByteArray(), "UTF-8").trim();
    }

    /** 把内核 stderr/stdout 里的关键错误翻成能照做的一句话。 */
    public static String explain(String line) {
        if (line == null) return "";
        String s = line.replaceAll("\u001b\\[[0-9;]*m", "").trim();
        String l = s.toLowerCase();
        if (l.contains("connection write timeout") || l.contains("i/o timeout")
                || l.contains("dial tcp") || l.contains("connect: connection refused"))
            return "连不上节点控制端口：可能是节点地址/端口不对、网络出站被拦，或当前内核与官方 frps 协议不兼容";
        if (l.contains("login to server failed") || l.contains("authorization") || l.contains("auth"))
            return "登录鉴权被拒：启动密钥(frpToken)与账户不匹配或已重置，可到 ME Frp 面板重新获取";
        if (l.contains("token") && (l.contains("incorrect") || l.contains("invalid")))
            return "启动密钥无效：官方 frps 拒绝了 token，请重新生成配置";
        if (l.contains("proxy") && (l.contains("conflict") || l.contains("already exists") || l.contains("repeat")))
            return "隧道名或远程端口被占用：该隧道可能已在别处在线，可先在面板强制下线";
        if (l.contains("port") && (l.contains("not allowed") || l.contains("forbidden")))
            return "远程端口不在节点允许范围内，请到面板改端口";
        if (l.contains("failed to parse proxy") || l.contains("error local_port")
                || l.contains("error localport") || l.contains("parse proxy") && l.contains("local"))
            return "官方配置里该隧道的本地端口 localPort / local_port 无效或缺失（常见于官方 App 改过配置后刚同步过来）。请到 ME Frp 面板或本 App ⋮「编辑隧道配置」修正本地端口，再点「强制同步官方配置」重拉";
        if (l.contains("parse conf error") || l.contains("syntax") || l.contains("unmarshal"))
            return "配置文件格式不被内核接受：TOML/INI 字段转换可能有遗漏";
        if (l.contains("exec format error") || l.contains("permission denied"))
            return "内核二进制无法在本机执行（架构或权限），已回落备用内核";
        return "";
    }
}
