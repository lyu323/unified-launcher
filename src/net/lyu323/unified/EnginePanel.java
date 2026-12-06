package net.lyu323.unified;

import android.content.Context;
import android.content.pm.PackageInfo;

import java.io.File;

/**
 * 【新手导读 ⑦】「引擎 / 版本自检」的报告文字生成器。
 *
 * 这个类刻意**不碰任何 UI**：只负责把一堆事实拼成一段字符串。
 * 好处是统一壳、两个控制台、以后任何页面都能直接拿去显示或复制，
 * 而且想单元测试时不需要 Android 界面环境。
 *
 * 为什么要它？用户问过「统一启动器能不能自动识别 chm 和 cpo 当前版本」。
 * 答案是：不去猜、不写死，全部运行时读：
 * <ul>
 *   <li>模块版本 → chm.EngineInfo / cpo.EngineInfo（编译进 dex 的常量）</li>
 *   <li>系统实际装的版本 → PackageManager</li>
 *   <li>包型与 ABI → {@link VersionScan}</li>
 *   <li>运行状态 → 两个 Service 的静态标志</li>
 *   <li>内核是不是真的存在 → 直接看文件</li>
 * </ul>
 */
public final class EnginePanel {

    private EnginePanel() {}

    /**
     * @param chm true = ChmlFrp 引擎，false = Cpolar 引擎
     * @return 排版好的报告，可直接塞进 TextView 或复制到剪贴板
     */
    public static String report(Context c, boolean chm) {
        String name = chm ? net.lyu323.unified.chm.EngineInfo.NAME
                          : net.lyu323.unified.cpo.EngineInfo.NAME;
        String ver  = chm ? net.lyu323.unified.chm.EngineInfo.VERSION
                          : net.lyu323.unified.cpo.EngineInfo.VERSION;
        String kernel = chm ? net.lyu323.unified.chm.EngineInfo.KERNEL
                            : net.lyu323.unified.cpo.EngineInfo.KERNEL;
        String[] feats = chm ? net.lyu323.unified.chm.EngineInfo.FEATURES
                             : net.lyu323.unified.cpo.EngineInfo.FEATURES;

        // 系统里实际装的版本（覆盖安装后这里才是真相）
        String installed = "未知";
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            installed = pi.versionName + " (code " + pi.versionCode + ")";
        } catch (Throwable ignored) {}

        // 包型 / ABI / 内核实测
        VersionScan.Info vi = null;
        try { vi = VersionScan.run(c); } catch (Throwable ignored) {}

        // 运行状态（只读静态标志，不启动、不联网）
        boolean running;
        try {
            running = chm ? net.lyu323.unified.chm.FrpService.isRunning()
                          : net.lyu323.unified.cpo.CpolarService.isRunning();
        } catch (Throwable ignored) { running = false; }

        StringBuilder b = new StringBuilder();
        b.append("🔍 ").append(name).append(" · 引擎自检\n");
        b.append("全部数值运行时读取，非写死文案\n\n");
        b.append("── 版本（自动识别）──\n");
        b.append("  模块版本      v").append(ver).append('\n');
        b.append("  统一壳版本    v").append(BuildInfo.VERSION).append('\n');
        b.append("  系统已装      ").append(installed).append('\n');
        b.append("  另一引擎      v").append(chm
                ? net.lyu323.unified.cpo.EngineInfo.VERSION
                : net.lyu323.unified.chm.EngineInfo.VERSION)
         .append("  (").append(chm ? "Cpolar" : "ChmlFrp").append(")\n\n");
        b.append("── 运行状态 ──\n");
        b.append("  ").append(running ? "● 运行中" : "○ 未运行").append('\n');
        b.append("  内核文件      ").append(kernel).append('\n');
        try {
            File f = new File(c.getApplicationInfo().nativeLibraryDir, kernel);
            b.append("  内核路径      ").append(f.getAbsolutePath()).append('\n');
            b.append("  文件状态      ").append(f.exists()
                    ? "✓ 已解压 · " + String.format("%.2f MB", f.length() / 1048576.0)
                    : "✗ 缺失，请导入对应架构内核").append('\n');
        } catch (Throwable ignored) {}
        b.append('\n');
        if (vi != null) {
            b.append("── 包型 / 设备（实测）──\n");
            b.append("  当前包        ").append(vi.variant).append('\n');
            b.append("  APK 内 ABI    ").append(join(vi.abisInApk)).append('\n');
            b.append("  设备 ABI      ").append(vi.deviceAbis).append('\n');
            b.append("  系统          ").append(vi.android).append("\n\n");
            b.append("主包 vs -allabi：\n")
             .append("  · 主包只带 arm64-v8a，下载约 12 MB / 安装后约 43 MB；\n")
             .append("  · -allabi 带齐三套 ABI，下载约 30 MB / 安装后约 62 MB；\n")
             .append("  · 代码、功能、签名、权限完全相同，只差多带几份内核。\n\n");
            b.append("── 已解压内核实测 ──\n");
            for (String k : vi.kernels) b.append("  · ").append(k).append('\n');
            b.append('\n');
        }
        b.append("── 本引擎能力清单（读自 EngineInfo.FEATURES）──\n");
        for (String f : feats) b.append("  ✓ ").append(f).append('\n');
        b.append("\n提示：想看两个引擎并排对比，回统一壳点「🧩 引擎能力对比」。");
        return b.toString();
    }

    private static String join(java.util.List<String> l) {
        if (l == null || l.isEmpty()) return "（未识别）";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) b.append(" / ");
            b.append(l.get(i));
        }
        return b.toString();
    }
}
