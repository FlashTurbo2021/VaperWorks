package com.createfly.vaporworks.clientonly;

import com.createfly.vaporworks.SmokeDynamics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Snapshot nearby moving bodies once per client tick, shared by every smoke particle. */
public final class SmokeFlowField {
    private static ClientLevel currentLevel;
    private static Map<Integer, Vec3> previous = new HashMap<>();
    private static final List<NearbyMover> movers = new ArrayList<>();
    private record NearbyMover(SmokeDynamics.Mover body, double distance) {}

    private SmokeFlowField() {}

    public static void update(ClientLevel level, Vec3 camera) {
        movers.clear();
        if (level != currentLevel) {
            previous.clear();
            currentLevel = level;
        }
        if (level == null) return;
        Map<Integer, Vec3> next = new HashMap<>();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity) || !entity.isAlive() || entity.isSpectator()) continue;
            double distance = entity.distanceToSqr(camera);
            if (distance > 32 * 32) continue;
            Vec3 position = entity.position();
            Vec3 old = previous.get(entity.getId());
            next.put(entity.getId(), position);
            Vec3 motion = old == null ? entity.getDeltaMovement() : position.subtract(old);
            if (motion.lengthSqr() < .000009 || motion.lengthSqr() > 1.44) continue;
            AABB box = entity.getBoundingBox();
            movers.add(new NearbyMover(new SmokeDynamics.Mover(box.minX, box.minY, box.minZ,
                box.maxX, box.maxY, box.maxZ, motion.x, motion.y, motion.z), distance));
        }
        previous = next;
        movers.sort(Comparator.comparingDouble(NearbyMover::distance));
        if (movers.size() > SmokeDynamics.MAX_MOVERS)
            movers.subList(SmokeDynamics.MAX_MOVERS, movers.size()).clear();
    }

    public static SmokeDynamics.Flow sample(double x, double y, double z, float radius) {
        double ax = 0, ay = 0, az = 0, mixing = 0;
        for (NearbyMover mover : movers) {
            SmokeDynamics.Flow flow = SmokeDynamics.wake(mover.body, x, y, z, radius);
            ax += flow.x(); ay += flow.y(); az += flow.z(); mixing = Math.max(mixing, flow.mixing());
        }
        if (mixing == 0) return SmokeDynamics.STILL;
        return new SmokeDynamics.Flow(Math.clamp(ax, -.055, .055), Math.clamp(ay, -.02, .03),
            Math.clamp(az, -.055, .055), mixing);
    }
}
