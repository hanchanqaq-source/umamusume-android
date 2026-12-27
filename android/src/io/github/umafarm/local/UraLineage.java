package io.github.umafarm.local;

/** Read-only blue factors on one side of the inheritance formation.
 * Never use the family sum as evidence of a particular runner or to change a slot. */
final class UraLineage {
    interface Pixel { int at(int x,int y); }
    interface Attribute { String at(int x,boolean alternate) throws Exception; }
    private static final int[] CENTER={64,174,268};
    private static final int[][] STARS={{54,63,72},{165,173,180},{260,267,275}};
    final String body,family;
    private UraLineage(String body,String family) {this.body=body;this.family=family;}

    // Empty stars have their own silver fill. An obscured star is never a zero.
    private static int count(Pixel image,int offset,int[] centers) {
        int total=0;
        boolean empty=false;
        for(int x:centers) {
            int gold=0,silver=0;
            for(int i=x+offset-1;i<=x+offset+1;i++)for(int y=832;y<=834;y++) {
                int c=image.at(i,y);
                if((c>>>24)!=255)return 0;
                int r=c>>16&255,g=c>>8&255,b=c&255;
                if(r>224 && g>164 && b<86)gold++;
                if(r>=190 && r<249 && Math.abs(r-g)<22 && Math.abs(g-b)<22)silver++;
            }
            if(gold>=7 && !empty)total++;
            else if(silver>=7)empty=true;
            else return 0;
        }
        return total;
    }

    static UraLineage read(int side,Pixel pixels,Attribute text) throws Exception {
        if(side<0 || side>1 || pixels==null || text==null)return null;
        int offset=340*side;
        BlueFactors own=null,all=new BlueFactors();
        all.values=new int[5];
        for(int i=0;i<3;i++) {
            int stars=count(pixels,offset,STARS[i]);
            if(stars==0)break;
            int center=offset+CENTER[i];
            String name=text.at(center,false);
            if(name==null || !name.matches("速度|持久力|力量|意志力|智力") ||
                    !name.equals(text.at(center,true)))break;
            BlueFactors value=BlueFactors.parse(stars+name);
            if(value==null || value.values==null)break;
            if(i==0)own=value;
            for(int j=0;j<5;j++)all.values[j]+=value.values[j];
            all.total+=stars;
            if(i==2 && BlueFactors.valid(own,all))return new UraLineage(own.label(),all.label());
        }
        return own==null?null:new UraLineage(own.label(),"");
    }
    static String describe(UraLineage line) {
        if(line==null)return "本体和家系待核对";
        return "本体 "+line.body+"，"+(line.family.isEmpty()?"家系待核对":"含祖辈 "+line.family);
    }
}
