package io.github.umafarm.local;

import java.util.EnumSet;
import java.util.regex.Pattern;

/** Pure Java, one observation only. ScreenReview verifies the independent second observation. */
final class ScreenClassifier {
    enum Page { HOME, CAREER, EVENT, RACE, RESULT, PREVIEW, TEAM, SKILLS, SAVED, SHORTAGE, LOST, UNKNOWN }

    // Reference crops in 720x1280, right/bottom exclusive. Coach supplies the career menu
    // and the home card. Home footer crops are calibrated at 720x1280.
    // Other positions are synthetic estimates.
    // Scope: lobby, main career menu, three event banners, goal race day, factor results.
    // The OCR dictionary lacks 練 and 賽. Permit complete variants, never truncated labels.
    enum Region {
        CARD(Page.HOME, 475,1066,606,1134, "培育"),
        STORY(Page.HOME, 161,1226,327,1268, "故事"),
        GACHA(Page.HOME, 623,1238,682,1269, "[轉转]蛋"),
        FORMATION(Page.HOME, 2,1242,125,1266, "[編编][組组][強强]化"),

        TURN(Page.CAREER, 49,155,105,181, "回合"),
        ENERGY(Page.CAREER, 166,146,224,176, "[體体]力"),
        REST(Page.CAREER, 72,991,169,1040, "休息"),
        TRAIN(Page.CAREER, 319,990,399,1036, "[訓训][練练]"),
        SKILL(Page.CAREER, 555,990,650,1042, "技能"),

        BANNER(Page.EVENT, 90,181,440,223, "(?:支援卡片|[賽赛][馬马]娘|[劇剧]本)事件"),

        RACE_DAY(Page.RACE, 110,193,650,244, "今天是目[標标][競竞][賽赛]的日子呢。"),
        ENTER(Page.RACE, 445,976,577,1030, "上[場场]"),
        RACE_SKILL(Page.RACE, 132,1025,238,1075, "技能"),

        COMPLETED(Page.RESULT, 236,86,484,148, "培育完成!?"),
        FACTORS(Page.RESULT, 114,244,606,302, "本次[獲获]得的因子(?:\\(共[1-9][0-9]?[個个]\\))?"),
        NEXT(Page.RESULT, 319,988,541,1052, "下一步"),

        // These regions can only veto. An end prompt or pending run is not a result.
        FINISH(Page.UNKNOWN, 220,1056,500,1124, "(?:培育|育成)[結结]束!?"),
        PENDING(Page.UNKNOWN, 410,945,690,1015,
                ".*(?:培育[進进]行中|培育中|[繼继][續续]培育|自主[訓训][練练]|自主培育).*");

        final Page page;
        final int left, top, right, bottom;
        private final Pattern label;

        Region(Page page, int left, int top, int right, int bottom, String regex) {
            this.page = page;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.label = Pattern.compile(regex);
        }
    }

    interface Source { String read(Region region) throws Exception; }

    private static final Pattern END = Pattern.compile("(?:培育|育成)[結结]束|[結结]束培育");
    static final ScreenClassifier UNKNOWN = new ScreenClassifier(Page.UNKNOWN, "");
    final Page page;
    final String signature;

    private ScreenClassifier(Page page, String signature) {
        this.page = page;
        this.signature = signature;
    }

    static ScreenClassifier classify(Source source, EventPolicy.Frame event) throws Exception {
        return classify(source, event, "");
    }

    // In this layout the energy label remains visible above the coloured event banner.
    // Accept it only with a verified two-button panel. All other page conflicts still veto.
    static ScreenClassifier twEvent(Source source, EventPolicy.Frame frame, String hint) throws Exception {
        if (source == null || frame == null || !frame.usable() || !"".equals(hint) ||
                END.matcher(frame.title()).find()) return UNKNOWN;
        for (String option : frame.rows()) if (END.matcher(option).find()) return UNKNOWN;
        StringBuilder marks = new StringBuilder("|tw");
        for (Region region : Region.values()) {
            String line = source.read(region);
            if (line == null || END.matcher(line).find()) return UNKNOWN;
            if (region == Region.BANNER) {
                if (!line.matches("(?:支援卡片|培育[賽赛][馬马]娘|主要[劇剧]情)事件")) return UNKNOWN;
            } else if (region == Region.ENERGY) {
                if (!region.label.matcher(line).matches()) return UNKNOWN;
            } else {
                if (region.label.matcher(line).matches()) return UNKNOWN;
                continue;
            }
            marks.append('|').append(line);
        }
        return new ScreenClassifier(Page.EVENT, marks.toString());
    }

    // Optional complete line from a user-marked area. No fallback for a conflicting crop.
    static ScreenClassifier classify(Source source, EventPolicy.Frame event, String lineHint) throws Exception {
        if (source == null || lineHint == null) return UNKNOWN;
        Page extra = Page.UNKNOWN;
        if (lineHint.matches("(?:普通|一般)培育[編编][組组]")) extra = Page.TEAM;
        else if (lineHint.matches("技能(?:取得|習得|学习|學習)")) extra = Page.SKILLS;
        else if (lineHint.matches("(?:培育(?:結果|结果))?(?:保存|儲存|存檔)完成[!。]?")) extra = Page.SAVED;
        else if (lineHint.matches("(?:TP|技能[點点]|[體体]力)不足")) extra = Page.SHORTAGE;
        else if (lineHint.matches("培育失[敗败]|目[標标]未[達达]成")) extra = Page.LOST;
        else if (Rules.risk(lineHint) >= 0) extra = Page.PREVIEW;
        else if (!lineHint.isEmpty()) return UNKNOWN;
        boolean panel = event != null && event.usable();
        if (panel) {
            if (END.matcher(event.title()).find()) return UNKNOWN;
            for (String row : event.rows()) if (END.matcher(row).find()) return UNKNOWN;
        }
        Page candidate = Page.UNKNOWN;
        EnumSet<Region> matched = EnumSet.noneOf(Region.class);
        StringBuilder marks = new StringBuilder();
        for (Region region : Region.values()) {
            String line = source.read(region);
            if (line == null || END.matcher(line).find()) return UNKNOWN;
            if (!region.label.matcher(line).matches()) continue;
            // Even one matching label from another page makes the observation ambiguous.
            if (region.page == Page.UNKNOWN ||
                    (candidate != Page.UNKNOWN && candidate != region.page)) return UNKNOWN;
            candidate = region.page;
            matched.add(region);
            // Keep only allowlisted labels in memory. Event text and positions are checked
            // separately by Frame.sameObservation, never included in the page signature.
            marks.append('|').append(line);
        }
        if (extra == Page.PREVIEW) {
            if (panel || !matched.equals(EnumSet.of(Region.TURN, Region.ENERGY))) return UNKNOWN;
            return new ScreenClassifier(extra, lineHint + marks);
        }
        if (extra != Page.UNKNOWN)
            return candidate == Page.UNKNOWN && !panel ? new ScreenClassifier(extra, lineHint) : UNKNOWN;
        if (candidate == Page.UNKNOWN || (candidate == Page.EVENT) != panel) return UNKNOWN;
        if (candidate == Page.HOME) {
            // The footer is shared with other pages. Keep every matched label in the signature.
            if (!matched.contains(Region.CARD) || !matched.contains(Region.STORY) ||
                    !(matched.contains(Region.GACHA) || matched.contains(Region.FORMATION))) return UNKNOWN;
        } else {
            for (Region region : Region.values()) {
                if (region.page == candidate && !matched.contains(region)) return UNKNOWN;
            }
        }
        return new ScreenClassifier(candidate, marks.toString());
    }
}
