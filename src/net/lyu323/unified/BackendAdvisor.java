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
        public String line() { return ""; }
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
    public static List<Hit> scan(File dir) { return java.util.Collections.emptyList(); }

    /** 一句话总答，UI 和文档共用。 */
    public static String quickAnswer() { return ""; }

    /** 生成扫描报告。 */
    public static String report(File dir, List<Hit> hits) { return ""; }

    /** 按语言给具体方案（详情页用）。 */
    public static String guide(String key) { return ""; }

    /** 详情页语言列表。 */
    public static String[] keys() { return new String[0]; }
    public static String label(String key) { return ""; }
}
