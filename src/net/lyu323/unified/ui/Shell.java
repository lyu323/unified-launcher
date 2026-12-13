package net.lyu323.unified.ui;

import android.app.Activity;
import android.content.Context;
import android.widget.FrameLayout;

import net.lyu323.unified.R;

/**
 * 外壳资源层：静态骨架、尺寸、颜色由 res/ 提供，Java 只负责按运行时主题
 * 构建会变化的内容（页面、Dock、玻璃材质、工具条）。
 */
public final class Shell {
    private Shell() {}

    /** 加载 XML 骨架并返回内容容器，供 Java 继续挂载动态视图。 */
    public static FrameLayout attach(Activity a) {
        a.setContentView(R.layout.activity_shell);
        return (FrameLayout) a.findViewById(R.id.shell_root);
    }

    public static int dim(Context c, int id) {
        return c.getResources().getDimensionPixelSize(id);
    }

    public static int color(Context c, int id) {
        return c.getResources().getColor(id);
    }
}
