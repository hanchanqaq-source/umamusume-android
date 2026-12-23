package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.BitmapDrawable;
import android.text.InputFilter;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import static io.github.umafarm.local.MainActivity.*;

/** Per-icon personal notes are independent of filter choices and never modify game data. */
final class MarkLegend {
    // Keep the original six indices stable for previously saved filters.
    static final String[] ICONS = {"爱心", "胡萝卜", "红钻", "黑桃", "梅花", "粉跑鞋",
            "白饭", "饮料", "巧克力", "草莓蛋糕", "绿跑鞋", "橙跑鞋", "蓝跑鞋", "红黑跑鞋", "握手"};
    private static final String[] USES = {"用途优选", "因子候选", "技能组候选"};
    private static final String[] WHEN = {
            "本次设置的筛选条件全部达标，可以优先留作亲本。没有设置的条件不参与判断。",
            "已设置的蓝、红因子要求都达标，白因子总数或指定命中数还差一些。想补属性或适性时可以留作备选。",
            "蓝、红因子有一项没达标，但指定白因子命中数和白因子总数都达到要求。适合留作技能或赛事因子的备选。"
    };
    private static final String[] REVIEW = {
            "先核对想传的技能，再看本体与双亲分别有几耐、几速。",
            "先看本体蓝因子的种类和星数，再核对含双亲的蓝星合计，以及目标红因子的种类和星数。",
            "逐项核对想继承的白因子名称和等级。白因子总数多，也可能缺少你想要的那一项。"
    };
    private static final String[] IDEAS = {
            "种马优选", "蓝因子候选", "目标技能候选", "大赛主力", "大赛替补", "领头 · 先鋒",
            "技能 ＋ 9 蓝", "技能 ＋ 6–8 蓝", "技能 ＋ 3–5 蓝", "赛事白因子", "居中 · 弯道", "通用技能", "前列 · 正面對決", "后追 · 直線一口氣", "双亲备选"
    };
    private static final String[] EXAMPLES = {
            "想留作亲本时，一起核对技能和蓝因子。", "暂时拿不定主意时留到下次择亲前复核。",
            "保留能传目标技能的亲本。", "这匹直接上场。看赛道、跑法、五维和已经学会的技能，不按三蓝淘汰。",
            "备用阵容或不同赛道需要的成品。同样从种马淘汰候选中排除。", "",
            "白因子命中且同属性合计 9 星。6 耐 3 速的最高单项是 6 星。", "命中技能，同属性合计 6 至 8 星。",
            "目标技能白命中，同属性 3 至 5 星。低蓝要再核对例外条件。", "想保留指定比赛的白因子时，可以按赛事整理。",
            "", "", "", "", "挑好一位亲本后，把另一侧的备选放在一起比较。"
    };
    static int suggested(MainActivity host, StableFilter.Row row, int[] icons) {
        if (row.protectedMark || row.group==3) return -1;
        int fallback = row.group < 3 ? icons[row.group] : -1;
        int icon = row.raceIcon;
        if (row.auto && row.tag >= 0 && icons[row.group] == row.group) icon = row.tag;
        if (icon < 0 && row.skill >= 0 && (row.group == 0 || row.group == 2)
                && icons[row.group] == row.group) icon = SkillGroups.ICONS[row.skill];
        if (icon < 0 || !host.getSharedPreferences("mark_legend",0).getString("icon."+icon,"").isEmpty()) return fallback;
        for (int used : icons) if (used == icon) return fallback;
        return icon;
    }

    private final MainActivity host;
    private final SharedPreferences notes;
    private final int[] uses = new int[ICONS.length];

    static void show(MainActivity host, int[] chosen) {
        new MarkLegend(host, chosen).open();
    }

    private MarkLegend(MainActivity host, int[] chosen) {
        this.host = host;
        notes = host.getSharedPreferences("mark_legend", MainActivity.MODE_PRIVATE);
        // A draft may briefly assign the same symbol twice. Show both uses until it is fixed.
        if (chosen != null) {
            for (int i = 0; i < Math.min(chosen.length, USES.length); i++) {
                int icon = chosen[i];
                if (icon >= 0 && icon < uses.length) uses[icon] |= 1 << i;
            }
        }
    }

    private void open() {
        ScrollView scroll = new ScrollView(host);
        LinearLayout list = form(scroll);
        host.label(list, "黑桃代表大赛主力。种马命中技能白后，白饭、饮料、巧克力分别表示同属性 9、6–8、3–5 蓝。仅学会的技能不计入遗传。点图标看说明或写备注。", 14, MUTED, false, 0);
        host.label(list, "种马 · 本局结算", 16, INK, true, 14).setAccessibilityHeading(true);
        for (int i = 0; i < USES.length; i++) {
            for (int icon = 0; icon < uses.length; icon++)
                if (Integer.lowestOneBit(uses[icon]) == (1 << i)) addIcon(row(list), icon);
        }
        host.label(list, "以下为建议用途，可点图标修改备注。未分配的图标不代表淘汰。", 13, MUTED, false, 3);
        android.content.res.Configuration config = host.getResources().getConfiguration();
        int columns = config.screenWidthDp < 340 || config.fontScale > 1.2f ? 1 : 2;
        group(list, columns, "大赛马 · 直接上场", 3, 4);
        group(list, columns, "种马 · 命中技能后的同属性蓝星", 6, 7, 8);
        group(list, columns, "种马 · 想传的技能", SkillGroups.ICONS);
        group(list, columns, "种马 · 因子与配对", 14, 9, 0, 1, 2);
        host.label(list, "无标记", 16, INK, true, 18).setAccessibilityHeading(true);
        Button none = host.button("无设定  ·  保留角色，不加图标", MUTED, 0xfff2f5f5, v ->
                new AlertDialog.Builder(host).setTitle("无设定").setIcon(symbol(host, ICONS.length, 32))
                        .setMessage("表示没有收藏图标，不用于删除或转移角色。\n\n暂时没想好用途时，可以先不标记。以后查找时，取消图标筛选，再按角色和因子核对。")
                        .setPositiveButton("返回图例", null).show());
        none.setCompoundDrawables(symbol(host, ICONS.length, 32), null, null, null);
        none.setCompoundDrawablePadding(host.dp(8));
        none.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        list.addView(none, host.full(8));
        new AlertDialog.Builder(host).setTitle("收藏标记图例").setView(scroll)
                .setPositiveButton("返回", null).show();
    }

    private void group(LinearLayout list, int columns, String title, int... icons) {
        LinearLayout line = null;
        int count = 0;
        for (int icon : icons) {
            if (uses[icon] != 0) continue;
            if (count == 0) host.label(list, title, 16, INK, true, 16).setAccessibilityHeading(true);
            if (count++ % columns == 0) line = row(list);
            addIcon(line, icon);
        }
    }

    private LinearLayout row(LinearLayout list) {
        LinearLayout row = new LinearLayout(host);
        list.addView(row, host.full(8));
        return row;
    }

    private LinearLayout form(ScrollView scroll) {
        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(host.dp(18), host.dp(6), host.dp(18), host.dp(12));
        scroll.addView(body);
        return body;
    }

    private static String caption(int uses) {
        if (uses == 0) return "建议用途";
        return Integer.bitCount(uses) > 1 ? "重复分配" : USES[Integer.numberOfTrailingZeros(uses)];
    }

    private void addIcon(LinearLayout row, int icon) {
        Button tile = host.button("", INK, uses[icon] == 0 ? 0xfff2f5f5 : 0xffe5f5ef,
                v -> details((Button)v, icon));
        tile.setAllCaps(false);
        tile.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        tile.setTextSize(15);
        tile.setPadding(host.dp(8), host.dp(8), host.dp(6), host.dp(8));
        tile.setCompoundDrawables(symbol(host, icon, uses[icon] == 0 ? 32 : 38), null, null, null);
        tile.setCompoundDrawablePadding(host.dp(7));
        update(tile, icon);
        LinearLayout.LayoutParams size = host.weighted(row.getChildCount() == 0 ? 0 : 8);
        size.height = LinearLayout.LayoutParams.MATCH_PARENT;
        row.addView(tile, size);
    }

    private void update(Button tile, int icon) {
        String name = ICONS[icon], category = caption(uses[icon]);
        String note = notes.getString("icon." + icon, "");
        String detail = uses[icon] == 0 ? IDEAS[icon] : category;
        if (!note.isEmpty()) {
            String brief = note.codePointCount(0, note.length()) <= 8 ? note : note.substring(0, note.offsetByCodePoints(0, 7)) + "…";
            detail = uses[icon] == 0 ? brief : category + " · " + brief;
        }
        SpannableString text = new SpannableString(name + "\n" + detail);
        int start = name.length() + 1;
        int ink = uses[icon] == 0 ? MUTED : Integer.bitCount(uses[icon]) > 1 ? 0xff9c480d : GREEN;
        text.setSpan(new ForegroundColorSpan(ink), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new RelativeSizeSpan(0.82f), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tile.setText(text);
        tile.setContentDescription(name + "，" + category + "，" + (note.isEmpty() ? detail : note) + "，查看用法和备注");
    }

    private void details(Button tile, int icon) {
        ScrollView scroll = new ScrollView(host);
        LinearLayout body = form(scroll);
        String name = ICONS[icon];
        String key = "icon." + icon;
        if (uses[icon] == 0) {
            host.label(body, "建议用途 · " + IDEAS[icon], 15, GREEN, true, 0);
            int style = SkillGroups.forIcon(icon);
            if (style >= 0) {
                host.label(body, SkillGroups.EXAMPLES[style], 16, INK, true, 6);
                host.label(body, SkillGroups.NOTES[style] + " 蓝因子单独看实际组合。", 14, MUTED, false, 8);
            } else host.label(body, EXAMPLES[icon], 15, INK, false, 4);
            host.label(body, "以后怎么筛", 15, GREEN, true, 14);
            host.label(body, "如果手动标过「" + name + "」，可在游戏里按这个图标查找，再按当时的用途核对。", 15, INK, false, 4);
        } else {
            boolean conflict = Integer.bitCount(uses[icon]) > 1;
            if (conflict)
                host.label(body, "这个图标同时分给了多种用途。请返回设置，为每种用途选不同的图标。", 15, 0xff9c480d, false, 0);
            for (int i = 0; i < USES.length; i++) {
                if ((uses[icon] & (1 << i)) == 0) continue;
                host.label(body, conflict ? USES[i] : "什么时候用", 15, GREEN, true, conflict ? 14 : 0);
                host.label(body, WHEN[i], 15, INK, false, 4);
                host.label(body, "以后怎么筛", 15, GREEN, true, 14);
                host.label(body, "在马库按「" + name + "」筛选。" + REVIEW[i], 15, INK, false, 4);
            }
        }
        host.label(body, "我的备注", 15, GREEN, true, 14);
        EditText note = new EditText(host);
        note.setSingleLine(true);
        note.setTextSize(15);
        note.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        note.setHint("写下「" + name + "」对你的含义");
        note.setText(notes.getString(key, ""));
        note.setSelection(note.length());
        body.addView(note, host.full(2));
        host.label(body, "最多 40 字。留空保存可清除备注，不会修改筛选条件。", 13, MUTED, false, 3);
        body.setFocusableInTouchMode(true);
        body.requestFocus();
        new AlertDialog.Builder(host).setTitle(name + " · " + caption(uses[icon])).setIcon(symbol(host, icon, 32))
                .setView(scroll).setNegativeButton("取消", null)
                .setPositiveButton("保存备注", (d,w) -> {
                    String value = note.getText().toString().replace('　', ' ').trim();
                    if (value.isEmpty()) notes.edit().remove(key).apply();
                    else notes.edit().putString(key, value).apply();
                    update(tile, icon);
                }).show();
    }

    /** Small original symbols drawn on a 48-unit grid. */
    static BitmapDrawable symbol(MainActivity host, int icon, int dp) {
        int size = Math.max(1, host.dp(dp));
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        c.scale(size / 48f, size / 48f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        Path shape = new Path();
        switch (icon) {
            case 16: // A pennant used only in the inventory list.
                shape.moveTo(10,6);shape.lineTo(10,43);
                stroke(c,p,shape,0xff9c6321,4);
                shape.moveTo(12,7);shape.lineTo(44,17);shape.lineTo(12,29);
                fill(c,p,shape,0xffd63e4d);
                shape.moveTo(18,14);shape.lineTo(26,17);shape.lineTo(18,21);
                fill(c,p,shape,0xffffecab);
                break;
            case 0:
                shape.moveTo(24,43);
                shape.cubicTo(20,39,3,28,3,16);
                shape.cubicTo(3,5,17,0,24,12);
                shape.cubicTo(31,0,45,5,45,16);
                shape.cubicTo(45,28,28,39,24,43);
                fill(c,p,shape,0xffe63e78);
                shape.moveTo(10,17);
                shape.quadTo(10,12,15,12);
                stroke(c,p,shape,0xffffc9de,3);
                break;
            case 1:
                shape.moveTo(29,18);
                shape.quadTo(19,0,31,3);
                shape.lineTo(33,11);
                shape.cubicTo(40,-3,51,8,37,15);
                shape.cubicTo(52,17,41,29,29,18);
                fill(c,p,shape,0xff28884d);
                shape.moveTo(4,41);
                shape.quadTo(9,23,18,14);
                shape.cubicTo(26,6,43,23,34,30);
                shape.quadTo(24,39,7,44);
                shape.quadTo(3,45,4,41);
                fill(c,p,shape,0xffec791d);
                shape.moveTo(15,20); shape.lineTo(20,25);
                shape.moveTo(25,32); shape.lineTo(27,34);
                shape.moveTo(9,31); shape.lineTo(12,34);
                stroke(c,p,shape,0xffffd99d,2.5f);
                break;
            case 2:
                shape.moveTo(24,2); shape.lineTo(42,24); shape.lineTo(24,46); shape.lineTo(6,24);
                fill(c,p,shape,0xffc72636);
                shape.moveTo(24,2); shape.lineTo(42,24); shape.lineTo(6,24);
                fill(c,p,shape,0xfffa5457);
                shape.moveTo(24,2); shape.lineTo(24,24); shape.lineTo(6,24);
                fill(c,p,shape,0xffff9790);
                shape.moveTo(24,24); shape.lineTo(42,24); shape.lineTo(24,46);
                fill(c,p,shape,0xffa31630);
                break;
            case 3:
                shape.moveTo(24,3);
                shape.cubicTo(20,7,4,17,4,26);
                shape.cubicTo(4,36,15,40,22,32);
                shape.quadTo(21,40,15,44);
                shape.lineTo(33,44);
                shape.quadTo(27,40,26,32);
                shape.cubicTo(33,40,44,36,44,26);
                shape.cubicTo(44,17,28,7,24,3);
                fill(c,p,shape,0xff283447);
                shape.moveTo(11,25); shape.quadTo(12,21,17,17);
                stroke(c,p,shape,0xff95a8bb,2.7f);
                break;
            case 4:
                p.setColor(0xff02846c);
                c.drawCircle(24,14,11,p);
                c.drawCircle(13.5f,27,10.5f,p);
                c.drawCircle(34.5f,27,10.5f,p);
                shape.moveTo(22,23); shape.lineTo(26,23);
                shape.quadTo(25,39,33,44); shape.lineTo(15,44);
                shape.quadTo(23,39,22,23);
                fill(c,p,shape,0xff02846c);
                shape.moveTo(18,13); shape.quadTo(19,9,23,9);
                stroke(c,p,shape,0xff9be0c3,2.5f);
                break;
            case 6:
                // Rice and a blue ceramic bowl.
                shape.moveTo(5,24);
                shape.cubicTo(4,18,6,14,11,14);
                shape.quadTo(12,8,18,9);
                shape.quadTo(24,2,30,9);
                shape.quadTo(37,8,37,14);
                shape.quadTo(45,15,43,24);
                shape.close();
                p.setColor(0xffffffff);
                c.drawPath(shape,p);
                stroke(c,p,shape,0xff9ab1bc,2);
                p.setColor(0xff244c84);
                c.drawRoundRect(15,37,33,43,2,2,p);
                shape.moveTo(3,22); shape.lineTo(45,22);
                shape.cubicTo(42,47,6,47,3,22);
                fill(c,p,shape,0xff3184b6);
                p.setColor(0xff84d1e8);
                c.drawRoundRect(2,21,46,26,2,2,p);
                shape.moveTo(12,30); shape.quadTo(15,34,18,34);
                stroke(c,p,shape,0xffc6eeff,2.5f);
                break;
            case 7:
                // Citrus drink.
                shape.moveTo(22,18); shape.lineTo(29,5); shape.lineTo(39,5);
                stroke(c,p,shape,0xff00826f,4);
                shape.moveTo(8,14); shape.lineTo(40,14); shape.lineTo(35,43); shape.lineTo(13,43);
                fill(c,p,shape,0xffe99d17);
                shape.moveTo(10,22); shape.quadTo(20,17,38,22);
                shape.lineTo(35,41); shape.lineTo(14,41);
                fill(c,p,shape,0xffffca45);
                p.setColor(0xfffff9d7);
                c.drawCircle(24,30,7,p);
                p.setColor(0xffe66b16);
                c.drawCircle(24,30,5,p);
                p.setColor(0xff446675);
                c.drawRoundRect(5,12,43,17,2.5f,2.5f,p);
                break;
            case 8:
                // Segmented chocolate with a folded wrapper.
                c.rotate(14,24,24);
                p.setColor(0xff5b3327);
                c.drawRoundRect(9,3,39,45,4,4,p);
                for (int x : new int[]{11,25}) for (int y : new int[]{5,19}) {
                    p.setColor(0xff985334);
                    c.drawRoundRect(x,y,x+12,y+12,2,2,p);
                    shape.moveTo(x+2,y+8); shape.lineTo(x+2,y+2); shape.lineTo(x+9,y+2);
                    stroke(c,p,shape,0xffd58a56,1.7f);
                }
                shape.moveTo(9,25); shape.lineTo(39,33); shape.lineTo(39,44); shape.lineTo(9,44);
                fill(c,p,shape,0xffaa4260);
                shape.moveTo(9,24); shape.lineTo(39,32);
                stroke(c,p,shape,0xffffd8a3,3);
                break;
            case 9:
                // Strawberry sponge cake.
                p.setColor(0xffd2822f);
                c.drawRoundRect(4,19,44,42,4,4,p);
                p.setColor(0xffffd68c);
                c.drawRoundRect(5,20,43,40,3,3,p);
                p.setColor(0xffff7892);
                c.drawRect(5,29,43,34,p);
                p.setColor(0xfffff6de);
                c.drawRect(5,29,43,31,p);
                p.setColor(0xffe39c6f);
                c.drawRoundRect(2,16,46,25,4,4,p);
                p.setColor(0xfffff9ed);
                c.drawRoundRect(3,17,45,24,4,4,p);
                shape.moveTo(24,20);
                shape.cubicTo(7,9,21,3,24,7);
                shape.cubicTo(31,2,39,11,24,20);
                fill(c,p,shape,0xffde2f53);
                shape.moveTo(19,3); shape.lineTo(24,7); shape.lineTo(29,3);
                stroke(c,p,shape,0xff358c50,3);
                break;
            case 14:
                // Joined hands between two shirt cuffs.
                shape.moveTo(7,22); shape.lineTo(15,12); shape.lineTo(31,13);
                shape.lineTo(40,24); shape.lineTo(28,38);
                shape.quadTo(24,42,20,38);
                fill(c,p,shape,0xffdb8366);
                shape.moveTo(8,21); shape.lineTo(16,12); shape.lineTo(30,15);
                shape.lineTo(37,26); shape.lineTo(26,37); shape.lineTo(21,36);
                fill(c,p,shape,0xffffc694);
                shape.moveTo(34,13); shape.lineTo(23,11); shape.lineTo(14,20);
                shape.quadTo(18,26,25,19); shape.lineTo(36,29); shape.lineTo(42,21);
                fill(c,p,shape,0xfff79e7c);
                shape.moveTo(15,21); shape.quadTo(18,25,25,19); shape.lineTo(36,29);
                shape.moveTo(26,26); shape.lineTo(32,32);
                shape.moveTo(22,30); shape.lineTo(28,36);
                stroke(c,p,shape,0xff99513d,1.8f);
                shape.moveTo(3,21); shape.lineTo(13,9);
                stroke(c,p,shape,0xff3b638f,6);
                shape.moveTo(35,9); shape.lineTo(45,21);
                stroke(c,p,shape,0xff098b82,6);
                break;
            case 15:
                shape.addCircle(24,24,18,Path.Direction.CW);
                shape.moveTo(12,12); shape.lineTo(36,36);
                stroke(c,p,shape,0xff7c8f91,4);
                break;
            default:
                int upper, sole;
                switch (icon) {
                    case 5:  upper = 0xffeb6496; sole = 0xffac3069; break;
                    case 10: upper = 0xff65ae34; sole = 0xff27674b; break;
                    case 11: upper = 0xfff3931d; sole = 0xffaa5319; break;
                    case 12: upper = 0xff376bd4; sole = 0xff1b3879; break;
                    default: upper = 0xffdf3734; sole = 0xff242429;
                }
                shape.moveTo(3,32); shape.lineTo(6,14);
                shape.quadTo(7,10,10,14);
                shape.quadTo(16,20,21,10);
                shape.quadTo(23,7,26,12);
                shape.quadTo(31,22,41,24);
                shape.quadTo(47,25,46,32);
                shape.quadTo(35,39,3,35);
                fill(c,p,shape,upper);
                shape.moveTo(4,36); shape.quadTo(31,39,45,34);
                stroke(c,p,shape,sole,4);
                shape.moveTo(4,33); shape.quadTo(31,36,45,31);
                stroke(c,p,shape,icon == 13 ? sole : 0xfff8e9d5,3);
                shape.moveTo(21,20); shape.lineTo(26,16);
                shape.moveTo(26,24); shape.lineTo(30,20);
                stroke(c,p,shape,0xffffffff,2.5f);
                shape.moveTo(9,23); shape.lineTo(15,26); shape.lineTo(19,23);
                stroke(c,p,shape,sole,3);
        }
        BitmapDrawable result = new BitmapDrawable(host.getResources(), bitmap);
        result.setBounds(0,0,size,size);
        return result;
    }

    private static void fill(Canvas c, Paint paint, Path path, int color) {
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawPath(path, paint);
        path.rewind();
    }

    private static void stroke(Canvas c, Paint paint, Path path, int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        c.drawPath(path, paint);
        path.rewind();
    }

}
