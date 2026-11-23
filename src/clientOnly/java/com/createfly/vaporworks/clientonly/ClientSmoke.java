package com.createfly.vaporworks.clientonly;

import com.google.gson.*;
import com.createfly.vaporworks.SmokeDynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.sounds.*;
import java.util.*;

/** All use state is local. Relay events provide exact puff timing without changing vanilla items. */
public final class ClientSmoke {
    private record Draw(Catalog.Device device,long start,InteractionHand hand){}
    private static final class Breath {
        final Catalog.Device device;final int duration,draw;int age;Vec3 mouth;
        Breath(Catalog.Device device,int ticks){this.device=device;draw=ticks;duration=SmokeDynamics.durationForDraw(ticks);}
    }
    private static final Map<UUID,Draw> DRAWS=new HashMap<>();
    private static final Map<UUID,Breath> BREATHS=new HashMap<>();
    private static ClientLevel level;
    private static Catalog.Device own;
    private static InteractionHand ownHand;
    private static int held,cooldown;
    private static boolean waitRelease;
    public static boolean interceptUse(Minecraft mc){
        if(mc.player==null)return false;
        for(InteractionHand hand:InteractionHand.values()){
            Catalog.Device d=ClientMod.device(mc.player.getItemInHand(hand));if(d==null)continue;
            if(d.model().smokes()){
                if(mc.gui.screen()==null&&own==null&&cooldown==0&&!waitRelease&&!mc.player.isUnderWater()){
                    own=d;ownHand=hand;held=0;DRAWS.put(mc.player.getUUID(),new Draw(d,mc.level.getGameTime(),hand));publish("start",0,d);
                    sound(mc,mc.player,"inhale",.25f);
                }
                return true;
            }
            if(d.model().kind().equals("phone")){mc.gui.setScreen(new MaxScreen());return true;}
            if(d.model().kind().equals("boombox")){mc.gui.setScreen(new MusicScreen());return true;}
        }
        return false;
    }
    public static boolean drawing(){return own!=null;}
    public static InteractionHand hand(){return ownHand;}
    public static int ticks(){return held;}
    public static boolean drawing(UUID uuid){return DRAWS.containsKey(uuid);}
    public static InteractionHand hand(UUID uuid){var d=DRAWS.get(uuid);return d==null?InteractionHand.MAIN_HAND:d.hand;}
    public static int ticks(UUID uuid){var d=DRAWS.get(uuid);return d==null||level==null?0:(int)Math.clamp(level.getGameTime()-d.start,0,80);}
    public static void tick(Minecraft mc){
        if(mc.level!=level){level=mc.level;own=null;ownHand=null;held=cooldown=0;waitRelease=false;DRAWS.clear();BREATHS.clear();}
        if(mc.level==null||mc.player==null){SmokeFlowField.update(null,Vec3.ZERO);return;}
        if(mc.isPaused())return;
        if(cooldown>0)cooldown--;
        boolean pressed=mc.options.keyUse.isDown();if(!pressed)waitRelease=false;
        if(own!=null){
            Catalog.Device current=ClientMod.device(mc.player.getItemInHand(ownHand));
            if(current==null||!current.name().equals(own.name())||mc.gui.screen()!=null||!mc.player.isAlive()||mc.player.isUnderWater())finish(mc,false);
            else if(!pressed||held>=80){finish(mc,true);waitRelease=pressed;}
            else held++;
        }
        DRAWS.entrySet().removeIf(e->mc.level.getGameTime()-e.getValue().start>100||mc.level.getPlayerByUUID(e.getKey())==null);
        SmokeFlowField.update(mc.level,mc.player.position());
        var it=BREATHS.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();Breath b=e.getValue();Player p=mc.level.getPlayerByUUID(e.getKey());
            if(p==null||!p.isAlive()||p.isUnderWater()||p.isSpectator()||b.age>=b.duration){it.remove();continue;}
            if(p.distanceToSqr(mc.player)>32*32){b.age++;continue;}
            Vec3 direction=p.getLookAngle(),mouth=p.getEyePosition().add(direction.scale(.24)).add(0,-.17,0),previous=b.mouth==null?mouth:b.mouth;b.mouth=mouth;
            int count=SmokeDynamics.trailSections(b.age++,previous.distanceTo(mouth));
            double density=Catalog.density(b.device.flavor().id());
            // Preserve original wattage/held-time size formula and apply flavor density to emission frequency.
            float size=Math.clamp((1.2f+b.device.watts()/70f+b.draw/100f)*(b.device.flavor().id().equals("fog")?1.12f:1),.5f,2.6f);
            if(density<1&&b.age%3==0)count=0;
            if(density>1.5&&b.age%3==0)count++;
            for(int i=0;i<count;i++){
                Vec3 pos=count==1?mouth:previous.lerp(mouth,(i+1d)/count),motion=direction.scale(.045).add(p.getDeltaMovement().scale(.08));
                var sprite=mc.getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.PARTICLES).getSprite(Identifier.fromNamespaceAndPath("vaporworks","particle/vapor_cloud"));
                var particle=new VaporCloudParticle(mc.level,pos.x,pos.y,pos.z,motion.x,motion.y,motion.z,sprite,new CloudOptions(b.device.flavor().color(),size),mc.particleEngine.getRandom());particle.trailSection();mc.particleEngine.add(particle);
            }
        }
    }
    private static void finish(Minecraft mc,boolean puff){
        DRAWS.remove(mc.player.getUUID());
        if(puff&&held>=12){BREATHS.put(mc.player.getUUID(),new Breath(own,held));publish("end",held,own);sound(mc,mc.player,"exhale",.35f);}
        else publish("cancel",0,own);
        own=null;ownHand=null;held=0;cooldown=12;
    }
    private static void publish(String phase,int ticks,Catalog.Device device){
        JsonObject p=new JsonObject();p.addProperty("op","puff");p.addProperty("phase",phase);p.addProperty("ticks",ticks);p.addProperty("device",device.name());
        if(!RelayClient.endpoint.isEmpty()&&!RelayClient.room.isEmpty())RelayClient.send(p);
    }
    public static void remote(JsonObject event){
        try{
            Minecraft mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
            if(System.currentTimeMillis()/1000-event.get("at").getAsLong()>5)return;
            JsonObject data=JsonParser.parseString(event.get("body").getAsString()).getAsJsonObject();
            if(!mc.level.dimension().identifier().toString().equals(data.get("dimension").getAsString()))return;
            UUID uuid=UUID.fromString(data.get("uuid").getAsString());if(uuid.equals(mc.player.getUUID()))return;
            Player p=mc.level.getPlayerByUUID(uuid);if(p==null||p.distanceToSqr(mc.player)>32*32)return;
            Catalog.Device named=Catalog.parse(data.get("device").getAsString());if(named==null||!named.model().smokes())return;
            InteractionHand match=null;
            for(var hand:InteractionHand.values()){var actual=ClientMod.device(p.getItemInHand(hand));if(actual!=null&&actual.name().equals(named.name()))match=hand;}
            if(match==null)return;
            String phase=data.get("phase").getAsString();
            if(phase.equals("start")){DRAWS.put(uuid,new Draw(named,mc.level.getGameTime(),match));sound(mc,p,"inhale",.25f);}
            else {DRAWS.remove(uuid);if(phase.equals("end")){int ticks=Math.clamp(data.get("ticks").getAsInt(),12,80);if(BREATHS.size()<64||BREATHS.containsKey(uuid)){BREATHS.put(uuid,new Breath(named,ticks));sound(mc,p,"exhale",.35f);}}}
        }catch(RuntimeException ignored){}
    }
    private static void sound(Minecraft mc,Player p,String id,float volume){mc.level.playLocalSound(p.getX(),p.getY(),p.getZ(),SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("vaporworks",id)),SoundSource.PLAYERS,volume,1,false);}
    private ClientSmoke(){}
}
