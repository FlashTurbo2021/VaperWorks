package com.createfly.vaporworks.clientonly;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.chat.Component;

/** Cosmetic state only: no status effects, attributes, inventory edits or network messages. */
public final class ClientVisualToken {
    public static final int USE_TICKS=24, DURATION=600;
    private static Object level;
    private static String using;
    private static InteractionHand hand;
    private static int held,remaining,age,color=0x83dcca;
    private static boolean waitRelease;
    public static int renderedFrames;
    public static boolean interceptUse(Minecraft mc,Catalog.Device device,InteractionHand useHand){
        if(!device.model().kind().equals("visual_token"))return false;
        if(mc.gui.screen()==null&&using==null&&!waitRelease&&mc.player.isAlive()&&!mc.player.isSpectator()){
            using=device.model().id();hand=useHand;held=0;
            notice(mc,"Снюс: удерживай ПКМ 1,2 с");
        }
        return true;
    }
    public static void tick(Minecraft mc){
        if(mc.level!=level){clear();level=mc.level;}
        if(mc.player==null||!mc.player.isAlive()||mc.player.isSpectator()){clear();return;}
        if(mc.isPaused())return;
        if(remaining>0){remaining--;age++;}
        boolean pressed=mc.options.keyUse.isDown();if(!pressed)waitRelease=false;
        if(using==null)return;
        var device=ClientMod.device(mc.player.getItemInHand(hand));
        if(!pressed||mc.gui.screen()!=null||device==null||!device.model().id().equals(using)){using=null;held=0;notice(mc,"Снюс: использование отменено — удерживай ПКМ 1,2 с");return;}
        if(++held>=USE_TICKS){color=color(using);remaining=DURATION;age=0;using=null;held=0;waitRelease=true;
            com.createfly.vaporworks.effects.VisualEffectsClient.state.consumeExposure(8);
            com.createfly.vaporworks.effects.VisualEffectsClient.save();
            notice(mc,feedback(mc));
        }else if(held%4==0)notice(mc,"Снюс: "+held*100/USE_TICKS+"% · удерживай ПКМ");
    }
    public static String feedback(Minecraft mc){
        return mc.options.screenEffectScale().get()<=0?"Снюс активирован, но экранные эффекты Minecraft отключены (0%)":"Снюс: визуальный эффект на 30 с";
    }
    private static void notice(Minecraft mc,String text){if(mc.player!=null&&mc.gui.screen()==null)mc.gui.hud.setOverlayMessage(Component.literal(text),true);}
    public static int remaining(){return remaining;}
    public static int held(){return held;}
    public static int color(){return color;}
    public static float time(float partial){return (age+partial)/20f;}
    public static float envelope(int elapsed,int left){
        float in=Math.clamp(elapsed/30f,0,1),out=Math.clamp(left/60f,0,1);
        return Math.min(in*in*(3-2*in),out*out*(3-2*out));
    }
    public static float strength(){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.gui.screen()!=null)return 0;
        return envelope(age,remaining)*mc.options.screenEffectScale().get().floatValue();
    }
    public static int color(String id){return switch(id){
        case "visual_token_001" -> 0xbb83d8;case "visual_token_002" -> 0xe07b95;
        case "visual_token_003" -> 0xf0cc70;case "visual_token_004" -> 0xd3a27d;
        case "visual_token_005" -> 0xaad86b;case "visual_token_006" -> 0xaa88e0;
        case "visual_token_008" -> 0xe88eae;default -> 0x83dcca;
    };}
    private static void clear(){using=null;hand=null;held=remaining=age=0;waitRelease=false;}
    private ClientVisualToken(){}
}
