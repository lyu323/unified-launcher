package net.lyu323.unified;

/** v6.0.0：Rust 核心层 JNI 桥。纯逻辑由 rust/core 编译的 libunified_core.so 提供。 */
public final class RustCore {
    private static boolean ready;
    static {
        try { System.loadLibrary("unified_core"); ready = true; }
        catch (Throwable t) { ready = false; }
    }
    private RustCore() {}

    public static boolean ready() { return ready; }
    public static native int slot(int themeId, int slot);
    public static native int mix(int a, int b, float t);
    public static native int dist(int a, int b);
    public static native long signature(String text);
    public static native int diagnose(String line);
    public static native String reason(int code);
    public static native String advice(int code);
    public static native int mergeCount(String a, String b);
    public static native int portCheck(int port);
    public static native String boot();
    public static native String selftest();

    /** 内核/接口输出 → 中文原因与建议；核心未加载时返回 null 由 Java 兜底。 */
    public static String friendly(String line) {
        if (!ready || line == null) return null;
        try {
            int c = diagnose(line);
            if (c == 0) return null;
            return reason(c) + "；建议：" + advice(c);
        } catch (Throwable t) { return null; }
    }
}
