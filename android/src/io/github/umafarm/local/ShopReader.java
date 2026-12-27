package io.github.umafarm.local;

import android.graphics.Bitmap;
import io.github.umafarm.local.ShopPolicy.Frame;
import io.github.umafarm.local.ShopPolicy.Merge;
import io.github.umafarm.local.ShopPolicy.Stage;

/** Offline reader for the measured 720x1280 limited-sale layout only. */
final class ShopReader {
    static final int ALL_X = 637, ALL_Y = 950;
    static final int DECIDE_X = 360, DECIDE_Y = 1081;
    static final int CONFIRM_X = 518, CONFIRM_Y = 1181;

    private enum Tint { GREEN, DISABLED, WHITE, GREY }

    static Frame read(Bitmap screen, Ocr ocr) throws Exception {
        if (screen == null || ocr == null || screen.isRecycled() ||
                screen.getWidth() != 720 || screen.getHeight() != 1280) return null;
        if (patch(screen, 453,47,662,81, Tint.GREEN) &&
                patch(screen, 124,44,260,81, Tint.GREEN)) return dialog(screen, ocr,false);
        return sale(screen, ocr);
    }

    private static boolean limited(Bitmap s,Ocr o) throws Exception {
        if (o.readEvent(s,318,331,548,365).matches("目前正在限[時时]特[賣卖]中。")) return true;
        return ShopPolicy.saleHeader(o.readCaption(s,12,11,77,48),o.readCaption(s,508,57,683,99),
                o.readCaption(s,525,92,648,131));
    }

    // Item selection has no route to the Decide or Exchange buttons.
    static int[] pick(Bitmap s,Ocr ocr,int mask,int[][] reference) throws Exception {
        if (s==null || mask<=0 || mask>SaleItems.VALID || reference==null ||
                s.getWidth()!=720 || s.getHeight()!=1280 || !coin(s,387,1002,false) ||
                !limited(s,ocr) ||
                !ocr.readEvent(s,591,930,662,971).matches("全[選选]") ||
                !ocr.readEvent(s,563,1051,665,1102).equals("重置") ||
                !ocr.readEvent(s,73,994,125,1021).matches("金[幣币]") ||
                !ocr.readEvent(s,411,994,463,1021).matches("金[幣币]")) return null;
        boolean firstPage=(pixels(s,701,490,702,491)[0]>>8&255)<150;
        int[] column=pixels(s,210,465,242,919);
        int last=0;
        for (int y=512;y<=881;y++) {
            int centre=(y+15-465)*32;
            int left=column[centre+2],right=column[centre+29];
            if ((left&255)>95 || (right&255)>95 || y-last<110 ||
                    !coin(s,226,y+15,false) || !tick(s,y-23,false) ||
                    !patch(s,535,y-35,576,y+25,Tint.WHITE)) continue;
            // Align the crop to the actual top edge of the 96 px icon.
            int edge=-1;
            int[] band=pixels(s,47,y-54,119,y-37);
            for (int k=0;k<17;k++) {
                int dark=0;
                for (int j=0;j<72;j++) if ((band[k*72+j]>>8&255)<178) dark++;
                if (dark>55) {edge=y-54+k;break;}
            }
            if (edge<0 || Math.abs(edge+47-y)>4) continue;
            int cy=edge+47;
            if (!coin(s,226,cy+15,false) || !tick(s,cy-23,false)) continue;
            last=cy;
            String name=ocr.readEvent(s,146,cy-38,430,cy-3);
            if (name.isEmpty()) name=ocr.readEvent(s,146,cy-40,522,cy-4);
            long price=ShopPolicy.amount(ocr.readEvent(s,270,cy-2,386,cy+31));
            if (price<=0 || price!=ShopPolicy.amount(ocr.readEvent(s,269,cy-3,416,cy+29))) continue;
            int slot=!firstPage ? -1 : Math.abs(cy-555)<=1 ? 0 : Math.abs(cy-715)<=1 ? 1 : -1;
            int icon=SaleItems.icon(pixels(s,38,edge,134,edge+96),reference);
            int id=SaleItems.item(name,slot,icon,price);
            if (SaleItems.includes(mask,id)) return new int[]{id,cy,(int)price};
        }
        return null;
    }

    private static Frame sale(Bitmap s, Ocr ocr) throws Exception {
        boolean selected = patch(s, 241,1060,291,1097, Tint.GREEN);
        Tint all = selected ? Tint.DISABLED : Tint.GREEN;
        Tint decide = selected ? Tint.GREEN : Tint.DISABLED;
        if (!patch(s, 583,939,605,960, all) || !patch(s, 667,942,692,957, all) ||
                !patch(s, 241,1060,291,1097, decide) || !patch(s, 420,1060,475,1097, decide) ||
                !coin(s, 387,1002, false)) return null;
        // The updated price line is four pixels lower. All three coins must match
        // one layout and pass the same rim, centre and highlight checks.
        int coinY=coin(s,226,570,selected) ? 570 : 574;
        for (int row = 0; row < 3; row++) {
            int dy = 160 * row;
            if (!patch(s, 535,520+dy,576,580+dy, selected ? Tint.GREY : Tint.WHITE) ||
                    !tick(s, 532+dy, selected) || !coin(s, 226,coinY+dy, selected)) return null;
        }
        if (!limited(s,ocr) ||
                !ocr.readEvent(s, 591,930,662,971).matches("全[選选]") ||
                !ocr.readEvent(s, 563,1051,665,1102).equals("重置") ||
                !ocr.readEvent(s, 20,987,75,1016).equals("消耗") ||
                !ocr.readEvent(s, 73,994,125,1021).matches("金[幣币]") ||
                !ocr.readEvent(s, 411,994,463,1021).matches("金[幣币]") ||
                (selected && !ocr.readEvent(s, 303,1060,419,1092).matches("[決决]定"))) return null;
        long cost = number(s, ocr, 154,985,358,1018, false);
        long balance = number(s, ocr, 498,985,700,1018, false);
        if (balance <= 0 || cost < 0 || cost > balance || selected != (cost > 0)) return null;
        int[] items = stock(s, false, selected,coinY-570);
        if (items == null) return null;
        if (selected) return new Frame(Stage.SELECTED,ShopPolicy.COINS,balance,cost,-1,items);
        Frame list=new Frame(Stage.EMPTY,ShopPolicy.COINS,balance,0,-1,items);
        Merge pair=list.twins(Merge.FIRST) ? Merge.FIRST : list.twins(Merge.SECOND) ? Merge.SECOND :
                list.twins(Merge.OUTER) ? Merge.OUTER : Merge.NONE;
        if (pair==Merge.NONE) return list;
        int y=574+160*pair.row;
        int other=574+160*pair.other;
        if (!ocr.readCaption(s,104,y,130,y+29).equals("1") ||
                !ocr.readCaption(s,104,other,130,other+29).equals("1")) return null;
        return new Frame(Stage.EMPTY,ShopPolicy.COINS,balance,0,-1,items,pair,-1);
    }

    // Only for a previously verified Cancel or Close button. Never supplies a payment frame.
    static Frame exitCandidate(Bitmap s,Ocr ocr) throws Exception {
        if (s.getWidth()!=720 || s.getHeight()!=1280 ||
                !patch(s,453,47,662,81,Tint.GREEN) || !patch(s,124,44,260,81,Tint.GREEN)) return null;
        return dialog(s,ocr,true);
    }

    private static Frame dialog(Bitmap s, Ocr ocr,boolean exitOnly) throws Exception {
        if (!coin(s, 204,1097, false) ||
                !ocr.readEvent(s, 140,1084,187,1112).equals("持有") ||
                !ocr.readEvent(s, 156,199,240,225).matches("持有[數数]")) return null;
        // Only the existing payment gates may identify a question.
        boolean question = patch(s, 414,1161,469,1200, Tint.GREEN);
        if (question) {
            if (!patch(s, 577,1160,635,1197, Tint.GREEN) || !patch(s, 92,1160,154,1203, Tint.WHITE) ||
                    !ocr.readEvent(s, 161,1036,343,1066).matches("[確确]定要使用金[幣币]") ||
                    !ocr.readEvent(s, 142,1156,265,1206).equals("取消") ||
                    !ocr.readEvent(s, 457,1157,577,1201).matches("[兌兑][換换]")) return null;
        } else if (!patch(s, 414,1161,469,1200, Tint.WHITE) ||
                !patch(s, 577,1160,635,1197, Tint.WHITE) ||
                !receiptLabels(s,ocr)) return null;
        long before = number(s, ocr, 243,1080,408,1116, false);
        long after = number(s, ocr, 437,1080,646,1116, true);
        if (after < 0 || before <= after) return null;
        int[] items = stock(s, true, false,0);
        if (items == null) return null;
        String first=ocr.readCaption(s,107,211,129,237), second=ocr.readCaption(s,107,379,129,405);
        if (!first.matches("[12]") || !second.matches("[12]") || first.equals("2") && second.equals("2")) return null;
        Merge pair=first.equals("2") ? Merge.FIRST : second.equals("2") ? Merge.SECOND : Merge.NONE;
        if (exitOnly) {
            if (pair!=Merge.NONE && !ocr.readEvent(s,106,209+168*pair.row,131,236+168*pair.row).equals("2"))
                return null;
            // Sentinel outside the legal inventory range. Invalid for decide() and verify().
            return new Frame(question ? Stage.QUESTION : Stage.RECEIPT,ShopPolicy.COINS,
                    before,before-after,after,items,pair,ShopPolicy.EXIT_ONLY);
        }
        int held=pair==Merge.NONE ? -1 : combinedStock(s,ocr,pair.row);
        if (pair!=Merge.NONE && held<0) return null;
        return new Frame(question ? Stage.QUESTION : Stage.RECEIPT, ShopPolicy.COINS,
                before, before - after, after, items,pair,held);
    }

    private static boolean receiptLabels(Bitmap s,Ocr ocr) throws Exception {
        // Small offsets can move the short prefix below the recognition threshold.
        // Allow a missing fragment only when the other is intact. Never accept a
        // contradictory reading. The caption model also recognizes the complete title.
        String prefix=ocr.readEvent(s,238,1032,336,1064);
        String suffix=ocr.readEvent(s,388,1029,466,1065);
        if (prefix.isEmpty() && suffix.isEmpty() ||
                !prefix.isEmpty() && !prefix.matches("已[兌兑][換换]") ||
                !suffix.isEmpty() && !suffix.equals("的道具")) return false;
        return ocr.readCaption(s,287,40,435,87).matches("[兌兑][換换]完[畢毕]") &&
                ocr.readCaption(s,200,1020,513,1076).matches("已[兌兑][換换][選选][擇择]的道具") &&
                ocr.readCaption(s,280,1150,429,1210).matches("[關关][閉闭]");
    }

    // A changed badge must be corroborated by the independent text model
    // and the same two inventory figures on both the question and receipt.
    private static int combinedStock(Bitmap s,Ocr ocr,int row) throws Exception {
        int dy=row*168;
        if (!ocr.readEvent(s,106,209+dy,131,236+dy).equals("2")) return -1;
        String have=ocr.readCaption(s,302,193+dy,430,229+dy);
        String next=ocr.readCaption(s,493,193+dy,625,229+dy);
        if (!have.matches("0|[1-9][0-9]{0,2}") || !next.matches("[1-9][0-9]{0,2}") ||
                !have.equals(ocr.readCaption(s,338,194+dy,430,230+dy)) ||
                !next.equals(ocr.readCaption(s,529,194+dy,627,230+dy))) return -1;
        int held=Integer.parseInt(have);
        return Integer.parseInt(next)==held+2 ? held : -1;
    }

    // Find every ink column in the entire field before cropping. A lone zero needs
    // tight margins. Reading just the centre digit of a longer price would be unsafe.
    private static long number(Bitmap s, Ocr ocr, int l, int t, int r, int b, boolean blue)
            throws Exception {
        int[] data = pixels(s, l,t,r,b);
        int left = r, right = l, top = b, bottom = t, runs = 0;
        boolean previous = false;
        for (int x = l; x < r; x++) {
            boolean ink = false;
            for (int y = t; y < b; y++) {
                int pixel = data[(y-t)*(r-l) + x-l];
                int red = pixel >> 16 & 255, green = pixel >> 8 & 255, value = pixel & 255;
                if (pixel >>> 24 != 255) return -1;
                if (green >= 190) continue;
                if (blue ? !(value > green && green > red) : !(red > green && green > value)) return -1;
                // Include antialiased edges in the crop, but count only the darker
                // cores as runs so neighbouring digits cannot join at a faint edge.
                if (green < (blue ? 170 : 145)) ink = true;
                left = Math.min(left, x);
                right = x + 1;
                top = Math.min(top, y);
                bottom = Math.max(bottom, y + 1);
            }
            if (ink && !previous) runs++;
            previous = ink;
        }
        if (runs == 0 || left <= l || right >= r || bottom-top < 15 || bottom-top > 22) return -1;
        String first, second;
        if (runs == 1) {
            first = ocr.readEvent(s, left-3,top-6,right+1,bottom+4);
            second = ocr.readEvent(s, left-2,top-2,right+1,bottom+6);
        } else {
            first = ocr.readEvent(s, left-4,top-5,right+4,bottom+6);
            second = ocr.readEvent(s, left-6,top-6,right+6,bottom+6);
        }
        return first.length() == runs && first.equals(second) ? ShopPolicy.amount(first) : -1;
    }

    private static int[] pixels(Bitmap s, int l, int t, int r, int b) {
        int[] data = new int[(r-l)*(b-t)];
        s.getPixels(data, 0, r-l, l,t,r-l,b-t);
        return data;
    }

    private static boolean patch(Bitmap s, int l, int t, int r, int b, Tint tint) {
        int[] data = pixels(s, l,t,r,b);
        int count = 0;
        for (int pixel : data) {
            if (pixel >>> 24 != 255) return false;
            int red = pixel >> 16 & 255, green = pixel >> 8 & 255, blue = pixel & 255;
            if (tint == Tint.GREEN ? green > 165 && green-red > 25 && green-blue > 100 :
                    tint == Tint.DISABLED ? green >= 100 && green < 155 && green-red > 20 && blue < 30 :
                    tint == Tint.WHITE ? red >= 222 && green >= 222 && blue >= 222 :
                    Math.abs(red-176) < 8 && Math.abs(green-174) < 8 && Math.abs(blue-190) < 8) count++;
        }
        return count * 100 >= data.length * 97;
    }

    private static boolean tick(Bitmap s, int y, boolean selected) {
        int[] data = pixels(s, 588,y,634,y+45);
        int active = 0, neutral = 0, white = 0;
        for (int pixel : data) {
            if (pixel >>> 24 != 255) return false;
            int r = pixel >> 16 & 255, g = pixel >> 8 & 255, b = pixel & 255;
            if (g > 165 && g-r > 25 && g-b > 40) active++;
            if (Math.abs(r-g) < 8 && Math.abs(r-b) < 14) neutral++;
            if (r >= 222 && g >= 222 && b >= 222) white++;
        }
        return white > 1450 && white < 1810 && (selected ?
                active > 340 && active < 480 : active == 0 && neutral >= 2050);
    }

    // The coin has a dark circular rim, gold centre and white inlay. Verify all
    // three areas at each price, the balance and the confirmation/receipt.
    private static boolean coin(Bitmap s, int x, int y, boolean dim) {
        int[] data = pixels(s, x-16,y-16,x+16,y+16);
        int gold = 0, rim = 0, white = 0;
        for (int i = 0; i < data.length; i++) {
            int p = data[i], r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
            if (p >>> 24 != 255) return false;
            if (dim) { r = 2*r-97; g = 2*g-93; b = 2*b-125; }
            int dx = 2*(i % 32)-31, dy = 2*(i / 32)-31;
            int d = dx*dx + dy*dy;
            if (d < 784 && r > 225 && g > 140 && g < 230 && b < 100) gold++;
            if (d > 784 && d < 1024 && r < 150 && g < 110 && b < 180) rim++;
            if (d < 400 && r > 210 && g > 200 && b > 200) white++;
        }
        return gold >= 190 && gold <= 265 && rim >= 115 && white >= 85 && white <= 130;
    }

    // Compare coarse RGB blocks of the first three visible items across screens.
    // Undo the selection overlay (50% grey-purple) before comparing the colours.
    private static int[] stock(Bitmap s, boolean dialog, boolean dim,int listOffset) {
        int[] blocks = new int[ShopPolicy.STOCK_SIZE];
        for (int row = 0; row < 3; row++) {
            int l = dialog ? 44 : 42, t = dialog ? 152 + 168*row : 512 + listOffset + 160*row;
            int[] data = pixels(s, l,t,l+84,t+84);
            for (int i = 0; i < data.length; i++) {
                if (data[i] >>> 24 != 255) return null;
                int block = (row * 36 + (i / 84 / 14) * 6 + i % 84 / 14) * 3;
                blocks[block] += data[i] >> 16 & 255;
                blocks[block+1] += data[i] >> 8 & 255;
                blocks[block+2] += data[i] & 255;
            }
            int low = 255, high = 0;
            for (int i = row * 108; i < (row+1) * 108; i++) {
                blocks[i] = (blocks[i] + 98) / 196;
                if (dim) blocks[i] = 2*blocks[i] - (i%3 == 0 ? 97 : i%3 == 1 ? 93 : 125);
                if (i % 3 == 1) {
                    low = Math.min(low, blocks[i]);
                    high = Math.max(high, blocks[i]);
                }
            }
            if (high - low < 35) return null; // blank or still loading
        }
        return blocks;
    }
}
