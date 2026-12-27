package io.github.umafarm.local;

import java.util.Arrays;
import java.util.HashSet;

final class UraReviewTest {
    private static void expect(String prefix,boolean partial,String... rows) {
        String text=UraReview.evaluate(new HashSet<>(Arrays.asList(rows)),partial);
        if(!text.startsWith(prefix))throw new AssertionError(text);
    }
    public static void main(String[] args) {
        expect("清理候选",false,"蓝速度1★","白豎起尾巴2★");
        expect("清理候选",false,"蓝力量2★","白先鋒1★","白豎起尾巴2★","白直線靈巧1★");
        expect("清理候选",false,"蓝速度1★","白彎道靈巧1★","白豎起尾巴2★","白直線靈巧1★");
        expect("技能备用",false,"蓝速度2★","白前列直線1★","白豎起尾巴2★","白直線靈巧1★");
        expect("红绿双三星",false,"蓝力量2★","红一哩3★","绿固有3★");
        expect("红因子三星",false,"蓝速度2★","红前列3★","绿固有1★","白快速2★");
        expect("红因子三星",false,"蓝力量1★","红中距離3★");
        expect("清理候选",false,"蓝力量2★","红中距離2★");
        expect("识别未齐",false,"蓝速度2★","红前列3★","红居中1★");
        expect("识别未齐",false,"蓝速度2★","红未知3★");
        String prior="评分 12345 · 因子 蓝速度2★、红前列3★、绿固有1★ · 清理候选，未做转籍 · 目标白 0 项";
        String shown=UraReview.forDisplay(prior);
        UraRecap r=new UraRecap(prior);
        if(shown.contains("清理候选") || !shown.endsWith("目标白 0 项") || !r.red.equals("前列 3 星") ||
                !r.confirmed || r.goalWhite || r.staminaThree || !shown.equals(UraReview.forDisplay(shown)))throw new AssertionError(shown);
        expect("三星蓝与目标",false,"蓝耐力3★","白前列彎道2★");
        expect("三星蓝备用",false,"蓝速度3★");
        expect("识别未齐",true,"蓝力量2★");
        HashSet<String> pile=new HashSet<>(Arrays.asList("蓝智力2★","白直線靈巧2★","白滑流1★",
                "白下坡靈巧1★","白直線回復2★","白探求心3★","白日本打比2★","白草地的基因2★"));
        String middle=UraReview.evaluate(pile,false,UraProfile.SPECIAL.skills);
        if(!middle.startsWith("技能备用") || !middle.contains("目标白 1 项") ||
                !middle.contains("另有适配技能白 4 项"))throw new AssertionError(middle);
        if(!UraReview.evaluate(pile,false,UraProfile.OGURI.skills).startsWith("清理候选"))
            throw new AssertionError("middle-only skill in mile score");
        if(!UraReview.evaluate(pile,true,UraProfile.SPECIAL.skills).startsWith("识别未齐"))
            throw new AssertionError("partial factors");
        pile.remove("白探求心3★");
        pile.addAll(Arrays.asList("白直線回復○1★","白下坡灵巧3★","白居中直線3★","白前列直線的覺醒2★"));
        if(!UraReview.evaluate(pile,false,UraProfile.SPECIAL.skills).contains("另有适配技能白 3 项"))
            throw new AssertionError("duplicate, different style or non-skill counted");
        expect("识别未齐",false,"蓝力量2★","蓝耐力1★");
        expect("识别未齐",false,"白前列直線1★");
        expect("识别未齐",false,"蓝速度1★","白)未识别2★");
        String original="评分 9000 · 因子 蓝力量1★、白)未识别2★ · 清理候选\n训练明细";
        String safe=UraReview.forDisplay(original);
        if (safe.contains("清理候选") || !safe.contains("保留复核") || !safe.endsWith("训练明细"))
            throw new AssertionError(safe);
        String normal="评分 9000 · 因子 蓝力量1★、白彎道回復○2★ · 清理候选";
        if (!normal.equals(UraReview.forDisplay(normal))) throw new AssertionError("valid factor");
        String pages="评分 9000 · 因子 白維多利亞一哩賽1★、白维多利亚一哩赛1★、白維多利亞一哩賽2★、白彎道靈巧○2★、白弯道灵巧2★ · 复核";
        String single="评分 9000 · 因子 白維多利亞一哩賽1★、白維多利亞一哩賽2★、白彎道靈巧○2★ · 复核";
        if(!single.equals(UraReview.forDisplay(pages)))throw new AssertionError("overlapping rewards");
        String races="评分 11777 · 因子 蓝持久力3★、白東京賽場○2★、白中京賽場2★、白京都賽場2★";
        String priorPage=races+"、白惠京賽場2★ · 复核";
        if(!(races+" · 复核").equals(UraReview.forDisplay(priorPage)))
            throw new AssertionError("occluded first glyph counted twice");
        String reversed="评分 8999 · 因子 白惠京賽場2★、白惠京賽場1★、红惠京賽場2★、白东京赛场2★";
        String result=UraReview.forDisplay(reversed);
        if(!result.contains("白东京赛场2★") || result.contains("白惠京賽場2★") ||
                !result.contains("白惠京賽場1★") || !result.contains("红惠京賽場2★") ||
                !result.equals(UraReview.forDisplay(result))) throw new AssertionError(result);
        String isolated="评分 12345 · 因子 白惠京賽場2★、白中京賽場2★";
        if(!isolated.equals(UraReview.forDisplay(isolated)))throw new AssertionError("do not infer a venue");
        System.out.println("URA result triage OK");
    }
}
