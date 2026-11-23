package com.createfly.vaporworks.clientonly;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.*;
/** Only events stamped by the relay's separate authenticated operator API reach this path. */
public final class AdminSmoke {
    private record Effect(UUID player,String dimension,String shape,int color,float scale,List<SmokeShape.Point> points,long until){}
    private static final Map<Long,Effect> effects=new LinkedHashMap<>();
    private static Object level;
    public static void remote(JsonObject event,JsonObject data){
        if(!event.has("sender")||!event.get("sender").getAsString().equals("admin"))return;
        Minecraft mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        if(level!=mc.level){effects.clear();level=mc.level;}
        if(Math.abs(System.currentTimeMillis()/1000-event.get("at").getAsLong())>5)return;
        String shape=data.get("shape").getAsString(),dimension=data.get("dimension").getAsString();
        if(!(SmokeShape.valid(shape)||shape.equals("drawing"))||!mc.level.dimension().identifier().toString().equals(dimension))return;
        int duration=data.get("duration").getAsInt();float scale=data.get("scale").getAsFloat();
        if(duration<1||duration>10||!Float.isFinite(scale)||scale<.3f||scale>2)return;
        List<SmokeShape.Point> points=SmokeShape.points(shape);
        if(shape.equals("drawing")){
            var array=data.getAsJsonArray("points");if(array==null||array.size()<2||array.size()>128)return;
            var custom=new ArrayList<SmokeShape.Point>();
            for(var value:array){var a=value.getAsJsonArray();if(a.size()!=2)return;
                double x=a.get(0).getAsDouble(),y=a.get(1).getAsDouble();
                if(!Double.isFinite(x)||!Double.isFinite(y)||Math.abs(x)>1||Math.abs(y)>1)return;
                custom.add(new SmokeShape.Point(x,y,0));}
            points=List.copyOf(custom);
        }
        if(effects.size()>=8)return;
        effects.put(event.get("id").getAsLong(),new Effect(UUID.fromString(data.get("uuid").getAsString()),dimension,shape,data.get("color").getAsInt()&0xffffff,scale,points,mc.level.getGameTime()+duration*20));
    }
    public static void tick(Minecraft mc){
        if(level!=mc.level){effects.clear();level=mc.level;}
        if(mc.level==null||mc.player==null)return;
        effects.values().removeIf(e->e.until<=mc.level.getGameTime()||!e.dimension.equals(mc.level.dimension().identifier().toString()));
        if(mc.level.getGameTime()%15!=0)return;
        for(var e:effects.values()){
            var p=mc.level.getPlayerByUUID(e.player);
            if(p!=null&&p.isAlive()&&p.distanceToSqr(mc.player)<=32*32)emit(mc,p,e.points,e.color,e.scale);
        }
    }
    public static void emit(Minecraft mc,Player p,String shape,int color,float scale){
        emit(mc,p,SmokeShape.points(shape),color,scale);
    }
    private static void emit(Minecraft mc,Player p,List<SmokeShape.Point> points,int color,float scale){
        // All observers use the same world axes, independently of yaw and pitch.
        Vec3 center=p.getEyePosition().add(0,-.1,.85);
        var sprite=mc.getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.PARTICLES).getSprite(Identifier.fromNamespaceAndPath("vaporworks","particle/vapor_cloud"));
        for(var point:points){
            Vec3 pos=center.add(point.x()*scale*.55,point.y()*scale*.55,point.z()*scale*.55);
            var v=Vec3.ZERO;
            var particle=new VaporCloudParticle(mc.level,pos.x,pos.y,pos.z,v.x,v.y,v.z,sprite,new CloudOptions(color,Math.clamp(scale*.5f,.4f,1)),mc.level.getRandom());
            particle.shapedSection();mc.particleEngine.add(particle);
        }
    }
    private AdminSmoke(){}
}
