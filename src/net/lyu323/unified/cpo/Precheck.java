package net.lyu323.unified.cpo;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import java.io.File;
import java.util.List;

/** 启动预检：把 ChmlFrp 版那个「点一次全看明白」的能力搬过来，按 cpolar 事实改写。 */
public final class Precheck {
    private Precheck() {}

    public static final class Result {
        public boolean ok;
        public String text;
    }

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("cpolar", Context.MODE_PRIVATE);
    }

    public static Result run(Context c) {
        Result r = new Result();
        StringBuilder b = new StringBuilder();
        int bad = 0;

        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知";
        b.append("预检 · 统一 v" + net.lyu323.unified.BuildInfo.VERSION
                + " · Cpolar 引擎\n\n");
        b.append("① CPU / ABI     ").append(abi).append('\n');
        b.append("② 内核          ").append(CpolarService.binaryInfo(c)).append('\n');
        b.append("   类型         ").append(CpolarKernel.typeLabel()).append('\n');
        b.append("   启动参数     ").append(CpolarKernel.commandLabel()).append('\n');
        b.append("③ 配置格式      ").append(CpolarKernel.formatHint()).append('\n');

        String yml = CpolarConfig.read(c);
        String err = CpolarConfig.validate(yml);
        if (err.length() > 0) {
            String token = Session.token(c);
            List<CpolarTunnel> list = CpolarConfig.deserialize(p(c).getString("tunnels", ""));
            if (token.length() > 0 && !list.isEmpty()) {
                b.append("   配置         本机已保存 Token 与 ").append(list.size())
                 .append(" 条隧道，启动时会自动生成 cpolar.yml\n");
            } else {
                bad++;
                b.append("   配置         ✗ ").append(err).append("（请先填 Token 并添加隧道）\n");
            }
        } else {
            b.append("   配置         ✓ 有效 · ").append(CpolarConfig.count(yml)).append(" 条隧道\n");
        }

        String token = Session.token(c);
        b.append("④ 登录态        ").append(token.length() > 0
                ? "✓ " + Session.statusText(c) : "✗ 未粘贴 authtoken").append('\n');
        if (token.length() == 0) bad++;

        File bin = CpolarService.binary(c);
        b.append("⑤ 内核可执行    ").append(bin.exists() ? "✓ " + bin.getName() : "✗ 缺失").append('\n');
        if (!bin.exists()) bad++;

        b.append("⑥ 守护          ").append(CpolarService.guardLabel(c)).append('\n');
        b.append("⑦ 本地接口      4040 ").append(CpolarApi.fetchLocal(c).length() > 0
                ? "✓ 可达（隧道已在跑）" : "— 未启动（正常）").append('\n');
        b.append("⑧ 节点连通      ").append(CpolarApi.test(TEST_HOST)).append('\n');
        b.append("⑨ 通知权限      ").append(Perm.summarySafe(c)).append('\n');

        r.ok = bad == 0;
        b.append("\n").append(r.ok
                ? "✓ 预检通过，可以点「启动隧道」。"
                : "⚠ 有 " + bad + " 项待处理，处理后再启动更稳（隧道内核本身仍可尝试启动）。");
        b.append("\n\n注：预检全在本机做，不向任何服务器发送 Token；"
                + "节点连通只是 TCP 测试，不代表服务端一定接受连接。");
        r.text = b.toString();
        return r;
    }

    private static final String TEST_HOST = "dashboard.cpolar.com:443";
}
