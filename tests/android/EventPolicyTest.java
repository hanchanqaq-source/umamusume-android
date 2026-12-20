package io.github.umafarm.local;

import io.github.umafarm.local.EventPolicy.Decision;
import io.github.umafarm.local.EventPolicy.Entry;
import io.github.umafarm.local.EventPolicy.Frame;

/** Standalone JVM tests using only synthetic text from docs/research/contract_cases.json. */
public final class EventPolicyTest {
    private static final String TITLE = "霧港的紙燈";
    private static final String TARGET = "拾取光砂";
    private static final String[] OPTIONS = {"繪製星圖", TARGET, "收起紙燈"};
    private static final String[] ROWS = {TARGET, "繪製星圖", "收起紙燈"};
    private static final int[] Y = {10, 20, 30};
    private static final Entry[] CATALOG = {
        new Entry(TITLE, OPTIONS, TARGET, "光砂加一"),
        new Entry("山谷的紙燈", OPTIONS, TARGET, "光砂加二"),
        new Entry("雙聲亭", new String[]{"搖鈴", "敲鼓"}, "搖鈴", "回音加一"),
        new Entry("雙聲亭", new String[]{"搖鈴", "敲鼓"}, "敲鼓", "回音加二"),
        new Entry("鏡岸", new String[]{"放舟", "放舟"}, "放舟", "水紋加一")
    };
    private static final Frame NORMAL = new Frame(true, TITLE, ROWS, Y);
    private static int passed;

    private static void check(String name, Entry[] catalog, Frame first, Frame second,
                              int row, String text, String effect) {
        Decision d = EventPolicy.evaluate(catalog, first, second);
        if (d.matched != (row > 0) || d.row != row || !text.equals(d.text) ||
                !effect.equals(d.effect) || d.reason == null || d.reason.isEmpty() != d.matched) {
            throw new AssertionError(name + " → " + d.matched + " " + d.row + " " +
                    d.text + " " + d.effect + " " + d.reason);
        }
        passed++;
    }

    private static void hold(String name, Entry[] catalog, Frame first, Frame second) {
        check(name, catalog, first, second, 0, "", "");
    }

    private static void hold(String name, Frame frame) {
        hold(name, CATALOG, frame, frame);
    }

    private static void contractCases() {
        Frame reversed = new Frame(true, TITLE, new String[]{"收起紙燈", "繪製星圖", TARGET}, Y);
        Frame swap = new Frame(true, TITLE, new String[]{TARGET, "收起紙燈", "繪製星圖"}, Y);
        Frame shifted = new Frame(true, TITLE, ROWS, new int[]{12, 20, 30});
        Frame other = new Frame(true, "山谷的紙燈", ROWS, Y);
        Frame background = new Frame(false, TITLE, ROWS, Y);
        // Only a verified Boolean.TRUE from the caller can count as foreground.
        Frame unverified = new Frame(Boolean.TRUE.equals(null), TITLE, ROWS, Y);
        check("稳定正序", CATALOG, NORMAL, new Frame(true, TITLE, ROWS, Y), 1, TARGET, "光砂加一");
        check("稳定反序随文字移动", CATALOG, reversed, new Frame(true, TITLE, reversed.rows(), Y),
                3, TARGET, "光砂加一");
        hold("跨帧反序", CATALOG, NORMAL, reversed);
        hold("仅其他行换位", CATALOG, NORMAL, swap);
        hold("目标行原地偏移", CATALOG, NORMAL, shifted);
        hold("两已知事件切换", CATALOG, NORMAL, other);
        hold("未知事件", new Frame(true, "無名岸", ROWS, Y));
        hold("选项漏字", new Frame(true, TITLE, new String[]{"拾取光", "繪製星圖", "收起紙燈"}, Y));
        hold("缺少非目标行", new Frame(true, TITLE, new String[]{TARGET, "繪製星圖"}, new int[]{10, 20}));
        hold("多出选项", new Frame(true, TITLE, new String[]{TARGET, "繪製星圖", "收起紙燈", "離港"},
                new int[]{10, 20, 30, 40}));
        hold("同名多匹配", new Frame(true, "雙聲亭", new String[]{"搖鈴", "敲鼓"}, new int[]{10, 20}));
        hold("目标文字重复", new Frame(true, "鏡岸", new String[]{"放舟", "放舟"}, new int[]{10, 20}));
        hold("切出前台", CATALOG, NORMAL, background);
        hold("刚切回前台", CATALOG, background, NORMAL);
        hold("前台无法核对", unverified);
        hold("仅一帧", CATALOG, null, NORMAL);
    }

    private static void contextCases() {
        Entry a = new Entry(TITLE, OPTIONS, TARGET, "光砂加一", "甲");
        Entry b = new Entry(TITLE, OPTIONS, "收起紙燈", "光砂加二", "乙");
        Entry[] scoped = {a, b};
        Frame first = new Frame(true, TITLE, ROWS, Y, "甲");
        Frame second = new Frame(true, TITLE, ROWS, Y, "乙");
        check("按上下文消歧", scoped, second, new Frame(true, TITLE, ROWS, Y, "乙"),
                3, "收起紙燈", "光砂加二");
        hold("缺少限定上下文", scoped, NORMAL, NORMAL);
        hold("上下文变化", scoped, first, second);
        hold("上下文不匹配", new Entry[]{a}, second, second);
        Entry[] overlap = {CATALOG[0], a};
        hold("上下文未确认时不可回退到通用规则", overlap, NORMAL, NORMAL);
        hold("通用与限定同时命中", overlap, first, first);
    }

    private static void edgeCases() {
        hold("同一次观测重复传入", CATALOG, NORMAL, NORMAL);
        hold("两帧上下黑边变化", CATALOG, NORMAL, new Frame(true, TITLE, ROWS, Y, "", 40));
        hold("负裁剪偏移", CATALOG, new Frame(true, TITLE, ROWS, Y, "", -1),
                new Frame(true, TITLE, ROWS, Y, "", -1));
        hold("仅非目标行偏移", CATALOG, NORMAL, new Frame(true, TITLE, ROWS, new int[]{10, 21, 30}));
        hold("缺位置", new Frame(true, TITLE, ROWS, new int[]{10, 20}));
        hold("位置为空", new Frame(true, TITLE, ROWS, null));
        hold("位置无效", new Frame(true, TITLE, ROWS, new int[]{-1, 20, 30}));
        hold("位置重叠", new Frame(true, TITLE, ROWS, new int[]{10, 10, 30}));
        hold("顺序不明", new Frame(true, TITLE, ROWS, new int[]{30, 20, 10}));
        hold("标题缺失", new Frame(true, null, ROWS, Y));
        hold("未读到行", new Frame(true, TITLE, null, null));
        hold("选项未读到", new Frame(true, TITLE, new String[]{TARGET, null, "收起紙燈"}, Y));
        hold("繁简不可猜测", new Frame(true, "雾港的纸灯", ROWS, Y));
        hold("无目录", null, NORMAL, NORMAL);
        hold("目标缺失", new Entry[]{new Entry(TITLE, OPTIONS, "離港", "")}, NORMAL, NORMAL);
        hold("配置和画面同时缺字", new Entry[]{new Entry(TITLE, new String[]{TARGET, "　"}, TARGET, "")},
                new Frame(true, TITLE, new String[]{TARGET, "　"}, new int[]{10, 20}),
                new Frame(true, TITLE, new String[]{TARGET, "　"}, new int[]{10, 20}));
        String[] repeated = {TARGET, "收起紙燈", "收起紙燈", "繪製星圖"};
        Entry[] catalog = {new Entry(TITLE, repeated, TARGET, "光砂加一")};
        Frame changed = new Frame(true, TITLE, new String[]{TARGET, "收起紙燈", "繪製星圖", "繪製星圖"},
                new int[]{10, 20, 30, 40});
        hold("文字相同但各项出现次数不同", catalog, changed, changed);

        String[] rows = ROWS.clone();
        int[] positions = Y.clone();
        Entry entry = new Entry(TITLE, rows, TARGET, "光砂加一");
        Frame before = new Frame(true, TITLE, rows, positions);
        rows[0] = "離港";
        positions[1] = 21;
        check("保留输入快照", new Entry[]{entry}, before, NORMAL, 1, TARGET, "光砂加一");
    }

    public static void main(String[] args) {
        contractCases();
        int contracts = passed;
        contextCases();
        edgeCases();
        System.out.println("EventPolicy OK: " + contracts + " contract cases, " +
                (passed - contracts) + " additional cases");
    }
}
