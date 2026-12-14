package net.lyu323.unified;

import android.content.Context;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * v5.0.0 内核池：把 APK 里 CHM / MEF 两套、三个 ABI 的 frpc 内核全部纳入候选，
 * 逐个真实探测「能不能在这台机器上执行 + 版本号 + 是否魔改 + 是否吃 TOML」，
 * 再按引擎与配置格式自动挑最合适的那个。
 *
 * 同 ABI 下 libfrpc.so 与 libmefrpc.so 是同一份二进制，用 CRC+size 去重，
 * 避免把 80MB 重复解包 6 次。
 */
public final class KernelHub {
    private KernelHub() {}

    public static final class Cand {
        public String entry = "";      // APK 内路径
        public String abi = "";
        public String engine = "";     // CHM / MEF
        public String arch = "";       // ELF class + machine 描述
        public String path = "";       // 提取到 filesDir 的可执行路径
        public String version = "未知";
        public boolean extracted, runnable, chmlfrp, sakura, toml, ini = true;
        public String note = "";

        public String label() {
            return engine + " · " + abi + " · " + (chmlfrp ? "ChmlFrp 魔改" : "fatedier 官方")
                    + (toml ? " (TOML)" : " (INI)");
        }
        public String shortRow() {
            return (runnable ? "● 可执行" : "○ 不可执行") + "  " + label()
                    + "  ·  " + version + (note.length() > 0 ? "  ·  " + note : "");
        }
    }

    /** v6.6.0：引擎清单统一由注册表给出，内核池自动识别新增引擎的内核。 */
    public static final String[] ENGINES = net.lyu323.unified.engine.EngineRegistry.ids();
    public static final String[] ABIS = {"arm64-v8a", "armeabi-v7a", "x86_64"};

    /** 应有内核条目（引擎 × ABI 全矩阵，含尚未注入的格子）。 */
    public static String[] entries() {
        ArrayList<String> out = new ArrayList<String>();
        for (int e = 0; e < ENGINES.length; e++) {
            String k = net.lyu323.unified.engine.EngineRegistry.kernel(ENGINES[e]);
            if (k == null || k.length() == 0) continue;
            for (int a = 0; a < ABIS.length; a++) {
                String entry = "lib/" + ABIS[a] + "/" + k;
                if (!out.contains(entry)) out.add(entry);
            }
        }
        return out.toArray(new String[0]);
    }

    public static String abiOf(String entry) {
        String[] p = entry == null ? new String[0] : entry.split("/");
        return p.length > 1 ? p[1] : "";
    }
    public static String engineOf(String entry) {
        return net.lyu323.unified.engine.EngineRegistry.engineOfKernel(entry);
    }
    public static String archOf(int elfClass, int machine) {
        String cls = elfClass == 2 ? "64 位" : elfClass == 1 ? "32 位" : "未知位宽";
        String m = machine == 0xb7 ? "ARM64" : machine == 0x28 ? "ARMv7"
                : machine == 0x3e ? "x86_64" : machine == 3 ? "x86" : "机器码 0x" + Integer.toHexString(machine);
        return cls + " · " + m;
    }

    /** 纯文本分类，便于离线单测。 */
    public static Cand classify(String entry, int elfClass, int machine,
                                String versionText, String help, boolean execOk, String note) {
        Cand c = new Cand();
        c.entry = entry == null ? "" : entry;
        c.abi = abiOf(c.entry);
        c.engine = engineOf(c.entry);
        c.arch = archOf(elfClass, machine);
        c.runnable = execOk;
        c.note = note == null ? "" : note;
        String v = versionText == null ? "" : versionText.trim().split("\n")[0].trim();
        c.version = v.length() > 0 ? v : "未知";
        String h = help == null ? "" : help;
        String lv = (v + " " + h).toLowerCase();
        c.sakura = lv.contains("sakura") || h.contains("--fetch_config") || h.contains("-f,");
        c.chmlfrp = !c.sakura && (lv.contains("chmlfrp") || h.contains("The ProxyID of ChmlFrp")
                || h.contains("The Token of ChmlFrp"));
        c.toml = !c.chmlfrp && (v.startsWith("0.6") || v.startsWith("0.7")
                || v.startsWith("0.8") || v.startsWith("0.9") || h.contains("--strict-config"));
        c.ini = true;
        return c;
    }

    /** 设备 ABI 顺序（arm64 优先），用于同类内核里挑最贴合的。 */
    public static List<String> abiOrder() {
        ArrayList<String> out = new ArrayList<String>();
        if (Build.VERSION.SDK_INT >= 21 && Build.SUPPORTED_ABIS != null)
            for (int i = 0; i < Build.SUPPORTED_ABIS.length; i++) out.add(Build.SUPPORTED_ABIS[i]);
        if (out.isEmpty()) {
            String a = Build.CPU_ABI;
            String a2 = Build.CPU_ABI2;
            if (a != null && a.length() > 0) out.add(a);
            if (a2 != null && a2.length() > 0) out.add(a2);
        }
        for (int i = 0; i < ABIS.length; i++) if (!out.contains(ABIS[i])) out.add(ABIS[i]);
        return out;
    }

    private static volatile ArrayList<Cand> cached;
    private static volatile long cachedAt = 0;

    public static ArrayList<Cand> cached() {
        ArrayList<Cand> c = cached;
        return c == null ? new ArrayList<Cand>() : c;
    }

    /** 全量扫描：枚举 → 去重提取 → 逐个 -v / --help 探测。结果进程内缓存。 */
    public static synchronized ArrayList<Cand> scan(Context c) {
        if (cached != null && System.currentTimeMillis() - cachedAt < 600000L) return cached;
        ArrayList<Cand> out = new ArrayList<Cand>();
        LinkedHashMap<String, String> extracted = new LinkedHashMap<String, String>();
        try {
            String apk = c.getApplicationInfo().sourceDir;
            ZipFile z = new ZipFile(apk);
            try {
                java.util.Enumeration<? extends ZipEntry> en = z.entries();
                ArrayList<String> found = new ArrayList<String>();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    String n = e.getName();
                    // v6.6.2：按注册表内核名识别，cloudflared / selffrpc 等不再被 contains("frpc") 漏掉
                    if (n.startsWith("lib/") && n.endsWith(".so")
                            && net.lyu323.unified.engine.KernelMatrix.engineOfEntry(n).length() > 0) found.add(n);
                }
                Collections.sort(found);
                File dir = new File(c.getFilesDir(), "kernels");
                if (!dir.isDirectory()) dir.mkdirs();
                for (int i = 0; i < found.size(); i++) {
                    final String entry = found.get(i);
                    ZipEntry e = z.getEntry(entry);
                    if (e == null) continue;
                    String sig = e.getSize() + "_" + e.getCrc();
                    String path = extracted.get(sig);
                    Cand cand;
                    if (path == null) {
                        File f = new File(dir, "k" + Integer.toHexString(sig.hashCode()) + ".so");
                        if (!f.isFile() || f.length() != e.getSize()) {
                            InputStream in = z.getInputStream(e);
                            OutputStream os = new FileOutputStream(f);
                            byte[] b = new byte[65536];
                            int n;
                            while ((n = in.read(b)) > 0) os.write(b, 0, n);
                            os.close(); in.close();
                        }
                        boolean ex = true;
                        if (!f.canExecute() && !f.setExecutable(true, false)) ex = false;
                        path = f.getAbsolutePath();
                        extracted.put(sig, path);
                        cand = null;
                        Cand holder = new Cand();
                        holder.path = path; holder.extracted = ex;
                        cand = holder;
                    } else {
                        cand = new Cand(); cand.path = path; cand.extracted = true;
                    }
                    String note = "";
                    String v = "", h = "";
                    boolean ok = cand.extracted;
                    if (ok) {
                        try { v = exec(cand.path, "-v"); } catch (Throwable t) { ok = false; note = "-v 执行失败"; }
                        if (ok) try { h = exec(cand.path, "--help"); } catch (Throwable ignored) {}
                        if (ok && !v.trim().matches("(?s).*\\d+\\.\\d+\\.\\d+.*")) { ok = false; note = "版本号不可识别"; }
                    } else if (note.length() == 0) note = "无法设置可执行位";
                    int[] elf = elfHead(new File(cand.path));
                    Cand r = classify(entry, elf[0], elf[1], v, h, ok, note);
                    r.path = cand.path; r.extracted = cand.extracted;
                    out.add(r);
                }
            } finally { z.close(); }
        } catch (Throwable ignored) {}
        // 按引擎 + 设备 ABI 顺序排，展示稳定
        final List<String> order = abiOrder();
        Collections.sort(out, new Comparator<Cand>() {
            @Override public int compare(Cand a, Cand b) {
                int e = a.engine.compareTo(b.engine);
                if (e != 0) return e;
                int ia = order.indexOf(a.abi), ib = order.indexOf(b.abi);
                if (ia < 0) ia = 99; if (ib < 0) ib = 99;
                return ia != ib ? ia - ib : a.entry.compareTo(b.entry);
            }
        });
        cached = out; cachedAt = System.currentTimeMillis();
        return out;
    }

    private static int[] elfHead(File f) {
        int[] out = {0, 0};
        try {
            InputStream in = new java.io.FileInputStream(f);
            byte[] b = new byte[20];
            int n = in.read(b); in.close();
            if (n >= 20 && b[0] == 0x7f && b[1] == 'E' && b[2] == 'L' && b[3] == 'F') {
                out[0] = b[4] & 0xff;
                out[1] = (b[18] & 0xff) | ((b[19] & 0xff) << 8);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    /**
     * 自动挑内核。
     * needToml=true（ME 官方配置）→ 优先可执行、非魔改、支持 TOML 的；
     * needToml=false（CHM 魔改握手）→ 优先可执行的魔改内核，其次官方内核。
     * engine 只作同分时的偏好，不硬性过滤（内核池是共用的）。
     */
    public static Cand pick(List<Cand> all, String engine, boolean needToml) {
        if (all == null) return null;
        final List<String> order = abiOrder();
        ArrayList<Cand> pool = new ArrayList<Cand>();
        for (int i = 0; i < all.size(); i++) if (all.get(i).runnable) pool.add(all.get(i));
        if (pool.isEmpty()) return null;
        final String eng = engine == null ? "" : engine;
        Collections.sort(pool, new Comparator<Cand>() {
            private int score(Cand c) {
                int s = 0;
                if (needToml) { if (c.toml) s += 100; if (c.chmlfrp) s -= 60; }
                else { if (c.chmlfrp) s += 100; if (c.toml) s -= 20; }
                if (eng.equals(c.engine)) s += 20;
                int ia = order.indexOf(c.abi);
                s += (ia >= 0 && ia < 4) ? (4 - ia) * 2 : 0;
                return s;
            }
            @Override public int compare(Cand a, Cand b) { return score(b) - score(a); }
        });
        return pool.get(0);
    }

    /** 樱花内核单独挑：只认 SAK 引擎且真实可执行的条目，按设备 ABI 顺序。 */
    public static Cand pickSakura(List<Cand> all) {
        if (all == null) return null;
        final List<String> order = abiOrder();
        ArrayList<Cand> pool = new ArrayList<Cand>();
        for (int i = 0; i < all.size(); i++)
            if ("SAK".equals(all.get(i).engine) && all.get(i).runnable) pool.add(all.get(i));
        if (pool.isEmpty()) return null;
        Collections.sort(pool, new Comparator<Cand>() {
            @Override public int compare(Cand a, Cand b) {
                int ia = order.indexOf(a.abi), ib = order.indexOf(b.abi);
                if (ia < 0) ia = 99; if (ib < 0) ib = 99;
                return ia - ib;
            }
        });
        return pool.get(0);
    }

    public static String diag(List<Cand> all, Cand chosen) {
        if (all == null || all.isEmpty()) return "内核池为空（APK 内未找到 frpc 内核）";
        StringBuilder s = new StringBuilder();
        s.append("内置 ").append(all.size()).append(" 个内核条目 · 去重后可探测候选 ")
         .append(uniquePaths(all)).append(" 个\n");
        for (int i = 0; i < all.size(); i++)
            s.append(all.get(i).shortRow()).append('\n');
        s.append("\n当前选用：").append(chosen == null ? "无可执行内核" : chosen.label()
                + " · " + chosen.version + " · " + chosen.path);
        return s.toString().trim();
    }
    private static int uniquePaths(List<Cand> all) {
        ArrayList<String> p = new ArrayList<String>();
        for (int i = 0; i < all.size(); i++) if (!p.contains(all.get(i).path)) p.add(all.get(i).path);
        return p.size();
    }

    /** 执行内核取输出，带 6 秒硬超时，避免探测卡住冷启动。 */
    public static String exec(String path, String... args) throws Exception {
        ArrayList<String> cmd = new ArrayList<String>();
        cmd.add(path);
        if (args != null) for (int i = 0; i < args.length; i++) cmd.add(args[i]);
        final ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        final Process p = pb.start();
        final InputStream in = p.getInputStream();
        final ByteArrayOutputStream o = new ByteArrayOutputStream();
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                byte[] b = new byte[4096]; int n;
                try { while ((n = in.read(b)) > 0) o.write(b, 0, n); } catch (Throwable ignored) {}
            }
        }, "kernel-probe");
        t.setDaemon(true); t.start();
        Thread waiter = new Thread(new Runnable() {
            @Override public void run() { try { p.waitFor(); } catch (Throwable ignored) {} }
        }, "kernel-wait");
        waiter.setDaemon(true); waiter.start();
        try { waiter.join(6000); t.join(600); } catch (InterruptedException ignored) {}
        if (waiter.isAlive()) { try { p.destroy(); } catch (Throwable ignored) {} }
        return new String(o.toByteArray(), "UTF-8").trim();
    }
}
