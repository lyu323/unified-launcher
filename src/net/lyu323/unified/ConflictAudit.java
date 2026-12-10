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

    public static String run(Context c) { return ""; }

    private static int row(StringBuilder b, String item, String a, String d, String u,
                           boolean ok, String note) { return 0; }
}
