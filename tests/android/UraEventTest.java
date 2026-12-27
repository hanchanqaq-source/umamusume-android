package io.github.umafarm.local;

final class UraEventTest {
    private static void check(boolean value) {if(!value)throw new AssertionError();}
    public static void main(String[] args) {
        String uge="UGE舉辦剩餘",story="主要劇情事件";
        check(UraEvent.mechanicalTutorial(uge,story,"教學","聽説明","不聽說明"));
        check(!UraEvent.mechanicalTutorial("",story,"教學","聽説明","不聽說明"));
        check(!UraEvent.mechanicalTutorial(uge,story,"教學","明","不明"));
        check(!UraEvent.mechanicalTutorial(uge,story,"教學","不聽說明","聽說明"));
        check(!UraEvent.mechanicalTutorial(uge,story,"教學","聽說明","不聽說明並購買"));
        check(!UraEvent.mechanicalTutorial(uge,story,"教學以外","聽說明","不聽說明"));
        UraEvent.MailNotice m=new UraEvent.MailNotice();
        check(m.observe(true,false,0)==UraEvent.MailNotice.Action.CHECK);
        check(m.observe(false,false,200)==UraEvent.MailNotice.Action.NONE);
        check(m.observe(true,false,400)==UraEvent.MailNotice.Action.CHECK);
        check(m.observe(true,false,452)==UraEvent.MailNotice.Action.CHECK);
        check(m.observe(true,false,580)==UraEvent.MailNotice.Action.CANCEL);
        check(m.observe(true,false,2700)==UraEvent.MailNotice.Action.WAIT);
        check(m.observe(true,true,5000)==UraEvent.MailNotice.Action.CHECK);
        check(m.observe(true,true,9000)==UraEvent.MailNotice.Action.CHECK);
        check(m.observe(true,true,9200)==UraEvent.MailNotice.Action.CANCEL);
        check(m.observe(false,true,9600)==UraEvent.MailNotice.Action.NONE);
        check(m.observe(true,true,10200)==UraEvent.MailNotice.Action.WAIT);
        String title="安心~竹針師登☆場";
        String[] rows={"能變成強大賽馬娘的祕密穴位","能在競賽獲勝的祕密穴位",
                "能變得活力又健康的祕密穴位","能提升魅力的祕密穴位","覺得不安,還是算了"};
        check(UraEvent.declineNeedles(title,rows));
        check(UraEvent.confirmDecline(title,"還是算了","重新考慮"));
        check(!UraEvent.confirmDecline(title,"重新考慮","還是算了"));
        check(!UraEvent.confirmDecline("其他事件","還是算了","重新考慮"));
        check(!UraEvent.confirmDecline(title,"還是算了",""));
        check(!UraEvent.confirmDecline(title,null,"重新考慮"));
        check(UraEvent.declineNeedles("安心～竹针师登★场",new String[]{"能变成强大赛马娘的秘密穴位",
                "能在竞赛获胜的秘密穴位","能变得活力又健康的秘密穴位","能提升魅力的秘密穴位","觉得不安，还是算了"}));
        check(!UraEvent.declineNeedles("未知事件",rows));
        check(!UraEvent.declineNeedles(null,rows));
        check(!UraEvent.declineNeedles(title,null));
        check(!UraEvent.declineNeedles(title,new String[4]));
        for(int i=0;i<rows.length;i++) {
            String[] changed=rows.clone();
            changed[i]=null;check(!UraEvent.declineNeedles(title,changed));
            changed[i]=rows[(i+1)%5];check(!UraEvent.declineNeedles(title,changed));
            changed[i]=rows[i]+"購買";check(!UraEvent.declineNeedles(title,changed));
        }
        System.out.println("Five-choice event and refusal guards OK");
    }
}
