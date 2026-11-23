package com.createfly.vaporworks.client;

import com.createfly.vaporworks.HookahBlockEntity;
import com.createfly.vaporworks.HookahHoseItem;
import com.createfly.vaporworks.Vaporworks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Render-state snapshots keep the render submission independent of mutable world data. */
public final class HookahRenderer implements BlockEntityRenderer<HookahBlockEntity, HookahRenderer.State> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Vaporworks.ID, "textures/item/hookah_hose.png");
    public HookahRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(HookahBlockEntity hookah, State state, float partialTick,
                                    Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderState.extractBase(hookah, state, overlay);
        state.ends.clear();
        if (hookah.getLevel() == null) return;
        Minecraft client = Minecraft.getInstance();
        Vec3 origin = Vec3.atLowerCornerOf(hookah.getBlockPos());
        for (Player player : hookah.getLevel().getEntitiesOfClass(Player.class, new AABB(hookah.getBlockPos()).inflate(6))) {
            if (player.isInvisible() || player.distanceToSqr(Vec3.atCenterOf(hookah.getBlockPos())) > 36) continue;
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack held = player.getItemInHand(hand);
                if (!matches(held, hookah)) continue;
                boolean using = player.isUsingItem() && player.getUsedItemHand() == hand;
                float side = (hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite())
                    == HumanoidArm.RIGHT ? 1 : -1;
                Vec3 look = player.getViewVector(partialTick);
                Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize().scale(side);
                Vec3 end;
                if (player == client.player && client.options.getCameraType().isFirstPerson()) {
                    end = player.getEyePosition(partialTick).add(look.scale(using ? .27 : .55))
                        .add(right.scale(using ? .08 : .33)).add(0, using ? -.19 : -.46, 0);
                } else {
                    end = player.getPosition(partialTick).add(0, using ? player.getEyeHeight() - .18 : .9, 0)
                        .add(look.scale(using ? .28 : .2)).add(right.scale(using ? .14 : .34));
                }
                state.ends.add(end.subtract(origin));
            }
        }
    }

    private boolean matches(ItemStack stack, HookahBlockEntity hookah) {
        if (!(stack.getItem() instanceof HookahHoseItem)) return false;
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.getLong("hookah_pos").orElse(Long.MIN_VALUE) == hookah.getBlockPos().asLong()
            && tag.getString("hookah_id").orElse("").equals(hookah.connectionId())
            && tag.getString("hookah_dimension").orElse("").equals(hookah.getLevel().dimension().identifier().toString());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (Vec3 end : state.ends)
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), new Tube(end, state.lightCoords));
    }

    @Override public boolean shouldRenderOffScreen() { return true; }

    public static final class State extends BlockEntityRenderState {
        final List<Vec3> ends = new ArrayList<>();
    }

    private record Tube(Vec3 end, int light) implements SubmitNodeCollector.CustomGeometryRenderer {
        // Left hose connector in the imported model (Blockbench [5, 11, 8], scaled by 16/33.9).
        private static final Vec3 START = new Vec3((8 + (5 - 8) * (16 / 33.9)) / 16, 11 / 33.9, .5);
        private Vec3 point(double t) {
            Vec3 p = START.lerp(end, t);
            double sag = Math.sin(Math.PI * t) * (.35 + START.distanceTo(end) * .11);
            return new Vec3(p.x, Math.max(.045, p.y - sag), p.z);
        }

        @Override
        public void render(PoseStack.Pose pose, VertexConsumer consumer) {
            for (int segment = 0; segment < 24; segment++) {
                Vec3 a = point(segment / 24.0), b = point((segment + 1) / 24.0);
                Vec3 tangent = b.subtract(a).normalize();
                Vec3 u = tangent.cross(new Vec3(0, 1, 0));
                if (u.lengthSqr() < .001) u = tangent.cross(new Vec3(1, 0, 0));
                u = u.normalize();
                Vec3 v = tangent.cross(u).normalize();
                for (int side = 0; side < 6; side++) {
                    double angle0 = side * Math.PI / 3, angle1 = (side + 1) * Math.PI / 3;
                    Vec3 n0 = u.scale(Math.cos(angle0)).add(v.scale(Math.sin(angle0)));
                    Vec3 n1 = u.scale(Math.cos(angle1)).add(v.scale(Math.sin(angle1)));
                    vertex(consumer, pose, a.add(n0.scale(.022)), n0, 0, 0);
                    vertex(consumer, pose, b.add(n0.scale(.022)), n0, .1f, 0);
                    vertex(consumer, pose, b.add(n1.scale(.022)), n1, .1f, .1f);
                    vertex(consumer, pose, a.add(n1.scale(.022)), n1, 0, .1f);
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
