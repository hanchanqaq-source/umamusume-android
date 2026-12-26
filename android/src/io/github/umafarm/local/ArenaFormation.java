package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static io.github.umafarm.local.ArenaLineup.Pick;
import static io.github.umafarm.local.ArenaLineup.SLOTS;

/** Offline model only. No device, gesture, network, preference or game access. */
final class ArenaFormation {
    static final class Seat {
        final Pick runner;
        final int style;
        Seat(Pick runner,int style) {
            if (runner==null || style<0 || style>=4) throw new IllegalArgumentException("unresolved seat");
            this.runner=runner;
            this.style=style;
        }
        // The four tactic buttons in the TW client are displayed from chase to front.
        int column() {return 3-style;}
        String role() {return ParentPair.key(runner.role);}
        boolean sameRunner(Pick other) {
            return other!=null && runner.role.equals(other.role)
                    && HallBook.raceKey(runner).equals(HallBook.raceKey(other));
        }
        boolean same(Seat other) {return other!=null && style==other.style && sameRunner(other.runner);}
    }

    static Seat[] registered(RegisteredTeam team) {
        if (team==null) throw new IllegalArgumentException("missing registration");
        Seat[] seats=new Seat[SLOTS];
        for (RegisteredTeam.Slot s:team.slots) {
            if (s.candidates.size()!=1) throw new IllegalArgumentException("ambiguous registration");
            seats[s.index]=new Seat(s.candidates.get(0),Arrays.asList(SkillGroups.NAMES).indexOf(s.style));
        }
        return seats;
    }

    static Seat[] recommend(HallBook hall,String manual,Map<String,?> marks) {
        Pick[] picks=ArenaLineup.arrange(hall.competition(manual,marks));
        Seat[] result=new Seat[SLOTS];
        for (int i=0;i<SLOTS;i++) {
            if (picks[i]==null) throw new IllegalArgumentException("incomplete target");
            result[i]=new Seat(picks[i],picks[i].style());
        }
        return result;
    }

    static boolean same(Seat[] a,Seat[] b) {
        if (a==null || b==null || a.length!=SLOTS || b.length!=SLOTS) return false;
        for (int i=0;i<SLOTS;i++) if (a[i]==null || !a[i].same(b[i])) return false;
        return true;
    }

    private static void validate(Map<String,Pick> hall,Seat[] seats,boolean target) {
        if (seats==null || seats.length!=SLOTS) throw new IllegalArgumentException("missing seats");
        Set<String> roles=new HashSet<>();
        for (int i=0;i<SLOTS;i++) {
            Seat s=seats[i];
            if (s==null || !s.sameRunner(hall.get(s.runner.serial)) || s.role().isEmpty()
                    || !roles.add(s.role())) throw new IllegalArgumentException("invalid or repeated runner");
            if (target && (s.runner.score(i/3)==0 || "SAB".indexOf(s.runner.stats.charAt(6+s.style))<0))
                throw new IllegalArgumentException("unsuitable target");
        }
    }

    static final class Edit {
        final int slot,swap;
        final Seat target;
        final Seat[] after;
        Edit(int slot,int swap,Seat target,Seat[] before) {
            this.slot=slot;
            this.swap=swap;
            this.target=target;
            after=before.clone();
            if (swap>=0) after[swap]=before[slot];
            after[slot]=target;
        }
    }

    final List<Edit> edits;
    private final Seat[] before,goal;
    private final int initialScore;

    ArenaFormation(HallBook hall,RegisteredTeam registration,Seat[] target) {
        before=registered(registration);
        initialScore=registration.total;
        Map<String,Pick> byId=new HashMap<>();
        for (Pick p:hall.pool()) byId.put(p.serial,p);
        validate(byId,before,false);
        validate(byId,target,true);
        goal=target.clone();
        Seat[] draft=before;
        List<Edit> changes=new ArrayList<>();
        // Plan before touching any slot. Resolve outgoing runners first if another group needs them.
        while (!same(draft,goal)) {
            Edit next=null;
            for (int i=0;i<SLOTS;i++) {
                if (goal[i].same(draft[i])) continue;
                int at=-1;
                for (int k=0;k<SLOTS;k++) if (k!=i && goal[i].role().equals(draft[k].role())) at=k;
                if (at>=0 && (at/3!=i/3 || !goal[i].sameRunner(draft[at].runner))) continue;
                next=new Edit(i,at,goal[i],draft);
                break;
            }
            // Cross-group swaps and free intermediate places are not established game behavior.
            if (next==null || changes.size()>=SLOTS) throw new IllegalArgumentException("unverified exchange");
            changes.add(next);
            draft=next.after;
        }
        edits=Collections.unmodifiableList(changes);
    }

    enum Page { ASSISTANT, HOME, RACES, ARENA, BOARD, DETAIL, LIST, SELECTED, STYLE, CONFIRM, UPDATED,
                LOADING, OFFLINE, UNKNOWN }
    enum Action { WAIT, OPEN_GAME, OPEN_RACES, OPEN_ARENA, OPEN_TEAM, INSPECT, BACK, RESTORE_ORDER, OPEN_SLOT, SCROLL, PICK,
                  SHOW_STYLE, SET_STYLE, APPLY_STYLE, REVIEW, SAVE_ONCE, REOPEN, RETURN, DONE, CHECK, STOP }
    enum Order { UNKNOWN, ORIGINAL, CHANGED }
    /** Decoded evidence from a simulated page. No image matching or Android service lives here. */
    static final class Frame {
        final Page page;
        int left,right,slot=-1,column=-1,matches,unresolved;
        Order order=Order.UNKNOWN;
        boolean dirty;
        String pageKey="";
        Seat[] seats;
        Pick candidate;
        Frame(Page page) {this.page=page;}
        Frame board(Seat[] seen,int oldScore,int score,boolean canSave) {
            seats=seen.clone();
            left=oldScore;
            right=score;
            dirty=canSave;
            return this;
        }
        Frame choice(int at,Pick runner,int count,int selected) {
            slot=at;
            candidate=runner;
            matches=count;
            column=selected;
            return this;
        }
    }

    // A pending save must be resolved by reading the team, never by sending a second save.
    final class Session {
        private Page expected=Page.ASSISTANT;
        private final Set<String> pages=new HashSet<>();
        private int index,waits,newScore,verified,inspect=-1;
        private boolean committed,checking,setting,restoring,returning;
        private Action terminal;

        Session() {}
        Session(int pendingScore) {
            if (pendingScore<=0 || edits.isEmpty()) throw new IllegalArgumentException("missing save context");
            committed=true;
            newScore=pendingScore;
            expected=Page.BOARD;
            checking=true;
        }
        Edit edit() {return index<edits.size() ? edits.get(index) : null;}
        int inspectSlot() {return inspect;}
        private Seat[] reference() {return checking ? goal : index==0 ? before : edits.get(index-1).after;}
        private Action end(Action a) {terminal=a;return a;}
        private Action uncertain() {return end(committed ? Action.CHECK : Action.STOP);}
        private Action go(Action a,Page destination) {expected=destination;return a;}

        Action observe(Frame f) {
            if (terminal!=null) return terminal;
            if (f==null || f.page==null) return uncertain();
            if (f.page==Page.LOADING) return ++waits<=12 ? Action.WAIT : uncertain();
            waits=0;
            if (f.page!=expected) return uncertain();
            Edit e=edit();
            switch (expected) {
                case ASSISTANT:return returning ? end(Action.DONE) : go(Action.OPEN_GAME,Page.HOME);
                case HOME:return go(Action.OPEN_RACES,Page.RACES);
                case RACES:return go(Action.OPEN_ARENA,Page.ARENA);
                case ARENA:return go(Action.OPEN_TEAM,Page.BOARD);
                case BOARD:
                    if (checking) {
                        if (f.dirty || f.left!=newScore || f.right!=newScore) return uncertain();
                    } else if (f.left!=initialScore || f.right<=0 || f.dirty!=(index>0)
                            || index==0 && f.right!=initialScore) return uncertain();
                    if (!same(f.seats,reference()) || f.unresolved<0 || f.unresolved>=(1<<SLOTS))
                        return uncertain();
                    // A matching portrait alone cannot certify a particular graduate.
                    int missing=f.unresolved & ~verified;
                    if (missing!=0) {
                        inspect=Integer.numberOfTrailingZeros(missing);
                        return go(Action.INSPECT,Page.DETAIL);
                    }
                    if (checking || index==0 && e==null) {
                        if (f.order!=Order.ORIGINAL) return uncertain();
                        returning=true;
                        return go(Action.RETURN,Page.ASSISTANT);
                    }
                    if (e!=null) {
                        pages.clear();
                        return go(Action.OPEN_SLOT,Page.LIST);
                    }
                    if (f.order!=Order.ORIGINAL) {
                        if (f.order!=Order.CHANGED || restoring) return uncertain();
                        restoring=true;
                        verified=0;
                        return Action.RESTORE_ORDER;
                    }
                    newScore=f.right;
                    return go(Action.REVIEW,Page.CONFIRM);
                case DETAIL:
                    if (inspect<0 || f.slot!=inspect || f.matches!=1 ||
                            !reference()[inspect].sameRunner(f.candidate)) return uncertain();
                    verified|=1<<inspect;
                    inspect=-1;
                    return go(Action.BACK,Page.BOARD);
                case LIST:
                    if (e==null || e.slot!=f.slot) return uncertain();
                    if (f.matches==0 && f.candidate==null) {
                        if (f.pageKey==null || f.pageKey.isEmpty() || !pages.add(f.pageKey) || pages.size()>128)
                            return uncertain();
                        return Action.SCROLL;
                    }
                    if (f.matches!=1 || !e.target.sameRunner(f.candidate)) return uncertain();
                    return go(Action.PICK,Page.SELECTED);
                case SELECTED:
                    if (e==null || e.slot!=f.slot || f.matches!=1 || !e.target.sameRunner(f.candidate))
                        return uncertain();
                    return go(Action.SHOW_STYLE,Page.STYLE);
                case STYLE:
                    if (e==null || e.slot!=f.slot || f.column<0 || f.column>=4 || f.matches!=1
                            || !e.target.sameRunner(f.candidate)) return uncertain();
                    if (f.column!=e.target.column()) {
                        if (setting) return uncertain();
                        setting=true;
                        return Action.SET_STYLE;
                    }
                    setting=false;
                    verified=0;
                    index++;
                    return go(Action.APPLY_STYLE,Page.BOARD);
                case CONFIRM:
                    if (committed || f.left!=initialScore || f.right!=newScore) return uncertain();
                    committed=true;
                    return go(Action.SAVE_ONCE,Page.UPDATED);
                case UPDATED:
                    verified=0;
                    checking=true;
                    return go(Action.REOPEN,Page.BOARD);
                default:return uncertain();
            }
        }
    }
}
