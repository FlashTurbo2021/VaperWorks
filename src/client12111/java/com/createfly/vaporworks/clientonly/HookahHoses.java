package com.createfly.vaporworks.clientonly;
import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import java.util.*;
import java.nio.file.*;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Local connection identities; the server still sees only ordinary renamed ingots. */
public final class HookahHoses {
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("vaporworks","textures/effect/hose.png");
    private static final Map<String,UUID> SAVED=new HashMap<>();
    private static final Map<String,UUID> REMOTE=new HashMap<>();
    private static boolean loaded;private static int ticks;
    private static String scope(){var mc=Minecraft.getInstance();return (mc.getCurrentServer()==null?"local:"+(mc.getSingleplayerServer()==null?"":mc.getSingleplayerServer().getWorldData().getLevelName()):RelayClient.normalizeRoom(mc.getCurrentServer().ip))+"/"+(mc.level==null?"":mc.level.dimension().identifier());}
    private static String key(Player p,InteractionHand hand){var d=ClientMod.device(p.getItemInHand(hand));return scope()+"/"+p.getUUID()+"/"+(d==null?"":d.model().id());}
    public static void tick(Minecraft mc){if(!loaded){loaded=true;try{var f=RelayClient.DIR.resolve("hoses.json");if(Files.exists(f))JsonParser.parseString(Files.readString(f)).getAsJsonObject().entrySet().forEach(e->SAVED.put(e.getKey(),UUID.fromString(e.getValue().getAsString())));}catch(Exception e){ClientMod.LOG.warn("Cannot read hose connections",e);}}if(mc.level==null){REMOTE.clear();AVATAR_ENDS.clear();}
        else if(mc.player!=null&&++ticks%100==0){
            long expired=System.nanoTime()-400_000_000L;
            AVATAR_ENDS.values().removeIf(sample->sample.at()<expired);
            announce(mc);
        }}
    private static void announce(Minecraft mc){for(var hand:InteractionHand.values()){var d=ClientMod.device(mc.player.getItemInHand(hand));if(d==null||!d.model().kind().equals("hose")||connected(mc.player,hand)==null)continue;JsonObject data=new JsonObject();data.addProperty("op","puff");data.addProperty("phase","bind");data.addProperty("device",d.name());data.addProperty("ticks",0);encode(data);if(!RelayClient.endpoint.isEmpty()&&!RelayClient.room.isEmpty())RelayClient.send(data);}}
    public static BlockPos connected(Player p,InteractionHand hand){UUID frame=(p==Minecraft.getInstance().player?SAVED:REMOTE).get(key(p,hand));if(frame==null)return null;BlockPos pos=HookahMarkers.stand(frame);return pos!=null&&p.distanceToSqr(Vec3.atCenterOf(pos))<=36?pos:null;}
    public static boolean use(Minecraft mc,Catalog.Device d,InteractionHand hand){
        BlockPos target=mc.hitResult instanceof BlockHitResult hit?hit.getBlockPos():mc.hitResult instanceof EntityHitResult hit&&hit.getEntity() instanceof net.minecraft.world.entity.decoration.ItemFrame frame?HookahMarkers.stand(frame.getUUID()):null;
        if(target!=null&&HookahMarkers.markers.containsKey(target)&&mc.player.distanceToSqr(Vec3.atCenterOf(target))<=36){
            UUID frame=HookahMarkers.markers.get(target).frame();SAVED.put(key(mc.player,hand),frame);
            try{Files.createDirectories(RelayClient.DIR);Files.writeString(RelayClient.DIR.resolve("hoses.json"),new Gson().toJson(SAVED));}catch(Exception e){ClientMod.LOG.warn("Cannot save hose connection",e);}
            announce(mc);
            mc.player.displayClientMessage(Component.literal("Трубка подключена · радиус 6 блоков"),true);return true;
        }
        if(connected(mc.player,hand)==null){mc.player.displayClientMessage(Component.literal("Подключи трубку: ПКМ по кальяну. Радиус 6 блоков."),true);return true;}return false;
    }
    public static Catalog.Device smoke(Player p,InteractionHand hand,Catalog.Device hose){if(!hose.model().kind().equals("hose"))return hose;BlockPos pos=connected(p,hand);var marker=pos==null?null:HookahMarkers.markers.get(pos);return marker==null?hose:new Catalog.Device(hose.model(),marker.device().flavor(),0);}
    public static void encode(JsonObject data){var mc=Minecraft.getInstance();if(mc.player==null)return;for(var hand:InteractionHand.values()){var held=ClientMod.device(mc.player.getItemInHand(hand));if(held==null||!held.model().kind().equals("hose")||!data.has("device")||!held.name().equals(data.get("device").getAsString()))continue;BlockPos pos=connected(mc.player,hand);if(pos!=null){data.addProperty("hookah",HookahMarkers.markers.get(pos).frame().toString());break;}}}
    public static void remote(Player p,InteractionHand hand,JsonObject data){if(data.has("hookah")&&!data.get("hookah").getAsString().isEmpty())REMOTE.put(key(p,hand),UUID.fromString(data.get("hookah").getAsString()));}
    private static final Matrix4f WORLD_TO_CLIP=new Matrix4f();
    private static float handFov=70;
    private static final java.util.concurrent.atomic.AtomicReferenceArray<HeldEnd> HELD_ENDS=
            new java.util.concurrent.atomic.AtomicReferenceArray<>(InteractionHand.values().length);
    private record HeldEnd(Player player,Vector3f relative,long at){}
    public static void worldProjection(Matrix4f projection){WORLD_TO_CLIP.set(projection);}
    public static void handFov(float degrees){handFov=degrees;}

    public static void captureMouthpiece(InteractionHand hand,float side,PoseStack pose){
        var mc=Minecraft.getInstance();
        if(mc.player==null)return;
        // The connector is the bottom center of tube_001. Include the baked first-person item transform.
        var point=new Matrix4f(RenderSystem.getModelViewStack()).mul(pose.last().pose())
                .translate(.0625f*side,-.0625f,-.125f)
                .rotateXYZ(0,(float)Math.toRadians(-60),(float)Math.toRadians(15))
                .scale(.3f).transformPosition(0,-.5f,0,new Vector3f());
        if(point.z>=-.05f)return;
        // The hand is rendered with its own FOV. Find the corresponding point in the world pass.
        float zoom=(float)(1/Math.tan(Math.toRadians(handFov)*.5));
        float aspect=(float)mc.getWindow().getWidth()/Math.max(1,mc.getWindow().getHeight());
        float x=point.x*zoom/(-point.z*aspect),y=point.y*zoom/-point.z;
        var inverse=new Matrix4f(WORLD_TO_CLIP).invert();
        var near=inverse.transformProject(x,y,-1,new Vector3f());
        var far=inverse.transformProject(x,y,0,new Vector3f());
        var ray=far.sub(near);
        if(!near.isFinite()||!ray.isFinite()||Math.abs(ray.z)<1e-5f)return;
        ray.mul((point.z-near.z)/ray.z).add(near);
        HELD_ENDS.set(hand.ordinal(),new HeldEnd(mc.player,ray,System.nanoTime()));
    }

    private static Vec3 heldEnd(Minecraft mc,Player player,InteractionHand hand){
        var sample=HELD_ENDS.get(hand.ordinal());
        if(sample==null||sample.player()!=player||System.nanoTime()-sample.at()>400_000_000L)return null;
        var camera=mc.gameRenderer.getMainCamera();
        var offset=camera.rotation().transform(new Vector3f(sample.relative()));
        return camera.position().add(offset.x,offset.y,offset.z);
    }
    private record AvatarHand(Player player,InteractionHand hand){}
    private record AvatarEnd(Vec3 position,long at){}
    private static final Map<AvatarHand,AvatarEnd> AVATAR_ENDS=new java.util.concurrent.ConcurrentHashMap<>();
    public static void captureAvatarMouthpiece(Player player,InteractionHand hand,PoseStack pose){
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera();
        var point=new Matrix4f(pose.last().pose()).translate(0,.0625f,0)
                .rotateY((float)Math.toRadians(90)).scale(.34f)
                .transformPosition(0,-.5f,0,new Vector3f());
        AVATAR_ENDS.put(new AvatarHand(player,hand),
                new AvatarEnd(camera.position().add(point.x,point.y,point.z),System.nanoTime()));
    }
    private static Vec3 avatarEnd(Player player,InteractionHand hand){
        var sample=AVATAR_ENDS.get(new AvatarHand(player,hand));
        return sample==null||System.nanoTime()-sample.at()>400_000_000L?null:sample.position();
    }
    public static List<Vec3> ends(BlockPos pos,float partial){var mc=Minecraft.getInstance();List<Vec3> ends=new ArrayList<>();if(mc.level==null)return ends;for(Player p:mc.level.players())for(var hand:InteractionHand.values()){
        var d=ClientMod.device(p.getItemInHand(hand));if(d==null||!d.model().kind().equals("hose")||p.isInvisible()||!pos.equals(connected(p,hand)))continue;
        boolean using=ClientSmoke.drawing(p.getUUID())&&ClientSmoke.hand(p.getUUID())==hand;
        float side=(hand==InteractionHand.MAIN_HAND?p.getMainArm():p.getMainArm().getOpposite())==HumanoidArm.RIGHT?1:-1;
        Vec3 look=p.getViewVector(partial),right=look.cross(new Vec3(0,1,0)).normalize().scale(side),end;
        if(p==mc.player&&mc.options.getCameraType().isFirstPerson()){
            end=heldEnd(mc,p,hand);
            if(end==null)continue;
        }
        else {
            end=avatarEnd(p,hand);
            if(end==null)end=p.getPosition(partial).add(0,using?p.getEyeHeight()-.18:.9,0).add(look.scale(using?.28:.2)).add(right.scale(using?.14:.34));
        }
        ends.add(end.subtract(Vec3.atLowerCornerOf(pos)));
    }return List.copyOf(ends);}
    /** Snapshot terrain-aware geometry while extracting the frame, before render submission. */
    public static List<List<Vec3>> paths(BlockPos pos,float partial){return paths(pos,partial,Vec3.ZERO);}
    public static List<List<Vec3>> paths(BlockPos pos,float partial,Vec3 modelOffset){
        var mc=Minecraft.getInstance();var paths=new ArrayList<List<Vec3>>();
        for(Vec3 end:ends(pos,partial))paths.add(HoseCurve.points(end.subtract(modelOffset),p->{
            p=p.add(modelOffset);
            Vec3 world=p.add(Vec3.atLowerCornerOf(pos));double floor=Double.NEGATIVE_INFINITY;
            int x=net.minecraft.util.Mth.floor(world.x),z=net.minecraft.util.Mth.floor(world.z);
            for(int y=net.minecraft.util.Mth.floor(world.y+1);y>=net.minecraft.util.Mth.floor(world.y)-3;y--){
                BlockPos block=new BlockPos(x,y,z);if(block.equals(pos))continue;
                for(var box:mc.level.getBlockState(block).getCollisionShape(mc.level,block).toAabbs()){
                    double lx=world.x-x,lz=world.z-z;
                    if(lx>=box.minX-.04&&lx<=box.maxX+.04&&lz>=box.minZ-.04&&lz<=box.maxZ+.04)
                        floor=Math.max(floor,y+box.maxY-pos.getY());
                }
            }
            return floor;
        }).stream().map(p->p.add(modelOffset)).toList());return List.copyOf(paths);
    }
    public static void submit(List<List<Vec3>> paths,int light,PoseStack pose,SubmitNodeCollector collector){for(var path:paths)collector.submitCustomGeometry(pose,RenderTypes.entityCutout(TEXTURE),new Tube(path,light));}
    private record Tube(List<Vec3> points, int light) implements SubmitNodeCollector.CustomGeometryRenderer {
        @Override
        public void render(PoseStack.Pose pose, VertexConsumer consumer) {
            var rings = HoseMesh.rings(points);
            for (int segment = 0; segment < rings.size()-1; segment++) {
                var a = rings.get(segment);
                var b = rings.get(segment+1);
                for (int side = 0; side < HoseMesh.SIDES; side++) {
                    int next = (side + 1) % HoseMesh.SIDES;
                    // Counter-clockwise from outside: keep the visible wall, not the inside.
                    vertex(consumer, pose, a.vertices().get(side), a.normals().get(side), 0, 0);
                    vertex(consumer, pose, a.vertices().get(next), a.normals().get(next), 0, .1f);
                    vertex(consumer, pose, b.vertices().get(next), b.normals().get(next), .1f, .1f);
                    vertex(consumer, pose, b.vertices().get(side), b.normals().get(side), .1f, 0);
                }
            }
        }

        private void vertex(VertexConsumer consumer, PoseStack.Pose pose, Vec3 position, Vec3 normal, float u, float v) {
            consumer.addVertex(pose, (float) position.x, (float) position.y, (float) position.z)
                .setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
        }
    }
}
