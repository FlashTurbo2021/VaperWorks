package com.createfly.vaporworks;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CentaurusContent {
    public static final List<String> COLORS = List.of(
        "galaxy_black", "gunmetal_gray", "midnight_blue", "golden_knight", "pink_planet",
        "pink_formless", "moonlit_spire", "ble_bear", "splatoon", "dying_light",
        "champagne", "misty_blue", "platinum", "raven_black", "neon_mint", "cobalt_blue", "baby_pink",
        "samurai", "maple_inari", "autumn_inari", "sakura_fuji", "samurai_will", "sakura_waltz",
        "sakura_dance", "asakusa_bloom", "retro_game", "green_galaxy", "akai_inari", "kogane_inari", "rurouni");
    public static final Item FRAME = Registry.register(BuiltInRegistries.ITEM, id("centaurus_m200_frame"),
        new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("centaurus_m200_frame")))));
    public static final Map<String, VaporDeviceItem> DEVICES = devices();

    private CentaurusContent() {}
    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(Vaporworks.ID, name); }

    private static Map<String, VaporDeviceItem> devices() {
        Map<String, VaporDeviceItem> items = new LinkedHashMap<>();
        for (String color : COLORS) {
            Identifier id = id("centaurus_m200_" + color);
            items.put(color, Registry.register(BuiltInRegistries.ITEM, id,
                new VaporDeviceItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)),
                    VaporDeviceItem.Kind.BOX, 6, 64000, 200, 0, "none", true, 5)));
        }
        return Map.copyOf(items);
    }

    public static void init() {}
}
