package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static io.github.umafarm.local.SupportPool.*;

/** Synthetic inventories only. No saved cards, account data or Android services. */
public final class SupportPoolTest {
    private static final int[] PLAN = {0, 1, 0, 2, 4, 5};
    private static int checks;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checks++;
    }

    private static Card own(String name, int type, int limit) {
        return new Card(name, type, limit, false);
    }

    private static Card loan(String name, int type, int limit) {
        return new Card(name, type, limit, true);
    }

    private static void empty(Card[] slots) {
        check(Arrays.equals(slots, new Card[6]), "expected six vacancies");
    }

    private static void conflicts() {
        Card speed = own("東海帝王", 0, 4), stamina = own("　东海帝王 ", 1, 0);
        Card second = own("乙", 0, 1), third = own("丙", 0, 0);
        Card power = own("丁", 2, 3), wisdom = own("戊", 4, 4), friend = own("己", 5, 2);
        List<Card> cards = Arrays.asList(speed, second, stamina, third, power, wisdom, friend);
        Card[] result = recommend(cards, "", PLAN, "");
        check(Arrays.equals(result, new Card[]{second, stamina, third, power, wisdom, friend}),
                "a full deck beats the strongest speed card");
        result[0] = null;
        check(recommend(cards, "", PLAN, "")[0] == second, "shared result");
        check(cards.get(0) == speed && Arrays.equals(PLAN, new int[]{0,1,0,2,4,5}), "mutated input");
        result = recommend(cards, " 東海帝王　", PLAN, "");
        check(result[0] == second && result[1] == null && result[2] == third, "runner name exclusion");
        Card similar = own("角色甲乙", 0, 2);
        check(recommend(Arrays.asList(own("角色甲", 0, 4), similar), "角色甲", PLAN, "")[0] == similar,
                "names require exact matches");
        for (String pair : new String[]{"北部玄駒 北部玄驹", "特別週 特别周", "無聲鈴鹿 无声铃鹿",
                "目白麥昆 目白麦昆", "里見光鑽 里见光钻", "駿川手綱 骏川手纲"}) {
            String[] names = pair.split(" ");
            empty(recommend(Collections.singletonList(own(names[0], 0, 4)), names[1], PLAN, ""));
        }
    }

    private static void loans() {
        Card speed = loan("甲", 0, 4), ownSpeed = own("甲", 0, 3);
        Card stamina = loan("乙", 1, 4), low = own("丙", 1, 0);
        Card[] result = recommend(Arrays.asList(speed, ownSpeed, stamina, low), "", PLAN, "");
        check(result[0] == ownSpeed && result[1] == stamina && result[2] == null, "best combined limits");
        result = recommend(Arrays.asList(speed, loan("乙", 1, 0), own("甲", 0, 0)), "", PLAN, "");
        check(!result[0].borrowed && result[1].borrowed, "save loan for the only stamina card");
        Card tied = own("乙", 1, 4);
        result = recommend(Arrays.asList(stamina, tied), "", PLAN, "");
        check(result[1] == tied, "prefer owned card on tie");
        result = recommend(Arrays.asList(loan("甲", 0, 1), stamina, loan("丙", 2, 3)), "", PLAN, "");
        check(Arrays.equals(result, new Card[]{null, stamina, null, null, null, null}), "loan ceiling");
    }

    private static void special() {
        Card wrong = own("另一位友人", 5, 4), friend = loan("佐岳鸣", 5, 0);
        Card variant = own("佐岳鳴", 2, 4), other = loan("甲", 0, 4);
        Card[] result = recommend(Arrays.asList(wrong, variant, friend, other), "", PLAN, "　佐岳鳴 ");
        check(Arrays.equals(result, new Card[]{null, null, null, null, null, friend}),
                "reserve both the name and the loan for the required friend");
        result = recommend(Arrays.asList(wrong, variant, other), "", PLAN, "佐岳鳴");
        check(result[5] == null && result[3] == null && result[0] == other, "missing friend stays vacant");
        empty(recommend(Arrays.asList(friend, wrong), "佐岳鳴", PLAN, "佐岳鸣"));
        check(recommend(Arrays.asList(friend, wrong), "", PLAN, "")[5] == wrong, "unrestricted friend slot");
        int[] team = {6, 4, 3, 3, 0, 1};
        Card group = own("身兼指导者的始祖们", 6, 1);
        result = recommend(Arrays.asList(own("团队甲", 6, 4), group), "", team, "身兼指導者的始祖們");
        check(result[0] == group, "required team card");
        empty(recommend(Collections.singletonList(own("明亮光暈", 5, 4)), "", team, "明亮光晕"));
        empty(recommend(Collections.singletonList(group), "", PLAN, group.name));
    }

    private static void invalid() {
        check(Arrays.equals(TYPES, new String[]{"速度","耐力","力量","毅力","智力","友人","团队"}), "type order");
        empty(recommend(null, "", PLAN, ""));
        empty(recommend(Collections.emptyList(), "", PLAN, ""));
        List<Card> one = Collections.singletonList(own("甲", 0, 4));
        for (int[] plan : new int[][]{null, {}, new int[5], new int[7], {0,1,2,3,4,-1}, {0,1,2,3,4,7}})
            empty(recommend(one, "", plan, ""));
        empty(recommend(one, "", new int[6], "友人甲"));
        empty(recommend(Arrays.asList(null, own(null,0,4), own("　 ",0,4), own("甲",0,-1),
                own("乙",0,5), loan("丙",-1,4), own("丁",7,4)), "", PLAN, ""));
        Card card = own("甲", 0, 0);
        Card[] result = recommend(Arrays.asList(null, card, card, loan(" 甲", 0, 0)), "", new int[6], "");
        check(Arrays.equals(result, new Card[]{card, null, null, null, null, null}), "duplicate entries");
    }

    // Independent small-pool oracle: enumerate subsets, never the six slot permutations.
    private static int score(List<Card> cards, int[] plan) {
        int[] capacity = new int[TYPES.length];
        for (int type : plan) capacity[type]++;
        Set<String> names = new HashSet<>();
        int total = 0, loans = 0;
        for (Card c : cards) {
            if (--capacity[c.type] < 0 || !names.add(c.name)) return -1;
            if (c.borrowed && ++loans > 1) return -1;
            total += c.limit;
        }
        // One occupied slot outweighs all 24 possible limit breaks and the loan tie-break.
        return cards.size() * 50 + total * 2 - loans;
    }

    private static void compareSubsets() {
        Random random = new Random(173);
        for (int test = 0; test < 64; test++) {
            int[] plan = new int[6];
            for (int i = 0; i < plan.length; i++) plan[i] = random.nextInt(TYPES.length);
            List<Card> pool = new ArrayList<>(), subset = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                pool.add(new Card("角色" + random.nextInt(7), plan[random.nextInt(6)],
                        random.nextInt(5), random.nextBoolean()));
            }
            int best = 0;
            for (int mask = 0; mask < (1 << pool.size()); mask++) {
                subset.clear();
                for (int i = 0; i < pool.size(); i++) if ((mask & (1 << i)) != 0) subset.add(pool.get(i));
                best = Math.max(best, score(subset, plan));
            }
            Card[] result = recommend(pool, "", plan, "");
            subset.clear();
            for (int i = 0; i < plan.length; i++) {
                if (result[i] == null) continue;
                check(pool.contains(result[i]) && result[i].type == plan[i], "wrong slot " + test);
                subset.add(result[i]);
            }
            check(score(subset, plan) == best, "suboptimal deck " + test);
        }
    }

    public static void main(String[] args) {
        conflicts();
        loans();
        special();
        invalid();
        compareSubsets();
        System.out.println("SupportPool OK " + checks);
    }
}
