package io.github.umafarm.local;
final class UraExtraRewardTest {
    static void check(boolean x){if(!x)throw new AssertionError();}
    static UraExtraReward.Pixels page(int y0,int y1,int a,int b) {
        return (x,y)-> y>1140 && x>=a && x<b ||
            x>=260 && (y>=y0 && y<y0+24 || y>=y1 && y<y1+24)?0x75c90c:0xfefefe;
    }
    public static void main(String[] args)throws Exception {
        String campaign="頻道訂閱者數";
        UraExtraReward.Caption captions=(x,y,r,b)->y<805?campaign:"目前進度";
        for(int y=230;y<=770;y+=30) {
            check(UraExtraReward.bands(page(y,956,219,501),captions).equals(campaign));
            check(UraExtraReward.bands(page(y,956,28,329),captions).isEmpty());
            check(UraExtraReward.bands(page(y,956,380,691),captions).isEmpty());
            check(UraExtraReward.bands(page(y,956,28,691),captions).isEmpty());
            check(UraExtraReward.bands(page(y,y,219,501),captions).isEmpty());
            for(String bad:new String[]{"","確認購買","選擇報酬","兌換","使用寶石","30TP","費用"})
                check(UraExtraReward.bands(page(y,956,219,501),(x,t,r,b)->t<805?campaign:bad).isEmpty());
        }
        UraExtraReward g=new UraExtraReward();
        check(!g.confirm(campaign,0));
        check(!g.confirm(campaign,60));
        check(!g.confirm(campaign,3100));
        check(g.confirm(campaign,3600));
        check(!g.confirm(campaign,4500));
        check(!g.confirm(campaign,5500));
        check(!g.confirm("活動點數",5800));
        check(!g.confirm("本次進度",6200));
        check(g.confirm("本次進度",6800));
        System.out.println("Campaign receipts require two separate bands, a single central action and repeated observations");
    }
}
