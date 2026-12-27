package io.github.umafarm.local;

/** A scenario belongs to one run and one history stream. A page number can only
 * navigate the carousel. It is never sufficient to authorize the TP action. */
enum UraScenario {
    NORMAL("normal_ura","普通 URA",1,"新設立!URA決勝系列賽"),
    MECHA("mecha","机械",9,"奔跑吧!機械賽馬娘");

    final String id,label,title;
    final int page;
    UraScenario(String id,String label,int page,String title) {
        this.id=id;
        this.label=label;
        this.page=page;
        this.title=title;
    }
    static UraScenario legacy(String id) {
        if(id==null)return NORMAL;
        for(UraScenario s:values())if(s.id.equals(id))return s;
        return null;
    }
    static String display(UraScenario s) {
        return s==null?"剧本待核对":s.label;
    }
    // Plausibility bound for screen readings and historical samples.
    // It does not change the user's target or the game's attribute cap.
    static int statLimit(UraScenario s) {return s==MECHA?1800:1700;}
    boolean matches(String text) {
        return title.equals(text);
    }

    // Only the mechanical confirmation uses this second line. Both lines
    // must be present. OCR can render each horizontal rule as a CJK one.
    String confirmedTitle(String first,String subtitle) {
        if(!matches(first))return "";
        if(this==NORMAL)return subtitle==null || subtitle.isEmpty()?title:"";
        return subtitle!=null && subtitle.matches("[一—－ー-]連結夢想的發明[一—－ー-]")?title:"";
    }

    // 0 means unverified, a positive value is the current page.
    int pageNumber(String counter) {
        if(counter==null || !counter.matches("[1-9][0-9]?/[1-9][0-9]?"))return 0;
        int sep=counter.indexOf('/');
        int current=Integer.parseInt(counter.substring(0,sep));
        int total=Integer.parseInt(counter.substring(sep+1));
        if(total<page || total>24 || current>total)return 0;
        return current;
    }
    String samples(UraProfile profile) {
        return id+"_"+profile.id+"_samples";
    }
}
