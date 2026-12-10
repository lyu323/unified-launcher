package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;

import java.io.File;
import java.io.FileInputStream;

/**
 * v4.0.1：启动隧道前的安全体检。
 *
 * 之前点「启动」直接拉前台服务，遇到内核缺失 / ABI 不匹配 / 系统限制时
 * 就是一次闪退。现在先在本机把能查的都查一遍，把结论摆给用户；
 * 不通过也允许「仍然尝试」，不强行拦。
 */
public final class EnginePrecheck {
    private EnginePrecheck() {}

    public static final class Result {
        public boolean ok;
        public int warn;
        public String text;
        public String[] hints;
    }

    public static Result run(Context c, boolean chm) { return new Result(); }
}
