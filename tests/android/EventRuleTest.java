package io.github.umafarm.local;

public final class EventRuleTest {
    private static void reject(String value) {
        try { EventRule.parse(value); }
        catch (IllegalArgumentException correct) { return; }
        throw new AssertionError("invalid rule accepted");
    }
    public static void main(String[] args) {
        if (EventRule.parse("").length != 0) throw new AssertionError("blank rule");
        EventPolicy.Entry[] rules = EventRule.parse("山谷星光\r\n收起星光\r\n＊拾取 光砂");
        String[] labels = {"拾取光砂", "收起星光"};
        int[] y = {300, 500};
        EventPolicy.Decision result = EventPolicy.evaluate(rules,
                new EventPolicy.Frame(true, "山谷星光", labels, y),
                new EventPolicy.Frame(true, "山谷星光", labels, y));
        if (!result.matched || result.row != 1) throw new AssertionError("screen order");
        reject("甲\n*乙"); reject("甲\n乙\n丙"); reject("甲\n*乙\n*丙");
        reject("甲\n*乙\n乙"); reject("甲\n*\n丙"); reject("甲\n**乙\n丙");
        reject("甲\n*乙\n丙\n丁\n戊"); reject("甲\n*乙\n\n丙");
        System.out.println("EventRule OK: 10 configuration cases");
    }
}
