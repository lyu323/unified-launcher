package net.lyu323.unified;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;

/**
 * v4.0.2「设备兼容报告」：如实判定两个引擎在当前手机上能不能跑。
 *
 * 【新手导读 ⑤】v4.0.7 起报告里的 ABI 数量是**运行时读 APK** 得到的，
 * 不再写死「3 个目录」——主包只带 1 个，写死会和用户看到的事实矛盾。
 *
 * 关键事实（不粉饰）：
 *  - libfrpc.so 按 ABI 分别编译，各 ABI 目录各一份正确架构（主包只带其中一份）；
 *  - libcpolar.so 只有一份 **ELF32 / ARM** 的官方客户端，被复制进每个 ABI 目录，
 *    因此 x86_64 设备、以及不再提供 32 位兼容层的纯 64 位 ROM 上无法执行。
 *  - 这不是代码 bug，是第三方闭源二进制的限制；唯一正解是「导入自定义内核」。
 *
 * 本类不承诺「适配所有手机」，只给出可执行/不可执行的客观结论与下一步。
 */
public final class KernelCompat {
    private KernelCompat() {}

    public static final class Engine {
        public boolean ok;
        public String detail, advice;
    }
    public static final class Result {
        public String abi, abi32, level, report;
        public Engine chm, cpo;
    }

    public static Result run(Context c) {
        Result r = new Result();
        r.abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知";
        StringBuilder sb32 = new StringBuilder();
        if (Build.VERSION.SDK_INT >= 21) {
            String[] a = Build.SUPPORTED_32_BIT_ABIS;
            for (int i = 0; i < a.length; i++) {
                if (i > 0) sb32.append(", ");
                sb32.append(a[i]);
            }
        }
        r.abi32 = sb32.length() > 0 ? sb32.toString() : "无（纯 64 位系统）";

        String lib = c.getApplicationInfo().nativeLibraryDir;
        Elf ef = elf(new File(lib, "libfrpc.so"));
        Elf ec = elf(new File(lib, "libcpolar.so"));

        r.chm = new Engine();
        boolean chmMatch = match(r.abi, ef);
        r.chm.ok = ef.exists && chmMatch;
        r.chm.detail = ef.exists
                ? ef.cls + " · " + ef.arch + " · " + (ef.size / 1024 / 1024) + " MB"
                      + (chmMatch ? "（与当前 ABI 匹配）" : "（与当前 ABI 不匹配）")
                : "内核文件缺失";
        r.chm.advice = r.chm.ok ? "可直接启动"
                : "重装 APK 仍不行时，进 ChmlFrp 控制台「导入自定义内核」";

        boolean has32 = r.abi32.contains("armeabi-v7a") || r.abi.startsWith("armeabi");
        r.cpo = new Engine();
        r.cpo.ok = ec.exists && ec.arch.equals("ARM") && has32;
        r.cpo.detail = ec.exists
                ? ec.cls + " · " + ec.arch + " · " + (ec.size / 1024 / 1024) + " MB"
                      + (has32 ? "（系统提供 32 位兼容层）" : "（系统无 32 位兼容层）")
                : "内核文件缺失";
        if (r.cpo.ok) {
            r.cpo.advice = "32 位 ARM 客户端，需系统兼容层；若仍启动失败请导入 64 位内核";
        } else if (r.abi.contains("x86")) {
            r.cpo.advice = "x86 设备无法执行 ARM 二进制：进 Cpolar 控制台导入 x86 版自定义内核，"
                    + "或只用 ChmlFrp 引擎";
        } else {
            r.cpo.advice = "纯 64 位系统无法执行 32 位 ARM 程序：进 Cpolar 控制台导入 "
                    + "arm64 版自定义内核，或只用 ChmlFrp 引擎";
        }

        r.level = "Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")\n"
                + "  · 通知渠道：SDK 26+ 必须声明（已声明）\n"
                + "  · 后台启动前台服务：SDK 31+ 受限，所有入口已兜底\n"
                + "  · 通知权限：SDK 33+ 需 POST_NOTIFICATIONS（已声明）\n"
                + "  · 前台服务类型：SDK 34+ 需 specialUse（已声明 + 已授权）\n"
                + "  · minSdk 23 / targetSdk 35，覆盖 Android 6.0 及以上";

        StringBuilder b = new StringBuilder("设备兼容报告 · 统一 v" + BuildInfo.VERSION + "\n\n");
        b.append("当前 ABI      ").append(r.abi).append('\n');
        b.append("32 位 ABI    ").append(r.abi32).append('\n');
        b.append("原生库目录   ").append(lib).append("\n\n");
        b.append("── ChmlFrp 引擎 ──\n");
        b.append(r.chm.ok ? "✓ 可执行  " : "⚠ 受限    ").append(r.chm.detail).append('\n');
        b.append("  建议  ").append(r.chm.advice).append("\n\n");
        b.append("── Cpolar 引擎 ──\n");
        b.append(r.cpo.ok ? "✓ 可能可执行  " : "✗ 不可直接执行  ").append(r.cpo.detail).append('\n');
        b.append("  建议  ").append(r.cpo.advice).append("\n\n");
        b.append("── 系统限制等级 ──\n").append(r.level).append("\n\n");
        // v4.0.7：不再写死「3 个 ABI 目录」。主包只带 1 个 ABI，
        // 旧文案会自相矛盾（用户截图里就指出了这点）。改为运行时打开 APK 数目录。
        java.util.List<String> abis = VersionScan.abis(c);
        StringBuilder ab = new StringBuilder();
        for (int i = 0; i < abis.size(); i++) {
            if (i > 0) ab.append(" / ");
            ab.append(abis.get(i));
        }
        if (ab.length() == 0) ab.append("未识别");
        b.append("如实说明\n")
         .append("  · 当前 APK 内含 ").append(abis.size()).append(" 个 ABI 目录（")
         .append(ab).append("）—— 运行时实测，非写死；\n")
         .append("  · ").append(abis.size() <= 1
                 ? "这是轻量主包，只带本设备用得上的那套内核；其它架构设备请下 -allabi 包。\n"
                 : "这是全 ABI 兼容包，多带的内核在当前设备上永远不会被读取。\n")
         .append("  · libcpolar.so 只有 32 位 ARM 版，被复制进每个 ABI 目录，")
         .append("这是第三方闭源二进制的限制，改代码绕不过去；\n")
         .append("  · 「适配所有手机」不能靠一个 APK 承诺：32 位 ARM 程序在 x86 / 纯 64 位 ROM 上")
         .append("无法执行，正解是导入对应架构的自定义内核；\n")
         .append("  · 本 App 免 Root、不刷分区、不改 boot 镜像，未做真机联网验证。\n");
        r.report = b.toString();
        return r;
    }

    private static boolean match(String abi, Elf e) {
        if (!e.exists) return false;
        if (abi.startsWith("arm64")) return e.arch.equals("AArch64");
        if (abi.startsWith("armeabi")) return e.arch.equals("ARM");
        if (abi.startsWith("x86_64")) return e.arch.equals("x86_64");
        if (abi.startsWith("x86")) return e.arch.equals("x86");
        return false;
    }

    private static final class Elf {
        boolean exists; long size; String cls = "?", arch = "?";
    }
    private static Elf elf(File f) {
        Elf e = new Elf();
        if (!f.exists()) return e;
        e.exists = true; e.size = f.length();
        try {
            FileInputStream is = new FileInputStream(f);
            byte[] h = new byte[20]; int n = is.read(h); is.close();
            if (n >= 20 && h[0] == 0x7f && h[1] == 'E' && h[2] == 'L' && h[3] == 'F') {
                e.cls = (h[4] & 0xff) == 2 ? "ELF64" : "ELF32";
                int m = (h[18] & 0xff) | ((h[19] & 0xff) << 8);
                e.arch = m == 0x28 ? "ARM" : m == 0xb7 ? "AArch64"
                        : m == 0x3e ? "x86_64" : m == 0x03 ? "x86" : "0x" + Integer.toHexString(m);
            }
        } catch (Throwable ignored) {}
        return e;
    }
}
