package io.github.umafarm.local;

import java.util.EnumMap;

import io.github.umafarm.local.EventPolicy.Frame;
import io.github.umafarm.local.ScreenClassifier.Page;
import io.github.umafarm.local.ScreenClassifier.Region;
import static io.github.umafarm.local.ScreenClassifier.Page.*;
import static io.github.umafarm.local.ScreenClassifier.Region.*;

/** Synthetic, normalized OCR strings by crop. No Android runtime or game data. */
public final class ScreenClassifierTest {
    private static int checks;
    private static final Frame EVENT_PANEL = new Frame(true, "霧港的紙燈",
            new String[]{"繪製星圖", "拾取光砂"}, new int[]{530, 710});

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checks++;
    }

    private static EnumMap<Region,String> sample(Page page) {
        EnumMap<Region,String> lines = new EnumMap<>(Region.class);
        switch (page) {
            case HOME:
                lines.put(CARD, "培育");
                lines.put(STORY, "故事");
                lines.put(GACHA, "轉蛋");
                break;
            case CAREER:
                lines.put(TURN, "回合");
                lines.put(ENERGY, "體力");
                lines.put(REST, "休息");
                lines.put(TRAIN, "訓練");
                lines.put(SKILL, "技能");
                break;
            case EVENT:
                lines.put(BANNER, "支援卡片事件");
                break;
            case RACE:
                lines.put(RACE_DAY, "今天是目標競賽的日子呢。");
                lines.put(ENTER, "上場");
                lines.put(RACE_SKILL, "技能");
                break;
            case RESULT:
                lines.put(COMPLETED, "培育完成!");
                lines.put(FACTORS, "本次獲得的因子");
                lines.put(NEXT, "下一步");
                break;
        }
        return lines;
    }

    private static String expect(Page page, EnumMap<Region,String> lines, Frame event) throws Exception {
        ScreenClassifier result = ScreenClassifier.classify(r -> lines.getOrDefault(r, ""), event);
        check(result.page == page && result.signature.isEmpty() == (page == UNKNOWN),
                "expected " + page + " got " + result.page + " at " + lines.keySet());
        return result.signature;
    }

    private static void coverage() throws Exception {
        for (Region r : Region.values()) {
            check(0 <= r.left && r.left < r.right && r.right <= 720 &&
                    0 <= r.top && r.top < r.bottom && r.bottom <= 1280, "invalid crop " + r);
        }
        // The optional user crop is tested separately in OrdinaryTest.
        Page[] fixed = {HOME, CAREER, EVENT, RACE, RESULT, UNKNOWN};
        for (Page page : fixed) {
            EnumMap<Region,String> lines = sample(page);
            Frame frame = page == EVENT ? EVENT_PANEL : null;
            String marks = expect(page, lines, frame);
            check(marks.equals(expect(page, lines, frame)), "unstable signature");
            for (Region r : lines.keySet()) {
                String full = lines.put(r, "");
                expect(UNKNOWN, lines, frame);
                lines.put(r, full.substring(0, full.length() - 1));
                if (r != COMPLETED) expect(UNKNOWN, lines, frame);
                lines.put(r, "非" + full);
                expect(UNKNOWN, lines, frame);
                lines.put(r, full);
            }
            if (page == UNKNOWN) continue;
            for (Page other : fixed) {
                if (other == page || other == UNKNOWN) continue;
                EnumMap<Region,String> extra = sample(other);
                for (Region r : extra.keySet()) {
                    lines.put(r, extra.get(r));
                    expect(UNKNOWN, lines, frame);
                    lines.remove(r);
                }
                EnumMap<Region,String> mixed = new EnumMap<>(lines);
                mixed.putAll(extra);
                expect(UNKNOWN, mixed, other == EVENT ? EVENT_PANEL : frame);
            }
        }
    }

    private static void twOverlay() throws Exception {
        EnumMap<Region,String> lines = sample(EVENT);
        ScreenClassifier.Source source = r -> lines.getOrDefault(r, "");
        lines.put(ENERGY, "體力");
        for (String kind : new String[]{"支援卡片事件","培育赛馬娘事件","主要劇情事件"}) {
            lines.put(BANNER, kind);
            check(ScreenClassifier.twEvent(source, EVENT_PANEL, "").page == EVENT, "TW banner");
            expect(UNKNOWN, lines, EVENT_PANEL);
        }
        check(ScreenClassifier.twEvent(source, null, "").page == UNKNOWN, "missing event");
        check(ScreenClassifier.twEvent(source, EVENT_PANEL, "普通培育编组").page == UNKNOWN, "hint");
        lines.put(BANNER, "培育馬娘事件");
        check(ScreenClassifier.twEvent(source, EVENT_PANEL, "").page == UNKNOWN, "partial banner");
        lines.put(BANNER, "培育賽馬娘事件");
        lines.remove(ENERGY);
        check(ScreenClassifier.twEvent(source, EVENT_PANEL, "").page == UNKNOWN, "missing energy");
        lines.put(ENERGY, "体力");
        lines.put(SKILL, "技能");
        check(ScreenClassifier.twEvent(source, EVENT_PANEL, "").page == UNKNOWN, "panel conflict");
        lines.remove(SKILL);
        lines.put(FINISH, "培育結束");
        check(ScreenClassifier.twEvent(source, EVENT_PANEL, "").page == UNKNOWN, "end prompt");
    }

    private static void changedHomeMarks(String first, String second) {
        ScreenReview review = new ScreenReview(1, null);
        check(review.accept(10, 11, 10, true, HOME, first, 720, 1280, 0, null) == null,
                "home published after one frame");
        String reply = review.accept(20, 21, 20, true, HOME, second, 720, 1280, 0, null);
        check(reply != null && reply.contains("暂停") && review.verifiedPage() == UNKNOWN,
                "changed home markers accepted");
    }

    private static void homeAlternatives() throws Exception {
        EnumMap<Region,String> lines = sample(HOME);
        String gacha = expect(HOME, lines, null);
        lines.remove(GACHA);
        for (String partial : new String[]{"編組強", "編組", "強化", "非編組強化"}) {
            lines.put(FORMATION, partial);
            expect(UNKNOWN, lines, null);
        }
        lines.put(FORMATION, "編組強化");
        String formation = expect(HOME, lines, null);
        changedHomeMarks(gacha, formation);
        lines.put(FORMATION, "编組强化");
        changedHomeMarks(formation, expect(HOME, lines, null));
        lines.put(FORMATION, "编组强化");
        String simplified = expect(HOME, lines, null);
        lines.put(GACHA, "轉蛋");
        String both = expect(HOME, lines, null);
        changedHomeMarks(gacha, both);
        changedHomeMarks(both, simplified);
        lines.remove(CARD);
        expect(UNKNOWN, lines, null); // Even all three footer labels cannot prove home.
        lines.put(CARD, "培育");
        lines.remove(STORY);
        expect(UNKNOWN, lines, null);

        lines.clear();
        lines.put(FORMATION, "編組強化");
        expect(UNKNOWN, lines, null);
        lines.put(STORY, "故事");
        lines.put(CARD, "培育");
        expect(UNKNOWN, lines, EVENT_PANEL);
        check(ScreenClassifier.classify(r -> lines.getOrDefault(r, ""), null,
                "普通培育編組").page == UNKNOWN, "home and team both visible");
        lines.put(PENDING, "培育進行中");
        expect(UNKNOWN, lines, null);
        EnumMap<Region,String> career = sample(CAREER);
        career.put(FORMATION, "編組強化");
        expect(UNKNOWN, career, null);
    }

    public static void main(String[] args) throws Exception {
        coverage();
        homeAlternatives();
        EnumMap<Region,String> lines = sample(HOME);
        String original = expect(HOME, lines, null);
        lines.put(GACHA, "转蛋");
        check(!original.equals(expect(HOME, lines, null)), "changed labels reused");
        lines.put(PENDING, "培育進行中");
        expect(UNKNOWN, lines, null);
        lines.put(PENDING, "培育結束前");
        expect(UNKNOWN, lines, null);
        lines = sample(CAREER);
        lines.put(TRAIN, "訓练");
        lines.put(ENERGY, "体力");
        expect(CAREER, lines, null);
        lines.put(TRAIN, "休息");
        lines.put(REST, "訓練");
        expect(UNKNOWN, lines, null);
        lines = sample(RACE);
        lines.put(RACE_DAY, "今天是目標競赛的日子呢。");
        lines.put(ENTER, "上场");
        expect(RACE, lines, null);
        lines.put(RACE_SKILL, "");
        lines.put(SKILL, "技能");
        expect(UNKNOWN, lines, null);

        lines = sample(RESULT);
        lines.put(COMPLETED, "培育完成");
        lines.put(FACTORS, "本次获得的因子(共4个)");
        expect(RESULT, lines, null);
        lines.put(FACTORS, "本次獲得的因子(共0個)");
        expect(UNKNOWN, lines, null);
        lines = sample(RESULT);
        lines.put(FINISH, "培育結束");
        expect(UNKNOWN, lines, null);
        lines.put(FINISH, "確定要結束培育嗎?");
        expect(UNKNOWN, lines, null);
        lines = sample(RESULT);
        lines.put(COMPLETED, "培育結束");
        expect(UNKNOWN, lines, null);

        lines = sample(EVENT);
        expect(UNKNOWN, lines, null);
        expect(UNKNOWN, sample(UNKNOWN), EVENT_PANEL);
        expect(UNKNOWN, sample(HOME), EVENT_PANEL);
        expect(UNKNOWN, lines, new Frame(false, "标题", EVENT_PANEL.rows(), new int[]{530, 710}));
        expect(UNKNOWN, lines, new Frame(true, "标题", EVENT_PANEL.rows(), new int[]{530, 530}));
        expect(UNKNOWN, lines, new Frame(true, "标题", new String[]{"取消", "育成結束"}, new int[]{530, 710}));
        lines.put(BANNER, "赛馬娘事件");
        String marks = expect(EVENT, lines, EVENT_PANEL);
        check(!marks.contains(EVENT_PANEL.title()) && !marks.contains(EVENT_PANEL.rows()[0]),
                "dynamic text in signature");
        lines.put(BANNER, "劇本事件");
        check(!marks.equals(expect(EVENT, lines, EVENT_PANEL)), "changed event type");
        lines.put(BANNER, "其他事件");
        expect(UNKNOWN, lines, EVENT_PANEL);
        twOverlay();
        System.out.println("ScreenClassifier OK: " + checks + " checks");
    }
}
