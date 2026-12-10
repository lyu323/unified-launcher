package net.lyu323.unified.cpo;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import java.io.File;
import java.util.List;

/** 启动预检：把 ChmlFrp 版那个「点一次全看明白」的能力搬过来，按 cpolar 事实改写。 */
public final class Precheck {
    private Precheck() {}

    public static final class Result {
        public boolean ok;
        public String text;
    }

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("slim", 0); }

    public static Result run(Context c) { return new Result(); }

    private static final String TEST_HOST = "dashboard.cpolar.com:443";
}
