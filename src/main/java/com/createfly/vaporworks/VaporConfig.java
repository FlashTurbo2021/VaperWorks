package com.createfly.vaporworks;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;

/** Server-authoritative settings, loaded on server start. */
public final class VaporConfig {
    public static long withdrawalDelayTicks = 12000;

    public static void load() {
        var path = FabricLoader.getInstance().getConfigDir().resolve("vaporworks.properties");
        Properties properties = new Properties();
        try {
            if (Files.exists(path)) {
                try (var reader = Files.newBufferedReader(path)) { properties.load(reader); }
            } else {
                Files.createDirectories(path.getParent());
                properties.setProperty("withdrawalDelaySeconds", "600");
                try (var writer = Files.newBufferedWriter(path)) {
                    properties.store(writer, "Vaporworks server settings. Restart server after editing. Delay: 60..86400 seconds.");
                }
            }
            long seconds = Long.parseLong(properties.getProperty("withdrawalDelaySeconds", "600").trim());
            if (seconds < 60 || seconds > 86400) throw new IllegalArgumentException("withdrawalDelaySeconds must be 60..86400");
            withdrawalDelayTicks = seconds * 20;
        } catch (IOException | IllegalArgumentException exception) {
            withdrawalDelayTicks = 12000;
            org.slf4j.LoggerFactory.getLogger("vaporworks").warn("Cannot load {}; using 600 seconds", path, exception);
        }
    }
}
