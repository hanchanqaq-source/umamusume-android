package io.github.umafarm.local;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Read-only fact index. No path from a record to a tap or to a rule. */
final class ReferenceIndex {
    static final String[] KINDS = {"角色事件","支援事件","剧本与通用","技能","支援卡"};
    static final class Item {
        final String kind, name, scope, body;
        private final String key;
        Item(String kind,String name,String scope,String body) {
            this.kind=kind;
            this.name=name;
            this.scope=scope;
            this.body=body;
            key=normalized(name + " " + scope + " " + body);
        }
        String title() { return name + "\n" + scope; }
    }

    final List<Item> all = new ArrayList<>();
    final int[] counts = new int[KINDS.length];

    private static String normalized(String s) {
        return SkillGroups.key(s.toLowerCase(Locale.ROOT)).replace('駒','驹').replace('櫻','樱')
                .replace('傳','传').replace('幹','干').replace('學','学').replace('繼','继').replace('葉','叶');
    }

    static ReferenceIndex read(Reader input) throws IOException {
        ReferenceIndex index = new ReferenceIndex();
        BufferedReader in = new BufferedReader(input);
        for (String line; (line=in.readLine())!=null;) {
            if (line.length()>2400 || index.all.size()>=30000) throw new IOException("索引过大");
            String[] columns = line.split("\t",-1);
            if (columns.length!=4) throw new IOException("索引格式错误");
            for (String part : columns) if (part.trim().isEmpty()) throw new IOException("索引缺字段");
            int k = java.util.Arrays.asList(KINDS).indexOf(columns[0]);
            if (k<0) throw new IOException("索引类别无效");
            index.all.add(new Item(columns[0],columns[1],columns[2],columns[3]));
            index.counts[k]++;
        }
        return index;
    }

    List<Item> find(String query, int kind) {
        List<Item> matches = new ArrayList<>(), exact = new ArrayList<>();
        String key=normalized(query);
        String[] parts=key.split("[\\s　]+");
        outer: for (Item row : all) {
            if (kind>=0 && !row.kind.equals(KINDS[kind])) continue;
            for (String p : parts) if (!row.key.contains(p)) continue outer;
            if (!key.isEmpty() && normalized(row.name).equals(key)) exact.add(row);
            else matches.add(row);
        }
        exact.addAll(matches);
        return exact;
    }
}
