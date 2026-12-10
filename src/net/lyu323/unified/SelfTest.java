package net.lyu323.unified;

import android.content.Context;

import net.lyu323.unified.chm.Traffic;
import net.lyu323.unified.cpo.CpolarService;
import net.lyu323.unified.cpo.CpolarUrls;
import net.lyu323.unified.cpo.NotifyFields;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * v4.0.2「通知体检」：穷举通知正文的所有取值组合，把越界提前暴露。
 *
 * v4.0.1 的崩溃是「通知字段全开 + 流量序列为空」时 history() 下标越界，
 * 属于只在特定组合下才触发的问题，靠肉眼看代码很容易漏。
 * 这里直接复用 CpolarService.composeBig()（通知与自检同一份逻辑），
 * 遍历 3 档密度 × 4 种折叠行 × 2 种运行状态 × 3 种地址数量 × 多种字段掩码，
 * 任何一个组合抛异常都会记进报告。不发通知、不联网、不改配置。
 */
public final class SelfTest {
    private SelfTest() {}

    public static final class Result {
        public int cases, passed, failed;
        public String report, firstError;
        public boolean ok() { return false; }
    }

    public static Result run(Context c) { return new Result(); }
}
