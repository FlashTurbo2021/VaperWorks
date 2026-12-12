package com.createfly.vaporworks.clientonly;

import com.createfly.vaporworks.client.CallScreenTexture;
import com.createfly.vaporworks.client.PhoneCallView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;

/** The case and live display sit in the same first-person pose as the left arm. */
public final class CallHandsetVisual {
    private static final Identifier SHELL =
            Identifier.fromNamespaceAndPath("vaporworks", "textures/misc/boombox_white.png");
    private static final float LEFT = -.46f, RIGHT = .46f, BOTTOM = -.81f, TOP = .84f;
    private static final float BACK = -.07f, FRONT = .07f;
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
        pose.scale(.36f, .36f, .36f);

        shell(pose, out, light);
        if (PhoneCallView.screenReady()) {
            float screenAspect = (SCREEN_RIGHT - SCREEN_LEFT) / (SCREEN_TOP - SCREEN_BOTTOM);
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
            caption(pose, out, PhoneCallView.handsetKey(), -.623f, .011f);
        }
        pose.popPose();
    }

    public static void submitInLeftHand(PoseStack pose, SubmitNodeCollector out, int light) {
        pose.translate(.025f, .52f, -.10f);
        pose.rotate(Axis.XP.rotationDegrees(66));
        pose.rotate(Axis.YP.rotationDegrees(12));
        pose.rotate(Axis.ZP.rotationDegrees(180));
        pose.scale(.23f, .23f, .23f);
        pose.translate(0, .52f, 0);
        shell(pose, out, light);
    }

    private static void shell(PoseStack pose, SubmitNodeCollector out, int light) {
        out.submitCustomGeometry(pose, RenderTypes.entitySolid(SHELL), (p, c) -> {
            face(c, p, light, 0xff1f242c, 0, 0, -1, RIGHT, BOTTOM, BACK, LEFT, BOTTOM, BACK, LEFT, TOP, BACK, RIGHT, TOP, BACK);
            face(c, p, light, 0xff303743, -1, 0, 0, LEFT, BOTTOM, BACK, LEFT, BOTTOM, FRONT, LEFT, TOP, FRONT, LEFT, TOP, BACK);
            face(c, p, light, 0xff303743, 1, 0, 0, RIGHT, BOTTOM, FRONT, RIGHT, BOTTOM, BACK, RIGHT, TOP, BACK, RIGHT, TOP, FRONT);
            face(c, p, light, 0xff303743, 0, 1, 0, LEFT, TOP, FRONT, RIGHT, TOP, FRONT, RIGHT, TOP, BACK, LEFT, TOP, BACK);
            face(c, p, light, 0xff303743, 0, -1, 0, LEFT, BOTTOM, BACK, RIGHT, BOTTOM, BACK, RIGHT, BOTTOM, FRONT, LEFT, BOTTOM, FRONT);
            rearCamera(c, p, light, -.36f, .52f, -.10f, .76f, BACK - .012f, 0xff11151b);
            rearCamera(c, p, light, -.31f, .57f, -.16f, .71f, BACK - .016f, 0xff46576a);
            panel(c, p, light, 0xff101419, LEFT, BOTTOM, RIGHT, TOP, FRONT, 0, 1, 0, 1);
            panel(c, p, light, 0xff0a0e15, SCREEN_LEFT, SCREEN_BOTTOM, SCREEN_RIGHT, SCREEN_TOP, FRONT + .001f, 0, 1, 0, 1);
        });
    }

    private static void rearCamera(com.mojang.blaze3d.vertex.VertexConsumer c, PoseStack.Pose p, int light,
                                   float left, float bottom, float right, float top, float z, int color) {
        face(c, p, light, color, 0, 0, -1, right, bottom, z, left, bottom, z, left, top, z, right, top, z);
    }

    public static void positionLeftArm(PoseStack pose, float horizontalAdjustment) {
        // Put the hand under the handset and let the arm extend back toward the player.
        pose.translate(HANDSET_X + horizontalAdjustment + .095f, HANDSET_Y - .205f, HANDSET_Z + .045f);
        pose.rotate(new Quaternionf().rotationTo(0, 1, 0, .23f, .32f, -.29f));
        pose.scale(.66f, .66f, .66f);
        pose.translate(-6 / 16f, -12 / 16f, 0);
    }

    private static void caption(PoseStack pose, SubmitNodeCollector out, String text, float y, float scale) {
        if (text.isEmpty()) return;
        var font = Minecraft.getInstance().font;
        int width = Math.max(1, font.width(text));
        scale = Math.min(scale, .72f / width);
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

    private static void face(com.mojang.blaze3d.vertex.VertexConsumer c, PoseStack.Pose p, int light, int color,
                             int nx, int ny, int nz, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        vertex(c, p, light, color, nx, ny, nz, ax, ay, az, 0, 1);
        vertex(c, p, light, color, nx, ny, nz, bx, by, bz, 1, 1);
        vertex(c, p, light, color, nx, ny, nz, cx, cy, cz, 1, 0);
        vertex(c, p, light, color, nx, ny, nz, dx, dy, dz, 0, 0);
    }

    private static void vertex(com.mojang.blaze3d.vertex.VertexConsumer c, PoseStack.Pose p, int light, int color,
                               int nx, int ny, int nz, float x, float y, float z, float u, float v) {
        c.addVertex(p, x, y, z).setColor(color).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }
}
