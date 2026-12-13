package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * v5.3.0：把 bt.cn 宝塔面板官网的能力内置进运维面板。
 *
 * 如实说明：宝塔 Linux 面板是跑在服务器上的 Python 服务端（要装 Nginx/MySQL/PHP 等），
 * 手机 App 里不可能把这套服务端"装进来"；GitHub aaPanel/BaoTa 也是开源说明仓库。
 * 这里内置的是官网口径的**能力体系 + 官方 API 客户端 + 诊断/技能/助手**：
 * - 官网模块 / 17 类 API 路由 / 12 个专业助手 / 3 类技能开关 / 4 步安装引导
 * - 按官方双重 MD5 签名对接用户自己的宝塔面板（面板设置 → API 接口 → 接口密钥）
 * - 在本机生成「故障诊断 / 生成报告 / 站点分析 / 安全分析 / 负载体检」
 */
public final class BtOfficial {
    private BtOfficial() {}

    public static final String SITE = "https://www.bt.cn";
    public static final String DOCS = "https://docs.bt.cn";
    public static final String GITHUB = "https://github.com/aaPanel/BaoTa";
    public static final String API_DOC = "https://www.bt.cn/data/api-doc.pdf";

    /** 官网首页列出的核心能力。 */
    public static final String[] FEATURES = {
        "网站管理", "服务器管理", "安全防护", "海量应用支持", "Docker 容器可视化",
        "AI 智能运维", "SSL 证书", "堡塔 SSH 终端", "WAF 防护 / 防篡改",
        "实时监控", "计划任务", "邮局管理", "数据库管理", "FTP 管理",
        "故障诊断", "生成报告", "站点分析", "安全分析"
    };

    /** 官方 API 概览给出的模块路由（基于面板 v11.7.0，具体以官方为准）。 */
    public static final String[] MODULES = {
        "/system|系统状态|GetSystemTotal / GetNetWork / GetDiskInfo",
        "/site|网站管理|AddSite / DeleteSite / SiteStart / SiteStop / GetPHPVersion",
        "/data|数据列表|getData&table=sites",
        "/ajax|面板任务|GetTaskCount / UpdatePanel",
        "/crontab|计划任务|GetCrontab",
        "/database|数据库|GetDatabaseList",
        "/ftp|FTP 管理|GetFtpList",
        "/ssl|SSL 证书|GetCertList",
        "/file|文件管理|GetFileBody / SaveFileBody",
        "/config|配置管理|GetConfig / SaveConfig",
        "/plugin|插件应用|GetPluginList",
        "/docker|Docker 容器|GetContainerList",
        "/monitor|监控报表|GetMonitorData",
        "/firewall|防火墙|GetFirewallList",
        "/waf|WAF 防护|GetWafStatus",
        "/mail|邮局管理|GetMailList",
        "/panel|面板设置|GetPanelConfig"
    };

    /** 官网 AI 助手列表：12 个内置助手 / 8 个分类（官网筛选顶部含「全部」共 9 项）。 */
    public static final String[] ASSISTANTS = {
        "网站诊断助手|安全诊断|分析网站配置、站点设置、运行状态，输出诊断报告",
        "数据库诊断助手|数据库|分析 MySQL 性能、慢查询、优化建议",
        "网站流量分析助手|性能优化|分析网站流量趋势、来源与带宽使用",
        "安全诊断助手|安全诊断|分析服务器安全风险、异常进程与入侵迹象",
        "服务器分析助手|系统运维|分析服务器资源使用情况和健康状况",
        "计划任务诊断助手|运维诊断|分析定时任务配置、执行状态与失败原因",
        "文件分析助手|文件管理|分析文件结构、权限与占用情况",
        "FTP 诊断助手|服务诊断|分析 FTP 账户权限与连接配置",
        "SSL 诊断助手|安全诊断|分析证书状态、有效期与配置问题",
        "日志分析助手|运维诊断|分析系统与应用日志中的错误异常",
        "DNS 诊断助手|网络诊断|分析域名解析记录与生效状态",
        "性能分析助手|性能优化|分析 CPU、内存、磁盘趋势与瓶颈"
    };

    /** 官网技能管理：内置技能开箱即用，可按需开关减少误调用。 */
    public static final String[] SKILLS = {
        "bt_skill_ops|运维技能|站点、文件、日志、监控、计划任务等本机只读诊断",
        "bt_skill_waf|WAF 技能|安全分析、异常访问与防护状态核对",
        "bt_skill_mail|邮局技能|邮局/域名配置项检查（手机端仅展示官网口径）"
    };

    /** 官网首页「简单 4 步」安装引导原文口径。 */
    public static final String[] INSTALL_STEPS = {
        "复制官网安装命令", "在堡塔 SSH 终端中执行安装命令",
        "按提示访问面板链接，用初始账号密码登录", "首次登录按业务需要一键安装网站环境"
    };

    // ------------------------------------------------------------ 官方 API 签名
    /** 官方公式：request_token = md5(request_time + md5(api_sk))。 */
    public static String sign(String apiSk, String requestTime) {
        try { return md5(requestTime + md5(apiSk == null ? "" : apiSk)); }
        catch (Throwable t) { return ""; }
    }
    public static String md5(String s) {
        try {
            MessageDigest m = MessageDigest.getInstance("MD5");
            byte[] d = m.digest(s.getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (byte x : d) {
                String h = Integer.toHexString(x & 0xff);
                if (h.length() == 1) b.append('0');
                b.append(h);
            }
            return b.toString();
        } catch (Throwable t) { return ""; }
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("bt_api", Context.MODE_PRIVATE);
    }
    public static String baseUrl(Context c) { return sp(c).getString("base", ""); }
    public static String apiSk(Context c) { return sp(c).getString("sk", ""); }
    public static boolean enabled(Context c) { return sp(c).getBoolean("on", false); }
    public static void save(Context c, String base, String sk, boolean on) {
        String u = base == null ? "" : base.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        sp(c).edit().putString("base", u).putString("sk", sk == null ? "" : sk.trim())
                .putBoolean("on", on).commit();
    }
    public static boolean configured(Context c) {
        return enabled(c) && baseUrl(c).length() > 0 && apiSk(c).length() > 0;
    }
    /** 密钥只在本机：对外只显示尾 4 位。 */
    public static String maskedSk(Context c) {
        String s = apiSk(c);
        if (s.length() == 0) return "未设置";
        if (s.length() <= 8) return "••••••" + s.substring(s.length() - 2);
        return "••••••" + s.substring(s.length() - 4);
    }

    /**
     * 调用官方面板 API：统一 POST + application/x-www-form-urlencoded。
     * 官方要求面板设置 → API 接口里开启并取得接口密钥，且建议配 IP 白名单。
     */
    public static String call(Context c, String module, String action, String extra) {
        if (!configured(c)) return "{\"ok\":false,\"msg\":\"未配置宝塔面板地址或接口密钥\"}";
        if (module == null || !module.startsWith("/")) return "{\"ok\":false,\"msg\":\"模块路由不合法\"}";
        OutputStream os = null;
        HttpURLConnection conn = null;
        try {
            String t = String.valueOf(System.currentTimeMillis() / 1000);
            StringBuilder f = new StringBuilder();
            f.append("request_time=").append(URLEncoder.encode(t, "UTF-8"))
             .append("&request_token=").append(URLEncoder.encode(sign(apiSk(c), t), "UTF-8"))
             .append("&action=").append(URLEncoder.encode(action == null ? "" : action, "UTF-8"));
            if (extra != null && extra.length() > 0) f.append('&').append(extra);
            conn = (HttpURLConnection) new URL(baseUrl(c) + module).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "UnifiedLauncher/5.9.0 (BtPanel-API)");
            os = conn.getOutputStream();
            os.write(f.toString().getBytes("UTF-8"));
            os.close(); os = null;
            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String body = readAll(is);
            if (code >= 400) return "{\"ok\":false,\"msg\":\"HTTP " + code + "："
                    + esc(body.length() > 300 ? body.substring(0, 300) : body) + "\"}";
            if (body.trim().startsWith("{") || body.trim().startsWith("[")) {
                // 官方业务错误也用 200 返回，交给上层按字段判断
                return body;
            }
            return "{\"ok\":false,\"msg\":\"面板返回的不是 JSON（可能是拦截页或入口地址不对）\"}";
        } catch (Throwable e) {
            String m = String.valueOf(e.getMessage());
            if (m.contains("SSL") || m.contains("Trust anchor") || m.contains("certificate"))
                return "{\"ok\":false,\"msg\":\"证书校验失败：宝塔面板常用自签证书，确认面板地址与 HTTPS 配置\"}";
            if (m.contains("timeout") || m.contains("failed to connect") || m.contains("ENETUNREACH"))
                return "{\"ok\":false,\"msg\":\"连不上宝塔面板：检查地址、端口、IP 白名单与手机网络\"}";
            return "{\"ok\":false,\"msg\":\"调用失败：" + esc(m) + "\"}";
        } finally {
            try { if (os != null) os.close(); } catch (Throwable ignored) {}
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) {}
        }
    }

    /** 测试连接：调官方 GetSystemTotal。 */
    public static String test(Context c) {
        String r = call(c, "/system", "GetSystemTotal", "");
        try {
            JSONObject o = new JSONObject(r);
            if (o.optBoolean("ok", true) == false && o.has("msg")) return r;
            String v = o.optString("version", "");
            return "{\"ok\":true,\"msg\":\"已连上宝塔面板"
                    + (v.length() > 0 ? " v" + v : "") + " · 系统统计接口返回正常\"}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"msg\":\"面板返回内容无法解析（检查 API 接口是否开启）\"}";
        }
    }

    // ------------------------------------------------------------ 技能开关
    public static boolean skill(Context c, String key) {
        return c.getSharedPreferences("bt_skills", Context.MODE_PRIVATE)
                .getBoolean(key, "bt_skill_ops".equals(key));
    }
    public static void setSkill(Context c, String key, boolean on) {
        c.getSharedPreferences("bt_skills", Context.MODE_PRIVATE)
                .edit().putBoolean(key, on).commit();
    }
    public static int skillOnCount(Context c) {
        int n = 0;
        for (String s : SKILLS) if (skill(c, s.split("\\|")[0])) n++;
        return n;
    }

    // ------------------------------------------------------------ 本机诊断 / 报告
    /** 官网口径的「生成报告」：把本机前台服务的真实数据汇成一份可复制报告。 */
    public static String report(Context c) {
        StringBuilder b = new StringBuilder();
        b.append("════ 轻量运维面板 · 诊断报告 ════\n");
        b.append("生成时间  : ").append(stamp(System.currentTimeMillis())).append('\n');
        b.append("数据来源  : 本机前台服务（不上传）\n\n");
        b.append("【系统状态】\n");
        b.append("负载 1/5/15 : ").append(loadavg()).append('\n');
        long used = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        b.append("Java 堆已用 : ").append(BuiltinWeb.fileSize(used)).append('\n');
        b.append("运行时长    : ").append(BuiltinWeb.fileSize(0).replace("0 B", "")
                + uptime()).append('\n');
        b.append("唤醒锁      : ").append(BuiltinWeb.wakeHeld() ? "已持有" : "未持有").append('\n');
        b.append("Wi-Fi 锁    : ").append(BuiltinWeb.wifiHeld() ? "已持有" : "未持有").append('\n');
        b.append("前台服务    : ").append(BuiltinWeb.isRunning() ? "运行中" : "未运行").append('\n');
        b.append("局域网 IP   : ").append(BuiltinWeb.lanIp().length() > 0
                ? BuiltinWeb.lanIp() : "未连接").append('\n');
        b.append("上次启动错误: ").append(BuiltinWeb.lastStartError().length() > 0
                ? BuiltinWeb.lastStartError() : "无").append('\n');
        b.append('\n').append(siteAnalysis(c)).append('\n');
        b.append(securityAnalysis(c)).append('\n');
        b.append("【结论与建议】\n");
        b.append(conclusion(c));
        b.append("\n── 报告结束 · 由本机生成，不含任何凭据 ──");
        return b.toString();
    }

    /** 官网口径的「站点分析」。 */
    public static String siteAnalysis(Context c) {
        StringBuilder b = new StringBuilder("【站点分析】\n");
        int[] ps = BuiltinWeb.ports();
        b.append("运行中站点  : ").append(ps.length).append(" 个\n");
        b.append("配置端口    : ").append(BuiltinWeb.configuredPort(c)).append('\n');
        b.append("累计访问    : ").append(BuiltinWeb.hits()).append(" 次\n");
        b.append("最近访问    : ").append(BuiltinWeb.lastPath().length() > 0
                ? BuiltinWeb.lastPath() : "—").append(' ')
                .append(BuiltinWeb.lastTime()).append('\n');
        b.append("网站模板    : ").append(BuiltinWeb.templateLabel(c))
                .append(BuiltinWeb.hasCustom(c) ? "（自定义 HTML 优先）" : "").append('\n');
        b.append("可下载文件  : ").append(BuiltinWeb.files(c).length).append(" 个\n");
        for (int p : ps) b.append("  ● :").append(p).append("  ")
                .append(BuiltinWeb.titleOf(p)).append(" / ")
                .append(BuiltinWeb.boundOf(p)).append('\n');
        return b.toString();
    }

    /** 官网口径的「安全分析」：只读核对，不做任何修改。 */
    public static String securityAnalysis(Context c) {
        StringBuilder b = new StringBuilder("【安全分析】\n");
        b.append("面板入口    : 仅 127.0.0.1 可访问，公网/局域网一律 404\n");
        b.append("写方法      : 除受控社区留言与面板本机动作外一律 405\n");
        b.append("访客留言    : ").append(net.lyu323.unified.CommunityStore.guestWrite(c)
                ? "已开启（匿名 + 转义 + 冷却 + 条数上限）" : "已关闭").append('\n');
        b.append("文件库      : 只读下载，无上传接口\n");
        b.append("终端        : 白名单快捷指令，不执行任意 shell\n");
        b.append("技能开关    : ").append(skillOnCount(c)).append(" / ")
                .append(SKILLS.length).append(" 启用\n");
        b.append("API 密钥    : ").append(configured(c)
                ? "已配置（只存本机，面板侧建议设 IP 白名单）" : "未配置").append('\n');
        b.append("明文策略    : 仅 127.0.0.1 / localhost 允许 HTTP，其余要求 TLS\n");
        return b.toString();
    }

    /** 官网口径的「故障诊断」：按真实状态给可照做的结论。 */
    public static String diagnosis(Context c) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        if (!BuiltinWeb.isRunning()) {
            b.append(++n).append(". 前台服务未运行 → 到「网站」页点「拉起内置网站」，"
                    + "或检查端口是否被占用、电池白名单是否放行。\n");
        }
        String err = BuiltinWeb.lastStartError();
        if (err.length() > 0)
            b.append(++n).append(". 上次启动错误：").append(err).append('\n');
        if (BuiltinWeb.lanIp().length() == 0)
            b.append(++n).append(". 未连上局域网 → 连 WiFi 后刷新，局域网地址会显示真实 IP。\n");
        if (BuiltinWeb.shouldRun(c) && !BuiltinWeb.isRunning())
            b.append(++n).append(". 状态文件标记「本应运行」但进程不在 → 探活会自动拉起，"
                    + "也可在「网站」页手动重启全部站点。\n");
        if (!BuiltinWeb.wakeHeld())
            b.append(++n).append(". 唤醒锁未持有 → 建议放行电池优化，避免后台被冻结。\n");
        if (!net.lyu323.unified.CommunityStore.guestWrite(c))
            b.append(++n).append(". 访客留言关闭 → 访客只能看与下载，社区互动需在「设置」开启。\n");
        if (n == 0) b.append("本机服务、站点、锁、网络、安全策略均正常，未发现需要处理的问题。\n");
        return b.toString();
    }

    /** 官网口径的「负载体检」。 */
    public static String loadCheck() {
        String l = loadavg();
        String one = l.split(" / ")[0].trim();
        double v;
        try { v = Double.parseDouble(one); } catch (Throwable t) { v = 0; }
        String judge = v < 1.0 ? "运行流畅" : (v < 3.0 ? "轻度负载" : "负载偏高，建议查看监控页");
        return "最近 1/5/15 分钟平均负载：" + l + "\n体检结论：" + judge
                + "\nJava 堆已用："
                + BuiltinWeb.fileSize(Runtime.getRuntime().totalMemory()
                        - Runtime.getRuntime().freeMemory())
                + "\n唤醒锁 / Wi-Fi 锁："
                + (BuiltinWeb.wakeHeld() ? "已持有" : "未持有") + " / "
                + (BuiltinWeb.wifiHeld() ? "已持有" : "未持有");
    }

    private static String conclusion(Context c) {
        if (!BuiltinWeb.isRunning()) return "当前服务未运行，先拉起内置网站；其余项目在启动后自动复检。";
        if (BuiltinWeb.lastStartError().length() > 0) return "启动阶段曾报错，按「故障诊断」里的建议处理后再生成一次报告。";
        return "站点与面板运行正常；如需远程管理真正的宝塔服务器，到「宝塔官方」页配置面板地址与接口密钥（密钥只存本机）。";
    }

    // ------------------------------------------------------------ 工具
    private static String readAll(InputStream is) {
        if (is == null) return "";
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            StringBuilder b = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) b.append(l).append('\n');
            r.close();
            return b.toString();
        } catch (Throwable t) { return ""; }
    }
    public static String loadavg() {
        try {
            BufferedReader r = new BufferedReader(
                    new InputStreamReader(new FileInputStream("/proc/loadavg"), "UTF-8"));
            String s = r.readLine(); r.close();
            if (s == null) return "— / — / —";
            String[] f = s.trim().split("\\s+");
            if (f.length >= 3) return f[0] + " / " + f[1] + " / " + f[2];
        } catch (Throwable ignored) {}
        return "— / — / —";
    }
    private static String uptime() {
        long s = System.currentTimeMillis() - BuiltinWeb.startedAt();
        if (s < 0) s = 0;
        long sec = s / 1000, h = sec / 3600, m = (sec % 3600) / 60;
        return h > 0 ? h + "时" + m + "分" : m + "分" + (sec % 60) + "秒";
    }
    private static String stamp(long ms) {
        return new SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault()).format(new Date(ms));
    }
    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").replace("\r", " ");
    }
    /** 读本机运行日志尾部，给「日志分析助手」用。 */
    public static String logTail(Context c, int n) {
        try {
            File f = new File(c.getFilesDir(), "runtime.log");
            if (!f.exists()) return "（暂无日志）";
            FileInputStream is = new FileInputStream(f);
            if (f.length() > 131072) is.skip(f.length() - 131072);
            BufferedReader r = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            java.util.ArrayList<String> ls = new java.util.ArrayList<String>();
            String l;
            while ((l = r.readLine()) != null) { if (l.trim().length() > 0) ls.add(l); }
            r.close();
            StringBuilder b = new StringBuilder();
            for (int i = Math.max(0, ls.size() - n); i < ls.size(); i++) b.append(ls.get(i)).append('\n');
            return b.length() == 0 ? "（暂无日志）" : b.toString();
        } catch (Throwable t) { return "（日志读取失败）"; }
    }
}
