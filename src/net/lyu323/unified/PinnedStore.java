package net.lyu323.unified;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/**
 * v5.0.0 隧道置顶：最多 3 条，按「先置顶的排前面」维护，
 * 第 4 条进来时把最早置顶的那条降下来，并把被降下来的隧道完整返回用于详细提示。
 *
 * key 用 src|id|name，和 UnifiedActivity.markKey 同源，保证 CHM / MEF 不串。
 */
public final class PinnedStore {
    private PinnedStore() {}

    public static final int MAX = 3;

    public static final class Result {
        public ArrayList<String> list = new ArrayList<String>();
        public String added = "";       // 新置顶的 key
        public String removed = "";     // 因超上限被降下来的 key
        public String cancelled = "";   // 主动取消置顶的 key
        public int rank = 0;            // 新置顶后的位次（1~3）
        public boolean changed() { return added.length() > 0 || cancelled.length() > 0; }
    }

    public static String key(String src, String id, String name) {
        return nz(src) + "|" + nz(id) + "|" + nz(name);
    }
    private static String nz(String s) { return s == null ? "" : s.trim(); }

    /** 人类可读：#377044  XE0HWIM3 [CHM] */
    public static String label(String k) {
        if (k == null || k.length() == 0) return "未知隧道";
        String[] a = k.split("\\|", 3);
        String src = a.length > 0 ? a[0] : "";
        String id = a.length > 1 ? a[1] : "";
        String name = a.length > 2 ? a[2] : "";
        StringBuilder s = new StringBuilder();
        if (id.length() > 0) s.append('#').append(id).append("  ");
        s.append(name.length() > 0 ? name : "未命名");
        if (src.length() > 0) s.append(" [").append(src).append(']');
        return s.toString();
    }

    /** 兼容 JSON 数组与旧版逗号分隔，自动去重、去空、截到 MAX。 */
    public static ArrayList<String> parse(String raw) {
        ArrayList<String> out = new ArrayList<String>();
        if (raw == null || raw.trim().length() == 0) return out;
        try {
            JSONArray a = new JSONArray(raw.trim());
            for (int i = 0; i < a.length(); i++) {
                String k = a.optString(i, "");
                if (k.length() > 0 && !out.contains(k)) out.add(k);
                if (out.size() >= MAX) break;
            }
        } catch (Throwable t) {
            String[] a = raw.split(",");
            for (int i = 0; i < a.length; i++) {
                String k = a[i].trim();
                if (k.length() > 0 && !out.contains(k)) out.add(k);
                if (out.size() >= MAX) break;
            }
        }
        return out;
    }

    public static String encode(List<String> list) {
        JSONArray a = new JSONArray();
        if (list != null) for (int i = 0; i < list.size() && i < MAX; i++) a.put(list.get(i));
        return a.toString();
    }

    public static int rank(List<String> list, String k) {
        if (list == null) return 0;
        int i = list.indexOf(k);
        return i < 0 ? 0 : i + 1;
    }

    /**
     * 切换置顶。已置顶 → 取消；未置顶 → 追加到末尾（最新置顶排最后），
     * 超过 MAX 时移除最早（index 0）那条作为「被降下来」的隧道。
     */
    public static Result toggle(List<String> cur, String k) {
        Result r = new Result();
        r.list = new ArrayList<String>(cur == null ? new ArrayList<String>() : cur);
        if (k == null || k.length() == 0) return r;
        if (r.list.contains(k)) {
            r.list.remove(k);
            r.cancelled = k;
            return r;
        }
        r.added = k;
        r.list.add(k);
        while (r.list.size() > MAX) r.removed = r.list.remove(0);
        r.rank = rank(r.list, k);
        return r;
    }

    /** 清掉已经不在隧道列表里的置顶项，避免删隧道后残留占位。 */
    public static Result prune(List<String> cur, List<String> valid) {
        Result r = new Result();
        r.list = new ArrayList<String>();
        if (cur == null) return r;
        for (int i = 0; i < cur.size(); i++) {
            String k = cur.get(i);
            if (valid != null && valid.contains(k)) r.list.add(k);
        }
        return r;
    }

    /** 排序后的完整 key 列表：先置顶按 rank，其余保持原顺序。 */
    public static ArrayList<String> order(List<String> pinned, List<String> all) {
        ArrayList<String> out = new ArrayList<String>();
        if (pinned != null) for (int i = 0; i < pinned.size() && i < MAX; i++)
            if (all == null || all.contains(pinned.get(i))) out.add(pinned.get(i));
        if (all != null) for (int i = 0; i < all.size(); i++)
            if (!out.contains(all.get(i))) out.add(all.get(i));
        return out;
    }

    /** 详细提示正文：谁被降下来、谁新置顶、当前置顶名单。 */
    public static String notice(Result r) {
        if (r.cancelled.length() > 0)
            return "已取消置顶：" + label(r.cancelled)
                    + "\n\n当前置顶 " + r.list.size() + " / " + MAX + " 条"
                    + (r.list.isEmpty() ? "（暂无）" : "\n" + roster(r.list));
        if (r.added.length() == 0) return "置顶未变化";
        StringBuilder s = new StringBuilder();
        s.append("新置顶：").append(label(r.added)).append("\n位次：第 ").append(r.rank).append(" / ").append(MAX).append(" 条");
        if (r.removed.length() > 0)
            s.append("\n\n已达 ").append(MAX).append(" 条上限，最早置顶的\n")
             .append(label(r.removed)).append("\n已自动降回普通列表（隧道本身不受影响）");
        s.append("\n\n当前置顶 ").append(r.list.size()).append(" / ").append(MAX).append(" 条\n").append(roster(r.list));
        return s.toString();
    }

    private static String roster(List<String> list) {
        if (list == null || list.isEmpty()) return "（暂无）";
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) s.append('\n');
            s.append(i + 1).append(". ").append(label(list.get(i)));
        }
        return s.toString();
    }
}
