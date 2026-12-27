package io.github.umafarm.local;

import java.util.Random;
import static io.github.umafarm.local.RosterScan.*;

public final class RosterScanTest {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("RosterScan " + checks);
        checks++;
    }

    private static int[] face(int seed) {
        int[] pixels = new int[128*140];
        Random random = new Random(seed);
        for (int i = 0; i < pixels.length; i++) pixels[i] = random.nextInt() | 0xff000000;
        return pixels;
    }

    static void saved() {
        RosterScan s=new RosterScan();
        int[] a=new int[102*112],b=new int[102*112];
        for(int i=0;i<a.length;i++) {
            int x=i%102,y=i/102;
            a[i]=0xff000000 | (x*2)<<16 | (y*2)<<8 | (x+y);
            b[i]=0xff000000 | ~a[i];
        }
        s.add("one",a,102,112);
        check(s.savedPortrait(a)==null);
        s.add("two",b,102,112);
        check("one".equals(s.savedPortrait(a)) && "two".equals(s.savedPortrait(b)));
        check(s.savedPortrait(new int[102*112])==null && s.savedPortrait(null)==null);
        check(s.savedPortrait(new int[102*111])==null);
        s.add("duplicate",a,102,112);
        check(s.savedPortrait(a)==null);
    }

    private static void place(int[] screen, int[] face, int x, int y, int rating) {
        for (int j=0; j<67; j++)
            System.arraycopy(face,(43+j)*128+21,screen,(y-96+j)*720+x-42,84);
        for (int i=0; i<5; i++)
            for (int dy=-7; dy<=7; dy++)
                screen[(y+dy)*720+x-36+i*18] = i < rating ? 0xffffd44b : 0xffe8e3e0;
    }

    public static void main(String[] args) {
        saved();
        int[] a = face(1), b = face(2), screen = new int[WIDTH*HEIGHT];
        RosterScan s = new RosterScan();
        s.add("A",a,128,140);
        s.add("B",b,128,140);
        s.add("C",a,120,60);
        s.add("D",new int[128*140],128,140);
        check(s.size() == 2);
        Batch batch = new Batch();
        check(!s.read(null,batch) && !s.read(a,batch) && !s.read(screen,batch));
        place(screen,a,87,240,3);
        place(screen,b,221,240,5);
        check(s.read(screen,batch) && batch.seen.size()==2);
        check(batch.change("A",-1) && batch.change("B",4) && batch.seen.get("A")==3);
        check(!batch.change("A",3) && !batch.change("A",4) && !batch.change("Z",0));
        check(s.read(screen,batch) && batch.conflicts.isEmpty());
        place(screen,a,87,240,4);
        check(s.read(screen,batch) && !batch.change("A",0) && batch.conflicts.contains("A"));
        place(screen,b,623,402,5);
        batch = new Batch();
        check(s.read(screen,batch) && batch.conflicts.contains("B") && batch.seen.size()==1);
        s.add("same",a,128,140);
        batch = new Batch();
        s.read(screen,batch);
        check(batch.seen.isEmpty() && batch.skipped == 1);
        screen = new int[WIDTH*HEIGHT];
        place(screen,b,87,220,5);
        place(screen,b,623,951,5);
        check(!s.read(screen,new Batch()));
        place(screen,b,221,560,0);
        place(screen,face(3),87,560,4);
        check(!s.read(screen,new Batch()));
        place(screen,b,87,560,3);
        for (int y=0; y<35; y++) for (int x=0; x<42; x++) screen[(464+y)*720+45+x]=0;
        check(!s.read(screen,new Batch()));
        screen=new int[WIDTH*HEIGHT];
        place(screen,a,222,785,5);
        check(s.training(screen).location("A")==-1);
        s=new RosterScan();
        s.add("A",a,128,140);
        s.add("B",b,128,140);
        screen=new int[WIDTH*HEIGHT];
        place(screen,a,87,240,3);
        check(s.training(screen).location("A")==-1);
        for(int col=0;col<5;col++) {
            int x=87+col*135;
            screen=new int[WIDTH*HEIGHT];
            place(screen,a,x,785,5);
            place(screen,b,x,941,4);
            Grid grid=s.training(screen);
            check(grid.location("A")==721*WIDTH+x && grid.location("B")==877*WIDTH+x);
            place(screen,a,x,941,5);
            grid=s.training(screen);
            check(grid.location("A")==-1 && grid.batch.conflicts.contains("A"));
        }
        System.out.println("RosterScan OK " + checks);
    }
}
