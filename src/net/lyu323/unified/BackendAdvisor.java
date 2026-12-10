package net.lyu323.unified;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【v4.2.0 · 需求 5】「为什么是 HTML？别的语言后端怎么办？」
 *
 * 这一类只做两件事，并且**如实说**，不画饼：
 *  ① 扫描站点目录，按扩展名 + 特征文件识别后端语言 / 工程类型；
 *  ② 给出每一种在本 App 体系里**真正可行**的运行方式。
 *
 * 核心结论（必须让用户看到）：
 *  └── 隧道转发的是「本机端口」，不是「文件」。
 *      后端用任何语言写、跑在手机 / Termux / 局域网电脑 / 服务器上都行，
 *      只要它监听 127.0.0.1:端口（或局域网 IP:端口），
 *      把同一个端口填进 ChmlFrp / Cpolar 隧道就能发到公网。
 *      **本 App 不需要、也没有能力内置 Python / JVM / Go / C 编译器。**
 *
 * 内置 MiniWeb 只做三件事：静态文件、/api/health、/api/run（sh 胶水）。
 * 示例站用 HTML 是因为它零依赖、一定能跑起来，不是能力边界。
 */
public final class BackendAdvisor {
    private BackendAdvisor() {}

    /** STATIC=静态前端 / SCRIPT=解释型 / RUNTIME=需运行时 / COMPILED=需编译 / META=工程描述 */
    public static final String STATIC = "静态前端", SCRIPT = "解释型脚本",
            RUNTIME = "需运行时", COMPILED = "需编译", META = "工程描述";

    public static final class Hit {
        public String key = "", name = "", kind = "", evidence = "", how = "";
        public int count = 0;
        Hit(String k, String n, String kd, String ev, String h) {
            key = k; name = n; kind = kd; evidence = ev; how = h;
        }
        public String line() {
            return "· " + name + "（" + kind + "）" + (count > 0 ? " ×" + count : "")
                    + "\n   识别：" + evidence
                    + "\n   怎么办：" + how;
        }
    }

    /** 语言 / 工程识别表：扩展名 → (名称, 类别, 建议)。 */
    private static final String[][] EXT = {
        {".html", "HTML / CSS / JS 前端", STATIC, "MiniWeb 直接托管，起站点就能访问"},
        {".htm",  "HTML 页面", STATIC, "MiniWeb 直接托管"},
        {".css",  "CSS 样式", STATIC, "MiniWeb 直接托管"},
        {".js",   "JavaScript", STATIC, "浏览器端直接跑；若是 Node 后端见 package.json 说明"},
        {".mjs",  "ES Module", SCRIPT, "Node 后端：外部跑起来监听端口，隧道转发"},
        {".ts",   "TypeScript", SCRIPT, "需 Node / 编译成 JS，外部跑起来监听端口"},
        {".py",   "Python", SCRIPT, "外部运行（Termux / 电脑 / 服务器）监听端口，隧道转发"},
        {".pyw",  "Python", SCRIPT, "外部运行，隧道转发"},
        {".go",   "Go", COMPILED, "交叉编译 GOOS=linux GOARCH=arm64 成 ELF 后可在本机跑"},
        {".java", "Java", RUNTIME, "需要 JVM/Dalvik；Android 无标准 JVM，建议外部服务器跑"},
        {".kt",   "Kotlin", RUNTIME, "JVM 路线同上；或编译成 Android 原生库"},
        {".c",    "C", COMPILED, "NDK/clang 交叉编译成 Android ELF，chmod +x 后本机跑"},
        {".cc",   "C++", COMPILED, "交叉编译成 ELF，本机跑；App 不内置编译器"},
        {".cpp",  "C++", COMPILED, "交叉编译成 ELF，本机跑；App 不内置编译器"},
        {".cxx",  "C++", COMPILED, "交叉编译成 ELF"},
        {".h",    "C/C++ 头文件", COMPILED, "配合交叉编译"},
        {".hpp",  "C++ 头文件", COMPILED, "配合交叉编译"},
        {".rs",   "Rust", COMPILED, "rustup target aarch64-linux-android 交叉编译成 ELF"},
        {".php",  "PHP", SCRIPT, "需 PHP-FPM/内置服务器，外部跑起来监听端口"},
        {".rb",   "Ruby", SCRIPT, "需 Ruby 运行时，外部跑起来监听端口"},
        {".cs",   "C# / .NET", RUNTIME, "需 .NET 运行时，外部跑起来监听端口"},
        {".sh",   "Shell 脚本", SCRIPT, "本 App 的 /api/run 与代码速跑能直接跑（限时 10s）"},
        {".wasm", "WebAssembly", STATIC, "浏览器端加载，静态托管即可"},
        {".jar",  "Java 归档", RUNTIME, "需 JVM；Android 上不能直接 java -jar"},
        {".class","Java 字节码", RUNTIME, "需 JVM"},
        {".war",  "Java Web 归档", RUNTIME, "需 Servlet 容器，放外部服务器"},
        {".json", "JSON 数据", STATIC, "静态托管；也可能是接口数据"},
        {".sql",  "SQL 脚本", META, "数据库脚本，需外部数据库服务"},
        {".db",   "SQLite 数据库", META, "站点可静态下载；动态查询需后端"},
        {".sqlite","SQLite 数据库", META, "同上"},
    };

    /** 特征工程文件 → (名称, 类别, 建议)。 */
    private static final String[][] META_FILES = {
        {"requirements.txt", "Python 依赖清单", SCRIPT, "外部 pip install 后启动服务，隧道转发端口"},
        {"pyproject.toml", "Python 工程", SCRIPT, "外部启动（uvicorn / flask / django）"},
        {"Pipfile", "Python Pipenv", SCRIPT, "外部启动"},
        {"package.json", "Node.js 工程", RUNTIME, "外部 npm install && npm start，监听端口后转发"},
        {"go.mod", "Go Module", COMPILED, "GOOS=linux GOARCH=arm64 go build 出 ELF"},
        {"pom.xml", "Maven / Java 工程", RUNTIME, "外部 JVM 服务器跑，隧道转发"},
        {"build.gradle", "Gradle 工程", RUNTIME, "外部 JVM / Android 构建"},
        {"Cargo.toml", "Rust 工程", COMPILED, "交叉编译 aarch64-linux-android"},
        {"CMakeLists.txt", "CMake 工程", COMPILED, "NDK 交叉编译成 Android ELF"},
        {"Makefile", "Make 工程", COMPILED, "需本机工具链；App 不内置编译器"},
        {"composer.json", "PHP Composer", SCRIPT, "外部 composer install + php -S"},
        {"Dockerfile", "容器镜像", META, "App 不跑 Docker；在外部主机起容器再转发端口"},
        {"docker-compose.yml", "容器编排", META, "同上"},
        {".env", "环境变量", META, "检查里面有没有要监听的 PORT"},
    };

    /** 扫描目录（只列一层 + 常见子目录一层，不递归深挖，避免卡 UI）。 */
    public static List<Hit> scan(File dir) {
        Map<String, Hit> hits = new LinkedHashMap<String, Hit>();
        if (dir == null || !dir.isDirectory()) return new ArrayList<Hit>(hits.values());
        List<File> files = new ArrayList<File>();
        File[] top = dir.listFiles();
        if (top != null) for (File f : top) {
            if (f.isFile()) files.add(f);
            else if (f.isDirectory() && files.size() < 60) {
                File[] sub = f.listFiles();
                if (sub != null) for (File s : sub) if (s.isFile()) files.add(s);
            }
        }
        for (File f : files) {
            String n = f.getName();
            // 特征文件优先
            boolean meta = false;
            for (String[] m : META_FILES) {
                if (n.equalsIgnoreCase(m[0])) {
                    Hit h = hits.get("meta:" + m[0]);
                    if (h == null) { h = new Hit(m[0], m[1], m[2], m[0], m[3]); hits.put("meta:" + m[0], h); }
                    h.count++; meta = true; break;
                }
            }
            if (meta) continue;
            int dot = n.lastIndexOf('.');
            if (dot < 0) continue;
            String ext = n.substring(dot).toLowerCase();
            for (String[] e : EXT) {
                if (ext.equals(e[0])) {
                    Hit h = hits.get("ext:" + e[0]);
                    if (h == null) { h = new Hit(e[0], e[1], e[2], e[0], e[3]); hits.put("ext:" + e[0], h); }
                    h.count++; break;
                }
            }
        }
        return new ArrayList<Hit>(hits.values());
    }

    /** 一句话总答，UI 和文档共用。 */
    public static String quickAnswer() {
        return "HTML 只是「零依赖、一定跑得起来」的默认示例，不是限制。\n\n"
             + "隧道转发的是端口，不是文件：后端用 Python / Node / Go / Java / C / C++ /\n"
             + "PHP / Rust… 任意语言写都行，只要它监听 127.0.0.1:某个端口，\n"
             + "把同一个端口填进 ChmlFrp / Cpolar 隧道配置即可发到公网。\n\n"
             + "本 App 内置只有两样：静态 HTTP 服务 MiniWeb，和 /system/bin/sh。\n"
             + "它不内置 Python / JVM / Go / C 编译器，也不跑 Docker、MySQL、Redis。\n"
             + "「外部服务接入」就是给这类后端用的：填端口 → 探测 → 生成隧道片段。";
    }

    /** 生成扫描报告。 */
    public static String report(File dir, List<Hit> hits) {
        StringBuilder b = new StringBuilder();
        b.append("站点目录扫描 · ").append(dir == null ? "—" : dir.getAbsolutePath()).append("\n\n");
        b.append(quickAnswer()).append("\n\n── 识别结果 ──\n");
        if (hits.isEmpty()) {
            b.append("（空目录或没有可识别的源码 / 工程文件）\n");
        } else {
            for (Hit h : hits) b.append(h.line()).append('\n');
        }
        b.append("\n── 通用三步 ──\n")
         .append("1. 让后端在任意地方跑起来，并监听一个本机端口（例：8000）\n")
         .append("2. 用「外部服务接入」探测这个端口，确认本机 http://127.0.0.1:8000 能打开\n")
         .append("3. 把 8000 填进隧道配置（ChmlFrp frpc.ini / Cpolar cpolar.yml）→ 启动 → 拿公网地址\n\n")
         .append("── 本 App 能直接跑的 ──\n")
         .append("· 静态站：HTML / CSS / JS / 图片 / 字体（MiniWeb）\n")
         .append("· sh 脚本：代码速跑、/api/run（10 秒超时、需 token、默认关闭）\n")
         .append("· 外部已监听的任意端口：只做转发与地址展示\n");
        return b.toString();
    }

    /** 按语言给具体方案（详情页用）。 */
    public static String guide(String key) {
        String k = key == null ? "" : key;
        String base = "通用：后端自己监听 127.0.0.1:端口 → 外部服务接入探测 → 隧道填同一端口。\n\n";
        if (k.equals(".py") || k.startsWith("requirements") || k.startsWith("pyproject")) {
            return base + "Python：\n"
                 + "  · 手机：Termux 里 pkg install python && uvicorn main:app --host 127.0.0.1 --port 8000\n"
                 + "  · 电脑/服务器：python -m http.server 8000（静态）或 flask/uvicorn/django\n"
                 + "  · 本 App：不能 import / 不能 pip；只负责把 8000 转发出去\n"
                 + "  · 想在本机勉强跑：/api/run 只能调 sh，sh 里可 `exec /绝对路径/python ...`，\n"
                 + "    前提是设备里真有这个可执行文件且 App 有权限访问（不承诺）";
        }
        if (k.equals("package.json") || k.equals(".mjs") || k.equals(".ts") || k.equals(".js")) {
            return base + "Node.js / TS：\n"
                 + "  · 手机：Termux 装 node，npm install && npm start，监听 127.0.0.1:3000\n"
                 + "  · 电脑/服务器：同样监听端口即可\n"
                 + "  · 本 App：不内置 Node；纯前端 .js 可以由 MiniWeb 静态托管给浏览器执行\n"
                 + "  · 判断是前端还是后端：看 package.json 里有没有 express/fastify/koa 等依赖";
        }
        if (k.equals(".go") || k.equals("go.mod")) {
            return base + "Go：\n"
                 + "  · 交叉编译：GOOS=linux GOARCH=arm64 CGO_ENABLED=0 go build -o server .\n"
                 + "  · 把生成的 ELF 放进设备、chmod +x，用 sh 起它并监听 127.0.0.1:8080\n"
                 + "  · 然后隧道填 8080。App 不内置 Go 工具链，编译要在电脑/Termux 完成";
        }
        if (k.equals(".c") || k.equals(".cpp") || k.equals(".cc") || k.equals(".h")
                || k.startsWith("CMake") || k.equals("Makefile")) {
            return base + "C / C++：\n"
                 + "  · 用 Android NDK 的 clang 交叉编译成 aarch64-linux-android ELF\n"
                 + "  · 需要目标机 ABI 匹配（主包只带 arm64）；静态链接更省事\n"
                 + "  · 编译产物放到设备可执行目录、chmod +x，监听端口后转发\n"
                 + "  · App 不内置编译器，也不下载二进制";
        }
        if (k.equals(".java") || k.equals(".kt") || k.equals(".jar") || k.equals(".class")
                || k.equals(".war") || k.equals("pom.xml") || k.equals("build.gradle")) {
            return base + "Java / Kotlin：\n"
                 + "  · Android 没有标准 JVM，`java -jar` 不能直接跑\n"
                 + "  · 推荐：放电脑 / 服务器 / 容器里跑（Spring Boot 内嵌 Tomcat 监听 8080）\n"
                 + "  · 或改写成 Android 原生代码重新打包；jar 需转 dex 才能被 ART 加载\n"
                 + "  · 隧道填后端监听的端口即可，App 不做字节码转换";
        }
        if (k.equals(".php") || k.equals(".rb") || k.equals(".cs") || k.equals(".rs")) {
            return base + "PHP / Ruby / C# / Rust：\n"
                 + "  · 都需要对应运行时或交叉编译产物，App 不内置\n"
                 + "  · Rust 可交叉编译 aarch64-linux-android ELF 后本机跑\n"
                 + "  · 其余放外部主机起服务，隧道转发端口";
        }
        if (k.equals(".sh")) {
            return "Shell 是本 App 唯一能直接执行的脚本：\n"
                 + "  · 代码速跑：写 sh → 运行 → 看 stdout（10 秒超时、32KB 上限）\n"
                 + "  · /api/run：默认关闭，开启后必须带一次性 token，且仅本机可访问\n"
                 + "  · 可以做「胶水」：用 sh 启动设备上已有的可执行文件，再让隧道转发它的端口\n"
                 + "  · 不提权、不 su、不联网下载二进制；权限就是本 App 自己的权限";
        }
        if (k.equals(".html") || k.equals(".htm") || k.equals(".css")) {
            return "静态前端：MiniWeb 直接托管，不用任何后端。\n\n"
                 + "  · 起本地站点 → 本机预览 http://127.0.0.1:8089/\n"
                 + "  · 编辑 index.html / style.css，保存即生效\n"
                 + "  · 需要动态接口时：外部起一个后端监听别的端口，前端 fetch 那个端口\n"
                 + "    （注意跨域与「公网访问时浏览器能否直连本机端口」，通常让后端同时提供页面）";
        }
        return base + "该类型没有内置运行时；按上面通用三步走即可。\n"
             + "识别只是判断「这是什么工程」，不会也不能替你编译或执行。";
    }

    /** 详情页语言列表。 */
    public static String[] keys() {
        return new String[]{".html", ".py", "package.json", ".go", ".java", ".c",
                ".cpp", ".rs", ".php", ".sh", "requirements.txt", "go.mod",
                "pom.xml", "CMakeLists.txt", "Dockerfile"};
    }
    public static String label(String key) {
        if (key.startsWith("requirements")) return "Python（requirements.txt）";
        if (key.equals("package.json")) return "Node.js（package.json）";
        if (key.equals("go.mod")) return "Go（go.mod）";
        if (key.equals("pom.xml")) return "Java / Maven";
        if (key.equals("CMakeLists.txt")) return "C / C++（CMake）";
        if (key.equals("Dockerfile")) return "Docker 容器";
        return key;
    }
}
