package net.lyu323.unified.engine;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;

/**
 * v6.7.0 自托管型客户端引擎的统一适配器。
 *
 * 这些工具都是「客户端 + 自备服务端」：App 只跑官方发布的客户端二进制，
 * 服务端由用户自己部署。这里只负责三件事，不复制任何上游源码：
 *   1) 按注册表声明生成命令行参数 / 落盘配置文本；
 *   2) 声明官方仓库、许可与 release 资产名，供矩阵与许可清单核对；
 *   3) 启动前做自托管引擎互斥，避免多个内核抢同一个本地端口。
 *
 * 开源边界：仅分发各项目官方 Release 中未修改的二进制，不静态链接、
 * 不改协议、不使用其商标做本项目标识；许可全文与源码获取地址见 THIRD_PARTY.md。
 */
public final class SelfHosted {
    private SelfHosted() {}

    /** 一家自托管引擎的声明。所有 UI / 启动 / 矩阵都读这里，不写死分支。 */
    public static final class Spec {
        public final String id, license, repo, doc;
        /** 三 ABI 对应的官方 release 资产名，缺失位为 null（如实标未内置）。 */
        public final String[] assets;
        /** argv 模板，{xxx} 由 EngineStore 字段替换；{config} 指向落盘配置文件。 */
        public final String[] argv;
        /** 配置文本格式："" = 纯命令行；toml / yaml = 启动前落盘。 */
        public final String config;
        /** 参数弹窗字段：{键, 标签}。 */
        public final String[][] fields;
        Spec(String id, String license, String repo, String doc, String[] assets,
             String[] argv, String config, String[][] fields) {
            this.id = id; this.license = license; this.repo = repo; this.doc = doc;
            this.assets = assets; this.argv = argv; this.config = config;
            this.fields = fields;
        }
    }

    private static final String[][] COMMON = {
        {"server", "服务端地址:端口"}, {"token", "密钥 / token（可空）"},
        {"localPort", "本地端口（默认 8080）"}, {"remotePort", "远程 / 暴露端口（可空）"}
    };

    private static final Spec[] SPECS = {
        new Spec("RTH", "Apache-2.0", "rathole-org/rathole",
            "https://github.com/rathole-org/rathole",
            new String[]{"rathole-aarch64-unknown-linux-musl.zip",
                         "rathole-armv7-unknown-linux-musleabihf.zip",
                         "rathole-x86_64-unknown-linux-gnu.zip"},
            new String[]{"-c", "{config}"}, "toml", COMMON),
        new Spec("CHS", "MIT", "jpillora/chisel",
            "https://github.com/jpillora/chisel",
            new String[]{"chisel_1.12.0_linux_arm64.gz", null, "chisel_1.12.0_linux_amd64.gz"},
            new String[]{"client", "--auth", "{token}", "{server}"}, "", COMMON),
        new Spec("BOR", "MIT", "ekzhang/bore",
            "https://github.com/ekzhang/bore",
            new String[]{"bore-v0.6.0-aarch64-unknown-linux-musl.tar.gz",
                         "bore-v0.6.0-armv7-unknown-linux-musleabihf.tar.gz",
                         "bore-v0.6.0-x86_64-unknown-linux-musl.tar.gz"},
            new String[]{"local", "{localPort}", "--to", "{server}"}, "", COMMON),
        new Spec("GST", "MIT", "ginuerzh/gost",
            "https://github.com/ginuerzh/gost",
            new String[]{"gost_2.12.0_linux_arm64.tar.gz",
                         "gost_2.12.0_linux_armv7.tar.gz",
                         "gost_2.12.0_linux_amd64.tar.gz"},
            new String[]{"-L", "tcp://:{localPort}", "-F", "{server}"}, "", COMMON),
        new Spec("ZRK", "Apache-2.0", "openziti/zrok",
            "https://github.com/openziti/zrok",
            // 单个 Go 二进制约 91MB，三 ABI 会吃掉近 280MB；按体积策略只注入 arm64，
            // 另两 ABI 在矩阵里给「体积策略跳过」而不是假装上游没发。
            new String[]{"zrok_2.0.12_linux_arm64.tar.gz", null, null},
            new String[]{"share", "public", "{localPort}"}, "", COMMON),
        new Spec("BUR", "MIT", "CharlesNg35/burrow",
            "https://github.com/CharlesNg35/burrow",
            new String[]{"burrow-0.2.10-linux-arm64.tar.gz",
                         "burrow-0.2.10-linux-armv7.tar.gz",
                         "burrow-0.2.10-linux-amd64.tar.gz"},
            new String[]{"client", "-c", "{config}"}, "yaml",
            new String[][]{{"server", "服务端地址:端口"}, {"token", "客户端 secret"},
                           {"localPort", "本地端口（默认 8080）"}})
    };

    public static Spec[] all() { return SPECS.clone(); }
    public static boolean known(String id) { return of(id) != null; }
    public static Spec of(String id) {
        for (int i = 0; i < SPECS.length; i++) if (SPECS[i].id.equals(id)) return SPECS[i];
        return null;
    }
    public static String[] ids() {
        String[] s = new String[SPECS.length];
        for (int i = 0; i < SPECS.length; i++) s[i] = SPECS[i].id;
        return s;
    }
    public static String license(String id) { Spec s = of(id); return s == null ? "" : s.license; }
    public static String repo(String id) { Spec s = of(id); return s == null ? "" : s.repo; }
    public static String[][] fields(String id) {
        Spec s = of(id); return s == null ? COMMON : s.fields;
    }
    /** 该 ABI 是否声明了官方资产；null 表示上游根本没发这个架构。 */
    public static String asset(String id, int abi) {
        Spec s = of(id);
        return s == null || abi < 0 || abi >= s.assets.length ? null : s.assets[abi];
    }
    /** 供 CI 与许可清单核对：全部官方资产名。 */
    public static ArrayList<String> allAssets() {
        ArrayList<String> a = new ArrayList<String>();
        for (int i = 0; i < SPECS.length; i++)
            for (int j = 0; j < SPECS[i].assets.length; j++)
                if (SPECS[i].assets[j] != null) a.add(SPECS[i].assets[j]);
        return a;
    }

    private static String val(Context c, String id, String key, String def) {
        String v = EngineStore.get(c, id, key);
        return v == null || v.length() == 0 ? def : v.trim();
    }
    private static String sub(String t, Context c, String id, String config) {
        String s = t;
        if (s.contains("{config}")) s = s.replace("{config}", config);
        String[][] keys = {{"server", ""}, {"token", ""}, {"localPort", "8080"}, {"remotePort", "0"}};
        for (int i = 0; i < keys.length; i++) {
            String k = "{" + keys[i][0] + "}";
            if (s.contains(k)) s = s.replace(k, val(c, id, keys[i][0], keys[i][1]));
        }
        return s;
    }

    /** 生成配置文本；纯命令行引擎返回空串。 */
    public static String configText(Context c, String id) {
        Spec s = of(id);
        if (s == null || s.config.length() == 0) return "";
        String server = val(c, id, "server", "");
        String token = val(c, id, "token", "");
        String lp = val(c, id, "localPort", "8080");
        String rp = val(c, id, "remotePort", "0");
        if ("toml".equals(s.config)) {
            // rathole 客户端 TOML：服务端地址与本地转发目标由用户字段生成
            return "[client]\nremote_addr = \"" + server + "\"\n"
                 + (token.length() > 0 ? "default_token = \"" + token + "\"\n" : "")
                 + "\n[client.services.local]\n"
                 + "type = \"tcp\"\nlocal_addr = \"127.0.0.1:" + lp + "\"\n"
                 + ("0".equals(rp) ? "" : "remote_port = " + rp + "\n");
        }
        // burrow client.yaml
        return "server: " + server + "\n"
             + (token.length() > 0 ? "secret: " + token + "\n" : "")
             + "allow:\n  - 127.0.0.1/32:" + lp + "\n";
    }

    /** 配置落盘到私有 filesDir，返回绝对路径；纯命令行引擎返回空串。 */
    public static String writeConfig(Context c, String id) {
        String text = configText(c, id);
        if (text.length() == 0) return "";
        File f = new File(c.getFilesDir(), "selfhosted-" + id.toLowerCase()
                + ("yaml".equals(of(id).config) ? ".yaml" : ".toml"));
        try {
            FileOutputStream os = new FileOutputStream(f, false);
            os.write(text.getBytes("UTF-8")); os.close();
            return f.getAbsolutePath();
        } catch (Throwable ignored) { return ""; }
    }

    public static String[] argv(Context c, String id) {
        Spec s = of(id);
        if (s == null) return new String[0];
        String config = writeConfig(c, id);
        String[] out = new String[s.argv.length];
        for (int i = 0; i < s.argv.length; i++) out[i] = sub(s.argv[i], c, id, config);
        return out;
    }

    /** 参数是否够启动：至少要有服务端地址（zrok 走官方账号体系除外）。 */
    public static String missing(Context c, String id) {
        if ("ZRK".equals(id)) return "";
        String sv = val(c, id, "server", "");
        return sv.length() == 0 ? "请先填服务端地址:端口" : "";
    }

    /** 自托管引擎互斥：同类只留一个在跑，避免多内核抢同一本地端口被服务端互踢。 */
    public static void stopOthers(String keep) {
        for (int i = 0; i < SPECS.length; i++) {
            String id = SPECS[i].id;
            if (!id.equals(keep) && GenericKernel.isRunning(id)) GenericKernel.stop(id);
        }
    }

    /** 许可署名行，供设置页与弹窗复用。 */
    public static String attribution(String id) {
        Spec s = of(id);
        return s == null ? "" : EngineRegistry.label(id) + " · " + s.license
                + " · github.com/" + s.repo + " · 仅官方客户端二进制";
    }
}
