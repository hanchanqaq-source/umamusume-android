package io.github.umafarm.local;

/** Compile separately with the real UraTeam. No bitmap, OCR, or game assets. */
final class UraFrame {
    int slot=11, extra=-1, ribbon=0x29c4e7, offset=670;
    boolean broken, arrow=true;

    int pixel(int x,int y) {
        if (x<0 || x>=720 || y<0 || y>=1280) throw new AssertionError("outside frame");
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
        System.out.println("URA saved decks, browse-only preset and missing arrows OK");
    }
}
