package net.lyu323.unified.qq;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import com.tencent.tauth.IUiListener;
import com.tencent.tauth.Tencent;
import com.tencent.tauth.UiError;

import org.json.JSONObject;

/**
 * v6.5.7：QQ 互联登录改走官方 Android SDK（open_sdk_3.5.20_lite.jar）。
 *
 * 之前用 App 内 WebView 打开 H5 授权页，但 QQ 互联官方明确「APP 内嵌的 H5 场景
 * 使用 QQ 登录，互联本身不支持」：一键登录会拉起手Q，授权结果回到外部浏览器，
 * App 再也接不到 token。SDK 通过 tencent&lt;APPID&gt; scheme + AuthActivity +
 * onActivityResult 把结果送回本 App，是移动应用唯一受支持的登录路径。
 */
public final class QQSdkLogin {
    private QQSdkLogin() {}

    private static Tencent tencent;
    private static QQLogin.Callback callback;

    private static final IUiListener LISTENER = new IUiListener() {
        @Override public void onComplete(Object o) {
            try {
                JSONObject j = o instanceof JSONObject ? (JSONObject) o
                        : new JSONObject(String.valueOf(o));
                if (j.optInt("ret", 0) != 0 && j.optInt("ret", 0) != 100030) {
                    fire(false, "QQ 授权返回 ret=" + j.optInt("ret", 0)
                            + " · " + j.optString("msg", ""));
                    return;
                }
                Context c = appCtx;
                if (c == null) { fire(false, "App 上下文已释放，请重新授权"); return; }
                QQLogin.saveFromSdk(c, j, new QQLogin.Callback() {
                    @Override public void onDone(boolean ok, String msg) { fire(ok, msg); }
                });
            } catch (Throwable t) {
                fire(false, "QQ 授权结果解析失败：" + t.getMessage());
            }
        }
        @Override public void onError(UiError e) {
            int code = e == null ? -1 : e.errorCode;
            String msg = e == null ? "" : e.errorMessage;
            if (code == -6 || (msg != null && msg.contains("用户未授权")))
                fire(false, "QQ 授权被拒（-6）：手Q OpenSDK 需要设备信息授权声明，"
                        + "请更新到最新版或在「SDK 信息」里核对 APP ID / 包名 / 签名登记");
            else fire(false, "QQ 授权失败：" + msg + "（" + code + "）");
        }
        @Override public void onCancel() { fire(false, "已取消 QQ 授权"); }
        @Override public void onWarning(int code) { /* SDK 内部可恢复告警，不打扰用户 */ }
    };

    private static Context appCtx;
    private static void fire(boolean ok, String msg) {
        QQLogin.Callback c = callback;
        callback = null;
        if (c != null) try { c.onDone(ok, msg); } catch (Throwable ignored) {}
    }

    /** 在调用方 Activity 里发起登录；SDK 会拉起手Q 或走自带的授权页。 */
    public static boolean start(Activity a, QQLogin.Callback cb) {
        callback = cb;
        appCtx = a.getApplicationContext();
        try {
            // v6.5.8：手Q OpenSDK 3.5.7+ 要求接入方声明已取得设备信息授权，
            // 否则登录直接返回 -6「用户未授权，暂时无法使用QQ登录及分享等功能」。
            // 官方口径：用户同意协议后调用 setIsPermissionGranted(true, Build.MODEL)，
            // 且 Android 侧必须传机型。本 App 已在弹窗取得用户同意后才走到这里。
            Tencent.setIsPermissionGranted(true, android.os.Build.MODEL);
            tencent = Tencent.createInstance(QQLogin.APP_ID, appCtx);
            if (tencent == null) { fire(false, "QQ SDK 初始化失败"); return false; }
            // SDK 里还有 android.support.v4.app.Fragment 重载，本工程不含 support-v4；
            // 用反射精确取 Activity 重载，避免 javac 解析到缺失类型。
            java.lang.reflect.Method m = Tencent.class.getMethod("login",
                    Activity.class, String.class, IUiListener.class);
            m.invoke(tencent, a, QQLogin.SCOPE, LISTENER);
            return true;
        } catch (Throwable t) {
            fire(false, "QQ SDK 初始化失败：" + t.getMessage());
            return false;
        }
    }

    /** 必须在调用方 Activity 的 onActivityResult 里转发。 */
    public static boolean onActivityResult(int req, int res, Intent data) {
        try { return Tencent.onActivityResultData(req, res, data, LISTENER); }
        catch (Throwable ignored) { return false; }
    }

    public static void logout(Context c) {
        try { if (tencent != null) tencent.logout(c); } catch (Throwable ignored) {}
        QQLogin.logout(c);
    }
}
