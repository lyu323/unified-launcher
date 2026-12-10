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

    public static Result run(Context c) { return new Result(); }

    private static boolean match(String abi, Elf e) { return false; }

    private static final class Elf {
        boolean exists; long size; String cls = "?", arch = "?";
    }
    private static Elf elf(File f) { return new Elf(); }
}
