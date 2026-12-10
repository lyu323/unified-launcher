package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;

import java.io.File;
import java.io.FileInputStream;

/**
 * v4.0.1：启动隧道前的安全体检。
 *
 * 之前点「启动」直接拉前台服务，遇到内核缺失 / ABI 不匹配 / 系统限制时
 * 就是一次闪退。现在先在本机把能查的都查一遍，把结论摆给用户；
 * 不通过也允许「仍然尝试」，不强行拦。
 */
public final class EnginePrecheck {
    private EnginePrecheck() {}

    public static final class Result {
        public boolean ok;
        public int warn;
        public String text;
        public String[] hints;
    }

    public static Result run(Context c, boolean chm) {
        Result r = new Result();
        StringBuilder b = new StringBuilder();
        java.util.List<String> hints = new java.util.ArrayList<String>();
        int bad = 0, warn = 0;
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知";
        String libDir = c.getApplicationInfo().nativeLibraryDir;

        b.append(chm ? "ChmlFrp 引擎 · 启动预检\n\n" : "Cpolar 引擎 · 启动预检\n\n");
        b.append("设备 ABI   ").append(abi).append('\n');
        b.append("原生库目录 ").append(libDir).append('\n');

        // ① 内核文件
        String so = chm ? "libfrpc.so" : "libcpolar.so";
        File f = new File(libDir, so);
        boolean exists = f.exists() && f.length() > 100000;
        b.append("内核文件   ").append(so).append(exists ? " ✓ 已解压" : " ✗ 缺失").append('\n');
        if (!exists) {
            bad++;
            hints.add("内核缺失：请重装 APK，或在对应控制台「导入自定义内核」");
        } else {
            // 读 ELF 头，判断 32/64 位与架构
            try {
                FileInputStream is = new FileInputStream(f);
                byte[] h = new byte[20];
                int n = is.read(h); is.close();
                if (n >= 6 && h[0] == 0x7f && h[1] == 'E' && h[2] == 'L' && h[3] == 'F') {
                    int cls = h[4] & 0xff;                 // 1=ELF32 2=ELF64
                    int machine = (h[18] & 0xff) | ((h[19] & 0xff) << 8);
                    String arch = machine == 0x28 ? "ARM" : machine == 0xb7 ? "AArch64"
                            : machine == 0x3e ? "x86_64" : machine == 0x03 ? "x86" : "0x" + Integer.toHexString(machine);
                    b.append("内核类型   ").append(cls == 2 ? "ELF64" : "ELF32")
                     .append(" · ").append(arch).append('\n');
                    if (cls == 1 && abi.startsWith("arm64") && !chm) {
                        warn++;
                        hints.add("cpolar 是 32 位 ARM 程序：纯 64 位 ROM 可能无法执行，"
                                + "请在 Cpolar 控制台导入 64 位自定义内核");
                    }
                    if (abi.contains("x86") && arch.equals("ARM")) {
                        warn++;
                        hints.add("x86 设备上运行 ARM 内核需要系统翻译层，成功率不高");
                    }
                } else {
                    warn++; hints.add("内核文件不是标准 ELF，可能已损坏");
                }
            } catch (Exception e) {
                warn++; hints.add("读取内核头失败：" + e.getMessage());
            }
        }

        // ② 令牌 / 配置
        SharedPreferences p = c.getSharedPreferences(chm ? "chmlfrp" : "cpolar", Context.MODE_PRIVATE);
        String token = chm ? p.getString("userToken", "") : p.getString("token", "");
        if (token == null || token.trim().length() == 0) {
            warn++;
            hints.add(chm ? "还没登录：进 ChmlFrp 控制台做 OAuth / 粘贴 Token"
                          : "还没填 authtoken：进 Cpolar 控制台粘贴");
            b.append("登录态     ○ 未登录\n");
        } else {
            b.append("登录态     ✓ 已保存（不输出内容）\n");
        }

        // ③ 通知权限
        boolean notifyOk = Build.VERSION.SDK_INT < 33
                || c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                   == android.content.pm.PackageManager.PERMISSION_GRANTED;
        b.append("通知权限   ").append(notifyOk ? "✓ 已授予" : "⚠ 未授予").append('\n');
        if (!notifyOk) { warn++; hints.add("通知权限未开：前台服务通知可能不显示，建议先授权"); }

        // ④ 电池白名单
        boolean battOk = true;
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
                battOk = pm.isIgnoringBatteryOptimizations(c.getPackageName());
            } catch (Exception e) { battOk = false; }
        }
        b.append("电池优化   ").append(battOk ? "✓ 已加白名单" : "⚠ 未加白名单").append('\n');
        if (!battOk) { warn++; hints.add("电池优化未加白名单：长时间挂隧道可能被系统回收"); }

        // ⑤ Android 12+ 后台启动前台服务限制
        if (Build.VERSION.SDK_INT >= 31) {
            b.append("系统限制   Android ").append(Build.VERSION.SDK_INT)
             .append(" · 前台服务需从前台发起（本壳按钮满足）\n");
        }

        r.ok = bad == 0;
        r.warn = warn;
        b.append('\n').append(r.ok
                ? "✓ 内核与权限检查通过，可以启动。"
                : "⚠ 有 " + bad + " 项阻断，建议先处理再启动。");
        if (warn > 0) b.append(" 另有 ").append(warn).append(" 项提醒。");
        for (String h : hints) b.append("\n  · ").append(h);
        b.append("\n\n注：预检全在本机完成，不联网、不上传令牌；"
                + "「通过」只代表本机条件满足，不代表服务端一定接受连接。");
        r.text = b.toString();
        r.hints = hints.toArray(new String[0]);
        return r;
    }
}
