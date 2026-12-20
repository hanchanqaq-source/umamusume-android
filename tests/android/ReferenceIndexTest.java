package io.github.umafarm.local;
import java.io.IOException;
import java.io.StringReader;

public final class ReferenceIndexTest {
    public static void main(String[] args) throws Exception {
        ReferenceIndex index=ReferenceIndex.read(new StringReader("角色事件\t試跑\t角色甲\t学会後追\n技能\t後追\t普通\t直線\n支援事件\t試跑\t卡乙\t智慧"));
        if (index.find("后追",-1).size()!=2 || !index.find("后追",-1).get(0).kind.equals("技能")) throw new AssertionError("exact first");
        if (index.find("試跑",1).size()!=1 || index.find("卡乙 試跑",-1).size()!=1) throw new AssertionError("scope");
        try {
            ReferenceIndex.read(new StringReader("事件规则\t甲\t乙\t丙"));
            throw new AssertionError("not an index");
        } catch (IOException expected) {}
    }
}
