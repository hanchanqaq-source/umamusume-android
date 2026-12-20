package io.github.umafarm.local;

public final class RewardPolicyTest {
    private static void check(boolean result) {if (!result) throw new AssertionError("reward policy");}
    public static void main(String[] args) {
        check(RewardPolicy.enabled("claim_mail",4) && !RewardPolicy.enabled("claim_limited",4));
        check(!RewardPolicy.enabled("claim_none",15) && !RewardPolicy.enabled("shop",15));
        RewardPolicy.Frame first=RewardPolicy.verify("claim_daily","任務","每日","全部領取",380,1140);
        check(first!=null && !first.same(null) && !first.same(first));
        check(first.same(RewardPolicy.verify("claim_daily","任務","每日","全部領取",380,1140)));
        check(!first.same(RewardPolicy.verify("claim_daily","任務","每日","全部領取",382,1140)));
        check(RewardPolicy.verify("claim_limited","任務","每日","全部領取",380,1140)==null);
        check(RewardPolicy.verify("claim_event","任務","活動","一併領取",380,1140)!=null);
        check(RewardPolicy.verify("claim_mail","禮物盒","","全部領取",380,1140)!=null);
        check(RewardPolicy.verify("claim_mail","禮物盒","","全部領取",380,310)==null);
        for (String label : new String[]{"全部兌換","轉移","購買","領取","一鍵領取後購買",""})
            check(RewardPolicy.verify("claim_mail","禮物盒","",label,380,1140)==null);
        System.out.println("Reward policy OK");
    }
}
