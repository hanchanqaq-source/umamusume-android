package io.github.umafarm.local;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import static io.github.umafarm.local.ArenaFormation.*;
import static io.github.umafarm.local.ArenaLineup.Pick;

/** Deterministic fake game. All data supplied by main is fictional. No device or network. */
public final class ArenaFormationTest {
    private static void require(boolean ok,String label) {
        if (!ok) throw new AssertionError(label);
    }
    private static void refuse(Runnable f) {
        try {f.run();} catch (IllegalArgumentException expected) {return;}
        throw new AssertionError("unsafe plan");
    }

    static final class Game {
        final ArenaFormation model;
        final Seat[] first;
        final int start,end;
        Seat[] board,persisted;
        int persistedScore;
        boolean acceptSave=true;
        ArenaFormation.Session session;
        int saves,changes,swaps,styles,scrolls;
        Game(HallBook hall,RegisteredTeam from,Seat[] to,int score) {
            model=new ArenaFormation(hall,from,to);
            first=registered(from);
            board=first.clone();
            persisted=first.clone();
            persistedScore=from.total;
            session=model.new Session();
            start=from.total;
            end=score;
        }
        void see(Frame f,Action action) {
            Action a=session.observe(f);
            require(a==action,"at "+f.page+" expected "+action+" got "+a);
            if (a==Action.SAVE_ONCE) {
                saves++;
                if (acceptSave) {
                    persisted=board.clone();
                    persistedScore=end;
                }
            }
        }
        void enter() {
            see(new Frame(Page.ASSISTANT),Action.OPEN_GAME);
            see(new Frame(Page.LOADING),Action.WAIT);
            see(new Frame(Page.HOME),Action.OPEN_RACES);
            see(new Frame(Page.RACES),Action.OPEN_ARENA);
            see(new Frame(Page.ARENA),Action.OPEN_TEAM);
        }
        Frame draft() {
            Frame f=new Frame(Page.BOARD).board(board,start,changes==0?start:end,changes>0);
            f.order=Order.ORIGINAL;
            return f;
        }
        Frame list() {
            Edit e=session.edit();
            return new Frame(Page.LIST).choice(e.slot,e.target.runner,1,-1);
        }
        Frame confirmation() {
            Frame f=new Frame(Page.CONFIRM);
            f.left=start;f.right=end;
            return f;
        }
        Frame readback() {
            Frame f=new Frame(Page.BOARD).board(persisted,persistedScore,persistedScore,false);
            f.order=Order.ORIGINAL;
            return f;
        }
        void change() {
            Edit e=session.edit();
            int slot=e.slot;
            Pick runner=e.target.runner;
            see(draft(),Action.OPEN_SLOT);
            Frame search=new Frame(Page.LIST).choice(slot,null,0,-1);
            search.pageKey="initial";
            see(search,Action.SCROLL);
            scrolls++;
            see(list(),Action.PICK);
            see(new Frame(Page.SELECTED).choice(slot,runner,1,-1),Action.SHOW_STYLE);
            // Physical order was checked separately against captured TW tactic dialogs.
            int column=new int[]{3,2,1,0}[e.target.style];
            see(new Frame(Page.STYLE).choice(slot,runner,1,(column+1)%4),Action.SET_STYLE);
            see(new Frame(Page.STYLE).choice(slot,runner,1,column),Action.APPLY_STYLE);
            styles++;
            // This side does not read the planner's proposed after-image or its swap index.
            for (int i=0;i<board.length;i++) {
                if (i==slot || !board[i].runner.serial.equals(runner.serial)) continue;
                require(i/3==slot/3,"unexpected cross-group swap");
                board[i]=board[slot];
                swaps++;
            }
            board[slot]=new Seat(runner,3-column);
            changes++;
        }
        void review() {
            enter();
            while (session.edit()!=null) change();
            see(draft(),changes==0?Action.RETURN:Action.REVIEW);
        }
        void run(Seat[] expected) {
            review();
            if (changes>0) {
                see(confirmation(),Action.SAVE_ONCE);
                see(new Frame(Page.LOADING),Action.WAIT);
                see(new Frame(Page.UPDATED),Action.REOPEN);
                see(readback(),Action.RETURN);
            }
            see(new Frame(Page.ASSISTANT),Action.DONE);
            require(same(persisted,expected) && saves==(changes==0?0:1),"wrong final state");
        }
    }

    private final HallBook hall;
    private final RegisteredTeam from;
    private final Seat[] old,desired;
    private final List<Pick> pool;
    private ArenaFormationTest(Path dir) throws Exception {
        StringBuilder rows=new StringBuilder();
        StringBuilder team=new StringBuilder("arena-team-v1\t2025-01-01\t270000\n");
        for (int i=0;i<32;i++) {
            String id=String.format(Locale.ROOT,"%03d",i+1);
            String role="角色"+(i>=30?0:i);
            String outfit=i==30?"新衣":"常服";
            String stats=i==29?"AGAAAAAAAA":"AAAAAAAAAA";
            int score=i==31?18000:18000+i;
            rows.append(id+"\t"+role+"\t"+outfit+"\t"+score+"\t"+stats+"\t\t\t\t\t无标记\n");
            if (i<15) team.append(ArenaLineup.GROUPS[i/3]+"\t"+(i%3+1)+"\t"+role
                    +"\t常服\t前列\t"+id+":"+score+":"+stats+"\n");
        }
        hall=HallBook.read(new StringReader(rows.toString()));
        pool=hall.pool();
        Path file=dir.resolve("arena-team.tsv");
        Files.write(file,team.toString().getBytes(StandardCharsets.UTF_8));
        from=RegisteredTeam.load(dir.toFile(),hall);
        old=registered(from);
        desired=old.clone();
        desired[0]=old[2];desired[2]=old[0];
        desired[8]=new Seat(pool.get(20),3);
        Files.write(file,team.toString().replace("001:18000:AAAAAAAAAA",
                "001:18000:AAAAAAAAAA,032:18000:AAAAAAAAAA").getBytes(StandardCharsets.UTF_8));
        RegisteredTeam ambiguous=RegisteredTeam.load(dir.toFile(),hall);
        require(ambiguous!=null,"fixture");
        refuse(()->registered(ambiguous));
    }
    private Game game() {return new Game(hall,from,desired,270012);}
    private void planChecks() {
        new Game(hall,from,old,from.total).run(old);
        Seat[] swap=old.clone();
        swap[0]=old[2];swap[2]=old[0];
        Game equal=new Game(hall,from,swap,from.total);
        equal.run(swap);
        require(equal.changes==1 && equal.swaps==1,"same score still needs save");
        Game two=game();
        two.run(desired);
        require(two.changes==2 && two.swaps==1 && two.styles==2,"edit count");
        Seat[] move=old.clone();
        move[1]=old[12];move[12]=new Seat(pool.get(17),2);
        Game freed=new Game(hall,from,move,from.total);
        require(freed.session.edit().slot==12,"free occupied runner first");
        freed.run(move);
        Seat[] style=old.clone();
        style[14]=new Seat(pool.get(14),2);
        new Game(hall,from,style,from.total).run(style);
        Seat[] outfit=old.clone();
        outfit[0]=new Seat(pool.get(30),1);
        new Game(hall,from,outfit,270030).run(outfit);
        Seat[] bad=old.clone();
        bad[1]=outfit[0];
        refuse(()->new Game(hall,from,bad,1));
        bad[1]=null;
        refuse(()->new Game(hall,from,bad,1));
        bad[1]=new Seat(new Pick("角色1","常服","AAAAAAAAAA",3),1);
        refuse(()->new Game(hall,from,bad,1));
        bad[1]=old[12];bad[12]=old[1];
        refuse(()->new Game(hall,from,bad,1));
        bad[1]=old[1];bad[12]=new Seat(pool.get(29),1);
        refuse(()->new Game(hall,from,bad,1));
        Map<String,String> tags=new HashMap<>();
        tags.put(HallBook.raceKey(pool.get(1)),"3:4");
        Seat[] recommended=recommend(hall,"",tags);
        boolean found=false;
        for (int i=12;i<15;i++) found|=recommended[i].sameRunner(pool.get(1));
        require(found,"pinned to dirt");
        new Game(hall,from,recommended,270100).run(recommended);
    }

    private void errors() {
        Game order=game();order.enter();
        while(order.session.edit()!=null) order.change();
        Frame sorted=order.draft();
        sorted.order=Order.CHANGED;
        order.see(sorted,Action.RESTORE_ORDER);
        order.see(order.draft(),Action.REVIEW);
        order.see(order.confirmation(),Action.SAVE_ONCE);
        order.see(new Frame(Page.UPDATED),Action.REOPEN);
        Frame uncertain=order.readback();
        uncertain.unresolved=(1<<1)|(1<<4)|(1<<11);
        for (int slot:new int[]{1,4,11}) {
            order.see(uncertain,Action.INSPECT);
            require(order.session.inspectSlot()==slot,"inspect exact ambiguous slot");
            order.see(new Frame(Page.DETAIL).choice(slot,order.board[slot].runner,1,-1),Action.BACK);
        }
        order.see(uncertain,Action.RETURN);
        order.see(new Frame(Page.ASSISTANT),Action.DONE);
        Game twin=game();twin.enter();
        Frame mask=twin.draft();mask.unresolved=1;
        twin.see(mask,Action.INSPECT);
        twin.see(new Frame(Page.DETAIL).choice(0,pool.get(31),2,-1),Action.STOP);
        Game sort=game();sort.enter();
        while(sort.session.edit()!=null) sort.change();
        sort.see(sorted,Action.RESTORE_ORDER);
        sort.see(sorted,Action.STOP);
        Game a=game();a.enter();
        Frame stale=a.draft();stale.seats[0]=desired[0];
        a.see(stale,Action.STOP);
        Game b=game();b.enter();b.change();
        b.board[2]=old[2];
        b.see(b.draft(),Action.STOP);
        Game c=game();c.enter();
        c.see(new Frame(Page.UNKNOWN),Action.STOP);
        Game d=game();d.enter();d.see(d.draft(),Action.OPEN_SLOT);
        Frame loop=new Frame(Page.LIST).choice(0,null,0,-1);
        loop.pageKey="repeated";
        d.see(loop,Action.SCROLL);d.see(loop,Action.STOP);
        for (int n=0;n<6;n++) {
            Game g=game();g.enter();g.see(g.draft(),Action.OPEN_SLOT);
            Frame f=g.list();
            if(n==0) f.matches=2;
            if(n==1) f.slot++;
            if(n==2) f.candidate=pool.get(30);
            if(n==3) f.candidate=pool.get(31);
            if(n==4) f.candidate=new Pick(f.candidate.role,f.candidate.name,f.candidate.stats,0,
                    f.candidate.rating+1,f.candidate.serial,"");
            if(n==5) f.candidate=null;
            g.see(f,Action.STOP);
            g.see(g.list(),Action.STOP);
        }
        Game e=game();e.enter();e.see(e.draft(),Action.OPEN_SLOT);
        e.see(e.list(),Action.PICK);
        e.see(new Frame(Page.SELECTED).choice(0,old[0].runner,1,-1),Action.STOP);
        Game f=game();f.enter();f.see(f.draft(),Action.OPEN_SLOT);
        f.see(f.list(),Action.PICK);
        f.see(new Frame(Page.SELECTED).choice(0,old[2].runner,1,-1),Action.SHOW_STYLE);
        Frame wrong=new Frame(Page.STYLE).choice(0,old[2].runner,1,1);
        f.see(wrong,Action.SET_STYLE);f.see(wrong,Action.STOP);
        Game h=game();h.review();
        Frame score=h.confirmation();score.right++;
        h.see(score,Action.STOP);
        Game k=game();k.review();k.see(new Frame(Page.OFFLINE),Action.STOP);
        require(k.saves==0,"save before confirmation");
        Game pending=game();pending.review();
        pending.see(pending.confirmation(),Action.SAVE_ONCE);
        pending.see(new Frame(Page.OFFLINE),Action.CHECK);
        pending.see(pending.confirmation(),Action.CHECK);
        pending.session=pending.model.new Session(pending.end);
        pending.see(pending.confirmation(),Action.CHECK);
        pending.session=pending.model.new Session(pending.end);
        pending.see(pending.readback(),Action.RETURN);
        pending.see(new Frame(Page.ASSISTANT),Action.DONE);
        require(pending.saves==1,"never save twice");
        Seat[] swapped=old.clone();
        swapped[0]=old[2];swapped[2]=old[0];
        Game lost=new Game(hall,from,swapped,from.total);
        lost.acceptSave=false;
        lost.review();
        lost.see(lost.confirmation(),Action.SAVE_ONCE);
        lost.see(new Frame(Page.UPDATED),Action.REOPEN);
        require(same(lost.board,swapped) && same(lost.persisted,old),"draft differs from storage");
        lost.see(lost.readback(),Action.CHECK);
        lost.see(lost.confirmation(),Action.CHECK);
        require(lost.saves==1,"same score stale roster");
        Game blocked=game();
        blocked.review();blocked.see(blocked.confirmation(),Action.SAVE_ONCE);
        blocked.see(new Frame(Page.UPDATED),Action.REOPEN);
        blocked.see(blocked.readback(),Action.RETURN);
        blocked.see(new Frame(Page.UNKNOWN),Action.CHECK);
        Game changed=game();
        changed.review();changed.see(changed.confirmation(),Action.SAVE_ONCE);
        changed.see(new Frame(Page.UPDATED),Action.REOPEN);
        Frame reordered=changed.readback();
        reordered.order=Order.CHANGED;
        changed.see(reordered,Action.CHECK);
        for (int i=0;i<15;i++) {
            Game g=game();g.review();
            g.see(g.confirmation(),Action.SAVE_ONCE);
            g.see(new Frame(Page.UPDATED),Action.REOPEN);
            Frame read=g.readback();
            read.seats[i]=new Seat(read.seats[i].runner,(read.seats[i].style+1)%4);
            g.see(read,Action.CHECK);
            require(g.saves==1,"wrong style in slot "+i);
        }
        Game slow=game();slow.enter();
        for (int i=0;i<12;i++) slow.see(new Frame(Page.LOADING),Action.WAIT);
        slow.see(new Frame(Page.LOADING),Action.STOP);
    }

    private void randomChecks() {
        Random random=new Random(763);
        for (int t=0;t<500;t++) {
            Seat[] to=old.clone();
            for (int g=0;g<5;g++) {
                for (int i=g*3;i<g*3+3;i++) {
                    Pick p=pool.get(random.nextBoolean() && i<14 ? i+15 : i);
                    to[i]=new Seat(p,random.nextInt(4));
                }
                Collections.shuffle(Arrays.asList(to).subList(3*g,3*g+3),random);
            }
            new Game(hall,from,to,270000+t).run(to);
        }
    }

    public static void main(String[] args) throws Exception {
        Path dir=Files.createTempDirectory("fictional-formation");
        try {
            ArenaFormationTest suite=new ArenaFormationTest(dir);
            suite.planChecks();
            suite.errors();
            suite.randomChecks();
            System.out.println("Formation simulation PASS: 500 seeded lineups, 15 readback faults, swap, identity, offline and save guards. No device.");
        } finally {
            Files.deleteIfExists(dir.resolve("arena-team.tsv"));
            Files.deleteIfExists(dir);
        }
    }
}
