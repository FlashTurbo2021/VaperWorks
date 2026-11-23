package com.createfly.vaporworks.client;

import com.createfly.vaporworks.VaporCloudOptions;
import com.createfly.vaporworks.VaporExhalePayload;
import com.createfly.vaporworks.SmokeDynamics;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

public final class VaporExhalationClient {
    private static ClientLevel currentLevel;
    private static final Map<Integer, Breath> breaths = new HashMap<>();

    private static final class Breath {
        final VaporExhalePayload payload;
        int age;
        Vec3 previousMouth;
        Breath(VaporExhalePayload payload) { this.payload = payload; }
    }

    private VaporExhalationClient() {}

    public static void init() {
        PhoneNetwork.receive(VaporExhalePayload.TYPE, (payload, context) ->
            context.client().execute(() -> {
                ClientLevel level = context.client().level;
                if (level == null) return;
                checkLevel(level);
                // Replace only the remaining breath; already released smoke continues dispersing.
                if (breaths.size() < 64 || breaths.containsKey(payload.entityId()))
                    breaths.put(payload.entityId(), new Breath(payload));
            }));
        ClientTickEvents.END_CLIENT_TICK.register(VaporExhalationClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
    }

    private static void checkLevel(ClientLevel level) {
        if (currentLevel != level) {
            breaths.clear();
            currentLevel = level;
        }
    }

    private static void reset() {
        breaths.clear();
        currentLevel = null;
        SmokeFlowField.update(null, Vec3.ZERO);
    }

    private static void tick(Minecraft client) {
        if (client.level == null) { reset(); return; }
        if (client.isPaused()) return;
        ClientLevel level = client.level;
        checkLevel(level);
        SmokeFlowField.update(level, client.player == null ? Vec3.ZERO : client.player.position());
        var iterator = breaths.values().iterator();
        while (iterator.hasNext()) {
            Breath breath = iterator.next();
            VaporExhalePayload payload = breath.payload;
            if (!(level.getEntity(payload.entityId()) instanceof Player player) || !player.isAlive()
                || player.isSpectator() || player.isUnderWater() || breath.age >= payload.duration()) {
                iterator.remove();
                continue;
            }
            if (breath.age > 3 && player.isUsingItem()) {
                iterator.remove();
                continue;
            }
            Vec3 direction=player.getLookAngle();
            Vec3 mouth=player.getEyePosition().add(direction.scale(.24)).add(0,-.17,0);
            Vec3 previous=breath.previousMouth==null?mouth:breath.previousMouth;
            breath.previousMouth=mouth;
            int age=breath.age++;
            if (client.player != null && player.distanceToSqr(client.player) > 32 * 32) continue;
            // Overlapping low-opacity sections form one volume, emitted from the current mouth.
            // Interpolation fills gaps when the player walks; a teleport never draws a smoke line.
            int count=SmokeDynamics.trailSections(age,previous.distanceTo(mouth));
            for(int i=0;i<count;i++){
                Vec3 origin=count==1?mouth:previous.lerp(mouth,(i+1.0)/count);
                Vec3 motion=direction.scale(.045).add(player.getDeltaMovement().scale(.08));
                var particle=client.particleEngine.createParticle(new VaporCloudOptions(payload.color(),payload.size()),
                    origin.x,origin.y,origin.z,motion.x,motion.y,motion.z);
                if(particle instanceof VaporCloudParticle cloud)cloud.trailSection();
            }
        }
    }
}
