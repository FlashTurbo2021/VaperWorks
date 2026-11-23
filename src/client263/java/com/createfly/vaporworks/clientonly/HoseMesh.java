package com.createfly.vaporworks.clientonly;

import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

/** Shared cross sections keep adjacent tube faces watertight at terrain bends. */
public final class HoseMesh {
    public static final int SIDES = 6;
    public static final double RADIUS = .022;
    public record Ring(List<Vec3> vertices, List<Vec3> normals) {}

    public static List<Ring> rings(List<Vec3> path) {
        if (path.size() < 2) return List.of();
        var result = new ArrayList<Ring>(path.size());
        Vec3 previousU = null;
        for (int i = 0; i < path.size(); i++) {
            Vec3 center = path.get(i);
            Vec3 before = center.subtract(path.get(Math.max(0, i - 1))).normalize();
            Vec3 after = path.get(Math.min(path.size() - 1, i + 1)).subtract(center).normalize();
            Vec3 tangent = before.add(after).normalize();
            if (tangent.lengthSqr() < 1e-10) tangent = after.lengthSqr() > 1e-10 ? after : before;
            if (tangent.lengthSqr() < 1e-10) tangent = new Vec3(0, 1, 0);
            // Transport the previous frame instead of switching axes at vertical bends.
            Vec3 u = previousU == null ? Vec3.ZERO : previousU.subtract(tangent.scale(previousU.dot(tangent)));
            if (u.lengthSqr() < 1e-10) {
                Vec3 axis = Math.abs(tangent.y) < .9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
                u = tangent.cross(axis);
            }
            u = u.normalize();
            Vec3 v = tangent.cross(u).normalize();
            previousU = u;
            var vertices = new ArrayList<Vec3>(SIDES);
            var normals = new ArrayList<Vec3>(SIDES);
            for (int side = 0; side < SIDES; side++) {
                double angle = side * (2 * Math.PI / SIDES);
                Vec3 normal = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
                normals.add(normal);
                vertices.add(center.add(normal.scale(RADIUS)));
            }
            result.add(new Ring(List.copyOf(vertices), List.copyOf(normals)));
        }
        return List.copyOf(result);
    }

    private HoseMesh() {}
}
