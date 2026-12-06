package net.lyu323.unified;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 【v4.0.10 功能-②】站点模板库 —— 不用会写 HTML 也能一键换个能跑的页面。
 *
 * 一键部署最容易卡在「示例站点不知道怎么改」。这里给 4 套零依赖的静态页，
 * 直接写进 app_www/index.html；写之前自动把当前页备份成 index.html.bak，
 * 随时能「恢复上一版」。
 *
 * 注意：本 App 只跑静态 HTML/CSS/JS + 可选 /api/run shell 后端；
 * 模板里不引用任何外部 CDN，离线也能开。
 */
public final class SiteTemplates {
    private SiteTemplates() {}

    public static final String[] NAMES = {
        "① 简洁起始页", "② JSON 迷你后端演示", "③ 服务状态页", "④ 维护中页面",
    };
    public static final String[] DESCS = {
        "干净的欢迎页，含本机/公网地址说明与下一步指引",
        "演示 fetch('/api/run') 的调用页（需先在部署设置开启脚本 API）",
        "把端口、协议、排障入口做成一页速查，适合当落地页",
        "临时维护提示页，改完再换回来",
    };

    private static String shell(String title, String body, String script) {
        return "<!doctype html>\n<html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
             + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
             + "<title>" + title + "</title><style>"
             + ":root{color-scheme:dark}*{box-sizing:border-box}"
             + "body{margin:0;padding:32px 18px;background:#0b1422;color:#e8f2ff;"
             + "font:16px/1.7 system-ui,-apple-system,sans-serif}"
             + ".w{max-width:680px;margin:0 auto}"
             + "h1{font-size:26px;margin:0 0 8px;color:#7dd3fc}"
             + ".sub{color:#8fa9c4;font-size:14px;margin-bottom:26px}"
             + ".c{background:#14243a;border:1px solid #294a6b;border-radius:14px;"
             + "padding:18px 20px;margin:14px 0}"
             + "code{background:#0a1728;padding:2px 6px;border-radius:5px;color:#7dd3fc}"
             + "a{color:#7dd3fc}button{background:#26bfa0;color:#04121a;border:0;"
             + "border-radius:10px;padding:10px 16px;font-size:14px;cursor:pointer}"
             + "pre{background:#0a1728;padding:12px;border-radius:9px;overflow:auto;"
             + "color:#a8d8ff;font-size:13px}li{margin:6px 0}"
             + "</style></head><body><div class=\"w\">"
             + "<h1>" + title + "</h1><div class=\"sub\">由统一隧道启动器 · 站点模板生成 · 零外部依赖</div>"
             + body + (script.length() > 0 ? "<script>" + script + "</script>" : "")
             + "</div></body></html>\n";
    }

    public static String content(int i) {
        switch (i) {
            case 1: return shell("JSON 迷你后端演示",
                "<div class=\"c\"><b>这个页面演示怎么用 /api/run</b><br>"
              + "先在 App「⚙️ 部署设置」里勾选「开启 /api/run 脚本接口（需 token）」，"
              + "再点下面的按钮。没开接口会返回 404，属于正常现象。</div>"
              + "<div class=\"c\"><button onclick=\"go()\">调用一次 /api/run</button>"
              + "<pre id='o'>点上面按钮看结果…</pre></div>"
              + "<div class=\"c\">接口只在本机有效，令牌不经过公网；"
              + "脚本在 10 秒超时、只读模板约束下运行，不提权。</div>",
                "function go(){var o=document.getElementById('o');o.textContent='请求中…';"
              + "fetch('/api/run',{method:'POST',headers:{'Content-Type':'application/json'},"
              + "body:JSON.stringify({cmd:'echo hello'})}).then(function(r){return r.text()})"
              + ".then(function(t){o.textContent=t}).catch(function(e){o.textContent='失败：'+e})}");
            case 2: return shell("服务状态速查",
                "<div class=\"c\"><b>本机能开 ≠ 公网能开</b><br>"
              + "排查顺序：① 本机 <code>http://127.0.0.1:端口</code> 能打开 → "
              + "② 控制台隧道「已连接」 → ③ 用控制台给的完整地址访问。</div>"
              + "<div class=\"c\"><b>两条最常见的坑</b><ul>"
              + "<li>「页面不存在 / Powered by ChmlFrp」→ 隧道没连上，或本地端口上没服务</li>"
              + "<li><code>-159 / ERR_SSL_UNRECOGNIZED_NAME_ALERT</code> → "
              + "免费三级域名只有 HTTP，把 <code>https://</code> 改成 <code>http://</code></li>"
              + "</ul></div>"
              + "<div class=\"c\">本 App 不提供服务器、节点、域名或证书；"
              + "公网可用性由 ChmlFrp / Cpolar 官方决定。</div>", "");
            case 3: return shell("维护中",
                "<div class=\"c\" style='text-align:center;padding:34px 20px'>"
              + "<div style='font-size:40px'>🛠</div><h2 style='color:#fBBF24;margin:10px 0'>"
              + "站点正在维护</h2><div style='color:#8fa9c4'>"
              + "服务稍后恢复。隧道与本地服务仍在运行，不用重启。</div></div>"
              + "<div class=\"c\">维护完成：回 App「🌐 本地建站 → 站点模板」换回起始页即可。</div>", "");
            default: return shell("你好，这是你的站点 👋",
                "<div class=\"c\"><b>本地服务已经跑起来了</b><br>"
              + "这个页面由 App 内置的 MiniWeb 提供，纯静态、零依赖、离线可用。</div>"
              + "<div class=\"c\"><b>下一步做这三件事</b><ol>"
              + "<li>去控制台建一条隧道，本地端口填和 App 里一样的端口</li>"
              + "<li>启动隧道，确认状态变成「已连接」</li>"
              + "<li>复制控制台给的 <code>http://</code> 地址，在浏览器打开</li>"
              + "</ol></div>"
              + "<div class=\"c\">免费三级域名请用 <code>http://</code>，"
              + "用 <code>https://</code> 会报证书名不匹配（-159）。<br>"
              + "想换页面：回 App「🌐 本地建站 → 📑 站点模板」一键切换。</div>", "");
        }
    }

    public static File backupFile(Context c) {
        return new File(DeployStore.siteDir(c), "index.html.bak");
    }

    /** 写入模板；成功返回 true，同时把旧 index.html 备份成 index.html.bak。 */
    public static boolean apply(Context c, int idx) {
        if (idx < 0 || idx >= NAMES.length) return false;
        try {
            File d = DeployStore.siteDir(c);
            if (!d.exists()) d.mkdirs();
            File index = new File(d, "index.html");
            if (index.isFile()) {
                File bak = backupFile(c);
                byte[] old = readAll(index);
                FileOutputStream fo = new FileOutputStream(bak, false);
                fo.write(old); fo.flush(); fo.close();
            }
            FileOutputStream fo = new FileOutputStream(index, false);
            fo.write(content(idx).getBytes("UTF-8"));
            fo.flush(); fo.close();
            return true;
        } catch (Throwable t) { return false; }
    }

    public static boolean restore(Context c) {
        try {
            File bak = backupFile(c);
            if (!bak.isFile()) return false;
            FileOutputStream fo = new FileOutputStream(new File(DeployStore.siteDir(c), "index.html"), false);
            fo.write(readAll(bak)); fo.flush(); fo.close();
            return true;
        } catch (Throwable t) { return false; }
    }

    public static boolean hasBackup(Context c) { return backupFile(c).isFile(); }

    private static byte[] readAll(File f) throws Exception {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[8192]; int n;
        while ((n = in.read(b)) > 0) bos.write(b, 0, n);
        in.close();
        return bos.toByteArray();
    }
}
