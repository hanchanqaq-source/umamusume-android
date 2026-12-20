package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maximum-weight assignment of owned versions to 5 x 3 possible training slots. */
final class ArenaLineup {
    static final String[] GROUPS={"短距离","一哩","中距离","长距离","沙地"};
    static final int SLOTS=15;
    static final class Pick {
        final String role,name,stats;
        final int stars;
        Pick(String role,String name,String stats,int stars) {
            this.role=role;this.name=name;this.stats=stats;this.stars=stars;
        }
        int style() {
            int best=0;
            for (int i=1;i<4;i++) if (rank(i+6)>rank(best+6)) best=i;
            return best;
        }
        private int rank(int index) {return 8-"SABCDEFG".indexOf(stats.charAt(index));}
        int score(int group) {
            if (stats==null || !stats.matches("[SABCDEFG]{10}") || stars<1 || stars>5) return 0;
            int track=rank(group==4 ? 1 : 0), distance=rank(group==4 ? 3 : 2+group);
            int tactic=rank(6+style());
            if (Math.min(Math.min(track,distance),tactic)<6) return 0;
            return 10000+100*(track+distance)+10*tactic+stars;
        }
        String grades(int g) {
            return (g==4 ? "沙地" : "草地")+stats.charAt(g==4 ? 1 : 0)+" · "+
                    (g==4 ? "一哩" : GROUPS[g])+stats.charAt(g==4 ? 3 : 2+g)+" · "+
                    SkillGroups.NAMES[style()]+stats.charAt(6+style());
        }
    }

    static Pick[] arrange(List<Pick> pool) {
        Map<String,Pick[]> candidates=new LinkedHashMap<>();
        for (Pick p : pool) {
            Pick[] choices=candidates.computeIfAbsent(p.role,k->new Pick[5]);
            for (int g=0;g<5;g++)
                if (p.score(g)>(choices[g]==null ? 0 : choices[g].score(g))) choices[g]=p;
        }
        List<Pick[]> columns=new ArrayList<>(candidates.values());
        // One dummy column per slot allows us to leave unsuitable positions vacant.
        int m=columns.size()+SLOTS;
        int[] u=new int[SLOTS+1],v=new int[m+1],row=new int[m+1],link=new int[m+1];
        for (int i=1;i<=SLOTS;i++) {
            int[] best=new int[m+1];
            java.util.Arrays.fill(best,Integer.MAX_VALUE);
            boolean[] visited=new boolean[m+1];
            row[0]=i;
            int j=0;
            do {
                visited[j]=true;
                int r=row[j],g=(r-1)/3,delta=Integer.MAX_VALUE,next=0;
                for (int k=1;k<=m;k++) if (!visited[k]) {
                    Pick p=k<=columns.size() ? columns.get(k-1)[g] : null;
                    int cost=(p==null ? 0 : -p.score(g))-u[r]-v[k];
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
        return result;
    }
}
