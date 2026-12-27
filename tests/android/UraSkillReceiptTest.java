package io.github.umafarm.local;
class UraSkillReceiptTest {
    static void check(boolean pass){if(!pass)throw new AssertionError();}
    public static void main(String[] args){
        check(UraSkillReceipt.price("104","104",null,null)==104);
        check(UraSkillReceipt.price("","80","80","80")==80);
        for(String other:new String[]{"180","8","80Pt","080","¥80","0","-80","8O",null}) {
            check(UraSkillReceipt.price(other,"80","80","80")<0);
            check(UraSkillReceipt.price("","80",other,"80")<0);
            check(UraSkillReceipt.price("","80","80",other)<0);
        }
        for(String invalid:new String[]{"8","80Pt","080","¥80","0","-80","8O",null})
            check(UraSkillReceipt.price(invalid,invalid,invalid,invalid)<0);
        check(UraSkillReceipt.delta(288,171,117));
        check(UraSkillReceipt.circleVariant("前列彎道○","前列彎道","前列彎道〇"));
        check(UraSkillReceipt.circleVariant("路況差勁","路況差勁○","路況差勁"));
        for(String bad:new String[]{"前列彎道◎","前列彎道×","前列彎道O","前列彎道0","彎道",
                "前列直線","前列彎道○○","",null}) {
            check(!UraSkillReceipt.circleVariant("前列彎道○",bad,"前列彎道"));
            check(!UraSkillReceipt.circleVariant("前列彎道○","前列彎道",bad));
        }
        check(!UraSkillReceipt.circleVariant("前列彎道◎","前列彎道","前列彎道"));
        check(!UraSkillReceipt.delta(288,172,117));
        check(!UraSkillReceipt.delta(288,288,0));
        check(!UraSkillReceipt.delta(10,-3,13));
        String s="弯道灵巧",other="直线灵巧";
        for(int n=0;n<=24;n++)for(int mask=0;mask<32;mask++) {
            String a=(mask&1)==0?s:other,b=(mask&2)==0?s+"O":"",c=(mask&4)==0?s+"0":null;
            boolean badge=(mask&8)!=0,plus=(mask&16)!=0;
            boolean accepted=UraSkillReceipt.secondRead(s,a,b,c,badge,n,24,plus);
            check(accepted==(n>=16 && badge && !plus && Integer.bitCount(mask&7)<=1));
        }
        check(!UraSkillReceipt.same(s,"弯道灵巧1"));
        check(!UraSkillReceipt.same(s,"弯道灵巧上位"));
        check(!UraSkillReceipt.same("",""));
        System.out.println("Selected skill recheck, exact debit and 800 badge / label / button combinations OK");
    }
}
