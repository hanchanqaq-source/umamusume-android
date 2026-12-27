package io.github.umafarm.local;

/**
 * One exact edition per route. The growth bonuses are for explanation only:
 * turn previews already include them. Never multiply a displayed gain twice.
 */
enum UraProfile {
    OGURI("100601","小栗帽","星光躍動",2,"速度 +20% · 力量 +10%",1100,1100,900,400,1100),
    SCARLET("100901","大和赤驥","蒼藍巔峰",4,"速度 +10% · 毅力 +20%",1100,1100,950,450,1000),
    SPECIAL("100101","特別週","特別夢想家",4,"耐力 +20% · 智力 +10%",1100,1150,900,400,1050),
    TOP_GUN("102401","重砲","急飛☆區域",8,"耐力 +20% · 毅力 +10%",1050,1200,900,450,1000),
    MCQUEEN("101302","目白麥昆","空之盡頭",8,"耐力、力量、智力各 +10%",1050,1200,950,400,1000),
    AIR_GROOVE("101801","氣槽","女帝之路",4,"速度 +10% · 力量 +20%",1100,1100,1000,400,1000),
    TACHYON("103201","愛麗速子","tach-nology",4,"速度 +20% · 毅力 +10%",1150,1100,900,450,1000);

    final String id,name,outfit,bonus,distance,skills;
    final int mask;
    private final int[] goals;

    UraProfile(String id,String name,String outfit,int mask,String bonus,int... goals) {
        this.id=id;this.name=name;this.outfit=outfit;this.mask=mask;this.bonus=bonus;
        this.goals=goals;
        distance=mask==2?"一哩":mask==4?"中距离":"长距离";
        skills=SkillPlan.recommended(1,mask);
    }
    String label() {return name+"［"+outfit+"］";}
    String historyKey() {return "normal_ura_"+id;}
    UraPolicy automatic(String[] recent) {
        return automatic(recent,UraScenario.NORMAL);
    }
    UraPolicy automatic(String[] recent,UraScenario scenario) {
        return UraPolicy.automatic(recent,scenario).withGoals(goals,0);
    }
    static UraProfile find(String id) {
        for(UraProfile p:values())if(p.id.equals(id))return p;
        return null;
    }
    // In older versions Oguri was the only possible entry. Unknown new IDs must never
    // be silently changed into an authorised Oguri run.
    static UraProfile legacy(String id) {return id==null?OGURI:find(id);}

    static String roleKey(String role) {
        return ParentPair.key(role).replace('駒','驹').replace('雲','云')
                .replace('驥','骥').replace('週','周').replace('別','别').replace('砲','炮')
                .replace('氣','气').replace('愛','爱').replace('麗','丽');
    }
    boolean sameRole(String role) {return roleKey(name).equals(roleKey(role));}
    boolean matches(String runner,String costume) {
        return name.equals(runner) && ("["+outfit+"]").equals(costume);
    }
}
