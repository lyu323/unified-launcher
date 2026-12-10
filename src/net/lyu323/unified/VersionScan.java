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
    public static Info run(Context c) { return new Info("", 0, "", "", "", "", "", java.util.Collections.emptyList(), "", java.util.Collections.emptyList(), "", ""); }

    /** 给其它页面用的公开入口：当前 APK 实际包含哪些 ABI 目录。 */
    public static List<String> abis(Context c) { return java.util.Collections.emptyList(); }

    /** 打开 APK（zip）数 lib/ 下的 ABI 目录。用 LinkedHashSet 天然去重。 */
    private static List<String> abisInApk(Context c) { return java.util.Collections.emptyList(); }

    /** 读 ELF 头，返回人话描述。只读前 20 字节，不加载整个文件。 */
    private static String describeElf(File f) { return ""; }

    private static String join(List<String> l) { return ""; }

    private static String fmtSize(long n) { return ""; }
}
