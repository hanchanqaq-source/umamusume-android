package io.github.umafarm.local;

final class UraEntryTest {
    public static void main(String[] args) {
        String title="新設立!URA決勝系列賽";
        expect(UraEntry.matches(title,"一般培育",true,"小栗帽","[星光躍動]"));
        for (String other:new String[]{"","歡迎來到無人島","巔峰盃","URA決勝系列賽","新設立!URA決勝系列賽活動"})
            expect(!UraEntry.matches(other,"一般培育",true,"小栗帽","[星光躍動]"));
        expect(!UraEntry.matches(title,"自主訓練培育",true,"小栗帽","[星光躍動]"));
        expect(!UraEntry.matches(title,"一般培育",false,"小栗帽","[星光躍動]"));
        expect(!UraEntry.matches(title,"一般培育",true,"青雲天空","[星光躍動]"));
        expect(!UraEntry.matches(title,"一般培育",true,"小栗帽","[聖誕之星]"));
        String cost="將消耗15TP開始培育·確定要繼續嗎?";
        expect(UraEntry.naturalOnly("15","0",cost));
        expect(UraEntry.naturalOnly("100","85",cost));
        expect(!UraEntry.naturalOnly("1O0","85",cost));
        expect(!UraEntry.naturalOnly("85","100",cost));
        expect(!UraEntry.naturalOnly("100","70",cost));
        expect(!UraEntry.naturalOnly("100","85","將消耗30TP開始培育"));
        expect(!UraEntry.naturalOnly("100","85","將消耗15寶石開始培育"));
        expect(!UraEntry.naturalOnly("100","85",""));
    }
    private static void expect(boolean ok) { if (!ok) throw new AssertionError(); }
}
