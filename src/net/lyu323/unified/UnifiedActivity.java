package net.lyu323.unified;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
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

/**
 * 统一隧道启动器 · v4.0.0 唯一 LAUNCHER。
 *
 * 不是把两套 UI 揉成一个「简化版」，而是**两个原 Activity 一行不改地保留**：
 *  · 点「进入 ChmlFrp 控制台」→ 原 v3.3.0 四页 UI，全部功能都在
 *  · 点「进入 Cpolar 控制台」  → 原 v1.4.0 四页 UI，全部功能都在
 * 两个引擎共用本壳，但服务 / 通知渠道 / 通知 ID / SharedPreferences / 配置
 * 全部隔离，可以同时运行、互不覆盖。
 *
 * 壳自己只加：双引擎状态总览、3D 启动特效（可关）、统一检查更新与本地下载、
 * 统一免责声明（一次同意覆盖两个引擎）、三仓库入口、脱敏运行诊断。
 */
public class UnifiedActivity extends Activity {

    public static final String REPO = "lyu323/unified-launcher";
    public static final String REPO_URL = "https://github.com/" + REPO;
    public static final String VERSION = "4.0.0";
    private static final String CHM_REPO = "https://github.com/lyu323/chmlfrp-launcher";
    private static final String CPO_REPO = "https://github.com/lyu323/cpolar-launcher";

    private SharedPreferences sp;
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView chmState, cpoState;
    private LinearLayout root;
    private final Runnable refresher = new Runnable() {
        @Override public void run() { refreshStates(); h.postDelayed(this, 2000); }
    };

    private SharedPreferences prefs() {
        return getSharedPreferences("unified", Context.MODE_PRIVATE);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = prefs();
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF0A1220);

        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        root.setPadding(pad, dp(28), pad, dp(32));
        sv.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        frame.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(frame);

        buildUi();
        if (sp.getBoolean("fx3d", true)) {
            UnionSplash s = new UnionSplash(this);
            frame.addView(s, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (!sp.getBoolean("disclaimerAgreed", false)) showDisclaimer();
        h.post(refresher);
        h.postDelayed(new Runnable() {
            @Override public void run() { autoCheck(); }
        }, 3500);
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStates();
    }

    @Override protected void onDestroy() {
        h.removeCallbacks(refresher);
        super.onDestroy();
    }

    // ------------------------------------------------------------ UI

    private void buildUi() {
        TextView title = text("统一隧道", 30, Color.WHITE, true);
        root.addView(title);
        root.addView(text("ChmlFrp v3.3.0  ×  Cpolar v1.4.0  ·  双引擎合体版", 13, 0xFF9AB4CC, false),
                lp(0, 6));
        root.addView(badge("v" + VERSION + "   ·   net.lyu323.unified   ·   public / MIT"),
                lp(0, 12));

        root.addView(section("引擎总览"), lp(0, 22));
        root.addView(engineCard(true), lp(0, 10));
        root.addView(engineCard(false), lp(0, 12));
        root.addView(tip("两个引擎可同时运行：服务、通知渠道、通知 ID、配置与令牌各自隔离，互不覆盖。"
                + "本壳只做入口与状态总览，不改动两套控制台里的任何功能。", 0), lp(0, 6));

        root.addView(section("统一功能"), lp(0, 22));
        LinearLayout card = card();
        card.addView(btn("🔄  检查更新（GitHub 新仓库）", 0, new View.OnClickListener() {
            @Override public void onClick(View v) { checkUpdate(false); }
        }));
        card.addView(btn("✨  3D 动态启动特效（可关闭）", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { toggleFx(); }
        }));
        card.addView(btn("📜  更新日志 / 关于", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { about(); }
        }));
        card.addView(btn("🛡  统一免责声明 / 域名清单", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { showDisclaimer(); }
        }));
        card.addView(btn("🔗  三个开源仓库", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { repos(); }
        }));
        card.addView(btn("✉  联系作者 / 加 QQ 好友", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { openQq(); }
        }));
        card.addView(btn("📄  复制脱敏运行诊断", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copy("统一隧道 运行诊断", diagnostics());
            }
        }));
        card.addView(btn("🔋  电池优化 / 权限引导", 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                            .setData(Uri.parse("package:" + getPackageName())));
                } catch (Exception e) {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.parse("package:" + getPackageName())));
                }
            }
        }));
        root.addView(card, lp(0, 6));
        root.addView(tip("进入任一控制台后，里面原有的 21 套主题、液态玻璃弹窗、通知栏 15 字段、"
                + "3D 特效开关、启动预检、一键自检、本地下载、多账号、签到 / 每日提醒、"
                + "架构说明、模板与守护重连等功能全部照常可用。", 1), lp(0, 10));
    }

    private LinearLayout engineCard(final boolean chm) {
        LinearLayout c = card();
        TextView name = text(chm ? "🟦  ChmlFrp 引擎" : "🟩  Cpolar 引擎", 19, Color.WHITE, true);
        c.addView(name);
        c.addView(text(chm
                ? "v3.3.0 · OAuth2+PKCE / 多账号 / 签到中心 / 节点连通 / 多隧道 / INI 内核"
                : "v1.4.0 · authtoken / 守护重连 / 预检 / 隧道诊断卡 / YAML 内核",
                12, 0xFF9AB4CC, false), lp(0, 6));
        TextView st = text("读取中…", 13, chm ? 0xFF88CCFF : 0xFF88FFCC, false);
        if (chm) chmState = st; else cpoState = st;
        c.addView(st, lp(0, 10));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(btn(chm ? "进入 ChmlFrp 控制台" : "进入 Cpolar 控制台", 0,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Intent i = new Intent(UnifiedActivity.this,
                                chm ? net.lyu323.unified.chm.MainActivity.class
                                    : net.lyu323.unified.cpo.MainActivity.class);
                        startActivity(i);
                    }
                }), new LinearLayout.LayoutParams(0, dp(46), 1));
        row.addView(btn("▶ / ■", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { toggleEngine(chm); }
        }), new LinearLayout.LayoutParams(dp(78), dp(46)));
        c.addView(row, lp(0, 12));
        return c;
    }

    private void refreshStates() {
        String a = "状态  " + (FrpService.isRunning() ? "● 运行中" : "○ 未运行")
                + "   ·   内核 " + abiLabel() + " / libfrpc.so";
        String b = "状态  " + (CpolarService.isRunning() ? "● 运行中" : "○ 未运行")
                + "   ·   内核 " + abiLabel() + " / libcpolar.so";
        if (chmState != null) chmState.setText(a);
        if (cpoState != null) cpoState.setText(b);
    }

    private void toggleEngine(boolean chm) {
        Intent i;
        if (chm) {
            i = new Intent(this, FrpService.class).setAction(
                    FrpService.isRunning() ? FrpService.ACTION_STOP : FrpService.ACTION_START);
        } else {
            i = new Intent(this, CpolarService.class).setAction(
                    CpolarService.isRunning() ? CpolarService.ACTION_STOP : CpolarService.ACTION_START);
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        toast((chm ? "ChmlFrp" : "Cpolar") + " 已请求"
                + (FrpService.isRunning() || CpolarService.isRunning() ? "操作" : "启动"));
        h.postDelayed(new Runnable() { @Override public void run() { refreshStates(); } }, 900);
    }

    private String abiLabel() {
        return Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "未知";
    }

    // ------------------------------------------------------------ 检查更新 / 本地下载

    private void autoCheck() {
        if (!sp.getBoolean("autoCheck", true)) return;
        long last = sp.getLong("lastAutoCheck", 0L);
        if (System.currentTimeMillis() - last < 6 * 3600_000L) return;
        sp.edit().putLong("lastAutoCheck", System.currentTimeMillis()).commit();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final UpdateChecker.Info info = UpdateChecker.parse(UpdateChecker.fetch());
                    h.post(new Runnable() {
                        @Override public void run() {
                            // 有新版才弹窗，没有完全静默
                            if (info.ok && info.newer) showUpdate(info);
                        }
                    });
                } catch (Exception ignored) {}
            }
        }, "union-autocheck").start();
    }

    private void checkUpdate(final boolean force) {
        toast("正在检查更新…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String json = UpdateChecker.fetch();
                    final UpdateChecker.Info info = UpdateChecker.parse(json);
                    h.post(new Runnable() {
                        @Override public void run() {
                            sp.edit().putLong("lastManualCheck", System.currentTimeMillis()).commit();
                            showUpdate(info);
                        }
                    });
                } catch (final Exception e) {
                    h.post(new Runnable() {
                        @Override public void run() { toast("检查失败：" + e.getMessage()); }
                    });
                }
            }
        }, "union-check").start();
    }

    private void showUpdate(final UpdateChecker.Info info) {
        if (!info.ok) {
            new AlertDialog.Builder(this).setTitle("检查更新")
                    .setMessage(info.status() + "\n\n数据源：" + UpdateChecker.API_LATEST)
                    .setPositiveButton("打开 Releases", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { open(REPO_URL + "/releases"); }
                    }).setNegativeButton("关闭", null).show();
            return;
        }
        String body = UpdateChecker.plain(info.body);
        String msg = info.status() + "\n\n" + (info.name.length() > 0 ? info.name + "\n\n" : "")
                + (body.length() > 0 ? body : "（本次没有更新说明）")
                + "\n\n数据源：" + UpdateChecker.API_LATEST
                + "\n不上传任何令牌 / 设备 / 日志；不自动下载安装。";
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("检查更新")
                .setMessage(msg)
                .setNeutralButton("查看更新日志", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        open(REPO_URL + "/blob/main/CHANGELOG.md");
                    }
                })
                .setNegativeButton("关闭", null);
        if (info.newer && info.apkUrl.length() > 0) {
            b.setPositiveButton("⬇ 本地下载", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { localDownload(info.apkUrl); }
            });
        }
        b.show();
    }

    private void localDownload(String url) {
        final ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(16), dp(20), dp(8));
        box.addView(text("正在从 GitHub Release 下载 APK…", 13, 0xFFCCCCCC, false));
        box.addView(pb, lp(0, 12));
        final AlertDialog dlg = new AlertDialog.Builder(this).setTitle("⬇ 本地下载")
                .setView(box).setNegativeButton("取消", null).show();
        ApkDownloader.start(this, url, new ApkDownloader.Callback() {
            @Override public void progress(long done, long total) {
                pb.setProgress(total > 0 ? (int) (done * 100 / total) : 0);
            }
            @Override public void done(java.io.File f) {
                try { dlg.dismiss(); } catch (Exception ignored) {}
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(ApkProvider.uri(UnifiedActivity.this, f.getName()),
                            ApkProvider.MIME);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    toast("下载完成，是否安装由你在系统界面确认");
                } catch (Exception e) { toast("调起安装界面失败：" + e.getMessage()); }
            }
            @Override public void error(String m) {
                try { dlg.dismiss(); } catch (Exception ignored) {}
                toast("下载失败：" + m);
            }
        });
    }

    // ------------------------------------------------------------ 弹窗

    private void toggleFx() {
        final boolean on = sp.getBoolean("fx3d", true);
        new AlertDialog.Builder(this).setTitle("3D 动态启动特效")
                .setMessage("当前：" + (on ? "开启" : "关闭")
                        + "\n\n纯 Canvas 手写的双线框多面体 + 双光环 + 60 粒子 + 扫描光，零第三方依赖。\n"
                        + "关闭后启动更快、更省电；两套控制台各自的 3D 开关仍在各自设置页。")
                .setPositiveButton(on ? "关闭" : "开启", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp.edit().putBoolean("fx3d", !on).commit();
                        toast("已" + (on ? "关闭" : "开启") + "，下次启动生效");
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void about() {
        new AlertDialog.Builder(this).setTitle("统一隧道启动器 v4.0.0")
                .setMessage("由 ChmlFrp v3.3.0（arm64 + 全架构两个版本）与 Cpolar v1.4.0 合并而来。\n\n"
                        + "一个 APK 内同时包含：\n"
                        + "  · 3 个 ABI 的 libfrpc.so（arm64 / armeabi-v7a / x86_64）\n"
                        + "  · libcpolar.so（官方 32 位 ARM 客户端，各 ABI 目录均放一份）\n"
                        + "  · 两套完整控制台 UI 与全部功能（未经删减）\n"
                        + "  · 统一入口、状态总览、检查更新与本地下载\n\n"
                        + "新包名 net.lyu323.unified：与旧版不是同一个应用，"
                        + "旧 App 的令牌 / 配置 / 隧道缓存不会自动迁移，请重新登录。\n"
                        + "两个引擎可同时安装运行，也可只用一个。\n\n"
                        + "未做真机验证；内核二进制为第三方闭源客户端，不随源码分发。")
                .setPositiveButton("看更新日志", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        open(REPO_URL + "/blob/main/CHANGELOG.md");
                    }
                }).setNegativeButton("关闭", null).show();
    }

    private void showDisclaimer() {
        String msg = "统一隧道启动器 · 免责声明与域名清单（一次同意覆盖两个引擎）\n\n"
                + "① 本 App 只是本地启动器，不提供任何服务器、节点或穿透服务；"
                + "账号、令牌、节点、套餐与可用性由 ChmlFrp / Cpolar 官方决定。\n\n"
                + "② 会联网的地址（全部为只读 GET 或用户主动触发）：\n"
                + "  · ChmlFrp 官网 / 面板 / API / OAuth 授权页（登录、拉取配置、签到）\n"
                + "  · ChmlFrp 节点 uk.frp.one:7000 等（隧道数据）\n"
                + "  · Cpolar 官方面板 dashboard.cpolar.com（用户主动打开）\n"
                + "  · 本机 127.0.0.1:4040 / 9200（客户端自带接口，不上传）\n"
                + "  · api.github.com + github.com + GitHub 资产 CDN（检查更新 / 本地下载）\n"
                + "  · qm.qq.com（用户主动点「联系作者」，官方公开短链）\n\n"
                + "③ 令牌 / authtoken / 配置 / 日志 / 隧道缓存 / 账号档案只存本机，卸载即清除；"
                + "检查更新不上传设备、账号、令牌或日志；不自动下载安装，是否安装由你确认。\n\n"
                + "④ 内置内核是第三方闭源二进制：ChmlFrp 魔改 frpc 与 fatedier frp 0.61.1、"
                + "Cpolar 2022 年 32 位 ARM 客户端；权利归各自原作者，不随本仓库源码分发。\n\n"
                + "⑤ 前台服务、通知、开机自启、电池优化白名单仅用于维持隧道；"
                + "不申请定位 / 通讯录 / 电话 / 存储 / 相机 / 短信等隐私权限，"
                + "不读 IMEI / MAC / 位置 / 账号 / 应用列表。\n\n"
                + "⑥ 刷机 / root / 改内核不在本 App 范围；请自行评估网络与合规风险。";
        new AlertDialog.Builder(this).setTitle("免责声明").setMessage(msg)
                .setCancelable(false)
                .setPositiveButton("我已阅读并同意", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp.edit().putBoolean("disclaimerAgreed", true).commit();
                        try { Disclaimer.agree(UnifiedActivity.this); } catch (Exception ignored) {}
                        try { net.lyu323.unified.cpo.Disclaimer.agree(UnifiedActivity.this); }
                        catch (Exception ignored) {}
                        toast("已同意；两个引擎的声明不再重复弹出");
                    }
                })
                .setNegativeButton("查看域名清单", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { hosts(); }
                }).show();
    }

    private void hosts() {
        new AlertDialog.Builder(this).setTitle("域名清单（只读）")
                .setMessage("ChmlFrp: www.chmlfrp.net / panel.chmlfrp.net / panel.chmlfrp.com / "
                        + "api.chmlfrp.com / api.chmlfrp.net / docs.chmlfrp.net / uk.frp.one\n"
                        + "Cpolar: dashboard.cpolar.com / www.cpolar.com / 本机 4040、9200\n"
                        + "GitHub: api.github.com / github.com / *.githubusercontent.com\n"
                        + "QQ: qm.qq.com（官方公开短链）\n\n"
                        + "完整清单在两套控制台各自的「网络与隐私 · 域名清单」里。")
                .setPositiveButton("知道了", null).show();
    }

    private void repos() {
        final String[] items = {"统一隧道（本仓库 · v4.0.0）", "ChmlFrp 启动器（v3.3.0）",
                "Cpolar 启动器（v1.4.0）"};
        final String[] urls = {REPO_URL, CHM_REPO, CPO_REPO};
        new AlertDialog.Builder(this).setTitle("三个开源仓库 · public / MIT")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { open(urls[w]); }
                }).setNegativeButton("关闭", null).show();
    }

    private void openQq() {
        try {
            QqHelper.Result r = QqHelper.launch(this, QqHelper.QQ_LANDING_DEFAULT,
                    QqHelper.QQ_RAWUIN_DEFAULT, QqHelper.QQ_CARDTYPE_DEFAULT, "");
            toast(r.qqInstalled ? "已打开 QQ 加好友页" : "未检测到 QQ，已用浏览器打开官方短链");
        } catch (Exception e) {
            open(QqHelper.QQ_URL);
        }
    }

    private String diagnostics() {
        StringBuilder b = new StringBuilder("统一隧道启动器 运行诊断（已脱敏）\n");
        b.append("版本      ").append(VERSION).append(" (versionCode ").append("1").append(")\n");
        b.append("包名      ").append(getPackageName()).append('\n');
        b.append("设备      ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
         .append(" · Android ").append(Build.VERSION.RELEASE).append('\n');
        b.append("ABI       ").append(abiLabel()).append('\n');
        b.append("ChmlFrp   ").append(FrpService.isRunning() ? "运行中" : "未运行")
         .append(" · CLI v3.3.0\n");
        b.append("Cpolar    ").append(CpolarService.isRunning() ? "运行中" : "未运行")
         .append(" · CLI v1.4.0\n");
        b.append("内置内核  libfrpc.so × 3 ABI + libcpolar.so（各 ABI 目录）\n");
        b.append("主题      两套各 21 套（各自独立）\n");
        b.append("声明      ").append(sp.getBoolean("disclaimerAgreed", false) ? "已同意" : "未同意")
         .append('\n');
        b.append("3D 特效   ").append(sp.getBoolean("fx3d", true) ? "开启" : "关闭").append('\n');
        b.append("\n不含：令牌 / authtoken / 公网域名 / 日志正文 / 账号 / 设备标识 / 应用列表。");
        return b.toString();
    }

    // ------------------------------------------------------------ 小工具

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private LinearLayout.LayoutParams lp(int top, int extra) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(top) + dp(extra);
        return p;
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(null, bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        return t;
    }

    private TextView section(String s) {
        TextView t = text(s, 15, 0xFF66CCFF, true);
        return t;
    }

    private TextView badge(String s) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF153048); g.setCornerRadius(dp(10));
        g.setStroke(dp(1), 0xFF2E5C88);
        TextView t = text(s, 11, 0xFFA8D4FF, false);
        t.setBackground(g); t.setPadding(dp(10), dp(7), dp(10), dp(7));
        return t;
    }

    private TextView tip(String s, int kind) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(kind == 0 ? 0xFF12283A : 0xFF1A2430);
        g.setCornerRadius(dp(10));
        TextView t = text(s, 12, 0xFF9AB4CC, false);
        t.setBackground(g); t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setLineSpacing(dp(3), 1f);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF142032); g.setCornerRadius(dp(14));
        g.setStroke(dp(1), 0xFF263B54);
        c.setBackground(g);
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        return c;
    }

    private android.widget.Button btn(String s, int style, View.OnClickListener l) {
        final int fill = style == 0 ? 0xFF1E6FD9 : 0xFF21364C;
        final int press = style == 0 ? 0xFF1557B0 : 0xFF2C4A68;
        GradientDrawable n = new GradientDrawable();
        n.setColor(fill); n.setCornerRadius(dp(10));
        GradientDrawable p = new GradientDrawable();
        p.setColor(press); p.setCornerRadius(dp(10));
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed}, p);
        sd.addState(new int[]{}, n);
        android.widget.Button b = new android.widget.Button(this);
        b.setText(s); b.setTextSize(13); b.setTextColor(Color.WHITE);
        b.setAllCaps(false); b.setBackground(sd); b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(7);
        b.setLayoutParams(lp);
        return b;
    }

    private void open(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { toast("无法打开链接"); }
    }

    private void copy(String label, String s) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText(label, s));
            toast("已复制（已脱敏）");
        } catch (Exception e) { toast("复制失败"); }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
