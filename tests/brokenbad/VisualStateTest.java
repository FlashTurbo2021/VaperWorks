import com.createfly.vaporworks.effects.VisualState;
public class VisualStateTest {
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    public static void main(String[] args) {
        VisualState state = new VisualState();
        check(state.effect() == null, "fresh state");
        state.consume(0, 10, 1200);
        check("visual_a".equals(state.effect()), "dose starts visual");
        for (int i=0; i<1200; i++) state.tick();
        check(state.effect() == null, "single low dose expires without aftereffect");
        state.consume(0, 15, 1800); state.consume(0, 15, 1800);
        for (int i=0; i<2401; i++) state.tick();
        check("aftereffect".equals(state.effect()), "repeated use causes aftereffect");
        state.consume(0, 10, 1200);
        check("visual_a".equals(state.effect()), "redose suppresses aftereffect");
        state.consume(1, 13, 1500); state.consume(1, 13, 1500);
        state.consume(2, 12, 1100); state.consume(2, 12, 1100);
        for (int i=0; i<2201; i++) state.tick();
        check("aftereffect_c".equals(state.effect()), "vision aftereffect priority");
        for (int i=0; i<16000; i++) state.tick();
        check(state.effect() == null, "aftereffect decays away");
        for (int i=0;i<30;i++) state.consume(1,13,1500);
        check(state.tolerance[1] == 100, "tolerance capped");
        state = new VisualState();
        for(int i=0;i<4;i++)state.consumeExposure(4);
        for(int i=0;i<2401;i++)state.tick();
        check(state.effect()==null,"below nicotine threshold");
        state.consumeExposure(8);
        for(int i=0;i<2401;i++)state.tick();
        check("aftereffect".equals(state.effect()),"vessel/emitter/visual_token combined dependence");
        state.consumeExposure(4);
        check(state.effect()==null,"nicotine suppresses aftereffect without drug visual_a");
        for(int i=0;i<16000;i++)state.tick();
        check(state.exposureTolerance==0&&state.effect()==null,"abstinence clears nicotine dependence");
        for(int i=0;i<100;i++)state.consumeExposure(8);
        check(state.exposureTolerance==100,"nicotine cap");
        VisualState brief = new VisualState(), deep = new VisualState();
        brief.consumePuff(11);
        check(brief.exposureTolerance==0,"cancelled puff adds nothing");
        for(int i=0;i<5;i++){brief.consumePuff(12);deep.consumePuff(80);}
        check(brief.exposureTolerance==20&&deep.exposureTolerance==80,"draw duration changes dependence");
        check(deep.withdrawalDelay(3)<brief.withdrawalDelay(3),"strong dependence starts aftereffect sooner");
        deep.ticks=deep.withdrawalDelay(3);
        check(deep.effect()==null&&deep.visualStrength()==0,"no aftereffect before onset");
        deep.ticks++;
        float onset=deep.visualStrength();
        deep.ticks+=400;float middle=deep.visualStrength();
        deep.ticks+=800;float peak=deep.visualStrength();
        check(onset<middle&&middle<peak&&peak<=1,"aftereffect grows smoothly to bounded peak");
        brief.ticks=5000;
        check(peak>brief.visualStrength(),"greater dependence has stronger peak");
        deep.consumePuff(80);
        check(deep.visualStrength()==0,"new puff suppresses aftereffect");
        brief=new VisualState();deep=new VisualState();
        brief.consumeDraw(1,13,1500,24,24,60);deep.consumeDraw(1,13,1500,60,24,60);
        check(brief.tolerance[1]==13&&deep.tolerance[1]==26,"full bong draw doubles minimum dependence");
        check(brief.highUntil[1]==deep.highUntil[1],"draw duration preserves existing visual_a duration");
        deep=new VisualState();deep.consumeExposure(100);deep.ticks=3000;
        float highDependence=deep.visualStrength();
        for(int i=0;i<16000;i++)deep.tick();
        check(highDependence>0&&deep.visualStrength()==0,"progressive aftereffect eventually fades away");
        System.out.println("VisualState: all original and nicotine checks passed");
    }
}
