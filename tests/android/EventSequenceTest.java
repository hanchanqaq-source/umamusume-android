package io.github.umafarm.local;

import io.github.umafarm.local.EventPolicy.Decision;
import io.github.umafarm.local.EventPolicy.Entry;
import io.github.umafarm.local.EventPolicy.Frame;

/** Plain JVM replay of synthetic text from docs/research/contract_cases.json. */
public final class EventSequenceTest {
    private static final String TITLE = "霧港的紙燈";
    private static final String[] ROWS = {"拾取光砂", "繪製星圖", "收起紙燈"};
    private static final int[] Y = {10, 20, 30};
    private static final Entry[] CATALOG = {new Entry(TITLE, ROWS, "拾取光砂", "光砂加一")};
    private static int checks;

    private static Frame frame() {
        return new Frame(true, TITLE, ROWS, Y);
    }

    private static Decision read(EventSequence stream, long number, long time) {
        return stream.observe(7, number, time, time, 720, 1280, true, frame());
    }

    private static void expect(String name, Decision result, int row) {
        boolean match = row != 0;
        if (result == null || result.matched != match || result.row != row ||
                !(match ? "拾取光砂" : "").equals(result.text) ||
                !(match ? "光砂加一" : "").equals(result.effect) ||
                result.reason == null || result.reason.isEmpty() != match) {
            throw new AssertionError(name + " → " + (result == null ? "null" :
                    result.row + " " + result.text + " " + result.effect + " " + result.reason));
        }
        checks++;
    }

    private static EventSequence started() {
        EventSequence stream = new EventSequence(7, 100, CATALOG);
        expect("首帧只记录", read(stream, 10, 100), 0);
        return stream;
    }

    private static void sequenceChecks() {
        EventSequence stream = started();
        expect("隔帧", read(stream, 12, 110), 0);
        expect("从新帧恢复", read(stream, 13, 120), 1);
        expect("序号重复", read(stream, 13, 130), 0);
        expect("重复帧不能作首帧", read(stream, 14, 140), 0);
        expect("序号倒退", read(stream, 13, 150), 0);
        expect("倒退后旧序号重放", read(stream, 14, 160), 0);
        expect("回到新序号", read(stream, 15, 170), 0);
        expect("重新连续", read(stream, 16, 180), 1);

        Frame same = frame();
        stream = new EventSequence(7, 100, CATALOG);
        expect("首帧", stream.observe(7, 0, 0, 0, 720, 1280, true, same), 0);
        expect("同一观测换序号", stream.observe(7, 1, 1, 1, 720, 1280, true, same), 0);
        expect("同一观测不能留下", read(stream, 2, 2), 0);
        expect("两张独立观测", read(stream, 3, 3), 1);

        stream = started();
        expect("旧会话", stream.observe(6, 11, 110, 110, 720, 1280, true, frame()), 0);
        expect("旧会话连续回调", stream.observe(6, 12, 120, 120, 720, 1280, true, frame()), 0);
        expect("不能沿用会话切换前的画面", read(stream, 11, 130), 0);
        expect("当前会话重新连续", read(stream, 12, 140), 1);
    }

    private static void timingChecks() {
        EventSequence stream = new EventSequence(7, 100, CATALOG);
        expect("首帧和时间可从零开始", read(stream, 0, 0), 0);
        expect("刚好在有效期内", read(stream, 1, 100), 1);
        expect("采集时间重复", read(stream, 2, 100), 0);
        expect("采集时间倒退", stream.observe(7, 3, 99, 110, 720, 1280, true, frame()), 0);
        expect("回退观测不能留下", read(stream, 4, 120), 0);
        expect("时间恢复", read(stream, 5, 130), 1);
        expect("未来帧", stream.observe(7, 6, 150, 140, 720, 1280, true, frame()), 0);
        stream = started();
        expect("决策时首帧过期", stream.observe(7, 11, 190, 201, 720, 1280, true, frame()), 0);
        expect("第二帧仍有效", read(stream, 12, 210), 1);
        expect("当前帧也过期", stream.observe(7, 13, 220, 321, 720, 1280, true, frame()), 0);
        expect("不能把决策时间调回过去", read(stream, 14, 230), 0);
        expect("新鲜首帧", read(stream, 15, 330), 0);
        expect("重新连续", read(stream, 16, 340), 1);
        expect("核验时间倒退", read(stream, 17, 339), 0);
        expect("时间修正也不能重用同一序号", read(stream, 17, 350), 0);
        expect("下一个独立帧重新开始", read(stream, 18, 360), 0);
        expect("新的一对", read(stream, 19, 370), 1);
        stream = new EventSequence(7, 100, CATALOG);
        expect("最大值前一帧", read(stream, Long.MAX_VALUE - 1, Long.MAX_VALUE - 1), 0);
        expect("最大值", read(stream, Long.MAX_VALUE, Long.MAX_VALUE), 1);
        expect("不能回绕", read(stream, Long.MIN_VALUE, Long.MAX_VALUE), 0);
    }

    private static void observationChecks() {
        EventSequence stream = started();
        expect("核验时已切出", stream.observe(7, 11, 110, 110, 720, 1280, false, frame()), 0);
        expect("刚切回", read(stream, 12, 120), 0);
        expect("两帧都在前台", read(stream, 13, 130), 1);
        Frame[] invalid = {null, new Frame(false, TITLE, ROWS, Y), new Frame(true, "", ROWS, Y),
                new Frame(true, TITLE, ROWS, new int[]{10, 20, 1280})};
        for (Frame bad : invalid) {
            stream = started();
            expect("观测无效", stream.observe(7, 11, 110, 110, 720, 1280, true, bad), 0);
            expect("重新读首帧", read(stream, 12, 120), 0);
            expect("恢复正常", read(stream, 13, 130), 1);
        }
        stream = started();
        expect("尺寸变化", stream.observe(7, 11, 110, 110, 1080, 1920, true, frame()), 0);
        expect("新尺寸连续", stream.observe(7, 12, 120, 120, 1080, 1920, true, frame()), 1);
        expect("尺寸无效", stream.observe(7, 13, 130, 130, 0, 0, true, frame()), 0);
        expect("连续无效尺寸", stream.observe(7, 14, 140, 140, 0, 0, true, frame()), 0);
        for (int[] size : new int[][]{{540, 960}, {720, 1281}, {90000, 160000}}) {
            stream = new EventSequence(7, 100, CATALOG);
            for (int i = 0; i < 2; i++)
                expect("不支持的尺寸", stream.observe(7, i, i, i, size[0], size[1], true, frame()), 0);
        }
        Frame reversed = new Frame(true, TITLE, new String[]{ROWS[2], ROWS[1], ROWS[0]}, Y);
        stream = started();
        expect("换序", stream.observe(7, 11, 110, 110, 720, 1280, true, reversed), 0);
        expect("两帧同序才改建议", stream.observe(7, 12, 120, 120, 720, 1280, true,
                new Frame(true, TITLE, reversed.rows(), Y)), 3);
    }

    private static void configurationChecks() {
        for (int[] config : new int[][]{{0, 100}, {7, 0}, {7, -1}}) {
            try {
                new EventSequence(config[0], config[1], CATALOG);
                throw new AssertionError("接受无效会话或有效期");
            } catch (IllegalArgumentException expected) {
                checks++;
            }
        }
        Entry[] local = CATALOG.clone();
        EventSequence stream = new EventSequence(7, 100, local);
        expect("规则快照首帧", read(stream, 0, 0), 0);
        local[0] = null;
        expect("规则快照不受外部修改影响", read(stream, 1, 1), 1);
        stream = new EventSequence(7, 100, null);
        expect("空目录首帧", read(stream, 0, 0), 0);
        expect("空目录不推荐", read(stream, 1, 1), 0);
    }

    public static void main(String[] args) {
        configurationChecks();
        sequenceChecks();
        timingChecks();
        observationChecks();
        System.out.println("EventSequence OK: " + checks + " checks");
    }
}
