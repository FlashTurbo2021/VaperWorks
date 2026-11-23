package com.createfly.vaporworks;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;

import java.util.function.Function;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

public final class Vaporworks implements ModInitializer {
    public static final String ID = "vaporworks";
    private static final List<String> BASE_FLAVORS = List.of(
        "fog", "cloud", "berry", "mint", "citrus", "grape", "watermelon", "cola",
        "vanilla", "coffee", "tropical", "tobacco", "apple", "ice"
    );
    public static final List<String> PAFOS_FLAVORS = List.of(
        "pineapple_lemon", "watermelon_cherry", "bilberry_buckthorn_cranberry", "grapefruit",
        "blackberry_raspberry_lemon", "kiwi_strawberry_lemon", "coconut_ice_cream",
        "lemon_cactus", "limoncello", "sweet_mint",
        "blackberry_soda", "blackcurrant_soda", "blueberry_buckthorn_cranberry", "blueberry_soda",
        "starfruit", "gabba_kiwi_aloe", "ice_baby", "pineapple_lychee",
        "pomegranate_lime_soda", "sicilian_orange_strawberry", "berry_skittles",
        "strawberry_kiwi_lemon", "cactus_lemon", "cranberry_grape", "gummy_bears",
        "strawberry_watermelon", "bilberry_raspberry_lemon", "cherry_lemon", "cranberry_soda",
        "candy_apple", "exotic", "tropical", "caffeine", "double_apple", "wild_berries",
        "berry_yogurt", "mint_menthol_eucalyptus", "kiwi_lemon", "multifruit",
        "cherry_cola_mint_tea"
    );
    public static final List<String> FLAVORS = Stream.concat(BASE_FLAVORS.stream(), PAFOS_FLAVORS.stream())
        .distinct().toList();
    public static final VaporDeviceItem AURA_DISPOSABLE = device("aura_disposable", VaporDeviceItem.Kind.DISPOSABLE, 12, 6500, 12);
    public static final VaporDeviceItem NOVA_DISPOSABLE = riskyDevice("nova_disposable", 20, 11000, 18, 1500);
    public static final VaporDeviceItem BREEZE_DISPOSABLE = device("breeze_disposable", VaporDeviceItem.Kind.DISPOSABLE, 8, 4000, 9);
    public static final VaporDeviceItem PULSE_DISPOSABLE = riskyDevice("pulse_disposable", 24, 16000, 22, 1500);
    public static final VaporDeviceItem NEON_DISPOSABLE = riskyDevice("neon_disposable", 30, 18000, 25, 1200);
    public static final Map<String, VaporDeviceItem> PAFOS_DEVICES = registerPafosDevices();
    public static final Map<String, VaporDeviceItem> PAFOS_SMART_DEVICES = registerPafosSeries("pafos_smart_", 22, 20000, 24);
    public static final Map<String, VaporDeviceItem> PAFOS_8000_DEVICES = registerPafosSeries("pafos_8000_", 14, 12000, 18);
    public static final Map<String, VaporDeviceItem> PAFOS_TURBO_S_DEVICES = registerPafosSeries("pafos_turbo_s_", 22, 20000, 24);
    public static final VaporDeviceItem ORBIT_POD = device("orbit_pod", VaporDeviceItem.Kind.POD, 0, 9000, 20);
    public static final VaporDeviceItem XROS_5_MINI = device("xros_5_mini", VaporDeviceItem.Kind.POD, 3, 10000, 18);
    public static final VaporDeviceItem XROS_4 = device("xros_4", VaporDeviceItem.Kind.POD, 3, 12000, 25);
    public static final VaporDeviceItem CALIBURN_G3 = device("caliburn_g3", VaporDeviceItem.Kind.POD, 3, 9000, 25);
    public static final VaporDeviceItem ARGUS_G2 = device("argus_g2", VaporDeviceItem.Kind.POD, 3, 11000, 30);
    public static final VaporDeviceItem FORGE_BOX = device("forge_box", VaporDeviceItem.Kind.BOX, 0, 32000, 80);
    public static final VaporDeviceItem AEGIS_LEGEND = device("aegis_legend", VaporDeviceItem.Kind.BOX, 16, 48000, 160);
    public static final VaporDeviceItem DRAG_S = device("drag_s", VaporDeviceItem.Kind.BOX, 8, 25000, 60);
    public static final PowerbankItem POWERBANK=item("powerbank",props->new PowerbankItem(props,160000,256));
    public static final PowerbankItem POWERBANK_PRO=item("powerbank_pro",props->new PowerbankItem(props,480000,512));
    public static final Map<String,JuiceItem> STRENGTH_JUICES=registerStrengthJuices();
    public static final Item EMPTY_POD = item("empty_pod", Item::new);
    public static final Item COIL = item("coil", Item::new);
    public static final Item INFINITE_COIL = item("infinite_coil", InfiniteCoilItem::new);
    public static final Item INFINITE_JUICE = item("infinite_juice", InfiniteJuiceItem::new);
    public static final Item CLOUD_JUICE = item("cloud_juice", props -> new JuiceItem(props, "cloud", 1.8f));
    public static final Item FOG_JUICE = item("fog_juice", props -> new JuiceItem(props, "fog", 2.8f));
    public static final Item BERRY_JUICE = item("berry_juice", props -> new JuiceItem(props, "berry", 1.0f));
    public static final Item MINT_JUICE = item("mint_juice", props -> new JuiceItem(props, "mint", 0.8f));
    public static final Item CITRUS_JUICE = item("citrus_juice", props -> new JuiceItem(props, "citrus", 1.1f));
    public static final Item GRAPE_JUICE = item("grape_juice", props -> new JuiceItem(props, "grape", 1.5f));
    public static final Item WATERMELON_JUICE = item("watermelon_juice", props -> new JuiceItem(props, "watermelon", 1.2f));
    public static final Item COLA_JUICE = item("cola_juice", props -> new JuiceItem(props, "cola", 1.1f));
    public static final Item VANILLA_JUICE = item("vanilla_juice", props -> new JuiceItem(props, "vanilla", 1.7f));
    public static final Item COFFEE_JUICE = item("coffee_juice", props -> new JuiceItem(props, "coffee", .9f));
    public static final Item TROPICAL_JUICE = item("tropical_juice", props -> new JuiceItem(props, "tropical", 1.4f));
    public static final Item TOBACCO_JUICE = item("tobacco_juice", props -> new JuiceItem(props, "tobacco", .8f));
    public static final Item APPLE_JUICE = item("apple_juice", props -> new JuiceItem(props, "apple", 1.0f));
    public static final Item ICE_JUICE = item("ice_juice", props -> new JuiceItem(props, "ice", 1.3f));
    public static final Map<String, JuiceItem> PAFOS_JUICES = registerPafosJuices();
    public static final Item LOOSE_TOBACCO = item("loose_tobacco", TobaccoPouchItem::new);
    public static final Item ROLLING_PAPER = item("rolling_paper", RollingPaperItem::new);
    public static final Item CLASSIC_CIGARETTE = item("classic_cigarette", props -> new SmokableItem(props, true, 0xB6B2A8, 5));
    public static final Item CLOVE_CIGARETTE = item("clove_cigarette", props -> new SmokableItem(props, true, 0x817569, 6));
    public static final Item HAND_ROLLED_CIGARETTE = item("hand_rolled_cigarette", props -> new SmokableItem(props, true, 0x989083, 5));
    public static final Item CIGARETTE_BUTT = item("cigarette_butt", Item::new);
    public static final Item MINT_SNUS = item("mint_snus", props -> new SmokableItem(props, net.minecraft.world.effect.MobEffects.SPEED));
    public static final Item BERRY_SNUS = item("berry_snus", props -> new SmokableItem(props, net.minecraft.world.effect.MobEffects.HASTE));
    public static final Item CITRUS_SNUS = item("citrus_snus", props -> new SmokableItem(props, net.minecraft.world.effect.MobEffects.SPEED));
    public static final Item WATERMELON_SNUS = item("watermelon_snus", props -> new SmokableItem(props, net.minecraft.world.effect.MobEffects.SPEED));
    public static final Item CHERRY_SNUS = item("cherry_snus", props -> new SmokableItem(props, net.minecraft.world.effect.MobEffects.HASTE));
    public static final Item GRAPE_SNUS = item("grape_snus", props -> new SmokableItem(props, net.minecraft.world.effect.MobEffects.NIGHT_VISION));
    public static final Item COLA_SNUS = item("cola_snus", props -> new SmokableItem(props, net.minecraft.world.effect.MobEffects.NIGHT_VISION));
    public static final Item ENERGY_SNUS = item("energy_snus", props -> new SmokableItem(props, net.minecraft.world.effect.MobEffects.HASTE));
    public static final Item WORD_BLYAT = item("word_blyat", Item::new);
    public static final Item WORD_NAKHUY = item("word_nakhuy", Item::new);
    public static final Item WORD_SUKA = item("word_suka", Item::new);
    public static final Item WORD_POKHUY = item("word_pokhuy", Item::new);
    public static final Item OUTLETS = item("outlets", Item::new);
    public static final Item SHASHLIK = item("shashlik", Item::new);
    public static final Item THELYPHON = item("thelyphon", Item::new);
    public static final Item XIAOMI_PHONE = item("xiaomi_17_ultra", PhoneItem::new);
    public static final Item ONEPLUS_PHONE = item("oneplus_15", PhoneItem::new);
    public static final Item PIXEL_PHONE = item("google_pixel_10", PhoneItem::new);
    public static final Item IPHONE_PHONE = item("iphone_18_pro_max", PhoneItem::new);
    public static final Item IPHONE_SHORT = item("iphone", PhoneItem::new);
    public static final Item OLD_IPHONE_PHONE = item("aphone_18_pro_max", PhoneItem::new);
    public static final Item CASE_BLUE = item("phone_case_blue",p->new PhoneCaseItem(p,0x3979df));
    public static final Item CASE_RED = item("phone_case_red",p->new PhoneCaseItem(p,0xd74559));
    public static final Item CASE_GREEN = item("phone_case_green",p->new PhoneCaseItem(p,0x38a88b));
    public static final Item CASE_PURPLE = item("phone_case_purple",p->new PhoneCaseItem(p,0x9366d6));
    public static final Item CASE_GOLD = item("phone_case_gold",p->new PhoneCaseItem(p,0xd5ab50));
    public static final Item CASE_LEGENDARY = item("phone_case_legendary",p->new PhoneCaseItem(p.rarity(net.minecraft.world.item.Rarity.EPIC).component(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true),0xffd24a));
    public static final Item CASE_BLACK = item("phone_case_black",p->new PhoneCaseItem(p,0x242936));
    public static final Item BOOMBOX = item("boombox", BoomboxItem::new);
    public static final Item BIG_SAMSUNG_PHONE = item("big_samsung_phone", PhoneItem::new);

    private static VaporDeviceItem device(String id, VaporDeviceItem.Kind kind, int liquid, int energy, int watts) {
        return item(id, props -> new VaporDeviceItem(props, kind, liquid, energy, watts));
    }

    private static VaporDeviceItem riskyDevice(String id, int liquid, int energy, int watts, int popOdds) {
        return item(id, props -> new VaporDeviceItem(props, VaporDeviceItem.Kind.DISPOSABLE,
            liquid, energy, watts, popOdds,"berry", true));
    }

    private static Map<String, VaporDeviceItem> registerPafosDevices() {
        Map<String, VaporDeviceItem> items = new LinkedHashMap<>();
        for (String flavor : PAFOS_FLAVORS) {
            items.put(flavor, item("pafos_bad_girl_" + flavor,
                props -> new VaporDeviceItem(props, VaporDeviceItem.Kind.DISPOSABLE,
                    22, 20000, 24, 0, flavor, true)));
        }
        return Map.copyOf(items);
    }

    private static Map<String, VaporDeviceItem> registerPafosSeries(String prefix, int liquid, int energy, int watts) {
        Map<String, VaporDeviceItem> items = new LinkedHashMap<>();
        for (String flavor : PAFOS_FLAVORS) {
            items.put(flavor, item(prefix + flavor,
                props -> new VaporDeviceItem(props, VaporDeviceItem.Kind.DISPOSABLE,
                    liquid, energy, watts, 0, flavor, true)));
        }
        return Map.copyOf(items);
    }

    private static Map<String,JuiceItem> registerStrengthJuices(){
        Map<String,JuiceItem> items=new LinkedHashMap<>();
        for(int strength:new int[]{0,3,6,12,20})for(int volume:new int[]{10,30}){
            String id="berry_juice_"+strength+"mg_"+volume+"ml";
            items.put(id,item(id,props->new JuiceItem(props,"berry",1f,volume,strength)));
        }
        return Map.copyOf(items);
    }

    private static Map<String, JuiceItem> registerPafosJuices() {
        Map<String, JuiceItem> items = new LinkedHashMap<>();
        for (String flavor : PAFOS_FLAVORS) {
            if (flavor.equals("tropical")) items.put(flavor, (JuiceItem) TROPICAL_JUICE);
            else items.put(flavor, item(flavor + "_juice", props -> new JuiceItem(props, flavor, 1.2f)));
        }
        return Map.copyOf(items);
    }

    private static <T extends Item> T item(String name, Function<Item.Properties, T> factory) {
        Identifier id = Identifier.fromNamespaceAndPath(ID, name);
        Item.Properties props = new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id));
        return Registry.register(BuiltInRegistries.ITEM, id, factory.apply(props));
    }

    @Override
    public void onInitialize() {
        HookahContent.init();
        PhoneComponents.init();
        BoomboxService.init();
        CentaurusContent.init();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
            handler.player.awardRecipes(server.getRecipeManager().getRecipes().stream()
                .filter(recipe -> recipe.id().identifier().getNamespace().equals(ID))
                .toList()));
        RemoveCoilPayload.init();
        CellTowerContent.init(); CellularNetwork.init();
        PhoneService.init();
        VaporExhalePayload.init();
        VaporSounds.init();
        VaporParticles.init();
        NicotineState.init();
        RespiratoryState.init();
        PowerbankItem.init();
        ResourceKey<CreativeModeTab> tab = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(ID, "main"));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, tab, FabricCreativeModeTab.builder()
            .title(Component.literal("Vaporworks"))
            .icon(() -> new ItemStack(FORGE_BOX))
            .displayItems((parameters, entries) -> {
            entries.accept(AURA_DISPOSABLE);
            entries.accept(NOVA_DISPOSABLE);
            entries.accept(BREEZE_DISPOSABLE);
            entries.accept(PULSE_DISPOSABLE);
            entries.accept(NEON_DISPOSABLE);
            for (String flavor : PAFOS_FLAVORS) entries.accept(PAFOS_DEVICES.get(flavor));
            for (String flavor : PAFOS_FLAVORS) entries.accept(PAFOS_SMART_DEVICES.get(flavor));
            for (String flavor : PAFOS_FLAVORS) entries.accept(PAFOS_8000_DEVICES.get(flavor));
            for (String flavor : PAFOS_FLAVORS) entries.accept(PAFOS_TURBO_S_DEVICES.get(flavor));
            entries.accept(ORBIT_POD);
            entries.accept(XROS_5_MINI);
            entries.accept(XROS_4);
            entries.accept(CALIBURN_G3);
            entries.accept(ARGUS_G2);
            entries.accept(FORGE_BOX);
            entries.accept(AEGIS_LEGEND);
            entries.accept(DRAG_S);
            entries.accept(CentaurusContent.FRAME);
            for (String color : CentaurusContent.COLORS) entries.accept(CentaurusContent.DEVICES.get(color));
            entries.accept(HookahContent.CLASSIC);
            entries.accept(HookahContent.MODERN);
            entries.accept(HookahContent.ROYAL);
            entries.accept(HookahContent.BOWL);
            entries.accept(HookahContent.HOSE);
            entries.accept(HookahContent.TONGS);
            entries.accept(HookahContent.COAL);
            entries.accept(HookahContent.ASH);
            for (String flavor : List.of("double_apple", "mint", "berry", "grape", "watermelon", "citrus", "tropical", "cola"))
                entries.accept(HookahContent.TOBACCO.get(flavor));
            entries.accept(CellTowerContent.ITEM);
            entries.accept(POWERBANK);
            entries.accept(POWERBANK_PRO);
            for(var juice:STRENGTH_JUICES.values())entries.accept(juice);
            entries.accept(EMPTY_POD);
            entries.accept(COIL);
            entries.accept(INFINITE_COIL);
            entries.accept(INFINITE_JUICE);
            entries.accept(CLOUD_JUICE);
            entries.accept(FOG_JUICE);
            entries.accept(BERRY_JUICE);
            entries.accept(MINT_JUICE);
            entries.accept(CITRUS_JUICE);
            entries.accept(GRAPE_JUICE);
            entries.accept(WATERMELON_JUICE);
            entries.accept(COLA_JUICE);
            entries.accept(VANILLA_JUICE);
            entries.accept(COFFEE_JUICE);
            entries.accept(TROPICAL_JUICE);
            entries.accept(TOBACCO_JUICE);
            entries.accept(APPLE_JUICE);
            entries.accept(ICE_JUICE);
            for (String flavor : PAFOS_FLAVORS)
                if (!flavor.equals("tropical")) entries.accept(PAFOS_JUICES.get(flavor));
            entries.accept(LOOSE_TOBACCO);
            entries.accept(ROLLING_PAPER);
            entries.accept(CLASSIC_CIGARETTE);
            entries.accept(CLOVE_CIGARETTE);
            entries.accept(HAND_ROLLED_CIGARETTE);
            entries.accept(CIGARETTE_BUTT);
            entries.accept(MINT_SNUS);
            entries.accept(BERRY_SNUS);
            entries.accept(CITRUS_SNUS);
            entries.accept(WATERMELON_SNUS);
            entries.accept(CHERRY_SNUS);
            entries.accept(GRAPE_SNUS);
            entries.accept(COLA_SNUS);
            entries.accept(ENERGY_SNUS);

            entries.accept(WORD_BLYAT);
            entries.accept(WORD_NAKHUY);
            entries.accept(WORD_SUKA);
            entries.accept(WORD_POKHUY);
            entries.accept(OUTLETS);
            entries.accept(SHASHLIK);
            entries.accept(THELYPHON);
            entries.accept(BIG_SAMSUNG_PHONE);
            entries.accept(BOOMBOX);
            for(var phone:PhoneLootboxes.phones())entries.accept(phone);
            for(var phoneCase:PhoneLootboxes.cases())for(var model:List.of(BIG_SAMSUNG_PHONE,XIAOMI_PHONE,ONEPLUS_PHONE,PIXEL_PHONE,IPHONE_PHONE)){var cover=new ItemStack(phoneCase);PhoneCaseItem.model(cover,BuiltInRegistries.ITEM.getKey(model).getPath());entries.accept(cover);}
            PhoneComponents.ITEMS.values().forEach(entries::accept);
            }).build());
    }
}
