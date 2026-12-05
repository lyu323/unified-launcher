package net.lyu323.unified.cpo;

import android.content.Context;

/** 内核徽章与能力说明（对齐 ChmlFrp 的 Kernel 类，按 cpolar 事实改写）。 */
public final class CpolarKernel {
    private CpolarKernel() {}

    public static String typeLabel() {
        return "官方 cpolar ARM 客户端 (2022) / 可导入自定义内核";
    }

    public static String node() {
        return "cpolar 官方节点（由服务端分配）";
    }

    public static String configFormat() {
        return "YAML · cpolar.yml";
    }

    public static String commandLabel() {
        return "start-all -config=<cpolar.yml> -log=stdout [-dashboard=on]";
    }

    public static String formatHint() {
        return "YAML · 当前内核原生格式，无需转换；不支持 INI / TOML";
    }

    public static boolean configCompatible(String text) {
        if (text == null) return false;
        String s = text.trim();
        return s.contains("authtoken") || s.contains("tunnels") || s.contains("server:");
    }

    public static String capabilities(Context c) {
        StringBuilder b = new StringBuilder();
        b.append("内核     ").append(CpolarService.binaryInfo(c)).append('\n');
        b.append("类型     ").append(typeLabel()).append('\n');
        b.append("配置格式 ").append(formatHint()).append('\n');
        b.append("启动参数 ").append(commandLabel()).append('\n');
        b.append("附加能力 ").append("-u/-p 为 ChmlFrp 魔改内核特有，cpolar 内核不支持；")
         .append("--strict-config 为 frp 0.6x 特有，cpolar 内核不支持\n");
        b.append("地址来源 stdout Forwarding + 127.0.0.1:4040/api/tunnels\n");
        return b.toString();
    }
}
