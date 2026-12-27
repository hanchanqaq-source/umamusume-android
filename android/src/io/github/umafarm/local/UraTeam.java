package io.github.umafarm.local;

/**
 * Local observations for the 720 x 1280 TW formation screens. The caller checks
 * the page title and action button. No account template or screenshot is needed.
 * Small colour grids live only for this run. Portraits identify artwork, not a
 * unique horse, its inherited factors or its rental cost.
 */
final class UraTeam {
    private UraTeam() {}

    private static int red(int c) {return c>>16&255;}
    private static int green(int c) {return c>>8&255;}
    private static int blue(int c) {return c&255;}
    private static int difference(int a,int b) {
        return Math.max(Math.abs(red(a)-red(b)),Math.max(Math.abs(green(a)-green(b)),
                Math.abs(blue(a)-blue(b))));
    }

    // Two gold annuli separated by a crimson gap. Coordinates are doubled so
    // that each ring is centered between pixels. A single circle must fail.
    static boolean excellent(UraFrame f) {
        int inner=0,gap=0,outer=0,ni=0,ng=0,no=0;
        for(int y=153;y<=192;y+=2) for(int x=528;x<=567;x+=2) {
            int dx=x*2-1095,dy=y*2-345,d=dx*dx+dy*dy;
            int c=f.pixel(x,y),r=red(c),g=green(c),b=blue(c);
            boolean gold=r>224 && g>166 && g-b>12;
            if(d>=14*14 && d<=20*20) {ni++;if(gold)inner++;}
            if(d>=24*24 && d<=28*28) {ng++;if(r>145 && r-g>90 && b<160)gap++;}
            if(d>=32*32 && d<=38*38) {no++;if(gold)outer++;}
        }
        return inner*5>=ni*4 && gap*5>=ng*4 && outer*5>=no*4;
    }

    // Average 2x2 samples. The confirmation screen resizes the same art, so
    // compare corresponding areas and ignore moving highlights and edges.
    private static final int GRID=12;
    private static int[] sample(UraFrame f,int left,int top,int w,int h) {
        int[] out=new int[GRID*GRID];
        int sum=0,squares=0;
        for(int j=0;j<GRID;j++) for(int i=0;i<GRID;i++) {
            int x=left+((2*i+1)*w+GRID)/(2*GRID);
            int y=top+((2*j+1)*h+GRID)/(2*GRID);
            int r=0,g=0,b=0;
            for (int k=0;k<4;k++) {
                int c=f.pixel(x+(k&1),y+(k>>1));
                r+=red(c);g+=green(c);b+=blue(c);
            }
            int l=(r+g+b)/12;
            sum+=l;squares+=l*l;
            out[j*GRID+i]=(r/4<<16)|(g/4<<8)|b/4;
        }
        int n=out.length;
        // Reject empty slots and flat loading placeholders.
        return squares*n-sum*sum>=n*n*16*16 ? out : null;
    }

    private static boolean similar(int[] a,int[] b,int limit) {
        if(a==null || b==null)return false;
        int bad=0;
        for(int i=0;i<a.length;i++) if(difference(a[i],b[i])>55)bad++;
        return 100*bad<=limit*a.length;
    }

    static final class Pair {
        private final int[] first,second;
        private Pair(int[] first,int[] second){this.first=first;this.second=second;}
        boolean same(Pair other) {
            return other!=null && similar(first,other.first,12) && similar(second,other.second,12);
        }
        boolean keeps(Pair other,int slot) {
            return other!=null && (slot==0?similar(first,other.first,12):slot==1 && similar(second,other.second,12));
        }
        boolean shows(int slot,int[] portrait) {
            return slot>=0 && slot<=1 && similar(slot==0?first:second,portrait,24);
        }
        boolean matches(UraFrame f) {
            return similar(first,sample(f,81,564,80,80),26)
                    && similar(second,sample(f,419,562,80,80),26);
        }
    }

    // The score baseline is below the portrait. Match its central area to
    // the new slot only after the individual detail and the selection ring.
    static int[] parentArt(UraFrame f,int x,int scoreY) {
        return sample(f,x-39,scoreY-116,79,79);
    }
    static boolean sameArt(int[] first,int[] second) {return similar(first,second,16);}

    static Pair pair(UraFrame f) {
        int a=f.pixel(38,690),b=f.pixel(377,695);
        if(red(a)>100 || green(a)<130 || blue(a)<204 || red(b)<210 || green(b)>158
                || blue(b)<128 || !excellent(f))return null;
        int[] first=sample(f,63,744,64,64),second=sample(f,403,744,64,64);
        return first==null || second==null ? null : new Pair(first,second);
    }

    // The highlighted dot identifies a saved page, independently of its name.
    static int slot(UraFrame f) {
        int selected=-1;
        for(int i=0;i<11;i++) {
            int c=f.pixel(280+i*16,984);
            if(green(c)>180 && green(c)>red(c)+30 && blue(c)<80) {
                if(selected!=-1)return -1;
                selected=i+1;
            } else if(red(c)<85 || red(c)>155 || green(c)<35 || green(c)>97 || blue(c)>56)
                return -1;
        }
        return selected;
    }

    static boolean deckPage(UraFrame f) {
        // Sample the top of the ribbon above any custom deck name.
        for(int x=145;x<=445;x+=60) {
            int c=f.pixel(x,213);
            if(green(c)<160 || red(c)>128 || blue(c)>128 || Math.abs(red(c)-blue(c))>30)
                return false;
        }
        return slot(f)>0;
    }

    // The final cyan page advertises a rental preset. It can be browsed past
    // but must never be scored or accepted as one of the user's saved decks.
    static boolean presetPage(UraFrame f) {
        if (slot(f)!=11) return false;
        for(int x=145;x<=445;x+=60) {
            int c=f.pixel(x,213);
            if(red(c)>85 || green(c)<155 || blue(c)<200 || blue(c)<green(c)+12) return false;
        }
        return true;
    }

    // The running mascot overlaps the left third of this button. Check
    // three clear patches outside the character, caption and punctuation.
    private static boolean actionTint(int c,boolean enabled) {
        if(enabled)return green(c)>=178 && green(c)-red(c)>38 && blue(c)<40;
        return green(c)>=110 && green(c)<=138 && red(c)>=68 && red(c)<=106 && blue(c)<=21;
    }
    static boolean deckAction(UraFrame f,boolean enabled) {
        return actionTint(f.pixel(465,1059),enabled) && actionTint(f.pixel(460,1082),enabled)
                && actionTint(f.pixel(423,1103),enabled);
    }
    // An empty friend slot has a lime plus on white and a disabled action.
    // Use only to shorten browsing. Never use a missing badge as evidence.
    static boolean emptyFriend(UraFrame f) {
        if(!deckPage(f) || presetPage(f))return false;
        if(!deckAction(f,false))return false;
        for(int i=-15;i<=15;i+=3) {
            for(int axis=0;axis<2;axis++) {
                int c=f.pixel(572+(axis==0?i:0),669+(axis==1?i:0));
                if(green(c)<183 || green(c)-red(c)<30 || red(c)<117 || blue(c)>64)return false;
            }
        }
        for(int i=-24;i<=24;i+=12)for(int j=-24;j<=24;j+=12) {
            if(i==0 || j==0)continue;
            int c=f.pixel(572+i,669+j);
            if(red(c)<222 || green(c)<222 || blue(c)<222)return false;
        }
        return true;
    }

    // The right chevron shifts horizontally. Require both sides of the green
    // outline and the white middle at the same offset before browsing.
    static boolean nextArrow(UraFrame f) {
        if(!deckPage(f) && !presetPage(f))return false;
        // At the rightmost offset the middle row checks pixel 719 including tolerance.
        for(int x=664;x<=683;x++) {
            int matches=0;
            for(int i=0;i<5;i++) {
                int y=552+10*i, left=x+8*Math.min(i,4-i);
                int c=f.pixel(left+9,y);
                if(red(c)>218 && green(c)>218 && blue(c)>218
                        && edge(f,left,y) && edge(f,left+18,y))matches++;
            }
            if(matches>=4)return true;
        }
        return false;
    }
    private static boolean edge(UraFrame f,int x,int y) {
        for(int i=x-2;i<=x+2;i++) {
            int c=f.pixel(i,y);
            if(green(c)>120 && green(c)-red(c)>35 && green(c)-blue(c)>70)return true;
        }
        return false;
    }

    // The legend at the bottom is a live reference for the six corner badges.
    // Compare icon shapes and colours, including types with similar orange fills.
    private static final int[] LEGEND={201,254,307,360,412,465,518};
    private static int[] badge(UraFrame f,int x,int y) {
        int[] p=new int[169];
        int n=0,white=0;
        for(int dy=-12;dy<=12;dy+=2)for(int dx=-12;dx<=12;dx+=2) {
            int c=f.pixel(x+dx,y+dy);
            p[n++]=c;
            if(red(c)>223 && green(c)>223 && blue(c)>223)white++;
        }
        return white>=20 && white<=128 ? p : null;
    }
    private static int type(int[][] legend,int[] card) {
        if(card==null)return -1;
        int found=-1;
        for(int i=0;i<legend.length;i++) {
            if(!similar(card,legend[i],26))continue;
            if(found>=0)return -1;
            found=i;
        }
        return found;
    }

    static final class Deck {
        final int speed,stamina,power,guts,wisdom,friend,group,total,score;
        private final int[] levels,types;
        private final int[][] art;
        private static final int[] FINAL_X={54,162,271,380,488,597};
        private static final int[] FINAL_W={68,69,68,68,69,68};
        private static final int[] FINAL_LEVEL={113,222,331,439,548,656};
        private Deck(int[] counts,int[] types,int[] levels,int[][] art) {
            speed=counts[0];stamina=counts[1];power=counts[2];guts=counts[3];
            wisdom=counts[4];friend=counts[5];group=counts[6];
            this.levels=levels;this.types=types;this.art=art;
            int sum=0;
            for(int level:levels)sum+=level;
            total=sum;
            // Heuristic for the mile parent route. Two speed cards support
            // mile races, stamina covers the mandatory longer goals. This is
            // a fit score, not a prediction of inheritance or race success.
            score=15*Math.min(2,speed)+9*Math.min(2,stamina)+12*Math.min(1,power)
                    +16*Math.min(1,wisdom)+24*total/300;
        }
        boolean suitable() {
            return (total>=280 || hiddenLevels()) && speed>=2 && stamina>=1 && power>=1 && wisdom>=1;
        }
        // Zero means the entire level row was hidden. Never infer Lv50 from a limit break.
        boolean hiddenLevels() {return total==0;}
        int type(int index) {return types[index];}
        int level(int index) {return levels[index];}
        int[] portrait(int index) {return art[index].clone();}
        String summary() {
            return "速"+speed+"耐"+stamina+"力"+power+(guts>0?"根"+guts:"")+"智"+wisdom
                    +(friend>0?"友"+friend:"")+(group>0?"团"+group:"")
                    +(hiddenLevels()?" · 六张满突，等级未显示":" · 总等级 "+total+" · 编成与等级 "+score+"/100");
        }
        boolean same(Deck other) {
            if(other==null || !java.util.Arrays.equals(levels,other.levels)
                    || !java.util.Arrays.equals(types,other.types))return false;
            for(int i=0;i<6;i++)if(!similar(art[i],other.art[i],14))return false;
            return true;
        }
        boolean matches(UraFrame f) throws Exception {
            for(int i=0;i<6;i++) {
                if(!similar(art[i],sample(f,FINAL_X[i],814,FINAL_W[i],71),33))return false;
                // The friend label shortens the borrowed card on the final confirmation.
                int x=FINAL_LEVEL[i],y=i==5?892:907;
                String value=f.text(x-24,y-10,x+21,y+9);
                if(hiddenLevels()) {
                    if(!value.isEmpty() || !fullBreaks(f,i,true))return false;
                } else if(!("Lv"+levels[i]).equalsIgnoreCase(value))return false;
            }
            return true;
        }
    }

    // Some releases hide every Lv label on both pages. Require four distinct
    // filled diamonds per card and a second check after the layout changes.
    private static final int[] FINAL_GEMS={49,158,266,375,484,592};
    private static boolean cyan(int c) {
        return blue(c)>=176 && green(c)>118 && blue(c)-red(c)>55 && green(c)-red(c)>45;
    }
    static boolean fullBreaks(UraFrame f,int index,boolean confirm) {
        if(index<0 || index>=6)return false;
        int x=confirm?FINAL_GEMS[index]:index==5?490:67+212*(index%3);
        int y=confirm?(index==5?890:906):index==5?754:505+274*(index/3);
        int pitch=confirm?11:index==5?19:18;
        int w=confirm?2:3,h=confirm?3:5,rx=confirm?4:7,ry=confirm?5:7;
        for(int i=0;i<4;i++,x+=pitch) {
            int core=0,corners=0;
            for(int j=-h;j<=h;j++)for(int k=-w;k<=w;k++)
                if(cyan(f.pixel(x+k,y+j)))core++;
            for(int j=-ry;j<=ry;j+=2*ry)for(int k=-rx;k<=rx;k+=2*rx)
                if(cyan(f.pixel(x+k,y+j)))corners++;
            if(core<(confirm?29:70) || corners>1)return false;
        }
        return true;
    }

    static Deck deck(UraFrame f) throws Exception {
        if(!deckPage(f))return null;
        int[][] legend=new int[7][],art=new int[6][];
        int[] counts=new int[7],types=new int[6];
        for(int i=0;i<7;i++)legend[i]=badge(f,LEGEND[i],840);
        for(int i=0;i<6;i++) {
            int dx=212*(i%3),dy=274*(i/3);
            int category=type(legend,badge(f,225+dx,284+dy));
            if(category<0)return null;
            types[i]=category;
            counts[category]++;
            art[i]=sample(f,77+dx,311+dy,140,146);
            if(art[i]==null)return null;
        }
        for(int i=0;i<7;i++)if((legend[i]!=null)!=(counts[i]>0))return null;
        int[] levels=new int[6];
        int hidden=0;
        for(int i=0;i<6;i++) {
            int x=132+213*(i%3),y=479+272*(i/3);
            String level=f.text(x,y,x+103,y+39).toUpperCase(java.util.Locale.ROOT);
            if(level.isEmpty() && fullBreaks(f,i,false))hidden++;
            else if(level.matches("LV(?:[1-4][0-9]|50)"))levels[i]=Integer.parseInt(level.substring(2));
            else return null;
        }
        if(hidden!=0 && hidden!=6)return null;
        return new Deck(counts,types,levels,art);
    }
}
