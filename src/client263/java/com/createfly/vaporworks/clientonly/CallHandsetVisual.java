package com.createfly.vaporworks.clientonly;

import com.createfly.vaporworks.client.CallScreenTexture;
import com.createfly.vaporworks.client.PhoneCallView;
import com.createfly.vaporworks.client.PhoneHandMode;
import com.createfly.vaporworks.client.PhoneHandset;
import com.createfly.vaporworks.client.PhoneWorldPhoto;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;

/** The case and live display sit in the same first-person pose as the left arm. */
public final class CallHandsetVisual {
    private static final Identifier SHELL =
            Identifier.fromNamespaceAndPath("vaporworks", "textures/misc/boombox_white.png");
    private static final float FRONT = .07f;
    private static final float MODEL_SCALE = 1.55f;
    private static final Popup LOCAL_POPUP = new Popup();
    private static final Popup PEER_POPUP = new Popup();

    private record Screen(float left, float bottom, float right, float top, float depth) {
        float aspect() { return (right - left) / (top - bottom); }

        void position(PoseStack pose) {
            float xScale = (right - left) * MODEL_SCALE / (16 * (SCREEN_RIGHT - SCREEN_LEFT));
            float yScale = (top - bottom) * MODEL_SCALE / (16 * (SCREEN_TOP - SCREEN_BOTTOM));
            float x = (8 - (left + right) / 2) * MODEL_SCALE / 16;
            float y = ((bottom + top) / 2 - 8) * MODEL_SCALE / 16;
            pose.translate(x, y - (SCREEN_BOTTOM + SCREEN_TOP) * yScale / 2,
                    (8 - depth) * MODEL_SCALE / 16 - FRONT + .001f);
            pose.scale(xScale, yScale, 1);
        }
    }

    private static Screen screen(String model) {
        return switch (model) {
            case "handset_008" -> new Screen(3.08f, 1.76f, 12.92f, 14.24f, 6.58f);
            case "handset_009" -> new Screen(4.27f, 5.76f, 11.73f, 11.63f, 6.09f);
            case PhoneHandset.MI_9T -> new Screen(4.57f, .44f, 11.43f, 15.70f, 7.51f);
            default -> new Screen(3.72f, .20f, 12.28f, 15.80f, 6.58f);
        };
    }

    private static final class Popup {
        private boolean open;
        private float start;
        private long changed;

        float value(boolean enabled) {
            long now = System.nanoTime();
            float t = Math.clamp((now - changed) / 220_000_000f, 0, 1);
            float progress = net.minecraft.util.Mth.lerp(t * t * (3 - 2 * t), start, open ? 1f : 0f);
            if (enabled != open) {
                open = enabled;
                start = progress;
                changed = now;
            }
            return progress;
        }
    }

    public static float extension(boolean local) {
        if (local) return LOCAL_POPUP.value(PhoneWorldPhoto.active()
                ? PhoneWorldPhoto.selfieActive() : VoiceBridgeCalls.localCamera());
        return PEER_POPUP.value(VoiceBridgeCalls.peerCamera());
    }
    private static final float SCREEN_LEFT = -.415f, SCREEN_RIGHT = .415f;
    private static final float SCREEN_BOTTOM = -.754f, SCREEN_TOP = .787f;
    private static final float HANDSET_X = -.405f, HANDSET_Y = -.065f, HANDSET_Z = -.64f;

    private CallHandsetVisual() {}

    /** Keeps the handset inside narrow game windows while keeping the grip aligned. */
    public static float horizontalAdjustment() {
        var window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        return .49f * (1 - Math.min(1, aspect / 1.65f));
    }

    public static void submit(PoseStack pose, SubmitNodeCollector out, int light, float horizontalAdjustment) {
        pose.pushPose();
        pose.translate(HANDSET_X + horizontalAdjustment, HANDSET_Y, HANDSET_Z);
        pose.rotate(Axis.YP.rotationDegrees(13));
        pose.rotate(Axis.XP.rotationDegrees(-8));
        pose.rotate(Axis.ZP.rotationDegrees(-5));
        pose.scale(.34f, .34f, .34f);

        var handset = PhoneCallView.handset(Minecraft.getInstance().player);
        shell(pose, out, light, handset, extension(true));
        Screen screen = screen(handset.model());
        screen.position(pose);
        out.submitCustomGeometry(pose, RenderTypes.entitySolid(SHELL), (p, c) ->
                panel(c, p, light, 0xff0a0e15, SCREEN_LEFT, SCREEN_BOTTOM, SCREEN_RIGHT, SCREEN_TOP,
                        FRONT, 0, 1, 0, 1));
        if (PhoneCallView.screenReady()) {
            float screenAspect = screen.aspect();
            float sourceAspect = CallScreenTexture.aspect();
            float u = Math.max(0, (1 - screenAspect / sourceAspect) * .5f);
            float v = Math.max(0, (1 - sourceAspect / screenAspect) * .5f);
            out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(CallScreenTexture.ID), (p, c) ->
                    panel(c, p, 0xf000f0, -1, SCREEN_LEFT, SCREEN_BOTTOM, SCREEN_RIGHT, SCREEN_TOP,
                            FRONT + .002f, u, 1 - u, v, 1 - v));
        }
        if (PhoneCallView.showingCallHandset()) {
            caption(pose, out, PhoneCallView.peerName(), .712f, .013f);
            caption(pose, out, PhoneCallView.handsetStatus(), .592f, .009f);
            if (!PhoneHandMode.raised()) caption(pose, out, PhoneCallView.handsetKey(), -.623f, .011f);
        }
        if (PhoneHandMode.raised() && PhoneCallView.showingHandMenu()) menu(pose, out);
        pose.popPose();
    }

    private static void menu(PoseStack pose, SubmitNodeCollector out) {
        var apps = PhoneHandMode.labels();
        int focus = PhoneHandMode.selected();
        boolean call = PhoneCallView.showingCallHandset();
        float start = call ? -.41f : .45f;
        for (int i = 0; i < apps.size(); i++) {
            float x = (i % 2 == 0 ? -.19f : .19f);
            float y = start - i / 2 * (call ? .20f : .31f);
            int color = i == focus ? 0xff426ec2 : 0xe5162334;
            out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(SHELL), (p, c) ->
                    panel(c, p, 0xf000f0, color, x - .178f, y - .12f, x + .178f, y + .045f,
                            FRONT + .004f, 0, 1, 0, 1));
            pose.pushPose();
            pose.translate(x, 0, 0);
            caption(pose, out, apps.get(i), y, .0085f, .32f);
            pose.popPose();
        }
    }

    public static void submitInLeftHand(PoseStack pose, SubmitNodeCollector out, int light,
                                        PhoneHandset handset, float extension) {
        pose.translate(.025f, .52f, -.10f);
        pose.rotate(Axis.XP.rotationDegrees(66));
        pose.rotate(Axis.YP.rotationDegrees(12));
        pose.rotate(Axis.ZP.rotationDegrees(180));
        pose.scale(.23f, .23f, .23f);
        pose.translate(0, .52f, 0);
        shell(pose, out, light, handset == null ? PhoneHandset.DEFAULT : handset, extension);
    }

    private static void shell(PoseStack pose, SubmitNodeCollector out, int light, PhoneHandset handset, float extension) {
        pose.pushPose();
        pose.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
        pose.rotate(Axis.YP.rotationDegrees(180));
        submitModel(pose, out, light, handset, handset.model());
        if (handset.model().equals(PhoneHandset.MI_9T) && extension > .001f) {
            pose.translate(0, extension * .057f, 0);
            submitModel(pose, out, light, handset, "mi_9t_popup");
        }
        pose.popPose();
    }

    private static void submitModel(PoseStack pose, SubmitNodeCollector out, int light, PhoneHandset handset, String model) {
        var client = Minecraft.getInstance();
        var state = new ItemStackRenderState();
        client.getItemModelResolver().updateForTopItem(state, handset.stack(model),
                ItemDisplayContext.NONE, client.level, null, 0);
        state.submit(pose, out, light, OverlayTexture.NO_OVERLAY, 0);
    }

    public static void positionLeftArm(PoseStack pose, float horizontalAdjustment) {
        // Put the hand under the handset and let the arm extend back toward the player.
        pose.translate(HANDSET_X + horizontalAdjustment + .095f, HANDSET_Y - .205f, HANDSET_Z + .045f);
        pose.rotate(new Quaternionf().rotationTo(0, 1, 0, .23f, .32f, -.29f));
        pose.scale(.66f, .66f, .66f);
        pose.translate(-6 / 16f, -12 / 16f, 0);
    }

    private static void caption(PoseStack pose, SubmitNodeCollector out, String text, float y, float scale) {
        caption(pose, out, text, y, scale, .72f);
    }

    private static void caption(PoseStack pose, SubmitNodeCollector out, String text, float y, float scale, float maxWidth) {
        if (text.isEmpty()) return;
        var font = Minecraft.getInstance().font;
        int width = Math.max(1, font.width(text));
        scale = Math.min(scale, maxWidth / width);
        pose.pushPose();
        pose.translate(0, y, FRONT + .007f);
        pose.scale(scale, -scale, scale);
        out.submitText(pose, -width / 2f, 0, Component.literal(text).getVisualOrderText(),
                true, Font.DisplayMode.NORMAL, 0xf000f0, 0xffffffff, 0, 0);
        pose.popPose();
    }

    private static void panel(com.mojang.blaze3d.vertex.VertexConsumer c, PoseStack.Pose p, int light, int color,
                              float left, float bottom, float right, float top, float z,
                              float u0, float u1, float bottomV, float topV) {
        vertex(c, p, light, color, 0, 0, 1, left, bottom, z, u0, bottomV);
        vertex(c, p, light, color, 0, 0, 1, right, bottom, z, u1, bottomV);
        vertex(c, p, light, color, 0, 0, 1, right, top, z, u1, topV);
        vertex(c, p, light, color, 0, 0, 1, left, top, z, u0, topV);
    }

    private static void vertex(com.mojang.blaze3d.vertex.VertexConsumer c, PoseStack.Pose p, int light, int color,
                               int nx, int ny, int nz, float x, float y, float z, float u, float v) {
        c.addVertex(p, x, y, z).setColor(color).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }
}
