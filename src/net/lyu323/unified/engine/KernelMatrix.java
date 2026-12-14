package net.lyu323.unified.engine;

import android.content.Context;

import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * v6.6.2 内核矩阵。
 *
 * 引擎清单只回答「本机 ABI 有没有内核」，回答不了「整个包里哪些内核没齐」。
 * 这里直接读 APK 内 lib/&lt;abi&gt;/ 的全部条目，按注册表内核名生成
 * 引擎 × ABI 的完整矩阵，缺的格子给可解释的原因；另列出未收拢的启动器/服务。
 */
public final class KernelMatrix {
    private KernelMatrix() {}

    public static final String[] ABIS = {"arm64-v8a", "armeabi-v7a", "x86_64"};
    public static final String[] ABI_LABELS = {"arm64", "armv7", "x86_64"};

    public static final class Slot {
        public String eng = "", abi = "", so = "", entry = "";
        public boolean present;
        public long size;
        public String reason = "";
    }

    /** 未收拢的启动器 / 服务：列出来是为了不假装内置，也不把组网类混进反向隧道。 */
    public static final class External {
        public final String name, kind, reason;
        External(String name, String kind, String reason) {
            this.name = name; this.kind = kind; this.reason = reason;
        }
    }

    public static final External[] EXTERNAL = {
        new External("Cpolar", "历史启动器",
            "官方客户端闭源，依赖 authtoken 与厂商常驻服务；Android 无 root 不能内置。v3.6 时代双引擎之一，已由注册表内多家替代"),
        new External("ngrok", "可嵌入 SDK",
            "官方 Go / Rust Agent SDK 可编成 .so，但需 authtoken 与账号、免费档 1 端点且域名随机；本版未编译，后续可按注册表加"),
        new External("natapp", "托管服务",
            "闭源 natapp 客户端 + authtoken，无公开内核与可嵌入 API"),
        new External("花生壳 / 神卓互联", "托管服务",
            "闭源客户端或软硬一体，依赖厂商进程与系统服务，无 Android 可分发内核"),
        new External("Tailscale / ZeroTier / EasyTier", "Mesh 组网",
            "目标是设备组虚拟局域网，不是把本地端口发布成公网地址；与反向隧道不是一类"),
        new External("frps", "服务端",
            "fatedier 官方 tar 内自带，但它是中继服务端、非客户端启动器；手机端用不到，未注入")
    };

    /** 注册表声明的全部内核名（Rust 核心不算 frp 内核）。 */
    public static HashSet<String> kernelNames() {
        HashSet<String> s = new HashSet<String>();
        EngineRegistry.E[] all = EngineRegistry.all();
        for (int i = 0; i < all.length; i++) s.add(all[i].kernelSo);
        return s;
    }

    /** 纯逻辑：按注册表内核名从 APK 条目名反查引擎，供离线自检。 */
    public static String engineOfEntry(String entry) {
        if (entry == null) return "";
        EngineRegistry.E[] all = EngineRegistry.all();
        for (int i = all.length - 1; i >= 0; i--) {
            String k = all[i].kernelSo;
            if (entry.endsWith("/" + k)) return all[i].id;
        }
        return "";
    }

    /** 缺该格子的具体原因；有内核时返回空串。 */
    public static String reasonOf(String eng, String abi) {
        if ("SAK".equals(eng)) {
            return "樱花官方只公开 arm64 客户端，未发布 " + abiLabel(abi) + " 版 frpc";
        }
        if ("OFR".equals(eng)) {
            return "OpenFrp 官方 software feed 仅提供 android_arm64 / linux_arm64";
        }
        if ("CFD".equals(eng)) {
            return "cloudflared 官方 " + abiLabel(abi) + " 版未注入（CI 按官方 release 补齐）";
        }
        if ("CHM".equals(eng) || "MEF".equals(eng) || "SELF".equals(eng)) {
            return "该引擎应随包三 ABI 齐备，出现缺口说明注入失败";
        }
        return "官方未提供该 ABI 内核";
    }

    public static String abiLabel(String abi) {
        for (int i = 0; i < ABIS.length; i++) if (ABIS[i].equals(abi)) return ABI_LABELS[i];
        return abi;
    }

    /** 扫描 APK 内真实条目，生成 引擎 × ABI 全矩阵。 */
    public static ArrayList<Slot> scan(Context c) {
        ArrayList<Slot> out = new ArrayList<Slot>();
        HashSet<String> present = new HashSet<String>();
        java.util.HashMap<String, Long> sizes = new java.util.HashMap<String, Long>();
        try {
            ZipFile z = new ZipFile(c.getApplicationInfo().sourceDir);
            try {
                Enumeration<? extends ZipEntry> en = z.entries();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    String n = e.getName();
                    if (!n.startsWith("lib/") || !n.endsWith(".so")) continue;
                    if (engineOfEntry(n).length() == 0) continue;
                    present.add(n);
                    sizes.put(n, e.getSize());
                }
            } finally { try { z.close(); } catch (Throwable ignored) {} }
        } catch (Throwable ignored) {}

        EngineRegistry.E[] all = EngineRegistry.all();
        for (int e = 0; e < all.length; e++) {
            for (int a = 0; a < ABIS.length; a++) {
                Slot s = new Slot();
                s.eng = all[e].id;
                s.abi = ABIS[a];
                s.so = all[e].kernelSo;
                s.entry = "lib/" + ABIS[a] + "/" + s.so;
                s.present = present.contains(s.entry);
                Long sz = sizes.get(s.entry);
                s.size = sz == null ? 0L : sz.longValue();
                s.reason = s.present ? "" : reasonOf(s.eng, s.abi);
                out.add(s);
            }
        }
        return out;
    }

    public static ArrayList<Slot> missing(Context c) {
        ArrayList<Slot> out = new ArrayList<Slot>();
        ArrayList<Slot> all = scan(c);
        for (int i = 0; i < all.size(); i++) if (!all.get(i).present) out.add(all.get(i));
        return out;
    }

    public static int presentCount(Context c) {
        int n = 0;
        ArrayList<Slot> all = scan(c);
        for (int i = 0; i < all.size(); i++) if (all.get(i).present) n++;
        return n;
    }
}
