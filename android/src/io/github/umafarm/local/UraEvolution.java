package io.github.umafarm.local;

/** The same base skill can lead to different evolutions for different outfits. */
enum UraEvolution {
    MONSTER(UraProfile.OGURI,"飢渴的怪物",644),
    KASAMATSU(UraProfile.OGURI,"笠松的貪吃鬼",465),
    GENERAL(UraProfile.SPECIAL,"飢腸轆轆的大將",465);

    final UraProfile runner;
    final String title;
    final int y;

    UraEvolution(UraProfile runner,String title,int y) {
        this.runner=runner;
        this.title=title;
        this.y=y;
    }

    static UraEvolution pick(UraProfile runner,String base,String first,String second) {
        if(!"貪吃鬼".equals(base) && !"贪吃鬼".equals(base))return null;
        for(UraEvolution choice:values()) {
            if(choice.runner==runner && choice.title.equals(choice.y==465?first:second))return choice;
        }
        return null;
    }

    static boolean confirm(UraProfile runner,String saved,String base,String listed) {
        if(saved==null || !saved.equals(listed))return false;
        UraEvolution choice=pick(runner,base,listed,listed);
        return choice!=null && choice.title.equals(saved);
    }
}
