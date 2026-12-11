package net.lyu323.unified.cpo;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;

/**
 * 第二十四步：按 cpolar 官方「设置与安装 / 我能做什么 / 探索 cpolar」整理 CPO 侧真实信息。
 * 只提供官方公开地址与本机真实数据，不伪造节点列表、账号资料或在线状态接口。
 */
public final class CpolarOfficial {
    private CpolarOfficial() {}

    // 官方公开地址（控制台内各页以页面导航为准，不臆造子路径）
    public static final String SITE = "https://www.cpolar.com/";
    public static final String DASH = "https://dashboard.cpolar.com/";
    public static final String GET_STARTED = "https://dashboard.cpolar.com/get-started";
    public static final String DOCS = "https://www.cpolar.com/docs";
    // 官方写 localhost:4040 / 9200；Android 上用 127.0.0.1，避免 ::1 解析失败
    public static final String INSPECT_4040 = "http://127.0.0.1:4040/";
    public static final String WEB_9200 = "http://127.0.0.1:9200/";

    /** 官方四步，Android 适配版：App 内置内核，不要求用户执行 ./cpolar 命令。 */
    public static final String[] STEPS = {
        "① 打开控制台「设置与安装 / 验证」页，复制你的 authtoken",
        "② 回到 App 粘贴 authtoken，自动写入本机 cpolar.yml（缩进敏感，不能用 TAB）",
        "③ 需要更多功能：在控制台完成实名认证 / 升级套餐",
        "④ 在隧道页点「启动」；App 已内置 cpolar 内核，无需在手机执行 ./cpolar http 80",
    };

    /** 官方「我能做什么…」；标注免费/付费，且明确这是官方能力说明，不是本 App 已实现项。 */
    public static final String[][] CAPS = {
        {"公开一个本地 Web 网站", "把 127.0.0.1:8080 暴露成公网 https 地址", "免费"},
        {"重新启动后不会更改的 URL", "固定二级子域名 / 固定 TCP 地址", "付费"},
        {"发送 website 或 app 预览", "把开发中的页面临时发给别人看", "免费"},
        {"SSH 到 Raspberry Pi 等设备", "tcp 隧道转发 22 端口", "免费"},
        {"设置配置文件", "cpolar.yml 里定义多条 tunnels", "免费"},
        {"在移动设备上测试", "手机直接访问公网地址验证", "免费"},
        {"构建 webhook 集成", "接收第三方回调到本地服务", "免费"},
        {"构建与测试聊天机器人", "给机器人一个可回调的公网入口", "免费"},
        {"从我的机器运行现场演示", "演示时不必先部署到服务器", "免费"},
        {"远程访问许多设备", "多条隧道 + 团队管理", "部分付费"},
    };

    public static final String NOTE = "以下为 cpolar 官方能力说明，不代表本 App 已逐项实现；"
            + "在线隧道最终以官网后台「状态 → 在线隧道列表」为准，免费随机域名 24 小时会变化。";

    /** authtoken 只露首尾，避免整串令牌铺在卡片上。 */
    public static String mask(String t) {
        if (t == null || t.length() == 0) return "";
        t = t.trim();
        if (t.length() <= 10) return t.substring(0, 2) + "…";
        return t.substring(0, 6) + "…" + t.substring(t.length() - 4);
    }

    /** 行级写 authtoken：保留原有结构、替换已有行、缺行则顶层追加；顺手把 TAB 换成空格。 */
    public static String applyAuthtoken(String yml, String token) {
        String t = token == null ? "" : token.trim();
        String src = (yml == null ? "" : yml).replace("\r\n", "\n").replace('\t', ' ');
        if (src.trim().length() == 0) return CpolarConfig.demo(t);
        String[] lines = src.split("\n", -1);
        StringBuilder b = new StringBuilder();
        boolean hit = false;
        for (String ln : lines) {
            if (ln.matches("^\\s*authtoken\\s*:.*$")) {
                b.append("authtoken: ").append(t); hit = true;
            } else {
                b.append(ln);
            }
            b.append('\n');
        }
        if (!hit) b.insert(0, "authtoken: " + t + "\n");
        return b.toString();
    }

    public static String ymlText(Context c) {
        try { return CpolarConfig.read(c); } catch (Throwable t) { return ""; }
    }

    /** 本机 cpolar.yml 真实内容：条数 + 前两条协议/端口/地区 + 校验结果。 */
    public static String ymlLine(Context c) {
        String y = ymlText(c);
        if (y.trim().length() == 0) return "本机配置  未生成 cpolar.yml（保存 authtoken 后自动生成）";
        List<CpolarTunnel> l;
        try { l = CpolarConfig.parse(y); } catch (Throwable t) { return "本机配置  解析失败"; }
        StringBuilder b = new StringBuilder("本机配置  ").append(l.size()).append(" 条隧道");
        for (int i = 0; i < l.size() && i < 2; i++) {
            CpolarTunnel t = l.get(i);
            b.append(" · ").append(t.name).append(' ').append(t.proto)
             .append(':').append(t.addr).append('(').append(t.region).append(')');
        }
        if (l.size() > 2) b.append(" …");
        String e = CpolarConfig.validate(y);
        if (e.length() > 0) b.append(" · 校验：").append(e);
        return b.toString();
    }

    /** 本机 4040 真实在线项；隧道没启动就如实说接口不可用，不编 0 条假列表。 */
    public static String localLine(Context c) {
        String json;
        try { json = CpolarApi.fetchLocal(c); } catch (Throwable t) { json = ""; }
        if (json == null || json.length() == 0)
            return "本地 4040  隧道未启动 · 127.0.0.1:4040 接口不可用";
        List<CpolarUrls.U> l = CpolarUrls.parseApi(json);
        StringBuilder b = new StringBuilder("本地 4040  ").append(l.size())
                .append(" 条在线（本机接口，非服务端统计）");
        for (int i = 0; i < l.size() && i < 2; i++) {
            CpolarUrls.U u = l.get(i);
            b.append(" · ").append(u.proto).append(' ').append(u.url);
        }
        return b.toString();
    }

    /**
     * 裸 Socket 手写 HTTP/1.1：targetSdk 35 默认禁明文 HTTP，
     * HttpURLConnection 访问本机 4040 会被系统直接拒绝（ERR:Cleartext HTTP traffic not permitted）。
     */
    public static String httpGet(String url) {
        Socket s = null;
        try {
            java.net.URI u = new java.net.URI(url);
            String host = u.getHost();
            int port = u.getPort() > 0 ? u.getPort() : 80;
            String path = u.getRawPath();
            if (path == null || path.length() == 0) path = "/";
            s = new Socket();
            s.connect(new InetSocketAddress(host, port), 1200);
            s.setSoTimeout(1500);
            OutputStream os = s.getOutputStream();
            os.write(("GET " + path + " HTTP/1.1\r\nHost: " + host + ":" + port
                    + "\r\nAccept: application/json\r\nConnection: close\r\n\r\n")
                    .getBytes("UTF-8"));
            os.flush();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            InputStream is = s.getInputStream();
            byte[] buf = new byte[4096];
            int n, total = 0;
            while ((n = is.read(buf)) > 0) {
                bos.write(buf, 0, n); total += n;
                if (total > 131072) break;
            }
            String raw = new String(bos.toByteArray(), "UTF-8");
            int k = raw.indexOf("\r\n\r\n");
            if (k < 0) return "";
            String head = raw.substring(0, k);
            if (!head.contains(" 200") && !head.contains(" 204")) return "";
            String body = raw.substring(k + 4);
            if (head.toLowerCase().contains("transfer-encoding: chunked")) body = dechunk(body);
            return body;
        } catch (Throwable ignored) {
            return "";
        } finally {
            if (s != null) try { s.close(); } catch (Throwable ignored) {}
        }
    }

    private static String dechunk(String s) {
        StringBuilder b = new StringBuilder();
        String[] lines = s.split("\r\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i];
            if (ln.length() == 0) continue;
            int semi = ln.indexOf(';');
            String size = (semi > 0 ? ln.substring(0, semi) : ln).trim();
            try {
                int sz = Integer.parseInt(size, 16);
                if (sz <= 0) break;
                if (i + 1 < lines.length) { b.append(lines[i + 1]); i++; }
            } catch (Exception e) {
                b.append(ln);
            }
        }
        return b.toString();
    }
}
