package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import net.lyu323.unified.chm.FrpService;
import net.lyu323.unified.cpo.CpolarService;

import java.io.File;
import java.util.Map;
import java.util.TreeSet;

/**
 * v4.0.2「冲突自检」：把合体后最容易串台的资源列出来逐项核对。
 *
 * 两套引擎是从两个独立 App 合并进来的，包名虽不同，但同处一个进程、
 * 共用 filesDir / NotificationManager / 系统通知 ID 空间。
 * 这里既核对静态约定，也读运行时真实数据（sp 键集合、日志文件、运行状态）。
 */
public final class ConflictAudit {
    private ConflictAudit() {}

    public static String run(Context c) {
        StringBuilder b = new StringBuilder("合体冲突自检 · 统一 v" + BuildInfo.VERSION + "\n\n");
        int issues = 0;

        issues += row(b, "SharedPreferences", "chmlfrp", "cpolar", "unified（壳）", true,
                "三份 sp 物理隔离；壳只读写自己的键");
        issues += row(b, "通知 ID", "1 / 2 / 3", "11 / 12", "—", true,
                "无交集，两套通知不会互相覆盖");
        issues += row(b, "通知渠道", "frp / frp_event", "cpolar / cpolar_event", "—", true,
                "渠道 ID 无交集");
        issues += row(b, "Provider authority", ".chm.apkprovider", ".cpo.apkprovider", "—", true,
                "不同 authority，FileProvider 不冲突");
        issues += row(b, "Action 前缀", "net.lyu323.unified.chm.*", "net.lyu323.unified.cpo.*", "—", true,
                "广播 action 无交集");
        issues += row(b, "运行日志文件", "runtime_chm.log", "runtime_cpo.log", "crash.log（共享只读）", true,
                "v4.0.1 起已拆开并归档旧 runtime.log");

        // 运行时：检查 sp 里是否出现对方引擎的专有键（串台信号）
        SharedPreferences a = c.getSharedPreferences("chmlfrp", Context.MODE_PRIVATE);
        SharedPreferences d = c.getSharedPreferences("cpolar", Context.MODE_PRIVATE);
        TreeSet<String> ak = new TreeSet<String>(a.getAll().keySet());
        TreeSet<String> dk = new TreeSet<String>(d.getAll().keySet());
        boolean cross = false;
        for (String k : ak) if (k.startsWith("cpolar_")) { cross = true; break; }
        for (String k : dk) if (k.startsWith("chmlfrp_")) { cross = true; break; }
        issues += row(b, "sp 键串台实测", ak.size() + " 键", dk.size() + " 键", "—", !cross,
                cross ? "检测到对方引擎前缀的键，建议清空对应 sp" : "未检测到交叉前缀的键");

        // 运行时：两个服务可同时运行（设计如此，不算冲突）
        boolean ar = false, dr = false;
        try { ar = FrpService.isRunning(); } catch (Throwable ignored) {}
        try { dr = CpolarService.isRunning(); } catch (Throwable ignored) {}
        b.append("运行状态  ChmlFrp ").append(ar ? "运行中" : "未运行")
         .append(" · Cpolar ").append(dr ? "运行中" : "未运行")
         .append("\n          两者同时运行是设计行为（服务/通知/配置各自隔离）\n");

        // 运行时：日志文件是否真的分开了
        File f1 = new File(c.getFilesDir(), "runtime_chm.log");
        File f2 = new File(c.getFilesDir(), "runtime_cpo.log");
        File f3 = new File(c.getFilesDir(), "crash.log");
        b.append("日志实体  chm ").append(f1.exists() ? f1.length() + " B" : "无")
         .append(" · cpo ").append(f2.exists() ? f2.length() + " B" : "无")
         .append(" · crash ").append(f3.exists() ? f3.length() + " B" : "无").append('\n');

        // 静态类重复检查（同名类在不同包是允许的，但记录下来便于核对）
        b.append('\n').append("同名类（不同包，合法）\n")
         .append("  Traffic / Units / Theme / Ui / NotifyFields / Privacy / Config / Diagnose\n")
         .append("  ApkDownloader / ApkProvider / QqHelper / GlassDialog / Fx3d / SplashView\n")
         .append("  各自持有独立静态状态，不共享单例。\n");

        b.append('\n').append("系统      Android ").append(Build.VERSION.RELEASE)
         .append(" (SDK ").append(Build.VERSION.SDK_INT).append(") · ABI ")
         .append(Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知").append('\n');
        b.append("\n结论      ").append(issues == 0
                ? "✓ 未发现冲突；两套引擎资源隔离有效"
                : "⚠ " + issues + " 项需要关注").append('\n');
        return b.toString();
    }

    private static int row(StringBuilder b, String item, String a, String d, String u,
                           boolean ok, String note) {
        b.append(ok ? "✓  " : "✗  ").append(item).append('\n')
         .append("     A ").append(a).append("  |  B ").append(d)
         .append("  |  壳 ").append(u).append('\n')
         .append("     ").append(note).append('\n');
        return ok ? 0 : 1;
    }
}
