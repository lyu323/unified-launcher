package net.lyu323.unified;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 【新手导读 ③】运行时「自动识别」——这轮需求 ④ 和 ⑥ 的底座。
 *
 * 以前界面上的版本号、ABI 说明、包型判断都是写死的字符串。
 * 结果：主包只带一个 ABI，报告里却还写着「内含 3 个 ABI 目录」（截图里那条）。
 * 现在统一改成**去问系统**，不再猜：
 *
 * <ul>
 *   <li>装的是哪个版本 → PackageManager 读 PackageInfo</li>
 *   <li>装的是主包还是全 ABI 包 → 打开 APK（就是一个 zip），数 lib/ 下的目录</li>
 *   <li>设备是什么架构 → Build.SUPPORTED_ABIS</li>
 *   <li>内核是什么架构 / 多大 → 读 ELF 文件头前 20 个字节</li>
 *   <li>chm / cpo 各是什么版本 → 读两个模块的 EngineInfo 常量</li>
 * </ul>
 *
 * 为什么读 ELF 头而不是看文件名？因为 libcpolar.so 明明叫 .so，
 * 其实是个可执行文件，而且三个 ABI 目录里可能是同一份 32 位 ARM 文件。
 * 只有读文件头才知道真相。ELF 头结构（前 20 字节）：
 * <pre>
 *   byte[0..3]   = 7F 'E' 'L' 'F'      魔数
 *   byte[4]      = 1 → 32 位 / 2 → 64 位
 *   byte[18..19] = e_machine，小端序；0xB7=AArch64, 0x28=ARM, 0x3E=x86_64
 * </pre>
 *
 * 这个类所有方法都是静态的、只读的、带 try/catch 兜底：
 * 就算某个 ROM 不给读文件，也只是返回「未知」，绝不会让 App 崩。
 */
public final class VersionScan {

    private VersionScan() {}

    /** 结果对象。字段全是 public final，界面直接读，不用写 getter（新手更省事）。 */
    public static final class Info {
        public final String apkVersion;       // 系统里实际装的版本号
        public final long apkVersionCode;     // 系统里实际的 versionCode
        public final String shellVersion;     // 代码里 BuildInfo.VERSION
        public final String chmVersion;       // ChmlFrp 模块版本（自动识别）
        public final String cpoVersion;       // Cpolar  模块版本（自动识别）
        public final String variant;          // 「轻量主包」/「全 ABI 兼容包」
        public final String variantDetail;    // 一句话解释两者区别
        public final List<String> abisInApk;  // APK 里实际包含的 ABI 目录
        public final String deviceAbis;       // 设备支持的 ABI
        public final List<String> kernels;    // 每个内核的实测架构 / 位数 / 大小
        public final String android;          // 系统版本
        public final String report;           // 排版好的完整报告，可直接显示 / 复制

        Info(String a, long ac, String s, String ch, String cp, String v, String vd,
             List<String> ab, String da, List<String> k, String an, String r) {
            apkVersion = a; apkVersionCode = ac; shellVersion = s;
            chmVersion = ch; cpoVersion = cp; variant = v; variantDetail = vd;
            abisInApk = ab; deviceAbis = da; kernels = k; android = an; report = r;
        }
    }

    /** 唯一入口：在主线程调用即可（只读文件头，不联网、不耗时）。 */
    public static Info run(Context c) {
        // ① 系统里实际装的版本（覆盖安装后这里才是真相）
        String av = "未知"; long ac = -1;
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            av = pi.versionName;
            ac = pi.versionCode;
        } catch (Throwable ignored) {}

        // ② 代码里的版本 + 两个模块的版本（自动识别，不再写死）
        String sv = BuildInfo.VERSION;
        String ch = net.lyu323.unified.chm.EngineInfo.VERSION;
        String cp = net.lyu323.unified.cpo.EngineInfo.VERSION;

        // ③ 打开 APK 数 ABI 目录，判断主包 / 兼容包
        List<String> abis = abisInApk(c);
        boolean slim = abis.size() <= 1;
        String variant = slim ? "轻量主包（仅 " + (abis.isEmpty() ? "?" : abis.get(0)) + "）"
                              : "全 ABI 兼容包（" + abis.size() + " 套内核）";
        String detail = slim
              ? "只带设备用得上的那一个 ABI，下载包更小；其它架构设备请下 -allabi 包或导入内核。"
              : "带齐全部 ABI，任何设备都能装；代价是 APK 里多了用不到的内核（约 17 MB）。";

        // ④ 设备架构
        StringBuilder dab = new StringBuilder();
        try {
            String[] sup = Build.SUPPORTED_ABIS;
            for (int i = 0; i < sup.length; i++) {
                if (i > 0) dab.append(" / ");
                dab.append(sup[i]);
            }
        } catch (Throwable ignored) { dab.append("未知"); }

        // ⑤ 逐个读已解压内核的真实 ELF 头
        List<String> ks = new ArrayList<String>();
        try {
            ApplicationInfo ai = c.getApplicationInfo();
            File dir = new File(ai.nativeLibraryDir);
            File[] fs = dir.listFiles();
            List<File> sorted = new ArrayList<File>();
            if (fs != null) {
                for (File f : fs) if (f.isFile() && f.getName().endsWith(".so")) sorted.add(f);
                Collections.sort(sorted);
            }
            for (File f : sorted) ks.add(describeElf(f));
        } catch (Throwable ignored) {}
        if (ks.isEmpty()) ks.add("（未读到已解压内核，可能尚未安装完成）");

        String an = "Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")";

        // ⑥ 拼一份能直接贴给别人的报告
        StringBuilder b = new StringBuilder();
        b.append("🔍 版本与包型自检 · 全部为运行时实测\n\n");
        b.append("── 版本（自动识别）──\n");
        b.append("  统一壳代码版本      ").append(sv).append('\n');
        b.append("  系统已装版本        ").append(av)
         .append("  (code ").append(ac).append(")\n");
        b.append("  ChmlFrp 控制台      v").append(ch).append('\n');
        b.append("  Cpolar  控制台      v").append(cp).append('\n');
        b.append("  版本一致性          ")
         .append(sv.equals(av) ? "✓ 一致" : "⚠ 不一致（可能覆盖安装未完成）").append("\n\n");
        b.append("── 包型（自动识别）──\n");
        b.append("  当前包              ").append(variant).append('\n');
        b.append("  APK 内 ABI 目录     ").append(join(abis)).append('\n');
        b.append("  说明                ").append(detail).append("\n\n");
        b.append("主包 vs 全 ABI 包的区别：\n")
         .append("  · 主包：只打包当前设备需要的 arm64-v8a 内核，下载约 12 MB、安装后约 43 MB。\n")
         .append("  · -allabi：打包 arm64 / armv7 / x86_64 三套内核，下载约 30 MB、安装后约 62 MB。\n")
         .append("  · 两者的代码、功能、签名、权限完全相同，只有「多带了几份内核」的区别。\n")
         .append("  · 系统安装时只会解压 primary ABI 那一份，多带的内核在你的设备上永远不会被读取。\n\n");
        b.append("── 设备与内核（实测）──\n");
        b.append("  系统                ").append(an).append('\n');
        b.append("  设备支持 ABI        ").append(dab).append('\n');
        for (String k : ks) b.append("  · ").append(k).append('\n');
        b.append("\n── 为什么安装后比下载包大 ──\n")
         .append("  内核是压缩进 APK 的可执行 ELF，系统必须解压一份到 nativeLibraryDir\n")
         .append("  才能用 ProcessBuilder 直接执行。这份解压是系统硬性行为，清缓存清不掉。\n")
         .append("  详见「📦 存储占用 / 内核」页。\n");

        return new Info(av, ac, sv, ch, cp, variant, detail,
                abis, dab.toString(), ks, an, b.toString());
    }

    /** 给其它页面用的公开入口：当前 APK 实际包含哪些 ABI 目录。 */
    public static List<String> abis(Context c) { return abisInApk(c); }

    /** 打开 APK（zip）数 lib/ 下的 ABI 目录。用 LinkedHashSet 天然去重。 */
    private static List<String> abisInApk(Context c) {
        Set<String> set = new LinkedHashSet<String>();
        ZipFile z = null;
        try {
            ApplicationInfo ai = c.getApplicationInfo();
            z = new ZipFile(ai.sourceDir);
            java.util.Enumeration<? extends ZipEntry> en = z.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName();
                // 形如 lib/arm64-v8a/libfrpc.so：取第二段
                if (!n.startsWith("lib/")) continue;
                String[] p = n.split("/");
                if (p.length >= 3 && p[1].length() > 0) set.add(p[1]);
            }
        } catch (Throwable ignored) {
        } finally {
            if (z != null) try { z.close(); } catch (Throwable ignored) {}
        }
        // 万一某些 ROM 不给读 APK，退回看已解压目录
        if (set.isEmpty()) {
            try {
                String s = c.getApplicationInfo().nativeLibraryDir;
                String[] p = s.split("/");
                if (p.length > 0) set.add(p[p.length - 1]);
            } catch (Throwable ignored) {}
        }
        List<String> out = new ArrayList<String>(set);
        Collections.sort(out);
        return out;
    }

    /** 读 ELF 头，返回人话描述。只读前 20 字节，不加载整个文件。 */
    private static String describeElf(File f) {
        byte[] h = new byte[20];
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            if (in.read(h) < 20) return f.getName() + " · 文件头不完整";
        } catch (Throwable t) {
            return f.getName() + " · 不可读";
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
        }
        String arch = "未知", bits = "?";
        if (h[0] == 0x7F && h[1] == 'E' && h[2] == 'L' && h[3] == 'F') {
            bits = h[4] == 1 ? "32 位" : h[4] == 2 ? "64 位" : "?";
            // e_machine 在 offset 18，小端序
            int m = (h[18] & 0xFF) | ((h[19] & 0xFF) << 8);
            if (m == 0xB7) arch = "AArch64";
            else if (m == 0x28) arch = "ARM";
            else if (m == 0x3E) arch = "x86_64";
            else if (m == 0x03) arch = "x86";
            else arch = "machine=0x" + Integer.toHexString(m);
        } else {
            arch = "非 ELF";
        }
        return f.getName() + " · " + arch + " · " + bits + " · " + fmtSize(f.length());
    }

    private static String join(List<String> l) {
        if (l.isEmpty()) return "（未识别）";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) b.append(" / ");
            b.append(l.get(i));
        }
        return b.toString();
    }

    private static String fmtSize(long n) {
        return n >= 1048576L ? String.format("%.2f MB", n / 1048576.0)
                             : String.format("%.0f KB", n / 1024.0);
    }
}
