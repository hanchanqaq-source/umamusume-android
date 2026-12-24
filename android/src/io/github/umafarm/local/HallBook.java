package io.github.umafarm.local;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.*;

/** A local snapshot of graduated runners. Skill factors and learned skills never share a column. */
final class HallBook {
    static final class Entry {
        final String id,name,role,body,family,mark;
        final ArenaLineup.Pick race;
        final Set<String> white;
        Entry(String[] x) {
            if (x.length!=10 || !x[0].matches("[0-9]{3,4}") || !x[3].matches("[1-9][0-9]{2,5}")
                    || !x[4].matches("[SABCDEFG]{10}") || !x[9].matches("已有标记|无标记|待核对"))
                throw new IllegalArgumentException();
            for (String field:x) if (field.length()>1024 || field.matches(".*[|\\p{C}�].*"))
                throw new IllegalArgumentException();
            if (x[1].isEmpty() || x[2].isEmpty() || x[1].length()>40 || x[2].length()>48)
                throw new IllegalArgumentException();
            id="殿堂"+x[0];role=x[1];name=RunnerNames.display(role,x[2],"");
            race=new ArenaLineup.Pick(role,name,x[4],0,Integer.parseInt(x[3]),id,x[5]);
            body=x[6];family=x[7];mark=x[9];
            if ((!body.isEmpty() || !family.isEmpty()) &&
                    !BlueFactors.valid(BlueFactors.parse(body),BlueFactors.parse(family)))
                throw new IllegalArgumentException();
            white=SkillPlan.parse(x[8]).keySet();
        }
        String row() {
            String label=id+"|"+name+" · "+race.rating+"|";
            if (family.isEmpty()) return label+"||||待核对";
            return label+body+"|"+family+"|"+white.size()+"|"+(white.isEmpty()?"无":String.join("、",white));
        }
    }

    final List<Entry> entries=new ArrayList<>();

    static HallBook load(java.io.File dir) throws IOException {
        java.io.File file=dir==null ? null : new java.io.File(dir,"hall.tsv");
        if(file==null || !file.isFile())return new HallBook();
        if(file.length()>2500000)throw new IOException();
        try (Reader input=new java.io.InputStreamReader(new java.io.FileInputStream(file),"UTF-8")) {
            return read(input);
        }
    }
    static HallBook read(Reader input) throws IOException {
        HallBook book=new HallBook();
        BufferedReader reader=new BufferedReader(input);
        Set<String> ids=new HashSet<>();
        for (String line;(line=reader.readLine())!=null;) {
            if (line.isEmpty()) continue;
            Entry e=new Entry(line.split("\t",-1));
            if (!ids.add(e.id) || ids.size()>1000) throw new IllegalArgumentException();
            book.entries.add(e);
        }
        return book;
    }

    List<ArenaLineup.Pick> pool() {
        List<ArenaLineup.Pick> result=new ArrayList<>();
        for (Entry e:entries) result.add(e.race);
        return result;
    }

    StableFilter.Report rank(String manual,int style,String targets,int attribute) {
        StringBuilder rows=new StringBuilder();
        Set<Integer> protectedLines=new HashSet<>();
        for (int i=0;i<entries.size();i++) {
            Entry e=entries.get(i);
            rows.append(e.row()).append('\n');
            if (!"无标记".equals(e.mark)) protectedLines.add(i+1);
        }
        rows.append(manual);
        StableFilter.Report result=StableFilter.automatic(rows.toString(),style,targets,attribute,protectedLines);
        for (StableFilter.Row row:result.rows) if (row.line<=entries.size()) {
            Entry e=entries.get(row.line-1);
            row.reason=e.mark+" · "+(e.family.isEmpty() ? "因子待核对" : "已识别因子 "+e.family)+"\n"+row.reason;
            row.snapshot=true;
        }
        return result;
    }

    // Only a fallback when no manual pair exists. Never invent wins, affinity or a red factor.
    String parents(String runner,String wanted,int style,int attribute) {
        if (runner.isEmpty()) return "";
        Set<String> targets=SkillPlan.parse(wanted).keySet();
        List<Entry> pool=new ArrayList<>();
        for (Entry e:entries)
            if (!e.family.isEmpty() && !ParentPair.key(e.role).equals(ParentPair.key(runner))) pool.add(e);
        int best=-1;
        String answer="";
        Map<Entry,Set<String>> hits=new HashMap<>();
        Map<Entry,Integer> blue=new HashMap<>();
        for (Entry e:pool) {
            Set<String> h=new HashSet<>(e.white);
            h.retainAll(targets);
            hits.put(e,h);
            BlueFactors f=BlueFactors.parse(e.family);
            blue.put(e,attribute>=0 && attribute<5 && f.values!=null ? f.values[attribute] : f.total);
        }
        for (int i=0;i<pool.size();i++) for (int j=0;j<i;j++) {
            Entry a=pool.get(i), b=pool.get(j);
            if (a.role.equals(b.role)) continue;
            Set<String> combined=new HashSet<>(hits.get(a));
            combined.addAll(hits.get(b));
            int skills=SkillGroups.coverage(combined,style);
            int stars=blue.get(a)+blue.get(b);
            int score=skills*100+stars;
            if (score>best) {
                best=score;
                answer=a.id+" "+a.role+" ＋ "+b.id+" "+b.role+"\n覆盖 "+skills+" 种技能 · 两家蓝星 "+stars+" · 相性待核对";
            }
        }
        return answer;
    }
}
