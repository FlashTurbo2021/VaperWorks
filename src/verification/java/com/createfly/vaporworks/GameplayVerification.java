package com.createfly.vaporworks;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;

/** Exercises actual recipe assembly, tag matching, block entity persistence and generated loot. */
public final class GameplayVerification implements ModInitializer {
    private static int checks;
    private static boolean ran;

    @Override
    public void onInitialize() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            if(ran)return;ran=true;
            if(Boolean.getBoolean("vaporworks.vaporCareCheck")){VaporCareVerification.run(server);try{System.out.println("CELLULAR_MEDIA_OK: "+(PhoneCommsVerification.run(server)+PhoneRoundVerification.run(server))+" checks passed");if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("voicechat"))System.out.println("CELLULAR_AUDIO_OK: "+PhoneVoicePluginVerification.run()+" checks passed");}catch(Exception e){throw new RuntimeException(e);}server.halt(false);return;}
            if(Boolean.getBoolean("vaporworks.boomboxCheck")){BoomboxPlaylistVerification.run(server);server.halt(false);return;}
            if(Boolean.getBoolean("vaporworks.phoneCheck")){System.out.println("PHONE_TRANSACTIONS_OK: "+PhoneVerification.run(server)+" checks passed");server.halt(false);return;}
            runChecks(server);
            checks += PhoneVerification.run(server);
            checks += PhoneChatVerification.run(server);
            try { if(Boolean.getBoolean("vaporworks.lootboxCheck"))checks += PhoneLootboxVerification.run(server); checks += PhoneRoundVerification.run(server); checks += PhoneSpyVerification.run(server); checks += PhoneSupportVerification.run(server); checks += SubscriptionVerification.run(server); checks += PhoneDiscsVerification.run(server); checks += PhoneManufacturingVerification.run(server); checks += PhoneCommsVerification.run(server); checks += PhoneAlertsVerification.run(server); if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("voicechat"))checks += PhoneVoicePluginVerification.run(); }
            catch(Exception e) { throw new RuntimeException("Subscription verification failed",e); }
            System.out.println("VAPORWORKS_GAMEPLAY_OK: " + checks + " checks passed");
            server.halt(false);
        });
    }

    private static void runChecks(MinecraftServer server) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
        try {
            VaporExhalePayload original = new VaporExhalePayload(42, 0xBCEDE1, 2.2f, 60, 40);
            VaporExhalePayload.CODEC.encode(buffer, original);
            check(VaporExhalePayload.CODEC.decode(buffer).equals(original), "Exhalation packet must survive an actual registry-buffer round trip");
            VaporExhalePayload bounded = new VaporExhalePayload(42, 0xFFFFFF, Float.NaN, Integer.MAX_VALUE, Integer.MAX_VALUE);
            check(Float.isFinite(bounded.size()) && bounded.amount() == 288 && bounded.duration() == 60,
                "Exhalation packet rejects non-finite size and excessive particle counts");
        } finally {
            buffer.release();
        }
        var level = server.overworld();
        // Reproduce the real 26.3 failure: old recipe count 2 silently assembled an empty result.
        check(new ItemStackTemplate(Vaporworks.MINT_SNUS, 2).create().isEmpty(), "Old oversized snus result must reproduce the bug");
        for (String flavor : List.of("mint", "berry")) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE,
                Identifier.fromNamespaceAndPath(Vaporworks.ID, flavor + "_snus"));
            var recipe = (CraftingRecipe) server.getRecipeManager().byKey(key).orElseThrow().value();
            Item expected = flavor.equals("mint") ? Vaporworks.MINT_SNUS : Vaporworks.BERRY_SNUS;
            Item addition = flavor.equals("mint") ? Items.KELP : Items.SWEET_BERRIES;
            for (Item paper : List.of(Items.PAPER, Vaporworks.ROLLING_PAPER)) {
                var input = CraftingInput.of(2, 2, List.of(new ItemStack(paper), ItemStack.EMPTY,
                    new ItemStack(Vaporworks.LOOSE_TOBACCO), new ItemStack(addition)));
                check(recipe.matches(input, level), flavor + " snus must match both papers in a 2x2 grid");
                ItemStack result = recipe.assemble(input);
                check(result.is(expected) && result.getCount() == 1, "Snus must assemble one usable tin");
            }
        }
        for (var holder : server.getRecipeManager().getRecipes()) {
            if (!holder.id().identifier().getNamespace().equals(Vaporworks.ID)) continue;
            if (holder.value() instanceof CraftingRecipe recipe) {
                ItemStack result = recipe.assemble(CraftingInput.EMPTY);
                check(!result.isEmpty() && result.getCount() <= result.getMaxStackSize(),
                    "Invalid crafting result: " + holder.id().identifier());
            }
        }
        for (String color : CentaurusContent.COLORS) {
            var device = CentaurusContent.DEVICES.get(color);
            ItemStack stack = new ItemStack(device);
            check(device.getEnergyCapacity(stack) == 64000 && device.getEnergyMaxInput(stack) > 0,
                "Centaurus variant must support charging: " + color);
        }
        for (HookahBlock block : List.of(HookahContent.CLASSIC, HookahContent.MODERN, HookahContent.ROYAL)) {
            BlockPos pos = new BlockPos(0, 70, 0);
            level.getChunkAt(pos);
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            HookahBlockEntity hookah = (HookahBlockEntity) level.getBlockEntity(pos);
            check(hookah != null, "Placed hookah must create a block entity");
            var session = hookah.session();
            session.fillWater(); session.fillBowl("mint"); session.addCoal(); session.addCoal(); session.ignite();
            for (int i = 0; i < 15; i++) session.tickSecond();
            hookah.changed();
            check(level.getBlockState(pos).getValue(HookahBlock.LIT) && level.getBlockState(pos).getValue(HookahBlock.FILLED),
                "Filled/lit model states must follow the server state");
            var saved = hookah.saveWithFullMetadata(server.registryAccess());
            var restored = (HookahBlockEntity) BlockEntity.loadStatic(pos, hookah.getBlockState(), saved, server.registryAccess());
            check(restored != null && restored.connectionId().equals(hookah.connectionId())
                && restored.session().water() == 1000 && restored.session().tobacco() == 180
                && restored.session().heat() == 30 && restored.session().coal(0) == 11700,
                "Actual block entity serialization must preserve resources, heat, fuel and hose identity");
            var drops = Block.getDrops(hookah.getBlockState(), level, pos, hookah);
            check(drops.size() == 1 && drops.getFirst().is(block.asItem()), "Breaking a hookah must produce exactly one hookah");
            var carried = drops.getFirst().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getCompound("session").orElseThrow();
            check(carried.getInt("water").orElse(0) == 1000 && carried.getInt("coal_0").orElse(0) == 11700,
                "The generated loot table must preserve bowl state on the dropped item");
            String oldId = hookah.connectionId();
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            block.setPlacedBy(level, pos, block.defaultBlockState(), null, drops.getFirst());
            HookahBlockEntity moved = (HookahBlockEntity) level.getBlockEntity(pos);
            check(moved != null && moved.session().water() == 1000 && moved.session().coal(0) == 11700
                && !moved.connectionId().equals(oldId), "Re-placing preserves supplies and requires hose reconnection");
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
