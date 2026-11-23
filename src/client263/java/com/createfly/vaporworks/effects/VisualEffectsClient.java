package com.createfly.vaporworks.effects;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class VisualEffectsClient implements ClientModInitializer {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static int renderedFrames;
    public static VisualState state = new VisualState();
    private static Path saveFile;
    private static String context;
    @Override public void onInitializeClient() {
        RenamedItems.load();
        VaporworksCompat.registerAnvilItems();
        ClientTickEvents.END_CLIENT_TICK.register(VisualEffectsClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
    }
    private static void tick(Minecraft client) {
        VaporworksCompat.tick(client);
        VisualSync.tick(client);
        if (client.player == null || client.level == null) {
            if (context != null) { save(); context = null; saveFile = null; state = new VisualState(); ClientUse.reset(client); }
            return;
        }
        String world = client.getCurrentServer() != null ? "server:" + client.getCurrentServer().ip
            : client.getSingleplayerServer() != null ? "world:" + client.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize()
            : "connection:" + client.getConnection().getServerData();
        String key = world + ":" + client.player.getUUID();
        if (!key.equals(context)) {
            save(); ClientUse.reset(client); context = key; state = new VisualState();
            try {
                String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
                saveFile = FabricLoader.getInstance().getConfigDir().resolve("vaporfx-client").resolve(hash + ".json");
                if (Files.isRegularFile(saveFile)) {
                    VisualState loaded = GSON.fromJson(Files.readString(saveFile), VisualState.class);
                    if (loaded != null && loaded.tolerance != null && loaded.lastDose != null && loaded.highUntil != null
                            && loaded.tolerance.length == 3 && loaded.lastDose.length == 3 && loaded.highUntil.length == 3) state = loaded;
                }
            } catch (Exception e) { LoggerFactory.getLogger("vaporfx").warn("Cannot load local visual state", e); }
        }
        if (!client.isPaused()) { state.tick(); ClientUse.tick(client); }

        if (state.ticks % 200 == 0) save();
    }
    public static void save() {
        if (saveFile == null) return;
        try {
            Files.createDirectories(saveFile.getParent());
            Path temporary = saveFile.resolveSibling(saveFile.getFileName() + ".tmp");
            Files.writeString(temporary, GSON.toJson(state));
            try { Files.move(temporary, saveFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temporary, saveFile, StandardCopyOption.REPLACE_EXISTING); }
        } catch (Exception e) { LoggerFactory.getLogger("vaporfx").warn("Cannot save local visual state", e); }
    }
}
