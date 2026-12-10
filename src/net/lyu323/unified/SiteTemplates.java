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

    private static String shell(String title, String body, String script) { return ""; }

    public static String content(int i) { return ""; }

    public static File backupFile(Context c) { return new java.io.File(""); }

    /** 写入模板；成功返回 true，同时把旧 index.html 备份成 index.html.bak。 */
    public static boolean apply(Context c, int idx) { return false; }

    public static boolean restore(Context c) { return false; }

    public static boolean hasBackup(Context c) { return false; }

    private static byte[] readAll(File f) throws Exception { return new byte[0]; }
}
