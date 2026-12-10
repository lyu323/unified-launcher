package net.lyu323.unified.cpo;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 免责声明 v1.0 —— 按事实写，不谎称「完全不联网」。
 *
 * 与 ChmlFrp 启动器不同，这里必须额外讲清一件重要的事：
 * APK 里打包的不是开源内核，而是 **cpolar 官方闭源客户端二进制**，
 * 它来自 GitHub 第三方仓库内附的官方 Linux ARM 发布包（2022 年版）。
 * 版权归 cpolar 官方，本启动器只是把它当作子进程启动并管理。
 */
public final class Disclaimer {
    private Disclaimer() {}

    public static final String VERSION = "1.2";
    /** 展示用；实际跳转统一交给 QqHelper（直达官方加好友页）。 */
    public static final String QQ_URL = QqHelper.QQ_URL;

    public static final String BINARY_FROM =
            "GitHub 仓库 cmilove92/cpolar 内附的官方 cpolar Linux ARM 客户端\n"
          + "（ELF 32-bit ARM · 静态 Go · 2022 年构建，版本较旧）\n"
          + "注：APK 的 arm64-v8a / armeabi-v7a / x86_64 三个 ABI 目录放的是同一份 32 位 ARM 文件，"
          + "只是保证系统按 ABI 解压时能找到，不代表各目录架构不同、也不代表都能执行。";

    public static final String SHORT =
        "本应用是第三方本地启动器，不是 cpolar 官方客户端，与官方无隶属关系。\n\n"
      + "· App 本身：只在你手机本地生成 cpolar.yml、启动/停止客户端进程、显示公网地址，"
      + "不提供、不托管、不自行中转任何服务器。\n"
      + "· 内含二进制：APK 里打包的是 cpolar 官方闭源 Linux ARM 客户端（见下方来源），"
      + "版权归官方；本 App 不含该客户端源码，也不修改它。\n"
      + "· 网络行为：客户端会连接 cpolar 官方服务（api.cpolar.com、cpolard.cpolar.com:4443、"
      + "官方面板与分配的 *.cpolar 域名），并在本机开 4040 / 9200 管理端口。"
      + "除此之外本 App 不向任何第三方地址发送数据，无广告/统计/推送 SDK。\n"
      + "· 更新检查：启动后自动检查一次（可在设置关闭），手动点「检查更新」可随时检查；"
      + "只访问 GitHub 公开 API 读取本项目 Release 版本信息，只读取、不上传任何数据；"
      + "有新版本才弹窗提醒，不强制更新、同一版本只提醒一次，不自动下载或安装。\n"
      + "· 本地下载：只有你点「本地下载」时，App 才从 GitHub Release 资产下载 APK 到本机私有目录，"
      + "下载完调起系统安装界面，是否安装由你确认；不自动下载、不静默安装、不绕过系统校验。\n"
      + "· 本机数据：authtoken、配置、日志、地址记录只存本机，卸载即清除；"
      + "不读 IMEI / MAC / 位置 / 通讯录 / 应用列表 / 剪贴板。\n"
      + "· 免费版：随机公网域名约 24 小时变化、带宽约 1M，付费固定域名需自行在官方面板配置。\n"
      + "· 风险自担：隧道等于把本机端口开放到公网，只映射必要服务并设强密码。";

    public static String full() { return ""; }

    public static String[] hosts() { return new String[0]; }

    public static boolean agreed(Context c) { return false; }
    public static void agree(Context c) {}
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("slim", 0); }
}
