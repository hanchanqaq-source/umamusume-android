package io.github.umafarm.local;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Offline preview using only the supplied support inventory and six requested types. */
final class SupportPool {
    static final String[] TYPES = {"速度","耐力","力量","毅力","智力","友人","团队"};
    private static final int SIZE = 6, LOAN = 1 << SIZE, SLOTS = LOAN - 1;

    static final class Card {
        final String name;
        final int type, limit;
        final boolean borrowed;

        Card(String name, int type, int limit, boolean borrowed) {
            this.name = name;
            this.type = type;
            this.limit = limit;
            this.borrowed = borrowed;
        }
    }

    // Common character-name spellings only. Never infer an identity from a partial name.
    private static final String SPELLINGS =
            "東东駒驹駿骏綱纲鳴鸣暈晕導导們们彌弥涼凉馬马賽赛團团隊队員员訓训練练師师"
            + "黃黄無无聲声鈴铃別别週周鑽钻見见麥麦爾尔麗丽數数碼码聖圣環环雲云"
            + "飛飞鷹鹰氣气樹树車车魯鲁徵征櫻樱進进灣湾級级驥骥愛爱頓顿質质優优"
            + "亞亚遜逊勝胜獎奖雙双渦涡輪轮極极歷历寶宝來来風风輝辉閃闪爛烂龍龙傳传"
            + "說说遊游夢梦時时長长後后頭头領领燈灯澤泽鄉乡廣广貴贵豐丰國国園园學学";

    private static String key(String name) {
        if (name == null) return "";
        String value = Normalizer.normalize(name, Normalizer.Form.NFKC).trim();
        for (int i = 0; i < SPELLINGS.length(); i += 2)
            value = value.replace(SPELLINGS.charAt(i), SPELLINGS.charAt(i + 1));
        return value;
    }

    static Card[] recommend(List<Card> pool, String runner, int[] types, String special) {
        Card[] empty = new Card[SIZE];
        if (pool == null || pool.isEmpty() || types == null || types.length != SIZE) return empty;
        int[] slots = new int[TYPES.length];
        for (int i = 0; i < SIZE; i++) {
            if (types[i] < 0 || types[i] >= TYPES.length) return empty;
            slots[types[i]] |= 1 << i;
        }
        String main = key(runner), required = key(special);
        int reserved = required.isEmpty() ? 0 : slots[5] | slots[6];
        if (!required.isEmpty() && reserved == 0) return empty;

        Map<String,List<Card>> groups = new LinkedHashMap<>();
        for (Card card : pool) {
            if (card == null || card.type < 0 || card.type >= slots.length || slots[card.type] == 0
                    || card.limit < 0 || card.limit > 4) continue;
            String name = key(card.name);
            if (name.isEmpty() || name.equals(main)) continue;
            // Keep the requested character for its friend/team slot, never as a stat substitute.
            if (reserved != 0 && (card.type >= 5) != name.equals(required)) continue;
            groups.computeIfAbsent(name, k -> new ArrayList<>()).add(card);
        }

        // Six occupied bits plus one loan bit. Every addition increases the state index.
        // Descending traversal makes every name usable once across all types and variants.
        int[] limits = new int[LOAN * 2];
        Arrays.fill(limits, -1);
        limits[0] = 0;
        Card[][] picks = new Card[limits.length][SIZE];
        for (List<Card> group : groups.values()) {
            for (int state = limits.length - 1; state >= 0; state--) {
                if (limits[state] < 0) continue;
                for (Card card : group) {
                    if (card.borrowed && (state & LOAN) != 0) continue;
                    // Identical types are interchangeable. Always fill the first free slot.
                    int bit = Integer.lowestOneBit(slots[card.type] & ~state);
                    if (bit == 0) continue;
                    int next = state | bit | (card.borrowed ? LOAN : 0);
                    int sum = limits[state] + card.limit;
                    if (sum <= limits[next]) continue;
                    limits[next] = sum;
                    System.arraycopy(picks[state], 0, picks[next], 0, SIZE);
                    picks[next][Integer.numberOfTrailingZeros(bit)] = card;
                }
            }
        }

        int best = 0;
        for (int state = 1; state < limits.length; state++) {
            if (limits[state] < 0) continue;
            int filled = Integer.bitCount(state & SLOTS), current = Integer.bitCount(best & SLOTS);
            if (filled != current) {
                if (filled > current) best = state;
            } else if (((state & reserved) != 0) != ((best & reserved) != 0)) {
                if ((state & reserved) != 0) best = state;
            } else if (limits[state] > limits[best] ||
                    limits[state] == limits[best] && (state & LOAN) < (best & LOAN)) {
                best = state;
            }
        }
        return picks[best];
    }

    private SupportPool() {}
}
