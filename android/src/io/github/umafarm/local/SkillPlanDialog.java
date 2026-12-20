package io.github.umafarm.local;

import android.app.AlertDialog;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Map;

import static io.github.umafarm.local.MainActivity.*;

final class SkillPlanDialog {
    private final MainActivity host;
    private final EditText input;
    private final TextView hint,summary;
    private final Button styleButton, distancesButton;
    private final CheckBox[] unique=new CheckBox[SkillPlan.UNIQUE.length];
    private int style,distances;

    SkillPlanDialog(MainActivity host,PlanTargets targets,boolean parent,int distance,boolean youth,Runnable refresh) {
        this.host=host;
        style=parent && targets.inheritanceStyle>=0 && targets.inheritanceStyle<5 ? targets.inheritanceStyle : targets.style;
        distances=parent && targets.skillDistances>0 ? targets.skillDistances&15 : distance>=0 && distance<4 ? 1<<distance : 0;
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(1);
        list.setPadding(host.dp(15),0,host.dp(15),host.dp(12));
        scroll.addView(list);
        host.label(list,"本局跑法 · "+SkillGroups.NAMES[targets.style]+(parent ? "　可为后代另选跑法" : "　可跨跑法加技能"),
                14,MUTED,false,4);
        LinearLayout line=host.row(list,7);
        styleButton=host.button("",GREEN,PALE,v->new AlertDialog.Builder(host)
                .setTitle("选择模板 · 不改变本局跑法").setItems(SkillGroups.NAMES,(d,i)->{
                    style=i;
                    update();
                }).setNegativeButton("返回",null).show());
        distancesButton=host.button("",GREEN,PALE,v->chooseDistances());
        line.addView(styleButton,host.weighted(0));
        line.addView(distancesButton,host.weighted(6));
        hint=host.label(list,"",14,MUTED,false,8);
        summary=host.label(list,"",14,GREEN,true,6);
        input=new EditText(host);
        input.setHint("技能名用顿号分开，可追加或删改");
        input.setTextSize(15);
        input.setMaxLines(5);
        input.setText(targets.skills);
        list.addView(host.button(parent ? "一键全选 · 四种跑法核心" : "一键套用推荐 · 替换普通技能",WHITE,GREEN,v->{
            String next=parent ? SkillPlan.inheritance(style,distances,youth,input.getText().toString())
                    : SkillPlan.recommended(style,distances);
            if (SkillPlan.parse(next).size()>40 || next.length()>760) {
                input.setError("加上手填项后超过上限，请精简到 40 项、760 字以内");
                return;
            }
            input.setText(next);
            input.setSelection(0);
            summary.setText("已列 "+SkillPlan.parse(next).size()+" 项 · "+SkillGroups.NAMES[style]+"优先");
        }),host.full(8));
        host.label(list,parent ? "加入四种跑法核心、所选距离、通用"+(youth ? "和青春点火" : "")+
                "，保留手填项。只选遗传目标，游戏内按实际提示和点数学技能。" :
                "先看核心，再补距离和通用。模板只列目标，结算时以实际出现的因子为准。",13,MUTED,false,6);
        list.addView(input,host.full(4));
        LinearLayout extra=host.row(list,6);
        extra.addView(host.button("跨跑法加选",GREEN,PALE,v->new AlertDialog.Builder(host)
                .setTitle("追加哪个跑法的技能？").setItems(SkillGroups.NAMES,(d,i)->choices(
                        SkillGroups.NAMES[i]+" · 按需勾选",SkillPlan.CORE[i])).show()),host.weighted(0));
        extra.addView(host.button("通用与距离",GREEN,PALE,v->choices("速度与回复 · 按需补充",
                SkillPlan.join(SkillPlan.distance(distances),SkillPlan.COMMON))),host.weighted(6));
        list.addView(host.button("青春杯 · 选择剧本技能",GREEN,PALE,v->choices("青春点火 · 依队伍属性生效",
                SkillPlan.YOUTH)),host.full(6));
        host.label(list,"速度看中盘，体能用于回复，力量看终盘加速。取得途径和触发条件可在「工具 → 查攻略资料」里查。",13,MUTED,false,5);
        LinearLayout group=ScenarioDialog.tile(host,list,0xffeef6f2,false);
        host.label(group,"固有继承 · 单独记录",16,INK,true,0);
        host.label(group,"用于检查亲本版本，不计入白因子。亲本提供继承机会，未必能学到。",13,MUTED,false,4);
        String[] names={"青雲天空 · 釣魚×計謀","小栗帽［奇蹟白星］ · 聖夜的奇蹟跑者！"};
        String[] notes={"终盘弯道需要领先。先核对赛道和站位。","后半程生效，需通过技能回复至少 3 次。"};
        for (int i=0;i<unique.length;i++) {
            CheckBox opt=unique[i]=new CheckBox(host);
            opt.setText(names[i]);opt.setTextSize(15);opt.setTextColor(INK);
            opt.setChecked(targets.unique.contains(SkillPlan.UNIQUE[i]));
            group.addView(opt,host.full(6));
            host.label(group,notes[i],13,MUTED,false,0);
        }
        update();
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle(parent ? "想遗传的技能" : "本局想学的技能")
                .setView(scroll).setNegativeButton("取消",null).setPositiveButton("应用",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            Map<String,String> selected=SkillPlan.parse(input.getText().toString());
            String inherited="";
            for (int i=0;i<unique.length;i++)
                if (selected.remove(SkillGroups.key(SkillPlan.UNIQUE[i]))!=null || unique[i].isChecked())
                    inherited=SkillPlan.join(inherited,SkillPlan.UNIQUE[i]);
            String text=String.join("、",selected.values());
            if (text.length()>760 || selected.size()>40) {input.setError("请保留 40 项以内");return;}
            for (String name:selected.values()) if (name.length()>40) {input.setError("单个技能名限 40 字");return;}
            targets.unique=inherited;
            targets.skills=text;
            targets.inheritanceStyle=parent ? style : -1;
            targets.skillDistances=distances;
            dialog.dismiss();
            refresh.run();
        });
    }

    private void update() {
        styleButton.setText(SkillGroups.NAMES[style]+"模板 ▾");
        java.util.List<String> labels=new java.util.ArrayList<>();
        for (int i=0;i<4;i++) if ((distances & 1<<i)!=0) labels.add(ScenarioGuide.DISTANCE[i]);
        distancesButton.setText((labels.isEmpty() ? "任选距离" : String.join("、",labels))+" ▾");
        hint.setText(SkillPlan.NOTES[style]);
        summary.setText("优先　"+SkillPlan.CORE[style]);
    }

    private void chooseDistances() {
        boolean[] checked=new boolean[4];
        for (int i=0;i<4;i++) checked[i]=(distances & 1<<i)!=0;
        new AlertDialog.Builder(host).setTitle("技能适用距离 · 可多选")
                .setMultiChoiceItems(ScenarioGuide.DISTANCE,checked,(d,i,on)->checked[i]=on)
                .setPositiveButton("应用",(d,w)->{
                    distances=0;
                    for (int i=0;i<4;i++) if (checked[i]) distances|=1<<i;
                    update();
                }).setNegativeButton("返回",null).show();
    }

    private void choices(String title,String options) {
        String[] names=options.split("、");
        Map<String,String> selected=SkillPlan.parse(input.getText().toString());
        boolean[] checked=new boolean[names.length];
        for (int i=0;i<names.length;i++) checked[i]=selected.containsKey(SkillGroups.key(names[i]));
        new AlertDialog.Builder(host).setTitle(title).setMultiChoiceItems(names,checked,(d,i,on)->checked[i]=on)
                .setPositiveButton("加入目标",(d,w)->{
                    for (int i=0;i<names.length;i++) {
                        String key=SkillGroups.key(names[i]);
                        if (checked[i]) selected.putIfAbsent(key,names[i]);else selected.remove(key);
                    }
                    input.setText(String.join("、",selected.values()));
                }).setNegativeButton("取消",null).show();
    }
}
