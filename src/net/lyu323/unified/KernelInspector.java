package net.lyu323.unified;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;

/**
 * v4.0.3：读真实 ELF 头判定 Cpolar 内核架构，解决「导入错架构还以为成功」。
 *
 * 背景：内置的是 2022 年官方 Linux ARM 客户端（ELF32 / ARM / 静态 Go），
 * 被复制进 3 个 ABI 目录只是为了让系统解压时能找到文件，
 * 真正的可执行性取决于「ELF 机器类型 + 系统是否提供 32 位兼容层」。
 */
public final class KernelInspector {
    private KernelInspector() {}

    public static final class Info {
        public boolean exists, isElf, custom;
        public long size;
        public String bits = "?", arch = "?", path = "?";
        public boolean executable;
        public String verdict = "";
        public String detail() {
            if (!exists) return "内核文件缺失";
            if (!isElf) return "非 ELF 可执行文件（可能是压缩包或脚本）";
            return bits + " · " + arch + " · " + (size / 1024 / 1024) + " MB";
        }
    }

    public static Info inspect(Context c) {
        Info i = new Info();
        File custom = new File(c.getFilesDir(), "bin/cpolar");
        File f = custom.exists() ? custom
                : new File(c.getApplicationInfo().nativeLibraryDir, "libcpolar.so");
        i.custom = f == custom;
        i.path = f.getAbsolutePath();
        i.exists = f.exists();
        if (!i.exists) {
            String abi0 = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知";
            // v4.0.4：x86_64 目录不再内置 32 位 ARM 内核（永远跑不起来，纯浪费体积），
            // 这里要给「导入对应架构」而不是笼统的「内核缺失」。
            i.verdict = !abi0.startsWith("arm")
                    ? "✗ 本机 ABI（" + abi0 + "）未内置 Cpolar 内核：请到官网下载对应架构客户端并导入，或只用 ChmlFrp 引擎"
                    : "内核缺失：请重装 APK 或导入自定义内核";
            return i;
        }
        i.size = f.length();
        i.executable = f.canExecute() || i.custom;
        try {
            FileInputStream is = new FileInputStream(f);
            byte[] h = new byte[20];
            int n = is.read(h);
            is.close();
            if (n >= 20 && h[0] == 0x7f && h[1] == 'E' && h[2] == 'L' && h[3] == 'F') {
                i.isElf = true;
                i.bits = (h[4] & 0xff) == 2 ? "ELF64" : "ELF32";
                int m = (h[18] & 0xff) | ((h[19] & 0xff) << 8);
                i.arch = m == 0x28 ? "ARM (32-bit)" : m == 0xb7 ? "AArch64 (ARM64)"
                        : m == 0x3e ? "x86_64" : m == 0x03 ? "x86" : "0x" + Integer.toHexString(m);
            }
        } catch (Throwable ignored) {}

        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知";
        boolean has32 = false;
        if (Build.VERSION.SDK_INT >= 21) {
            for (String a : Build.SUPPORTED_32_BIT_ABIS)
                if (a.contains("armeabi")) { has32 = true; break; }
        }
        boolean match;
        if (!i.isElf) match = false;
        else if (abi.startsWith("arm64"))
            match = i.arch.startsWith("AArch64") || (i.arch.startsWith("ARM (") && has32);
        else if (abi.startsWith("armeabi")) match = i.arch.startsWith("ARM (");
        else if (abi.startsWith("x86_64")) match = i.arch.equals("x86_64");
        else if (abi.startsWith("x86")) match = i.arch.equals("x86");
        else match = false;

        if (!i.isElf) i.verdict = "✗ 导入的文件不是可执行 ELF，启动会失败，请重新导入官网客户端";
        else if (match && i.arch.startsWith("AArch64")) i.verdict = "✓ 架构匹配（ARM64 原生）";
        else if (match && has32) i.verdict = "✓ 32 位 ARM，系统提供兼容层，可尝试启动";
        else if (match) i.verdict = "✓ 架构匹配";
        else if (abi.startsWith("x86")) i.verdict = "✗ x86 设备无法执行 ARM 二进制：请导入 x86_64 版内核，或只用 ChmlFrp 引擎";
        else i.verdict = "✗ 架构不匹配（" + i.bits + " " + i.arch + " / 本机 " + abi
                + "）：请到官网下载 ARMv8 64bit 客户端并导入";
        return i;
    }

    public static String report(Context c) {
        Info i = inspect(c);
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知";
        StringBuilder b = new StringBuilder("客户端内核体检 · v4.0.3\n\n");
        b.append("来源      ").append(i.custom ? "已导入自定义内核" : "APK 内置（2022 官方 Linux ARM）").append('\n');
        b.append("文件      ").append(i.detail()).append('\n');
        b.append("本机 ABI  ").append(abi).append('\n');
        b.append("结论      ").append(i.verdict).append('\n');
        b.append('\n');
        b.append("为什么会有内核问题\n")
         .append("· 内置二进制是 2022 年官方 Linux ARM 客户端，ELF32 / 静态 Go，版本较旧，"
                 + "可能与当前服务端协议或 TLS 不兼容；\n")
         .append("· 它是 32 位 ARM 程序，纯 64 位、不再提供 32 位兼容层的 ROM 无法执行；\n")
         .append("· x86 / x86_64 设备同样无法执行 ARM 指令；\n")
         .append("· APK 把它复制进 3 个 ABI 目录只是保证「系统能解压到文件」，不等于能跑。\n\n")
         .append("正解\n")
         .append("到 cpolar 官网下载页取 Linux ARMv8 64bit（或与你设备匹配的版本）客户端 zip，\n")
         .append("用「导入自定义内核」替换；导入后本页会显示真实架构与是否匹配。\n")
         .append("本 App 不内置未经核验的第三方二进制，也不修改官方客户端。\n")
         .append("\n注：官网下载链接需要账号/风控校验，App 不代下载、不代登录，"
                 + "只提供「打开官方下载页」入口。\n");
        return b.toString();
    }
}
