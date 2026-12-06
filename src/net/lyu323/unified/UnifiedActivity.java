package net.lyu323.unified;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.content.res.ColorStateList;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import net.lyu323.unified.chm.ApkDownloader;
import net.lyu323.unified.chm.ApkProvider;
import net.lyu323.unified.chm.Disclaimer;
import net.lyu323.unified.chm.FrpService;
import net.lyu323.unified.chm.QqHelper;
import net.lyu323.unified.chm.UpdateChecker;
import net.lyu323.unified.cpo.CpolarService;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 统一隧道启动器 v4.0.1 · 唯一 LAUNCHER。
 *
 * v4.0.1 重点：
 *  · 修「启动隧道就闪退」：根因是 CpolarService 在通知构建（主线程）里
 *    同步 GET 127.0.0.1:4040 → NetworkOnMainThreadException。已改为读轮询缓存，
 *    两个 Service 的通知 / 前台启动全部加兜底，并接入 CrashLog 全局异常记录。
 *  · 启动前先跑 EnginePrecheck，不通过给原因，不再「一点就黑屏」。
 *  · UI 重做：状态灯、引擎卡、本机环境、崩溃条、日志中心、安全模式、可跳过的 3D。
 *  · 两个引擎的日志拆成 runtime_chm.log / runtime_cpo.log，不再互相覆盖。
 *
 * 两套原控制台（chm 37 类 / cpo 40 类）依旧原样保留，进哪个就是哪个 App 的完整 UI。
 */
public class UnifiedActivity extends Activity {

    public static final String REPO = "lyu323/unified-launcher";
    public static final String REPO_URL = "https://github.com/" + REPO;
    public static final String VERSION = BuildInfo.VERSION;
    private static final String CHM_REPO = "https://github.com/lyu323/chmlfrp-launcher";
    private static final String CPO_REPO = "https://github.com/lyu323/cpolar-launcher";

    private SharedPreferences sp;
    /** v4.0.6：统一壳强调色（4 色可选），影响主按钮 / 卡片描边 / 版本 chip / 启动舞台。 */
    private static int ACCENT = Design.ACCENT;   // v4.1.0：由 Design 统一色板提供
    private static final int[] ACCENTS = Design.ACCENTS;
    private static final String[] ACCENT_NAMES = Design.ACCENT_NAMES;
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView chmState, cpoState, chmDetail, cpoDetail, crashBar;
    private View chmDot, cpoDot, headDot;
    private LinearLayout root, crashHolder;
    /** v4.2.0：4 Tab 页面骨架（顶部 AppBar + 4 页 + 底部 NavBar）。 */
    private UiFrame.Frame uiFrame;
    private TextView appBarSub, appBarTitle;
    /** v4.1.0：状态总览的值 + 下一步建议；v4.2.0 增加公网网址行。 */
    private TextView ovSite, ovTunnel, ovPort, ovProto, ovNext, ovPublic;
    /** v4.2.0：公网地址卡（大卡，点按复制 / 打开 / 分享）。 */
    private TextView pubTitle, pubBody, pubHint;
    private android.content.BroadcastReceiver stateReceiver;
    private Runnable deployTicker;
    private int refreshTick = 0;
    private Runnable statsTicker;
    private final Runnable refresher = new Runnable() {
        @Override public void run() {
            LiveState.tick();
            refreshStates();
            refreshOverview();          // v4.1.0：修「明明运行了却不显示」
            // v4.2.0：公网地址每 10 秒（5 个 tick）异步刷新一次，不阻塞主线程
            refreshTick++;
            if (refreshTick % 5 == 0) refreshPublicUrls();
            h.postDelayed(this, 2000);
        }
    };

    private SharedPreferences prefs() { return getSharedPreferences("unified", Context.MODE_PRIVATE); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        CrashLog.install(this);            // 必须第一行：捕获后续所有异常
        sp = prefs();
        applyAccent();
        UiPrefs.load(sp);       // v4.0.10：字号 / 密度 / 动效，一处设置全 App 生效
        migrateLegacyLog();

        // v4.2.0：外层 FrameLayout 保留给启动动画叠加；内容由 UiFrame 管
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Design.BG);
        contentFrame = frame;
        uiFrame = UiFrame.build(this, new UiFrame.OnTab() {
            @Override public void onTab(int index) { switchTab(index); }
        }, GlassDock.quickPlus(this,
                new String[]{"🚀  一键部署", "🩺  访问排障", "📦  下载中心",
                             "💻  多语言终端 / 扩展包", "🫧  液态玻璃底栏参数"},
                new Runnable[]{
                    new Runnable() { @Override public void run() { deployHub(); } },
                    new Runnable() { @Override public void run() { accessDoctor(); } },
                    new Runnable() { @Override public void run() { downloadHub(); } },
                    new Runnable() { @Override public void run() {
                        LangTerminal.show(UnifiedActivity.this); } },
                    new Runnable() { @Override public void run() {
                        GlassDock.showSettings(UnifiedActivity.this, null); } }
                }));
        frame.addView(uiFrame.root,
                new FrameLayout.LayoutParams(MATCH, MATCH));
        setContentView(frame);

        buildUi();
        refreshPublicUrls();
        // v4.0.9：首次启动给 4 步引导，之后可从首屏 / 底部随时再看
        h.post(new Runnable() {
            @Override public void run() {
                if (!sp.getBoolean("onboarded_v409", false)) onboarding(0);
            }
        });
        // v4.0.6 启动顺序（用户反馈）：打开 App 第一眼应该是 3D 品牌动画，
        // 不是一张免责声明弹窗。现在：
        //   全新安装 → 3D 播完并完全移除 → 再弹免责声明 → 同意 → 主界面
        //   已同意   → 3D 播完 → 直接主界面
        // 两者全程零重叠，也不会有 v4.0.4 那种黑色残留层。
        if (!sp.getBoolean("disclaimerAgreed", false)) {
            maybePlaySplash(new Runnable() {
                @Override public void run() {
                    if (!isFinishing() && !isDestroyed()
                            && !sp.getBoolean("disclaimerAgreed", false)) showDisclaimer();
                }
            });
        } else {
            maybePlaySplash(null);
        }
        // v4.1.0：接收独立控制台 APK 的跨进程状态广播（RECEIVER_EXPORTED 才能收跨应用）
        try {
            stateReceiver = new android.content.BroadcastReceiver() {
                @Override public void onReceive(Context ctx, Intent i) {
                    if (i == null || !LiveState.ACTION.equals(i.getAction())) return;
                    LiveState.onState(i.getStringExtra(LiveState.EXTRA_ENGINE),
                            i.getBooleanExtra(LiveState.EXTRA_RUNNING, false),
                            i.getStringExtra(LiveState.EXTRA_FROM));
                    refreshStates(); refreshOverview();
                }
            };
            android.content.IntentFilter f =
                    new android.content.IntentFilter(LiveState.ACTION);
            if (Build.VERSION.SDK_INT >= 33)
                registerReceiver(stateReceiver, f, Context.RECEIVER_EXPORTED);
            else
                registerReceiver(stateReceiver, f);
        } catch (Throwable t) { CrashLog.record(this, "stateReceiver", t); }
        h.post(refresher);
        h.postDelayed(new Runnable() { @Override public void run() { autoCheck(); } }, 3200);
        refreshStates(); refreshOverview();
    }

    /**
     * v4.0.6：3D 启动层唯一入口。
     * 容器 UnionSplash 会自行移除（含超时看门狗）；播完回调 afterSplash，
     * 首次启动用它来弹免责声明，保证「3D 一定在声明之前」。
     * 关掉特效 / 低端机时也会执行 afterSplash，流程不会断。
     */
    private void maybePlaySplash(final Runnable afterSplash) {
        try {
            if (!sp.getBoolean("fx3d", true) || lowEnd() || contentFrame == null) {
                if (afterSplash != null) h.postDelayed(afterSplash, 120L);
                return;
            }
            h.postDelayed(new Runnable() {
                @Override public void run() {
                    try {
                        if (isFinishing() || isDestroyed()) {
                            if (afterSplash != null) afterSplash.run();
                            return;
                        }
                        if (contentFrame != null)
                            contentFrame.addView(new UnionSplash(UnifiedActivity.this,
                                    afterSplash, splashStyle(), splashMs(), ACCENT),
                                    new FrameLayout.LayoutParams(MATCH, MATCH));
                        else if (afterSplash != null) afterSplash.run();
                    } catch (Throwable t) {
                        CrashLog.record(UnifiedActivity.this, "maybePlaySplash", t);
                        if (afterSplash != null) afterSplash.run();
                    }
                }
            }, 60L);
        } catch (Throwable t) {
            CrashLog.record(this, "maybePlaySplash", t);
            if (afterSplash != null) afterSplash.run();
        }
    }

    @Override protected void onResume() {
        super.onResume(); refreshStates(); refreshOverview(); refreshCrashBar();
        refreshPublicUrls();
    }
    @Override protected void onDestroy() {
        h.removeCallbacks(refresher);
        if (deployTicker != null) h.removeCallbacks(deployTicker);
        if (statsTicker != null) h.removeCallbacks(statsTicker);
        if (stateReceiver != null) try { unregisterReceiver(stateReceiver); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    /** v4.0.5：内容根容器，免责声明同意后补播 3D 用（避免 findViewById 强转风险）。 */
    private FrameLayout contentFrame;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    // ============================================================ UI

    /**
     * 【v4.2.0】UI 架构重做。
     *
     * 原来所有内容塞进一个长 ScrollView：品牌条 + 状态卡 + 5 个行动卡 +
     * 常用工具 + 引擎总览 + 本机环境 + 本地建站 + 27 个折叠按钮 = 一屏滚不到底。
     * 现在拆成 4 个 Tab，每页只有一件事：
     *   首页  → 公网地址 + 当前状态 + 3 个主行动
     *   站点  → 站点 / 文件 / 后端识别 / 外部服务接入
     *   工具  → 引擎 / 诊断 / 外观 / 更多（分组折叠）
     *   关于  → 版本 / 仓库 / 免责 / 引导
     *
     * 切页只切 visibility，不重建 View，计时器与输入内容都不会丢。
     */
    private void buildUi() {
        buildAppBar();
        buildHomePage(uiFrame.page(UiFrame.TAB_HOME));
        buildSitePage(uiFrame.page(UiFrame.TAB_SITE));
        buildToolsPage(uiFrame.page(UiFrame.TAB_TOOLS));
        buildAboutPage(uiFrame.page(UiFrame.TAB_ABOUT));
        int last = sp.getInt("lastTab", UiFrame.TAB_HOME);
        NavBar.setBadge(uiFrame.items[UiFrame.TAB_SITE], "新");  // 本轮新增后端识别 / 外部接入
        uiFrame.select(last);
        refreshCrashBar();
        refreshStates();
        refreshOverview();
        refreshPublicCard();
    }

    /** 顶部 AppBar：标题 + 版本 chip + 状态点 + 随页面变化的副标题。 */
    private void buildAppBar() {
        LinearLayout a = uiFrame.appBarSlot;
        a.removeAllViews();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        headDot = dot(Design.OK, dp(9));
        row.addView(headDot, new LinearLayout.LayoutParams(dp(9), dp(9)));
        appBarTitle = text("统一隧道", 21, Design.TEXT, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        tlp.leftMargin = dp(10);
        row.addView(appBarTitle, tlp);
        row.addView(chip("v" + VERSION, ACCENT, Design.BG));
        TextView more = text("⋯", 20, Design.FAINT, true);
        more.setPadding(dp(12), 0, 0, 0);
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { uiFrame.select(UiFrame.TAB_ABOUT); }
        });
        row.addView(more);
        a.addView(row);
        appBarSub = text("", 11, Design.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(MATCH, WRAP);
        slp.topMargin = dp(3);
        a.addView(appBarSub, slp);
        pulse(headDot);
    }

    private void switchTab(int i) {
        sp.edit().putInt("lastTab", i).apply();
        String[] subs = {
            "一眼看清公网地址与运行状态",
            "静态站 · 脚本 · 任意语言后端接入",
            "诊断 / 外观 / 引擎 / 更多（按需展开）",
            "版本 · 源码 · 免责 · 新手引导"
        };
        if (appBarSub != null && i < subs.length) appBarSub.setText(subs[i]);
        if (i == UiFrame.TAB_SITE) NavBar.setBadge(uiFrame.items[UiFrame.TAB_SITE], null);
        refreshOverview();
    }

    /** 首页：只有 3 类信息，不再堆按钮。 */
    private void buildHomePage(LinearLayout p) {
        p.removeAllViews();
        p.addView(UiFrame.pageTitle(this, "首页"), lp(0, 2));
        p.addView(UiFrame.pageSub(this, "公网地址 · 当前状态 · 三个主行动"), lp(0, 4));

        // ① 公网地址大卡（需求 2）
        p.addView(publicUrlCard(), lp(0, 16));
        // ② 当前状态
        p.addView(statusOverview(), lp(0, 12));
        // ③ 三个主行动
        p.addView(UiFrame.groupTitle(this, "开始使用"), lp(0, 18));
        p.addView(actionRow("🚀", "一键启动", "预检 → 起站点 → 配隧道", new View.OnClickListener() {
            @Override public void onClick(View v) { quickStart(); }
        }));
        p.addView(actionRow("🌐", "本地建站", "启动 / 预览 / 编辑 / 模板", new View.OnClickListener() {
            @Override public void onClick(View v) { uiFrame.select(UiFrame.TAB_SITE); }
        }));
        p.addView(actionRow("🩺", "访问排障", "页面不存在 / 证书报错 / 502", new View.OnClickListener() {
            @Override public void onClick(View v) { accessDoctor(); }
        }));
        TextView jump = text("更多工具与设置  ›", 12, Design.ACCENT, true);
        jump.setPadding(0, dp(12), 0, dp(4));
        jump.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { uiFrame.select(UiFrame.TAB_TOOLS); }
        });
        p.addView(jump);

        crashHolder = new LinearLayout(this);
        crashHolder.setOrientation(LinearLayout.VERTICAL);
        p.addView(crashHolder, lp(0, 12));
        p.addView(text("公网可用性由 ChmlFrp / Cpolar 官方决定；本 App 不提供任何服务器、节点或证书",
                10, Design.FAINT, false), lp(0, 16));
    }

    /** 站点页：本地站 + 后端语言识别 + 外部服务接入（需求 4 / 5）。 */
    private void buildSitePage(LinearLayout p) {
        p.removeAllViews();
        p.addView(UiFrame.pageTitle(this, "站点与后端"), lp(0, 2));
        p.addView(UiFrame.pageSub(this, "HTML 只是默认示例；任意语言后端都能经端口转发"), lp(0, 4));

        p.addView(UiFrame.groupTitle(this, "本地站点"), lp(0, 18));
        LinearLayout c1 = card();
        c1.addView(menuRow("🚀  一键部署（启动 / 停止 / 预览）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { deployHub(); }
        }));
        c1.addView(menuRow("📁  站点文件（浏览 / 新建 / 复制路径）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { siteFiles(); }
        }));
        c1.addView(menuRow("✏️  编辑 index.html", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { siteEditor("index.html"); }
        }));
        c1.addView(menuRow("📑  站点模板库（4 套零依赖页面）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { templatesHub(); }
        }));
        c1.addView(menuRow("🌐  状态与访问日志", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { siteStatus(); }
        }));
        c1.addView(menuRow("🔢  端口速查 / 改端口", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { portCheatSheet(); }
        }));
        p.addView(c1, lp(0, 8));
        p.addView(siteStatsCard(), lp(0, 12));

        p.addView(UiFrame.groupTitle(this, "后端 · 不只 HTML"), lp(0, 20));
        LinearLayout c2 = card();
        c2.addView(menuRow("🧠  扫描站点：识别后端语言与工程类型", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { backendHub(); }
        }));
        c2.addView(menuRow("📖  为什么是 HTML？别的语言怎么跑", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { backendGuide(".html"); }
        }));
        c2.addView(menuRow("🔌  外部服务接入（任意语言后端填端口）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { externalServiceHub(); }
        }));
        c2.addView(menuRow("💻  代码速跑 / 脚本运行器（sh）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { snippetRunner(); }
        }));
        p.addView(c2, lp(0, 8));
        p.addView(tip("关键：隧道转发的是「本机端口」，不是文件。后端用任何语言写、"
                + "跑在手机 / Termux / 局域网电脑 / 服务器都行，只要监听一个本机端口，"
                + "把同一端口填进隧道配置即可。本 App 不内置 Python / JVM / Go / C 编译器。", 0), lp(0, 10));

        p.addView(UiFrame.groupTitle(this, "创意工具"), lp(0, 20));
        LinearLayout c3 = card();
        c3.addView(menuRow("🔎  本机端口速扫（一次扫常用端口）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { portScanHub(); }
        }));
        c3.addView(menuRow("📤  分享 / 复制当前公网地址", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { sharePublicUrl(); }
        }));
        c3.addView(menuRow("📋  复制隧道配置片段", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy("统一隧道 隧道配置片段",
                        DeployStore.tunnelSnippets(DeployStore.port(UnifiedActivity.this)));
            }
        }));
        c3.addView(menuRow("⚙️  部署设置（端口 / 目录 / 开关）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { deploySettings(); }
        }));
        p.addView(c3, lp(0, 8));
    }

    /** 工具页：引擎 + 环境 + 三个分组折叠（不再 27 个按钮平铺）。 */
    private void buildToolsPage(LinearLayout p) {
        p.removeAllViews();
        p.addView(UiFrame.pageTitle(this, "工具"), lp(0, 2));
        p.addView(UiFrame.pageSub(this, "按需展开，默认收起，首屏不再被按钮淹没"), lp(0, 4));

        p.addView(UiFrame.groupTitle(this, "引擎总览"), lp(0, 18));
        p.addView(engineCard(true), lp(0, 8));
        p.addView(engineCard(false), lp(0, 8));
        LinearLayout both = new LinearLayout(this);
        both.setOrientation(LinearLayout.HORIZONTAL);
        both.addView(btn("▶  全部启动", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { precheckThenStart(-1); }
        }), new LinearLayout.LayoutParams(0, dp(44), 1));
        both.addView(btn("■  全部停止", 2, new View.OnClickListener() {
            @Override public void onClick(View v) { stopAll(); }
        }), new LinearLayout.LayoutParams(0, dp(44), 1));
        p.addView(both, lp(0, 8));
        p.addView(tip("两个引擎可同时运行：服务、通知渠道、通知 ID、配置与令牌各自隔离。", 0), lp(0, 8));

        p.addView(UiFrame.groupTitle(this, "本机环境"), lp(0, 18));
        p.addView(envCard(), lp(0, 8));

        // 三个分类，各自独立折叠（原来是 27 项一个大折叠）
        p.addView(foldGroup(p, "toolDiag", "诊断与自检", new String[]{
            "🔍  启动前预检（两个引擎）", "📄  日志中心（运行 + 崩溃）",
            "🛡  安全模式（关 3D / 关面板字段 / 关守护）", "🧪  通知体检",
            "🧩  冲突自检报告（sp / 通知 / 日志）", "📱  设备兼容报告 / 导入内核",
            "🔍  版本与包型自检（自动识别）", "🧩  引擎能力对比 / 详情",
            "💾  复制脱敏配置摘要", "📶  连接测试 · 延迟 / 抖动评级",
            "📈  延迟趋势 / 迷你波形", "🩺  运行健康分（0~100）",
            "📸  配置快照 / 一键回滚", "📦  存储占用 / 内核管理",
            "🔬  Cpolar 内核体检 / 架构"
        }, new Runnable[]{
            new Runnable() { @Override public void run() { showBothPrecheck(); } },
            new Runnable() { @Override public void run() { logCenter(); } },
            new Runnable() { @Override public void run() { safeMode(); } },
            new Runnable() { @Override public void run() { notifySelfTest(); } },
            new Runnable() { @Override public void run() { conflictAudit(); } },
            new Runnable() { @Override public void run() { compatReport(); } },
            new Runnable() { @Override public void run() { versionScanSheet(); } },
            new Runnable() { @Override public void run() { engineCompare(); } },
            new Runnable() { @Override public void run() { copy("统一隧道 配置摘要", configDigest()); } },
            new Runnable() { @Override public void run() { connectionTest(); } },
            new Runnable() { @Override public void run() { latencyTrend(); } },
            new Runnable() { @Override public void run() { healthScore(); } },
            new Runnable() { @Override public void run() { snapshots(); } },
            new Runnable() { @Override public void run() { storageInfo(); } },
            new Runnable() { @Override public void run() { kernelCheck(); } }
        }), lp(0, 14));

        p.addView(foldGroup(p, "toolLook", "外观与偏好", new String[]{
            "💻  多语言终端（切换 / 运行 / 装库）",
            "🫧  液态玻璃底栏（五件事 / 参数面板）",
            "🎨  外观与易用性（字号 / 密度 / 动效）", "🎬  启动动画（样式 · 时长 · 跳过）",
            "🎨  强调色（4 色主题）", "✨  3D 启动特效 / 动画设置",
            "🕘  本机使用记录", "📋  设置备份 / 恢复", "🔋  电池优化 / 权限引导",
        "🫧  液态玻璃底栏参数（长按底栏也可打开）"
        }, new Runnable[]{
            new Runnable() { @Override public void run() {
                LangTerminal.show(UnifiedActivity.this); } },
            new Runnable() { @Override public void run() {
                GlassDock.showSettings(UnifiedActivity.this, null); } },
            new Runnable() { @Override public void run() { appearanceHub(); } },
            new Runnable() { @Override public void run() { splashSettings(); } },
            new Runnable() { @Override public void run() { accentSheet(); } },
            new Runnable() { @Override public void run() { splashSettings(); } },
            new Runnable() { @Override public void run() { usageHub(); } },
            new Runnable() { @Override public void run() { backupHub(); } },
            new Runnable() { @Override public void run() { battery(); } },
            new Runnable() { @Override public void run() {
                GlassDock.showSettings(UnifiedActivity.this, null); } }
        }), lp(0, 14));

        p.addView(foldGroup(p, "toolAbout", "版本与关于", new String[]{
            "🌐  线上版本核对（直开 GitHub 源码）", "🕘  版本历史 · 归档下载",
            "🔄  检查更新 · GitHub", "🔗  三个开源仓库",
            "🛡  免责声明 / 域名清单", "✉  联系作者 / 加 QQ 好友",
            "📋  复制脱敏运行诊断", "❓  新手引导 / 常见问题"
        }, new Runnable[]{
            new Runnable() { @Override public void run() { onlineVersionCheck(); } },
            new Runnable() { @Override public void run() { versionHistory(); } },
            new Runnable() { @Override public void run() { checkUpdate(); } },
            new Runnable() { @Override public void run() { repos(); } },
            new Runnable() { @Override public void run() { showDisclaimer(); } },
            new Runnable() { @Override public void run() { openQq(); } },
            new Runnable() { @Override public void run() { copy("统一隧道 运行诊断", diagnostics()); } },
            new Runnable() { @Override public void run() { onboarding(0); } }
        }), lp(0, 14));
    }

    /** 一个可折叠分组：标题按钮 + 行式菜单；展开状态按 key 各自记忆。 */
    private View foldGroup(LinearLayout parent, final String key, String title,
                           String[] labels, final Runnable[] acts) {
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        LinearLayout inner = card();
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            inner.addView(menuRow(labels[i], 1, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (acts[idx] != null) acts[idx].run();
                }
            }));
        }
        body.addView(inner, lp(0, 6));

        final boolean open = sp.getBoolean(key, false);
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        final android.widget.Button toggle = (android.widget.Button)
                btn((open ? "▲  " : "▼  ") + title + "（" + labels.length + "）", 1, null);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = body.getVisibility() == View.GONE;
                body.setVisibility(now ? View.VISIBLE : View.GONE);
                toggle.setText((now ? "▲  " : "▼  ") + title + "（" + acts.length + "）");
                sp.edit().putBoolean(key, now).apply();
            }
        });
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(toggle);
        wrap.addView(body);
        return wrap;
    }

    /** 关于页：只放版本 / 源码 / 引导 / 免责，信息密度低。 */
    private void buildAboutPage(LinearLayout p) {
        p.removeAllViews();
        p.addView(UiFrame.pageTitle(this, "关于"), lp(0, 2));
        p.addView(UiFrame.pageSub(this, BuildInfo.engineLine()), lp(0, 4));

        LinearLayout c = card();
        c.addView(text("统一隧道启动器  v" + BuildInfo.VERSION, 15, Design.TEXT, true));
        c.addView(text("versionCode " + BuildInfo.VERSION_CODE
                + " · " + getPackageName(), 11, Design.MUTED, false), lp(0, 4));
        c.addView(text("ChmlFrp 控制台 v" + net.lyu323.unified.chm.EngineInfo.VERSION
                + " · Cpolar 控制台 v" + net.lyu323.unified.cpo.EngineInfo.VERSION,
                11, Design.MUTED, false), lp(0, 2));
        c.addView(text("四 Tab 架构 · Aurora 2 色板 · 纯代码绘制 · 零第三方 UI 依赖",
                11, Design.INFO, false), lp(0, 8));
        p.addView(c, lp(0, 16));

        p.addView(UiFrame.groupTitle(this, "源码与版本"), lp(0, 18));
        LinearLayout c2 = card();
        c2.addView(menuRow("🌐  线上版本核对（直开 GitHub 源码）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { onlineVersionCheck(); }
        }));
        c2.addView(menuRow("🔗  三个开源仓库", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { repos(); }
        }));
        c2.addView(menuRow("📦  全版本下载中心（5 个 APK）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { downloadHub(); }
        }));
        c2.addView(menuRow("🔄  检查更新 · GitHub", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { checkUpdate(); }
        }));
        p.addView(c2, lp(0, 8));

        p.addView(UiFrame.groupTitle(this, "使用与边界"), lp(0, 18));
        LinearLayout c3 = card();
        c3.addView(menuRow("❓  新手引导（5 步）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { onboarding(0); }
        }));
        c3.addView(menuRow("🛡  免责声明 / 域名清单", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { showDisclaimer(); }
        }));
        c3.addView(menuRow("✉  联系作者 / 加 QQ 好友", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { openQq(); }
        }));
        p.addView(c3, lp(0, 8));
        p.addView(tip("本 App 只是本地启动器：不提供服务器、节点、域名、证书，"
                + "不承诺 7×24 保活；公网可用性由 ChmlFrp / Cpolar 官方决定。", 0), lp(0, 14));
    }

    // ---------------------------------------------------------------- 公网地址卡（需求 2）
    private View publicUrlCard() {
        LinearLayout c = card();
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        pubTitle = text("公网地址", 14, Design.TEXT, true);
        top.addView(pubTitle, new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView refresh = text("⟳  刷新", 11, Design.ACCENT, true);
        refresh.setPadding(dp(10), dp(4), dp(4), dp(4));
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { refreshPublicUrls(); toast("正在读取公网地址…"); }
        });
        top.addView(refresh);
        c.addView(top);

        pubBody = text("读取中…", 13, Design.MUTED, true);
        pubBody.setLineSpacing(dp(3), 1f);
        pubBody.setPadding(0, dp(10), 0, dp(2));
        c.addView(pubBody);
        pubHint = text(PublicUrl.note(), 10, Design.FAINT, false);
        pubHint.setLineSpacing(dp(2), 1f);
        c.addView(pubHint, lp(0, 6));

        LinearLayout acts = new LinearLayout(this);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        acts.addView(btn("📋  复制", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = PublicUrl.shareText();
                if (t.length() == 0) { toast("还没有公网地址"); return; }
                copy("统一隧道 公网地址", t);
            }
        }), new LinearLayout.LayoutParams(0, dp(40), 1));
        acts.addView(btn("🌐  打开", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String u = PublicUrl.firstUrl();
                if (u.length() == 0) { toast("还没有公网地址"); return; }
                if (!u.startsWith("http")) { toast("这是 " + u.split(":")[0] + " 地址，请用对应客户端连接"); return; }
                open(u);
            }
        }), new LinearLayout.LayoutParams(0, dp(40), 1));
        acts.addView(btn("📤  分享", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { sharePublicUrl(); }
        }), new LinearLayout.LayoutParams(0, dp(40), 1));
        c.addView(acts, lp(0, 10));
        return c;
    }

    /** 异步刷新三路来源，完成后原地更新大卡与状态卡。 */
    private void refreshPublicUrls() {
        PublicUrl.refreshAsync(this, new Runnable() {
            @Override public void run() {
                refreshPublicCard();
                refreshOverview();
            }
        });
    }

    private void refreshPublicCard() {
        if (pubBody == null) return;
        java.util.List<PublicUrl.Entry> l = PublicUrl.cached();
        if (l.isEmpty()) {
            pubBody.setText("○ 尚未获取到公网地址");
            pubBody.setTextColor(Design.WARN);
            pubTitle.setText("公网地址 · " + (LiveState.chmRunning(this) || LiveState.cpoRunning(this)
                    ? "隧道在跑，等控制台分配" : "隧道未运行"));
            return;
        }
        StringBuilder b = new StringBuilder();
        int shown = 0;
        for (PublicUrl.Entry e : l) {
            if (shown >= 3) { b.append("\n  … 还有 ").append(l.size() - shown).append(" 条"); break; }
            b.append("● ").append(e.url).append("\n    ").append(e.engine)
             .append(e.name.length() > 0 ? " · " + e.name : "")
             .append(e.local.length() > 0 ? " → " + e.local : "");
            if (shown < Math.min(3, l.size()) - 1) b.append('\n');
            shown++;
        }
        pubBody.setText(b.toString());
        pubBody.setTextColor(Design.OK);
        pubTitle.setText("公网地址 · " + l.size() + " 条");
    }

    private void sharePublicUrl() {
        String t = PublicUrl.shareText();
        if (t.length() == 0) { toast("还没有公网地址，先启动隧道并等它分配"); return; }
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, t);
            startActivity(Intent.createChooser(i, "分享公网地址"));
            UsageStore.add(this, "公网", "分享地址");
        } catch (Throwable t2) { copy("统一隧道 公网地址", t); toast("已复制地址"); }
    }

    // ---------------------------------------------------------------- 站点统计小卡
    private View siteStatsCard() {
        LinearLayout c = card();
        c.addView(text("站点实时统计", 13, Design.TEXT, true));
        final TextView v = text("", 11, Design.MUTED, false);
        c.addView(v, lp(0, 6));
        statsTicker = new Runnable() {
            @Override public void run() {
                MiniWebServer w = MiniWebServer.get();
                v.setText(w.isRunning()
                        ? "● 运行中 · 请求 " + w.hits() + " · 流量 "
                          + MiniWebServer.fmtSize(w.bytes()) + " · 错误 " + w.errors()
                          + " · " + w.localUrl()
                        : "○ 未运行 · 去「一键部署」启动本地站点");
                v.setTextColor(w.isRunning() ? Design.OK : Design.WARN);
                h.postDelayed(this, 2000);
            }
        };
        h.post(statsTicker);
        return c;
    }

    // ---------------------------------------------------------------- 后端语言识别（需求 5）
    private void backendHub() {
        Sheet s = sheet("后端语言识别与运行方案", "扫描站点目录 · 如实说明，不画饼");
        File dir = DeployStore.siteDir(this);
        final java.util.List<BackendAdvisor.Hit> hits = BackendAdvisor.scan(dir);
        s.box.addView(mono(BackendAdvisor.report(dir, hits), 10, Design.TEXT), lp(0, 4));
        s.box.addView(mono("按语言看具体方案", 11, Design.INFO), lp(0, 10));
        String[] keys = BackendAdvisor.keys();
        for (int i = 0; i < keys.length; i++) {
            final String k = keys[i];
            s.box.addView(btn("📖  " + BackendAdvisor.label(k), 1,
                    new View.OnClickListener() {
                @Override public void onClick(View v) { backendGuide(k); }
            }));
        }
        s.addButton("🔌  外部服务接入（填端口）", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { externalServiceHub(); }
        });
        s.addButton("关闭", 2, null);
        s.show();
        UsageStore.add(this, "后端", "扫描站点 · 命中 " + hits.size() + " 类");
    }

    private void backendGuide(final String key) {
        Sheet s = sheet("运行方案 · " + BackendAdvisor.label(key), "识别 ≠ 能在本 App 里跑");
        s.box.addView(mono(BackendAdvisor.quickAnswer(), 10, Design.MUTED), lp(0, 4));
        s.box.addView(mono("── " + BackendAdvisor.label(key) + " ──\n\n"
                + BackendAdvisor.guide(key), 11, Design.TEXT), lp(0, 10));
        s.addButton("🔌  外部服务接入", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { externalServiceHub(); }
        });
        s.addButton("💡  为什么是 HTML", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { backendGuide(".html"); }
        });
        s.addButton("关闭", 2, null);
        s.show();
        UsageStore.add(this, "后端", "查看方案 " + key);
    }

    /**
     * 外部服务接入：任意语言后端监听本机端口 → 探测 → 生成隧道片段。
     * 这是「别的语言后端怎么办」真正可落地的答案。
     */
    private void externalServiceHub() {
        Sheet s = sheet("外部服务接入", "任意语言后端 · 只转发端口，不需要 App 会跑它");
        s.box.addView(mono("后端（Python / Node / Go / Java / C / C++ / PHP / Rust…）\n"
                + "在手机 Termux、局域网电脑或服务器上跑起来，监听一个本机端口。\n"
                + "在这里填同一个端口 → 探测 → 一键生成隧道配置。", 11, Design.MUTED), lp(0, 4));

        final EditText ed = input("端口，如 8000", String.valueOf(sp.getInt("extPort", 8000)), false);
        ed.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        s.box.addView(mono("监听端口", 11, Design.INFO), lp(0, 12));
        s.box.addView(ed, lp(0, 3));
        final TextView res = mono("（还没探测）", 11, Design.OK);
        s.box.addView(mono("探测结果", 11, Design.INFO), lp(0, 12));
        s.box.addView(res, lp(0, 4));
        final TextView frag = mono("", 10, Design.MUTED);
        s.box.addView(mono("隧道配置片段（复制后粘进 frpc.ini / cpolar.yml）", 11, Design.INFO), lp(0, 12));
        s.box.addView(frag, lp(0, 4));

        s.addStickyButton("🔎  探测端口", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                final int p;
                try { p = Integer.parseInt(ed.getText().toString().trim()); }
                catch (Throwable t) { toast("请填 1~65535 的数字"); return; }
                if (p < 1 || p > 65535) { toast("端口范围 1~65535"); return; }
                sp.edit().putInt("extPort", p).apply();
                res.setText("探测中…（最多 1 秒）");
                new Thread(new Runnable() {
                    @Override public void run() {
                        final PortProbe.Result r = PortProbe.probe(p);
                        final String text = PortProbe.report(p, r)
                                + "\n\n" + (r.tcp
                                    ? "✅ 这个端口上有服务，可以填进隧道配置发到公网。"
                                    : "❌ 端口上没有服务；先让后端跑起来并监听它。");
                        final String snippet = DeployStore.tunnelSnippets(p);
                        h.post(new Runnable() {
                            @Override public void run() {
                                res.setText(text);
                                frag.setText(snippet);
                                UsageStore.add(UnifiedActivity.this, "外部服务",
                                        "探测 :" + p + (r.tcp ? " 通" : " 不通"));
                            }
                        });
                    }
                }, "ext-port-probe").start();
            }
        });
        s.addStickyButton("📋  复制隧道片段", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = frag.getText().toString();
                if (t.length() == 0) { toast("先点「探测端口」生成片段"); return; }
                copy("统一隧道 隧道配置片段", t);
            }
        });
        s.addStickyButton("🌐  浏览器打开本机", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { open("http://127.0.0.1:" + ed.getText().toString().trim() + "/"); }
                catch (Throwable t) { toast("请先填端口"); }
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
        UsageStore.add(this, "外部服务", "打开接入页");
    }

    /** 本机常用端口批量速扫（异步，每个 260ms 超时，串行避免占满线程）。 */
    private void portScanHub() {
        Sheet s = sheet("本机端口速扫", "一次扫常用端口 · 找出本机在跑的服务");
        final TextView out = mono("（还没扫描）", 11, Design.OK);
        s.box.addView(out, lp(0, 4));
        s.addStickyButton("🔎  开始扫描", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                out.setText("扫描中…（约 4 秒）");
                new Thread(new Runnable() {
                    @Override public void run() {
                        int[] ports = {80, 443, 3000, 4040, 5000, 5173, 8000,
                                8008, 8080, 8081, 8089, 8888, 9000, 9200, 11434};
                        final StringBuilder b = new StringBuilder("本机 127.0.0.1 开放端口\n\n");
                        int n = 0;
                        for (int p : ports) {
                            PortProbe.Result r = PortProbe.probe("127.0.0.1", p, 260);
                            if (r.tcp) {
                                b.append("● :").append(p).append("  ")
                                 .append(r.http ? "HTTP 有响应" : "TCP 可达（非 HTTP）")
                                 .append('\n');
                                n++;
                            }
                        }
                        if (n == 0) b.append("（没有发现开放端口）\n");
                        b.append("\n提示：ChmlFrp 常用管理口 9200 / Cpolar 4040；\n")
                         .append("MiniWeb 默认 8089；外部后端端口请填它自己监听的那个。");
                        final int cnt = n;
                        h.post(new Runnable() {
                            @Override public void run() {
                                out.setText(b.toString());
                                UsageStore.add(UnifiedActivity.this, "端口", "速扫命中 " + cnt);
                            }
                        });
                    }
                }, "port-scan").start();
            }
        });
        s.addStickyButton("📋  复制结果", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("统一隧道 端口速扫", out.getText().toString()); }
        });
        s.addButton("关闭", 2, null);
        s.show();
        UsageStore.add(this, "端口", "打开速扫");
    }


    private LinearLayout engineCard(final boolean chm) {
        LinearLayout c = card();
        c.setPadding(0, 0, 0, 0);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(14), dp(14), dp(14), dp(14));

        // 标题行：色点 + 名称 + 版本 chip
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        View d = dot(chm ? 0xFF66AFFF : 0xFF4ADE80, dp(11));
        top.addView(d, new LinearLayout.LayoutParams(dp(11), dp(11)));
        TextView n = text(chm ? "ChmlFrp 引擎" : "Cpolar 引擎", 18, Color.WHITE, true);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, WRAP, 1);
        nlp.leftMargin = dp(10); top.addView(n, nlp);
        top.addView(chip(chm ? BuildInfo.label("ChmlFrp") : BuildInfo.label("Cpolar"),
                chm ? 0xFF173B63 : 0xFF174A36,
                chm ? 0xFF9CCBFF : 0xFF9BE8B8));
        inner.addView(top);
        if (chm) chmDot = d; else cpoDot = d;

        // v4.0.7 UI：状态从裸文字改成圆角胶囊，运行中/未运行一眼可分
        TextView st = text("读取中…", 12, chm ? 0xFF8FC7FF : 0xFF8FE8B8, true);
        GradientDrawable stBg = new GradientDrawable();
        stBg.setColor(chm ? 0xFF173B63 : 0xFF174A36);
        stBg.setCornerRadius(dp(9));
        st.setBackground(stBg);
        st.setPadding(dp(10), dp(5), dp(10), dp(5));
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(WRAP, WRAP);
        stlp.topMargin = dp(10);
        inner.addView(st, stlp);
        TextView det = text("", 11, 0xFF8FA6BE, false);
        inner.addView(det, lp(0, 5));
        if (chm) { chmState = st; chmDetail = det; } else { cpoState = st; cpoDetail = det; }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, dp(44), 1.5f);
        row.addView(btn(chm ? "进 ChmlFrp 控制台" : "进 Cpolar 控制台", 0,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Transition.press(v, new Runnable() {
                            @Override public void run() { enterConsole(chm); }
                        });
                    }
                }), a);
        LinearLayout.LayoutParams bb = new LinearLayout.LayoutParams(0, dp(44), 1f);
        View b1 = btn("▶ 启动", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { precheckThenStart(chm ? 1 : 0); }
        });
        b1.setLayoutParams(bb); row.addView(b1);
        LinearLayout.LayoutParams cc = new LinearLayout.LayoutParams(dp(56), dp(44));
        View b2 = btn("⋯", 2, new View.OnClickListener() {
            @Override public void onClick(View v) { engineMore(chm); }
        });
        b2.setLayoutParams(cc); row.addView(b2);
        inner.addView(row, lp(0, 12));

        // v4.0.7 新功能：三个高频操作直接放卡片上，不用再点「⋯」翻菜单
        LinearLayout quick = new LinearLayout(this);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        quick.setPadding(0, dp(2), 0, 0);
        String[] qs = {"⚡ 预检启动", "📄 日志", "ℹ️ 详情"};
        for (int i = 0; i < qs.length; i++) {
            final int qi = i;
            View qb = btn(qs[i], 1, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (qi == 0) precheckThenStart(chm ? 1 : 0);
                    else if (qi == 1) logCenter(chm ? 1 : 2);
                    else engineDetail(chm);
                }
            });
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(0, dp(36), 1);
            qlp.leftMargin = dp(2); qlp.rightMargin = dp(2);
            qb.setLayoutParams(qlp);
            if (qb instanceof android.widget.Button) {
                ((android.widget.Button) qb).setTextSize(10.5f);
                ((android.widget.Button) qb).setSingleLine(true);
            }
            quick.addView(qb);
        }
        inner.addView(quick, lp(0, 6));

        // v4.0.8 UI-③：卡片顶部加一条渐变高光，运行状态更醒目
        View glow = new View(this);
        GradientDrawable gg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{chm ? 0xFF2E86FF : 0xFF22C9A0, 0x002E86FF});
        glow.setBackground(gg);
        inner.addView(glow, new LinearLayout.LayoutParams(MATCH, dp(2)));

        // 左侧色条
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        View bar = new View(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(chm ? 0xFF2E7BD6 : 0xFF23A56B);
        bg.setCornerRadii(new float[]{dp(14), dp(14), 0, 0, 0, 0, dp(14), dp(14)});
        bar.setBackground(bg);
        wrap.addView(bar, new LinearLayout.LayoutParams(dp(4), MATCH));
        wrap.addView(inner, new LinearLayout.LayoutParams(0, WRAP, 1));
        c.addView(wrap, new LinearLayout.LayoutParams(MATCH, WRAP));
        return c;
    }

    private LinearLayout envCard() {
        LinearLayout c = card();
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知";
        c.addView(kv("CPU / ABI", abi));
        c.addView(kv("系统", Build.MANUFACTURER + " " + Build.MODEL
                + " · Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")"));
        String libDir = getApplicationInfo().nativeLibraryDir;
        c.addView(kv("原生库目录", libDir));
        c.addView(kv("libfrpc.so", soInfo(new File(libDir, "libfrpc.so"))));
        c.addView(kv("libcpolar.so", soInfo(new File(libDir, "libcpolar.so"))));
        c.addView(kv("通知权限", notifyOk() ? "✓ 已授予" : "⚠ 未授予"));
        c.addView(kv("电池优化", batteryOk() ? "✓ 已加白名单" : "⚠ 未加白名单"));
        c.addView(kv("日志文件", "runtime_chm.log / runtime_cpo.log / crash.log（互不覆盖）"));
        KernelCompat.Result kr = KernelCompat.run(this);
        c.addView(kv("32 位兼容层", kr.abi32));
        c.addView(kv("ChmlFrp 内核", (kr.chm.ok ? "✓ " : "⚠ ") + kr.chm.detail));
        c.addView(kv("Cpolar 内核", (kr.cpo.ok ? "✓ " : "✗ ") + kr.cpo.detail));
        c.addView(kv("内核实测", KernelInspector.inspect(this).verdict));
        c.addView(kv("前台服务类型", "specialUse（SDK 34+ 已声明并授权）"));
        c.addView(kv("通知权限", notifyOk() ? "✓ 已授予" : "⚠ 未授予（SDK 33+）"));
        return c;
    }

    private String soInfo(File f) {
        if (!f.exists()) return "✗ 缺失（请重装或导入自定义内核）";
        try {
            FileInputStream is = new FileInputStream(f);
            byte[] hd = new byte[20]; int n = is.read(hd); is.close();
            if (n >= 6 && hd[0] == 0x7f && hd[1] == 'E' && hd[2] == 'L' && hd[3] == 'F') {
                int cls = hd[4] & 0xff, m = (hd[18] & 0xff) | ((hd[19] & 0xff) << 8);
                String arch = m == 0x28 ? "ARM" : m == 0xb7 ? "AArch64" : m == 0x3e ? "x86_64" : "?";
                return "✓ " + (cls == 2 ? "ELF64" : "ELF32") + " · " + arch
                        + " · " + (f.length() / 1024 / 1024) + " MB";
            }
            return "⚠ 文件存在但不是标准 ELF";
        } catch (Exception e) { return "⚠ 读取失败：" + e.getMessage(); }
    }

    private void refreshCrashBar() {
        if (crashHolder == null) return;
        crashHolder.removeAllViews();
        if (!CrashLog.hasCrash(this)) return;
        final LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF3A1C22); g.setCornerRadius(dp(12)); g.setStroke(dp(1), 0xFF8B3A46);
        bar.setBackground(g); bar.setPadding(dp(12), dp(11), dp(12), dp(11));
        int rep = CrashLog.repeats(this);
        TextView tv = text("⚠ 上次出现异常 · " + timeAgo(CrashLog.lastAt(this))
                + (rep > 0 ? " · 同类合并 " + rep + " 次" : "")
                + "（已记录，点开看原因）", 12, 0xFFFFB4B4, false);
        bar.addView(tv, new LinearLayout.LayoutParams(0, WRAP, 1));
        bar.addView(chip("查看", 0xFF6B2731, 0xFFFFC9C9));
        bar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { crashDialog(); }
        });
        crashHolder.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void refreshStates() {
        // v4.1.0：综合本进程 + 独立控制台广播 + 端口探测
        boolean a = LiveState.chmRunning(this), b = LiveState.cpoRunning(this);
        if (chmState != null) {
            chmState.setText(a ? "● 运行中" : "○ 未运行");
            chmState.setTextColor(a ? 0xFF8FE8B8 : 0xFF8FC7FF);
        }
        if (cpoState != null) {
            cpoState.setText(b ? "● 运行中" : "○ 未运行");
            cpoState.setTextColor(b ? 0xFF8FE8B8 : 0xFF8FE8B8);
        }
        if (chmDetail != null) chmDetail.setText("frpc · INI/TOML 按 ABI 自动判定 · 通知 ID 1/2/3"
                + uptimeOf(true));
        if (cpoDetail != null) cpoDetail.setText("cpolar · cpolar.yml · 通知 ID 11/12"
                + uptimeOf(false));
        if (chmDot != null) chmDot.setAlpha(a ? 1f : 0.45f);
        if (cpoDot != null) cpoDot.setAlpha(b ? 1f : 0.45f);
        if (headDot != null) headDot.setAlpha((a || b) ? 1f : 0.5f);
    }

    /** v4.0.6：卡片里实时显示「已运行 01:23」，零额外线程（refresher 每 2s 刷新）。 */
    private String uptimeOf(boolean chm) {
        try {
            if (chm) {
                String u = net.lyu323.unified.chm.FrpService.uptime();
                return u.length() > 0 ? "  ·  已运行 " + u : "";
            }
            long at = net.lyu323.unified.cpo.CpolarService.startAt();
            if (!net.lyu323.unified.cpo.CpolarService.isRunning() || at <= 0L) return "";
            long s = (System.currentTimeMillis() - at) / 1000L;
            long hh = s / 3600, mm = (s % 3600) / 60, ss = s % 60;
            return "  ·  已运行 " + (hh > 0
                    ? String.format("%d:%02d:%02d", hh, mm, ss)
                    : String.format("%02d:%02d", mm, ss));
        } catch (Throwable ignored) { return ""; }
    }

    // ============================================================ 引擎操作

    private void enterConsole(boolean chm) {
        try {
            startActivity(new Intent(this, chm
                    ? net.lyu323.unified.chm.MainActivity.class
                    : net.lyu323.unified.cpo.MainActivity.class));
            // v4.0.4：禁掉系统硬切，由目标页 Transition.enter() 演淡入+缩放
            Transition.noSystem(this);
        } catch (Throwable t) {
            CrashLog.record(this, "enterConsole", t);
            toast("打开控制台失败：" + t.getMessage());
        }
    }

    private void engineMore(final boolean chm) {
        final String[] items = {"启动前预检", "查看本引擎日志", "重启本引擎", "打开控制台设置页"};
        sheet("引擎操作 · " + (chm ? "ChmlFrp" : "Cpolar"), "不改动另一套引擎",
                new SheetItems() {
                    @Override public String[] items() { return items; }
                    @Override public void onClick(int i) {
                        if (i == 0) showPrecheck(chm);
                        else if (i == 1) logCenter(chm ? 1 : 2);
                        else if (i == 2) { stopEngine(chm); h.postDelayed(new Runnable() {
                            @Override public void run() { doStart(chm); }
                        }, 900); }
                        else enterConsole(chm);
                    }
                });
    }

    /** mode: -1 全部 / 1 ChmlFrp / 0 Cpolar */
    private void precheckThenStart(final int mode) {
        if (mode == -1) {
            showBothPrecheckWithStart();
            return;
        }
        final boolean chm = mode == 1;
        final EnginePrecheck.Result r = EnginePrecheck.run(this, chm);
        if (r.ok && r.warn == 0) { doStart(chm); toast((chm ? "ChmlFrp" : "Cpolar") + " 已请求启动"); return; }
        Sheet s = sheet((chm ? "ChmlFrp" : "Cpolar") + " · 启动预检",
                r.ok ? "有 " + r.warn + " 项提醒" : "有阻断项，建议先处理");
        s.box.addView(mono(r.text, 12, 0xFFC6D6E8), lp(0, 4));
        s.addButton("仍然启动", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { doStart(chm); }
        });
        s.addButton("先去控制台", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { enterConsole(chm); }
        });
        s.addButton("取消", 2, null);
        s.show();
    }

    private void showBothPrecheck() {
        Sheet s = sheet("双引擎启动预检", "全部在本机完成，不联网、不上传令牌");
        s.box.addView(mono("──── ChmlFrp ────\n" + EnginePrecheck.run(this, true).text
                + "\n\n──── Cpolar ────\n" + EnginePrecheck.run(this, false).text,
                11, 0xFFC6D6E8), lp(0, 4));
        s.addButton("知道了", 0, null);
        s.show();
    }

    private void showBothPrecheckWithStart() {
        final EnginePrecheck.Result a = EnginePrecheck.run(this, true);
        final EnginePrecheck.Result b = EnginePrecheck.run(this, false);
        Sheet s = sheet("全部启动 · 预检", (a.ok && b.ok) ? "两个引擎本机条件都满足" : "存在待处理项");
        s.box.addView(mono("ChmlFrp: " + (a.ok ? "通过" : "有阻断") + " · " + a.warn + " 项提醒"
                + "\nCpolar:   " + (b.ok ? "通过" : "有阻断") + " · " + b.warn + " 项提醒"
                + "\n\n" + a.text + "\n\n" + b.text, 11, 0xFFC6D6E8), lp(0, 4));
        s.addButton("仍然全部启动", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { doStart(true); doStart(false); toast("已请求启动两个引擎"); }
        });
        s.addButton("取消", 2, null);
        s.show();
    }

    private void showPrecheck(boolean chm) {
        Sheet s = sheet((chm ? "ChmlFrp" : "Cpolar") + " · 启动预检", "本机检查");
        s.box.addView(mono(EnginePrecheck.run(this, chm).text, 12, 0xFFC6D6E8), lp(0, 4));
        s.addButton("知道了", 0, null);
        s.show();
    }

    private void doStart(boolean chm) {
        Intent i = new Intent(this, chm ? FrpService.class : CpolarService.class);
        i.setAction(chm ? FrpService.ACTION_START : CpolarService.ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        } catch (Throwable t) {
            CrashLog.record(this, chm ? "start.chm" : "start.cpo", t);
            try { startService(i); } catch (Throwable t2) {
                CrashLog.record(this, "start.fallback", t2);
                toast("系统未允许启动前台服务：" + t.getMessage());
            }
        }
        h.postDelayed(refresher, 800);
    }

    private void stopEngine(boolean chm) {
        Intent i = new Intent(this, chm ? FrpService.class : CpolarService.class);
        i.setAction(chm ? FrpService.ACTION_STOP : CpolarService.ACTION_STOP);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        } catch (Throwable t) {
            CrashLog.record(this, "stopEngine", t);
            try { startService(i); } catch (Throwable ignored) {}
        }
    }

    private void stopAll() {
        stopEngine(true); stopEngine(false);
        toast("已请求停止两个引擎");
        h.postDelayed(refresher, 800);
    }

    // ============================================================ v4.0.2 自检 / 兼容 / 历史

    private void notifySelfTest() {
        toast("正在穷举通知字段组合…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final SelfTest.Result r = SelfTest.run(UnifiedActivity.this);
                    h.post(new Runnable() {
                        @Override public void run() {
                            Sheet sh = sheet("🧪 通知体检", r.ok() ? "✓ 全部通过" : "✗ 发现失败组合");
                            TextView tv = mono(r.report, 11,
                                    r.ok() ? 0xFFC6D6E8 : 0xFFFFC9C9);
                            ScrollView scr = new ScrollView(UnifiedActivity.this);
                            scr.addView(tv);
                            sh.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(300)));
                            sh.addButton("复制报告", 0, new View.OnClickListener() {
                                @Override public void onClick(View v) { copy("统一隧道 通知体检", r.report); }
                            });
                            sh.addButton("关闭", 2, null);
                            sh.show();
                        }
                    });
                } catch (final Throwable t) {
                    CrashLog.record(UnifiedActivity.this, "selfTest", t);
                    h.post(new Runnable() {
                        @Override public void run() { toast("体检失败：" + t.getMessage()); }
                    });
                }
            }
        }, "union-selftest").start();
    }

    private void conflictAudit() {
        try {
            final String report = ConflictAudit.run(this);
            Sheet sh = sheet("🧩 合体冲突自检", "静态约定 + 运行时实测");
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(report, 11, 0xFFC6D6E8));
            sh.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(320)));
            sh.addButton("复制报告", 0, new View.OnClickListener() {
                @Override public void onClick(View v) { copy("统一隧道 冲突自检", report); }
            });
            sh.addButton("关闭", 2, null);
            sh.show();
        } catch (Throwable t) { CrashLog.record(this, "conflictAudit", t); toast("自检失败"); }
    }

    // ============================================================ v4.0.7 自动识别 / 能力对比

    /**
     * 🔍 版本与包型自检。
     * 需求 ④（主包 vs allabi 有什么区别）和 ⑥（自动识别 chm/cpo 当前版本）
     * 都在这个页面里回答：所有数字都是 {@link VersionScan} 运行时实测的，
     * 不是写死的文案，所以换成哪个包、覆盖安装到哪个版本都不会说谎。
     */
    private void versionScanSheet() {
        try {
            final VersionScan.Info i = VersionScan.run(this);
            Sheet s = sheet("🔍 版本与包型自检", i.variant + " · 全部运行时实测");
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(i.report, 11, 0xFFC6D6E8));
            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, sheetBodyHeight()));
            s.addButton("复制报告", 0, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    copy("统一隧道 版本与包型", i.report);
                }
            });
            s.addButton("存储占用", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { storageInfo(); }
            });
            s.addButton("关闭", 2, null);
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "versionScanSheet", t); toast("读取失败"); }
    }

    /**
     * 🧩 两个引擎的能力对比。
     * 能力清单全部读自各自的 EngineInfo.FEATURES —— 以后给某个引擎加了功能，
     * 只要在数组里加一行，这个页面自动多一条，不用改布局代码。
     */
    private void engineCompare() {
        try {
            String[] a = net.lyu323.unified.chm.EngineInfo.FEATURES;
            String[] b = net.lyu323.unified.cpo.EngineInfo.FEATURES;
            StringBuilder x = new StringBuilder();
            x.append("🧩 引擎能力对比 · 自动读自两个模块的 EngineInfo\n\n");
            x.append("── ").append(net.lyu323.unified.chm.EngineInfo.line()).append(" ──\n");
            x.append("  内核  ").append(net.lyu323.unified.chm.EngineInfo.KERNEL).append('\n');
            x.append("  配置  ").append(net.lyu323.unified.chm.EngineInfo.CONFIG_HINT).append("\n");
            for (String s : a) x.append("  ✓ ").append(s).append('\n');
            x.append("\n── ").append(net.lyu323.unified.cpo.EngineInfo.line()).append(" ──\n");
            x.append("  内核  ").append(net.lyu323.unified.cpo.EngineInfo.KERNEL).append('\n');
            x.append("  配置  ").append(net.lyu323.unified.cpo.EngineInfo.CONFIG_HINT).append("\n");
            for (String s : b) x.append("  ✓ ").append(s).append('\n');
            x.append("\n── 共同底座 ──\n")
             .append("  ✓ 免 Root · 前台服务保活 · 通知栏启停 · 开机自启\n")
             .append("  ✓ 令牌 / 配置 / 日志只存本机，卸载即清除\n")
             .append("  ✓ 两套 SharedPreferences / 通知 ID / 日志文件互相隔离，可同时运行\n")
             .append("\n点下面按钮可查看单个引擎的实时详情（内核路径 / 架构 / 运行状态）。");
            final String report = x.toString();
            Sheet s = sheet("🧩 引擎能力对比", "两边功能清单自动读取，不写死");
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(report, 11, 0xFFC6D6E8));
            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, sheetBodyHeight()));
            s.addButton("ChmlFrp 详情", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { engineDetail(true); }
            });
            s.addButton("Cpolar 详情", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { engineDetail(false); }
            });
            s.addButton("复制对比", 0, new View.OnClickListener() {
                @Override public void onClick(View v) { copy("统一隧道 引擎能力对比", report); }
            });
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "engineCompare", t); toast("读取失败"); }
    }

    /**
     * ℹ️ 单个引擎的实时详情：版本号、内核路径、ELF 架构、运行状态、运行时长。
     * 全部运行时读取，专门用来回答「现在到底装的是哪个版本」。
     */
    private void engineDetail(final boolean chm) {
        try {
            final VersionScan.Info vi = VersionScan.run(this);
            String ei = chm ? net.lyu323.unified.chm.EngineInfo.KERNEL
                            : net.lyu323.unified.cpo.EngineInfo.KERNEL;
            boolean running = chm ? net.lyu323.unified.chm.FrpService.isRunning()
                                  : net.lyu323.unified.cpo.CpolarService.isRunning();
            String up = uptimeOf(chm);
            java.io.File k = new java.io.File(getApplicationInfo().nativeLibraryDir, ei);
            StringBuilder b = new StringBuilder();
            b.append(chm ? "ChmlFrp 引擎" : "Cpolar 引擎").append(" · 实时详情\n\n");
            b.append("  模块版本    v").append(chm
                    ? net.lyu323.unified.chm.EngineInfo.VERSION
                    : net.lyu323.unified.cpo.EngineInfo.VERSION).append('\n');
            b.append("  显示名      ").append(chm
                    ? net.lyu323.unified.chm.EngineInfo.NAME
                    : net.lyu323.unified.cpo.EngineInfo.NAME).append('\n');
            b.append("  运行状态    ").append(running ? "● 运行中" : "○ 未运行")
             .append(up.length() > 0 ? up.replace("  ·  ", " · ") : "").append('\n');
            b.append("  内核文件    ").append(ei).append('\n');
            b.append("  内核路径    ").append(k.getAbsolutePath()).append('\n');
            b.append("  文件存在    ").append(k.exists() ? "✓ 已解压" : "✗ 缺失（需导入）").append('\n');
            b.append("  文件大小    ").append(k.exists()
                    ? String.format("%.2f MB", k.length() / 1048576.0) : "—").append('\n');
            b.append("  配置说明    ").append(chm
                    ? net.lyu323.unified.chm.EngineInfo.CONFIG_HINT
                    : net.lyu323.unified.cpo.EngineInfo.CONFIG_HINT).append("\n\n");
            b.append("── 当前包 / 设备 ──\n");
            b.append("  包型        ").append(vi.variant).append('\n');
            b.append("  已装版本    ").append(vi.apkVersion).append('\n');
            b.append("  系统        ").append(vi.android).append('\n');
            b.append("  设备 ABI    ").append(vi.deviceAbis).append("\n\n");
            b.append("── 实测内核 ──\n");
            for (String s : vi.kernels) b.append("  · ").append(s).append('\n');
            final String report = b.toString();
            Sheet s = sheet(chm ? "ℹ️ ChmlFrp 引擎详情" : "ℹ️ Cpolar 引擎详情",
                    "版本号 / 内核 / 状态全部运行时读取");
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(report, 11, 0xFFC6D6E8));
            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, sheetBodyHeight()));
            s.addButton("进入控制台", 0, new View.OnClickListener() {
                @Override public void onClick(View v) { enterConsole(chm); }
            });
            s.addButton("内核体检", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { kernelCheck(); }
            });
            s.addButton("复制详情", 2, new View.OnClickListener() {
                @Override public void onClick(View v) { copy("统一隧道 引擎详情", report); }
            });
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "engineDetail", t); toast("读取失败"); }
    }

    // ============================================================ v4.0.8 创意功能

    /** 输入框小工具：统一壳里所有 EditText 都走这里，样式一致。 */
    /**
     * v4.0.9 UI 修复①：**白底白字输入框**。
     * 原来用 android.R.drawable.edit_text（系统浅色九宫格），在深色主题里
     * 变成纯白背景，而文字又是 0xFFE4F0FB 浅蓝白 —— 截图 66 / 67 里
     * 端口 8080 和脚本模板几乎看不见。现在自己画深色圆角底 + 细描边。
     */
    private EditText input(String hint, String value, boolean multi) {
        EditText e = new EditText(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Design.BG);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), Design.LINE);
        e.setBackground(bg);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextSize(12.5f);
        e.setTextColor(Design.TEXT);
        e.setHintTextColor(Design.FAINT);
        e.setHighlightColor((ACCENT & 0x00FFFFFF) | 0x60000000);
        e.setPadding(dp(12), dp(11), dp(12), dp(11));
        // API 29+ 直接给一个深色高亮的细光标；低版本靠深色背景 + 选中色兜底
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                GradientDrawable cur = new GradientDrawable();
                cur.setColor(ACCENT); cur.setCornerRadius(dp(1));
                cur.setSize(dp(2), dp(18));
                e.setTextCursorDrawable(cur);
                e.setTextSelectHandle(cur);
            } catch (Throwable ignored) {}
        }
        if (multi) {
            e.setSingleLine(false);
            e.setMinLines(6);
            e.setGravity(Gravity.TOP);
            e.setTypeface(Typeface.MONOSPACE);
            e.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        } else {
            e.setSingleLine(true);
        }
        e.setSelection(e.getText().length());
        return e;
    }

    /** 把一串按钮塞进 Sheet 内容区（底部按钮栏留给「关闭」）。 */
    private void addRowButtons(Sheet s, String[] labels, final int[] styles,
                               final View.OnClickListener[] acts) {
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            s.box.addView(btn(labels[i], styles[i], new View.OnClickListener() {
                @Override public void onClick(View v) { acts[idx].onClick(v); }
            }));
        }
    }

    /**
     * 🚀 一键部署网站主页面。
     * 串起：启动本地 MiniWeb → 本机/局域网预览 → 编辑站点 → 复制隧道配置 → 进控制台发公网。
     */
    private void deployHub() {
        DeployStore.ensureDemoSite(this);
        Sheet s = sheet("本地建站与一键部署", "启动站点 → 本机预览 → 隧道配置 → 公网访问");
        final TextView summary = mono(DeployStore.summary(this), 11, Design.TEXT);
        summary.setTextIsSelectable(true);
        s.box.addView(summary, lp(0, 4));

        // 运行状态行（每 1.5 秒刷新，不再 dismiss 后重开弹窗）
        final TextView live = text("", 12, Design.OK, true);
        s.box.addView(live, lp(0, 8));

        s.box.addView(btn("▶  启动本地站点", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                final int port = DeployStore.port(UnifiedActivity.this);
                toast("正在检查端口 " + port + "…");
                // v4.1.0：端口探测放子线程（600ms 超时），绝不卡主线程
                new Thread(new Runnable() {
                    @Override public void run() {
                        final PortProbe.Result pr = PortProbe.probe(port);
                        h.post(new Runnable() {
                            @Override public void run() {
                                if (pr.tcp && !MiniWebServer.get().isRunning()) {
                                    toast("端口 " + port + " 已被占用，请去「端口速查」换一个");
                                    live.setText("⚠ 端口 " + port + " 被占用：" + PortProbe.report(port, pr));
                                    return;
                                }
                                boolean ok = MiniWebServer.get().start(
                                        DeployStore.root(UnifiedActivity.this), port,
                                        DeployStore.lan(UnifiedActivity.this),
                                        DeployStore.apiEnabled(UnifiedActivity.this),
                                        DeployStore.token(UnifiedActivity.this));
                                toast(ok ? "站点已启动 · " + MiniWebServer.get().localUrl()
                                         : "启动失败：端口可能被占用或目录不可读");
                                refreshDeployUI(summary, live);
                                refreshOverview();
                                UsageStore.add(UnifiedActivity.this, "站点",
                                        ok ? "启动成功 :" + port : "启动失败");
                            }
                        });
                    }
                }, "site-port-precheck").start();
            }
        }));
        s.box.addView(btn("■  停止站点", 2, new View.OnClickListener() {
            @Override public void onClick(View v) {
                MiniWebServer.get().stop(); toast("站点已停止");
                refreshDeployUI(summary, live); refreshOverview();
                UsageStore.add(UnifiedActivity.this, "站点", "停止");
            }
        }));
        s.box.addView(btn("🌐  本机预览", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!MiniWebServer.get().isRunning()) { toast("请先启动站点"); return; }
                open(MiniWebServer.get().localUrl());
            }
        }));
        s.box.addView(btn("📁  站点文件（浏览 / 新建 / 删除）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { siteFiles(); }
        }));
        s.box.addView(btn("📑  站点模板库", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { templatesHub(); }
        }));
        s.box.addView(btn("⚙️  部署设置（端口 / 目录 / 开关）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { deploySettings(); }
        }));
        s.box.addView(btn("✏️  编辑 index.html", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { siteEditor("index.html"); }
        }));
        s.box.addView(btn("📋  复制隧道配置片段", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy("统一隧道 隧道配置片段",
                        DeployStore.tunnelSnippets(DeployStore.port(UnifiedActivity.this)));
            }
        }));
        s.box.addView(btn("🌐  状态与访问日志", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { siteStatus(); }
        }));
        s.box.addView(btn("🔄  重置示例站点", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                DeployStore.resetDemoSite(UnifiedActivity.this);
                toast("示例站点已重置"); refreshDeployUI(summary, live);
            }
        }));
        s.box.addView(btn("📦  全版本下载中心", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { downloadHub(); }
        }));
        s.addButton("关闭", 2, null);
        Dialog dlg = s.show();
        refreshDeployUI(summary, live);

        // v4.1.0：弹窗开着时每 1.5 秒原地刷新，关掉就停（不再闪烁重开）
        final TextView fsum = summary, flive = live;
        deployTicker = new Runnable() {
            @Override public void run() {
                refreshDeployUI(fsum, flive);
                h.postDelayed(this, 1500);
            }
        };
        h.post(deployTicker);
        dlg.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override public void onDismiss(android.content.DialogInterface d) {
                if (deployTicker != null) h.removeCallbacks(deployTicker);
                deployTicker = null;
            }
        });
        UsageStore.add(this, "站点", "打开部署中心");
    }

    private void refreshDeployUI(TextView summary, TextView live) {
        summary.setText(DeployStore.summary(this));
        MiniWebServer w = MiniWebServer.get();
        if (w.isRunning()) {
            live.setText("● 运行中 · " + w.localUrl()
                    + " · 请求 " + w.hits() + " · 运行 " + MiniWebServer.fmtDuration(w.uptimeMs()));
            live.setTextColor(Design.OK);
        } else {
            live.setText("○ 未运行 · 点「启动本地站点」");
            live.setTextColor(Design.WARN);
        }
    }

    /** v4.1.0 新增：站点文件浏览器 —— 列目录、编辑、新建、删除、复制路径。 */
    private void siteFiles() {
        Sheet s = sheet("站点文件", DeployStore.siteDir(this).getAbsolutePath());
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        s.box.addView(list, lp(0, 4));
        final Runnable[] reload = new Runnable[1];
        reload[0] = new Runnable() {
            @Override public void run() {
                list.removeAllViews();
                File d = DeployStore.siteDir(UnifiedActivity.this);
                File[] fs = d.listFiles();
                if (fs == null || fs.length == 0) {
                    list.addView(mono("（空目录）", 11, Design.FAINT));
                    return;
                }
                java.util.Arrays.sort(fs, new java.util.Comparator<File>() {
                    @Override public int compare(File a, File b) { return a.getName().compareTo(b.getName()); }
                });
                for (final File f : fs) {
                    LinearLayout row = new LinearLayout(UnifiedActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(0, dp(6), 0, dp(6));
                    TextView n = text((f.isDirectory() ? "📁 " : "📄 ") + f.getName(),
                            12, Design.TEXT, false);
                    row.addView(n, new LinearLayout.LayoutParams(0, WRAP, 1));
                    TextView sz = text(f.isDirectory() ? "目录"
                            : MiniWebServer.fmtSize(f.length()), 10, Design.FAINT, false);
                    row.addView(sz, new LinearLayout.LayoutParams(WRAP, WRAP));
                    list.addView(row);
                    if (f.isFile()) {
                        row.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) { siteEditor(f.getName()); }
                        });
                        row.setOnLongClickListener(new View.OnLongClickListener() {
                            @Override public boolean onLongClick(View v) {
                                copy("站点文件完整路径", f.getAbsolutePath());
                                toast("已复制路径：" + f.getName());
                                return true;
                            }
                        });
                    }
                    View line = new View(UnifiedActivity.this);
                    line.setBackgroundColor(Design.LINE);
                    list.addView(line, new LinearLayout.LayoutParams(MATCH, dp(1)));
                }
            }
        };
        reload[0].run();
        final EditText nameEd = input("新文件名，如 page.html", "", false);
        s.box.addView(mono("新建文件（保存到站点目录）", 11, Design.INFO), lp(0, 10));
        s.box.addView(nameEd, lp(0, 3));
        s.addStickyButton("＋ 新建", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String n = nameEd.getText().toString().trim();
                if (!n.matches("[A-Za-z0-9._-]+")) { toast("文件名只能用字母数字 . _ -"); return; }
                File f = new File(DeployStore.siteDir(UnifiedActivity.this), n);
                if (f.exists()) { toast("已存在同名文件"); return; }
                try {
                    java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
                    fo.write(("<!doctype html><html><head><meta charset=\"utf-8\"><title>"
                            + n + "</title></head><body><h1>" + n + "</h1></body></html>")
                            .getBytes("UTF-8"));
                    fo.close();
                    toast("已新建 " + n);
                    reload[0].run();
                    nameEd.setText("");
                    UsageStore.add(UnifiedActivity.this, "站点", "新建文件 " + n);
                } catch (Throwable t) { toast("新建失败：" + t.getMessage()); }
            }
        });
        s.addStickyButton("🔄 刷新列表", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { reload[0].run(); toast("已刷新"); }
        });
        s.addButton("关闭", 2, null);
        s.show();
        UsageStore.add(this, "站点", "打开文件浏览器");
    }


    /** 部署设置：端口 / 目录 / 局域网 / 脚本 API / token。 */
    private void deploySettings() {
        final Sheet[] holder = new Sheet[1];
        Sheet s = sheet("⚙️ 部署设置", "改完点保存；运行中改设置需重启站点生效");
        holder[0] = s;
        final EditText ep = input("本地端口（1024~65535）", String.valueOf(DeployStore.port(this)), false);
        ep.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        s.box.addView(mono("本地端口", 11, 0xFF8FD0FF), lp(0, 4));
        s.box.addView(ep, lp(0, 3));
        final EditText er = input("站点目录绝对路径（留空用内置示例站点）", DeployStore.rootPath(this), false);
        s.box.addView(mono("站点目录", 11, 0xFF8FD0FF), lp(0, 10));
        s.box.addView(er, lp(0, 3));
        s.box.addView(mono("内置示例站点：" + DeployStore.siteDir(this).getAbsolutePath(),
                10, 0xFF7E94AC), lp(0, 3));

        final boolean[] lan = {DeployStore.lan(this)};
        final boolean[] api = {DeployStore.apiEnabled(this)};
        final android.widget.Button[] bLan = new android.widget.Button[1];
        final android.widget.Button[] bApi = new android.widget.Button[1];
        View vLan = btn("", 1, new View.OnClickListener() { @Override public void onClick(View v) {
            lan[0] = !lan[0]; DeployStore.setLan(UnifiedActivity.this, lan[0]);
            bLan[0].setText((lan[0] ? "☑" : "☐") + "  允许局域网访问（0.0.0.0）");
            toast(lan[0] ? "已开局域网；脚本 API 在局域网模式下强制禁用" : "已改为仅本机");
        }});
        bLan[0] = (android.widget.Button) vLan;
        bLan[0].setText((lan[0] ? "☑" : "☐") + "  允许局域网访问（0.0.0.0）");
        s.box.addView(vLan, lp(0, 8));
        View vApi = btn("", 1, new View.OnClickListener() { @Override public void onClick(View v) {
            api[0] = !api[0]; DeployStore.setApiEnabled(UnifiedActivity.this, api[0]);
            bApi[0].setText((api[0] ? "☑" : "☐") + "  开启 /api/run 脚本接口（需 token）");
        }});
        bApi[0] = (android.widget.Button) vApi;
        bApi[0].setText((api[0] ? "☑" : "☐") + "  开启 /api/run 脚本接口（需 token）");
        s.box.addView(vApi, lp(0, 2));

        s.box.addView(mono("API Token（仅本机有效）：\n" + DeployStore.token(this),
                11, 0xFFC6D6E8), lp(0, 10));
        s.box.addView(btn("🔄  重新生成 Token", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                DeployStore.renewToken(UnifiedActivity.this);
                toast("Token 已更新");
                if (holder[0] != null) holder[0].dismiss();
                h.post(new Runnable() { @Override public void run() { deploySettings(); } });
            }
        }));
        s.box.addView(btn("💾  保存设置", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    int p = Integer.parseInt(ep.getText().toString().trim());
                    if (p < 1024 || p > 65535) { toast("端口需在 1024~65535"); return; }
                    DeployStore.setPort(UnifiedActivity.this, p);
                } catch (Throwable t) { toast("端口不是数字"); return; }
                String r = er.getText().toString().trim();
                if (r.length() > 0) {
                    java.io.File f = new java.io.File(r);
                    if (!f.exists() || !f.isDirectory()) { toast("目录不存在或不可读，已保留原设置"); }
                    else DeployStore.setRootPath(UnifiedActivity.this, r);
                } else DeployStore.setRootPath(UnifiedActivity.this, "");
                toast("已保存；若站点正在运行，请停止后重新启动");
                if (holder[0] != null) holder[0].dismiss();
                h.post(new Runnable() { @Override public void run() { deployHub(); } });
            }
        }));
        s.addButton("返回", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { deployHub(); } });
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    /** 简易站点编辑器：改完保存即生效（服务器每次请求都读文件，无需重启）。 */
    private void siteEditor(final String name) {
        DeployStore.ensureDemoSite(this);
        final Sheet[] holder = new Sheet[1];
        Sheet s = sheet("✏️ 编辑站点文件", name + " · 保存后刷新浏览器即可生效");
        holder[0] = s;
        final java.io.File[] cur = {new java.io.File(DeployStore.siteDir(this), name)};
        final EditText ed = input("文件内容", readSiteFile(cur[0]), true);
        ScrollView scr = new ScrollView(this);
        scr.addView(ed, new FrameLayout.LayoutParams(MATCH, dp(240)));
        s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(240)));

        String[] names = {"index.html", "style.css", "api.sh"};
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < names.length; i++) {
            final String nm = names[i];
            View b = btn(nm, 1, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    saveSiteFile(cur[0], ed.getText().toString());   // 切文件前先存当前
                    if (holder[0] != null) holder[0].dismiss();
                    siteEditor(nm);
                }
            });
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(38), 1);
            lp2.leftMargin = dp(2); lp2.rightMargin = dp(2);
            b.setLayoutParams(lp2);
            row.addView(b);
        }
        s.box.addView(row, lp(0, 6));
        s.box.addView(mono("提示：把手机上的网页文件放进这个目录，或用上面的「部署设置」指向你自己的目录。",
                10, 0xFF7E94AC), lp(0, 6));
        s.addButton("💾 保存", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                saveSiteFile(cur[0], ed.getText().toString());
                toast("已保存 " + cur[0].getName());
            }
        });
        s.addButton("预览", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!MiniWebServer.get().isRunning()) { toast("请先启动站点"); return; }
                open(MiniWebServer.get().localUrl());
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    private String readSiteFile(java.io.File f) {
        java.io.FileInputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            byte[] b = new byte[(int) Math.min(65536L, f.length())];
            int n = in.read(b);
            return n > 0 ? new String(b, 0, n, "UTF-8") : "";
        } catch (Throwable t) { return ""; }
        finally { if (in != null) try { in.close(); } catch (Throwable ignored) {} }
    }

    private void saveSiteFile(java.io.File f, String text) {
        java.io.FileOutputStream o = null;
        try {
            o = new java.io.FileOutputStream(f);
            o.write(text.getBytes("UTF-8"));
            o.flush();
        } catch (Throwable ignored) {}
        finally { if (o != null) try { o.close(); } catch (Throwable ignored) {} }
    }

    /** 💻 代码速跑：粘贴脚本 / 点模板 → 子线程执行 → 回主线程刷结果。 */
    private static String lastSnippetOut = "";   // v4.1.0：重开弹窗也保留上次输出

    private void snippetRunner() {
        Sheet s = sheet("代码速跑 / 脚本运行器", "/system/bin/sh · 10 秒超时 · 只读模板");
        final EditText ed = input("在这里写 shell 脚本…", SnippetRunner.templates()[0], true);
        ScrollView scr = new ScrollView(this);
        scr.addView(ed, new FrameLayout.LayoutParams(MATCH, dp(150)));
        s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(150)));
        s.box.addView(mono("选择模板", 11, Design.INFO), lp(0, 8));
        String[] tn = SnippetRunner.templateNames();
        for (int i = 0; i < tn.length; i++) {
            final int idx = i;
            s.box.addView(btn(tn[i], 1, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ed.setText(SnippetRunner.templates()[idx]);
                    ed.setSelection(ed.getText().length());
                }
            }));
        }
        s.box.addView(mono("输出", 11, Design.INFO), lp(0, 10));
        final TextView out = mono(lastSnippetOut.length() > 0
                ? lastSnippetOut : "（还没运行）", 10, Design.OK);
        ScrollView os = new ScrollView(this);
        os.addView(out);
        s.box.addView(os, new LinearLayout.LayoutParams(MATCH, dp(120)));
        s.box.addView(mono("约束：不提权 / 不 su / 不联网下载二进制；脚本权限就是本 App 自己的权限。",
                10, Design.FAINT), lp(0, 8));

        final android.widget.Button[] runBtn = new android.widget.Button[1];
        // 用 View tag 在 show() 后回填入数组
        s.addStickyButton("▶ 运行（不关闭）", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (runBtn[0] != null && !runBtn[0].isEnabled()) return;  // 防重复
                final String code = ed.getText().toString();
                if (code.trim().length() == 0) { out.setText("（脚本为空，先写点什么或点模板）"); return; }
                if (runBtn[0] != null) runBtn[0].setEnabled(false);
                out.setText("⏳ 运行中…（最多 10 秒，弹窗不会关闭）");
                new Thread(new Runnable() {
                    @Override public void run() {
                        final SnippetRunner.Result r = SnippetRunner.run(UnifiedActivity.this, code, 10);
                        final String txt = SnippetRunner.format(r)
                                + "\n\n── 耗时 " + r.ms + " ms · 退出码 " + r.code
                                + " · " + (r.ok ? "成功" : "未成功") + " ──";
                        lastSnippetOut = txt;
                        h.post(new Runnable() {
                            @Override public void run() {
                                out.setText(txt);
                                if (runBtn[0] != null) runBtn[0].setEnabled(true);
                                UsageStore.add(UnifiedActivity.this, "脚本",
                                        (r.ok ? "成功" : "失败") + " · " + r.ms + "ms");
                            }
                        });
                    }
                }, "snippet-run").start();
            }
        });
        s.addStickyButton("复制输出", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = out.getText().toString();
                if (t.length() == 0 || t.contains("还没运行")) { toast("还没有输出"); return; }
                copy("统一隧道 脚本输出", t);
                toast("已复制输出（弹窗保持打开）");
            }
        });
        s.addStickyButton("清空输出", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { lastSnippetOut = ""; out.setText("（已清空）"); }
        });
        s.addButton("关闭", 2, null);
        s.show();
        h.post(new Runnable() {
            @Override public void run() {
                try {
                    for (int i = 0; i < s.buttons.getChildCount(); i++) {
                        android.view.View row = s.buttons.getChildAt(i);
                        if (!(row instanceof android.view.ViewGroup)) continue;
                        android.view.ViewGroup g = (android.view.ViewGroup) row;
                        for (int j = 0; j < g.getChildCount(); j++) {
                            android.view.View v = g.getChildAt(j);
                            if (v instanceof android.widget.Button
                                    && String.valueOf(((android.widget.Button) v).getText()).contains("运行"))
                                runBtn[0] = (android.widget.Button) v;
                        }
                    }
                } catch (Throwable ignored) {}
            }
        });
        UsageStore.add(this, "脚本", "打开脚本运行器");
    }


    /** 🌐 站点状态 + 访问日志。 */
    private void siteStatus() {
        Sheet s = sheet("本地站点状态 / 访问日志", "MiniWeb · 每 2 秒自动刷新");
        final TextView body = mono(MiniWebServer.get().status() + "\n── 最近访问 ──\n"
                + MiniWebServer.get().logText(), 10, Design.TEXT);
        ScrollView scr = new ScrollView(this);
        scr.addView(body);
        s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, sheetBodyHeight()));
        s.addStickyButton("🔄 立即刷新", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                body.setText(MiniWebServer.get().status() + "\n── 最近访问 ──\n"
                        + MiniWebServer.get().logText());
                toast("已刷新（弹窗保持打开）");
            }
        });
        s.addStickyButton("🧹 清空日志", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                MiniWebServer.get().clearLogs(); toast("日志已清空（弹窗保持打开）");
            }
        });
        s.addStickyButton("📋 复制状态", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("统一隧道 站点状态", MiniWebServer.get().status()); }
        });
        s.addButton("关闭", 2, null);
        Dialog dlg = s.show();
        final Runnable[] tick = new Runnable[1];
        tick[0] = new Runnable() {
            @Override public void run() {
                body.setText(MiniWebServer.get().status() + "\n── 最近访问 ──\n"
                        + MiniWebServer.get().logText());
                h.postDelayed(this, 2000);
            }
        };
        h.post(tick[0]);
        dlg.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override public void onDismiss(android.content.DialogInterface d) {
                if (tick[0] != null) h.removeCallbacks(tick[0]);
            }
        });
    }


    /** 「能力与限制」说明，避免把创意功能吹成全能后端。 */
    private void deployLimits() {
        Sheet s = sheet("ℹ️ 能做什么 / 不能做什么", "如实说明，不画饼");
        s.box.addView(mono(
                "✅ 能跑\n"
              + "  · 静态网站：HTML / CSS / JS / 图片 / 字体，选个目录就能起\n"
              + "  · 轻量后端：/api/run 把一段 sh 脚本当接口跑，stdout 包成 JSON 返回\n"
              + "  · 代码速跑：App 内直接写脚本看输出，10 秒超时、32 KB 输出上限\n"
              + "  · 站点编辑：改 index.html / style.css / api.sh，保存即生效\n"
              + "  · 一键部署：起本地端口 + 生成 frpc.ini / cpolar.yml 片段，复制即可配隧道\n\n"
              + "❌ 跑不了\n"
              + "  · Node.js / Python / PHP / Docker / MySQL / Redis\n"
              + "    这些都需要额外的可执行二进制或运行时，本 App 不内置、不下载、不提权\n"
              + "  · 真正的动态后端框架、数据库、长连接推送\n\n"
              + "🌐 公网怎么来\n"
              + "  本 App 不提供任何服务器、节点或域名。公网访问完全靠你自己在\n"
              + "  ChmlFrp / Cpolar 控制台配置的隧道：把本地端口填进隧道 → 启动 → 拿公网地址。\n\n"
              + "🔒 安全\n"
              + "  · 默认只监听 127.0.0.1，外部设备连不上\n"
              + "  · /api/run 默认关闭；开启后必须带一次性 token\n"
              + "  · 局域网模式（0.0.0.0）下 /api/run 强制拒绝，避免别人远程执行脚本\n"
              + "  · 静态路径做 canonical 校验，杜绝 ../ 路径穿越\n\n"
              + "⏳ 保活\n"
              + "  MiniWeb 是进程内普通线程，不是前台服务。App 被系统回收即停止，\n"
              + "  不承诺 7×24 在线。要长期跑请自己在控制台配守护与自启。\n",
                11, 0xFFC6D6E8), lp(0, 4));
        s.addButton("复制说明", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy("统一隧道 能力边界", "能跑静态站 + sh 轻量后端；跑不了 Node/Python/PHP/Docker/MySQL；公网靠自己的隧道。");
            }
        });
        s.addButton("知道了", 0, null);
        s.show();
    }

    /** 📦 全版本下载中心：统一 2 + chm 2 + cpo 1，三仓库互链。 */
    private void downloadHub() {
        final Sheet[] holder = new Sheet[1];
        Sheet s = sheet("📦 全版本下载中心", "统一 2 版 + chm 2 版 + cpo 1 版 · 三仓库互链");
        holder[0] = s;
        s.box.addView(mono(ReleaseLinks.report(), 10, 0xFF9AB4CC), lp(0, 2));
        String last = "";
        for (int i = 0; i < ReleaseLinks.ITEMS.length; i++) {
            final ReleaseLinks.Item it = ReleaseLinks.ITEMS[i];
            if (!it.group.equals(last)) {
                s.box.addView(mono("── " + it.group + " ──", 11, 0xFF6CC4FF), lp(0, 8));
                last = it.group;
            }
            s.box.addView(btn("⬇  " + it.name + " · " + it.tag + " · 约 " + it.size, 1,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (holder[0] != null) holder[0].dismiss();
                            downloadItem(it);
                        }
                    }));
        }
        s.box.addView(mono("── 三个仓库 ──", 11, 0xFF6CC4FF), lp(0, 10));
        for (final String r : ReleaseLinks.REPO_ITEMS) {
            final String[] q = r.split("\\|", 2);
            s.box.addView(btn(q[0], 1, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    open(q[1]);
                }
            }));
        }
        s.addButton("复制全部链接", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy("统一隧道 全版本链接", ReleaseLinks.report());
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    private void downloadItem(final ReleaseLinks.Item it) {
        Sheet s = sheet(it.name + " · " + it.tag, it.group);
        s.box.addView(mono(it.line() + "\n\n说明\n" + it.note
                + "\n\n主包 / -allabi / 独立版的唯一区别是带几份内核；\n"
                + "代码、dex、功能、签名、权限完全相同。\n"
                + "不放心装的是哪个？回大厅点「🔍 版本与包型自检」，运行时打开 APK 数 ABI 目录。",
                11, 0xFFC6D6E8), lp(0, 4));
        s.addButton("打开直链", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { open(it.url); }
        });
        s.addButton("复制链接", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("统一隧道 下载直链", it.url); }
        });
        s.addButton("返回", 2, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { downloadHub(); } });
            }
        });
        s.show();
    }

    // ============================================================ v4.0.9 新手与排障

    /** 首次启动 4 步引导；也可从首屏 / 底部随时再看。 */
    private void onboarding(final int step) {
        final String[] titles = {"① 这个 App 是干什么的", "② 公网从哪来",
                "③ 最快跑通一次", "④ 打不开时先查这两条", "⑤ 进阶功能在哪"};
        final String[] bodies = {
            "它只是个「本地启动器」：帮你把手机上的服务（网站、端口）通过\n"
                + "ChmlFrp 或 Cpolar 的隧道发出去。\n\n"
                + "⚠️ 本 App 不提供任何服务器、节点、域名或证书。\n"
                + "账号、令牌、节点、套餐、可用性都由官方决定。\n\n"
                + "App 里自带一个零依赖的本地网站服务器（MiniWeb），\n"
                + "能跑静态网站和 shell 脚本当轻量后端；\n"
                + "跑不了 Node / Python / PHP / Docker / MySQL。",

            "「一键部署」的真实链路：\n\n"
                + "  手机上的服务  →  frpc/cpolar 隧道  →  官方节点  →  公网地址\n\n"
                + "所以你必须有：\n"
                + "  · 一个 ChmlFrp 或 Cpolar 账号与有效令牌\n"
                + "  · 控制台里建好的一条隧道（本地端口要对得上）\n"
                + "  · 浏览器访问时用控制台给的**完整地址**\n\n"
                + "免费三级域名通常只有 HTTP，用 https:// 会报\n"
                + "ERR_SSL_UNRECOGNIZED_NAME_ALERT（-159）。",

            "推荐按这个顺序点（首屏「🚀 一键启动」也是这个流程）：\n\n"
                + "  1. 「🌐 本地建站」→ 启动本地站点 → 本机预览能打开\n"
                + "  2. 「🔌 探测本地端口」确认有服务在跑\n"
                + "  3. 复制「📋 隧道配置片段」→ 填进控制台 → 启动隧道\n"
                + "  4. 复制控制台给的 http:// 公网地址，在浏览器打开\n\n"
                + "任何一步卡住，去「🩺 访问排障」按症状查。",

            "两条占了绝大多数的情况：\n\n"
                + "① 浏览器显示「页面不存在 / Powered by ChmlFrp」\n"
                + "   → 隧道没连上，或本地端口上根本没有服务。\n"
                + "   先点「🔌 探测本地端口」，再去控制台确认隧道「已连接」。\n\n"
                + "② 出错 -159 / ERR_SSL_UNRECOGNIZED_NAME_ALERT\n"
                + "   → 用 https:// 访问了只有 HTTP 的免费域名。\n"
                + "   把地址改成 http://，关掉浏览器的「安全升级 HTTPS」。\n\n"
                + "记住：先本机 127.0.0.1 能开，再谈公网。",

            "主界面从上到下是这样排的：\n\n"
                + "  · 顶部「👋 新手引导」+「📊 当前状态」：一眼看差在哪一步\n"
                + "  · 「常用」四宫格：一键启动 / 本地建站 / 访问排障 / 下载中心\n"
                + "  · 「🎁 v4.0.10 新增」：外观、备份、站点模板、使用记录、端口速查\n"
                + "  · 再往下是引擎总览、本机环境、创意功能\n"
                + "  · 30 多个诊断/设置按钮收在「▼ 展开全部功能」，默认折叠\n\n"
                + "看不清字：去「🎨 外观与易用性」调大字号或切紧凑布局。\n"
                + "换手机：用「📋 设置备份 / 恢复」把偏好带走。\n"
                + "不知道写什么网页：用「📑 站点模板库」一键换页。",
        };
        if (step >= titles.length) {
            sp.edit().putBoolean("onboarded_v409", true).apply();
            toast("引导完成，去首屏四个大卡片开始吧");
            return;
        }
        Sheet s = sheet("👋 新手引导", titles[step]);
        s.step(step + 1, titles.length);
        s.box.addView(mono(bodies[step], 12, 0xFFD3E3F2), lp(0, 4));
        s.addButton(step == titles.length - 1 ? "✓  开始使用" : "下一步 →", 0,
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() {
                    @Override public void run() { onboarding(step + 1); }
                });
            }
        });
        s.addButton("跳过", 2, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putBoolean("onboarded_v409", true).apply();
            }
        });
        s.show();
    }

    /** 🚀 一键启动：把「预检 → 起站点 → 探测端口 → 隧道配置」串成一条线。 */
    private void quickStart() {
        UsageStore.add(this, "一键启动", "打开四步流程");
        Sheet s = sheet("🚀 一键启动", "按顺序做，四步把网站发到公网");
        s.box.addView(mono(
                "① 先让本地服务跑起来\n"
              + "   「🌐 本地建站」→ ▶ 启动本地站点 → 本机预览能打开\n\n"
              + "② 确认本地端口真的有服务\n"
              + "   点下面的「🔌 探测本地端口」，必须看到 HTTP 响应\n\n"
              + "③ 把本地端口填进隧道\n"
              + "   复制「📋 隧道配置片段」→ 进 ChmlFrp / Cpolar 控制台 → 启动隧道\n\n"
              + "④ 用控制台给的地址访问\n"
              + "   免费三级域名用 http://，不要用 https://\n\n"
              + "⚠️ 本 App 不提供服务器、节点、域名、证书；公网可用性由官方决定。",
                12, 0xFFD3E3F2), lp(0, 4));
        s.box.addView(mono("当前本地站点：" + (MiniWebServer.get().isRunning()
                ? "● 运行中 · " + MiniWebServer.get().localUrl() : "○ 未运行（先去启动）")
                + "\n当前端口：" + DeployStore.port(this), 11, 0xFF9AB4CC), lp(0, 10));
        s.addButton("① 去启动本地站点", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { deployHub(); } });
            }
        });
        s.addButton("② 探测本地端口", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { probePort(); } });
            }
        });
        s.addButton("③ 复制隧道配置", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy("统一隧道 隧道配置片段", DeployStore.tunnelSnippets(DeployStore.port(UnifiedActivity.this)));
            }
        });
        s.addButton("排障", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { accessDoctor(); } });
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    /** 🔌 本地端口探测：子线程跑，结果回主线程显示。 */
    private void probePort() {
        final int port = DeployStore.port(this);
        UsageStore.add(this, "端口探测", "127.0.0.1:" + port);
        Sheet s = sheet("🔌 探测本地端口", "127.0.0.1:" + port);
        final TextView out = mono("探测中…", 11, 0xFFC6D6E8);
        s.box.addView(out, lp(0, 4));
        s.addButton("重新探测", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { probePort(); } });
            }
        });
        s.addButton("复制结果", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("统一隧道 端口探测", out.getText().toString()); }
        });
        s.addButton("关闭", 2, null);
        s.show();
        new Thread(new Runnable() {
            @Override public void run() {
                final PortProbe.Result r = PortProbe.probe(port);
                final String txt = PortProbe.report(port, r);
                h.post(new Runnable() {
                    @Override public void run() { out.setText(txt); }
                });
            }
        }, "port-probe").start();
    }

    /** 🩺 公网访问排障：把两张真机截图做成可点选的诊断。 */
    private void accessDoctor() {
        Sheet s = sheet("🩺 公网访问排障", "按你看到的现象选一条");
        s.box.addView(mono("先做一次本地端口探测，能排除一半的问题。\n"
                + "免费三级域名请用 http://，不要用 https://。", 11, 0xFF9AB4CC), lp(0, 2));
        for (int i = 0; i < AccessDoctor.CASES.length; i++) {
            final int idx = i;
            s.box.addView(btn(AccessDoctor.CASES[i].title, 1, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    h.post(new Runnable() {
                        @Override public void run() { accessDoctorCase(idx); }
                    });
                }
            }));
        }
        s.box.addView(mono("── 工具 ──", 11, 0xFF6CC4FF), lp(0, 12));
        s.addButton("🔌 探测本地端口", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { probePort(); } });
            }
        });
        s.addButton("🔒 把 https 改成 http", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { httpFixer(); } });
            }
        });
        s.addButton("📋 复制综合报告", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                PortProbe.Result r = PortProbe.probe(DeployStore.port(UnifiedActivity.this));
                copy("统一隧道 访问排障", AccessDoctor.report("", DeployStore.port(UnifiedActivity.this),
                        false, r.tcp && r.http, "ChmlFrp / Cpolar"));
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    private void accessDoctorCase(final int idx) {
        final AccessDoctor.Case c = AccessDoctor.CASES[idx];
        Sheet s = sheet("🩺 排障", c.title);
        s.box.addView(mono(c.text(), 12, 0xFFD3E3F2), lp(0, 4));
        s.addButton("🔌 探测本地端口", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { probePort(); } });
            }
        });
        s.addButton("📋 复制检查清单", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("统一隧道 排障清单", c.text()); }
        });
        s.addButton("返回", 2, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { accessDoctor(); } });
            }
        });
        s.show();
    }

    /** 一键把 https:// 改成 http://，对应图 69 的 -159 报错。 */
    private void httpFixer() {
        Sheet s = sheet("🔒 改成 http 访问", "ERR_SSL_UNRECOGNIZED_NAME_ALERT / -159");
        final EditText ed = input("粘贴你打不开的完整地址（https://…）", "https://ltw.frp.one/", false);
        s.box.addView(mono("失败网址", 11, 0xFF8FD0FF), lp(0, 2));
        s.box.addView(ed, lp(0, 4));
        final TextView out = mono("", 11, 0xFFC6D6E8);
        s.box.addView(out, lp(0, 10));
        s.addButton("转换并复制", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String raw = ed.getText().toString().trim();
                String txt = AccessDoctor.httpNote(raw);
                out.setText(txt);
                copy("统一隧道 访问地址", AccessDoctor.forceHttp(raw));
            }
        });
        s.addButton("为什么", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { accessDoctorCase(0); } });
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    // ============================================================ v4.0.10 UI 与新增功能

    /** 状态行：语义色圆点 + 标签 + 值，用于首屏总览。 */
    private View statusRow(String label, String value, boolean ok) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(3), 0, dp(3));
        r.addView(dot(ok ? UiPrefs.OK : UiPrefs.WARN, dp(8)),
                new LinearLayout.LayoutParams(dp(8), dp(8)));
        TextView a = text(label, 11, 0xFF9AB4CC, false);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, WRAP, 1);
        alp.leftMargin = dp(8);
        r.addView(a, alp);
        TextView b = text(value, 11, ok ? UiPrefs.OK : UiPrefs.WARN, true);
        r.addView(b, new LinearLayout.LayoutParams(WRAP, WRAP));
        return r;
    }

    /** v4.0.10 UI-③：首屏「一眼看全貌」，把「我到底差在哪」写成四行状态。 */
    /**
     * v4.1.0：首屏「当前状态」。
     * 原来是 buildUi 时的一次性快照 —— 隧道/站点明明起来了，这里还写「未运行」，
     * 就是截图 1/2/3 里那个问题。现在持有 5 个 TextView 引用，
     * 由 refresher（2 秒）、onResume、跨进程广播共同刷新。
     */
    private View statusOverview() {
        LinearLayout c = card();
        c.addView(text("当前状态", 14, Design.TEXT, true));
        c.addView(text("每 2 秒刷新 · 公网地址每 10 秒刷新 · 含独立控制台", 10, Design.FAINT, false), lp(0, 3));
        ovPublic = ovRow(c, "公网地址");
        ovSite   = ovRow(c, "本地站点");
        ovTunnel = ovRow(c, "隧道进程");
        ovPort   = ovRow(c, "端口 / 协议");
        LinearLayout tipBox = new LinearLayout(this);
        tipBox.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable tg = new GradientDrawable();
        tg.setColor(Design.CARD2); tg.setCornerRadius(dp(14));
        tg.setStroke(dp(1), Design.LINE);
        tipBox.setBackground(tg);
        tipBox.setPadding(dp(12), dp(10), dp(12), dp(10));
        ovNext = text("", 11, Design.MUTED, false);
        ovNext.setLineSpacing(dp(3), 1f);
        tipBox.addView(ovNext);
        c.addView(tipBox, lp(0, 10));
        refreshOverview();
        return c;
    }

    /** 一行状态：标签 + 值（值 TextView 存下来供 refreshOverview 改）。 */
    private TextView ovRow(LinearLayout parent, String label) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(4), 0, dp(4));
        View d = dot(Design.FAINT, dp(7));
        r.addView(d, new LinearLayout.LayoutParams(dp(7), dp(7)));
        TextView a = text(label, 11, Design.MUTED, false);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, WRAP, 1);
        alp.leftMargin = dp(8);
        r.addView(a, alp);
        TextView v = text("…", 11, Design.MUTED, true);
        r.addView(v, new LinearLayout.LayoutParams(WRAP, WRAP));
        parent.addView(r, lp(0, 2));
        return v;
    }

    private void ovSet(TextView v, String value, int color) {
        if (v == null) return;
        v.setText(value); v.setTextColor(color);
    }

    private void refreshOverview() {
        if (ovSite == null) return;
        MiniWebServer w = MiniWebServer.get();
        boolean site = w.isRunning();
        boolean chm = LiveState.chmRunning(this), cpo = LiveState.cpoRunning(this);
        int port = DeployStore.port(this);
        java.util.List<PublicUrl.Entry> urls = PublicUrl.cached();
        ovSet(ovPublic, urls.isEmpty() ? "○ 未获取到" : "● " + urls.get(0).url,
                urls.isEmpty() ? Design.WARN : Design.OK);
        ovSet(ovSite, site ? "● 运行中 :" + w.port() : "○ 未运行",
                site ? Design.OK : Design.WARN);
        String t = (chm ? "ChmlFrp " : "") + (cpo ? "Cpolar" : "");
        if (t.length() == 0) t = "○ 未运行";
        else t = "● " + t.trim() + "（" + LiveState.source(this, chm) + "）";
        ovSet(ovTunnel, t, (chm || cpo) ? Design.OK : Design.WARN);
        ovSet(ovPort, port + " · http://（非 https）", Design.TEXT);
        String next;
        if (!site) next = "👉 下一步：去「站点」启动本地站点，本机预览能打开再谈公网。";
        else if (!(chm || cpo)) next = "👉 下一步：去「工具」启动隧道，确认日志 login / proxy 成功。";
        else if (urls.isEmpty()) next = "👉 隧道在跑但还没读到公网地址；进对应控制台看分配的域名，"
                + "或点上面「⟳ 刷新」。";
        else next = "👉 本地与隧道都在跑；复制上面的公网地址发给别人。打不开去「访问排障」。";
        ovNext.setText(next);
    }


    /** 🎨 外观与易用性：字号 / 密度 / 动效 / 强调色，一处设置全 App 生效。 */
    private void appearanceHub() {
        UsageStore.add(this, "外观", "打开外观设置");
        Sheet s = sheet("🎨 外观与易用性", "一处设置，全 App 生效");
        s.box.addView(mono("看不清字就调「大字号」；按钮太散就切「紧凑」；"
                + "嫌动画晃眼就关「动效」。改完点「立即重绘」，主界面会按新设置重建。",
                12, 0xFFD3E3F2), lp(0, 4));

        final int[] fs = {sp.getInt("fontScale", 0)};
        final int[] ds = {sp.getInt("density", 0)};
        final boolean[] mo = {sp.getBoolean("motion", true)};

        final android.widget.Button bFs = (android.widget.Button)
                btn("🔤 字号：" + UiPrefs.fontLabel(fs[0]) + "（点按切换）", 1, null);
        bFs.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                fs[0] = (fs[0] + 1) % 3;
                sp.edit().putInt("fontScale", fs[0]).apply();
                UiPrefs.load(sp);
                bFs.setText("🔤 字号：" + UiPrefs.fontLabel(fs[0]) + "（点按切换）");
                bFs.setTextSize(UiPrefs.sp(12.5f));
                toast("字号：" + UiPrefs.fontLabel(fs[0]));
            }
        });
        s.box.addView(bFs);

        final android.widget.Button bDs = (android.widget.Button)
                btn("📐 布局：" + UiPrefs.densityLabel(ds[0]) + "（点按切换）", 1, null);
        bDs.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ds[0] = (ds[0] + 1) % 2;
                sp.edit().putInt("density", ds[0]).apply();
                UiPrefs.load(sp);
                bDs.setText("📐 布局：" + UiPrefs.densityLabel(ds[0]) + "（点按切换）");
                toast("布局：" + UiPrefs.densityLabel(ds[0]));
            }
        });
        s.box.addView(bDs);

        final android.widget.Button bMo = (android.widget.Button)
                btn((mo[0] ? "☑" : "☐") + "  界面动效（呼吸灯 / 过渡）", 1, null);
        bMo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                mo[0] = !mo[0];
                sp.edit().putBoolean("motion", mo[0]).apply();
                UiPrefs.load(sp);
                bMo.setText((mo[0] ? "☑" : "☐") + "  界面动效（呼吸灯 / 过渡）");
                toast(mo[0] ? "动效已开" : "动效已关，更省电");
            }
        });
        s.box.addView(bMo);

        s.box.addView(mono("── 强调色（4 色主题）──", 11, 0xFF6CC4FF), lp(0, 12));
        final int[] ai = {sp.getInt("accentIdx", 0)};
        final android.widget.Button bAc = (android.widget.Button)
                btn("🎨 当前：" + ACCENT_NAMES[Math.max(0, Math.min(3, ai[0]))]
                        + "（点按切换）", 1, null);
        bAc.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ai[0] = (ai[0] + 1) % ACCENTS.length;
                sp.edit().putInt("accentIdx", ai[0]).apply();
                applyAccent();
                bAc.setText("🎨 当前：" + ACCENT_NAMES[ai[0]] + "（点按切换）");
                toast("已切到 " + ACCENT_NAMES[ai[0]] + "，重绘后生效");
            }
        });
        s.box.addView(bAc);

        s.addButton("立即重绘", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                UsageStore.add(UnifiedActivity.this, "外观", "重绘界面");
                try { recreate(); } catch (Throwable t) { toast("请重新打开 App 生效"); }
            }
        });
        s.addButton("恢复默认", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putInt("fontScale", 0).putInt("density", 0)
                        .putBoolean("motion", true).putInt("accentIdx", 0).apply();
                UiPrefs.load(sp); applyAccent();
                toast("已恢复默认，点「立即重绘」生效");
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    /** 📋 设置备份 / 恢复：剪贴板文本，脱敏、零权限、零联网。 */
    private void backupHub() {
        UsageStore.add(this, "备份", "打开备份/恢复");
        Sheet s = sheet("📋 设置备份 / 恢复", "换机 / 重装前把偏好带走");
        s.box.addView(mono(BackupStore.note(), 11, 0xFF9AB4CC), lp(0, 4));
        final EditText ed = input("粘贴备份文本（UNIBAK1: 开头）", "", true);
        ed.setMinLines(3);
        s.box.addView(mono("导入框", 11, 0xFF8FD0FF), lp(0, 10));
        s.box.addView(ed, lp(0, 3));
        s.addButton("📤 导出并复制", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = BackupStore.export(UnifiedActivity.this, sp);
                if (t.length() == 0) { toast("导出失败"); return; }
                ed.setText(t);
                copy("统一隧道 设置备份", t);
                UsageStore.add(UnifiedActivity.this, "备份", "导出设置（已复制）");
                toast("已复制到剪贴板，粘到备忘录或发给自己的另一台设备");
            }
        });
        s.addButton("📥 导入并恢复", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String err = BackupStore.apply(UnifiedActivity.this, sp,
                        ed.getText().toString());
                if (err.length() > 0) { toast(err); return; }
                applyAccent();
                UsageStore.add(UnifiedActivity.this, "备份", "导入设置成功");
                toast("已恢复；点外观里的「立即重绘」让观感生效");
            }
        });
        s.addButton("清空导入框", 2, new View.OnClickListener() {
            @Override public void onClick(View v) { ed.setText(""); }
        });
        s.show();
    }

    /** 📑 站点模板库：4 套零依赖页面一键写入 app_www，自动备份旧页。 */
    private void templatesHub() {
        UsageStore.add(this, "模板", "打开站点模板库");
        Sheet s = sheet("📑 站点模板库", "不用会写 HTML 也能换个能跑的页面");
        s.box.addView(mono("写入前会把当前 index.html 备份成 index.html.bak，随时能换回来。\n"
                + "模板零外部依赖，离线也能打开；静态页之外跑不了 Node / Python / PHP。",
                11, 0xFF9AB4CC), lp(0, 4));
        s.box.addView(mono("当前站点目录：" + DeployStore.siteDir(this).getAbsolutePath(),
                10, 0xFF7E94AC), lp(0, 6));
        for (int i = 0; i < SiteTemplates.NAMES.length; i++) {
            final int idx = i;
            s.box.addView(btn(SiteTemplates.NAMES[i] + "  ·  " + SiteTemplates.DESCS[i], 1,
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean ok = SiteTemplates.apply(UnifiedActivity.this, idx);
                    UsageStore.add(UnifiedActivity.this, "模板",
                            (ok ? "写入 " : "写入失败 ") + SiteTemplates.NAMES[idx]);
                    toast(ok ? "已写入 " + SiteTemplates.NAMES[idx]
                            + "，本机预览可看效果" : "写入失败，请检查存储权限");
                }
            }));
        }
        s.addButton("↩ 恢复上一版", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean ok = SiteTemplates.restore(UnifiedActivity.this);
                toast(ok ? "已恢复备份页" : "没有找到备份（先写过一次模板才有）");
            }
        });
        s.addButton("🌐 本机预览", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                open(MiniWebServer.get().isRunning()
                        ? MiniWebServer.get().localUrl() : "http://127.0.0.1:" + DeployStore.port(UnifiedActivity.this));
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    /** 🕘 本机使用记录：时间线，只记动作与结论。 */
    private void usageHub() {
        Sheet s = sheet("🕘 本机使用记录", "只在本机 · 不联网 · 最多 60 条");
        s.box.addView(mono(UsageStore.text(this), 11, 0xFFD3E3F2), lp(0, 4));
        s.addButton("📋 复制全部", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("统一隧道 使用记录", UsageStore.text(UnifiedActivity.this)); }
        });
        s.addButton("🧹 清空记录", 2, new View.OnClickListener() {
            @Override public void onClick(View v) {
                UsageStore.clear(UnifiedActivity.this);
                toast("已清空");
            }
        });
        s.addButton("关闭", 1, null);
        s.show();
    }

    /** 🔢 端口速查 + 一键改端口：新手最常问「我该填哪个端口」。 */
    private void portCheatSheet() {
        UsageStore.add(this, "端口", "打开端口速查");
        Sheet s = sheet("🔢 端口速查 / 改端口", "隧道里的本地端口要和这里一致");
        s.box.addView(mono(
                "常用端口\n"
              + "  8080   本 App 内置站点默认（推荐）\n"
              + "  8000   自己起的静态服务常见端口\n"
              + "  3000   Node 开发服务（本 App 跑不了，仅作对照）\n"
              + "  80     需要 root，普通手机用不了\n"
              + "  4040   Cpolar 本机管理页（别拿它当网站端口）\n"
              + "  9200   ChmlFrp 相关本机端口\n\n"
              + "规则：1024~65535 都能用，挑一个没被占的；\n"
              + "改完这里，还要去控制台把隧道的本地端口改成同一个，并重启隧道。",
                11, 0xFFD3E3F2), lp(0, 4));
        final EditText ep = input("新端口（1024~65535）", String.valueOf(DeployStore.port(this)), false);
        ep.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        s.box.addView(mono("当前端口：" + DeployStore.port(this), 11, 0xFF8FD0FF), lp(0, 10));
        s.box.addView(ep, lp(0, 3));
        s.addButton("保存端口", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    int p = Integer.parseInt(ep.getText().toString().trim());
                    if (p < 1024 || p > 65535) { toast("端口要在 1024~65535 之间"); return; }
                    DeployStore.setPort(UnifiedActivity.this, p);
                    UsageStore.add(UnifiedActivity.this, "端口", "改为 " + p);
                    toast("已改为 " + p + "；记得同步改控制台隧道配置并重启隧道");
                } catch (Throwable t) { toast("请输入数字"); }
            }
        });
        s.addButton("🔌 探测当前端口", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.post(new Runnable() { @Override public void run() { probePort(); } });
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    /**
     * v4.1.0 · 问题 3：把「控制台版本」和 GitHub 线上源码摆在一起给用户核对。
     * 链接是固定 blob/main 路径，点开就是当前仓库的 AppInfo.java，不做二手转述。
     */
    private void onlineVersionCheck() {
        String chm = net.lyu323.unified.chm.EngineInfo.VERSION;
        String cpo = net.lyu323.unified.cpo.EngineInfo.VERSION;
        String uni = BuildInfo.VERSION;
        String installed = "";
        try {
            installed = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable ignored) {}
        Sheet s = sheet("线上版本核对", "本包版本 vs GitHub 当前源码");
        s.box.addView(mono(
                "本机实装\n"
              + "  统一隧道启动器  v" + (installed.length() > 0 ? installed : uni)
              + "（versionCode " + BuildInfo.VERSION_CODE + "）\n"
              + "  内嵌 ChmlFrp 控制台  v" + chm + "\n"
              + "  内嵌 Cpolar 控制台   v" + cpo + "\n\n"
              + "对照线上源码（点下面按钮直接打开，不经过本 App 转述）\n"
              + "  chmlfrp-launcher / AppInfo.java  →  VERSION 常量\n"
              + "  cpolar-launcher  / AppInfo.java  →  VERSION 常量\n"
              + "  unified-launcher / BuildInfo.java →  VERSION 常量\n\n"
              + "为什么以前只显示「统一 v4.0.10」\n"
              + "  内嵌控制台 header 原来只拼了 BuildInfo.label()，而它返回的是\n"
              + "  「统一 vX.Y.Z」；同时 EngineInfo 还停在 3.3.0 / 1.4.0，\n"
              + "  当时和线上仓库的版本也对不上。现在 header 同时写出\n"
              + "  「控制台 v… · 统一 v…」，本包为 " + uni + " / "
              + net.lyu323.unified.chm.EngineInfo.VERSION + " / "
              + net.lyu323.unified.cpo.EngineInfo.VERSION + "，\n"
              + "  点上面按钮可直接核对三个仓库 main 分支的源码常量。\n\n"
              + LiveState.peerInfo(), 11, Design.TEXT), lp(0, 4));
        s.addButton("打开 chmlfrp 线上 AppInfo", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                open("https://github.com/lyu323/chmlfrp-launcher/blob/main/src/net/lyu323/chmlfrp/AppInfo.java");
            }
        });
        s.addButton("打开 cpolar 线上 AppInfo", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                open("https://github.com/lyu323/cpolar-launcher/blob/main/src/net/lyu323/cpolar/AppInfo.java");
            }
        });
        s.addButton("打开统一壳 BuildInfo", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                open("https://github.com/lyu323/unified-launcher/blob/main/src/net/lyu323/unified/BuildInfo.java");
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
        UsageStore.add(this, "版本", "线上版本核对");
    }

    /**
     * v4.1.0 · UI 推倒重来：行式菜单。
     * 原来 30 多个等高按钮堆成一堵墙，现在是一行一条：图标 + 标题 + 右侧箭头 +
     * 细分隔线，长列表可扫读，点按区域也更大。
     * 签名故意与 btn(label, style, listener) 一致，旧调用点可机械替换。
     */
    private View menuRow(String label, int style, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(4), dp(10), dp(4), dp(10));
        TextView t = text(label, 12, style == 2 ? Design.ERR : Design.TEXT, false);
        t.setLineSpacing(dp(2), 1f);
        r.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView arrow = text("›", 18, Design.FAINT, true);
        r.addView(arrow, new LinearLayout.LayoutParams(WRAP, WRAP));
        r.setOnClickListener(new View.OnClickListener() {
            private long last = 0L;
            @Override public void onClick(View v) {
                long now = android.os.SystemClock.elapsedRealtime();
                if (now - last < 300L) return;
                last = now;
                if (l != null) try { l.onClick(v); }
                    catch (Throwable t) { CrashLog.record(UnifiedActivity.this, "menuRow", t); }
            }
        });
        View line = new View(this);
        line.setBackgroundColor(Design.LINE);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(r);
        wrap.addView(line, new LinearLayout.LayoutParams(MATCH, dp(1)));
        return wrap;
    }

    /** v4.1.0：首屏「开始使用」用大行卡替代四宫格色块。 */
    private View actionRow(String icon, String title, String sub, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Design.CARD); g.setCornerRadius(dp(18));
        g.setStroke(dp(1), Design.LINE);
        r.setBackground(g);
        r.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView ic = text(icon, 22, Design.TEXT, false);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(38), WRAP);
        r.addView(ic, ilp);
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.addView(text(title, 14, Design.TEXT, true));
        mid.addView(text(sub, 11, Design.MUTED, false));
        r.addView(mid, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView arrow = text("›", 20, Design.FAINT, true);
        r.addView(arrow, new LinearLayout.LayoutParams(WRAP, WRAP));
        r.setOnClickListener(l);
        LinearLayout.LayoutParams lpw = new LinearLayout.LayoutParams(MATCH, WRAP);
        lpw.topMargin = dp(8);
        r.setLayoutParams(lpw);
        return r;
    }

    private void compatReport() {
        try {
            final KernelCompat.Result r = KernelCompat.run(this);
            Sheet sh = sheet("📱 设备兼容报告", "如实判定，不承诺「所有手机」");
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(r.report, 11, 0xFFC6D6E8));
            sh.box.addView(scr, new LinearLayout.LayoutParams(MATCH, sheetBodyHeight()));
            sh.addButton("ChmlFrp 控制台", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { enterConsole(true); }
            });
            sh.addButton("Cpolar 控制台", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { enterConsole(false); }
            });
            sh.addButton("复制报告", 0, new View.OnClickListener() {
                @Override public void onClick(View v) { copy("统一隧道 兼容报告", r.report); }
            });
            sh.show();
        } catch (Throwable t) { CrashLog.record(this, "compatReport", t); toast("生成失败"); }
    }

    /**
     * v4.0.3：修图 3 的两个问题。
     *  ① 子弹窗叠在列表弹窗之上 → 两层 dimAmount 叠加，背景黑成一片；
     *     现在打开子项前先 dismiss 父弹窗。
     *  ② 19 个版本全做成按钮，列表长到滚不到底；改为「最近 6 条 + 查看全部」。
     */
    private void versionHistory() {
        final Sheet[] holder = new Sheet[1];
        final int recent = 6;
        SheetItems it = new SheetItems() {
            @Override public String[] items() {
                int n = VersionHistory.ENTRIES.length;
                int show = Math.min(recent, n);
                String[] out = new String[show + 3];
                for (int i = 0; i < show; i++) {
                    String[] q = VersionHistory.ENTRIES[n - 1 - i].split("\\|", 4);
                    out[i] = q[0] + "  ·  " + q[1];
                }
                out[show] = "📜 查看全部 " + n + " 条时间线";
                out[show + 1] = "⬇ 归档 Release（历史 APK + 源码）";
                out[show + 2] = "📄 仓库 HISTORY.md";
                return out;
            }
            @Override public void onClick(int i) {
                if (holder[0] != null) holder[0].dismiss();   // 关键：先关父弹窗
                int n = VersionHistory.ENTRIES.length;
                int show = Math.min(recent, n);
                if (i == show) allVersions();
                else if (i == show + 1) open(VersionHistory.ARCHIVE);
                else if (i == show + 2) open(VersionHistory.UNI_REPO + "/blob/main/HISTORY.md");
                else showVersion(n - 1 - i);
            }
        };
        Sheet sh = sheet("🕘 版本历史", VersionHistory.ENTRIES.length + " 个版本 · 最近 " + recent + " 条");
        holder[0] = sh;
        // v4.0.7 UI：这里原来放整份时间线在 150dp 的滚动框里，
        // 外层再滚一次就把顶部切掉半行（用户截图）。改成静态「最近 6 条」摘要，
        // 完整时间线交给「查看全部」那个可滚动页面。
        StringBuilder recentText = new StringBuilder();
        int n0 = VersionHistory.ENTRIES.length;
        for (int i = 0; i < Math.min(recent, n0); i++) {
            String[] q = VersionHistory.ENTRIES[n0 - 1 - i].split("\\|", 4);
            recentText.append("· ").append(q[0]).append("  ").append(q[1]).append('\n');
        }
        TextView preview = mono(recentText.toString().trim(), 10, 0xFF9AB4CC);
        preview.setPadding(dp(4), dp(4), dp(4), dp(8));
        sh.box.addView(preview, lp(0, 2));
        String[] items = it.items();
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            sh.box.addView(btn(items[i], 1, new View.OnClickListener() {
                @Override public void onClick(View v) { it.onClick(idx); }
            }));
        }
        sh.addButton("关闭", 2, null);
        sh.show();
    }

    private void allVersions() {
        Sheet s = sheet("📜 全部版本时间线", VersionHistory.ENTRIES.length + " 条 · 三个仓库");
        ScrollView scr = new ScrollView(this);
        scr.addView(mono(VersionHistory.text(), 10, 0xFFC6D6E8));
        s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(330)));
        s.addButton("复制", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("统一隧道 版本历史", VersionHistory.text()); }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    private void showVersion(int i) {
        String[] q = VersionHistory.ENTRIES[i].split("\\|", 4);
        Sheet s = sheet(q[0], q[1]);
        s.box.addView(mono(q[2] + "\n\n归档条目  " + q[3], 12, 0xFFC6D6E8), lp(0, 4));
        // 标签缩短，三等分也不会断句
        s.addButton("打开归档", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { open(VersionHistory.ARCHIVE); }
        });
        s.addButton("本版说明", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { open(VersionHistory.urlFor(i)); }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    /** v4.0.4：延迟趋势（Unicode 迷你波形），读本机缓存，不联网。 */
    private void latencyTrend() {
        try {
            SharedPreferences a = getSharedPreferences("chmlfrp", Context.MODE_PRIVATE);
            SharedPreferences b = getSharedPreferences("cpolar", Context.MODE_PRIVATE);
            String ha = a.getString(NetProbe.KEY_HISTORY, "");
            String hb = b.getString(NetProbe.KEY_HISTORY, "");
            StringBuilder r = new StringBuilder("📈 延迟趋势 · 最近 12 次后台采样\n\n");
            r.append("ChmlFrp  ").append(NetProbe.sparkline(ha)).append('\n')
             .append("  当前 ").append(a.getString(NetProbe.KEY_TEXT, "未检测")).append("\n\n");
            r.append("Cpolar   ").append(NetProbe.sparkline(hb)).append('\n')
             .append("  当前 ").append(b.getString(NetProbe.KEY_TEXT, "未检测")).append("\n\n");
            r.append("波形 ▁▂▃▄▅▆▇█ 按「相对区间」归一化：最低=▁，最高=█。\n")
             .append("每 20 秒采样一次（隧道运行时），数据只存本机，卸载即清除。\n")
             .append("测的是 TCP connect 往返，非 ICMP PING；只反映链路，不代表服务端接受隧道。");
            final String text = r.toString();
            Sheet s = sheet("📈 延迟趋势", "本机缓存 · 零联网");
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(text, 12, 0xFFC6D6E8));
            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(210)));
            s.addButton("复制", 0, new View.OnClickListener() {
                @Override public void onClick(View v) { copy("统一隧道 延迟趋势", text); }
            });
            s.addButton("关闭", 2, null);
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "latencyTrend", t); toast("打开失败"); }
    }

    /** v4.0.4：运行健康分，把散落各页的状态汇总成一张可复制的诊断卡。 */
    private void healthScore() {
        try {
            final HealthScore.Report r = HealthScore.evaluate(this);
            Sheet s = sheet("🩺 运行健康分", r.score + " / 100 · " + r.grade);
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(r.text(), 11, 0xFFC6D6E8));
            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(320)));
            s.addButton("复制诊断卡", 0, new View.OnClickListener() {
                @Override public void onClick(View v) { copy("统一隧道 健康分", r.text()); }
            });
            s.addButton("关闭", 2, null);
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "healthScore", t); toast("评分失败"); }
    }

    /** v4.0.4：配置快照列表 / 查看脱敏内容 / 一键回滚 / 删除。 */
    private void snapshots() {
        try {
            final java.util.List<ConfigSnapshot.Item> list = ConfigSnapshot.list(this);
            Sheet s = sheet("📸 配置快照", list.size() + " 份 · 最多 5 份 · 只存本机");
            if (list.isEmpty()) {
                s.box.addView(mono("还没有快照。\n\n每次在控制台保存配置 / YAML 时会自动留一份，"
                        + "改坏了可以一键回到上一个能跑的状态。", 12, 0xFF9AB4CC), lp(0, 6));
            } else {
                for (int i = 0; i < list.size(); i++) {
                    final ConfigSnapshot.Item it = list.get(i);
                    s.box.addView(btn(it.time + "  ·  " + it.engine + "  ·  " + it.label
                                    + "  (" + it.content.length() + " 字符)", 1,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) { snapshotDetail(it); }
                            }));
                }
            }
            s.addButton("手动存一份", 0, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String chm = "";
                    String cpo = "";
                    try { chm = net.lyu323.unified.chm.Config.readCurrent(UnifiedActivity.this); }
                    catch (Throwable ignored) {}
                    try { cpo = net.lyu323.unified.cpo.CpolarConfig.read(UnifiedActivity.this); }
                    catch (Throwable ignored) {}
                    ConfigSnapshot.save(UnifiedActivity.this, "ChmlFrp", "手动快照", chm);
                    if (cpo.length() > 0)
                        ConfigSnapshot.save(UnifiedActivity.this, "Cpolar", "手动快照", cpo);
                    toast("已保存快照");
                }
            });
            s.addButton("关闭", 2, null);
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "snapshots", t); toast("打开失败"); }
    }

    private void snapshotDetail(final ConfigSnapshot.Item it) {
        Sheet s = sheet("📸 " + it.engine + " · " + it.time, it.label + " · 内容已脱敏展示");
        ScrollView scr = new ScrollView(this);
        scr.addView(mono(ConfigSnapshot.redact(it.content), 11, 0xFFC6D6E8));
        s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(240)));
        s.addButton("回滚到这份", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    if ("Cpolar".equals(it.engine))
                        net.lyu323.unified.cpo.CpolarConfig.write(UnifiedActivity.this, it.content);
                    else
                        net.lyu323.unified.chm.Config.write(UnifiedActivity.this,
                                "restored.conf", it.content);
                    toast("已回滚，请进对应控制台确认");
                } catch (Throwable t) { toast("回滚失败：" + t.getMessage()); }
            }
        });
        s.addButton("删除", 2, new View.OnClickListener() {
            @Override public void onClick(View v) {
                ConfigSnapshot.delete(UnifiedActivity.this, it.id);
                toast("已删除");
            }
        });
        s.addButton("关闭", 2, null);
        s.show();
    }

    // ============================================================ v4.0.3 新增

    /** 连接测试：两个目标各测 4 次 TCP 握手，写缓存并刷新两侧通知栏。 */
    private void connectionTest() {
        toast("正在测延迟（TCP 握手 ×4）…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final NetProbe.Result a = LatencyWorker.once(
                            UnifiedActivity.this, "chmlfrp", "www.chmlfrp.net", 443);
                    final NetProbe.Result b = LatencyWorker.once(
                            UnifiedActivity.this, "cpolar", "dashboard.cpolar.com", 443);
                    final String report =
                            "连接测试 · 两个引擎各自的目标\n"
                          + "说明：普通 App 无 root，不能发 ICMP；这里是 TCP connect 往返，非 ICMP PING\n\n"
                          + "── ChmlFrp 目标 ──\n" + a.report()
                          + "\n\n── Cpolar 目标 ──\n" + b.report()
                          + "\n\n结果已写入缓存，通知栏展开区新增「延迟」字段可常驻显示。";
                    // 缓存写完后重建通知（只发 Intent，不碰隧道进程）
                    try {
                        startService(new Intent(UnifiedActivity.this,
                                net.lyu323.unified.chm.FrpService.class)
                                .setAction(net.lyu323.unified.chm.FrpService.ACTION_REFRESH));
                    } catch (Throwable ignored) {}
                    try { net.lyu323.unified.cpo.CpolarService.refresh(UnifiedActivity.this); }
                    catch (Throwable ignored) {}
                    h.post(new Runnable() {
                        @Override public void run() {
                            Sheet s = sheet("📶 连接测试", "TCP 握手延迟 · 4 次采样");
                            ScrollView scr = new ScrollView(UnifiedActivity.this);
                            scr.addView(mono(report, 11, 0xFFC6D6E8));
                            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(320)));
                            s.addButton("复制报告", 0, new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    copy("统一隧道 连接测试", report);
                                }
                            });
                            s.addButton("关闭", 2, null);
                            s.show();
                        }
                    });
                } catch (final Throwable t) {
                    CrashLog.record(UnifiedActivity.this, "connectionTest", t);
                    h.post(new Runnable() {
                        @Override public void run() { toast("测试失败：" + t.getMessage()); }
                    });
                }
            }
        }, "union-conn-test").start();
    }

    /** 令牌为什么会过期：状态 + 完整机制说明。 */
    private void tokenExplain() {
        try {
            final String text = net.lyu323.unified.chm.TokenCare.statusText(this);
            Sheet s = sheet("🔐 令牌为什么会过期", net.lyu323.unified.chm.TokenCare.state(this));
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(text, 11, 0xFFC6D6E8));
            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(330)));
            s.addButton("复制说明", 0, new View.OnClickListener() {
                @Override public void onClick(View v) { copy("统一隧道 令牌说明", text); }
            });
            s.addButton("关闭", 2, null);
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "tokenExplain", t); toast("打开失败"); }
    }

    /** Cpolar 为什么没有 OAuth 登录 + 浏览器登录辅助怎么用。 */
    private void browserLogin() {
        try {
            final String text = net.lyu323.unified.cpo.BrowserLogin.guide();
            Sheet s = sheet("🌐 Cpolar 登录方式", "官方没有第三方 OAuth 端点");
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(text, 11, 0xFFC6D6E8));
            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(300)));
            s.addButton("打开官网登录", 0, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    net.lyu323.unified.cpo.BrowserLogin.open(
                            UnifiedActivity.this, net.lyu323.unified.cpo.BrowserLogin.LOGIN_URL);
                }
            });
            s.addButton("打开验证页", 1, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    net.lyu323.unified.cpo.BrowserLogin.open(
                            UnifiedActivity.this, net.lyu323.unified.cpo.BrowserLogin.VERIFY_URL);
                }
            });
            s.addButton("关闭", 2, null);
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "browserLogin", t); toast("打开失败"); }
    }

    /** 内核体检：读真实 ELF 头，给出可执行 / 需导入的结论。 */
    private void kernelCheck() {
        try {
            final String text = KernelInspector.report(this);
            KernelInspector.Info i = KernelInspector.inspect(this);
            Sheet s = sheet("🔬 客户端内核体检", i.verdict);
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(text, 11, 0xFFC6D6E8));
            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(320)));
            s.addButton("官方下载页", 0, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    open(net.lyu323.unified.cpo.BrowserLogin.DOWNLOAD_URL);
                }
            });
            s.addButton("复制报告", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { copy("统一隧道 内核体检", text); }
            });
            s.addButton("关闭", 2, null);
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "kernelCheck", t); toast("体检失败"); }
    }

    private String configDigest() {
        SharedPreferences a = getSharedPreferences("chmlfrp", Context.MODE_PRIVATE);
        SharedPreferences d = getSharedPreferences("cpolar", Context.MODE_PRIVATE);
        StringBuilder b = new StringBuilder("统一隧道 配置摘要（已脱敏）\n");
        b.append("版本        ").append(VERSION).append('\n');
        b.append("包名        ").append(getPackageName()).append('\n');
        b.append("ChmlFrp 登录 ").append(a.getString("userToken", "").length() > 0 ? "已保存" : "未登录").append('\n');
        b.append("Cpolar 令牌  ").append(d.getString("token", "").length() > 0 ? "已保存" : "未填写").append('\n');
        b.append("Cpolar 隧道  ").append(net.lyu323.unified.cpo.CpolarConfig.count(
                net.lyu323.unified.cpo.CpolarConfig.read(this))).append(" 条\n");
        b.append("主题        ").append(a.getInt("themeId", 0)).append(" / ")
         .append(d.getInt("themeId", 0)).append("（chm / cpo）\n");
        b.append("守护        ").append(a.getBoolean("watchdog", true) ? "开" : "关")
         .append(" / ").append(d.getBoolean("watchdog", true) ? "开" : "关").append('\n');
        b.append("3D 特效     ").append(sp.getBoolean("fx3d", true) ? "开" : "关").append('\n');
        b.append("\n不含：令牌 / authtoken 明文、公网域名、日志正文、账号、设备标识。\n")
         .append("这是只读摘要，不含可导入的令牌；跨设备请重新 OAuth / 重新粘贴 authtoken。");
        return b.toString();
    }

    private boolean lowEnd() {
        try {
            long max = Runtime.getRuntime().maxMemory();
            android.app.ActivityManager am = (android.app.ActivityManager)
                    getSystemService(Context.ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return max < 96L * 1024 * 1024 || mi.totalMem < 2L * 1024 * 1024 * 1024
                    || Build.VERSION.SDK_INT < 26;
        } catch (Throwable t) { return false; }
    }

    // ============================================================ 日志中心

    /** which: 0 全部 / 1 ChmlFrp / 2 Cpolar / 3 崩溃日志 */
    private void logCenter() { logCenter(0); }

    private void logCenter(final int which) {
        final StringBuilder body = new StringBuilder();
        if (which == 0 || which == 1) {
            body.append("════ ChmlFrp 运行日志 ════\n")
                .append(tailFile("runtime_chm.log", 24000)).append('\n');
        }
        if (which == 0 || which == 2) {
            body.append("════ Cpolar 运行日志 ════\n")
                .append(tailFile("runtime_cpo.log", 24000)).append('\n');
        }
        if (which == 0 || which == 3) {
            body.append("════ 崩溃 / 异常日志 ════\n")
                .append(CrashLog.read(this)).append('\n');
        }
        final String s = CrashLog.redact(body.toString());
        Sheet sh = sheet("日志中心 · 已脱敏", "两个引擎日志已分开存储，互不覆盖");
        TextView tv = mono(s.length() > 26000 ? s.substring(s.length() - 26000) : s,
                11, 0xFFC6D6E8);
        ScrollView scr = new ScrollView(this);
        scr.addView(tv);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(MATCH, dp(340));
        sh.box.addView(scr, lp2);
        sh.addButton("复制全部", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("统一隧道 日志", s); }
        });
        sh.addButton("清空日志", 2, new View.OnClickListener() {
            @Override public void onClick(View v) { clearLogs(); }
        });
        sh.addButton("关闭", 1, null);
        sh.show();
    }

    private String tailFile(String name, int max) {
        try {
            File f = new File(getFilesDir(), name);
            if (!f.exists()) return "（暂无记录）";
            FileInputStream is = new FileInputStream(f);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            String s = new String(bos.toByteArray(), "UTF-8");
            return s.length() > max ? "…（前略）\n" + s.substring(s.length() - max) : s;
        } catch (Exception e) { return "读取失败：" + e.getMessage(); }
    }

    private void clearLogs() {
        for (String n : new String[]{"runtime_chm.log", "runtime_cpo.log", "runtime.log"})
            try { new File(getFilesDir(), n).delete(); } catch (Throwable ignored) {}
        CrashLog.clear(this);
        refreshCrashBar();
        toast("日志已清空");
    }

    private void crashDialog() {
        Sheet s = sheet("上次异常", "异常已完整记录，可复制排障");
        s.box.addView(mono(CrashLog.read(this), 11, 0xFFFFC9C9), lp(0, 4));
        s.addButton("复制", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("统一隧道 崩溃日志", CrashLog.read(UnifiedActivity.this)); }
        });
        s.addButton("清空并关闭红条", 2, new View.OnClickListener() {
            @Override public void onClick(View v) { CrashLog.clear(UnifiedActivity.this); refreshCrashBar(); }
        });
        s.addButton("关闭", 1, null);
        s.show();
    }

    /** v4.0.0 两个引擎共用 runtime.log，升级时保留一份归档并各复制一份。 */
    private void migrateLegacyLog() {
        try {
            File old = new File(getFilesDir(), "runtime.log");
            if (!old.exists() || sp.getBoolean("logMigrated", false)) return;
            for (String n : new String[]{"runtime_chm.log", "runtime_cpo.log"}) {
                File dst = new File(getFilesDir(), n);
                if (dst.exists()) continue;
                FileInputStream in = new FileInputStream(old);
                FileOutputStream out = new FileOutputStream(dst);
                byte[] buf = new byte[4096]; int k;
                while ((k = in.read(buf)) > 0) out.write(buf, 0, k);
                in.close(); out.close();
            }
            sp.edit().putBoolean("logMigrated", true).commit();
        } catch (Throwable t) { CrashLog.record(this, "migrateLegacyLog", t); }
    }

    // ============================================================ 安全模式 / 开关

    private void safeMode() {
        Sheet s = sheet("安全模式", "低端机 / 疑似闪退时一键降负载");
        s.box.addView(mono("会同时做这几件事（可随时在各控制台设置页改回来）：\n"
                + "  · 关闭 3D 启动特效\n"
                + "  · 关闭通知栏「面板状态」字段（避免任何网络读取）\n"
                + "  · 两个引擎守护上限设为 0（不自动重连，避免反复拉起）\n"
                + "  · 通知密度设为紧凑 5 行\n"
                + "  · 关闭通知栏 3 秒速度刷新\n\n"
                + "内核、令牌、隧道配置一律不动。", 12, 0xFFC6D6E8), lp(0, 4));
        s.addButton("开启安全模式", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putBoolean("fx3d", false).commit();
                SharedPreferences a = getSharedPreferences("chmlfrp", Context.MODE_PRIVATE);
                SharedPreferences b = getSharedPreferences("cpolar", Context.MODE_PRIVATE);
                a.edit().putInt("maxRestart", 0).putBoolean("watchdog", false)
                        .putInt("notifyDensity", 0).putBoolean("notifyFull", false)
                        .putBoolean("notifySpeed", false).commit();
                b.edit().putInt("maxRestart", 0).putBoolean("watchdog", false)
                        .putInt("notifyDensity", 0).putBoolean("notifySpeed", false)
                        .putLong("notifyFields", 0L).commit();
                toast("已开启安全模式，重启两个引擎后生效");
            }
        });
        s.addButton("恢复默认", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putBoolean("fx3d", true).commit();
                getSharedPreferences("chmlfrp", Context.MODE_PRIVATE).edit()
                        .putInt("maxRestart", 5).putBoolean("watchdog", true)
                        .putInt("notifyDensity", 1).putBoolean("notifyFull", true)
                        .putBoolean("notifySpeed", true).commit();
                getSharedPreferences("cpolar", Context.MODE_PRIVATE).edit()
                        .putInt("maxRestart", 5).putBoolean("watchdog", true)
                        .putInt("notifyDensity", 1).putBoolean("notifySpeed", true)
                        .putLong("notifyFields", (1L << 15) - 1L).commit();
                toast("已恢复默认");
            }
        });
        s.addButton("取消", 2, null);
        s.show();
    }

    // ============================================================ v4.0.6 创意功能

    private int splashStyle() {
        return Math.max(0, Math.min(3, sp.getInt("splashStyle", 0)));
    }

    private long splashMs() {
        int i = Math.max(0, Math.min(2, sp.getInt("splashSpeed", 1)));
        return new long[]{1200L, 1500L, 2000L}[i];
    }

    /** 🎬 启动动画：4 种样式 × 3 档时长 × 总开关，点跳过按钮也能立即结束。 */
    private void splashSettings() {
        final boolean on = sp.getBoolean("fx3d", true);
        final String[] items = {
            "样式 ① 双引擎交叠菱形" + mark(splashStyle() == 0),
            "样式 ② 旋转二十面体" + mark(splashStyle() == 1),
            "样式 ③ 隧道门" + mark(splashStyle() == 2),
            "样式 ④ 极简（最省电）" + mark(splashStyle() == 3),
            "时长 1.2 秒（快）" + mark(sp.getInt("splashSpeed", 1) == 0),
            "时长 1.5 秒（默认）" + mark(sp.getInt("splashSpeed", 1) == 1),
            "时长 2.0 秒（慢）" + mark(sp.getInt("splashSpeed", 1) == 2),
            on ? "⏻ 关闭启动动画" : "⏻ 开启启动动画",
        };
        sheet("🎬 启动动画设置", "下次启动生效 · 播放中点右上角「跳过」可立即进入",
                new SheetItems() {
                    @Override public String[] items() { return items; }
                    @Override public void onClick(int i) {
                        if (i < 4) sp.edit().putInt("splashStyle", i).commit();
                        else if (i < 7) sp.edit().putInt("splashSpeed", i - 4).commit();
                        else sp.edit().putBoolean("fx3d", !on).commit();
                        toast("已保存，下次启动生效");
                    }
                });
    }

    private static String mark(boolean b) { return b ? "   ✓" : ""; }

    /** 🎨 强调色：4 色，影响主按钮 / 卡片描边 / 版本 chip / 启动舞台光弧。 */
    private void accentSheet() {
        final String[] items = new String[ACCENT_NAMES.length];
        int cur = Math.max(0, Math.min(ACCENT_NAMES.length - 1, sp.getInt("accentIdx", 0)));
        for (int i = 0; i < items.length; i++)
            items[i] = ACCENT_NAMES[i] + (i == cur ? "   ✓" : "");
        sheet("🎨 强调色", "4 色主题 · 立即生效，重启后保持", new SheetItems() {
            @Override public String[] items() { return items; }
            @Override public void onClick(int i) {
                sp.edit().putInt("accentIdx", i).commit();
                applyAccent();
                recreate();
            }
        });
    }

    /** 📦 存储占用：直接解释「下载 30MB / 安装后 62MB」的构成，不含任何水分。 */
    private void storageInfo() {
        try {
            long apk = new java.io.File(getApplicationInfo().sourceDir).length();
            long lib = dirSize(new java.io.File(getApplicationInfo().nativeLibraryDir));
            long data = dirSize(getFilesDir());
            long cache = dirSize(getCacheDir());
            final String report =
                  "📦 存储占用 · 统一隧道 v" + BuildInfo.VERSION + "\n\n"
                + "下载包（APK，已压缩）   " + fmtSize(apk) + "\n"
                + "系统解压的可执行内核     " + fmtSize(lib) + "\n"
                + "应用数据                 " + fmtSize(data) + "\n"
                + "缓存                     " + fmtSize(cache) + "\n"
                + "────────────────────────\n"
                + "合计                     " + fmtSize(apk + lib + data + cache) + "\n\n"
                + "为什么安装后比下载包大？\n"
                + "APK 里的 frpc / cpolar 内核是 deflate 压缩的（v4.0.4 起，下载才小）。\n"
                + "但它们是「可执行 ELF」：启动隧道要用 ProcessBuilder 直接跑真实文件路径，\n"
                + "Android 必须在安装时把 primary ABI 那一份解压到 nativeLibraryDir\n"
                + "（Manifest 声明 extractNativeLibs=\"true\"）。应用私有数据目录在\n"
                + "targetSdk 29+ 禁止执行二进制，所以不能改成运行时自己解压。\n"
                + "占用 = 压缩的 APK + 一份解压出来的内核，是系统标准行为，\n"
                + "不是重复安装、不是垃圾缓存，清缓存也清不掉内核。\n\n"
                + "v4.0.6 起做了什么\n"
                + "主包只带 arm64-v8a 一套内核，去掉了另外两个 ABI 目录\n"
                + "（它们在 APK 里白占约 17 MB，这台设备永远用不到）：\n"
                + "  下载包 30 MB → 约 12 MB，安装后 62 MB → 约 43 MB。\n"
                + "其它架构设备请用同版本 -allabi 包，或在「🔬 内核体检」里导入对应客户端。\n"
                + "当前装的是哪个包，去「🔍 版本与包型自检」自动识别。\n\n"
                + "清缓存只会清掉日志/临时文件，不会删除内核或配置。";
            Sheet s = sheet("📦 存储占用 / 内核", "下载 " + fmtSize(apk)
                    + " · 合计 " + fmtSize(apk + lib + data + cache));
            ScrollView scr = new ScrollView(this);
            scr.addView(mono(report, 11, 0xFFC6D6E8));
            s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(320)));
            s.addButton("清理缓存", 0, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    clearDir(getCacheDir(), false);
                    toast("缓存已清理（内核与配置保留）");
                }
            });
            s.addButton("内核体检 / 导入", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { kernelCheck(); }
            });
            s.addButton("复制报告", 2, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    copy("统一隧道 存储占用", report);
                }
            });
            s.show();
        } catch (Throwable t) { CrashLog.record(this, "storageInfo", t); toast("读取失败"); }
    }

    private static long dirSize(java.io.File f) {
        if (f == null || !f.exists()) return 0L;
        if (f.isFile()) return f.length();
        long n = 0L;
        java.io.File[] a = f.listFiles();
        if (a != null) for (java.io.File x : a) n += dirSize(x);
        return n;
    }

    private static void clearDir(java.io.File f, boolean self) {
        try {
            if (f == null || !f.exists()) return;
            if (f.isDirectory()) {
                java.io.File[] a = f.listFiles();
                if (a != null) for (java.io.File x : a) clearDir(x, true);
            }
            if (self) f.delete();
        } catch (Throwable ignored) {}
    }

    private static String fmtSize(long b) {
        if (b >= 1024L * 1024L) return String.format("%.2f MB", b / 1048576.0);
        if (b >= 1024L) return String.format("%.2f KB", b / 1024.0);
        return b + " B";
    }

    private void toggleFx() {
        final boolean on = sp.getBoolean("fx3d", true);
        Sheet s = sheet("3D 动态启动特效", "当前：" + (on ? "开启" : "关闭"));
        s.box.addView(mono("纯 Canvas 手写的双线框多面体 + 双光环 + 60 粒子 + 扫描光，零第三方依赖。\n"
                + "v4.0.1 起启动页点一下即可跳过；关闭后启动更快、更省电。\n"
                + "两套控制台各自的 3D 开关仍在各自设置页。", 12, 0xFFC6D6E8), lp(0, 4));
        s.addButton(on ? "关闭" : "开启", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putBoolean("fx3d", !on).commit();
                toast("已" + (on ? "关闭" : "开启") + "，下次启动生效");
            }
        });
        s.addButton("取消", 2, null);
        s.show();
    }

    private void battery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.parse("package:" + getPackageName())));
            } catch (Throwable t2) { toast("无法打开系统设置"); }
        }
    }

    // ============================================================ 更新 / 弹窗

    private void autoCheck() {
        if (!sp.getBoolean("autoCheck", true)) return;
        if (System.currentTimeMillis() - sp.getLong("lastAutoCheck", 0L) < 6 * 3600_000L) return;
        sp.edit().putLong("lastAutoCheck", System.currentTimeMillis()).commit();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final UpdateChecker.Info info = UpdateChecker.parse(UpdateChecker.fetch());
                    h.post(new Runnable() {
                        @Override public void run() { if (info.ok && info.newer) showUpdate(info); }
                    });
                } catch (Throwable t) { CrashLog.record(UnifiedActivity.this, "autoCheck", t); }
            }
        }, "union-autocheck").start();
    }

    private void checkUpdate() {
        toast("正在检查更新…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final UpdateChecker.Info info = UpdateChecker.parse(UpdateChecker.fetch());
                    h.post(new Runnable() {
                        @Override public void run() {
                            sp.edit().putLong("lastManualCheck", System.currentTimeMillis()).commit();
                            showUpdate(info);
                        }
                    });
                } catch (final Throwable t) {
                    CrashLog.record(UnifiedActivity.this, "checkUpdate", t);
                    h.post(new Runnable() {
                        @Override public void run() { toast("检查失败：" + t.getMessage()); }
                    });
                }
            }
        }, "union-check").start();
    }

    private void showUpdate(final UpdateChecker.Info info) {
        Sheet s = sheet("检查更新", info.ok ? info.status() : "请求失败");
        String body = UpdateChecker.plain(info.body);
        s.box.addView(mono((info.ok ? info.status() + "\n\n" : info.status() + "\n\n")
                + (info.name.length() > 0 ? info.name + "\n\n" : "")
                + (body.length() > 0 ? body : "（本次没有更新说明）")
                + "\n\n数据源：" + UpdateChecker.API_LATEST
                + "\n不上传任何令牌 / 设备 / 日志；不自动下载安装。", 12, 0xFFC6D6E8), lp(0, 4));
        s.addButton("查看更新日志", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { open(REPO_URL + "/blob/main/CHANGELOG.md"); }
        });
        if (info.newer && info.apkUrl.length() > 0) {
            // v4.3.3：统一启动器有 2 个 APK，不再只给一个「本地下载」按钮。
            // 列出两个版本，显示 tag / 架构 / 大小，并按真机 CPU 与已装包型
            // 打「推荐」「当前」徽章，用户自己点卡片选。
            final String vt = info.tag.length() > 0 ? info.tag : "v" + BuildInfo.VERSION;
            s.box.addView(UpdateVariants.choices(this, vt,
                    new UpdateVariants.OnPick() {
                        @Override public void onPick(String url, String asset) {
                            localDownload(url);
                        }
                    }), lp(0, 4));
            s.addButton("⬇ 直接下载推荐包", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { localDownload(info.apkUrl); }
            });
        }
        s.addButton("关闭", 2, null);
        s.show();
    }

    /**
     * v4.0.9：下载弹窗重做。
     *  · 实时网速 / 百分比 / 已下大小 / 预计剩余 / 阶段播报（原来只有一根光秃秃的进度条）
     *  · 下载完成用 ApkInstaller 走 ACTION_INSTALL_PACKAGE + 未知来源授权引导，
     *    真正确保「拉起系统安装界面」，失败给「重新安装」与「复制路径」兜底
     */
    private void localDownload(final String url) {
        final Sheet s = sheet("本地下载", "关掉弹窗也会继续下载，回来接着看进度");
        final TextView stat = text("准备下载…", 13, Design.TEXT, true);
        s.box.addView(stat, lp(0, 2));

        final ProgressBar pb = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        pb.setMax(1000); pb.setIndeterminate(false);
        try {
            pb.setProgressTintList(ColorStateList.valueOf(ACCENT));
            pb.setProgressBackgroundTintList(ColorStateList.valueOf(Design.CARD2));
        } catch (Throwable ignored) {}
        LinearLayout.LayoutParams pbp = new LinearLayout.LayoutParams(MATCH, dp(8));
        pbp.topMargin = dp(12);
        s.box.addView(pb, pbp);

        final TextView line1 = text("", 12, Design.TEXT, false);
        final TextView line2 = text("", 11, Design.OK, false);
        s.box.addView(line1, lp(0, 10));
        s.box.addView(line2, lp(0, 4));
        s.box.addView(tip("同一个下载任务全局唯一，关掉弹窗不会中断；"
                + "支持 Range 时 4 连接并发，断点分段各自保留。只有点「取消下载」才暂停。", 0), lp(0, 12));

        final java.io.File[] apk = {null};
        final long[] done = {0L}, total = {-1L};
        final Runnable refresh = new Runnable() {
            @Override public void run() {
                if (total[0] > 0L) {
                    pb.setProgress((int) (done[0] * 1000L / total[0]));
                    line1.setText((int) (done[0] * 100L / total[0]) + "%   ·   "
                            + net.lyu323.unified.chm.ApkDownloader.size(done[0]) + " / "
                            + net.lyu323.unified.chm.ApkDownloader.size(total[0]));
                } else {
                    line1.setText("已下载 "
                            + net.lyu323.unified.chm.ApkDownloader.size(done[0])
                            + "   ·   总大小获取中");
                }
            }
        };

        net.lyu323.unified.chm.ApkDownloader.Callback cb =
                new net.lyu323.unified.chm.ApkDownloader.Callback() {
            @Override public void progress(long d, long t) {
                done[0] = d; total[0] = t; refresh.run();
            }
            @Override public void stats(long sp, long et) {
                line2.setText("⚡ " + net.lyu323.unified.chm.ApkDownloader.speed(sp)
                        + "   ·   " + net.lyu323.unified.chm.ApkDownloader.eta(et));
            }
            @Override public void state(String text) { stat.setText(text); }
            @Override public void done(java.io.File f) {
                apk[0] = f; done[0] = f.length(); total[0] = f.length();
                pb.setProgress(1000); refresh.run();
                line2.setText("✅ 校验通过 · " + net.lyu323.unified.chm.ApkDownloader.size(f.length()));
                UsageStore.add(UnifiedActivity.this, "下载",
                        f.getName() + " · " + net.lyu323.unified.chm.ApkDownloader.size(f.length()));
                String err = ApkInstaller.install(UnifiedActivity.this,
                        net.lyu323.unified.chm.ApkProvider.uri(UnifiedActivity.this, f.getName()), f);
                if (err == null) {
                    stat.setText("✅ 已拉起系统安装界面");
                    toast("下载完成，是否安装由你确认");
                } else {
                    stat.setText("⚠ 安装界面未拉起（文件已保留，可点重新安装）");
                    line1.setText(err); toast(err);
                    copy("统一隧道 APK 路径", f.getAbsolutePath());
                }
            }
            @Override public void error(String m) {
                stat.setText("❌ 下载未完成");
                line1.setText(m);
                line2.setText("进度已保留，回来点同一条即可续传");
            }
        };

        s.addStickyButton("重新安装", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (apk[0] == null) { toast("还没有下载完成的文件"); return; }
                String err = ApkInstaller.install(UnifiedActivity.this,
                        net.lyu323.unified.chm.ApkProvider.uri(UnifiedActivity.this, apk[0].getName()),
                        apk[0]);
                toast(err == null ? "已再次拉起系统安装界面" : err);
            }
        });
        s.addStickyButton("复制路径", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (apk[0] != null) copy("统一隧道 APK 路径", apk[0].getAbsolutePath());
                else toast("还没有下载完成的文件");
            }
        });
        s.addStickyButton("⏸ 取消下载（保留进度）", 2, new View.OnClickListener() {
            @Override public void onClick(View v) {
                net.lyu323.unified.chm.ApkDownloader.cancel(url);
                stat.setText("已暂停 · 进度已保留");
                toast("已暂停，回来点同一条从断点续传");
                UsageStore.add(UnifiedActivity.this, "下载", "手动暂停");
            }
        });
        s.addButton("关闭（后台继续）", 1, null);
        s.show();

        // 关键：start() 幂等 —— 已有任务只换观察者并回放进度，不会重新开一条线程
        boolean wasActive = net.lyu323.unified.chm.ApkDownloader.isActive(url);
        net.lyu323.unified.chm.ApkDownloader.start(this, url, cb);
        if (wasActive) stat.setText("↻ 已恢复上次下载进度（没有重新下载）");
    }


    private void showDisclaimer() {
        String msg = "统一隧道启动器 · 免责声明与域名清单（一次同意覆盖两个引擎）\n\n"
                + "① 本 App 只是本地启动器，不提供任何服务器、节点或穿透服务；账号、令牌、节点、套餐与可用性由 ChmlFrp / Cpolar 官方决定。\n\n"
                + "② 会联网的地址（只读 GET 或用户主动触发）：ChmlFrp 官网 / 面板 / API / OAuth 授权页、ChmlFrp 节点、"
                + "Cpolar 官方面板、本机 127.0.0.1:4040 / 9200、api.github.com + github.com + GitHub 资产 CDN、qm.qq.com。\n\n"
                + "③ 令牌 / authtoken / 配置 / 日志 / 隧道缓存只存本机，卸载即清除；检查更新不上传设备、账号、令牌或日志；"
                + "不自动下载安装，是否安装由你确认。\n\n"
                + "④ 内置内核是第三方闭源二进制：ChmlFrp 魔改 frpc、fatedier frp 0.61.1、Cpolar 2022 年 32 位 ARM 客户端；"
                + "权利归各自原作者，不随本仓库源码分发。\n\n"
                + "⑤ 前台服务、通知、开机自启、电池优化白名单仅用于维持隧道；不申请定位 / 通讯录 / 电话 / 存储 / 相机 / 短信等隐私权限。\n\n"
                + "⑥ v4.0.1 会记录本机崩溃 / 异常日志（crash.log，已脱敏）用于排障，只存本机、不上传，可在日志中心清空。";
        Sheet s = sheet("免责声明", "v" + BuildInfo.VERSION
                + " · 一次同意覆盖两个引擎");
        ScrollView scr = new ScrollView(this);
        scr.addView(mono(msg, 12, 0xFFC6D6E8));
        s.box.addView(scr, new LinearLayout.LayoutParams(MATCH, dp(320)));
        s.addButton("我已阅读并同意", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putBoolean("disclaimerAgreed", true).commit();
                try { Disclaimer.agree(UnifiedActivity.this); } catch (Throwable ignored) {}
                try { net.lyu323.unified.cpo.Disclaimer.agree(UnifiedActivity.this); } catch (Throwable ignored) {}
                toast("已同意；两个引擎的声明不再重复弹出");
                // v4.0.6：3D 已在声明之前播完，这里不再二次播放，直接进主界面
            }
        });
        s.addButton("查看域名清单", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { hosts(); }
        });
        s.show();
    }

    private void hosts() {
        Sheet s = sheet("域名清单（只读）", "完整清单在两套控制台各自的设置页");
        s.box.addView(mono(
                "ChmlFrp: www.chmlfrp.net / panel.chmlfrp.net / panel.chmlfrp.com /\n"
                + "  api.chmlfrp.com / api.chmlfrp.net / docs.chmlfrp.net / uk.frp.one\n"
                + "Cpolar:  dashboard.cpolar.com / www.cpolar.com / 本机 4040、9200\n"
                + "GitHub:  api.github.com / github.com / *.githubusercontent.com\n"
                + "QQ:      qm.qq.com（官方公开短链）", 12, 0xFFC6D6E8), lp(0, 4));
        s.addButton("知道了", 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                // Sheet.addButton 会在回调后 dismiss 自己；延迟一点再弹声明，
                // 避免两个 Sheet 叠在一起（v4.0.3 修过的双层遮罩问题）。
                h.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (!sp.getBoolean("disclaimerAgreed", false)) showDisclaimer();
                    }
                }, 140L);
            }
        });
        s.show();
    }

    private void repos() {
        // v4.0.7：标签与地址都从 EngineInfo 自动读，升级模块不会过期
        // v4.0.8：标签与地址都从 ReleaseLinks / EngineInfo 自动读，五个 APK 互链
        final String[] items = ReleaseLinks.repoLabels();
        final String[] urls = {ReleaseLinks.UNI_REPO,
                net.lyu323.unified.chm.EngineInfo.REPO,
                net.lyu323.unified.cpo.EngineInfo.REPO};
        sheet("三个开源仓库 · public / MIT", "版本自动读取 · 点条目打开", new SheetItems() {
            @Override public String[] items() { return items; }
            @Override public void onClick(int i) { open(urls[i]); }
        });
    }

    private void openQq() {
        try {
            QqHelper.Result r = QqHelper.launch(this, QqHelper.QQ_LANDING_DEFAULT,
                    QqHelper.QQ_RAWUIN_DEFAULT, QqHelper.QQ_CARDTYPE_DEFAULT, "");
            toast(r.qqInstalled ? "已打开 QQ 加好友页" : "未检测到 QQ，已用浏览器打开官方短链");
        } catch (Throwable t) {
            CrashLog.record(this, "openQq", t);
            open(QqHelper.QQ_URL);
        }
    }

    private String diagnostics() {
        StringBuilder b = new StringBuilder("统一隧道启动器 运行诊断（已脱敏）\n");
        b.append("版本      ").append(VERSION).append(" (versionCode 2)\n");
        b.append("包名      ").append(getPackageName()).append('\n');
        b.append("设备      ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
         .append(" · Android ").append(Build.VERSION.RELEASE).append('\n');
        b.append("ABI       ").append(Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "未知").append('\n');
        b.append("ChmlFrp   ").append(FrpService.isRunning() ? "运行中" : "未运行").append('\n');
        b.append("Cpolar    ").append(CpolarService.isRunning() ? "运行中" : "未运行").append('\n');
        String lib = getApplicationInfo().nativeLibraryDir;
        b.append("frpc      ").append(soInfo(new File(lib, "libfrpc.so"))).append('\n');
        b.append("cpolar    ").append(soInfo(new File(lib, "libcpolar.so"))).append('\n');
        b.append("通知权限  ").append(notifyOk() ? "已授予" : "未授予").append('\n');
        b.append("电池优化  ").append(batteryOk() ? "已加白名单" : "未加白名单").append('\n');
        b.append("3D 特效   ").append(sp.getBoolean("fx3d", true) ? "开启" : "关闭").append('\n');
        b.append("崩溃记录  ").append(CrashLog.hasCrash(this)
                ? "有（同类合并 " + CrashLog.repeats(this) + " 次）" : "无").append('\n');
        KernelCompat.Result kr = KernelCompat.run(this);
        b.append("内核 Chm  ").append(kr.chm.detail).append('\n');
        b.append("内核 Cpo  ").append(kr.cpo.detail).append('\n');
        b.append("32 位兼容 ").append(kr.abi32).append('\n');
        b.append("\n不含：令牌 / authtoken / 公网域名 / 日志正文 / 账号 / 设备标识。");
        return b.toString();
    }

    private boolean notifyOk() {
        return Build.VERSION.SDK_INT < 33 || checkSelfPermission(
                "android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
    }
    private boolean batteryOk() {
        if (Build.VERSION.SDK_INT < 23) return true;
        try {
            android.os.PowerManager pm = (android.os.PowerManager)
                    getSystemService(Context.POWER_SERVICE);
            return pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) { return false; }
    }

    // ============================================================ 自绘 UI 工具

    private interface SheetItems {
        String[] items();
        void onClick(int i);
    }

    private void sheet(String title, String sub, final SheetItems it) {
        Sheet s = sheet(title, sub);
        for (int i = 0; i < it.items().length; i++) {
            final int idx = i;
            s.box.addView(btn(it.items()[i], 1, new View.OnClickListener() {
                @Override public void onClick(View v) { it.onClick(idx); }
            }));
        }
        s.addButton("关闭", 2, null);
        s.show();
    }

    /**
     * 【新手导读 ⑥】深色玻璃风底部面板，替代系统白底 AlertDialog。
     *
     * 这是全 App 最常用的一个容器：任何页面想弹个窗，只要
     * {@code Sheet s = sheet("标题","副标题")} → 往 s.box 塞内容 →
     * s.addButton(...) → s.show()，不用自己碰 Dialog。
     *
     * v4.0.7 UI 修复（对照用户截图）：
     *  ① 原来整个弹窗套在一层 ScrollView 里，内容一长，系统把外层滚动一点，
     *     内部列表顶部就被切掉半行（截图里「ChmlFrp v2.0」上面那半截字）。
     *     现在**标题和按钮固定不动**，只有中间内容区能滚，且一律从顶部开始。
     *  ② 原来 3 个按钮无条件三等分，长标签被挤成两行断句
     *     （截图里「进 ChmlFrp 控制 / 台」）。
     *     现在 show() 时按屏幕宽度贪心分组，装不下就自动换行，文字保持单行。
     *  ③ 内容区最大高度按屏幕高度动态算（{@link #sheetBodyHeight()}），
     *     不再写死 dp(320)，小屏不会顶出屏幕。
     */
    private final class Sheet {
        Dialog d;
        LinearLayout box, buttons;
        TextView stepBadge;   // v4.0.10：多步流程显示「2/5」

        /** 待排布的按钮：平行数组存 View 和标签，避免再建一个小类。 */
        private final java.util.ArrayList<View> pending = new java.util.ArrayList<View>();
        private final java.util.ArrayList<String> labels = new java.util.ArrayList<String>();
        private final java.util.ArrayList<Boolean> wide = new java.util.ArrayList<Boolean>();

        Sheet(String title, String sub) {
            d = new Dialog(UnifiedActivity.this);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            LinearLayout outer = new LinearLayout(UnifiedActivity.this);
            outer.setOrientation(LinearLayout.VERTICAL);
            // v4.0.9：渐变底 + 更柔的圆角，告别一块死板的深蓝方块
            GradientDrawable g = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xFF1B2E47, 0xFF101C2E});
            g.setCornerRadius(dp(22));
            g.setStroke(dp(1), (ACCENT & 0x00FFFFFF) | 0x66000000);
            g.setColor(Design.SHEET_BG);
            outer.setBackground(g);
            outer.setPadding(dp(18), dp(18), dp(18), dp(16));

            // 标题行：强调色小圆点 + 标题，比原来光秃秃一行更精致
            LinearLayout head = new LinearLayout(UnifiedActivity.this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            View dotV = dot(ACCENT, dp(9));
            // v4.0.9：小圆点换成渐变竖条，标题层级更清楚
            GradientDrawable bar = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{ACCENT, (ACCENT & 0x00FFFFFF) | 0x40000000});
            bar.setCornerRadius(dp(3));
            View barV = new View(UnifiedActivity.this);
            barV.setBackground(bar);
            head.addView(barV, new LinearLayout.LayoutParams(dp(4), dp(21)));
            TextView t = text(title, 18, Color.WHITE, true);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(WRAP, WRAP);
            tlp.leftMargin = dp(9);
            head.addView(t, tlp);
            View spacer = new View(UnifiedActivity.this);
            head.addView(spacer, new LinearLayout.LayoutParams(0, 0, 1));
            stepBadge = text("", 10, 0xFF9EC4E4, true);
            GradientDrawable sb2 = new GradientDrawable();
            sb2.setColor(Design.CARD2); sb2.setCornerRadius(dp(9));
            stepBadge.setBackground(sb2);
            stepBadge.setPadding(dp(7), dp(3), dp(7), dp(3));
            head.addView(stepBadge, new LinearLayout.LayoutParams(WRAP, WRAP));
            outer.addView(head);
            if (sub != null && sub.length() > 0) {
                // v4.0.8 UI-②：副标题改圆角徽章，不再是一行灰字
                TextView st = text(sub, 11, Design.MUTED, false);
                GradientDrawable sb = new GradientDrawable();
                sb.setColor(Design.CARD2); sb.setCornerRadius(dp(10));
                sb.setStroke(dp(1), Design.LINE);
                st.setBackground(sb);
                st.setPadding(dp(9), dp(4), dp(9), dp(4));
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(WRAP, WRAP);
                slp.topMargin = dp(6);
                outer.addView(st, slp);
            }

            View line = new View(UnifiedActivity.this);
            line.setBackgroundColor(Design.LINE);
            outer.addView(line, new LinearLayout.LayoutParams(MATCH, dp(1)));
            LinearLayout.LayoutParams llp = (LinearLayout.LayoutParams) line.getLayoutParams();
            llp.topMargin = dp(12); llp.bottomMargin = dp(10); line.setLayoutParams(llp);

            box = new LinearLayout(UnifiedActivity.this);
            box.setOrientation(LinearLayout.VERTICAL);
            // 关键：只让内容区滚动，并且限制最大高度，标题与按钮永远可见
            MaxScroll ms = new MaxScroll(UnifiedActivity.this, sheetBodyHeight());
            ms.addView(box, new FrameLayout.LayoutParams(MATCH, WRAP));
            outer.addView(ms, new LinearLayout.LayoutParams(MATCH, WRAP));

            // v4.0.9：内容区与按钮栏之间加一条细分隔线，长弹窗也能看出边界
            View sep = new View(UnifiedActivity.this);
            sep.setBackgroundColor(Design.LINE);
            outer.addView(sep, new LinearLayout.LayoutParams(MATCH, dp(1)));
            LinearLayout.LayoutParams sepLp = (LinearLayout.LayoutParams) sep.getLayoutParams();
            sepLp.topMargin = dp(10); sepLp.bottomMargin = dp(2); sep.setLayoutParams(sepLp);

            buttons = new LinearLayout(UnifiedActivity.this);
            buttons.setOrientation(LinearLayout.VERTICAL);   // 每行一个横向 LinearLayout
            outer.addView(buttons, lp(0, 8));

            // 不再套外层 ScrollView —— 这是「顶部被切半行」的根因
            d.setContentView(outer);
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setLayout(MATCH, WRAP);
                w.setDimAmount(0.72f);
            }
            d.setCancelable(true);
        }

        void addButton(String label, int style, View.OnClickListener l) {
            add(label, style, l, false, false);
        }

        /** v4.1.0：点了不关弹窗（脚本运行 / 复制输出 / 刷新 用）。 */
        void addStickyButton(String label, int style, View.OnClickListener l) {
            add(label, style, l, false, true);
        }

        /** 整行一个按钮：标签特别长时用，永远独占一行。 */
        void addWideButton(String label, int style, View.OnClickListener l) {
            add(label, style, l, true, false);
        }

        private void add(String label, int style, View.OnClickListener l,
                         boolean isWide, boolean keepOpen) {
            final View.OnClickListener real = l != null ? l : new View.OnClickListener() {
                @Override public void onClick(View v) { }
            };
            View b = btn(label, style, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    real.onClick(v);
                    // v4.1.0 之前这里无条件 dismiss()，导致「运行」一点弹窗就没了，
                    // 输出还没回来就被关掉 —— 用户看到的就是「脚本运行器没效果」。
                    if (!keepOpen) d.dismiss();
                }
            });
            if (b instanceof android.widget.Button) {
                android.widget.Button bb = (android.widget.Button) b;
                if (style == 0) bb.setTypeface(null, android.graphics.Typeface.BOLD); // 主按钮分级
                bb.setSingleLine(true);                 // 不再出现两行断句
                bb.setEllipsize(android.text.TextUtils.TruncateAt.END);
                bb.setTextSize(UiPrefs.sp(label.length() > 10 ? 10.5f : 12f));
                bb.setMaxLines(1);
            }
            pending.add(b); labels.add(label); wide.add(isWide);
        }

        /** show() 时按屏宽贪心分组：一行放不下就自动换到下一行。 */
        private void reflow() {
            buttons.removeAllViews();
            int avail = getResources().getDisplayMetrics().widthPixels - dp(52);
            java.util.ArrayList<View> row = new java.util.ArrayList<View>();
            int used = 0;
            for (int i = 0; i < pending.size(); i++) {
                View v = pending.get(i);
                if (wide.get(i)) {
                    if (!row.isEmpty()) { flushRow(row); row = new java.util.ArrayList<View>(); used = 0; }
                    LinearLayout ln = new LinearLayout(UnifiedActivity.this);
                    ln.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, dp(46));
                    p.topMargin = dp(3); p.bottomMargin = dp(3);
                    v.setLayoutParams(p);
                    ln.addView(v);
                    buttons.addView(ln, new LinearLayout.LayoutParams(MATCH, WRAP));
                    continue;
                }
                // 估算最小宽度：中文按 11dp/字，英文数字按 6dp/字，再加左右内边距
                int w = dp(28);
                String s = labels.get(i);
                for (int k = 0; k < s.length(); k++)
                    w += dp(s.charAt(k) > 127 ? 11f : 6.5f);
                if (w < dp(88)) w = dp(88);
                if (w > dp(230)) w = dp(230);
                if (!row.isEmpty() && used + w > avail) { flushRow(row); row = new java.util.ArrayList<View>(); used = 0; }
                row.add(v); used += w;
            }
            if (!row.isEmpty()) flushRow(row);
        }

        private void flushRow(java.util.ArrayList<View> row) {
            LinearLayout ln = new LinearLayout(UnifiedActivity.this);
            ln.setOrientation(LinearLayout.HORIZONTAL);
            for (View v : row) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(46), 1);
                p.leftMargin = dp(3); p.rightMargin = dp(3);
                v.setLayoutParams(p);
                ln.addView(v);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
            lp.topMargin = dp(3); lp.bottomMargin = dp(3);
            buttons.addView(ln, lp);
        }

        /** v4.0.10：多步流程在标题右侧显示「当前/总数」。 */
        void step(int cur, int total) {
            if (stepBadge != null) stepBadge.setText(cur + "/" + total);
        }
        void dismiss() { try { d.dismiss(); } catch (Throwable ignored) {} }
        Dialog show() { reflow(); d.show(); return d; }
    }

    /**
     * 内容区最大高度 = 屏幕高的 58%，再夹在 dp(180) ~ dp(430) 之间。
     * 以前各处写死 dp(320)，小屏弹窗会顶出屏幕、大屏又留一大片空白。
     */
    private int sheetBodyHeight() {
        // v4.0.9：给标题/副标题/按钮栏多留一点余量，内容区按屏高自适应
        int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.54f);
        int lo = dp(180), hi = dp(440);
        return h < lo ? lo : (h > hi ? hi : h);
    }

    /** 有最大高度的 ScrollView：超过就自己滚，不超过就贴合内容。 */
    private final class MaxScroll extends ScrollView {
        private final int max;
        MaxScroll(android.content.Context c, int max) { super(c); this.max = max; setFillViewport(false); }
        @Override protected void onMeasure(int w, int h) {
            // v4.0.9 关键修复：父容器是 WRAP 时传进来的 heightSpec 是 UNSPECIFIED，
            // ScrollView 会把内容全部撑开 → 整个 Dialog 超高 → 底部内容被系统裁掉
            // （截图 66 里「约束：不提权…」只剩半行，就是这个原因）。
            // 改成显式 AT_MOST max，超过就由 ScrollView 自己滚，短内容仍贴合。
            super.onMeasure(w, android.view.View.MeasureSpec.makeMeasureSpec(
                    max, android.view.View.MeasureSpec.AT_MOST));
        }
    }

    private Sheet sheet(String t, String s) { return new Sheet(t, s); }

    private int dp(float v) {
        // v4.0.10：紧凑模式整体收紧间距；字号另由 UiPrefs.sp() 处理
        return (int) (v * UiPrefs.density() * getResources().getDisplayMetrics().density + 0.5f);
    }
    private LinearLayout.LayoutParams lp(int top, int extra) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = dp(top) + dp(extra);
        return p;
    }
    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(UiPrefs.sp(size)); t.setTextColor(color);
        t.setTypeface(null, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }
    private TextView mono(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(UiPrefs.sp(size)); t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE);
        t.setLineSpacing(dp(3), 1f);
        t.setTextIsSelectable(true);
        return t;
    }
    /**
     * v4.0.10 UI-②：分区标题重做。
     * 原来只有一个「▎」字符 + 一行蓝字，分组之间没有边界。
     * 现在是「渐变色竖条 + 标题 + 一条细分隔线」，长列表滚到哪都能看出分组。
     * 返回 View 即可，所有调用点都是 addView(section(...), lp(...))。
     */
    private View section(String s) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{ACCENT, Design.shade(ACCENT, 0.35f)});
        bg.setCornerRadius(dp(3));
        View bar = new View(this);
        bar.setBackground(bg);
        row.addView(bar, new LinearLayout.LayoutParams(dp(4), dp(17)));
        TextView t = text(s, 14, Design.TEXT, true);
        t.setLetterSpacing(0.03f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(WRAP, WRAP);
        tlp.leftMargin = dp(9);
        row.addView(t, tlp);
        box.addView(row);
        View line = new View(this);
        line.setBackgroundColor(Design.LINE);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(MATCH, dp(1));
        llp.topMargin = dp(7);
        box.addView(line, llp);
        return box;
    }

    private TextView chip(String s, int fill, int fg) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(20));
        TextView t = text(s, 10, fg, true);
        t.setBackground(g); t.setPadding(dp(9), dp(4), dp(9), dp(4));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, WRAP);
        p.rightMargin = dp(6); t.setLayoutParams(p);
        return t;
    }
    private View dot(int color, int size) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(size / 2f);
        v.setBackground(g);
        return v;
    }
    private void pulse(View v) {
        if (!UiPrefs.motion()) return;   // v4.0.10：减少动效开关
        try {
            ObjectAnimator a = ObjectAnimator.ofFloat(v, "alpha", 1f, 0.35f, 1f);
            a.setDuration(2200); a.setRepeatCount(ObjectAnimator.INFINITE); a.start();
        } catch (Throwable ignored) {}
    }
    private static int shade(int c) {
        int r = (int) (((c >> 16) & 255) * 0.76f);
        int g = (int) (((c >> 8) & 255) * 0.76f);
        int b = (int) ((c & 255) * 0.76f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void applyAccent() {
        try {
            ACCENT = ACCENTS[Math.max(0, Math.min(ACCENTS.length - 1,
                    sp.getInt("accentIdx", 0)))];
        } catch (Throwable ignored) { ACCENT = ACCENTS[0]; }
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Design.CARD); g.setCornerRadius(dp(20));
        g.setStroke(dp(1), Design.LINE);
        c.setBackground(g); c.setPadding(dp(16), dp(15), dp(16), dp(15));
        return c;
    }
    private TextView tip(String s, int kind) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(kind == 0 ? Design.CARD2 : Design.CARD);
        g.setCornerRadius(dp(14));
        g.setStroke(dp(1), Design.LINE);
        TextView t = text(s, 11, Design.MUTED, false);
        t.setBackground(g); t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setLineSpacing(dp(3), 1f);
        return t;
    }
    private LinearLayout kv(String k, String v) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView a = text(k, 11, 0xFF7E94AC, false);
        row.addView(a, new LinearLayout.LayoutParams(dp(94), WRAP));
        TextView b = text(v, 11, 0xFFD3E3F2, false);
        row.addView(b, new LinearLayout.LayoutParams(0, WRAP, 1));
        row.setPadding(0, dp(3), 0, dp(3));
        return row;
    }
    /** v4.0.9：首屏「常用」大卡片 —— 图标 + 标题 + 一行人话说明。 */
    private View bigCard(String icon, String title, String sub, View.OnClickListener l) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF162940); g.setCornerRadius(dp(16));
        g.setStroke(dp(1), (ACCENT & 0x00FFFFFF) | 0x40000000);
        c.setBackground(g);
        c.setPadding(dp(13), dp(14), dp(13), dp(14));
        TextView ic = text(icon, 24, Color.WHITE, false);
        c.addView(ic);
        c.addView(text(title, 14, Color.WHITE, true), lp(0, 5));
        c.addView(text(sub, 11, 0xFF8FA9C4, false), lp(0, 3));
        c.setOnClickListener(l);
        c.setClickable(true); c.setFocusable(true);
        StateListDrawable sd = new StateListDrawable();
        GradientDrawable pr = new GradientDrawable();
        pr.setColor(0xFF1F3A5C); pr.setCornerRadius(dp(16));
        pr.setStroke(dp(1), ACCENT);
        sd.addState(new int[]{android.R.attr.state_pressed}, pr);
        sd.addState(new int[]{}, g);
        c.setBackground(sd);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, dp(104));
        p.leftMargin = dp(3); p.rightMargin = dp(3);
        c.setLayoutParams(p);
        return c;
    }

    /**
     * v4.0.8 UI-①：强调色渐变卡片。和纯色 card() 形成层级，
     * 用于「创意功能」这类需要被第一眼看到的分组。
     */
    private LinearLayout gradientCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Design.CARD2, Design.CARD});
        g.setCornerRadius(dp(20));
        g.setStroke(dp(1), Design.LINE);
        c.setBackground(g);
        c.setPadding(dp(16), dp(15), dp(16), dp(15));
        return c;
    }

    private View btn(String s, int style, View.OnClickListener l) {
        // v4.0.9：主按钮渐变 + 次按钮细描边，三档层级更清楚，不再是三个色块硬堆
        GradientDrawable n = new GradientDrawable();
        GradientDrawable p = new GradientDrawable();
        n.setCornerRadius(dp(14)); p.setCornerRadius(dp(14));
        if (style == 0) {
            n.setColors(new int[]{ACCENT, Design.shade(ACCENT, 0.72f)});
            n.setOrientation(GradientDrawable.Orientation.TL_BR);
            p.setColor(Design.shade(ACCENT, 0.55f));
        } else if (style == 2) {
            n.setColor(Design.CARD2); n.setStroke(dp(1), Design.ERR);
            p.setColor(0xFF3A2030);
        } else {
            n.setColor(Design.CARD2); n.setStroke(dp(1), Design.LINE);
            p.setColor(0xFF223349);
        }
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed}, p);
        sd.addState(new int[]{}, n);
        android.widget.Button b = new android.widget.Button(this);
        b.setText(s);
        // v4.3.2：长文案不再断成两行被裁掉 —— 单行 + 末尾省略，
        // 超过 10 个字自动降一档字号，44dp 固定高度也不会切掉下半行。
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setTextSize(UiPrefs.sp(s.length() > 10 ? 11.5f : 13f));
        b.setTextColor(style == 0 ? 0xFF06231D : (style == 2 ? Design.ERR : Design.TEXT));
        b.setAllCaps(false); b.setBackground(sd);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setMinWidth(0); b.setMinimumWidth(0);
        // v4.0.2：300ms 防连点，避免重复拉起服务 / 重复下载
        b.setOnClickListener(new View.OnClickListener() {
            private long last = 0L;
            @Override public void onClick(View v) {
                long now = android.os.SystemClock.elapsedRealtime();
                if (now - last < 300L) return;
                last = now;
                if (l != null) try { l.onClick(v); }
                    catch (Throwable t) { CrashLog.record(UnifiedActivity.this, "onClick", t); }
            }
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(MATCH, dp(44));
        lp2.topMargin = dp(6);
        b.setLayoutParams(lp2);
        return b;
    }
    private void open(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Throwable t) { toast("无法打开链接"); }
    }
    private void copy(String label, String s) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText(label, s));
            toast("已复制（已脱敏）");
        } catch (Throwable t) { toast("复制失败"); }
    }
    /** v4.0.4：任何线程都能安全调用（Toast 必须主线程）。 */
    private void toast(final String s) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            h.post(new Runnable() {
                @Override public void run() { toast(s); }
            });
            return;
        }
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
    private String timeAgo(long t) {
        long d = (System.currentTimeMillis() - t) / 1000;
        if (d < 60) return "刚刚";
        if (d < 3600) return (d / 60) + " 分钟前";
        if (d < 86400) return (d / 3600) + " 小时前";
        return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(t));
    }
}
