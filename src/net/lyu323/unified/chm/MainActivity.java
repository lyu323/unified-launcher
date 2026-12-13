package net.lyu323.unified.chm;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** OAuth \u56de\u8c03\u8f6c\u53d1\uff1aManifest \u91cc chmlerp scheme \u4ecd\u6307\u5411\u672c\u7c7b\uff0c
 *  \u76f4\u63a5\u8f6c\u7ed9\u6781\u7b80\u4e3b\u754c\u9762\u5904\u7406\uff0c\u4e0d\u518d\u8fdb\u65e7\u63a7\u5236\u53f0\u7a7a\u58f3\u3002 */
public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        forward(getIntent());
        finish();
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        forward(i);
        finish();
    }
    private void forward(Intent src) {
        try {
            Intent i = new Intent(this, net.lyu323.unified.UnifiedActivity.class);
            if (src != null && src.getData() != null) i.setData(src.getData());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
        } catch (Throwable ignored) {}
    }
}
