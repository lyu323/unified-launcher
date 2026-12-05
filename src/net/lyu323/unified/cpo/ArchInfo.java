package net.lyu323.unified.cpo;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

/**
 * 四层架构说明（对齐 ChmlFrp v2.7 的「架构说明」，按 cpolar 事实改写）。
 * 把「ROM 架构」和「全新架构」这两个容易被混为一谈的概念分开讲清楚。
 */
public final class ArchInfo {
    private ArchInfo() {}

    public static String[][] layers(Context c) {
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知";
        String[][] l = new String[4][3];

        l[0][0] = "① CPU / ABI 架构";
        l[0][1] = abi + " · " + Build.MANUFACTURER + " " + Build.MODEL;
        l[0][2] = "决定 APK 里哪个 ABI 目录的内核会被解压。本机内置的是 32 位 ARM 官方客户端，"
                + "64 位设备向下兼容 32 位；纯 64 位系统需自行导入 64 位内核。";

        l[1][0] = "② 客户端内核架构";
        l[1][1] = CpolarKernel.typeLabel();
        l[1][2] = "Cpolar 官方闭源 Go 客户端（2022 ARM）。只认 cpolar.yml（YAML）、"
                + "start-all 命令；不支持 frp 的 -u/-p、--strict-config，也不认 INI/TOML。"
                + "可在设置页导入自定义内核替换。";

        l[2][0] = "③ ROM 架构（与 CPU 无关）";
        l[2][1] = RomInfo.detect(c).name + " · Android " + Build.VERSION.RELEASE;
        l[2][2] = "决定前台服务 / 后台能不能活。OriginOS、MIUI、ColorOS 等除电池白名单外，"
                + "还要开自启动与关联启动、多任务卡片下拉锁定；入口在「一键获取权限」里按品牌直达。"
                + "这一层和 ① 的 arm64/armv7 完全不是一回事。";

        l[3][0] = "④ 全新架构（本启动器）";
        l[3][1] = "免 Root · 前台服务 · 本机 YAML · 4040 API";
        l[3][2] = "与旧方案（Root / Termux 手动跑 cpolar）不同：二进制放 nativeLibraryDir 由系统解压，"
                + "用前台服务托管；配置、令牌、日志、隧道缓存全在本机；地址从 stdout 与 4040 双通道取；"
                + "更新走 GitHub Release。App 不提供 / 不托管任何服务器。";

        return l;
    }

    public static String text(Context c) {
        StringBuilder b = new StringBuilder("四层架构说明 · 本机实时读取\n\n");
        for (String[] x : layers(c)) {
            b.append(x[0]).append('\n').append(x[1]).append('\n').append(x[2]).append("\n\n");
        }
        b.append("设备基础信息（不含 IMEI / MAC / 位置 / 通讯录 / 账号 / 应用列表）：\n");
        for (String[] pair : DeviceInfo.collect(c).pairs())
            b.append("  ").append(pair[0]).append("  ").append(pair[1]).append('\n');
        return b.toString();
    }

    /** 适配度评分（对齐 ChmlFrp 的 100 分 7 项，按本机事实计算）。 */
    public static final class Score {
        public int value;
        public String[] tips;
    }

    public static Score score(Context c) {
        Score s = new Score();
        int v = 100;
        java.util.List<String> tips = new java.util.ArrayList<String>();
        SharedPreferences p = c.getSharedPreferences("cpolar", Context.MODE_PRIVATE);

        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "";
        if (abi.startsWith("arm64")) tips.add("✓ arm64：可运行内置 32 位 ARM 客户端（向下兼容）");
        else if (abi.startsWith("armeabi")) { v -= 4; tips.add("✓ 32 位 ARM：与内置内核完全一致"); }
        else if (abi.contains("x86")) { v -= 22; tips.add("⚠ x86 设备：内置 ARM 内核跑不了，请导入 x86 版内核"); }
        else { v -= 10; tips.add("⚠ 未知 ABI：" + abi + "，建议导入匹配内核"); }

        if (!CpolarService.binary(c).exists()) { v -= 30; tips.add("✗ 客户端二进制缺失：请导入自定义内核"); }
        else tips.add("✓ 内核已就位：" + CpolarService.binaryInfo(c));

        if (Session.token(c).length() == 0) { v -= 12; tips.add("⚠ 未粘贴 authtoken：去官方面板复制"); }
        else tips.add("✓ 已保持登录（本机令牌）");

        if (!Perm.isBatteryOk(c)) { v -= 8; tips.add("⚠ 电池优化未加白名单：长时间挂隧道可能被系统回收"); }
        else tips.add("✓ 电池优化已加白名单");

        if (!Perm.isNotifyOk(c)) { v -= 6; tips.add("⚠ 通知权限未授予：前台服务通知可能不显示"); }
        else tips.add("✓ 通知权限已授予");

        if (p.getBoolean("glassAnim", true) && Build.VERSION.SDK_INT < 29)
            tips.add("💡 低端机建议关掉「液态玻璃动态光斑」，滚动更顺、更省电");
        else tips.add("✓ 玻璃动效按设备档位设置");

        tips.add("💡 国产 ROM 还需在 i管家/手机管家 里开自启动 + 关联启动并锁定多任务卡片");
        s.value = Math.max(0, Math.min(100, v));
        s.tips = tips.toArray(new String[0]);
        return s;
    }
}
