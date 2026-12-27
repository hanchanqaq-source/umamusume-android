package io.github.umafarm.local;

import android.graphics.Bitmap;

import static io.github.umafarm.local.DailyChecklist.*;

/** Recognize the selected home tab, not the animated middle of the lobby. */
final class DailyHome {
    private static boolean tone(Bitmap b,int x,int y,int red,int green,int blue) {
        int c=b.getPixel(x,y);
        return Math.abs(((c>>>16)&255)-red)<24 && Math.abs(((c>>>8)&255)-green)<24 && Math.abs((c&255)-blue)<24;
    }
    static int[] raceTab(Bitmap b,Ocr o,int job) throws Exception {
        if ((job==ARENA || job==RACE || job==LEGEND) && tone(b,580,1250,239,238,241) &&
                (tone(b,506,1255,155,155,174) ||
                DailyNavigation.raceLabel(b::getPixel,(x,y,r,h)->o.readCaption(b,x,y,r,h)))) return new int[]{525,1220};
        return null;
    }
    static boolean savedTag(Bitmap b) {
        return b.getWidth()==720 && b.getHeight()==1280 &&
                tone(b,439,978,255,50,118) && tone(b,450,991,255,50,118) &&
                tone(b,653,977,255,50,118) && tone(b,655,990,255,50,118);
    }
    static boolean lobby(Bitmap b,Ocr o) throws Exception {
        if (b.getWidth()!=720 || b.getHeight()!=1280 || !tone(b,271,1246,47,172,245) ||
                !tone(b,422,1251,36,164,248) || !tone(b,618,70,133,208,9)) return false;
        // The saved runner moves the text to the right of her thumbnail.
        if (!"故事".equals(o.readEvent(b,138,1229,237,1269)) ||
                !("培育".equals(o.readEvent(b,475,1066,606,1134)) ||
                        savedTag(b) && "培育".equals(o.readEvent(b,532,1067,682,1131)))) return false;
        // Some festive badges overlap a side label. Require one complete end label,
        // with the opposite end independently verified as an inactive tab.
        return tone(b,28,1255,227,223,227) && tone(b,592,1255,227,223,230) &&
                (o.readEvent(b,2,1242,125,1266).matches("[編编][組组][強强]化") ||
                 o.readEvent(b,623,1238,682,1269).matches("[轉转]蛋"));
    }
    static int[] locate(Bitmap b,Ocr o,int job,boolean mail) throws Exception {
        if (!lobby(b,o)) return null;
        if (job==SHOP) {
            boolean standard=tone(b,230,1080,119,57,27) && tone(b,240,1095,230,230,230)
                    && tone(b,230,1099,255,255,255);
            if (!standard && !DailyNavigation.festivalCart(b::getPixel)) return null;
            if ("限定".equals(o.readCaption(b,214,1031,278,1067)) &&
                    "限定".equals(o.readCaption(b,214,1034,272,1062))) return new int[]{242,1095};
            // No confirmed badge. Defer only for this session, as another sale can open later.
            return new int[]{0,0};
        }
        if (job==CLUB && tone(b,42,1086,121,62,30) && tone(b,66,1072,249,159,16)) return new int[]{65,1090};
        if (job!=REWARD && job!=EVENT) return raceTab(b,o,job);
        if (mail && tone(b,647,909,223,101,126) && tone(b,628,916,254,254,254)) return new int[]{651,917};
        if (!mail && tone(b,653,819,255,255,255) && tone(b,651,826,255,255,255)) return new int[]{653,826};
        return null;
    }
}
