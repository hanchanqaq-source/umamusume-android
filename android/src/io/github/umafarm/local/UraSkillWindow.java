package io.github.umafarm.local;

/** Match the on-screen goal as well as its date. This authorizes a read-only
 * opening of the list. It never authorizes paying points or confirming a race. */
final class UraSkillWindow {
    private UraSkillWindow() {}

    private static String key(String value) {
        if(value==null)return "";
        return SkillGroups.key(value).replace(" ","").replace('經','经').replace('級','级')
                .replace('優','优').replace('駿','骏').replace('櫻','樱').replace('奧','奥');
    }
    static boolean date(UraProfile p,String calendar) {
        String day=key(calendar);
        if(p==UraProfile.OGURI)return day.equals("经典级4月后半");
        if(p==UraProfile.SCARLET && day.equals("经典级3月后半"))return true;
        return p!=null && (day.equals("经典级5月前半") || day.equals("经典级10月前半"));
    }
    static String match(UraProfile p,String calendar,String target) {
        if(!date(p,calendar))return "";
        String day=key(calendar),race=key(target);
        if(p==UraProfile.OGURI)return race.contains("NHK")?"NHK 一哩赛":"";
        if(day.equals("经典级3月后半"))return race.contains("樱花赏")?"樱花赏":"";
        if(day.equals("经典级5月前半")) {
            if(race.contains("日本打比") || race.contains("东京优骏"))return "日本打比";
            if(race.contains("奥克斯"))return "奥克斯";
        }
        return day.equals("经典级10月前半") && race.contains("菊花赏")?"菊花赏":"";
    }
}
