package io.github.umafarm.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import java.util.List;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

/** A single foreground session. The user changes pages. Unknown pages never imply an action. */
final class DailyRoutine {
    final DailyFlow flow=new DailyFlow();
    final long day;
    final String request,legend;
    final boolean support;
    final int requested;
    final int saleMode;
    private final int[][] products;
    private DailyShortcut.Frame stadiumFirst;
    private final DailyShortcut stadium=new DailyShortcut();
    private final int original;
    private final int rewards;
    private final SharedPreferences p;
    int visited;
    String last="";

    static int mask(Context c,SharedPreferences p,DailyChecklist d) {
        int bits=0;
        for (int i:ORDER) if (d.pending(i) && i!=TOUR && i!=EVENT) bits|=1<<i;
        if (ClubRequestDialog.selected(c).isEmpty() || p.getLong("requestedDay",-1)==d.day) bits&=~(1<<CLUB);
        if (LegendTargetDialog.selected(c).isEmpty()) bits&=~(1<<LEGEND);
        if ((p.getInt("rewardMask",15)&15)==0) bits&=~(1<<REWARD);
        if (SaleDialog.policy(p)==0) bits&=~(1<<SHOP);
        if (p.getLong("ticketsDay",-1)==d.day) bits&=~(1<<RACE);
        return bits;
    }
    static boolean runnable(Context c,SharedPreferences p,DailyChecklist d) {return mask(c,p,d)!=0;}

    DailyRoutine(Context c,SharedPreferences p) {
        this.p=p;
        DailyChecklist d=DailyDialog.read(p);
        day=d.day;
        original=mask(c,p,d);
        saleMode=SaleDialog.policy(p);
        products=saleMode>0 && (original & 1<<SHOP)!=0 ? SaleDialog.icons(c) : null;
        request=ClubRequestDialog.selected(c);
        legend=LegendTargetDialog.selected(c);
        support=p.getBoolean("dailySupport",false);
        requested=p.getInt("dailyTickets",0);
        rewards=p.getInt("rewardMask",15)&15;
    }

    int allowed() {return rewards & p.getInt("rewardMask",15);}
    boolean enabled(int job) {
        return (original & (1<<job))!=0 && DailyDialog.read(p).pending(job) && (visited & (1<<job))==0;
    }
    boolean current(Context c) {
        long now=System.currentTimeMillis();
        return saleMode==SaleDialog.policy(p) && day==DailyChecklist.day(now) && Math.floorMod(now+10800000L,86400000L)<86370000L &&
                request.equals(ClubRequestDialog.selected(c)) && legend.equals(LegendTargetDialog.selected(c)) &&
                support==p.getBoolean("dailySupport",false) && requested==p.getInt("dailyTickets",0);
    }

    String hint() {
        if (flow.choosingItem) return "核对社团请求";
        boolean verifying=false;
        for (int i:ORDER) if (enabled(i)) {
            if ((flow.attempted & 1<<i)!=0 || (i==REWARD && (allowed() & ~flow.claimed)==0)) {
                verifying=true;
                continue;
            }
            switch(i) {
                case ARENA:return "竞技场第 5 场";
                case CLUB:return "社团要求道具";
                case LEGEND:return "传奇碎片详情";
                case RACE:return support ? "木星盃" : "月光賞";
                case SHOP:return saleMode==SaleItems.ALL ? "特卖金币全买" : "特卖 · 请滑动";
                case REWARD:return RewardPolicy.NAMES[Integer.numberOfTrailingZeros(allowed() & ~flow.claimed)];
            }
        }
        return verifying ? "等待游戏回执" : "";
    }

    static final class Screen {
        Step step;
        ShopPolicy.Frame shop;
        DailyShortcut.Frame arena;
    }

    Screen read(Bitmap image,Ocr reader,long stamp) throws Exception {
        Screen result=new Screen();
        if (flow.choosingItem) {
            if (ClubReader.confirmRequest(image,reader,request))
                result.step=new Step(SEND,CLUB,517,832,0,request);
            return result;
        }
        if (enabled(SHOP) && saleMode>0) {
            int[] choice=ShopReader.pick(image,reader,saleMode & ~flow.picked,products);
            if (choice!=null) {
                result.step=new Step(PICK,SHOP,611,choice[1],1<<choice[0],SaleItems.LABELS[choice[0]]+" · "+choice[2]);
                return result;
            }
        } else if (enabled(SHOP) && saleMode==SaleItems.ALL) {
            ShopPolicy.Frame sale=ShopReader.read(image,reader);
            if (sale!=null && sale.stage==ShopPolicy.Stage.EMPTY) {
                result.shop=sale;
                result.step=new Step(SOLD,SHOP,0,0,0,"coins");
                return result;
            }
        }
        if (enabled(ARENA)) {
            result.arena=StadiumReader.read(image,reader,stamp);
            if (result.arena!=null) {
                result.step=new Step(ARENA_RESULT,ARENA,StadiumReader.RESULT_X,StadiumReader.RESULT_Y,0,"stadium");
                return result;
            }
        }
        if (enabled(REWARD)) {
            int index=RewardReader.current(image,reader);
            if (index>=0 && (allowed() & 1<<index)!=0) {
                String mode=RewardPolicy.MODES[index];
                RewardPolicy.Frame match=RewardReader.read(image,reader,mode);
                if (match!=null) result.step=new Step(CLAIM,REWARD,match.x,match.y,1<<index,mode);
                else {
                    for (String line:DailyTextReader.lines(image,reader)) {
                        if (DailyFlow.normalize(line).matches("(目前|現在|尚)?(沒有|無|沒有可|無可)(可領取的|領取的|可收取的)?(任務獎勵|獎勵|禮物)[。!！]?"))
                            result.step=new Step(RECEIVED,REWARD,0,0,1<<index,mode);
                    }
                }
                return result;
            }
        }
        if (enabled(CLUB) && (flow.attempted & 1<<CLUB)==0) {
            int row=ClubReader.requestRow(image,reader,request);
            if (row>=0) {result.step=new Step(ITEM,CLUB,328,row,0,request);return result;}
        }
        if (!enabled(LEGEND) && !enabled(RACE) && !enabled(ARENA) && flow.attempted==0) return result;
        List<String> rows=DailyTextReader.lines(image,reader,enabled(LEGEND) ? legend : "",enabled(RACE));
        if (enabled(LEGEND)) {
            int amount=fragments(legend,rows);
            if (amount>=0) {result.step=new Step(SHARDS,LEGEND,0,0,amount,legend);return result;}
        }
        if (enabled(RACE) && (flow.attempted & 1<<RACE)==0) {
            result.step=race(image,reader,rows,support,requested);
            if (result.step!=null) return result;
        }
        for (String line:rows) {
            String v=DailyFlow.normalize(line);
            if (enabled(CLUB) && v.matches("已(向成員)?提出(道具)?要求[。!！]?"))
                result.step=new Step(SENT,CLUB,0,0,0,v);
            if (enabled(RACE) && v.matches("每日競賽(已完成|完成|結果)[。!！]?"))
                result.step=new Step(RACED,RACE,0,0,0,v);
            if (enabled(ARENA) && v.matches("(隊伍)?競技場(比賽|競賽)?結果"))
                result.step=new Step(RESULT,ARENA,0,0,0,v);
            if (enabled(ARENA) && v.matches("RP(不足|已用完)[。!！]?"))
                result.step=new Step(EMPTY_RP,ARENA,0,0,0,v);
        }
        return result;
    }

    static Step race(Bitmap image,Ocr reader,List<String> rows,boolean support,int requested) throws Exception {
        String title=DailyFlow.normalize(reader.readEvent(image,269,42,451,88));
        if (!title.equals("每日競賽")) return null;
        int n=ticketBatch(rows,support,requested);
        if (n==0) return new Step(NO_TICKETS,RACE,0,0,0,title);
        if (n<1) return null;
        int[] button=RewardReader.find(image,920,1260,165);
        if (button==null || !RewardReader.control(reader,image,button,23,null).matches("略過|略过|略過競賽|跳過")) return null;
        return new Step(SKIP,RACE,button[0],button[1],n,support ? "木星盃" : "月光賞");
    }

    void interrupted() {
        stadiumFirst=null;
        flow.interrupted();
    }

    boolean pair(Screen screen,long captured,long now) {
        Step s=screen.step;
        boolean matched=flow.pair(s,DailyDialog.read(p),allowed(),captured,now);
        if (screen.arena!=null) {
            DailyShortcut.Frame first=stadiumFirst;
            stadiumFirst=screen.arena;
            return matched && first!=null && stadium.decide(first,screen.arena)==DailyShortcut.Action.VIEW_RESULT;
        }
        stadiumFirst=null;
        return matched;
    }

    boolean reserve(Step step) {
        String key=step.type==SEND ? "requestedDay" : step.type==SKIP ? "ticketsDay" : null;
        if (key!=null && (p.getLong(key,-1)>=day || !p.edit().putLong(key,day).commit())) return false;
        if (step.type==PICK && (saleMode<=0 || step.x!=611 || step.y<500 || step.y>900 || (saleMode & step.value)==0)) return false;
        flow.submitted(step);
        if (step.type==PICK && flow.picked==saleMode) visited|=1<<SHOP;
        return true;
    }

    void observed(Context context,Step step) {
        DailyChecklist d=DailyDialog.read(p);
        SharedPreferences.Editor e=p.edit();
        if (step.type==RECEIVED) {
            flow.claimed|=step.value;
            flow.emptyPages|=step.value;
            int confirmed=(p.getLong("rewardDay",-1)==day ? p.getInt("noRewards",0) : 0)|step.value;
            e.putLong("rewardDay",day).putInt("noRewards",confirmed).apply();
            last="该页暂无奖励";
            if ((confirmed & allowed())!=allowed()) return;
        } else if (step.type==SHARDS) {
            context.getSharedPreferences("legend_shards",0).edit().putInt("have."+legend,step.value).apply();
            last=legend+" · 持有 "+step.value;
            visited|=1<<LEGEND;
            return;
        } else if (step.type==RESULT || step.type==EMPTY_RP) {
            if (step.type==RESULT) {
                e.putInt("arenaRounds",d.rounds+1);
                last="已核对竞技场结果";
            } else last=d.limited && d.budget>0 ? "RP 用完，可手动补充，上限 "+d.budget+" RP" : "RP 用完，等自然恢复";
            visited|=1<<ARENA;
            e.putLong("jobsDay",day).putInt("jobsDone",d.done).putBoolean("arenaEmpty",false).apply();
            return;
        } else last=step.type==NO_TICKETS ? "今日竞赛券已用完" : NAMES[step.job]+" · 已核对回执";
        e.putLong("jobsDay",day).putInt("jobsDone",d.done|(1<<step.job)).putInt("arenaRounds",d.rounds).apply();
        visited|=1<<step.job;
    }
}
