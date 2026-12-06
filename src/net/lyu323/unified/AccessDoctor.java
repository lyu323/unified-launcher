package net.lyu323.unified;

/**
 * 【新手导读 ⑭】「🩺 公网访问排障」——把两张真机截图变成可点选的诊断。
 *
 * 图 68：浏览器显示「页面不存在 / 请检查隧道是否正在运行，以及域名 DNS 设置
 *        和隧道配置是否正确后重试 / Powered by ChmlFrp」。
 * 图 69：错误码 -159、ERR_SSL_UNRECOGNIZED_NAME_ALERT、失败网址
 *        https://ltw.frp.one/、DNS 解析到 176.223.133.253。
 *
 * 图 69 的根因非常具体：**免费三级域名 / HTTP 隧道被用 https:// 访问了**。
 * 节点只为特定域名签了证书，浏览器发 SNI=ltw.frp.one 时服务端不认这个名字，
 * 直接 TLS alert。浏览器地址栏自动补 https、云端加速/代理也可能强制升级，
 * 于是「明明隧道是通的却打不开」。修法就一句：**改用 http:// 打开**。
 *
 * 本类纯 Java、零 Android 依赖，方便离线测试；界面在 UnifiedActivity.accessDoctor()。
 */
public final class AccessDoctor {

    private AccessDoctor() {}

    public static final class Case {
        public final String id, title, symptom, cause, oneLine;
        public final String[] checks, fixes;
        Case(String id, String title, String symptom, String cause, String oneLine,
             String[] checks, String[] fixes) {
            this.id = id; this.title = title; this.symptom = symptom;
            this.cause = cause; this.oneLine = oneLine;
            this.checks = checks; this.fixes = fixes;
        }
        public String text() {
            StringBuilder b = new StringBuilder();
            b.append(title).append("\n\n")
             .append("你看到的现象\n  ").append(symptom).append("\n\n")
             .append("最可能的原因\n  ").append(cause).append("\n\n")
             .append("一句话修法\n  ").append(oneLine).append("\n\n")
             .append("按顺序检查\n");
            for (int i = 0; i < checks.length; i++)
                b.append("  ").append(i + 1).append(". ").append(checks[i]).append('\n');
            b.append("\n具体怎么做\n");
            for (String f : fixes) b.append("  · ").append(f).append('\n');
            return b.toString();
        }
    }

    public static final Case[] CASES = {
        new Case("ssl_name",
            "🔒 证书名不匹配（-159 / ERR_SSL_UNRECOGNIZED_NAME_ALERT）",
            "浏览器报「出错了」、错误代码 -159、ERR_SSL_UNRECOGNIZED_NAME_ALERT，"
                + "失败网址是 https://xxx.frp.one/ 之类的免费域名，DNS 也解析出了 IP。",
            "用 https:// 访问了只提供 HTTP 的免费三级域名。节点没有为这个域名签证书，"
                + "浏览器发 SNI 时服务端不认这个名字，TLS 握手直接断开。"
                + "浏览器地址栏自动补 https、或云端加速/代理强制升级，都会触发。",
            "把地址里的 https:// 改成 http://，别让浏览器自动升级。",
            new String[]{
                "地址是不是以 https:// 开头？改成 http:// 再试一次",
                "是不是点了浏览器/加速器的「安全升级 HTTPS」？关掉它",
                "控制台里这条隧道的类型是不是 http（不是 https / tcp）？",
                "域名有没有在控制台绑定并生效？免费三级域名通常只有 HTTP",
                "换一个不带代理的浏览器或关掉「云端加速」再试",
            },
            new String[]{
                "在 App 里点「📋 复制 http 地址」，粘贴到浏览器地址栏，手动确认是 http://",
                "不要点地址栏右侧的自动补全；https 失败就是协议不对，不是隧道挂了",
                "如果确实要 HTTPS，需要在服务端为该域名配置证书，本 App 不提供证书",
                "隧道类型改成 tcp 也不会自动获得 HTTPS，别乱改",
            }),
        new Case("page_not_found",
            "📄 页面不存在 / Powered by ChmlFrp",
            "浏览器显示「页面不存在. 请检查隧道是否正在运行，以及域名 DNS 设置和隧道配置是否正确后重试」，"
                + "底部有 Powered by ChmlFrp。",
            "请求已经到了 ChmlFrp 节点，但节点找不到对应的隧道/域名，"
                + "或者隧道连上了却没把流量转发到本地服务。最常见的两种情况："
                + "隧道根本没启动、本地端口上没有服务。",
            "先确认隧道是「已连接」，再探测本地端口有没有服务在跑。",
            new String[]{
                "控制台里这条隧道状态是不是「在线 / 已连接」？不是就先启动",
                "隧道配置里的本地端口，和 App「部署设置」里的端口是不是同一个？",
                "本地端口上真的有服务吗？用「🔌 探测本地端口」看一眼",
                "控制台里的域名/子域名，和你浏览器输入的完全一致吗（大小写、后缀）？",
                "刚创建/改过隧道的话，等 1~2 分钟让节点与 DNS 生效",
                "令牌有没有过期？过期会导致隧道连上又立刻断开",
            },
            new String[]{
                "在 App 里点「🔌 探测本地端口」；连不上就先去「🚀 一键部署」启动本地站点",
                "回控制台把隧道停掉再启动一次，看日志有没有 login/proxy 成功",
                "复制 App 生成的 frpc.ini / cpolar.yml 片段，逐字段核对 local_port 与域名",
                "确认浏览器用的是 http:// 而不是 https://（见上一条症状）",
            }),
        new Case("local_ok_public_fail",
            "🏠 本机 127.0.0.1 能开，公网打不开",
            "在手机浏览器开 http://127.0.0.1:8080/ 正常，换成公网域名就不行。",
            "本地服务是好的，问题一定在「隧道 → 节点 → 域名 → DNS → 访问协议」这一链路上。",
            "按「本地端口 → 隧道状态 → 域名 → 协议」从内往外逐层排查。",
            new String[]{
                "隧道进程真的在跑吗？看 App 通知栏或控制台状态",
                "控制台分配的公网地址复制全了吗（含端口/路径）？",
                "是不是用了 https（见证书名不匹配）？",
                "手机网络是不是和隧道所在网络不同？换 Wi-Fi / 流量试试",
                "节点是不是维护中？看官方公告或换一个节点",
            },
            new String[]{
                "用「📋 复制访问地址」拿到完整 URL，不要手敲",
                "先开 http:// 版本；能开再考虑 HTTPS",
                "看「📄 日志中心」里 runtime_chm.log / runtime_cpo.log 的报错行",
            }),
        new Case("timeout_502",
            "⏱ 超时 / 502 / 空白页 / 连接被重置",
            "一直转圈、ERR_CONNECTION_TIMED_OUT、502 Bad Gateway、或直接白屏。",
            "隧道在线但本地服务响应太慢 / 已退出 / 端口不对；或者节点到本机这一段不通。",
            "先让本地服务稳定响应，再重试公网地址。",
            new String[]{
                "本地站点还在运行吗？App 被系统回收就会停（不是前台服务）",
                "本地端口有没有变过？改过端口就要同步改隧道配置并重启隧道",
                "本地服务是不是只绑了 127.0.0.1？（这是对的，别改成 0.0.0.0 去试）",
                "手机是否锁屏/省电把进程杀了？把 App 加进电池优化白名单",
            },
            new String[]{
                "回「🚀 一键部署」确认状态是「● 运行中」",
                "点「🔌 探测本地端口」确认返回 HTTP 200",
                "必要时重置示例站点，排除 index.html 写坏的可能",
            }),
        new Case("dns",
            "🌐 域名解析不到 / DNS 错误",
            "ERR_NAME_NOT_RESOLVED、找不到服务器、DNS_PROBE_FINISHED_NXDOMAIN。",
            "域名还没生效、拼错了，或者本地 DNS 污染。",
            "核对域名拼写，等生效，换网络或 DNS。",
            new String[]{
                "域名是从控制台完整复制的吗？有没有多/少一段",
                "刚创建的话等 1~5 分钟",
                "换 4G/另一 Wi-Fi 再试，排除本地 DNS 问题",
            },
            new String[]{
                "回控制台复制「完整公网地址」，不要手动拼",
                "仍不行就换一个免费三级域名重新建隧道",
            }),
    };

    /** 根据错误文字猜最可能的症状，给「一键诊断」用。 */
    public static Case match(String text) {
        if (text == null) return CASES[0];
        String s = text.toLowerCase();
        if (s.contains("ssl") || s.contains("-159") || s.contains("unrecognized_name")
                || s.contains("cert") || s.contains("https") && s.contains("出错"))
            return CASES[0];
        if (s.contains("页面不存在") || s.contains("page not found") || s.contains("powered by"))
            return CASES[1];
        if (s.contains("127.0.0.1") || s.contains("本机") || s.contains("localhost"))
            return CASES[2];
        if (s.contains("502") || s.contains("timeout") || s.contains("超时")
                || s.contains("timed_out") || s.contains("reset") || s.contains("空白"))
            return CASES[3];
        if (s.contains("dns") || s.contains("not_resolved") || s.contains("解析"))
            return CASES[4];
        return CASES[1];
    }

    /** 把 https:// 强制转成 http://，并返回说明。图 69 的一键修法。 */
    public static String forceHttp(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.startsWith("https://")) s = "http://" + s.substring(8);
        else if (!s.startsWith("http://") && s.length() > 0) s = "http://" + s;
        return s;
    }

    public static String httpNote(String raw) {
        String fixed = forceHttp(raw);
        return "把 https:// 改成 http://（免费三级域名没有对应证书）\n\n"
                + "原地址  " + raw + "\n"
                + "改之后  " + fixed + "\n\n"
                + "复制上面这行，粘贴到浏览器地址栏；注意别让浏览器又自动补回 https。\n"
                + "如果「云端加速 / 安全升级 HTTPS」是开着的，先关掉再试。";
    }

    /** 综合报告：把探测结果 + 配置 + 排障入口拼成可复制的一段。 */
    public static String report(String domain, int port, boolean tunnelOn,
                                boolean localOpen, String engine) {
        StringBuilder b = new StringBuilder();
        b.append("🩺 公网访问排障 · 综合报告\n\n")
         .append("  引擎        ").append(engine).append('\n')
         .append("  本地端口    ").append(port).append('\n')
         .append("  访问域名    ").append(domain == null || domain.length() == 0 ? "（未填写）" : domain).append('\n')
         .append("  隧道状态    ").append(tunnelOn ? "● 已连接" : "○ 未连接 / 未知").append('\n')
         .append("  本地服务    ").append(localOpen ? "● 有响应" : "○ 探测不到").append('\n')
         .append("  推荐协议    http://（不是 https://）\n\n");
        if (!localOpen) b.append("👉 第一步：本地端口没服务，先去「🚀 一键部署」启动本地站点。\n\n");
        else if (!tunnelOn) b.append("👉 第一步：隧道没连上，回控制台启动隧道并确认「已连接」。\n\n");
        else b.append("👉 本地与隧道都正常，重点查域名拼写、DNS 生效、以及是不是误用了 https://。\n\n");
        b.append("两条最常见的坑\n")
         .append("  ① 免费三级域名用 https:// → ERR_SSL_UNRECOGNIZED_NAME_ALERT（-159），改用 http://\n")
         .append("  ② 隧道在线但本地端口没服务 →「页面不存在 / Powered by ChmlFrp」\n\n")
         .append("本 App 不提供任何服务器、节点、域名或证书；公网可用性由 ChmlFrp / Cpolar 官方决定。\n");
        return b.toString();
    }
}
