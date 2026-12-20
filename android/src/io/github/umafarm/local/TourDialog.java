package io.github.umafarm.local;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import static io.github.umafarm.local.MainActivity.*;

final class TourDialog {
    static String summary(MainActivity host) {
        SharedPreferences p=host.getSharedPreferences("plan",0);
        java.util.List<String> choices=new java.util.ArrayList<>();
        for (int i=1;i<=3;i++) if (p.contains("tour"+i)) choices.add(i+" · "+p.getString("tour"+i,""));
        return choices.isEmpty() ? "按缺少的材料查找巡演地点" : String.join("\n",choices);
    }

    private static final int[] LIGHT={0xffd4f5e7,0xffdaeaff,0xffffe9c9};
    private static final int[] DARK={0xff006c52,0xff255cab,0xff935008};
    private final MainActivity host;
    private final SharedPreferences prefs;
    private final String[] choices=new String[3];
    private final int[] ids=new int[3];
    private final Button[] tabs=new Button[3];
    private final Button pick;
    private final ScrollView scroll;
    private final LinearLayout routes;
    private int slot;
    private String filter="";

    static void show(MainActivity host) {new TourDialog(host);}

    private TourDialog(MainActivity host) {
        this.host=host;
        prefs=host.getSharedPreferences("plan",0);
        LinearLayout box=new LinearLayout(host);
        box.setOrientation(1);
        box.setPadding(host.dp(14),0,host.dp(14),0);
        LinearLayout line=host.row(box,5);
        for (int i=0;i<3;i++) {
            final int j=i;
            choices[i]=prefs.getString("tour"+(i+1),"");
            ids[i]=prefs.getInt("tourSite"+(i+1),-1);
            if (ids[i]<0 || ids[i]>=TourPlan.SITES.length) {
                for (int r=0;r<TourPlan.SITES.length;r++) {
                    if (choices[i].startsWith(TourPlan.SITES[r]+" · ") &&
                        TourPlan.rewards(r).contains(choices[i].substring(choices[i].indexOf(" · ")+3))) {ids[i]=r;break;}
                }
            }
            tabs[i]=host.button("",INK,PALE,v->{slot=j;draw(false);});
            tabs[i].setTextSize(14);
            tabs[i].setPadding(0,host.dp(6),0,host.dp(6));
            line.addView(tabs[i],host.weighted(i==0 ? 0 : 6));
        }
        host.label(box,"选组后点材料，底色和组号表示已选。点完成保存。",13,MUTED,false,6);
        pick=host.button("",GREEN,PALE,v->{
            java.util.List<String> all=TourPlan.items();
            all.add(0,"全部材料");
            ItemIcons.choose(host,"想收集什么？",all,null,w->{
                filter=w==0 ? "" : all.get(w);
                draw(true);
            });
        });
        box.addView(pick,host.full(6));
        scroll=new ScrollView(host);
        routes=new LinearLayout(host);
        routes.setOrientation(1);
        routes.setPadding(0,0,0,host.dp(10));
        scroll.addView(routes);
        box.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        // Let the card list request the available height, even in an AlertDialog.
        scroll.getLayoutParams().height=host.dp(465);
        draw(true);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("全国巡演").setView(box)
                .setNegativeButton("取消",null).setNeutralButton("清空本组",null)
                .setPositiveButton("完成",(b,w)->{
                    if (!host.canEditScenario()) return;
                    SharedPreferences.Editor save=prefs.edit();
                    for (int i=0;i<3;i++) {
                        String key="tour"+(i+1),site="tourSite"+(i+1);
                        if (choices[i].isEmpty()) save.remove(key).remove(site);
                        else save.putString(key,choices[i]).putInt(site,ids[i]);
                    }
                    save.apply();
                    host.render();
                }).show();
        dialog.getButton(-3).setOnClickListener(v->{choices[slot]="";ids[slot]=-1;draw(false);});
    }

    private void draw(boolean reset) {
        int y=reset ? 0 : scroll.getScrollY();
        for (int i=0;i<3;i++) {
            tabs[i].setText("第 "+(i+1)+" 组"+(choices[i].isEmpty() ? "" : " ✓"));
            tabs[i].setBackground(host.shape(slot==i ? DARK[i] : LIGHT[i],12));
            tabs[i].setTextColor(slot==i ? WHITE : DARK[i]);
            tabs[i].setSelected(slot==i);
        }
        routes.removeAllViews();
        pick.setText(filter.isEmpty() ? "按材料筛选 ▾" : filter+" ▾");
        if (filter.isEmpty()) {
            pick.setCompoundDrawablesRelative(null,null,null,null);
            pick.setGravity(android.view.Gravity.CENTER);
        } else ItemIcons.decorate(host,pick,TourPlan.icon(filter),30);
        for (int r=0;r<TourPlan.SITES.length;r++) {
            java.util.List<String> items=TourPlan.rewards(r);
            if (!filter.isEmpty() && !items.contains(filter)) continue;
            int selected=-1;
            for (int n=0;n<3;n++) if (ids[n]==r && (n==slot || selected<0)) selected=n;
            final int site=r;
            LinearLayout tile=ScenarioDialog.tile(host,routes,selected<0 ? 0xffeef4f2 : LIGHT[selected],false);
            String title=TourPlan.SITES[r];
            host.label(tile,title,16,selected<0 ? INK : DARK[selected],true,0);
            for (String label : items) {
                String value=title+" · "+label;
                int owner=-1;
                String groups="";
                for (int n=0;n<3;n++) if (ids[n]==r && value.equals(choices[n])) {
                    groups+=(groups.isEmpty() ? "" : "、")+(n+1);
                    if (owner<0 || n==slot) owner=n;
                }
                boolean chosen=owner>=0;
                Button item=host.button(chosen ? label+"  ✓ "+groups+"组" : label,
                        chosen ? WHITE : label.equals(filter) ? GREEN : INK, chosen ? DARK[owner] : WHITE,v->{
                            ids[slot]=site;
                            choices[slot]=value;
                            draw(false);
                        });
                item.setSelected(chosen);
                ItemIcons.decorate(host,item,TourPlan.icon(label),30);
                item.setTextSize(14);
                tile.addView(item,host.full(5));
            }
        }
        scroll.post(()->scroll.scrollTo(0,y));
    }
}
