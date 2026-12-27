package io.github.umafarm.local;
final class UraExtraRewardTest {
    static void check(boolean x){if(!x)throw new AssertionError();}
    static UraExtraReward.Pixels page(int y0,int y1,int a,int b) {
        return (x,y)-> y>1140 && x>=a && x<b ||
            x>=260 && (y>=y0 && y<y0+24 || y>=y1 && y<y1+24)?0x75c90c:0xfefefe;
    }
    public static void main(String[] args)throws Exception {
        UraExtraReward.Pixels notice=(x,y)->y==422?0x79c606:
                x==219 || x==500?0x847989:0xf9f9f9;
        UraExtraReward.Caption words=(x,y,r,b)->x==85?"達成報酬制霸!":
                x==182?"已獲得所有活動個人報酬!":x==277?"關閉":"";
        check(UraExtraReward.completed(notice,words));
        for(int missing:new int[]{85,182,277})
            check(!UraExtraReward.completed(notice,(x,y,r,b)->x==missing?"領取":words.read(x,y,r,b)));
        for(int changed:new int[]{43,667,219,500,140,250,470,575})
            check(!UraExtraReward.completed((x,y)->x==changed?
                    (y==422 || x==219 || x==500?0xf9f9f9:0x75c90c):notice.get(x,y),words));
        check(!UraExtraReward.completed((x,y)->y==422?0x75c90c:0xf9f9f9,words));
        for(int row=0;row<3;row++){
            int top=480+156*row;
            UraExtraReward.Pixels one=(x,y)->y>=1080 && y<=1137 && x>=219 && x<=501?0x75c90c:0xfefefe;
            UraExtraReward.Caption read=(x,y,r,b)->x==306?"繼續":x==151?"歷代評價分數":x==361?"更新!":
                    x==334 && y==top+9?"評價分數":x==467 && y==top?"19,275":"";
            check(UraExtraReward.career(one,read,"19275"));
            check(!UraExtraReward.career(one,read,"19276"));
            UraExtraReward.Caption earned=(x,y,r,b)->x==306?"繼續":x==144?"劇本紀錄更新!":
                    x==199?"評價分數":x==290?"獲得報酬":x==339?"19,275":x==348?"19275":"";
            check(UraExtraReward.scenario(one,earned,"19275"));
            for(String bad:new String[]{"19276","1,9275","?","",null})
                check(!UraExtraReward.scenario(one,earned,bad));
            for(int missing:new int[]{144,199,290,306,339,348})
                check(!UraExtraReward.scenario(one,(x,y,r,b)->x==missing?"確認":earned.read(x,y,r,b),"19275"));
            check(!UraExtraReward.scenario(one,(x,y,r,b)->x==339?"1,9275":earned.read(x,y,r,b),"19275"));
            check(!UraExtraReward.scenario(one,(x,y,r,b)->x==348?"19276":earned.read(x,y,r,b),"19275"));
            check(!UraExtraReward.scenario((x,y)->0x75c90c,earned,"19275"));
            check(!UraExtraReward.career(one,read,"?"));
            check(!UraExtraReward.career((x,y)->0x75c90c,read,"19275"));
            for(int bad:new int[]{306,151,361,334,467})
                check(!UraExtraReward.career(one,(x,y,r,b)->x==bad?"確認":read.read(x,y,r,b),"19275"));
            check(!UraExtraReward.career(one,(x,y,r,b)->x==467?"1,9275":read.read(x,y,r,b),"19275"));
        }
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
