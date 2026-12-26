package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maximum-weight assignment of owned versions to 5 x 3 possible training slots. */
final class ArenaLineup {
    static final String[] GROUPS={"短距离","一哩","中距离","长距离","沙地"};
    static final int SLOTS=15;
    // Each priority outweighs every lower priority summed over all 15 slots.
    // Keep this ordering separate from the local rating and skill score.
    private static final long REGULAR=(long)SLOTS*Integer.MAX_VALUE+1;
    private static final long STARTER=REGULAR*(SLOTS+1);
    private static final long GOOD_FIT=STARTER*(SLOTS+1);
    private static final long FILLED=GOOD_FIT*(SLOTS+1);
    static final class Pick {
        final String role,name,stats;
        final int stars,rating,raceIcon,group;
        final String serial;
        private final String skills;
        private final List<List<String>> matches=new ArrayList<>(GROUPS.length);
        private final int[] scores=new int[GROUPS.length];
        private int preferred=-1;
        Pick(String role,String name,String stats,int stars) {
            this(role,name,stats,stars,0,"","");
        }
        Pick(String role,String name,String stats,int stars,int rating,String serial,String skills) {
            this(role,name,stats,stars,rating,serial,skills,-1,-1);
        }
        Pick(String role,String name,String stats,int stars,int rating,String serial,String skills,
             int raceIcon,int group) {
            this.role=role;this.name=name;this.stats=stats;this.stars=stars;
            this.rating=rating;this.serial=serial;
            this.skills=skills;
            this.raceIcon=raceIcon==3 || raceIcon==4 ? raceIcon : -1;
            this.group=group;
        }
        int style() {
            evaluate();
            return preferred;
        }
        List<String> matchedSkills(int g) {
            evaluate();
            return matches.get(g);
        }
        int matches(int g) {return matchedSkills(g).size();}
        Pick tagged(int icon,int g) {
            return new Pick(role,name,stats,stars,rating,serial,skills,icon,g);
        }
        int score(int group) {
            evaluate();
            return scores[group];
        }
        boolean fallback(int g) {
            return score(g)>0 && Math.min(track(g),distance(g))==6;
        }

        // Delay until the roster is opened. Assignment, sorting and details all reuse the same evaluation.
        private void evaluate() {
            if (preferred>=0) return;
            preferred=0;
            if (stats==null || !stats.matches("[SABCDEFG]{10}") || rating==0 && (stars<1 || stars>5)) {
                for (int g=0;g<GROUPS.length;g++) matches.add(Collections.emptyList());
                return;
            }
            Map<String,String> learned=SkillPlan.parse(skills);
            int[] count=new int[4], types=new int[learned.size()];
            int index=0;
            for (String key:learned.keySet()) {
                int type=types[index++]=SkillGroups.group(key);
                if (rating>0 && type>=0 && type<4) count[type]++;
            }
            // Skills break ties only. A long list cannot override a higher aptitude.
            for (int i=1;i<4;i++) {
                int diff=rank(i+6)-rank(preferred+6);
                if (diff>0 || diff==0 && count[i]>count[preferred]) preferred=i;
            }
            for (int g=0;g<GROUPS.length;g++) {
                String distance=SkillGroups.key(SkillPlan.DIST[g==4 ? 1 : g]);
                List<String> names=new ArrayList<>();
                index=0;
                for (Map.Entry<String,String> entry:learned.entrySet()) {
                    int type=types[index++];
                    if (type==preferred || type==4 || entry.getKey().startsWith(distance)
                            || g==4 && entry.getKey().startsWith("沙地")) names.add(entry.getValue());
                }
                matches.add(Collections.unmodifiableList(names));
                scores[g]=weight(g,names.size());
            }
        }
        private int rank(int index) {return 8-"SABCDEFG".indexOf(stats.charAt(index));}
        private int track(int g) {return rank(g==4 ? 1 : 0);}
        private int distance(int g) {return rank(g==4 ? 3 : 2+g);}
        private int weight(int group,int hits) {
            if (this.group!=-1 && this.group!=group) return 0;
            int track=track(group), distance=distance(group);
            int tactic=rank(6+preferred);
            if (Math.min(Math.min(track,distance),tactic)<6) return 0;
            if (rating>0) return (int)Math.min(Integer.MAX_VALUE,
                    3000000L+rating+900*(track+distance-12)+450*(tactic-6)+Math.min(hits,15)*180);
            return 10000+100*(track+distance)+10*tactic+stars;
        }
        String grades(int g) {
            return (g==4 ? "沙地" : "草地")+stats.charAt(g==4 ? 1 : 0)+" · "+
                    (g==4 ? "一哩" : GROUPS[g])+stats.charAt(g==4 ? 3 : 2+g)+" · "+
                    SkillGroups.NAMES[style()]+stats.charAt(6+style());
        }
    }

    private static long priority(Pick p,int g) {
        if (p==null || p.score(g)==0) return 0;
        return FILLED+(p.fallback(g) ? 0 : GOOD_FIT)+(p.raceIcon==3 ? STARTER : 0)
                +(p.raceIcon==4 ? 0 : REGULAR)+p.score(g);
    }

    static int compare(Pick a,Pick b,int g) {
        return Long.compare(priority(b,g),priority(a,g));
    }

    static Pick[] arrange(List<Pick> pool) {
        Map<String,Pick[]> candidates=new LinkedHashMap<>();
        for (Pick p : pool) {
            Pick[] choices=candidates.computeIfAbsent(ParentPair.key(p.role),k->new Pick[5]);
            for (int g=0;g<5;g++)
                if (compare(p,choices[g],g)<0) choices[g]=p;
        }
        List<Pick[]> columns=new ArrayList<>(candidates.values());
        // One dummy column per slot allows us to leave unsuitable positions vacant.
        int m=columns.size()+SLOTS;
        int[] row=new int[m+1],link=new int[m+1];
        long[] u=new long[SLOTS+1],v=new long[m+1];
        for (int i=1;i<=SLOTS;i++) {
            long[] best=new long[m+1];
            Arrays.fill(best,Long.MAX_VALUE);
            boolean[] visited=new boolean[m+1];
            row[0]=i;
            int j=0;
            do {
                visited[j]=true;
                int r=row[j],g=(r-1)/3,next=0;
                long delta=Long.MAX_VALUE;
                for (int k=1;k<=m;k++) if (!visited[k]) {
                    Pick p=k<=columns.size() ? columns.get(k-1)[g] : null;
                    long cost=-priority(p,g)-u[r]-v[k];
                    if (cost<best[k]) {best[k]=cost;link[k]=j;}
                    if (best[k]<delta) {delta=best[k];next=k;}
                }
                for (int k=0;k<=m;k++) {
                    if (visited[k]) {u[row[k]]+=delta;v[k]-=delta;}
                    else best[k]-=delta;
                }
                j=next;
            } while (row[j]!=0);
            do {
                int prev=link[j];
                row[j]=row[prev];
                j=prev;
            } while (j!=0);
        }
        Pick[] result=new Pick[SLOTS];
        for (int j=1;j<=columns.size();j++) if (row[j]>0)
            result[row[j]-1]=columns.get(j-1)[(row[j]-1)/3];
        // Equal-weight slots are interchangeable. Present the strongest local fit first, then gaps.
        for (int i=0;i<SLOTS;i+=3) {
            final int group=i/3;
            Arrays.sort(result,i,i+3,(a,b)->compare(a,b,group));
        }
        return result;
    }
}
