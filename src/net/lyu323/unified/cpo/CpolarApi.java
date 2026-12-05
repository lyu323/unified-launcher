package net.lyu323.unified.cpo;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * 节点连通测试 + 延迟评级 + 面板状态（对齐 ChmlFrp 的「测试节点连通 / 刷新面板状态」）。
 *
 * 不向任何第三方端点发送令牌：连通测试是纯 TCP connect，面板状态只读本机
 * 127.0.0.1:4040/api/tunnels（cpolar 客户端自带接口）。
 */
public final class CpolarApi {
    private CpolarApi() {}
    /** 子线程检测结果缓存，主线程只读，不做任何网络 IO。 */
    private static volatile String sTestCache = "";

    public static final String[] TEST_TARGETS = {
        "dashboard.cpolar.com:443",
        "cpolar.cn:443",
        "127.0.0.1:4040",
    };

    public static String grade(long ms) {
        if (ms < 200) return "优（" + ms + " ms，游戏联机也够）";
        if (ms < 500) return "良（" + ms + " ms）";
        if (ms < 1500) return "一般（" + ms + " ms）";
        return "偏差（" + ms + " ms，建议换近一点的节点 / 检查网络）";
    }

    /** 纯 TCP 连通测试，返回「可达 · N ms · 评级」或失败原因。 */
    public static String test(String hostPort) {
        // v4.0.1：主线程绝不做 TCP connect（NetworkOnMainThreadException）。
        // 真检测由 Extras.netTest() 放到子线程做，结果写进静态缓存。
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            return sTestCache.length() > 0
                    ? sTestCache + "（上次后台检测）"
                    : "⏳ 未检测 · 点「节点连通测试」在后台测";
        }
        String host = hostPort;
        int port = 443;
        int k = hostPort.lastIndexOf(':');
        if (k > 0) {
            host = hostPort.substring(0, k);
            try { port = Integer.parseInt(hostPort.substring(k + 1)); }
            catch (Exception ignored) { port = 443; }
        }
        Socket s = null;
        long t0 = System.currentTimeMillis();
        try {
            s = new Socket();
            s.connect(new InetSocketAddress(host, port), 3000);
            long ms = System.currentTimeMillis() - t0;
            String ok = "可达 · " + ms + " ms · " + grade(ms);
            sTestCache = hostPort + "  " + ok;
            return ok;
        } catch (Exception e) {
            String bad = "不可达 · " + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : "：" + e.getMessage());
            sTestCache = hostPort + "  " + bad;
            return bad;
        } finally {
            if (s != null) try { s.close(); } catch (Exception ignored) {}
        }
    }

    /** 读本机 4040 API；隧道没启动时返回空串，不判为错误。
     *  v4.0.1：主线程只读缓存，绝不发网络请求（原 Cpolar 控制台的
     *  一键自检 / 面板状态 / 预检 / 登录校验点一下就崩，根因都在这里）。 */
    public static String fetchLocal(Context c) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            return cached(c, "panelRawCache");
        }
        String result = "";
        HttpURLConnection conn = null;
        try {
            URL u = new URL(CpolarUrls.API_4040);
            conn = (HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(1200);
            conn.setReadTimeout(1200);
            conn.setRequestMethod("GET");
            if (conn.getResponseCode() != 200) {
                // v4.0.1：不要直接 return，否则「面板 Raw 缓存」不会刷新成空，
                // 隧道已停时主线程还会拿上一次的旧 JSON 当在线。
                result = "";
            } else {
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n, total = 0;
            while ((n = is.read(b)) > 0) {
                bos.write(b, 0, n);
                total += n;
                if (total > 65536) break;
            }
            is.close();
            result = new String(bos.toByteArray(), "UTF-8");
            }
        } catch (Exception e) { result = ""; }
        finally { if (conn != null) conn.disconnect(); }
        try {
            c.getSharedPreferences("cpolar", 0).edit()
                    .putString("panelRawCache", result).commit();
        } catch (Throwable ignored) {}
        return result;
    }

    private static String cached(Context c, String key) {
        try { return c.getSharedPreferences("cpolar", 0).getString(key, ""); }
        catch (Throwable t) { return ""; }
    }


    public static List<String> tunnelNames(Context c) {
        List<String> out = new ArrayList<String>();
        String json = fetchLocal(c);
        if (json.length() == 0) return out;
        for (CpolarUrls.U u : CpolarUrls.parseApi(json)) {
            String n = u.name.length() > 0 ? u.name : u.url;
            if (!out.contains(n)) out.add(n);
        }
        return out;
    }

    /** 通知栏「连接数 / 面板状态」字段用；明确是本机接口口径。 */
    public static String panelSummary(Context c) {
        String json = fetchLocal(c);
        if (json.length() == 0) return "隧道未启动 · 本地接口不可用";
        List<CpolarUrls.U> l = CpolarUrls.parseApi(json);
        return l.size() + " 条在线 · 本机 4040（非服务端统计）";
    }

    public static String allTests() {
        StringBuilder b = new StringBuilder();
        for (String t : TEST_TARGETS) {
            b.append(t).append("  →  ").append(test(t)).append('\n');
        }
        b.append("\n说明：纯 TCP 连通性测试，不代表隧道一定能建立；"
                + "隧道实际状态以 App 内公网地址与日志为准。");
        return b.toString();
    }
}
