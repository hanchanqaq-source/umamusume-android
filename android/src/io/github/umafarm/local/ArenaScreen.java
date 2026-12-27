package io.github.umafarm.local;

import android.graphics.Bitmap;
import static io.github.umafarm.local.ArenaAnchors.near;
import static io.github.umafarm.local.DailyFlow.*;
import static io.github.umafarm.local.DailyChecklist.ARENA;

/** Traditional Chinese 720 x 1280 layout. No player, portrait, name or rank is used as an anchor. */
final class ArenaScreen {
    private static Step step(int type,int x,int y,int value,String key) {
        return new Step(type,ARENA,x,y,value,key);
    }
    private static boolean at(Bitmap b,int x,int y,int rgb) {return near(b.getPixel(x,y),rgb,18);}
    private static boolean green(Bitmap b,int x,int y) {
        int c=b.getPixel(x,y);
        return (c>>8&255)>175 && (c&255)<65 && (c>>16&255)<185;
    }
    private static String text(Bitmap b,Ocr o,int x,int y,int r,int bottom) throws Exception {
        return ArenaRound.clean(o.readEvent(b,x,y,r,bottom));
    }
    private static String caption(Bitmap b,Ocr o,int x,int y,int r,int bottom) throws Exception {
        return ArenaRound.clean(o.readCaption(b,x,y,r,bottom));
    }
    private static String entryText(Bitmap b,Ocr o,int x,int y,int r,int bottom) throws Exception {
        String value=text(b,o,x,y,r,bottom);
        return value.isEmpty() ? caption(b,o,x,y,r,bottom) : value;
    }
    private static Step hold(ArenaRound round,String reason) {
        round.entryIssue=reason;
        return null;
    }
    private static int dots(Bitmap b,int x,int y,int gap) {
        int n=0;
        for (int i=0;i<5;i++) {
            int c=b.getPixel(x+i*gap,y);
            if (near(c,0x504d5b,10)) continue;
            if (n!=i || (c&255)<212 || (c>>8&255)<135 || (c>>16&255)>150) return -1;
            n++;
        }
        return n;
    }
    private static boolean stadium(Bitmap b,Ocr o) throws Exception {
        return at(b,152,37,0x615c7d) && text(b,o,63,17,128,41).equals("競技場");
    }
    private static boolean next(Bitmap b,Ocr o,int y) throws Exception {
        if (!green(b,276,y) || !green(b,463,y)) return false;
        String last=text(b,o,355,y-19,402,y+19);
        return last.matches("[續续]") || last.isEmpty() &&
                caption(b,o,317,y-22,403,y+21).matches("[繼继][續续]");
    }
    static Step read(Bitmap b,Ocr o,ArenaRound round,int mask,int[][] refs) throws Exception {
        round.entryIssue="";
        if (b.getWidth()!=720 || b.getHeight()!=1280) return null;
        // The caller handles the blinking high-score overlay before normal controls.
        // A weekly promotion may cover the entire team lobby before its RP is visible.
        // Match the reward banner as well as the single continue button, never a generic dialog.
        if (at(b,192,512,0x77c90b) && at(b,616,513,0x77c90b) && at(b,611,218,0x2dcc70) &&
                at(b,107,801,0x3fd07d) && green(b,245,1088) && green(b,470,1075) &&
                text(b,o,105,348,393,436).equals("CLASS") &&
                text(b,o,29,503,165,533).matches("再次[晉晋][級级][報报]酬") &&
                text(b,o,235,432,372,489).matches("Lv[.][1-5]") &&
                text(b,o,355,1064,402,1102).matches("[續续]"))
            return step(PROMOTION,360,1080,0,"再次晋级奖励");
        if (at(b,474,1255,0x3cc608)) {
            if (at(b,152,180,0x61c406) && at(b,98,917,0xffffff) &&
                    text(b,o,119,1065,172,1095).equals("每日") &&
                    (text(b,o,166,904,289,939).equals("伍競技場") || text(b,o,190,903,292,941).equals("競技場")))
                return step(TRIALS,209,920,0,"队伍竞技场");
            if (at(b,152,182,0x615c7d) && text(b,o,63,165,128,190).equals("競技場") &&
                    text(b,o,46,1063,114,1097).equals("返回")) {
                int rp=dots(b,414,66,31);
                if (rp<0) return null;
                if (at(b,220,716,0xff3276) && text(b,o,357,826,425,860).equals("競賽")) {
                    if (round.returning()) return step(RESULT,0,0,rp,"队伍竞技场");
                    return rp==0 ? step(EMPTY_RP,0,0,0,"RP") : step(MATCH,360,842,rp,"现有队伍");
                }
                if (rp>0 && ArenaAnchors.opponents(b::getPixel) &&
                        (text(b,o,381,189,435,218).equals("對手") || (at(b,590,473,0xe5e4fc) &&
                        at(b,590,743,0xe5e4fc) && at(b,590,1013,0xe5e4fc) && at(b,651,1076,0xffffff))))
                    return round.opponent(rp);
            }
            if (ArenaAnchors.versus(b::getPixel) &&
                    at(b,100,661,0x69c10c) && at(b,544,661,0x69c10c) && at(b,100,804,0x69c10c) &&
                    at(b,544,804,0x69c10c) && next(b,o,1083) && stadium(b,o) &&
                    text(b,o,46,1063,114,1097).equals("返回")) {
                int rp=dots(b,505,45,31);
                // On some clients the server keeps the opponent after Back. Compare both
                // ratings before and after the lobby. Never retain account names or frames.
                if (rp>0 && (round.detached() || round.checkingLock())) {
                    String scores=caption(b,o,14,572,100,606)+"/"+caption(b,o,625,573,713,601);
                    if (!scores.matches("[1-9][0-9]{4,6}/[1-9][0-9]{4,6}")) return hold(round,"双方评分未读全");
                    return round.detached() ? ArenaRound.backToOpponents(rp,scores) : ArenaRound.locked(rp,scores);
                }
                if (rp>0) return step(LINEUP,360,1080,rp,"双方阵容");
            }
        }
        if (green(b,286,327) && green(b,154,671) && green(b,385,905) && at(b,612,927,0xede6e3)) {
            if (!entryText(b,o,354,307,430,350).equals("道具") || !entryText(b,o,150,892,265,930).equals("取消"))
                return hold(round,"道具页标题或取消按钮未核实");
            String before=entryText(b,o,346,820,396,846),after=text(b,o,540,818,585,846);
            // Only retry missing text. Never override a conflicting amount with a second model.
            if (after.isEmpty()) after=entryText(b,o,540,820,585,846);
            int from=dots(b,253,855,31),to=dots(b,444,855,31);
            String price=entryText(b,o,455,917,568,941);
            int rp=ArenaRound.cost(before,after,price,from,to);
            if (rp<=0) return hold(round,before.isEmpty() ? "当前 RP 未读到" : after.isEmpty() ? "赛后 RP 未读到" :
                    !"消耗RP1".equals(price) ? "1 RP 费用未核实" : "RP 数字和格数不符");
            // Detached dialogs have no trusted opponent. Only cancel a fully identified,
            // empty prompt. Re-select the configured opponent before considering a charge.
            if (round.detached()) {
                if (!round.cancelledEntry() && entry(b,rp,0,0,null)!=null &&
                        caption(b,o,275,306,444,349).equals("選擇道具") &&
                        caption(b,o,280,420,442,460).matches("[請请]選擇道具") &&
                        caption(b,o,458,876,564,915).matches("參賽!?")) return ArenaRound.cancelEntry(rp);
                return hold(round,"需要核对当前道具与对手");
            }
            Step action=entry(b,rp,mask,round.picked(),refs);
            return action!=null ? action : hold(round,"道具选择与计划不符");
        }
        if (round.autoShort && at(b,426,1230,0x6ac110) && at(b,225,1230,0xf5468a) && stadium(b,o) &&
                text(b,o,46,1158,142,1197).equals("返回") && text(b,o,295,1050,425,1082).matches("[縮缩]短版:OFF") &&
                text(b,o,395,1195,527,1220).matches("[觀观]看結果"))
            return step(SHORT,360,1064,0,"开启缩短版");
        if (green(b,294,1065) && green(b,420,1068) && green(b,279,1230) && green(b,423,1230) && stadium(b,o) &&
                text(b,o,46,1158,142,1197).equals("返回") && text(b,o,295,1050,425,1082).matches("[縮缩]短版:ON") &&
                text(b,o,299,1192,364,1225).equals("所有"))
            return step(ALL_RESULTS,360,1207,0,"观看所有竞赛结果");
        if (at(b,630,1165,0xffffff) && at(b,685,1174,0xffffff) &&
                at(b,647,1163,0xa5612f) && at(b,671,1166,0x9d5b2b) && at(b,668,1178,0x7d4319) &&
                at(b,659,1196,0xfbfbfb) && at(b,660,1135,0xffffff) && at(b,660,1155,0xfefcfa) &&
                at(b,647,1171,0x8e5022) && at(b,674,1172,0x8b4e21) && at(b,651,1165,0x9f5d2c))
            return step(FAST_FORWARD,658,1166,round.skipAttempt(),"跳过逐场动画");
        if (ArenaAnchors.scoreboard(b::getPixel) && next(b,o,1112) &&
                text(b,o,65,158,86,188).equals("1") && text(b,o,65,814,86,844).equals("5"))
            return step(SCOREBOARD,360,1112,0,"五场总表");
        if (green(b,302,1225) && green(b,429,1226) && at(b,438,1172,0xbd4331) &&
                at(b,261,1183,0xfd6155) && stadium(b,o) && text(b,o,355,1186,397,1226).matches("[續续]"))
            return step(BONUS,360,1207,0,"队伍奖励");
        if (next(b,o,1178) && text(b,o,354,96,494,165).matches("[報报]酬"))
            return step(PRESENT,360,1177,0,"领取胜利奖励");
        // Sale notices interrupt multiple jobs and are handled before the arena reader.
        if (at(b,213,1227,0xfa6198) && green(b,457,1225) && green(b,589,1226) && at(b,598,1172,0xbd4331) &&
                stadium(b,o) && text(b,o,515,1186,557,1226).matches("[續续]") &&
                text(b,o,440,564,570,593).equals("所有競賽結果"))
            return step(RETURN_TEAM,520,1205,0,"返回竞技场");
        return null;
    }

    // Compare only the picture. Quantity text and the check mark are outside this region.
    private static boolean icon(Bitmap b,int left,int top,int[] ref) {
        if (ref==null || ref.length!=120*120) return false;
        int[] pixels=new int[120*120];
        b.getPixels(pixels,0,120,left,top,120,120);
        int diff=0;
        for (int y=8;y<86;y++) for(int x=8;x<96;x++) {
            int n=y*120+x,c=pixels[n],d=ref[n];
            for (int shift=0;shift<=16;shift+=8) diff+=Math.abs((c>>shift&255)-(d>>shift&255));
        }
        return diff<24*78*88*3;
    }
    private static boolean empty(Bitmap b,int left) {
        for (int y=722;y<802;y+=4) for (int x=left+17;x<left+102;x+=4)
            if (!near(b.getPixel(x,y),0xf8f8f8,12)) return false;
        return true;
    }
    private static Step entry(Bitmap b,int rp,int mask,int chosen,int[][] refs) {
        if (!ArenaRound.validItems(mask) || (chosen&mask)!=chosen) return null;
        int slot=0;
        for (int i=0;i<5;i++) {
            int x=22+134*i;
            boolean tick=at(b,x+94,519,0xff3276) && at(b,x+92,532,0xff3276);
            if (tick!=((chosen&1<<i)!=0)) return null;
            if (tick && (refs==null || !icon(b,233+134*slot++,700,refs[i]))) return null;
        }
        while (slot<2) if (!empty(b,233+134*slot++)) return null;
        if (chosen==mask) return step(ARENA_JOIN,511,901,rp,"entry:"+chosen);
        int index=Integer.numberOfTrailingZeros(mask & ~chosen);
        int x=22+134*index;
        return refs!=null && icon(b,x,517,refs[index]) ?
                step(SUPPLY,x+60,570,1<<index,ArenaRound.ITEMS[index]) : null;
    }
}
