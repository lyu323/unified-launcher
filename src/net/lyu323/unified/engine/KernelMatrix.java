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
        new External("nps", "许可边界",
            "GPL-3.0。只登记官方仓库与面板参数做参考，不随本 APK 分发 npc 二进制，避免把 GPL 源码提供义务带进交付包"),
        new External("Pangolin / newt", "许可边界",
            "Pangolin 为自定义许可（NOASSERTION）、newt 为 AGPL-3.0；仅作为自备服务端方案登记，不注入、不静态链接"),
        new External("frpc-desktop / frpmgr", "桌面 GUI",
            "MIT / Apache-2.0 但形态是 Tauri 与 Windows 桌面客户端，Android 无法内置；只吸收可视化配置、多版本管理与自启交互"),
        new External("frps / 各家 server 端", "服务端",
            "rathole、chisel、bore、gost、zrok、burrow 均为客户端 + 自备服务端，本 App 只跑客户端二进制，服务端不注入"),
        new External("Cpolar / natapp / 花生壳 / 神卓", "托管服务",
            "闭源客户端或 authtoken + 厂商常驻进程，无官方可嵌入内核，Android 无 root 不能合规内置"),
        new External("Tailscale / ZeroTier / EasyTier", "Mesh 组网",
            "目标是设备组虚拟局域网，不是把本地端口发布成公网地址；与反向隧道不是一类")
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
        if ("ZRK".equals(eng)) {
            return "官方 Go 二进制单 ABI 约 91MB，按体积策略只注入 arm64，避免 APK 超过 250MB";
        }
        if (SelfHosted.known(eng)) {
            int a = -1;
            for (int i = 0; i < ABIS.length; i++) if (ABIS[i].equals(abi)) a = i;
            String asset = SelfHosted.asset(eng, a);
            if (asset == null) return "官方未发布 " + abiLabel(abi) + " 客户端二进制（许可 " + SelfHosted.license(eng) + "）";
            return "官方 " + asset + " 未注入（CI 按 release 资产补齐）";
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
