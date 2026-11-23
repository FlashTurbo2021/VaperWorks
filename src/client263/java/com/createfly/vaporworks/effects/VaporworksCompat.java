package com.createfly.vaporworks.effects;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Optional client particles and shared anvil integration. */
public final class VaporworksCompat {
    private static boolean enabled = FabricLoader.getInstance().isModLoaded("vaporworks")
        && VaporworksCompat.class.getClassLoader().getResource("com/createfly/vaporworks/clientonly/VaporCloudParticle.class") != null;
    public static void registerAnvilItems() {
        if (!enabled) return;
        try { Anvil.register(); }
        catch (LinkageError error) { LoggerFactory.getLogger("vaporfx").warn("Vapor Works Client 2.0.2 for Minecraft 1.21.11 is required for shared anvil presets", error); }
    }
    private static final class Anvil {
        static void register() {
            for (var entry : RenamedItems.entries()) {
                String label = entry.names().stream().filter(n -> n.chars().anyMatch(c -> c > 127)).findFirst().orElse(entry.id());
                com.createfly.vaporworks.clientonly.Catalog.registerExternal(
                    new com.createfly.vaporworks.clientonly.Catalog.Model("vaporfx:" + entry.id(), "Эффекты · " + label,
                        entry.id(), "vaporfx", 0, 0, 0), "minecraft:" + entry.base());
            }
        }
    }
    public static boolean available() { return enabled; }
    public static boolean isExhaling() { return enabled && Clouds.remaining > 0; }
    public static boolean heatedSmoke(Minecraft client, int color, int count) {
        if (!enabled) return false;
        try { Clouds.heat(client, color, count); return true; }
        catch (LinkageError error) { disable(error); return false; }
    }
    public static boolean exhale(Minecraft client, int color, float size, int drawTicks) {
        if (!enabled) return false;
        try { Clouds.start(client, color, size, drawTicks); return true; }
        catch (LinkageError error) { disable(error); return false; }
    }
    public static void remoteSmoke(Minecraft client, net.minecraft.world.entity.player.Player player, int color, float size, boolean exhale) {
        if (!enabled) return;
        try {
            var look = player.getLookAngle();
            var pos = player.getEyePosition().add(look.scale(exhale ? .24 : .42)).add(0, exhale ? -.17 : -.38, 0);
            var motion = look.scale(exhale ? .045 : .005).add(player.getDeltaMovement().scale(.08));
            Clouds.emit(client, pos, motion, color, size, exhale);
        } catch (LinkageError error) { disable(error); }
    }
    public static void tick(Minecraft client) {
        if (!enabled) return;
        try { Clouds.tick(client); }
        catch (LinkageError error) { disable(error); }
    }
    private static void disable(LinkageError error) {
        enabled = false;
        LoggerFactory.getLogger("vaporfx").warn("Incompatible Vapor Works client particle API; using vanilla smoke", error);
    }
    // Keep optional classes out of the outer class's signatures and initialization path.
    private static final class Clouds {
        private static ClientLevel level;
        private static java.util.UUID player;
        private static Vec3 previousMouth;
        private static int remaining, age, color;
        private static float size;
        static void start(Minecraft client, int tint, float strength, int ticks) {
            level = client.level; player = client.player.getUUID(); previousMouth = null;
            color = tint; size = strength; age = 0;
            remaining = com.createfly.vaporworks.SmokeDynamics.durationForDraw(ticks);
        }
        static void heat(Minecraft client, int tint, int count) {
            var p = client.player; var look = p.getLookAngle();
            var mouth = p.getEyePosition().add(look.scale(.42)).add(0, -.38, 0);
            for (int i = 0; i < count; i++) emit(client, mouth, look.scale(.005), tint, .75f, false);
        }
        static void tick(Minecraft client) {
            if (remaining <= 0) return;
            if (client.level != level || client.player == null || !client.player.getUUID().equals(player)
                    || !client.player.isAlive() || client.player.isSpectator() || client.player.isUnderWater()) {
                remaining = 0; previousMouth = null; level = null; player = null; return;
            }
            if (client.isPaused()) return;
            var p = client.player; var look = p.getLookAngle();
            Vec3 mouth = p.getEyePosition().add(look.scale(.24)).add(0, -.17, 0);
            Vec3 previous = previousMouth == null ? mouth : previousMouth;
            int count = com.createfly.vaporworks.SmokeDynamics.trailSections(age++, previous.distanceTo(mouth));
            Vec3 motion = look.scale(.045).add(p.getDeltaMovement().scale(.08));
            for (int i = 0; i < count; i++)
                emit(client, previous.lerp(mouth, (i + 1d) / count), motion, color, size, true);
            previousMouth = mouth;
            if (--remaining == 0) { previousMouth = null; level = null; player = null; }
        }
        static void emit(Minecraft client, Vec3 pos, Vec3 motion, int tint, float strength, boolean trail) {
            var sprite = client.getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.PARTICLES)
                .getSprite(Identifier.fromNamespaceAndPath("vaporworks", "particle/vapor_cloud"));
            var particle = new com.createfly.vaporworks.clientonly.VaporCloudParticle(client.level,
                pos.x, pos.y, pos.z, motion.x, motion.y, motion.z, sprite,
                new com.createfly.vaporworks.clientonly.CloudOptions(tint, strength), client.level.getRandom());
            if (trail) particle.trailSection();
            client.particleEngine.add(particle);
        }
    }
    private VaporworksCompat() {}
}
