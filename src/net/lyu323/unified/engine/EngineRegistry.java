package net.lyu323.unified.engine;

import android.content.Context;

import java.io.File;
import java.util.ArrayList;

/**
 * v6.6.0 统一引擎注册表。
 *
 * 以前引擎清单分散在 KernelHub.ENGINES、UnifiedActivity.TREND_ENGINES、
 * 统计段、节点筛选、颜色分派、用户中心折叠里，每加一家都要改十几处。
 * 现在只在这里写一行：内核池、趋势、统计、颜色、卡片、启动分派全部按注册表循环。
 */
public final class EngineRegistry {
    private EngineRegistry() {}

    /** 内核文件最小体积；矩阵、内核池、运行器共用，避免一处判有另一处判无。 */
    public static final long MIN_KERNEL_BYTES = 100000L;

    public static final class E {
        public final String id;        // 内部标识，也是 Card.src / Node.src
        public final String label;     // 全称
        public final String shortName; // 累计/明细里的短名
        public final String kernelSo;  // APK lib/<abi>/ 下的内核名
        public final String mode;      // api / self / quick
        public final String credential;// 凭据类型
        public final String doc;       // 官方文档
        public final int color;
        public final boolean trend;    // 官方是否提供日粒度流量接口

        E(String id, String label, String shortName, String kernelSo, String mode,
          String credential, String doc, int color, boolean trend) {
            this.id = id; this.label = label; this.shortName = shortName;
            this.kernelSo = kernelSo; this.mode = mode; this.credential = credential;
            this.doc = doc; this.color = color; this.trend = trend;
        }
    }

    /** 三引擎原有色沿用；新引擎取高对比备用色，避免与主题强调色撞车。 */
    private static final E[] ALL = {
        new E("CHM",  "ChmlFrp",   "CHM",  "libfrpc.so",       "api",  "访问密钥 / 轻爪 OAuth",
              "https://docs.chmlfrp.net", 0xFFD2749B, true),
        new E("MEF",  "ME Frp",    "ME",   "libmefrpc.so",     "api",  "访问密钥",
              "https://www.mefrp.com", 0xFF9BBDE8, true),
        new E("SAK",  "Sakura Frp","SAK",  "libsakurafrpc.so", "api",  "访问密钥",
              "https://doc.natfrp.com/frpc/usage.html", 0xFFE0A45C, true),
        new E("SELF", "自建 frp",  "SELF", "libselffrpc.so",   "self", "服务器地址 / 端口 / token",
              "https://gofrp.org/docs/", 0xFF7FB3A6, false),
        new E("OFR",  "OpenFrp",   "OFR",  "libopenfrpc.so",   "api",  "Authorization / 用户密钥",
              "https://github.com/ZGIT-Network/OPENFRP-APIDOC", 0xFF9C8ADE, false),
        new E("CFD",  "Cloudflare", "CFD", "libcloudflared.so","quick", "无需账号（Quick Tunnel）",
              "https://developers.cloudflare.com/tunnel/downloads/", 0xFFE39A5A, false),
        // v6.7.0 自托管型客户端：仅分发官方 Release 二进制，服务端由用户自备。
        // 许可与资产名集中在 SelfHosted，避免注册表与注入流程各写一份。
        new E("RTH",  "rathole",    "RTH",  "librathole.so",    "self", "服务端地址 / token",
              "https://github.com/rathole-org/rathole", 0xFF6FA8C7, false),
        new E("CHS",  "chisel",     "CHS",  "libchisel.so",     "self", "服务端地址 / --auth",
              "https://github.com/jpillora/chisel", 0xFFB58BC6, false),
        new E("BOR",  "bore",       "BOR",  "libbore.so",       "self", "服务端地址 --to",
              "https://github.com/ekzhang/bore", 0xFF8FBF7F, false),
        new E("GST",  "gost",       "GST",  "libgost.so",       "self", "服务端 -F 地址",
              "https://github.com/ginuerzh/gost", 0xFFC97F7F, false),
        new E("ZRK",  "zrok",       "ZRK",  "libzrok.so",       "self", "zrok 账号 / 环境",
              "https://github.com/openziti/zrok", 0xFFA8A0D8, false),
        new E("BUR",  "burrow",     "BUR",  "libburrow.so",     "self", "服务端地址 / secret",
              "https://github.com/CharlesNg35/burrow", 0xFF9AAF72, false)
    };

    public static E[] all() { return ALL.clone(); }
    public static String[] ids() {
        String[] s = new String[ALL.length];
        for (int i = 0; i < ALL.length; i++) s[i] = ALL[i].id;
        return s;
    }
    /** 有官方日粒度流量接口的引擎才进每日用量趋势，不编造 0 柱。 */
    public static String[] trendIds() {
        ArrayList<String> s = new ArrayList<String>();
        for (int i = 0; i < ALL.length; i++) if (ALL[i].trend) s.add(ALL[i].id);
        return s.toArray(new String[0]);
    }
    /** 除三家原生引擎外，走通用内核运行器的都算扩展引擎。 */
    public static String[] extraIds() {
        ArrayList<String> s = new ArrayList<String>();
        for (int i = 0; i < ALL.length; i++)
            if (i >= 3) s.add(ALL[i].id);
        return s.toArray(new String[0]);
    }
    public static E of(String id) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i].id.equals(id)) return ALL[i];
        return ALL[0];
    }
    public static boolean known(String id) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i].id.equals(id)) return true;
        return false;
    }
    public static String label(String id) { return of(id).label; }
    public static String shortName(String id) { return of(id).shortName; }
    public static int color(String id) { return of(id).color; }
    public static String kernel(String id) { return of(id).kernelSo; }
    public static String doc(String id) { return of(id).doc; }

    /** 内核是否随 APK 装进 nativeLibraryDir；每家内核独立声明。 */
    public static boolean hasKernel(Context c, String id) {
        try {
            File f = new File(c.getApplicationInfo().nativeLibraryDir, of(id).kernelSo);
            return f.isFile() && f.length() > MIN_KERNEL_BYTES;
        } catch (Throwable ignored) { return false; }
    }
    /** 按 APK 内路径反查引擎，供内核池与日志归因使用。 */
    public static String engineOfKernel(String entry) {
        if (entry == null) return "CHM";
        for (int i = ALL.length - 1; i >= 0; i--) {
            String k = ALL[i].kernelSo;
            if (k != null && !"libfrpc.so".equals(k) && entry.endsWith("/" + k)) return ALL[i].id;
        }
        if (entry.contains("libmefrpc")) return "MEF";
        return "CHM";
    }
}
