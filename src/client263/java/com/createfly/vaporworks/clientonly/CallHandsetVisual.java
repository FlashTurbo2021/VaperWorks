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

    private static Screen screen(String model, boolean unfolded) {
        if (unfolded) {
            switch (model) {
                case "handset_008", "handset_010": return new Screen(.42f, .45f, 15.58f, 15.55f, 7.30f);
                case "handset_009": return new Screen(4.1f, .43f, 11.9f, 15.57f, 7.30f);
            }
        }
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
        return local ? LOCAL_POPUP.value(PhoneCallView.localFrontCamera()) : PEER_POPUP.value(VoiceBridgeCalls.peerCamera());
    }

    public static float extensionFor(net.minecraft.world.entity.player.Player player) {
        if (player == Minecraft.getInstance().player) return extension(true);
        if (HandsetPresence.front(player)) return 1f;
        return player.getUUID().equals(VoiceBridgeCalls.videoPeer()) ? extension(false) : 0f;
    }

    public static boolean unfoldedFor(net.minecraft.world.entity.player.Player player) {
        return player == Minecraft.getInstance().player ? PhoneHandMode.unfolded() : HandsetPresence.unfolded(player);
    }
    private static final float SCREEN_LEFT = -.415f, SCREEN_RIGHT = .415f;
    private static final float SCREEN_BOTTOM = -.754f, SCREEN_TOP = .787f;
    private static final float HANDSET_X = -.411f, HANDSET_Y = -.048f, HANDSET_Z = -.71f;

    private CallHandsetVisual() {}

    /** Keeps the handset inside narrow game windows while keeping the grip aligned. */
    public static float horizontalAdjustment() {
        var window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        float wide = wideOpen(PhoneCallView.handset(Minecraft.getInstance().player).model()) ? .06f : 0;
        return wide + .52f * (1 - Math.min(1, aspect / 1.65f));
    }

    public static void submit(PoseStack pose, SubmitNodeCollector out, int light, float horizontalAdjustment) {
        pose.pushPose();
        pose.translate(HANDSET_X + horizontalAdjustment, HANDSET_Y, HANDSET_Z);
        pose.rotate(Axis.YP.rotationDegrees(6));
        pose.rotate(Axis.XP.rotationDegrees(-4));
        pose.rotate(Axis.ZP.rotationDegrees(-5));

        var handset = PhoneCallView.handset(Minecraft.getInstance().player);
        boolean unfolded = PhoneHandMode.unfolded();
        float size = wideOpen(handset.model()) ? .27f : .31f;
        pose.scale(size, size, size);
        shell(pose, out, light, handset, extension(true), unfolded);
        Screen screen = screen(handset.model(), unfolded);
        screen.position(pose);
        float radius = handset.model().equals(PhoneHandset.MI_9T) ? .054f : .093f;
        boolean showLauncher = PhoneHandMode.raised() && PhoneCallView.showingHandMenu() && !PhoneCallView.showingCallHandset();
        if (!showLauncher) display(pose, out, SHELL, 0xff0a0e15, radius, 0);
        if (PhoneCallView.screenReady()) {
            float aspect = screen.aspect();
            float sourceAspect = CallScreenTexture.aspect();
            if (Math.abs(aspect / sourceAspect - 1) < .03f) {
                display(pose, out, CallScreenTexture.ID, -1, radius, .003f);
            } else {
                float halfWidth = (SCREEN_RIGHT - SCREEN_LEFT) / 2 * Math.min(1, sourceAspect / aspect);
                float halfHeight = (SCREEN_TOP - SCREEN_BOTTOM) / 2 * Math.min(1, aspect / sourceAspect);
                float center = (SCREEN_BOTTOM + SCREEN_TOP) / 2;
                out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(CallScreenTexture.ID), (p, c) ->
                        panel(c, p, 0xf000f0, -1, -halfWidth, center-halfHeight, halfWidth, center+halfHeight,
                                FRONT + .003f, 0, 1, 0, 1));
            }
        }
        if (PhoneCallView.showingCallHandset()) {
            caption(pose, out, PhoneCallView.peerName(), .663f, .012f);
            caption(pose, out, PhoneCallView.handsetStatus(), .554f, .008f);
            if (!PhoneHandMode.raised()) caption(pose, out, PhoneCallView.handsetKey(), -.623f, .010f);
            else menu(pose, out);
        } else if (showLauncher) {
            launcher(pose, out, screen.aspect(), radius);
        }
        frontCamera(pose, out, handset.model(), unfolded);
        pose.popPose();
    }

    private static boolean wideOpen(String model) {
        return PhoneHandMode.unfolded() && (model.equals("handset_008") || model.equals("handset_010"));
    }

    private static void display(PoseStack pose, SubmitNodeCollector out, Identifier texture, int color, float radius, float lift) {
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (p, c) -> {
            float height = SCREEN_TOP - SCREEN_BOTTOM;
            float z = FRONT + .002f + lift;
            panel(c, p, 0xf000f0, color, SCREEN_LEFT, SCREEN_BOTTOM + radius, SCREEN_RIGHT, SCREEN_TOP - radius,
                    z, 0, 1, radius / height, 1 - radius / height);
            for (int i = 0; i < 5; i++) {
                float low = radius * i / 5, high = radius * (i + 1) / 5;
                float inset = radius - (float)Math.sqrt(radius * radius - (radius-low)*(radius-low));
                float u = inset / (SCREEN_RIGHT - SCREEN_LEFT);
                panel(c, p, 0xf000f0, color, SCREEN_LEFT + inset, SCREEN_BOTTOM + low, SCREEN_RIGHT - inset, SCREEN_BOTTOM + high,
                        z, u, 1-u, low/height, high/height);
                panel(c, p, 0xf000f0, color, SCREEN_LEFT + inset, SCREEN_TOP - high, SCREEN_RIGHT - inset, SCREEN_TOP - low,
                        z, u, 1-u, 1-high/height, 1-low/height);
            }
        });
    }

    private static void launcher(PoseStack pose, SubmitNodeCollector out, float aspect, float radius) {
        var launcher = PhoneHandMode.launcher();
        if (launcher == null) return;
        display(pose, out, launcher.wallpaper(), -1, radius, 0);
        var time = java.time.LocalTime.now();
        caption(pose, out, "%02d:%02d".formatted(time.getHour(), time.getMinute()), .686f, .008f);
        if (PhoneHandMode.locked()) {
            caption(pose, out, "Enter", -.25f, .013f);
            return;
        }
        var apps = PhoneHandMode.apps();
        float iconAspect = (SCREEN_TOP - SCREEN_BOTTOM) * aspect / (SCREEN_RIGHT - SCREEN_LEFT);
        float width = Math.min(.155f, .156f / iconAspect);
        float height = width * iconAspect;
        for (int i = 0; i < apps.size(); i++) {
            var app = apps.get(i);
            int position = app.position();
            float x = (position % 4 - 1.5f) * .184f;
            float y = SCREEN_TOP - launcher.iconY(position) * (SCREEN_TOP - SCREEN_BOTTOM);
            int color = i == PhoneHandMode.focus() ? launcher.accent() : 0;
            if (color != 0) tile(pose, out, SHELL, color, x, y + .009f, width + .036f, height + .029f, .004f);
            tile(pose, out, app.icon() == null ? SHELL : app.icon(),
                    app.icon() == null ? app.color() : -1, x, y, width, height, .005f);
            if (position < 16 || app.icon() == null) {
                pose.pushPose();
                pose.translate(x, 0, 0);
                caption(pose, out, app.label(), y - height - .018f, .0065f, .174f);
                pose.popPose();
            }
        }
        if (launcher.pages() > 1)
            caption(pose, out, (PhoneHandMode.page() + 1) + "/" + launcher.pages(), -.66f, .006f);
    }

    private static void frontCamera(PoseStack pose, SubmitNodeCollector out, String model, boolean unfolded) {
        if (model.equals(PhoneHandset.MI_9T) || model.equals("handset_009") && !unfolded) return;
        boolean notch = model.equals("handset_013");
        boolean island = model.equals("handset_001") || model.equals("handset_004") || model.equals("handset_005");
        float x = model.equals("handset_008") && !unfolded ? .28f : 0;
        float width = notch ? .24f : island ? .169f : .053f;
        float y = notch ? .786f : .763f;
        tile(pose, out, SHELL, 0xff040609, x, y, width, .043f, .009f);
        tile(pose, out, SHELL, 0xff253750, x + (island || notch ? .035f : 0), y - .013f, .019f, .017f, .010f);
    }

    private static void tile(PoseStack pose, SubmitNodeCollector out, Identifier texture, int color,
                             float x, float y, float width, float height, float layer) {
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (p, c) ->
                panel(c, p, 0xf000f0, color, x - width / 2, y - height, x + width / 2, y,
                        FRONT + layer, 0, 1, 0, 1));
    }

    private static void menu(PoseStack pose, SubmitNodeCollector out) {
        var apps = PhoneHandMode.labels();
        int focus = PhoneHandMode.selected();
        float start = -.40f;
        for (int i = 0; i < apps.size(); i++) {
            float x = (i % 2 == 0 ? -.19f : .19f);
            float y = start - i / 2 * .18f;
            int color = i == focus ? 0xff426ec2 : 0xe5162334;
            out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(SHELL), (p, c) ->
                    panel(c, p, 0xf000f0, color, x - .178f, y - .108f, x + .178f, y + .037f,
                            FRONT + .004f, 0, 1, 0, 1));
            pose.pushPose();
            pose.translate(x, 0, 0);
            caption(pose, out, apps.get(i), y, .0085f, .32f);
            pose.popPose();
        }
    }

    public static void submitInLeftHand(PoseStack pose, SubmitNodeCollector out, int light,
                                        PhoneHandset handset, float extension, boolean unfolded) {
        pose.translate(.025f, .52f, -.10f);
        pose.rotate(Axis.XP.rotationDegrees(66));
        pose.rotate(Axis.YP.rotationDegrees(12));
        pose.rotate(Axis.ZP.rotationDegrees(180));
        pose.scale(.23f, .23f, .23f);
        pose.translate(0, .52f, 0);
        shell(pose, out, light, handset == null ? PhoneHandset.DEFAULT : handset, extension, unfolded);
    }

    private static void shell(PoseStack pose, SubmitNodeCollector out, int light, PhoneHandset handset, float extension, boolean unfolded) {
        pose.pushPose();
        pose.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
        pose.rotate(Axis.YP.rotationDegrees(180));
        String id = handset.model();
        if (unfolded && PhoneHandMode.foldable(id)) id += "_open";
        submitModel(pose, out, light, handset, id);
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
        pose.translate(HANDSET_X + horizontalAdjustment + .102f, HANDSET_Y - .228f, HANDSET_Z + .018f);
        pose.rotate(new Quaternionf().rotationTo(0, 1, 0, .23f, .32f, -.29f));
        pose.scale(.53f, .53f, .53f);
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
