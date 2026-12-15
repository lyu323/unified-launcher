package net.lyu323.unified;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.provider.Settings;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.PopupWindow;
import android.graphics.drawable.ColorDrawable;
import android.content.pm.PackageManager;
import android.content.ComponentName;
import android.os.PowerManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.provider.Settings;
import android.view.WindowManager;
import android.view.animation.Animation;
import android.view.animation.RotateAnimation;
import android.view.animation.LinearInterpolator;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import net.lyu323.unified.ui.Shell;

/** 外壳骨架/尺寸/颜色在 res/，页面与 Dock 由 Java 按运行时主题动态构建。 */
public class UnifiedActivity extends Activity {

    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP  = LinearLayout.LayoutParams.WRAP_CONTENT;
    // v5.6.0：这几项不再 final —— 主题切换后由 applyTheme() 重新赋值，
    // javac 不会再把它们内联进各控件的调用点，重建界面就能换整张皮。
    private static int BG     = 0xFFFDF3F5;
    private static int CARD   = 0xFFFFFFFF;
    private static int TEXT   = 0xFF2E2429;
    private static int MUTED  = 0xFF8E7D84;
    private static int LINE   = 0xFFF0E1E6;
    private static int ACCENT = 0xFFB8657C;
    private static int PINK   = 0xFFF7DCE4;
    private static int PINKBG = 0xFFFCEBF0;
    private static int DARK   = 0xFF3A3035;
    private static int DOCK_BG = 0xFFFFFFFF;
    private static int FADE_RGB = 0xFDF3F5;
    private static int SEL_CHIP = 0xFFF8DCE5;
    private static int LOG_BAR_BG = 0xEEFFFFFF;
    private static int FAB_BG = 0xF4FFFFFF;
    // v5.7.0：派生色，所有「浅粉底 / 深玫红」硬编码统一走这里，切主题不再串色
    private static int SOFT, TINT, ACCENT_DEEP, NAV_TEXT, OK_GREEN, WARN_RED;
    // v5.8.0：状态色 / 引擎色 / 面板色由主题色距避让派生，绿色主题下不再糊成一片
    private static int STATE_OK, STATE_ERR, STATE_INFO, STATE_WARN;
    private static int ENGINE_CHM, ENGINE_MEF, ENGINE_SAK, PANEL_ACCENT;
    private static int CORNER_DP, CORNER_DOCK_DP;
    private static final String[] TABS = {"\u96a7\u9053", "\u8282\u70b9", "\u65e5\u5fd7", "\u529f\u80fd", "\u6211\u7684", "\u8bbe\u7f6e"};
    private static final String[] ENGINE_TAG = {"CHM", "MEF"};

    private SharedPreferences sp;
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean alive = true;
    private final java.util.ArrayList<Runnable> recheckRuns = new java.util.ArrayList<Runnable>();

    private FrameLayout rootView, pageHost;
    private View refreshFabV, refreshIconV, refreshSpinV, dockV;
    private AlertDialog loginDlg = null;
    private boolean refreshing = false;
    private final View[] pages = new View[6];
    private final View[] tabs = new View[6];
    private final boolean[] pageBuilt = new boolean[6];
    private int sel = 0;

    // v5.9.0 Lattice：渲染架构层状态
    private int themeStamp = 0;          // 外观变更代际，纳入数据签名
    private long tunnelSig = 0, nodeSig = 0;
    private int nodeEpoch = 0;           // 分批注水代际，旧批次自动作废
    private boolean uiVisible = true;    // 后台降频
    private float density = 0f;          // dp() 缓存，避免每次取 DisplayMetrics
    private static GradientDrawable tabBgOn, tabBgOff;
    private static final int NODE_BATCH = 10;

    private LinearLayout tunnelListV, nodeListV, userBoxV, eventListV;
    private LinearLayout nodeStatsV, nodeFlowV;
    private EditText nodeSearchV;
    private View onlineBoxV, overloadBoxV;
    private TextView briefV, detailV;
    private String nodeQuery = "";
    private boolean nodeOnlyOnline = false, nodeNotOverload = false, nodeDetailed = false;
    /** 节点来源筛选：0 全部 / 1 CHM / 2 MEF。 */
    private int nodeSrcFilter = 0;
    private TextView nsegAllV, nsegChmV, nsegMefV, nsegSakV;
    private long lastNodeInfo = 0;
    private View logBarV;
    private LinearLayout trendBoxV, securityBoxV;
    private int trendDays = 14;
    private final java.util.LinkedHashMap<String, long[]> dailyFlow = new java.util.LinkedHashMap<String, long[]>();
    /** ME Frp 官方 /auth/user/trafficStats 的每日流量，与 CHM 分色展示。 */
    private final java.util.LinkedHashMap<String, long[]> mefDailyFlow = new java.util.LinkedHashMap<String, long[]>();
    private final java.util.LinkedHashMap<String, long[]> sakDailyFlow = new java.util.LinkedHashMap<String, long[]>();
    private TextView setWifiV, setBatteryV;
    private LinearLayout setBoxV;
    private boolean autoBootDone = false;
    // 第十四步：功能页 / 内置网站 / 绑定隧道
    private LinearLayout toolsBoxV;
    private int toolsTab = 0;
    /** v5.2.0 宝塔式运维面板：当前子页与终端输出。 */
    private int btTab = 0;
    private String btTermOut = "";
    private static int BT_GREEN = 0xFF20A53A;
    private static final int BT_DARK = 0xFF293846;
    private LinearLayout toolsRootV;
    private TextView webStateV, webHitV, bindInfoV, webSourceV;
    private EditText webPortV, webTitleV;
    private int webPort = 8080;
    private String webTitle = "";
    private org.json.JSONObject webBound = null;
    private static final int REQ_WEB_HTML = 1001;
    private static final int REQ_WEB_FILES = 1002;
    private AlertDialog bindPopup;
    private android.app.Dialog btDialog;
    private String officialSyncAt = "";
    private Toast lastToast;
    private String lastToastText = "";
    private long lastToastAt = 0;
    private boolean chmWarned = false;
    private long lastOfficialPull = 0;
    /** v6.6.3：链路状态跃迁检测，掉线前后过程逐条入日志。 */
    private String lastLinkState = "";
    private TextView accV, cfgV, stateV, nodeCountV, darkToastV;
    private EditText searchV;
    private String filter = "";

    /** 统一的数据模型：所有页面只渲染这里有的真实字段，取不到就不画。 */
    private final java.util.List<Card> cards = new java.util.ArrayList<Card>();
    private final java.util.List<NodeCard> nodes = new java.util.ArrayList<NodeCard>();
    private final java.util.LinkedHashMap<String, String> userFields = new java.util.LinkedHashMap<String, String>();
    private String userTitle = "", userMail = "";
    private long lastPull = 0;
    private long lastMefPull = 0;
    /** 浏览器授权等待中：从官网复制访问密钥回到 App 时自动完成登录。 */
    private boolean mefAuthPending = false;
    /** v5.4.0：官网安全验证完成后，复制 usertoken 回 App 自动识别 CHM 登录。 */
    private boolean chmAuthPending = false;
    private long chmAuthPendingAt = 0L;
    private long mefAuthPendingAt = 0;
    private boolean mefWarned = false;
    private final java.util.LinkedHashMap<String, String> mefUserFields = new java.util.LinkedHashMap<String, String>();
    private String mefUserTitle = "", mefUserMail = "";

    public static final class Card {
        public String src = "CHM";       // CHM
        public String id = "", name = "", type = "", official = "", local = "";
        public String node = "", domain = "", conn = "", extra = "";
        public boolean running = false;
        public String flag = "";      // 官方 isBanned / isDisabled 的真实状态
        public org.json.JSONObject raw = null;   // 官方 /tunnel 单条原始响应
        public String title() { return (id.length() > 0 ? "#" + id + "  " : "") + (name.length() > 0 ? name : "\u672a\u547d\u540d"); }
        /** Lattice 签名：包含所有会影响卡片外观的字段，避免短路挡住真实更新。 */
        public String sig() {
            return src + "|" + id + "|" + name + "|" + type + "|" + official + "|" + local
                    + "|" + node + "|" + domain + "|" + conn + "|" + extra + "|" + running
                    + "|" + flag + "|" + (raw == null ? "" : raw.toString());
        }
    }
    public static final class NodeCard {
        public String src = "CHM", id = "", name = "", state = "";
        public String area = "", group = "", notes = "", china = "", web = "", udp = "", fangyu = "";
        public String proto = "", load = "", cpu = "", bw = "", cores = "", ver = "", ip = "";
        public String uptime = "", trafficOut = "", tunnel = "", conn = "", traffic = "";
        public String load1 = "", load5 = "", load15 = "", bwPct = "", cpuPct = "";
        public String memPct = "", ioPct = "", connRate = "", ctrlTime = "";
        public String tunnelCount = "", connCount = "", trafficIn = "", todayIn = "", todayOut = "";
        public String nodeIn = "", nodeOut = "", collectState = "";
        /** Lattice 签名：简略/详细模式下的全部展示字段都进签名。 */
        public String sig() {
            return src + "|" + id + "|" + name + "|" + state + "|" + area + "|" + group
                    + "|" + notes + "|" + china + "|" + web + "|" + udp + "|" + fangyu
                    + "|" + proto + "|" + load + "|" + cpu + "|" + bw + "|" + cores
                    + "|" + ver + "|" + ip + "|" + uptime + "|" + trafficOut + "|" + tunnel
                    + "|" + conn + "|" + traffic + "|" + load1 + "|" + load5 + "|" + load15
                    + "|" + bwPct + "|" + cpuPct + "|" + memPct + "|" + ioPct
                    + "|" + connRate + "|" + ctrlTime + "|" + tunnelCount + "|" + connCount
                    + "|" + trafficIn + "|" + todayIn + "|" + todayOut + "|" + nodeIn
                    + "|" + nodeOut + "|" + collectState;
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            sp = getSharedPreferences("unified", MODE_PRIVATE);
            try { logEx("核心", "I", RustCore.boot() + " · " + RustCore.selftest()); } catch (Throwable ignored) {}
            applyTheme();
            // v5.6.0：云端社区 API 整体下线，禁止任何后台同步
            try { net.lyu323.unified.CommunityApi.setEnabled(this, false); } catch (Throwable ignored) {}
            restoreCredentials();
            coldStartLoginGuard();
            build();
            handleOAuth(getIntent());
            refreshInfo();
            ensureLogin();
            afterLogin();
            applyHideRecentsSetting();
            h.post(tick);
            h.postDelayed(autoStartOnce, 1600);
            h.postDelayed(autoBootOnce, 2400);
            try { applyWake(sp.getBoolean("setWake", false)); } catch (Throwable ignored) {}
        } catch (Throwable t) {
            TextView e = new TextView(this);
            e.setText("\u521d\u59cb\u5316\u5931\u8d25\uff1a" + t);
            e.setTextColor(TEXT); e.setPadding(dp(20), dp(20), dp(20), dp(20));
            setContentView(e);
        }
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i); setIntent(i);
        try { handleOAuth(i); refreshInfo(); afterLogin(); } catch (Throwable ignored) {}
        try { mefAuthRefresh(); } catch (Throwable ignored) {}
    }
    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_WEB_HTML && res == RESULT_OK && data != null && data.getData() != null)
            importWebHtml(data.getData());
        if (req == REQ_WEB_FILES && res == RESULT_OK && data != null)
            importWebFiles(data);
        try { net.lyu323.unified.qq.QQSdkLogin.onActivityResult(req, res, data); }
        catch (Throwable ignored) {}
    }
    @Override protected void onResume() {
        super.onResume();
        uiVisible = true;
        try { restoreCredentials(); ensureLogin(); verifyChmLogin(false); } catch (Throwable ignored) {}
        try { refreshInfo(); } catch (Throwable ignored) {}
        try { mefAuthRefresh(); } catch (Throwable ignored) {}
        try { checkMefClipboard(false); } catch (Throwable ignored) {}
        try { checkChmClipboard(false); } catch (Throwable ignored) {}
        try { if (net.lyu323.unified.mef.MefStore.logged(this)) mefForceSync(false); } catch (Throwable ignored) {}
        try { applyHideRecentsSetting(); } catch (Throwable ignored) {}
        try { if (setBoxV != null && sel == 5) renderSettings(); } catch (Throwable ignored) {}
        try { if (toolsRootV != null && sel == 3) renderTools(); } catch (Throwable ignored) {}
    }
    @Override protected void onPause() {
        super.onPause();
        uiVisible = false;
    }
    @Override protected void onDestroy() {
        alive = false; h.removeCallbacksAndMessages(null);
        // 内置网站由前台服务持有，Activity 销毁不停止；只有用户点「停止」才停
        super.onDestroy();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!alive) return;
            try {
                boolean changed = syncLocalStates();
                if (changed && sel == 0) renderTunnelCards();
                if (stateV != null) {
                    String st = stateText();
                    if (!st.equals(stateV.getText().toString())) stateV.setText(st);
                }
                try { ensureLogin(); } catch (Throwable ignored) {}
                try { chmSessionGuard(false); } catch (Throwable ignored) {}
                // 第十七步：服务明确判失败后自动复位，卡片回到「启动」，不再一直挂「重连中」
                try {
                    boolean failed = net.lyu323.unified.chm.FrpService.isFailed();
                    if (failed && !chmWarned) {
                        chmWarned = true;
                        saveActiveNames(new java.util.LinkedHashSet<String>());
                        try { startService(new Intent(UnifiedActivity.this, net.lyu323.unified.chm.FrpService.class).setAction(net.lyu323.unified.chm.FrpService.ACTION_STOP)); } catch (Throwable ignored) {}
                        logEx("状态", "E", "启动失败，已复位本机启动状态 · " + shortErr(net.lyu323.unified.chm.FrpService.lastError()));
                        darkToast("启动失败：" + shortErr(net.lyu323.unified.chm.FrpService.lastError()));
                        if (sel == 0) renderTunnelCards();
                    } else if (!failed) chmWarned = false;
                } catch (Throwable ignored) {}
                // MEF 服务明确判失败后同样复位，卡片回到「启动」
                try {
                    boolean mf = net.lyu323.unified.mef.MefService.isFailed();
                    if (mf && !mefWarned) {
                        mefWarned = true;
                        net.lyu323.unified.mef.MefStore.saveActive(UnifiedActivity.this,
                                new java.util.LinkedHashSet<Integer>());
                        try { startService(new Intent(UnifiedActivity.this,
                                net.lyu323.unified.mef.MefService.class)
                                .setAction(net.lyu323.unified.mef.MefService.ACTION_STOP)); } catch (Throwable ignored) {}
                        logEx("状态", "E", "ME Frp 启动失败，已复位本机启动状态 · "
                                + shortErr(net.lyu323.unified.mef.MefService.lastError()));
                        darkToast("ME Frp 启动失败：" + shortErr(net.lyu323.unified.mef.MefService.lastError()));
                        if (sel == 0) renderTunnelCards();
                    } else if (!mf) mefWarned = false;
                } catch (Throwable ignored) {}
                // v6.5.3：SAK 内核状态变化后回写卡片，避免「内核运行中但卡片未启动」
                try { if (syncSakuraLocalStates()) renderTunnelCards(); } catch (Throwable ignored) {}
                // 第十六步：本机跑着时每 12 秒回查官方在线状态，不再拿缓存当「在线」
                long now = System.currentTimeMillis();
                // 先判 12 秒窗口，再判是否有运行中卡片：原来每 2 秒全量遍历一次
                if (sp.getBoolean("setAutoSyncOfficial", true)
                        && now - lastOfficialPull > 12000 && hasRunningCard()) {
                    lastOfficialPull = now;
                    try { pullTunnels(); pullMefTunnels(); } catch (Throwable ignored) {}
                }
                // v6.6.3：每次链路状态跃迁都写一条带原因与探活原值的日志，掉线过程可回溯
                try {
                    String[] t = LinkTruth.readAny(UnifiedActivity.this, "chmlfrp");
                    String cur = t != null && t.length > 0 ? t[0] : "";
                    if (!cur.equals(lastLinkState)) {
                        String prev = lastLinkState;
                        lastLinkState = cur;
                        if (prev.length() > 0)
                            logDiag(LinkTruth.isWarning(UnifiedActivity.this, "chmlfrp") ? "W" : "I", "状态",
                                "链路状态变化 · " + prev + " → " + cur,
                                "本机 " + nz(probeLocal(), "—") + " · 公网 " + nz(probePublic(), "—")
                                    + " · 原始探活 " + nz(probeMsg(), "—"),
                                "结合上方内核原文与官方在线状态判断；节点拒绝时先停用本条隧道再启动");
                    }
                } catch (Throwable ignored) {}
            } catch (Throwable ignored) {}
            h.postDelayed(this, uiVisible ? 2000 : 8000);
        }
    };

    /** 读当前主题色板，刷新全 App 静态色值；切主题后 build() 重建界面即可。 */
    private void applyTheme() {
        net.lyu323.unified.Theme.Palette p = net.lyu323.unified.Theme.of(this);
        BG = p.bg; CARD = p.card; TEXT = p.text; MUTED = p.muted; LINE = p.line;
        ACCENT = p.accent; PINK = p.pink; PINKBG = p.pinkBg; DARK = p.dark;
        DOCK_BG = p.dock; FADE_RGB = p.fade; SEL_CHIP = p.chip;
        SOFT = p.soft; TINT = p.tint; ACCENT_DEEP = p.accentDeep;
        NAV_TEXT = p.navIdle;
        OK_GREEN = p.ok;
        WARN_RED = p.err;
        STATE_OK = p.ok; STATE_ERR = p.err; STATE_INFO = p.info; STATE_WARN = p.warn;
        ENGINE_CHM = p.chm; ENGINE_MEF = p.mef; ENGINE_SAK = 0xFF8B5CF6;
        PANEL_ACCENT = p.panel; BT_GREEN = p.panel;
        CORNER_DP = net.lyu323.unified.Theme.cornerDp(this);
        CORNER_DOCK_DP = net.lyu323.unified.Theme.cornerDockDp(this);
        boolean darkSkin = p.darkSkin;
        // 工具条不再用半透明白：图四里字被护底糊掉的元凶，改成不透明卡片色
        LOG_BAR_BG = CARD;
        FAB_BG = net.lyu323.unified.Theme.alpha(darkSkin ? p.dock : 0xFFFFFF, 0xF4);
        // 雾面白底上浅灰字会糊掉，玻璃材质统一压到深色文字
        if (!darkSkin && net.lyu323.unified.Theme.navMaterial(this) != 0) NAV_TEXT = TEXT;
    }

    /** 外观变更的唯一入口：递增代际 → 刷新色板 → 重建外壳（只建当前页）。 */
    private void applyAppearance() {
        themeStamp++;
        applyTheme();
        buildTabBackgrounds();
        try { build(); } catch (Throwable t) { toast("外观应用失败：" + t.getMessage()); }
    }

    /** 缓存底栏选中/未选中背景，切页时不再 new 6 个 GradientDrawable。 */
    private void buildTabBackgrounds() {
        tabBgOn = new GradientDrawable();
        tabBgOn.setColor(SEL_CHIP); tabBgOn.setCornerRadius(dp(20));
        tabBgOff = new GradientDrawable();
        tabBgOff.setColor(0x00000000); tabBgOff.setCornerRadius(dp(20));
    }

    /** 不重启 Activity、不动任何服务，只重建界面并留在当前页。 */
    private void switchTheme(int id) {
        net.lyu323.unified.Theme.setId(this, id);
        applyAppearance();
        logEx("主题", "I", "已切换主题 · " + net.lyu323.unified.Theme.name(this));
        toast("已切换 · " + net.lyu323.unified.Theme.name(this));
    }

    /**
     * 底栏 / 日志工具条共用材质：0 纯色 / 1 毛玻璃 / 2 液态玻璃。
     * v6.2.0：玻璃改为雾面白 + 边缘淡彩晕 + 胶囊圆角，对齐系统设置页观感。
     */
    private Drawable navBackground(boolean forBar) {
        int mat = net.lyu323.unified.Theme.navMaterial(this);
        int pct = net.lyu323.unified.Theme.effectiveAlpha(this);
        int a = (int) (255 * Math.max(pct, mat == 0 ? pct : net.lyu323.unified.Theme.glassAlpha(pct)) / 100f);
        if (mat == 0) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(net.lyu323.unified.Theme.alpha(DOCK_BG, a));
            g.setCornerRadius(dp(Math.max(12, CORNER_DOCK_DP - 4)));
            g.setStroke(1, net.lyu323.unified.Theme.alpha(LINE, Math.max(a, 150)));
            return g;
        }
        // 胶囊：半径取高度的一半（底栏 66dp、工具条约 44dp）
        return glassCapsule(forBar ? 22f : 33f, mat == 2, a);
    }

    /** 通透玻璃：只铺约定不透明度的雾层 + 细边 + 局部淡彩晕 + 顶部高光。radDp 传高度一半即胶囊。 */
    private Drawable glassCapsule(float radDp, boolean glow, int a) {
        return glassDrawable(this, radDp, glow, a);
    }

    private static int gdp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    // v6.5.0 玻璃架构：模态层用一次快照模糊，常驻层收敛到带 glass 标记的面板。
    private static View sRootForGlass;
    // v6.5.3：adjustResize 下 bottom-gravity 的 Dock 会被顶到键盘上沿压住搜索框
    private View fadeV;
    private boolean imeOn;
    private int logEpoch;
    private static Bitmap sBlurSnap;
    private static View sGlassScrim;

    /** 把主界面画到 1/4 小图再做盒模糊，弹窗期间只截一次、dismiss 即回收。 */
    private static Bitmap snapshotBlur() {
        View root = sRootForGlass;
        if (root == null || root.getWidth() <= 0 || root.getHeight() <= 0) return null;
        try {
            int w = Math.max(64, root.getWidth() / 4), h = Math.max(64, root.getHeight() / 4);
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(b);
            cv.scale((float) w / root.getWidth(), (float) h / root.getHeight());
            root.draw(cv);
            boxBlur(b, 3);
            desaturate(b, root.getContext());
            return b;
        } catch (Throwable t) { return null; }
    }

    /**
     * 可分离盒模糊：窗口大小固定 2r+1，均值 clamp 0..255。
     * v6.5.0 这里把除数写成 r+1，RGB 放大后溢出 255 串进相邻通道，
     * 三遍叠加再放大 4 倍就是一片彩虹噪点；v6.5.1 改为固定窗口 + 强制不透明。
     */
    private static void boxBlur(Bitmap b, int r) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h], tmp = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        final int win = 2 * r + 1;
        for (int pass = 0; pass < 3; pass++) {
            for (int y = 0; y < h; y++) {
                int sr = 0, sg = 0, sb = 0;
                for (int k = -r; k <= r; k++) {
                    int c = px[y * w + clamp(k, 0, w - 1)];
                    sr += (c >> 16) & 255; sg += (c >> 8) & 255; sb += c & 255;
                }
                for (int x = 0; x < w; x++) {
                    tmp[y * w + x] = 0xFF000000
                            | (clamp(sr / win) << 16) | (clamp(sg / win) << 8) | clamp(sb / win);
                    int out = px[y * w + clamp(x - r, 0, w - 1)];
                    int in = px[y * w + clamp(x + r + 1, 0, w - 1)];
                    sr += ((in >> 16) & 255) - ((out >> 16) & 255);
                    sg += ((in >> 8) & 255) - ((out >> 8) & 255);
                    sb += (in & 255) - (out & 255);
                }
            }
            for (int x = 0; x < w; x++) {
                int sr = 0, sg = 0, sb = 0;
                for (int k = -r; k <= r; k++) {
                    int c = tmp[clamp(k, 0, h - 1) * w + x];
                    sr += (c >> 16) & 255; sg += (c >> 8) & 255; sb += c & 255;
                }
                for (int y = 0; y < h; y++) {
                    px[y * w + x] = 0xFF000000
                            | (clamp(sr / win) << 16) | (clamp(sg / win) << 8) | clamp(sb / win);
                    int out = tmp[clamp(y - r, 0, h - 1) * w + x];
                    int in = tmp[clamp(y + r + 1, 0, h - 1) * w + x];
                    sr += ((in >> 16) & 255) - ((out >> 16) & 255);
                    sg += ((in >> 8) & 255) - ((out >> 8) & 255);
                    sb += (in & 255) - (out & 255);
                }
            }
        }
        b.setPixels(px, 0, w, 0, 0, w, h);
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
    private static int clamp(int v) { return clamp(v, 0, 255); }

    /** 再往中性灰靠一档：即使上游像素异常也不会出现彩色噪点，贴合灰玻璃观感。 */
    private static void desaturate(Bitmap b, Context ctx) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        boolean dark = net.lyu323.unified.Theme.of(ctx).darkSkin;
        int base = dark ? 0x1C222B : 0xE9ECF1;
        int br = (base >> 16) & 255, bg = (base >> 8) & 255, bb = base & 255;
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int r = (c >> 16) & 255, g = (c >> 8) & 255, bl = c & 255;
            int lum = (r * 299 + g * 587 + bl * 114) / 1000;
            px[i] = 0xFF000000
                    | (clamp((lum * 70 + br * 30) / 100) << 16)
                    | (clamp((lum * 70 + bg * 30) / 100) << 8)
                    | clamp((lum * 70 + bb * 30) / 100);
        }
        b.setPixels(px, 0, w, 0, 0, w, h);
    }

    /** 弹窗底层：模糊快照 + 同套灰玻璃；同时给主界面压一层低对比雾化遮罩。 */
    private static void attachGlassBackdrop(AlertDialog d) {
        Context c = d.getContext();
        if (net.lyu323.unified.Theme.navMaterial(c) == 0 || sRootForGlass == null) return;
        final android.view.Window w = d.getWindow();
        if (w != null) {
            Bitmap snap = snapshotBlur();
            sBlurSnap = snap;
            if (snap != null) {
                int ga = (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(c) / 100f);
                boolean glow = net.lyu323.unified.Theme.navMaterial(c) == 2;
                BitmapDrawable bd = new BitmapDrawable(c.getResources(), snap);
                bd.setFilterBitmap(true);
                LayerDrawable ld = new LayerDrawable(new Drawable[]{
                        bd,
                        glassDrawable(c, 20f, glow, ga)});
                w.setBackgroundDrawable(ld);
            }
            // 渐进增强：系统开了跨窗口模糊时叠一层真模糊，关掉就只靠快照
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    java.lang.reflect.Method m = android.view.Window.class
                            .getMethod("setBackgroundBlurRadius", int.class);
                    m.invoke(w, 24);
                } catch (Throwable ignored) {}
            }
            if (w.getDecorView() != null) {
                w.getDecorView().addOnAttachStateChangeListener(
                        new View.OnAttachStateChangeListener() {
                    @Override public void onViewAttachedToWindow(View v) {}
                    @Override public void onViewDetachedFromWindow(View v) { clearGlassScrim(); }
                });
            }
        }
        if (sGlassScrim == null) {
            sGlassScrim = new View(c);
            sGlassScrim.setBackgroundColor(0x1A1C222B);
        }
        try {
            android.view.ViewGroup vg = (android.view.ViewGroup) sRootForGlass;
            if (sGlassScrim.getParent() == null)
                vg.addView(sGlassScrim, new FrameLayout.LayoutParams(MATCH, MATCH));
        } catch (Throwable ignored) {}
    }

    private static void clearGlassScrim() {
        try {
            if (sGlassScrim != null && sGlassScrim.getParent() instanceof android.view.ViewGroup)
                ((android.view.ViewGroup) sGlassScrim.getParent()).removeView(sGlassScrim);
        } catch (Throwable ignored) {}
        sBlurSnap = null;
    }

    /** 静态版：弹窗、递归全局替换都能用，不依赖 Activity 实例。 */
    private static Drawable glassDrawable(Context c, float radDp, boolean glow, int a) {
        return glassDrawable(c, radDp, glow, a, 0);
    }

    /** boost 给浮起的按钮 / 主方式卡一点亮度，仍是同一套通透玻璃，不再出现突兀白块。 */
    private static Drawable glassDrawable(Context c, float radDp, boolean glow, int a, int boost) {
        int rad = gdp(c, radDp);
        boolean dark = net.lyu323.unified.Theme.of(c).darkSkin;
        // 参考系统控制中心的灰玻璃：中性色，不随主题粉/蓝偏色
        int tint = dark ? 0xFF1C222B : 0xFFE9ECF1;
        // v6.5.3：边框加深一档，浅色底上也能看清玻璃轮廓
        int edge = dark ? 0xFFDDE6F4 : 0xFF8592A6;
        a = Math.max(0, Math.min(255, a + boost));
        int fogTop = Math.min(255, a + 8);
        int fogMid = a;
        int fogBottom = Math.max(0, a - 6);
        GradientDrawable rim = new GradientDrawable();
        rim.setColor(net.lyu323.unified.Theme.alpha(tint, (int) (a * 0.30f)));
        rim.setCornerRadius(rad);
        rim.setStroke(net.lyu323.unified.ui.LiquidGlass.EDGE_PX,
                net.lyu323.unified.Theme.alpha(edge, 0xE6));
        GradientDrawable body = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{net.lyu323.unified.Theme.alpha(tint, fogTop),
                          net.lyu323.unified.Theme.alpha(tint, fogMid),
                          net.lyu323.unified.Theme.alpha(tint, fogBottom)});
        body.setCornerRadius(Math.max(gdp(c, 8), rad - 2));
        java.util.ArrayList<Drawable> layers = new java.util.ArrayList<Drawable>();
        layers.add(rim); layers.add(body);
        if (glow) {
            // v6.7.1：色散三色与光斑半径统一取液态玻璃层级规范
            int[] cc = net.lyu323.unified.ui.LiquidGlass.chromaticColors(c);
            float lens = net.lyu323.unified.ui.LiquidGlass.LENS_DP;
            layers.add(glowSpot(c, cc[0], 0.06f, 0.16f, lens * 3.4f, rad));
            layers.add(glowSpot(c, cc[1], 0.96f, 0.08f, lens * 2.9f, rad));
            layers.add(glowSpot(c, cc[2], 0.10f, 0.94f, lens * 2.65f, rad));
        }
        GradientDrawable hi = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{net.lyu323.unified.Theme.alpha(tint,
                                  net.lyu323.unified.ui.LiquidGlass.HIGHLIGHT_ALPHA),
                          net.lyu323.unified.Theme.alpha(tint, 0)});
        hi.setCornerRadius(Math.max(gdp(c, 6), rad - 4));
        layers.add(hi);
        LayerDrawable ld = new LayerDrawable(layers.toArray(new Drawable[0]));
        for (int i = 0; i < layers.size(); i++) {
            if (i == layers.size() - 1) {
                ld.setLayerInset(i, 3, 3, 3, gdp(c, radDp * 0.85f));
            } else {
                ld.setLayerInset(i, i == 0 ? 0 : 2, i == 0 ? 0 : 2,
                        i == 0 ? 0 : 2, i == 0 ? 0 : 2);
            }
        }
        return ld;
    }

    /** 局部径向光斑，模拟液态玻璃边缘透出的淡紫 / 淡蓝折射光。 */
    private static Drawable glowSpot(Context c, int color, float cx, float cy, float rDp, int rad) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{net.lyu323.unified.Theme.alpha(color, 40),
                          net.lyu323.unified.Theme.alpha(color, 0)});
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientCenter(cx, cy);
        g.setGradientRadius(gdp(c, rDp));
        g.setCornerRadius(rad);
        return g;
    }

    /** v6.5.0：玻璃只作用于带 glass 标记的常驻面板，内容卡片保持不透明。 */
    private void applyGlobalGlass(View root) { applyGlobalGlass(root, this); }

    private static void applyGlobalGlass(View root, Context c) {
        if (root == null || net.lyu323.unified.Theme.navMaterial(c) == 0) return;
        int a = (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(c) / 100f);
        boolean glow = net.lyu323.unified.Theme.navMaterial(c) == 2;
        Drawable d = root.getBackground();
        if (d instanceof GradientDrawable && d != tabBgOn && d != tabBgOff
                && "glass".equals(root.getTag())) {
            GradientDrawable gd = (GradientDrawable) d;
            int col = -1;
            float radPx = -1f;
            try {
                if (Build.VERSION.SDK_INT >= 24) {
                    android.content.res.ColorStateList cs = gd.getColor();
                    if (cs != null) col = cs.getDefaultColor();
                    radPx = gd.getCornerRadius();
                }
            } catch (Throwable ignored) {}
            if (col != -1 && isSurfaceColor(c, col) && radPx >= gdp(c, 6)) {
                root.setBackground(glassDrawable(c, radPx / c.getResources().getDisplayMetrics().density,
                        glow, a));
            }
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++)
                applyGlobalGlass(vg.getChildAt(i), c);
        }
    }

    /** v6.5.3：软键盘可见时收起常驻悬浮层，搜索框与列表不再被 Dock 压住。 */
    private void checkIme() {
        if (rootView == null) return;
        android.graphics.Rect r = new android.graphics.Rect();
        rootView.getWindowVisibleDisplayFrame(r);
        int diff = rootView.getRootView().getHeight() - r.bottom;
        boolean on = diff > dp(180);
        if (on == imeOn) return;
        imeOn = on;
        int vis = on ? View.GONE : View.VISIBLE;
        if (dockV != null) dockV.setVisibility(vis);
        if (fadeV != null) fadeV.setVisibility(vis);
        if (refreshFabV != null) refreshFabV.setVisibility(vis);
        if (logBarV != null && on) logBarV.setVisibility(View.GONE);
        if (!on && sel == 2 && logBarV != null) logBarV.setVisibility(View.VISIBLE);
    }

    /** 只接管「面板/卡片/输入/分段」类底色，语义状态色与强调色按钮保持原样。 */
    private static boolean isSurfaceColor(Context c, int col) {
        int[] keep = {ACCENT, ACCENT_DEEP, STATE_OK, STATE_ERR, STATE_INFO, STATE_WARN,
                ENGINE_CHM, ENGINE_MEF, ENGINE_SAK, BT_GREEN, PINK, DARK};
        for (int k : keep) if (net.lyu323.unified.Theme.dist(col, k) < 30) return false;
        int[] surfaces = {CARD, SOFT, TINT, PINKBG, DOCK_BG, 0xFFFFFFFF,
                0xFFF8F7FC, 0xFFF0EEF8, 0xFFF3F7FC, 0xFFFDF3F5, 0xFFF6F5FB};
        for (int s : surfaces) if (net.lyu323.unified.Theme.dist(col, s) < 24) return true;
        // 其余浅色/中性底一律当作面板
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        return ((r + g + b) / 3 > 190) && (net.lyu323.unified.Theme.dist(col, ACCENT) > 60);
    }

    // ================================================================ 框架
    private void build() {
        rootView = Shell.attach(this);
        sRootForGlass = rootView;
        rootView.setBackgroundColor(BG);
        pageHost = new FrameLayout(this);
        // v5.9.0 Lattice：6 页不再一次性全建，先放 0 成本占位，只建当前页。
        // 旧架构切一次主题要构建 6 棵完整 View 树 + 6 次数据渲染，这里降到 1 棵。
        for (int i = 0; i < 6; i++) {
            pages[i] = new View(this);
            pages[i].setVisibility(View.GONE);
            pageBuilt[i] = false;
            pageHost.addView(pages[i], new FrameLayout.LayoutParams(MATCH, MATCH));
        }
        rootView.addView(pageHost, new FrameLayout.LayoutParams(MATCH, MATCH));
        ensurePage(sel);
        // 第二十三步：Dock 后方加一层「透明 → 背景色」渐变护底。
        // 内容滚到底时自然淡出，Dock 悬浮在干净背景上，不再透出下面的标题文字。
        View fade = new View(this);
        // 护底只覆盖 Dock 区域，不再压到日志工具条；末端不透明度跟随导航栏设置
        // 玻璃材质自身半透明，护底必须全不透明，否则列表文字会从底栏透出来
        boolean glassFade = net.lyu323.unified.Theme.navMaterial(this) != 0;
        // 玻璃模式护底只做很淡的渐隐，列表文字能透到玻璃下面，才是真玻璃而非实色板
        float fadeK = glassFade ? 0.22f
                : Math.min(0.90f, net.lyu323.unified.Theme.navAlpha(this) / 100f);
        int fadeRgb = glassFade
                ? (net.lyu323.unified.Theme.of(this).darkSkin ? 0xFF1C222B : 0xFFE9ECF1)
                : FADE_RGB;
        GradientDrawable fgd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{net.lyu323.unified.Theme.alpha(fadeRgb, 0x00),
                          net.lyu323.unified.Theme.alpha(fadeRgb, (int) (0xE6 * fadeK)),
                          net.lyu323.unified.Theme.alpha(fadeRgb, (int) (0xFF * fadeK))});
        fade.setBackground(fgd);
        FrameLayout.LayoutParams fppp = new FrameLayout.LayoutParams(
                MATCH, Shell.dim(this, net.lyu323.unified.R.dimen.shell_fade_h), Gravity.BOTTOM);
        pageHost.addView(fade, fppp);
        fadeV = fade;

        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setPadding(dp(6), dp(6), dp(6), dp(6));
        dock.setBackground(navBackground(false));
        dock.setTag("glass");
        dock.setElevation(dp(6));
        for (int i = 0; i < 6; i++) {
            View t = tabItem(TABS[i], i);
            tabs[i] = t; dock.addView(t, new LinearLayout.LayoutParams(0, MATCH, 1));
        }
        FrameLayout.LayoutParams dpp = new FrameLayout.LayoutParams(
                MATCH, Shell.dim(this, net.lyu323.unified.R.dimen.shell_dock_h), Gravity.BOTTOM);
        int side = Shell.dim(this, net.lyu323.unified.R.dimen.shell_dock_side);
        dpp.leftMargin = side; dpp.rightMargin = side;
        dpp.bottomMargin = Shell.dim(this, net.lyu323.unified.R.dimen.shell_dock_bottom);
        rootView.addView(dock, dpp);
        dockV = dock;

        // 日志页专用固定工具条：和 Dock 同材质，悬浮不随内容滚动
        LinearLayout logBar = new LinearLayout(this);
        logBar.setOrientation(LinearLayout.HORIZONTAL);
        logBar.setPadding(dp(6), dp(6), dp(6), dp(6));
        // v5.8.0：工具条与底栏共用同一材质，玻璃模式下也带彩边 / 叠层 / 高光
        logBar.setBackground(navBackground(true));
        logBar.setTag("glass");
        logBar.setElevation(dp(10));  // 高于护底，文字不再被盖
        String[] logActs = {"\u590d\u5236\u5168\u90e8", "\u5bfc\u51fa", "\u6e05\u7a7a"};
        View.OnClickListener[] logLs = {
            new View.OnClickListener() { @Override public void onClick(View v) {
                copy(readLogText()); toast("\u5df2\u590d\u5236\u65e5\u5fd7"); } },
            new View.OnClickListener() { @Override public void onClick(View v) { exportLog(); } },
            new View.OnClickListener() { @Override public void onClick(View v) { clearLog(); } }
        };
        for (int i = 0; i < 3; i++) {
            TextView t = new TextView(this);
            t.setText(logActs[i]); t.setTextSize(13); t.setTextColor(ACCENT_DEEP);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(10), dp(8), dp(10), dp(8));
            // 工具条本身已是玻璃，按钮不再叠第二层玻璃：只留极淡底 + 细边，文字才不糊
            GradientDrawable tg2 = new GradientDrawable();
            int mat0 = net.lyu323.unified.Theme.navMaterial(this);
            if (mat0 != 0) {
                tg2.setColor(net.lyu323.unified.Theme.alpha(0xFFFFFFFF, 0x18));
                tg2.setStroke(1, net.lyu323.unified.Theme.alpha(0xFFFFFFFF, 0x34));
                t.setTextColor(net.lyu323.unified.Theme.of(this).darkSkin ? 0xFFF2F5FA : ACCENT_DEEP);
            } else {
                tg2.setColor(0x00000000);
            }
            tg2.setCornerRadius(dp(Math.max(12, CORNER_DOCK_DP - 10)));
            t.setBackground(tg2);
            t.setOnClickListener(logLs[i]);
            logBar.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
            if (i < 2) {
                View sep = new View(this);
                sep.setBackgroundColor(LINE);
                LinearLayout.LayoutParams sp3 = new LinearLayout.LayoutParams(1, dp(18));
                sp3.gravity = Gravity.CENTER_VERTICAL;
                logBar.addView(sep, sp3);
            }
        }
        logBarV = logBar;
        FrameLayout.LayoutParams lpp = new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM);
        lpp.leftMargin = Shell.dim(this, net.lyu323.unified.R.dimen.shell_logbar_side);
        lpp.rightMargin = lpp.leftMargin;
        lpp.bottomMargin = Shell.dim(this, net.lyu323.unified.R.dimen.shell_logbar_bottom);
        rootView.addView(logBarV, lpp);
        logBarV.setVisibility(View.GONE);

        // 固定悬浮刷新钮：右上角，像导航栏一样固定；点击变转圈，刷新完恢复
        FrameLayout fab = new FrameLayout(this);
        GradientDrawable fg = new GradientDrawable();
        fg.setColor(FAB_BG); fg.setCornerRadius(dp(22)); fg.setStroke(1, LINE);
        fab.setBackground(fg); fab.setElevation(dp(5));
        refreshIconV = new RefreshIcon(this);
        refreshSpinV = new SpinnerIcon(this);
        refreshSpinV.setVisibility(View.GONE);
        fab.addView(refreshIconV, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        fab.addView(refreshSpinV, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        fab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doRefresh(); }
        });
        refreshFabV = fab;
        int fabSize = Shell.dim(this, net.lyu323.unified.R.dimen.shell_fab);
        FrameLayout.LayoutParams fpp = new FrameLayout.LayoutParams(fabSize, fabSize, Gravity.TOP | Gravity.RIGHT);
        fpp.rightMargin = Shell.dim(this, net.lyu323.unified.R.dimen.shell_fab_side);
        fpp.topMargin = Shell.dim(this, net.lyu323.unified.R.dimen.shell_fab_top);
        rootView.addView(refreshFabV, fpp);
        setSel(sel);
        rootView.getViewTreeObserver().addOnGlobalLayoutListener(
                new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() { checkIme(); }
        });

        darkToastV = new TextView(this);
        darkToastV.setTextColor(0xFFFFFFFF); darkToastV.setTextSize(13);
        darkToastV.setPadding(dp(18), dp(15), dp(18), dp(15));
        GradientDrawable tg = new GradientDrawable();
        tg.setColor(DARK); tg.setCornerRadius(dp(14));
        darkToastV.setBackground(tg); darkToastV.setVisibility(View.GONE);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM);
        tp.leftMargin = Shell.dim(this, net.lyu323.unified.R.dimen.shell_toast_side);
        tp.rightMargin = tp.leftMargin;
        tp.bottomMargin = Shell.dim(this, net.lyu323.unified.R.dimen.shell_toast_bottom);
        rootView.addView(darkToastV, tp);

        if (Build.VERSION.SDK_INT >= 23) {
            rootView.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets ins) {
                    int top = ins.getSystemWindowInsetTop();
                    int nav = ins.getSystemWindowInsetBottom();
                    pageHost.setPadding(0, top, 0, 0);
                    FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) dockV.getLayoutParams();
                    p.bottomMargin = Shell.dim(UnifiedActivity.this,
                            net.lyu323.unified.R.dimen.shell_dock_bottom) + nav;
                    dockV.setLayoutParams(p);
                    FrameLayout.LayoutParams q = (FrameLayout.LayoutParams) darkToastV.getLayoutParams();
                    q.bottomMargin = Shell.dim(UnifiedActivity.this,
                            net.lyu323.unified.R.dimen.shell_toast_bottom) + nav;
                    darkToastV.setLayoutParams(q);
                    FrameLayout.LayoutParams r = (FrameLayout.LayoutParams) refreshFabV.getLayoutParams();
                    r.topMargin = top + Shell.dim(UnifiedActivity.this,
                            net.lyu323.unified.R.dimen.shell_fab_top);
                    refreshFabV.setLayoutParams(r);
                    FrameLayout.LayoutParams lp3 = (FrameLayout.LayoutParams) logBarV.getLayoutParams();
                    lp3.bottomMargin = Shell.dim(UnifiedActivity.this,
                            net.lyu323.unified.R.dimen.shell_logbar_bottom) + nav;
                    logBarV.setLayoutParams(lp3);
                    return ins;
                }
            });
        }
        try { applyGlobalGlass(rootView); } catch (Throwable ignored) {}
    }

    /** 按需构建指定页；同一次外壳生命周期内每页最多构建一次。 */
    private void ensurePage(int idx) {
        if (idx < 0 || idx > 5 || pageHost == null) return;
        if (!pageBuilt[idx] || pages[idx] == null) {
            View real = makePage(idx);
            int at = pageHost.indexOfChild(pages[idx]);
            if (at >= 0) pageHost.removeViewAt(at);
            pageHost.addView(real, at >= 0 ? at : pageHost.getChildCount(),
                    new FrameLayout.LayoutParams(MATCH, MATCH));
            pages[idx] = real; pageBuilt[idx] = true;
            try { applyGlobalGlass(real); } catch (Throwable ignored) {}
        }
        pages[idx].setVisibility(idx == sel ? View.VISIBLE : View.GONE);
    }

    private void setSel(int i) {
        if (refreshFabV != null) refreshFabV.setVisibility(i == 3 || i == 5 ? View.GONE : View.VISIBLE);
        if (logBarV != null) logBarV.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        for (int k = 0; k < 6; k++) {
            View v = tabs[k]; if (v == null) continue;
            if (tabBgOn == null) buildTabBackgrounds();
            v.setBackground(k == i ? tabBgOn : tabBgOff);
            Object tag = v.getTag();
            if (tag instanceof TextView) ((TextView) tag).setTextColor(k == i ? ACCENT_DEEP : NAV_TEXT);
            View ic = ((LinearLayout) v).getChildAt(0);
            if (ic instanceof TabIcon) ((TabIcon) ic).setActive(k == i);
        }
    
    }

    private void doRefresh() {
        if (refreshing) return;
        setRefreshing(true);
        try {
            if (sel == 2) { renderLog(); h.postDelayed(stopRefresh, 420); }
            else if (sel == 3) { renderTools(); h.postDelayed(stopRefresh, 320); }
            else if (sel == 1 && nodeDetailed) {
                pullRemote(true); pullNodeInfos(); h.postDelayed(stopRefresh, 2600);
            } else { pullRemote(true); h.postDelayed(stopRefresh, 2200); }
        } catch (Throwable t) { setRefreshing(false); }
    }
    private final Runnable stopRefresh = new Runnable() {
        @Override public void run() { setRefreshing(false); }
    };
    private void setRefreshing(boolean on) {
        if (refreshFabV == null) return;
        refreshing = on;
        refreshIconV.setVisibility(on ? View.GONE : View.VISIBLE);
        refreshSpinV.setVisibility(on ? View.VISIBLE : View.GONE);
        refreshSpinV.clearAnimation();
        if (on) {
            RotateAnimation ra = new RotateAnimation(0f, 360f, Animation.RELATIVE_TO_SELF, 0.5f,
                    Animation.RELATIVE_TO_SELF, 0.5f);
            ra.setDuration(780); ra.setRepeatCount(Animation.INFINITE);
            ra.setInterpolator(new LinearInterpolator());
            refreshSpinV.startAnimation(ra);
        }
        refreshFabV.setAlpha(on ? 0.92f : 1f);
    }
    /** 任一页真实渲染完成就提前收起转圈，不等兜底计时。 */
    private void finishRefresh() {
        if (refreshing) { h.removeCallbacks(stopRefresh); h.post(stopRefresh); }
    }

    private void showPage(int i, boolean anim) {
        if (i < 0 || i > 5) return;
        sel = i;
        ensurePage(i);
        for (int k = 0; k < 6; k++)
            if (k != i && pages[k] != null) pages[k].setVisibility(View.GONE);
        setSel(i);
        if (anim) {
            View v = pages[i];
            v.setAlpha(0f); v.setTranslationY(dp(10));
            v.animate().alpha(1f).translationY(0f).setDuration(180)
                .setInterpolator(new DecelerateInterpolator()).start();
        }
        try { refreshInfo(); } catch (Throwable ignored) {}
        if (i == 1 || i == 4) pullRemote(false);
        if (i == 1) pullNodeInfos();
        if (i == 2) renderLog();
        if (i == 3) renderTools();
    }

    private View makePage(int idx) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG); sv.setVerticalScrollBarEnabled(false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(18), dp(16), dp(196));
        sv.addView(box, new ScrollView.LayoutParams(MATCH, WRAP));
        if (idx == 0) fillTunnelPage(box);
        else if (idx == 1) fillNodePage(box);
        else if (idx == 2) fillLogPage(box);
        else if (idx == 3) fillToolsPage(box);
        else if (idx == 4) fillMePage(box);
        else fillSetPage(box);
        return sv;
    }

    // ================================================================ ① 隧道页（图1/图2）
    private void fillTunnelPage(LinearLayout box) {
        box.addView(title("\u96a7\u9053\u7ba1\u7406", 22, true), lp(0, 0));
        box.addView(hair(12));

        searchV = new EditText(this);
        searchV.setHint("\u641c\u7d22\u96a7\u9053\u540d\u79f0\u3001\u57df\u540d\u6216 ID\u2026");
        searchV.setTextSize(13); searchV.setTextColor(TEXT);
        searchV.setHintTextColor(MUTED);
        searchV.setSingleLine(true);
        searchV.setPadding(dp(12), dp(10), dp(12), dp(10));
        int matS = net.lyu323.unified.Theme.navMaterial(this);
        if (matS != 0) {
            LinearLayout sw = new LinearLayout(this);
            sw.setOrientation(LinearLayout.HORIZONTAL);
            sw.setGravity(Gravity.CENTER_VERTICAL);
            sw.setBackground(glassCapsule(22f, matS == 2,
                    (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(this) / 100f)));
            sw.setPadding(dp(14), 0, dp(14), 0);
            sw.addView(new GlassIcon(this, 0), new LinearLayout.LayoutParams(dp(20), dp(20)));
            searchV.setBackgroundColor(Color.TRANSPARENT);
            searchV.setPadding(dp(10), dp(12), dp(6), dp(12));
            sw.addView(searchV, new LinearLayout.LayoutParams(0, WRAP, 1));
            sw.addView(new GlassIcon(this, 1), new LinearLayout.LayoutParams(dp(20), dp(20)));
            box.addView(sw, lp(0, 12));
        } else {
            GradientDrawable sg = new GradientDrawable();
            sg.setColor(CARD); sg.setCornerRadius(dp(12)); sg.setStroke(1, LINE);
            searchV.setBackground(sg);
            box.addView(searchV, lp(0, 12));
        }
        searchV.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { filter = s.toString().trim(); renderTunnelCards(); }
        });

        tunnelListV = new LinearLayout(this);
        tunnelListV.setOrientation(LinearLayout.VERTICAL);
        box.addView(tunnelListV, lp(0, 12));
        renderTunnelCards();
    }

    /** 当前置顶名单（已按先来后到排好），读不到就是空。 */
    private java.util.ArrayList<String> pinnedKeys() {
        try { return net.lyu323.unified.PinnedStore.parse(sp.getString("pinnedTunnels", "[]")); }
        catch (Throwable t) { return new java.util.ArrayList<String>(); }
    }
    private String pinKeyOf(Card c) {
        return net.lyu323.unified.PinnedStore.key(c.src, c.id, c.name);
    }
    private int pinRank(Card c) {
        return net.lyu323.unified.PinnedStore.rank(pinnedKeys(), pinKeyOf(c));
    }
    /** 置顶卡按位次排在最前，其余保持原顺序；删隧道后残留的置顶项自动忽略。 */
    private java.util.ArrayList<Card> orderedCards() {
        java.util.ArrayList<String> keys = new java.util.ArrayList<String>();
        for (int i = 0; i < cards.size(); i++) keys.add(pinKeyOf(cards.get(i)));
        java.util.ArrayList<String> ord = net.lyu323.unified.PinnedStore.order(pinnedKeys(), keys);
        java.util.ArrayList<Card> out = new java.util.ArrayList<Card>();
        for (int i = 0; i < ord.size(); i++)
            for (int j = 0; j < cards.size(); j++)
                if (pinKeyOf(cards.get(j)).equals(ord.get(i))) { out.add(cards.get(j)); break; }
        return out;
    }
    /** 运行状态圆点：运行中绿、未启动灰、失败橙、禁用淡灰。 */
    private TextView stateDot(Card c) {
        TextView t = new TextView(this);
        boolean bad = c.local.contains("失败") || c.local.contains("异常");
        boolean dis = isMarked(c, "disabled");
        t.setText(c.running ? "●" : (bad ? "◆" : "○"));
        t.setTextSize(c.running ? 13 : 12);
        // v5.8.0：运行中按引擎分色（CHM / MEF），且避开主题强调色
        int runColor = net.lyu323.unified.Theme.engineColor(this)
                ? ("MEF".equals(c.src) ? ENGINE_MEF : "SAK".equals(c.src) ? ENGINE_SAK : ENGINE_CHM) : STATE_OK;
        t.setTextColor(dis ? MUTED : c.running ? runColor : bad ? STATE_WARN : MUTED);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(0, 0, dp(3), 0);
        return t;
    }
    private String runningLabel(Card c) {
        if (isMarked(c, "disabled")) return "已禁用";
        if (c.local.contains("失败") || c.local.contains("异常")) return "启动异常";
        return c.running ? "运行中" : "未启动";
    }

    private void renderTunnelCards() {
        if (tunnelListV == null) return;
        java.util.ArrayList<Card> ordered = orderedCards();
        // Lattice：签名未变则整棵 View 树不必重建（2 秒轮询、多处回调同帧重复调用全部挡掉）
        StringBuilder sg = new StringBuilder().append(themeStamp).append('|')
                .append(filter).append('|').append(ordered.size()).append('|')
                .append(sp.getString("pinnedTunnels", "[]")).append('|');
        for (int i = 0; i < ordered.size(); i++) {
            Card c = ordered.get(i);
            sg.append(c.sig()).append(isMarked(c, "disabled"))
              .append(isMarked(c, "autostart")).append('\n');
        }
        long sig = sg.toString().hashCode() * 31L + ordered.size();
        if (sig == tunnelSig && tunnelListV.getChildCount() > 0) { finishRefresh(); return; }
        tunnelSig = sig;
        tunnelListV.removeAllViews();
        int shown = 0;
        for (int i = 0; i < ordered.size(); i++) {
            Card c = ordered.get(i);
            if (filter.length() > 0 && !(c.name + " " + c.id + " " + c.domain + " " + c.node)
                    .toLowerCase().contains(filter.toLowerCase())) continue;
            tunnelListV.addView(tunnelCard(c), lp(0, shown == 0 ? 0 : 10));
            shown++;
        }
        if (shown == 0) {
            TextView t = sub(filter.length() > 0 ? "\u6ca1\u6709\u5339\u914d\u7684\u96a7\u9053"
                    : "\u6682\u65e0\u96a7\u9053\uff0c\u767b\u5f55\u540e\u4f1a\u81ea\u52a8\u62c9\u53d6\u5b98\u65b9\u5217\u8868", 13);
            t.setPadding(dp(4), dp(10), dp(4), dp(6));
            tunnelListV.addView(t, lp(0, 4));
        }
        finishRefresh();
    }

    private View tunnelCard(final Card c) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(13), dp(12), dp(13), dp(11));
        GradientDrawable g = new GradientDrawable();
        g.setColor(isMarked(c, "disabled") ? SOFT : ((c.running && !c.local.contains("失败")) ? TINT : CARD));
        g.setCornerRadius(dp(16));
        g.setStroke(pinRank(c) > 0 ? 2 : 1,
                pinRank(c) > 0 ? ACCENT : c.running ? 0xFFBFE2CD : LINE);
        card.setBackground(g);

        // 头部：圆形图标 + 「#ID 名称」+「类型 · 官方状态 · 本机状态」+ 来源标签
        LinearLayout head = row(null);
        head.setGravity(Gravity.CENTER_VERTICAL);
        String ty = c.type.toLowerCase();
        head.addView(stateDot(c), new LinearLayout.LayoutParams(WRAP, dp(38)));
        View icon = (ty.contains("tcp") || ty.contains("udp")) ? new NodeIcon(this) : new GlobeIcon(this);
        head.addView(icon, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(11), 0, 0, 0);
        TextView nm = new TextView(this);
        SpannableStringBuilder sb = new SpannableStringBuilder(c.title());
        if (c.id.length() > 0)
            sb.setSpan(new ForegroundColorSpan(ACCENT_DEEP), 0, ("#" + c.id).length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        nm.setText(sb); nm.setTextSize(16); nm.setTextColor(TEXT);
        nm.setTypeface(Typeface.DEFAULT_BOLD);
        nm.setSingleLine(true); nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        names.addView(nm, new LinearLayout.LayoutParams(MATCH, WRAP));
        StringBuilder st = new StringBuilder();
        st.append(c.running && !isMarked(c, "disabled") ? "●  " : "○  ").append(runningLabel(c));
        if (c.type.length() > 0) st.append(st.length() > 0 ? "  \u00b7  " : "").append(c.type.toUpperCase());
        String off = c.official.length() > 0 ? c.official : "\u72b6\u6001\u672a\u77e5";
        st.append(st.length() > 0 ? "  \u00b7  " : "").append(off);
        if (c.local.length() > 0) st.append("  \u00b7  ").append(c.local);
        if (c.flag.length() > 0) st.append("  \u00b7  ").append(c.flag);
        if (isMarked(c, "disabled")) st.append("  \u00b7  \u5df2\u7981\u7528");
        else if (isMarked(c, "autostart")) st.append("  \u00b7  \u81ea\u542f");
        int pr = pinRank(c);
        if (pr > 0) st.append("  \u00b7  \ud83d\udccc \u7f6e\u9876 ").append(pr).append("/3");
        TextView stv = sub(st.toString(), 11);
        stv.setTextColor(c.running ? STATE_OK : MUTED);
        names.addView(stv, lp(0, 3));
        head.addView(names, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView src = chip(c.src);
        LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(WRAP, WRAP);
        sp2.leftMargin = dp(8); head.addView(src, sp2);
        card.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));
        card.addView(hair(12));

        // 第十五步：每条隧道都显示本地地址与端口、ID / 协议 / 连接数（真值，取不到写 —）
        String localFull = c.extra.length() > 0 ? c.extra.split("  \u00b7")[0].trim() : "";
        StringBuilder meta = new StringBuilder();
        if (c.id.length() > 0) meta.append("#").append(c.id);
        if (c.type.length() > 0) meta.append(meta.length() > 0 ? "  \u00b7  " : "").append(c.type.toUpperCase());
        meta.append(meta.length() > 0 ? "  \u00b7  " : "").append("\u8fde\u63a5 ")
             .append(c.conn.length() > 0 ? c.conn : "0");
        card.addView(kv("本地地址", localFull.length() > 0 ? localFull : "—"), lp(0, 9));
        String stateLine = "官方 " + off + "  ·  本机 "
                + (c.local.length() > 0 ? shortState(c.local) : (c.running ? "运行中" : "未运行"));
        card.addView(kv("状态", stateLine), lp(0, 4));
        card.addView(sub("同步 " + (officialSyncAt.length() > 0 ? officialSyncAt : "—")
                + "  ·  连接 " + (c.conn.length() > 0 ? c.conn : "0"), 10), lp(0, 3));
        String[] tv = truth();
        String pb = probeBadge();
        if (c.running && "CHM".equals(c.src) && truthWarning()) {
            TextView pw = sub(pb + "  ·  点此重新校准", 11);
            pw.setTextColor(ACCENT_DEEP); pw.setSingleLine(false);
            pw.setPadding(dp(11), dp(9), dp(11), dp(9));
            GradientDrawable pg = new GradientDrawable();
            pg.setColor(TINT); pg.setCornerRadius(dp(11)); pg.setStroke(1, PINK);
            pw.setBackground(pg);
            pw.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { recalibrate(c); }
            });
            card.addView(pw, lp(0, 8));
            if (tv[2].length() > 0) {
                TextView why = sub(tv[2], 10);
                why.setSingleLine(false); why.setTextColor(MUTED);
                card.addView(why, lp(0, 3));
            }
            if (tv[3].length() > 0) {
                TextView how = sub("建议：" + tv[3], 10);
                how.setSingleLine(false); how.setTextColor(MUTED);
                card.addView(how, lp(0, 3));
            }
            if (tv[4].length() > 0) {
                TextView nt = sub(tv[4], 10);
                nt.setSingleLine(false); nt.setTextColor(STATE_OK);
                card.addView(nt, lp(0, 3));
            }
        }
        if ("SAK".equals(c.src) && "启动失败".equals(
                net.lyu323.unified.sakura.SakuraKernel.state())) {
            String why = net.lyu323.unified.sakura.SakuraKernel.lastLine();
            TextView warn = sub("✕ 内核启动失败  ·  " + (why.length() > 0 ? why : "看运行日志")
                    + "  ·  点此看日志", 11);
            warn.setTextColor(STATE_WARN);
            warn.setSingleLine(false);
            warn.setPadding(dp(11), dp(9), dp(11), dp(9));
            GradientDrawable wg2 = new GradientDrawable();
            wg2.setColor(PINK); wg2.setCornerRadius(dp(11)); wg2.setStroke(1, LINE);
            warn.setBackground(wg2);
            warn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showPage(2, true); renderLog(); }
            });
            card.addView(warn, lp(0, 8));
        } else if (("本机运行中".equals(c.local) || c.local.contains("本机重连中"))
                && !"在线".equals(off)) {
            String why = "SAK".equals(c.src)
                    ? net.lyu323.unified.sakura.SakuraKernel.lastLine() : "";
            final boolean sak = "SAK".equals(c.src);
            TextView warn = sub(sak
                    ? "◌ " + (why.length() > 0 ? why : "内核暂无输出") + "  ·  点此看内核日志"
                    : "◌ 本机已启动，官网在线状态可能延迟 1-2 分钟  ·  点此强制回查", 11);
            warn.setTextColor(sak ? STATE_WARN : MUTED);
            warn.setSingleLine(false);
            warn.setPadding(dp(11), dp(9), dp(11), dp(9));
            GradientDrawable wg = new GradientDrawable();
            wg.setColor(SOFT); wg.setCornerRadius(dp(11)); wg.setStroke(1, LINE);
            warn.setBackground(wg);
            warn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (sak) sakuraLogDialog(); else forceRefreshOfficial();
                }
            });
            card.addView(warn, lp(0, 8));
        }

        // 节点：参考图里是一句「节点：xxx」
        if (c.node.length() > 0)
            card.addView(title("\u8282\u70b9\uff1a" + c.node, 14, false), lp(0, 10));

        String local = c.extra.length() > 0 ? c.extra.split("  \u00b7")[0].trim() : "";
        String dom = c.domain;
        boolean portLike = dom.length() > 0;
        for (int i = 0; i < dom.length(); i++) {
            if (!Character.isDigit(dom.charAt(i))) { portLike = false; break; }
        }
        boolean httpLike = ty.contains("http");
        if (dom.length() > 0 && httpLike && !portLike) {
            TextView d = title("\u2197  " + dom, 14, false);
            d.setTextColor(ACCENT);
            d.setSingleLine(true); d.setEllipsize(android.text.TextUtils.TruncateAt.END);
            d.setPaintFlags(d.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            d.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openUrl(c.domain); }
            });
            card.addView(d, lp(0, 8));
        } else if (portLike) {
            card.addView(title("\u8fdc\u7aef\u7aef\u53e3\uff1a" + dom
                    + (local.length() > 0 ? "\uff08\u672c\u5730 " + local + "\uff09" : ""), 13, false), lp(0, 8));
        } else if (dom.length() > 0) {
            card.addView(title("\u8fde\u63a5\uff1a" + dom
                    + (local.length() > 0 ? "  \u00b7  \u672c\u5730 " + local : ""), 13, false), lp(0, 8));
        } else if (local.length() > 0) {
            card.addView(title("\u672c\u5730 " + local, 13, false), lp(0, 8));
        }

        LinearLayout ops = row(null);
        ops.setGravity(Gravity.CENTER_VERTICAL);
        ops.setClipChildren(false); ops.setClipToPadding(false);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(WRAP, dp(40));
        final boolean dis = isMarked(c, "disabled");
        ops.addView(pill(dis ? "\u25b6  \u5df2\u7981\u7528" : (c.running ? "\u25a0  \u505c\u6b62" : "\u25b6  \u542f\u52a8"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (dis) {
                            sp.edit().putBoolean(markKey(c, "disabled"), false).commit();
                            renderTunnelCards(); toast("\u5df2\u6062\u590d\u96a7\u9053 " + c.name);
                        } else if (c.running) stopFor(c.src, c); else startFor(c.src, c);
                    }
                }), bp);
        ops.addView(new LinearLayout(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextView more = title("\u22ee", 20, false);
        more.setPadding(dp(12), dp(6), dp(4), dp(6));
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTunnelMenu(more, c); }
        });
        ops.addView(more, new LinearLayout.LayoutParams(WRAP, WRAP));
        LinearLayout.LayoutParams opp = new LinearLayout.LayoutParams(MATCH, dp(44));
        opp.topMargin = dp(12);
        card.addView(ops, opp);
        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { tunnelDetail(c); }
        });
        return card;
    }

    /** TCP/UDP 用节点树图标，对齐参考图第二张卡。 */
    private static final class NodeIcon extends View {
        private final Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint l = new Paint(Paint.ANTI_ALIAS_FLAG);
        NodeIcon(Context c) {
            super(c);
            f.setStyle(Paint.Style.FILL); f.setColor(PINK);
            l.setStyle(Paint.Style.STROKE); l.setStrokeWidth(1.6f); l.setColor(ACCENT);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), q = Math.min(w, h) * 0.085f;
            c.drawCircle(w / 2f, h * 0.27f, q, f);
            c.drawCircle(w * 0.26f, h * 0.72f, q, f);
            c.drawCircle(w * 0.74f, h * 0.72f, q, f);
            c.drawLine(w / 2f, h * 0.27f, w * 0.26f, h * 0.72f, l);
            c.drawLine(w / 2f, h * 0.27f, w * 0.74f, h * 0.72f, l);
        }
    }

    private String markKey(Card c, String kind) {
        return kind + "_" + c.src + "_" + c.id + "_" + c.name;
    }
    private boolean isMarked(Card c, String kind) {
        return sp.getBoolean(markKey(c, kind), false);
    }
    private boolean autoStarted = false;
    /** 标记为「自启」的隧道，冷启动后自动拉起一次（真动作，只跑一次）。 */
    private final Runnable autoStartOnce = new Runnable() {
        @Override public void run() {
            if (autoStarted || cards.isEmpty()) return;
            autoStarted = true;
            for (int i = 0; i < cards.size(); i++) {
                final Card c = cards.get(i);
                if (isMarked(c, "autostart") && !isMarked(c, "disabled") && !c.running) {
                    try { startFor(c.src, c); } catch (Throwable ignored) {}
                    break;
                }
            }
        }
    };

    // ================================================================ 隧道官方详情（图3 底部卡片）
    private AlertDialog detailDlg = null;
    private LinearLayout detailBoxV = null;
    private Card detailCard = null;
    private TextView dnsResultV = null;

    /** 从官方 /tunnel 响应缓存里按 name/id 取单条原始对象，绝不编字段。 */
    private org.json.JSONObject findTunnelRaw(String name, String id) {
        if (detailCard != null && detailCard.raw != null) return detailCard.raw;
        try {
            String body = getSharedPreferences("chmlfrp", MODE_PRIVATE).getString("tunnelListJson", "");
            org.json.JSONArray a = arrayOf(body);
            if (a == null) return null;
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                String n = pick(o, "name", "tunnel_name"), q = pick(o, "id", "proxyid", "tunnel_id");
                if ((name.length() > 0 && name.equals(n)) || (id.length() > 0 && id.equals(q))) return o;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private void tunnelDetail(final Card c) {
        detailCard = c;
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable wg = new GradientDrawable();
        wg.setColor(CARD); wg.setCornerRadius(dp(22));
        wrap.setBackground(wg);
        wrap.setPadding(0, dp(10), 0, dp(18));

        View handle = new View(this);
        GradientDrawable hg = new GradientDrawable();
        hg.setColor(LINE); hg.setCornerRadius(dp(3));
        handle.setBackground(hg);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(38), dp(4));
        hp.gravity = Gravity.CENTER_HORIZONTAL; hp.bottomMargin = dp(12);
        wrap.addView(handle, hp);

        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.70);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setLayoutParams(new LinearLayout.LayoutParams(MATCH, maxH));
        detailBoxV = new LinearLayout(this);
        detailBoxV.setOrientation(LinearLayout.VERTICAL);
        detailBoxV.setPadding(dp(22), dp(6), dp(22), dp(8));
        sv.addView(detailBoxV, new ScrollView.LayoutParams(MATCH, WRAP));
        wrap.addView(sv);
        renderTunnelDetail();

        AlertDialog d = niceBuilder().setView(wrap).create();
        try {
            android.view.Window w = d.getWindow();
            if (w != null) {
                w.setGravity(Gravity.BOTTOM);
                w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            }
        } catch (Throwable ignored) {}
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface x) {
                detailBoxV = null; detailCard = null; dnsResultV = null; detailDlg = null;
            }
        });
        d.show(); detailDlg = d;

        // 打开即向官方拉一次最新 /tunnel，回来重绘详情，保证不是空壳
        pullRemote(true);
        h.postDelayed(detailRefresh, 900);
        h.postDelayed(detailRefresh, 2600);
    }
    private final Runnable detailRefresh = new Runnable() {
        @Override public void run() { try { renderTunnelDetail(); } catch (Throwable ignored) {} }
    };

    private View detailRow(String k, String v, boolean copyable) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(0, dp(13), 0, 0);
        r.addView(sub(k, 12), lp(0, 0));
        LinearLayout vr = row(null);
        vr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = title(v, 15, false);
        tv.setSingleLine(false);
        vr.addView(tv, new LinearLayout.LayoutParams(0, WRAP, 1));
        if (copyable) {
            TextView cp = new TextView(this);
            cp.setText("\u590d\u5236"); cp.setTextSize(12); cp.setTextColor(ACCENT);
            cp.setPadding(dp(10), dp(5), dp(6), dp(5));
            final String val = v;
            cp.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) { copy(val); toast("\u5df2\u590d\u5236"); }
            });
            vr.addView(cp, new LinearLayout.LayoutParams(WRAP, WRAP));
        }
        r.addView(vr, lp(0, 4));
        return r;
    }

    private void renderTunnelDetail() {
        if (detailBoxV == null || detailCard == null) return;
        detailBoxV.removeAllViews();
        final Card c = detailCard;
        org.json.JSONObject raw = findTunnelRaw(c.name, c.id);
        String ty = c.type.toUpperCase();
        String head = (c.name.length() > 0 ? c.name : "\u96a7\u9053")
                + " (" + (c.id.length() > 0 ? "#" + c.id + "  \u00b7  " : "")
                + (ty.length() > 0 ? ty : c.src) + ")";
        TextView t = title(head, 21, true);
        t.setSingleLine(false);
        detailBoxV.addView(t, lp(0, 4));
        detailBoxV.addView(sub(c.src + "  \u00b7  " + ("MEF".equals(c.src)
                ? "ME Frp \u5b98\u65b9\u6570\u636e" : "ChmlFrp \u5b98\u65b9\u6570\u636e"), 12), lp(0, 5));
        detailBoxV.addView(hair(12));

        if (raw != null) {
            String node = pick(raw, "node", "nodename", "nodeName", "node_name");
            String ip = pick(raw, "ip", "realIp", "hostname");
            if (node.length() > 0)
                detailBoxV.addView(detailRow("\u8282\u70b9", node + (ip.length() > 0 ? " (" + ip + ")" : ""), false), lp(0, 0));
            String lip = pick(raw, "localip", "local_ip", "localIp", "localIP"), lp2 = pick(raw, "nport", "localport", "localPort");
            if (lip.length() > 0 || lp2.length() > 0)
                detailBoxV.addView(detailRow("\u672c\u5730\u670d\u52a1", lip + (lp2.length() > 0 ? ":" + lp2 : ""), false), lp(0, 0));
            String dorp = pick(raw, "dorp", "domain", "connectaddress", "custom_domains", "subdomain");
            if (dorp.length() > 0)
                detailBoxV.addView(detailRow("\u7ed1\u5b9a\u57df\u540d / \u5916\u7f51\u7aef\u53e3", dorp, true), lp(0, 0));
            String proto = pick(raw, "transportProtocol", "ap", "protocol");
            if (proto.length() == 0) proto = ty;
            if (proto.length() > 0) detailBoxV.addView(detailRow("\u4f20\u8f93\u534f\u8bae", proto, false), lp(0, 0));
            String st = officialState(pick(raw, "state", "online", "isOnline"));
            String ns = officialState(pick(raw, "nodestate"));
            if (st.length() > 0) detailBoxV.addView(detailRow("\u96a7\u9053\u72b6\u6001", st, false), lp(0, 0));
            if (ns.length() > 0) detailBoxV.addView(detailRow("\u8282\u70b9\u72b6\u6001", ns, false), lp(0, 0));
            String up = pick(raw, "uptime", "lastStartTime", "laststart", "last_start");
            if (up.length() > 0) detailBoxV.addView(detailRow("\u4e0a\u6b21\u542f\u52a8", up, false), lp(0, 0));
            String enc = pick(raw, "useEncryption", "encryption"), cmp = pick(raw, "useCompression", "compression");
            if (enc.length() > 0 || cmp.length() > 0)
                detailBoxV.addView(detailRow("\u52a0\u5bc6 / \u538b\u7f29",
                        (enc.length() > 0 ? enc : "\u2014") + "  /  " + (cmp.length() > 0 ? cmp : "\u2014"), false), lp(0, 0));
            String ver = pick(raw, "client_version", "frpc_version", "clientVersion");
            if (ver.length() > 0) detailBoxV.addView(detailRow("frpc \u7248\u672c", ver, false), lp(0, 0));
            String conns = pick(raw, "cur_conns", "connections", "curConns");
            if (conns.length() > 0) detailBoxV.addView(detailRow("\u5f53\u524d\u8fde\u63a5", conns, false), lp(0, 0));
            String in = humanBytes(pick(raw, "today_traffic_in")), out = humanBytes(pick(raw, "today_traffic_out"));
            if (in.length() > 0 || out.length() > 0)
                detailBoxV.addView(detailRow("\u4eca\u65e5\u6d41\u91cf", "\u5165 " + in + "  /  \u51fa " + out, false), lp(0, 0));
        } else {
            detailBoxV.addView(sub("\u6b63\u5728\u4ece\u5b98\u65b9\u83b7\u53d6\u8be5\u96a7\u9053\u8be6\u60c5\u2026\uff0c\u8bf7\u7a0d\u5019\u6216\u70b9\u53f3\u4e0a\u89d2\u5237\u65b0", 12), lp(0, 16));
        }

        dnsResultV = sub("", 12);
        detailBoxV.addView(dnsResultV, lp(0, 12));
        final String dom = raw != null ? pick(raw, "dorp", "domain", "connectaddress",
                "custom_domains", "subdomain") : c.domain;
        boolean dot = dom.indexOf('.') > 0;
        if (dot) {
            detailBoxV.addView(btn("\u68c0\u6d4b\u57df\u540d DNS \u89e3\u6790", true, new View.OnClickListener() {
                @Override public void onClick(View v) { resolveDns(dom); }
            }), lp(0, 16));
        }
    }

    /** 真解析：不写死任何 IP。 */
    private void resolveDns(final String dom) {
        if (dnsResultV != null) dnsResultV.setText("\u6b63\u5728\u89e3\u6790 " + dom + " \u2026");
        new Thread(new Runnable() {
            @Override public void run() {
                String r;
                try { r = java.net.InetAddress.getByName(dom).getHostAddress(); }
                catch (Throwable t) { r = "\u89e3\u6790\u5931\u8d25\uff1a" + t.getMessage(); }
                final String out = r;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (dnsResultV != null) dnsResultV.setText(dom + "  \u2192  " + out);
                    }
                });
            }
        }, "dns").start();
    }

    // ================================================================ ⋮ 悬浮菜单（图2）
    private PopupWindow tunnelPopup = null;

    private void showTunnelMenu(View anchor, final Card c) {
        if ("MEF".equals(c.src)) { showMefTunnelMenu(anchor, c); return; }
        if ("SAK".equals(c.src)) { showSakuraTunnelMenu(anchor, c); return; }
        try { if (tunnelPopup != null && tunnelPopup.isShowing()) tunnelPopup.dismiss(); }
        catch (Throwable ignored) {}

        // 内容放 ScrollView：项多或可用高度不足时可以上下滑动，绝不再被屏幕底裁掉
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(6), dp(7), dp(6), dp(7));

        TextView hd = sub((c.id.length() > 0 ? "#" + c.id + "  " : "")
                + (c.name.length() > 0 ? c.name : "\u96a7\u9053") + "  \u00b7  " + c.src, 11);
        hd.setPadding(dp(13), dp(3), dp(13), dp(7));
        inner.addView(hd, new LinearLayout.LayoutParams(MATCH, WRAP));
        View hline = new View(this);
        hline.setBackgroundColor(LINE);
        inner.addView(hline, new LinearLayout.LayoutParams(MATCH, 1));

        final String[] items = {
            (net.lyu323.unified.PinnedStore.rank(pinnedKeys(), pinKeyOf(c)) > 0
                    ? "\ud83d\udccc  \u53d6\u6d88\u7f6e\u9876" : "\ud83d\udccc  \u7f6e\u9876\u96a7\u9053"),
            "\u67e5\u770b\u8be6\u60c5 / DNS \u68c0\u6d4b",
            "\u751f\u6210\u542f\u52a8\u914d\u7f6e (TOML)",
            "\u8bbf\u95ee\u6388\u6743 / \u4e00\u6b21\u6027\u94fe\u63a5",
            "\u5347\u7ea7\u5efa\u7ad9\u53cc\u96a7\u9053 (308)",
            "\u8bbe\u4e3a\u81ea\u542f",
            "\u7f16\u8f91\u914d\u7f6e",
            "\u7981\u7528\u96a7\u9053",
            "强制下线",
            "重新校准官方状态 / 重拉配置",
            "删除隧道"
        };
        final Runnable[] acts = {
            new Runnable() { @Override public void run() { menuPin(c); } },
            new Runnable() { @Override public void run() { menuDetail(c); } },
            new Runnable() { @Override public void run() { menuConfig(c); } },
            new Runnable() { @Override public void run() { menuShare(c); } },
            new Runnable() { @Override public void run() { menuUpgrade(c); } },
            new Runnable() { @Override public void run() { menuAutostart(c); } },
            new Runnable() { @Override public void run() { menuEdit(c); } },
            new Runnable() { @Override public void run() { menuDisable(c); } },
            new Runnable() { @Override public void run() { menuForceOff(c); } },
            new Runnable() { @Override public void run() { recalibrate(c); } },
            new Runnable() { @Override public void run() { menuDelete(c); } }
        };
        for (int i = 0; i < items.length; i++) {
            TextView t = new TextView(this);
            t.setText(items[i]); t.setTextSize(14);
            t.setTextColor(items[i].contains("删除") || items[i].contains("下线")
                    || items[i].contains("禁用") ? 0xFFCC4455 : TEXT);
            t.setPadding(dp(15), dp(10), dp(15), dp(10));
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            GradientDrawable ig = new GradientDrawable();
            ig.setColor(0x00000000); ig.setCornerRadius(dp(10));
            t.setBackground(ig);
            final int idx = i;
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (tunnelPopup != null) tunnelPopup.dismiss(); } catch (Throwable ignored) {}
                    try { acts[idx].run(); } catch (Throwable ex) { toast("\u64cd\u4f5c\u5931\u8d25\uff1a" + ex.getMessage()); }
                }
            });
            inner.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
        }

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(false);
        int pm = net.lyu323.unified.Theme.navMaterial(this);
        if (pm != 0) {
            sv.setBackground(glassCapsule(18f, pm == 2,
                    (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(this) / 100f)));
        } else {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(CARD); bg.setCornerRadius(dp(18)); bg.setStroke(1, LINE);
            sv.setBackground(bg);
        }
        sv.addView(inner, new ScrollView.LayoutParams(MATCH, WRAP));

        // 先量自然高度，再按锚点上下可用空间决定展开方向与窗口高度
        int W = dp(246);
        sv.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                   View.MeasureSpec.UNSPECIFIED);
        int natural = sv.getMeasuredHeight();
        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);
        int scrW = getResources().getDisplayMetrics().widthPixels;
        int scrH = getResources().getDisplayMetrics().heightPixels;
        int below = scrH - (loc[1] + anchor.getHeight()) - dp(14);
        int above = loc[1] - dp(14);
        boolean down = below >= above;
        int avail = Math.max(dp(190), down ? below : above);
        final int H = Math.max(dp(190), Math.min(natural, avail));

        int x = loc[0] + anchor.getWidth() - W;
        if (x < dp(12)) x = dp(12);
        if (x > scrW - W - dp(12)) x = scrW - W - dp(12);
        final int y = down ? loc[1] + anchor.getHeight() - dp(2)
                           : Math.max(dp(12), loc[1] - H + dp(2));

        PopupWindow pw = new PopupWindow(sv, W, H, true);
        pw.setOutsideTouchable(true);
        pw.setFocusable(true);
        pw.setBackgroundDrawable(new ColorDrawable(0));
        pw.setElevation(dp(12));
        pw.setAnimationStyle(0);
        pw.setOnDismissListener(new PopupWindow.OnDismissListener() {
            @Override public void onDismiss() { tunnelPopup = null; }
        });
        try { pw.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y); }
        catch (Throwable t) { toast("\u65e0\u6cd5\u5c55\u5f00\u83dc\u5355\uff1a" + t.getMessage()); return; }
        tunnelPopup = pw;
    }

    /** 置顶切换：最多 3 条，第 4 条进来把最早那条降回普通列表，并弹详细提示。 */
    private void menuPin(final Card c) {
        java.util.ArrayList<String> cur = pinnedKeys();
        String k = pinKeyOf(c);
        net.lyu323.unified.PinnedStore.Result r =
                net.lyu323.unified.PinnedStore.toggle(cur, k);
        sp.edit().putString("pinnedTunnels", net.lyu323.unified.PinnedStore.encode(r.list)).commit();
        renderTunnelCards();
        String notice = net.lyu323.unified.PinnedStore.notice(r);
        logEx("置顶", "I", notice.replace("\n", "  ·  "));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView nv = sub(notice, 12);
        nv.setSingleLine(false); nv.setLineSpacing(4f, 1.15f);
        nv.setTextColor(TEXT);
        body.addView(nv, lp(0, 2));
        body.addView(hair(8));
        body.addView(sub("置顶隧道始终排在列表最前，按置顶先后排序；"
                + "取消置顶或隧道被删除后自动回到普通列表。", 10), lp(0, 6));
        View ok = btn("知道了", true, new View.OnClickListener() {
            @Override public void onClick(View v) { /* cardDialog 自带关闭 */ }
        });
        final AlertDialog[] hd = new AlertDialog[1];
        hd[0] = cardDialog(r.cancelled.length() > 0 ? "已取消置顶" : "隧道置顶已更新",
                "最多 3 条  ·  " + net.lyu323.unified.PinnedStore.label(k), body, new View[]{ok});
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { try { hd[0].dismiss(); } catch (Throwable ignored) {} }
        });
        if (r.removed.length() > 0)
            darkToast("置顶已满，" + net.lyu323.unified.PinnedStore.label(r.removed) + " 已降回列表");
        else if (r.cancelled.length() > 0)
            toast("已取消置顶：" + net.lyu323.unified.PinnedStore.label(r.cancelled));
        else toast("已置顶 " + net.lyu323.unified.PinnedStore.label(k) + "（第 " + r.rank + "/3 条）");
    }

    private void menuDetail(Card c) { tunnelDetail(c); }

    private void menuConfig(final Card c) {
        final AlertDialog d = niceBuilder()
            .setTitle("\u542f\u52a8\u914d\u7f6e \u00b7 " + c.title())
            .setMessage("\u6b63\u5728\u4ece\u5b98\u65b9\u83b7\u53d6\u8be5\u96a7\u9053\u914d\u7f6e\u2026")
            .setPositiveButton("\u590d\u5236", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface x, int w) {
                    CharSequence m = ((AlertDialog) x).findViewById(android.R.id.message) instanceof TextView
                            ? ((TextView) ((AlertDialog) x).findViewById(android.R.id.message)).getText() : "";
                    copy(m.toString()); toast("\u5df2\u590d\u5236\u914d\u7f6e");
                }
            }).setNegativeButton("\u5173\u95ed", null).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final String text = fetchMenuConfig(c);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        try {
                            String show = text.length() > 3000 ? text.substring(0, 3000) + "\n\u2026" : text;
                            d.setMessage(show);
                        } catch (Throwable ignored) {}
                    }
                });
            }
        }, "menu-config").start();
    }

    /** 真链接：域名来自官方 dorp，端口型给 节点:端口；不编造服务端一次性链接。 */
    private void menuShare(final Card c) {
        String dom = c.domain;
        boolean dot = dom.indexOf('.') > 0;
        final String link = dot ? "https://" + dom
                : (dom.length() > 0 ? (c.node.length() > 0 ? c.node + ":" + dom : dom) : "");
        String msg = link.length() > 0
                ? "\u94fe\u63a5\uff1a" + link
                  + "\n\n\u6765\u6e90\uff1a\u5b98\u65b9 /tunnel \u7684 dorp \u5b57\u6bb5"
                  + "\n\u8bf4\u660e\uff1a\u5b98\u65b9\u65e0\u300c\u4e00\u6b21\u6027\u6388\u6743\u94fe\u63a5\u300d\u516c\u5f00\u63a5\u53e3\uff0c\u6b64\u5904\u53ea\u5206\u4eab\u771f\u5b9e\u8fde\u63a5\u5730\u5740"
                : "\u8be5\u96a7\u9053\u5b98\u65b9\u672a\u8fd4\u56de\u8fde\u63a5\u5730\u5740\uff0c\u65e0\u6cd5\u751f\u6210\u94fe\u63a5\uff08\u4e0d\u7f16\u5047\u5730\u5740\uff09";
        AlertDialog.Builder b = niceBuilder()
            .setTitle("\u8bbf\u95ee\u6388\u6743 / \u4e00\u6b21\u6027\u94fe\u63a5 \u00b7 " + c.title())
            .setMessage(msg)
            .setNegativeButton("\u5173\u95ed", null);
        if (link.length() > 0) {
            b.setPositiveButton("\u590d\u5236\u94fe\u63a5", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface x, int w) { copy(link); toast("\u5df2\u590d\u5236"); }
            });
            b.setNeutralButton("\u6253\u5f00", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface x, int w) { openUrl(link); }
            });
        }
        b.show();
    }

    /** 不假装升级成功：统一卡片弹窗，字段用 KV 行，说明单独做柔和提示块。 */
    private void menuUpgrade(final Card c) {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(kv("来源", "ChmlFrp 官方 /tunnel"), lp(0, 2));
        if (c.id.length() > 0) body.addView(kv("隧道 ID", c.id), lp(0, 2));
        body.addView(kv("名称", c.name), lp(0, 2));
        if (c.type.length() > 0) body.addView(kv("类型", c.type.toUpperCase()), lp(0, 2));
        if (c.node.length() > 0) body.addView(kv("节点", c.node), lp(0, 2));
        if (c.domain.length() > 0) body.addView(kv("连接", c.domain), lp(0, 2));
        if (c.extra.length() > 0) body.addView(kv("本地", c.extra), lp(0, 2));
        body.addView(kv("官方状态", c.official.length() > 0 ? c.official : "未返回"), lp(0, 2));
        body.addView(kv("本机状态", runningLabel(c)), lp(0, 2));
        body.addView(hair(8));
        TextView note = sub("官方无「升级建站双隧道」公开接口，请前往面板操作。"
                + "这里只展示官方 /tunnel 的真实字段，不会假装升级成功。", 11);
        note.setSingleLine(false); note.setLineSpacing(3f, 1.12f);
        note.setTextColor(ACCENT);
        note.setPadding(dp(11), dp(9), dp(11), dp(9));
        GradientDrawable ng = new GradientDrawable();
        ng.setColor(TINT); ng.setCornerRadius(dp(11)); ng.setStroke(1, PINK);
        note.setBackground(ng);
        body.addView(note, lp(0, 8));
        final AlertDialog[] hd = new AlertDialog[1];
        View panel = btn("前往官方面板", true, null);
        panel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { hd[0].dismiss(); } catch (Throwable ignored) {}
                menuEdit(c);
            }
        });
        View close = btn("关闭", false, null);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { try { hd[0].dismiss(); } catch (Throwable ignored) {} }
        });
        hd[0] = cardDialog("升级建站双隧道 (308)",
                c.title() + "  ·  官方真实字段", body, new View[]{panel, close});
    }

    private void menuAutostart(final Card c) {
        String k = markKey(c, "autostart");
        boolean on = !sp.getBoolean(k, false);
        sp.edit().putBoolean(k, on).commit();
        renderTunnelCards();
        toast(on ? "\u5df2\u8bbe\u4e3a\u81ea\u542f\uff1a" + c.name + "\uff08\u4e0b\u6b21\u51b7\u542f\u52a8\u81ea\u52a8\u62c9\u8d77\uff09"
                 : "\u5df2\u53d6\u6d88\u81ea\u542f\uff1a" + c.name);
    }

    private void menuEdit(final Card c) { openPanel(); }

    private void menuDisable(final Card c) {
        String k = markKey(c, "disabled");
        boolean on = !sp.getBoolean(k, false);
        sp.edit().putBoolean(k, on).commit();
        renderTunnelCards();
        toast(on ? "\u5df2\u7981\u7528\uff1a" + c.name + "\uff08\u70b9\u542f\u52a8\u53ef\u6062\u590d\uff09" : "\u5df2\u6062\u590d\uff1a" + c.name);
    }

    private void menuForceOff(final Card c) {
        String r = forceOff(c);
        renderTunnelCards();
        toast(r);
        log("\u5f3a\u5236\u4e0b\u7ebf " + c.title() + "\uff1a" + r);
    }

    /** 官方 v2 /delete_tunnel 文档标注「开发中，暂时无法使用」，绝不假装已删服务端数据。 */
    private void menuDelete(final Card c) {
        niceBuilder()
            .setTitle("\u5220\u9664\u96a7\u9053 \u00b7 " + c.title())
            .setMessage("\u5b98\u65b9 v2 /delete_tunnel \u63a5\u53e3\u6587\u6863\u6807\u6ce8\u300c\u5f00\u53d1\u4e2d\u3001\u6682\u65f6\u65e0\u6cd5\u4f7f\u7528\u300d\uff0c\n"
                    + "App \u4e0d\u4f1a\u5047\u88c5\u5df2\u5220\u9664\u670d\u52a1\u5668\u6570\u636e\u3002\n\n"
                    + "\u53ef\u524d\u5f80\u5b98\u65b9\u9762\u677f\u5220\u9664\uff0c\u6216\u4ec5\u4ece\u672c\u673a\u5217\u8868\u79fb\u9664\u3002")
            .setPositiveButton("\u524d\u5f80\u5b98\u65b9\u9762\u677f", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface x, int w) { menuEdit(c); }
            })
            .setNeutralButton("\u4ec5\u79fb\u9664\u672c\u673c\u5217\u8868", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface x, int w) {
                    cards.remove(c);
                    java.util.ArrayList<String> pk = pinnedKeys();
                    if (pk.remove(pinKeyOf(c)))
                        sp.edit().putString("pinnedTunnels",
                                net.lyu323.unified.PinnedStore.encode(pk)).commit();
                    renderTunnelCards();
                    toast("\u5df2\u4ece\u672c\u673a\u5217\u8868\u79fb\u9664\uff08\u670d\u52a1\u5668\u6570\u636e\u4ecd\u5728\uff09");
                }
            })
            .setNegativeButton("\u53d6\u6d88", null).show();
    }

    private String menuConfigText(String r) {
        try {
            org.json.JSONObject o = objOf(r);
            if (o != null) {
                Object d = o.opt("data");
                if (d instanceof String && ((String) d).length() > 10) return (String) d;
                if (d instanceof org.json.JSONObject) {
                    org.json.JSONObject q = (org.json.JSONObject) d;
                    String v = pick(q, "config", "text", "ini", "toml", "content", "data");
                    if (v.length() > 10) return v;
                }
                String v = pick(o, "config", "text", "ini", "toml", "content", "data");
                if (v.length() > 10) return v;
            }
        } catch (Throwable ignored) {}
        return r;
    }


    private String fetchMenuConfig(Card c) {
        try {
            String t = token();
            if (t.length() == 0) return "\u672a\u767b\u5f55\uff0c\u65e0\u6cd5\u62c9\u53d6\u5b98\u65b9\u914d\u7f6e";
            if (c.node.length() == 0) return "\u5b98\u65b9\u672a\u8fd4\u56de\u8be5\u96a7\u9053\u7684\u6240\u5c5e\u8282\u70b9\uff0c\u65e0\u6cd5\u8c03 /tunnel_config";
            String r = net.lyu323.unified.chm.Net.request(net.lyu323.unified.chm.Net.configUrl(c.node, c.name), t, null);
            String v = menuConfigText(r);
            if (v.length() < 10) return "\u5b98\u65b9\u672a\u8fd4\u56de\u914d\u7f6e\u5185\u5bb9\uff1a" + r;
            return v;
        } catch (Throwable e) { return "\u5b98\u65b9\u62c9\u53d6\u5931\u8d25\uff1a" + e.getMessage(); }
    }

    private String forceOff(Card c) {

        try { stopChmAll(); } catch (Throwable ignored) {}
        boolean cleared = false;
        try {
            java.io.File f = net.lyu323.unified.chm.Config.current(this);
            cleared = f.exists() && f.delete();
        } catch (Throwable ignored) {}
        return "\u5df2\u505c\u6b62 ChmlFrp" + (cleared ? " \u5e76\u6e05\u9664\u672c\u673a current.conf" : "")
                + "\uff08\u5b98\u65b9\u65e0\u516c\u5f00\u5f3a\u5236\u4e0b\u7ebf\u63a5\u53e5\uff09";
    }


    private void openUrl(String u) {
        try {
            if (!u.startsWith("http")) u = "http://" + u;
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
        } catch (Throwable t) { toast("\u65e0\u6cd5\u6253\u5f00\u5730\u5740"); }
    }
    private void copy(String s) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("launcher", s));
        } catch (Throwable ignored) {}
    }

    /** 图2 那种深色底部提示，不挡 Dock。 */
    private void darkToast(String s) {
        try {
            darkToastV.setText(s); darkToastV.setVisibility(View.VISIBLE);
            darkToastV.setAlpha(0f); darkToastV.animate().alpha(1f).setDuration(160).start();
            h.removeCallbacks(hideToast); h.postDelayed(hideToast, 2600);
        } catch (Throwable ignored) { toast(s); }
    }
    private final Runnable hideToast = new Runnable() {
        @Override public void run() {
            try {
                darkToastV.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
                    @Override public void run() { darkToastV.setVisibility(View.GONE); }
                }).start();
            } catch (Throwable ignored) {}
        }
    };

    // ================================================================ ② 节点页（图5）
    private void fillNodePage(LinearLayout box) {
        box.addView(title("\u8282\u70b9\u76d1\u63a7", 22, true), lp(0, 0));
        box.addView(hair(12));

        nodeStatsV = new LinearLayout(this);
        nodeStatsV.setOrientation(LinearLayout.VERTICAL);
        box.addView(nodeStatsV, lp(0, 12));
        nodeFlowV = new LinearLayout(this);
        nodeFlowV.setOrientation(LinearLayout.HORIZONTAL);
        box.addView(nodeFlowV, lp(0, 8));

        box.addView(nodeSearchBox(), lp(0, 12));

        LinearLayout flt = row(null);
        flt.setGravity(Gravity.CENTER_VERTICAL);
        View c1 = nodeCheck("\u4ec5\u5728\u7ebf", 1);
        flt.addView(c1, new LinearLayout.LayoutParams(0, WRAP, 1));
        View c2 = nodeCheck("\u672a\u8fc7\u8f7d", 2);
        flt.addView(c2, new LinearLayout.LayoutParams(0, WRAP, 1));
        flt.addView(nodeSegment(), new LinearLayout.LayoutParams(0, WRAP, 2));
        box.addView(flt, new LinearLayout.LayoutParams(MATCH, WRAP));

        nodeCountV = title("\u8282\u70b9\u5217\u8868 (0)", 14, true);
        nodeCountV.setTextColor(ACCENT);
        box.addView(nodeSrcSegment(), lp(0, 12));
        box.addView(nodeCountV, lp(0, 14));
        nodeListV = new LinearLayout(this);
        nodeListV.setOrientation(LinearLayout.VERTICAL);
        box.addView(nodeListV, lp(0, 10));
        renderNodeStats();
        renderNodeCards();
    }

    /** 参考图：放大镜 + 无边框输入的整体圆角搜索框，底色跟随主题。 */
    private View nodeSearchBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(13), dp(3), dp(13), dp(3));
        GradientDrawable bg2 = new GradientDrawable();
        int nm = net.lyu323.unified.Theme.navMaterial(this);
        if (nm != 0) {
            box.setBackground(glassCapsule(22f, nm == 2,
                    (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(this) / 100f)));
        } else {
            bg2.setColor(SOFT); bg2.setCornerRadius(dp(14)); bg2.setStroke(1, LINE);
            box.setBackground(bg2);
        }
        if (nm != 0) {
            box.addView(new GlassIcon(this, 0), new LinearLayout.LayoutParams(dp(20), dp(20)));
            View gap = new View(this);
            gap.setLayoutParams(new LinearLayout.LayoutParams(dp(9), 1));
            box.addView(gap);
        } else {
            TextView ic = new TextView(this);
            ic.setText("\u2315"); ic.setTextSize(20); ic.setTextColor(ACCENT);
            ic.setIncludeFontPadding(false);
            ic.setPadding(0, 0, dp(9), 0);
            box.addView(ic, new LinearLayout.LayoutParams(WRAP, WRAP));
        }
        nodeSearchV = new EditText(this);
        nodeSearchV.setHint("\u641c\u7d22\u8282\u70b9\u540d\u79f0\u6216 ID\u2026");
        nodeSearchV.setTextSize(13); nodeSearchV.setTextColor(TEXT);
        nodeSearchV.setHintTextColor(MUTED);
        nodeSearchV.setSingleLine(true);
        nodeSearchV.setBackgroundColor(Color.TRANSPARENT);
        nodeSearchV.setPadding(dp(2), dp(10), dp(2), dp(10));
        nodeSearchV.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
            @Override public void onTextChanged(CharSequence a, int b, int c, int d) {}
            @Override public void afterTextChanged(Editable e) {
                nodeQuery = e.toString().trim(); renderNodeCards();
            }
        });
        box.addView(nodeSearchV, new LinearLayout.LayoutParams(0, WRAP, 1));
        if (nm != 0) box.addView(new GlassIcon(this, 1),
                new LinearLayout.LayoutParams(dp(20), dp(20)));
        return box;
    }

    /** 节点来源分段：全部 / CHM / MEF / SAK，三引擎节点各自可单看。 */
    private View nodeSrcSegment() {
        LinearLayout r = row(null);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(SOFT); sg.setCornerRadius(dp(12)); sg.setStroke(1, LINE);
        seg.setBackground(sg);
        nsegAllV = segText("\u5168\u90e8", nodeSrcFilter == 0);
        nsegChmV = segText("CHM", nodeSrcFilter == 1);
        nsegMefV = segText("MEF", nodeSrcFilter == 2);
        nsegSakV = segText("SAK", nodeSrcFilter == 3);
        seg.addView(nsegAllV); seg.addView(nsegChmV); seg.addView(nsegMefV);
        seg.addView(nsegSakV);
        View.OnClickListener l = new View.OnClickListener() {
            @Override public void onClick(View v) {
                int f = v == nsegAllV ? 0 : v == nsegChmV ? 1 : v == nsegMefV ? 2 : 3;
                if (f == nodeSrcFilter) return;
                nodeSrcFilter = f;
                paintSeg(nsegAllV, f == 0); paintSeg(nsegChmV, f == 1);
                paintSeg(nsegMefV, f == 2); paintSeg(nsegSakV, f == 3);
                renderNodeCards();
            }
        };
        nsegAllV.setOnClickListener(l); nsegChmV.setOnClickListener(l);
        nsegMefV.setOnClickListener(l); nsegSakV.setOnClickListener(l);
        r.addView(seg);
        TextView hint = sub("\u70b9\u9009 MEF \u53ef\u5355\u770b ME Frp \u8282\u70b9", 10);
        hint.setPadding(dp(10), 0, 0, 0);
        r.addView(hint, new LinearLayout.LayoutParams(0, WRAP, 1));
        return r;
    }

    /** 自绘复选框：不引第三方控件、不用 emoji。 */
    private View nodeCheck(String label, final int kind) {
        LinearLayout r = row(null);
        r.setGravity(Gravity.CENTER_VERTICAL);
        final View box = new View(this);
        box.setLayoutParams(new LinearLayout.LayoutParams(dp(14), dp(14)));
        if (kind == 1) onlineBoxV = box; else overloadBoxV = box;
        paintCheck(box, kind == 1 ? nodeOnlyOnline : nodeNotOverload);
        TextView t = sub(label, 11);
        t.setPadding(dp(7), 0, 0, 0);
        r.addView(box); r.addView(t);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (kind == 1) nodeOnlyOnline = !nodeOnlyOnline; else nodeNotOverload = !nodeNotOverload;
                paintCheck(box, kind == 1 ? nodeOnlyOnline : nodeNotOverload);
                renderNodeCards();
            }
        });
        return r;
    }
    private void paintCheck(View v, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? ACCENT : 0x00000000);
        g.setCornerRadius(dp(3)); g.setStroke(1, on ? ACCENT : LINE);
        v.setBackground(g);
    }
    /** 简略 / 详细 分段控件。 */
    private View nodeSegment() {
        LinearLayout r = row(null);
        r.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(SOFT); sg.setCornerRadius(dp(12)); sg.setStroke(1, LINE);
        seg.setBackground(sg);
        briefV = segText("\u7b80\u7565", !nodeDetailed);
        detailV = segText("\u8be6\u7ec6", nodeDetailed);
        seg.addView(briefV); seg.addView(detailV);
        briefV.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setNodeDetailed(false); }
        });
        detailV.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setNodeDetailed(true); }
        });
        r.addView(seg, new LinearLayout.LayoutParams(WRAP, WRAP));
        return r;
    }
    private TextView segText(String s, boolean on) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(11); t.setGravity(Gravity.CENTER);
        t.setTextColor(on ? ACCENT_DEEP : MUTED);
        t.setPadding(dp(13), dp(6), dp(13), dp(6));
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? SEL_CHIP : 0x00000000); g.setCornerRadius(dp(11));
        t.setBackground(g);
        return t;
    }
    private void setNodeDetailed(boolean on) {
        nodeDetailed = on;
        paintSeg(briefV, !on); paintSeg(detailV, on);
        renderNodeCards();
        if (on) pullNodeInfos();
    }
    private void paintSeg(TextView t, boolean on) {
        if (t == null) return;
        t.setTextColor(on ? ACCENT_DEEP : MUTED);
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? SEL_CHIP : 0x00000000); g.setCornerRadius(dp(11));
        t.setBackground(g);
    }

    /** 官方 /nodeinfo 采到的真值落盘：离线/采集超时/非会员 VIP 节点也能显示上次真实指标。 */
    private org.json.JSONObject nodeCacheAll() {
        try { return new org.json.JSONObject(sp.getString("nodeinfo_cache", "{}")); }
        catch (Throwable t) { return new org.json.JSONObject(); }
    }
    private void saveNodeCache(String name, org.json.JSONObject v) {
        try {
            org.json.JSONObject all = nodeCacheAll();
            all.put(name, v);
            sp.edit().putString("nodeinfo_cache", all.toString()).commit();
        } catch (Throwable ignored) {}
    }
    private void applyNodeCache(NodeCard n, org.json.JSONObject q) {
        if (q == null) return;
        n.state = q.optString("state", n.state);
        n.load = q.optString("load", n.load);
        n.load1 = q.optString("load1", ""); n.load5 = q.optString("load5", ""); n.load15 = q.optString("load15", "");
        n.bwPct = q.optString("bwPct", ""); n.cpuPct = q.optString("cpuPct", "");
        n.memPct = q.optString("memPct", ""); n.ioPct = q.optString("ioPct", "");
        n.connRate = q.optString("connRate", ""); n.ctrlTime = q.optString("ctrlTime", "");
        n.ver = q.optString("ver", ""); n.cores = q.optString("cores", "");
        n.ip = q.optString("ip", ""); n.trafficOut = q.optString("trafficOut", "");
        n.uptime = q.optString("uptime", ""); n.connCount = q.optString("connCount", "");
        n.tunnelCount = q.optString("tunnelCount", "");
        n.nodeIn = q.optString("nodeIn", ""); n.nodeOut = q.optString("nodeOut", "");
        n.collectState = q.optString("collectState", "");
    }

    /** 按节点名聚合官方 /tunnel 的真实今日流量、隧道数、连接数。 */
    private String nodeToday(NodeCard n) {
        String in = n.nodeIn.length() > 0 ? n.nodeIn : n.todayIn;
        String out = n.nodeOut.length() > 0 ? n.nodeOut : n.todayOut;
        if (in.length() == 0 && out.length() == 0) return "";
        return "\u5165 " + (in.length() > 0 ? in : "0 B")
                + "  /  \u51fa " + (out.length() > 0 ? out : "0 B");
    }
    private void aggregateNodeStats() {
        for (int i = 0; i < nodes.size(); i++) {
            NodeCard n = nodes.get(i);
            long in = 0, out = 0, conns = 0; int cnt = 0;
            for (int k = 0; k < cards.size(); k++) {
                Card c = cards.get(k);
                if (c.raw == null || !c.src.equals(n.src)) continue;
                String nd = "MEF".equals(n.src) ? pick(c.raw, "nodeName", "node", "nodename")
                        : pick(c.raw, "node", "nodename");
                if (!n.name.equals(nd)) continue;
                cnt++;
                in += flowNum(pick(c.raw, "today_traffic_in"));
                out += flowNum(pick(c.raw, "today_traffic_out"));
                conns += flowNum(pick(c.raw, "cur_conns", "connections"));
            }
            if (cnt > 0) {
                if (n.tunnelCount.length() == 0) n.tunnelCount = String.valueOf(cnt);
                if (n.connCount.length() == 0) n.connCount = String.valueOf(conns);
                n.todayIn = humanBytes(String.valueOf(in));
                n.todayOut = humanBytes(String.valueOf(out));
            }
        }
    }

    /** 统计卡里的真实聚合：节点数来自 /node，隧道/连接/流量来自 /tunnel 原始字段。 */
    /** v5.7.0：参考图重排 —— 2 列 x 3 行等宽统计卡，不再一大三小错位堆叠。 */
    private void renderNodeStats() {
        if (nodeStatsV == null) return;
        nodeStatsV.removeAllViews();
        if (nodeFlowV != null) nodeFlowV.removeAllViews();
        int total = nodes.size(), checked = 0, online = 0;
        for (int i = 0; i < nodes.size(); i++) {
            NodeCard n = nodes.get(i);
            if (n.state.length() > 0) {
                checked++;
                if ("\u5728\u7ebf".equals(n.state)) online++;
            }
        }
        int myTunnels = 0, runningTunnels = 0;
        final String[] REG = net.lyu323.unified.engine.EngineRegistry.ids();
        int[] per = new int[REG.length], perRun = new int[REG.length];
        long conns = 0, tin = 0, tout = 0;
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            myTunnels++;
            int ix = 0;
            for (int e = 0; e < REG.length; e++) if (REG[e].equals(c.src)) { ix = e; break; }
            per[ix]++;
            if (c.running || c.official.contains("\u5728\u7ebf")) {
                runningTunnels++; perRun[ix]++;
            }
            if (c.raw == null) continue;
            try { conns += Long.parseLong(pick(c.raw, "cur_conns", "connections")); } catch (Throwable ignored) {}
            try { tin += Long.parseLong(pick(c.raw, "today_traffic_in")); } catch (Throwable ignored) {}
            try { tout += Long.parseLong(pick(c.raw, "today_traffic_out")); } catch (Throwable ignored) {}
        }
        StringBuilder runBy = new StringBuilder(), allBy = new StringBuilder();
        for (int e = 0; e < REG.length; e++) {
            if (per[e] == 0 && perRun[e] == 0) continue;
            if (allBy.length() > 0) allBy.append("  \u00b7  ");
            allBy.append(net.lyu323.unified.engine.EngineRegistry.shortName(REG[e]))
                 .append(' ').append(per[e]);
            if (runBy.length() > 0) runBy.append("  \u00b7  ");
            runBy.append(net.lyu323.unified.engine.EngineRegistry.shortName(REG[e]))
                 .append(' ').append(perRun[e]);
        }
        String[][] cells = {
            {"\u8282\u70b9\u603b\u6570", String.valueOf(total),
             checked > 0 ? "\u5df2\u68c0\u6d4b\u5728\u7ebf " + online + " / " + checked : "\u5f85\u68c0\u6d4b", "1"},
            {"\u8fd0\u884c\u4e2d", String.valueOf(runningTunnels), runBy.toString(), "0"},
            {"\u5f53\u524d\u8fde\u63a5", String.valueOf(conns), "", "0"},
            {"\u6211\u7684\u96a7\u9053", String.valueOf(myTunnels), allBy.toString(), "0"},
            {"\u4eca\u65e5\u5165\u7ad9\u6d41\u91cf", humanBytes(String.valueOf(tin)), "\u2193", "0"},
            {"\u4eca\u65e5\u51fa\u7ad9\u6d41\u91cf", humanBytes(String.valueOf(tout)), "\u2191", "0"},
        };
        for (int r = 0; r < 3; r++) {
            LinearLayout line = row(null);
            for (int k = 0; k < 2; k++) {
                String[] cell = cells[r * 2 + k];
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1);
                if (k == 1) p.leftMargin = dp(8);
                line.addView(statCard(cell[0], cell[1], cell[2], "1".equals(cell[3])), p);
            }
            nodeStatsV.addView(line, new LinearLayout.LayoutParams(MATCH, WRAP));
            if (r < 2) {
                View gap = new View(this);
                gap.setLayoutParams(new LinearLayout.LayoutParams(MATCH, dp(8)));
                nodeStatsV.addView(gap);
            }
        }
    }

    /** 参考图风格：小标签 + 大数字（可带上下行箭头），主卡用主题浅底。 */
    private View statCard(String label, String value, String extra, boolean big) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(big ? PINK : CARD);
        g.setCornerRadius(dp(16)); g.setStroke(1, big ? PINK : LINE);
        c.setBackground(g);
        if (big) {
            TextView tick = new TextView(this);
            tick.setText("\u2713"); tick.setTextSize(13); tick.setTextColor(Color.WHITE);
            tick.setGravity(Gravity.CENTER);
            GradientDrawable tg = new GradientDrawable();
            tg.setColor(ACCENT); tg.setCornerRadius(dp(13));
            tick.setBackground(tg);
            c.addView(tick, new LinearLayout.LayoutParams(dp(24), dp(24)));
            c.addView(sub(label, 11), lp(0, 10));
        } else {
            c.addView(sub(label, 11), lp(0, 0));
        }
        boolean arrow = "\u2193".equals(extra) || "\u2191".equals(extra);
        LinearLayout vr = row(null);
        vr.setGravity(Gravity.CENTER_VERTICAL);
        if (arrow) {
            TextView ar = new TextView(this);
            ar.setText(extra); ar.setTextSize(18); ar.setTextColor(ACCENT);
            ar.setIncludeFontPadding(false);
            ar.setPadding(0, 0, dp(7), 0);
            vr.addView(ar, new LinearLayout.LayoutParams(WRAP, WRAP));
        }
        TextView v = title(value, big ? 24 : 20, true);
        v.setTextColor(big ? ACCENT_DEEP : TEXT);
        v.setSingleLine(true); v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        vr.addView(v, new LinearLayout.LayoutParams(0, WRAP, 1));
        c.addView(vr, lp(0, 4));
        if (!arrow && extra.length() > 0) c.addView(sub(extra, 10), lp(0, 3));
        return c;
    }

    private boolean nodeVisible(NodeCard n) {
        if (nodeSrcFilter == 1 && !"CHM".equals(n.src)) return false;
        if (nodeSrcFilter == 2 && !"MEF".equals(n.src)) return false;
        if (nodeSrcFilter == 3 && !"SAK".equals(n.src)) return false;
        if (nodeQuery.length() > 0 && !(n.name + " " + n.id + " " + n.area)
                .toLowerCase().contains(nodeQuery.toLowerCase())) return false;
        if (nodeOnlyOnline && !"\u5728\u7ebf".equals(n.state)) return false;
        if (nodeNotOverload && n.load.length() > 0) {
            try { if (Double.parseDouble(n.load) > 80) return false; } catch (Throwable ignored) {}
        }
        return true;
    }

    /** v5.9.0：节点列表分批注水。73 张卡不再一帧内全建，首屏 10 张、其余按帧追加。 */
    private void renderNodeCards() {
        if (nodeListV == null) return;
        // 签名层：节点数据 / 筛选 / 详细模式 / 外观代际任一变化才重来
        StringBuilder sg = new StringBuilder().append(themeStamp).append('|')
                .append(nodeQuery).append('|').append(nodeOnlyOnline).append('|')
                .append(nodeNotOverload).append('|').append(nodeDetailed).append('|')
                .append(nodeSrcFilter).append('|').append(nodes.size()).append('|');
        for (int i = 0; i < nodes.size(); i++) sg.append(nodes.get(i).sig()).append('\n');
        long sig = sg.toString().hashCode() * 31L + nodes.size();
        if (sig == nodeSig && nodeListV.getChildCount() > 0) { finishRefresh(); return; }
        nodeSig = sig;
        nodeListV.removeAllViews();
        aggregateNodeStats();
        renderNodeStats();
        final java.util.ArrayList<NodeCard> vis = new java.util.ArrayList<NodeCard>();
        for (int i = 0; i < nodes.size(); i++) {
            NodeCard n = nodes.get(i);
            if (nodeVisible(n)) vis.add(n);
        }
        if (nodeCountV != null) {
            String suffix = nodeSrcFilter == 1 ? " \u00b7 CHM" : nodeSrcFilter == 2 ? " \u00b7 MEF" : "";
            nodeCountV.setText("\u8282\u70b9\u5217\u8868 (" + vis.size() + ")" + suffix);
        }
        if (vis.isEmpty()) {
            String why;
            if (nodeSrcFilter == 2 && !net.lyu323.unified.mef.MefStore.logged(this))
                why = "ME Frp \u672a\u767b\u5f55\uff0c\u8282\u70b9\u5217\u8868\u9700\u8981\u8bbf\u95ee\u5bc6\u94a5\u624d\u80fd\u62c9\u53d6";
            else if (nodeSrcFilter == 2)
                why = "ME Frp \u8282\u70b9\u6570\u636e\u672a\u5c31\u7eea\uff0c\u53ef\u4e0b\u62c9\u5237\u65b0\u91cd\u8bd5";
            else if (nodes.isEmpty())
                why = "\u5b98\u65b9\u672a\u8fd4\u56de\u8282\u70b9\u6570\u636e";
            else why = "\u5f53\u524d\u7b5b\u9009\u4e0b\u6ca1\u6709\u8282\u70b9";
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setPadding(dp(14), dp(12), dp(14), dp(12));
            GradientDrawable eg = new GradientDrawable();
            eg.setColor(CARD); eg.setCornerRadius(dp(14)); eg.setStroke(1, LINE);
            empty.setBackground(eg);
            empty.addView(sub(why, 12), lp(0, 0));
            if (nodeSrcFilter == 2 && !net.lyu323.unified.mef.MefStore.logged(this)) {
                empty.addView(sub("\u5b98\u65b9\u8282\u70b9\u63a5\u53e3\u9700 Bearer \u9274\u6743\uff0c\u767b\u5f55\u540e\u81ea\u52a8\u540c\u6b65", 10), lp(0, 6));
                empty.addView(btn("\u767b\u5f55 ME Frp", true, new View.OnClickListener() {
                    @Override public void onClick(View v) { mefLoginMethodsDialog(); }
                }), lp(0, 10));
            } else {
                empty.addView(btn("\u4e0b\u62c9\u5237\u65b0", true, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        lastMefPull = 0; lastPull = 0; pullRemote(true); toast("\u6b63\u5728\u5237\u65b0\u8282\u70b9");
                    }
                }), lp(0, 10));
            }
            nodeListV.addView(empty, lp(0, 4));
            finishRefresh();
            return;
        }
        final int epoch = ++nodeEpoch;
        final int[] cur = {0};
        final Runnable[] batch = new Runnable[1];
        batch[0] = new Runnable() {
            @Override public void run() {
                if (epoch != nodeEpoch || nodeListV == null) return;
                int end = Math.min(cur[0] + NODE_BATCH, vis.size());
                for (int i = cur[0]; i < end; i++) {
                    final NodeCard n = vis.get(i);
                    LinearLayout card = new LinearLayout(UnifiedActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(14), dp(12), dp(14), dp(12));
                    GradientDrawable g = new GradientDrawable();
                    g.setColor(CARD); g.setCornerRadius(dp(15)); g.setStroke(1, LINE);
                    card.setBackground(g);

                    LinearLayout head = row(null);
                    head.setGravity(Gravity.CENTER_VERTICAL);
                    String h = (n.id.length() > 0 ? "#" + n.id + "  " : "")
                            + (n.name.length() > 0 ? n.name : "\u8282\u70b9");
                    TextView ht = title(h, 16, true);
                    ht.setTextColor(ACCENT);
                    ht.setSingleLine(true); ht.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    head.addView(ht, new LinearLayout.LayoutParams(0, WRAP, 1));
                    if (n.state.length() > 0) {
                        TextView st = title(n.state, 13, false);
                        st.setTextColor("\u79bb\u7ebf".equals(n.state) ? STATE_ERR : STATE_OK);
                        head.addView(st, new LinearLayout.LayoutParams(WRAP, WRAP));
                    }
                    TextView tg = chip(n.src);
                    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(WRAP, WRAP);
                    tp.leftMargin = dp(8); head.addView(tg, tp);
                    card.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));
                    // 引擎色条：节点来自哪个引擎一眼可辨，绿/青主题下也不会和状态色糊在一起
                    if (net.lyu323.unified.Theme.engineColor(UnifiedActivity.this)) {
                        View bar = new View(UnifiedActivity.this);
                        bar.setBackgroundColor("MEF".equals(n.src) ? ENGINE_MEF
                                : "SAK".equals(n.src) ? ENGINE_SAK : ENGINE_CHM);
                        card.addView(bar, new LinearLayout.LayoutParams(MATCH, dp(2)));
                    }
                    StringBuilder mm = new StringBuilder();
                    if (n.tunnelCount.length() > 0) mm.append("\u96a7\u9053 ").append(n.tunnelCount);
                    if (n.connCount.length() > 0)
                        mm.append(mm.length() > 0 ? "  \u00b7  " : "").append("\u8fde\u63a5 ").append(n.connCount);
                    if (n.load.length() > 0)
                        mm.append(mm.length() > 0 ? "  \u00b7  " : "").append(n.load).append("% \u8d1f\u8f7d");
                    if ("\u79bb\u7ebf".equals(n.state))
                        mm.append(mm.length() > 0 ? "  \u00b7  " : "").append("\u79bb\u7ebf");
                    if (mm.length() > 0) card.addView(sub(mm.toString(), 11), lp(0, 9));
                    if (n.area.length() > 0 || n.group.length() > 0) {
                        StringBuilder area = new StringBuilder();
                        if (n.area.length() > 0) area.append(n.area);
                        if (n.group.length() > 0)
                            area.append(area.length() > 0 ? "  \u00b7  " : "").append("\u7ec4 ").append(n.group);
                        card.addView(sub(area.toString(), 10), lp(0, 5));
                    }
                    if (n.load.length() > 0) {
                        int pct;
                        try { pct = (int) Double.parseDouble(n.load); } catch (Throwable t) { pct = -1; }
                        if (pct >= 0) card.addView(loadBar(pct), lp(0, 8));
                    }
                    card.addView(hair(8));
                    card.addView(kv("\u652f\u6301\u534f\u8bae", n.proto.length() > 0 ? n.proto : "\u672a\u77e5"));
                    card.addView(kv("\u8fd0\u884c\u65f6\u957f", n.uptime.length() > 0 ? n.uptime : "\u672a\u77e5"));
                    String today = nodeToday(n);
                    card.addView(kv("\u4eca\u65e5\u6d41\u91cf", today.length() > 0 ? today : "\u672a\u77e5"));
                    if (nodeDetailed) {
                        card.addView(kv("\u7248\u672c", n.ver.length() > 0 ? n.ver : "\u672a\u77e5"));
                        String loads = (n.load1.length() > 0 ? n.load1 : "\u2014") + " / "
                                + (n.load5.length() > 0 ? n.load5 : "\u2014") + " / "
                                + (n.load15.length() > 0 ? n.load15 : "\u2014");
                        card.addView(kv("Load 1m / 5m / 15m", loads));
                        String netx = (n.bwPct.length() > 0 ? n.bwPct : "\u672a\u77e5") + " / "
                                + (n.cpuPct.length() > 0 ? n.cpuPct : "\u672a\u77e5") + " / "
                                + (n.connCount.length() > 0 ? n.connCount : "\u672a\u77e5");
                        card.addView(kv("\u7f51\u7edc / CPU / \u8fde\u63a5", netx));
                        card.addView(kv("\u5185\u5b58 / I/O \u7b49\u5f85",
                                (n.memPct.length() > 0 ? n.memPct : "\u672a\u77e5") + " / "
                                        + (n.ioPct.length() > 0 ? n.ioPct : "\u672a\u77e5")));
                        if (n.connRate.length() > 0) card.addView(kv("\u65b0\u589e\u8fde\u63a5\u901f\u7387", n.connRate));
                        card.addView(kv("\u4e2d\u63a7\u63a5\u6536", n.ctrlTime.length() > 0 ? n.ctrlTime : "\u672a\u77e5"));
                        if (n.collectState.length() > 0 && !"\u6b63\u5e38".equals(n.collectState))
                            card.addView(kv("\u91c7\u96c6\u72b6\u6001", n.collectState));
                        if (n.cores.length() > 0) card.addView(kv("CPU \u6838\u5fc3", n.cores));
                        if (n.ip.length() > 0) card.addView(kv("\u8282\u70b9 IP", n.ip));
                        if (n.trafficOut.length() > 0) card.addView(kv("\u4f20\u51fa\u603b\u6d41\u91cf", n.trafficOut));
                    }
                    if (n.notes.length() > 0) card.addView(sub(n.notes, 10), lp(0, 8));
                    nodeListV.addView(card, lp(0, i == 0 ? 0 : 9));
                }
                cur[0] = end;
                try { applyGlobalGlass(nodeListV); } catch (Throwable ignored) {}
                finishRefresh();
                if (cur[0] < vis.size()) h.post(batch[0]);
            }
        };
        batch[0].run();  // 首屏同步出 10 张，剩余按帧追加
    }

    /** 详细模式：逐个向官方 /nodeinfo 取真实状态/负载，失败就跳过，绝不填假值。 */
    private void pullNodeInfos() {

        if (System.currentTimeMillis() - lastNodeInfo < 60000) return;
        lastNodeInfo = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override public void run() {
                final String t;
                try { t = token(); } catch (Throwable e) { return; }
                if (t.length() == 0) return;
                java.util.ArrayList<String> names = new java.util.ArrayList<String>();
                for (int i = 0; i < nodes.size() && names.size() < 40; i++)
                    if ("CHM".equals(nodes.get(i).src) && nodes.get(i).name.length() > 0)
                        names.add(nodes.get(i).name);
                for (int i = 0; i < names.size(); i++) {
                    final String nm = names.get(i);
                    try {
                        String url = net.lyu323.unified.chm.Net.API + "nodeinfo?token="
                                + java.net.URLEncoder.encode(t, "UTF-8")
                                + "&node=" + java.net.URLEncoder.encode(nm, "UTF-8");
                        String r = net.lyu323.unified.chm.Net.request(url, t, null);
                        org.json.JSONObject root = objOf(r);
                        if (root == null) continue;
                        org.json.JSONObject d = root.optJSONObject("data");
                        if (d == null) d = root;
                        org.json.JSONObject d2 = d.optJSONObject("data");
                        if (d2 != null) d = d2;
                        org.json.JSONObject src = d.optJSONObject("node_details");
                        if (src == null) src = d;
                        org.json.JSONArray sl = d.optJSONArray("status_list");
                        org.json.JSONObject last = (sl != null && sl.length() > 0)
                                ? sl.optJSONObject(sl.length() - 1) : null;
                        org.json.JSONObject prev = (sl != null && sl.length() > 1)
                                ? sl.optJSONObject(sl.length() - 2) : null;
                        if (last == null) last = src;

                        final String st = officialState(pick(d, "state", "status"));
                        final String load = pick(last, "bandwidth_usage_percent", "cpu_usage", "load1");
                        final String l1 = pick(src, "load1"), l5 = pick(src, "load5"), l15 = pick(src, "load15");
                        final String bwp = pick(last, "bandwidth_usage_percent", "upload_bandwidth");
                        final String cpup = pick(last, "cpu_usage");
                        final String mem = percentPair(last, src, "memory_used", "memory_total");
                        final String io = pick(last, "iowait", "io_wait", "iowait_percent");
                        final String rate = connRate(prev, last);
                        final String ctrl = beijingTime(pick(last, "timestamp"));
                        final String ver = pick(src, "version");
                        final String cores = pick(src, "num_cores");
                        final String ip = pick(src, "realIp", "ip");
                        final String out = humanBytes(pick(src, "total_traffic_out"));
                        final String nin = humanBytes(pick(src, "total_traffic_in", "today_traffic_in"));
                        final String nout = humanBytes(pick(src, "total_traffic_out", "today_traffic_out"));
                        final String upRaw = pick(src, "uptime", "uptime_str", "uptime_seconds");
                        final String up = uptimeText(upRaw);
                        String cc = pick(last, "cur_conns", "active_conn", "client_counts");
                        long prox = 0;
                        String[] pk = {"proxy_tcp", "proxy_udp", "proxy_http", "proxy_https"};
                        for (int q = 0; q < pk.length; q++) prox += flowNum(pick(last, pk[q]));
                        final String conns = cc;
                        final String tunnels = prox > 0 ? String.valueOf(prox) : "";
                        final String stateOk = "正常";
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                for (int k = 0; k < nodes.size(); k++) {
                                    NodeCard n = nodes.get(k);
                                    if (!"CHM".equals(n.src) || !n.name.equals(nm)) continue;
                                    if (st.length() > 0) n.state = st;
                                    if (load.length() > 0) n.load = load;
                                    if (l1.length() > 0) n.load1 = l1;
                                    if (l5.length() > 0) n.load5 = l5;
                                    if (l15.length() > 0) n.load15 = l15;
                                    if (bwp.length() > 0) n.bwPct = bwp;
                                    if (cpup.length() > 0) n.cpuPct = cpup;
                                    if (mem.length() > 0) n.memPct = mem;
                                    if (io.length() > 0) n.ioPct = io;
                                    if (rate.length() > 0) n.connRate = rate;
                                    if (ctrl.length() > 0) n.ctrlTime = ctrl;
                                    if (ver.length() > 0) n.ver = ver;
                                    if (cores.length() > 0) n.cores = cores;
                                    if (ip.length() > 0) n.ip = ip;
                                    if (out.length() > 0) n.trafficOut = out;
                                    if (nin.length() > 0) n.nodeIn = nin;
                                    if (nout.length() > 0) n.nodeOut = nout;
                                    if (up.length() > 0) n.uptime = up;
                                    if (conns.length() > 0) n.connCount = conns;
                                    if (tunnels.length() > 0) n.tunnelCount = tunnels;
                                    n.collectState = stateOk;
                                    try {
                                        org.json.JSONObject q = new org.json.JSONObject();
                                        q.put("state", n.state); q.put("load", n.load);
                                        q.put("load1", n.load1); q.put("load5", n.load5); q.put("load15", n.load15);
                                        q.put("bwPct", n.bwPct); q.put("cpuPct", n.cpuPct);
                                        q.put("memPct", n.memPct); q.put("ioPct", n.ioPct);
                                        q.put("connRate", n.connRate); q.put("ctrlTime", n.ctrlTime);
                                        q.put("ver", n.ver); q.put("cores", n.cores); q.put("ip", n.ip);
                                        q.put("trafficOut", n.trafficOut); q.put("uptime", n.uptime);
                                        q.put("connCount", n.connCount); q.put("tunnelCount", n.tunnelCount);
                                        q.put("nodeIn", n.nodeIn); q.put("nodeOut", n.nodeOut);
                                        q.put("collectState", n.collectState);
                                        saveNodeCache(nm, q);
                                    } catch (Throwable ignored) {}
                                }
                                aggregateNodeStats();
                                renderNodeCards();
                            }
                        });
                    } catch (Throwable ignored) {}
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() { aggregateNodeStats(); renderNodeCards(); finishRefresh(); }
                });
            }
        }, "nodeinfo").start();

    }

    private View kv(String k, String v) {
        LinearLayout r = row(null);
        r.setPadding(0, dp(5), 0, 0);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(sub(k, 13), new LinearLayout.LayoutParams(0, WRAP, 0.9f));
        TextView x = title(v, 12, false);
        x.setSingleLine(true);
        x.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(x, new LinearLayout.LayoutParams(0, WRAP, 1.25f));
        return r;
    }
    private View loadBar(int pct) {
        View track = new View(this) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                super.onDraw(c);
                p.setColor(LINE);
                c.drawRoundRect(0, 0, getWidth(), getHeight(), getHeight() / 2, getHeight() / 2, p);
                p.setColor(pct > 80 ? net.lyu323.unified.Theme.WARN : ACCENT);
                float w = getWidth() * Math.max(0, Math.min(100, pct)) / 100f;
                if (w > 0) c.drawRoundRect(0, 0, w, getHeight(), getHeight() / 2, getHeight() / 2, p);
            }
        };
        track.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, dp(5));
        track.setLayoutParams(p);
        return track;
    }
    private boolean isNumber(String s) {
        try { Integer.parseInt(s); return true; } catch (Throwable t) { return false; }
    }

    // ================================================================ ③ 我的页（图6）
    private void fillMePage(LinearLayout box) {
        box.addView(title("\u7528\u6237\u4e2d\u5fc3", 22, true), lp(0, 0));
        box.addView(hair(12));
        userBoxV = new LinearLayout(this);
        userBoxV.setOrientation(LinearLayout.VERTICAL);
        box.addView(userBoxV, lp(0, 14));

        trendBoxV = new LinearLayout(this);
        trendBoxV.setOrientation(LinearLayout.VERTICAL);
        box.addView(trendBoxV, lp(0, 14));

        TextView secH = title("\u8d26\u6237\u4e0e\u5b89\u5168", 15, true);
        secH.setTextColor(ACCENT);
        box.addView(secH, lp(0, 18));
        securityBoxV = new LinearLayout(this);
        securityBoxV.setOrientation(LinearLayout.VERTICAL);
        box.addView(securityBoxV, lp(0, 10));

        box.addView(btn("\u9000\u51fa\u767b\u5f55", false, new View.OnClickListener() {
            @Override public void onClick(View v) { logout(); }
        }), lp(0, 16));
        renderUser();
        renderTrend();
        renderSecurity();
        pullAllDailyFlow();
    }

    // ================================================================ 每日用量趋势（图4，真实数据）
    private PopupWindow trendPopup = null;
    /** 图6 那种紧贴「最近 N 天」的小下拉，白底圆角、选中项灰底，不整屏变暗。 */
    private void showTrendRange(View anchor, final int[] opts, final String[] labels) {
        try { if (trendPopup != null && trendPopup.isShowing()) trendPopup.dismiss(); }
        catch (Throwable ignored) {}
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(5), dp(5), dp(5), dp(5));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(13)); g.setStroke(1, LINE);
        box.setBackground(g);
        for (int i = 0; i < labels.length; i++) {
            TextView t = new TextView(this);
            t.setText(labels[i]); t.setTextSize(15); t.setTextColor(TEXT);
            t.setPadding(dp(16), dp(13), dp(26), dp(13));
            GradientDrawable ig = new GradientDrawable();
            boolean sel = opts[i] == trendDays;
            ig.setColor(sel ? SEL_CHIP : 0x00000000);
            ig.setCornerRadius(dp(9));
            t.setBackground(ig);
            final int idx = i;
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (trendPopup != null) trendPopup.dismiss(); } catch (Throwable ignored) {}
                    trendDays = opts[idx];
                    renderTrend();
                    pullAllDailyFlow();
                }
            });
            box.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        PopupWindow pw = new PopupWindow(box, dp(186), WRAP, true);
        pw.setOutsideTouchable(true); pw.setFocusable(true);
        pw.setBackgroundDrawable(new ColorDrawable(0));
        pw.setElevation(dp(10)); pw.setAnimationStyle(0);
        pw.setOnDismissListener(new PopupWindow.OnDismissListener() {
            @Override public void onDismiss() { trendPopup = null; }
        });
        int[] loc = new int[2]; anchor.getLocationOnScreen(loc);
        int scrW = getResources().getDisplayMetrics().widthPixels;
        int w = dp(186);
        int x = loc[0] + anchor.getWidth() - w;
        if (x < dp(10)) x = dp(10);
        if (x > scrW - w - dp(10)) x = scrW - w - dp(10);
        try { pw.showAtLocation(anchor, Gravity.NO_GRAVITY, x, loc[1] + anchor.getHeight() + dp(2)); }
        catch (Throwable t) { toast("\u65e0\u6cd5\u5c55\u5f00\uff1a" + t.getMessage()); return; }
        trendPopup = pw;
    }

    /**
     * v6.5.11：每日用量引擎注册表。
     * 以后接入新引擎只需：① 这里加一行 ② 加一个 dailyFlow map ③ 加一个 pull 方法，
     * 图例、累计、柱状图、明细、空态、登录态提示全部自动带上，不再漏引擎。
     */
    /** v6.6.0：趋势引擎清单由注册表给出（仅官方提供日粒度流量接口的进趋势）。 */
    private static final String[] TREND_ENGINES = net.lyu323.unified.engine.EngineRegistry.trendIds();
    private java.util.LinkedHashMap<String, long[]> trendSeries(String eng) {
        if ("MEF".equals(eng)) return mefDailyFlow;
        if ("SAK".equals(eng)) return sakDailyFlow;
        if ("CHM".equals(eng)) return dailyFlow;
        return EMPTY_FLOW;   // 扩展引擎官方无日粒度流量接口，不编 0 柱
    }
    private static final java.util.LinkedHashMap<String, long[]> EMPTY_FLOW =
            new java.util.LinkedHashMap<String, long[]>();
    /** 引擎色由注册表统一给出；CHM 用主题强调色，保持换肤一致。 */
    private int trendColor(String eng) {
        return "CHM".equals(eng) ? ACCENT : net.lyu323.unified.engine.EngineRegistry.color(eng);
    }
    /** CHM/MEF 的 [入,出] 求和；SAK 官方三元组是 [消耗,剩余]，只取消耗。 */
    private long trendValue(String eng, String day) {
        long[] v = trendSeries(eng).get(day);
        if (v == null) return 0;
        if ("SAK".equals(eng)) return Math.max(0, v[0]);
        return totalOf(v);
    }
    private boolean trendLogged(String eng) {
        try {
            if ("CHM".equals(eng)) return token().length() > 0;
            if ("MEF".equals(eng)) return net.lyu323.unified.mef.MefStore.logged(this);
            if ("SAK".equals(eng)) return net.lyu323.unified.sakura.SakuraStore.logged(this);
            return net.lyu323.unified.engine.EngineStore.logged(this, eng);
        } catch (Throwable ignored) {}
        return false;
    }
    /** 统一入口：任何新引擎的拉取方法挂这里即可。 */
    private void pullAllDailyFlow() {
        try { pullDailyFlow(); } catch (Throwable ignored) {}
        try { pullMefDailyFlow(); } catch (Throwable ignored) {}
        try { pullSakuraDailyFlow(); } catch (Throwable ignored) {}
    }
    /** 官方 GET /user/traffic_history?type=day → [[日期, 消耗, 剩余], ...]；失败回放本机缓存。 */
    private void pullSakuraDailyFlow() {
        final String t = net.lyu323.unified.sakura.SakuraStore.token(this);
        if (t.length() == 0) {
            applySakFlow(net.lyu323.unified.sakura.SakuraApi.parseTrafficHistory(
                    net.lyu323.unified.sakura.SakuraStore.sp(this)
                            .getString(net.lyu323.unified.sakura.SakuraStore.K_TRAFFIC, "")), "本机缓存");
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                String body = "", note = "官方 /user/traffic_history?type=day";
                try {
                    body = net.lyu323.unified.sakura.SakuraApi.trafficHistory(t, "day").toString();
                    net.lyu323.unified.sakura.SakuraStore.sp(UnifiedActivity.this).edit()
                            .putString(net.lyu323.unified.sakura.SakuraStore.K_TRAFFIC, body).commit();
                } catch (final Throwable e) {
                    body = net.lyu323.unified.sakura.SakuraStore.sp(UnifiedActivity.this)
                            .getString(net.lyu323.unified.sakura.SakuraStore.K_TRAFFIC, "");
                    note = "官方接口失败，回放本机缓存：" + e.getMessage();
                }
                java.util.LinkedHashMap<String, long[]> got =
                        net.lyu323.unified.sakura.SakuraApi.parseTrafficHistory(body);
                // 官方 /user/traffic_history 无日粒度数据时，按隧道 Timestamp[Traffic] 聚合兜底
                if (got.isEmpty()) got = sakuraTunnelTrafficFallback(t);
                final java.util.LinkedHashMap<String, long[]> map = got;
                final String src = note;
                runOnUiThread(new Runnable() {
                    @Override public void run() { applySakFlow(map, src); }
                });
            }
        }, "sak-traffic").start();
    }
    /** 逐隧道拉官方 Timestamp[Traffic]，按天合并；最多 10 条，避免请求风暴。 */
    private java.util.LinkedHashMap<String, long[]> sakuraTunnelTrafficFallback(String token) {
        java.util.LinkedHashMap<String, long[]> out = new java.util.LinkedHashMap<String, long[]>();
        try {
            org.json.JSONArray ts = new org.json.JSONArray(
                    net.lyu323.unified.sakura.SakuraStore.sp(this)
                            .getString("tunnels_cache", "[]"));
            int n = Math.min(ts.length(), 10);
            for (int i = 0; i < n; i++) {
                org.json.JSONObject o = ts.optJSONObject(i);
                if (o == null) continue;
                String id = net.lyu323.unified.sakura.SakuraApi.tunnelRow(o)[0];
                if (id.length() == 0) continue;
                try {
                    java.util.LinkedHashMap<String, long[]> m =
                            net.lyu323.unified.sakura.SakuraApi.parseTunnelTraffic(
                                    net.lyu323.unified.sakura.SakuraApi.traffic(token, id));
                    for (java.util.Map.Entry<String, long[]> e : m.entrySet()) {
                        long[] v = out.get(e.getKey());
                        if (v == null) out.put(e.getKey(), new long[]{e.getValue()[0], 0});
                        else v[0] += e.getValue()[0];
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private void applySakFlow(java.util.LinkedHashMap<String, long[]> map, String src) {
        sakDailyFlow.clear(); sakDailyFlow.putAll(map);
        logDiag("I", "流量趋势", "Sakura Frp 每日流量就绪 · " + map.size() + " 天 · 来源 " + src,
                map.isEmpty() ? "官方未返回 day 粒度的流量历史" : "已与其余引擎按日期合并展示",
                "每日用量趋势随引擎注册自动纳入 SAK");
        renderTrend();
    }

    private void renderTrend() {
        if (trendBoxV == null) return;
        trendBoxV.removeAllViews();
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(13), dp(14), dp(13));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(16)); g.setStroke(1, LINE);
        c.setBackground(g);

        LinearLayout head = row(null);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(title("\u6bcf\u65e5\u7528\u91cf\u8d8b\u52bf", 15, true),
                new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView sw = sub("\u6700\u8fd1 " + trendDays + " \u5929  \u25be", 11);
        sw.setTextColor(ACCENT);
        sw.setPadding(dp(10), dp(5), dp(4), dp(5));
        final int[] opts = {7, 14, 30};
        final String[] labels = {"\u6700\u8fd1 7 \u5929", "\u6700\u8fd1 14 \u5929", "\u6700\u8fd1 30 \u5929"};
        sw.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTrendRange(v, opts, labels); }
        });
        head.addView(sw, new LinearLayout.LayoutParams(WRAP, WRAP));
        c.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));

        // 全引擎日期并集，按日期排序
        java.util.TreeSet<String> all = new java.util.TreeSet<String>();
        for (int e = 0; e < TREND_ENGINES.length; e++)
            all.addAll(trendSeries(TREND_ENGINES[e]).keySet());
        java.util.ArrayList<String> keys = new java.util.ArrayList<String>(all);
        int from = Math.max(0, keys.size() - trendDays);
        java.util.List<String> use = keys.subList(from, keys.size());
        long[] sums = new long[TREND_ENGINES.length];
        long max = 1;
        for (int i = 0; i < use.size(); i++) {
            String k = use.get(i);
            long tot = 0;
            for (int e = 0; e < TREND_ENGINES.length; e++) {
                long v = trendValue(TREND_ENGINES[e], k);
                sums[e] += v; tot += v;
            }
            if (tot > max) max = tot;
        }
        StringBuilder sumTxt = new StringBuilder("\u8fd1 " + trendDays + " \u5929\u7d2f\u8ba1\uff1a");
        long grand = 0;
        for (int e = 0; e < TREND_ENGINES.length; e++) {
            grand += sums[e];
            if (e > 0) sumTxt.append("  \u00b7  ");
            sumTxt.append(net.lyu323.unified.engine.EngineRegistry.shortName(TREND_ENGINES[e])).append(' ').append(humanBytes(String.valueOf(sums[e])));
        }
        sumTxt.append("  \u00b7  \u5408\u8ba1 ").append(humanBytes(String.valueOf(grand)));
        c.addView(sub(sumTxt.toString(), 11), lp(0, 10));
        c.addView(trendLegend(), lp(0, 8));
        if (!use.isEmpty()) c.addView(trendChart(use, max), lp(0, 12));

        boolean anyLogged = false;
        for (int e = 0; e < TREND_ENGINES.length; e++)
            if (trendLogged(TREND_ENGINES[e])) anyLogged = true;
        if (use.isEmpty()) {
            String why = !anyLogged
                    ? "\u767b\u5f55\u4efb\u4e00\u5f15\u64ce\u540e\u5c55\u793a\u8fd1 " + trendDays + " \u5929\u7684\u6d41\u91cf\u8d70\u52bf"
                    : "\u5b98\u65b9\u8fd8\u672a\u8fd4\u56de\u6bcf\u65e5\u6d41\u91cf\u8bb0\u5f55\uff0c\u6709\u6570\u636e\u540e\u4f1a\u81ea\u52a8\u7ed8\u5236";
            c.addView(sub(why, 11), lp(0, 8));
            if (!anyLogged) c.addView(btn("\u53bb\u767b\u5f55", true, new View.OnClickListener() {
                @Override public void onClick(View v) { loginDialog(); }
            }), lp(0, 10));
            trendBoxV.addView(c, lp(0, 0));
            return;
        }
        for (int i = 0; i < use.size(); i++) {
            final String k = use.get(i);
            LinearLayout line = row(null);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.addView(sub(k, 11), new LinearLayout.LayoutParams(0, WRAP, 1));
            LinearLayout bars = new LinearLayout(this);
            bars.setOrientation(LinearLayout.HORIZONTAL);
            bars.setGravity(Gravity.CENTER_VERTICAL);
            long tot = 0;
            for (int e = 0; e < TREND_ENGINES.length; e++) {
                long v = trendValue(TREND_ENGINES[e], k);
                tot += v;
                int w = (int) (dp(96) * v / (double) max);
                if (v > 0 && w < dp(3)) w = dp(3);
                if (w <= 0) continue;
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(w, dp(7));
                if (bars.getChildCount() > 0) bp.leftMargin = dp(2);
                bars.addView(trendBar(w, trendColor(TREND_ENGINES[e])), bp);
            }
            line.addView(bars, new LinearLayout.LayoutParams(dp(100), dp(7)));
            TextView n = sub(humanBytes(String.valueOf(tot)), 10);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(WRAP, WRAP);
            np.leftMargin = dp(8);
            line.addView(n, np);
            c.addView(line, new LinearLayout.LayoutParams(MATCH, WRAP));
            StringBuilder dt = new StringBuilder();
            int hits = 0;
            for (int e = 0; e < TREND_ENGINES.length; e++) {
                long v = trendValue(TREND_ENGINES[e], k);
                if (v <= 0) continue;
                if (hits > 0) dt.append("  \u00b7  ");
                dt.append(net.lyu323.unified.engine.EngineRegistry.shortName(TREND_ENGINES[e])).append(' ').append(humanBytes(String.valueOf(v)));
                hits++;
            }
            if (hits >= 2) c.addView(sub(dt.toString(), 9), lp(0, 1));
        }
        trendBoxV.addView(c, lp(0, 0));
    }

    /** 注册式堆叠柱状图：按 TREND_ENGINES 顺序自底向上堆叠，点击看当天各引擎明细。 */
    private View trendChart(final java.util.List<String> keys, final long max) {
        final int n = keys.size();
        final int barW = dp(18), gap = dp(9), pad = dp(12);
        final int w = pad * 2 + n * (barW + gap);
        final int hgt = dp(126);
        View chart = new View(this) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas cv) {
                super.onDraw(cv);
                p.setTextSize(dp(9));
                p.setStrokeWidth(1);
                p.setColor(LINE);
                for (int i = 0; i <= 3; i++) {
                    float y = dp(14) + dp(74) * i / 3f;
                    cv.drawLine(0, y, getWidth(), y, p);
                }
                float base = dp(88);
                for (int i = 0; i < n; i++) {
                    String k = keys.get(i);
                    float x = pad + i * (barW + gap);
                    float acc = 0;
                    for (int e = 0; e < TREND_ENGINES.length; e++) {
                        long v = trendValue(TREND_ENGINES[e], k);
                        float h = (float) (dp(74) * v / (double) max);
                        if (v > 0 && h < dp(2)) h = dp(2);
                        if (h <= 0) continue;
                        p.setColor(trendColor(TREND_ENGINES[e]));
                        cv.drawRoundRect(x, base - acc - h, x + barW, base - acc, dp(3), dp(3), p);
                        acc += h;
                    }
                    p.setColor(0xFF9A8790);
                    String lab = k.length() >= 5 ? k.substring(5).replace('-', '/') : k;
                    cv.drawText(lab, x, base + dp(14), p);
                }
                p.setColor(MUTED);
                cv.drawText("\u5cf0\u503c " + humanBytes(String.valueOf(max)), dp(2), dp(10), p);
            }
            @Override public boolean onTouchEvent(android.view.MotionEvent ev) {
                if (ev.getAction() == android.view.MotionEvent.ACTION_UP) {
                    int i = (int) ((ev.getX() - pad) / (barW + gap));
                    if (i >= 0 && i < n) {
                        String k = keys.get(i);
                        StringBuilder b = new StringBuilder(k);
                        for (int e = 0; e < TREND_ENGINES.length; e++)
                            b.append("  ").append(net.lyu323.unified.engine.EngineRegistry.shortName(TREND_ENGINES[e])).append(' ')
                             .append(humanBytes(String.valueOf(trendValue(TREND_ENGINES[e], k))));
                        toast(b.toString());
                        return true;
                    }
                }
                return super.onTouchEvent(ev);
            }
        };
        chart.setLayoutParams(new LinearLayout.LayoutParams(w, hgt));
        chart.setClickable(true);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(chart, new android.widget.HorizontalScrollView.LayoutParams(w, hgt));
        return hs;
    }

    private static long totalOf(long[] v) { return v == null ? 0 : v[0] + v[1]; }

    private View trendBar(int w, int color) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(4));
        v.setBackground(g);
        return v;
    }
    /** 图例随引擎注册表生成，新引擎不用改这里。 */
    private View trendLegend() {
        LinearLayout r = row(null);
        r.setGravity(Gravity.CENTER_VERTICAL);
        for (int e = 0; e < TREND_ENGINES.length; e++) {
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(14), dp(7));
            if (e > 0) bp.leftMargin = dp(14);
            r.addView(trendBar(dp(14), trendColor(TREND_ENGINES[e])), bp);
            r.addView(sub(" " + net.lyu323.unified.engine.EngineRegistry.label(TREND_ENGINES[e]), 10),
                    new LinearLayout.LayoutParams(WRAP, WRAP));
        }
        TextView t = sub("\u00b7  \u6765\u81ea\u5404\u5f15\u64ce\u5b98\u65b9\u771f\u5b9e\u6d41\u91cf", 9);
        t.setPadding(dp(10), 0, 0, 0);
        r.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        return r;
    }

    /** ME Frp 官方 /auth/user/trafficStats：宽松解析多种日期/流量字段，失败只用缓存回放。 */
    private void pullMefDailyFlow() {
        final String t = mefToken();
        final java.util.LinkedHashMap<String, long[]> got = new java.util.LinkedHashMap<String, long[]>();
        if (t.length() == 0) {
            applyMefFlow(parseMefTraffic(net.lyu323.unified.mef.MefStore.cache(this,
                    net.lyu323.unified.mef.MefStore.K_TRAFFIC)), "本机缓存");
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                String body = "";
                String note = "官方 /auth/user/trafficStats";
                try {
                    body = net.lyu323.unified.mef.MefAuthApi.trafficStats(t, 30);
                    net.lyu323.unified.mef.MefStore.save(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_TRAFFIC, body);
                } catch (final Throwable e) {
                    note = "官方流量接口不可用，改用本机缓存";
                    runOnUiThread(new Runnable() { @Override public void run() {
                        logDiag("W", "流量趋势", "ME Frp 每日流量拉取失败",
                                String.valueOf(e.getMessage()), "可稍后下拉刷新重试；CHM 趋势不受影响");
                    } });
                    body = net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_TRAFFIC);
                }
                final java.util.LinkedHashMap<String, long[]> map = parseMefTraffic(body);
                final String src = note;
                runOnUiThread(new Runnable() { @Override public void run() {
                    applyMefFlow(map, src);
                } });
            }
        }, "mef-traffic").start();
    }

    private void applyMefFlow(java.util.LinkedHashMap<String, long[]> map, String src) {
        mefDailyFlow.clear(); mefDailyFlow.putAll(map);
        logDiag("I", "流量趋势", "ME Frp 每日流量就绪 · " + map.size() + " 天 · 来源 " + src,
                map.isEmpty() ? "官方未返回可识别的每日流量记录" : "已与其余引擎按日期合并展示",
                "每日用量趋势按引擎注册表渲染；切换「最近 N 天」会重新拉取");
        renderTrend();
    }

    /** 兼容 data 为数组、{list:[]}、{日期:数值} 三种形态；数值默认按字节，带 MB/GB 字段时换算。 */
    private java.util.LinkedHashMap<String, long[]> parseMefTraffic(String body) {
        java.util.LinkedHashMap<String, long[]> out = new java.util.LinkedHashMap<String, long[]>();
        if (body == null || body.length() == 0) return out;
        try {
            Object d = net.lyu323.unified.mef.MefApi.data(body);
            if (d instanceof org.json.JSONArray) {
                readMefTrafficArray((org.json.JSONArray) d, out);
            } else if (d instanceof org.json.JSONObject) {
                org.json.JSONObject o = (org.json.JSONObject) d;
                org.json.JSONArray arr = o.optJSONArray("list");
                if (arr == null) arr = o.optJSONArray("stats");
                if (arr == null) arr = o.optJSONArray("data");
                if (arr != null) readMefTrafficArray(arr, out);
                else {
                    java.util.Iterator<String> it = o.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        Object v = o.opt(k);
                        if (!(v instanceof Number) && !(v instanceof String)) continue;
                        long b = mefTrafficBytes(String.valueOf(v), k + " " + String.valueOf(v));
                        if (b > 0 && k.matches("\\d{4}-\\d{1,2}-\\d{1,2}.*")) out.put(k, new long[]{b / 2, b - b / 2});
                    }
                }
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private void readMefTrafficArray(org.json.JSONArray a,
                                     java.util.LinkedHashMap<String, long[]> out) {
        for (int i = 0; i < a.length(); i++) {
            org.json.JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            String day = pick(o, "date", "time", "day", "dayStr", "dateStr");
            if (day.length() == 0) continue;
            String in = pick(o, "trafficIn", "traffic_in", "in", "download", "downloadBytes");
            String outS = pick(o, "trafficOut", "traffic_out", "out", "upload", "uploadBytes");
            String total = pick(o, "traffic", "total", "bytes", "usedTraffic", "trafficUsage");
            long bi = mefTrafficBytes(in, in), bo = mefTrafficBytes(outS, outS);
            if (bi == 0 && bo == 0 && total.length() > 0) {
                long bt = mefTrafficBytes(total, total);
                bi = bt / 2; bo = bt - bi;
            }
            if (bi > 0 || bo > 0) out.put(day, new long[]{bi, bo});
        }
    }

    /** 官方 traffic 常以 MB 计；按数值量级与字段提示判定，绝不把 0 编成历史值。 */
    private static long mefTrafficBytes(String raw, String hint) {
        if (raw == null || raw.trim().length() == 0) return 0;
        double v;
        try { v = Double.parseDouble(raw.trim().replace(",", "")); } catch (Throwable t) { return 0; }
        if (v <= 0) return 0;
        String h = hint.toLowerCase();
        if (h.contains("gb")) return (long) (v * 1073741824d);
        if (h.contains("mb")) return (long) (v * 1048576d);
        if (v < 1024d) return (long) (v * 1048576d);   // 小数值按 MB 处理
        return (long) v;                               // 大数值按字节
    }

    // ================================================================ 账户与安全（只做到「修改登录密码」这一行）
    private View securityRow(String t, String d, String right,
                             View.OnClickListener act) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(14)); g.setStroke(1, LINE);
        c.setBackground(g);
        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.addView(title(t, 14, true), lp(0, 0));
        txt.addView(sub(d, 11), lp(0, 4));
        c.addView(txt, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView r = sub(right, 12);
        r.setTextColor(ACCENT);
        r.setSingleLine(true);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(10), dp(6), dp(2), dp(6));
        c.addView(r, new LinearLayout.LayoutParams(WRAP, WRAP));
        if (act != null) { c.setClickable(true); c.setOnClickListener(act); }
        return c;
    }

    private void renderSecurity() {
        if (securityBoxV == null) return;
        securityBoxV.removeAllViews();
        String tk = "";
        try { tk = token(); } catch (Throwable ignored) {}
        final String key = tk;
        // ① 账户访问密钥：真令牌（掩码显示），复制 / 刷新都是真动作
        securityBoxV.addView(securityRow("CHM \u8d26\u6237\u8bbf\u95ee\u5bc6\u94a5",
                "\u8f7b\u722a\u8d26\u53f7 / ChmlFrp  \u00b7  "
                        + (tk.length() > 0 ? mask(tk) : "\u672a\u767b\u5f55"),
                "\u8bbe\u7f6e", new View.OnClickListener() {
                    @Override public void onClick(View v) { chmAccessKeyDialog(); }
                }), lp(0, 0));
        // 登录守护状态卡（真状态，不编数字）
        String guard = sp.getString("chmAccessKey", "");
        securityBoxV.addView(securityRow("\u767b\u5f55\u5b88\u62a4",
                guard.length() > 8
                    ? "\u957f\u671f\u5bc6\u94a5\u5df2\u542f\u7528  \u00b7  \u6389\u7ebf\u81ea\u52a8\u6062\u590d  \u00b7  "
                      + (chmAuthOk == 1 ? "\u5df2\u9a8c\u8bc1" : "\u5f85\u9a8c\u8bc1")
                    : "\u672a\u542f\u7528\uff08\u7c98\u8d34\u5b98\u65b9\u957f\u671f\u5bc6\u94a5\u540e\u50cf ME \u4e00\u6837\u4fdd\u6301\u767b\u5f55\uff09",
                "\u25b8", new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        chmSessionGuard(true);
                        toast("\u5df2\u5411\u5b98\u65b9\u6838\u5bf9\u767b\u5f55\u6001");
                    }
                }), lp(0, 8));
        // OAuth 永久登录状态：直接读本机 refresh 与过期时间，不编数字
        String rt = sp.getString("oauthRefresh", "");
        long exp = sp.getLong("oauthExpiresAt", 0);
        String expTxt = exp > 0
                ? new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                    .format(new java.util.Date(exp)) : "未知";
        securityBoxV.addView(securityRow("OAuth 永久登录",
                rt.length() > 0
                    ? "已启用  ·  refresh 自动续期  ·  保险箱已存  ·  access 有效至 " + expTxt
                    : "未启用  ·  点「轻爪 OAuth 永久登录」授权一次即可长期在线",
                rt.length() > 0 ? "▸" : "登录", new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (sp.getString("oauthRefresh", "").length() > 0)
                            toast("已启用，令牌临近过期会自动续期");
                        else startOAuth();
                    }
                }), lp(0, 8));
        // ② 通行密钥：本机真实状态（未绑定任何 Passkey，不编数字）
        int passkeys = 0;
        securityBoxV.addView(securityRow("\u901a\u884c\u5bc6\u94a5 (Passkey)",
                "\u672c\u673a\u7ed1\u5b9a " + passkeys + " \u679a\uff0c\u4e0d\u5b58\u50a8\u4efb\u4f55\u901a\u884c\u5bc6\u94a5",
                "\u203a", null), lp(0, 8));
        // ③ 修改登录密码：只做到这一行，真跳官网；这一行之后的功能一个都不加
        securityBoxV.addView(securityRow("\u4fee\u6539\u767b\u5f55\u5bc6\u7801",
                "\u524d\u5f80\u5b98\u65b9\u8d26\u6237\u5b89\u5168\u8bbe\u7f6e\u4fee\u6539",
                "\u203a", new View.OnClickListener() {
                    @Override public void onClick(View v) { openPanel(); }
                }), lp(0, 8));
    }


    /** 官方 v1 /flow_zong.php 返回每日 {time,traffic_in,traffic_out}；多基址探测，失败只用今日真值兜底。 */
    private void pullDailyFlow() {
        final String t;
        try { t = token(); } catch (Throwable e) { return; }
        if (t.length() == 0) { runOnUiThread(new Runnable() { @Override public void run() { renderTrend(); } }); return; }
        new Thread(new Runnable() {
            @Override public void run() {
                final java.util.LinkedHashMap<String, long[]> got = new java.util.LinkedHashMap<String, long[]>();
                String[] bases = {
                    "https://cf-v1.uapis.cn/flow_zong.php",
                    "https://api.chmlfrp.net/flow_zong.php",
                    "https://v1.chmlfrp.net/flow_zong.php"
                };
                boolean ok = false;
                for (int b = 0; b < bases.length && !ok; b++) {
                    try {
                        String url = bases[b] + "?usertoken=" + java.net.URLEncoder.encode(t, "UTF-8");
                        String r = net.lyu323.unified.chm.Net.request(url, null, null);
                        org.json.JSONObject o = objOf(r);
                        if (o == null) continue;
                        if (!"success".equalsIgnoreCase(pick(o, "status", "state"))) continue;
                        org.json.JSONArray a = arrayOf(r);
                        if (a == null || a.length() == 0) continue;
                        for (int i = 0; i < a.length(); i++) {
                            org.json.JSONObject q = a.optJSONObject(i);
                            if (q == null) continue;
                            String day = pick(q, "time", "date");
                            if (day.length() == 0) continue;
                            long in = flowNum(pick(q, "traffic_in", "in", "download"));
                            long out = flowNum(pick(q, "traffic_out", "out", "upload"));
                            got.put(day, new long[]{in, out});
                        }
                        ok = !got.isEmpty();
                    } catch (Throwable ignored) {}
                }
                if (!ok) {
                    // 兜底只放官方 /tunnel 的今日真实流量，不编历史 0
                    long in = 0, out = 0;
                    for (int i = 0; i < cards.size(); i++) {
                        Card c = cards.get(i);
                        if (!"CHM".equals(c.src) || c.raw == null) continue;
                        in += flowNum(pick(c.raw, "today_traffic_in"));
                        out += flowNum(pick(c.raw, "today_traffic_out"));
                    }
                    if (in > 0 || out > 0) {
                        String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                                .format(new java.util.Date());
                        got.put(day, new long[]{in, out});
                    }
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        dailyFlow.clear(); dailyFlow.putAll(got);
                        renderTrend();
                    }
                });
            }
        }, "daily-flow").start();
    }
    private static long flowNum(String s) {
        if (s.length() == 0) return 0;
        try { return (long) Double.parseDouble(s.trim()); } catch (Throwable t) { return 0; }
    }


    private View fieldCell(String key) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(0, dp(8), dp(8), 0);
        c.addView(sub(key, 10), lp(0, 0));
        String val = userFields.get(key) == null ? "—" : userFields.get(key);
        TextView v = title(val, fitFieldSize(val), true);
        v.setSingleLine(false); v.setMaxLines(2);
        v.setLineSpacing(2f, 1.05f);
        c.addView(v, lp(0, 2));
        return c;
    }

    /** 长值自动缩字号但绝不省略：国内8m | 国外32m 这类组合值能完整显示。 */
    private static int fitFieldSize(String v) {
        int n = v == null ? 0 : v.length();
        return n > 18 ? 10 : n > 12 ? 11 : 12;
    }
    private static int fitHighlightSize(String v) {
        int n = v == null ? 0 : v.length();
        return n > 12 ? 11 : n > 8 ? 12 : 14;
    }

    /** 账号卡重点指标：剩余流量 / 隧道 / 带宽，登录前后都能看出当前额度。 */
    private void addAccountHighlights(LinearLayout card,
                                      java.util.LinkedHashMap<String, String> f, boolean chm) {
        String traffic = chm ? firstVal(f, "剩余积分", "累计下行") : firstVal(f, "剩余流量", "官方流量值");
        String tunnels = firstVal(f, "隧道限制", "隧道数量");
        String bw = chm ? firstVal(f, "带宽限制") : firstVal(f, "享有带宽 (上/下)", "官方入站值");
        String[] labels = {chm ? "积分 / 流量" : "剩余流量", "隧道", "带宽"};
        String[] vals = {traffic, tunnels, bw};
        card.addView(sectionLabel(chm ? "账户额度" : "我的额度"), lp(0, 12));
        LinearLayout r = row(null);
        for (int i = 0; i < 3; i++) {
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setPadding(dp(9), dp(9), dp(6), dp(9));
            GradientDrawable g = new GradientDrawable();
            g.setColor(CARD);
            g.setCornerRadius(dp(11)); g.setStroke(1, chm ? PINK : 0xFFD6E2F0);
            c.setBackground(g);
            c.addView(sub(labels[i], 9), lp(0, 0));
            TextView v = title(vals[i].length() > 0 ? vals[i] : "—",
                    fitHighlightSize(vals[i]), true);
            v.setSingleLine(false); v.setMaxLines(2);
            v.setLineSpacing(1f, 1.04f);
            v.setTextColor(chm ? ACCENT : 0xFF4C6B95);
            c.addView(v, lp(0, 4));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1);
            if (i > 0) p.leftMargin = dp(6);
            r.addView(c, p);
        }
        card.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
    }
    private static String firstVal(java.util.LinkedHashMap<String, String> f, String... keys) {
        for (int i = 0; i < keys.length; i++) {
            String v = f.get(keys[i]);
            if (v != null && v.length() > 0) return v;
        }
        return "";
    }
    private TextView sectionLabel(String s) {
        TextView t = sub(s, 10);
        t.setTextColor(MUTED);
        return t;
    }

    /** 字段网格：重点字段在前，官方原始值收进「更多资料」，两列对齐不挤压。 */
    private void addAccountFields(LinearLayout card,
                                  java.util.LinkedHashMap<String, String> f, boolean chm) {
        if (f.isEmpty()) return;
        String[] priority = chm
                ? new String[]{"用户名", "用户 ID", "用户组", "实名认证", "会员到期", "隧道限制",
                    "带宽限制", "当前连接", "剩余积分", "QQ", "注册时间", "累计上行", "累计下行"}
                : new String[]{"用户 ID", "用户组", "实名认证", "隧道限制", "享有带宽 (上/下)",
                    "剩余流量", "今日签到", "账号状态", "注册时间", "会员到期", "实名次数", "封禁原因"};
        java.util.ArrayList<String> main = new java.util.ArrayList<String>();
        java.util.ArrayList<String> rest = new java.util.ArrayList<String>();
        java.util.ArrayList<String> keys = new java.util.ArrayList<String>(f.keySet());
        for (int i = 0; i < priority.length; i++)
            if (f.containsKey(priority[i])) { main.add(priority[i]); keys.remove(priority[i]); }
        // 不在重点列表里的字段按原顺序放到「更多资料」，但排除官方原始值
        for (int i = 0; i < keys.size(); i++)
            if (!keys.get(i).startsWith("官方")) rest.add(keys.get(i));
        card.addView(sectionLabel("账户资料"), lp(0, 12));
        addFieldGrid(card, main, f, chm);
        java.util.ArrayList<String> raw = new java.util.ArrayList<String>();
        for (int i = 0; i < keys.size(); i++) if (keys.get(i).startsWith("官方")) raw.add(keys.get(i));
        rest.addAll(raw);
        if (!rest.isEmpty()) {
            card.addView(sectionLabel("更多资料"), lp(0, 10));
            addFieldGrid(card, rest, f, chm);
        }
    }
    private void addFieldGrid(LinearLayout card, java.util.ArrayList<String> keys,
                              java.util.LinkedHashMap<String, String> f, boolean chm) {
        for (int q = 0; q < keys.size(); q += 2) {
            LinearLayout line = row(null);
            line.addView(chm ? fieldCell(keys.get(q)) : mefFieldCell(keys.get(q)),
                    new LinearLayout.LayoutParams(0, WRAP, 1));
            if (q + 1 < keys.size())
                line.addView(chm ? fieldCell(keys.get(q + 1)) : mefFieldCell(keys.get(q + 1)),
                        new LinearLayout.LayoutParams(0, WRAP, 1));
            else line.addView(new View(this), new LinearLayout.LayoutParams(0, WRAP, 1));
            card.addView(line, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
    }

    /** CHM 徽标三态：已验证 / 待验证 / 凭据已失效，杜绝「显示已登录却不显示资料」。 */
    private TextView chmBadge() {
        if (token().length() == 0) return mefBadge(false);
        if (chmAuthOk == 1) return badgeView("●  已验证", 0xFF4E8C6A, 0xFFE9F5EE);
        if (chmAuthOk == -1) return badgeView("●  凭据已失效", STATE_ERR, 0xFFFCECF0);
        return badgeView("◌  待验证", 0xFF9A8790, 0xFFF4EFF1);
    }
    private TextView badgeView(String txt, int color, int bg) {
        TextView t = new TextView(this);
        t.setText(txt); t.setTextSize(10); t.setTextColor(color);
        t.setSingleLine(true); t.setPadding(dp(8), dp(4), dp(8), dp(4));
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg); g.setCornerRadius(dp(9));
        t.setBackground(g);
        return t;
    }
    /** 账号卡右上角状态徽标：已登录 / 未登录，一眼看清来源状态。 */
    private TextView mefBadge(boolean on) {
        TextView t = new TextView(this);
        t.setText(on ? "\u25cf  \u5df2\u767b\u5f55" : "\u25cb  \u672a\u767b\u5f55");
        t.setTextSize(10);
        t.setTextColor(on ? 0xFF4E8C6A : 0xFF9A8790);
        t.setSingleLine(true);
        t.setPadding(dp(8), dp(4), dp(8), dp(4));
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? 0xFFE9F5EE : 0xFFF4EFF1);
        g.setCornerRadius(dp(9));
        t.setBackground(g);
        return t;
    }
    /** 账号卡统一头部：来源 chip + 引擎名 + 右侧状态。 */
    private LinearLayout mefCardHead(String srcName, String engine, boolean on) {
        return mefCardHead(srcName, engine, mefBadge(on));
    }
    private LinearLayout mefCardHead(String srcName, String engine, TextView badge) {
        LinearLayout h = row(null);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.addView(chip(srcName), new LinearLayout.LayoutParams(WRAP, WRAP));
        TextView n = title(engine, 16, true);
        n.setPadding(dp(10), 0, 0, 0);
        h.addView(n, new LinearLayout.LayoutParams(0, WRAP, 1));
        h.addView(badge == null ? mefBadge(false) : badge, new LinearLayout.LayoutParams(WRAP, WRAP));
        return h;
    }
    /** 两卡统一的引擎摘要与资料同步状态，避免一张密一张空。 */
    private TextView accountSummary(String src) {
        int total = 0, online = 0, nodesN = 0;
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            if (!c.src.equals(src)) continue;
            total++;
            if (c.running || "在线".equals(c.official)) online++;
        }
        for (int i = 0; i < nodes.size(); i++) if (nodes.get(i).src.equals(src)) nodesN++;
        return sub("隧道 " + total + " 条  ·  在线 " + online + " 条  ·  节点 " + nodesN + " 个", 10);
    }
    private TextView syncStateRow(String text, int color) {
        TextView t = sub(text, 10);
        t.setTextColor(color); t.setSingleLine(false);
        t.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(SOFT); g.setCornerRadius(dp(10)); g.setStroke(1, LINE);
        t.setBackground(g);
        return t;
    }
    private String chmSyncText() {
        if (chmAuthOk == 1) return "官方资料已同步  ·  登录态已验证";
        if (chmAuthOk == -1) return "官方已拒绝本地凭据  ·  请重新登录（隧道与站点不受影响）";
        return "登录态待验证  ·  正在向官方核对凭据…";
    }
    /** 两按钮一行，主按钮填充强调色，次按钮白底，间距统一。 */
    private LinearLayout mefActionRow(String primary, View.OnClickListener p,
                                      String secondary, View.OnClickListener q) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(12), 0, 0);
        View a = btn(primary, true, p);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(0, WRAP, 1);
        ap.rightMargin = dp(5); r.addView(a, ap);
        View b = btn(secondary, false, q);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, WRAP, 1);
        bp.leftMargin = dp(5); r.addView(b, bp);
        return r;
    }

    // ================================================================ Sakura Frp（第三引擎）
    /** 用户中心折叠头：用户自己决定展开哪张引擎卡，收起时内容不建、不占空间。 */
    private View userFold(final String eng, final String label, View body, boolean on) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        final boolean folded = net.lyu323.unified.engine.EngineStore.folded(this, eng);
        TextView head = new TextView(this);
        head.setText((folded ? "▸" : "▾") + "  " + eng + " · " + label
                + (on ? "  ·  已登录" : "  ·  未登录"));
        head.setTextSize(14); head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(ACCENT_DEEP);
        head.setPadding(dp(14), dp(11), dp(14), dp(11));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(14)); g.setStroke(1, LINE);
        head.setBackground(g);
        head.setTag("glass");
        head.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                net.lyu323.unified.engine.EngineStore.setFolded(
                        UnifiedActivity.this, eng, !net.lyu323.unified.sakura.SakuraStore.folded(UnifiedActivity.this, eng));
                renderUser();
            }
        });
        wrap.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));
        if (!folded) wrap.addView(body, lp(8, 0));
        return wrap;
    }

    // ================================================================ v6.6.0 扩展引擎（注册式）
    private java.util.List<Card> extraCards(String eng) {
        java.util.ArrayList<Card> out = new java.util.ArrayList<Card>();
        for (int i = 0; i < cards.size(); i++) if (eng.equals(cards.get(i).src)) out.add(cards.get(i));
        return out;
    }
    private java.util.List<NodeCard> extraNodes(String eng) {
        java.util.ArrayList<NodeCard> out = new java.util.ArrayList<NodeCard>();
        for (int i = 0; i < nodes.size(); i++) if (eng.equals(nodes.get(i).src)) out.add(nodes.get(i));
        return out;
    }
    /** 用户中心扩展引擎卡：由注册表循环生成，用户自己决定展开哪个。 */
    private View extraEngineCard(final String eng) {
        final net.lyu323.unified.engine.EngineRegistry.E e =
                net.lyu323.unified.engine.EngineRegistry.of(eng);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(13), dp(14), dp(13));
        GradientDrawable g = new GradientDrawable();
        g.setColor(SOFT); g.setCornerRadius(dp(16)); g.setStroke(1, LINE);
        c.setBackground(g);
        c.addView(mefCardHead(e.id, e.label,
                net.lyu323.unified.engine.EngineStore.logged(this, eng)),
                new LinearLayout.LayoutParams(MATCH, WRAP));
        String kernel = net.lyu323.unified.engine.GenericKernel.exists(this, eng)
                ? "内核已内置" : "内核未内置";
        String state = net.lyu323.unified.engine.GenericKernel.state(eng);
        String last = net.lyu323.unified.engine.GenericKernel.lastLine(eng);
        c.addView(sub(kernel + "  ·  " + state
                + (last.length() > 0 ? "  ·  " + last : ""), 11), lp(0, 10));
        if ("CFD".equals(eng)) {
            String url = net.lyu323.unified.engine.QuickTunnel.url(this);
            if (url.length() > 0) c.addView(sub("公网地址 " + url, 11), lp(0, 4));
        }
        c.addView(accountSummary(eng), lp(0, 8));
        if ("OFR".equals(eng)) c.addView(sub(net.lyu323.unified.engine.OpenFrpApi.ATTRIBUTION, 9), lp(0, 6));
        if (net.lyu323.unified.engine.SelfHosted.known(eng))
            c.addView(sub(net.lyu323.unified.engine.SelfHosted.attribution(eng)
                    + " · 服务端自备", 9), lp(0, 6));
        LinearLayout r = row(null);
        r.addView(btn("启动", true, new View.OnClickListener() {
            @Override public void onClick(View v) { startExtra(eng, null); }
        }), lpw());
        r.addView(btn("停止", false, new View.OnClickListener() {
            @Override public void onClick(View v) { stopExtra(eng); }
        }), lpw());
        c.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout r2 = row(null);
        r2.addView(btn("参数 / 凭据", false, new View.OnClickListener() {
            @Override public void onClick(View v) { extraCredDialog(eng); }
        }), lpw());
        r2.addView(btn("刷新数据", false, new View.OnClickListener() {
            @Override public void onClick(View v) { pullExtraRemote(eng); toast("正在同步官方数据…"); }
        }), lpw());
        c.addView(r2, new LinearLayout.LayoutParams(MATCH, WRAP));
        c.addView(mefActionRow("运行日志", new View.OnClickListener() {
            @Override public void onClick(View v) { extraLogDialog(eng); }
        }, "官方文档", new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl(e.doc); }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
        return c;
    }

    /** 注册表驱动的启动：三家原生引擎走各自实现，扩展引擎走通用内核运行器。 */
    private void startExtra(String eng, Card card) {
        String tok = net.lyu323.unified.engine.EngineStore.get(this, eng, "token");
        String auth = net.lyu323.unified.engine.EngineStore.get(this, eng, "auth");
        boolean hasKernel = net.lyu323.unified.engine.GenericKernel.exists(this, eng);
        if ("SELF".equals(eng)) {
            String r = net.lyu323.unified.engine.SelfFrp.start(this);
            logEx("引擎", "I", r); toast(r);
            h.postDelayed(new Runnable() { @Override public void run() { renderUser(); } }, 700);
            return;
        }
        if ("OFR".equals(eng)) {
            if (tok.length() < 8) { toast("请先粘贴 OpenFrp 用户密钥"); extraCredDialog(eng); return; }
            String ids = card != null ? card.id : net.lyu323.unified.engine.EngineStore.get(this, eng, "ids");
            if (ids.length() == 0) {
                StringBuilder b = new StringBuilder();
                java.util.List<Card> list = extraCards(eng);
                for (int i = 0; i < list.size(); i++) {
                    if (b.length() > 0) b.append(',');
                    b.append(list.get(i).id);
                }
                ids = b.toString();
            }
            if (!hasKernel) {
                String msg = "OpenFrp 专用 frpc 内核未内置 · 官方启动参数 -u 密钥 -p " + ids;
                logEx("引擎", "E", msg); toast(msg); return;
            }
            net.lyu323.unified.engine.GenericKernel.start(this, eng,
                    net.lyu323.unified.engine.EngineRegistry.kernel(eng),
                    new String[]{"-u", tok, "-p", ids}, getFilesDir().getAbsolutePath(), null);
            logEx("引擎", "I", "OpenFrp 启动请求 · 隧道 " + ids + " · " + (auth.length() > 0 ? "已带会话" : "仅用户密钥"));
            toast("已请求启动");
            h.postDelayed(new Runnable() { @Override public void run() { renderUser(); } }, 700);
            return;
        }
        if ("CFD".equals(eng)) {
            if (!hasKernel) {
                String msg = "cloudflared 内核未内置（CI 注入后自动启用）";
                logEx("引擎", "E", msg); toast(msg); return;
            }
            String ps = net.lyu323.unified.engine.EngineStore.get(this, eng, "port");
            int port = 8080;
            try { port = Integer.parseInt(ps); } catch (Throwable ignored) {}
            net.lyu323.unified.engine.GenericKernel.start(this, eng,
                    net.lyu323.unified.engine.EngineRegistry.kernel(eng),
                    net.lyu323.unified.engine.QuickTunnel.argv(port),
                    getFilesDir().getAbsolutePath(), null);
            logEx("引擎", "I", "Cloudflare Quick Tunnel 启动请求 · 本地 " + port);
            toast("已请求启动");
            h.postDelayed(new Runnable() { @Override public void run() { renderUser(); } }, 700);
            return;
        }
        if (net.lyu323.unified.engine.SelfHosted.known(eng)) {
            String miss = net.lyu323.unified.engine.SelfHosted.missing(this, eng);
            if (miss.length() > 0) { toast(miss); extraCredDialog(eng); return; }
            if (!hasKernel) {
                String msg = net.lyu323.unified.engine.EngineRegistry.label(eng)
                        + " 官方客户端内核未内置（CI 注入后自动启用）";
                logEx("引擎", "E", msg); toast(msg); return;
            }
            net.lyu323.unified.engine.SelfHosted.stopOthers(eng);
            String[] argv = net.lyu323.unified.engine.SelfHosted.argv(this, eng);
            net.lyu323.unified.engine.GenericKernel.start(this, eng,
                    net.lyu323.unified.engine.EngineRegistry.kernel(eng), argv,
                    getFilesDir().getAbsolutePath(), null);
            logEx("引擎", "I", net.lyu323.unified.engine.SelfHosted.attribution(eng)
                    + " · 启动请求 · 自备服务端");
            toast("已请求启动");
            h.postDelayed(new Runnable() { @Override public void run() { renderUser(); } }, 700);
        }
    }
    private void stopExtra(String eng) {
        if ("SELF".equals(eng)) net.lyu323.unified.engine.SelfFrp.stop(this);
        else net.lyu323.unified.engine.GenericKernel.stop(eng);
        logEx("引擎", "I", "已请求停止 " + net.lyu323.unified.engine.EngineRegistry.label(eng));
        h.postDelayed(new Runnable() { @Override public void run() { renderUser(); } }, 500);
    }

    /** 扩展引擎凭据/参数弹窗：字段由注册表 mode 决定，不写死一套表单。 */
    private void extraCredDialog(final String eng) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(10), dp(18), dp(4));
        String[][] fields;
        if ("SELF".equals(eng)) fields = new String[][]{
            {"addr", "服务器地址"}, {"port", "服务器端口 (默认 7000)"}, {"token", "auth token (可空)"},
            {"type", "类型 tcp / http / udp"}, {"localPort", "本地端口"},
            {"remotePort", "远程端口 (http 可空)"}, {"domain", "绑定域名 (http 可空)"}};
        else if ("OFR".equals(eng)) fields = new String[][]{
            {"token", "用户密钥 (启动 -u 用)"}, {"auth", "Authorization (会话接口，可空)"},
            {"ids", "隧道 ID，逗号分隔 (可空=全部)"}};
        else if (net.lyu323.unified.engine.SelfHosted.known(eng))
            fields = net.lyu323.unified.engine.SelfHosted.fields(eng);
        else fields = new String[][]{{"port", "本地端口 (Quick Tunnel 指向它)"}};
        final java.util.ArrayList<EditText> eds = new java.util.ArrayList<EditText>();
        for (int i = 0; i < fields.length; i++) {
            b.addView(sub(fields[i][1], 10), lp(0, 8));
            final EditText et = new EditText(this);
            et.setSingleLine(true);
            et.setText(net.lyu323.unified.engine.EngineStore.get(this, eng, fields[i][0]));
            et.setTag(fields[i][0]);
            et.setBackground(editBg());
            eds.add(et);
            b.addView(et, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        niceBuilder().setTitle(net.lyu323.unified.engine.EngineRegistry.label(eng) + " · 参数 / 凭据")
            .setView(b).setPositiveButton("保存", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    for (int i = 0; i < eds.size(); i++) {
                        EditText et = eds.get(i);
                        net.lyu323.unified.engine.EngineStore.put(UnifiedActivity.this, eng,
                                String.valueOf(et.getTag()), et.getText().toString().trim());
                    }
                    logEx("引擎", "I", "已保存 " + eng + " 参数");
                    toast("已保存");
                    renderUser();
                    if ("OFR".equals(eng)) pullExtraRemote(eng);
                }
            }).setNegativeButton("取消", null).show();
    }

    private void extraLogDialog(String eng) {
        String t = net.lyu323.unified.engine.GenericKernel.readLog(this, eng);
        if (t.length() == 0) t = net.lyu323.unified.engine.GenericKernel.log(eng);
        if (t.length() == 0) t = "暂无内核输出，点「启动」后会写到这里。";
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(10), dp(18), dp(4));
        TextView v = sub(t, 11); v.setSingleLine(false);
        b.addView(v, lp(0, 0));
        niceBuilder().setTitle(net.lyu323.unified.engine.EngineRegistry.label(eng) + " · 内核日志")
            .setView(b).setPositiveButton("关闭", null).show();
    }

    /** 官方 OPENAPI 拉数据；SELF / CFD 无账号接口，只同步本机状态。 */
    private void pullExtraRemote(final String eng) {
        if (!"OFR".equals(eng)) {
            renderTunnelCards(); renderNodeStats(); renderUser(); return;
        }
        final String tok = net.lyu323.unified.engine.EngineStore.get(this, eng, "token");
        final String auth = net.lyu323.unified.engine.EngineStore.get(this, eng, "auth");
        if (tok.length() < 8 && auth.length() < 8) { toast("请先粘贴用户密钥"); extraCredDialog(eng); return; }
        new Thread(new Runnable() {
            @Override public void run() {
                String rows = "", nodesRaw = "", info = "";
                try {
                    rows = net.lyu323.unified.engine.OpenFrpApi.getAllProxies(tok);
                    logEx("引擎", "I", "OpenFrp /api?action=getallproxies 已返回");
                } catch (Exception e) { logEx("引擎", "E", "OpenFrp 隧道拉取失败：" + e.getMessage()); }
                if (auth.length() >= 8) {
                    try {
                        String p = net.lyu323.unified.engine.OpenFrpApi.getUserProxies(auth);
                        if (net.lyu323.unified.engine.OpenFrpApi.proxyRows(p).size() > 0) rows = "";
                        // 会话接口字段更全，优先替换成同一格式的行数据
                        if (rows.length() == 0) rows = p;
                    } catch (Exception e) { logEx("引擎", "E", "OpenFrp 会话隧道拉取失败：" + e.getMessage()); }
                    try { nodesRaw = net.lyu323.unified.engine.OpenFrpApi.getNodeList(auth); }
                    catch (Exception e) { logEx("引擎", "E", "OpenFrp 节点拉取失败：" + e.getMessage()); }
                    try { info = net.lyu323.unified.engine.OpenFrpApi.getUserInfo(auth); }
                    catch (Exception e) { logEx("引擎", "E", "OpenFrp 资料拉取失败：" + e.getMessage()); }
                }
                final String r = rows, n = nodesRaw, u = info;
                runOnUiThread(new Runnable() {
                    @Override public void run() { applyExtraData(eng, r, n, u); }
                });
            }
        }, "ofr-api").start();
    }

    private void applyExtraData(String eng, String rows, String nodesRaw, String info) {
        java.util.ArrayList<String[]> list = net.lyu323.unified.engine.OpenFrpApi.simpleRows(rows);
        if (list.isEmpty()) list = net.lyu323.unified.engine.OpenFrpApi.proxyRows(rows);
        java.util.ArrayList<Card> fresh = new java.util.ArrayList<Card>();
        boolean up = "运行中".equals(net.lyu323.unified.engine.GenericKernel.state(eng));
        for (int i = 0; i < list.size(); i++) {
            String[] r = list.get(i);
            Card c = new Card();
            c.src = eng; c.id = r[0]; c.name = r[1]; c.type = r[2]; c.node = r[3];
            c.extra = r[4]; c.domain = r[5]; c.official = r[6];
            c.running = up; c.local = up ? "本机运行中" : "";
            fresh.add(c);
        }
        cards.removeAll(extraCards(eng)); cards.addAll(fresh);
        java.util.ArrayList<String[]> nl = net.lyu323.unified.engine.OpenFrpApi.nodeRows(nodesRaw);
        java.util.ArrayList<NodeCard> nf = new java.util.ArrayList<NodeCard>();
        for (int i = 0; i < nl.size(); i++) {
            String[] r = nl.get(i);
            NodeCard nd = new NodeCard();
            nd.src = eng; nd.id = r[0]; nd.name = r[1]; nd.state = r[2]; nd.ip = r[3];
            nf.add(nd);
        }
        nodes.removeAll(extraNodes(eng)); nodes.addAll(nf);
        if (info.length() > 0) net.lyu323.unified.engine.EngineStore.put(this, eng,
                "userFields", net.lyu323.unified.engine.OpenFrpApi.userFields(info));
        renderTunnelCards(); renderNodeStats(); renderNodeCards(); renderUser();
        logEx("引擎", "I", "OpenFrp 官方数据已同步 · 隧道 " + fresh.size() + " 条 · 节点 " + nf.size() + " 个");
    }

    /** v6.5.11：与 CHM / MEF 同款账户卡；管理动作收进「樱花工具箱」。 */
    private View sakuraUserCard(boolean on) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(13), dp(14), dp(13));
        GradientDrawable g = new GradientDrawable();
        g.setColor(SOFT); g.setCornerRadius(dp(16)); g.setStroke(1, LINE);
        c.setBackground(g);
        java.util.LinkedHashMap<String, String> f = sakuraFields();
        c.addView(mefCardHead("SAK", "Sakura Frp",
                !on ? mefBadge(false)
                    : f.isEmpty() ? badgeView("◌  待验证", 0xFF9A8790, 0xFFF4EFF1)
                                  : badgeView("●  已验证", 0xFF4E8C6A, 0xFFE9F5EE)),
                new LinearLayout.LayoutParams(MATCH, WRAP));
        String t = net.lyu323.unified.sakura.SakuraStore.userTitle(this);
        String m = net.lyu323.unified.sakura.SakuraStore.userMail(this);
        if (t.length() > 0 || m.length() > 0) {
            if (t.length() > 0) c.addView(title(t, 15, true), lp(0, 10));
            if (m.length() > 0) c.addView(sub(m, 12), lp(0, 4));
        } else {
            c.addView(sub(on ? "已保存访问密钥，正在向官方核对账号资料…"
                    : "粘贴官网访问密钥后显示账号资料、套餐与隧道额度", 12), lp(0, 10));
        }
        c.addView(accountSummary("SAK"), lp(0, 8));
        addAccountHighlights(c, f, false);
        addAccountFields(c, f, false);
        String sync = net.lyu323.unified.sakura.SakuraStore.lastSync(this);
        c.addView(syncStateRow(f.isEmpty()
                ? "官方资料未返回  ·  可点「刷新数据」或到工具箱核对"
                : "官方资料已同步  ·  数据来自 /user/info" + (sync.length() > 0 ? "  ·  " + sync : ""),
                f.isEmpty() ? MUTED : STATE_OK), lp(0, 10));
        c.addView(mefActionRow("登录 / 切换 SAK", new View.OnClickListener() {
            @Override public void onClick(View v) { sakuraTokenDialog(); }
        }, "樱花工具箱", new View.OnClickListener() {
            @Override public void onClick(View v) { sakuraToolboxDialog(); }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
        return c;
    }

    /** 官方 /user/info 字段网格，与 ME Frp 用同一套中文标签。 */
    private java.util.LinkedHashMap<String, String> sakuraFields() {
        java.util.LinkedHashMap<String, String> f = new java.util.LinkedHashMap<String, String>();
        try {
            org.json.JSONObject o = new org.json.JSONObject(
                    net.lyu323.unified.sakura.SakuraStore.userFields(this));
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                String v = o.optString(k, "");
                if (v.length() > 0) f.put(k, v);
            }
        } catch (Throwable ignored) {}
        return f;
    }

    /** 原 SAK 卡那一排管理按钮收进工具箱弹窗，卡面不再和另两家不一样。 */
    private void sakuraToolboxDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(16), dp(10), dp(16), dp(4));
        String[][] items = {
            {"隧道 ID", "targets"}, {"运行日志", "log"}, {"使用文档", "doc"},
            {"节点状态", "nodes"}, {"刷新数据", "refresh"}, {"打开官网", "site"}
        };
        for (int i = 0; i < items.length; i += 2) {
            LinearLayout r = row(null);
            r.addView(sakToolBtn(items[i][0], items[i][1]), lpw());
            if (i + 1 < items.length) r.addView(sakToolBtn(items[i + 1][0], items[i + 1][1]), lpw());
            b.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        boolean up = net.lyu323.unified.sakura.SakuraStore.running(this);
        b.addView(btn(up ? "停止全部" : "启动全部", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (net.lyu323.unified.sakura.SakuraStore.running(UnifiedActivity.this)) sakuraStop();
                else {
                    net.lyu323.unified.sakura.SakuraStore.setTargets(UnifiedActivity.this, "");
                    sakuraStart();
                }
            }
        }), lp(0, 10));
        niceBuilder().setTitle("樱花工具箱").setView(b)
            .setPositiveButton("关闭", null).show();
    }
    private View sakToolBtn(String label, final String act) {
        return btn(label, false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if ("targets".equals(act)) sakuraTargetsDialog();
                else if ("log".equals(act)) sakuraLogDialog();
                else if ("doc".equals(act)) openUrl("https://doc.natfrp.com/frpc/usage");
                else if ("nodes".equals(act)) showPage(1, true);
                else if ("refresh".equals(act)) { pullSakuraRemote(); toast("正在同步樱花官方数据…"); }
                else if ("site".equals(act)) openUrl("https://www.natfrp.com");
            }
        });
    }

    /** 用户中心只报「连接 / 目标 / 最近一条」，不再把内核实现细节摆到界面上。 */
    private String sakuraStatusLine() {
        boolean up = net.lyu323.unified.sakura.SakuraStore.running(this);
        String tg = net.lyu323.unified.sakura.SakuraStore.targets(this);
        int n = tg.length() == 0 ? sakCards().size() : tg.split(",").length;
        java.util.ArrayList<String> ls = new java.util.ArrayList<String>();
        for (String x : net.lyu323.unified.sakura.SakuraKernel.log().split("\n")) {
            if (x.trim().length() > 0) ls.add(x.trim());
        }
        String last = ls.isEmpty() ? "暂无内核输出" : ls.get(ls.size() - 1);
        if (last.length() > 60) last = last.substring(0, 60) + "…";
        return "连接 " + net.lyu323.unified.sakura.SakuraKernel.state()
                + "  ·  目标 " + n + " 条  ·  " + last;
    }

    private void sakuraTokenDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(10), dp(18), dp(4));
        final EditText e = new EditText(this);
        e.setHint("官网「用户信息 → 复制访问密钥」");
        e.setText(net.lyu323.unified.sakura.SakuraStore.token(this));
        e.setSingleLine(true);
        b.addView(e, new LinearLayout.LayoutParams(MATCH, WRAP));
        b.addView(sub("只保存在本机，不会写进 APK 或上传。", 10), lp(0, 8));
        niceBuilder().setTitle("Sakura Frp 访问密钥").setView(b)
            .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String t = e.getText().toString().trim();
                    net.lyu323.unified.sakura.SakuraStore.setToken(UnifiedActivity.this, t);
                    logEx("樱花", "I", t.length() > 0 ? "已保存访问密钥" : "已清除访问密钥");
                    toast(t.length() > 0 ? "已保存，正在同步官方数据" : "已清除");
                    if (t.length() > 0) pullSakuraRemote(); else renderUser();
                }
            }).setNegativeButton("取消", null).show();
    }

    private void sakuraTargetsDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(10), dp(18), dp(4));
        final EditText e = new EditText(this);
        e.setHint("留空自动启动全部，示例 114514,114516");
        e.setText(net.lyu323.unified.sakura.SakuraStore.targets(this));
        e.setSingleLine(true);
        b.addView(e, new LinearLayout.LayoutParams(MATCH, WRAP));
        b.addView(sub("官方 -f 参数：frpc -f <访问密钥>:<隧道ID,隧道ID…>", 10), lp(0, 8));
        niceBuilder().setTitle("樱花启动隧道 ID").setView(b)
            .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    net.lyu323.unified.sakura.SakuraStore.setTargets(
                            UnifiedActivity.this, e.getText().toString());
                    toast("已保存启动目标");
                    if (setBoxV != null) renderSettings();
                }
            }).setNegativeButton("取消", null).show();
    }

    // ================================================================ QQ 互联登录
    /** 打开官方授权页；APP Key 不进 APK，客户端流程只需 APP ID 与登记的回调地址。 */
    /** v6.5.8：先按官方要求取得用户对设备信息授权的同意，再声明给 OpenSDK。 */
    private void qqLogin() {
        if (!net.lyu323.unified.qq.QQLogin.agreed(this)) { qqConsentDialog(); return; }
        qqSdkStart();
    }

    private void qqConsentDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(10), dp(18), dp(4));
        b.addView(sub("手Q OpenSDK 3.5.7 起要求接入方在用户同意后才能声明设备信息授权，"
                + "否则登录会返回 -6「用户未授权」。", 11), lp(0, 0));
        b.addView(sub("本 App 仅向 SDK 声明机型（Build.MODEL）用于完成 QQ 登录授权，"
                + "不读取、不上传其它设备信息；APP Key 不进安装包。", 11), lp(0, 8));
        niceBuilder().setTitle("QQ 登录 · 授权说明").setView(b)
            .setPositiveButton("同意并继续", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    net.lyu323.unified.qq.QQLogin.setAgreed(UnifiedActivity.this, true);
                    logEx("QQ", "I", "用户已同意设备信息授权说明");
                    qqSdkStart();
                }
            })
            .setNegativeButton("取消", null).show();
    }

    /** v6.5.7：走 QQ 互联官方 Android SDK，授权结果由 AuthActivity → onActivityResult 送回。 */
    private void qqSdkStart() {
        boolean ok = net.lyu323.unified.qq.QQSdkLogin.start(this,
                new net.lyu323.unified.qq.QQLogin.Callback() {
            @Override public void onDone(final boolean ok, final String msg) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        logEx("QQ", ok ? "I" : "E", msg);
                        try { renderUser(); } catch (Throwable ignored) {}
                        toast(msg);
                    }
                });
            }
        });
        logEx("QQ", "I", "发起 QQ SDK 授权 · APP ID "
                + net.lyu323.unified.qq.QQLogin.APP_ID + " · SDK 3.5.20"
                + " · 机型授权声明已开启");
        if (!ok) toast("无法发起 QQ 授权，看运行日志");
    }

    private void qqLogout() {
        net.lyu323.unified.qq.QQSdkLogin.logout(this);
        logEx("QQ", "I", "已退出 QQ 互联登录");
        toast("已退出 QQ 登录");
        renderUser();
    }

    /** SDK 模式不依赖 H5 回调地址；这里给出可核对的真实接入信息。 */
    private void qqSdkInfo() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(10), dp(18), dp(4));
        b.addView(sub("QQ 互联官方 Android SDK 3.5.20（open_sdk_lite.jar，随源码入库）", 11), lp(0, 0));
        b.addView(sub("APP ID " + net.lyu323.unified.qq.QQLogin.APP_ID
                + "  ·  回跳 scheme tencent" + net.lyu323.unified.qq.QQLogin.APP_ID, 11), lp(0, 8));
        b.addView(sub("授权在手Q 中完成，结果经 AuthActivity → onActivityResult 回到本 App；"
                + "APP Key 只用于服务端换 token，不进 APK。", 11), lp(0, 8));
        niceBuilder().setTitle("QQ 互联 · 接入信息").setView(b)
            .setPositiveButton("知道了", null).show();
    }

    /** 回调地址必须与 QQ 互联控制台「基本信息」里登记的完全一致，否则授权页会拒绝。 */
    private void qqRedirectDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(10), dp(18), dp(4));
        b.addView(sub("在 QQ 互联 → 应用管理 → 基本信息，把回调地址填成下面这一串，保存后再授权。", 11), lp(0, 0));
        final EditText e = new EditText(this);
        e.setText(net.lyu323.unified.qq.QQLogin.redirect(this));
        e.setTextSize(12); e.setTextColor(TEXT);
        e.setPadding(dp(12), dp(9), dp(12), dp(9));
        e.setBackground(editBg());
        b.addView(e, lp(0, 10));
        b.addView(sub("APP ID " + net.lyu323.unified.qq.QQLogin.APP_ID
                + "  ·  APP Key 仅服务端换 token 用，本 App 走客户端流程不内置", 10), lp(0, 8));
        niceBuilder().setTitle("QQ 互联 · 回调地址").setView(b)
            .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String v = e.getText().toString().trim();
                    if (v.length() < 8) { toast("地址太短"); return; }
                    net.lyu323.unified.qq.QQLogin.setRedirect(UnifiedActivity.this, v);
                    logEx("QQ", "I", "回调地址已设为 " + v);
                    toast("已保存，请确认控制台里完全一致");
                }
            })
            .setNeutralButton("API 列表", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    openUrl(net.lyu323.unified.qq.QQLogin.DOC);
                }
            }).show();
    }

    /** v6.5.11：只留头像、QQ 号、登录时间与过期时间；扩展资料收在「详细资料」。 */
    private View qqUserCard(boolean on) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(13), dp(14), dp(13));
        GradientDrawable g = new GradientDrawable();
        g.setColor(SOFT); g.setCornerRadius(dp(16)); g.setStroke(1, LINE);
        c.setBackground(g);
        c.addView(mefCardHead("QQ", "QQ 互联", on),
                new LinearLayout.LayoutParams(MATCH, WRAP));
        if (on) {
            LinearLayout head = row(null);
            head.setGravity(android.view.Gravity.CENTER_VERTICAL);
            head.addView(qqAvatarView(), new LinearLayout.LayoutParams(dp(44), dp(44)));
            LinearLayout labels = new LinearLayout(this);
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.setPadding(dp(12), 0, 0, 0);
            String nick = net.lyu323.unified.qq.QQLogin.nickname(this);
            labels.addView(title(nick.length() > 0 ? nick : "QQ 用户", 15, true), lp(0, 0));
            labels.addView(sub("QQ 互联", 10), lp(0, 3));
            head.addView(labels, new LinearLayout.LayoutParams(0, WRAP, 1));
            c.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));
        } else {
            c.addView(sub("点「QQ 授权登录」由官方 SDK 拉起手Q 完成", 11), lp(0, 10));
        }
        c.addView(sub(net.lyu323.unified.qq.QQLogin.shortLine(this), 12), lp(0, 10));
        c.addView(sub(net.lyu323.unified.qq.QQLogin.timeLine(this), 11), lp(0, 4));
        c.addView(mefActionRow(on ? "详细资料" : "QQ 授权登录", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (net.lyu323.unified.qq.QQLogin.logged(UnifiedActivity.this)) qqDetailDialog();
                else qqLogin();
            }
        }, on ? "退出 QQ" : "官方文档", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (net.lyu323.unified.qq.QQLogin.logged(UnifiedActivity.this)) qqLogout();
                else openUrl(net.lyu323.unified.qq.QQLogin.DOC);
            }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
        return c;
    }

    /** v6.5.10：官方 get_user_info 返回的扩展资料，一次性铺开。 */
    private void qqDetailDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(10), dp(18), dp(4));
        TextView t = sub(net.lyu323.unified.qq.QQLogin.detailText(this), 12);
        t.setSingleLine(false);
        b.addView(t, lp(0, 0));
        niceBuilder().setTitle("QQ 互联 · 详细资料").setView(b)
            .setNeutralButton("刷新资料", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { qqRefreshProfile(); }
            }).setPositiveButton("关闭", null).show();
    }

    private void qqRefreshProfile() {
        logEx("QQ", "I", "正在刷新 QQ 资料 · get_user_info");
        net.lyu323.unified.qq.QQLogin.refreshProfile(this,
                new net.lyu323.unified.qq.QQLogin.Callback() {
            @Override public void onDone(final boolean ok, final String msg) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        logEx("QQ", ok ? "I" : "E", msg);
                        try { renderUser(); } catch (Throwable ignored) {}
                        toast(msg);
                    }
                });
            }
        });
    }

    /** 官方头像异步加载为圆形，失败保留首字母占位。 */
    private View qqAvatarView() {
        final android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        GradientDrawable ph = new GradientDrawable();
        ph.setColor(0xFFDDEDE4); ph.setCornerRadius(dp(22)); ph.setStroke(1, LINE);
        iv.setBackground(ph);
        final String url = net.lyu323.unified.qq.QQLogin.avatar(this);
        if (url.length() == 0) return iv;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    java.net.HttpURLConnection cn = (java.net.HttpURLConnection)
                            new java.net.URL(url).openConnection();
                    cn.setConnectTimeout(10000); cn.setReadTimeout(10000);
                    cn.setRequestProperty("User-Agent", "UnifiedLauncher/QQConnect");
                    java.io.InputStream in = cn.getInputStream();
                    final android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(in);
                    try { in.close(); } catch (Throwable ignored) {}
                    if (bm == null) return;
                    int side = Math.min(bm.getWidth(), bm.getHeight());
                    android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(
                            side, side, android.graphics.Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas cv = new android.graphics.Canvas(out);
                    android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                    cv.drawCircle(side / 2f, side / 2f, side / 2f, pt);
                    pt.setXfermode(new android.graphics.PorterDuffXfermode(
                            android.graphics.PorterDuff.Mode.SRC_IN));
                    cv.drawBitmap(bm, (side - bm.getWidth()) / 2f, (side - bm.getHeight()) / 2f, pt);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            try { iv.setBackground(null); iv.setImageBitmap(out); }
                            catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}
            }
        }, "qq-avatar").start();
        return iv;
    }

    private void sakuraLogDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(16), dp(10), dp(16), dp(4));
        String s = net.lyu323.unified.sakura.SakuraKernel.log();
        TextView t = sub(s.length() > 0 ? s : "暂无内核输出", 11);
        t.setSingleLine(false);
        b.addView(t, lp(0, 0));
        niceBuilder().setTitle("樱花内核日志").setView(b)
            .setPositiveButton("关闭", null).show();
    }

    private java.util.List<Card> sakCards() {
        java.util.ArrayList<Card> out = new java.util.ArrayList<Card>();
        for (int i = 0; i < cards.size(); i++)
            if ("SAK".equals(cards.get(i).src)) out.add(cards.get(i));
        return out;
    }
    private java.util.List<NodeCard> sakNodes() {
        java.util.ArrayList<NodeCard> out = new java.util.ArrayList<NodeCard>();
        for (int i = 0; i < nodes.size(); i++)
            if ("SAK".equals(nodes.get(i).src)) out.add(nodes.get(i));
        return out;
    }

    /** 缓存优先 + 后台拉 OpenAPI v4 三件套：用户资料、隧道、节点。 */
    private void pullSakuraRemote() {
        final String tok = net.lyu323.unified.sakura.SakuraStore.token(this);
        if (tok.length() < 8) {
            cards.removeAll(sakCards()); nodes.removeAll(sakNodes());
            renderTunnelCards(); renderNodeStats(); renderNodeCards();
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    org.json.JSONObject info =
                            net.lyu323.unified.sakura.SakuraApi.userInfo(tok);
                    net.lyu323.unified.sakura.SakuraStore.saveUser(UnifiedActivity.this, info);
                } catch (Exception e) { logEx("樱花", "E", "资料拉取失败：" + e.getMessage()); }
                try {
                    final org.json.JSONArray ts =
                            net.lyu323.unified.sakura.SakuraApi.tunnels(tok);
                    net.lyu323.unified.sakura.SakuraStore.sp(UnifiedActivity.this)
                            .edit().putString("tunnels_cache", ts.toString()).commit();
                    runOnUiThread(new Runnable() {
                        @Override public void run() { applySakuraTunnels(ts); }
                    });
                } catch (Exception e) { logEx("樱花", "E", "隧道拉取失败：" + e.getMessage()); }
                try {
                    final org.json.JSONArray ns =
                            net.lyu323.unified.sakura.SakuraApi.nodes(tok);
                    runOnUiThread(new Runnable() {
                        @Override public void run() { applySakuraNodes(ns); }
                    });
                } catch (Exception e) { logEx("樱花", "E", "节点拉取失败：" + e.getMessage()); }
                try {
                    // 官方 /node/stats 给实时在线与负载，覆盖 /nodes 里由 flag 推的静态状态
                    final org.json.JSONArray st =
                            net.lyu323.unified.sakura.SakuraApi.nodeStats(tok);
                    runOnUiThread(new Runnable() {
                        @Override public void run() { applySakuraNodeStats(st); }
                    });
                } catch (Exception e) { logEx("樱花", "E", "节点状态拉取失败：" + e.getMessage()); }
                // v6.5.11：官方数据刷新同步带回每日流量，趋势卡跟着更新
                try { pullSakuraDailyFlow(); } catch (Throwable ignored) {}
            }
        }, "sakura-api").start();
    }

    private void applySakuraTunnels(org.json.JSONArray arr) {
        java.util.ArrayList<Card> fresh = new java.util.ArrayList<Card>();
        String targets = net.lyu323.unified.sakura.SakuraStore.targets(this);
        for (int i = 0; i < arr.length(); i++) {
            org.json.JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String[] r = net.lyu323.unified.sakura.SakuraApi.tunnelRow(o);
            Card c = new Card();
            c.src = "SAK"; c.id = r[0]; c.name = r[1]; c.type = r[2];
            c.node = r[3]; c.extra = r[4]; c.domain = r[5];
            c.official = net.lyu323.unified.sakura.SakuraApi.onlineLabel(r[6]);
            c.conn = r.length > 8 ? r[8] : "";
            c.local = net.lyu323.unified.sakura.SakuraKernel.isRunning() ? "本机运行中" : "";
            c.running = net.lyu323.unified.sakura.SakuraKernel.isRunning()
                    && (targets.length() == 0 || ("," + targets + ",").contains("," + c.id + ","));
            fresh.add(c);
        }
        cards.removeAll(sakCards());
        cards.addAll(fresh);
        syncLocalStates(); refreshInfo();
        syncSakuraLocalStates();
        renderTunnelCards(); renderNodeStats();
        if (setBoxV != null) renderSettings();
        runOnUiThread(new Runnable() { @Override public void run() { renderUser(); } });
        logEx("樱花", "I", "官方隧道已同步 · " + fresh.size() + " 条");
    }

    private void applySakuraNodes(org.json.JSONArray arr) {
        java.util.ArrayList<NodeCard> fresh = new java.util.ArrayList<NodeCard>();
        for (int i = 0; i < arr.length(); i++) {
            org.json.JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String[] r = net.lyu323.unified.sakura.SakuraApi.nodeRow(o);
            NodeCard n = new NodeCard();
            n.src = "SAK"; n.id = r[0]; n.name = r[1]; n.state = r[2];
            n.area = r[3]; n.group = r[4]; n.web = r[5]; n.udp = r[6]; n.ip = r[7];
            fresh.add(n);
        }
        nodes.removeAll(sakNodes());
        nodes.addAll(fresh);
        renderNodeStats(); renderNodeCards();
    }

    /** v6.5.9：按官方 /node/stats 的 id 合并实时在线 / 负载到已渲染的 SAK 节点卡。 */
    private void applySakuraNodeStats(org.json.JSONArray arr) {
        java.util.HashMap<String, String> st = new java.util.HashMap<String, String>();
        for (int i = 0; i < arr.length(); i++) {
            org.json.JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String id = String.valueOf(o.opt("id"));
            String state = o.optString("state", "");
            if (id.length() > 0 && state.length() > 0) st.put(id, state);
        }
        if (st.isEmpty()) return;
        boolean hit = false;
        for (int i = 0; i < nodes.size(); i++) {
            NodeCard n = nodes.get(i);
            String v = st.get(n.id);
            if (v == null || !"SAK".equals(n.src)) continue;
            n.state = v; hit = true;
        }
        if (hit) { renderNodeStats(); renderNodeCards(); }
    }

    /** v6.5.4：和 CHM / MEF 一样，启动动作由前台服务承载，用户不需要管「内核」。 */
    private void sakuraStart() {
        String tok = net.lyu323.unified.sakura.SakuraStore.token(this);
        if (tok.length() < 8) { toast("请先粘贴樱花访问密钥"); showPage(4, true); return; }
        String ids = net.lyu323.unified.sakura.SakuraStore.targets(this);
        if (ids.length() == 0) {
            StringBuilder b = new StringBuilder();
            java.util.List<Card> list = sakCards();
            for (int i = 0; i < list.size(); i++) {
                if (b.length() > 0) b.append(',');
                b.append(list.get(i).id);
            }
            ids = b.toString();
        }
        if (ids.length() == 0) { toast("先在「我的 → SAK」刷新官方数据"); return; }
        // v6.5.8：官方旧版 frpc 一个进程只能连一个节点，启动全部时按节点收敛
        String scoped = net.lyu323.unified.sakura.SakuraApi.sameNodeIds(this, ids);
        if (!scoped.equals(ids))
            logEx("樱花", "I", "跨节点目标已按同一节点收敛：" + ids + " → " + scoped
                    + " · 其余节点请分别点启动");
        ids = scoped;
        net.lyu323.unified.sakura.SakuraStore.setTargets(this, ids);
        net.lyu323.unified.sakura.SakuraService.startTunnels(this, ids);
        logEx("樱花", "I", "启动请求 · 前台服务 · 目标 " + ids
                + " · " + net.lyu323.unified.sakura.SakuraKernel.diag(this));
        toast("已请求启动 " + ids.split(",").length + " 条樱花隧道");
        new android.os.Handler().postDelayed(new Runnable() {
            @Override public void run() {
                syncSakuraLocalStates(); renderUser(); renderTunnelCards();
                pullSakuraRemote();   // 官方在线状态常延迟，启动后主动回查一次
            }
        }, 3500);
        new android.os.Handler().postDelayed(new Runnable() {
            @Override public void run() { pullSakuraRemote(); renderTunnelCards(); }
        }, 9000);
    }

    private void sakuraStop() {
        net.lyu323.unified.sakura.SakuraService.stopTunnels(this);
        net.lyu323.unified.sakura.SakuraKernel.stop(this);
        logEx("樱花", "I", "已请求停止全部樱花隧道");
        toast("已停止");
        syncSakuraLocalStates(); renderUser(); renderTunnelCards();
    }

    /**
     * v6.5.4：把樱花前台服务的真实状态回写到 SAK 卡片。
     * 用户没点停止之前，即使内核正在 30 秒重连窗口，也保持「连接中」而不是闪成未运行；
     * c.local 只放本机短语，状态行自己拼「官方 X · 本机 Y」，不再重复两遍。
     */
    private boolean syncSakuraLocalStates() {
        boolean wanted = net.lyu323.unified.sakura.SakuraStore.running(this);
        String state = net.lyu323.unified.sakura.SakuraKernel.state();
        String tg = net.lyu323.unified.sakura.SakuraStore.targets(this);
        boolean changed = false;
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            if (!"SAK".equals(c.src)) continue;
            boolean covered = tg.length() == 0
                    || ("," + tg + ",").contains("," + c.id + ",");
            boolean on = wanted && covered && !"启动失败".equals(state);
            String local;
            if (!wanted || !covered) local = "";
            else if ("运行中".equals(state)) local = "本机运行中";
            else if ("启动失败".equals(state)) local = "本机启动失败 · SAK";
            else local = "本机重连中 · SAK";
            if (c.running != on || !local.equals(c.local)) {
                c.running = on; c.local = local; changed = true;
            }
        }
        if (changed) renderTunnelCards();
        return changed;
    }

    private void showSakuraTunnelMenu(View anchor, final Card c) {
        try { if (tunnelPopup != null && tunnelPopup.isShowing()) tunnelPopup.dismiss(); }
        catch (Throwable ignored) {}
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(6), dp(7), dp(6), dp(7));
        TextView hd = sub("#" + c.id + "  " + c.name + "  ·  SAK", 11);
        hd.setPadding(dp(13), dp(3), dp(13), dp(7));
        inner.addView(hd, new LinearLayout.LayoutParams(MATCH, WRAP));
        final String[] items = {"查看详情", "复制访问地址", "设为启动目标",
                "启动这条", "停止这条", "内核日志", "打开官网"};
        final Runnable[] acts = {
            new Runnable() { @Override public void run() { tunnelDetail(c); } },
            new Runnable() { @Override public void run() {
                if (c.domain.length() == 0) { toast("官方未给连接地址"); return; }
                copy(c.domain); toast("已复制访问地址"); } },
            new Runnable() { @Override public void run() {
                net.lyu323.unified.sakura.SakuraStore.setTargets(UnifiedActivity.this, c.id);
                toast("已设为启动目标 #" + c.id); } },
            new Runnable() { @Override public void run() { startSakuraFor(c); } },
            new Runnable() { @Override public void run() { sakuraStop(); } },
            new Runnable() { @Override public void run() { sakuraLogDialog(); } },
            new Runnable() { @Override public void run() { openUrl("https://www.natfrp.com"); } }
        };
        for (int i = 0; i < items.length; i++) {
            TextView t = new TextView(this);
            t.setText(items[i]); t.setTextSize(14); t.setTextColor(TEXT);
            t.setPadding(dp(15), dp(10), dp(15), dp(10));
            final int idx = i;
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (tunnelPopup != null) tunnelPopup.dismiss(); } catch (Throwable ignored) {}
                    try { acts[idx].run(); } catch (Throwable ex) { toast("操作失败：" + ex.getMessage()); }
                }
            });
            inner.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        int pm = net.lyu323.unified.Theme.navMaterial(this);
        if (pm != 0) sv.setBackground(glassCapsule(18f, pm == 2,
                (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(this) / 100f)));
        else {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(CARD); bg.setCornerRadius(dp(18)); bg.setStroke(1, LINE);
            sv.setBackground(bg);
        }
        sv.addView(inner, new ScrollView.LayoutParams(MATCH, WRAP));
        int W = dp(246);
        sv.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.UNSPECIFIED);
        int[] loc = new int[2]; anchor.getLocationOnScreen(loc);
        int scrW = getResources().getDisplayMetrics().widthPixels;
        int x = Math.max(dp(12), Math.min(loc[0] + anchor.getWidth() - W, scrW - W - dp(12)));
        PopupWindow pw = new PopupWindow(sv, W, Math.min(sv.getMeasuredHeight(), dp(300)), true);
        pw.setOutsideTouchable(true); pw.setFocusable(true);
        pw.setBackgroundDrawable(new ColorDrawable(0));
        pw.setElevation(dp(12));
        pw.setOnDismissListener(new PopupWindow.OnDismissListener() {
            @Override public void onDismiss() { tunnelPopup = null; }
        });
        try { pw.showAtLocation(anchor, Gravity.NO_GRAVITY, x, loc[1]); }
        catch (Throwable t) { toast("无法展开菜单"); return; }
        tunnelPopup = pw;
    }

    private void renderUser() {
        if (userBoxV == null) return;
        userBoxV.removeAllViews();

        // ---- ChmlFrp 账号卡 ----
        boolean chmOn = false;
        try { chmOn = token().length() > 0; } catch (Throwable ignored) {}
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        GradientDrawable g = new GradientDrawable();
        g.setColor(PINKBG); g.setCornerRadius(dp(16)); g.setStroke(1, PINK);
        card.setBackground(g);
        card.addView(mefCardHead("CHM", "ChmlFrp", chmBadge()),
                new LinearLayout.LayoutParams(MATCH, WRAP));
        if (userTitle.length() > 0 || userMail.length() > 0) {
            if (userTitle.length() > 0)
                card.addView(title(userTitle, 15, true), lp(0, 10));
            if (userMail.length() > 0)
                card.addView(sub(userMail, 12), lp(0, 4));
        } else {
            card.addView(sub(chmOn
                    ? (chmAuthOk == -1 ? "本地仍保存访问密钥，但官方未接受该凭据；重新登录后即可恢复资料"
                                      : (chmAuthOk == 0
                                          ? "官方暂未返回账号资料，可点「重新登录」或「重试验证」"
                                          : "已保存访问密钥，正在向官方核对账号资料…"))
                    : "登录后显示账号资料、套餐与隧道额度", 12), lp(0, 10));
        }
        card.addView(accountSummary("CHM"), lp(0, 8));

        addAccountHighlights(card, userFields, true);
        addAccountFields(card, userFields, true);
        if (chmOn) card.addView(syncStateRow(chmSyncText(),
                chmAuthOk == -1 ? STATE_ERR : chmAuthOk == 1 ? STATE_OK : MUTED), lp(0, 10));
        if (chmOn && chmAuthOk != 1) {
            LinearLayout rr = row(null);
            rr.addView(btn("重新登录", true, new View.OnClickListener() {
                @Override public void onClick(View v) { loginDialog(); }
            }), lpw());
            rr.addView(btn("重试验证", false, new View.OnClickListener() {
                @Override public void onClick(View v) { verifyChmLogin(true); toast("正在核对登录态…"); }
            }), lpw());
            card.addView(rr, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        card.addView(mefActionRow("登录 / 切换 CHM", new View.OnClickListener() {
            @Override public void onClick(View v) { loginDialog(); }
        }, "打开 ChmlFrp 官网", new View.OnClickListener() {
            @Override public void onClick(View v) { openPanel(); }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
        userBoxV.addView(userFold("CHM", "ChmlFrp", card, chmOn), lp(0, 0));

        // ---- ME Frp 账号卡 ----
        boolean mefOn = net.lyu323.unified.mef.MefStore.logged(this);
        LinearLayout mefCard = new LinearLayout(this);
        mefCard.setOrientation(LinearLayout.VERTICAL);
        mefCard.setPadding(dp(14), dp(13), dp(14), dp(13));
        GradientDrawable mg = new GradientDrawable();
        mg.setColor(0xFFF3F7FC); mg.setCornerRadius(dp(16)); mg.setStroke(1, 0xFFD6E2F0);
        mefCard.setBackground(mg);
        mefCard.addView(mefCardHead("MEF", "ME Frp", mefOn),
                new LinearLayout.LayoutParams(MATCH, WRAP));
        if (mefUserTitle.length() > 0 || mefUserMail.length() > 0) {
            if (mefUserTitle.length() > 0)
                mefCard.addView(title(mefUserTitle, 15, true), lp(0, 10));
            if (mefUserMail.length() > 0)
                mefCard.addView(sub(mefUserMail, 12), lp(0, 4));
        } else {
            mefCard.addView(sub(mefOn ? "已保存访问密钥，正在向官方核对账号资料…"
                    : "支持浏览器一键授权、账号密码与访问密钥登录", 12), lp(0, 10));
        }
        mefCard.addView(accountSummary("MEF"), lp(0, 8));
        addAccountHighlights(mefCard, mefUserFields, false);
        addAccountFields(mefCard, mefUserFields, false);
        mefCard.addView(syncStateRow(mefUserFields.isEmpty()
                ? "官方资料未返回  ·  可点「刷新资料」或到工具箱核对"
                : "官方资料已同步  ·  数据来自 /auth/user/info",
                mefUserFields.isEmpty() ? MUTED : STATE_OK), lp(0, 10));
        if (mefOn) {
            final boolean signed = "已签到".equals(firstVal(mefUserFields, "今日签到"));
            LinearLayout sr = row(null);
            sr.addView(btn(signed ? "今日已签到" : "每日签到（免验证码）", !signed,
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (signed) { toast("今天已经签到过了，明天再来"); return; }
                    mefSignIn();
                }
            }), lpw());
            sr.addView(btn("刷新资料", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    lastMefPull = 0; pullMefRemote(); toast("正在刷新官方资料…");
                }
            }), lpw());
            mefCard.addView(sr, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        String gs = mefGlobalStats();
        if (gs.length() > 0) mefCard.addView(sub(gs, 10), lp(0, 8));
        mefCard.addView(mefActionRow("登录 / 切换 MEF", new View.OnClickListener() {
            @Override public void onClick(View v) { mefLoginMethodsDialog(); }
        }, "ME Frp 工具箱", new View.OnClickListener() {
            @Override public void onClick(View v) { mefToolboxDialog(); }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
        userBoxV.addView(userFold("MEF", "ME Frp", mefCard, mefOn), lp(12, 0));

        // ---- Sakura Frp 账号卡（v6.5.0 第三引擎）----
        boolean sakOn = net.lyu323.unified.sakura.SakuraStore.logged(this);
        userBoxV.addView(userFold("SAK", "Sakura Frp", sakuraUserCard(sakOn), sakOn), lp(12, 0));

        // ---- 扩展引擎（v6.6.0 注册表循环）----
        for (String ex : net.lyu323.unified.engine.EngineRegistry.extraIds()) {
            userBoxV.addView(userFold(ex, net.lyu323.unified.engine.EngineRegistry.label(ex),
                    extraEngineCard(ex), net.lyu323.unified.engine.EngineStore.logged(this, ex)), lp(12, 0));
        }

        // ---- QQ 互联账号卡（v6.5.5）----
        boolean qqOn = net.lyu323.unified.qq.QQLogin.logged(this);
        userBoxV.addView(userFold("QQ", "QQ 互联", qqUserCard(qqOn), qqOn), lp(12, 0));

        finishRefresh();
    }

    // ================================================================ ④ 日志页（图7 + 图8）
    // ================================================================ ④ 功能页（内置网站 + 绑定隧道·测试）
    private void fillToolsPage(LinearLayout box) {
        toolsRootV = box;
        renderTools();
    }

    /** 第二十一步：功能页顶部三段导航，沿用底部 Dock 的玻璃胶囊质感。 */
    private View buildToolsNav() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setPadding(dp(5), dp(5), dp(5), dp(5));
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(CARD); sg.setCornerRadius(dp(23)); sg.setStroke(1, LINE);
        seg.setBackground(sg); seg.setElevation(dp(4));
        // v6.7.3：连接配置收进 AI 助手折叠区，第三格留给后续新功能
        final String[] labels = {"内置网站", "AI 助手", "未知"};
        final String[] icons = {"\u25c9", "\u2726", "\u25cb"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            boolean on = (toolsTab == i);
            LinearLayout it = new LinearLayout(this);
            it.setOrientation(LinearLayout.VERTICAL);
            it.setGravity(Gravity.CENTER);
            it.setPadding(dp(4), dp(7), dp(4), dp(7));
            GradientDrawable ig = new GradientDrawable();
            ig.setColor(on ? (toolsTab == 2 ? BT_GREEN : ACCENT) : 0x00000000);
            ig.setCornerRadius(dp(18));
            it.setBackground(ig);
            TextView ic = new TextView(this);
            ic.setText(icons[i]); ic.setTextSize(12); ic.setGravity(Gravity.CENTER);
            ic.setTextColor(on ? Color.WHITE : ACCENT);
            it.addView(ic, lp(0, 0));
            TextView tx = new TextView(this);
            tx.setText(labels[i]); tx.setTextSize(11); tx.setGravity(Gravity.CENTER);
            tx.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
            tx.setTextColor(on ? Color.WHITE : (toolsTab == 2 ? 0xFF7E8B98 : MUTED));
            it.addView(tx, lp(0, 1));
            it.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (toolsTab == idx) { renderTools(); return; }
                    toolsTab = idx;
                    logEx("功能", "I", "切换功能子页 · " + labels[idx]);
                    renderTools();
                }
            });
            seg.addView(it, new LinearLayout.LayoutParams(0, WRAP, 1));
        }
        wrap.addView(seg, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView rf = new TextView(this);
        rf.setText("\u21bb"); rf.setTextSize(18); rf.setTextColor(ACCENT);
        rf.setGravity(Gravity.CENTER);
        GradientDrawable rg = new GradientDrawable();
        rg.setShape(GradientDrawable.OVAL);
        rg.setColor(CARD); rg.setStroke(1, LINE);
        rf.setBackground(rg); rf.setElevation(dp(3));
        rf.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doRefresh(); }
        });
        LinearLayout.LayoutParams rpp = new LinearLayout.LayoutParams(dp(40), dp(40));
        rpp.leftMargin = dp(10);
        wrap.addView(rf, rpp);
        return wrap;
    }

    /** 内置网站页顶部三格概览，不和下面状态卡重复。 */
    private View webOverview() {
        LinearLayout line = row(null);
        String[] lab = {"访问次数", "可下载文件", "公网链路"};
        String[] val = new String[3];
        try { val[0] = String.valueOf(net.lyu323.unified.BuiltinWeb.hits()); } catch (Throwable t) { val[0] = "—"; }
        try { val[1] = net.lyu323.unified.BuiltinWeb.files(UnifiedActivity.this).length + " 个"; } catch (Throwable t) { val[1] = "—"; }
        val[2] = linkShort();
        for (int i = 0; i < 3; i++) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(6), dp(11), dp(6), dp(11));
            GradientDrawable cg = new GradientDrawable();
            cg.setColor(CARD); cg.setCornerRadius(dp(14)); cg.setStroke(1, LINE);
            cell.setBackground(cg);
            TextView v = title(val[i], 12, true);
            v.setTextColor(i == 2 && val[i].startsWith("⚠") ? ACCENT_DEEP : ACCENT);
            v.setGravity(Gravity.CENTER); v.setSingleLine(true);
            v.setEllipsize(android.text.TextUtils.TruncateAt.END);
            cell.addView(v, lp(0, 0));
            TextView l = sub(lab[i], 10); l.setGravity(Gravity.CENTER);
            cell.addView(l, lp(0, 3));
            LinearLayout.LayoutParams cpp = new LinearLayout.LayoutParams(0, WRAP, 1);
            cpp.rightMargin = i < 2 ? dp(8) : 0;
            line.addView(cell, cpp);
        }
        return line;
    }
    private String linkShort() {
        String s = LinkTruth.readAny(this, "chmlfrp")[0];
        if (LinkTruth.OK.equals(s)) return "✓ 可访问";
        if (LinkTruth.VHOST.equals(s)) return "⚠ 未命中";
        if (LinkTruth.NOREPLY.equals(s)) return "⚠ 无响应";
        if (LinkTruth.LOCAL.equals(s)) return "⚠ 本机异常";
        if (LinkTruth.IDLE.equals(s)) return "○ 未运行";
        return "◌ 确认中";
    }

    /** 社区行：圆形徽章 + 标题 + 副标题 + 右箭头，整行可点。 */
    private View communityRow(String icon, int color, String ttl, String desc,
                              View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(4), dp(9), dp(4), dp(9));
        TextView b = new TextView(this);
        b.setText(icon); b.setTextSize(14); b.setGravity(Gravity.CENTER);
        b.setTextColor(color);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(26, Color.red(color), Color.green(color), Color.blue(color)));
        bg.setCornerRadius(dp(12));
        b.setBackground(bg);
        r.addView(b, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        TextView t = title(ttl, 13, true);
        mid.addView(t, lp(0, 0));
        TextView d = sub(desc, 10);
        d.setSingleLine(false);
        mid.addView(d, lp(0, 2));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, WRAP, 1);
        mp.leftMargin = dp(11);
        r.addView(mid, mp);
        if (l != null) {
            TextView arrow = new TextView(this);
            arrow.setText("\u203a"); arrow.setTextSize(19); arrow.setTextColor(0xFFC9AEB8);
            r.addView(arrow, new LinearLayout.LayoutParams(WRAP, WRAP));
            r.setOnClickListener(l);
        }
        return r;
    }
    private View communityDivider() {
        View v = new View(this);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, 1);
        p.leftMargin = dp(48);
        v.setLayoutParams(p);
        return v;
    }
    private void communityGroup(LinearLayout box, String name, String count, View[] rows) {
        LinearLayout hr = row(null);
        hr.setGravity(Gravity.CENTER_VERTICAL);
        TextView h = title(name, 14, true); h.setTextColor(ACCENT);
        hr.addView(h, new LinearLayout.LayoutParams(0, WRAP, 1));
        hr.addView(sub(count, 10), new LinearLayout.LayoutParams(WRAP, WRAP));
        box.addView(hr, lp(0, 18));
        LinearLayout c = card(null);
        c.setPadding(dp(10), dp(6), dp(10), dp(6));
        for (int i = 0; i < rows.length; i++) {
            c.addView(rows[i], lp(0, 0));
            if (i < rows.length - 1) c.addView(communityDivider(), lp(0, 0));
        }
        box.addView(c, lp(0, 8));
    }
    private View communityHero() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setPadding(dp(18), dp(18), dp(18), dp(16));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{PINK, CARD});
        g.setCornerRadius(dp(20)); g.setStroke(1, LINE);
        h.setBackground(g);
        LinearLayout top = row(null); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tag = sub("COMMUNITY  ·  社区", 10); tag.setTextColor(ACCENT);
        top.addView(tag, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView star = new TextView(this); star.setText("\u2726");
        star.setTextSize(20); star.setTextColor(ACCENT);
        top.addView(star, new LinearLayout.LayoutParams(WRAP, WRAP));
        h.addView(top, lp(0, 0));
        h.addView(title("一起把隧道玩明白", 18, true), lp(0, 6));
        TextView d = sub("官方入口、交流群、实用工具与关于信息，都收在这里。", 11);
        d.setSingleLine(false); h.addView(d, lp(0, 5));
        LinearLayout acts = row(null);
        acts.addView(btn("加入交流群", true, new View.OnClickListener() {
            @Override public void onClick(View v) { openQq(); }
        }), lpw());
        acts.addView(btn("检查更新", false, new View.OnClickListener() {
            @Override public void onClick(View v) { checkUpdate(); }
        }), lpw());
        h.addView(acts, new LinearLayout.LayoutParams(MATCH, WRAP));
        return h;
    }
    private View communityQuick() {
        final String[] ic = {"\u25c9", "\u25c8", "\u2726", "\u21bb"};
        final String[] lb = {"官网", "管理面板", "QQ 群", "检查更新"};
        final int[] cl = {ACCENT, STATE_INFO, STATE_OK, STATE_WARN};
        final View.OnClickListener[] ac = {
            new View.OnClickListener() { @Override public void onClick(View v) { openUrl("https://www.chmlfrp.net/"); } },
            new View.OnClickListener() { @Override public void onClick(View v) { openUrl("https://panel.chmlfrp.net/"); } },
            new View.OnClickListener() { @Override public void onClick(View v) { openQq(); } },
            new View.OnClickListener() { @Override public void onClick(View v) { checkUpdate(); } }
        };
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        for (int r = 0; r < 2; r++) {
            LinearLayout line = row(null);
            for (int q = 0; q < 2; q++) {
                final int i = r * 2 + q;
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(dp(8), dp(11), dp(8), dp(11));
                GradientDrawable cg = new GradientDrawable();
                cg.setColor(Color.argb(18, Color.red(cl[i]), Color.green(cl[i]), Color.blue(cl[i])));
                cg.setCornerRadius(dp(16)); cg.setStroke(1, LINE);
                cell.setBackground(cg);
                TextView a = new TextView(this);
                a.setText(ic[i]); a.setTextSize(18); a.setTextColor(cl[i]);
                a.setGravity(Gravity.CENTER);
                cell.addView(a, lp(0, 0));
                TextView t = title(lb[i], 11, true); t.setGravity(Gravity.CENTER);
                cell.addView(t, lp(0, 3));
                cell.setOnClickListener(ac[i]);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1);
                cp.rightMargin = q == 0 ? dp(8) : 0;
                line.addView(cell, cp);
            }
            outer.addView(line, lp(0, 8));
        }
        return outer;
    }

    private String appVersion() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Throwable t) { return "—"; }
    }
    private String firstPublicLink() {
        try {
            for (int i = 0; i < cards.size(); i++) {
                String d = cards.get(i).domain;
                if (d != null && d.indexOf('.') > 0)
                    return "https://" + d.replaceAll("^https?://", "").replaceAll("/.*$", "");
            }
        } catch (Throwable ignored) {}
        return "";
    }
    private void copyDiag() {
        StringBuilder b = new StringBuilder();
        b.append("版本 ").append(appVersion()).append('\n');
        b.append("ROM ").append(RomCompat.rom()).append('\n');
        b.append("电池 ").append(RomCompat.batteryLine(this)).append('\n');
        b.append("内核 ").append(kernelDiag()).append('\n');
        b.append("链路 ").append(LinkTruth.diag(this, "chmlfrp")).append('\n');
        b.append("登录 ").append(CredVault.diag(this)).append('\n');
        b.append("配置 ").append(configText()).append('\n');
        b.append("时间 ").append(nowHms());
        copy(b.toString()); toast("诊断信息已复制");
        logEx("社区", "I", "复制诊断信息 · 版本 " + appVersion());
    }
    private void simpleDialog(String ttl, String msg) {
        try {
            niceBuilder().setTitle(ttl).setMessage(msg)
                    .setPositiveButton("知道了", null).show();
        } catch (Throwable t) { toast(msg); }
    }

    private int communityTab = 0;
    private String communityCat = "\u5168\u90e8", communityQuery = "";
    private int communitySort = 0;

    private String nz(String s, String d) { return s == null || s.length() == 0 ? d : s; }

    /** 社区页内部二级导航：帖子广场 / 我的 / 发现。 */
    private View buildCommunityNav() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setPadding(dp(5), dp(5), dp(5), dp(5));
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(CARD); sg.setCornerRadius(dp(22)); sg.setStroke(1, LINE);
        seg.setBackground(sg); seg.setElevation(dp(3));
        final String[] lb = {"\u5e16\u5b50\u5e7f\u573a", "\u6211\u7684", "\u53d1\u73b0"};
        final String[] ic = {"\u25a4", "\u263a", "\u2726"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            boolean on = communityTab == i;
            LinearLayout it = new LinearLayout(this);
            it.setOrientation(LinearLayout.VERTICAL);
            it.setGravity(Gravity.CENTER);
            it.setPadding(dp(3), dp(6), dp(3), dp(6));
            GradientDrawable ig = new GradientDrawable();
            ig.setColor(on ? ACCENT : 0x00000000); ig.setCornerRadius(dp(17));
            it.setBackground(ig);
            TextView a = new TextView(this);
            a.setText(ic[i]); a.setTextSize(11); a.setTextColor(on ? Color.WHITE : ACCENT);
            a.setGravity(Gravity.CENTER);
            it.addView(a, lp(0, 0));
            TextView t = new TextView(this);
            t.setText(lb[i]); t.setTextSize(10); t.setGravity(Gravity.CENTER);
            t.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
            t.setTextColor(on ? Color.WHITE : MUTED);
            it.addView(t, lp(0, 1));
            it.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    communityTab = idx; renderTools();
                }
            });
            seg.addView(it, new LinearLayout.LayoutParams(0, WRAP, 1));
        }
        wrap.addView(seg, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView add = new TextView(this);
        add.setText("+"); add.setTextSize(22); add.setTextColor(Color.WHITE);
        add.setGravity(Gravity.CENTER);
        GradientDrawable ag = new GradientDrawable();
        ag.setShape(GradientDrawable.OVAL); ag.setColor(ACCENT);
        add.setBackground(ag); add.setElevation(dp(3));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPostEditor(null); }
        });
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
        ap.leftMargin = dp(10);
        wrap.addView(add, ap);
        return wrap;
    }

    private View statStrip(int[] s) {
        String[] lab = {"\u5e16\u5b50", "\u56de\u590d", "\u70b9\u8d5e", "\u4eca\u65e5\u65b0\u589e"};
        LinearLayout line = row(null);
        for (int i = 0; i < 4; i++) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(4), dp(10), dp(4), dp(10));
            GradientDrawable cg = new GradientDrawable();
            cg.setColor(CARD); cg.setCornerRadius(dp(13)); cg.setStroke(1, LINE);
            cell.setBackground(cg);
            TextView v = title(String.valueOf(s[i]), 16, true);
            v.setTextColor(ACCENT); v.setGravity(Gravity.CENTER);
            cell.addView(v, lp(0, 0));
            TextView l = sub(lab[i], 10); l.setGravity(Gravity.CENTER);
            cell.addView(l, lp(0, 2));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1);
            cp.rightMargin = i < 3 ? dp(6) : 0;
            line.addView(cell, cp);
        }
        return line;
    }
    private TextView chip(String s, int color, boolean on) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(11); t.setGravity(Gravity.CENTER);
        t.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
        t.setTextColor(on ? Color.WHITE : color);
        t.setPadding(dp(13), dp(7), dp(13), dp(7));
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? color : Color.argb(16, Color.red(color), Color.green(color), Color.blue(color)));
        g.setCornerRadius(dp(999)); g.setStroke(1, on ? color : LINE);
        t.setBackground(g);
        return t;
    }

    private void renderCommunity(LinearLayout box) {
        box.addView(buildCommunityNav(), lp(0, 4));
        if (communityTab == 0) renderForum(box);
        else if (communityTab == 1) renderMine(box);
        else renderDiscover(box);
    }

    private void renderForum(LinearLayout box) {
        int[] s = CommunityStore.stats(UnifiedActivity.this);
        box.addView(statStrip(s), lp(0, 12));


        LinearLayout main = card(null);
        main.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout sr = row(null); sr.setGravity(Gravity.CENTER_VERTICAL);
        final EditText se = new EditText(this);
        se.setHint("\u641c\u7d22\u6807\u9898 / \u5185\u5bb9 / \u4f5c\u8005");
        se.setText(communityQuery); se.setTextSize(12); se.setTextColor(TEXT);
        se.setSingleLine(true); se.setPadding(dp(11), dp(8), dp(11), dp(8));
        se.setBackground(editBg());
        sr.addView(se, new LinearLayout.LayoutParams(0, WRAP, 1));
        sr.addView(btn("\u641c\u7d22", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                communityQuery = se.getText().toString().trim(); renderTools();
            }
        }), new LinearLayout.LayoutParams(WRAP, WRAP));
        main.addView(sr, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout sr2 = row(null); sr2.setGravity(Gravity.CENTER_VERTICAL);
        final String[] sorts = {"\u6392\u5e8f\uff1a\u6700\u65b0", "\u6392\u5e8f\uff1a\u6700\u70ed", "\u6392\u5e8f\uff1a\u6700\u591a\u56de\u590d"};
        sr2.addView(btn(sorts[communitySort], false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                communitySort = (communitySort + 1) % 3; renderTools();
            }
        }), lpw());
        sr2.addView(btn("\u53d1\u5e16\u5b50", true, new View.OnClickListener() {
            @Override public void onClick(View v) { showPostEditor(null); }
        }), lpw());
        sr2.addView(btn("\u5237\u65b0", false, new View.OnClickListener() {
            @Override public void onClick(View v) { renderTools(); }
        }), lpw());
        main.addView(sr2, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < CommunityStore.CATS.length; i++) {
            final String cat = CommunityStore.CATS[i];
            TextView ch = chip(cat, ACCENT, cat.equals(communityCat));
            ch.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { communityCat = cat; renderTools(); }
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(WRAP, WRAP);
            cp.rightMargin = dp(7);
            chips.addView(ch, cp);
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(chips, new FrameLayout.LayoutParams(WRAP, WRAP));
        main.addView(hs, lp(0, 10));
        box.addView(main, lp(0, 10));

        java.util.List<CommunityStore.Post> list = CommunityStore.query(
                UnifiedActivity.this, communityCat, communityQuery, communitySort, false);
        int shown = Math.min(list.size(), 40);
        for (int i = 0; i < shown; i++) box.addView(postCard(list.get(i)), lp(0, 8));
        if (list.size() == 0) {
            TextView e = sub("\u6ca1\u6709\u627e\u5230\u5e16\u5b50\uff0c\u70b9\u53f3\u4e0a\u89d2 + \u53d1\u7b2c\u4e00\u7bc7\u5427\u3002", 11);
            e.setGravity(Gravity.CENTER); e.setSingleLine(false);
            box.addView(e, lp(0, 22));
        } else if (list.size() > shown) {
            TextView m = sub("\u2026\u8fd8\u6709 " + (list.size() - shown) + " \u7bc7\uff0c\u7528\u641c\u7d22\u6216\u5206\u7c7b\u7b5b\u9009", 10);
            m.setGravity(Gravity.CENTER); box.addView(m, lp(0, 10));
        }
        TextView foot = sub("\u5e16\u5b50\u4ec5\u4fdd\u5b58\u5728\u672c\u673a \u00b7 \u5f00\u542f\u8bbf\u5ba2\u7559\u8a00\u540e\uff0c\u522b\u4eba\u7ecf\u516c\u7f51\u57df\u540d\u4e5f\u80fd\u53d1\u5e16\u4e0e\u56de\u590d", 10);
        foot.setSingleLine(false); foot.setGravity(Gravity.CENTER);
        box.addView(foot, lp(0, 14));
    }

    private View postCard(final CommunityStore.Post p) {
        LinearLayout c = card(null);
        c.setPadding(dp(13), dp(12), dp(13), dp(12));
        LinearLayout top = row(null); top.setGravity(Gravity.CENTER_VERTICAL);
        if (p.pinned) top.addView(chip("\u7f6e\u9876", ACCENT, true), new LinearLayout.LayoutParams(WRAP, WRAP));
        if (p.official) top.addView(chip("\u5b98\u65b9", STATE_INFO, true), new LinearLayout.LayoutParams(WRAP, WRAP));
        if (p.guest) top.addView(chip("\u8bbf\u5ba2", STATE_OK, true), new LinearLayout.LayoutParams(WRAP, WRAP));
        if (p.remote) top.addView(chip("\u4e91\u7aef", STATE_INFO, true), new LinearLayout.LayoutParams(WRAP, WRAP));
        if (p.pending) top.addView(chip("\u5f85\u540c\u6b65", STATE_WARN, true), new LinearLayout.LayoutParams(WRAP, WRAP));
        TextView t = title(p.title, 14, true);
        t.setSingleLine(false);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, WRAP, 1);
        tp.leftMargin = dp(6);
        top.addView(t, tp);
        c.addView(top, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView body = sub(CommunityStore.shortText(p.body, 88), 11);
        body.setSingleLine(false); body.setMaxLines(2);
        c.addView(body, lp(0, 7));
        LinearLayout meta = row(null); meta.setGravity(Gravity.CENTER_VERTICAL);
        TextView cat = chip(p.cat, 0xFF9B6CC6, false);
        meta.addView(cat, new LinearLayout.LayoutParams(WRAP, WRAP));
        TextView info = sub(p.author + " \u00b7 " + CommunityStore.ago(p.at)
                + "  \u00b7 \u56de\u590d " + p.replies.size()
                + " \u00b7 \u8d5e " + p.likes + " \u00b7 \u6d4f\u89c8 " + p.views, 10);
        info.setSingleLine(true);
        info.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, WRAP, 1);
        ip.leftMargin = dp(8);
        meta.addView(info, ip);
        c.addView(meta, lp(0, 8));
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPostDialog(p.id); }
        });
        return c;
    }

    private void showPostDialog(final String id) {
        final AlertDialog[] dlgHolder = new AlertDialog[1];
        CommunityStore.view(UnifiedActivity.this, id);
        final CommunityStore.Post p = CommunityStore.get(UnifiedActivity.this, id);
        if (p == null) { toast("\u5e16\u5b50\u4e0d\u5b58\u5728"); return; }
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(12), dp(18), dp(8));
        TextView h = title(p.title, 17, true); h.setSingleLine(false);
        body.addView(h, lp(0, 0));
        body.addView(sub("\u3010" + p.cat + "\u3011 " + p.author + " \u00b7 "
                + CommunityStore.ago(p.at) + " \u00b7 \u8d5e " + p.likes
                + " \u00b7 \u6d4f\u89c8 " + p.views, 10), lp(0, 6));
        body.addView(hair(10));
        TextView content = sub(p.body, 13); content.setSingleLine(false);
        content.setTextColor(TEXT);
        body.addView(content, lp(0, 8));
        body.addView(hair(10));
        body.addView(title("\u56de\u590d (" + p.replies.size() + ")", 13, true), lp(0, 10));
        if (p.replies.isEmpty()) {
            TextView e = sub("\u8fd8\u6ca1\u6709\u56de\u590d\uff0c\u6765\u62a2\u4e2a\u6c99\u53d1\u3002", 11);
            body.addView(e, lp(0, 6));
        }
        for (int i = 0; i < p.replies.size(); i++) {
            CommunityStore.Reply r = p.replies.get(i);
            LinearLayout rc = new LinearLayout(this);
            rc.setOrientation(LinearLayout.VERTICAL);
            rc.setPadding(dp(11), dp(8), dp(11), dp(8));
            GradientDrawable rg = new GradientDrawable();
            rg.setColor(TINT); rg.setCornerRadius(dp(11)); rg.setStroke(1, LINE);
            rc.setBackground(rg);
            rc.addView(sub((i + 1) + "\u697c  " + r.author
                    + (r.guest ? "  \u00b7 \u8bbf\u5ba2" : "")
                    + "  \u00b7 " + CommunityStore.ago(r.at), 10), lp(0, 0));
            TextView rb = sub(r.body, 12); rb.setSingleLine(false);
            rb.setTextColor(TEXT);
            rc.addView(rb, lp(0, 4));
            body.addView(rc, lp(0, 6));
        }
        final EditText reply = new EditText(this);
        reply.setHint("\u5199\u4e0b\u56de\u590d\u2026"); reply.setTextSize(13);
        reply.setTextColor(TEXT); reply.setSingleLine(false); reply.setMinLines(2);
        reply.setPadding(dp(11), dp(9), dp(11), dp(9));
        reply.setBackground(editBg());
        body.addView(reply, lp(0, 12));
        LinearLayout acts = row(null);
        acts.addView(btn("\u53d1\u8868\u56de\u590d", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String x = reply.getText().toString().trim();
                if (x.length() == 0) { toast("\u56de\u590d\u4e0d\u80fd\u4e3a\u7a7a"); return; }
                CommunityStore.reply(UnifiedActivity.this, id, x,
                        sp.getString("communityAuthor", "本机机主"), false);
                if (p.remote && CommunityApi.enabled(UnifiedActivity.this)) {
                    CommunityApi.reply(UnifiedActivity.this, CommunityStore.remoteNumber(UnifiedActivity.this, id), x,
                            sp.getString("communityAuthor", "本机机主"), new CommunityApi.Callback() {
                    @Override public void done(final boolean good, final String m,
                                              final int cnt, final int pend) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { toast(m); renderTools(); }
                        });
                    }
                });
                }
                logEx("社区", "I", "回复帖子 · " + p.title);
                toast("\u5df2\u56de\u590d"); renderTools();
                if (dlgHolder[0] != null) dlgHolder[0].dismiss();
                showPostDialog(id);
            }
        }), lpw());
        acts.addView(btn(p.liked ? "\u5df2\u8d5e \u2665" : "\u70b9\u8d5e \u2665", false,
            new View.OnClickListener() {
            @Override public void onClick(View v) {
                CommunityStore.like(UnifiedActivity.this, id);
                if (p.remote && CommunityApi.enabled(UnifiedActivity.this)) {
                    CommunityApi.like(UnifiedActivity.this, CommunityStore.remoteNumber(UnifiedActivity.this, id), new CommunityApi.Callback() {
                    @Override public void done(final boolean good, final String m,
                                              final int cnt, final int pend) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { toast(m); renderTools(); }
                        });
                    }
                });
                }
                renderTools();
                if (dlgHolder[0] != null) dlgHolder[0].dismiss();
                showPostDialog(id);
            }
        }), lpw());
        body.addView(acts, new LinearLayout.LayoutParams(MATCH, WRAP));
        if (p.mine && !p.official) {
            LinearLayout own = row(null);
            own.addView(btn("\u7f16\u8f91", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (dlgHolder[0] != null) dlgHolder[0].dismiss();
                    showPostEditor(p);
                }
            }), lpw());
            own.addView(btn(p.pinned ? "\u53d6\u6d88\u7f6e\u9876" : "\u7f6e\u9876", false,
                new View.OnClickListener() {
                @Override public void onClick(View v) {
                    CommunityStore.pin(UnifiedActivity.this, id); renderTools();
                    if (dlgHolder[0] != null) dlgHolder[0].dismiss();
                showPostDialog(id);
                }
            }), lpw());
            own.addView(btn("\u5220\u9664", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    niceBuilder().setTitle("\u5220\u9664\u5e16\u5b50")
                        .setMessage("\u5c06\u5220\u9664\u300c" + p.title + "\u300d\u53ca\u5176 " + p.replies.size()
                                + " \u6761\u56de\u590d\uff0c\u4e0d\u53ef\u6062\u590d\u3002")
                        .setPositiveButton("\u5220\u9664", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                CommunityStore.remove(UnifiedActivity.this, id);
                                logEx("社区", "I", "删除帖子 · " + p.title);
                                if (dlgHolder[0] != null) dlgHolder[0].dismiss();
                                toast("\u5df2\u5220\u9664"); renderTools();
                            }
                        }).setNegativeButton("\u53d6\u6d88", null).show();
                }
            }), lpw());
            body.addView(own, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        View[] ft = new View[] { btn("\u5173\u95ed", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (dlgHolder[0] != null) dlgHolder[0].dismiss();
            }
        }) };
        try {
            dlgHolder[0] = cardDialog("\u5e16\u5b50\u8be6\u60c5",
                    "\u3010" + p.cat + "\u3011 " + p.author + " \u00b7 "
                            + CommunityStore.ago(p.at) + " \u00b7 \u8d5e " + p.likes,
                    body, ft);
        } catch (Throwable t) { toast("\u65e0\u6cd5\u6253\u5f00\u5e16\u5b50"); }
    }

    private void showPostEditor(final CommunityStore.Post editing) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(10), dp(18), dp(6));
        b.addView(sub("\u6807\u9898", 11), lp(0, 4));
        final EditText ti = new EditText(this);
        ti.setHint("\u4e00\u53e5\u8bdd\u8bf4\u6e05\u695a"); ti.setTextSize(14);
        ti.setTextColor(TEXT); ti.setSingleLine(true);
        ti.setPadding(dp(11), dp(9), dp(11), dp(9)); ti.setBackground(editBg());
        if (editing != null) ti.setText(editing.title);
        b.addView(ti, new LinearLayout.LayoutParams(MATCH, WRAP));
        b.addView(sub("\u5206\u7c7b", 11), lp(0, 10));
        String[] cats = new String[CommunityStore.CATS.length - 1];
        for (int i = 1; i < CommunityStore.CATS.length; i++) cats[i - 1] = CommunityStore.CATS[i];
        final android.widget.Spinner spn = new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, cats);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spn.setAdapter(ad);
        if (editing != null) {
            for (int i = 0; i < cats.length; i++) if (cats[i].equals(editing.cat)) spn.setSelection(i);
        }
        b.addView(spn, new LinearLayout.LayoutParams(MATCH, WRAP));
        b.addView(sub("\u6b63\u6587", 11), lp(0, 10));
        final EditText bo = new EditText(this);
        bo.setHint("\u5199\u70b9\u4ec0\u4e48\u2026"); bo.setTextSize(13);
        bo.setTextColor(TEXT); bo.setSingleLine(false); bo.setMinLines(5);
        bo.setGravity(Gravity.TOP);
        bo.setPadding(dp(11), dp(9), dp(11), dp(9)); bo.setBackground(editBg());
        if (editing != null) bo.setText(editing.body);
        b.addView(bo, new LinearLayout.LayoutParams(MATCH, WRAP));
        b.addView(sub("\u6635\u79f0", 11), lp(0, 10));
        final EditText au = new EditText(this);
        au.setText(sp.getString("communityAuthor", "\u672c\u673a\u673a\u4e3b"));
        au.setTextSize(13); au.setTextColor(TEXT); au.setSingleLine(true);
        au.setPadding(dp(11), dp(9), dp(11), dp(9)); au.setBackground(editBg());
        b.addView(au, new LinearLayout.LayoutParams(MATCH, WRAP));
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(b, new FrameLayout.LayoutParams(MATCH, WRAP));
        niceBuilder()
            .setTitle(editing == null ? "\u53d1\u65b0\u5e16\u5b50" : "\u7f16\u8f91\u5e16\u5b50")
            .setView(sv)
            .setPositiveButton(editing == null ? "\u53d1\u5e16" : "\u4fdd\u5b58",
                new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String t = ti.getText().toString().trim();
                    String x = bo.getText().toString().trim();
                    String a = au.getText().toString().trim();
                    String cc = (String) spn.getSelectedItem();
                    if (t.length() == 0 || x.length() == 0) { toast("\u6807\u9898\u548c\u6b63\u6587\u4e0d\u80fd\u4e3a\u7a7a"); return; }
                    if (a.length() == 0) a = "\u672c\u673a\u673a\u4e3b";
                    sp.edit().putString("communityAuthor", a).commit();
                    if (editing == null) {
                        CommunityStore.Post p = CommunityStore.create(UnifiedActivity.this, t, x, a, cc);
                        if (p == null) { toast("\u53d1\u5e16\u5931\u8d25"); return; }
                        logEx("社区", "I", "发布帖子 · " + t + " · 分类 " + cc);
                        toast("已发帖：" + t);
                        if (CommunityApi.enabled(UnifiedActivity.this)) {
                            CommunityApi.pushPost(UnifiedActivity.this, p, new CommunityApi.Callback() {
                    @Override public void done(final boolean good, final String m,
                                              final int cnt, final int pend) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { toast(m); renderTools(); }
                        });
                    }
                });
                        }
                    } else {
                        if (!CommunityStore.edit(UnifiedActivity.this, editing.id, t, x, cc)) {
                            toast("\u4fdd\u5b58\u5931\u8d25"); return;
                        }
                        logEx("社区", "I", "编辑帖子 · " + t);
                        toast("\u5df2\u4fdd\u5b58");
                    }
                    communityTab = 0; renderTools();
                }
            }).setNegativeButton("\u53d6\u6d88", null).show();
    }

    private void renderMine(LinearLayout box) {
        int[] s = CommunityStore.stats(UnifiedActivity.this);
        box.addView(statStrip(new int[]{CommunityStore.myCount(UnifiedActivity.this), s[1], s[4], s[3]}), lp(0, 12));
        TextView h = title("\u6211\u53d1\u5e03\u7684", 14, true); h.setTextColor(ACCENT);
        box.addView(h, lp(0, 18));
        java.util.List<CommunityStore.Post> mine = CommunityStore.query(UnifiedActivity.this, "\u5168\u90e8", "", 0, true);
        if (mine.isEmpty()) {
            LinearLayout e = card(null);
            TextView t = sub("\u8fd8\u6ca1\u6709\u53d1\u8fc7\u5e16\u5b50\uff0c\u53bb\u5e7f\u573a\u53d1\u7b2c\u4e00\u7bc7\u5427\u3002", 11);
            t.setGravity(Gravity.CENTER); e.addView(t, lp(0, 4));
            box.addView(e, lp(0, 8));
        } else {
            for (int i = 0; i < mine.size() && i < 20; i++) box.addView(postCard(mine.get(i)), lp(0, 8));
        }
        LinearLayout mg = card(null);
        mg.addView(title("\u6570\u636e\u7ba1\u7406", 13, true), lp(0, 0));
        mg.addView(hair(8));
        LinearLayout r1 = row(null);
        r1.addView(btn("\u5bfc\u51fa\u6570\u636e", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy(CommunityStore.exportJson(UnifiedActivity.this));
                toast("\u793e\u533a JSON \u5df2\u590d\u5236\u5230\u526a\u8d34\u677f");
                logEx("社区", "I", "导出社区数据");
            }
        }), lpw());
        r1.addView(btn("\u5bfc\u5165\u6570\u636e", false, new View.OnClickListener() {
            @Override public void onClick(View v) { showImportDialog(); }
        }), lpw());
        mg.addView(r1, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout r2 = row(null);
        r2.addView(btn("\u6253\u5f00\u793e\u533a\u7f51\u9875", false, new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl("http://127.0.0.1:" + webPort + "/community"); }
        }), lpw());
        r2.addView(btn("\u6e05\u7a7a\u6211\u7684", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                niceBuilder().setTitle("\u6e05\u7a7a\u6211\u7684\u5e16\u5b50")
                    .setMessage("\u5c06\u5220\u9664\u672c\u673a\u53d1\u5e03\u7684\u5e16\u5b50\uff08\u5b98\u65b9\u9884\u7f6e\u5e16\u4fdd\u7559\uff09\uff0c\u4e0d\u53ef\u6062\u590d\u3002")
                    .setPositiveButton("\u6e05\u7a7a", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            int n = CommunityStore.clearMine(UnifiedActivity.this);
                            toast("\u5df2\u6e05\u7a7a " + n + " \u7bc7"); logEx("社区", "I", "清空我的帖子 · " + n);
                            renderTools();
                        }
                    }).setNegativeButton("\u53d6\u6d88", null).show();
            }
        }), lpw());
        mg.addView(r2, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout r4 = row(null);
        r4.addView(btn("重试待同步 (" + CommunityStore.pendingCount(UnifiedActivity.this) + ")", false,
            new View.OnClickListener() {
                @Override public void onClick(View v) {
                    CommunityApi.retryPending(UnifiedActivity.this, new CommunityApi.Callback() {
                    @Override public void done(final boolean good, final String m,
                                              final int cnt, final int pend) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { toast(m); renderTools(); }
                        });
                    }
                });
                }
            }), lpw());
        r4.addView(btn("云端同步", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                toast("正在同步…"); CommunityApi.sync(UnifiedActivity.this, new CommunityApi.Callback() {
                    @Override public void done(final boolean good, final String m,
                                              final int cnt, final int pend) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { toast(m); renderTools(); }
                        });
                    }
                });
            }
        }), lpw());
        mg.addView(r4, new LinearLayout.LayoutParams(MATCH, WRAP));
        mg.addView(sub("云端帖带「云端」徽章；断网发帖会标「待同步」，网络恢复后在这里重试。", 10), lp(0, 8));
        box.addView(mg, lp(0, 10));

        LinearLayout cg = card(null);
        cg.addView(title("\u8bbf\u5ba2\u7559\u8a00", 13, true), lp(0, 0));
        cg.addView(hair(8));
        boolean on = CommunityStore.guestWrite(UnifiedActivity.this);
        cg.addView(kv("\u5f53\u524d\u72b6\u6001", on ? "\u5df2\u5f00\u542f \u00b7 \u8bbf\u5ba2\u53ef\u53d1\u5e16/\u56de\u590d" : "\u5df2\u5173\u95ed \u00b7 \u4ec5\u6d4f\u89c8"), lp(0, 4));
        LinearLayout r3 = row(null);
        r3.addView(btn(on ? "\u5173\u95ed\u8bbf\u5ba2\u7559\u8a00" : "\u5141\u8bb8\u8bbf\u5ba2\u7559\u8a00", true,
            new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean x = !CommunityStore.guestWrite(UnifiedActivity.this);
                CommunityStore.setGuestWrite(UnifiedActivity.this, x);
                logEx("社区", "I", "访客留言开关 = " + x);
                toast(x ? "\u5df2\u5f00\u542f\uff1a\u522b\u4eba\u7ecf\u516c\u7f51\u53ef\u53d1\u5e16\u4e0e\u56de\u590d" : "\u5df2\u5173\u95ed\uff1a\u7f51\u7ad9\u4ec5\u53ef\u6d4f\u89c8");
                renderTools();
            }
        }), lpw());
        r3.addView(btn("\u6e05\u7a7a\u8bbf\u5ba2\u7559\u8a00", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                niceBuilder().setTitle("\u6e05\u7a7a\u8bbf\u5ba2\u7559\u8a00")
                    .setMessage("\u53ea\u5220\u9664\u8bbf\u5ba2\u53d1\u7684\u5e16\u5b50\u4e0e\u56de\u590d\uff0c\u4f60\u548c\u5b98\u65b9\u7684\u5185\u5bb9\u4fdd\u7559\u3002")
                    .setPositiveButton("\u6e05\u7a7a", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            int n = CommunityStore.clearGuest(UnifiedActivity.this);
                            toast("\u5df2\u6e05\u7a7a " + n + " \u6761"); logEx("社区", "I", "清空访客留言 · " + n);
                            renderTools();
                        }
                    }).setNegativeButton("\u53d6\u6d88", null).show();
            }
        }), lpw());
        cg.addView(r3, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView d = sub("\u5f00\u542f\u540e\uff0c\u522b\u4eba\u901a\u8fc7\u516c\u7f51\u57df\u540d\u8bbf\u95ee /community \u53ef\u53d1\u5e16\u4e0e\u56de\u590d\uff0c\u5185\u5bb9\u5199\u5165\u672c\u673a\u3002"
                + "\u5df2\u505a\uff1a\u9ed8\u8ba4\u3001\u957f\u5ea6\u9650\u5236\u3001HTML \u8f6c\u4e49\u30018 \u79d2\u51b7\u5374\u3001\u6761\u6570\u4e0a\u9650\uff1b"
                + "\u5176\u4ed6\u5199\u65b9\u6cd5\u4ecd\u4e3a 405\uff0c\u6587\u4ef6\u4e0b\u8f7d\u7ad9\u4f9d\u65e7\u53ea\u8bfb\u3002", 10);
        d.setSingleLine(false); cg.addView(d, lp(0, 8));
        box.addView(cg, lp(0, 10));
    }

    private void showImportDialog() {
        final EditText e = new EditText(this);
        e.setHint("\u7c98\u8d34\u4e4b\u524d\u5bfc\u51fa\u7684\u793e\u533a JSON");
        e.setTextSize(12); e.setTextColor(TEXT); e.setSingleLine(false); e.setMinLines(5);
        e.setGravity(Gravity.TOP);
        e.setPadding(dp(11), dp(9), dp(11), dp(9)); e.setBackground(editBg());
        niceBuilder().setTitle("\u5bfc\u5165\u793e\u533a\u6570\u636e").setView(e)
            .setPositiveButton("\u5408\u5e76\u5bfc\u5165", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    int n = CommunityStore.importJson(UnifiedActivity.this, e.getText().toString());
                    if (n < 0) toast("JSON \u683c\u5f0f\u4e0d\u5bf9");
                    else { toast("\u5df2\u5bfc\u5165 " + n + " \u7bc7"); logEx("社区", "I", "导入帖子 · " + n); renderTools(); }
                }
            }).setNegativeButton("\u53d6\u6d88", null).show();
    }

    private void renderDiscover(LinearLayout box) {
        box.addView(communityHero(), lp(0, 12));
        box.addView(communityQuick(), lp(0, 14));
        final int pink = ACCENT, blue = STATE_INFO,
                  green = STATE_OK, purple = 0xFF9B6CC6, orange = STATE_WARN;

        View[] g1 = {
            communityRow("\u25ce", pink, "ChmlFrp 官网", "免费内网穿透 · 定价与产品介绍",
                new View.OnClickListener() { @Override public void onClick(View v) { openUrl("https://www.chmlfrp.net/"); } }),
            communityRow("\u25c8", blue, "管理面板", "创建 / 管理隧道，查看在线与流量",
                new View.OnClickListener() { @Override public void onClick(View v) { openUrl("https://panel.chmlfrp.net/"); } }),
            communityRow("\u25a4", green, "使用文档", "官网首页点「使用文档」，三步上手",
                new View.OnClickListener() { @Override public void onClick(View v) { openUrl("https://www.chmlfrp.net/"); } }),
            communityRow("\u2318", orange, "开源仓库", "源码与每次更新的完整说明",
                new View.OnClickListener() { @Override public void onClick(View v) { openUrl("https://github.com/lyu323/unified-launcher"); } })
        };
        communityGroup(box, "官方入口", "4 个", g1);

        View[] g2 = {
            communityRow("\u2726", pink, "QQ 交流群", "原生唤起 QQ，未安装自动回退浏览器",
                new View.OnClickListener() { @Override public void onClick(View v) { openQq(); } }),
            communityRow("\u29c9", blue, "复制群链接", "把加群落地页复制到剪贴板",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    copy(net.lyu323.unified.chm.QqHelper.QQ_LANDING_DEFAULT); toast("群链接已复制");
                    logEx("社区", "I", "复制 QQ 群落地页");
                } }),
            communityRow("\u25a6", green, "微信社区", "官网底部扫码加入交流群",
                new View.OnClickListener() { @Override public void onClick(View v) { openUrl("https://www.chmlfrp.net/"); } }),
            communityRow("\u2713", purple, "社区公约", "合规使用 · 不暴露敏感服务 · 不滥用节点",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    simpleDialog("社区公约",
                        "1. 遵守法律法规，杜绝违法内容；\n"
                      + "2. 不要在公网暴露敏感服务，务必设置高强度密码；\n"
                      + "3. 不滥用免费节点、不扫描或攻击他人服务；\n"
                      + "4. 官网会封禁违规黑名单 IP，客户端不能替服务端解封；\n"
                      + "5. 遇到问题先导出日志，再到交流群反馈。");
                } })
        };
        communityGroup(box, "交流社区", "4 项", g2);

        View[] g3 = {
            communityRow("\u2197", blue, "复制公网地址", "复制当前隧道的 https:// 连接地址",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    String l = firstPublicLink();
                    if (l.length() == 0) { toast("当前没有可用的公网域名"); return; }
                    copy(l); toast("已复制：" + l);
                } }),
            communityRow("\u29c9", pink, "复制诊断信息", "版本 / ROM / 内核 / 链路 / 登录态 一键复制",
                new View.OnClickListener() { @Override public void onClick(View v) { copyDiag(); } }),
            communityRow("\u21bb", green, "刷新官方数据", "强制回查隧道与节点状态",
                new View.OnClickListener() { @Override public void onClick(View v) { forceRefreshOfficial(); } }),
            communityRow("\u25a4", orange, "导出运行日志", "保存到本机私有目录 log-export.txt",
                new View.OnClickListener() { @Override public void onClick(View v) { exportLog(); } }),
            communityRow("\u2715", ACCENT_DEEP, "清空运行日志", "含内核日志，二次确认后清除",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    niceBuilder().setTitle("清空运行日志")
                        .setMessage("将删除 runtime.log 及内核日志，用于排查问题的记录会一并清除。确定继续？")
                        .setPositiveButton("清空", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                clearLog(); toast("运行日志已清空");
                            }
                        }).setNegativeButton("取消", null).show();
                } }),
            communityRow("\u26a1", purple, "一键放行电池", "让前台服务在后台不被系统冻结",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    RomCompat.requestBattery(UnifiedActivity.this);
                    toast("在系统弹窗里选「允许」");
                    logEx("社区", "I", "请求电池优化白名单 · " + RomCompat.rom());
                } })
        };
        communityGroup(box, "实用工具", "6 项", g3);

        View[] g4 = {
            communityRow("\u2139", pink, "当前版本", "v" + appVersion() + "  ·  " + RomCompat.rom()
                    + (RustCore.ready() ? "  ·  Rust 核心" : ""), null),
            communityRow("\u2699", blue, "内核适配", kernelDiag(), null),
            communityRow("\u25c9", green, "链路真相", LinkTruth.diag(this, "chmlfrp"), null),
            communityRow("\u26a0", orange, "免责声明", "本工具仅做内网穿透展示，请合规使用",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    simpleDialog("免责声明",
                        "本客户端只负责同步官方隧道状态、本地探活与展示，不提供穿透服务端能力。\n\n"
                      + "隧道「在线」与是否放行由 ChmlFrp 服务端判定；"
                      + "官网亦说明会封禁违规黑名单 IP，客户端不能替服务端解封或改状态。\n\n"
                      + "请自行做好访问控制与数据备份，勿在公网暴露敏感服务。");
                } })
        };
        communityGroup(box, "关于", "4 项", g4);
        TextView foot = sub("社区入口均为官方公开地址 · 所有动作只在本机执行，不上传任何凭据。", 10);
        foot.setSingleLine(false); foot.setGravity(Gravity.CENTER);
        box.addView(foot, lp(0, 16));
    }

    // ================================================================ 宝塔式运维面板（v5.2.0）
    /** 内置网站页上的入口卡：一眼能找到面板，也能直接开 Web 版。 */
    private View btEntryCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFEFF8F0); g.setCornerRadius(dp(18)); g.setStroke(1, 0xFFC9E8CF);
        c.setBackground(g);
        LinearLayout h = row(null); h.setGravity(Gravity.CENTER_VERTICAL);
        TextView ico = new TextView(this);
        ico.setText("▣"); ico.setTextSize(22); ico.setTextColor(BT_GREEN);
        h.addView(ico, new LinearLayout.LayoutParams(WRAP, WRAP));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(10), 0, 0, 0);
        TextView t = title("宝塔式运维面板", 14, true); t.setTextColor(0xFF1E7A32);
        tx.addView(t, lp(0, 0));
        TextView d = sub("网站 / 文件 / 监控 / 日志 / 终端 / 设置 · 仅本机", 10);
        d.setSingleLine(false); tx.addView(d, lp(0, 3));
        h.addView(tx, new LinearLayout.LayoutParams(0, WRAP, 1));
        c.addView(h, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout br = row(null);
        br.addView(btBtn("打开面板", true, new View.OnClickListener() {
            @Override public void onClick(View v) { toolsTab = 2; btTab = 0; renderTools(); }
        }), lpw());
        br.addView(btBtn("Web 面板", false, new View.OnClickListener() {
            @Override public void onClick(View v) { openBtPanelWeb(); }
        }), lpw());
        c.addView(br, new LinearLayout.LayoutParams(MATCH, WRAP));
        return c;
    }

    /** 仿宝塔顶栏：绿色 + 状态灯 + 版本。 */
    private View btBanner() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(15), dp(13), dp(15), dp(13));
        GradientDrawable g = new GradientDrawable();
        g.setColor(BT_GREEN); g.setCornerRadius(dp(14));
        b.setBackground(g);
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText("▣  轻量运维面板"); t.setTextColor(Color.WHITE);
        t.setTextSize(15); t.setTypeface(null, Typeface.BOLD);
        tx.addView(t, lp(0, 0));
        TextView d = new TextView(this);
        d.setText("仅本机可访问 · 仿宝塔面板布局 · 数据取自前台服务");
        d.setTextColor(0xFFE4F5E7); d.setTextSize(10); d.setSingleLine(false);
        tx.addView(d, lp(0, 3));
        b.addView(tx, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView st = new TextView(this);
        st.setText(net.lyu323.unified.BuiltinWeb.isRunning() ? "● 运行中" : "○ 未运行");
        st.setTextColor(Color.WHITE); st.setTextSize(11);
        st.setPadding(dp(9), dp(5), dp(9), dp(5));
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(0x33FFFFFF); sg.setCornerRadius(dp(9));
        st.setBackground(sg);
        b.addView(st, new LinearLayout.LayoutParams(WRAP, WRAP));
        return b;
    }

    /** 宝塔侧栏的移动端版：横向菜单条。 */
    /** 宝塔侧栏的移动端版：两行等宽网格，9 项全部可见、不横向溢出。 */
    private View btMenu() {
        final String[] labels = {"首页", "网站", "文件", "监控", "日志",
                "终端", "宝塔", "诊断", "设置"};
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = null;
        for (int i = 0; i < labels.length; i++) {
            if (i % 5 == 0) {
                line = row(null);
                grid.addView(line, new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(labels[i]); t.setTextSize(12); t.setGravity(Gravity.CENTER);
            t.setTextColor(btTab == i ? Color.WHITE : 0xFFCBD7E2);
            t.setTypeface(null, btTab == i ? Typeface.BOLD : Typeface.NORMAL);
            t.setPadding(dp(6), dp(9), dp(6), dp(9));
            GradientDrawable g = new GradientDrawable();
            g.setColor(btTab == i ? BT_GREEN : BT_DARK); g.setCornerRadius(dp(10));
            t.setBackground(g);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1);
            p.rightMargin = (i % 5 == 4 || i == labels.length - 1) ? 0 : dp(5);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { btTab = idx; renderTools(); }
            });
            line.addView(t, p);
        }
        // 最后一行补齐空位，保证每个格子等宽
        int left = 5 - (labels.length % 5);
        if (left < 5) for (int i = 0; i < left; i++)
            line.addView(new View(this), new LinearLayout.LayoutParams(0, WRAP, 1));
        return grid;
    }

    private void renderBtPanel(LinearLayout box) {
        box.addView(btBanner(), lp(0, 2));
        box.addView(btMenu(), lp(0, 10));
        LinearLayout sub = new LinearLayout(this);
        sub.setOrientation(LinearLayout.VERTICAL);
        box.addView(sub, lp(0, 8));
        String[] names = {"首页", "网站", "文件", "监控", "日志", "终端", "宝塔", "诊断", "设置"};
        TextView cr = sub("面板 / " + names[btTab], 10);
        sub.addView(cr, lp(0, 0));
        if (btTab == 1) btSites(sub);
        else if (btTab == 2) btFiles(sub);
        else if (btTab == 3) btMonitor(sub);
        else if (btTab == 4) btLogs(sub);
        else if (btTab == 5) btTerm(sub);
        else if (btTab == 6) btOfficial(sub);
        else if (btTab == 7) btDiagnose(sub);
        else if (btTab == 8) btSettings(sub);
        else btHome(sub);
        LinearLayout tail = card(sub);
        tail.addView(btBtn("打开 Web 面板（完整宝塔式）", true, new View.OnClickListener() {
            @Override public void onClick(View v) { openBtPanelWeb(); }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView tip = sub("Web 面板只在 127.0.0.1 开放，公网 / 局域网访问一律 404；访客侧依旧只读。", 10);
        tip.setSingleLine(false); tail.addView(tip, lp(0, 8));
    }

    private View btDot(boolean on) {
        TextView v = new TextView(this);
        v.setText(on ? "●" : "○");
        v.setTextSize(12); v.setTextColor(on ? BT_GREEN : MUTED);
        return v;
    }
    private View btKpi(String lab, String val) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(10), dp(11), dp(10), dp(11));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(14)); g.setStroke(1, LINE);
        c.setBackground(g);
        TextView v = title(val, 14, true); v.setTextColor(BT_GREEN);
        v.setSingleLine(true); v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(v, lp(0, 0));
        TextView l = sub(lab, 10); c.addView(l, lp(0, 4));
        return c;
    }
    private void btKpiRow(LinearLayout box, String[] labs, String[] vals) {
        LinearLayout r = row(null);
        for (int i = 0; i < labs.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1);
            p.rightMargin = i < labs.length - 1 ? dp(8) : 0;
            r.addView(btKpi(labs[i], vals[i]), p);
        }
        box.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
    }
    private String btUptime() {
        long s = System.currentTimeMillis() - net.lyu323.unified.BuiltinWeb.startedAt();
        if (s < 0) s = 0;
        long sec = s / 1000, h = sec / 3600, m = (sec % 3600) / 60;
        return h > 0 ? h + "时" + m + "分" : m + "分" + (sec % 60) + "秒";
    }

    private void btHome(LinearLayout box) {
        boolean run = net.lyu323.unified.BuiltinWeb.isRunning();
        btKpiRow(box, new String[]{"运行中站点", "累计访问", "运行时长"},
                new String[]{net.lyu323.unified.BuiltinWeb.siteCount() + " 个",
                        net.lyu323.unified.BuiltinWeb.hits() + " 次", btUptime()});
        LinearLayout c = card(box);
        LinearLayout h = row(null); h.setGravity(Gravity.CENTER_VERTICAL);
        h.addView(btDot(run), new LinearLayout.LayoutParams(WRAP, WRAP));
        TextView t = title(run ? "前台服务运行中" : "前台服务未运行", 13, true);
        h.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        c.addView(h, new LinearLayout.LayoutParams(MATCH, WRAP));
        c.addView(hair(10));
        c.addView(btKv("配置端口", String.valueOf(net.lyu323.unified.BuiltinWeb.configuredPort(this))));
        c.addView(btKv("运行中端口", net.lyu323.unified.BuiltinWeb.siteCount() == 0 ? "—"
                : java.util.Arrays.toString(net.lyu323.unified.BuiltinWeb.ports())));
        c.addView(btKv("网站模板", net.lyu323.unified.BuiltinWeb.templateLabel(this)));
        c.addView(btKv("局域网", net.lyu323.unified.BuiltinWeb.lanIp().length() > 0
                ? net.lyu323.unified.BuiltinWeb.lanIp() : "未连接"));
        c.addView(hair(10));
        LinearLayout br = row(null);
        br.addView(btBtn("重启站点", true, new View.OnClickListener() {
            @Override public void onClick(View v) { restartWebNow(); renderTools(); }
        }), lpw());
        br.addView(btBtn("复制本机地址", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy("http://127.0.0.1:" + net.lyu323.unified.BuiltinWeb.port(UnifiedActivity.this));
                toast("已复制");
            }
        }), lpw());
        c.addView(br, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout c2 = card(box);
        c2.addView(title("最近日志", 12, true), lp(0, 0));
        TextView lg = sub(btTailLog(10), 10);
        lg.setSingleLine(false); lg.setTypeface(android.graphics.Typeface.MONOSPACE);
        c2.addView(lg, lp(0, 8));
    }

    private void btSites(LinearLayout box) {
        int[] ps = net.lyu323.unified.BuiltinWeb.ports();
        if (ps.length == 0) {
            LinearLayout c = card(box);
            c.addView(title("当前没有运行中的站点", 13, true), lp(0, 0));
            c.addView(sub("配置端口 " + net.lyu323.unified.BuiltinWeb.configuredPort(this)
                    + "，可在下方一键拉起。", 11), lp(0, 6));
            c.addView(btBtn("拉起内置网站", true, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startWeb(net.lyu323.unified.BuiltinWeb.configuredPort(UnifiedActivity.this), true);
                }
            }), new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        for (int i = 0; i < ps.length; i++) {
            final int p = ps[i];
            LinearLayout c = card(box);
            LinearLayout h = row(null); h.setGravity(Gravity.CENTER_VERTICAL);
            h.addView(btDot(true), new LinearLayout.LayoutParams(WRAP, WRAP));
            TextView t = title("端口 " + p, 14, true);
            h.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
            h.addView(sub("运行中", 10), new LinearLayout.LayoutParams(WRAP, WRAP));
            c.addView(h, new LinearLayout.LayoutParams(MATCH, WRAP));
            c.addView(btKv("站点标题", net.lyu323.unified.BuiltinWeb.titleOf(p)));
            c.addView(btKv("绑定隧道", net.lyu323.unified.BuiltinWeb.boundOf(p)));
            c.addView(btKv("本机地址", "http://127.0.0.1:" + p));
            LinearLayout br = row(null);
            br.addView(btBtn("打开", false, new View.OnClickListener() {
                @Override public void onClick(View v) { openUrl("http://127.0.0.1:" + p); }
            }), lpw());
            br.addView(btBtn("停止", false, new View.OnClickListener() {
                @Override public void onClick(View v) { stopSiteService(p); renderTools(); }
            }), lpw());
            c.addView(br, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        LinearLayout c3 = card(box);
        c3.addView(btBtn("重启全部站点", true, new View.OnClickListener() {
            @Override public void onClick(View v) { restartWebNow(); renderTools(); }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView tip = sub("停止单个端口不影响其他端口；重启按上次落盘状态把全部站点拉回。", 10);
        tip.setSingleLine(false); c3.addView(tip, lp(0, 8));
    }

    private void btFiles(LinearLayout box) {
        java.io.File[] fs = net.lyu323.unified.BuiltinWeb.files(this);
        long total = 0;
        for (java.io.File f : fs) total += f.length();
        LinearLayout c = card(box);
        c.addView(title("可下载文件库 · " + fs.length + " 个 / "
                + net.lyu323.unified.BuiltinWeb.fileSize(total), 13, true), lp(0, 0));
        c.addView(hair(10));
        if (fs.length == 0) c.addView(sub("机主还没有放入文件", 11), lp(0, 4));
        for (int i = 0; i < fs.length; i++) {
            final java.io.File f = fs[i];
            LinearLayout r = row(null); r.setGravity(Gravity.CENTER_VERTICAL);
            TextView n = sub(f.getName(), 11); n.setSingleLine(false);
            r.addView(n, new LinearLayout.LayoutParams(0, WRAP, 1));
            r.addView(sub(net.lyu323.unified.BuiltinWeb.fileSize(f.length()), 10),
                    new LinearLayout.LayoutParams(WRAP, WRAP));
            c.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
            LinearLayout ops = row(null);
            ops.addView(btBtn("下载", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    openUrl("http://127.0.0.1:" + net.lyu323.unified.BuiltinWeb.port(UnifiedActivity.this)
                            + "/file/" + f.getName());
                }
            }), lpw());
            ops.addView(btBtn("删除", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    net.lyu323.unified.BuiltinWeb.removeFile(UnifiedActivity.this, f.getName());
                    toast("已删除 " + f.getName()); renderTools();
                }
            }), lpw());
            c.addView(ops, new LinearLayout.LayoutParams(MATCH, WRAP));
            if (i < fs.length - 1) c.addView(hair(6));
        }
        LinearLayout c2 = card(box);
        LinearLayout br = row(null);
        br.addView(btBtn("放入文件", true, new View.OnClickListener() {
            @Override public void onClick(View v) { pickWebFiles(); }
        }), lpw());
        br.addView(btBtn("清空文件库", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                int n = net.lyu323.unified.BuiltinWeb.clearFiles(UnifiedActivity.this);
                toast("已清空 " + n + " 个文件"); renderTools();
            }
        }), lpw());
        c2.addView(br, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView tip = sub("文件由机主放入，访客只读下载；面板与 Web 版都可管理。", 10);
        tip.setSingleLine(false); c2.addView(tip, lp(0, 8));
    }

    private void btMonitor(LinearLayout box) {
        String load = "—";
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(new java.io.FileInputStream("/proc/loadavg"), "UTF-8"));
            String l = r.readLine(); r.close();
            if (l != null) { String[] f = l.trim().split("\\s+");
                if (f.length >= 3) load = f[0] + " / " + f[1] + " / " + f[2]; }
        } catch (Throwable ignored) {}
        long used = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        btKpiRow(box, new String[]{"CPU 负载", "Java 堆", "运行时长"},
                new String[]{load.split(" / ")[0], net.lyu323.unified.BuiltinWeb.fileSize(used), btUptime()});
        LinearLayout c = card(box);
        c.addView(title("运行详情", 13, true), lp(0, 0));
        c.addView(hair(8));
        c.addView(btKv("系统负载 1/5/15", load));
        c.addView(btKv("唤醒锁", net.lyu323.unified.BuiltinWeb.wakeHeld() ? "已持有" : "未持有"));
        c.addView(btKv("Wi-Fi 锁", net.lyu323.unified.BuiltinWeb.wifiHeld() ? "已持有" : "未持有"));
        c.addView(btKv("前台服务", net.lyu323.unified.BuiltinWeb.isRunning() ? "运行中" : "未运行"));
        c.addView(btKv("本应运行", net.lyu323.unified.BuiltinWeb.shouldRun(this) ? "是" : "否"));
        c.addView(btKv("锁状态", net.lyu323.unified.BuiltinWeb.lockLine()));
        c.addView(btKv("局域网 IP", net.lyu323.unified.BuiltinWeb.lanIp().length() > 0
                ? net.lyu323.unified.BuiltinWeb.lanIp() : "未连接"));
        c.addView(btKv("最近访问", (net.lyu323.unified.BuiltinWeb.lastPath().length() > 0
                ? net.lyu323.unified.BuiltinWeb.lastPath() : "—")
                + " " + net.lyu323.unified.BuiltinWeb.lastTime()));
        String err = net.lyu323.unified.BuiltinWeb.lastStartError();
        c.addView(btKv("上次启动错误", err.length() > 0 ? err : "无"));
        c.addView(hair(8));
        c.addView(btBtn("刷新监控", false, new View.OnClickListener() {
            @Override public void onClick(View v) { renderTools(); toast("已刷新"); }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private String btTailLog(int n) {
        String[] a = readLogText().split("\n");
        StringBuilder b = new StringBuilder();
        for (int i = Math.max(0, a.length - n); i < a.length; i++) {
            if (b.length() > 0) b.append('\n');
            b.append(a[i].length() > 160 ? a[i].substring(0, 160) + "…" : a[i]);
        }
        return b.length() == 0 ? "（暂无日志）" : b.toString();
    }

    private void btLogs(LinearLayout box) {
        LinearLayout c = card(box);
        c.addView(title("运行日志 · 最近 30 行", 13, true), lp(0, 0));
        c.addView(hair(8));
        TextView lg = sub(btTailLog(30), 10);
        lg.setSingleLine(false); lg.setTypeface(android.graphics.Typeface.MONOSPACE);
        c.addView(lg, lp(0, 4));
        LinearLayout br = row(null);
        br.addView(btBtn("刷新", false, new View.OnClickListener() {
            @Override public void onClick(View v) { renderTools(); }
        }), lpw());
        br.addView(btBtn("复制", false, new View.OnClickListener() {
            @Override public void onClick(View v) { copy(readLogText()); toast("已复制日志"); }
        }), lpw());
        br.addView(btBtn("清空", false, new View.OnClickListener() {
            @Override public void onClick(View v) { clearLog(); toast("已清空日志"); renderTools(); }
        }), lpw());
        c.addView(br, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void btTerm(LinearLayout box) {
        LinearLayout c = card(box);
        c.addView(title("终端 · 白名单快捷指令", 13, true), lp(0, 0));
        TextView out = sub(btTermOut.length() == 0
                ? "轻量运维面板终端 · 输入 help 查看可用指令" : btTermOut, 10);
        out.setSingleLine(false); out.setTypeface(android.graphics.Typeface.MONOSPACE);
        out.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable og = new GradientDrawable();
        og.setColor(0xFF1E2A35); og.setCornerRadius(dp(10));
        out.setBackground(og); out.setTextColor(0xFFD9E4EC);
        c.addView(out, lp(0, 8));
        final EditText et = new EditText(this);
        et.setHint("输入指令后点执行");
        et.setTextSize(12); et.setTextColor(TEXT);
        et.setPadding(dp(12), dp(9), dp(12), dp(9));
        et.setBackground(editBg());
        c.addView(et, lp(0, 8));
        LinearLayout br = row(null);
        br.addView(btBtn("执行", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                btRunCmd(et.getText().toString().trim());
            }
        }), lpw());
        br.addView(btBtn("清屏", false, new View.OnClickListener() {
            @Override public void onClick(View v) { btTermOut = ""; renderTools(); }
        }), lpw());
        c.addView(br, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView tip = sub("help status sites files logs mem load ip ping date restart clear\n"
                + "只跑白名单指令，不执行任意 shell；数据来自本机前台服务。", 10);
        tip.setSingleLine(false); c.addView(tip, lp(0, 8));
    }

    private void btRunCmd(String c) {
        if (c.length() == 0) return;
        if ("clear".equals(c.trim().toLowerCase(java.util.Locale.US))) { btTermOut = ""; renderTools(); return; }
        String r = net.lyu323.unified.BtPanel.command(this, c);
        btTermOut += (btTermOut.length() > 0 ? "\n" : "") + "$ " + c + "\n" + r;
        if (btTermOut.length() > 12000) btTermOut = btTermOut.substring(btTermOut.length() - 12000);
        logEx("面板", "I", "终端指令 " + c);
        renderTools();
    }

    private void btSettings(LinearLayout box) {
        final int cur = net.lyu323.unified.BuiltinWeb.template(this);
        String[] names = net.lyu323.unified.BuiltinWeb.templateNames();
        LinearLayout c = card(box);
        c.addView(title("网站设置", 13, true), lp(0, 0));
        c.addView(hair(8));
        c.addView(btKv("配置端口", String.valueOf(net.lyu323.unified.BuiltinWeb.configuredPort(this))));
        c.addView(btKv("网站标题", sp.getString("webTitle", "我的内置网站")));
        c.addView(btKv("当前模板", names[cur]));
        c.addView(btKv("自定义 HTML", net.lyu323.unified.BuiltinWeb.hasCustom(this) ? "已启用" : "未启用"));
        c.addView(btKv("访客留言", net.lyu323.unified.CommunityStore.guestWrite(this) ? "已开启" : "已关闭"));
        c.addView(hair(8));
        c.addView(sub("切换模板", 11), lp(0, 2));
        for (int i = 0; i < names.length; i++) {
            final int id = i;
            c.addView(btBtn((cur == i ? "✓ " : "") + names[i], cur == i,
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    net.lyu323.unified.BuiltinWeb.setTemplate(UnifiedActivity.this, id);
                    toast("已切换 · " + names[id]); renderTools();
                }
            }), new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        c.addView(hair(8));
        c.addView(btBtn(net.lyu323.unified.CommunityStore.guestWrite(this)
                ? "关闭访客留言" : "开启访客留言", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !net.lyu323.unified.CommunityStore.guestWrite(UnifiedActivity.this);
                net.lyu323.unified.CommunityStore.setGuestWrite(UnifiedActivity.this, on);
                toast(on ? "已开启访客留言" : "已关闭访客留言"); renderTools();
            }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout c2 = card(box);
        c2.addView(btBtn("去内置网站页改端口 / 标题 / 内容", false, new View.OnClickListener() {
            @Override public void onClick(View v) { toolsTab = 0; renderTools(); }
        }), new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView tip = sub("面板与网站共用同一份配置；访客依旧不能上传文件或改配置。", 10);
        tip.setSingleLine(false); c2.addView(tip, lp(0, 8));
    }

    /** 面板专属键值行：值不再被单行省略号截断，最多两行完整显示。 */
    private View btKv(String k, String v) {
        LinearLayout r = row(null);
        r.setPadding(0, dp(5), 0, 0);
        r.setGravity(Gravity.TOP);
        TextView kk = sub(k, 11);
        r.addView(kk, new LinearLayout.LayoutParams(0, WRAP, 0.9f));
        TextView x = title(v, 12, false);
        x.setSingleLine(false);
        x.setMaxLines(3);
        x.setEllipsize(android.text.TextUtils.TruncateAt.END);
        x.setGravity(Gravity.END);
        r.addView(x, new LinearLayout.LayoutParams(0, WRAP, 1.25f));
        return r;
    }

    /** 面板专属按钮：主操作绿、次操作深灰描边，不再和粉色体系撞色。 */
    private View btBtn(String s, boolean primary, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(12); t.setGravity(Gravity.CENTER);
        t.setTextColor(primary ? Color.WHITE : 0xFFCBD7E2);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(dp(7), dp(10), dp(7), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setColor(primary ? BT_GREEN : BT_DARK);
        g.setCornerRadius(dp(11));
        g.setStroke(1, primary ? BT_GREEN : 0xFF3C4E5E);
        t.setBackground(g); t.setOnClickListener(l);
        return t;
    }

    private View btSection(String s) {
        TextView t = title(s, 13, true);
        t.setTextColor(0xFF1E7A32);
        return t;
    }
    private View btNote(String s) {
        TextView t = sub(s, 10);
        t.setSingleLine(false);
        t.setTextColor(0xFF7E8B98);
        return t;
    }
    /** 官网能力的胶囊标签，统一绿色系。 */
    private View btChip(String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(10); t.setTextColor(0xFF1E7A32);
        t.setPadding(dp(9), dp(5), dp(9), dp(5));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFEAF6EC); g.setCornerRadius(dp(9));
        g.setStroke(1, 0xFFC9E8CF);
        t.setBackground(g);
        return t;
    }
    private void btChipFlow(LinearLayout card, String[] items, int perRow) {
        LinearLayout line = null;
        for (int i = 0; i < items.length; i++) {
            if (i % perRow == 0) {
                line = row(null);
                card.addView(line, new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1);
            p.rightMargin = dp(5);
            line.addView(btChip(items[i]), p);
        }
        if (line != null && items.length % perRow != 0)
            for (int i = 0; i < perRow - items.length % perRow; i++)
                line.addView(new View(this), new LinearLayout.LayoutParams(0, WRAP, 1));
    }

    /** 「宝塔」子页：官网能力清单 + 官方 API 对接 + 技能开关 + 4 步安装引导。 */
    private void btOfficial(LinearLayout box) {
        net.lyu323.unified.BtOfficial O = null; // 仅注释用途，静态调用见下
        LinearLayout c0 = card(box);
        c0.addView(btSection("宝塔面板 · 官网能力内置"), lp(0, 0));
        c0.addView(btNote("能力口径来自 bt.cn 官网与 docs.bt.cn 官方文档；"
                + "本页把官网的功能体系、官方 API 客户端、技能与助手内置进面板。"), lp(0, 6));
        c0.addView(hair(8));
        btChipFlow(c0, net.lyu323.unified.BtOfficial.FEATURES, 3);

        LinearLayout c1 = card(box);
        c1.addView(btSection("官方 API 对接"), lp(0, 0));
        c1.addView(btNote("面板设置 → API 接口 → 开启并创建接口密钥；"
                + "官方签名 request_token = md5(request_time + md5(api_sk))，统一 POST 表单。"
                + "密钥只保存在本机，面板侧建议配 IP 白名单。"), lp(0, 6));
        c1.addView(hair(8));
        c1.addView(btKv("当前状态", net.lyu323.unified.BtOfficial.configured(this)
                ? "已配置，可调用官方面板接口" : "未配置（本机面板功能不受影响）"));
        c1.addView(btKv("面板地址", net.lyu323.unified.BtOfficial.baseUrl(this).length() > 0
                ? net.lyu323.unified.BtOfficial.baseUrl(this) : "—"));
        c1.addView(btKv("接口密钥", net.lyu323.unified.BtOfficial.maskedSk(this)));
        c1.addView(hair(8));
        final EditText urlEt = new EditText(this);
        urlEt.setHint("https://你的面板:8888");
        urlEt.setText(net.lyu323.unified.BtOfficial.baseUrl(this));
        urlEt.setTextSize(12); urlEt.setTextColor(TEXT);
        urlEt.setPadding(dp(12), dp(9), dp(12), dp(9));
        urlEt.setBackground(editBg());
        c1.addView(urlEt, new LinearLayout.LayoutParams(MATCH, WRAP));
        final EditText skEt = new EditText(this);
        skEt.setHint("接口密钥 api_sk（只存本机）");
        skEt.setText(net.lyu323.unified.BtOfficial.apiSk(this));
        skEt.setTextSize(12); skEt.setTextColor(TEXT);
        skEt.setPadding(dp(12), dp(9), dp(12), dp(9));
        skEt.setBackground(editBg());
        c1.addView(skEt, lp(0, 8));
        LinearLayout br = row(null);
        br.addView(btBtn("保存并启用", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String u = urlEt.getText().toString().trim();
                String k = skEt.getText().toString().trim();
                if (u.length() == 0 || k.length() == 0) { toast("面板地址和接口密钥都要填"); return; }
                if (!u.startsWith("http://") && !u.startsWith("https://")) {
                    toast("地址要以 http:// 或 https:// 开头"); return;
                }
                net.lyu323.unified.BtOfficial.save(UnifiedActivity.this, u, k, true);
                logEx("面板", "I", "已配置宝塔官方 API 对接 · 面板地址 " + u);
                toast("已保存，密钥只在本机"); renderTools();
            }
        }), lpw());
        br.addView(btBtn("停用", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                net.lyu323.unified.BtOfficial.save(UnifiedActivity.this,
                        net.lyu323.unified.BtOfficial.baseUrl(UnifiedActivity.this), "", false);
                toast("已停用官方 API 对接"); renderTools();
            }
        }), lpw());
        c1.addView(br, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout br2 = row(null);
        br2.addView(btBtn("测试连接", false, new View.OnClickListener() {
            @Override public void onClick(View v) { btApiTest(); }
        }), lpw());
        br2.addView(btBtn("API 文档", false, new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl(net.lyu323.unified.BtOfficial.API_DOC); }
        }), lpw());
        c1.addView(br2, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout br3 = row(null);
        br3.addView(btBtn("宝塔官网", false, new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl(net.lyu323.unified.BtOfficial.SITE); }
        }), lpw());
        br3.addView(btBtn("开源仓库", false, new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl(net.lyu323.unified.BtOfficial.GITHUB); }
        }), lpw());
        c1.addView(br3, new LinearLayout.LayoutParams(MATCH, WRAP));

        LinearLayout c2 = card(box);
        c2.addView(btSection("技能管理 · " + net.lyu323.unified.BtOfficial.skillOnCount(this)
                + " / " + net.lyu323.unified.BtOfficial.SKILLS.length + " 启用"), lp(0, 0));
        c2.addView(btNote("官网口径：内置技能开箱即用，按需启用减少误调用。"), lp(0, 6));
        c2.addView(hair(8));
        for (int i = 0; i < net.lyu323.unified.BtOfficial.SKILLS.length; i++) {
            final String[] f = net.lyu323.unified.BtOfficial.SKILLS[i].split("\\|");
            LinearLayout r = row(null); r.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout tx = new LinearLayout(this);
            tx.setOrientation(LinearLayout.VERTICAL);
            TextView n = title(f[1], 12, true); tx.addView(n, lp(0, 0));
            View d = btNote(f[2]); tx.addView(d, lp(0, 2));
            r.addView(tx, new LinearLayout.LayoutParams(0, WRAP, 1));
            final boolean on = net.lyu323.unified.BtOfficial.skill(this, f[0]);
            TextView sw = new TextView(this);
            sw.setText(on ? "已开启" : "已关闭"); sw.setTextSize(11);
            sw.setTextColor(on ? Color.WHITE : 0xFFCBD7E2);
            sw.setPadding(dp(11), dp(6), dp(11), dp(6));
            GradientDrawable sg = new GradientDrawable();
            sg.setColor(on ? BT_GREEN : BT_DARK); sg.setCornerRadius(dp(9));
            sw.setBackground(sg);
            sw.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    net.lyu323.unified.BtOfficial.setSkill(UnifiedActivity.this, f[0], !on);
                    toast(f[1] + (!on ? " 已开启" : " 已关闭")); renderTools();
                }
            });
            r.addView(sw, new LinearLayout.LayoutParams(WRAP, WRAP));
            c2.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
            if (i < net.lyu323.unified.BtOfficial.SKILLS.length - 1) c2.addView(hair(6));
        }

        LinearLayout c3 = card(box);
        c3.addView(btSection("官网 · 简单 4 步安装引导"), lp(0, 0));
        c3.addView(btNote("宝塔面板服务端装在服务器上；手机 App 内置的是能力体系与官方 API 客户端，"
                + "不是把 Linux 面板服务端塞进手机。"), lp(0, 6));
        c3.addView(hair(8));
        for (int i = 0; i < net.lyu323.unified.BtOfficial.INSTALL_STEPS.length; i++) {
            TextView t = sub((i + 1) + ". " + net.lyu323.unified.BtOfficial.INSTALL_STEPS[i], 11);
            t.setSingleLine(false); t.setTextColor(TEXT);
            c3.addView(t, lp(0, 5));
        }
        c3.addView(hair(8));
        c3.addView(btSection("官方 API 模块 · " + net.lyu323.unified.BtOfficial.MODULES.length + " 类"), lp(0, 2));
        for (int i = 0; i < net.lyu323.unified.BtOfficial.MODULES.length; i++) {
            String[] f = net.lyu323.unified.BtOfficial.MODULES[i].split("\\|");
            LinearLayout r = row(null); r.setGravity(Gravity.CENTER_VERTICAL);
            TextView m = sub(f[0], 10); m.setTypeface(android.graphics.Typeface.MONOSPACE);
            m.setTextColor(BT_GREEN);
            r.addView(m, new LinearLayout.LayoutParams(dp(82), WRAP));
            TextView d = sub(f[1] + " · " + f[2], 10);
            d.setSingleLine(false); d.setTextColor(0xFF7E8B98);
            r.addView(d, new LinearLayout.LayoutParams(0, WRAP, 1));
            c3.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
    }

    private void btApiTest() {
        if (!net.lyu323.unified.BtOfficial.configured(this)) {
            toast("先填面板地址和接口密钥并保存"); return;
        }
        toast("正在连接宝塔面板…");
        new Thread(new Runnable() {
            @Override public void run() {
                final String r = net.lyu323.unified.BtOfficial.test(UnifiedActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        String msg;
                        boolean ok;
                        try {
                            org.json.JSONObject o = new org.json.JSONObject(r);
                            msg = o.optString("msg", "");
                            ok = o.optBoolean("ok", true)
                                    && !msg.contains("失败") && !msg.contains("无法")
                                    && !msg.contains("连不上") && !msg.contains("未配置")
                                    && !msg.contains("不是 JSON") && !msg.contains("HTTP ")
                                    && !msg.contains("校验失败") && !msg.contains("不合法");
                        } catch (Throwable t) { msg = r; ok = false; }
                        logEx("面板", ok ? "I" : "E", "宝塔官方 API 测试连接 · " + msg);
                        resultDialog(ok ? "ok" : "error", "宝塔 API 测试连接",
                                ok ? "已连上你自己的宝塔面板" : "未能连上宝塔面板",
                                msg.length() > 0 ? msg : "接口无返回内容",
                                "确认已在「面板设置 → API 接口」开启并取得接口密钥、"
                                        + "面板 IP 白名单包含手机出口 IP、地址带正确端口（常见 8888）。"
                                        + "官方签名按 md5(request_time + md5(api_sk)) 生成，密钥只存本机。",
                                r, new Runnable() {
                            @Override public void run() { btApiTest(); }
                        }, "重新测试");
                    }
                });
            }
        }, "bt-api-test").start();
    }

    /** 「诊断」子页：官网口径的故障诊断/生成报告/站点分析/安全分析 + 12 个助手。 */
    private void btDiagnose(LinearLayout box) {
        LinearLayout c0 = card(box);
        c0.addView(btSection("故障诊断 · 生成报告"), lp(0, 0));
        c0.addView(btNote("对应官网「故障诊断、生成报告、站点分析、安全分析」；"
                + "报告全部由本机前台服务的真实数据生成，不上传。"), lp(0, 6));
        c0.addView(hair(8));
        LinearLayout br = row(null);
        br.addView(btBtn("生成完整报告", true, new View.OnClickListener() {
            @Override public void onClick(View v) { btShowReport("诊断报告",
                    net.lyu323.unified.BtOfficial.report(UnifiedActivity.this)); }
        }), lpw());
        br.addView(btBtn("故障诊断", false, new View.OnClickListener() {
            @Override public void onClick(View v) { btShowReport("故障诊断",
                    net.lyu323.unified.BtOfficial.diagnosis(UnifiedActivity.this)); }
        }), lpw());
        c0.addView(br, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout br2 = row(null);
        br2.addView(btBtn("站点分析", false, new View.OnClickListener() {
            @Override public void onClick(View v) { btShowReport("站点分析",
                    net.lyu323.unified.BtOfficial.siteAnalysis(UnifiedActivity.this)); }
        }), lpw());
        br2.addView(btBtn("安全分析", false, new View.OnClickListener() {
            @Override public void onClick(View v) { btShowReport("安全分析",
                    net.lyu323.unified.BtOfficial.securityAnalysis(UnifiedActivity.this)); }
        }), lpw());
        c0.addView(br2, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout br3 = row(null);
        br3.addView(btBtn("负载体检", false, new View.OnClickListener() {
            @Override public void onClick(View v) { btShowReport("负载体检",
                    net.lyu323.unified.BtOfficial.loadCheck()); }
        }), lpw());
        br3.addView(btBtn("日志分析", false, new View.OnClickListener() {
            @Override public void onClick(View v) { btShowReport("日志分析 · 最近 20 行",
                    net.lyu323.unified.BtOfficial.logTail(UnifiedActivity.this, 20)); }
        }), lpw());
        c0.addView(br3, new LinearLayout.LayoutParams(MATCH, WRAP));

        LinearLayout c1 = card(box);
        c1.addView(btSection("专业助手 · " + net.lyu323.unified.BtOfficial.ASSISTANTS.length
                + " 个 / 8 类"), lp(0, 0));
        c1.addView(btNote("按官网「助手列表」分类内置；点助手即按本机真实数据生成对应场景的分析。"), lp(0, 6));
        c1.addView(hair(8));
        for (int i = 0; i < net.lyu323.unified.BtOfficial.ASSISTANTS.length; i++) {
            final String[] f = net.lyu323.unified.BtOfficial.ASSISTANTS[i].split("\\|");
            LinearLayout r = row(null); r.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout tx = new LinearLayout(this);
            tx.setOrientation(LinearLayout.VERTICAL);
            TextView n = title(f[0], 12, true); tx.addView(n, lp(0, 0));
            View d = btNote(f[1] + " · " + f[2]); tx.addView(d, lp(0, 2));
            r.addView(tx, new LinearLayout.LayoutParams(0, WRAP, 1));
            TextView go = new TextView(this);
            go.setText("分析"); go.setTextSize(11); go.setTextColor(Color.WHITE);
            go.setPadding(dp(11), dp(6), dp(11), dp(6));
            GradientDrawable gg = new GradientDrawable();
            gg.setColor(BT_GREEN); gg.setCornerRadius(dp(9));
            go.setBackground(gg);
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { btAssistant(f); }
            });
            r.addView(go, new LinearLayout.LayoutParams(WRAP, WRAP));
            c1.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
            if (i < net.lyu323.unified.BtOfficial.ASSISTANTS.length - 1) c1.addView(hair(6));
        }
    }

    /** 助手 → 本机对应数据源，不假装接了云端大模型。 */
    private void btAssistant(String[] f) {
        String n = f[0], cat = f[1];
        String body;
        if (n.contains("日志")) body = "最近日志（20 行）\n\n"
                + net.lyu323.unified.BtOfficial.logTail(this, 20);
        else if (n.contains("性能") || n.contains("服务器分析"))
            body = net.lyu323.unified.BtOfficial.loadCheck();
        else if (n.contains("安全")) body = net.lyu323.unified.BtOfficial.securityAnalysis(this);
        else if (n.contains("流量") || n.contains("网站") || n.contains("DNS"))
            body = net.lyu323.unified.BtOfficial.siteAnalysis(this);
        else if (n.contains("文件") || n.contains("FTP") || n.contains("SSL")
                || n.contains("数据库") || n.contains("计划任务"))
            body = "[" + cat + "] " + f[2] + "\n\n"
                    + "手机端没有对应的 Linux 服务进程，这里给出本机可核对的部分：\n\n"
                    + net.lyu323.unified.BtOfficial.siteAnalysis(this)
                    + net.lyu323.unified.BtOfficial.securityAnalysis(this)
                    + "\n如需分析服务器上的真实服务，到「宝塔」页配置官方 API 对接。";
        else body = net.lyu323.unified.BtOfficial.diagnosis(this);
        btShowReport(n, body);
    }

    private void btShowReport(String ttl, final String text) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextSize(11); tv.setTextColor(TEXT);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setSingleLine(false);
        tv.setPadding(dp(10), dp(8), dp(10), dp(8));
        final AlertDialog[] hd = new AlertDialog[1];
        View cp = btBtn("复制报告", true, new View.OnClickListener() {
            @Override public void onClick(View v) { copy(text); toast("已复制报告"); }
        });
        View cl = btBtn("关闭", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
            }
        });
        hd[0] = cardDialog(ttl, "本机真实数据 · 内容不上传", tv, new View[]{cp, cl});
        logEx("面板", "I", "生成报告 · " + ttl + " · " + text.length() + " 字符");
    }

    /** 打开完整 Web 版宝塔式面板；网站没跑就先自动拉起。 */
    private void openBtPanelWeb() {
        final int p = net.lyu323.unified.BuiltinWeb.port(this);
        if (!net.lyu323.unified.BuiltinWeb.isRunning()) {
            startWeb(p, true);
            toast("正在启动本机服务…");
            h.postDelayed(new Runnable() { @Override public void run() { showBtWebView(p); } }, 1300);
        } else showBtWebView(p);
    }

    private void showBtWebView(final int p) {
        if (!net.lyu323.unified.BuiltinWeb.isRunning()) {
            String why = net.lyu323.unified.BuiltinWeb.lastStartError();
            if (why.length() == 0) why = "前台服务未能在端口 " + p + " 绑定监听（可能被系统限制后台启动）";
            resultDialog("error", "面板打开失败", "本机服务未运行，Web 面板无法加载", why,
                    "到「内置网站」页点启动，或换 8081 / 8090 端口再试；隧道本地地址要与端口一致。",
                    "", new Runnable() {
                @Override public void run() { startWeb(p, true); }
            }, "重试启动");
            return;
        }
        try {
            android.webkit.WebView wv = new android.webkit.WebView(this);
            wv.getSettings().setJavaScriptEnabled(true);
            wv.getSettings().setDomStorageEnabled(true);
            wv.setWebViewClient(new android.webkit.WebViewClient());
            wv.loadUrl("http://127.0.0.1:" + p + "/__bt/");
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            LinearLayout bar = new LinearLayout(this);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setPadding(dp(14), dp(7), dp(10), dp(7));
            bar.setBackgroundColor(BT_DARK);
            TextView t = new TextView(this);
            t.setText("127.0.0.1:" + p + " · 轻量运维面板");
            t.setTextColor(0xFFCBD7E2); t.setTextSize(11);
            bar.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
            TextView cl = new TextView(this);
            cl.setText("关闭"); cl.setTextColor(Color.WHITE); cl.setTextSize(12);
            cl.setPadding(dp(12), dp(6), dp(12), dp(6));
            cl.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (btDialog != null) btDialog.dismiss(); } catch (Throwable ignored) {}
                }
            });
            bar.addView(cl, new LinearLayout.LayoutParams(WRAP, WRAP));
            root.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));
            root.addView(wv, new LinearLayout.LayoutParams(MATCH, 0, 1));
            android.app.Dialog d = new android.app.Dialog(this);
            d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
            d.setContentView(root, new android.view.ViewGroup.LayoutParams(MATCH, MATCH));
            if (d.getWindow() != null) {
                d.getWindow().setLayout(MATCH, MATCH);
                d.getWindow().setBackgroundDrawable(
                        new android.graphics.drawable.ColorDrawable(0xFFFFFFFF));
                d.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            }
            btDialog = d;
            d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                @Override public void onDismiss(android.content.DialogInterface x) { btDialog = null; }
            });
            d.show();
            logEx("面板", "I", "打开宝塔式 Web 运维面板 · 端口 " + p);
        } catch (Throwable t) {
            toast("内嵌浏览器不可用，改用系统浏览器打开");
            openUrl("http://127.0.0.1:" + p + "/__bt/");
        }
    }

    /** 功能页预留子页：未知 · 正在开发中，敬请期待。 */
    private void renderComingSoon(LinearLayout page) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(18), dp(32), dp(18), dp(32));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(CORNER_DP)); g.setStroke(1, LINE);
        c.setBackground(g);
        TextView ic = new TextView(this);
        ic.setText("\u25cb"); ic.setTextSize(38); ic.setTextColor(ACCENT);
        ic.setGravity(Gravity.CENTER);
        c.addView(ic, lp(0, 0));
        TextView t = title("未知", 18, true);
        t.setGravity(Gravity.CENTER); t.setTextColor(ACCENT);
        c.addView(t, lp(0, 14));
        TextView d = sub("正在开发中，敬请期待", 12);
        d.setGravity(Gravity.CENTER);
        c.addView(d, lp(0, 8));
        page.addView(c, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void renderTools() {
        if (toolsRootV == null) return;
        toolsRootV.removeAllViews();
        toolsRootV.addView(buildToolsNav(), lp(0, 2));
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        toolsRootV.addView(page, lp(0, 10));
        // v6.7.3：AI 助手占第二格，连接配置收在它内部折叠；第三格留给后续新功能
        if (toolsTab == 1) {
            net.lyu323.unified.ai.AiPanel ai = new net.lyu323.unified.ai.AiPanel(this);
            page.addView(ai.assistant());
            try { applyGlobalGlass(page); } catch (Throwable ignored) {}
            return;
        }
        if (toolsTab == 2) { renderComingSoon(page); return; }
        toolsBoxV = page;
        try {
            webPort = sp.getInt("webPort", 8080);
            webTitle = sp.getString("webTitle", "我的内置网站");
            String bj = sp.getString("webBound", "");
            webBound = bj.length() > 0 ? new org.json.JSONObject(bj) : null;
            if (net.lyu323.unified.BuiltinWeb.isRunning()) webPort = net.lyu323.unified.BuiltinWeb.port();
        } catch (Throwable ignored) {}
        final boolean run = net.lyu323.unified.BuiltinWeb.isRunning();
        toolsBoxV.addView(webOverview(), lp(0, 12));
        TextView h1 = title("内置网站", 14, true); h1.setTextColor(ACCENT);
        toolsBoxV.addView(h1, lp(0, 16));
        LinearLayout c1 = card(null);
        LinearLayout sr = row(null); sr.setGravity(Gravity.CENTER_VERTICAL);
        webStateV = title(webTruth(), 13, true);
        String badge = probeBadge();
        webStateV.setTextColor(run ? (badge.startsWith("⚠") ? ACCENT_DEEP : STATE_OK) : MUTED);
        webStateV.setSingleLine(false);
        sr.addView(webStateV, new LinearLayout.LayoutParams(0, WRAP, 1));
        int actual = net.lyu323.unified.BuiltinWeb.port();
        sr.addView(sub(run && actual != webPort
                ? "端口 " + webPort + "（运行中 " + actual + "）" : "端口 " + webPort, 11),
                new LinearLayout.LayoutParams(WRAP, WRAP));
        c1.addView(sr, new LinearLayout.LayoutParams(MATCH, WRAP));
        c1.addView(hair(10));

        c1.addView(sub("自定义端口（1-65535）", 11), lp(0, 8));
        webPortV = new EditText(this);
        webPortV.setText(String.valueOf(webPort));
        webPortV.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        webPortV.setTextSize(14); webPortV.setTextColor(TEXT);
        webPortV.setPadding(dp(12), dp(9), dp(12), dp(9));
        webPortV.setBackground(editBg());
        c1.addView(webPortV, new LinearLayout.LayoutParams(MATCH, WRAP));
        c1.addView(sub("网站标题", 11), lp(0, 10));
        webTitleV = new EditText(this);
        webTitleV.setText(webTitle);
        webTitleV.setTextSize(14); webTitleV.setTextColor(TEXT);
        webTitleV.setPadding(dp(12), dp(9), dp(12), dp(9));
        webTitleV.setBackground(editBg());
        c1.addView(webTitleV, new LinearLayout.LayoutParams(MATCH, WRAP));

        LinearLayout br = row(null);
        br.addView(btn(run ? "停止" : "启动", true, new View.OnClickListener() {
            @Override public void onClick(View v) { toggleWeb(); }
        }), lpw());
        br.addView(btn("打开", false, new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl("http://127.0.0.1:" + webPort); }
        }), lpw());
        br.addView(btn("复制", false, new View.OnClickListener() {
            @Override public void onClick(View v) { copy("http://127.0.0.1:" + webPort); toast("已复制"); }
        }), lpw());
        c1.addView(br, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout br0 = row(null);
        br0.addView(btn("刷新状态", false, new View.OnClickListener() {
            @Override public void onClick(View v) { renderTools(); toast("已刷新"); }
        }), lpw());
        br0.addView(btn("重新拉起网站", false, new View.OnClickListener() {
            @Override public void onClick(View v) { restartWebNow(); }
        }), lpw());
        c1.addView(br0, new LinearLayout.LayoutParams(MATCH, WRAP));
        c1.addView(hair(8));
        c1.addView(kv("本机地址", "http://127.0.0.1:" + webPort));
        String lan = net.lyu323.unified.BuiltinWeb.lanIp();
        c1.addView(kv("局域网地址", lan.length() > 0 ? "http://" + lan + ":" + webPort : "未连接网络"));
        c1.addView(hair(8));
        webHitV = sub("访问 " + net.lyu323.unified.BuiltinWeb.hits() + " 次 · 最近 "
                + (net.lyu323.unified.BuiltinWeb.lastPath().length() > 0 ? net.lyu323.unified.BuiltinWeb.lastPath() : "—")
                + " " + net.lyu323.unified.BuiltinWeb.lastTime(), 11);
        c1.addView(webHitV, lp(0, 6));
        String[] tv2 = truth();
        if (tv2[2].length() > 0) {
            TextView pv = sub("探活：" + tv2[2], 10);
            pv.setTextColor(ACCENT); pv.setSingleLine(false);
            c1.addView(pv, lp(0, 6));
        }
        if (tv2[3].length() > 0) {
            TextView ph = sub("建议：" + tv2[3], 10);
            ph.setTextColor(MUTED); ph.setSingleLine(false);
            c1.addView(ph, lp(0, 4));
        }
        if (tv2[4].length() > 0) {
            TextView pn = sub(tv2[4], 10);
            pn.setTextColor(STATE_OK); pn.setSingleLine(false);
            c1.addView(pn, lp(0, 4));
        }
        c1.addView(sub("前台服务常驻；每 3 秒探本地、8 秒探公网，探活会用官方配置里所有 HTTP 域名逐个试 Host 头，"
                + "连续 2 次一致才切状态。节点返回「页面不存在」是 HTTP vhost 未命中，不是隧道未注册。", 10), lp(0, 8));
        toolsBoxV.addView(c1, lp(0, 10));

        // ---------------------------------------------------------- 网站内容：可编辑 / 可上传 / 可恢复
        TextView hc = title("网站内容", 14, true); hc.setTextColor(ACCENT);
        toolsBoxV.addView(hc, lp(0, 20));
        LinearLayout cc = card(null);
        webSourceV = title("当前：" + webSourceText(), 12, false);
        webSourceV.setSingleLine(false);
        cc.addView(webSourceV, lp(0, 0));
        cc.addView(hair(10));
        LinearLayout cr1 = row(null);
        cr1.addView(btn("编辑内容", true, new View.OnClickListener() {
            @Override public void onClick(View v) { editWebHtml(); }
        }), lpw());
        cr1.addView(btn("上传 HTML", false, new View.OnClickListener() {
            @Override public void onClick(View v) { pickWebHtml(); }
        }), lpw());
        cc.addView(cr1, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout cr2 = row(null);
        cr2.addView(btn("恢复默认", false, new View.OnClickListener() {
            @Override public void onClick(View v) { resetWebHtml(); }
        }), lpw());
        cr2.addView(btn("查看源码", false, new View.OnClickListener() {
            @Override public void onClick(View v) { viewWebHtml(); }
        }), lpw());
        cc.addView(cr2, new LinearLayout.LayoutParams(MATCH, WRAP));
        cc.addView(sub("支持在线改 HTML，或从文件管理器上传自己的 .html；内容保存在本机，重启 App 不丢。\n"
                + "页面里可用 {{TITLE}} {{PORT}} {{HITS}} {{LASTPATH}} {{TIME}} {{LAN}} {{BOUND}} 占位符显示真值。", 10), lp(0, 10));
        toolsBoxV.addView(cc, lp(0, 10));
        // ---------------------------------------------------------- 第十八步：模板
        TextView ht = title("网站模板", 14, true); ht.setTextColor(ACCENT);
        toolsBoxV.addView(ht, lp(0, 20));
        LinearLayout ct = card(null);
        ct.addView(title("当前：" + net.lyu323.unified.BuiltinWeb.templateLabel(UnifiedActivity.this)
                + (net.lyu323.unified.BuiltinWeb.hasCustom(UnifiedActivity.this) ? "（自定义 HTML 优先）" : ""), 12, false), lp(0, 0));
        ct.addView(hair(10));
        String[] tns = net.lyu323.unified.BuiltinWeb.templateNames();
        for (int q = 0; q < tns.length; q += 2) {
            LinearLayout tr = row(null);
            for (int k = q; k < Math.min(q + 2, tns.length); k++) {
                final int ti = k;
                tr.addView(btn(tns[ti], net.lyu323.unified.BuiltinWeb.template(UnifiedActivity.this) == ti, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        net.lyu323.unified.BuiltinWeb.setTemplate(UnifiedActivity.this, ti);
                        logEx("网站", "I", "切换模板 · " + tns[ti]);
                        toast("已切换：" + tns[ti]);
                        renderTools();
                    }
                }), lpw());
            }
            ct.addView(tr, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        ct.addView(sub("切换模板会清除自定义 HTML；模板页仍支持 {{TITLE}} {{PORT}} {{HITS}} "
                + "{{LAN}} {{BOUND}} 占位符，下载模板另有 {{FILES}}。", 10), lp(0, 10));
        toolsBoxV.addView(ct, lp(0, 10));

        // ---------------------------------------------------------- 第十八步：只读下载站
        TextView hf = title("下载文件（访客只读）", 14, true); hf.setTextColor(ACCENT);
        toolsBoxV.addView(hf, lp(0, 20));
        LinearLayout cf = card(null);
        java.io.File[] wfs = net.lyu323.unified.BuiltinWeb.files(UnifiedActivity.this);
        long total = 0;
        for (int q = 0; q < wfs.length; q++) total += wfs[q].length();
        cf.addView(title("已放入 " + wfs.length + " 个文件 · 共 " + net.lyu323.unified.BuiltinWeb.fileSize(total), 12, false), lp(0, 0));
        cf.addView(hair(10));
        if (wfs.length == 0) {
            cf.addView(sub("还没有文件。点「放入文件」从本机选择，访客打开网站就能下载。", 11), lp(0, 6));
        } else {
            for (int q = 0; q < wfs.length && q < 24; q++) {
                final java.io.File wf = wfs[q];
                LinearLayout fr = row(null); fr.setGravity(Gravity.CENTER_VERTICAL);
                TextView fn = sub(wf.getName() + "  ·  " + net.lyu323.unified.BuiltinWeb.fileSize(wf.length()), 11);
                fn.setSingleLine(true);
                fn.setEllipsize(android.text.TextUtils.TruncateAt.END);
                fr.addView(fn, new LinearLayout.LayoutParams(0, WRAP, 1));
                TextView del = new TextView(UnifiedActivity.this);
                del.setText("移除"); del.setTextSize(12); del.setTextColor(ACCENT);
                del.setPadding(dp(12), dp(7), dp(4), dp(7));
                del.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        net.lyu323.unified.BuiltinWeb.removeFile(UnifiedActivity.this, wf.getName());
                        logEx("网站", "I", "移除可下载文件 · " + wf.getName());
                        renderTools();
                    }
                });
                fr.addView(del, new LinearLayout.LayoutParams(WRAP, WRAP));
                cf.addView(fr, lp(0, 3));
            }
            if (wfs.length > 24) cf.addView(sub("…还有 " + (wfs.length - 24) + " 个", 10), lp(0, 4));
        }
        LinearLayout fr1 = row(null);
        fr1.addView(btn("放入文件", true, new View.OnClickListener() {
            @Override public void onClick(View v) { pickWebFiles(); }
        }), lpw());
        fr1.addView(btn("打开下载页", false, new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl("http://127.0.0.1:" + webPort); }
        }), lpw());
        cf.addView(fr1, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout fr2 = row(null);
        fr2.addView(btn("清空文件", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                int n = net.lyu323.unified.BuiltinWeb.clearFiles(UnifiedActivity.this);
                logEx("网站", "I", "清空可下载文件 · " + n + " 个");
                toast("已清空 " + n + " 个"); renderTools();
            }
        }), lpw());
        fr2.addView(btn("复制下载地址", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy("http://127.0.0.1:" + webPort); toast("已复制本机地址");
            }
        }), lpw());
        cf.addView(fr2, new LinearLayout.LayoutParams(MATCH, WRAP));
        cf.addView(sub("选「文件下载站」模板后，访客打开网站就能看到文件列表并下载；"
                + "服务端只接受 GET/HEAD，POST/PUT/DELETE 一律 405，别人只能下载、不能放文件。", 10), lp(0, 10));
        toolsBoxV.addView(cf, lp(0, 10));


        // ---------------------------------------------------------- 绑定隧道（测试）
        TextView h2 = title("绑定隧道（测试）", 14, true); h2.setTextColor(ACCENT);
        toolsBoxV.addView(h2, lp(0, 20));
        LinearLayout c2 = card(null);
        bindInfoV = title(bindSummary(), 12, false);
        bindInfoV.setSingleLine(false);
        c2.addView(bindInfoV, lp(0, 0));
        c2.addView(hair(10));
        LinearLayout br2 = row(null);
        final View pick = btn("选择隧道", true, null);
        pick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickBindTunnel(pick); }
        });
        br2.addView(pick, lpw());
        br2.addView(btn("解绑", false, new View.OnClickListener() {
            @Override public void onClick(View v) { unbindTunnel(); }
        }), lpw());
        c2.addView(br2, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout br3 = row(null);
        br3.addView(btn("启动绑定隧道", false, new View.OnClickListener() {
            @Override public void onClick(View v) { startBoundTunnel(); }
        }), lpw());
        br3.addView(btn("查看地址", false, new View.OnClickListener() {
            @Override public void onClick(View v) { showBindAddr(); }
        }), lpw());
        c2.addView(br3, new LinearLayout.LayoutParams(MATCH, WRAP));
        c2.addView(sub("绑定后自动读取官方隧道的本地地址/端口/连接域名，并把内置网站端口改成同一端口；若网站正在运行会自动重启。", 10), lp(0, 10));
        toolsBoxV.addView(c2, lp(0, 10));
        addSiteProfiles(toolsBoxV);
    }

    // ---------------------------------------------------------------- v5.0.0 站点方案池
    private java.util.ArrayList<net.lyu323.unified.SiteProfiles.Site> sites() {
        try { return net.lyu323.unified.SiteProfiles.parse(sp.getString("siteProfiles", "[]")); }
        catch (Throwable t) { return new java.util.ArrayList<net.lyu323.unified.SiteProfiles.Site>(); }
    }
    private void saveSites(java.util.ArrayList<net.lyu323.unified.SiteProfiles.Site> list) {
        sp.edit().putString("siteProfiles", net.lyu323.unified.SiteProfiles.encode(list)).commit();
    }
    private void startSiteService(net.lyu323.unified.SiteProfiles.Site s) {
        try {
            Intent sv = new Intent(this, net.lyu323.unified.chm.FrpService.class)
                    .setAction(net.lyu323.unified.chm.FrpService.ACTION_WEB_ADD)
                    .putExtra("webPort", s.port)
                    .putExtra("webTitle", s.title)
                    .putExtra("webBound", s.domain.length() > 0 ? s.domain : s.name);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(sv); else startService(sv);
        } catch (Throwable t) { toast("启动站点失败：" + t.getMessage()); }
    }
    private void stopSiteService(int port) {
        try {
            startService(new Intent(this, net.lyu323.unified.chm.FrpService.class)
                    .setAction(net.lyu323.unified.chm.FrpService.ACTION_WEB_STOP_PORT)
                    .putExtra("webPort", port));
        } catch (Throwable ignored) {}
    }

    private void addSiteProfiles(final LinearLayout box) {
        TextView h = title("站点方案 · 多站点", 14, true); h.setTextColor(ACCENT);
        box.addView(h, lp(0, 20));
        final java.util.ArrayList<net.lyu323.unified.SiteProfiles.Site> list = sites();
        LinearLayout c = card(null);
        int onCount = 0;
        for (int i = 0; i < list.size(); i++)
            if (net.lyu323.unified.BuiltinWeb.portRunning(list.get(i).port)) onCount++;
        c.addView(title(net.lyu323.unified.SiteProfiles.summary(list)
                + "  ·  运行中 " + onCount + " 个", 12, true), lp(0, 0));
        c.addView(hair(10));

        LinearLayout r1 = row(null);
        r1.addView(btn("批量绑定全部隧道", true, new View.OnClickListener() {
            @Override public void onClick(View v) { siteBatchBind(); }
        }), lpw());
        r1.addView(btn("一键启动全部", false, new View.OnClickListener() {
            @Override public void onClick(View v) { siteStartAll(); }
        }), lpw());
        c.addView(r1, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout r2 = row(null);
        r2.addView(btn("一键测试全部", true, new View.OnClickListener() {
            @Override public void onClick(View v) { siteTestAll(false, null); }
        }), lpw());
        r2.addView(btn("停止全部站点", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                stopWeb(); toast("已请求停止全部站点"); renderTools();
            }
        }), lpw());
        c.addView(r2, new LinearLayout.LayoutParams(MATCH, WRAP));
        c.addView(hair(10));

        if (list.isEmpty()) {
            c.addView(sub("还没有站点方案。点「批量绑定全部隧道」，会自动把每条隧道分配到独立端口，"
                    + "一次生成多套方案；之后可同时运行、一次测试全部，不用一条条点。", 11), lp(0, 6));
        } else {
            for (int i = 0; i < list.size(); i++) {
                final net.lyu323.unified.SiteProfiles.Site st = list.get(i);
                boolean run = net.lyu323.unified.BuiltinWeb.portRunning(st.port);
                LinearLayout line = row(null); line.setGravity(Gravity.CENTER_VERTICAL);
                TextView d = new TextView(this);
                d.setText(run ? "●" : "○"); d.setTextSize(13);
                d.setTextColor(run ? STATE_OK : MUTED);
                line.addView(d, new LinearLayout.LayoutParams(WRAP, WRAP));
                TextView t = sub(st.label() + "  ·  " + st.port
                        + (st.domain.length() > 0 ? "  ·  " + st.domain : ""), 11);
                t.setSingleLine(false);
                line.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
                TextView go = new TextView(this);
                go.setText(run ? "停止" : "启动"); go.setTextSize(12);
                go.setTextColor(ACCENT); go.setPadding(dp(9), dp(6), dp(5), dp(6));
                go.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (net.lyu323.unified.BuiltinWeb.portRunning(st.port)) stopSiteService(st.port);
                        else startSiteService(st);
                        toast((net.lyu323.unified.BuiltinWeb.portRunning(st.port) ? "已请求停止 " : "已请求启动 ")
                                + st.label());
                        h.postDelayed(new Runnable() {
                            @Override public void run() { renderTools(); }
                        }, 600);
                    }
                });
                line.addView(go, new LinearLayout.LayoutParams(WRAP, WRAP));
                TextView ts = new TextView(this);
                ts.setText("测试"); ts.setTextSize(12); ts.setTextColor(0xFF4C6B95);
                ts.setPadding(dp(7), dp(6), dp(4), dp(6));
                ts.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { siteTestAll(true, st); }
                });
                line.addView(ts, new LinearLayout.LayoutParams(WRAP, WRAP));
                TextView rm = new TextView(this);
                rm.setText("移除"); rm.setTextSize(12); rm.setTextColor(STATE_ERR);
                rm.setPadding(dp(7), dp(6), dp(2), dp(6));
                rm.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (net.lyu323.unified.BuiltinWeb.portRunning(st.port)) stopSiteService(st.port);
                        saveSites(net.lyu323.unified.SiteProfiles.remove(sites(), st.name));
                        logEx("站点", "I", "移除站点方案 · " + st.label() + " · 端口 " + st.port);
                        toast("已移除 " + st.label()); renderTools();
                    }
                });
                line.addView(rm, new LinearLayout.LayoutParams(WRAP, WRAP));
                c.addView(line, lp(0, 3));
            }
        }
        c.addView(sub("同一时刻可运行多个端口：每个方案独占一个 ServerSocket，前台服务统一持有；"
                + "端口冲突会自动顺延。测试按「本机 → 公网」逐条给出结果，一次看全。", 10), lp(0, 10));
        box.addView(c, lp(0, 10));
    }

    /** 一次把所有隧道变成站点方案，端口自动避让，并弹详细对照表。 */
    private void siteBatchBind() {
        if (cards.isEmpty()) { toast("暂无隧道，请先刷新官方列表"); return; }
        java.util.ArrayList<String[]> ts = new java.util.ArrayList<String[]>();
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            ts.add(new String[]{c.src, c.id, c.name, c.node, c.domain,
                    c.extra.length() > 0 ? c.extra.split("  \u00b7")[0].trim() : ""});
        }
        java.util.ArrayList<net.lyu323.unified.SiteProfiles.Site> made =
                net.lyu323.unified.SiteProfiles.fromTunnels(ts, sites());
        if (made.isEmpty()) { toast("没有可绑定的隧道"); return; }
        java.util.ArrayList<net.lyu323.unified.SiteProfiles.Site> all = sites();
        StringBuilder detail = new StringBuilder();
        for (int i = 0; i < made.size(); i++) {
            net.lyu323.unified.SiteProfiles.Site s = made.get(i);
            all = net.lyu323.unified.SiteProfiles.upsert(all, s);
            detail.append(s.label()).append("  →  端口 ").append(s.port)
                   .append("  →  ").append(s.domain.length() > 0 ? s.domain : "官方未给公网地址")
                   .append('\n');
        }
        saveSites(all);
        logEx("站点", "I", "批量绑定 " + made.size() + " 条隧道 · "
                + detail.toString().replace("\n", "  |  "));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView tv = sub("已生成 " + made.size() + " 个站点方案（共 " + all.size() + " 个）：\n\n"
                + detail.toString(), 12);
        tv.setSingleLine(false); tv.setLineSpacing(4f, 1.15f); tv.setTextColor(TEXT);
        body.addView(tv, lp(0, 2));
        body.addView(hair(8));
        body.addView(sub("点「一键启动全部」即可同时运行这些端口；"
                + "点「一键测试全部」一次拿到本机与公网结果。", 11), lp(0, 8));
        final AlertDialog[] hd = new AlertDialog[1];
        View go = btn("立即启动全部", true, null);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { hd[0].dismiss(); } catch (Throwable ignored) {}
                siteStartAll();
            }
        });
        View ok = btn("稍后", false, null);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { try { hd[0].dismiss(); } catch (Throwable ignored) {} }
        });
        hd[0] = cardDialog("批量绑定完成", net.lyu323.unified.SiteProfiles.summary(all), body, new View[]{go, ok});
        renderTools();
        toast("已批量绑定 " + made.size() + " 条隧道");
    }

    private void siteStartAll() {
        java.util.ArrayList<net.lyu323.unified.SiteProfiles.Site> list = sites();
        if (list.isEmpty()) { toast("请先批量绑定或添加站点方案"); return; }
        int n = 0;
        for (int i = 0; i < list.size(); i++) {
            if (!net.lyu323.unified.BuiltinWeb.portRunning(list.get(i).port)) {
                startSiteService(list.get(i)); n++;
            }
        }
        logEx("站点", "I", "一键启动全部站点 · 请求 " + n + " 个 · 已有 "
                + (list.size() - n) + " 个在运行");
        toast(n == 0 ? "全部站点已在运行中" : "已请求启动 " + n + " 个站点");
        h.postDelayed(new Runnable() { @Override public void run() { renderTools(); } }, 800);
    }

    /** 子线程探测：返回「✓ 200 / ○ 超时 / ✕ 404」这类短结果，不阻塞 UI。 */
    private String siteProbe(String url) {
        if (url == null || url.length() == 0) return "未绑定";
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(3000); c.setReadTimeout(3000);
            c.setRequestMethod("GET");
            c.setRequestProperty("User-Agent", "UnifiedLauncher/5.0.0");
            int code = c.getResponseCode();
            c.disconnect();
            return code < 400 ? "✓ " + code : "✕ " + code;
        } catch (java.net.SocketTimeoutException e) { return "○ 超时"; }
        catch (Throwable e) { return "○ " + (e.getMessage() == null ? "不可达" : "不可达"); }
    }

    /** 一键测试全部：一次列出每个站点的本机与公网结果，不用逐条点。 */
    private void siteTestAll(final boolean single,
                             final net.lyu323.unified.SiteProfiles.Site one) {
        final java.util.ArrayList<String[]> plan = new java.util.ArrayList<String[]>();
        if (single && one != null) {
            plan.add(new String[]{one.name, "http://127.0.0.1:" + one.port + "/",
                    one.domain.length() > 0 ? (one.domain.contains(".") ? "http://" + one.domain : one.domain) : "",
                    String.valueOf(one.port)});
        } else {
            java.util.ArrayList<String[]> p = net.lyu323.unified.SiteProfiles.testPlan(sites());
            for (int i = 0; i < p.size(); i++)
                plan.add(new String[]{p.get(i)[0], p.get(i)[1] + "/", p.get(i)[2], p.get(i)[3]});
        }
        if (plan.isEmpty()) { toast("暂无站点方案，请先批量绑定"); return; }
        toast("正在测试 " + plan.size() + " 个站点…");
        new Thread(new Runnable() {
            @Override public void run() {
                final StringBuilder out = new StringBuilder();
                for (int i = 0; i < plan.size(); i++) {
                    String[] p = plan.get(i);
                    String local = siteProbe(p[1]);
                    String pub = p[2].length() > 0 ? siteProbe(p[2]) : "官方未给公网地址";
                    out.append(i + 1).append(". ").append(p[0]).append("  ·  端口 ").append(p[3])
                       .append("\n    本机 ").append(local)
                       .append("   |   公网 ").append(pub).append('\n');
                }
                logEx("站点", "I", "一键测试 " + plan.size() + " 个站点 · "
                        + out.toString().replace("\n", "  |  "));
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        LinearLayout body = new LinearLayout(UnifiedActivity.this);
                        body.setOrientation(LinearLayout.VERTICAL);
                        TextView tv = sub(out.toString(), 12);
                        tv.setSingleLine(false); tv.setLineSpacing(4f, 1.15f); tv.setTextColor(TEXT);
                        body.addView(tv, lp(0, 2));
                        body.addView(hair(8));
                        body.addView(sub("本机 ○ 超时通常表示该站点未启动；公网 ✕ 404 多为 HTTP vhost 未命中，"
                                + "不代表隧道离线。超时上限 3 秒，结果只反映此刻网络。", 10), lp(0, 8));
                        final AlertDialog[] hd = new AlertDialog[1];
                        View ok = btn("关闭", true, null);
                        ok.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                try { hd[0].dismiss(); } catch (Throwable ignored) {}
                            }
                        });
                        hd[0] = cardDialog("站点测试结果", "共 " + plan.size() + " 个 · 本机 → 公网",
                                body, new View[]{ok});
                    }
                });
            }
        }, "site-test").start();
    }

    private GradientDrawable editBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(SOFT); g.setCornerRadius(dp(12)); g.setStroke(1, LINE);
        return g;
    }

    // ---------------------------------------------------------------- 内置网站：交给前台服务
    private String webSourceText() {
        String t = net.lyu323.unified.BuiltinWeb.templateLabel(this);
        if (net.lyu323.unified.BuiltinWeb.hasCustom(this))
            return "自定义 HTML 优先 · " + net.lyu323.unified.BuiltinWeb.loadHtml(this).length() + " 字符（切模板可清除）";
        return "模板：" + t;
    }
    private void toggleWeb() {
        if (net.lyu323.unified.BuiltinWeb.isRunning()) { stopWeb(); }
        else { int p = readWebPort(); if (p > 0) startWeb(p, true); }
        renderTools();
    }
    private int readWebPort() {
        int p = webPort;
        try { p = Integer.parseInt(webPortV.getText().toString().trim()); } catch (Throwable ignored) {}
        if (webTitleV != null) webTitle = webTitleV.getText().toString().trim();
        if (p < 1 || p > 65535) { toast("端口需在 1-65535 之间"); return -1; }
        sp.edit().putInt("webPort", p).putString("webTitle", webTitle).commit();
        webPort = p;
        return p;
    }
    /** 不再在 Activity 里开 ServerSocket：交给已声明的前台服务，退后台也不掉。 */
    private void startWeb(int port, boolean logIt) {
        if (port < 1) return;
        sp.edit().putInt("webPort", port).putString("webTitle", webTitle).commit();
        // 前台服务与探活读的是 chmlfrp 这份 sp，必须同步，避免探活还打旧端口 8080
        try { getSharedPreferences("chmlfrp", MODE_PRIVATE).edit()
                .putInt("webPort", port).commit(); } catch (Throwable ignored) {}
        webPort = port;
        try {
            Intent sv = new Intent(this, net.lyu323.unified.chm.FrpService.class)
                .setAction(net.lyu323.unified.chm.FrpService.ACTION_WEB_START)
                .putExtra("webPort", port)
                .putExtra("webTitle", webTitle)
                .putExtra("webBound", bindSummary());
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(sv); else startService(sv);
            if (logIt) logEx("网站", "I", "请求启动内置网站（前台服务常驻）· 端口 " + port
                    + " · 标题 " + webTitle + " · 内容 " + webSourceText()
                    + " · 绑定 " + bindSummary());
        } catch (Throwable t) {
            toast("启动失败：" + t.getMessage());
            logEx("网站", "E", "启动失败 · 端口 " + port + " · " + t.getMessage());
        }
        h.postDelayed(new Runnable() { @Override public void run() {
            renderTools();
            if (!net.lyu323.unified.BuiltinWeb.isRunning()
                    || !net.lyu323.unified.BuiltinWeb.portRunning(port)) {
                String why = net.lyu323.unified.BuiltinWeb.lastStartError();
                if (why.length() == 0) why = "前台服务未能在端口 " + port + " 绑定监听（可能被系统限制后台启动）";
                logEx("网站", "E", "内置网站启动失败 · 端口 " + port + " · " + why);
                resultDialog("error", "内置网站启动失败",
                        "端口 " + port + " 未能启动本机服务",
                        why,
                        "确认端口未被其它应用占用、App 的前台服务与电池白名单已允许；也可把自定义端口改成 8081 / 8090 再点启动。隧道的本地地址要和这个端口一致。",
                        "", new Runnable() {
                    @Override public void run() { startWeb(port, true); }
                }, "重试启动");
            }
        } }, 900);
    }
    private void stopWeb() {
        int hits = net.lyu323.unified.BuiltinWeb.hits();
        try { startService(new Intent(this, net.lyu323.unified.chm.FrpService.class).setAction(net.lyu323.unified.chm.FrpService.ACTION_WEB_STOP)); }
        catch (Throwable t) { toast("停止失败：" + t.getMessage()); }
        logEx("网站", "I", "请求停止内置网站 · 端口 " + webPort + " · 累计访问 " + hits + " 次");
        h.postDelayed(new Runnable() { @Override public void run() { renderTools(); } }, 400);
    }
    /** 让前台服务重建通知（标题/访问数），不动 ServerSocket。 */
    private void reloadWebNotify() {
        try { startService(new Intent(this, net.lyu323.unified.chm.FrpService.class).setAction(net.lyu323.unified.chm.FrpService.ACTION_WEB_RELOAD)); }
        catch (Throwable ignored) {}
    }

    // ---------------------------------------------------------------- 内容编辑 / 上传 / 恢复
    private void editWebHtml() {
        final EditText et = new EditText(this);
        et.setText(net.lyu323.unified.BuiltinWeb.loadHtml(this));
        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        et.setTypeface(android.graphics.Typeface.MONOSPACE);
        et.setTextSize(12); et.setTextColor(TEXT);
        et.setPadding(dp(10), dp(10), dp(10), dp(10));
        et.setGravity(Gravity.TOP);
        et.setBackground(editBg());
        final AlertDialog[] holder = new AlertDialog[1];
        View save = btn("保存", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String html = et.getText().toString();
                if (net.lyu323.unified.BuiltinWeb.saveHtml(UnifiedActivity.this, html)) {
                    logEx("网站", "I", "编辑并保存网站内容 · " + html.length() + " 字符");
                    toast("已保存，刷新页面即可生效");
                } else toast("内容为空，未保存");
                try { if (holder[0] != null) holder[0].dismiss(); } catch (Throwable ignored) {}
                renderTools();
            }
        });
        View cancel = btn("取消", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (holder[0] != null) holder[0].dismiss(); } catch (Throwable ignored) {}
            }
        });
        holder[0] = cardDialog("编辑网站内容",
                "直接改 HTML · 可用 {{TITLE}} {{PORT}} {{HITS}} {{LAN}} {{BOUND}} 占位符",
                et, new View[]{save, cancel});
    }
    private void pickWebHtml() {
        try {
            Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            it.addCategory(Intent.CATEGORY_OPENABLE);
            it.setType("*/*");
            it.putExtra(Intent.EXTRA_MIME_TYPES,
                    new String[]{"text/html", "text/plain", "application/octet-stream"});
            startActivityForResult(it, REQ_WEB_HTML);
        } catch (Throwable t) {
            try {
                Intent it2 = new Intent(Intent.ACTION_GET_CONTENT);
                it2.addCategory(Intent.CATEGORY_OPENABLE); it2.setType("*/*");
                startActivityForResult(it2, REQ_WEB_HTML);
            } catch (Throwable e) { toast("无法打开文件管理器：" + e.getMessage()); }
        }
    }
    private void importWebHtml(Uri uri) {
        try {
            java.io.InputStream is = getContentResolver().openInputStream(uri);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            String html = new String(bos.toByteArray(), "UTF-8");
            String nm = uri.getLastPathSegment() == null ? "上传文件" : uri.getLastPathSegment();
            if (net.lyu323.unified.BuiltinWeb.saveHtml(this, html)) {
                logEx("网站", "I", "上传网站内容 · 文件 " + nm + " · " + html.length() + " 字符");
                toast("已导入 " + nm);
            } else toast("文件内容为空或不兼容");
        } catch (Throwable t) {
            toast("导入失败：" + t.getMessage());
            logEx("网站", "E", "导入网站内容失败 · " + t.getMessage());
        }
        renderTools();
    }
    private void resetWebHtml() {
        net.lyu323.unified.BuiltinWeb.resetHtml(this);
        logEx("网站", "I", "网站内容已恢复内置默认页 · 端口 " + webPort);
        toast("已恢复默认页");
        renderTools();
    }
    private void viewWebHtml() {
        String html = net.lyu323.unified.BuiltinWeb.loadHtml(this);
        if (html.length() > 2600) html = html.substring(0, 2600) + "\n…（仅显示前 2600 字符）";
        TextView tv = new TextView(this);
        tv.setText(html); tv.setTextSize(11); tv.setTextColor(TEXT);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setPadding(dp(10), dp(10), dp(10), dp(10));
        final AlertDialog[] holder = new AlertDialog[1];
        View cp = btn("复制全部", true, new View.OnClickListener() {
            @Override public void onClick(View v) { copy(net.lyu323.unified.BuiltinWeb.loadHtml(UnifiedActivity.this)); toast("已复制"); }
        });
        View cl = btn("关闭", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (holder[0] != null) holder[0].dismiss(); } catch (Throwable ignored) {}
            }
        });
        holder[0] = cardDialog("当前网站源码",
                net.lyu323.unified.BuiltinWeb.hasCustom(this) ? "自定义 HTML · 来自本机文件" : "内置默认页",
                tv, new View[]{cp, cl});
    }

    // ---------------------------------------------------------------- 绑定隧道（测试）
    private String bindSummary() {
        if (webBound == null) return "未绑定";
        return webBound.optString("name", "?") + " · " + webBound.optString("node", "?")
             + " · " + webBound.optString("type", "?")
             + " · 本地 " + webBound.optString("local", "?")
             + " · 公网 " + webBound.optString("domain", "—");
    }

    /** 图1 那种系统方角列表换成：圆角粉白浮层 + 每项一张信息卡，可上下滑动。 */
    /** 图三：选择绑定隧道 —— 统一圆角卡片弹窗。 */
    private void pickBindTunnel(View anchor) {
        final java.util.List<Card> list = new java.util.ArrayList<Card>();
        for (int i = 0; i < cards.size(); i++)
            if (cards.get(i).name.length() > 0) list.add(cards.get(i));
        if (list.isEmpty()) { toast("暂无隧道，请先刷新"); return; }

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(2), dp(2), dp(2), dp(2));

        for (int i = 0; i < list.size(); i++) {
            final Card c = list.get(i);
            LinearLayout it = new LinearLayout(this);
            it.setOrientation(LinearLayout.VERTICAL);
            it.setPadding(dp(13), dp(11), dp(13), dp(11));
            boolean bound = webBound != null && webBound.optString("name", "").equals(c.name)
                    && webBound.optString("src", "").equals(c.src);
            GradientDrawable ig = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{bound ? PINK : CARD, bound ? PINK : TINT});
            ig.setCornerRadius(dp(14));
            ig.setStroke(bound ? 2 : 1, bound ? ACCENT : LINE);
            it.setBackground(ig);

            LinearLayout r1 = row(null); r1.setGravity(Gravity.CENTER_VERTICAL);
            TextView nm = title(c.title() + (bound ? "  ✓ 已绑定" : ""), 13, true);
            nm.setTextColor(bound ? ACCENT : TEXT);
            nm.setSingleLine(true); nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            r1.addView(nm, new LinearLayout.LayoutParams(0, WRAP, 1));
            r1.addView(chip(c.src), new LinearLayout.LayoutParams(WRAP, WRAP));
            it.addView(r1, new LinearLayout.LayoutParams(MATCH, WRAP));

            String local = c.extra.split("  ·")[0].trim();
            it.addView(kv("节点", (c.node.length() > 0 ? c.node : "本机")
                    + "  ·  " + (c.type.length() > 0 ? c.type.toUpperCase() : "—")
                    + "  ·  " + (c.official.length() > 0 ? c.official : "状态未知")), lp(0, 5));
            it.addView(kv("本地", local.length() > 0 ? local : "—"), lp(0, 2));
            View ad = kv("公网", c.domain.length() > 0 ? c.domain : "—");
            it.addView(ad, lp(0, 2));
            try {
                TextView av = (TextView) ((LinearLayout) ad).getChildAt(1);
                if (c.domain.length() > 0) av.setTextColor(ACCENT);
            } catch (Throwable ignored) {}

            it.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (bindPopup != null) bindPopup.dismiss(); } catch (Throwable ignored) {}
                    bindPopup = null;
                    bindTunnel(c);
                }
            });
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(MATCH, WRAP);
            ip.topMargin = dp(8);
            inner.addView(it, ip);
        }
        inner.addView(sub("点任意一项即绑定；绑定后内置网站端口会自动对齐该隧道的本地端口。", 10), lp(0, 10));

        View cancel = btn("取消", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (bindPopup != null) bindPopup.dismiss(); } catch (Throwable ignored) {}
                bindPopup = null;
            }
        });
        try { if (bindPopup != null && bindPopup.isShowing()) bindPopup.dismiss(); } catch (Throwable ignored) {}
        bindPopup = cardDialog("选择要绑定的隧道",
                "共 " + list.size() + " 条  ·  自动获取官方的本地地址 / 端口 / 连接域名",
                inner, new View[]{cancel});
    }


    private void bindTunnel(Card c) {
        String local = c.extra.length() > 0 ? c.extra : "";
        String port = "";
        if (c.raw != null) {
            String nport = c.raw.optString("nport", "");
            String lip = c.raw.optString("localip", "");
            if (nport.length() > 0) {
                port = nport;
                local = (lip.length() > 0 ? lip : "127.0.0.1") + ":" + nport;
            }
        }
        if (port.length() == 0) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(":(\\d+)").matcher(local);
            if (m.find()) port = m.group(1);
        }
        if (local.length() == 0) local = "127.0.0.1:" + (port.length() > 0 ? port : "?");
        int newPort = webPort;
        boolean adapted = false;
        if (port.length() > 0) {
            try {
                int p = Integer.parseInt(port.trim());
                if (p >= 1 && p <= 65535) { newPort = p; adapted = (p != webPort); }
            } catch (Throwable ignored) {}
        }
        try {
            org.json.JSONObject q = new org.json.JSONObject();
            q.put("src", c.src); q.put("id", c.id); q.put("name", c.name);
            q.put("node", c.node); q.put("type", c.type);
            q.put("local", local); q.put("domain", c.domain);
            q.put("port", newPort);
            webBound = q;
            sp.edit().putString("webBound", q.toString()).commit();
        } catch (Throwable ignored) {}
        if (adapted) {
            int old = webPort;
            webPort = newPort;
            sp.edit().putInt("webPort", newPort).commit();
            if (net.lyu323.unified.BuiltinWeb.isRunning()) startWeb(newPort, false);
            logEx("绑定", "I", "已绑定 " + c.title() + " · 自动把内置网站端口从 " + old
                    + " 改为 " + newPort + " · 本地 " + local
                    + " · 公网 " + (c.domain.length() > 0 ? c.domain : "—")
                    + (net.lyu323.unified.BuiltinWeb.isRunning() ? " · 网站已在新端口重启" : ""));
            toast("已绑定，端口自动改为 " + newPort);
        } else {
            logEx("绑定", "I", "已绑定 " + c.title() + " · 本地 " + local
                    + " · 公网 " + (c.domain.length() > 0 ? c.domain : "—") + " · 端口保持 " + webPort);
            toast("已绑定 " + c.name);
        }
        if (webTitleV != null && webTitleV.getText().toString().trim().length() > 0) {
            webTitle = webTitleV.getText().toString().trim();
        } else if (c.name.length() > 0) {
            webTitle = c.name + " · 内置网站";
            sp.edit().putString("webTitle", webTitle).commit();
        }
        reloadWebNotify();
        renderTools();
    }
    private void unbindTunnel() {
        String old = bindSummary();
        webBound = null;
        sp.edit().remove("webBound").commit();
        logEx("绑定", "I", "已解绑 · 原绑定 " + old + " · 端口保持 " + webPort);
        toast("已解绑");
        renderTools();
    }
    private void startBoundTunnel() {
        if (webBound == null) { toast("请先绑定隧道"); return; }
        String name = webBound.optString("name", ""), src = webBound.optString("src", "");
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            if (c.name.equals(name) && c.src.equals(src)) {
                if (c.running) { toast("该隧道已在本机运行中"); return; }
                startFor(c.src, c);
                logEx("绑定", "I", "启动绑定隧道 " + c.title() + " · 内置网站端口 " + webPort
                        + " · 本地 " + webBound.optString("local", ""));
                return;
            }
        }
        toast("未在列表中找到该隧道，请先刷新");
    }
    /** 图四：绑定隧道地址 —— 同一套圆角卡片。 */
    private void showBindAddr() {
        if (webBound == null) { toast("请先绑定隧道"); return; }
        final String d = webBound.optString("domain", "");
        String local = webBound.optString("local", "");
        String link = d.length() > 0 ? (d.contains(".") ? "http://" + d : d) : "（官方未返回连接地址）";

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(kv("隧道", webBound.optString("name", "?") + "  ["
                + webBound.optString("src", "?") + "]"), lp(0, 2));
        body.addView(kv("节点", webBound.optString("node", "?")), lp(0, 2));
        body.addView(kv("本机", local), lp(0, 2));
        body.addView(kv("公网", link), lp(0, 2));
        body.addView(kv("内置网站", "http://127.0.0.1:" + webPort), lp(0, 2));
        View hr = new View(this); hr.setBackgroundColor(LINE);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(MATCH, 1);
        hp.topMargin = dp(9); hp.bottomMargin = dp(6);
        body.addView(hr, hp);
        body.addView(sub("来源：官方 /tunnel 的 dorp / nport / localip", 10), lp(0, 2));

        View cp = btn("复制公网", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy(d); toast("已复制公网地址");
                logEx("绑定", "I", "复制绑定公网地址 · " + d);
            }
        });
        View op = btn("打开公网", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (d.length() > 0) openUrl(d.contains(".") ? "http://" + d : d);
                else toast("官方未返回连接地址");
            }
        });
        final AlertDialog[] holder = new AlertDialog[1];
        View cl = btn("关闭", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (holder[0] != null) holder[0].dismiss(); } catch (Throwable ignored) {}
            }
        });
        holder[0] = cardDialog("绑定隧道地址",
                "本机地址 → 公网地址  ·  端口已自动对齐",
                body, new View[]{cp, op, cl});
    }

    private void fillLogPage(LinearLayout box) {
        box.addView(title("\u8fd0\u884c\u65e5\u5fd7", 22, true), lp(0, 0));
        box.addView(hair(12));
        eventListV = new LinearLayout(this);
        eventListV.setOrientation(LinearLayout.VERTICAL);
        box.addView(eventListV, lp(0, 12));
        renderLog();
    }

    /** v6.6.0：内核日志清单按引擎注册表生成，新增引擎的日志自动进日志页。 */
    private String[] logFiles() {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        out.add("runtime.log"); out.add("runtime_chm.log"); out.add("runtime_mef.log");
        out.add(net.lyu323.unified.sakura.SakuraKernel.LOG_FILE);
        for (String eng : net.lyu323.unified.engine.EngineRegistry.extraIds())
            out.add(net.lyu323.unified.engine.GenericKernel.logFileName(eng));
        return out.toArray(new String[0]);
    }

    private String readLogText() {
        StringBuilder b = new StringBuilder();
        String[] files = logFiles();
        for (int k = 0; k < files.length; k++) {
            java.io.File f = new java.io.File(getFilesDir(), files[k]);
            if (!f.exists()) continue;
            try {
                java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
                String l;
                while ((l = r.readLine()) != null) if (l.trim().length() > 0) b.append(l).append('\n');
                r.close();
            } catch (Throwable ignored) {}
        }
        return b.toString();
    }
    private java.util.List<String> logLines() {
        java.util.ArrayList<String> raw = new java.util.ArrayList<String>();
        String[] files = logFiles();
        for (int k = 0; k < files.length; k++) {
            java.io.File f = new java.io.File(getFilesDir(), files[k]);
            if (!f.exists()) continue;
            try {
                java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
                String l;
                while ((l = r.readLine()) != null) if (l.trim().length() > 0) raw.add(l);
                r.close();
            } catch (Throwable ignored) {}
        }
        final String today = new java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.getDefault())
                .format(new java.util.Date());
        java.util.Collections.sort(raw, new java.util.Comparator<String>() {
            @Override public int compare(String x, String y) { return key(x).compareTo(key(y)); }
            private String key(String s) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                    "^(\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}\\s+\\d{1,2}:\\d{2}(?::\\d{2})?)").matcher(s);
                if (m.find()) return m.group(1);
                java.util.regex.Matcher m2 = java.util.regex.Pattern.compile(
                    "^(\\d{1,2}:\\d{2}(?::\\d{2})?)").matcher(s);
                if (m2.find()) return today + " " + m2.group(1);
                return today + " 00:00:00";
            }
        });
        // v6.6.3 全量：不截断历史。仅设一个极大上限防止极端文件撑爆内存。
        if (!sp.getBoolean("logDetail", true)) {
            java.util.ArrayList<String> only = new java.util.ArrayList<String>();
            for (int i = 0; i < raw.size(); i++) {
                String lv = levelOf(raw.get(i));
                if ("ERROR".equals(lv) || "WARN".equals(lv)) only.add(raw.get(i));
            }
            return only;
        }
        int cap = 20000;
        int from = Math.max(0, raw.size() - cap);
        return new java.util.ArrayList<String>(raw.subList(from, raw.size()));
    }
    private String levelOf(String s) {
        String l = s.toLowerCase();
        if (l.contains("error") || l.contains("fatal") || l.contains("\u5931\u8d25") || l.contains("\u9519\u8bef") || l.contains("\u5f02\u5e38")) return "ERROR";
        if (l.contains("warn") || l.contains("\u8b66\u544a") || l.contains("\u91cd\u8fde")) return "WARN";
        return "INFO";
    }

    /** 把一行原始日志拆成 时间 / 级别 / 来源 / 正文，白卡只显示正文，不再重复时间戳。 */
    private static final class LogLine {
        String time = "", level = "INFO", tag = "\u672c\u673a\u5b88\u62a4\u8fdb\u7a0b", msg = "";
        String[] parts = null;   // 结构化日志：摘要 / 原因 / 建议
    }
    private static boolean isKnownTag(String t) {
        String l = t.toLowerCase();
        // v6.5.4：logEx 的业务标签是中文短词，之前一律被判「本机守护进程」，日志页看不到来源
        String[] tags = {"樱花", "隧道", "节点", "配置", "内核", "网站", "绑定", "系统", "网络",
                "启动器", "登录", "主题", "置顶", "流量趋势", "功能", "社区", "面板", "权限",
                "设置", "校准", "隐私", "核心", "状态", "保活", "站点", "樱花内核", "MEF同步",
                "MEF登录", "MEF配置", "MEF编辑", "MEF签到", "MEF", "QQ", "日志"};
        for (String k : tags) if (t.contains(k)) return true;
        if (t.length() >= 2 && t.length() <= 8 && t.matches("[\u4e00-\u9fa5A-Za-z]+")) return true;
        return l.contains("service") || l.contains("daemon") || l.contains("frpc")
                || t.contains("\u5b88\u62a4") || t.equals("APP")
                || l.contains("chm") || l.contains("oauth")
                || t.contains("\u96a7\u9053") || t.contains("\u8282\u70b9")
                || t.contains("\u914d\u7f6e") || t.contains("\u5185\u6838")
                || t.contains("\u7f51\u7ad9") || t.contains("\u7ed1\u5b9a")
                || t.contains("\u7cfb\u7edf") || t.contains("\u7f51\u7edc")
                || t.contains("\u542f\u52a8\u5668");
    }
    private LogLine parseLine(String s) {
        LogLine l = new LogLine();
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "^(\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}\\s+\\d{1,2}:\\d{2}(?::\\d{2})?)\\s+([IWEDV])\\s+(?:(\\S{1,18})\\s+)?(.*)$"
            ).matcher(s);
            if (m.find()) {
                String full = m.group(1);
                java.util.regex.Matcher tm = java.util.regex.Pattern
                        .compile("(\\d{1,2}:\\d{2}(?::\\d{2})?)").matcher(full);
                l.time = tm.find() ? tm.group(1) : full;
                String lv = m.group(2);
                if ("E".equals(lv) || "W".equals(lv) || "D".equals(lv) || "V".equals(lv))
                    l.level = "E".equals(lv) ? "ERROR" : ("W".equals(lv) ? "WARN" : "DEBUG");
                String g3 = m.group(3);
                if (g3 != null && g3.length() > 0 && isKnownTag(g3)) {
                    l.tag = g3; l.msg = m.group(4).trim();
                } else {
                    l.msg = ((g3 != null ? g3 + " " : "") + m.group(4)).trim();
                }
            } else {
                java.util.regex.Matcher m2 = java.util.regex.Pattern.compile(
                        "^(\\d{1,2}:\\d{2}(?::\\d{2})?)\\s+(.*)$").matcher(s);
                if (m2.find()) { l.time = m2.group(1); l.msg = m2.group(2).trim(); }
                else { l.msg = s.trim(); l.time = timeOf(s); }
            }
        } catch (Throwable ignored) { l.msg = s.trim(); l.time = timeOf(s); }
        if (l.msg.length() == 0) l.msg = s.trim();
        if ("INFO".equals(l.level)) l.level = levelOf(s);
        if (l.msg.indexOf('\u001f') >= 0) {
            l.parts = l.msg.split("\u001f");
            l.msg = l.parts[0].trim();
        }
        return l;
    }

    /** 展示 APK 内全部内核的探测结果与当前自动选中的内核。 */
    private void kernelPoolDialog() {
        toast("正在探测内置内核…");
        new Thread(new Runnable() {
            @Override public void run() {
                final String diag = net.lyu323.unified.mef.MefKernel.poolDiag(UnifiedActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        LinearLayout body = new LinearLayout(UnifiedActivity.this);
                        body.setOrientation(LinearLayout.VERTICAL);
                        TextView tv = sub(diag, 11);
                        tv.setSingleLine(false); tv.setLineSpacing(4f, 1.15f); tv.setTextColor(TEXT);
                        body.addView(tv, lp(0, 2));
                        body.addView(hair(8));
                        body.addView(sub("ME Frp 需要 TOML 格式配置，会优先选「fatedier 官方 + TOML」；"
                                + "ChmlFrp 侧需要官方魔改握手，会优先选可执行的魔改内核。"
                                + "同一份二进制在 CHM / MEF 两套条目里会被 CRC 去重，只提取一次。", 10), lp(0, 8));
                        final AlertDialog[] hd = new AlertDialog[1];
                        View ok = btn("知道了", true, null);
                        ok.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                try { hd[0].dismiss(); } catch (Throwable ignored) {}
                            }
                        });
                        hd[0] = cardDialog("内核池 · 自动适配",
                                "全部内核真实探测 · 不写死某个 ABI", body, new View[]{ok});
                        logEx("内核", "I", "内核池诊断 · " + diag.replace("\n", "  |  "));
                    }
                });
            }
        }, "kernel-pool").start();
    }

    private void flushLogPulse() {
        try { net.lyu323.unified.sakura.SakuraKernel.trimDisk(this); } catch (Throwable ignored) {}
        try {
            String ts = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale.getDefault())
                    .format(new java.util.Date());
            String out = net.lyu323.unified.LogPulse.drain(ts, System.currentTimeMillis());
            if (out.length() == 0) return;
            java.io.FileOutputStream os = new java.io.FileOutputStream(
                    new java.io.File(getFilesDir(), "runtime.log"), true);
            os.write(out.getBytes("UTF-8")); os.close();
        } catch (Throwable ignored) {}
    }

    private void renderLog() { flushLogPulse();
        if (eventListV == null) return;
        final int epoch = ++logEpoch;
        finishRefresh();
        eventListV.removeAllViews();
        final java.util.List<String> lines = logLines();
        final boolean detail = sp.getBoolean("logDetail", true);
        // v6.6.3 顶部模式切换：默认全量（所有引擎与隧道级日志逐条显示），可切「只看异常」
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(SOFT); bg.setCornerRadius(dp(12)); bg.setStroke(1, LINE);
        bar.setBackground(bg);
        TextView info = sub((detail ? "全部 · 共 " + lines.size() + " 条 · 不截断 · 全部引擎"
                : "只看异常 · " + lines.size() + " 条") + "  ·  内核原文已并入", 10);
        info.setTextColor(MUTED);
        bar.addView(info, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView sw = sub(detail ? "只看异常" : "看全部", 11);
        sw.setTextColor(ACCENT); sw.setTypeface(Typeface.DEFAULT_BOLD);
        sw.setPadding(dp(10), dp(4), dp(2), dp(4));
        bar.addView(sw, new LinearLayout.LayoutParams(WRAP, WRAP));
        sw.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putBoolean("logDetail", !sp.getBoolean("logDetail", true)).commit();
                renderLog();
            }
        });
        eventListV.addView(bar, lp(0, 4));
        if (lines.isEmpty()) {
            eventListV.addView(sub("暂无运行日志，启动一次隧道后会在这里记录", 11), lp(0, 4));
            finishRefresh();
            return;
        }
        // v6.6.3：不截断，全部条目按帧 40 张追加，保留 5.9 的分批注水性能
        final int[] idx = {lines.size() - 1};
        final int last = 0;
        final Runnable[] batch = new Runnable[1];
        batch[0] = new Runnable() {
            @Override public void run() {
                if (epoch != logEpoch || eventListV == null) return;
                int end = Math.max(last, idx[0] - 39);
                for (; idx[0] >= end; idx[0]--) addLogCard(parseLine(lines.get(idx[0])));
                if (idx[0] >= last) h.postDelayed(batch[0], 16);
                else finishRefresh();
            }
        };
        batch[0].run();
    }

    /** 单张日志卡：时间 / 级别 / 来源 / 正文 / 结构化原因建议。 */
    private void addLogCard(LogLine l) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(11), dp(8), dp(11), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(12)); g.setStroke(1, LINE);
        c.setBackground(g);
        LinearLayout head = row(null);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = title(l.tag, 11, true);
        tv.setSingleLine(true);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        head.addView(tv, new LinearLayout.LayoutParams(0, WRAP, 1));
        head.addView(sub(l.time, 9), new LinearLayout.LayoutParams(WRAP, WRAP));
        TextView chipV = chip(l.level);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(WRAP, WRAP);
        cp.leftMargin = dp(7); head.addView(chipV, cp);
        c.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView body = title(l.msg, 11, false);
        // v6.6.3 全量：正文原因、原始错误行、内核原文一律完整显示
        body.setLineSpacing(dp(2), 1f);
        body.setTextColor(TEXT);
        c.addView(body, lp(0, 5));
        if (l.parts != null) {
            for (int q = 1; q < l.parts.length; q++) {
                String seg = l.parts[q].trim();
                if (seg.length() == 0) continue;
                boolean reason = seg.startsWith("原因") || seg.startsWith("校验");
                TextView ex = sub(seg, 10);
                ex.setTextColor(reason ? 0xFFB05A6E : 0xFF6B7E93);
                ex.setLineSpacing(dp(2), 1f);
                GradientDrawable eg = new GradientDrawable();
                eg.setColor(reason ? PINK : SOFT);
                eg.setCornerRadius(dp(7));
                ex.setBackground(eg);
                ex.setPadding(dp(7), dp(5), dp(7), dp(5));
                c.addView(ex, lp(0, 4));
            }
        }
        eventListV.addView(c, lp(0, 6));
    }

    private String timeOf(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2}:\\d{2}(?::\\d{2})?)").matcher(s);
        if (m.find()) return m.group(1);
        return new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date());
    }

    private void clearLog() {
        String[] fs = logFiles();
        for (int i = 0; i < fs.length; i++)
            try { new java.io.File(getFilesDir(), fs[i]).delete(); } catch (Throwable ignored) {}
        logEx("系统", "I", "日志已清空（含内核日志）"); renderLog();
    }
    private void exportLog() {
        try {
            java.io.File f = new java.io.File(getFilesDir(), "log-export.txt");
            java.io.FileOutputStream os = new java.io.FileOutputStream(f);
            os.write(readLogText().getBytes("UTF-8")); os.close();
            toast("\u5df2\u5bfc\u51fa\u5230\u672c\u673a\u79c1\u6709\u76ee\u5f55 log-export.txt");
        } catch (Throwable t) { toast("\u5bfc\u51fa\u5931\u8d25\uff1a" + t.getMessage()); }
    }

    // ================================================================ ⑤ 设置页
    private void fillSetPage(LinearLayout box) {
        setBoxV = box;
        renderSettings();
    }

    /** 10 套配色，2 行 x 5 列可点色卡：色块 + 名称 + 选中标记，点一下立即换皮。 */
    private View themePicker() {
        LinearLayout c = card(null);
        c.addView(sub("点击色卡切换主题 · 立即生效，无需重启（共 "
                + net.lyu323.unified.Theme.NAMES.length + " 套）", 11), lp(0, 0));
        int cur = net.lyu323.unified.Theme.resolvedId(this);
        int cols = 4;
        for (int r = 0; r < (net.lyu323.unified.Theme.NAMES.length + cols - 1) / cols; r++) {
            LinearLayout line = row(null);
            line.setGravity(Gravity.CENTER_VERTICAL);
            for (int k = 0; k < cols; k++) {
                final int idx = r * cols + k;
                if (idx >= net.lyu323.unified.Theme.NAMES.length) {
                    line.addView(new View(this), new LinearLayout.LayoutParams(0, WRAP, 1));
                    continue;
                }
                net.lyu323.unified.Theme.Palette p = net.lyu323.unified.Theme.at(idx);
                LinearLayout it = new LinearLayout(this);
                it.setOrientation(LinearLayout.VERTICAL);
                it.setGravity(Gravity.CENTER);
                it.setPadding(dp(2), dp(8), dp(2), dp(7));
                GradientDrawable ig = new GradientDrawable();
                ig.setColor(idx == cur ? PINK : 0x00000000);
                ig.setCornerRadius(dp(14));
                ig.setStroke(idx == cur ? 2 : 0, ACCENT);
                it.setBackground(ig);
                View dot = new View(this);
                GradientDrawable dg2 = new GradientDrawable();
                dg2.setShape(GradientDrawable.OVAL);
                dg2.setColor(p.accent); dg2.setStroke(2, p.card);
                dot.setBackground(dg2);
                it.addView(dot, new LinearLayout.LayoutParams(dp(27), dp(27)));
                TextView nm = sub(net.lyu323.unified.Theme.NAMES[idx], 10);
                nm.setGravity(Gravity.CENTER);
                nm.setTextColor(idx == cur ? ACCENT_DEEP : MUTED);
                it.addView(nm, lp(0, 5));
                TextView ck = sub(idx == cur ? "\u2713 \u5df2\u9009" : "\u9009\u62e9", 9);
                ck.setGravity(Gravity.CENTER);
                ck.setTextColor(idx == cur ? ACCENT : MUTED);
                it.addView(ck, lp(0, 2));
                it.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { switchTheme(idx); }
                });
                line.addView(it, new LinearLayout.LayoutParams(0, WRAP, 1));
            }
            c.addView(line, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        return c;
    }

    /** 导航栏材质 + 不透明度。玻璃材质下不透明度由材质接管，档位锁定不可选。 */
    private View navMaterialCard() {
        LinearLayout c = card(null);
        c.addView(sub("底栏材质 · 纯色 / 毛玻璃 / 液态玻璃", 11), lp(0, 0));
        LinearLayout r = row(null);
        int mat = net.lyu323.unified.Theme.navMaterial(this);
        for (int i = 0; i < net.lyu323.unified.Theme.MATERIAL_NAMES.length; i++) {
            final int m = i;
            r.addView(btn(net.lyu323.unified.Theme.MATERIAL_NAMES[i], m == mat,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        net.lyu323.unified.Theme.setNavMaterial(UnifiedActivity.this, m);
                        applyAppearance();
                        logEx("主题", "I", "导航栏材质 = "
                                + net.lyu323.unified.Theme.MATERIAL_NAMES[m]);
                        toast("已切换 · " + net.lyu323.unified.Theme.MATERIAL_NAMES[m]);
                    }
                }), lpw());
        }
        c.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
        if (mat == 0) {
            c.addView(sub("不透明度 " + net.lyu323.unified.Theme.navAlpha(this)
                    + "% · 文字始终保持高对比", 11), lp(0, 12));
            LinearLayout r2 = row(null);
            int na = net.lyu323.unified.Theme.navAlpha(this);
            for (int i = 0; i < net.lyu323.unified.Theme.ALPHA_STEPS.length; i++) {
                final int step = net.lyu323.unified.Theme.ALPHA_STEPS[i];
                r2.addView(btn(step + "%", step == na, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        net.lyu323.unified.Theme.setNavAlpha(UnifiedActivity.this, step);
                        applyAppearance();
                        logEx("主题", "I", "导航栏不透明度 = " + step + "%");
                        toast("导航栏不透明度 " + step + "%");
                    }
                }), lpw());
            }
            c.addView(r2, new LinearLayout.LayoutParams(MATCH, WRAP));
        } else {
            c.addView(sub("玻璃材质固定 " + net.lyu323.unified.Theme.GLASS_FIXED_ALPHA
                    + "% 不透明度 · 不透明度档位已锁定（切回「纯色」可调）", 11), lp(0, 12));
            LinearLayout r2 = row(null);
            for (int i = 0; i < net.lyu323.unified.Theme.ALPHA_STEPS.length; i++) {
                TextView lock = new TextView(this);
                lock.setText(net.lyu323.unified.Theme.ALPHA_STEPS[i] + "%");
                lock.setTextSize(12); lock.setTextColor(MUTED);
                lock.setGravity(Gravity.CENTER);
                lock.setPadding(dp(5), dp(9), dp(5), dp(9));
                GradientDrawable lg = new GradientDrawable();
                lg.setColor(SOFT); lg.setCornerRadius(dp(12));
                lock.setBackground(lg);
                r2.addView(lock, lpw());
            }
            c.addView(r2, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        TextView tip = sub("35% 通透玻璃 + 胶囊圆角 + 顶部细高光；液态玻璃在边缘多一层淡紫 / 淡蓝彩晕。"
                + "玻璃模式不透明度锁定，底下内容可透出。", 10);
        tip.setSingleLine(false); c.addView(tip, lp(0, 8));
        return c;
    }

    /** v5.8.0 创意功能：圆角风格 / 玻璃彩边 / 引擎分色 / 随机主题 / 导出配置。 */
    private View creativeCard() {
        LinearLayout c = card(null);
        c.addView(sub("圆角风格 · 卡片与底栏一起变", 11), lp(0, 0));
        LinearLayout r0 = row(null);
        int co = net.lyu323.unified.Theme.corner(this);
        for (int i = 0; i < net.lyu323.unified.Theme.CORNER_NAMES.length; i++) {
            final int v = i;
            r0.addView(btn(net.lyu323.unified.Theme.CORNER_NAMES[i], v == co,
                new View.OnClickListener() {
                    @Override public void onClick(View v2) {
                        net.lyu323.unified.Theme.setCorner(UnifiedActivity.this, v);
                        applyAppearance();
                        logEx("主题", "I", "圆角风格 = "
                                + net.lyu323.unified.Theme.CORNER_NAMES[v]);
                        toast("已切换 · " + net.lyu323.unified.Theme.CORNER_NAMES[v]);
                    }
                }), lpw());
        }
        c.addView(r0, new LinearLayout.LayoutParams(MATCH, WRAP));
        c.addView(sub("液态玻璃彩边配色", 11), lp(0, 12));
        LinearLayout r1 = row(null);
        int rm = net.lyu323.unified.Theme.rim(this);
        for (int i = 0; i < net.lyu323.unified.Theme.RIM_NAMES.length; i++) {
            final int v = i;
            r1.addView(btn(net.lyu323.unified.Theme.RIM_NAMES[i], v == rm,
                new View.OnClickListener() {
                    @Override public void onClick(View v2) {
                        net.lyu323.unified.Theme.setRim(UnifiedActivity.this, v);
                        applyAppearance();
                        toast("彩边 · " + net.lyu323.unified.Theme.RIM_NAMES[v]);
                    }
                }), lpw());
        }
        c.addView(r1, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout r2 = row(null);
        r2.addView(btn("\u2726 随机主题", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                int cur = net.lyu323.unified.Theme.resolvedId(UnifiedActivity.this);
                int n = net.lyu323.unified.Theme.count();
                int nx = cur;
                while (nx == cur && n > 1)
                    nx = new java.util.Random().nextInt(n);
                switchTheme(nx);
            }
        }), lpw());
        r2.addView(btn("导出外观配置", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy(net.lyu323.unified.Theme.configText(UnifiedActivity.this));
                toast("外观配置已复制到剪贴板");
                logEx("主题", "I", "导出外观配置");
            }
        }), lpw());
        c.addView(r2, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView tip = sub("引擎来源分色：CHM 与 MEF 用不同的高对比色标状态点与来源标签；"
                + "状态色会自动避开当前主题强调色，绿色 / 青色主题下也能一眼分清。", 10);
        tip.setSingleLine(false); c.addView(tip, lp(0, 8));
        return c;
    }

    /** 主题外观折叠头：收起时只占一行，展开才出色卡。 */
    private View themeFoldHead(boolean open) {
        TextView t = new TextView(this);
        t.setText((open ? "\u25be" : "\u25b8") + "  \u4e3b\u9898\u5916\u89c2  \u00b7  "
                + net.lyu323.unified.Theme.NAMES.length + " \u5957  \u00b7  \u5f53\u524d "
                + net.lyu323.unified.Theme.name(this));
        t.setTextSize(15); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ACCENT);
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(SOFT); g.setCornerRadius(dp(14)); g.setStroke(1, LINE);
        t.setBackground(g);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !sp.getBoolean("setThemeExpanded", false);
                sp.edit().putBoolean("setThemeExpanded", next).commit();
                renderSettings();
            }
        });
        return t;
    }

    /** 通知是否真能弹：渠道总开关 + Android 13 运行时权限都算。 */
    private boolean notifOk() {
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null && !nm.areNotificationsEnabled()) return false;
            }
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                            != PackageManager.PERMISSION_GRANTED) return false;
        } catch (Throwable ignored) {}
        return true;
    }

    /** 折叠头：收起时只占一行，展开才铺明细。 */
    private View foldHead(String text, final String key) {
        boolean open = sp.getBoolean(key, false);
        TextView t = new TextView(this);
        t.setText((open ? "\u25be" : "\u25b8") + "  " + text);
        t.setTextSize(13); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ACCENT);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setColor(SOFT); g.setCornerRadius(dp(12)); g.setStroke(1, LINE);
        t.setBackground(g);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putBoolean(key, !sp.getBoolean(key, false)).commit();
                renderSettings();
            }
        });
        return t;
    }

    /** 矩阵格子：内置用引擎色实心点，缺失用空心点，外层淡色胶囊跟随主题。 */
    private TextView matrixDot(boolean present, int color) {
        TextView t = new TextView(this);
        t.setText(present ? "\u25cf" : "\u25cb");
        t.setTextSize(13); t.setGravity(Gravity.CENTER);
        t.setTextColor(present ? color : MUTED);
        GradientDrawable g = new GradientDrawable();
        g.setColor(present ? net.lyu323.unified.Theme.alpha(color, 0x26) : SOFT);
        g.setCornerRadius(dp(10)); g.setStroke(1, LINE);
        t.setBackground(g);
        t.setPadding(dp(2), dp(5), dp(2), dp(5));
        return t;
    }

    /** v6.6.2：引擎 × ABI 内核矩阵，缺哪一格一眼可见；明细默认折叠。 */
    private View kernelMatrixCard() {
        final java.util.ArrayList<net.lyu323.unified.engine.KernelMatrix.Slot> slots =
                net.lyu323.unified.engine.KernelMatrix.scan(this);
        int ok = 0;
        for (int i = 0; i < slots.size(); i++) if (slots.get(i).present) ok++;
        LinearLayout c = card(null);
        c.addView(title("内核矩阵  ·  " + ok + "/" + slots.size(), 15, true), lp(0, 0));
        TextView sm = sub(net.lyu323.unified.engine.EngineRegistry.ids().length
                + " 家引擎 · " + net.lyu323.unified.engine.KernelMatrix.ABIS.length
                + " 种 ABI · 本版随包 " + ok + " 个内核", 10);
        sm.setSingleLine(false); c.addView(sm, lp(0, 4));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.addView(sub("引擎", 10), new LinearLayout.LayoutParams(0, WRAP, 1.35f));
        for (int a = 0; a < net.lyu323.unified.engine.KernelMatrix.ABI_LABELS.length; a++) {
            TextView t = sub(net.lyu323.unified.engine.KernelMatrix.ABI_LABELS[a], 10);
            t.setGravity(Gravity.CENTER);
            head.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1f));
        }
        c.addView(head, lp(0, 12));

        String[] ids = net.lyu323.unified.engine.EngineRegistry.ids();
        for (int e = 0; e < ids.length; e++) {
            final String eng = ids[e];
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            TextView nm = title(net.lyu323.unified.engine.EngineRegistry.shortName(eng), 12, false);
            r.addView(nm, new LinearLayout.LayoutParams(0, WRAP, 1.35f));
            StringBuilder st = new StringBuilder();
            for (int a = 0; a < net.lyu323.unified.engine.KernelMatrix.ABIS.length; a++) {
                String abi = net.lyu323.unified.engine.KernelMatrix.ABIS[a];
                boolean present = false; long size = 0;
                for (int i = 0; i < slots.size(); i++) {
                    net.lyu323.unified.engine.KernelMatrix.Slot x = slots.get(i);
                    if (x.eng.equals(eng) && x.abi.equals(abi)) { present = x.present; size = x.size; break; }
                }
                TextView d = matrixDot(present, net.lyu323.unified.engine.EngineRegistry.color(eng));
                LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, WRAP, 1f);
                pp.setMargins(dp(3), 0, dp(3), 0);
                r.addView(d, pp);
                if (st.length() > 0) st.append("  ");
                st.append(net.lyu323.unified.engine.KernelMatrix.abiLabel(abi))
                  .append(present ? " ✓ " + (size / 1048576L) + "MB" : " ○");
            }
            final String detail = net.lyu323.unified.engine.EngineRegistry.label(eng)
                    + " · " + net.lyu323.unified.engine.EngineRegistry.kernel(eng) + "\n" + st;
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { toast(detail); }
            });
            c.addView(r, lp(0, 7));
        }

        java.util.ArrayList<net.lyu323.unified.engine.KernelMatrix.Slot> miss =
                net.lyu323.unified.engine.KernelMatrix.missing(this);
        c.addView(foldHead("未内置 " + miss.size() + " 项", "setMissingExpanded"), lp(0, 14));
        if (sp.getBoolean("setMissingExpanded", false)) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < miss.size(); i++) {
                net.lyu323.unified.engine.KernelMatrix.Slot x = miss.get(i);
                if (b.length() > 0) b.append("\n\n");
                b.append(net.lyu323.unified.engine.EngineRegistry.shortName(x.eng))
                  .append(" · ").append(net.lyu323.unified.engine.KernelMatrix.abiLabel(x.abi))
                  .append("\n").append(x.reason);
            }
            TextView d = sub(b.length() > 0 ? b.toString() : "全部内核已内置", 10);
            d.setSingleLine(false); c.addView(d, lp(0, 8));
        }

        c.addView(foldHead("未收拢的启动器 / 服务  ·  "
                + net.lyu323.unified.engine.KernelMatrix.EXTERNAL.length + " 类",
                "setExternalExpanded"), lp(0, 12));
        if (sp.getBoolean("setExternalExpanded", false)) {
            StringBuilder b = new StringBuilder();
            net.lyu323.unified.engine.KernelMatrix.External[] ex =
                    net.lyu323.unified.engine.KernelMatrix.EXTERNAL;
            for (int i = 0; i < ex.length; i++) {
                if (b.length() > 0) b.append("\n\n");
                b.append(ex[i].name).append("  [").append(ex[i].kind).append("]\n").append(ex[i].reason);
            }
            TextView d = sub(b.toString(), 10);
            d.setSingleLine(false); c.addView(d, lp(0, 8));
        }

        net.lyu323.unified.engine.SelfHosted.Spec[] specs =
                net.lyu323.unified.engine.SelfHosted.all();
        c.addView(foldHead("第三方组件与许可  ·  " + specs.length + " 家",
                "setLicenseExpanded"), lp(0, 12));
        if (sp.getBoolean("setLicenseExpanded", false)) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < specs.length; i++) {
                if (b.length() > 0) b.append("\n\n");
                b.append(net.lyu323.unified.engine.SelfHosted.attribution(specs[i].id));
            }
            b.append("\n\n仅分发官方 Release 未修改的客户端二进制；服务端自备，"
                    + "不静态链接、不改协议、不用上游商标。许可全文与源码获取地址见仓库 THIRD_PARTY.md。");
            TextView d = sub(b.toString(), 10);
            d.setSingleLine(false); c.addView(d, lp(0, 8));
        }

        TextView t = sub(net.lyu323.unified.engine.OpenFrpApi.ATTRIBUTION, 9);
        t.setSingleLine(false);
        c.addView(t, lp(0, 10));
        return c;
    }

    /** 必要权限一张卡：状态 + 一键按序引导（一次只弹一个系统页，回来再点继续）。 */
    private View permissionCard() {
        LinearLayout c = card(null);
        c.addView(sub("必要权限", 11), lp(0, 0));
        c.addView(kv("通知", notifOk() ? "已开启" : "未开启"), lp(0, 6));
        c.addView(kv("电池优化", RomCompat.batteryOk(this) ? "已放行" : "未放行"), lp(0, 4));
        c.addView(kv("厂商自启动", sp.getBoolean("setVendorOpened", false)
                ? "已引导，请在系统页确认" : "需手动开启"), lp(0, 4));
        c.addView(btn("一键获取必要权限", true, new View.OnClickListener() {
            @Override public void onClick(View v) { requestEssentialPerms(); }
        }), lp(0, 10));
        return c;
    }

    private void requestEssentialPerms() {
        if (!notifOk()) {
            try {
                if (Build.VERSION.SDK_INT >= 24) {
                    NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                    if (nm != null && !nm.areNotificationsEnabled()) {
                        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                        toast("请在系统页打开本 App 通知");
                        logEx("权限", "I", "一键获取必要权限 · 打开通知设置");
                        return;
                    }
                }
                if (Build.VERSION.SDK_INT >= 33) {
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7701);
                    toast("请在弹窗里选「允许」");
                    logEx("权限", "I", "一键获取必要权限 · 申请 POST_NOTIFICATIONS");
                }
            } catch (Throwable t) { toast("无法打开通知设置：" + t.getMessage()); }
            return;
        }
        if (!RomCompat.batteryOk(this)) {
            RomCompat.requestBattery(this);
            toast("在系统弹窗里选「允许」");
            logEx("权限", "I", "一键获取必要权限 · 请求电池白名单");
            return;
        }
        if (!sp.getBoolean("setVendorOpened", false)) {
            boolean ok = RomCompat.openVendor(this);
            sp.edit().putBoolean("setVendorOpened", true).commit();
            toast(ok ? "请勾选本 App 自启动后返回" : "无法打开厂商设置，请手动到系统设置里放行");
            logEx("权限", "I", "一键获取必要权限 · 厂商自启动 " + (ok ? "已打开" : "失败"));
            renderSettings();
            return;
        }
        toast("必要权限已齐");
        logEx("权限", "I", "一键获取必要权限 · 全部完成");
        renderSettings();
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == 7701) {
            toast(res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED
                    ? "通知权限已获取" : "通知权限未授予");
            logEx("权限", "I", "POST_NOTIFICATIONS 结果 · "
                    + (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED ? "允许" : "拒绝"));
            try { renderSettings(); } catch (Throwable ignored) {}
        }
    }

    private void renderSettings() {
        if (setBoxV == null) return;
        setBoxV.removeAllViews();
        setBoxV.addView(title("\u8bbe\u7f6e", 22, true), lp(0, 0));
        setBoxV.addView(hair(12));
        final boolean themeOpen = sp.getBoolean("setThemeExpanded", false);
        setBoxV.addView(themeFoldHead(themeOpen), lp(0, 16));
        if (!themeOpen) {
            TextView sm = sub("点击展开：16 套色卡、跟随系统深色、当前主题", 10);
            sm.setSingleLine(false); setBoxV.addView(sm, lp(0, 4));
        } else {
        setBoxV.addView(themePicker(), lp(0, 10));
        setBoxV.addView(setSwitchRow("\u263e", "跟随系统深色模式",
                "系统切到深色时自动用「暗夜黑」，切回浅色恢复所选主题",
                net.lyu323.unified.Theme.autoDark(this), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !net.lyu323.unified.Theme.autoDark(UnifiedActivity.this);
                        net.lyu323.unified.Theme.setAutoDark(UnifiedActivity.this, on);
                        applyAppearance();
                        logEx("主题", "I", "跟随系统深色 = " + on);
                        toast(on ? "已开启跟随系统深色" : "已关闭跟随系统深色");
                    }
                }), lp(0, 9));
        setBoxV.addView(setTextRow("\u25c8", "当前主题",
                "切换主题只重建界面，不影响正在运行的隧道与内置网站",
                net.lyu323.unified.Theme.name(this), null), lp(0, 9));
        }

        setBoxV.addView(permissionCard(), lp(0, 16));
        setBoxV.addView(groupHead("内核与引擎"), lp(0, 20));
        setBoxV.addView(kernelMatrixCard(), lp(0, 10));

        setBoxV.addView(groupHead("导航栏外观"), lp(0, 20));
        setBoxV.addView(navMaterialCard(), lp(0, 10));
        setBoxV.addView(setSwitchRow("\u2691", "引擎来源分色",
                "CHM / MEF 用不同高对比色标状态点与来源标签，状态色自动避开当前主题强调色",
                net.lyu323.unified.Theme.engineColor(this), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !net.lyu323.unified.Theme.engineColor(UnifiedActivity.this);
                        net.lyu323.unified.Theme.setEngineColor(UnifiedActivity.this, on);
                        applyAppearance();
                        logEx("主题", "I", "引擎来源分色 = " + on);
                        toast(on ? "已开启引擎来源分色" : "已关闭引擎来源分色");
                    }
                }), lp(0, 9));

        setBoxV.addView(groupHead("外观创意"), lp(0, 20));
        setBoxV.addView(creativeCard(), lp(0, 10));

        setBoxV.addView(groupHead("\u5b88\u62a4\u8fdb\u7a0b\u4e0e\u4fdd\u6d3b"), lp(0, 20));

        setBoxV.addView(setSwitchRow("\u25b6", "\u81ea\u52a8\u542f\u52a8\u5b88\u62a4\u8fdb\u7a0b",
                "\u5e94\u7528\u542f\u52a8\u65f6\u81ea\u52a8\u62c9\u8d77\u672c\u673a\u5b88\u62a4\u8fdb\u7a0b\uff08\u9ed8\u8ba4\u5f00\u542f\uff09",
                sp.getBoolean("setAutoBoot", true), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !sp.getBoolean("setAutoBoot", true);
                        sp.edit().putBoolean("setAutoBoot", on).commit();
                        renderSettings();
                        toast(on ? "\u5df2\u5f00\u542f\uff1a\u4e0b\u6b21\u51b7\u542f\u52a8\u81ea\u52a8\u62c9\u8d77" : "\u5df2\u5173\u95ed\u81ea\u52a8\u542f\u52a8");
                    }
                }), lp(0, 10));
        setBoxV.addView(setSwitchRow("\u21bb", "\u5f00\u673a\u542f\u52a8\u5b88\u62a4\u8fdb\u7a0b",
                "\u8bbe\u5907\u91cd\u542f\u5b8c\u6210\u540e\u5728\u540e\u53f0\u81ea\u52a8\u542f\u52a8\u672c\u673a\u5b88\u62a4\u8fdb\u7a0b",
                sp.getBoolean("setBoot", false), new View.OnClickListener() {
                    @Override public void onClick(View v) { toggleBoot(); }
                }), lp(0, 9));
        setBoxV.addView(setSwitchRow("\u26a1", "\u8bf7\u6c42\u8bbe\u5907\u5524\u9192\u9501",
                "\u4fdd\u6301 CPU \u8fd0\u884c\uff0c\u89e3\u51b3\u5c4f\u5e55\u5173\u95ed\u540e\u96a7\u9053\u65ad\u5f00\u7684\u95ee\u9898",
                sp.getBoolean("setWake", false), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !sp.getBoolean("setWake", false);
                        sp.edit().putBoolean("setWake", on).commit();
                        applyWake(on); renderSettings();
                        toast(on ? "\u5df2\u5f00\u542f\uff1a\u524d\u53f0\u4fdd\u6301\u5524\u9192" : "\u5df2\u5173\u95ed");
                    }
                }), lp(0, 9));
        setBoxV.addView(setSwitchRow("\u2301", "\u8bf7\u6c42\u4fdd\u6301 Wi-Fi \u542f\u7528",
                "\u4fdd\u6301\u9ad8\u4f18\u5148\u7ea7 Wi-Fi \u8fde\u63a5\uff0c\u89e3\u51b3\u5207\u6362\u540e\u53f0\u540e\u96a7\u9053\u65ad\u5f00\u7684\u95ee\u9898",
                sp.getBoolean("setWifi", false), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !sp.getBoolean("setWifi", false);
                        sp.edit().putBoolean("setWifi", on).commit();
                        renderSettings();
                        if (on) {
                            try { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); }
                            catch (Throwable t) { toast("\u65e0\u6cd5\u6253\u5f00 Wi-Fi \u8bbe\u7f6e"); }
                        }
                    }
                }), lp(0, 9));
        setBoxV.addView(setSwitchRow("\u2601", "后台网站保活（增强）",
                "App 退到后台/划掉卡片后，前台服务每 10 秒自检网站端口与隧道进程并自动拉回",
                sp.getBoolean("keepWebAlive", true), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !sp.getBoolean("keepWebAlive", true);
                        sp.edit().putBoolean("keepWebAlive", on).commit();
                        getSharedPreferences("chmlfrp", MODE_PRIVATE).edit()
                                .putBoolean("keepWebAlive", on).commit();
                        logEx("保活", "I", "后台网站保活 = " + on);
                        renderSettings(); toast(on ? "已开启后台保活" : "已关闭后台保活");
                    }
                }), lp(0, 9));
        long ka = getSharedPreferences("chmlfrp", MODE_PRIVATE).getLong("keeperAt", 0);
        String kt = ka <= 0 ? "等待首次自检" :
                new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                        .format(new java.util.Date(ka)) + " 自检通过";
        setBoxV.addView(setTextRow("\u25ce", "后台看护状态",
                "前台服务常驻自检：网站端口 / 隧道进程 / 唤醒锁 / 前台通知", kt,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { renderSettings(); }
                }), lp(0, 9));
        String bat = batteryOk() ? "\u5df2\u653e\u884c" : "\u653e\u884c";
        setBoxV.addView(setTextRow("\u26a0", "\u7535\u6c60\u4f18\u5316\u767d\u540d\u5355",
                "\u5efa\u8bae\u5ffd\u7565\u7535\u6c60\u4f18\u5316\u4ee5\u9632\u65ad\u7ebf", bat,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { requestBattery(); }
                }), lp(0, 9));

        setBoxV.addView(groupHead("官方状态与启动"), lp(0, 20));
        setBoxV.addView(setSwitchRow("⟳", "启动后自动同步官方状态",
                "启动后多次回查 /tunnel，并每 12 秒轮询，避免客户端拿缓存当「在线」",
                sp.getBoolean("setAutoSyncOfficial", true), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !sp.getBoolean("setAutoSyncOfficial", true);
                        sp.edit().putBoolean("setAutoSyncOfficial", on).commit();
                        logEx("设置", "I", "启动后自动同步官方状态 = " + on);
                        renderSettings(); toast(on ? "已开启自动同步" : "已关闭自动同步");
                    }
                }), lp(0, 10));
        setBoxV.addView(setSwitchRow("⚑", "单隧道优先官方参数启动",
                "实验性：用 -u 令牌 -p 隧道ID 启动；默认关闭（默认 -c 配置模式更稳），失败会自动回落",
                sp.getBoolean("setOfficialMode", false), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !sp.getBoolean("setOfficialMode", false);
                        sp.edit().putBoolean("setOfficialMode", on).commit();
                        logEx("设置", "I", "单隧道官方参数启动 = " + on);
                        renderSettings(); toast(on ? "已开启，下次启动生效" : "已关闭");
                    }
                }), lp(0, 9));

        setBoxV.addView(groupHead("隐私与后台"), lp(0, 20));
        setBoxV.addView(setSwitchRow("○", "隐藏后台（最近任务不显示）",
                "从多任务卡片里移除本 App；前台服务通知仍可见，可点通知或桌面图标返回",
                sp.getBoolean("setHideRecents", false), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !sp.getBoolean("setHideRecents", false);
                        sp.edit().putBoolean("setHideRecents", on).commit();
                        applyHideRecentsSetting();
                        logEx("设置", "I", "隐藏后台（最近任务不显示） = " + on);
                        renderSettings();
                        toast(on ? "已开启：最近任务不再显示本 App" : "已关闭");
                    }
                }), lp(0, 10));
        setBoxV.addView(setSwitchRow("◑", "通知最小化",
                "降低前台服务通知优先级、不染色；Android 8+ 仍会保留一条通知",
                getSharedPreferences("slim", MODE_PRIVATE).getBoolean("silentNotify", false),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        SharedPreferences pv = getSharedPreferences("slim", MODE_PRIVATE);
                        boolean on = !pv.getBoolean("silentNotify", false);
                        pv.edit().putBoolean("silentNotify", on).commit();
                        logEx("设置", "I", "通知最小化 = " + on);
                        renderSettings(); toast(on ? "已开启通知最小化" : "已关闭");
                    }
                }), lp(0, 9));

        // ---------------------------------------------------------- 第十九步：登录态与凭据
        setBoxV.addView(groupHead("登录态与凭据"), lp(0, 20));
        setBoxV.addView(kv("当前状态", token().length() > 0
                ? "已登录 · " + mask(token()) : "未登录"), lp(0, 4));
        TextView vd = sub(CredVault.diag(this), 10);
        vd.setSingleLine(false); setBoxV.addView(vd, lp(0, 4));
        setBoxV.addView(kv("自动续期", "成功 " + CredVault.count(this, "renewOk")
                + " 次  ·  失败 " + CredVault.count(this, "renewFail") + " 次"), lp(0, 4));
        TextView vn = sub("上次：" + CredVault.lastNote(this), 10);
        long expAt = sp.getLong("oauthExpiresAt", 0);
        String expTxt = expAt > 0
                ? "下次自动续期 " + new java.text.SimpleDateFormat("MM-dd HH:mm",
                        java.util.Locale.getDefault()).format(new java.util.Date(expAt - 600000L))
                : "长期令牌 / 无需续期";
        vn.setSingleLine(false); setBoxV.addView(vn, lp(0, 4));
        setBoxV.addView(kv("授权时效", expTxt), lp(0, 4));
        setBoxV.addView(btn("内核池 · 自动适配诊断", false, new View.OnClickListener() {
            @Override public void onClick(View v) { kernelPoolDialog(); }
        }), lp(0, 8));
        setBoxV.addView(setSwitchRow("⟳", "保持登录（自动续期）",
                "临近过期或接口报 401 时用 refresh_token 静默续期；网络失败绝不清登录态",
                sp.getBoolean("keepLogin", true), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean on = !sp.getBoolean("keepLogin", true);
                        sp.edit().putBoolean("keepLogin", on).commit();
                        logEx("登录", "I", "保持登录 = " + on);
                        renderSettings(); toast(on ? "已开启自动续期" : "已关闭自动续期");
                    }
                }), lp(0, 10));
        LinearLayout lr = row(null);
                lr.addView(btn("立即续期", true, new View.OnClickListener() {
            @Override public void onClick(View v) { renewToken(true); }
        }), lpw());
        lr.addView(btn("重新授权", false, new View.OnClickListener() {
            @Override public void onClick(View v) { startOAuth(); }
        }), lpw());

        lr.addView(btn("重新拉数据", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                restoreCredentials(); afterLogin(); toast("已重新拉取官方数据");
            }
        }), lpw());
        setBoxV.addView(lr, new LinearLayout.LayoutParams(MATCH, WRAP));

        // ---------------------------------------------------------- 第十九步：后台保活 / ROM 适配
        setBoxV.addView(groupHead("后台保活 · ROM 适配"), lp(0, 20));
        setBoxV.addView(kv("系统", RomCompat.rom()), lp(0, 4));
        setBoxV.addView(kv("电池优化", RomCompat.batteryLine(this)), lp(0, 4));
        setBoxV.addView(kv("内核适配", kernelDiag()), lp(0, 4));
        try {
            android.content.SharedPreferences pp = getSharedPreferences("chmlfrp", MODE_PRIVATE);
            setBoxV.addView(kv("锁与恢复", net.lyu323.unified.BuiltinWeb.lockLine()
                    + "  ·  自动恢复 " + pp.getInt("autoRecover", 0) + " 次"), lp(0, 4));
            String[] lt = truth();
            setBoxV.addView(kv("链路真相", nz(lt[1], "隧道未运行")), lp(0, 4));
            TextView ld = sub(LinkTruth.diag(this, "chmlfrp"), 10);
            ld.setSingleLine(false); setBoxV.addView(ld, lp(0, 3));
            setBoxV.addView(kv("本地探活", "本机 " + nz(probeLocal(), "—")
                    + "  ·  公网 " + nz(probePublic(), "—")), lp(0, 4));
            TextView pm = sub("原始探活：" + probeMsg(), 10);
            pm.setSingleLine(false); setBoxV.addView(pm, lp(0, 3));
        } catch (Throwable ignored) {}
        TextView hint = sub(RomCompat.hint(), 10);
        hint.setSingleLine(false); setBoxV.addView(hint, lp(0, 6));
        LinearLayout br1 = row(null);
        br1.addView(btn("一键放行电池", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                RomCompat.requestBattery(UnifiedActivity.this);
                toast("在系统弹窗里选「允许」");
                logEx("保活", "I", "已请求电池优化白名单 · " + RomCompat.rom());
            }
        }), lpw());
        br1.addView(btn("厂商自启动", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean ok = RomCompat.openVendor(UnifiedActivity.this);
                toast(ok ? "已打开厂商后台设置" : "无法打开设置");
                logEx("保活", "I", "打开厂商自启动设置 · " + (ok ? "成功" : "失败"));
            }
        }), lpw());
        setBoxV.addView(br1, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout br2 = row(null);
        br2.addView(btn("重新拉起网站", false, new View.OnClickListener() {
            @Override public void onClick(View v) { restartWebNow(); }
        }), lpw());
        br2.addView(btn("刷新诊断", false, new View.OnClickListener() {
            @Override public void onClick(View v) { renderSettings(); toast("已刷新"); }
        }), lpw());
        setBoxV.addView(br2, new LinearLayout.LayoutParams(MATCH, WRAP));
        setBoxV.addView(sub("说明：前台服务 + 电池白名单 + 每 3 秒本地探活 + 连续失败自动重启；"
                + "Manifest 未新增权限，国产 ROM 仍建议按上面提示手动锁定后台。", 10), lp(0, 8));

        setBoxV.addView(groupHead("\u5e94\u7528"), lp(0, 20));
        setBoxV.addView(setTextRow("\u2193", "\u68c0\u67e5\u66f4\u65b0",
                "\u4ece GitHub Release \u83b7\u53d6\u6700\u65b0\u7248\u672c", "\u68c0\u67e5",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { checkUpdate(); }
                }), lp(0, 10));
        setBoxV.addView(setTextRow("\u263b", "\u8054\u7cfb\u4f5c\u8005 \u00b7 QQ",
                "\u76f4\u8fbe\u8df3\u5230 QQ \u52a0\u597d\u53cb\u9875", "\u6253\u5f00",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { openQq(); }
                }), lp(0, 9));

    }

    private TextView groupHead(String s) {
        TextView t = title(s, 14, true);
        t.setTextColor(ACCENT);
        return t;
    }

    private View setIcon(String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(15); t.setTextColor(ACCENT);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(PINK); g.setCornerRadius(dp(17));
        t.setBackground(g);
        return t;
    }

    /** 每行一张独立白色圆角卡：某一行测量异常也不会拖垮整页。 */
    private View setSwitchRow(String icon, String t, String d, final boolean on, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(16)); g.setStroke(1, LINE);
        r.setBackground(g);
        r.addView(setIcon(icon), new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.setPadding(dp(13), 0, dp(10), 0);
        txt.addView(title(t, 15, true), lp(0, 0));
        TextView dv = sub(d, 11);
        dv.setSingleLine(false);
        txt.addView(dv, lp(0, 5));
        r.addView(txt, new LinearLayout.LayoutParams(0, WRAP, 1));
        r.addView(setToggle(on), new LinearLayout.LayoutParams(dp(48), dp(28)));
        r.setClickable(true); r.setOnClickListener(l);
        return r;
    }

    private View setTextRow(String icon, String t, String d, String right, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(16)); g.setStroke(1, LINE);
        r.setBackground(g);
        r.addView(setIcon(icon), new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.setPadding(dp(13), 0, dp(10), 0);
        txt.addView(title(t, 15, true), lp(0, 0));
        txt.addView(sub(d, 11), lp(0, 5));
        r.addView(txt, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView rv = sub(right, 13);
        rv.setTextColor(ACCENT);
        rv.setPadding(dp(8), dp(5), dp(2), dp(5));
        r.addView(rv, new LinearLayout.LayoutParams(WRAP, WRAP));
        r.setClickable(true); r.setOnClickListener(l);
        return r;
    }

    /** 单个自绘开关：不再套 FrameLayout + MATCH_PARENT 子 View（那会把整页测量撑坏）。 */
    private View setToggle(final boolean on) {
        View v = new View(this) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                super.onDraw(c);
                float w = getWidth(), h = getHeight(), r = h / 2f;
                p.setColor(on ? ACCENT_DEEP : LINE);
                c.drawRoundRect(0, 0, w, h, r, r, p);
                p.setColor(0xFFFFFFFF);
                float cx = on ? w - h / 2f : h / 2f;
                c.drawCircle(cx, h / 2f, h / 2f - dp(2), p);
            }
        };
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(28)));
        return v;
    }

    private void applyWake(boolean on) {
        try {
            if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Throwable ignored) {}
    }
    private String wifiStatus() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            android.net.NetworkCapabilities c = cm.getNetworkCapabilities(n);
            return (c != null && c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI))
                    ? "Wi-Fi \u5df2\u8fde\u63a5" : "\u5f53\u524d\u975e Wi-Fi";
        } catch (Throwable t) { return "Wi-Fi \u72b6\u6001\u672a\u77e5"; }
    }
    private boolean batteryOk() {
        try {
            if (Build.VERSION.SDK_INT < 23) return true;
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            return pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) { return false; }
    }
    private void requestBattery() {
        if (batteryOk()) { toast("\u5df2\u5728\u7535\u6c60\u4f18\u5316\u767d\u540d\u5355\u4e2d"); return; }
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) { toast("\u65e0\u6cd5\u6253\u5f00\u7535\u6c60\u8bbe\u7f6e\uff1a" + t.getMessage()); }
    }

    /** 真开机自启：写 BootReceiver 读的 autostart 标记，并启用/禁用清单里的接收器组件。 */
    private void toggleBoot() {
        final boolean on = !sp.getBoolean("setBoot", false);
        sp.edit().putBoolean("setBoot", on).commit();
        try {
            getSharedPreferences("chmlfrp", MODE_PRIVATE).edit().putBoolean("autostart", on).commit();

            String[] cs = new String[]{"net.lyu323.unified.chm.BootReceiver"};
            for (int i = 0; i < cs.length; i++) {
                getPackageManager().setComponentEnabledSetting(
                    new ComponentName(this, cs[i]),
                    on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                       : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
            }
        } catch (Throwable t) { toast("\u8bbe\u7f6e\u5931\u8d25\uff1a" + t.getMessage()); }
        renderSettings();
        toast(on ? "\u5df2\u5f00\u542f\u5f00\u673a\u81ea\u542f" : "\u5df2\u5173\u95ed\u5f00\u673a\u81ea\u542f");
    }

    /** 冷启动时按「自动启动守护进程」真实拉起一次。 */
    private final Runnable autoBootOnce = new Runnable() {
        @Override public void run() {
            if (autoBootDone) return;
            autoBootDone = true;
            if (!sp.getBoolean("setAutoBoot", true)) return;
            try { if (net.lyu323.unified.chm.Config.current(UnifiedActivity.this).exists() && net.lyu323.unified.chm.Config.current(UnifiedActivity.this).length() > 0) doStartChm(""); } catch (Throwable ignored) {}
        }
    };

    // ================================================================ 控件工具
    private TextView title(String s, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(TEXT);
        t.setTypeface(null, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }
    private TextView sub(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(MUTED);
        return t;
    }
    private View hair(int top) {
        View v = new View(this); v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, 1);
        p.topMargin = dp(top); v.setLayoutParams(p);
        return v;
    }
    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        int cm = net.lyu323.unified.Theme.navMaterial(this);
        if (cm != 0) {
            c.setBackground(glassCapsule(Math.max(20f, CORNER_DP + 6f), cm == 2,
                    (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(this) / 100f)));
        } else {
            GradientDrawable g = new GradientDrawable();
            g.setColor(CARD); g.setCornerRadius(dp(CORNER_DP)); g.setStroke(1, LINE);
            c.setBackground(g);
        }
        if (parent != null) parent.addView(c, lp(0, 12));
        return c;
    }
    private LinearLayout row(LinearLayout parent) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        if (parent != null) parent.addView(r, lp(0, 8));
        return r;
    }
    private View btn(String s, boolean primary, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(12); t.setGravity(Gravity.CENTER);
        t.setTextColor(primary ? Color.WHITE : ACCENT);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(dp(5), dp(9), dp(5), dp(9));
        GradientDrawable g = new GradientDrawable();
        g.setColor(primary ? ACCENT : CARD);
        g.setCornerRadius(dp(12)); g.setStroke(2, primary ? ACCENT : net.lyu323.unified.Theme.alpha(LINE, 0xC0));
        t.setBackground(g); t.setOnClickListener(l);
        return t;
    }
    /** 自绘胶囊：外层固定 40dp 高、半径 20dp，内部再放图标+文字，不再被父布局裁切。 */
    private View pill(String s, View.OnClickListener l) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(20), 0, dp(22), 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(PINK); g.setCornerRadius(dp(20));
        box.setBackground(g);
        box.setLayoutParams(new LinearLayout.LayoutParams(WRAP, dp(40)));
        String mark = s.startsWith("\u25a0") ? "\u25a0" : "\u25b6";
        TextView ar = new TextView(this);
        ar.setText(mark); ar.setTextSize(11); ar.setTextColor(ACCENT_DEEP);
        ar.setIncludeFontPadding(false);
        ar.setPadding(0, 0, dp(8), 0);
        box.addView(ar, new LinearLayout.LayoutParams(WRAP, WRAP));
        TextView t = new TextView(this);
        t.setText(s.substring(2).trim()); t.setTextSize(13); t.setTextColor(ACCENT_DEEP);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        box.addView(t, new LinearLayout.LayoutParams(WRAP, WRAP));
        box.setClickable(true); box.setOnClickListener(l);
        box.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN)
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start();
                else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                        || e.getAction() == android.view.MotionEvent.ACTION_CANCEL)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(90).start();
                return false;
            }
        });
        return box;
    }
    private TextView chip(String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(11);
        boolean eng = net.lyu323.unified.Theme.engineColor(this)
                && ("CHM".equals(s) || "MEF".equals(s));
        int col = eng ? ("MEF".equals(s) ? ENGINE_MEF : "SAK".equals(s) ? ENGINE_SAK : ENGINE_CHM) : ACCENT;
        t.setTextColor(col);
        t.setPadding(dp(9), dp(4), dp(9), dp(4));
        GradientDrawable g = new GradientDrawable();
        g.setColor(eng ? net.lyu323.unified.Theme.alpha(col, 30) : PINK);
        g.setCornerRadius(dp(9));
        g.setStroke(eng ? 1 : 0, net.lyu323.unified.Theme.alpha(col, 120));
        t.setBackground(g);
        return t;
    }
    private LinearLayout.LayoutParams lp(int a, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = dp(b); return p;
    }
    private LinearLayout.LayoutParams lpw() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1);
        p.rightMargin = dp(8); return p;
    }
    private int dp(int v) {
        if (density == 0f) density = getResources().getDisplayMetrics().density;
        return (int) (v * density + 0.5f);
    }
    private void toast(String s) {
        long now = System.currentTimeMillis();
        if (s.equals(lastToastText) && now - lastToastAt < 1500) {
            try { appendLog(s); } catch (Throwable ignored) {}
            return;
        }
        lastToastText = s; lastToastAt = now;
        try { if (lastToast != null) lastToast.cancel(); } catch (Throwable ignored) {}
        try {
            lastToast = Toast.makeText(this, s, Toast.LENGTH_SHORT);
            lastToast.show();
        } catch (Throwable ignored) {}
        try { appendLog(s); } catch (Throwable ignored) {}
    }
    private void log(String s) { try { appendLog(s); } catch (Throwable ignored) {} }
    private void appendLog(String s) {
        try {
            String ts = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale.getDefault())
                    .format(new java.util.Date());
            String out = net.lyu323.unified.LogPulse.feed(ts, "I", "", s, System.currentTimeMillis());
            if (out.length() == 0) return;
            java.io.File f = new java.io.File(getFilesDir(), "runtime.log");
            java.io.FileOutputStream os = new java.io.FileOutputStream(f, true);
            os.write(out.getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }

    /** 结构化日志：时间 + 级别 + 来源 + 正文，日志页能一眼看出是哪条隧道、哪个地址。 */
    private String shortPhase(String p) {
        if (p == null) return "";
        String x = p.replace("◌", "").replace("●", "").replace("✕", "").replace("○", "").trim();
        return x.length() > 14 ? x.substring(0, 14) : x;
    }
    private String shortErr(String e) {
        if (e == null) return "";
        String x = e.replace('\n', ' ').replace('\r', ' ').trim();
        return x.length() > 46 ? x.substring(0, 46) + "…" : x;
    }
    private String shortState(String s) {
        if (s == null || s.length() == 0) return "";
        String x = s.replace("本机", "").replace("  ·  ", "·").trim();
        return x.length() > 22 ? x.substring(0, 22) + "…" : x;
    }
    /** 第十八步：前台服务探活的真实结果，客户端不再无条件显示「运行中」。 */
    private String probePublic() {
        try { return getSharedPreferences("chmlfrp", MODE_PRIVATE).getString("probePublic", ""); }
        catch (Throwable t) { return ""; }
    }
    private String probeLocal() {
        try { return getSharedPreferences("chmlfrp", MODE_PRIVATE).getString("probeLocal", ""); }
        catch (Throwable t) { return ""; }
    }
    private String probeMsg() {
        try { return getSharedPreferences("chmlfrp", MODE_PRIVATE).getString("probeMsg", ""); }
        catch (Throwable t) { return ""; }
    }
    private String probeBadge() { return LinkTruth.badge(this, "chmlfrp"); }
    private String webTruth() {
        if (!net.lyu323.unified.BuiltinWeb.isRunning()) return "○ 未运行";
        String[] t = truth();
        if (LinkTruth.OK.equals(t[0])) return "✓ 本地与公网均可访问";
        if (LinkTruth.IDLE.equals(t[0])) return "● 运行中（正在确认链路…）";
        String full = LinkTruth.full(this, "chmlfrp");
        return full.length() > 0 ? full : "● 运行中（正在探活…）";
    }

    /** 机主放入可下载文件：支持多选，文件名安全化后落到 web_files。 */
    private void pickWebFiles() {
        try {
            Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            it.addCategory(Intent.CATEGORY_OPENABLE);
            it.setType("*/*");
            it.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(it, REQ_WEB_FILES);
        } catch (Throwable t) {
            try {
                Intent it2 = new Intent(Intent.ACTION_GET_CONTENT);
                it2.addCategory(Intent.CATEGORY_OPENABLE); it2.setType("*/*");
                it2.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                startActivityForResult(it2, REQ_WEB_FILES);
            } catch (Throwable e) { toast("无法打开文件管理器"); }
        }
    }
    private void importWebFiles(Intent data) {
        int ok = 0, fail = 0;
        try {
            java.util.ArrayList<Uri> us = new java.util.ArrayList<Uri>();
            if (data.getClipData() != null) {
                android.content.ClipData cd = data.getClipData();
                for (int i = 0; i < cd.getItemCount(); i++) us.add(cd.getItemAt(i).getUri());
            } else if (data.getData() != null) us.add(data.getData());
            for (int i = 0; i < us.size(); i++) {
                Uri u = us.get(i);
                String nm = "文件" + (i + 1);
                try {
                    android.database.Cursor cur = getContentResolver().query(u, null, null, null, null);
                    if (cur != null) {
                        int k = cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                        if (k >= 0 && cur.moveToFirst()) {
                            String v = cur.getString(k);
                            if (v != null && v.length() > 0) nm = v;
                        }
                        cur.close();
                    }
                } catch (Throwable ignored) {
                    if (u.getLastPathSegment() != null) nm = u.getLastPathSegment();
                }
                try {
                    java.io.InputStream is = getContentResolver().openInputStream(u);
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192]; int n;
                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                    is.close();
                    if (net.lyu323.unified.BuiltinWeb.addFile(UnifiedActivity.this, nm, bos.toByteArray()).length() > 0) ok++;
                    else fail++;
                } catch (Throwable t) { fail++; }
            }
        } catch (Throwable ignored) {}
        logEx("网站", "I", "放入可下载文件 · 成功 " + ok + " · 失败 " + fail
                + " · 当前共 " + net.lyu323.unified.BuiltinWeb.files(UnifiedActivity.this).length + " 个");
        toast("已放入 " + ok + " 个文件" + (fail > 0 ? "，失败 " + fail : ""));
        renderTools();
    }

    /** 停止后清掉 per-tunnel 通知元数据，避免通知栏残留旧隧道卡片。 */
    private void clearNotifyMeta() {
        try {
            getSharedPreferences("chmlfrp", MODE_PRIVATE).edit()
                    .remove("activeTunnelMeta").putString("probePublic", "skip")
                    .putString("probeMsg", "隧道未运行").commit();
        } catch (Throwable ignored) {}
    }

    private long lastEnsureLogin = 0;
    /** 续期去重：同一时刻只允许一个续期请求；OAuth 服务端通常会轮换 refresh_token。 */
    private volatile boolean renewing = false;
    private volatile long lastRenewAttemptAt = 0L;

    private long vaultLong(String s) {
        try { return Long.parseLong(s); } catch (Throwable t) { return 0; }
    }
    /** 粘贴 / 导入长期令牌：明确清掉 OAuth 的 refresh 与过期时间，避免旧续期覆盖新令牌。 */
    private void rememberLogin(String t, String src) {
        try {
            sp.edit().remove("oauthRefresh").remove("oauthExpiresAt")
                    .putLong("oauthSavedAt", System.currentTimeMillis())
                    .putBoolean("vaultClearedByUser", false)
                    .putString("loginSource", src).commit();
            CredVault.save(this, t, "", "", src, 0);
            CredVault.note(this, "凭据已写入保险箱 · " + src);
            logEx("登录", "I", "凭据写入保险箱 · 来源 " + src + " · 长度 " + t.length());
        } catch (Throwable ignored) {}
    }

    private void onUserLogout() {
        try {
            sp.edit().putBoolean("vaultClearedByUser", true)
                    .putLong("oauthExpiresAt", 0).putString("loginSource", "").commit();
            CredVault.clear(this);
            logEx("登录", "I", "用户主动退出登录 · 已清保险箱，不会自动恢复");
        } catch (Throwable ignored) {}
    }
    /** 第十九步：版本升级 / Direct Boot 锁屏后，从 CE / DE / 文件三处恢复凭据。 */
    private void restoreCredentials() { restoreCredentials(false); }
    /** force=true 用于冷启动：保险箱里的凭据比 sp 新时直接覆盖，避免残留过期 token。 */
    private void restoreCredentials(boolean force) {
        try {
            if (sp.getBoolean("vaultClearedByUser", false)) return;
            String[] v = CredVault.restore(this);
            if (v[0].length() == 0) return;
            long saved = vaultLong(v[4]), local = sp.getLong("oauthSavedAt", 0);
            // 只在保险箱「确实更新」且令牌不同时覆盖本机会话；续期写 sp 与写保险箱之间
            // 被杀进程时，saved >= local 会把刚续期的新令牌回退成旧令牌。
            boolean vaultNewer = force && saved > local + 1000L && !v[0].equals(token());
            if (token().length() == 0 || vaultNewer) {
                String rt = v[1].length() > 0 ? v[1] : sp.getString("oauthRefresh", "");
                long exp = vaultLong(v[5]) > 0 ? vaultLong(v[5]) : sp.getLong("oauthExpiresAt", 0);
                String src = v[3].length() > 0 ? v[3] : sp.getString("loginSource", "");
                sp.edit().putString("token", v[0])
                        .putString("oauthRefresh", rt)
                        .putLong("oauthExpiresAt", exp)
                        .putLong("oauthSavedAt", saved > 0 ? saved : System.currentTimeMillis())
                        .putString("loginSource", src).commit();
                getSharedPreferences("chmlfrp", MODE_PRIVATE).edit()
                        .putString("token", v[0]).commit();
                logDiag("I", "登录", "已从保险箱恢复登录态 · 来源 " + src,
                        vaultNewer ? "冷启动检测到保险箱凭据比本机缓存新（删后台/覆盖安装常见），已覆盖过期 token"
                                   : "本机缓存为空，按保险箱恢复",
                        "无需重新授权；若令牌临近过期会自动静默续期");
                CredVault.note(this, "启动恢复登录态（保险箱）");
            } else if (sp.getString("oauthRefresh", "").length() == 0 && v[1].length() > 0) {
                // v6.5.10：token 还在但 refresh 丢了（覆盖安装 / 删后台常见）：补回来。
                // 旧版要求 saved > oauthSavedAt，覆盖安装后两者常相等甚至本机更新，
                // 于是续期令牌永远补不回 → 短时 token 过期就显示「未登录」。
                sp.edit().putString("oauthRefresh", v[1])
                        .putLong("oauthExpiresAt", vaultLong(v[5])).commit();
                logEx("登录", "I", "已补齐 refresh_token 与过期时间（保险箱）");
            }
        } catch (Throwable ignored) {}
    }

    /** 冷启动登录守护：先恢复，再按过期时间立即续期；失败绝不清登录态。 */
    private void coldStartLoginGuard() {
        try {
            restoreCredentials(true);
            if (!sp.getBoolean("keepLogin", true)) return;
            String rt = sp.getString("oauthRefresh", "");
            long exp = sp.getLong("oauthExpiresAt", 0);
            long now = System.currentTimeMillis();
            if (rt.length() == 0) { verifyChmLogin(false); return; }
            // 服务端未给 expires_in 时按 15 分钟保守估计
            if (exp == 0) exp = now + 900000L;
            boolean needsRenew = now > exp - 600000L;
            // v6.5.10：冷启动先用 refresh 换新的 access_token，再核对资料。
            // 旧版先 verifyChmLogin，拿过期短令牌打 /userinfo 吃 401，
            // 立刻被判「凭据已失效 / 未登录」，明明点一下永久登录就能回来。
            if (needsRenew) {
                logDiag("I", "登录", "冷启动先静默续期再核对，不会拿过期令牌误判掉线",
                        "过期时间 " + new java.text.SimpleDateFormat("MM-dd HH:mm:ss",
                                java.util.Locale.getDefault()).format(new java.util.Date(exp))
                                + " · 本机保留登录态",
                        "续期由 refresh_token 完成，不需要重新打开浏览器授权");
                lastEnsureLogin = now;
                renewToken(false);   // 成功后内部已 refreshInfo / renderUser
            } else {
                verifyChmLogin(false);
            }
        } catch (Throwable ignored) {}
    }
    /** 软校验：接口失败/超时绝不清登录态；只有临近过期才静默续期。 */
    private void ensureLogin() {
        long now = System.currentTimeMillis();
        if (now - lastEnsureLogin < 300000) return;
        lastEnsureLogin = now;
        try {
            restoreCredentials();
            if (!sp.getBoolean("keepLogin", true)) return;
                        String rt = sp.getString("oauthRefresh", "");
            long exp = sp.getLong("oauthExpiresAt", 0);
            if (rt.length() > 0 && exp == 0) {
                exp = now + 900000L;   // 服务端没给过期时间：保守按 15 分钟，尽快主动续期
                sp.edit().putLong("oauthExpiresAt", exp).commit();
            }
            if (rt.length() > 0 && now > exp - 600000L) renewToken(false);
        } catch (Throwable ignored) {}
    }
    /**
     * 用 refresh_token 静默换 access_token。
     * 同一时刻只允许一个续期请求：OAuth 服务端通常轮换 refresh_token，并发续期会让
     * 后到的请求拿已作废的旧 refresh 换回 invalid_grant，表现就是「授权过一会就掉线」。
     * 失败绝不清 token；只有服务端明确作废 refresh 才降级到长期密钥 / 密码恢复链。
     */
    private void renewToken(final boolean manual) {
        final String rt = sp.getString("oauthRefresh", "");
        if (rt.length() == 0) {
            if (manual) toast("没有可续期的授权令牌（可粘贴长期令牌）");
            return;
        }
        if (renewing) { if (manual) toast("正在续期，请稍候"); return; }
        long now = System.currentTimeMillis();
        if (!manual && now - lastRenewAttemptAt < 30000L) return;
        lastRenewAttemptAt = now;
        renewing = true;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String r = net.lyu323.unified.chm.Net.refreshAccess(rt);
                    org.json.JSONObject o = new org.json.JSONObject(r);
                    final String at = o.optString("access_token", "");
                    final String rt2 = o.optString("refresh_token", rt);
                    if (at.length() == 0) throw new IllegalStateException("响应无 access_token");
                    long ei = o.optLong("expires_in", 3600);
                    final long exp = System.currentTimeMillis() + (ei > 0 ? ei : 3600) * 1000L;
                    runOnUiThread(new Runnable() { @Override public void run() {
                        renewing = false;
                        sp.edit().putString("token", at).putString("oauthRefresh", rt2)
                                .putLong("oauthExpiresAt", exp)
                                .putLong("oauthSavedAt", System.currentTimeMillis())
                                .putBoolean("vaultClearedByUser", false)
                                .putString("loginSource", "oauth").commit();
                        getSharedPreferences("chmlfrp", MODE_PRIVATE).edit()
                                .putString("token", at).commit();
                        CredVault.save(UnifiedActivity.this, at, rt2, "", "oauth", exp);
                        CredVault.bump(UnifiedActivity.this, "renewOk");
                        CredVault.note(UnifiedActivity.this, "自动续期成功 · 新令牌已写入保险箱");
                        // 续期成功即视为已核对，避免界面还挂着「凭据已失效 / 请重新登录」
                        chmAuthOk = 1;
                        chmAuthNote = "登录态已自动续期";
                        lastEnsureLogin = System.currentTimeMillis();
                        logEx("登录", "I", "OAuth 令牌静默续期成功 · 下次过期 "
                                + new java.text.SimpleDateFormat("MM-dd HH:mm",
                                        java.util.Locale.getDefault()).format(new java.util.Date(exp)));
                        refreshInfo(); afterLogin(); renderUser();
                        if (manual) toast("续期成功");
                    }});
                } catch (final Throwable e) {
                    final String em = String.valueOf(e.getMessage());
                    final String low = em.toLowerCase(java.util.Locale.US);
                    // 服务端明确作废续期凭证：三处同清并降级，保留 token 与长期密钥
                    final boolean refreshDead = low.contains("invalid_grant")
                            || low.contains("invalid_token") || low.contains("401")
                            || low.contains("unauthorized") || low.contains("refresh_token");
                    CredVault.bump(UnifiedActivity.this, "renewFail");
                    CredVault.note(UnifiedActivity.this, "续期失败，保留本地登录态 · " + em);
                    if (refreshDead) {
                        CredVault.clearRefresh(UnifiedActivity.this);
                        sp.edit().remove("oauthRefresh").commit();
                    }
                    runOnUiThread(new Runnable() { @Override public void run() {
                        renewing = false;
                        logEx("登录", "E", "续期失败但保留登录态：" + em);
                        if (refreshDead) {
                            logDiag("W", "登录", "续期凭证已被服务端作废，改走长期密钥 / 密码恢复链",
                                    "本机 token 与长期密钥均保留", "不会清空登录态，也不需要重新打开浏览器授权");
                            chmRecoverSession();
                        }
                        if (manual) toast("续期失败（登录态保留）：" + em);
                        if (setBoxV != null && sel == 5) renderSettings();
                    }});
                }
            }
        }, "token-refresh").start();
    }
    /** 接口返回疑似未授权时触发一次静默续期，不清数据、不弹登录框。 */
    private void maybeRenewOn401(Throwable e) {
        String m = e == null ? "" : String.valueOf(e.getMessage());
        String lo = m.toLowerCase(java.util.Locale.US);
        // 只认真正的鉴权失败。原来「消息里含 token / 登录」就续期，会把网络抖动、
        // 网关 5xx 也当成掉线，反复打续期接口反而把 refresh_token 轮换冲突。
        boolean auth = lo.contains("401") || lo.contains("403")
                || lo.contains("unauthorized") || lo.contains("invalid_grant")
                || m.contains("未授权") || m.contains("未登录");
        if (!auth) return;
        CredVault.note(this, "接口疑似未授权，触发静默续期（登录态保留）");
        if (sp.getString("oauthRefresh", "").length() > 0) renewToken(false);
        else chmRecoverSession();
    }

    private String kernelDiag() {
        try {
            net.lyu323.unified.chm.Kernel.Info ki = net.lyu323.unified.chm.Kernel.probe(this);
            return ki.version + " · " + ki.typeLabel() + " · " + (ki.toml ? "TOML/INI" : "INI")
                    + " · " + (sp.getBoolean("setOfficialMode", false) ? "-u/-p" : "-c");
        } catch (Throwable t) { return "内核探测中…"; }
    }
    private void restartWebNow() {
        try {
            boolean ok = net.lyu323.unified.BuiltinWeb.restart(this);
            CredVault.note(this, "手动重新拉起内置网站 · " + (ok ? "成功" : "失败"));
            logEx("网站", "I", "手动重新拉起内置网站 · " + (ok ? "成功" : "失败"));
            toast(ok ? "已重新拉起内置网站" : "重新拉起失败");
            renderTools();
        } catch (Throwable t) { toast("失败：" + t.getMessage()); }
    }

    /** 第二十步：所有 UI 读同一份「链路真相」，不再各算各的。 */
    private String[] truth() { return LinkTruth.readAny(this, "chmlfrp"); }
    private boolean truthWarning() { return LinkTruth.isWarning(this, "chmlfrp"); }
    private void forceRefreshOfficial() {
        lastPull = 0;
        try { pullRemote(true); } catch (Throwable ignored) {}
        toast("已强制回查官方状态（官网可能延迟 1-2 分钟）");
        logEx("校准", "I", "强制回查官方在线状态 · 不重启隧道 · 以实时流量为准");
        renderTunnelCards();
    }
    /** 比对官方配置里的 HTTP 域名与卡片连接地址，定位「页面不存在」的真正原因。 */
    private String configDomainDiag(Card c) {
                try {
            String cfg = net.lyu323.unified.chm.Config.readCurrent(this);
            String[] eps = net.lyu323.unified.chm.Config.endpoints(cfg);
            StringBuilder j = new StringBuilder();
            for (int q = 0; q < eps.length; q++) {
                String h = eps[q].replaceAll("^https?://", "").replaceAll("/.*$", "");
                if (j.length() > 0) j.append(" / ");
                j.append(h);
            }
            String dom = c.domain.replaceAll("^https?://", "").replaceAll("/.*$", "");
            boolean match = j.toString().contains(dom) || dom.length() == 0;
            return "配置 HTTP 域名 [" + (j.length() > 0 ? j.toString() : "未解析到")
                    + "] · 卡片 [" + (dom.length() > 0 ? dom : "—") + "] · "
                    + (match ? "✓ 一致" : "⚠ 不一致，节点会返回「页面不存在」");
        } catch (Throwable t) { return "配置域名比对不可用：" + t.getMessage(); }
    }

    private String nowHms() {
        return new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                .format(new java.util.Date());
    }
    private boolean hasRunningCard() {
        for (int i = 0; i < cards.size(); i++) if (cards.get(i).running) return true;
        return false;
    }
    /** 手动校准：重新拉官方配置 + 重启 + 再回查官方状态。 */
    private long lastConfigRetryAt = 0;
    private long lastRecalibrateAt = 0;
    private String lastRecalibrateKey = "";

    private void recalibrate(final Card c) {
        long now = System.currentTimeMillis();
        String k = pinKeyOf(c);
        if (now - lastRecalibrateAt < 8000L && k.equals(lastRecalibrateKey)) {
            toast("刚刚校准过 " + c.name + "，请稍等 8 秒再试");
            return;
        }
        lastRecalibrateAt = now; lastRecalibrateKey = k;
        logEx("校准", "I", "手动校准 · " + cardDetail(c)
                + " · 清探活去抖、重拉官方配置并重启，随后两次回查官方状态");
        toast("正在重拉官方配置并重启…");
        try {
            // 清掉去抖计数，让校准后第一轮探活立即生效
            getSharedPreferences("chmlfrp", MODE_PRIVATE).edit()
                    .remove("probePending").remove("probePendingCnt")
                    .putString("probePublic", "").commit();
        } catch (Throwable ignored) {}
        try { stopFor(c.src, c); } catch (Throwable ignored) {}
        h.postDelayed(new Runnable() { @Override public void run() {
            try { startFor(c.src, c); } catch (Throwable ignored) {}
        } }, 1200);
        h.postDelayed(new Runnable() { @Override public void run() {
            try { lastPull = 0; pullTunnels(); pullMefTunnels(); renderTunnelCards(); } catch (Throwable ignored) {}
            logEx("校准", "I", "校准回查 1/2 · 同步于 " + officialSyncAt
                    + " · " + configDomainDiag(c));
        } }, 6000);
        // 官网在线状态常滞后 1-2 分钟，补一次晚回查，避免刚启动就误判「官方离线」
        h.postDelayed(new Runnable() { @Override public void run() {
            try { lastPull = 0; pullTunnels(); pullMefTunnels(); renderTunnelCards(); } catch (Throwable ignored) {}
            logEx("校准", "I", "校准回查 2/2（延迟补偿）· 同步于 " + officialSyncAt);
        } }, 20000);
    }

    /** 隐藏后台：写 slim 偏好并真正把本任务从最近任务里排除。 */
    private void applyHideRecentsSetting() {
        try {
            boolean on = sp.getBoolean("setHideRecents", false);
            getSharedPreferences("slim", MODE_PRIVATE).edit()
                    .putBoolean("hideRecents", on).commit();
            net.lyu323.unified.chm.Privacy.applyRecents(UnifiedActivity.this);
            if (on) logEx("隐私", "I", "隐藏后台已生效 · 本 App 不在最近任务列表显示");
        } catch (Throwable ignored) {}
    }

    /**
     * v5.0.0：所有原生 AlertDialog 统一走这个 Builder，
     * show() 时自动套圆角粉白背景、标题/正文/按钮样式，杜绝白底黑字纯文本弹窗。
     */
    private AlertDialog.Builder niceBuilder() { return new NiceBuilder(this); }

    /** 内容自适应高度、最多占屏 52%，超出部分滚动；不产生空白撑高。 */
    private static final class MaxHeightScrollView extends ScrollView {
        private final int maxH;
        MaxHeightScrollView(Context c, int maxH) { super(c); this.maxH = maxH; }
        @Override protected void onMeasure(int w, int h) {
            super.onMeasure(w, h);
            if (getMeasuredHeight() > maxH)
                setMeasuredDimension(getMeasuredWidth(), maxH);
        }
    }

    private static final class NiceBuilder extends AlertDialog.Builder {
        NiceBuilder(Context c) { super(c); }
        @Override public AlertDialog show() {
            AlertDialog d = super.show();
            polish(d);
            return d;
        }
    }

    /** 给系统 AlertDialog 套统一视觉：圆角渐变、柔和遮罩、强调色按钮、可读的正文。 */
    private static void polish(AlertDialog d) {
        if (d == null) return;
        try {
            android.view.Window w = d.getWindow();
            if (w != null) {
                float den = d.getContext().getResources().getDisplayMetrics().density;
                if (net.lyu323.unified.Theme.navMaterial(d.getContext()) != 0) {
                    int ga = (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(d.getContext()) / 100f);
                    w.setBackgroundDrawable(glassDrawable(d.getContext(), 20f,
                            net.lyu323.unified.Theme.navMaterial(d.getContext()) == 2, ga));
                } else {
                    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                            new int[]{CARD, TINT});
                    g.setCornerRadius(20 * den);
                    g.setStroke(1, LINE);
                    w.setBackgroundDrawable(g);
                }
                w.setDimAmount(0.42f);
                android.view.WindowManager.LayoutParams lp = w.getAttributes();
                lp.width = d.getContext().getResources().getDisplayMetrics().widthPixels
                        - (int) (32 * den);
                w.setAttributes(lp);
            }
        } catch (Throwable ignored) {}
        attachGlassBackdrop(d);
        polishContent(d);
    }

    /** 只管文字与按钮配色，不动 Window 背景；卡片弹窗自己已设透明底。 */
    private static void polishContent(AlertDialog d) {
        if (d == null) return;
        try {
            int tid = d.getContext().getResources().getIdentifier("alertTitle", "id", "android");
            TextView t = tid != 0 ? (TextView) d.findViewById(tid) : null;
            if (t == null) t = (TextView) d.findViewById(android.R.id.title);
            if (t != null) {
                t.setTextColor(0xFF3B2B31); t.setTextSize(17);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setPadding(t.getPaddingLeft() + 4, t.getPaddingTop() + 2,
                             t.getPaddingRight() + 4, t.getPaddingBottom() + 2);
            }
        } catch (Throwable ignored) {}
        try {
            TextView m = (TextView) d.findViewById(android.R.id.message);
            if (m != null) {
                m.setTextColor(0xFF5A4A51); m.setTextSize(13.5f);
                m.setLineSpacing(3f, 1.12f);
                m.setPadding(m.getPaddingLeft() + 4, m.getPaddingTop(),
                             m.getPaddingRight() + 4, m.getPaddingBottom());
            }
        } catch (Throwable ignored) {}
        try {
            int[] bs = {DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEUTRAL,
                        DialogInterface.BUTTON_NEGATIVE};
            for (int i = 0; i < bs.length; i++) {
                android.widget.Button b = d.getButton(bs[i]);
                if (b == null) continue;
                b.setTextColor(i == 2 ? MUTED : ACCENT);
                b.setTextSize(14); b.setAllCaps(false);
                b.setTypeface(Typeface.DEFAULT_BOLD);
                b.setPadding(b.getPaddingLeft() + 6, b.getPaddingTop(),
                             b.getPaddingRight() + 6, b.getPaddingBottom());
            }
        } catch (Throwable ignored) {}
        try {
            if (d.getWindow() != null) {
                applyGlobalGlass(d.getWindow().getDecorView(), d.getContext());
                unifyDialogButtons(d.getWindow().getDecorView(), d.getContext());
            }
        } catch (Throwable ignored) {}
    }

    /** v6.5.0 浮起层级：同一弹窗里次要按钮统一中性玻璃，强调色主按钮保留。 */
    private static void unifyDialogButtons(View root, Context c) {
        if (root == null || net.lyu323.unified.Theme.navMaterial(c) == 0) return;
        if (root.isClickable() && root.getBackground() instanceof GradientDrawable
                && !"primary".equals(root.getTag())) {
            GradientDrawable gd = (GradientDrawable) root.getBackground();
            int col = -1;
            try {
                if (Build.VERSION.SDK_INT >= 24 && gd.getColor() != null)
                    col = gd.getColor().getDefaultColor();
            } catch (Throwable ignored) {}
            boolean neutral = false;
            int[] surfaces = {CARD, SOFT, TINT, 0xFFFFFFFF, 0xFFF8F7FC};
            for (int sc : surfaces) if (net.lyu323.unified.Theme.dist(col, sc) < 30) neutral = true;
            if (neutral) {
                int ga = (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(c) / 100f);
                root.setBackground(glassDrawable(c, 14f,
                        net.lyu323.unified.Theme.navMaterial(c) == 2, ga, 20));
                if (root instanceof TextView)
                    ((TextView) root).setTextColor(net.lyu323.unified.Theme.of(c).darkSkin
                            ? 0xFFF2F5FA : ACCENT_DEEP);
            }
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) unifyDialogButtons(vg.getChildAt(i), c);
        }
    }

    /** 统一圆角卡片弹窗：粉白渐变 + 强调圆点标题 + 副标题 + 可滚动内容 + 页脚按钮。 */
    private AlertDialog cardDialog(String ttl, String subTxt, View body, View[] footer) {
        return cardDialogTone("default", ttl, subTxt, body, footer);
    }
    private AlertDialog cardDialogTone(String tone, String ttl, String subTxt, View body, View[] footer) {
        int dotColor = ACCENT, lineColor = LINE;
        if ("error".equals(tone)) { dotColor = STATE_ERR; lineColor = 0xFFEFC9D3; }
        else if ("warn".equals(tone)) { dotColor = 0xFFD08A47; lineColor = 0xFFF2DFC8; }
        else if ("ok".equals(tone)) { dotColor = 0xFF4E8C6A; lineColor = 0xFFCDE7D6; }
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        final int wpx = sw - dp(32);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int matDlg = net.lyu323.unified.Theme.navMaterial(this);
        if (matDlg != 0) {
            // v6.5.0：背景由 window 的「模糊快照 + 灰玻璃」单层接管，root 不再叠第二层
            root.setBackground(new ColorDrawable(0));
            root.setTag("glass-card");
        } else {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{CARD, TINT});
            g.setCornerRadius(dp(20)); g.setStroke(1, lineColor);
            root.setBackground(g);
        }
        root.setElevation(dp(14));

        LinearLayout hd = row(null); hd.setGravity(Gravity.CENTER_VERTICAL);
        hd.setPadding(dp(16), dp(14), dp(12), dp(10));
        TextView dot = new TextView(this); dot.setText("●");
        dot.setTextSize(11); dot.setTextColor(dotColor);
        hd.addView(dot, new LinearLayout.LayoutParams(WRAP, WRAP));
        LinearLayout tx = new LinearLayout(this); tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(9), 0, 0, 0);
        tx.addView(title(ttl, 16, true), new LinearLayout.LayoutParams(MATCH, WRAP));
        if (subTxt != null && subTxt.length() > 0)
            tx.addView(sub(subTxt, 10), lp(0, 3));
        hd.addView(tx, new LinearLayout.LayoutParams(0, WRAP, 1));
        final TextView x = new TextView(this); x.setText("✕"); x.setTextSize(16);
        x.setTextColor(MUTED); x.setPadding(dp(9), dp(4), dp(5), dp(4));
        hd.addView(x, new LinearLayout.LayoutParams(WRAP, WRAP));
        root.addView(hd, new LinearLayout.LayoutParams(MATCH, WRAP));
        View hr = new View(this); hr.setBackgroundColor(LINE);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(MATCH, 1);
        hp.leftMargin = dp(16); hp.rightMargin = dp(16);
        root.addView(hr, hp);

        // 内容少就矮、内容多才限高滚动；以前按 60% 屏高写死，短内容会留出一大片空白
        MaxHeightScrollView sv = new MaxHeightScrollView(this, (int) (sh * 0.52));
        sv.setVerticalScrollBarEnabled(false);
        sv.setPadding(dp(14), dp(10), dp(14), dp(4));
        sv.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));
        root.addView(sv, new LinearLayout.LayoutParams(MATCH, WRAP));

        if (footer != null && footer.length > 0) {
            int n = footer.length;
            if (n == 1) {
                LinearLayout ft = row(null); ft.setGravity(Gravity.CENTER_VERTICAL);
                ft.setPadding(dp(14), dp(6), dp(14), dp(14));
                ft.addView(footer[0], new LinearLayout.LayoutParams(MATCH, WRAP));
                root.addView(ft, new LinearLayout.LayoutParams(MATCH, WRAP));
            } else if (n == 3) {
                LinearLayout f1 = row(null);
                f1.setPadding(dp(14), dp(6), dp(14), dp(2));
                f1.addView(footer[0], new LinearLayout.LayoutParams(MATCH, WRAP));
                root.addView(f1, new LinearLayout.LayoutParams(MATCH, WRAP));
                LinearLayout f2 = row(null); f2.setGravity(Gravity.CENTER_VERTICAL);
                f2.setPadding(dp(14), dp(2), dp(14), dp(14));
                f2.addView(footer[1], lpw()); f2.addView(footer[2], lpw());
                root.addView(f2, new LinearLayout.LayoutParams(MATCH, WRAP));
            } else {
                int rows = (n + 1) / 2;
                for (int r = 0; r < rows; r++) {
                    LinearLayout ft = row(null); ft.setGravity(Gravity.CENTER_VERTICAL);
                    ft.setPadding(dp(14), dp(6), dp(14), r == rows - 1 ? dp(14) : dp(2));
                    int a = r * 2, b = Math.min(n, a + 2);
                    for (int i = a; i < b; i++) ft.addView(footer[i], lpw());
                    if (b - a == 1) ft.addView(new View(this), lpw());
                    root.addView(ft, new LinearLayout.LayoutParams(MATCH, WRAP));
                }
            }
        }
        final AlertDialog d = niceBuilder().setView(root).create();
        d.setCanceledOnTouchOutside(true);
        d.show();
        try {
            android.view.Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(0));
                w.setDimAmount(0.42f);
                android.view.WindowManager.LayoutParams lpw2 = w.getAttributes();
                lpw2.width = wpx;
                lpw2.height = android.view.WindowManager.LayoutParams.WRAP_CONTENT;
                w.setAttributes(lpw2);
            }
        } catch (Throwable ignored) {}
        x.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { try { d.dismiss(); } catch (Throwable ignored) {} }
        });
        // create() 不走 NiceBuilder.show()，这里补上文字配色与整棵视图树玻璃化
        try { attachGlassBackdrop(d); } catch (Throwable ignored) {}
        try { polishContent(d); } catch (Throwable ignored) {}
        try { applyGlobalGlass(root); } catch (Throwable ignored) {}
        return d;
    }

    /** 状态色的小胶囊，结果弹窗头部用它一眼区分成败。 */
    private TextView toneChip(String tone, String txt) {
        int fg = ACCENT, bg = PINK;
        if ("error".equals(tone)) { fg = STATE_ERR; bg = 0xFFFCECF0; }
        else if ("warn".equals(tone)) { fg = 0xFFB87A35; bg = 0xFFFFF2E2; }
        else if ("ok".equals(tone)) { fg = STATE_OK; bg = 0xFFE9F5EE; }
        TextView t = new TextView(this); t.setText(txt); t.setTextSize(11);
        t.setTextColor(fg); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(10), dp(5), dp(10), dp(5));
        GradientDrawable g = new GradientDrawable(); g.setColor(bg); g.setCornerRadius(dp(9));
        t.setBackground(g); return t;
    }
    /**
     * 所有「结果型」弹窗（启动失败 / 登录失败 / 操作结果）统一走这里：
     * 状态色 + 摘要 + 原因 + 建议 + 可展开原文 + 一组操作按钮。
     */
    private void resultDialog(String tone, String ttl, String summary, String reason,
                              String advice, String detail,
                              final Runnable extra, String extraLabel) {
        resultDialog(tone, ttl, summary, reason, advice, detail, extra, extraLabel, null, "");
    }
    private void resultDialog(String tone, String ttl, String summary, String reason,
                              String advice, String detail,
                              final Runnable extra, String extraLabel,
                              final Runnable extra2, String extra2Label) {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        String chip = "error".equals(tone) ? "\u2715  \u5931\u8d25"
                : "warn".equals(tone) ? "\u26a0  \u9700\u8981\u610f"
                : "ok".equals(tone) ? "\u2713  \u5b8c\u6210" : "\u25cf  \u4fe1\u606f";
        body.addView(toneChip(tone, chip), lp(0, 0));
        TextView sm = title(summary, 14, true); sm.setTextColor(TEXT); sm.setSingleLine(false);
        body.addView(sm, lp(0, 10));
        if (reason != null && reason.length() > 0) {
            body.addView(sub("\u539f\u56e0", 10), lp(0, 12));
            LinearLayout rb = new LinearLayout(this); rb.setOrientation(LinearLayout.VERTICAL);
            rb.setPadding(dp(11), dp(9), dp(11), dp(9));
            GradientDrawable rg = new GradientDrawable();
            rg.setColor(SOFT); rg.setCornerRadius(dp(12)); rg.setStroke(1, LINE);
            rb.setBackground(rg);
            TextView rv = sub(reason, 12); rv.setTextColor(TEXT); rv.setSingleLine(false);
            rv.setLineSpacing(2f, 1.12f); rb.addView(rv, lp(0, 0));
            body.addView(rb, lp(0, 4));
        }
        if (advice != null && advice.length() > 0) {
            body.addView(sub("\u5efa\u8bae", 10), lp(0, 12));
            TextView av = sub(advice, 12); av.setTextColor(0xFF6E5962); av.setSingleLine(false);
            av.setLineSpacing(2f, 1.12f); body.addView(av, lp(0, 4));
        }
        if (detail != null && detail.length() > 0) {
            final TextView dv = sub(detail, 11); dv.setTextColor(MUTED);
            dv.setSingleLine(false); dv.setVisibility(View.GONE);
            final TextView toggle = sub("\u25b8  \u5c55\u5f00\u5b98\u65b9\u539f\u6587", 11);
            toggle.setTextColor(ACCENT); toggle.setPadding(0, dp(8), 0, dp(2));
            toggle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean show = dv.getVisibility() == View.GONE;
                    dv.setVisibility(show ? View.VISIBLE : View.GONE);
                    toggle.setText(show ? "\u25be  \u6536\u8d77\u5b98\u65b9\u539f\u6587"
                                        : "\u25b8  \u5c55\u5f00\u5b98\u65b9\u539f\u6587");
                }
            });
            body.addView(toggle, lp(0, 8)); body.addView(dv, lp(0, 2));
        }
        final AlertDialog[] hd = new AlertDialog[1];
        java.util.ArrayList<View> fs = new java.util.ArrayList<View>();
        if (extra != null) {
            fs.add(btn(extraLabel.length() > 0 ? extraLabel : "\u91cd\u8bd5", true,
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
                    try { extra.run(); } catch (Throwable ignored) {}
                }
            }));
        }
        if (extra2 != null) {
            fs.add(btn(extra2Label.length() > 0 ? extra2Label : "\u66f4\u591a", false,
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
                    try { extra2.run(); } catch (Throwable ignored) {}
                }
            }));
        }
        fs.add(btn("\u590d\u5236\u539f\u56e0", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy((reason.length() > 0 ? reason : summary)
                        + (advice.length() > 0 ? "\n\u5efa\u8bae\uff1a" + advice : ""));
                toast("\u5df2\u590d\u5236\u539f\u56e0");
            }
        }));
        fs.add(btn("\u5173\u95ed", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
            }
        }));
        hd[0] = cardDialogTone(tone, ttl,
                "error".equals(tone) ? "\u64cd\u4f5c\u672a\u5b8c\u6210\uff0c\u5df2\u4fdd\u7559\u73b0\u6709\u6570\u636e"
                        : "\u7ed3\u679c\u8be6\u60c5", body, fs.toArray(new View[0]));
    }

    private void logEx(String tag, String level, String msg) {
        try {
            String ts = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale.getDefault())
                    .format(new java.util.Date());
            String out = net.lyu323.unified.LogPulse.feed(ts, level, tag, msg, System.currentTimeMillis());
            if (out.length() == 0) return;
            java.io.File f = new java.io.File(getFilesDir(), "runtime.log");
            java.io.FileOutputStream os = new java.io.FileOutputStream(f, true);
            os.write(out.getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }

    private String readSmallFile(java.io.File f) {
        try {
            java.io.FileInputStream is = new java.io.FileInputStream(f);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Throwable t) { return ""; }
    }

    /** 多隧道「已启动集合」清理：持久化标记 + 附加配置全删。 */
    private void clearActiveChm() {
        sp.edit().remove("chmActiveTunnels").remove("chmExtraConfigs").commit();
        java.io.File[] fs = getFilesDir().listFiles();
        if (fs != null) for (int i = 0; i < fs.length; i++) {
            String nm = fs[i].getName();
            if (nm.startsWith("multi_") && nm.endsWith(".conf")) fs[i].delete();
        }
    }

    /** 日志/通知共用的真实隧道明细：ID、类型、节点、本地、地址、连接、面板状态。 */
    private String cardDetail(Card c) {
        return c.title() + " · " + (c.type.length() > 0 ? c.type.toUpperCase() : "?")
                + " · 节点 " + (c.node.length() > 0 ? c.node : "?")
                + " · 本地 " + (c.extra.length() > 0 ? c.extra : "?")
                + " · 地址 " + (c.domain.length() > 0 ? c.domain : "—")
                + " · 连接 " + (c.conn.length() > 0 ? c.conn : "0")
                + " · 状态 " + (c.official.length() > 0 ? c.official : "未知");
    }
    private String activeDetailLine() {
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<String>();
        try {
            org.json.JSONArray a = new org.json.JSONArray(sp.getString("chmActiveTunnels", "[]"));
            for (int i = 0; i < a.length(); i++) {
                String n = a.optString(i, "");
                if (n.length() > 0) names.add(n);
            }
        } catch (Throwable ignored) {}
        StringBuilder b = new StringBuilder();
        for (String n : names)
            for (int i = 0; i < cards.size(); i++) {
                Card c = cards.get(i);
                if ("CHM".equals(c.src) && c.name.equals(n)) {
                    if (b.length() > 0) b.append("  |  ");
                    b.append(cardDetail(c));
                    break;
                }
            }
        return b.length() > 0 ? b.toString() : "无";
    }


    /** 把真实隧道信息写进前台服务读的 chmlfrp SharedPreferences，通知栏不再是一排 —。 */
    private void pushChmNotifyMeta(java.util.List<Card> list) {
        try {
            SharedPreferences np = getSharedPreferences("chmlfrp", MODE_PRIVATE);
            StringBuilder names = new StringBuilder(), ids = new StringBuilder(),
                    nodes = new StringBuilder(), types = new StringBuilder(),
                    conns = new StringBuilder(), states = new StringBuilder(),
                    addrs = new StringBuilder();
            String first = "";
            org.json.JSONArray metaArr = new org.json.JSONArray();
            for (int i = 0; i < list.size(); i++) {
                Card c = list.get(i);
                if (i > 0) {
                    names.append(" / "); ids.append(" / "); nodes.append(" / ");
                    types.append(" / "); conns.append(" / "); states.append(" / ");
                }
                names.append(c.name.length() > 0 ? c.name : "隧道");
                ids.append(c.id.length() > 0 ? "#" + c.id : "—");
                nodes.append(c.node.length() > 0 ? c.node : "—");
                types.append(c.type.length() > 0 ? c.type.toUpperCase() : "—");
                conns.append(c.conn.length() > 0 ? c.conn : "0");
                states.append(c.official.length() > 0 ? c.official : "未知");
                try {
                    org.json.JSONObject mo = new org.json.JSONObject();
                    mo.put("id", c.id).put("name", c.name).put("src", c.src)
                      .put("node", c.node).put("type", c.type)
                      .put("local", c.extra.split("  \u00b7")[0].trim())
                      .put("domain", c.domain).put("conns", c.conn)
                      .put("official", c.official);
                    metaArr.put(mo);
                } catch (Throwable ignored) {}
                if (c.domain.length() > 0) {
                    if (addrs.length() > 0) addrs.append(" / ");
                    addrs.append(c.domain);
                    if (first.length() == 0) first = c.domain;
                }
            }
            np.edit()
                .putBoolean("notifyFull", true)
                .putInt("notifyDensity", 2)
                .putLong("notifyFields", -1L)
                .putBoolean("notifySpeed", true)
                .putString("tunnelName", names.toString())
                .putString("tunnelId", ids.toString())
                .putString("tunnelNode", nodes.toString())
                .putString("tunnelType", types.toString())
                .putString("tunnelConn", conns.toString())
                .putString("tunnelState", states.toString())
                .putString("customEndpoint", first)
                .putString("tunnelDomain", first)
                .putString("tunnelAddrAll", addrs.toString())
                .putString("activeTunnelMeta", metaArr.toString())
                .commit();
        } catch (Throwable ignored) {}
    }


    /** 静态刷新箭头。 */
    private static final class RefreshIcon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF arc = new android.graphics.RectF();
        private final Path tri = new Path();
        RefreshIcon(Context c) {
            super(c); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f);
            p.setColor(ACCENT); p.setStrokeCap(Paint.Cap.ROUND);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f - 3;
            arc.set(cx - r, cy - r, cx + r, cy + r);
            c.drawArc(arc, -35, 285, false, p);
            double a = Math.toRadians(250);
            float ex = (float) (cx + r * Math.cos(a)), ey = (float) (cy + r * Math.sin(a));
            tri.reset();
            tri.moveTo(ex - 4, ey - 5); tri.lineTo(ex + 4, ey - 1); tri.lineTo(ex - 2, ey + 5);
            c.drawPath(tri, p);
        }
    }
    /** 转圈圈：一段圆弧，靠 RotateAnimation 无限旋转。 */
    private static final class SpinnerIcon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF arc = new android.graphics.RectF();
        SpinnerIcon(Context c) {
            super(c); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.6f);
            p.setColor(ACCENT); p.setStrokeCap(Paint.Cap.ROUND);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f - 3;
            arc.set(cx - r, cy - r, cx + r, cy + r);
            c.drawArc(arc, -90, 250, false, p);
        }
    }

    /** 圆形地球线性图标：淡粉底 + 细线经纬，不用 emoji、不用图片资源。 */
    private static final class GlobeIcon extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF oval = new android.graphics.RectF();
        GlobeIcon(Context c) {
            super(c);
            fill.setStyle(Paint.Style.FILL); fill.setColor(PINK);
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(1.6f);
            line.setColor(ACCENT); line.setStrokeCap(Paint.Cap.ROUND);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) / 2f - 2;
            c.drawCircle(cx, cy, r, fill);
            c.drawCircle(cx, cy, r - 4, line);
            c.drawLine(cx - r + 4, cy, cx + r - 4, cy, line);
            c.drawLine(cx, cy - r + 4, cx, cy + r - 4, line);
            oval.set(cx - (r - 4) * .46f, cy - r + 4, cx + (r - 4) * .46f, cy + r - 4);
            c.drawOval(oval, line);
        }
    }

    // ================================================================ 悬浮 Dock
    /** 玻璃搜索框两端图标：0 放大镜 / 1 麦克风，深色描边、onDraw 零分配。 */
    private static final class GlassIcon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final android.graphics.RectF rf = new android.graphics.RectF();
        private final int type;
        GlassIcon(Context c, int t) {
            super(c); type = t;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f); p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }
        @Override protected void onDraw(Canvas c) {
            p.setColor(TEXT);
            float w = getWidth(), h = getHeight(), cx = w / 2f;
            if (type == 0) {
                c.drawCircle(w * .42f, h * .42f, Math.min(w, h) * .24f, p);
                c.drawLine(w * .60f, h * .60f, w * .82f, h * .82f, p);
            } else {
                rf.set(cx - w * .11f, h * .16f, cx + w * .11f, h * .62f);
                c.drawRoundRect(rf, w * .11f, w * .11f, p);
                path.reset();
                path.moveTo(cx - w * .24f, h * .50f);
                path.quadTo(cx - w * .24f, h * .82f, cx, h * .82f);
                path.quadTo(cx + w * .24f, h * .82f, cx + w * .24f, h * .50f);
                c.drawPath(path, p);
                c.drawLine(cx, h * .82f, cx, h * .92f, p);
                c.drawLine(cx - w * .13f, h * .92f, cx + w * .13f, h * .92f, p);
            }
        }
    }

    private View tabItem(String label, final int idx) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL); v.setGravity(Gravity.CENTER);
        v.setPadding(dp(2), dp(4), dp(2), dp(4));
        v.addView(new TabIcon(this, idx), new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView t = new TextView(this);
        t.setText(label); t.setTextSize(10); t.setGravity(Gravity.CENTER);
        t.setTextColor(NAV_TEXT);
        v.addView(t, lp(0, 2));
        v.setTag(t);
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) {
                if (idx != sel) {
                    x.animate().scaleX(0.90f).scaleY(0.90f).setDuration(90)
                     .withEndAction(new Runnable() {
                         @Override public void run() {
                             x.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
                         }
                     }).start();
                    showPage(idx, true);
                }
            }
        });
        return v;
    }
    private static final class TabIcon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int type; private boolean active;
        TabIcon(Context c, int t) {
            super(c); type = t; p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.2f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        }
        void setActive(boolean a) { active = a; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            p.setColor(active ? ACCENT_DEEP : NAV_TEXT);
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
            path.reset();
            if (type == 0) {
                c.drawRoundRect(w * .18f, h * .20f, w * .82f, h * .44f, 3, 3, p);
                c.drawRoundRect(w * .18f, h * .56f, w * .82f, h * .80f, 3, 3, p);
                c.drawCircle(w * .30f, h * .32f, 1.6f, p);
                c.drawCircle(w * .30f, h * .68f, 1.6f, p);
            } else if (type == 1) {
                path.moveTo(w * .12f, h * .64f); path.lineTo(w * .32f, h * .32f);
                path.lineTo(w * .50f, h * .68f); path.lineTo(w * .68f, h * .28f);
                path.lineTo(w * .88f, h * .56f); c.drawPath(path, p);
            } else if (type == 2) {
                c.drawRoundRect(w * .22f, h * .14f, w * .78f, h * .86f, 3, 3, p);
                c.drawLine(w * .34f, h * .36f, w * .66f, h * .36f, p);
                c.drawLine(w * .34f, h * .52f, w * .66f, h * .52f, p);
                c.drawLine(w * .34f, h * .68f, w * .56f, h * .68f, p);
            } else if (type == 3) {
                c.drawRoundRect(w * .18f, h * .18f, w * .47f, h * .45f, 3, 3, p);
                c.drawRoundRect(w * .53f, h * .18f, w * .82f, h * .45f, 3, 3, p);
                c.drawRoundRect(w * .18f, h * .55f, w * .47f, h * .82f, 3, 3, p);
                c.drawRoundRect(w * .53f, h * .55f, w * .82f, h * .82f, 3, 3, p);
            } else if (type == 4) {
                c.drawCircle(cx, h * .34f, w * .13f, p);
                path.moveTo(w * .22f, h * .82f);
                path.quadTo(w * .22f, h * .56f, cx, h * .56f);
                path.quadTo(w * .78f, h * .56f, w * .78f, h * .82f);
                c.drawPath(path, p);
            } else {
                c.drawCircle(cx, cy, w * .20f, p); c.drawCircle(cx, cy, w * .07f, p);
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI * 2 * k / 8;
                    c.drawLine(cx + (float) Math.cos(a) * w * .27f, cy + (float) Math.sin(a) * w * .27f,
                               cx + (float) Math.cos(a) * w * .37f, cy + (float) Math.sin(a) * w * .37f, p);
                }
            }
        }
    }

    /** 0 待验证 / 1 已验证 / -1 官方已拒绝本地凭据。绝不用「本地有 token」冒充已登录。 */
    private volatile int chmAuthOk = 0;
    private volatile long chmAuthCheckedAt = 0;
    private volatile String chmAuthNote = "";
    private volatile long lastChmReloginAt = 0;
    // v5.5.0：像 ME Frp 一样保持登录——长期访问密钥 + 静默恢复链
    private volatile long lastChmGuardAt = 0L;
    private volatile boolean chmRecovering = false;

    /** 每 10 分钟静默核对；只在真正失效时按优先级自动恢复，绝不自动弹浏览器授权。 */
    private void chmSessionGuard(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - lastChmGuardAt < 600000L) return;
        lastChmGuardAt = now;
        if (token().length() == 0) { chmRecoverSession(); return; }
        try { verifyChmLogin(false); } catch (Throwable ignored) {}
    }

    /** 恢复优先级：长期访问密钥 → 已保存账号密码 → OAuth 续期令牌 → 才提示手动登录。 */
    private void chmRecoverSession() {
        if (chmRecovering) return;
        chmRecovering = true;
        try {
            // v6.5.10：覆盖安装后 sp 里续期令牌可能单独丢失，先从三处保险箱补回来
            if (sp.getString("oauthRefresh", "").length() == 0) {
                String vr = CredVault.restore(this)[1];
                if (vr.length() > 0) {
                    sp.edit().putString("oauthRefresh", vr).commit();
                    logEx("登录", "I", "恢复链已从保险箱补回 refresh_token");
                }
            }
            String key = sp.getString("chmAccessKey", "");
            String cur = token();
            if (key.length() > 8 && !key.equals(cur)) {
                // 自动降级会走 saveLogin → rememberLogin，那里会 remove("oauthRefresh")。
                // 若续期令牌仍然有效，恢复后把它补回来，否则一次误判就永久失去静默续期能力。
                String keepRefresh = sp.getString("oauthRefresh", "");
                long keepExp = sp.getLong("oauthExpiresAt", 0);
                saveLogin(key, "accesskey");
                if (keepRefresh.length() > 0) {
                    sp.edit().putString("oauthRefresh", keepRefresh)
                            .putLong("oauthExpiresAt", keepExp).commit();
                    CredVault.merge(UnifiedActivity.this, null, keepRefresh, null, null, keepExp);
                }
                chmAuthOk = 0;
                chmAuthNote = "已用长期访问密钥自动恢复，正在核对资料";
                logDiag("I", "登录", "登录态由长期访问密钥自动恢复",
                        "凭据 " + key.length() + " 位，只存本机",
                        "无需重新授权；账号资料与隧道列表会自动刷新");
                afterLogin(); verifyChmLogin(true);
                return;
            }
            if (chmPwdSaved() && System.currentTimeMillis() - lastChmReloginAt > 60000L) {
                chmAuthOk = 0;
                chmAuthNote = "凭据失效，正在用已保存密码静默重登";
                chmAutoRelogin();
                return;
            }
            if (sp.getString("oauthRefresh", "").length() > 0) {
                chmAuthOk = 0;
                chmAuthNote = "凭据失效，正在用续期令牌静默恢复";
                renewToken(false);
                return;
            }
            chmAuthOk = -1;
            chmAuthNote = "凭据已失效，本机没有可自动恢复的长期密钥 / 密码 / 续期令牌";
            logDiag("W", "登录", "自动恢复链已走完，需要本人重新登录",
                    chmAuthNote, "到「我的 → 账户访问密钥」粘贴官网长期密钥，或走官网安全验证登录");
            runOnUiThread(new Runnable() { @Override public void run() {
                try { refreshInfo(); } catch (Throwable ignored) {}
                try { renderUser(); } catch (Throwable ignored) {}
            }});
        } finally { chmRecovering = false; }
    }

    /** 粘贴官网「账户访问密钥」作为长期凭据，掉线自动恢复，不再反复 OAuth。 */
    private void chmAccessKeyDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(10), dp(18), dp(4));
        box.addView(sub("在轻爪账号官网 / 用户中心复制「账户访问密钥」，粘贴后长期保持登录；凭据只存本机。", 11), lp(0, 0));
        final EditText e = new EditText(this);
        e.setHint("eyJ… 长期访问密钥"); e.setText(sp.getString("chmAccessKey", ""));
        e.setTextSize(13); e.setTextColor(TEXT);
        e.setPadding(dp(12), dp(9), dp(12), dp(9));
        e.setBackground(editBg()); box.addView(e, lp(0, 10));
        niceBuilder().setTitle("长期访问密钥 · 保持登录").setView(box)
            .setPositiveButton("保存并保持登录", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String k = e.getText().toString().trim();
                    if (k.length() < 8) { toast("密钥太短"); return; }
                    sp.edit().putString("chmAccessKey", k).commit();
                    saveLogin(k, "accesskey");
                    chmAuthOk = 0; chmAuthNote = "长期密钥已写入，正在向官方核对";
                    logDiag("I", "登录", "已启用长期访问密钥",
                            "密钥 " + k.length() + " 位，仅存本机",
                            "以后凭据失效会自动用本密钥恢复，无需再打开浏览器授权");
                    afterLogin(); verifyChmLogin(true); renderSecurity();
                    toast("已启用长期登录");
                }
            })
            .setNeutralButton("复制当前", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String k = sp.getString("chmAccessKey", "");
                    if (k.length() == 0) { toast("还没有长期密钥"); return; }
                    copy(k); toast("已复制");
                }
            }).setNegativeButton("取消", null).show();
    }

    /**
     * 冷启动/删后台重进后主动向官方核对一次凭据：
     * 有效就补齐账号资料，明确失效就标记「凭据已失效」并给重新登录入口；
     * 网络异常只记「待验证」，绝不误清 token、绝不假装已登录。
     */
    private void verifyChmLogin(final boolean manual) {
        final String t = token();
        if (t.length() == 0) { chmAuthOk = 0; return; }
        long now = System.currentTimeMillis();
        if (!manual && now - chmAuthCheckedAt < 60000L) return;
        chmAuthCheckedAt = now;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String r = net.lyu323.unified.chm.Net.request(
                            net.lyu323.unified.chm.Net.API + "userinfo", t, null);
                    org.json.JSONObject o = objOf(r);
                    int code = o == null ? 200 : o.optInt("code", 200);
                    String msg = o == null ? "" : o.optString("message", "");
                    // 只看官方 msg，不扫整个响应体：正常 /userinfo 里也可能出现
                    // "token" / "expired" 之类的业务字段，扫全包会把有效登录误判成失效。
                    String low = msg.toLowerCase(java.util.Locale.US);
                    boolean denied = code == 401 || code == 403
                            || low.contains("\u672a\u767b\u5f55") || low.contains("\u672a\u6388\u6743")
                            || low.contains("unauthorized") || low.contains("invalid_grant")
                            || low.contains("token") && (low.contains("invalid")
                                || low.contains("expired") || low.contains("\u65e0\u6548"));
                    if (denied) {
                        chmAuthOk = 0;
                        chmAuthNote = "官方返回 " + code + (msg.length() > 0 ? " · " + msg : "")
                                + "，正在静默续期";
                        // v6.5.10：优先走 refresh，别让 chmRecoverSession 拿旧长期密钥
                        // 覆盖刚写入的 OAuth 会话（覆盖安装后最容易踩这一脚）。
                        if (sp.getString("oauthRefresh", "").length() > 0) renewToken(false);
                        else chmRecoverSession();
                    } else {
                        parseUser(r);
                        boolean got = userFields.size() > 0 || userTitle.length() > 0;
                        chmAuthOk = got ? 1 : 0;
                        chmAuthNote = got ? "官方 /userinfo 已返回账号资料"
                                : "官方响应未含账号资料字段，保留待验证";
                        if (got) logDiag("I", "登录", "登录态已核对通过 · 账号资料已补齐",
                                "官方 /userinfo 返回 " + userFields.size() + " 个字段",
                                "无需重新授权；本机隧道、站点、置顶与日志保持不变");
                    }
                } catch (final Throwable e) {
                    String m = String.valueOf(e.getMessage());
                    boolean auth = m.contains("401") || m.contains("403")
                            || m.toLowerCase().contains("unauthorized");
                    if (auth) {
                        chmAuthOk = 0;
                        chmAuthNote = "官方拒绝凭据，正在静默续期：" + m;
                        if (sp.getString("oauthRefresh", "").length() > 0) renewToken(false);
                        else chmRecoverSession();
                    } else {
                        chmAuthOk = auth ? -1 : 0;
                        chmAuthNote = auth ? "官方拒绝该凭据：" + m : "网络异常，暂无法核对：" + m;
                        logDiag(auth ? "W" : "I", "登录",
                                auth ? "访问密钥已被官方拒绝" : "登录态暂未核对（网络异常）",
                                chmAuthNote, auth ? "请重新登录；本机数据不会被清除"
                                                  : "联网后会自动重试，不会因为一次网络失败清掉登录态");
                    }
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        try { refreshInfo(); } catch (Throwable ignored) {}
                        try { renderUser(); } catch (Throwable ignored) {}
                    }
                });
            }
        }, "chm-auth-verify").start();
    }

    // ================================================================ 账号 / 刷新
    private void refreshInfo() {
        try {
            String t = token();
            if (accV != null) accV.setText(t.length() > 0 ? "\u5df2\u767b\u5f55 \u00b7 " + mask(t) : "\u672a\u767b\u5f55");
            if (cfgV != null) cfgV.setText(configText());
            if (stateV != null) stateV.setText(stateText());
        } catch (Throwable ignored) {}
    }
    private String mask(String t) {
        if (t.length() <= 8) return "****";
        return t.substring(0, 4) + "\u2026" + t.substring(t.length() - 4);
    }
    private void logout() {
        onUserLogout();
        sp.edit().remove("token").remove("oauthRefresh").remove("oauthState")
                .remove("oauthVerifier").remove("chmAccessKey").commit();
        getSharedPreferences("chmlfrp", MODE_PRIVATE).edit().remove("token").commit();
        userTitle = ""; userMail = ""; userFields.clear();
        mefUserTitle = ""; mefUserMail = ""; mefUserFields.clear();
        cards.clear(); nodes.clear();
        net.lyu323.unified.mef.MefStore.clearAll(UnifiedActivity.this);
        try { startService(new Intent(this, net.lyu323.unified.mef.MefService.class)
                .setAction(net.lyu323.unified.mef.MefService.ACTION_STOP)); } catch (Throwable ignored) {}
        refreshInfo(); renderUser(); renderSecurity(); renderTunnelCards(); renderNodeCards();
        toast("\u5df2\u9000\u51fa\u767b\u5f55");
    }
    private void loginDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(20), dp(8), dp(20), dp(8));

        // 标题区收进自定义布局：字号、字重、说明与分隔线完全可控，不再吃系统 Title 的样式
        TextView h = title("账号登录", 19, true);
        h.setTextColor(ACCENT_DEEP);
        h.setIncludeFontPadding(false);
        b.addView(h, lp(0, 2));
        TextView note = sub("令牌只保存在本机，不会上传；选一种方式完成登录。", 11);
        note.setLineSpacing(dp(2), 1f);
        b.addView(note, lp(0, 6));
        b.addView(loginHair(12), new LinearLayout.LayoutParams(MATCH, 1));

        b.addView(loginGroupLabel("CHM · 轻爪账号 / ChmlFrp", ENGINE_CHM, "3 种方式"), lp(0, 14));
        b.addView(loginPrimary("轻爪 OAuth 永久登录", "已审核通过客户端 · PKCE 授权一次，refresh 自动续期长期在线",
                new View.OnClickListener() {
            @Override public void onClick(View v) { startOAuth(); }
        }), lp(0, 8));
        b.addView(loginPrimary("官网登录（含安全验证）", "开了邮箱验证码 / WebAuthn 安全密钥就走这个",
                new View.OnClickListener() {
            @Override public void onClick(View v) { chmSecurityLoginDialog(); }
        }), lp(0, 8));
        b.addView(loginSoftRow(new String[]{"账号密码登录", "OAuth 授权"}, new View.OnClickListener[]{
            new View.OnClickListener() { @Override public void onClick(View v) { chmPasswordLoginDialog(); } },
            new View.OnClickListener() { @Override public void onClick(View v) { startOAuth(); } }
        }), lp(0, 8));
        b.addView(loginSoftRow(new String[]{"轻爪账号官网", "粘贴令牌"}, new View.OnClickListener[]{
            new View.OnClickListener() { @Override public void onClick(View v) { openQzhua(); } },
            new View.OnClickListener() { @Override public void onClick(View v) { pasteTokenDialog(); } }
        }), lp(0, 8));
        b.addView(loginSoftRow(new String[]{"打开 ChmlFrp 官网"}, new View.OnClickListener[]{
            new View.OnClickListener() { @Override public void onClick(View v) { openPanel(); } }
        }), lp(0, 8));

        b.addView(loginHair(14), new LinearLayout.LayoutParams(MATCH, 1));
        b.addView(loginGroupLabel("MEF · ME Frp 官方登录", ENGINE_MEF, "1 种方式"), lp(0, 14));
        b.addView(loginPrimary("OAuth 式浏览器授权登录", "官网完成人机验证与通行密钥，复制密钥回 App 自动识别",
                new View.OnClickListener() {
            @Override public void onClick(View v) { startMefBrowserAuth(); }
        }), lp(0, 8));
        b.addView(loginSoftRow(new String[]{"登录方式", "工具箱"}, new View.OnClickListener[]{
            new View.OnClickListener() { @Override public void onClick(View v) { mefLoginMethodsDialog(); } },
            new View.OnClickListener() { @Override public void onClick(View v) { mefToolboxDialog(); } }
        }), lp(0, 8));
        b.addView(loginSoftRow(new String[]{"管理面板", "API 文档"}, new View.OnClickListener[]{
            new View.OnClickListener() { @Override public void onClick(View v) { openUrl(net.lyu323.unified.mef.MefApi.PANEL); } },
            new View.OnClickListener() { @Override public void onClick(View v) { openUrl(net.lyu323.unified.mef.MefApi.API_DOC); } }
        }), lp(0, 8));

        b.addView(loginHair(14), new LinearLayout.LayoutParams(MATCH, 1));
        b.addView(loginGroupLabel("QQ · QQ 互联", 0xFF12B7F5, "官方 SDK"), lp(0, 14));
        b.addView(loginPrimary("QQ 授权登录", "官方 SDK 拉起手Q 授权，完成即回到 App 写入 openid / unionid",
                new View.OnClickListener() {
            @Override public void onClick(View v) { qqLogin(); }
        }), lp(0, 8));
        b.addView(loginSoftRow(new String[]{"SDK 信息", "退出 QQ"}, new View.OnClickListener[]{
            new View.OnClickListener() { @Override public void onClick(View v) { qqSdkInfo(); } },
            new View.OnClickListener() { @Override public void onClick(View v) { qqLogout(); } }
        }), lp(0, 8));

        b.addView(loginHair(12), new LinearLayout.LayoutParams(MATCH, 1));
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.END);
        foot.setPadding(0, dp(8), dp(2), dp(2));
        final TextView cancel = new TextView(this);
        cancel.setText("取消"); cancel.setTextSize(13);
        cancel.setTypeface(Typeface.DEFAULT_BOLD);
        cancel.setTextColor(ACCENT);
        cancel.setPadding(dp(18), dp(8), dp(6), dp(8));
        GradientDrawable cg = new GradientDrawable();
        cg.setColor(net.lyu323.unified.Theme.alpha(ACCENT, 0x14));
        cg.setCornerRadius(dp(11));
        cancel.setBackground(cg);
        foot.addView(cancel);
        b.addView(foot, new LinearLayout.LayoutParams(MATCH, WRAP));

        final AlertDialog dlg = niceBuilder().setView(mefScroll(b, 540)).show();
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { try { dlg.dismiss(); } catch (Throwable ignored) {} }
        });
        loginDlg = dlg;
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) { loginDlg = null; }
        });
    }

    /** 极淡渐隐分隔线：比 1px 实线更贴玻璃，不抢层级。 */
    private View loginHair(int topDp) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{net.lyu323.unified.Theme.alpha(LINE, 0x00),
                          net.lyu323.unified.Theme.alpha(LINE, 0x90),
                          net.lyu323.unified.Theme.alpha(LINE, 0x00)});
        v.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, 1);
        p.topMargin = dp(topDp);
        v.setLayoutParams(p);
        return v;
    }

    /** 分组头：引擎色徽标 + 标题 + 右侧淡计数，和三引擎分色呼应。 */
    private View loginGroupLabel(String s, int color, String tail) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        int sep = s.indexOf(" \u00b7 ");
        String badgeTxt = sep > 0 ? s.substring(0, sep).trim() : "APP";
        String titleTxt = sep > 0 ? s.substring(sep + 3) : s;
        TextView badge = new TextView(this);
        badge.setText(badgeTxt);
        badge.setTextSize(9); badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(Color.WHITE); badge.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color); bg.setCornerRadius(dp(6));
        badge.setBackground(bg);
        badge.setPadding(dp(6), dp(3), dp(6), dp(3));
        r.addView(badge, new LinearLayout.LayoutParams(WRAP, WRAP));
        TextView t = sub(titleTxt, 11);
        t.setTextColor(color); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(9), 0, 0, 0);
        r.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView tailV = sub(tail, 10);
        tailV.setTextColor(net.lyu323.unified.Theme.alpha(MUTED, 0x90));
        r.addView(tailV, new LinearLayout.LayoutParams(WRAP, WRAP));
        return r;
    }

    /** 主登录方式：细边玻璃卡 + 顶部高光 + 圆形箭头 + 按压缩放反馈。 */
    private View loginPrimary(String name, String desc, View.OnClickListener l) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(15), dp(13), dp(13), dp(13));
        int lm = net.lyu323.unified.Theme.navMaterial(this);
        if (lm != 0) {
            c.setBackground(glassDrawable(this, 16f, lm == 2,
                    (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(this) / 100f), 18));
        } else {
            GradientDrawable g = new GradientDrawable();
            g.setColor(CARD); g.setCornerRadius(dp(16));
            g.setStroke(1, net.lyu323.unified.Theme.alpha(LINE, 0xB0));
            c.setBackground(g);
        }
        LinearLayout h = row(null); h.setGravity(Gravity.CENTER_VERTICAL);
        TextView n = title(name, 14, true); n.setTextColor(ACCENT_DEEP);
        n.setIncludeFontPadding(false);
        h.addView(n, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView go = sub("›", 16);
        go.setTextColor(net.lyu323.unified.Theme.alpha(ACCENT, 0xD0));
        go.setIncludeFontPadding(false); go.setGravity(Gravity.CENTER);
        GradientDrawable gb = new GradientDrawable();
        gb.setColor(net.lyu323.unified.Theme.alpha(ACCENT, 0x20));
        gb.setCornerRadius(dp(11));
        go.setBackground(gb);
        h.addView(go, new LinearLayout.LayoutParams(dp(22), dp(22)));
        c.addView(h, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView d = sub(desc, 10);
        d.setSingleLine(false); d.setLineSpacing(dp(3), 1f);
        d.setTextColor(net.lyu323.unified.Theme.alpha(MUTED, 0xE0));
        c.addView(d, lp(0, 6));
        c.setClickable(true); c.setOnClickListener(l);
        loginPress(c);
        return c;
    }

    /** 次要操作统一胶囊：固定 38dp 高、细边淡底、两列等宽且左右留白对称。 */
    private View loginSoftRow(String[] names, View.OnClickListener[] acts) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < names.length; i++) {
            TextView t = new TextView(this);
            t.setText(names[i]); t.setTextSize(12);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(ACCENT);
            t.setGravity(Gravity.CENTER); t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(dp(6), dp(9), dp(6), dp(9));
            int lm = net.lyu323.unified.Theme.navMaterial(this);
            if (lm != 0) t.setBackground(loginSoftGlass(this, lm == 2));
            else {
                GradientDrawable g = new GradientDrawable();
                g.setColor(SOFT); g.setCornerRadius(dp(13));
                g.setStroke(1, net.lyu323.unified.Theme.alpha(LINE, 0x70));
                t.setBackground(g);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(38), 1);
            if (i > 0) p.leftMargin = dp(8);
            r.addView(t, p);
            t.setOnClickListener(acts[i]);
            loginPress(t);
        }
        return r;
    }

    /** 次要胶囊的轻玻璃：1px 淡边 + 顶部高光，和主方式卡的 2px 轮廓拉开层级。 */
    private static Drawable loginSoftGlass(Context c, boolean glow) {
        boolean dark = net.lyu323.unified.Theme.of(c).darkSkin;
        int tint = dark ? 0xFF1C222B : 0xFFE9ECF1;
        int edge = dark ? 0xFFDDE6F4 : 0xFF8592A6;
        int a = (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(c) / 100f);
        GradientDrawable body = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{net.lyu323.unified.Theme.alpha(tint, Math.min(255, a + 6)),
                          net.lyu323.unified.Theme.alpha(tint, Math.max(0, a - 4))});
        body.setCornerRadius(gdp(c, 13));
        body.setStroke(1, net.lyu323.unified.Theme.alpha(edge, 0x70));
        GradientDrawable hi = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{net.lyu323.unified.Theme.alpha(0xFFFFFFFF, 0x3A),
                          net.lyu323.unified.Theme.alpha(0xFFFFFFFF, 0)});
        hi.setCornerRadius(gdp(c, 11));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{body, hi});
        ld.setLayerInset(1, 2, 2, 2, gdp(c, 8));
        return ld;
    }

    /** 轻按反馈：v6.7.1 改阻尼弹簧回弹，与底栏同一层级规范，不碰业务逻辑。 */
    private void loginPress(final View v) {
        final net.lyu323.unified.ui.LiquidGlass.Spring sp =
                new net.lyu323.unified.ui.LiquidGlass.Spring(
                        net.lyu323.unified.ui.LiquidGlass.SPRING_STIFFNESS,
                        net.lyu323.unified.ui.LiquidGlass.SPRING_DAMPING,
                        new net.lyu323.unified.ui.LiquidGlass.OnUpdate() {
            @Override public void onUpdate(float p) {
                float s = 1f - 0.03f * p;
                v.setScaleX(s); v.setScaleY(s);
            }
        });
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View x, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) sp.to(1f);
                else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                        || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) sp.to(0f);
                return false;
            }
        });
    }

    /** v5.4.0：官网「欢迎登录 → 安全验证」的标准闭环。 */
    private void chmSecurityLoginDialog() {
        chmAuthPending = true;
        chmAuthPendingAt = System.currentTimeMillis();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(8), dp(18), dp(4));
        TextView h = title("官网登录（含安全验证）", 14, true);
        box.addView(h, lp(0, 0));
        TextView d = sub("官网登录页先用账号密码，开启双重验证后会进入「安全验证」：\n"
                + "· 邮箱验证码：发送验证码到你的邮箱\n"
                + "· WebAuthn 安全密钥：指纹、面容或物理密钥\n"
                + "完成验证后，在账号中心复制登录令牌（usertoken），回到本 App 会自动识别。",
                11);
        d.setSingleLine(false); d.setLineSpacing(dp(3), 1f);
        box.addView(d, lp(0, 10));
        box.addView(hair(10));
        box.addView(sub("安全验证由官网页面完成，App 不代填验证码、不读取你的邮箱。", 10), lp(0, 6));
        box.addView(btn("打开轻爪账号官网", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                openUrl(net.lyu323.unified.chm.Net.ACCOUNT_LOGIN);
                toast("完成安全验证后复制登录令牌，回到 App 自动识别");
            }
        }), lp(0, 10));
        LinearLayout r = row(null);
        r.addView(btn("识别剪贴板令牌", false, new View.OnClickListener() {
            @Override public void onClick(View v) { checkChmClipboard(true); }
        }), lpw());
        r.addView(btn("粘贴令牌", false, new View.OnClickListener() {
            @Override public void onClick(View v) { pasteTokenDialog(); }
        }), lpw());
        box.addView(r, new LinearLayout.LayoutParams(MATCH, WRAP));
        box.addView(btn("改用 OAuth 授权登录", false, new View.OnClickListener() {
            @Override public void onClick(View v) { startOAuth(); }
        }), lp(0, 5));
        niceBuilder().setTitle("官网安全验证登录").setView(mefScroll(box, 420))
                .setNegativeButton("取消", null).show();
        logDiag("I", "登录", "开始官网安全验证登录",
                "官网登录页承担账号密码与安全验证（邮箱验证码 / WebAuthn 安全密钥）",
                "完成后复制 usertoken 回 App 自动识别；App 不代填验证码");
    }

    /** 从剪贴板识别 CHM 登录令牌：只在官网安全验证等待中或用户主动点按钮时触发。 */
    private void checkChmClipboard(boolean manual) {
        if (!manual && (!chmAuthPending
                || System.currentTimeMillis() - chmAuthPendingAt > 10 * 60 * 1000L)) return;
        String text = "";
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0)
                text = String.valueOf(cm.getPrimaryClip().getItemAt(0).getText());
        } catch (Throwable t) { text = ""; }
        String t = text == null ? "" : text.trim();
        int i = t.toLowerCase(java.util.Locale.US).indexOf("usertoken");
        if (i >= 0) {
            int eq = t.indexOf('=', i);
            if (eq >= 0) t = t.substring(eq + 1).trim();
        }
        int sp0 = t.indexOf(' ');
        if (sp0 > 0) t = t.substring(0, sp0);
        final String token = t.replace("\"", "").replace("'", "").trim();
        if (token.length() < 8) {
            if (manual) toast("剪贴板里没识别到登录令牌，请先在账号中心复制 usertoken");
            return;
        }
        chmAuthPending = false;
        niceBuilder().setTitle("识别到 CHM 登录令牌")
                .setMessage("来源：剪贴板（" + token.length() + " 位，已隐藏）\n\n确认后写入本机并刷新账号与隧道。")
                .setPositiveButton("完成登录", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                saveLogin(token, "security");
                dismissLogin(); refreshInfo(); afterLogin(); verifyChmLogin(true);
                logDiag("I", "登录", "官网安全验证登录完成（剪贴板令牌）",
                        "usertoken 已写入保险箱 · " + token.length() + " 位",
                        "凭据只存本机，不再需要手动粘贴");
                toast("登录成功，正在同步账号资料");
            }
        }).setNegativeButton("取消", null).show();
    }

    /** 登录成功后（含 OAuth 浏览器回调）把「账号登录」自动关掉。 */
    private void dismissLogin() {
        try { if (loginDlg != null && loginDlg.isShowing()) loginDlg.dismiss(); }
        catch (Throwable ignored) {}
        loginDlg = null;
    }
    private void pasteTokenDialog() {
        final EditText e = new EditText(this);
        e.setHint("粘贴令牌"); e.setPadding(dp(14), dp(12), dp(14), dp(12));
        niceBuilder().setTitle("\u7c98\u8d34\u4ee4\u724c").setView(e)
            .setPositiveButton("\u4fdd\u5b58", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String t = e.getText().toString().trim();
                    if (t.length() < 8) { toast("\u4ee4\u724c\u592a\u77ed"); return; }
                    saveLogin(t); dismissLogin(); refreshInfo(); afterLogin(); toast("\u5df2\u4fdd\u5b58\u4ee4\u724c");
                }
            }).setNegativeButton("\u53d6\u6d88", null).show();
    }


    private void openPanel() {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://panel.chmlfrp.net/"))); }
        catch (Throwable t) { toast("\u65e0\u6cd5\u6253\u5f00\u6d4f\u89c8\u5668"); }
    }
    private void openQzhua() {
        try { startActivity(new Intent(Intent.ACTION_VIEW,
                Uri.parse(net.lyu323.unified.chm.Net.ACCOUNT_SITE))); }
        catch (Throwable t) { toast("\u65e0\u6cd5\u6253\u5f00\u6d4f\u89c8\u5668"); }
    }

    /** 官方 v2 /login 的账号密码登录：用户名或邮箱 + 密码，换取长期 usertoken。 */
    private void chmPasswordLoginDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(10), dp(18), dp(4));
        box.addView(sub("\u8f7b\u722a\u8d26\u53f7 / ChmlFrp \u8d26\u53f7\uff0c\u5bc6\u7801\u53ea\u5b58\u672c\u673a\u7528\u4e8e\u6389\u7ebf\u540e\u81ea\u52a8\u91cd\u767b\u3002", 11), lp(0, 0));
        final EditText u = new EditText(this);
        u.setHint("\u7528\u6237\u540d\u6216\u90ae\u7bb1"); u.setText(sp.getString("chmLoginUser", ""));
        u.setTextSize(14); u.setTextColor(TEXT); u.setPadding(dp(12), dp(10), dp(12), dp(10));
        u.setBackground(editBg()); box.addView(u, lp(0, 10));
        final EditText pw = new EditText(this);
        pw.setHint("\u5bc6\u7801"); pw.setText(sp.getString("chmLoginPass", ""));
        pw.setTextSize(14); pw.setTextColor(TEXT); pw.setPadding(dp(12), dp(10), dp(12), dp(10));
        pw.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pw.setBackground(editBg()); box.addView(pw, lp(0, 8));
        final android.widget.CheckBox keep = new android.widget.CheckBox(this);
        keep.setText("\u4fdd\u5b58\u5bc6\u7801\uff0c\u4ee5\u4fbf\u6389\u7ebf\u540e\u81ea\u52a8\u6062\u590d\u767b\u5f55");
        keep.setTextSize(12); keep.setTextColor(TEXT); keep.setChecked(true);
        box.addView(keep, lp(0, 6));
        niceBuilder().setTitle("\u8d26\u53f7\u5bc6\u7801\u767b\u5f55").setView(box)
                .setPositiveButton("\u767b\u5f55", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        String uu = u.getText().toString().trim(), pp = pw.getText().toString();
                        if (uu.length() == 0 || pp.length() == 0) { toast("\u8bf7\u586b\u5199\u8d26\u53f7\u4e0e\u5bc6\u7801"); return; }
                        chmDoPasswordLogin(uu, pp, keep.isChecked(), true);
                    }
                }).setNegativeButton("\u53d6\u6d88", null).show();
    }

    private boolean chmPwdSaved() {
        return sp.getString("chmLoginUser", "").length() > 0
                && sp.getString("chmLoginPass", "").length() > 0;
    }
    private void chmDoPasswordLogin(final String user, final String pass,
                                    final boolean keep, final boolean manual) {
        if (manual) toast("\u6b63\u5728\u5411\u5b98\u65b9 /login \u6821\u9a8c\u8d26\u53f7\u5bc6\u7801…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String body = net.lyu323.unified.chm.Net.passwordLogin(user, pass);
                    final String tk = net.lyu323.unified.chm.Net.userTokenOf(body);
                    runOnUiThread(new Runnable() { @Override public void run() {
                        sp.edit().putString("chmLoginUser", user)
                                .putString("chmLoginPass", keep ? pass : "").commit();
                        saveLogin(tk, "password");
                        chmAuthOk = 0; chmAuthNote = "\u5bc6\u7801\u767b\u5f55\u6210\u529f\uff0c\u6b63\u5728\u5411\u5b98\u65b9\u6838\u5bf9\u8d44\u6599";
                        dismissLogin(); refreshInfo(); afterLogin(); verifyChmLogin(true);
                        logDiag("I", "\u767b\u5f55", "\u8d26\u53f7\u5bc6\u7801\u767b\u5f55\u6210\u529f\uff08\u5b98\u65b9 /login\uff09",
                                "usertoken \u5df2\u5199\u5165\u4fdd\u9669\u7bb1 · \u8d26\u53f7 " + user,
                                keep ? "\u5df2\u4fdd\u5b58\u5bc6\u7801\uff0c\u4ee5\u540e\u6389\u7ebf\u4f1a\u81ea\u52a8\u91cd\u767b"
                                     : "\u672a\u4fdd\u5b58\u5bc6\u7801\uff0c\u6389\u7ebf\u540e\u9700\u624b\u52a8\u91cd\u65b0\u767b\u5f55");
                        if (manual) toast("\u767b\u5f55\u6210\u529f\uff0c\u6b63\u5728\u540c\u6b65\u8d26\u53f7\u8d44\u6599");
                    }});
                } catch (final Throwable e) {
                    final String m = String.valueOf(e.getMessage());
                    runOnUiThread(new Runnable() { @Override public void run() {
                        logEx("\u767b\u5f55", "E", "\u8d26\u53f7\u5bc6\u7801\u767b\u5f55\u5931\u8d25\uff1a" + m);
                        if (manual) {
                            if (net.lyu323.unified.chm.Net.needsSecurityCheck(m)) {
                                logEx("登录", "I", "账号密码已通过，官网要求安全验证 · "
                                        + net.lyu323.unified.chm.Net.securityHint(m));
                                chmSecurityLoginDialog();
                                return;
                            }
                            boolean formIssue = m.contains("415") || m.contains("Unsupported Media")
                                    || m.contains("403") || m.contains("Request denied")
                                    || m.contains("404") || m.contains("405")
                                    || m.contains("4 \u79cd\u63d0\u4ea4\u65b9\u5f0f");
                            resultDialog("error", "\u767b\u5f55\u5931\u8d25",
                                    formIssue ? "\u5b98\u65b9\u767b\u5f55\u63a5\u53e3\u672a\u63a5\u53d7\u8fd9\u6b21\u8bf7\u6c42"
                                              : "\u8d26\u53f7\u5bc6\u7801\u672a\u88ab\u5b98\u65b9\u63a5\u53d7",
                                    net.lyu323.unified.chm.Net.friendlyLoginError(m),
                                    formIssue
                                        ? "\u672c\u7248\u5df2\u81ea\u52a8\u6309 JSON / URL \u53c2\u6570 / \u8868\u5355\u56db\u79cd\u65b9\u5f0f\u91cd\u8bd5\uff0c\u65e0\u9700\u624b\u52a8\u8c03\u8bbe\u7f6e\u3002\u4ecd\u5931\u8d25\u65f6\u76f4\u63a5\u7528\u4e0b\u65b9\u7684 OAuth \u6388\u6743\u6216\u7c98\u8d34\u957f\u671f\u4ee4\u724c\uff0c\u672c\u673a\u6570\u636e\u4e0d\u53d7\u5f71\u54cd\u3002"
                                        : "确认账号密码无误；若官网开启了安全验证（邮箱验证码 / WebAuthn 安全密钥），"
                                          + "请用「官网登录（含安全验证）」完成验证，或改用 OAuth 授权、粘贴长期令牌。",
                                    m,
                                    new Runnable() { @Override public void run() { chmSecurityLoginDialog(); } },
                                    "官网安全验证登录",
                                    new Runnable() { @Override public void run() { pasteTokenDialog(); } },
                                    "\u7c98\u8d34\u957f\u671f\u4ee4\u724c");
                        } else {
                            boolean sec = net.lyu323.unified.chm.Net.needsSecurityCheck(m);
                            chmAuthOk = -1;
                            chmAuthNote = sec ? "官网要求安全验证（邮箱验证码 / WebAuthn 安全密钥），"
                                    + "请到「账号登录 → 官网登录（含安全验证）」完成"
                                    : "密码自动重登失败："
                                        + net.lyu323.unified.chm.Net.friendlyLoginError(m);
                            renderUser();
                        }
                    }});
                }
            }
        }, "chm-pwd-login").start();
    }
    /** 官方明确拒绝凭据时，优先用已保存的账号密码静默换令牌，不再等用户手动重登。 */
    private void chmAutoRelogin() {
        if (!chmPwdSaved()) return;
        final String u = sp.getString("chmLoginUser", ""), p = sp.getString("chmLoginPass", "");
        if (System.currentTimeMillis() - lastChmReloginAt < 60000L) return;
        lastChmReloginAt = System.currentTimeMillis();
        logDiag("I", "\u767b\u5f55", "\u68c0\u6d4b\u5230\u5b98\u65b9\u62d2\u7edd\u51ed\u636e\uff0c\u5c1d\u8bd5\u8d26\u53f7\u5bc6\u7801\u9759\u9ed8\u91cd\u767b",
                "本地已保存轻爪账号密码", "\u6210\u529f\u540e\u81ea\u52a8\u91cd\u65b0\u62c9\u53d6\u8d44\u6599\u4e0e\u96a7\u9053\u5217\u8868\uff0c\u672c\u673a\u6570\u636e\u4e0d\u53d7\u5f71\u54cd");
        chmDoPasswordLogin(u, p, true, false);
    }

    // ================================================================ 检查更新 / 联系作者
    private void checkUpdate() {
        toast("\u6b63\u5728\u68c0\u67e5\u2026");
        try {
            net.lyu323.unified.chm.UpdateChecker.checkAsync(new net.lyu323.unified.chm.UpdateChecker.Callback() {
                @Override public void done(final net.lyu323.unified.chm.UpdateChecker.Info info) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (info == null || !info.ok) {
                                toast("\u68c0\u67e5\u5931\u8d25\uff1a" + (info == null ? "\u65e0\u54cd\u5e94" : info.error)); return;
                            }
                            String msg = "\u5f53\u524d\u7248\u672c " + info.current + "\n\u6700\u65b0\u7248\u672c " + info.tag
                                + (info.newer ? "\n\u6709\u65b0\u7248\u53ef\u7528" : "\n\u5df2\u662f\u6700\u65b0");
                            niceBuilder().setTitle("\u68c0\u67e5\u66f4\u65b0").setMessage(msg)
                                .setPositiveButton("\u6253\u5f00\u4e0b\u8f7d\u9875", new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d, int w) {
                                        try {
                                            String u = info.htmlUrl.length() > 0 ? info.htmlUrl : net.lyu323.unified.chm.UpdateChecker.LATEST_URL;
                                            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
                                        } catch (Throwable t) { toast("\u65e0\u6cd5\u6253\u5f00\u6d4f\u89c8\u5668"); }
                                    }
                                }).setNegativeButton("\u5173\u95ed", null).show();
                        }
                    });
                }
            });
        } catch (Throwable t) { toast("\u68c0\u67e5\u66f4\u65b0\u5931\u8d25\uff1a" + t.getMessage()); }
    }
    private void openQq() {
        try {
            net.lyu323.unified.chm.QqHelper.Result r = net.lyu323.unified.chm.QqHelper.launch(this, net.lyu323.unified.chm.QqHelper.QQ_LANDING_DEFAULT,
                    net.lyu323.unified.chm.QqHelper.QQ_RAWUIN_DEFAULT, net.lyu323.unified.chm.QqHelper.QQ_CARDTYPE_DEFAULT, "");
            if (r != null && r.ok) { toast("\u5df2\u6253\u5f00 QQ\uff08" + r.channel + "\uff09"); return; }
        } catch (Throwable ignored) {}
        try { net.lyu323.unified.chm.QqHelper.openBrowser(this); toast("\u672a\u68c0\u6d4b\u5230 QQ\uff0c\u5df2\u7528\u6d4f\u89c8\u5668\u6253\u5f00"); }
        catch (Throwable t) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(net.lyu323.unified.chm.QqHelper.QQ_URL))); }
            catch (Throwable e) { toast("\u65e0\u6cd5\u6253\u5f00 QQ"); }
        }
    }


    /** 只从官方真实响应里取字段；解析不出来就不加，不写死任何值。 */
    private static org.json.JSONObject objOf(String body) {
        try { return new org.json.JSONObject(body); } catch (Throwable t) { return null; }
    }
    private static org.json.JSONArray arrayOf(String body) {
        org.json.JSONObject o = objOf(body);
        if (o == null) {
            try { return new org.json.JSONArray(body.trim()); } catch (Throwable t) { return null; }
        }
        org.json.JSONArray a = null;
        java.util.Iterator<String> it = o.keys();
        while (it.hasNext()) {
            Object v = o.opt(it.next());
            if (v instanceof org.json.JSONArray) {
                if (a == null || ((org.json.JSONArray) v).length() > a.length()) a = (org.json.JSONArray) v;
            }
        }
        org.json.JSONObject d = o.optJSONObject("data");
        if (d != null) {
            java.util.Iterator<String> i2 = d.keys();
            while (i2.hasNext()) {
                Object v = d.opt(i2.next());
                if (v instanceof org.json.JSONArray && (a == null || ((org.json.JSONArray) v).length() > a.length()))
                    a = (org.json.JSONArray) v;
            }
            org.json.JSONObject d2 = d.optJSONObject("data");
            if (d2 != null) {
                java.util.Iterator<String> i3 = d2.keys();
                while (i3.hasNext()) {
                    Object v = d2.opt(i3.next());
                    if (v instanceof org.json.JSONArray && (a == null || ((org.json.JSONArray) v).length() > a.length()))
                        a = (org.json.JSONArray) v;
                }
            }
        }
        return a;
    }
    private static String pick(org.json.JSONObject o, String... keys) {
        if (o == null) return "";
        for (int i = 0; i < keys.length; i++) {
            Object v = o.opt(keys[i]);
            if (v != null && !(v instanceof org.json.JSONObject) && !(v instanceof org.json.JSONArray)) {
                String s = String.valueOf(v).trim();
                if (s.length() > 0 && !"null".equalsIgnoreCase(s)) return s;
            }
        }
        return "";
    }
    /** 严格在线判定：不再用 contains("1")，避免 ID/端口里的 1 被当成在线。 */
    private static String officialState(String raw) {
        String s = raw == null ? "" : raw.trim().toLowerCase();
        if (s.length() == 0) return "";
        if (s.contains("offline") || s.contains("\u79bb\u7ebf") || s.equals("0") || s.equals("false")) return "\u79bb\u7ebf";
        if (s.equals("1") || s.equals("true") || s.equals("online") || s.contains("\u5728\u7ebf")
                || s.contains("\u6b63\u5e38") || s.contains("\u8fd0\u884c")) return "\u5728\u7ebf";
        return "";
    }
    private static String humanBytes(String raw) {
        if (raw == null || raw.trim().length() == 0) return "";
        try {
            double v = Double.parseDouble(raw.trim());
            if (v < 0) return "";
            if (v >= 1073741824d) return String.format(java.util.Locale.getDefault(), "%.2f GB", v / 1073741824d);
            if (v >= 1048576d) return String.format(java.util.Locale.getDefault(), "%.2f MB", v / 1048576d);
            if (v >= 1024d) return String.format(java.util.Locale.getDefault(), "%.2f KB", v / 1024d);
            return String.format(java.util.Locale.getDefault(), "%.0f B", v);
        } catch (Throwable t) { return ""; }
    }

    /** 官方 /nodeinfo 的辅助换算：百分比 / 在线时长 / 北京时间 / 新增连接速率。 */
    private static String percentPair(org.json.JSONObject usedObj, org.json.JSONObject totalObj,
                                      String used, String total) {
        try {
            double u = Double.parseDouble(pick(usedObj, used));
            double t = Double.parseDouble(pick(totalObj, total));
            if (t <= 0) return "";
            return String.format(java.util.Locale.getDefault(), "%.1f%%", u * 100d / t);
        } catch (Throwable ignored) { return ""; }
    }
    private static String percent(org.json.JSONObject o, String used, String total) {
        try {
            double u = Double.parseDouble(pick(o, used)), t = Double.parseDouble(pick(o, total));
            if (t <= 0) return "";
            return String.format(java.util.Locale.getDefault(), "%.1f%%", u * 100d / t);
        } catch (Throwable ignored) { return ""; }
    }
    private static String uptimeText(String sec) {
        if (sec.length() == 0) return "";
        if (sec.contains("\u5929") || sec.contains("\u5c0f\u65f6") || sec.contains("h")) return sec;
        try {
            long v = (long) Double.parseDouble(sec.trim());
            if (v <= 0) return "";
            long d = v / 86400, h = (v % 86400) / 3600;
            return d > 0 ? d + " \u5929 " + h + " \u5c0f\u65f6" : h + " \u5c0f\u65f6";
        } catch (Throwable ignored) { return sec; }
    }
    private static String beijingTime(String iso) {
        if (iso.length() < 19) return "";
        try {
            String t = iso.trim().replace('T', ' ').substring(0, 19);
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            java.util.Date d = f.parse(t);
            java.text.SimpleDateFormat o = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
            o.setTimeZone(java.util.TimeZone.getTimeZone("GMT+08:00"));
            return o.format(d);
        } catch (Throwable ignored) { return iso; }
    }
    private static int secOfDay(String iso) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(\\d{2}):(\\d{2}):(\\d{2})").matcher(iso == null ? "" : iso);
        if (!m.find()) return -1;
        try {
            return Integer.parseInt(m.group(1)) * 3600
                    + Integer.parseInt(m.group(2)) * 60 + Integer.parseInt(m.group(3));
        } catch (Throwable ignored) { return -1; }
    }
    private static String connRate(org.json.JSONObject prev, org.json.JSONObject last) {
        if (prev == null || last == null) return "";
        try {
            long a = (long) Double.parseDouble(pick(last, "active_conn", "cur_conns", "client_counts"));
            long b = (long) Double.parseDouble(pick(prev, "active_conn", "cur_conns", "client_counts"));
            int ta = secOfDay(pick(last, "timestamp")), tb = secOfDay(pick(prev, "timestamp"));
            int dt = ta - tb;
            if (dt <= 0 || dt > 600) return "";
            return String.format(java.util.Locale.getDefault(), "%.1f/s", (a - b) / (double) dt);
        } catch (Throwable ignored) { return ""; }
    }

    /** 拉取 /tunnel /userinfo /node。失败保留上次缓存，不写假值。 */
    private void pullRemote(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - lastPull < 30000) return;
        lastPull = now;
        pullTunnels();
        pullUser();
        pullNodes();
        pullDailyFlow();
        pullMefRemote();
    }

    private static void putIf(java.util.LinkedHashMap<String, String> f, String k, String v) {
        if (v != null && v.trim().length() > 0) f.put(k, v.trim());
    }
    private static String realname(String s) {
        if (s.length() == 0) return "";
        String l = s.toLowerCase();
        if (l.equals("0") || l.equals("false") || l.contains("\u672a")) return "\u672a\u5b9e\u540d";
        if (l.equals("1") || l.equals("true") || l.contains("\u5df2")) return "\u5df2\u5b9e\u540d";
        return "";
    }
    /** 官方 bandwidth 是系数：国内 ×1 Mbps、非大陆 ×4 Mbps。 */
    private static String bandwidth(String s) {
        if (s.length() == 0) return "";
        try {
            int b = Integer.parseInt(s.trim());
            return "国内" + b + "m  |  国外" + (b * 4) + "m";
        } catch (Throwable t) { return s + " Mbps"; }
    }
    /** /userinfo 的 regtime 是 ISO UTC，转成北京时间并精确到毫秒。 */
    private static String regtimeShort(String s) {
        if (s.length() == 0) return "";
        try {
            String t = s.trim().replace('T', ' ');
            String ms = "000";
            int dot = t.indexOf('.');
            if (dot > 0) {
                ms = t.substring(dot + 1).replaceAll("[^0-9]", "");
                if (ms.length() > 3) ms = ms.substring(0, 3);
                while (ms.length() < 3) ms = ms + "0";
                t = t.substring(0, dot);
            }
            if (t.endsWith("Z")) t = t.substring(0, t.length() - 1).trim();
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            java.util.Date d = f.parse(t);
            java.text.SimpleDateFormat o = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
            o.setTimeZone(java.util.TimeZone.getTimeZone("GMT+08:00"));
            return o.format(d) + "." + ms;
        } catch (Throwable e) {
            String t = s.trim().replace('T', ' ').replace("Z", "").trim();
            return t;
        }
    }
    /** 官方 9999-09-09 表示永久会员，直接写「永久」不浪费一行长时间。 */
    private static String expiry(String s) {
        if (s.length() == 0) return "";
        if (s.contains("9999")) return "\u6c38\u4e45";
        if (s.contains("T") || s.endsWith("Z")) {
            String q = regtimeShort(s);
            return q.length() > 10 ? q.substring(0, 10) : q;
        }
        return s;
    }
    /** 按值长度分短/长：短值 3 列，长值下移独占或与短值 2 列。 */
    private static boolean shortVal(String v) {
        return v.length() <= 8;
    }



    private void parseTunnels(String body) {
        java.util.ArrayList<Card> fresh = new java.util.ArrayList<Card>();
        java.util.List<net.lyu323.unified.chm.TunnelStore.T> list = net.lyu323.unified.chm.TunnelStore.parse(body);
        for (int i = 0; i < list.size(); i++) {
            net.lyu323.unified.chm.TunnelStore.T t = list.get(i);
            Card c = new Card();
            c.src = "CHM"; c.id = t.id; c.name = t.name; c.type = t.type;
            c.official = officialState(t.online.length() > 0 ? t.online : t.nodestate);
            c.node = t.node; c.domain = t.domain; c.conn = t.conn;
            c.raw = t.raw;
            // 官方 v2 /tunnel 里外网端口/连接域名叫 dorp，旧解析器没列这个键
            if (c.domain.length() == 0 && t.raw != null)
                c.domain = t.raw.optString("dorp", "");
            if (t.localPort.length() > 0)
                c.extra = (t.localIp.length() > 0 ? t.localIp : "127.0.0.1") + ":" + t.localPort
                        + (t.conn.length() > 0 ? "  \u00b7  \u8fde\u63a5 " + t.conn : "");
            fresh.add(c);
        }
        if (!fresh.isEmpty()) {
            cards.removeAll(chmCards());
            cards.addAll(fresh);
            net.lyu323.unified.chm.TunnelStore.save(UnifiedActivity.this, body);
        }
        syncLocalStates();
        refreshInfo();
        runOnUiThread(new Runnable() { @Override public void run() { renderTunnelCards(); } });
    }

    private void parseUser(String body) {
        org.json.JSONObject o = objOf(body);
        if (o == null) return;
        org.json.JSONObject d = o.optJSONObject("data");
        if (d == null) d = o;
        org.json.JSONObject d2 = d.optJSONObject("data");
        if (d2 != null) d = d2;
        String un = pick(d, "username", "name", "user", "nickname");
        String mail = pick(d, "email", "mail");
        java.util.LinkedHashMap<String, String> f = new java.util.LinkedHashMap<String, String>();
        putIf(f, "\u7528\u6237\u540d", un);
        putIf(f, "\u7528\u6237 ID", pick(d, "id", "uid", "userid", "user_id"));
        putIf(f, "\u7528\u6237\u7ec4", pick(d, "usergroup", "group", "user_group"));
        putIf(f, "\u5b9e\u540d\u8ba4\u8bc1", realname(pick(d, "realname", "real_name")));
        putIf(f, "QQ", pick(d, "qq", "qqnum", "qq_number"));
        putIf(f, "\u4f1a\u5458\u5230\u671f", expiry(pick(d, "term", "expire", "expiretime", "vip_expire")));
        // 官方面板口径：tunnnelCount = 当前已创建，tunnel = 允许上限（免费 4）
        String cur = pick(d, "tunnnelCount", "tunnelCount", "tunnel_count");
        String lim = pick(d, "tunnel", "tunnel_limit", "max_tunnel");
        if (cur.length() == 0) cur = String.valueOf(chmCards().size());
        try {
            if (lim.length() > 0 && Integer.parseInt(cur) > Integer.parseInt(lim)) {
                String x = cur; cur = lim; lim = x;
            }
        } catch (Throwable ignored) {}
        putIf(f, "\u96a7\u9053\u9650\u5236", lim.length() > 0 ? cur + " / " + lim : cur);
        putIf(f, "\u5e26\u5bbd\u9650\u5236", bandwidth(pick(d, "bandwidth")));
        putIf(f, "\u6ce8\u518c\u65f6\u95f4", regtimeShort(pick(d, "regtime", "reg_time", "createtime", "create_time")));
        putIf(f, "\u5269\u4f59\u79ef\u5206", pick(d, "integral", "points", "score"));
        putIf(f, "\u5f53\u524d\u8fde\u63a5", pick(d, "totalCurConns", "cur_conns", "connections"));
        putIf(f, "\u7d2f\u8ba1\u4e0a\u884c", humanBytes(pick(d, "total_upload", "upload", "totalUpload")));
        putIf(f, "\u7d2f\u8ba1\u4e0b\u884c", humanBytes(pick(d, "total_download", "download", "totalDownload")));
        if (!f.isEmpty() || un.length() > 0 || mail.length() > 0) {
            userTitle = un; userMail = mail;
            userFields.clear(); userFields.putAll(f);
            boolean evidence = un.length() > 0 || mail.length() > 0
                    || f.containsKey("\u7528\u6237 ID") || f.containsKey("\u7528\u6237\u7ec4")
                    || f.containsKey("\u5e26\u5bbd\u9650\u5236") || f.containsKey("\u5269\u4f59\u79ef\u5206")
                    || f.containsKey("\u6ce8\u518c\u65f6\u95f4") || f.containsKey("\u7d2f\u8ba1\u4e0a\u884c")
                    || f.containsKey("\u5b9e\u540d\u8ba4\u8bc1");
            if (evidence) { chmAuthOk = 1; chmAuthNote = "\u5b98\u65b9 /userinfo \u5df2\u8fd4\u56de\u8d26\u53f7\u8d44\u6599"; }
            else if (chmAuthOk == 1) { chmAuthOk = 0; chmAuthNote = "\u5b98\u65b9\u54cd\u5e94\u672a\u542b\u8d26\u53f7\u8d44\u6599\uff0c\u4fdd\u7559\u5f85\u9a8c\u8bc1"; }
            sp.edit().putString("userinfo_raw", body).commit();
            runOnUiThread(new Runnable() { @Override public void run() { renderUser(); } });
        }
    }
    private void parseNodes(String body) {
        org.json.JSONArray a = arrayOf(body);
        if (a == null) return;
        java.util.ArrayList<NodeCard> fresh = new java.util.ArrayList<NodeCard>();
        for (int i = 0; i < a.length() && i < 60; i++) {
            org.json.JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            NodeCard n = new NodeCard();
            n.src = "CHM";
            n.id = pick(o, "id", "nodeid", "node_id");
            n.name = pick(o, "name", "nodename", "node_name", "node");
            n.area = pick(o, "area");
            n.group = pick(o, "nodegroup", "group");
            n.china = pick(o, "china");
            n.web = pick(o, "web");
            n.udp = pick(o, "udp");
            n.fangyu = pick(o, "fangyu");
            n.notes = pick(o, "notes");
            n.state = officialState(pick(o, "state", "status", "online"));
            StringBuilder pr = new StringBuilder("TCP");
            if (truthy(n.web)) pr.append(" / HTTP\u00b7HTTPS");
            if (truthy(n.udp)) pr.append(" / UDP");
            n.proto = pr.toString();
            // 先吃落盘的真实缓存，再沿用本次会话里 /nodeinfo 采到的详情，刷新不清空
            applyNodeCache(n, nodeCacheAll().optJSONObject(n.name));
            for (int k = 0; k < nodes.size(); k++) {
                NodeCard prevNode = nodes.get(k);
                if (!"CHM".equals(prevNode.src) || !prevNode.name.equals(n.name)) continue;
                n.state = prevNode.state.length() > 0 ? prevNode.state : n.state;
                n.load = prevNode.load; n.load1 = prevNode.load1; n.load5 = prevNode.load5; n.load15 = prevNode.load15;
                n.bwPct = prevNode.bwPct; n.cpuPct = prevNode.cpuPct; n.memPct = prevNode.memPct; n.ioPct = prevNode.ioPct;
                n.connRate = prevNode.connRate; n.ctrlTime = prevNode.ctrlTime; n.ver = prevNode.ver; n.cores = prevNode.cores;
                n.ip = prevNode.ip; n.trafficOut = prevNode.trafficOut; n.uptime = prevNode.uptime;
                n.connCount = prevNode.connCount; n.tunnelCount = prevNode.tunnelCount;
                n.nodeIn = prevNode.nodeIn; n.nodeOut = prevNode.nodeOut; n.collectState = prevNode.collectState;
                break;
            }
            String nu = pick(o, "uptime", "runtime", "run_time", "uptime_str");
            if (n.uptime.length() == 0 && nu.length() > 0) n.uptime = uptimeText(nu);
            if (n.collectState.length() == 0) n.collectState = "\u91c7\u96c6\u8d85\u65f6";
            if (n.name.length() > 0 || n.id.length() > 0) fresh.add(n);
        }
        if (!fresh.isEmpty()) {
            sp.edit().putString("node_raw", body).commit();
            final java.util.ArrayList<NodeCard> chm = fresh;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    java.util.ArrayList<NodeCard> other = new java.util.ArrayList<NodeCard>();
                    for (int i = 0; i < nodes.size(); i++)
                        if (!"CHM".equals(nodes.get(i).src)) other.add(nodes.get(i));
                    nodes.clear(); nodes.addAll(chm); nodes.addAll(other);
                    renderNodeCards();
                }
            });
        }
    }

    private static boolean truthy(String s) {
        String q = s.toLowerCase();
        return q.equals("yes") || q.equals("true") || q.equals("1");
    }



    /** 本机进程状态只从 Service 的静态状态取，且只标到「当前配置真正加载」的隧道。 */
    private boolean syncLocalStates() {
        boolean changed = false;
        String chm = "";
        boolean chmBusy = false, chmFailed = false;
        String chmErr = "";
        try {
            chm = net.lyu323.unified.chm.FrpService.stateLabel();
            chmBusy = net.lyu323.unified.chm.FrpService.isBusy();
            chmFailed = net.lyu323.unified.chm.FrpService.isFailed();
            chmErr = net.lyu323.unified.chm.FrpService.lastError();
        } catch (Throwable ignored) {}
        boolean chmRun = chm.contains("运行中") && !chm.contains("未运行");
        java.util.HashSet<String> loaded = chmLoadedNames();
        java.util.LinkedHashSet<String> wanted = activeNames();
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            boolean run;
            String label;
            if ("CHM".equals(c.src)) {
                boolean want = wanted.contains(c.name);
                run = chmRun && loaded.contains(c.name);
                if (run) label = "本机运行中";
                else if (chmBusy && want) { run = true; label = "本机连接中 · " + shortPhase(chm); }
                else if (chmFailed && want) label = "本机启动失败 · " + shortErr(chmErr);
                else label = chmRun ? "本机未加载" : "";
            } else if ("MEF".equals(c.src)) {
                boolean mf = net.lyu323.unified.mef.MefService.isBusy();
                boolean mrun = net.lyu323.unified.mef.MefService.stateLabel().contains("运行中");
                boolean mefFailed = net.lyu323.unified.mef.MefService.isFailed();
                java.util.LinkedHashSet<Integer> mset = net.lyu323.unified.mef.MefStore.active(UnifiedActivity.this);
                boolean want = mset.contains(parseMefId(c.id));
                java.util.HashSet<String> mloaded = net.lyu323.unified.mef.MefService.loadedNames();
                run = (mrun || mf) && want;
                if (mrun && (mloaded.contains(c.name) || mloaded.isEmpty())) label = "本机运行中";
                else if (mf && want) { run = true; label = "本机连接中 · MEF"; }
                else if (mefFailed && want) label = "本机启动失败 · "
                        + shortErr(net.lyu323.unified.mef.MefService.lastError());
                else label = mrun ? "本机未加载" : "";
            } else {
                run = false; label = "";
            }
            boolean nr = (run != c.running) || !label.equals(c.local);
            c.running = run; c.local = label;
            changed |= nr;
        }
        return changed;
    }


    /** 主配置 + 全部 multi_*.conf 的 [段名] = 服务真正加载的隧道集合。 */
    private java.util.HashSet<String> chmLoadedNames() {
        java.util.HashSet<String> out = new java.util.HashSet<String>();
        try {
            java.util.ArrayList<String> texts = new java.util.ArrayList<String>();
            texts.add(net.lyu323.unified.chm.Config.readCurrent(UnifiedActivity.this));
            java.io.File[] fs = getFilesDir().listFiles();
            if (fs != null) for (int i = 0; i < fs.length; i++) {
                String nm = fs[i].getName();
                if (nm.startsWith("multi_") && nm.endsWith(".conf"))
                    texts.add(readSmallFile(fs[i]));
            }
            for (int k = 0; k < texts.size(); k++) {
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("(?m)^\\s*\\[([^\\]]+)\\]").matcher(texts.get(k));
                while (m.find()) {
                    String n = m.group(1).trim();
                    if (n.length() > 0 && !"common".equalsIgnoreCase(n)
                            && !n.toLowerCase().startsWith("plugin")) out.add(n);
                }
            }
        } catch (Throwable ignored) {}
        return out;
    }


    private java.util.List<Card> chmCards() {
        java.util.ArrayList<Card> out = new java.util.ArrayList<Card>();
        for (int i = 0; i < cards.size(); i++) if ("CHM".equals(cards.get(i).src)) out.add(cards.get(i));
        return out;
    }
    private String token() {
        String t = sp.getString("token", "");
        return t.length() > 0 ? t : getSharedPreferences("chmlfrp", MODE_PRIVATE).getString("token", "");
    }
    private void saveLogin(String t) { saveLogin(t, "paste"); }
    private void saveLogin(String t, String src) {
        // 非 OAuth 的凭据都视为长期密钥留一份：OAuth 的短时 access_token 不覆盖它
        if (!"oauth".equals(src) && t != null && t.length() > 20)
            sp.edit().putString("chmAccessKey", t).commit();
        chmAuthOk = 0; chmAuthNote = "新凭据待官方核对";
        rememberLogin(t, src);
        sp.edit().putString("token", t).commit();
        getSharedPreferences("chmlfrp", MODE_PRIVATE).edit().putString("token", t).commit();
    }

    private void afterLogin() {
        // 先用本机缓存立刻出数据，再联网刷新
        try {
            String cache = sp.getString("tunnel_raw", "");
            if (cache.length() == 0) cache = net.lyu323.unified.chm.TunnelStore.raw(UnifiedActivity.this);
            if (cache.length() > 0) parseTunnels(cache);
            String u = sp.getString("userinfo_raw", "");
            if (u.length() > 0) parseUser(u);
            String n = sp.getString("node_raw", "");
            if (n.length() > 0) parseNodes(n);
            String mp = net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                    net.lyu323.unified.mef.MefStore.K_PROXIES);
            if (mp.length() > 0) parseMefTunnels(mp);
            String mu = net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                    net.lyu323.unified.mef.MefStore.K_USER);
            if (mu.length() > 0) parseMefUser(mu);
            parseMefNodes(net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_STATUS),
                    net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_CREATE),
                    net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_NAMELIST));
        } catch (Throwable ignored) {}
        try {
            String sc = net.lyu323.unified.sakura.SakuraStore.sp(this).getString("tunnels_cache", "");
            if (sc.length() > 0) applySakuraTunnels(new org.json.JSONArray(sc));
        } catch (Throwable ignored) {}
        pullSakuraRemote();
        pullRemote(true);
    }
    private void pullTunnels() {
        officialSyncAt = nowHms();
        final String t = token();
        if (t.length() == 0) { syncLocalStates(); renderTunnelCards(); return; }
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String r = net.lyu323.unified.chm.Net.request(net.lyu323.unified.chm.Net.API + "tunnel", t, null);
                    sp.edit().putString("tunnel_raw", r).commit();
                    parseTunnels(r);
                } catch (final Throwable e) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        log("\u96a7\u9053\u5217\u8868\u62c9\u53d6\u5931\u8d25\uff1a" + e.getMessage());
                        maybeRenewOn401(e);
                    } });
                }
            }
        }, "tunnels").start();
    }
    private void pullUser() {
        final String t = token();
        if (t.length() == 0) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try { parseUser(net.lyu323.unified.chm.Net.request(net.lyu323.unified.chm.Net.API + "userinfo", t, null)); }
                catch (final Throwable e) {
                    final String m = String.valueOf(e.getMessage());
                    boolean auth = m.contains("401") || m.contains("403") || m.toLowerCase().contains("unauthorized");
                    // 单次 401 先交给静默续期链处理，不立刻把界面标成「凭据已失效」；
                    // 只有恢复链全部走完仍失败，才由 chmRecoverSession 标 -1。
                    if (auth) { chmAuthOk = 0; chmAuthNote = "凭据待自动续期（登录态保留）"; }
                    runOnUiThread(new Runnable() { @Override public void run() {
                        log("\u8d26\u53f7\u8d44\u6599\u62c9\u53d6\u5931\u8d25\uff1a" + m);
                        maybeRenewOn401(e);
                    } });
                }
            }
        }, "userinfo").start();
    }
    private void pullNodes() {
        new Thread(new Runnable() {
            @Override public void run() {
                try { parseNodes(net.lyu323.unified.chm.Net.request(net.lyu323.unified.chm.Net.API + "node", null, null)); }
                catch (final Throwable e) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        log("\u8282\u70b9\u5217\u8868\u62c9\u53d6\u5931\u8d25\uff1a" + e.getMessage());
                    } });
                }
            }
        }, "nodes").start();
    }

    private void startFor(String src, Card c) {
        if ("MEF".equals(src)) startMef(c);
        else if ("SAK".equals(src)) startSakuraFor(c);
        else if (net.lyu323.unified.engine.EngineRegistry.known(src)
                && !"CHM".equals(src) && !"MEF".equals(src)) startExtra(src, c);
        else startChm(c);
    }
    private void stopFor(String src, Card c) {
        if ("MEF".equals(src)) stopMef(c);
        else if ("SAK".equals(src)) sakuraStop();
        else if (net.lyu323.unified.engine.EngineRegistry.known(src)
                && !"CHM".equals(src) && !"MEF".equals(src)) stopExtra(src);
        else stopChm(c);
    }

    /** v6.5.4：SAK 卡片「启动」= 设目标 + 拉起前台服务，和另外两引擎的体感一致。 */
    private void startSakuraFor(final Card c) {
        String tok = net.lyu323.unified.sakura.SakuraStore.token(this);
        if (tok.length() < 8) {
            toast("请先在「我的 → SAK」粘贴樱花访问密钥"); showPage(4, true); return;
        }
        String old = net.lyu323.unified.sakura.SakuraStore.targets(this);
        boolean wanted = net.lyu323.unified.sakura.SakuraStore.running(this);
        boolean covered = old.length() == 0
                || ("," + old + ",").contains("," + c.id + ",");
        if (wanted && covered && old.length() > 0) {
            syncSakuraLocalStates(); toast("该隧道已在运行中"); return;
        }
        net.lyu323.unified.sakura.SakuraStore.setTargets(this, c.id);
        if (wanted) {
            net.lyu323.unified.sakura.SakuraService.stopTunnels(this);
            net.lyu323.unified.sakura.SakuraKernel.stop(this);
            new android.os.Handler().postDelayed(new Runnable() {
                @Override public void run() { sakuraStart(); }
            }, 600);
        } else sakuraStart();
        logEx("隧道", "I", "樱花 启动请求 · #" + c.id + " " + c.name
                + " · 本地 " + (c.extra.length() > 0 ? c.extra : "—") + " · 地址 " + c.domain);
        toast("已请求启动 #" + c.id);
    }

    /** 第十四步：多隧道。本机维护「已启动集合」，按节点分组拉官方配置；
     *  同节点用 tunnel_names=A,B 合成一份，不同节点各一份配置由服务并行多进程加载。 */
    private java.util.LinkedHashSet<String> activeNames() {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<String>();
        try {
            org.json.JSONArray a = new org.json.JSONArray(sp.getString("chmActiveTunnels", "[]"));
            for (int i = 0; i < a.length(); i++) {
                String n = a.optString(i, "");
                if (n.length() > 0) out.add(n);
            }
        } catch (Throwable ignored) {}
        return out;
    }
    private void saveActiveNames(java.util.LinkedHashSet<String> set) {
        org.json.JSONArray a = new org.json.JSONArray();
        for (String n : set) a.put(n);
        sp.edit().putString("chmActiveTunnels", a.toString()).commit();
    }
    private java.util.List<Card> activeCards(java.util.LinkedHashSet<String> set) {
        java.util.ArrayList<Card> out = new java.util.ArrayList<Card>();
        for (String n : set)
            for (int i = 0; i < cards.size(); i++)
                if ("CHM".equals(cards.get(i).src) && cards.get(i).name.equals(n)) {
                    out.add(cards.get(i)); break;
                }
        return out;
    }

    private void startChm(final Card c) {
        final String t = token();
        if (t.length() == 0) { toast("请先登录"); showPage(4, true); return; }
        java.util.LinkedHashSet<String> set = activeNames();
        if (set.contains(c.name) && c.running) { toast("隧道 " + c.title() + " 已在运行中"); return; }
        set.add(c.name);
        saveActiveNames(set);
        rebuildChm(set, c);
    }
    private void stopChm(final Card c) {
        java.util.LinkedHashSet<String> set = activeNames();
        set.remove(c.name);
        saveActiveNames(set);
        if (set.isEmpty()) { stopChmAll(); return; }
        rebuildChm(set, null);
    }

    private void rebuildChm(final java.util.LinkedHashSet<String> set, final Card focus) {
        final String t = token();
        final java.util.List<Card> list = activeCards(set);
        if (list.isEmpty()) { toast("官方隧道列表为空，请先刷新"); return; }
        darkToast("正在从官方拉取 " + list.size() + " 条隧道的配置…");
        logEx("配置", "I", "开始拉取官方配置 · " + list.size() + " 条隧道 · " + tunnelNamesLine(list));
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    java.util.LinkedHashMap<String, java.util.List<Card>> groups =
                            new java.util.LinkedHashMap<String, java.util.List<Card>>();
                    for (int i = 0; i < list.size(); i++) {
                        Card c = list.get(i);
                        String nd = c.node.length() > 0 ? c.node : "未知节点";
                        java.util.List<Card> g = groups.get(nd);
                        if (g == null) { g = new java.util.ArrayList<Card>(); groups.put(nd, g); }
                        g.add(c);
                    }
                    final java.util.ArrayList<String> paths = new java.util.ArrayList<String>();
                    int gi = 0;
                    for (java.util.Map.Entry<String, java.util.List<Card>> e : groups.entrySet()) {
                        String node = e.getKey();
                        java.util.List<Card> g = e.getValue();
                        StringBuilder names = new StringBuilder();
                        for (int q = 0; q < g.size(); q++) {
                            if (q > 0) names.append(',');
                            names.append(g.get(q).name);
                        }
                        String body = net.lyu323.unified.chm.Net.request(net.lyu323.unified.chm.Net.configUrl(node, names.toString()), t, null);
                        String text = extractConfig(body);
                        if (text.length() < 10)
                            throw new IllegalStateException("节点 " + node + " 未返回配置内容");
                        if (gi == 0) {
                            net.lyu323.unified.chm.Config.write(UnifiedActivity.this, "default", text);
                        } else {
                            java.io.File f = new java.io.File(getFilesDir(), "multi_" + gi + ".conf");
                            java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                            fos.write(text.getBytes("UTF-8")); fos.close();
                            paths.add(f.getAbsolutePath());
                        }
                        gi++;
                    }
                    java.io.File[] fs = getFilesDir().listFiles();
                    if (fs != null) for (int q = 0; q < fs.length; q++) {
                        String nm = fs[q].getName();
                        if (nm.startsWith("multi_") && nm.endsWith(".conf")
                                && !paths.contains(fs[q].getAbsolutePath())) fs[q].delete();
                    }
                    final StringBuilder joined = new StringBuilder();
                    for (int q = 0; q < paths.size(); q++) {
                        if (q > 0) joined.append('\n');
                        joined.append(paths.get(q));
                    }
                    sp.edit().putString("chmExtraConfigs", joined.toString()).commit();
                    final int groupN = groups.size();
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            pushChmNotifyMeta(list);
                            logEx("配置", "I", "官方配置已就绪 · 节点组 " + groupN
                                    + " · 主配置 1 份 · 附加 " + paths.size() + " 份 · 共 " + list.size() + " 条隧道 · "
                                    + tunnelNamesLine(list));
                            doStartChm(tunnelNamesLine(list));
                        }
                    });
                } catch (final Throwable e) {
                    final String em = String.valueOf(e.getMessage());
                    final boolean transientFail = em.contains("未返回配置内容") || em.contains("401")
                            || em.contains("403") || em.contains("timeout") || em.contains("超时");
                    final java.util.ArrayList<Card> retryList = new java.util.ArrayList<Card>(list);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            saveActiveNames(new java.util.LinkedHashSet<String>());
                            try {
                                startService(new Intent(UnifiedActivity.this, net.lyu323.unified.chm.FrpService.class)
                                        .setAction(net.lyu323.unified.chm.FrpService.ACTION_STOP));
                            } catch (Throwable ignored) {}
                            logEx("配置", "E", "拉取失败：" + e.getMessage()
                                    + " · 已复位本机启动状态并停止残留守护进程");
                            final java.util.LinkedHashSet<String> again =
                                    new java.util.LinkedHashSet<String>(activeNamesFor(retryList));
                            resultDialog("error", "启动失败 · 无法拉取官方配置",
                                    "官方没有返回可用的隧道配置，本机启动状态已复位",
                                    mefFriendlyError(em) + "\n官方原文：" + em,
                                    "已停止残留守护进程，可直接重试；若持续失败，到日志页看内核输出，或去官方面板确认隧道是否被限制；CHM 凭据失效时会自动用账号密码重登。",
                                    "", new Runnable() {
                                @Override public void run() {
                                    saveActiveNames(again);
                                    if (!retryList.isEmpty()) startFor(retryList.get(0).src, retryList.get(0));
                                }
                            }, "重试启动");
                            renderTunnelCards();
                            long now = System.currentTimeMillis();
                            if (transientFail && now - lastConfigRetryAt > 60000L && !retryList.isEmpty()) {
                                lastConfigRetryAt = now;
                                logDiag("I", "配置", "官方配置暂未返回，1.8 秒后自动核对凭据并重试一次",
                                        em, "只会自动重试一次；仍失败请手动重试或重新登录，不会反复打断其它隧道");
                                h.postDelayed(new Runnable() {
                                    @Override public void run() {
                                        try { verifyChmLogin(true); } catch (Throwable ignored) {}
                                        try { startFor(retryList.get(0).src, retryList.get(0)); }
                                        catch (Throwable ignored) {}
                                    }
                                }, 1800);
                            }
                        }
                    });
                }
            }
        }, "multi-config").start();
    }
    private java.util.LinkedHashSet<String> activeNamesFor(java.util.List<Card> list) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<String>();
        for (int i = 0; i < list.size(); i++) if ("CHM".equals(list.get(i).src)) out.add(list.get(i).name);
        return out;
    }
    private String tunnelNamesLine(java.util.List<Card> list) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) b.append(" / ");
            Card c = list.get(i);
            b.append(c.title()).append("[").append(c.node.length() > 0 ? c.node : "?").append("]");
        }
        return b.toString();
    }

    private String extractConfig(String body) {
        if (body == null) return "";
        try {
            org.json.JSONObject o = new org.json.JSONObject(body);
            int code = o.optInt("code", 200);
            String state = o.optString("state", "");
            if (code != 200 && code != 0 && !"success".equalsIgnoreCase(state)) return "";
            Object d = o.opt("data");
            if (d instanceof String && ((String) d).length() > 10) return (String) d;
            if (d instanceof org.json.JSONObject) {
                org.json.JSONObject j = (org.json.JSONObject) d;
                String[] keys = {"config", "data", "text", "content", "file", "ini", "toml", "conf"};
                for (int i = 0; i < keys.length; i++) {
                    String s = j.optString(keys[i], "");
                    if (s.length() > 10) return s;
                }
            }
            String[] top = {"config", "data", "text", "content"};
            for (int i = 0; i < top.length; i++) {
                Object v = o.opt(top[i]);
                if (v instanceof String && ((String) v).length() > 10) return (String) v;
            }
        } catch (Throwable ignored) {}
        String s = body.trim();
        if (s.contains("[common]") || s.contains("serverAddr") || s.contains("server_addr")
                || s.startsWith("[") && s.contains("=")) return body;
        return "";
    }
    private void doStartChm(final String want) {
        try {
            // 第十六步：单隧道优先官方客户端同款 -u <令牌> -p <隧道ID>，
            // 让 frps 把隧道登记到官方面板；内核不支持时服务自动回落 config 模式。
            java.util.List<Card> act = activeCards(activeNames());
            String mode = "config", ut = "", pid = "";
            if (sp.getBoolean("setOfficialMode", false) && act.size() == 1
                    && act.get(0).id.length() > 0) {
                mode = "official"; ut = token(); pid = act.get(0).id;
            }
            String extras = sp.getString("chmExtraConfigs", "");
            Intent sv = new Intent(this, net.lyu323.unified.chm.FrpService.class)
                .setAction(net.lyu323.unified.chm.FrpService.ACTION_START)
                .putExtra(net.lyu323.unified.chm.FrpService.EXTRA_MODE, mode)
                .putExtra(net.lyu323.unified.chm.FrpService.EXTRA_UTOKEN, ut)
                .putExtra(net.lyu323.unified.chm.FrpService.EXTRA_PID, pid)
                .putExtra(net.lyu323.unified.chm.FrpService.EXTRA_FORCE_RESTART, true)
                .putExtra("extraConfigs", extras);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(sv); else startService(sv);
            darkToast("已请求启动 " + want);
            logEx("隧道", "I", "启动请求 · " + want
                    + " · 模式 " + ("official".equals(mode)
                        ? "官方参数 -u/-p (隧道ID " + pid + ")" : "配置文件 -c")
                    + " · 附加配置 " + (extras.length() > 0 ? "有" : "无")
                    + " · " + activeDetailLine());
            // 启动后多次回查官方在线状态，抓到服务端由离线转在线的瞬间
            // v5.5.0：先撤销上一次启动挂的回调，避免多次启动叠加出「第 1/2/3/4 次」刷屏
            for (int i = 0; i < recheckRuns.size(); i++) h.removeCallbacks(recheckRuns.get(i));
            recheckRuns.clear();
            final int[] delays = {3000, 8000, 16000, 30000};
            for (int q = 0; q < delays.length; q++) {
                final int seq = q + 1;
                final Runnable rr = new Runnable() { @Override public void run() {
                    if (!alive || !sp.getBoolean("setAutoSyncOfficial", true)) return;
                    try {
                        pullTunnels();
                        logEx("状态", "I", "启动后第 " + seq
                                + " 次回查官方在线状态 · 同步于 " + officialSyncAt);
                    } catch (Throwable ignored) {}
                } };
                recheckRuns.add(rr);
                h.postDelayed(rr, delays[q]);
            }
            h.postDelayed(new Runnable() {
                @Override public void run() { syncLocalStates(); renderTunnelCards(); }
            }, 1500);
        } catch (Throwable t) { toast("启动失败：" + t.getMessage()); }
    }
    /** 全部停止：停服务 + 清已启动集合 + 删附加配置 + 通知元数据复位。 */
    private void stopChmAll() {
        clearNotifyMeta();
        try {
            startService(new Intent(this, net.lyu323.unified.chm.FrpService.class).setAction(net.lyu323.unified.chm.FrpService.ACTION_STOP));
            darkToast("ChmlFrp 已停止");
            logEx("隧道", "I", "已请求停止全部 ChmlFrp 隧道 · " + activeDetailLine());
        } catch (Throwable t) { toast("停止失败：" + t.getMessage()); }
        clearActiveChm();
        pushChmNotifyMeta(new java.util.ArrayList<Card>());
    }


    // ================================================================ MEF 引擎（ME Frp 5.0 开放 API）
    private static int parseMefId(String id) {
        try { return Integer.parseInt(id.trim()); } catch (Throwable t) { return -1; }
    }
    private java.util.List<Card> mefCards() {
        java.util.ArrayList<Card> out = new java.util.ArrayList<Card>();
        for (int i = 0; i < cards.size(); i++) if ("MEF".equals(cards.get(i).src)) out.add(cards.get(i));
        return out;
    }
    private java.util.List<Card> mefCardsByIds(java.util.LinkedHashSet<Integer> ids) {
        java.util.ArrayList<Card> out = new java.util.ArrayList<Card>();
        for (Integer id : ids)
            for (int i = 0; i < cards.size(); i++) {
                Card c = cards.get(i);
                if ("MEF".equals(c.src) && parseMefId(c.id) == id) { out.add(c); break; }
            }
        return out;
    }
    private String mefToken() { return net.lyu323.unified.mef.MefStore.token(this); }

    private void pullMefRemote() {
        long now = System.currentTimeMillis();
        if (now - lastMefPull < 30000) return;
        lastMefPull = now;
        if (!net.lyu323.unified.mef.MefStore.logged(this)) {
            parseMefNodes(
                    net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_STATUS),
                    net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_CREATE),
                    net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_NAMELIST));
            return;
        }
        pullMefTunnels();
        pullMefUser();
        pullMefNodes();
    }
    private void pullMefTunnels() {
        final String t = mefToken();
        if (t.length() == 0) return;
        officialSyncAt = nowHms();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String r = net.lyu323.unified.mef.MefApi.proxyList(t);
                    net.lyu323.unified.mef.MefStore.save(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_PROXIES, r);
                    parseMefTunnels(r);
                } catch (final Throwable e) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        logEx("MEF", "E", "隧道列表拉取失败：" + e.getMessage());
                    } });
                }
            }
        }, "mef-tunnels").start();
    }
    private void pullMefUser() {
        final String t = mefToken();
        if (t.length() == 0) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String r = net.lyu323.unified.mef.MefApi.userInfo(t);
                    net.lyu323.unified.mef.MefStore.save(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_USER, r);
                    parseMefUser(r);
                } catch (final Throwable e) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        logEx("MEF", "E", "账号资料拉取失败：" + e.getMessage());
                    } });
                }
            }
        }, "mef-user").start();
    }
    private void pullMefNodes() {
        final String t = mefToken();
        if (t.length() == 0) return;
        new Thread(new Runnable() {
            @Override public void run() {
                // 三个来源各自容错：任一失败都不影响其它来源出节点
                try {
                    String st = net.lyu323.unified.mef.MefApi.nodeStatus(t);
                    net.lyu323.unified.mef.MefStore.save(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_STATUS, st);
                } catch (final Throwable e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            logEx("MEF", "E", "节点状态拉取失败：" + e.getMessage());
                        } });
                }
                try {
                    String nl = net.lyu323.unified.mef.MefApi.nodeList(t);
                    net.lyu323.unified.mef.MefStore.save(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_NODELIST, nl);
                } catch (final Throwable e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            logEx("MEF", "E", "节点列表拉取失败：" + e.getMessage());
                        } });
                }
                try {
                    net.lyu323.unified.mef.MefStore.save(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_STATS,
                            net.lyu323.unified.mef.MefApi.statistics());
                    runOnUiThread(new Runnable() { @Override public void run() { renderUser(); } });
                } catch (Throwable ignored) {}
                try {
                    String nl2 = net.lyu323.unified.mef.MefApi.nodeNameList(t);
                    net.lyu323.unified.mef.MefStore.save(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_NAMELIST, nl2);
                } catch (Throwable ignored) {}
                try {
                    String cr = net.lyu323.unified.mef.MefApi.createProxyData(t);
                    net.lyu323.unified.mef.MefStore.save(UnifiedActivity.this,
                            net.lyu323.unified.mef.MefStore.K_CREATE, cr);
                } catch (Throwable ignored) {}
                // 无论上面成败，都用「最新拉到的 + 本机缓存」重算 MEF 节点
                parseMefNodes(
                        net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                                net.lyu323.unified.mef.MefStore.K_STATUS),
                        net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                                net.lyu323.unified.mef.MefStore.K_CREATE),
                        net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                                net.lyu323.unified.mef.MefStore.K_NAMELIST));
            }
        }, "mef-nodes").start();
    }

    /** 官方列表关键字段摘要，用于发现「官方 App 改了、本机没同步」。 */
    private static String mefProxiesDigest(org.json.JSONArray ps) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ps.length(); i++) {
            org.json.JSONObject o = ps.optJSONObject(i);
            if (o == null) continue;
            b.append(pick(o, "proxyId", "id")).append('|')
             .append(pick(o, "proxyName", "name")).append('|')
             .append(pick(o, "proxyType", "type")).append('|')
             .append(pick(o, "localIp", "localIP")).append('|')
             .append(pick(o, "localPort", "local_port")).append('|')
             .append(pick(o, "remotePort")).append('|')
             .append(pick(o, "nodeId", "nodeid")).append('|')
             .append(pick(o, "domain", "customDomains")).append('|')
             .append(pick(o, "isDisabled", "isBanned")).append(';');
        }
        return b.toString();
    }
    /** ["a.com","b.com"] / "a.com" → a.com, b.com；其它原样返回。 */
    private static String cleanDomainText(String s) {
        String q = s == null ? "" : s.trim();
        if (q.startsWith("[") && q.endsWith("]")) {
            try {
                org.json.JSONArray a = new org.json.JSONArray(q);
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < a.length(); i++) {
                    String x = a.optString(i, "").trim();
                    if (x.length() == 0) continue;
                    if (b.length() > 0) b.append(", ");
                    b.append(x);
                }
                return b.toString();
            } catch (Throwable ignored) {}
            q = q.substring(1, q.length() - 1).trim();
        }
        q = q.replace("\"", "").replace("'", "").trim();
        if (q.contains(",")) q = q.split(",")[0].trim();
        return q;
    }
    /** 手动强制同步：清旧启动配置 + 绕过 30 秒节流重拉官方列表/资料/节点。 */
    private void mefForceSync() { mefForceSync(true); }
    private void mefForceSync(boolean notify) {
        try {
            net.lyu323.unified.mef.MefConfig.clearExcept(UnifiedActivity.this,
                    new java.util.ArrayList<String>());
        } catch (Throwable ignored) {}
        lastMefPull = 0;
        pullMefRemote();
        if (notify) {
            logDiag("I", "MEF同步", "已手动强制同步官方配置",
                    "清理旧 mef_*.conf 并按 /auth/proxy/list、/auth/user/info、/auth/node/list 重拉",
                    "官方 App 改过配置后用这个入口，能立刻看到变化并让下次启动用新配置");
            toast("正在向官方强制同步隧道配置…");
        }
    }

    /** 官方 /auth/proxy/list：data.nodes[] + data.proxies[]，字段全部按官方名取，不编值。 */
    private void parseMefTunnels(String body) {
        org.json.JSONObject d = net.lyu323.unified.mef.MefApi.dataObject(body);
        if (d == null) return;
        org.json.JSONArray ps = d.optJSONArray("proxies");
        if (ps == null) return;
        org.json.JSONArray ns = d.optJSONArray("nodes");
        java.util.LinkedHashMap<String, String> nodeNames = new java.util.LinkedHashMap<String, String>();
        if (ns != null) for (int i = 0; i < ns.length(); i++) {
            org.json.JSONObject o = ns.optJSONObject(i);
            if (o != null) nodeNames.put(pick(o, "nodeId", "id", "nodeid"),
                    pick(o, "name", "nodeName", "hostname"));
        }
        java.util.ArrayList<Card> fresh = new java.util.ArrayList<Card>();
        for (int i = 0; i < ps.length(); i++) {
            org.json.JSONObject o = ps.optJSONObject(i);
            if (o == null) continue;
            Card c = new Card();
            c.src = "MEF";
            c.id = pick(o, "proxyId", "proxyid", "id");
            c.name = pick(o, "proxyName", "name", "proxyname");
            c.type = pick(o, "proxyType", "type");
            c.official = officialState(pick(o, "isOnline", "online", "state"));
            if ("true".equalsIgnoreCase(pick(o, "isBanned"))) c.flag = "已封禁";
            else if ("true".equalsIgnoreCase(pick(o, "isDisabled"))) c.flag = "已禁用";
            c.node = nodeNames.containsKey(pick(o, "nodeId", "nodeid"))
                    ? nodeNames.get(pick(o, "nodeId", "nodeid")) : "";
            String dom = pick(o, "domain", "customDomains", "subdomain");
            if (dom.length() == 0) dom = pick(o, "remotePort", "remote_port");
            c.domain = cleanDomainText(dom);
            c.conn = pick(o, "curConns", "cur_conns", "connections");
            String lip = pick(o, "localIp", "localIP", "local_ip");
            String loc = pick(o, "locations");
            String lpt = pick(o, "localPort", "local_port");
            if (lip.length() > 0 || lpt.length() > 0)
                c.extra = (lip.length() > 0 ? lip : "127.0.0.1") + ":" + lpt
                        + (loc.length() > 0 ? "  ·  " + loc : "")
                        + (c.conn.length() > 0 ? "  ·  连接 " + c.conn : "");
            try {
                c.raw = new org.json.JSONObject(o.toString());
                if (c.node.length() > 0) c.raw.put("nodeName", c.node);
                if (c.domain.length() > 0) c.raw.put("connectaddress", c.domain);
            } catch (Throwable t) { c.raw = o; }
            fresh.add(c);
        }
        java.util.ArrayList<Card> keep = new java.util.ArrayList<Card>();
        for (int i = 0; i < cards.size(); i++) if (!"MEF".equals(cards.get(i).src)) keep.add(cards.get(i));
        cards.clear(); cards.addAll(keep); cards.addAll(fresh);
        String dig = mefProxiesDigest(ps);
        String oldDig = sp.getString("mefProxiesDigest", "");
        if (dig.length() > 0 && oldDig.length() > 0 && !dig.equals(oldDig)) {
            try {
                net.lyu323.unified.mef.MefConfig.clearExcept(UnifiedActivity.this,
                        new java.util.ArrayList<String>());
            } catch (Throwable ignored) {}
            logDiag("I", "MEF同步", "官方隧道配置有变化，已按 /auth/proxy/list 刷新并清理旧启动配置",
                    "隧道 " + ps.length() + " 条 · 字段摘要与上次不同（名称/类型/本地端口/域名/节点/禁用状态之一变化）",
                    "下次启动会重新向官方拉配置；点 ⋮「强制同步官方配置」也可立即重拉");
            runOnUiThread(new Runnable() { @Override public void run() {
                toast("官方隧道配置已变化，已同步到本机");
            } });
        }
        if (dig.length() > 0) sp.edit().putString("mefProxiesDigest", dig).commit();
        syncLocalStates();
        refreshInfo();
        runOnUiThread(new Runnable() { @Override public void run() {
            renderTunnelCards(); renderNodeCards();
        } });
    }

    private void parseMefUser(String body) {
        org.json.JSONObject d = net.lyu323.unified.mef.MefApi.dataObject(body);
        if (d == null) return;
        String un = pick(d, "username", "name"), mail = pick(d, "email", "mail");
        java.util.LinkedHashMap<String, String> f = new java.util.LinkedHashMap<String, String>();
        putIf(f, "用户 ID", pick(d, "userId", "userid", "id"));
        // 重点：剩余流量。官方 traffic 以 MB(MiB) 计，41984 -> 41.00 GiB
        String traffic = pick(d, "traffic", "remainingTraffic", "leftTraffic");
        if (traffic.length() > 0) putIf(f, "剩余流量", mefTrafficText(traffic));
        // 重点：带宽。官方 inBound/outBound 以 KB/s 计，1280 -> 10 Mbps
        String in = pick(d, "inBound", "inbound"), out = pick(d, "outBound", "outbound");
        if (in.length() > 0 || out.length() > 0)
            putIf(f, "享有带宽 (上/下)", mefBandwidthText(out) + " / " + mefBandwidthText(in));
        String used = pick(d, "usedProxies", "used_proxies"), lim = pick(d, "maxProxies", "max_proxies");
        if (lim.length() > 0) putIf(f, "隧道限制", (used.length() > 0 ? used : String.valueOf(mefCards().size())) + " / " + lim);
        putIf(f, "用户组", pick(d, "friendlyGroup", "group"));
        putIf(f, "实名认证", friendlyBool(pick(d, "isRealname", "is_realname"), "已实名", "未实名"));
        putIf(f, "今日签到", friendlyBool(pick(d, "todaySigned", "today_signed"), "已签到", "未签到"));
        putIf(f, "账号状态", statusTextMef(pick(d, "status")));
        putIf(f, "注册时间", unixBeijing(pick(d, "regTime", "regtime")));
        putIf(f, "会员到期", unixBeijing(pick(d, "vipExpireTime")));
        putIf(f, "实名次数", pick(d, "realnameTimes"));
        putIf(f, "封禁原因", pick(d, "banReason"));
        putIf(f, "原始用户组", pick(d, "group"));
        if (traffic.length() > 0) putIf(f, "官方流量值", traffic + " MB");
        if (in.length() > 0) putIf(f, "官方入站值", in + " KB/s");
        if (out.length() > 0) putIf(f, "官方出站值", out + " KB/s");
        if (!f.isEmpty() || un.length() > 0 || mail.length() > 0) {
            mefUserTitle = un; mefUserMail = mail;
            mefUserFields.clear(); mefUserFields.putAll(f);
            runOnUiThread(new Runnable() { @Override public void run() { renderUser(); } });
        }
    }

    /** 官方 traffic 以 MB 计；转成 GF 首页那种 41.00 GiB 口径。 */
    private static String mefTrafficText(String raw) {
        if (raw == null || raw.trim().length() == 0) return "";
        try {
            double mb = Double.parseDouble(raw.trim());
            if (mb < 0) return "";
            double gib = mb / 1024d;
            if (gib >= 1) return String.format(java.util.Locale.getDefault(), "%.2f GiB", gib);
            return String.format(java.util.Locale.getDefault(), "%.2f MiB", mb);
        } catch (Throwable t) { return raw; }
    }
    /** 官方 inBound/outBound 以 KB/s 计；1280 KB/s = 10 Mbps。 */
    private static String mefBandwidthText(String raw) {
        if (raw == null || raw.trim().length() == 0) return "—";
        try {
            double kb = Double.parseDouble(raw.trim());
            if (kb <= 0) return "—";
            return String.format(java.util.Locale.getDefault(), "%.0f Mbps", kb / 128d);
        } catch (Throwable t) { return raw; }
    }
    private static String friendlyBool(String v, String yes, String no) {
        String q = v == null ? "" : v.trim().toLowerCase();
        if (q.equals("true") || q.equals("1") || q.equals("yes") || q.contains("已")) return yes;
        if (q.equals("false") || q.equals("0") || q.equals("no") || q.contains("未")) return no;
        return v;
    }

    private static String unixBeijing(String s) {
        if (s.length() == 0) return "";
        try {
            long v = (long) Double.parseDouble(s);
            if (v > 100000000000L) v /= 1000L;
            java.text.SimpleDateFormat o = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS",
                    java.util.Locale.getDefault());
            o.setTimeZone(java.util.TimeZone.getTimeZone("GMT+08:00"));
            return o.format(new java.util.Date(v * 1000L));
        } catch (Throwable t) { return s; }
    }
    private static String statusTextMef(String s) {
        if (s.equals("0")) return "正常";
        if (s.equals("1")) return "封禁";
        if (s.equals("2")) return "流量超限";
        return s;
    }
    /** 全站统计来自官方 /public/statistics：users / nodes / proxies / traffic。 */
    private String mefGlobalStats() {
        try {
            String body = net.lyu323.unified.mef.MefStore.cache(this,
                    net.lyu323.unified.mef.MefStore.K_STATS);
            org.json.JSONObject d = net.lyu323.unified.mef.MefApi.dataObject(body);
            if (d == null) return "";
            String u = pick(d, "users"), n = pick(d, "nodes"), px = pick(d, "proxies");
            String tr = humanBytes(pick(d, "traffic"));
            if (u.length() == 0 && n.length() == 0) return "";
            return "全站 " + (u.length() > 0 ? "用户 " + u : "") + (n.length() > 0 ? "  ·  节点 " + n : "")
                    + (px.length() > 0 ? "  ·  在线隧道 " + px : "") + (tr.length() > 0 ? "  ·  承载流量 " + tr : "");
        } catch (Throwable t) { return ""; }
    }
    /**
     * ME Frp 节点：以官方 /auth/node/list 为主列表，/auth/node/status 补状态与负载，
     * /auth/createProxyData 与缓存的 /auth/node/list 补地区、带宽、端口段。
     *
     * 之前只以 /auth/node/status 为主，官方该端点空或失败时 MEF 节点会一个都不显示。
     * 现在任一数据源可用都能出卡片；所有对 nodes 的写操作统一放 UI 线程，避免与渲染竞态。
     */
    private void parseMefNodes(String statusBody, String createBody, String nameBody) {
        final java.util.LinkedHashMap<String, org.json.JSONObject> listMap =
                new java.util.LinkedHashMap<String, org.json.JSONObject>();
        final java.util.LinkedHashMap<String, org.json.JSONObject> statusMap =
                new java.util.LinkedHashMap<String, org.json.JSONObject>();
        final java.util.LinkedHashMap<String, org.json.JSONObject> extraMap =
                new java.util.LinkedHashMap<String, org.json.JSONObject>();

        String nlCache = net.lyu323.unified.mef.MefStore.cache(UnifiedActivity.this,
                net.lyu323.unified.mef.MefStore.K_NODELIST);
        collectMefNodeMap(net.lyu323.unified.mef.MefApi.dataArray(nlCache), listMap);
        collectMefNodeMap(net.lyu323.unified.mef.MefApi.dataArray(statusBody), statusMap);

        org.json.JSONObject cd = net.lyu323.unified.mef.MefApi.dataObject(createBody);
        org.json.JSONArray cn = cd == null ? null : cd.optJSONArray("nodes");
        if (cn == null) cn = net.lyu323.unified.mef.MefApi.dataArray(createBody);
        collectMefNodeMap(cn, extraMap);
        // 列表缓存里的元数据也补进 extra（/auth/node/list 的字段比 createProxyData 更全）
        for (java.util.Map.Entry<String, org.json.JSONObject> e : listMap.entrySet()) {
            org.json.JSONObject old = extraMap.get(e.getKey());
            if (old == null) extraMap.put(e.getKey(), e.getValue());
            else mergeMefNodeJson(old, e.getValue());
        }

        // v5.5.0：官方 42 个节点散落在 /auth/node/list、/auth/node/status、
        // /auth/node/nameList、/auth/createProxyData 四个源，旧版只用 list 一个源
        // 会只剩用户可建的 3 个。现在取四个源的并集，字段按 nodeId 合并。
        final java.util.LinkedHashMap<String, org.json.JSONObject> base =
                new java.util.LinkedHashMap<String, org.json.JSONObject>();
        collectMefNodeMap(net.lyu323.unified.mef.MefApi.dataArray(nameBody), base);
        for (java.util.Map.Entry<String, org.json.JSONObject> e : extraMap.entrySet()) {
            org.json.JSONObject old = base.get(e.getKey());
            if (old == null) base.put(e.getKey(), e.getValue());
            else mergeMefNodeJson(old, e.getValue());
        }
        for (java.util.Map.Entry<String, org.json.JSONObject> e : statusMap.entrySet()) {
            org.json.JSONObject old = base.get(e.getKey());
            if (old == null) base.put(e.getKey(), e.getValue());
            else mergeMefNodeJson(old, e.getValue());
        }
        for (java.util.Map.Entry<String, org.json.JSONObject> e : listMap.entrySet()) {
            org.json.JSONObject old = base.get(e.getKey());
            if (old == null) base.put(e.getKey(), e.getValue());
            else mergeMefNodeJson(old, e.getValue());
        }
        if (base.isEmpty()) {
            runOnUiThread(new Runnable() { @Override public void run() { renderNodeCards(); } });
            return;
        }

        final java.util.ArrayList<NodeCard> fresh = new java.util.ArrayList<NodeCard>();
        for (java.util.Map.Entry<String, org.json.JSONObject> ent : base.entrySet()) {
            String id = ent.getKey();
            org.json.JSONObject o = ent.getValue();
            org.json.JSONObject st = statusMap.get(id);
            org.json.JSONObject ex = extraMap.get(id);
            NodeCard n = new NodeCard();
            n.src = "MEF";
            n.id = id;
            n.name = pick(o, "name", "nodeName", "hostname");
            n.state = officialState(pick(st == null ? o : st, "isOnline", "online", "state"));
            if (n.state.length() == 0) n.state = officialState(pick(o, "isOnline", "online", "state"));
            n.load = pick(st == null ? o : st, "loadPercent", "load_percent");
            n.ver = pick(st == null ? o : st, "version");
            n.uptime = uptimeText(pick(st == null ? o : st, "uptime"));
            n.tunnelCount = pick(st == null ? o : st, "onlineProxy", "online_proxy");
            n.connCount = pick(st == null ? o : st, "curConns", "cur_conns", "onlineClient");
            n.trafficOut = humanBytes(pick(st == null ? o : st,
                    "totalTrafficOut", "total_traffic_out"));
            n.todayIn = humanBytes(pick(st == null ? o : st,
                    "totalTrafficIn", "total_traffic_in"));
            n.todayOut = n.trafficOut;
            n.collectState = "正常";
            if (ex != null) {
                n.area = pick(ex, "region");
                n.group = pick(ex, "allowGroup", "allow_group");
                n.notes = pick(ex, "description");
                String ap = pick(ex, "allowPort", "allow_port");
                if (ap.length() > 0) n.notes = (n.notes.length() > 0 ? n.notes + "  ·  " : "")
                        + "可用端口 " + ap;
                n.ip = pick(ex, "hostname", "host");
                n.proto = pick(ex, "allowType", "allow_type").replace(';', '/').toUpperCase();
                String bw = pick(ex, "bandwidth");
                if (bw.length() > 0) n.bwPct = bw;
                if (n.state.length() == 0) n.state = officialState(pick(ex, "isOnline"));
                if (n.name.length() == 0) n.name = pick(ex, "name", "nodeName");
            }
            if (n.proto.length() == 0) n.proto = "TCP / UDP / HTTP / HTTPS（官方未给白名单）";
            if (n.name.length() > 0 || n.id.length() > 0) fresh.add(n);
        }
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (!fresh.isEmpty()) {
                    java.util.ArrayList<NodeCard> keep = new java.util.ArrayList<NodeCard>();
                    for (int i = 0; i < nodes.size(); i++)
                        if (!"MEF".equals(nodes.get(i).src)) keep.add(nodes.get(i));
                    nodes.clear(); nodes.addAll(keep); nodes.addAll(fresh);
                }
                renderNodeCards();
            }
        });
    }

    /** 把官方节点数组按 nodeId 收进 Map，兼容 data 为数组或 {nodes:[...]} 两种形态。 */
    private static void collectMefNodeMap(org.json.JSONArray a,
                                          java.util.LinkedHashMap<String, org.json.JSONObject> out) {
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            org.json.JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            String id = pick(o, "nodeId", "id", "nodeid", "node_id");
            if (id.length() == 0) continue;
            org.json.JSONObject prev = out.get(id);
            if (prev == null) out.put(id, o);
            else mergeMefNodeJson(prev, o);
        }
    }
    /** 只补空字段，不覆盖已有真值。 */
    private static void mergeMefNodeJson(org.json.JSONObject dst, org.json.JSONObject src) {
        if (src == null) return;
        java.util.Iterator<String> it = src.keys();
        while (it.hasNext()) {
            String k = it.next();
            Object v = src.opt(k);
            if (v == null || "null".equals(String.valueOf(v))) continue;
            if (v instanceof String && ((String) v).length() == 0) continue;
            Object old = dst.opt(k);
            if (old == null || "null".equals(String.valueOf(old))
                    || (old instanceof String && ((String) old).length() == 0)) {
                try { dst.put(k, v); } catch (Throwable ignored) {}
            }
        }
    }

    private View mefFieldCell(final String key) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(0, dp(8), dp(8), 0);
        c.addView(sub(key, 10), lp(0, 0));
        String val = mefUserFields.get(key) == null ? "—" : mefUserFields.get(key);
        TextView v = title(val, fitFieldSize(val), true);
        v.setSingleLine(false); v.setMaxLines(2);
        v.setLineSpacing(2f, 1.05f);
        c.addView(v, lp(0, 2));
        return c;
    }

    private void pasteMefTokenDialog() {
        final EditText e = new EditText(this);
        e.setHint("粘贴 ME Frp 账户访问密钥");
        e.setSingleLine(true);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        niceBuilder().setTitle("登录 ME Frp").setView(e)
            .setPositiveButton("保存并验证", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    final String t = e.getText().toString().trim();
                    if (t.length() < 8) { toast("访问密钥太短"); return; }
                    net.lyu323.unified.mef.MefStore.saveToken(UnifiedActivity.this, t);
                    toast("正在向官方验证密钥…");
                    new Thread(new Runnable() {
                        @Override public void run() {
                            try {
                                final String r = net.lyu323.unified.mef.MefApi.userInfo(t);
                                runOnUiThread(new Runnable() { @Override public void run() {
                                    parseMefUser(r); dismissLogin(); refreshInfo();
                                    lastMefPull = 0; pullMefRemote();
                                    toast("ME Frp 登录成功");
                                    logEx("MEF", "I", "访问密钥验证成功 · 官方已返回账号资料");
                                } });
                            } catch (final Throwable ex) {
                                runOnUiThread(new Runnable() { @Override public void run() {
                                    logEx("MEF", "E", "密钥验证失败：" + ex.getMessage());
                                    TextView tv = new TextView(UnifiedActivity.this);
                                    tv.setText("官方返回：" + ex.getMessage()
                                            + "\n\n密钥已保存在本机，可稍后重试；也可到管理面板重新生成访问密钥。");
                                    tv.setTextSize(13); tv.setTextColor(TEXT);
                                    View ok = btn("知道了", true, null);
                                    final AlertDialog[] hd = new AlertDialog[1];
                                    ok.setOnClickListener(new View.OnClickListener() {
                                        @Override public void onClick(View v) {
                                            try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
                                        }
                                    });
                                    hd[0] = cardDialog("ME Frp 验证失败", "密钥已存本机", tv, new View[]{ok});
                                } });
                            }
                        }
                    }, "mef-login").start();
                }
            }).setNegativeButton("取消", null).show();
    }

    // ================================================================ ME Frp 登录 / 一键授权 / 工具箱

    private long mefLoginSeen = 0;

    /** 浏览器一键授权写完凭据后，主界面据此自动同步官方账号资料与隧道。 */
    private void mefAuthRefresh() {
        long at = net.lyu323.unified.mef.MefStore.loginAt(this);
        if (at > 0 && at != mefLoginSeen) {
            mefLoginSeen = at;
            refreshInfo(); renderUser();
            lastMefPull = 0; pullMefRemote();
            logEx("MEF", "I", "检测到 ME Frp 登录态更新，已同步官方资料与隧道");
        }
    }

    private interface MefTask { String run() throws Exception; }
    private interface MefDone { void on(String body); }
    private interface MefPromptDone { void on(String s); }
    private interface MefPrompt2Done { void on(String a, String b); }

    /** 统一异步执行：网络一律放子线程，结果回主线程。 */
    private void mefRun(final String title, final MefTask task, final MefDone done) {
        toast(title + "…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String body = task.run();
                    runOnUiThread(new Runnable() {
                        @Override public void run() { try { done.on(body); } catch (Throwable t) { mefError(title, t); } }
                    });
                } catch (final Throwable e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { mefError(title, e); }
                    });
                }
            }
        }, "mef-task").start();
    }
    private void mefError(String title, Throwable t) {
        String m = t == null ? "未知错误" : String.valueOf(t.getMessage());
        logDiag("E", "MEF登录", title + "失败", m, mefLoginAdvice(m));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView why = title(m, 13, false);
        why.setTextColor(TEXT);
        body.addView(why, lp(0, 0));
        body.addView(hair(10), new LinearLayout.LayoutParams(MATCH, 1));
        body.addView(sub(mefLoginAdvice(m), 11), lp(0, 10));
        final AlertDialog[] hd = new AlertDialog[1];
        View retry = btn("浏览器授权登录", true, null);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
                startMefBrowserAuth();
            }
        });
        View ok = btn("关闭", false, null);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
            }
        });
        hd[0] = cardDialog(title + "失败", "ME Frp 登录", body, new View[]{retry, ok});
    }
    /** 按官方返回的错误给能照做的一句话。 */
    private static String mefLoginAdvice(String raw) {
        if (raw == null) return "可改用「浏览器授权登录」或粘贴访问密钥";
        String s = raw.toLowerCase();
        if (s.contains("404") || s.contains("api server is ok"))
            return "官方已下线或调整该免密登录端点，请改用「浏览器授权登录」（官网登录→复制访问密钥→回 App 自动完成）";
        if (s.contains("403") || s.contains("invalid solution") || s.contains("cap.js")
                || s.contains("人机验证") || s.contains("验证码") || s.contains("captcha"))
            return "官方人机验证(Cap.js)未完成，App 内直连会被网关拦；请改用「浏览器授权登录」"
                    + "（官网登录→复制访问密钥→回 App 自动完成），重试或切网络无效";
        if (s.contains("401") || s.contains("密钥无效") || s.contains("token"))
            return "访问密钥无效或已重置，请到 ME Frp 面板重新生成后粘贴";
        if (s.contains("400")) return "请求参数不被官方接受，可改用浏览器授权登录或粘贴访问密钥";
        if (s.contains("waf") || s.contains("拦截"))
            return "请求被官方 CDN/WAF 拦截，请改用「浏览器授权登录」在官网完成验证";
        return "可改用「浏览器授权登录」或粘贴访问密钥；日志页有完整原因";
    }
    /** 工具箱通用：跑一个官方接口，把官方原始返回展示出来。 */
    private void mefTool(final String title, MefTask task) {
        mefRun(title, task, new MefDone() {
            @Override public void on(String body) { mefResult(title, body); }
        });
    }
    /** 把 {code,data,message} 里的 data 格式化展示；data 为空时展示整包。 */
    private String mefPretty(String body) {
        try {
            org.json.JSONObject o = new org.json.JSONObject(body);
            Object d = o.opt("data");
            if (d instanceof org.json.JSONObject) return ((org.json.JSONObject) d).toString(2);
            if (d instanceof org.json.JSONArray) return ((org.json.JSONArray) d).toString(2);
            if (d != null && !"null".equals(String.valueOf(d))) return String.valueOf(d);
            return o.toString(2);
        } catch (Throwable t) {
            return body == null ? "" : (body.length() > 4000 ? body.substring(0, 4000) + "…" : body);
        }
    }
    private void mefResult(String title, String body) {
        TextView tv = new TextView(this);
        tv.setText(mefPretty(body)); tv.setTextSize(12); tv.setTextColor(TEXT);
        tv.setPadding(dp(4), dp(4), dp(4), dp(4));
        tv.setTextIsSelectable(true);
        ScrollView sv = mefScroll(tv, 300);
        View ok = btn("知道了", true, null);
        final AlertDialog[] hd = new AlertDialog[1];
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
            }
        });
        hd[0] = cardDialog(title, "ME Frp 官方原始返回", sv, new View[]{ok});
    }
    private void mefNotice(String title, String msg, final View.OnClickListener extra, String extraText) {
        TextView tv = new TextView(this);
        tv.setText(msg); tv.setTextSize(13); tv.setTextColor(TEXT);
        tv.setPadding(dp(4), dp(4), dp(4), dp(4));
        java.util.ArrayList<View> fs = new java.util.ArrayList<View>();
        if (extra != null) {
            View b = btn(extraText, false, null);
            final AlertDialog[] box = new AlertDialog[1];
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (box[0] != null) box[0].dismiss(); } catch (Throwable ignored) {}
                    extra.onClick(v);
                }
            });
            fs.add(b);
            View ok = btn("关闭", true, null);
            ok.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (box[0] != null) box[0].dismiss(); } catch (Throwable ignored) {}
                }
            });
            fs.add(ok);
            box[0] = cardDialog(title, "ME Frp", tv, fs.toArray(new View[0]));
        } else {
            View ok = btn("知道了", true, null);
            final AlertDialog[] box = new AlertDialog[1];
            ok.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (box[0] != null) box[0].dismiss(); } catch (Throwable ignored) {}
                }
            });
            box[0] = cardDialog(title, "ME Frp", tv, new View[]{ok});
        }
    }
    /** 多按钮弹窗统一放进可滚动容器，避免小屏被裁切。 */
    private ScrollView mefScroll(View v, int heightDp) {
        ScrollView sv = new ScrollView(this);
        sv.addView(v, new ScrollView.LayoutParams(MATCH, WRAP));
        sv.setLayoutParams(new LinearLayout.LayoutParams(MATCH, dp(heightDp)));
        return sv;
    }
    private EditText mefInput(String hint, boolean password) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setSingleLine(true);
        e.setPadding(dp(12), dp(9), dp(12), dp(9));
        if (password) e.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return e;
    }
    private void mefPrompt(String title, String hint, final MefPromptDone done) {
        final EditText e = mefInput(hint, false);
        niceBuilder().setTitle(title).setView(e)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String v = e.getText().toString().trim();
                        if (v.length() == 0) { toast("请输入内容"); return; }
                        done.on(v);
                    }
                }).setNegativeButton("取消", null).show();
    }
    private void mefPrompt2(String title, String h1, String h2, final MefPrompt2Done done) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(14), dp(6), dp(14), dp(4));
        final EditText e1 = mefInput(h1, false), e2 = mefInput(h2, true);
        b.addView(e1, lp(0, 4)); b.addView(e2, lp(0, 6));
        niceBuilder().setTitle(title).setView(b)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String a = e1.getText().toString().trim(), c = e2.getText().toString().trim();
                        if (a.length() == 0 || c.length() == 0) { toast("请填完整"); return; }
                        done.on(a, c);
                    }
                }).setNegativeButton("取消", null).show();
    }

    /** 登录方式总入口：全部走官方接口，令牌只存本机。 */
    private void mefLoginMethodsDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(8), dp(18), dp(6));
        b.addView(sub("推荐浏览器授权：在官网完成官方人机验证/账号密码/通行密钥登录，"
                + "复制访问密钥后回到 App 自动完成，令牌只存本机。", 11), lp(0, 0));
        b.addView(btn("浏览器授权登录（OAuth 式）", true, new View.OnClickListener() {
            @Override public void onClick(View v) { startMefBrowserAuth(); }
        }), lp(0, 8));
        b.addView(btn("已复制密钥？自动识别", false, new View.OnClickListener() {
            @Override public void onClick(View v) { checkMefClipboard(true); }
        }), lp(0, 5));
        b.addView(hair(9));
        b.addView(sub("官方已下线免密登录链接端点，App 内账号密码登录需通过官网人机验证；"
                + "统一由官网登录页完成，再复制访问密钥回 App。", 10), lp(0, 8));
        b.addView(hair(9));
        b.addView(btn("注册账号 / 找回密码", false, new View.OnClickListener() {
            @Override public void onClick(View v) { mefAccountDialog(); }
        }), lp(0, 6));
        b.addView(btn("粘贴 MEF 访问密钥", false, new View.OnClickListener() {
            @Override public void onClick(View v) { pasteMefTokenDialog(); }
        }), lp(0, 5));
        b.addView(btn("ME Frp 工具箱", false, new View.OnClickListener() {
            @Override public void onClick(View v) { mefToolboxDialog(); }
        }), lp(0, 5));
        b.addView(btn("打开 ME Frp 面板", false, new View.OnClickListener() {
            @Override public void onClick(View v) { openUrl(net.lyu323.unified.mef.MefApi.PANEL); }
        }), lp(0, 5));
        niceBuilder().setTitle("ME Frp 登录").setView(mefScroll(b, 420))
                .setNegativeButton("取消", null).show();
    }

    /** 浏览器授权登录：完全走官网公开登录页，绕开 App 内 Cap.js 被网关拦的问题。 */
    private void startMefBrowserAuth() {
        mefAuthPending = true;
        mefAuthPendingAt = System.currentTimeMillis();
        logDiag("I", "MEF登录", "开始浏览器授权登录",
                "官网登录页承担官方人机验证(Cap.js)、账号密码与通行密钥",
                "登录后点面板「复制访问密钥」，回到本 App 会自动识别并完成登录");
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView tip = title("① 打开官网登录页，用账号密码 / 通行密钥完成官方人机验证\n"
                + "② 在面板「用户信息」里点「复制访问密钥」\n"
                + "③ 回到本 App，自动识别剪贴板完成登录", 13, false);
        tip.setTextColor(TEXT); tip.setLineSpacing(dp(3), 1f);
        body.addView(tip, lp(0, 0));
        body.addView(sub("令牌只保存在本机，不会上传；等价于 OAuth 授权，由官网页面完成验证。", 10), lp(0, 10));
        final AlertDialog[] hd = new AlertDialog[1];
        View open = btn("打开官网登录", true, null);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
                openUrl("https://www.mefrp.com/auth/pwd-login");
                toast("登录后在面板点「复制访问密钥」，回到 App 自动完成");
            }
        });
        View panel = btn("打开面板", false, null);
        panel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
                openUrl(net.lyu323.unified.mef.MefApi.PANEL);
            }
        });
        View paste = btn("识别密钥", false, null);
        paste.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
                checkMefClipboard(true);
            }
        });
        hd[0] = cardDialog("浏览器授权登录（OAuth 式）", "ME Frp 官方登录", body,
                new View[]{open, panel, paste});
    }

    /** 从剪贴板识别官方访问密钥；只在授权等待中或用户主动点按钮时触发。 */
    private void checkMefClipboard(boolean manual) {
        if (!manual && (!mefAuthPending
                || System.currentTimeMillis() - mefAuthPendingAt > 10 * 60 * 1000L)) return;
        String text = "";
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0)
                text = String.valueOf(cm.getPrimaryClip().getItemAt(0).getText());
        } catch (Throwable t) { text = ""; }
        final String token = mefTokenFromClipboard(text);
        if (token.length() < 8) {
            if (manual) toast("剪贴板里没识别到访问密钥，请先到面板复制");
            return;
        }
        mefAuthPending = false;
        niceBuilder().setTitle("识别到 ME Frp 访问密钥")
                .setMessage("来源：剪贴板（" + token.length() + " 位，已隐藏）\n\n确认后写入本机并刷新账号与隧道。")
                .setPositiveButton("完成登录", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        mefLoginDone("浏览器授权登录", token, "");
                    }
                }).setNegativeButton("取消", null).show();
    }

    /** 宽松识别：Bearer 前缀、token= 链接、或纯密钥串（JWT / 十六进制 / base64url）。 */
    private static String mefTokenFromClipboard(String s) {
        if (s == null) return "";
        String t = s.trim();
        int p = t.indexOf("token=");
        if (p >= 0) {
            t = t.substring(p + 6);
            int e = t.indexOf('&');
            if (e >= 0) t = t.substring(0, e);
            try { t = java.net.URLDecoder.decode(t, "UTF-8"); } catch (Throwable ignored) {}
        }
        if (t.toLowerCase().startsWith("bearer ")) t = t.substring(7).trim();
        t = t.replace("\n", "").replace("\r", "").trim();
        if (t.matches("[A-Za-z0-9._\\-]{16,512}")) return t;
        return "";
    }

    /** 官方 /public/mlogin/link：callback 优先指回 App，失败回落官方 mverify 页面。 */
    private void mefMagicLinkDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(8), dp(18), dp(4));
        b.addView(sub("填用户名或邮箱，我们会请官方发送一封登录链接邮件。", 11), lp(0, 0));
        final EditText e = mefInput("用户名或邮箱", false);
        b.addView(e, lp(0, 10));
        b.addView(btn("发送登录链接", true, new View.OnClickListener() {
            @Override public void onClick(View v) { mefSendMagicLink(e); }
        }), lp(0, 8));
        b.addView(btn("已有链接？粘贴 mid 完成登录", false, new View.OnClickListener() {
            @Override public void onClick(View v) { mefMidDialog(); }
        }), lp(0, 5));
        final AlertDialog[] hd = new AlertDialog[1];
        hd[0] = niceBuilder().setTitle("浏览器一键授权").setView(b)
                .setNegativeButton("取消", null).show();
    }
    private void mefSendMagicLink(final EditText e) {
        // 官方 /public/mlogin/link 已返回 404，不再发起必失败的请求
        startMefBrowserAuth();
        toast("官方免密登录端点已下线，请在官网登录后复制访问密钥");
        return;
    }
    private void mefSendMagicLinkDisabled(final EditText e) {
        final String user = e.getText().toString().trim();
        if (user.length() == 0) { toast("请输入用户名或邮箱"); return; }
        mefRun("正在发送一键授权邮件", new MefTask() {
            @Override public String run() throws Exception {
                String cap = net.lyu323.unified.mef.MefAuthApi.captchaOrEmpty();
                Throwable last = null;
                String[] cbs = {net.lyu323.unified.mef.MefAuthApi.APP_CALLBACK,
                        net.lyu323.unified.mef.MefAuthApi.OFFICIAL_CALLBACK};
                for (String cb : cbs) {
                    try { return net.lyu323.unified.mef.MefAuthApi.magicLink(user, cb, cap); }
                    catch (Throwable t) { last = t; }
                }
                // 人机验证不可用时再按官方免验证通道试一次
                if (cap.length() > 0) {
                    try { return net.lyu323.unified.mef.MefAuthApi.magicLink(user,
                            net.lyu323.unified.mef.MefAuthApi.OFFICIAL_CALLBACK, ""); }
                    catch (Throwable ignored) {}
                }
                String em = last != null && last.getMessage() != null ? last.getMessage() : "";
                if (em.contains("404") || em.toLowerCase().contains("api server is ok"))
                    throw new IllegalStateException("官方免密登录端点已下线（HTTP 404），请改用浏览器授权登录");
                throw new IllegalStateException("官方未接受登录链接请求" + (em.length() > 0 ? " · " + em : ""));
            }
        }, new MefDone() {
            @Override public void on(String body) {
                logEx("MEF", "I", "Magic Link 已发送 · 用户 " + user + " · " + net.lyu323.unified.mef.MefApi.clipText(body));
                mefNotice("登录链接已发送",
                        "请到邮箱查收 ME Frp 的登录邮件并点开链接。\n\n"
                        + "若链接直接跳回本 App，登录会自动完成；若浏览器打开的是官方页面，"
                        + "复制地址栏链接（或只复制 mid），回到这里用「粘贴登录链接 / mid」完成登录。",
                        new View.OnClickListener() {
                            @Override public void onClick(View v) { mefMidDialog(); }
                        }, "粘贴登录链接");
            }
        });
    }
    private void mefMidDialog() {
        mefPrompt("粘贴登录链接 / mid", "粘贴邮件里的整条链接或 mid", new MefPromptDone() {
            @Override public void on(final String text) {
                final String mid = net.lyu323.unified.mef.MefAuthActivity.midFromText(text);
                if (mid.length() == 0) { toast("没能从内容里识别出 mid"); return; }
                mefRun("正在验证登录链接", new MefTask() {
                    @Override public String run() throws Exception {
                        return net.lyu323.unified.mef.MefAuthApi.magicVerify(mid);
                    }
                }, new MefDone() {
                    @Override public void on(String body) {
                        mefLoginDone("Magic Link 一键授权", net.lyu323.unified.mef.MefAuthApi.loginToken(body), body);
                    }
                });
            }
        });
    }
    private void mefPwdLoginDialog() {
        // Cap.js 在 App 内直连必被网关拦（403 Invalid solution），统一走官网
        startMefBrowserAuth();
        toast("账号密码与人机验证请在官网登录页完成，再复制访问密钥");
        return;
    }
    private void mefPwdLoginDialogDisabled() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(8), dp(18), dp(4));
        final EditText u = mefInput("用户名或邮箱", false), p = mefInput("密码", true);
        b.addView(u, lp(0, 4)); b.addView(p, lp(0, 6));
        niceBuilder().setTitle("ME Frp 账号密码登录").setView(b)
                .setPositiveButton("登录", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        final String uu = u.getText().toString().trim(), pp = p.getText().toString();
                        if (uu.length() == 0 || pp.length() == 0) { toast("请填完整"); return; }
                        mefRun("正在登录 ME Frp", new MefTask() {
                            @Override public String run() throws Exception {
                                String cap = "";
                                try { cap = net.lyu323.unified.mef.MefCap.solve(); }
                                catch (Throwable ce) {
                                    logDiag("W", "MEF登录", "官方人机验证(Cap.js)未完成",
                                            String.valueOf(ce.getMessage()),
                                            "App 内直连验证端点常被官方网关拦；请改用「浏览器授权登录」在官网完成验证");
                                    throw new IllegalStateException("人机验证未完成（"
                                            + ce.getMessage() + "），请改用浏览器授权登录");
                                }
                                try { return net.lyu323.unified.mef.MefAuthApi.login(uu, pp, cap); }
                                catch (Throwable t) {
                                    if (cap.length() > 0)
                                        return net.lyu323.unified.mef.MefAuthApi.login(uu, pp, "");
                                    throw t;
                                }
                            }
                        }, new MefDone() {
                            @Override public void on(String body) {
                                mefLoginDone("账号密码登录", net.lyu323.unified.mef.MefAuthApi.loginToken(body), body);
                            }
                        });
                    }
                }).setNegativeButton("取消", null).show();
    }
    /** 所有登录方式成功后统一落凭据、刷界面、拉官方数据。 */
    private void mefLoginDone(String src, String token, String body) {
        if (token == null || token.length() < 8) {
            mefError(src, new IllegalStateException("官方未返回账户访问密钥，可改用粘贴访问密钥"));
            return;
        }
        net.lyu323.unified.mef.MefStore.saveToken(this, token);
        net.lyu323.unified.mef.MefStore.markLogin(this);
        org.json.JSONObject d = net.lyu323.unified.mef.MefApi.dataObject(body);
        if (d != null) net.lyu323.unified.mef.MefStore.sp(this).edit()
                .putString("mef_username", d.optString("username", ""))
                .putString("mef_group", d.optString("group", "")).commit();
        dismissLogin();
        mefLoginSeen = net.lyu323.unified.mef.MefStore.loginAt(this);
        refreshInfo(); renderUser();
        lastMefPull = 0; pullMefRemote();
        toast("ME Frp 登录成功");
        logEx("MEF", "I", "登录成功 · 来源 " + src + " · 已写入本机访问密钥");
    }

    private void mefAccountDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(8), dp(18), dp(6));
        b.addView(btn("注册新账号", true, new View.OnClickListener() {
            @Override public void onClick(View v) { mefRegisterDialog(); }
        }), lp(0, 6));
        b.addView(btn("找回密码 / 重置密码", false, new View.OnClickListener() {
            @Override public void onClick(View v) { mefForgotDialog(); }
        }), lp(0, 5));
        niceBuilder().setTitle("ME Frp 账号").setView(b)
                .setNegativeButton("取消", null).show();
    }
    private void mefRegisterDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(8), dp(18), dp(4));
        mregUser = mefInput("用户名", false);
        mregMail = mefInput("邮箱", false);
        mregPwd = mefInput("密码", true);
        mregCode = mefInput("邮箱验证码", false);
        b.addView(mregUser, lp(0, 4)); b.addView(mregMail, lp(0, 6));
        b.addView(mregPwd, lp(0, 6)); b.addView(mregCode, lp(0, 6));
        b.addView(btn("发送邮箱验证码", false, new View.OnClickListener() {
            @Override public void onClick(View v) { mefSendCode(true); }
        }), lp(0, 8));
        niceBuilder().setTitle("注册 ME Frp 账号").setView(b)
                .setPositiveButton("提交注册", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { mefDoRegister(); }
                }).setNegativeButton("取消", null).show();
    }
    private EditText mregUser, mregMail, mregPwd, mregCode, mfgMail, mfgPwd, mfgCode;
    private void mefSendCode(final boolean reg) {
        final String mail = (reg ? mregMail : mfgMail).getText().toString().trim();
        if (mail.indexOf('@') <= 0) { toast("请填写有效邮箱"); return; }
        mefRun("正在发送邮箱验证码", new MefTask() {
            @Override public String run() throws Exception {
                String cap = net.lyu323.unified.mef.MefAuthApi.captchaOrEmpty();
                try {
                    return reg ? net.lyu323.unified.mef.MefAuthApi.registerCode(mail, cap)
                            : net.lyu323.unified.mef.MefAuthApi.iforgotCode(mail, cap);
                } catch (Throwable t) {
                    if (cap.length() > 0)
                        return reg ? net.lyu323.unified.mef.MefAuthApi.registerCode(mail, "")
                                : net.lyu323.unified.mef.MefAuthApi.iforgotCode(mail, "");
                    throw t;
                }
            }
        }, new MefDone() {
            @Override public void on(String body) {
                toast("验证码已发送，请查收邮件");
                logEx("MEF", "I", (reg ? "注册" : "找回密码") + "邮箱验证码已发送 · " + mail);
            }
        });
    }
    private void mefDoRegister() {
        final String u = mregUser.getText().toString().trim(), m = mregMail.getText().toString().trim();
        final String p = mregPwd.getText().toString(), c = mregCode.getText().toString().trim();
        if (u.length() == 0 || m.length() == 0 || p.length() == 0 || c.length() == 0) { toast("请填完整"); return; }
        mefRun("正在提交注册", new MefTask() {
            @Override public String run() throws Exception {
                return net.lyu323.unified.mef.MefAuthApi.register(u, m, c, p);
            }
        }, new MefDone() {
            @Override public void on(String body) {
                toast("注册成功，请用账号密码登录");
                logEx("MEF", "I", "注册成功 · " + u);
                mefPwdLoginDialog();
            }
        });
    }
    private void mefForgotDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(8), dp(18), dp(4));
        mfgMail = mefInput("注册邮箱", false);
        mfgCode = mefInput("邮箱验证码", false);
        mfgPwd = mefInput("新密码", true);
        b.addView(mfgMail, lp(0, 4)); b.addView(mfgCode, lp(0, 6)); b.addView(mfgPwd, lp(0, 6));
        b.addView(btn("发送邮箱验证码", false, new View.OnClickListener() {
            @Override public void onClick(View v) { mefSendCode(false); }
        }), lp(0, 8));
        niceBuilder().setTitle("找回 ME Frp 密码").setView(b)
                .setPositiveButton("重置密码", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { mefDoForgot(); }
                }).setNegativeButton("取消", null).show();
    }
    private void mefDoForgot() {
        final String m = mfgMail.getText().toString().trim();
        final String c = mfgCode.getText().toString().trim();
        final String p = mfgPwd.getText().toString();
        if (m.length() == 0 || c.length() == 0 || p.length() == 0) { toast("请填完整"); return; }
        mefRun("正在重置密码", new MefTask() {
            @Override public String run() throws Exception {
                return net.lyu323.unified.mef.MefAuthApi.iforgot(m, c, p);
            }
        }, new MefDone() {
            @Override public void on(String body) {
                toast("密码已重置，请重新登录");
                logEx("MEF", "I", "找回密码成功 · " + m);
                mefPwdLoginDialog();
            }
        });
    }

    private boolean mefReady() {
        if (mefToken().length() == 0) { toast("请先登录 ME Frp"); mefLoginMethodsDialog(); return false; }
        return true;
    }
    private void mefToolboxAdd(LinearLayout b, String label, View.OnClickListener l) {
        b.addView(btn(label, false, l), lp(0, 5));
    }
    /** 官方开放 API 工具箱：每个按钮都是一个真实端点，返回官方原始 JSON。 */
    private void mefToolboxDialog() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(14), dp(8), dp(14), dp(4));
        b.addView(sub("账号与流量", 11), lp(0, 0));
        mefToolboxAdd(b, "每日签到领流量", new View.OnClickListener() {
            @Override public void onClick(View v) { mefDoSign(); }
        });
        mefToolboxAdd(b, "CDK 兑换", new View.OnClickListener() {
            @Override public void onClick(View v) { mefDoCdk(); }
        });
        mefToolboxAdd(b, "重置访问密钥", new View.OnClickListener() {
            @Override public void onClick(View v) { mefDoResetToken(); }
        });
        mefToolboxAdd(b, "查看 FRP Token", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("FRP Token", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.frpToken(mefToken()); }
            }); }
        });
        mefToolboxAdd(b, "修改账号密码", new View.OnClickListener() {
            @Override public void onClick(View v) { mefDoPasswordReset(); }
        });
        mefToolboxAdd(b, "流量统计（7 天）", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("流量统计", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.trafficStats(mefToken(), 7); }
            }); }
        });
        mefToolboxAdd(b, "用户组权益", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("用户组", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.groups(mefToken()); }
            }); }
        });
        mefToolboxAdd(b, "实名认证信息", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("实名信息", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.realname(mefToken()); }
            }); }
        });
        mefToolboxAdd(b, "购买状态", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("购买状态", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.purchaseStatus(mefToken()); }
            }); }
        });
        b.addView(hair(9));
        b.addView(sub("记录与公告", 11), lp(0, 4));
        mefToolboxAdd(b, "操作日志 + 统计", new View.OnClickListener() {
            @Override public void onClick(View v) { mefDoLogs(); }
        });
        mefToolboxAdd(b, "订单记录", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("订单记录", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.orders(mefToken(), 1, 10); }
            }); }
        });
        mefToolboxAdd(b, "官方公告", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("官方公告", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.notice(mefToken()); }
            }); }
        });
        mefToolboxAdd(b, "CDK 使用记录", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("CDK 使用记录", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.cdkUsage(mefToken()); }
            }); }
        });
        b.addView(hair(9));
        b.addView(sub("资源与节点", 11), lp(0, 4));
        mefToolboxAdd(b, "商店商品", new View.OnClickListener() {
            @Override public void onClick(View v) { mefTool("商店商品", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.storeProducts(); }
            }); }
        });
        mefToolboxAdd(b, "产品列表", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("产品列表", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.products(mefToken()); }
            }); }
        });
        mefToolboxAdd(b, "下载源", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("下载源", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.downloadSources(mefToken()); }
            }); }
        });
        mefToolboxAdd(b, "广告积分", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("广告积分", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.adCredits(mefToken()); }
            }); }
        });
        mefToolboxAdd(b, "节点捐赠记录", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("节点捐赠", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.nodeDonates(mefToken()); }
            }); }
        });
        mefToolboxAdd(b, "ICP 备案域名", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("备案域名", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefAuthApi.icpDomains(mefToken()); }
            }); }
        });
        mefToolboxAdd(b, "系统状态", new View.OnClickListener() {
            @Override public void onClick(View v) { if (mefReady()) mefTool("系统状态", new MefTask() {
                @Override public String run() throws Exception {
                    return net.lyu323.unified.mef.MefApi.systemStatus(mefToken()); }
            }); }
        });
        b.addView(hair(9));
        b.addView(sub("隧道操作", 11), lp(0, 4));
        mefToolboxAdd(b, "查询节点空闲端口", new View.OnClickListener() {
            @Override public void onClick(View v) { mefDoFreePort(); }
        });
        mefToolboxAdd(b, "查看快捷启动配置", new View.OnClickListener() {
            @Override public void onClick(View v) { mefDoEasyStartup(); }
        });
        mefToolboxAdd(b, "强制下线全部隧道", new View.OnClickListener() {
            @Override public void onClick(View v) { mefDoKickAll(); }
        });
        ScrollView sv = mefScroll(b, 420);
        View ok = btn("关闭", true, null);
        final AlertDialog[] hd = new AlertDialog[1];
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
            }
        });
        hd[0] = cardDialog("ME Frp 工具箱", "官方开放 API · 数据实时拉取", sv, new View[]{ok});
    }

    private void mefDoSign() {
        if (!mefReady()) return;
        mefRun("正在签到", new MefTask() {
            @Override public String run() throws Exception {
                String cap = net.lyu323.unified.mef.MefAuthApi.captchaOrEmpty();
                try { return net.lyu323.unified.mef.MefAuthApi.sign(mefToken(), cap); }
                catch (Throwable t) {
                    if (cap.length() > 0) return net.lyu323.unified.mef.MefAuthApi.sign(mefToken(), "");
                    throw t;
                }
            }
        }, new MefDone() {
            @Override public void on(String body) {
                org.json.JSONObject d = net.lyu323.unified.mef.MefApi.dataObject(body);
                String extra = d == null ? "" : d.optString("extraTraffic", "");
                toast("签到成功" + (extra.length() > 0 ? " · 获得 " + extra : ""));
                logEx("MEF", "I", "每日签到完成" + (extra.length() > 0 ? " · extraTraffic=" + extra : ""));
                renderUser(); lastMefPull = 0; pullMefRemote();
            }
        });
    }
    private void mefDoCdk() {
        if (!mefReady()) return;
        mefPrompt("CDK 兑换", "粘贴兑换码", new MefPromptDone() {
            @Override public void on(final String code) {
                mefRun("正在兑换 CDK", new MefTask() {
                    @Override public String run() throws Exception {
                        String cap = net.lyu323.unified.mef.MefAuthApi.captchaOrEmpty();
                        try { return net.lyu323.unified.mef.MefAuthApi.cdkRedeem(mefToken(), code, cap); }
                        catch (Throwable t) {
                            if (cap.length() > 0) return net.lyu323.unified.mef.MefAuthApi.cdkRedeem(mefToken(), code, "");
                            throw t;
                        }
                    }
                }, new MefDone() {
                    @Override public void on(String body) {
                        mefResult("CDK 兑换结果", body);
                        logEx("MEF", "I", "CDK 兑换完成");
                        renderUser(); lastMefPull = 0; pullMefRemote();
                    }
                });
            }
        });
    }
    /** 每日签到：官方 /auth/user/sign 不强制 captchaToken，直接传空即可。 */
    private void mefSignIn() {
        if (!mefReady()) return;
        mefRun("正在签到", new MefTask() {
            @Override public String run() throws Exception {
                return net.lyu323.unified.mef.MefApi.sign(mefToken(), "");
            }
        }, new MefDone() {
            @Override public void on(String body) {
                org.json.JSONObject o = objOf(body);
                int code = o == null ? 200 : o.optInt("code", 200);
                String msg = o == null ? "" : o.optString("message", "");
                String low = (body + " " + msg).toLowerCase();
                boolean signed = code == 200 && !low.contains("already") && !low.contains("\u5df2\u7b7e\u5230")
                        || low.contains("success") || low.contains("\u6210\u529f");
                boolean already = low.contains("already") || low.contains("\u5df2\u7b7e\u5230")
                        || low.contains("\u91cd\u590d");
                if (signed || already) {
                    mefUserFields.put("今日签到", "已签到");
                    logDiag("I", "MEF签到", already ? "今天已经签到过" : "签到成功",
                            "官方 /auth/user/sign 返回：" + net.lyu323.unified.mef.MefApi.clipText(body),
                            "无需人机验证码；额度变化会在下次刷新资料时体现");
                    toast(already ? "今天已经签到过了" : "签到成功，额度已更新");
                } else {
                    logDiag("W", "MEF签到", "签到未确认成功",
                            "官方返回：" + net.lyu323.unified.mef.MefApi.clipText(body),
                            "可到 ME Frp 面板确认；若提示需要验证码，请改用浏览器授权登录后再试");
                    toast("官方未确认签到，请稍后重试");
                }
                renderUser();
                lastMefPull = 0; pullMefRemote();
            }
        });
    }

    private void mefDoResetToken() {
        if (!mefReady()) return;
        niceBuilder().setTitle("重置访问密钥")
                .setMessage("官方会作废旧密钥并生成新密钥，本 App 会自动改用新密钥。继续？")
                .setPositiveButton("继续", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { mefResetTokenGo(); }
                }).setNegativeButton("取消", null).show();
    }
    private void mefResetTokenGo() {
        mefRun("正在重置访问密钥", new MefTask() {
            @Override public String run() throws Exception {
                try { return net.lyu323.unified.mef.MefAuthApi.tokenReset(mefToken()); }
                catch (Throwable t) {
                    return net.lyu323.unified.mef.MefAuthApi.tokenResetCaptcha(
                            mefToken(), net.lyu323.unified.mef.MefAuthApi.captchaOrEmpty());
                }
            }
        }, new MefDone() {
            @Override public void on(String body) {
                org.json.JSONObject d = net.lyu323.unified.mef.MefApi.dataObject(body);
                String nt = d == null ? "" : d.optString("newToken", "");
                if (nt.length() >= 8) {
                    net.lyu323.unified.mef.MefStore.saveToken(UnifiedActivity.this, nt);
                    net.lyu323.unified.mef.MefStore.markLogin(UnifiedActivity.this);
                    mefLoginSeen = net.lyu323.unified.mef.MefStore.loginAt(UnifiedActivity.this);
                    toast("访问密钥已重置并自动更新");
                    refreshInfo(); renderUser(); lastMefPull = 0; pullMefRemote();
                    logEx("MEF", "I", "访问密钥重置成功，本机已切换新密钥");
                } else {
                    mefNotice("重置结果", mefPretty(body), null, "");
                }
            }
        });
    }
    private void mefDoPasswordReset() {
        if (!mefReady()) return;
        mefPrompt2("修改密码", "当前密码", "新密码", new MefPrompt2Done() {
            @Override public void on(final String oldP, final String newP) {
                mefRun("正在修改密码", new MefTask() {
                    @Override public String run() throws Exception {
                        return net.lyu323.unified.mef.MefAuthApi.passwordReset(mefToken(), oldP, newP);
                    }
                }, new MefDone() {
                    @Override public void on(String body) {
                        toast("密码已修改");
                        logEx("MEF", "I", "账号密码修改成功");
                        mefNotice("修改密码", mefPretty(body), null, "");
                    }
                });
            }
        });
    }
    private void mefDoLogs() {
        if (!mefReady()) return;
        mefRun("正在拉取操作日志", new MefTask() {
            @Override public String run() throws Exception {
                String a = net.lyu323.unified.mef.MefAuthApi.operationLogs(mefToken(), 1, 10);
                String b = "";
                try { b = net.lyu323.unified.mef.MefAuthApi.operationStats(mefToken()); }
                catch (Throwable ignored) {}
                org.json.JSONObject all = new org.json.JSONObject();
                all.put("list", net.lyu323.unified.mef.MefApi.data(a));
                if (b.length() > 0) all.put("stats", net.lyu323.unified.mef.MefApi.data(b));
                return new org.json.JSONObject().put("code", 200).put("data", all).toString();
            }
        }, new MefDone() {
            @Override public void on(String body) {
                mefResult("操作日志", body);
                logEx("MEF", "I", "已拉取官方操作日志与统计");
            }
        });
    }
    private void mefDoFreePort() {
        if (!mefReady()) return;
        mefPrompt("查询空闲端口", "节点 ID 与协议，如 12 tcp", new MefPromptDone() {
            @Override public void on(final String s) {
                String[] p = s.trim().split("\\s+");
                if (p.length < 1) { toast("请输入节点 ID"); return; }
                final int id;
                try { id = Integer.parseInt(p[0]); } catch (Throwable t) { toast("节点 ID 需为数字"); return; }
                final String proto = p.length > 1 ? p[1].toLowerCase() : "tcp";
                mefTool("空闲端口", new MefTask() {
                    @Override public String run() throws Exception {
                        return net.lyu323.unified.mef.MefAuthApi.freePort(mefToken(), id, proto);
                    }
                });
            }
        });
    }
    private void mefDoEasyStartup() {
        if (!mefReady()) return;
        mefPrompt("快捷启动配置", "隧道 proxyId", new MefPromptDone() {
            @Override public void on(final String s) {
                final int id;
                try { id = Integer.parseInt(s.trim()); } catch (Throwable t) { toast("proxyId 需为数字"); return; }
                mefTool("快捷启动配置", new MefTask() {
                    @Override public String run() throws Exception {
                        return net.lyu323.unified.mef.MefAuthApi.easyStartup(mefToken(), id);
                    }
                });
            }
        });
    }
    private void mefDoKickAll() {
        if (!mefReady()) return;
        niceBuilder().setTitle("强制下线全部隧道")
                .setMessage("调用官方 /auth/user/kickAllProxies，会让云端全部 ME Frp 隧道断开。继续？")
                .setPositiveButton("继续", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        mefRun("正在下线全部隧道", new MefTask() {
                            @Override public String run() throws Exception {
                                return net.lyu323.unified.mef.MefAuthApi.kickAll(mefToken());
                            }
                        }, new MefDone() {
                            @Override public void on(String body) {
                                toast("已请求下线全部隧道");
                                net.lyu323.unified.mef.MefStore.saveActive(UnifiedActivity.this,
                                        new java.util.LinkedHashSet<Integer>());
                                logEx("MEF", "I", "官方全部隧道下线完成");
                                lastMefPull = 0; pullMefRemote(); renderTunnelCards();
                                mefNotice("全部下线", mefPretty(body), null, "");
                            }
                        });
                    }
                }).setNegativeButton("取消", null).show();
    }

    // ------------------------------------------------------------ 启停（真调用官方配置 + 内核）
    private void startMef(final Card c) {
        final String t = mefToken();
        if (t.length() == 0) {
            toast("请先登录 ME Frp"); pasteMefTokenDialog(); return;
        }
        int id = parseMefId(c.id);
        if (id <= 0) { toast("官方未返回 proxyId，无法定位隧道"); return; }
        java.util.LinkedHashSet<Integer> set = net.lyu323.unified.mef.MefStore.active(this);
        if (set.contains(id) && c.running) { toast("隧道 " + c.title() + " 已在运行中"); return; }
        set.add(id);
        net.lyu323.unified.mef.MefStore.saveActive(this, set);
        rebuildMef(set);
    }
    private void stopMef(final Card c) {
        java.util.LinkedHashSet<Integer> set = net.lyu323.unified.mef.MefStore.active(this);
        set.remove(parseMefId(c.id));
        net.lyu323.unified.mef.MefStore.saveActive(this, set);
        if (set.isEmpty()) { stopMefAll(); return; }
        rebuildMef(set);
    }
    private void stopMefAll() {
        net.lyu323.unified.mef.MefStore.saveActive(this, new java.util.LinkedHashSet<Integer>());
        try {
            startService(new Intent(this, net.lyu323.unified.mef.MefService.class)
                    .setAction(net.lyu323.unified.mef.MefService.ACTION_STOP));
            darkToast("ME Frp 已停止");
            logEx("MEF", "I", "已请求停止全部 ME Frp 隧道");
        } catch (Throwable t) { toast("停止失败：" + t.getMessage()); }
        syncLocalStates(); renderTunnelCards();
    }

    private void rebuildMef(final java.util.LinkedHashSet<Integer> set) {
        final String t = mefToken();
        final java.util.List<Card> list = mefCardsByIds(set);
        if (list.isEmpty()) { toast("官方隧道列表为空，请先刷新"); return; }
        darkToast("正在从 ME Frp 官方拉取 " + list.size() + " 条隧道的启动配置…");
        logEx("MEF", "I", "开始拉取官方启动配置 · " + tunnelNamesLine(list));
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    // 官方 App 改过配置后，先按最新 /auth/proxy/list 校正本地端口，并清掉改之前的启动配置
                    final java.util.HashMap<String, String> hints = new java.util.HashMap<String, String>();
                    try {
                        String fresh = net.lyu323.unified.mef.MefApi.proxyList(t);
                        net.lyu323.unified.mef.MefStore.save(UnifiedActivity.this,
                                net.lyu323.unified.mef.MefStore.K_PROXIES, fresh);
                        org.json.JSONObject d = net.lyu323.unified.mef.MefApi.dataObject(fresh);
                        org.json.JSONArray ps = d == null ? null : d.optJSONArray("proxies");
                        if (ps != null) for (int q = 0; q < ps.length(); q++) {
                            org.json.JSONObject o = ps.optJSONObject(q);
                            if (o == null) continue;
                            String n = pick(o, "proxyName", "name");
                            String pp = pick(o, "localPort", "local_port");
                            if (n.length() > 0 && pp.matches("\\d+")) hints.put(n, pp);
                        }
                    } catch (Throwable ignored) {}
                    try {
                        net.lyu323.unified.mef.MefConfig.clearExcept(UnifiedActivity.this,
                                new java.util.ArrayList<String>());
                    } catch (Throwable ignored) {}
                    java.util.ArrayList<String> paths = new java.util.ArrayList<String>();
                    // 同一节点优先走官方 Beta 的 /auth/proxy/config/multiple
                    boolean sameNode = true;
                    String firstNode = list.get(0).raw == null ? "" : pick(list.get(0).raw, "nodeId", "nodeid");
                    for (int i = 1; i < list.size(); i++)
                        if (!firstNode.equals(list.get(i).raw == null ? ""
                                : pick(list.get(i).raw, "nodeId", "nodeid"))) sameNode = false;
                    boolean merged = false;
                    if (sameNode && list.size() > 1) {
                        try {
                            int[] ids = new int[list.size()];
                            for (int i = 0; i < list.size(); i++) ids[i] = parseMefId(list.get(i).id);
                            String raw = net.lyu323.unified.mef.MefConfig.fetchMulti(
                                    UnifiedActivity.this, t, ids);
                            String text = net.lyu323.unified.mef.MefConfig.forKernel(
                                    UnifiedActivity.this, raw, hints);
                            paths.add(net.lyu323.unified.mef.MefConfig.write(UnifiedActivity.this,
                                    "multi", text));
                            logDiag("I", "MEF配置", "多隧道配置就绪 · " + ids.length + " 条",
                                    net.lyu323.unified.mef.MefConfig.describe(
                                            UnifiedActivity.this, raw, text), "");
                            merged = true;
                        } catch (Throwable ignored) {}
                    }
                    if (!merged) {
                        for (int i = 0; i < list.size(); i++) {
                            Card c = list.get(i);
                            String raw = net.lyu323.unified.mef.MefConfig.fetch(
                                    UnifiedActivity.this, t, parseMefId(c.id));
                            String text = net.lyu323.unified.mef.MefConfig.forKernel(
                                    UnifiedActivity.this, raw, hints);
                            paths.add(net.lyu323.unified.mef.MefConfig.write(UnifiedActivity.this,
                                    String.valueOf(parseMefId(c.id)), text));
                            logDiag("I", "MEF配置", "隧道 #" + parseMefId(c.id) + " 配置就绪",
                                    net.lyu323.unified.mef.MefConfig.describe(
                                            UnifiedActivity.this, raw, text), "");
                        }
                    }
                    net.lyu323.unified.mef.MefConfig.clearExcept(UnifiedActivity.this, paths);
                    final boolean mergedFlag = merged;
                    final org.json.JSONArray meta = mefNotifyMeta(list);
                    final StringBuilder joined = new StringBuilder();
                    for (int i = 0; i < paths.size(); i++) {
                        if (i > 0) joined.append('\n');
                        joined.append(paths.get(i));
                    }
                    final int pc = paths.size();
                    runOnUiThread(new Runnable() { @Override public void run() {
                        logDiag("I", "MEF配置", "官方配置已就绪 · " + pc + " 份 · "
                                + (mergedFlag ? "多隧道合并" : "逐隧道") + " · " + tunnelNamesLine(list),
                                "内核 " + net.lyu323.unified.mef.MefKernel.modeNote(),
                                "接下来由前台服务拉起内核，出现 login to server success 才算真正连上节点");
                        doStartMef(joined.toString(), meta.toString());
                    } });
                } catch (final Throwable e) {
                    final String raw = e.getMessage() == null ? "" : e.getMessage();
                    runOnUiThread(new Runnable() { @Override public void run() {
                        net.lyu323.unified.mef.MefStore.saveActive(UnifiedActivity.this,
                                new java.util.LinkedHashSet<Integer>());
                        logDiag("E", "MEF配置", "拉取官方配置失败 · 已复位本机启动状态",
                                raw, "可重试；若持续 400/404，检查访问密钥是否有效、官方接口是否调整，并到面板确认隧道未被禁用");

                        resultDialog("error", "ME Frp 启动失败",
                                "官方启动配置未就绪，本机启动状态已复位",
                                mefFriendlyError(raw) + "\n官方原文：" + raw,
                                "可直接重试；若持续 400/404，检查访问密钥是否有效、官方接口是否调整，并到面板确认隧道未被禁用。已自动清理旧配置缓存并按官方最新配置重拉。",
                                raw, new Runnable() {
                            @Override public void run() {
                                java.util.LinkedHashSet<Integer> again =
                                        new java.util.LinkedHashSet<Integer>(set);
                                net.lyu323.unified.mef.MefStore.saveActive(UnifiedActivity.this, again);
                                rebuildMef(again);
                            }
                        }, "重试启动");
                        renderTunnelCards();
                    } });
                }
            }
        }, "mef-config").start();
    }
    /** 把官方原始错误译成能直接照做的一句话，不把整包 JSON 糊到脸上。 */
    private static String mefFriendlyError(String raw) {
        if (raw == null || raw.trim().length() == 0) return "未知原因，请查看官方原始返回";
        String rf = RustCore.friendly(raw);
        if (rf != null) return rf;
        String s = raw.trim();
        if (s.contains("仅支持 toml") || s.contains("toml 格式配置"))
            return "官方配置接口当前只提供 TOML 格式。本版已改为优先拉取 TOML 并自动转成内置内核可读的 INI，请重试。";
        if (s.contains("401") || s.contains("无效或已失效"))
            return "访问密钥已失效，请到 ME Frp 面板重新生成后再登录。";
        if (s.contains("禁用") || s.contains("banned") || s.contains("disabled"))
            return "该隧道在官方侧被禁用，请到面板启用后再试。";
        if (s.contains("Invalid solution") || s.contains("Cap.js") || s.contains("人机验证"))
            return "官方人机验证未完成，请到官网登录页完成后复制访问密钥回 App。";
        if (s.contains("WAF") || s.contains("拦截") || s.contains("403"))
            return "请求被官方网关拦截；若是登录场景请改用浏览器授权登录，其余可稍后重试。";
        if (s.contains("超时") || s.contains("timeout") || s.contains("failed to connect"))
            return "连接官方接口超时，请检查网络后重试。";
        int brace = s.indexOf('{');
        if (brace > 0) s = s.substring(0, brace).trim();
        return s.length() > 0 ? s : "未知原因，请查看官方原始返回";
    }

    /** 写一条「摘要 / 原因 / 建议」结构化日志，日志页会分色展开。 */
    private void logDiag(String level, String tag, String summary, String reason, String advice) {
        StringBuilder b = new StringBuilder(summary);
        if (reason != null && reason.length() > 0) b.append('\u001f').append("\u539f\u56e0\uff1a").append(reason.replace('\n', ' '));
        if (advice != null && advice.length() > 0) b.append('\u001f').append("\u5efa\u8bae\uff1a").append(advice.replace('\n', ' '));
        logEx(tag, level, b.toString());
    }

    private org.json.JSONArray mefNotifyMeta(java.util.List<Card> list) {
        org.json.JSONArray a = new org.json.JSONArray();
        for (int i = 0; i < list.size(); i++) {
            Card c = list.get(i);
            try {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("id", parseMefId(c.id));
                o.put("name", c.name);
                o.put("node", c.node);
                o.put("type", c.type);
                o.put("domain", c.domain);
                o.put("local", c.extra.split("  ·  ")[0].trim());
                a.put(o);
            } catch (Throwable ignored) {}
        }
        return a;
    }
    private void doStartMef(String configs, String meta) {
        try {
            Intent sv = new Intent(this, net.lyu323.unified.mef.MefService.class)
                    .setAction(net.lyu323.unified.mef.MefService.ACTION_START)
                    .putExtra(net.lyu323.unified.mef.MefService.EXTRA_CONFIGS, configs)
                    .putExtra(net.lyu323.unified.mef.MefService.EXTRA_META, meta);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(sv); else startService(sv);
            darkToast("已请求启动 ME Frp 隧道");
            logEx("MEF", "I", "启动请求 · libmefrpc.so -c 官方配置 · 配置 "
                    + configs.split("\\n").length + " 份 · 本机已启动 "
                    + net.lyu323.unified.mef.MefStore.active(this).size() + " 条隧道");
            final int[] delays = {3000, 8000, 16000, 30000};
            for (int q = 0; q < delays.length; q++) {
                h.postDelayed(new Runnable() { @Override public void run() {
                    if (!alive) return;
                    try { syncLocalStates(); renderTunnelCards(); pullMefTunnels(); } catch (Throwable ignored) {}
                } }, delays[q]);
            }
        } catch (Throwable t) {
            toast("启动失败：" + t.getMessage());
            logEx("MEF", "E", "服务启动异常：" + t.getMessage());
        }
    }

    // ------------------------------------------------------------ MEF ⋮ 菜单
    private void showMefTunnelMenu(View anchor, final Card c) {
        try { if (tunnelPopup != null && tunnelPopup.isShowing()) tunnelPopup.dismiss(); }
        catch (Throwable ignored) {}
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(6), dp(7), dp(6), dp(7));
        TextView hd = sub((c.id.length() > 0 ? "#" + c.id + "  " : "") + c.name + "  ·  MEF", 11);
        hd.setPadding(dp(13), dp(3), dp(13), dp(7));
        inner.addView(hd, new LinearLayout.LayoutParams(MATCH, WRAP));
        View hline = new View(this);
        hline.setBackgroundColor(LINE);
        inner.addView(hline, new LinearLayout.LayoutParams(MATCH, 1));
        final String[] items = {
            (net.lyu323.unified.PinnedStore.rank(pinnedKeys(), pinKeyOf(c)) > 0
                    ? "\ud83d\udccc  取消置顶" : "\ud83d\udccc  置顶隧道"),
            "查看详情 / DNS 检测", "生成启动配置", "编辑隧道配置", "强制同步官方配置",
            "复制访问地址", "设为自启", "启用 / 禁用隧道", "强制下线",
            "重新校准 / 重拉配置", "打开 ME Frp 面板", "删除隧道"
        };
        final Runnable[] acts = {
            new Runnable() { @Override public void run() { menuPin(c); } },
            new Runnable() { @Override public void run() { tunnelDetail(c); } },
            new Runnable() { @Override public void run() { mefMenuConfig(c); } },
            new Runnable() { @Override public void run() { mefEditDialog(c); } },
            new Runnable() { @Override public void run() { mefForceSync(); } },
            new Runnable() { @Override public void run() {
                if (c.domain.length() == 0) { toast("官方未给连接地址"); return; }
                copy(c.domain); toast("已复制访问地址"); } },
            new Runnable() { @Override public void run() { menuAutostart(c); } },
            new Runnable() { @Override public void run() { mefToggle(c); } },
            new Runnable() { @Override public void run() { mefApiAct(c, "kick"); } },
            new Runnable() { @Override public void run() { recalibrate(c); } },
            new Runnable() { @Override public void run() { openUrl(net.lyu323.unified.mef.MefApi.PANEL); } },
            new Runnable() { @Override public void run() { mefDeleteConfirm(c); } }
        };
        for (int i = 0; i < items.length; i++) {
            TextView t = new TextView(this);
            t.setText(items[i]); t.setTextSize(14);
            t.setTextColor(items[i].contains("删除") || items[i].contains("下线")
                    || items[i].contains("禁用") ? 0xFFCC4455 : TEXT);
            t.setPadding(dp(15), dp(10), dp(15), dp(10));
            t.setSingleLine(true); t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            GradientDrawable ig = new GradientDrawable();
            ig.setColor(0x00000000); ig.setCornerRadius(dp(10));
            t.setBackground(ig);
            final int idx = i;
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (tunnelPopup != null) tunnelPopup.dismiss(); } catch (Throwable ignored) {}
                    try { acts[idx].run(); } catch (Throwable ex) { toast("操作失败：" + ex.getMessage()); }
                }
            });
            inner.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        int pm = net.lyu323.unified.Theme.navMaterial(this);
        if (pm != 0) {
            sv.setBackground(glassCapsule(18f, pm == 2,
                    (int) (255 * net.lyu323.unified.Theme.effectiveAlpha(this) / 100f)));
        } else {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(CARD); bg.setCornerRadius(dp(18)); bg.setStroke(1, LINE);
            sv.setBackground(bg);
        }
        sv.addView(inner, new ScrollView.LayoutParams(MATCH, WRAP));
        int W = dp(246);
        sv.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                   View.MeasureSpec.UNSPECIFIED);
        int natural = sv.getMeasuredHeight();
        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);
        int scrW = getResources().getDisplayMetrics().widthPixels;
        int scrH = getResources().getDisplayMetrics().heightPixels;
        int below = scrH - (loc[1] + anchor.getHeight()) - dp(14);
        int above = loc[1] - dp(14);
        boolean down = below >= above;
        int avail = Math.max(dp(190), down ? below : above);
        final int H = Math.max(dp(190), Math.min(natural, avail));
        int x = loc[0] + anchor.getWidth() - W;
        if (x < dp(12)) x = dp(12);
        if (x > scrW - W - dp(12)) x = scrW - W - dp(12);
        final int y = down ? loc[1] + anchor.getHeight() - dp(2)
                           : Math.max(dp(12), loc[1] - H + dp(2));
        PopupWindow pw = new PopupWindow(sv, W, H, true);
        pw.setOutsideTouchable(true); pw.setFocusable(true);
        pw.setBackgroundDrawable(new ColorDrawable(0));
        pw.setElevation(dp(12)); pw.setAnimationStyle(0);
        pw.setOnDismissListener(new PopupWindow.OnDismissListener() {
            @Override public void onDismiss() { tunnelPopup = null; }
        });
        try { pw.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y); }
        catch (Throwable t) { toast("无法展开菜单：" + t.getMessage()); return; }
        tunnelPopup = pw;
    }
    private static final String[] MEF_EDIT_KEYS = {
        "proxyName", "proxyType", "localIp", "localPort", "remotePort", "nodeId",
        "domain", "proxyProtocolVersion", "hostHeaderRewrite", "headerXFromWhere"
    };
    private static final String[] MEF_EDIT_LABELS = {
        "隧道名称  ·  proxyName",
        "隧道类型 / 回源协议  ·  proxyType（tcp / udp / http / https，选 https 即启用 SSL）",
        "本地地址  ·  localIp",
        "本地端口  ·  localPort（1-65535）",
        "远程端口  ·  remotePort（HTTP 隧道填 0）",
        "节点 ID  ·  nodeId",
        "绑定域名  ·  domain（可空，JSON 数组如 [\"mefrp.xxx.asia\"]）",
        "协议版本  ·  proxyProtocolVersion（可空）",
        "Host Header Rewrite  ·  hostHeaderRewrite（可空）",
        "X-From-Where  ·  headerXFromWhere（可空）"
    };

    /** 官方编辑页的小节标题，和官方「隧道配置 / 高级配置」分组一致。 */
    private View editGroup(String t) {
        LinearLayout r = row(null);
        r.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ACCENT); bg.setCornerRadius(dp(2));
        bar.setBackground(bg);
        r.addView(bar, new LinearLayout.LayoutParams(dp(3), dp(14)));
        TextView v = title(t, 13, true);
        v.setTextColor(ACCENT);
        v.setPadding(dp(8), 0, 0, 0);
        r.addView(v, new LinearLayout.LayoutParams(0, WRAP, 1));
        return r;
    }

    /** 官方 /auth/proxy/update 的字段编辑器；提交后以官方列表为准重新同步。 */
    private void mefEditDialog(final Card c) {
        final org.json.JSONObject r = c.raw != null ? c.raw : new org.json.JSONObject();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(6), dp(16), dp(4));
        box.addView(sub("按官方 App「编辑 · 隧道配置」分组排版；提交走 /auth/proxy/update，改完立刻重拉官方列表校对，不假装成功。", 11), lp(0, 0));
        final EditText[] es = new EditText[MEF_EDIT_KEYS.length];
        box.addView(editGroup("\u96a7\u9053\u914d\u7f6e"), lp(0, 10));
        for (int i = 0; i < MEF_EDIT_KEYS.length; i++) {
            if (i == 7) box.addView(editGroup("\u9ad8\u7ea7\u914d\u7f6e"), lp(0, 12));
            box.addView(sub(MEF_EDIT_LABELS[i], 10), lp(0, 9));
            EditText e = new EditText(this);
            e.setText(pick(r, MEF_EDIT_KEYS[i], MEF_EDIT_KEYS[i].toLowerCase()));
            e.setTextSize(13); e.setTextColor(TEXT);
            e.setPadding(dp(11), dp(8), dp(11), dp(8));
            e.setBackground(editBg());
            if (MEF_EDIT_KEYS[i].endsWith("Port") || MEF_EDIT_KEYS[i].equals("nodeId"))
                e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            es[i] = e; box.addView(e, lp(0, 3));
        }
        box.addView(sub("\u5b98\u65b9\u7f16\u8f91\u9875\u7684\u300c\u5b89\u5168\u9009\u9879 / \u4f20\u8f93\u534f\u8bae / \u81ea\u5b9a\u4e49\u8bf7\u6c42\u5934 / \u81ea\u5b9a\u4e49\u54cd\u5e94\u5934 / Locations\u300d"
                + "\u5728\u5f00\u653e\u63a5\u53e3\u91cc\u65e0\u5bf9\u5e94\u5b57\u6bb5\uff0c\u9700\u5230\u5b98\u65b9\u9762\u677f\u4fee\u6539\uff1b\u672c\u9875\u4e0d\u5c55\u793a\u5047\u5f00\u5173\u3002", 10), lp(0, 12));
        final android.widget.CheckBox enc = new android.widget.CheckBox(this);
        enc.setText("启用加密 useEncryption"); enc.setTextSize(12); enc.setTextColor(TEXT);
        enc.setChecked("true".equalsIgnoreCase(pick(r, "useEncryption")));
        box.addView(enc, lp(0, 8));
        final android.widget.CheckBox cmp = new android.widget.CheckBox(this);
        cmp.setText("启用压缩 useCompression"); cmp.setTextSize(12); cmp.setTextColor(TEXT);
        cmp.setChecked("true".equalsIgnoreCase(pick(r, "useCompression")));
        box.addView(cmp, lp(0, 2));
        ScrollView sv = new ScrollView(this); sv.setVerticalScrollBarEnabled(false);
        sv.addView(box, new ScrollView.LayoutParams(MATCH, WRAP));
        niceBuilder().setTitle("编辑隧道配置 · " + c.title()).setView(sv)
                .setPositiveButton("提交到官方", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        mefSubmitEdit(c, es, enc.isChecked(), cmp.isChecked());
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void mefSubmitEdit(final Card c, final EditText[] es,
                               final boolean enc, final boolean cmp) {
        final String tk = mefToken();
        final int id = parseMefId(c.id);
        if (tk.length() == 0 || id <= 0) { toast("缺少访问密钥或 proxyId"); return; }
        final org.json.JSONObject b = new org.json.JSONObject();
        try {
            b.put("proxyId", id);
            for (int i = 0; i < MEF_EDIT_KEYS.length; i++) {
                String k = MEF_EDIT_KEYS[i], v = es[i].getText().toString().trim();
                if ("localPort".equals(k) || "remotePort".equals(k) || "nodeId".equals(k)) {
                    int n = 0;
                    try { n = Integer.parseInt(v); } catch (Throwable ignored) {}
                    if ("localPort".equals(k) && (n < 1 || n > 65535)) {
                        toast("本地端口需在 1-65535 之间（这正是启动报 error local_port 的常见原因）");
                        return;
                    }
                    b.put(k, n);
                } else b.put(k, v);
            }
            b.put("useEncryption", enc).put("useCompression", cmp);
        } catch (Throwable e) { toast("表单整理失败：" + e.getMessage()); return; }
        toast("正在提交到官方…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String res = net.lyu323.unified.mef.MefApi.update(tk, b);
                    runOnUiThread(new Runnable() { @Override public void run() {
                        mefForceSync(false);
                        logDiag("I", "MEF编辑", "已向官方提交隧道 #" + id + " 的配置修改，正在重拉官方列表校对",
                                "提交字段 " + b.length() + " 项 · 官方响应 " + net.lyu323.unified.mef.MefApi.clipText(res),
                                "以 /auth/proxy/list 的真实返回为准；若官方未接受修改，列表会保持原值");
                        resultDialog("ok", "配置修改已提交",
                                "官方已接收隧道 #" + id + " 的更新，正在重新同步",
                                "提交字段：" + b.length() + " 项（含本地端口、本地 IP、域名、节点）",
                                "已清理旧启动配置并强制重拉官方列表；下次启动会用新配置，不会再用改之前的缓存。",
                                res, null, "");
                    }});
                } catch (final Throwable e) {
                    final String m = String.valueOf(e.getMessage());
                    runOnUiThread(new Runnable() { @Override public void run() {
                        logEx("MEF编辑", "E", "官方未接受隧道 #" + id + " 的配置修改：" + m);
                        resultDialog("error", "配置修改未提交",
                                "官方 /auth/proxy/update 没有接受这次修改",
                                m,
                                "该接口在官方文档标注「将废弃」，可能已下线或要求额外字段；请到 ME Frp 面板或官方 App 修改，本 App 不会假装修改成功。修改后点 ⋮「强制同步官方配置」即可拉到本机。",
                                "", new Runnable() {
                            @Override public void run() { openUrl(net.lyu323.unified.mef.MefApi.PANEL); }
                        }, "打开 ME Frp 面板");
                    }});
                }
            }
        }, "mef-edit").start();
    }

    private void mefMenuConfig(final Card c) {
        final AlertDialog d = niceBuilder()
                .setTitle("ME Frp 启动配置 · " + c.title())
                .setMessage("正在从官方获取该隧道配置…")
                .setPositiveButton("复制", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        try {
                            CharSequence m = ((AlertDialog) x).findViewById(android.R.id.message) instanceof TextView
                                    ? ((TextView) ((AlertDialog) x).findViewById(android.R.id.message)).getText() : "";
                            copy(m.toString()); toast("已复制配置");
                        } catch (Throwable ignored) {}
                    }
                }).setNegativeButton("关闭", null).show();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String text = net.lyu323.unified.mef.MefConfig.fetch(
                            UnifiedActivity.this, mefToken(), parseMefId(c.id));
                    runOnUiThread(new Runnable() { @Override public void run() {
                        try {
                            boolean toml = net.lyu323.unified.mef.MefConfig.looksToml(text);
                            String kernel = net.lyu323.unified.mef.MefKernel.modeNote();
                            d.setMessage("官方原文（" + (toml ? "TOML" : "INI") + "）\n"
                                    + kernel + "\n\n" + text);
                        } catch (Throwable ignored) {}
                    } });
                } catch (final Throwable e) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        try {
                            d.setMessage(mefFriendlyError(e.getMessage())
                                    + "\n\n（可在日志页查看官方原始返回）");
                        } catch (Throwable ignored) {}
                    } });
                }
            }
        }, "mef-menu-config").start();
    }
    private void mefApiAct(final Card c, final String kind) {
        final String t = mefToken();
        final int id = parseMefId(c.id);
        if (t.length() == 0 || id <= 0) { toast("缺少密钥或 proxyId"); return; }
        toast("正在请求官方…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if ("kick".equals(kind)) net.lyu323.unified.mef.MefApi.kick(t, id);
                    else net.lyu323.unified.mef.MefApi.toggle(t, id, !isMarked(c, "disabled"));
                    final String msg = "kick".equals(kind) ? "已强制下线 #" + id : "已切换启用/禁用状态 #" + id;
                    if (!"kick".equals(kind))
                        sp.edit().putBoolean(markKey(c, "disabled"), !isMarked(c, "disabled")).commit();
                    runOnUiThread(new Runnable() { @Override public void run() {
                        toast(msg); logEx("MEF", "I", msg + " · " + c.title());
                        lastMefPull = 0; pullMefTunnels(); renderTunnelCards();
                    } });
                } catch (final Throwable e) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        toast("官方拒绝：" + e.getMessage());
                        logEx("MEF", "E", kind + " 失败：" + e.getMessage());
                    } });
                }
            }
        }, "mef-api").start();
    }
    private void mefToggle(final Card c) { mefApiAct(c, "toggle"); }
    private void mefDeleteConfirm(final Card c) {
        TextView tv = new TextView(this);
        tv.setText("将向 ME Frp 官方提交删除 #" + c.id + " " + c.name
                + "。官方开放文档未列出该端点的完整参数，若返回 404/400 说明端点路径已变更，请先到面板删除。");
        tv.setTextSize(13); tv.setTextColor(TEXT);
        final AlertDialog[] hd = new AlertDialog[1];
        View ok = btn("确认删除", true, null);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
                final String t = mefToken();
                final int id = parseMefId(c.id);
                new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            net.lyu323.unified.mef.MefApi.delete(t, id);
                            runOnUiThread(new Runnable() { @Override public void run() {
                                toast("官方已删除 #" + id); lastMefPull = 0; pullMefTunnels();
                            } });
                        } catch (final Throwable e) {
                            runOnUiThread(new Runnable() { @Override public void run() {
                                toast("删除失败：" + e.getMessage());
                                logEx("MEF", "E", "删除隧道失败：" + e.getMessage());
                            } });
                        }
                    }
                }, "mef-delete").start();
            }
        });
        View no = btn("取消", false, null);
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { if (hd[0] != null) hd[0].dismiss(); } catch (Throwable ignored) {}
            }
        });
        hd[0] = cardDialog("删除 MEF 隧道", "需官方接口支持", tv, new View[]{ok, no});
    }


    private String stateText() {
        try {
            return "ChmlFrp\uff1a" + net.lyu323.unified.chm.FrpService.stateLabel()
                    + "  |  ME Frp\uff1a" + net.lyu323.unified.mef.MefService.stateLabel();
        } catch (Throwable t) { return "\u72b6\u6001\u4ee5\u901a\u77e5\u680f\u4e3a\u51c6"; }
    }
    private String configText() {
        try {
            java.io.File f = net.lyu323.unified.chm.Config.current(this);
            return (f.exists() && f.length() > 0 ? "frp \u914d\u7f6e\u5df2\u5c31\u7eea" : "frp \u914d\u7f6e\u672a\u5c31\u7eea")
                + " \u00b7 " + cards.size() + " \u6761\u96a7\u9053";
        } catch (Throwable t) { return "\u914d\u7f6e\u8bfb\u53d6\u4e2d"; }
    }



    /** OAuth2 PKCE \u6388\u6743\u767b\u5f55\uff0c\u56de\u8c03\u7531 Manifest \u7684 chmlfrp scheme \u63a5\u6536\u3002 */
    private void startOAuth() {
        try {
            String[] pk = net.lyu323.unified.chm.Net.pkce();
            String state = java.util.UUID.randomUUID().toString().replace("-", "");
            sp.edit().putString("oauthVerifier", pk[0]).putString("oauthState", state).commit();
            Intent i = new Intent(UnifiedActivity.this,
                    net.lyu323.unified.qzhua.QzhuaAuthActivity.class);
            i.putExtra("authUrl", net.lyu323.unified.chm.Net.authorizeUrl(pk[1], state));
            startActivity(i);
            logEx("登录", "I", "打开轻爪 OAuth 授权页（App 内）· 客户端 "
                    + net.lyu323.unified.chm.Net.CLIENT_ID + " · 回调 "
                    + net.lyu323.unified.chm.Net.REDIRECT_URI);
            toast("在页内完成授权即自动写入永久登录");
        } catch (Throwable t) { toast("\u65e0\u6cd5\u6253\u5f00\u6388\u6743\u9875\uff1a" + t); }
    }

    private void handleOAuth(Intent i) {
        if (i == null || i.getData() == null) return;
        final Uri u = i.getData();
        if (!"chmlfrp".equals(u.getScheme()) && !"chmlerp".equals(u.getScheme())) return;
        final String code = u.getQueryParameter("code");
        final String state = u.getQueryParameter("state");
        if (code == null) { toast("\u6388\u6743\u672a\u5b8c\u6210"); return; }
        if (state == null || !state.equals(sp.getString("oauthState", ""))) {
            toast("state \u6821\u9a8c\u5931\u8d25\uff0c\u5df2\u5ffd\u7565\u56de\u8c03"); return;
        }
        final String verifier = sp.getString("oauthVerifier", "");
        setIntent(new Intent());
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String r = net.lyu323.unified.chm.Net.exchangeCode(code, verifier);
                    org.json.JSONObject o = new org.json.JSONObject(r);
                    final String at = o.optString("access_token", "");
                    final String rt = o.optString("refresh_token", "");
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (at.length() == 0) { toast("\u6388\u6743\u5931\u8d25\uff1a\u672a\u62ff\u5230\u4ee4\u724c"); return; }
                            long exp = 0;
                            try {
                                long ei = o.optLong("expires_in", 0);
                                if (ei > 0) exp = System.currentTimeMillis() + ei * 1000L;
                            } catch (Throwable ignored) {}
                            // 服务端未给 expires_in：按 15 分钟保守估计，尽快走主动续期
                            if (exp <= 0) exp = System.currentTimeMillis() + 900000L;
                            getSharedPreferences("chmlfrp", MODE_PRIVATE).edit().putString("token", at).commit();
                            sp.edit().putString("token", at).putString("oauthRefresh", rt)
                                .putLong("oauthExpiresAt", exp)
                                .putLong("oauthSavedAt", System.currentTimeMillis())
                                .putString("loginSource", "oauth")
                                .putBoolean("vaultClearedByUser", false)
                                .remove("oauthState").remove("oauthVerifier").commit();
                            CredVault.save(UnifiedActivity.this, at, rt, "", "oauth", exp);
                            CredVault.note(UnifiedActivity.this, "OAuth 登录成功 · 已写入保险箱");
                            dismissLogin(); refreshInfo(); afterLogin();
                            toast("OAuth \u767b\u5f55\u6210\u529f\uff0c\u4e0b\u6b21\u6253\u5f00\u65e0\u9700\u518d\u6388\u6743");
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { toast("\u6388\u6743\u5931\u8d25\uff1a" + t.getMessage()); }
                    });
                }
            }
        }, "oauth").start();
    }

}
