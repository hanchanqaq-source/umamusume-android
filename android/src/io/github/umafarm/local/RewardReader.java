package io.github.umafarm.local;

import android.graphics.Bitmap;

/** Look for bounded, solid green controls, then check their text at two crop widths. */
final class RewardReader {
    private static boolean green(int c) {
        int r=c>>16&255,g=c>>8&255,b=c&255;
        return (c>>>24)==255 && g>=178 && g-r>25 && g-b>50;
    }

    private static String read(Ocr ocr,Bitmap b,int x,int y,int w,int h) throws Exception {
        String s=ocr.readEvent(b,x-w,y-h,x+w,y+h);
        return !s.isEmpty() && s.equals(ocr.readEvent(b,x-w-3,y-h-2,x+w+3,y+h+2)) ? s : "";
    }

    /** Isolate the white label from the green control without shrinking it into the surrounding padding. */
    static String control(Ocr ocr,Bitmap b,int[] bounds,int halfHeight,StringBuilder samples) throws Exception {
        int x=bounds[0],y=bounds[1],w=bounds[2],width=w*2,height=halfHeight*2;
        int[] pixels=new int[width*height];
        b.getPixels(pixels,0,width,x-w,y-halfHeight,width,height);
        int l=width,r=0,t=height,d=0;
        for (int j=0;j<height;j++) for (int i=0;i<width;i++) {
            int c=pixels[j*width+i];
            int low=Math.min((c>>>16)&255,Math.min((c>>>8)&255,c&255));
            int grey=255-Math.min(255,Math.max(0,(low-130)*255/115));
            pixels[j*width+i]=0xff000000|grey*0x010101;
            if (low>=198) {l=Math.min(l,i);r=Math.max(r,i);t=Math.min(t,j);d=Math.max(d,j);}
        }
        if (r-l<25 || d-t<13 || l<2 || r>=width-2 || t<1 || d>=height-1) return "";
        String label="";
        int count=0;
        for (int padding : new int[]{4,6,3,8}) {
            Bitmap patch=Bitmap.createBitmap(r-l+1+padding*2,d-t+1+padding*2,Bitmap.Config.ARGB_8888);
            String next;
            try {
                patch.eraseColor(0xffffffff);
                patch.setPixels(pixels,t*width+l,width,padding,padding,r-l+1,d-t+1);
                next=ocr.readEvent(patch,0,0,720,1280);
            } finally {patch.recycle();}
            if (samples!=null) samples.append("[").append(next).append("]");
            if (next.isEmpty()) continue;
            next=RewardPolicy.canonical(next);
            if (!label.isEmpty() && !label.equals(next)) return "";
            label=next;
            if (++count==2) return label;
        }
        return "";
    }

    // Returns null if more than one plausible activated control exists in the region.
    static int[] find(Bitmap b,int start,int end,int minWidth) {
        int[] pixels=new int[(end-start)*720];
        b.getPixels(pixels,0,720,0,start,720,end-start);
        int[] result=null;
        for (int y=2;y<end-start-36;y+=2) {
            int row=y*720;
            for (int x=12;x<708;x++) {
                if (!green(pixels[row+x])) continue;
                int l=x;
                while (x<708 && green(pixels[row+x])) x++;
                if (x-l<minWidth || x-l>392) continue;
                int a=l+10,z=x-11;
                int h=0;
                while (y+h<end-start && h<=98 && green(pixels[row+h*720+a]) && green(pixels[row+h*720+z])) h++;
                if (h<38 || h>98) continue;
                int cx=(l+x)/2,cy=start+y+h/2;
                if (result!=null && (Math.abs(result[0]-cx)>12 || Math.abs(result[1]-cy)>19)) return null;
                if (result==null) result=new int[]{cx,cy,Math.min((x-l)/2-8,130)};
            }
        }
        return result;
    }

    static int current(Bitmap image,Ocr ocr) throws Exception {
        int current=MissionCards.tab(image,ocr);
        if (current>=0) return current;
        String title=RewardPolicy.canonical(read(ocr,image,360,64,113,23));
        if (title.matches("禮物盒|禮物箱|禮物|信箱")) return 2;
        if (!title.equals("任務")) return -1;
        int[] selected=find(image,94,252,100);
        if (selected==null) return -1;
        String tab=control(ocr,image,selected,19,null);
        for (int i : new int[]{0,1,3})
            if (RewardPolicy.verify(RewardPolicy.MODES[i],title,tab,"全部領取",400,1100)!=null) return i;
        return -1;
    }

    static RewardPolicy.Frame read(Bitmap image,Ocr ocr,String mode) throws Exception {
        return read(image,ocr,mode,null);
    }

    static RewardPolicy.Frame read(Bitmap image,Ocr ocr,String mode,StringBuilder samples) throws Exception {
        if (image.getWidth()!=720 || image.getHeight()!=1280) return null;
        if (RewardPolicy.index(mode)==2) {
            DailyFlow.Step gifts=DailyRoutine.panels(image,ocr).gifts();
            return gifts!=null && gifts.type==DailyFlow.CLAIM ?
                    RewardPolicy.verify(mode,"禮物盒","","一併領取",gifts.x,gifts.y) : null;
        }
        RewardPolicy.Frame tw=MissionCards.claim(image,ocr,RewardPolicy.index(mode));
        if (tw!=null) return tw;
        String title=read(ocr,image,360,64,113,23);
        if (title.isEmpty()) return null;
        String tab="";
        if (RewardPolicy.index(mode)!=2) {
            int[] selected=find(image,94,252,100);
            if (selected==null) return null;
            tab=control(ocr,image,selected,19,samples);
        }
        int[] button=find(image,920,1260,165);
        if (button==null) return null;
        String text=control(ocr,image,button,23,samples);
        return RewardPolicy.verify(mode,title,tab,text,button[0],button[1]);
    }
}
