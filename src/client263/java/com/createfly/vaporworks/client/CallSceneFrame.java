package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

import java.io.*;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** Bounded 3D scene in coordinates relative to the sender's position. No chunks or images are transferred. */
record CallSceneFrame(CallScene.Lens lens, Vector4f sky, List<Cell> blocks,
                      List<Figure> figures, WeatherRenderState weather, List<Puff> vapor,
                      long streamId, BlockPos offset, boolean legacyDelta) {
    private static final int VERSION = 6;
    private static final int DETAILS_VERSION = 5;
    private static final int PREVIOUS_VERSION = 4;
    private static final EquipmentSlot[] EQUIPMENT = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int MAX_BLOCKS = 600;
    private static final int MAX_FIGURES = 32;
    private static final int MAX_PUFFS = 72;
    private static final int MAX_WEATHER = 160;
    private static final int MAX_ENCODED = 22_000;

    record Cell(BlockPos pos, int model, int light, int[] tints) {}
    record Puff(Vec3 pos, float size, int color, int light) {}
    record Figure(int id, int type, Vec3 pos, float yaw, float pitch, float bodyYaw, Pose pose,
                  int light, String emote, List<Integer> items, CallSceneFigureVisual visual) {
        Figure(int id, int type, Vec3 pos, float yaw, float pitch, float bodyYaw, Pose pose,
               int light, String emote, List<Integer> items) {
            this(id, type, pos, yaw, pitch, bodyYaw, pose, light, emote, items, CallSceneFigureVisual.EMPTY);
        }
    }

    static CallSceneFrame collect(Minecraft mc) {
        return collect(mc, mc.player.blockPosition(), 0);
    }

    static CallSceneFrame collect(Minecraft mc, BlockPos streamOrigin, long streamId) {
        var player = mc.player;
        var level = mc.level;
        var origin = player.blockPosition();
        Vec3 offset = Vec3.atLowerCornerOf(origin);
        var actual = CallWorldCamera.selfieLens(level, player, 1);
        var lens = lens(actual.position().subtract(offset), actual.orientation());
        var color = level.environmentAttributes().getValue(EnvironmentAttributes.SKY_COLOR, actual.position());
        var weather = new WeatherRenderState();
        if (level.getRainLevel(1) > 0) {
            // The vanilla extractor finds rain and snow columns using the sender's biome and roofs.
            WeatherEffectRenderer renderer = new WeatherEffectRenderer();
            try {
                renderer.extractRenderState(level, 1, actual.position(), weather);
            } finally {
                renderer.close();
            }
        }
        var relativeWeather = new WeatherRenderState();
        relativeWeather.intensity = weather.intensity;
        relativeWeather.radius = weather.radius;
        copyWeather(weather.rainColumns, relativeWeather.rainColumns, origin, MAX_WEATHER);
        copyWeather(weather.snowColumns, relativeWeather.snowColumns, origin, MAX_WEATHER-relativeWeather.rainColumns.size());

        var blocks = new ArrayList<Cell>();
        for (var block : CallWorldCamera.visibleBlocks(level, actual)) {
            var state = block.state();
            if (state.getRenderShape() != RenderShape.MODEL) continue;
            var pos = block.pos();
            var colors = mc.getBlockColors().getTintSources(state);
            int[] tints = new int[Math.min(4, colors.size())];
            for (int i=0; i<tints.length; i++) tints[i] = colors.get(i).colorInWorld(state, level, pos);
            int light = net.minecraft.util.LightCoordsUtil.pack(CallScene.light(level,pos,LightLayer.BLOCK),CallScene.light(level,pos,LightLayer.SKY));
            blocks.add(new Cell(pos.subtract(origin), Block.getId(state), light, tints));
        }

        var figures = new ArrayList<Figure>();
        figures.add(figure(mc, player, offset));
        // Everything around the caller inside the frame range, not only what the narrow lens sees:
        // the far side rebuilds its own camera, so nearby entities and vapour must travel as data.
        Vec3 centre = player.position().add(0, player.getBbHeight()*.5, 0);
        double reach = CallWorldCamera.RANGE * CallWorldCamera.RANGE;
        var around = new AABB(origin).inflate(CallWorldCamera.RANGE);
        level.getEntities(player, around, entity -> !(entity instanceof Player) && CallSceneFigureVisual.visible(entity, player)
                    && entity.position().distanceToSqr(centre) <= reach)
                .stream().sorted(Comparator.comparingDouble(entity->entity.distanceToSqr(actual.position())))
                .limit(MAX_FIGURES-1).forEach(entity->figures.add(figure(mc,entity,offset)));
        var vapor=com.createfly.vaporworks.clientonly.VaporCloudParticle.cameraPuffs(level,centre,MAX_PUFFS)
                .stream().filter(p->p.position().distanceToSqr(centre) <= reach)
                .map(p->new Puff(p.position().subtract(offset),p.size(),p.color(),p.light())).toList();
        return new CallSceneFrame(lens, new Vector4f(color.x(),color.y(),color.z(),1),
                blocks, figures, relativeWeather, vapor, streamId, origin.subtract(streamOrigin), false);
    }

    private static void copyWeather(List<WeatherEffectRenderer.ColumnInstance> source,
                                    List<WeatherEffectRenderer.ColumnInstance> target, BlockPos origin, int limit) {
        source.stream().sorted(Comparator.comparingInt(c -> Math.abs(c.x()-origin.getX())+Math.abs(c.z()-origin.getZ())))
                .limit(limit).forEach(c -> target.add(new WeatherEffectRenderer.ColumnInstance(
                        c.x()-origin.getX(),c.z()-origin.getZ(),c.bottomY()-origin.getY(),c.topY()-origin.getY(),
                        c.uOffset(),c.vOffset(),c.lightCoords())));
    }

    private static Figure figure(Minecraft mc, Entity entity, Vec3 offset) {
        List<Integer> items = new ArrayList<>(EQUIPMENT.length);
        var equipment = new HashMap<Integer, CallSceneItem>();
        if (entity instanceof LivingEntity living) {
            for (int i = 0; i < EQUIPMENT.length; i++) {
                var item = CallSceneItem.capture(living.getItemBySlot(EQUIPMENT[i]));
                items.add(item.id());
                if (item.hasComponents()) equipment.put(i, item);
            }
        }
        return new Figure(entity.getId(), BuiltInRegistries.ENTITY_TYPE.getId(entity.getType()),
                entity.position().subtract(offset), Mth.wrapDegrees(entity instanceof LivingEntity ? entity.getYHeadRot() : entity.getYRot()),
                Mth.wrapDegrees(entity.getXRot()),
                Mth.wrapDegrees(entity.getVisualRotationYInDegrees()),
                CallWorldCamera.gliding(entity) ? Pose.FALL_FLYING : entity.getPose(),
                mc.getEntityRenderDispatcher().getPackedLightCoords(entity, 1), currentEmote(entity), items,
                CallSceneFigureVisual.capture(entity, equipment));
    }

    /** Emote UUID from the optional Emotecraft client API. */
    static String currentEmote(Entity entity) {
        if (!(entity instanceof Player) || !Emotes.present) return "";
        try {
            Class<?> api = Class.forName("io.github.kosmx.emotes.main.mixinFunctions.IPlayerEntity");
            if (!api.isInstance(entity) || !(boolean) api.getMethod("isPlayingEmote").invoke(entity)) return "";
            Object controller = api.getMethod("emotecraft$getEmote").invoke(entity);
            Object animation = controller.getClass().getMethod("getCurrentAnimationInstance").invoke(controller);
            return animation instanceof java.util.function.Supplier<?> id && id.get() instanceof UUID uuid
                    ? uuid.toString() : "";
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return "";
        }
    }

    private static final class Emotes {
        private static final boolean present = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("emotecraft");
    }

    static void updateEmote(Entity entity, float delta, boolean tick) {
        if (!Emotes.present) return;
        try {
            Class<?> api = Class.forName("com.zigythebird.playeranim.accessors.IAnimatedAvatar");
            if (!api.isInstance(entity)) return;
            Object manager = api.getMethod("playerAnimLib$getAnimManager").invoke(entity);
            manager.getClass().getMethod("handleAnimations", float.class, boolean.class, boolean.class)
                    .invoke(manager, delta, tick, false);
        } catch (ReflectiveOperationException | LinkageError ignored) {}
    }

    static CallScene.Lens lens(Vec3 position, Quaternionf orientation) {
        return new CallScene.Lens(position,new Matrix4f().rotation(orientation.conjugate(new Quaternionf())),orientation,
                CallWorldCamera.RANGE,(float)Math.tan(Math.toRadians(CallWorldCamera.FOV/2)));
    }

    static Entity createEntity(Minecraft mc, UUID peer, Figure figure, boolean caller) {
        if (caller) {
            var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(peer);
            return new RemotePlayer(mc.level, info == null
                    ? new com.mojang.authlib.GameProfile(peer, "Caller") : info.getProfile()) {
                @Override
                public boolean isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart part) {
                    var tracked = level().getPlayerByUUID(peer);
                    // A scene-only avatar never receives the game's skin-part entity data.
                    return tracked == null || tracked == this || tracked.isModelPartShown(part);
                }
            };
        }
        var type = BuiltInRegistries.ENTITY_TYPE.byId(figure.type());
        if (type == net.minecraft.world.entity.EntityTypes.ITEM_FRAME
                && figure.visual().decoration() instanceof CallSceneFigureVisual.Frame frame) {
            return new ItemFrame(mc.level, BlockPos.containing(figure.pos()), frame.direction());
        }
        if (type == net.minecraft.world.entity.EntityTypes.GLOW_ITEM_FRAME
                && figure.visual().decoration() instanceof CallSceneFigureVisual.Frame frame) {
            return new ItemFrame(net.minecraft.world.entity.EntityTypes.GLOW_ITEM_FRAME,
                    mc.level, BlockPos.containing(figure.pos()), frame.direction());
        }
        return type == null || type == net.minecraft.world.entity.EntityTypes.PLAYER
                ? null : type.create(mc.level, EntitySpawnReason.LOAD);
    }

    static Figure interpolateFigure(Figure figure, Figure previous, Vec3 shift, float alpha) {
        if (previous == null || alpha >= 1) return figure;
        Vec3 start = previous.pos().add(shift);
        double maxTravel = figure.pose() == Pose.FALL_FLYING ? 34 : 5;
        if (start.distanceToSqr(figure.pos()) > maxTravel * maxTravel) return figure;
        return new Figure(figure.id(), figure.type(), start.lerp(figure.pos(), alpha),
                Mth.rotLerp(alpha, previous.yaw(), figure.yaw()),
                Mth.rotLerp(alpha, previous.pitch(), figure.pitch()),
                Mth.rotLerp(alpha, previous.bodyYaw(), figure.bodyYaw()),
                figure.pose(), figure.light(), figure.emote(), figure.items(), figure.visual());
    }

    static void poseEntity(Entity entity, Figure figure, Figure previous, Vec3 shift, float alpha) {
        var displayed = interpolateFigure(figure, previous, shift, alpha);
        Vec3 pos = displayed.pos();
        float yaw = displayed.yaw(), pitch = displayed.pitch(), body = displayed.bodyYaw();
        entity.snapTo(pos, yaw, pitch);
        entity.setOldPosAndRot();
        entity.setYHeadRot(yaw);
        entity.setYBodyRot(body);
        if (entity instanceof LivingEntity living) {
            living.yHeadRotO = yaw;
            living.yBodyRotO = body;
        }
        entity.setPose(figure.pose());

    }

    static void equip(Entity entity, Figure figure) {
        entity.setInvisible(figure.visual().invisible());
        if (entity instanceof net.minecraft.world.entity.decoration.Cushion cushion && figure.visual().cushion() != null) {
            cushion.setColor(figure.visual().cushion());
        }
        if (entity instanceof ItemFrame frame && figure.visual().decoration() instanceof CallSceneFigureVisual.Frame visual) {
            frame.setItem(visual.item().stack(), false);
            frame.setRotation(visual.rotation());
        }
        if (!(entity instanceof LivingEntity living)) return;
        for (int i = 0; i < figure.items().size(); i++) {
            int id = figure.items().get(i);
            var item = id < 0 ? null : BuiltInRegistries.ITEM.byId(id);
            var appearance = figure.visual().equipment().get(i);
            living.setItemSlot(EQUIPMENT[i], appearance != null ? appearance.stack()
                    : item == null ? ItemStack.EMPTY : new ItemStack(item));
        }
    }

    /** Replays the sender's Emotecraft animation on the reconstructed figure. */
    static void playEmote(Entity entity, String uuid) {
        if (!Emotes.present) return;
        try {
            Class<?> api = Class.forName("io.github.kosmx.emotes.main.mixinFunctions.IPlayerEntity");
            if (!api.isInstance(entity)) return;
            if (uuid.isEmpty()) {
                api.getMethod("stopEmote").invoke(entity);
                return;
            }
            Object controller = api.getMethod("emotecraft$getEmote").invoke(entity);
            controller.getClass().getField("muteNbs").setBoolean(controller, true);
            Class<?> holderType = Class.forName("io.github.kosmx.emotes.main.EmoteHolder");
            Object holder = holderType.getMethod("getEmoteFromUuid", UUID.class).invoke(null, UUID.fromString(uuid));
            if (holder == null) return;
            Object animation = holderType.getMethod("getEmote").invoke(holder);
            api.getMethod("emotecraft$playEmote", animation.getClass(), float.class, boolean.class)
                    .invoke(entity, animation, 0f, false);
        } catch (java.lang.reflect.InvocationTargetException error) {
            ClientMod.LOG.debug("Could not replay relayed emote", error.getCause());
        } catch (ReflectiveOperationException | IllegalArgumentException | LinkageError ignored) {
        }
    }

    String encode() { return encode(true); }

    String encode(boolean details) { return encode(details ? VERSION : PREVIOUS_VERSION); }

    String encode(int version) {
        var buffer = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(new DeflaterOutputStream(buffer))) {
            out.writeByte(version);
            out.writeLong(streamId);
            out.writeInt(offset.getX());
            out.writeInt(offset.getY());
            out.writeInt(offset.getZ());
            writeVec(out,lens.position());
            var q=lens.orientation();
            out.writeFloat(q.x);out.writeFloat(q.y);out.writeFloat(q.z);out.writeFloat(q.w);
            out.writeInt(0xff000000|Math.round(sky.x*255)<<16|Math.round(sky.y*255)<<8|Math.round(sky.z*255));
            out.writeShort(blocks.size());
            for(var c:blocks){
                out.writeByte(c.pos.getX());out.writeByte(c.pos.getY());out.writeByte(c.pos.getZ());
                out.writeInt(c.model);out.writeInt(c.light);
                out.writeByte(c.tints.length);
                for(int tint:c.tints)out.writeInt(tint);
            }
            out.writeByte(figures.size());
            for(var f:figures){
                out.writeInt(f.id);
                out.writeShort(f.type);writeVec(out,f.pos);
                out.writeFloat(f.yaw);out.writeFloat(f.pitch);out.writeFloat(f.bodyYaw);out.writeByte(f.pose.id());
                out.writeInt(f.light);
                out.writeUTF(f.emote.length()>64?"":f.emote);
                out.writeByte(f.items.size());
                for (int item : f.items) out.writeInt(item);
                if (version >= DETAILS_VERSION) f.visual.write(out, version >= VERSION);
            }
            out.writeFloat(weather.intensity);
            out.writeByte(weather.radius);
            writeWeather(out,weather.rainColumns);
            writeWeather(out,weather.snowColumns);
            out.writeByte(vapor.size());
            for(var puff:vapor){
                writeVec(out,puff.pos);out.writeFloat(puff.size);out.writeInt(puff.color);out.writeInt(puff.light);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String encoded=Base64.getEncoder().encodeToString(buffer.toByteArray());
        if (encoded.length() <= MAX_ENCODED) return encoded;
        if (figures.size() <= 1) return "";
        return new CallSceneFrame(lens, sky, blocks, figures.subList(0, Math.max(1, figures.size() / 2)),
                weather, vapor, streamId, offset, legacyDelta).encode(version);
    }

    static CallSceneFrame decode(String encoded) throws IOException {
        if(encoded.length()>MAX_ENCODED)throw new IOException("Phone scene size");
        try(var in=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(encoded))))){
            int version = in.readUnsignedByte();
            if (version < 3 || version > VERSION) throw new IOException("Phone scene version");
            boolean legacy = version == 3;
            long streamId = legacy ? 0 : in.readLong();
            var offset = legacy ? BlockPos.ZERO : new BlockPos(in.readInt(), in.readInt(), in.readInt());
            Vec3 camera=readVec(in);
            var orientation=new Quaternionf(limit(in.readFloat(),1),limit(in.readFloat(),1),limit(in.readFloat(),1),limit(in.readFloat(),1));
            if(orientation.lengthSquared()<.8f)throw new IOException("Phone scene lens");
            int rgb=in.readInt();
            var sky=new Vector4f((rgb>>>16&255)/255f,(rgb>>>8&255)/255f,(rgb&255)/255f,1);
            boolean delta = legacy && in.readUnsignedByte() == 1;
            int count=in.readUnsignedShort();
            if(count>MAX_BLOCKS)throw new IOException("Phone scene block count");
            if(delta&&count!=0)throw new IOException("Phone scene delta");
            var blocks=new ArrayList<Cell>(count);
            for(int i=0;i<count;i++){
                var pos=new BlockPos(in.readByte(),in.readByte(),in.readByte());
                int model=in.readInt(),light=in.readInt(),tintCount=in.readUnsignedByte();
                if(model<0||tintCount>4)throw new IOException("Phone scene block");
                int[] tints=new int[tintCount];
                for(int j=0;j<tints.length;j++)tints[j]=in.readInt();
                blocks.add(new Cell(pos,model,light,tints));
            }
            count=in.readUnsignedByte();
            if(count<1||count>MAX_FIGURES)throw new IOException("Phone scene entity count");
            var figures=new ArrayList<Figure>(count);
            for(int i=0;i<count;i++){
                int id = legacy ? i : in.readInt();
                int type=in.readUnsignedShort();
                Vec3 pos=readVec(in);
                float yaw=limit(in.readFloat(),360), pitch=limit(in.readFloat(),360), bodyYaw=limit(in.readFloat(),360);
                Pose pose=Pose.BY_ID.apply(in.readUnsignedByte());
                int light = legacy ? -1 : in.readInt();
                String emote=in.readUTF();
                if(emote.length()>64)throw new IOException("Phone scene emote");
                int equipmentCount = legacy ? 0 : in.readUnsignedByte();
                if (equipmentCount > EQUIPMENT.length) throw new IOException("Phone scene equipment");
                var items = new ArrayList<Integer>(equipmentCount);
                for (int j = 0; j < equipmentCount; j++) items.add(in.readInt());
                var visual = version >= DETAILS_VERSION ? CallSceneFigureVisual.read(in, EQUIPMENT.length, version >= VERSION)
                        : CallSceneFigureVisual.EMPTY;
                figures.add(new Figure(id, type, pos, yaw, pitch, bodyYaw, pose, light, emote, items, visual));
            }
            var weather=new WeatherRenderState();
            weather.intensity=limit(in.readFloat(),1);
            weather.radius=in.readUnsignedByte();
            if(weather.radius>16)throw new IOException("Phone scene weather radius");
            readWeather(in,weather.rainColumns,MAX_WEATHER);
            readWeather(in,weather.snowColumns,MAX_WEATHER-weather.rainColumns.size());
            count=in.readUnsignedByte();
            if(count>MAX_PUFFS)throw new IOException("Phone scene vapor count");
            var vapor=new ArrayList<Puff>(count);
            for(int i=0;i<count;i++)vapor.add(new Puff(readVec(in),limit(in.readFloat(),32),in.readInt(),in.readInt()));
            if(in.read()!=-1)throw new IOException("Phone scene trailing data");
            return new CallSceneFrame(lens(camera,orientation.normalize()),sky,blocks,figures,weather,vapor,streamId,offset,delta);
        }
    }

    private static void writeVec(DataOutputStream out, Vec3 v) throws IOException {
        out.writeFloat((float)v.x);out.writeFloat((float)v.y);out.writeFloat((float)v.z);
    }
    private static Vec3 readVec(DataInputStream in) throws IOException {
        return new Vec3(limit(in.readFloat(),32),limit(in.readFloat(),32),limit(in.readFloat(),32));
    }
    private static float limit(float n,float max) throws IOException {
        if(!Float.isFinite(n)||Math.abs(n)>max)throw new IOException("Phone scene value");
        return n;
    }
    private static void writeWeather(DataOutputStream out,List<WeatherEffectRenderer.ColumnInstance> columns) throws IOException {
        out.writeByte(columns.size());
        for(var c:columns){
            out.writeByte(c.x());out.writeByte(c.z());out.writeShort(c.bottomY());out.writeShort(c.topY());
            out.writeFloat(c.uOffset());out.writeFloat(c.vOffset());out.writeInt(c.lightCoords());
        }
    }
    private static void readWeather(DataInputStream in,List<WeatherEffectRenderer.ColumnInstance> columns,int max) throws IOException {
        int count=in.readUnsignedByte();
        if(count>max)throw new IOException("Phone scene weather count");
        for(int i=0;i<count;i++)columns.add(new WeatherEffectRenderer.ColumnInstance(
                in.readByte(),in.readByte(),in.readShort(),in.readShort(),limit(in.readFloat(),1e7f),limit(in.readFloat(),1e7f),in.readInt()));
    }
}
