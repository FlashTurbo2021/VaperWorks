package com.createfly.vaporworks.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A short-range selfie camera over the client's existing copy of the world. */
final class CallScene {
    static final int WIDTH = 256;
    static final int HEIGHT = 192;
    static final float FOV = 68;
    static final int RANGE = 10;
    static final int VERTICAL_RANGE = 50;
    static final int MAX_ENTITIES = 40;
    // ~20 fps max: the peer frame is a phone preview, not a game render. Lower cadence keeps the
    // main thread free, which is what made near calls drop to ~5 fps.
    static final long FRAME_INTERVAL = 120_000_000L;
    private static final Direction[] FACES = Direction.values();

    record Lens(Vec3 position, Matrix4f view, Quaternionf orientation, int range, float halfHeight) {
        boolean includes(double x, double y, double z, double margin) {
            double rx = x - position.x;
            double ry = y - position.y;
            double rz = z - position.z;
            double depth = -(view.m02() * rx + view.m12() * ry + view.m22() * rz);
            double horizontal = view.m00() * rx + view.m10() * ry + view.m20() * rz;
            double vertical = view.m01() * rx + view.m11() * ry + view.m21() * rz;
            return depth > -margin && depth <= range + margin
                    && Math.abs(horizontal) <= depth * halfHeight * WIDTH / HEIGHT + margin
                    && Math.abs(vertical) <= depth * halfHeight + margin;
        }
    }

    record Block(BlockPos pos, BlockState state) {}

    static Lens lens(ClientLevel level, Player subject, float delta) {
        return lens(level, subject, delta, RANGE, FOV, 2.2);
    }

    static Lens lens(ClientLevel level, Player subject, float delta, int range, float fov, double distance) {
        return lens(level, subject, delta, range, fov, distance, false);
    }

    /**
     * @param selfie true frames the caller himself (phone held out, facing back at its owner),
     *               false is the ordinary call view from the handset looking forward.
     */
    static Lens lens(ClientLevel level, Player subject, float delta, int range, float fov, double distance,
                     boolean selfie) {
        return lens(level, subject, delta, range, fov, distance, selfie, subject);
    }

    /**
     * @param selfie true frames the caller himself (handset turned back at its owner).
     * @param focus  the person that must be in frame: the caller for selfie, the peer otherwise.
     */
    static Lens lens(ClientLevel level, Player subject, float delta, int range, float fov, double distance,
                     boolean selfie, Player focus) {
        Vec3 body = focus.getPosition(delta);
        Vec3 eye = body.add(0, focus.getEyeHeight(), 0);
        Vec3 facing = Vec3.directionFromRotation(0, focus.getViewYRot(delta));
        Vec3 side = new Vec3(-facing.z, 0, facing.x);
        // Handset held out at arm's length, a little to the caller's left and below the eyes.
        Vec3 position = eye.add(facing.scale(distance)).subtract(side.scale(.30)).add(0, -.28, 0);
        // Aim at the middle of the focused player so that person always fills the frame.
        Vec3 target = body.add(0, focus.getBbHeight() * .62, 0);
        Vec3 aim = target.subtract(position).normalize();
        Matrix4f view = new Matrix4f().lookAlong((float)aim.x, (float)aim.y, (float)aim.z, 0, 1, 0);
        return new Lens(position, view, view.getNormalizedRotation(new Quaternionf()).conjugate(),
                range, (float) Math.tan(Math.toRadians(fov / 2)));
    }

    static List<Block> blocks(ClientLevel level, Lens lens) {
        BlockPos origin = BlockPos.containing(lens.position);
        List<Block> visible = new ArrayList<>();
        int range = lens.range();
        // Vertical slice around the speaker: 50 blocks up and 50 down, not the whole world column.
        int firstY = Math.max(origin.getY() - VERTICAL_RANGE, level.getMinY());
        int lastY = Math.min(origin.getY() + VERTICAL_RANGE, level.getMaxY());
        // Only chunks the client really has loaded: sending "empty" ground for unseen chunks
        // produced the frozen landscape when the other player flew away.
        for (int x = origin.getX() - range; x <= origin.getX() + range; x++) {
            for (int z = origin.getZ() - range; z <= origin.getZ() + range; z++) {
                if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) continue;
                if (!level.isLoaded(new BlockPos(x, origin.getY(), z))) continue;
                for (int y = firstY; y <= lastY; y++) {
                    if (!lens.includes(x + .5, y + .5, z + .5, 1)) continue;
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || enclosed(level, pos, state)) continue;
                    visible.add(new Block(pos, state));
                }
            }
        }
        if (visible.size() <= 600) return visible;
        visible.sort(Comparator.comparingDouble(block -> block.pos.distToCenterSqr(lens.position)));
        return visible.subList(0, 600);
    }

    static int light(ClientLevel level, BlockPos pos, LightLayer layer) {
        int value = level.getBrightness(layer, pos);
        for (Direction face : FACES) {
            if (value == 15) break;
            value = Math.max(value, level.getBrightness(layer, pos.relative(face)));
        }
        return value;
    }

    private static boolean enclosed(ClientLevel world, BlockPos pos, BlockState state) {
        if (!state.isSolidRender()) return false;
        for (Direction direction : FACES) {
            if (!world.getBlockState(pos.relative(direction)).isSolidRender()) return false;
        }
        return true;
    }
}
