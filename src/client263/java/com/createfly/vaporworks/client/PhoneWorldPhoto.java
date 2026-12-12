package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientMod;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.function.Consumer;

/** Owns a world-only viewfinder and saves the same crop the phone displays. */
public final class PhoneWorldPhoto {
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");
    private final Minecraft client;
    private final Consumer<String> saved;
    private RenderTarget target;
    private final CallWorldCamera camera = new CallWorldCamera(2);
    private boolean selfie, portrait, requested, saving, capturedSelfie;
    private String status = "";
    private record Crop(int x, int y, int width, int height) {}

    PhoneWorldPhoto(Minecraft client, Consumer<String> saved) {
        this.client = client;
        this.saved = saved;
    }

    boolean selfie() { return selfie; }
    int ratioWidth() { return portrait ? 3 : 4; }
    int ratioHeight() { return portrait ? 4 : 3; }
    String ratio() { return portrait ? "3:4" : "4:3"; }
    void toggleRatio() {
        if (saving) return;
        portrait = !portrait;
    }
    String status() { return status; }

    void flip() {
        if (saving) return;
        selfie = !selfie;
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

    public static boolean selfieActive() {
        var photo = current();
        return photo != null && photo.selfie;
    }

    static RenderTarget handsetFrame() {
        var photo = current();
        return photo == null || photo.capturedSelfie != photo.selfie ? null : photo.target;
    }

    public static void captureWorld() {
        var photo = current();
        if (photo != null) photo.capture();
    }

    private void capture() {
        if (client.player == null || client.level == null) return;
        camera.captureLocal(client, client.player, !selfie);
        if (!camera.ready(client.player, !selfie)) {
            if (requested) failed(new IllegalStateException("Phone view unavailable"));
            return;
        }
        target = camera.renderTarget();
        capturedSelfie = selfie;
        if (requested) save();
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
        target = null;
        camera.close();
    }
}
