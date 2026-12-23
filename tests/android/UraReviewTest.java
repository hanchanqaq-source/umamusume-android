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
        System.out.println("URA result triage OK");
    }
}
