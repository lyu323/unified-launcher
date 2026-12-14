package net.lyu323.unified.qq;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

/** QQ 互联自定义 scheme 兜底回跳：只接住 token，不再开 H5 授权页。 */
public class QQLoginActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            QQLogin.handleCallback(getApplicationContext(), getIntent().getData(),
                    new QQLogin.Callback() {
                        @Override public void onDone(final boolean ok, final String msg) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    try { Toast.makeText(QQLoginActivity.this, msg, Toast.LENGTH_LONG).show(); }
                                    catch (Throwable ignored) {}
                                    finish();
                                }
                            });
                        }
                    });
        } catch (Throwable ignored) {}
    }
}
