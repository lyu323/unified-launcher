package net.lyu323.unified.cpo;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * v1.4.0 · 把 ChmlFrp v3.3.0 有、Cpolar v1.3.0 没有的功能全部对齐过来。
 *
 * 设计上刻意做成**一个自包含类**：MainActivity 只加两行
 * （consolePage 末尾 + settingsPage 末尾），不改它原有 1974 行里的任何布局逻辑，
 * 避免破坏已经验证过的四页导航 / 玻璃弹窗 / 更新流程。
 *
 * 对齐清单：
 *  ① 启动预检              ② 一键自检
 *  ③ 登录一次免再登录 / 多账号档案 / 剪贴板导入 / 退出登录
 *  ④ 所有隧道 / 多选启动 / 诊断卡 / 清空缓存 / 复制清单
 *  ⑤ 四层架构说明 + 适配度评分
 *  ⑥ 节点连通测试 + 延迟评级
 *  ⑦ 每日提醒 / 本地打卡（如实：Cpolar 官方无签到接口）
 *  ⑧ 配置模板 / 配置自检 / 导出分享
 *  ⑨ 通知栏 15 字段多选 / 三档密度 / 5 组动作 / 折叠行 / 事件渠道 / 速度刷新
 *  ⑩ 守护自动重连上限
 *  ⑪ 面板状态刷新（本机 4040 口径）
 *  ⑫ 复制脱敏运行诊断
 */
public final class Extras {
    private Extras() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("cpolar", Context.MODE_PRIVATE);
    }

    private static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    private static void copy(Context c, String s) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Cpolar", s));
            toast(c, "已复制");
        } catch (Exception e) { toast(c, "复制失败"); }
    }

    private static void open(Context c, String url) {
        try { c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { toast(c, "无法打开链接"); }
    }

    private static void refreshNotify(Context c) { CpolarService.refresh(c); }

    // ------------------------------------------------------------ 控制台快捷按钮

    public static View consoleButtons(final Activity a) {
        return Ui.row(a,
            Ui.button(a, "⚡ 启动预检", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { precheck(a); }
            }),
            Ui.button(a, "🔎 一键自检", 1, new View.OnClickListener() {
                @Override public void onClick(View v) { selfCheck(a); }
            }),
            Ui.button(a, "📋 所有隧道 / 多选", 2, new View.OnClickListener() {
                @Override public void onClick(View v) { tunnels(a); }
            }));
    }

    // ------------------------------------------------------------ 设置页区块

    public static LinearLayout build(final Activity a) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);

        box.addView(Ui.section(a, "与 ChmlFrp 对齐的功能 · v1.4.0"), Ui.gap(a, 8));
        box.addView(Ui.osTip(a,
                "这一组是从 ChmlFrp v3.3.0 搬过来的能力，按 Cpolar 官方事实改写："
                + "没有 OAuth / 签到接口就不伪造，全部标注本地口径。", 0), Ui.gap(a, 8));

        LinearLayout card = Ui.card(a);
        addBtn(card, a, "🔎 一键自检（内核 / ABI / 配置 / 令牌 / 守护 / QQ）", 1,
                new View.OnClickListener() { @Override public void onClick(View v) { selfCheck(a); } });
        addBtn(card, a, "⚡ 启动预检（一次汇总能否启动）", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { precheck(a); } });
        addBtn(card, a, "🔐 令牌状态 / 多账号 / 粘贴导入 / 退出登录", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { accounts(a); } });
        addBtn(card, a, "📋 所有隧道 / 多选启动 / 清空缓存 / 复制清单", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { tunnels(a); } });
        addBtn(card, a, "🧩 四层架构说明 + 适配度评分", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { arch(a); } });
        addBtn(card, a, "🌐 节点连通测试 / 延迟评级", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { netTest(a); } });
        addBtn(card, a, "🗓 每日提醒 / 本地打卡（官方无签到接口）", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { daily(a); } });
        addBtn(card, a, "🧾 配置模板 / 配置自检 / 导出分享", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { templates(a); } });
        addBtn(card, a, "🔔 通知栏内容（15 字段 / 密度 / 动作组合）", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { notifyFields(a); } });
        addBtn(card, a, "🛡 守护自动重连上限（0 / 3 / 5 / 10）", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { guardLimit(a); } });
        addBtn(card, a, "📊 刷新面板状态（本机 4040 口径）", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { panelStatus(a); } });
        addBtn(card, a, "📄 复制脱敏运行诊断", 2,
                new View.OnClickListener() { @Override public void onClick(View v) { copy(a, diag(a)); } });

        box.addView(card, Ui.gap(a, 10));
        return box;
    }

    private static void addBtn(LinearLayout card, Context c, String text, int style,
                               View.OnClickListener l) {
        card.addView(Ui.button(c, text, style, l), Ui.gap(c, 6));
    }

    // ------------------------------------------------------------ ① 一键自检

    private static void selfCheck(final Activity a) {
        final SharedPreferences p = sp(a);
        StringBuilder b = new StringBuilder("一键自检 · 统一 v"
                + net.lyu323.unified.BuildInfo.VERSION + " · Cpolar 引擎\n\n");
        b.append("内核     ").append(CpolarService.binaryInfo(a)).append('\n');
        b.append("类型     ").append(CpolarKernel.typeLabel()).append('\n');
        b.append("ABI      ").append(Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "未知").append('\n');
        b.append("配置     ").append(configState(a)).append('\n');
        b.append("令牌     ").append(Session.statusText(a)).append('\n');
        b.append("守护     ").append(CpolarService.guardLabel(a)).append('\n');
        b.append("面板     ").append(CpolarApi.panelSummary(a)).append('\n');
        b.append("权限     ").append(Perm.summarySafe(a)).append('\n');
        b.append("ROM      ").append(RomInfo.detect(a).name).append('\n');
        b.append("主题     ").append(Theme.of(p.getInt("themeId", 0)).name).append('\n');
        b.append("QQ       ").append(qqSummary(a)).append('\n');
        b.append("网络     ").append(networkLabel(a)).append('\n');
        ArchInfo.Score s = ArchInfo.score(a);
        b.append("\n适配度   ").append(s.value).append(" / 100\n");
        for (String t : s.tips) b.append("  ").append(t).append('\n');
        b.append("\n自检全在本机完成，不向任何服务器发送 Token；"
                + "「面板」读的是 127.0.0.1:4040，隧道没启动时显示不可用属正常。");

        new GlassDialog.Builder(a).setTitle("🔎 一键自检")
                .setSubtitle("一次看完全部环境项")
                .setMessage(b.toString())
                .setScrollable(true).setAutoShrink(true)
                .setTip("适配度只反映本机条件，不代表隧道一定连得上", 2)
                .setNeutralButton("复制结果", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { copy(a, diag(a)); }
                })
                .setPositiveButton("知道了", null).show();
    }

    private static String configState(Context c) {
        String yml = CpolarConfig.read(c);
        String err = CpolarConfig.validate(yml);
        if (err.length() > 0) {
            List<CpolarTunnel> l = CpolarConfig.deserialize(sp(c).getString("tunnels", ""));
            return "本机已存 " + l.size() + " 条隧道，启动时自动生成 cpolar.yml";
        }
        return "✓ 有效 · " + CpolarConfig.count(yml) + " 条隧道（YAML）";
    }

    private static String networkLabel(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkInfo n = cm.getActiveNetworkInfo();
            return n == null ? "无网络" : (n.isConnected() ? n.getTypeName() + " · 已连接" : "未连接");
        } catch (Exception e) { return "未知"; }
    }

    // ------------------------------------------------------------ ② 启动预检

    private static void precheck(final Activity a) {
        Precheck.Result r = Precheck.run(a);
        CpolarService.append(a, "[预检] " + r.text.replace('\n', ' '));
        new GlassDialog.Builder(a).setTitle("⚡ 启动预检")
                .setSubtitle(r.ok ? "✓ 全部通过" : "⚠ 有项目待处理")
                .setMessage(r.text)
                .setScrollable(true).setAutoShrink(true)
                .setTip(r.ok ? "可以点「启动隧道」" : "处理完再启动更稳；内核仍可尝试启动", r.ok ? 0 : 2)
                .setPositiveButton(r.ok ? "▶ 现在启动" : "知道了",
                        r.ok ? new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                a.startService(new Intent(a, CpolarService.class)
                                        .setAction(CpolarService.ACTION_START));
                                toast(a, "已请求启动");
                            }
                        } : null)
                .setNegativeButton("关闭", null).show();
    }

    // ------------------------------------------------------------ ③ 令牌 / 多账号

    private static void accounts(final Activity a) {
        final List<AccountStore.A> list = AccountStore.list(a);
        StringBuilder b = new StringBuilder();
        b.append(Session.statusText(a)).append('\n');
        b.append("当前档案  ").append(Session.label(a)).append('\n');
        b.append("保存时间  ").append(Session.expiryLabel(a)).append('\n');
        b.append("本机档案  ").append(list.size()).append(" 个（只存本机，不上传）\n\n");
        for (int i = 0; i < list.size(); i++)
            b.append("  ").append(i + 1).append(". ").append(list.get(i).label)
             .append("  ").append(list.get(i).shortToken()).append('\n');
        if (list.isEmpty()) b.append("  （暂无，粘贴 Token 后会自动建档）\n");

        String[] items = {"粘贴 / 导入 authtoken", "切换到已存档案", "删除某个档案",
                          "退出登录（保留隧道配置）", "复制脱敏状态"};
        new GlassDialog.Builder(a).setTitle("🔐 令牌与多账号")
                .setSubtitle("Cpolar 官方没有公开 OAuth 端点，不伪造续期请求")
                .setMessage(b.toString())
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) importToken(a);
                        else if (w == 1) switchAccount(a, list);
                        else if (w == 2) removeAccount(a, list);
                        else if (w == 3) {
                            Session.clear(a);
                            toast(a, "已退出登录（隧道配置保留）");
                        } else copy(a, Session.statusText(a));
                    }
                })
                .setNegativeButton("关闭", null).show();
    }

    private static void importToken(final Activity a) {
        final android.widget.EditText et = Ui.edit(a,
                "粘贴 authtoken，或含 token= / access_token 的文本", 3, false, false);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(Ui.label(a, "支持裸令牌 / YAML 里的 authtoken: / JSON 的 access_token"), Ui.gap(a, 4));
        box.addView(et, Ui.gap(a, 6));
        new GlassDialog.Builder(a).setTitle("粘贴 / 导入 authtoken")
                .setSubtitle("登录一次，之后启动不用再填")
                .setView(box)
                .setTip("令牌只存本机 sp(cpolar)，不向任何第三方发送", 0)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String raw = et.getText().toString();
                        String t = AccountStore.extractToken(raw);
                        if (t.length() == 0) t = raw.trim();
                        if (t.length() < 8) { toast(a, "令牌太短，请检查"); return; }
                        sp(a).edit().putString("token", t).commit();
                        Session.save(a, t, "");
                        Session.ensure(a);
                        toast(a, "已保存并保持登录");
                    }
                })
                .setNegativeButton("取消", null).show();
    }

    private static void switchAccount(final Activity a, final List<AccountStore.A> list) {
        if (list.isEmpty()) { toast(a, "还没有已存档案"); return; }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++)
            items[i] = list.get(i).label + "  " + list.get(i).shortToken();
        new GlassDialog.Builder(a).setTitle("切换档案")
                .setSingleChoiceItems(items, -1, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        AccountStore.switchTo(a, w);
                        Session.save(a, sp(a).getString("token", ""), list.get(w).label);
                        toast(a, "已切换到 " + list.get(w).label);
                        d.dismiss();
                    }
                })
                .setNegativeButton("取消", null).show();
    }

    private static void removeAccount(final Activity a, final List<AccountStore.A> list) {
        if (list.isEmpty()) { toast(a, "还没有已存档案"); return; }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) items[i] = list.get(i).label;
        new GlassDialog.Builder(a).setTitle("删除档案（只删本机记录）")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        AccountStore.remove(a, w);
                        toast(a, "已删除；当前令牌不受影响");
                    }
                })
                .setNegativeButton("取消", null).show();
    }

    // ------------------------------------------------------------ ④ 所有隧道 / 多选

    private static void tunnels(final Activity a) {
        final List<CpolarTunnel> all = CpolarConfig.deserialize(sp(a).getString("tunnels", ""));
        final boolean[] picked = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) picked[i] = true;

        StringBuilder b = new StringBuilder();
        b.append("本机配置  ").append(all.size()).append(" 条（cpolar.yml / 本机缓存）\n");
        List<String> online = CpolarApi.tunnelNames(a);
        b.append("本机接口  ").append(online.isEmpty()
                ? "隧道未启动，4040 不可用（正常）" : online.size() + " 条在线 · 非服务端统计").append('\n');
        for (String n : online) b.append("  · ").append(n).append('\n');
        b.append("\n说明：cpolar 用 start-all 一个进程跑全部隧道；"
                + "这里的「多选」是把勾选的隧道写回本机配置后启动，不会起多个进程。");

        String[] items = {"勾选隧道并启动", "复制隧道清单", "粘贴 JSON 导入清单",
                          "清空隧道缓存", "查看原始响应诊断"};
        new GlassDialog.Builder(a).setTitle("📋 所有隧道 / 多选启动")
                .setSubtitle("与 ChmlFrp 的「显示所有隧道 + 多选」对齐")
                .setMessage(b.toString())
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) pickTunnels(a, all, picked);
                        else if (w == 1) copy(a, TunnelStore.asText(TunnelStore.load(a)));
                        else if (w == 2) importTunnelJson(a);
                        else if (w == 3) {
                            sp(a).edit().putString("tunnels", "").commit();
                            TunnelStore.save(a, "[]");
                            toast(a, "已清空本机隧道缓存");
                        } else showTunnelRaw(a);
                    }
                })
                .setNegativeButton("关闭", null).show();
    }

    private static void pickTunnels(final Activity a, final List<CpolarTunnel> all,
                                    final boolean[] picked) {
        if (all.isEmpty()) { toast(a, "还没有隧道，先去配置页添加"); return; }
        String[] names = new String[all.size()];
        for (int i = 0; i < all.size(); i++) names[i] = all.get(i).title();
        new GlassDialog.Builder(a).setTitle("勾选要启动的隧道")
                .setTip("取消勾选的隧道会从本次生成的配置里去掉", 2)
                .setMultiChoiceItems(names, picked,
                        new DialogInterface.OnMultiChoiceClickListener() {
                            @Override public void onClick(DialogInterface d, int w, boolean on) {
                                picked[w] = on;
                            }
                        })
                .setPositiveButton("应用并启动", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        List<CpolarTunnel> use = new java.util.ArrayList<CpolarTunnel>();
                        for (int i = 0; i < all.size(); i++) if (picked[i]) use.add(all.get(i));
                        if (use.isEmpty()) { toast(a, "一条都没勾"); return; }
                        String token = Session.token(a);
                        if (token.length() == 0) { toast(a, "请先粘贴 authtoken"); return; }
                        String yml = CpolarConfig.build(token, use);
                        try { CpolarConfig.write(a, yml); }
                        catch (Exception e) { toast(a, "写入配置失败：" + e.getMessage()); return; }
                        sp(a).edit().putString("tunnels", CpolarConfig.serialize(use)).commit();
                        a.startService(new Intent(a, CpolarService.class)
                                .setAction(CpolarService.ACTION_START));
                        toast(a, "已按 " + use.size() + " 条隧道生成配置并启动");
                    }
                })
                .setNegativeButton("取消", null).show();
    }

    private static void importTunnelJson(final Activity a) {
        final android.widget.EditText et = Ui.edit(a, "粘贴 /api/tunnels 或面板返回的 JSON", 5, true, false);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(et, Ui.gap(a, 4));
        new GlassDialog.Builder(a).setTitle("粘贴 JSON 导入隧道清单")
                .setSubtitle("兼容 data.list / data.records / 顶层数组 / tunnels / 名字数组")
                .setView(box)
                .setPositiveButton("解析并保存", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String s = et.getText().toString();
                        TunnelStore.save(a, s);
                        int n = TunnelStore.load(a).size();
                        toast(a, n > 0 ? "解析出 " + n + " 条" : "没解析出隧道，已保留原文供诊断");
                    }
                })
                .setNegativeButton("取消", null).show();
    }

    private static void showTunnelRaw(final Activity a) {
        String raw = TunnelStore.raw(a);
        String diag = raw.length() == 0 ? "（本机还没有缓存过接口响应）" : TunnelStore.diagnose(raw);
        new GlassDialog.Builder(a).setTitle("原始响应诊断")
                .setMessage(diag)
                .setScrollable(true).setAutoShrink(true)
                .setTip("解析不到时显示原文预览，不会丢空壳", 2)
                .setPositiveButton("知道了", null).show();
    }

    // ------------------------------------------------------------ ⑤ 架构 / 适配度

    private static void arch(final Activity a) {
        ArchInfo.Score s = ArchInfo.score(a);
        StringBuilder b = new StringBuilder(ArchInfo.text(a));
        b.append("\n适配度  ").append(s.value).append(" / 100\n");
        for (String t : s.tips) b.append("  ").append(t).append('\n');
        b.append("\n评分只反映本机条件（ABI / 内核 / 令牌 / 电池白名单 / 通知 / 动效档位），"
                + "不代表隧道一定连得上；ROM 后台策略需按品牌单独放行。");
        new GlassDialog.Builder(a).setTitle("🧩 四层架构说明 + 适配度")
                .setSubtitle("本机实时读取 · 不读 IMEI / MAC / 位置 / 通讯录 / 账号 / 应用列表")
                .setMessage(b.toString())
                .setScrollable(true).setAutoShrink(true)
                .setPositiveButton("知道了", null).show();
    }

    // ------------------------------------------------------------ ⑥ 节点连通测试

    private static void netTest(final Activity a) {
        final GlassDialog.Builder b = new GlassDialog.Builder(a)
                .setTitle("🌐 节点连通测试")
                .setSubtitle("纯 TCP connect，正在测…")
                .setMessage("请稍候…")
                .setNegativeButton("关闭", null);
        b.show();
        new Thread(new Runnable() {
            @Override public void run() {
                final String r = CpolarApi.allTests();
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        CpolarService.append(a, "[连通] " + r.replace('\n', ' '));
                        new GlassDialog.Builder(a).setTitle("🌐 节点连通测试")
                                .setSubtitle("延迟评级：优 <200ms / 良 <500ms / 偏差 >1500ms")
                                .setMessage(r)
                                .setScrollable(true).setAutoShrink(true)
                                .setTip("测试只代表 TCP 可达，不代表服务端一定接受隧道", 2)
                                .setPositiveButton("知道了", null).show();
                    }
                });
            }
        }, "cpolar-nettest").start();
    }

    // ------------------------------------------------------------ ⑦ 每日提醒 / 打卡

    private static void daily(final Activity a) {
        new GlassDialog.Builder(a).setTitle("🗓 每日提醒 / 本地打卡")
                .setSubtitle("与 ChmlFrp「签到中心」对齐，但按 Cpolar 事实改写")
                .setMessage(CpolarSign.summary(a))
                .setScrollable(true).setAutoShrink(true)
                .setTip("Cpolar 官方没有公开签到 / 积分接口，本模块不显示积分、不代表官方状态", 2)
                .setPositiveButton("打开官方面板", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        CpolarSign.recordVisit(a);
                        open(a, CpolarSign.PANEL_URL);
                    }
                })
                .setNeutralButton("关闭提醒", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp(a).edit().putBoolean("dailyRemind", false).commit();
                        toast(a, "已关闭每日提醒");
                    }
                })
                .setNegativeButton("关闭", null).show();
    }

    // ------------------------------------------------------------ ⑧ 模板 / 自检 / 导出

    private static void templates(final Activity a) {
        new GlassDialog.Builder(a).setTitle("🧾 cpolar.yml 模板")
                .setSubtitle("5 套常用配置，自动填入当前 Token")
                .setSingleChoiceItems(Templates.names(), -1,
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                d.dismiss();
                                templatePreview(a, w);
                            }
                        })
                .setNegativeButton("取消", null).show();
    }

    private static void templatePreview(final Activity a, final int idx) {
        final String text = Templates.fill(a, idx);
        String[] items = {"写入 cpolar.yml", "配置自检", "导出分享（脱敏）", "复制文本"};
        new GlassDialog.Builder(a).setTitle(Templates.names()[idx])
                .setMessage(text)
                .setScrollable(true).setAutoShrink(true)
                .setTip("写入会覆盖当前 cpolar.yml，建议先导出备份", 2)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) {
                            try { CpolarConfig.write(a, text); toast(a, "已写入配置"); }
                            catch (Exception e) { toast(a, "写入失败：" + e.getMessage()); }
                        } else if (w == 1) {
                            String err = CpolarConfig.validate(text);
                            String r = err.length() == 0
                                    ? "✓ 配置语法通过 · " + CpolarConfig.count(text) + " 条隧道\n"
                                      + CpolarKernel.formatHint()
                                    : "✗ " + err;
                            CpolarService.append(a, "[自检] " + r.replace('\n', ' '));
                            new GlassDialog.Builder(a).setTitle("配置自检")
                                    .setMessage(r).setPositiveButton("知道了", null).show();
                        } else if (w == 2) {
                            Intent send = new Intent(Intent.ACTION_SEND);
                            send.setType("text/plain");
                            send.putExtra(Intent.EXTRA_TEXT, redact(a, text));
                            a.startActivity(Intent.createChooser(send, "导出配置"));
                        } else copy(a, redact(a, text));
                    }
                })
                .setNegativeButton("关闭", null).show();
    }

    /** 导出/复制时把当前 authtoken 打码，避免明文外泄。 */
    private static String redact(Context c, String s) {
        String t = Session.token(c);
        if (t.length() >= 8) s = s.replace(t, t.substring(0, 4) + "…[已脱敏]");
        return s;
    }

    // ------------------------------------------------------------ ⑨ 通知栏设置

    private static void notifyFields(final Activity a) {
        final long mask = NotifyFields.read(sp(a));
        final boolean[] ck = new boolean[NotifyFields.count()];
        for (int i = 0; i < ck.length; i++) ck[i] = NotifyFields.has(mask, i);
        new GlassDialog.Builder(a).setTitle("🔔 通知栏显示字段")
                .setSubtitle("共 " + NotifyFields.count() + " 项 · 部分 ROM 展开区有行数上限")
                .setMultiChoiceItems(NotifyFields.LABELS, ck,
                        new DialogInterface.OnMultiChoiceClickListener() {
                            @Override public void onClick(DialogInterface d, int w, boolean on) {
                                ck[w] = on;
                            }
                        })
                .setPositiveButton("保存并刷新", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp(a).edit().putLong("notifyFields", NotifyFields.from(ck)).commit();
                        refreshNotify(a);
                        toast(a, "已保存，通知栏立刻刷新");
                    }
                })
                .setNeutralButton("紧凑 / 全量", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { notifyMore(a); }
                })
                .setNegativeButton("取消", null).show();
    }

    private static void notifyMore(final Activity a) {
        final SharedPreferences p = sp(a);
        String[] groups = {"显示密度（紧凑 / 标准 / 全量）", "动作组合（5 组）",
                           "折叠行显示内容", "事件通知渠道", "每 3 秒刷新速度", "恢复默认"};
        new GlassDialog.Builder(a).setTitle("🔔 通知栏更多设置")
                .setItems(groups, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) single(a, "显示密度",
                                new String[]{"紧凑 5 行（OriginOS 推荐）", "标准", "全量"},
                                p.getInt("notifyDensity", 1), "notifyDensity");
                        else if (w == 1) single(a, "动作组合",
                                new String[]{"启停 / 重启 / 复制", "启停 / 打开地址 / 日志",
                                        "启停 / 重启 / 隧道列表", "复制 / 打开 / 日志", "启停 / 复制"},
                                p.getInt("notifyActions", 0), "notifyActions");
                        else if (w == 2) singleFold(a);
                        else if (w == 3) toggle(a, "事件通知渠道（掉线 / 重连 / 网络恢复）", "notifyEvents", true);
                        else if (w == 4) toggle(a, "每 3 秒刷新实时速度", "notifySpeed", true);
                        else {
                            p.edit().putLong("notifyFields", NotifyFields.all())
                                    .putInt("notifyDensity", 1).putInt("notifyActions", 0)
                                    .putString("foldLine", "speed")
                                    .putBoolean("notifyEvents", true)
                                    .putBoolean("notifySpeed", true).commit();
                            refreshNotify(a);
                            toast(a, "已恢复默认");
                        }
                    }
                })
                .setNegativeButton("关闭", null).show();
    }

    private static void single(final Activity a, String title, final String[] items,
                               int cur, final String key) {
        new GlassDialog.Builder(a).setTitle(title)
                .setSingleChoiceItems(items, cur, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp(a).edit().putInt(key, w).commit();
                        refreshNotify(a);
                        toast(a, "已设为：" + items[w]);
                        d.dismiss();
                    }
                })
                .setNegativeButton("取消", null).show();
    }

    private static void singleFold(final Activity a) {
        final String[] vals = {"speed", "addr", "tunnel", "node"};
        final String[] labels = {"实时速度（默认）", "首个公网地址", "隧道条数 + 内核", "节点"};
        String cur = sp(a).getString("foldLine", "speed");
        int idx = 0;
        for (int i = 0; i < vals.length; i++) if (vals[i].equals(cur)) idx = i;
        new GlassDialog.Builder(a).setTitle("折叠行显示内容")
                .setSingleChoiceItems(labels, idx, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp(a).edit().putString("foldLine", vals[w]).commit();
                        refreshNotify(a);
                        toast(a, "折叠行已设为：" + labels[w]);
                        d.dismiss();
                    }
                })
                .setNegativeButton("取消", null).show();
    }

    private static void toggle(final Activity a, String label, final String key, boolean def) {
        final boolean cur = sp(a).getBoolean(key, def);
        new GlassDialog.Builder(a).setTitle(label)
                .setMessage("当前：" + (cur ? "开启" : "关闭"))
                .setPositiveButton(cur ? "关闭" : "开启", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp(a).edit().putBoolean(key, !cur).commit();
                        refreshNotify(a);
                        toast(a, "已" + (cur ? "关闭" : "开启"));
                    }
                })
                .setNegativeButton("取消", null).show();
    }

    // ------------------------------------------------------------ ⑩ 守护上限

    private static void guardLimit(final Activity a) {
        final SharedPreferences p = sp(a);
        final int[] vals = {0, 3, 5, 10};
        final String[] labels = {"关闭守护（不自动重连）", "3 次", "5 次（默认）", "10 次"};
        int cur = p.getInt("maxRestart", 5);
        int idx = 2;
        for (int i = 0; i < vals.length; i++) if (vals[i] == cur) idx = i;
        new GlassDialog.Builder(a).setTitle("🛡 守护自动重连上限")
                .setSubtitle("当前：" + CpolarService.guardLabel(a))
                .setTip("参数 / 认证 / 配置类错误判定为不可重连，会立刻停下并给诊断，不会空转", 0)
                .setSingleChoiceItems(labels, idx, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        p.edit().putInt("maxRestart", vals[w])
                                .putBoolean("watchdog", vals[w] > 0).commit();
                        CpolarService.append(a, "[守护] 重连上限已设为 " + labels[w]);
                        toast(a, "已设为：" + labels[w]);
                        d.dismiss();
                    }
                })
                .setNegativeButton("取消", null).show();
    }

    // ------------------------------------------------------------ ⑪ 面板状态

    private static void panelStatus(final Activity a) {
        String json = CpolarApi.fetchLocal(a);
        List<String> names = CpolarApi.tunnelNames(a);
        StringBuilder b = new StringBuilder();
        b.append(CpolarApi.panelSummary(a)).append("\n\n");
        b.append("本机 4040 接口  ").append(json.length() > 0 ? "✓ 有响应" : "— 隧道未启动（正常）").append('\n');
        b.append("解析出地址      ").append(names.size()).append(" 条\n");
        for (String n : names) b.append("  · ").append(n).append('\n');
        b.append("\n口径说明：这里读的是 cpolar 客户端自带的 127.0.0.1:4040/api/tunnels 缓存，"
                + "由后台轮询每 6 秒刷新一次（v4.0.1 起主线程不再发网络请求，"
                + "避免 NetworkOnMainThreadException 导致闪退）；"
                + "不是服务端统计，官方面板的连接数 / 近七日流量以网页为准，App 不伪造。");
        new GlassDialog.Builder(a).setTitle("📊 面板状态（本机口径）")
                .setMessage(b.toString()).setScrollable(true).setAutoShrink(true)
                .setNeutralButton("打开官方面板", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        open(a, CpolarSign.PANEL_URL);
                    }
                })
                .setPositiveButton("知道了", null).show();
    }

    // ------------------------------------------------------------ ⑫ 运行诊断

    private static String diag(Context c) {
        StringBuilder b = new StringBuilder("Cpolar 启动器 运行诊断（已脱敏）\n");
        b.append("版本      v4.0.1 (统一壳 · versionCode 2)\n");
        b.append("包名      ").append(c.getPackageName()).append('\n');
        b.append("设备      ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
         .append(" · Android ").append(Build.VERSION.RELEASE).append('\n');
        b.append("ABI       ").append(Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "未知").append('\n');
        b.append("内核      ").append(CpolarService.binaryInfo(c)).append('\n');
        b.append("内核类型  ").append(CpolarKernel.typeLabel()).append('\n');
        b.append("配置      ").append(configState(c)).append('\n');
        b.append("令牌      ").append(Session.loggedIn(c) ? "已保存（不输出内容）" : "未保存").append('\n');
        b.append("守护      ").append(CpolarService.guardLabel(c)).append('\n');
        b.append("运行状态  ").append(CpolarService.stateLabel()).append('\n');
        b.append("面板      ").append(CpolarApi.panelSummary(c)).append('\n');
        b.append("权限      ").append(Perm.summarySafe(c)).append('\n');
        b.append("ROM       ").append(RomInfo.detect(c).name).append('\n');
        b.append("适配度    ").append(ArchInfo.score(c).value).append(" / 100\n");
        b.append("QQ        ").append(qqSummary(c)).append('\n');
        b.append("主题      ").append(Theme.of(sp(c).getInt("themeId", 0)).name).append('\n');
        b.append("\n不含：令牌明文、authtoken、公网域名、日志正文、账号、设备标识。");
        return b.toString();
    }

    /** 兜底：QqHelper 没有 summary() 时给一句本机检测结论。 */
    private static String qqSummary(Context c) {
        try {
            c.getPackageManager().getPackageInfo("com.tencent.mobileqq", 0);
            return "已安装 QQ · 走官方 bizAgent 直达（不自动复制）";
        } catch (Exception e) {
            return "未检测到 QQ · 点联系作者会用浏览器兜底";
        }
    }
}
