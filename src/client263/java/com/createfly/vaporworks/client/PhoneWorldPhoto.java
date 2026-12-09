package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientMod;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.function.Consumer;

/** Copies the viewfinder from the world render before Minecraft draws its HUD. */
public final class PhoneWorldPhoto {
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");
    private final Minecraft client;
    private final CameraType previous;
    private final Consumer<String> saved;
    private TextureTarget target, retired;
    private final CallWorldCamera selfieCamera = new CallWorldCamera();
    private long nextFrame;
    private boolean selfie, portrait, requested, saving, capturedSelfie;
    private String status = "";
    private record Crop(int x, int y, int width, int height) {}

    PhoneWorldPhoto(Minecraft client, Consumer<String> saved) {
        this.client = client;
        this.saved = saved;
        previous = client.options.getCameraType();
        client.options.setCameraType(CameraType.FIRST_PERSON);
    }

    boolean selfie() { return selfie; }
    int ratioWidth() { return portrait ? 3 : 4; }
    int ratioHeight() { return portrait ? 4 : 3; }
    String ratio() { return portrait ? "3:4" : "4:3"; }
    void toggleRatio() {
        if (saving) return;
        portrait = !portrait;
        nextFrame = 0;
    }
    String status() { return status; }

    void flip() {
        if (saving) return;
        selfie = !selfie;
        nextFrame = 0;
    }

    void aim(double dx, double dy) {
        if (!saving && client.player != null) client.player.turn(dx * 1.65, dy * 1.65);
    }

    void take() {
        if (saving || client.level == null) return;
        requested = true;
        saving = true;
        status = "Сохранение…";
    }

    private static PhoneWorldPhoto current() {
        return Minecraft.getInstance().gui.screen() instanceof PhoneScreen phone ? phone.worldPhoto() : null;
    }

    public static boolean active() { return current() != null; }

    static RenderTarget handsetFrame() {
        var photo = current();
        return photo == null || photo.capturedSelfie != photo.selfie ? null : photo.target;
    }

    public static void captureWorld() {
        var photo = current();
        if (photo != null) photo.capture();
    }

    private void capture() {
        long now = System.nanoTime();
        if (!requested && now < nextFrame) return;
        nextFrame = now + 33_000_000L;
        RenderTarget source;
        if (selfie) {
            if (client.player == null || client.level == null) return;
            selfieCamera.capture(client, client.player, true);
            if (!selfieCamera.ready(client.player)) {
                if (requested) failed(new IllegalStateException("Selfie view unavailable"));
                return;
            }
            source = selfieCamera.renderTarget();
        } else {
            source = client.gameRenderer.mainRenderTarget();
        }
        if (source.width < ratioWidth() || source.height < ratioHeight()) return;
        try {
            if (retired != null) {
                retired.destroyBuffers();
                retired = null;
            }
            if (target == null || target.width != source.width || target.height != source.height) {
                var replacement = new TextureTarget("Phone photo viewfinder", source.width, source.height,
                        source.getColorTexture().getFormat(), null);
                retired = target;
                target = replacement;
            }
            // Minecraft 26.3's OpenGL copy uses the extents as rectangle endpoints.
            // Copy at the origin and use the same centered crop for the preview and saved photo.
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                    source.getColorTexture(), target.getColorTexture(), 0, 0, 0, 0, 0, source.width, source.height);
            capturedSelfie = selfie;
            if (requested) save();
        } catch (RuntimeException error) {
            failed(error);
            nextFrame = now + 1_000_000_000L;
        }
    }

    void draw(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, 0xff11151b);
        if (handsetFrame() == null || w <= 0 || h <= 0) return;
        Crop crop = crop(target);
        float scale = Math.min((float) w / crop.width, (float) h / crop.height);
        int dw = Math.max(1, Math.round(crop.width * scale));
        int dh = Math.max(1, Math.round(crop.height * scale));
        int dx = x + (w - dw) / 2, dy = y + (h - dh) / 2;
        float u0 = (float) crop.x / target.width, v0 = (float) crop.y / target.height;
        float u1 = (float) (crop.x + crop.width) / target.width;
        float v1 = (float) (crop.y + crop.height) / target.height;
        graphics.blit(target.getColorTextureView(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
                dx, dy, dx + dw, dy + dh, u0, u1, 1 - v0, 1 - v1);
    }

    private Crop crop(RenderTarget frame) {
        int unit = Math.min(frame.width / ratioWidth(), frame.height / ratioHeight());
        int width = ratioWidth() * unit, height = ratioHeight() * unit;
        return new Crop((frame.width - width) / 2, (frame.height - height) / 2, width, height);
    }

    private void save() {
        requested = false;
        String file = LocalDateTime.now().format(FILE_TIME) + "_phone_" + UUID.randomUUID().toString().substring(0, 8) + ".png";
        var path = client.gameDirectory.toPath().resolve("screenshots").resolve(file);
        var frame = target;
        if (frame == null) { requested = false; saving = false; return; }
        Crop crop = crop(frame);
        Screenshot.takeScreenshot(frame, image -> net.minecraft.util.Util.ioPool().execute(() -> {
            try (image; var picture = new NativeImage(image.format(), crop.width, crop.height, false)) {
                Files.createDirectories(path.getParent());
                image.copyRect(picture, crop.x, crop.y, 0, 0, crop.width, crop.height, false, false);
                picture.writeToFile(path);
                client.execute(() -> {
                    PhonePictureView.invalidateFiles();
                    if (current() == this) saved.accept(file);
                });
            } catch (IOException | RuntimeException error) {
                client.execute(() -> failed(error));
            }
        }));
    }

    private void failed(Exception error) {
        ClientMod.LOG.warn("Could not capture phone photo", error);
        requested = saving = false;
        status = "Снимок недоступен";
    }

    void close() {
        client.options.setCameraType(previous);
        if (target != null) target.destroyBuffers();
        if (retired != null) retired.destroyBuffers();
        target = retired = null;
        selfieCamera.close();
    }
}
