package com.createfly.vaporworks;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class HookahContent {
    public static final HookahBlock CLASSIC = block("classic_hookah");
    public static final HookahBlock MODERN = block("modern_hookah");
    public static final HookahBlock ROYAL = block("royal_hookah");
    public static final BlockEntityType<HookahBlockEntity> BLOCK_ENTITY = Registry.register(
        BuiltInRegistries.BLOCK_ENTITY_TYPE, id("hookah"),
        new BlockEntityType<>(HookahBlockEntity::new, Set.of(CLASSIC, MODERN, ROYAL)));
    public static final Item HOSE = item("hookah_hose", HookahHoseItem::new);
    public static final Item TONGS = item("hookah_tongs", props -> new Item(props.stacksTo(1)));
    public static final Item COAL = item("hookah_coal", Item::new);
    public static final Item ASH = item("hookah_ash", Item::new);
    public static final Item BOWL = item("hookah_bowl", Item::new);
    public static final Map<String, HookahTobaccoItem> TOBACCO = tobacco();

    private HookahContent() {}

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(Vaporworks.ID, path); }

    private static HookahBlock block(String name) {
        HookahBlock block = Registry.register(BuiltInRegistries.BLOCK, id(name), new HookahBlock(
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id(name)))
                .strength(1.5f).sound(SoundType.COPPER).noOcclusion()
                .lightLevel(state -> state.getValue(HookahBlock.LIT) ? 5 : 0)));
        item(name, props -> new HookahBlockItem(block, props));
        return block;
    }

    private static <T extends Item> T item(String name, Function<Item.Properties, T> factory) {
        return Registry.register(BuiltInRegistries.ITEM, id(name),
            factory.apply(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)))));
    }

    private static Map<String, HookahTobaccoItem> tobacco() {
        Map<String, HookahTobaccoItem> items = new LinkedHashMap<>();
        String[] names = {"double_apple", "mint", "berry", "grape", "watermelon", "citrus", "tropical", "cola"};
        int[] colors = {0xD1E9B7, 0xBCEDE1, 0xE6BCCF, 0xD2B9E3, 0xF2C6CB, 0xF3DEB2, 0xF4D4AF, 0xDBCBBE};
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            int color = colors[i];
            items.put(name, item("hookah_tobacco_" + name, props -> new HookahTobaccoItem(props, name, color)));
        }
        return Map.copyOf(items);
    }

    public static void init() {}
}
