package com.createfly.vaporworks.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/** Renders the existing phone apps into the display material on the held model. */
public final class PhoneHandDisplay {
    private static final GuiRenderState GUI = new GuiRenderState();
    private static final WindowRenderState WINDOW = new WindowRenderState();
    private static TextureTarget target;
    private static GuiRenderer renderer;
    private static boolean drawing;
    private static final Matrix4f inverseFace = new Matrix4f();
    private static float left, right, bottom, top, depth;
    private static boolean positioned;
    private static long nextFrame;
    private static PhoneScreen frameOwner;

    private PhoneHandDisplay() {}

    public static boolean active() {
        var mc = Minecraft.getInstance();
        return mc.options.getCameraType().isFirstPerson()
                && mc.gui.screen() instanceof PhoneScreen phone && phone.handDisplay();
    }

    private static boolean launcherActive() {
        return PhoneHandMode.raised() && PhoneHandMode.launcher() != null
                && PhoneCallView.showingHandMenu() && !PhoneCallView.showingCallHandset();
    }

    static RenderTarget frame() {
        var screen = active() ? Minecraft.getInstance().gui.screen()
                : launcherActive() ? PhoneHandMode.launcher() : null;
        return screen != null && screen == frameOwner ? target : null;
    }

    public static float aspect() {
        var phone = (PhoneScreen) Minecraft.getInstance().gui.screen();
        return (float) Math.max(1, phone.handWidth()) / Math.max(1, phone.handHeight());
    }

    public static void render() {
        var mc = Minecraft.getInstance();
        boolean app = active();
        if ((!app && !launcherActive()) || !PhoneCallView.inHand()) {
            positioned = false;
            frameOwner = null;
            if (target != null) {
                target.destroyBuffers();
                target = null;
            }
            return;
        }
        var phone = app ? (PhoneScreen) mc.gui.screen() : PhoneHandMode.launcher();
        float aspect = com.createfly.vaporworks.clientonly.CallHandsetVisual.displayAspect(
                PhoneCallView.handset(mc.player).model(), PhoneHandMode.unfolded());
        int width = app ? phone.handWidth() : Math.max(236, Math.round(440 * aspect));
        int height = app ? phone.handHeight() : Math.round(width / aspect);
        if (width <= 0 || height <= 0) return;
        long now = System.nanoTime();
        if (frameOwner == phone && target != null && target.width == width && target.height == height && now < nextFrame) return;
        nextFrame = now + 33_333_333;
        if (renderer == null) {
            renderer = new GuiRenderer(GUI, mc.gameRenderer.featureRenderDispatcher(), List.of(
                    new GuiEntityRenderer(mc.getEntityRenderDispatcher()), new GuiSkinRenderer()));
        }
        if (target == null || target.width != width || target.height != height) {
            if (target != null) target.destroyBuffers();
            target = new TextureTarget("Held phone apps", width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
        }
        WINDOW.width = width;
        WINDOW.height = height;
        WINDOW.guiScale = 1;
        // The extractor uses these dimensions to initialize its scissor stack.
        var graphics = new GuiGraphicsExtractor(mc, GUI, -10000, -10000) {
            @Override public int guiWidth() { return WINDOW.width; }
            @Override public int guiHeight() { return WINDOW.height; }
        };
        if (app) phone.extractHandDisplay(graphics);
        else phone.extractHandLauncher(graphics, width, height);
        var oldProjection = RenderSystem.getProjectionMatrixBuffer();
        var oldType = RenderSystem.getProjectionType();
        try {
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                    target.getColorTexture(), new org.joml.Vector4f(.063f, .071f, .098f, 1), target.getDepthTexture(), 0);
            drawing = true;
            renderer.render();
            frameOwner = phone;
        } finally {
            drawing = false;
            RenderSystem.setProjectionMatrix(oldProjection, oldType);
        }
    }

    public static void close() {
        frameOwner = null;
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
        if (renderer != null) {
            renderer.close();
            renderer = null;
        }
    }

    public static RenderTarget guiTarget(RenderTarget original) { return drawing ? target : original; }

    public static WindowRenderState guiWindow(WindowRenderState original) { return drawing ? WINDOW : original; }

    public static void locate(Matrix4f clipFromFace, float l, float r, float b, float t, float z) {
        inverseFace.set(clipFromFace).invert();
        left = l;
        right = r;
        bottom = b;
        top = t;
        depth = z;
        positioned = true;
    }

    static Vector3f pointer(double x, double y) {
        if (!positioned) return new Vector3f(-1, -1, 0);
        var window = Minecraft.getInstance().getWindow();
        float nx = (float) (x * 2 / window.getGuiScaledWidth() - 1);
        float ny = (float) (1 - y * 2 / window.getGuiScaledHeight());
        var near = inverseFace.transformProject(new Vector3f(nx, ny, .75f));
        var ray = inverseFace.transformProject(new Vector3f(nx, ny, .25f)).sub(near);
        near.fma((depth - near.z) / ray.z, ray);
        return new Vector3f((near.x - left) / (right - left), (top - near.y) / (top - bottom), 0);
    }
}
