package io.github.umafarm.local;

/** Compile separately with the real UraTeam. No bitmap, OCR, or game assets. */
final class UraFrame {
    int slot=11, extra=-1, ribbon=0x29c4e7, offset=670;
    boolean broken, arrow=true;
    int[] marks;

    int pixel(int x,int y) {
        if (x<0 || x>=720 || y<0 || y>=1280) throw new AssertionError("outside frame");
        if (marks!=null) return marks[y*720+x];
        if (y==213) return broken && x==265 ? 0 : ribbon;
        if (y==984 && (x-280)%16==0) {
            int index=(x-280)/16+1;
            return index==slot || index==extra ? 0x9bde18 : 0x794016;
        }
        if (arrow && y>=552 && y<=592 && (y-552)%10==0) {
            int row=(y-552)/10;
            int dx=x-offset-8*Math.min(row,4-row);
            if (dx==0 || dx==18) return 0x69b000;
            if (dx>0 && dx<18) return 0xffffff;
        }
        return 0;
    }
    String text(int l,int t,int r,int b) {throw new AssertionError("preset cannot request card data");}
}

final class UraDeckPageTest {
    static void expect(boolean condition) {
        if (!condition) throw new AssertionError();
    }
    public static void main(String[] args) throws Exception {
        UraFrame f=new UraFrame();
        for (int i=1;i<=11;i++) {
            f.slot=i;
            f.ribbon=0x4ac84a;
            expect(UraTeam.slot(f)==i && UraTeam.deckPage(f) && !UraTeam.presetPage(f));
            expect(UraTeam.nextArrow(f));
            f.ribbon=0x29c4e7;
            expect(!UraTeam.deckPage(f) && UraTeam.deck(f)==null);
            expect(UraTeam.presetPage(f)==(i==11) && UraTeam.nextArrow(f)==(i==11));
        }
        for (int x=664;x<=683;x++) {
            f.offset=x;
            expect(UraTeam.nextArrow(f));
        }
        f.arrow=false;
        expect(UraTeam.presetPage(f) && !UraTeam.nextArrow(f));
        f.arrow=true;
        f.extra=10;
        expect(UraTeam.slot(f)<0 && !UraTeam.nextArrow(f));
        f.extra=-1;
        f.broken=true;
        expect(!UraTeam.presetPage(f) && !UraTeam.nextArrow(f));
        f.broken=false;
        f.slot=-1;
        expect(UraTeam.slot(f)<0 && !UraTeam.nextArrow(f));
        gems(f,false);
        gems(f,true);
        System.out.println("URA saved decks, browse-only preset, missing arrows and hidden levels OK");
    }
    private static void gems(UraFrame f,boolean confirm) {
        int[] xs=confirm?new int[]{49,158,266,375,484,592}:new int[]{67,279,491,67,279,490};
        int[] ys=confirm?new int[]{906,906,906,906,906,890}:new int[]{505,505,505,779,779,754};
        f.marks=new int[720*1280];
        expect(!UraTeam.fullBreaks(f,-1,confirm) && !UraTeam.fullBreaks(f,6,confirm));
        for(int i=0;i<6;i++) {
            int pitch=confirm?11:i==5?19:18;
            int w=confirm?4:7,h=confirm?6:10;
            for(int j=0;j<4;j++) {
                expect(!UraTeam.fullBreaks(f,i,confirm));
                for(int y=-h;y<=h;y++)for(int x=-w;x<=w;x++) {
                    if(Math.abs(x)*h+Math.abs(y)*w<=w*h)
                        f.marks[(ys[i]+y)*720+xs[i]+j*pitch+x]=0x27cbe8;
                }
            }
            expect(UraTeam.fullBreaks(f,i,confirm));
            expect(!UraTeam.fullBreaks(f,i,!confirm));
        }
        java.util.Arrays.fill(f.marks,0x27cbe8);
        for(int i=0;i<6;i++)expect(!UraTeam.fullBreaks(f,i,confirm));
        f.marks=null;
    }
}
