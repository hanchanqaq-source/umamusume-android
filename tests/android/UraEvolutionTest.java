package io.github.umafarm.local;

public final class UraEvolutionTest {
    static void check(boolean ok) { if(!ok)throw new AssertionError("evolution"); }
    public static void main(String[] args) {
        for(UraEvolution e:UraEvolution.values()) {
            for(UraProfile p:UraProfile.values()) {
                check((UraEvolution.pick(p,"貪吃鬼",e.y==465?e.title:"",e.y==644?e.title:"")==e)==(p==e.runner));
                check(UraEvolution.confirm(p,e.title,"贪吃鬼",e.title)==(p==e.runner));
            }
            check(!UraEvolution.confirm(e.runner,e.title,"",e.title));
            check(!UraEvolution.confirm(e.runner,e.title,"貪吃鬼",e.title.substring(1)));
            check(!UraEvolution.confirm(e.runner,"","貪吃鬼",""));
            check(UraEvolution.pick(e.runner,"貪吃鬼",e.y!=465?e.title:"",e.y!=644?e.title:"")==null);
        }
        check(UraEvolution.pick(UraProfile.OGURI,"貪吃鬼","笠松的貪吃鬼","飢渴的怪物")==UraEvolution.MONSTER);
        check(!UraEvolution.confirm(UraProfile.OGURI,"笠松的貪吃鬼","貪吃鬼","飢渴的怪物"));
        System.out.println("Full evolution title, outfit and second confirmation checked");
    }
}
