package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileOutputStream;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * 【新手导读 ⑩】「🚀 一键部署」的配置与示例站点。
 *
 * 这个类只干三件小事，但把「一键」体验串起来了：
 * <ol>
 *   <li>用 SharedPreferences 记住端口 / 站点目录 / 局域网开关 / API 开关 / token</li>
 *   <li>{@link #ensureDemoSite(Context)} 在 App 私有目录生成一个能直接看的示例网站</li>
 *   <li>{@link #tunnelSnippets(int)} 生成 ChmlFrp / Cpolar 的隧道配置片段，
 *       用户复制过去就能把这个本地端口发出去 —— 这就是「一键部署网站」的最后一步</li>
 * </ol>
 *
 * 为什么示例站点放在 {@code getDir("www")}（App 私有目录）？
 * 因为 Android 10+ 分区存储下，直接读 /sdcard 任意目录需要 MANAGE_EXTERNAL_STORAGE，
 * 本 App 不申请这个敏感权限。私有目录零权限即可读写，最稳。
 * 用户想用自己的目录，在设置页填绝对路径即可（需该路径对本 App 可读）。
 */
public final class DeployStore {

    private static final String SP = "deploy_v408";
    private DeployStore() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(SP, Context.MODE_PRIVATE);
    }

    public static int port(Context c) { return sp(c).getInt("port", MiniWebServer.DEFAULT_PORT); }
    public static void setPort(Context c, int p) {
        if (p >= 1024 && p <= 65535) sp(c).edit().putInt("port", p).apply();
    }

    public static String rootPath(Context c) {
        return sp(c).getString("root", siteDir(c).getAbsolutePath());
    }
    public static void setRootPath(Context c, String p) {
        sp(c).edit().putString("root", p == null ? "" : p.trim()).apply();
    }
    public static File root(Context c) {
        String p = rootPath(c);
        File f = p.length() > 0 ? new File(p) : siteDir(c);
        if (!f.exists() || !f.isDirectory()) return siteDir(c);
        return f;
    }

    public static boolean lan(Context c) { return sp(c).getBoolean("lan", false); }
    public static void setLan(Context c, boolean b) { sp(c).edit().putBoolean("lan", b).apply(); }

    public static boolean apiEnabled(Context c) { return sp(c).getBoolean("api", false); }
    public static void setApiEnabled(Context c, boolean b) { sp(c).edit().putBoolean("api", b).apply(); }

    /** 一次性随机 token：开启 /api/run 时生成并展示给用户，不落到日志里。 */
    public static String token(Context c) {
        String t = sp(c).getString("token", "");
        if (t.length() == 0) {
            byte[] b = new byte[9];
            new SecureRandom().nextBytes(b);
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format(Locale.US, "%02x", x & 0xFF));
            t = sb.toString();
            sp(c).edit().putString("token", t).apply();
        }
        return t;
    }
    public static void renewToken(Context c) {
        sp(c).edit().remove("token").apply();
        token(c);
    }

    public static File siteDir(Context c) { return c.getDir("www", Context.MODE_PRIVATE); }

    /** 生成示例站点（index.html + style.css + api.sh）。已存在则不覆盖用户改动。 */
    public static File ensureDemoSite(Context c) {
        File d = siteDir(c);
        writeIfAbsent(new File(d, "index.html"), demoIndex());
        writeIfAbsent(new File(d, "style.css"), demoCss());
        writeIfAbsent(new File(d, "api.sh"), demoApiSh());
        return d;
    }

    /** 一键恢复示例站点（用户显式点「重置示例站点」时才覆盖）。 */
    public static void resetDemoSite(Context c) {
        File d = siteDir(c);
        write(new File(d, "index.html"), demoIndex());
        write(new File(d, "style.css"), demoCss());
        write(new File(d, "api.sh"), demoApiSh());
    }

    /** 复制/导入到两个控制台用的隧道配置片段。 */
    public static String tunnelSnippets(int port) {
        return "── ChmlFrp · frpc.ini / TOML 片段 ──\n"
             + "[web]\n"
             + "type = http\n"
             + "local_ip = 127.0.0.1\n"
             + "local_port = " + port + "\n"
             + "custom_domain = 你的域名（或用官方分配的三级域名）\n\n"
             + "── Cpolar · cpolar.yml 片段 ──\n"
             + "tunnels:\n"
             + "  web:\n"
             + "    proto: http\n"
             + "    addr: " + port + "\n"
             + "    hostname: 你的子域名（或留空自动分配）\n\n"
             + "步骤：① 本页点「启动站点」 → ② 进对应控制台把上面的本地端口 "
             + port + " 填进隧道 → ③ 启动隧道 → ④ 控制台里复制公网地址，网站就上线了。\n\n"
             + "⚠️ 访问协议：免费三级域名只有 HTTP，请用 http:// 打开，不要用 https://。\n"
             + "   用 https:// 会报 ERR_SSL_UNRECOGNIZED_NAME_ALERT（错误码 -159），\n"
             + "   那是证书名不匹配，不是隧道挂了；把 https 改成 http 即可。\n"
             + "   浏览器/云端加速若开了「安全升级 HTTPS」，也先关掉。\n\n"
             + "本 App 只负责本地端口与配置片段，不提供任何公网服务器、域名或证书。";
    }

    /** 部署页顶部的状态卡文字。 */
    public static String summary(Context c) {
        MiniWebServer w = MiniWebServer.get();
        StringBuilder b = new StringBuilder();
        b.append("🚀 一键部署网站 · 状态\n\n");
        b.append("  站点目录    ").append(root(c).getAbsolutePath()).append('\n');
        b.append("  本地端口    ").append(port(c)).append('\n');
        b.append("  访问范围    ").append(lan(c) ? "局域网（0.0.0.0）" : "仅本机（127.0.0.1）").append('\n');
        b.append("  脚本 API    ").append(apiEnabled(c) ? "开启（需 token）" : "关闭").append('\n');
        b.append("  服务状态    ").append(w.isRunning() ? "● 运行中" : "○ 未运行").append('\n');
        if (w.isRunning()) {
            b.append("  本机预览    ").append(w.localUrl()).append('\n');
            if (w.lan()) b.append("  局域网      ").append(w.lanUrl()).append('\n');
        }
        b.append("\n能跑什么：静态网站 / HTML+CSS+JS 前端 / shell 脚本当轻量后端 API。\n")
         .append("跑不了：Node.js / Python / PHP / Docker / MySQL（需要额外二进制，本 App 不内置）。\n")
         .append("公网：靠 ChmlFrp / Cpolar 隧道，本 App 不提供服务器，也不承诺 7×24 保活。");
        return b.toString();
    }

    // ---------------------------------------------------------------- 示例站点内容

    private static String demoIndex() {
        return "<!doctype html>\n<html lang='zh-CN'>\n<head>\n"
             + "<meta charset='utf-8'>\n"
             + "<meta name='viewport' content='width=device-width,initial-scale=1'>\n"
             + "<title>我的手机网站 · MiniWeb</title>\n"
             + "<link rel='stylesheet' href='/style.css'>\n</head>\n<body>\n"
             + "<div class='wrap'>\n"
             + "  <div class='badge'>POWERED BY 统一隧道启动器 · MiniWeb</div>\n"
             + "  <h1>🚀 你的网站已经跑起来了</h1>\n"
             + "  <p class='sub'>这个页面由手机本地的 Java HTTP 服务器提供，零第三方依赖、零 Root。</p>\n"
             + "  <div class='grid'>\n"
             + "    <div class='card'><h3>① 改这里</h3><p>在 App 里点「✏️ 编辑 index.html」，保存后刷新本页即可，无需重启服务。</p></div>\n"
             + "    <div class='card'><h3>② 加后端</h3><p>开启脚本 API 后，<code>/api/run</code> 能把一段 sh 脚本当接口跑，返回 JSON。</p></div>\n"
             + "    <div class='card'><h3>③ 发公网</h3><p>复制「一键部署」页的隧道配置片段，填进 ChmlFrp / Cpolar 控制台并启动隧道。</p></div>\n"
             + "  </div>\n"
             + "  <div class='actions'>\n"
             + "    <a class='btn' href='/api/health'>试一下 /api/health</a>\n"
             + "    <a class='btn ghost' href='/api/info'>试一下 /api/info</a>\n"
             + "  </div>\n"
             + "  <p class='foot'>编辑 <code>index.html</code> / <code>style.css</code> / <code>api.sh</code> 即可改站。目录里没有 index.html 时会自动列出文件。</p>\n"
             + "</div>\n</body>\n</html>\n";
    }

    private static String demoCss() {
        return "*{box-sizing:border-box}body{margin:0;background:#0b1626;color:#dceaf8;"
             + "font:15px/1.75 -apple-system,system-ui,'PingFang SC',sans-serif;"
             + "background-image:radial-gradient(900px 500px at 20% -10%,#1b3a5e 0%,transparent 60%),"
             + "radial-gradient(700px 400px at 90% 10%,#123a3a 0%,transparent 55%)}"
             + ".wrap{max-width:820px;margin:0 auto;padding:52px 22px 60px}"
             + ".badge{display:inline-block;font-size:11px;letter-spacing:.13em;color:#7fd4ff;"
             + "border:1px solid #2b5480;border-radius:99px;padding:5px 13px;background:#10233a}"
             + "h1{font-size:29px;line-height:1.35;margin:20px 0 10px;color:#fff}"
             + ".sub{color:#93aac4;margin:0 0 30px}"
             + ".grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(215px,1fr));gap:14px}"
             + ".card{background:#132942;border:1px solid #24405e;border-radius:15px;padding:18px}"
             + ".card h3{margin:0 0 8px;font-size:15px;color:#68c8ff}"
             + ".card p{margin:0;color:#a9bed4;font-size:13px}"
             + ".actions{margin-top:26px;display:flex;gap:10px;flex-wrap:wrap}"
             + ".btn{display:inline-block;text-decoration:none;padding:10px 17px;border-radius:10px;"
             + "background:#28b8a0;color:#06231e;font-weight:600;font-size:13px}"
             + ".btn.ghost{background:transparent;color:#8fd3ff;border:1px solid #2b5480}"
             + "code{background:#0d2035;border:1px solid #23405c;border-radius:5px;padding:1px 5px;font-size:12px;color:#9fe0ff}"
             + ".foot{margin-top:30px;font-size:12px;color:#6e859e}\n";
    }

    private static String demoApiSh() {
        return "#!/system/bin/sh\n"
             + "# 示例「后端脚本」：/api/run 会把它的 stdout 包成 JSON 返回。\n"
             + "# 你可以把它改成任何只读的系统查询，也可以输出自己拼的 JSON。\n"
             + "printf '{\"ok\":true,\"from\":\"api.sh\",\"time\":\"%s\",\"abi\":\"%s\"}\\n' \\\n"
             + "  \"$(date '+%Y-%m-%d %H:%M:%S')\" \"$(getprop ro.product.cpu.abi 2>/dev/null)\"\n";
    }

    private static void writeIfAbsent(File f, String s) {
        if (f.exists() && f.length() > 0) return;
        write(f, s);
    }
    private static void write(File f, String s) {
        FileOutputStream o = null;
        try {
            o = new FileOutputStream(f);
            o.write(s.getBytes("UTF-8"));
            o.flush();
        } catch (Throwable ignored) {
        } finally {
            if (o != null) try { o.close(); } catch (Throwable ignored) {}
        }
    }
}
