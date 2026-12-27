package io.github.umafarm.local;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Collect complete, double-checked saved decks for this run only. Never issues a game action. */
final class UraDeckPool {
    private final List<UraDeckPlan.Entry> catalogue=new ArrayList<>();
    private final List<SupportPool.Card> manual=new ArrayList<>();
    private final Observed[] pages=new Observed[11];

    private final UraProfile profile;
    private final String[] targets;
    private UraDeckPool(UraProfile profile) {
        this.profile=profile;
        targets=profile.skills.split("、");
    }
    static UraDeckPool from(Context context,UraProfile profile) {
        UraDeckPool pool=new UraDeckPool(profile);
        if(context==null)return pool;
        try {
            File dir=context.getExternalFilesDir(null);
            if(dir!=null)pool.load(new File(dir,"ura-cards.tsv"));
        } catch(IOException | RuntimeException invalid) {pool.catalogue.clear();}
        try {
            String text=context.getSharedPreferences("support_pool",0).getString("cards","[]");
            JSONArray rows=new JSONArray(text);
            if(rows.length()>1500)return pool;
            for(int i=0;i<rows.length();i++) {
                JSONArray row=rows.getJSONArray(i);
                String name=row.getString(0).trim();
                int type=row.getInt(1),limit=row.getInt(2);
                if(name.isEmpty() || name.length()>80 || name.matches("(?s).*\\p{Cc}.*") ||
                        type<0 || type>=SupportPool.TYPES.length || limit<0 || limit>4) continue;
                pool.manual.add(new SupportPool.Card(name,type,limit,row.getBoolean(3)));
            }
        } catch(JSONException | RuntimeException invalid) {pool.manual.clear();}
        return pool;
    }

    private void load(File file) throws IOException {
        if(!file.isFile() || file.length()>1800000)return;
        Set<Integer> ids=new HashSet<>();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(
                new FileInputStream(file),StandardCharsets.UTF_8))) {
            if(!"URA-CARDS-1".equals(in.readLine()))return;
            String line;
            while((line=in.readLine())!=null) {
                UraDeckPlan.Entry entry=new UraDeckPlan.Entry(line,targets);
                if(!ids.add(entry.id) || ids.size()>1500)throw new IOException("Invalid card references");
                catalogue.add(entry);
            }
        }
    }

    private final class Observed {
        final UraTeam.Deck deck;
        final List<UraDeckPlan.Card> identified=new ArrayList<>();
        final String labels;
        final boolean valid;
        final int mask;
        Observed(UraTeam.Deck deck) {
            this.deck=deck;
            int sources=0;
            boolean unique=true;
            Set<String> names=new HashSet<>();
            List<String> cards=new ArrayList<>();
            for(int i=0;i<6;i++) {
                UraDeckPlan.Entry entry=UraDeckPlan.match(catalogue,deck.type(i),deck.portrait(i));
                if(entry==null) {
                    cards.add((i==5?"借":"")+SupportPool.TYPES[deck.type(i)]
                            +(deck.hiddenLevels()?" 满突":" Lv"+deck.level(i))+"（待核卡名）");
                    continue;
                }
                String name=UraProfile.roleKey(entry.name);
                if(!names.add(name) || profile.sameRole(name))unique=false;
                UraDeckPlan.Card card=new UraDeckPlan.Card(entry,deck.level(i),i==5);
                identified.add(card);
                sources|=entry.mask;
                cards.add(card.label());
            }
            labels=String.join("、",cards);
            mask=sources;
            // Without numerical levels, accept only an exact, unambiguous
            // six-card SSR match against this installation's local catalogue.
            if(deck.hiddenLevels()) {
                if(identified.size()!=6)unique=false;
                for(UraDeckPlan.Card card:identified)if(card.entry.id/10000!=3)unique=false;
            }
            valid=unique;
        }
        int quality(){return UraDeckPlan.quality(mask,deck.total);}
    }

    void observe(int slot,UraTeam.Deck deck) {
        if(slot>=1 && slot<=pages.length && deck!=null)pages[slot-1]=new Observed(deck);
    }

    private Observed find(UraTeam.Deck deck) {
        if(deck==null)return null;
        for(Observed page:pages)if(page!=null && page.deck==deck)return page;
        for(Observed page:pages)if(page!=null && page.deck.same(deck))return page;
        return null;
    }

    boolean better(UraTeam.Deck team,UraTeam.Deck best) {
        Observed current=find(team),prior=find(best);
        if(current==null || !current.valid || !team.suitable())return false;
        if(prior==null || !prior.valid || !best.suitable())return true;
        // Prefer two stamina cards for the primary target before comparing hints and levels.
        if(team.hiddenLevels()!=best.hiddenLevels())return !team.hiddenLevels();
        if(team.stamina!=best.stamina)return team.stamina>best.stamina;
        if(current.quality()!=prior.quality())return current.quality()>prior.quality();
        return team.total>best.total;
    }

    boolean perfect(UraTeam.Deck team) {
        Observed current=find(team);
        return current!=null && current.valid && team.suitable() && team.stamina==2 && team.total==300 &&
                current.identified.size()==6 && current.mask==UraDeckPlan.ALL_HINTS;
    }

    // Manual entries have no edition numbers. Show a separate type/limit draft only.
    private String manualDraft() {
        if(manual.isEmpty())return "";
        SupportPool.Card[] draft=SupportPool.recommend(manual,profile.name,UraDeckPlan.TYPES,"");
        List<String> labels=new ArrayList<>();
        for(SupportPool.Card card:draft)
            if(card!=null)labels.add((card.borrowed?"借":"")+card.name+" "+card.limit+"突");
        return "\n手填试配 "+labels.size()+"/6，需核对卡版和借位 · "+String.join("、",labels);
    }

    String summary(UraTeam.Deck team) {
        Observed current=find(team);
        if(current==null)return "牌组待核对";
        List<UraDeckPlan.Card> available=new ArrayList<>();
        int checked=0;
        for(Observed page:pages)if(page!=null && page.valid) {
            checked++;available.addAll(page.identified);
        }
        UraDeckPlan.Mix mix=UraDeckPlan.recommend(available,profile);
        String comparison;
        if(team.hiddenLevels())comparison="仅按核实的完整牌组比较，未用突破数推算等级";
        else if(mix==null)comparison="已核卡名不足以另配两速两耐一力一智";
        else if(team.stamina<2 || mix.quality()>current.quality())
            comparison="跨组试配，未改原牌组 · "+mix.labels()+"\n试配技能来源 · "+UraDeckPlan.hints(mix.mask,targets);
        else comparison="按已核卡面试配，沿用整套";
        return team.summary()+" · 已核完整牌组 "+checked+" 套\n卡名 "+current.identified.size()+"/6 · "+
                current.labels+"\n按卡号和攻略估计 · 前列 "+Integer.bitCount(current.mask&15)+"/4 · "+profile.distance+" "+
                Integer.bitCount(current.mask&48)+"/2 · 通用 "+Integer.bitCount(current.mask&448)+
                "/3\n可能提供 · "+UraDeckPlan.hints(current.mask,targets)+
                "\n"+comparison+manualDraft();
    }
}
