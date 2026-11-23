package com.createfly.vaporworks.clientonly;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Render-thread hand coordinates from the actual animated model, including crouch/slim pivots. */
public final class SmokingPose {
    private static final Map<AvatarRenderState, Vector3f> DIRECTIONS = new WeakHashMap<>();
    private SmokingPose() {}
    public static void update(AvatarRenderState state, ModelPart head, ModelPart arm, float side) {
        Quaternionf rotation = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot);
        Vector3f mouth = new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot)
            .transform(new Vector3f(0, -2, -4.5f)).add(head.x, head.y, head.z);
        Vector3f palm = rotation.transform(new Vector3f(-side, 10, -2), new Vector3f())
            .add(arm.x, arm.y, arm.z);
        Vector3f direction = mouth.sub(palm);
        rotation.conjugate().transform(direction);
        new Quaternionf().rotationX(-(float)Math.PI / 2f).rotateY((float)Math.PI)
            .conjugate().transform(direction);
        DIRECTIONS.put(state, direction);
    }
    public static Vector3f direction(AvatarRenderState state) {
        Vector3f value = DIRECTIONS.get(state);
        return value == null ? null : new Vector3f(value);
    }
}
