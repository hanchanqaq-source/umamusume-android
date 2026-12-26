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
    private final Map<String,String> gameMarks=new HashMap<>();

    static HallBook load(java.io.File dir) throws IOException {
        java.io.File file=dir==null ? null : new java.io.File(dir,"hall.tsv");
        if(file==null || !file.isFile())return new HallBook();
        if(file.length()>2500000)throw new IOException();
        try (Reader input=new java.io.InputStreamReader(new java.io.FileInputStream(file),"UTF-8")) {
            HallBook book=read(input);
            java.io.File marks=new java.io.File(dir,"hall-marks.tsv");
            if (marks.isFile() && marks.length()<250000) {
                try (BufferedReader rows=new BufferedReader(new java.io.InputStreamReader(
                        new java.io.FileInputStream(marks),"UTF-8"))) {
                    String line;
                    while ((line=rows.readLine())!=null) {
                        String[] f=line.split("\t",-1);
                        if (f.length==4 && f[3].matches("[\\p{L}]{1,8}"))
                            book.gameMarks.put(f[0]+"\t"+f[1]+"\t"+f[2],f[3]);
                    }
                } catch (IOException unavailable) {book.gameMarks.clear();}
            }
            return book;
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

    String mark(ArenaLineup.Pick p) {
        String label=gameMarks.get(p.serial+"\t"+p.name+"\t"+p.rating);
        for (Entry e:entries) if (e.race==p || e.id.equals(p.serial)) {
            return "已有标记".equals(e.mark) && label!=null ? "原标记 · "+label : e.mark;
        }
        return "待核对";
    }

    // Local overrides are keyed to the exact trained version, never just the role or grid position.
    static String raceKey(ArenaLineup.Pick p) {
        return p.serial+"\t"+p.name+"\t"+p.rating+"\t"+p.stats;
    }
    List<ArenaLineup.Pick> competition(String manual,Map<String,?> overrides) {
        List<ArenaLineup.Pick> pool=competition(manual);
        for (int i=0;i<entries.size();i++) {
            ArenaLineup.Pick p=entries.get(i).race;
            Object tag=overrides.get(raceKey(p));
            if (!(tag instanceof String) || !((String)tag).matches("[34]:[0-4]")) continue;
            int g=((String)tag).charAt(2)-'0';
            if (p.score(g)>0) pool.set(i,p.tagged(((String)tag).charAt(0)-'0',g));
        }
        return pool;
    }

    // A colour or a favourite alone cannot identify a race role. Use a unique matching entry.
    List<ArenaLineup.Pick> competition(String manual) {
        List<ArenaLineup.Pick> pool=pool();
        if (manual==null || manual.trim().isEmpty()) return pool;
        String[] rows=manual.split("\\r\\n|\\r|\\n");
        for (StableFilter.Row row:StableFilter.review(manual,"集中力",1,0).rows) {
            if (row.raceIcon<0) continue;
            String[] f=java.text.Normalizer.normalize(rows[row.line-1],java.text.Normalizer.Form.NFKC).split("\\|",-1);
            String id=f[0].trim(),name=ParentPair.key(f[1]);
            for (int i=0;i<entries.size();i++) {
                Entry e=entries.get(i);
                if (!e.id.equals(id) || !(name.equals(ParentPair.key(e.name)) ||
                        name.equals(ParentPair.key(e.name+" · "+e.race.rating)))) continue;
                int group=-1;
                if (f.length==8) {
                    String note=ParentPair.key(f[7]);
                    if (note.contains("沙地") || note.contains("泥地")) group=4;
                    else for (int g=0;g<4;g++) if (note.contains(ArenaLineup.GROUPS[g])) {
                        if (group>=0) {group=-2;break;}
                        group=g;
                    }
                    if (group==-2) break;
                }
                pool.set(i,e.race.tagged(row.raceIcon,group));
                break;
            }
        }
        return pool;
    }

    StableFilter.Report rank(String manual,int style,String targets,int attribute) {
        return rank(manual,style,targets,attribute,new ArenaLineup.Pick[0]);
    }

    StableFilter.Report rank(String manual,int style,String targets,int attribute,ArenaLineup.Pick[] picks) {
        return rank(manual,style,targets,attribute,picks,null);
    }

    StableFilter.Report rank(String manual,int style,String targets,int attribute,ArenaLineup.Pick[] picks,
                             RegisteredTeam registered) {
        return rank(manual,style,targets,attribute,picks,registered,competition(manual));
    }

    StableFilter.Report rank(String manual,int style,String targets,int attribute,ArenaLineup.Pick[] picks,
                             RegisteredTeam registered,List<ArenaLineup.Pick> roster) {
        Map<String,String> tags=new HashMap<>();
        for (ArenaLineup.Pick p:roster) if (p.raceIcon>=0)
            tags.put(p.serial,(p.raceIcon==3?"大赛主力":"大赛替补")+(p.group>=0?" · "+ArenaLineup.GROUPS[p.group]:""));
        StringBuilder rows=new StringBuilder();
        Set<Integer> protectedLines=new HashSet<>();
        Map<String,String> lineup=new HashMap<>();
        for (int i=0;i<picks.length;i++) if (picks[i]!=null)
            lineup.put(picks[i].serial,"竞技场"+(i%3==0?"王牌":"首发")+" · "+ArenaLineup.GROUPS[i/3]+
                    " · "+SkillGroups.NAMES[picks[i].style()]);
        for (int i=0;i<entries.size();i++) {
            Entry e=entries.get(i);
            rows.append(e.row()).append('\n');
            if (!"无标记".equals(e.mark) || lineup.containsKey(e.id) || tags.containsKey(e.id) ||
                    registered!=null && registered.find(e.id)!=null) protectedLines.add(i+1);
        }
        rows.append(manual);
        StableFilter.Report result=StableFilter.automatic(rows.toString(),style,targets,attribute,protectedLines);
        for (StableFilter.Row row:result.rows) if (row.line<=entries.size()) {
            Entry e=entries.get(row.line-1);
            row.reason=(lineup.containsKey(e.id) ? "本机建议 · "+lineup.get(e.id)+"\n" : "")+
                    mark(e.race)+" · "+(e.family.isEmpty() ? "因子待核对" : "已识别因子 "+e.family)+"\n"+row.reason;
            RegisteredTeam.Slot active=registered==null?null:registered.find(e.id);
            if (tags.containsKey(e.id)) row.reason=tags.get(e.id)+"\n"+row.reason;
            if (active!=null) row.reason=(active.candidates.size()==1?"登记在队":"同衣装待核对")+
                    " · "+ArenaLineup.GROUPS[active.index/3]+" · "+active.style+"\n"+row.reason;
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
