package com.createfly.vaporworks;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.*;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Server-side gameplay reactions; exposure never travels through walls. */
public final class RespiratoryState {
    private static <T> AttachmentType<T> attachment(String name,Codec<T> codec){return AttachmentRegistry.<T>builder().persistent(codec).buildAndRegister(Identifier.fromNamespaceAndPath(Vaporworks.ID,name));}
    private static final AttachmentType<Boolean> ASTHMA=attachment("asthma",Codec.BOOL);
    private static final AttachmentType<Integer> STRAIN=attachment("smoke_strain",Codec.INT), PUFFS=attachment("smoke_puff_streak",Codec.INT);
    private static final AttachmentType<Long> LAST_PUFF=attachment("strain_at",Codec.LONG),LAST_COUGH=attachment("cough_at",Codec.LONG);
    private RespiratoryState(){}
    public static void init(){}
    public static boolean hasAsthma(Mob mob){
        Boolean value=mob.getAttached(ASTHMA);
        if(value==null){value=mob.getRandom().nextInt(100)<8;mob.setAttached(ASTHMA,value);}
        return value;
    }
    public static void puff(ServerPlayer player,int ticks,int nicotine,int watts){
        long now=player.level().getGameTime(),last=player.getAttachedOrElse(LAST_PUFF,now);
        boolean rested=now<last||now-last>=300;
        int count=rested?1:Math.min(100,player.getAttachedOrElse(PUFFS,0)+1);
        int old=rested||count==1?0:player.getAttachedOrElse(STRAIN,0);
        player.setAttached(PUFFS,count);
        int strain=SmokeHealth.strain(old,now,last,ticks,nicotine,watts);
        player.setAttached(STRAIN,strain);player.setAttached(LAST_PUFF,now);
        boolean frequent=count>=3&&strain>=36;
        if(ticks>=80||frequent)cough(player);
        if(frequent){
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,160,0));
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA,120,0));
            player.sendOverlayMessage(Component.literal("Слишком частые затяжки — сделайте перерыв"));
        }
    }
    public static boolean cough(LivingEntity entity){
        if(!(entity.level() instanceof ServerLevel level))return false;
        long now=level.getGameTime(),last=entity.getAttachedOrElse(LAST_COUGH,Long.MIN_VALUE);
        if(last!=Long.MIN_VALUE&&now>=last&&now-last<60)return false;
        entity.setAttached(LAST_COUGH,now);
        entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,60,0));
        entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,100,0));
        level.playSound(null,entity.getX(),entity.getEyeY(),entity.getZ(),VaporSounds.COUGH,SoundSource.NEUTRAL,.7f,.97f+entity.getRandom().nextFloat()*.06f);
        level.sendParticles(ParticleTypes.POOF,entity.getX(),entity.getEyeY()-.15,entity.getZ(),5,.12,.1,.12,.015);
        if(entity instanceof ServerPlayer player)player.sendOverlayMessage(Component.literal("Вы закашлялись: слишком долгая или частая затяжка"));
        return true;
    }
    public static void exhale(ServerPlayer player){
        ServerLevel level=(ServerLevel)player.level();Vec3 origin=player.getEyePosition(),direction=player.getLookAngle();
        for(Mob mob:level.getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(5),m->m.isAlive())){
            Vec3 target=mob.getEyePosition(),delta=target.subtract(origin);
            if(!SmokeHealth.inPlume(delta.x,delta.y,delta.z,direction.x,direction.y,direction.z))continue;
            if(level.clip(new ClipContext(origin,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player)).getType()!=HitResult.Type.MISS)continue;
            if(hasAsthma(mob))cough(mob);
        }
    }
}
