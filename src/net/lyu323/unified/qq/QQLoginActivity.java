package net.lyu323.unified.qq;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

/** QQ 互联客户端流程回跳：透明 Activity，只负责接住 access_token 并立即关闭。 */
public class QQLoginActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            QQLogin.handleCallback(getApplicationContext(), getIntent().getData(),
                    new QQLogin.Callback() {
                        @Override public void onDone(final boolean ok, final String msg) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    try {
                                        Toast.makeText(QQLoginActivity.this, msg, Toast.LENGTH_LONG).show();
                                    } catch (Throwable ignored) {}
                                }
                            });
                        }
                    });
        } catch (Throwable ignored) {}
        finish();
    }
}
