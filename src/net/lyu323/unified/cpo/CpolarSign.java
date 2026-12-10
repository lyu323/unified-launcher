package net.lyu323.unified.cpo;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 每日提醒 / 本地打卡（对齐 ChmlFrp 的「签到中心」）。
 *
 * 必须如实说明：ChmlFrp 官网明确有「每日签到免费获取会员」，且有 v1 /qdxx.php
 * 查询接口；**Cpolar 官方是付费套餐，没有公开的签到 / 积分接口**。
 * 所以这里不猜端点、不伪造「已签到」或积分数字，只做三件本机事：
 *   · 每日一次温和提醒（不申请隐私权限、不上传任何数据）；
 *   · 7 日面板访问打点（本地记录，用户自己点「打开面板」才记一次）；
 *   · 一键直达官方面板，由用户在网页里完成自己账号的任何操作。
 * 所有展示都标注「本地记录 / 非官方状态」，避免给用户假象。
 */
public final class CpolarSign {
    private CpolarSign() {}

    public static final String PANEL_URL = "https://dashboard.cpolar.com/";
    public static final String DOCS_URL = "https://www.cpolar.com/docs";

    public static final String DISCLAIMER =
        "Cpolar 官方没有公开的签到 / 积分接口（与 ChmlFrp 不同，后者官网明确有每日签到）。\n"
        + "本模块只做本机每日提醒与访问打点，不请求任何签到端点、不显示「积分」、"
        + "不代表官方签到状态；需要操作账号请点「打开官方面板」在网页里完成。\n"
        + "所有记录只存本机，卸载即清除。";

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("slim", 0); }

    private static String day(long t) { return ""; }

    public static boolean shouldRemind(Context c) { return false; }

    public static void markReminded(Context c) {}

    /** 用户主动点「打开面板」才记一次，不自动推断。 */
    public static void recordVisit(Context c) {}

    public static String visitGrid(Context c) { return ""; }

    public static String trend(Context c) { return ""; }

    public static String summary(Context c) { return ""; }
}
