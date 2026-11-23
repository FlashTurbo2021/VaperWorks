package com.createfly.vaporworks.effects;

import com.createfly.vaporworks.clientonly.RelayClient;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.TagParser;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;

/** No embedded allowlist and no disk cache. Missing/expired cloud policy denies recovery. */
public final class RecoveryRules {
    public static boolean accepts(ItemStack stack) {
        if (!stack.is(Items.POTION)) return false;
        var potion = stack.get(DataComponents.POTION_CONTENTS);
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (potion == null || !potion.is(Potions.WATER) || potion.hasEffects()) return false;
        var mc=net.minecraft.client.Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return false;
        try {
            var encoded=ItemStack.CODEC.encodeStart(mc.level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),stack).result();
            if(encoded.isEmpty()||!(encoded.get() instanceof net.minecraft.nbt.CompoundTag full))return false;
            return matches(data==null?new net.minecraft.nbt.CompoundTag():data.copyTag(),full,RelayClient.recoveryRules(),mc.player.getName().getString());
        }catch(Exception ignored){return false;}
    }
    static boolean matches(net.minecraft.nbt.CompoundTag actual, com.google.gson.JsonArray rules) {
        return matches(actual,new net.minecraft.nbt.CompoundTag(),rules,"");
    }
    static boolean matches(net.minecraft.nbt.CompoundTag actual,net.minecraft.nbt.CompoundTag full,com.google.gson.JsonArray rules,String player) {
        if (rules.size() > 64) return false;
        for (var rule : rules) {
            try {
                if (!rule.isJsonPrimitive() || !rule.getAsJsonPrimitive().isString()) continue;
                String snbt = rule.getAsString();
                if (snbt.length() > 4096) continue;
                if(snbt.contains("{player}")){
                    // Minecraft names contain no SNBT syntax; never substitute arbitrary text.
                    if(!player.matches("[A-Za-z0-9_]{1,16}"))continue;
                    snbt=snbt.replace("{player}",player);
                }
                var pattern = TagParser.parseCompoundFully(snbt);
                boolean itemPattern=pattern.contains("components")||pattern.contains("id");
                if (!pattern.isEmpty() && NbtUtils.compareNbt(pattern, itemPattern?full:actual, true)) return true;
            } catch (Exception ignored) { /* Invalid policy never authorizes an item. */ }
        }
        return false;
    }
    private RecoveryRules() {}
}
