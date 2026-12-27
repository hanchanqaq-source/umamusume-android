package io.github.umafarm.local;

/** Compare to the selected row, never to another row with a similar price.
 * The minus button changes from grey to white with a brown dash in the centre. */
final class UraSkillReceipt {
    private UraSkillReceipt() {}
    // The hint badge directly above a price can leave the taller reader
    // empty. Never strip symbols, concatenate digits or override a conflict.
    static int price(String wide,String caption,String compact,String repeated) {
        if(caption==null || !caption.matches("[1-9][0-9]{1,2}"))return -1;
        if(caption.equals(wide) || "".equals(wide) && caption.equals(compact) && caption.equals(repeated))
            return Integer.parseInt(caption);
        return -1;
    }
    static boolean delta(int before,int after,int price) {
        return price>0 && before>=price && after>=0 && before-after==price;
    }
    // The small terminal circle may be absent from one reading. Require
    // agreement from another crop. Never accept ◎, ×, O or 0 as a circle.
    static boolean circleVariant(String listed,String current,String second) {
        if(listed==null || current==null || second==null)return false;
        String base=listed.replaceFirst("[○〇◯]$","");
        if(!base.matches("[一-鿿]{2,16}"))return false;
        return current.replaceFirst("[○〇◯]$","").equals(base) &&
                second.replaceFirst("[○〇◯]$","").equals(base);
    }
    static boolean same(String expected,String read) {
        if(expected==null || expected.length()<2 || read==null)return false;
        if(expected.equals(read))return true;
        // PP-OCR sometimes emits a letter for the skill's final circle.
        // These aliases are only accepted on an already marked row.
        return expected.length()>=3 && (read.equals(expected+"O") || read.equals(expected+"0"));
    }
    static boolean secondRead(String expected,String a,String b,String c,boolean marked,
            int light,int total,boolean plusEnabled) {
        if(!marked || plusEnabled || total<12 || light>total || light*3<total*2)return false;
        int n=(same(expected,a)?1:0)+(same(expected,b)?1:0)+(same(expected,c)?1:0);
        return n>=2;
    }
}
