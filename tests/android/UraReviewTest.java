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
        expect("三星蓝与目标",false,"蓝耐力3★","白前列彎道2★");
        expect("三星蓝备用",false,"蓝速度3★");
        expect("识别未齐",true,"蓝力量2★");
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
        System.out.println("URA result triage OK");
    }
}
