package com.createfly.vaporworks.clientonly;

import com.createfly.vaporworks.client.CallScreenTexture;
import com.createfly.vaporworks.client.PhoneCallView;
import com.createfly.vaporworks.client.PhoneHandDisplay;
import com.createfly.vaporworks.client.PhoneHandMode;
import com.createfly.vaporworks.client.PhoneHandset;
import com.createfly.vaporworks.client.PhoneWorldPhoto;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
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
    private static final FontDescription PHONE_FONT =
            new FontDescription.Resource(Identifier.fromNamespaceAndPath("vaporworks", "phone"));
    private static final float FRONT = .07f;
    private static final float MODEL_SCALE = 1.55f;
    private static final Popup LOCAL_POPUP = new Popup();
    private static final Popup PEER_POPUP = new Popup();

    private record Screen(float left, float bottom, float right, float top, float depth, float corner) {
        float aspect() { return (right - left) / (top - bottom); }
        float cornerX() { return corner * (SCREEN_RIGHT - SCREEN_LEFT) / (right - left); }
        float cornerY() { return corner * (SCREEN_TOP - SCREEN_BOTTOM) / (top - bottom); }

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
                case "handset_008": return new Screen(.2684f, .45f, 15.7316f, 15.55f, 7.412f, .88f);
                case "handset_010": return new Screen(.42f, .45f, 15.58f, 15.55f, 7.30f, .84f);
                case "handset_009": return new Screen(4.1f, .43f, 11.9f, 15.57f, 7.30f, .72f);
            }
        }
        return switch (model) {
            case "handset_008" -> new Screen(4.0624f, 1.0112f, 11.9376f, 14.9888f, 6.9066f, .85f);
            case "handset_009" -> new Screen(4.27f, 5.76f, 11.73f, 11.63f, 6.09f, .68f);
            case PhoneHandset.MI_9T -> new Screen(4.57f, .44f, 11.43f, 15.70f, 7.51f, .55f);
            default -> new Screen(3.72f, .20f, 12.28f, 15.80f, 6.58f, switch (model) {
                case "handset_001", "handset_004", "handset_005" -> .99f;
                case "handset_003" -> .76f;
                case "handset_006" -> .79f;
                case "handset_007", "handset_011" -> .67f;
                case "handset_010" -> .77f;
                case "handset_012" -> .75f;
                case "handset_013" -> .86f;
                default -> .70f;
            });
        };
    }

    public static float callAspect(String model, boolean unfolded) {
        float aspect = screen(model, unfolded).aspect();
        return aspect > .70f ? 236f / 440f : aspect;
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
    private static final float HANDSET_X = -.411f, HANDSET_Y = -.083f, HANDSET_Z = -.71f;
    private static final float GRIP_Y = -.270f;

    private CallHandsetVisual() {}

    /** Keeps the handset inside narrow game windows while keeping the grip aligned. */
    public static float horizontalAdjustment() {
        var window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        float wide = wideOpen(PhoneCallView.handset(Minecraft.getInstance().player).model()) ? .06f : 0;
        return wide + .52f * (1 - Math.min(1, aspect / 1.65f));
    }

    public static void submit(PoseStack pose, SubmitNodeCollector out, int light, float horizontalAdjustment) {
        var handset = PhoneCallView.handset(Minecraft.getInstance().player);
        boolean unfolded = PhoneHandMode.unfolded();
        // The folded Flip is shorter, so bring its bottom edge down to the grip.
        float gripOffset = !unfolded && handset.model().equals("handset_009") ? -.042f : 0;
        pose.pushPose();
        pose.translate(HANDSET_X + horizontalAdjustment, HANDSET_Y + gripOffset, HANDSET_Z);
        pose.rotate(Axis.YP.rotationDegrees(6));
        pose.rotate(Axis.XP.rotationDegrees(-4));
        pose.rotate(Axis.ZP.rotationDegrees(-5));

        float size = wideOpen(handset.model()) ? .27f : .31f;
        pose.scale(size, size, size);
        shell(pose, out, light, handset, extension(true), unfolded);
        Screen screen = screen(handset.model(), unfolded);
        screen.position(pose);
        boolean apps = PhoneHandDisplay.active();
        if (apps) {
            var game = Minecraft.getInstance().gameRenderer.gameRenderState();
            var camera = game.levelRenderState.cameraRenderState;
            var projection = new net.minecraft.client.renderer.Projection();
            projection.setupPerspective(.05f, camera.depthFar, camera.hudFov,
                    game.windowRenderState.width, game.windowRenderState.height);
            float sourceAspect = PhoneHandDisplay.aspect();
            float halfWidth = (SCREEN_RIGHT - SCREEN_LEFT) / 2 * Math.min(1, sourceAspect / screen.aspect());
            float halfHeight = (SCREEN_TOP - SCREEN_BOTTOM) / 2 * Math.min(1, screen.aspect() / sourceAspect);
            float center = (SCREEN_BOTTOM + SCREEN_TOP) / 2;
            PhoneHandDisplay.locate(projection.getMatrix(new org.joml.Matrix4f()).mul(pose.last().pose()),
                    -halfWidth, halfWidth, center-halfHeight, center+halfHeight, FRONT + .005f);
        }
        boolean showLauncher = !apps && PhoneHandMode.raised() && PhoneCallView.showingHandMenu() && !PhoneCallView.showingCallHandset();
        if (!showLauncher) display(pose, out, SHELL, 0xff0a0e15, screen, 0, false);
        if (PhoneCallView.screenReady()) {
            float aspect = screen.aspect();
            float sourceAspect = CallScreenTexture.aspect();
            if (Math.abs(aspect / sourceAspect - 1) < .001f) {
                display(pose, out, CallScreenTexture.ID, -1, screen, .003f, false);
            } else {
                float halfWidth = (SCREEN_RIGHT - SCREEN_LEFT) / 2 * Math.min(1, sourceAspect / aspect);
                float halfHeight = (SCREEN_TOP - SCREEN_BOTTOM) / 2 * Math.min(1, aspect / sourceAspect);
                float center = (SCREEN_BOTTOM + SCREEN_TOP) / 2;
                out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(CallScreenTexture.ID), (p, c) ->
                        panel(c, p, 0xf000f0, -1, -halfWidth, center-halfHeight, halfWidth, center+halfHeight,
                                FRONT + .003f, 0, 1, 0, 1));
            }
        }
        if (!apps && PhoneCallView.showingCallHandset()) {
            caption(pose, out, Component.literal(PhoneCallView.peerName()), .663f, .012f, .72f, true);
            caption(pose, out, PhoneCallView.handsetStatus(), .554f, .008f);
            menu(pose, out);
        } else if (showLauncher) {
            launcher(pose, out, screen);
        }
        frontCamera(pose, out, handset.model(), unfolded);
        pose.popPose();
    }

    private static boolean wideOpen(String model) {
        return PhoneHandMode.unfolded() && (model.equals("handset_008") || model.equals("handset_010"));
    }

    private static void display(PoseStack pose, SubmitNodeCollector out, Identifier texture, int color,
                                Screen screen, float lift, boolean topDown) {
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (p, c) -> {
            float height = SCREEN_TOP - SCREEN_BOTTOM;
            float radius = screen.cornerY();
            float z = FRONT + .002f + lift;
            panel(c, p, 0xf000f0, color, SCREEN_LEFT, SCREEN_BOTTOM + radius, SCREEN_RIGHT, SCREEN_TOP - radius,
                    z, 0, 1, v(radius / height, topDown), v(1 - radius / height, topDown));
            for (int i = 0; i < 6; i++) {
                float low = radius * i / 6, high = radius * (i + 1) / 6;
                float arc = 1 - (i + .27f) / 6;
                float inset = screen.cornerX() * (1 - (float)Math.sqrt(1 - arc * arc));
                float u = inset / (SCREEN_RIGHT - SCREEN_LEFT);
                panel(c, p, 0xf000f0, color, SCREEN_LEFT + inset, SCREEN_BOTTOM + low, SCREEN_RIGHT - inset, SCREEN_BOTTOM + high,
                        z, u, 1-u, v(low/height, topDown), v(high/height, topDown));
                panel(c, p, 0xf000f0, color, SCREEN_LEFT + inset, SCREEN_TOP - high, SCREEN_RIGHT - inset, SCREEN_TOP - low,
                        z, u, 1-u, v(1-high/height, topDown), v(1-low/height, topDown));
            }
        });
    }

    private static float v(float fromBottom, boolean topDown) { return topDown ? 1 - fromBottom : fromBottom; }

    private static void launcher(PoseStack pose, SubmitNodeCollector out, Screen screen) {
        var launcher = PhoneHandMode.launcher();
        if (launcher == null) return;
        display(pose, out, launcher.wallpaper(), -1, screen, 0, true);
        var time = java.time.LocalTime.now();
        caption(pose, out, "%02d:%02d".formatted(time.getHour(), time.getMinute()), .686f, .008f);
        if (PhoneHandMode.locked()) {
            caption(pose, out, "Enter", -.25f, .013f);
            return;
        }
        var apps = PhoneHandMode.apps();
        float iconAspect = (SCREEN_TOP - SCREEN_BOTTOM) * screen.aspect() / (SCREEN_RIGHT - SCREEN_LEFT);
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
                        FRONT + layer, 0, 1, 1, 0));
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
        var handset = PhoneCallView.handset(Minecraft.getInstance().player);
        boolean unfolded = PhoneHandMode.unfolded();
        var face = screen(handset.model(), unfolded);
        float size = wideOpen(handset.model()) ? .27f : .31f;
        float edge = (8 - face.right()) * MODEL_SCALE * size / 16;
        // Anchor the wrist at the lower outside corner of the physical left hand.
        pose.translate(HANDSET_X + horizontalAdjustment + edge + .017f,
                GRIP_Y - (handset.model().equals("handset_008") && !unfolded ? .018f : 0), HANDSET_Z + .026f);
        pose.rotate(new Quaternionf().rotationTo(0, 1, 0, .12f, .32f, -.38f));
        pose.scale(.46f, .46f, .46f);
        pose.translate(-6 / 16f, -12 / 16f, 0);
    }

    private static void caption(PoseStack pose, SubmitNodeCollector out, String text, float y, float scale) {
        caption(pose, out, text, y, scale, .72f);
    }

    private static void caption(PoseStack pose, SubmitNodeCollector out, String text, float y, float scale, float maxWidth) {
        Component label = Component.literal(text).withStyle(style -> style.withFont(PHONE_FONT));
        caption(pose, out, label, y, scale, maxWidth, false);
    }

    private static void caption(PoseStack pose, SubmitNodeCollector out, Component label, float y,
                                float scale, float maxWidth, boolean shadow) {
        if (label.getString().isEmpty()) return;
        var font = Minecraft.getInstance().font;
        int width = Math.max(1, font.width(label));
        scale = Math.min(scale, maxWidth / width);
        pose.pushPose();
        pose.translate(0, y, FRONT + .007f);
        pose.scale(scale, -scale, scale);
        out.submitText(pose, -width / 2f, 0, label.getVisualOrderText(),
                shadow, Font.DisplayMode.NORMAL, 0xf000f0, 0xffffffff, 0, 0);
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
