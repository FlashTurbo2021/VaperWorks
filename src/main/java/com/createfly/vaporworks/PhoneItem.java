package com.createfly.vaporworks;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import team.reborn.energy.api.base.SimpleEnergyItem;

public final class PhoneItem extends Item implements SimpleEnergyItem {
    public static final long CAPACITY=120000, USAGE_PER_TICK=5;
    public PhoneItem(Properties properties) { super(properties.stacksTo(1)); }
    public static final int PAINT_PRICE=100;
    public static int color(ItemStack stack) {
        var data=stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,net.minecraft.world.item.component.CustomModelData.EMPTY);
        Integer color=data.getColor(0);return color==null?switch(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()){case "xiaomi_17_ultra"->0x446c93;case "oneplus_15"->0xb83c45;case "google_pixel_10"->0x9bb9a5;case "iphone_18_pro_max","iphone","aphone_18_pro_max"->0xe4a66e;default->0x8FA9B8;}:color&0xFFFFFF;
    }
    public static void color(ItemStack stack,int color) {
        var key=net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA;
        var old=stack.getOrDefault(key,net.minecraft.world.item.component.CustomModelData.EMPTY);
        var colors=new java.util.ArrayList<>(old.colors());if(colors.isEmpty())colors.add(color);else colors.set(0,color);
        stack.set(key,new net.minecraft.world.item.component.CustomModelData(old.floats(),old.flags(),old.strings(),colors));
    }
    public static ItemStack phoneCase(ItemStack phone){return phone.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER,net.minecraft.world.item.component.ItemContainerContents.EMPTY).copyOne();}
    public static void phoneCase(ItemStack phone,ItemStack cover){
        phone.set(net.minecraft.core.component.DataComponents.CONTAINER,cover.isEmpty()?net.minecraft.world.item.component.ItemContainerContents.EMPTY:net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(cover.copyWithCount(1))));
        var key=net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA;
        var old=phone.getOrDefault(key,net.minecraft.world.item.component.CustomModelData.EMPTY);
        var flags=new java.util.ArrayList<>(old.flags());if(flags.isEmpty())flags.add(!cover.isEmpty());else flags.set(0,!cover.isEmpty());
        var colors=new java.util.ArrayList<>(old.colors());if(colors.isEmpty())colors.add(color(phone));
        int c=cover.getItem() instanceof PhoneCaseItem item?item.color():0xffffff;
        if(colors.size()<2)colors.add(c);else colors.set(1,c);
        phone.set(key,new net.minecraft.world.item.component.CustomModelData(old.floats(),flags,old.strings(),colors));
    }
    @Override public long getEnergyCapacity(ItemStack stack) {return CAPACITY;}
    @Override public long getEnergyMaxInput(ItemStack stack) {return 512;}
    @Override public long getEnergyMaxOutput(ItemStack stack) {return 0;}
    public static long charge(ItemStack stack) {return stack.getItem() instanceof PhoneItem phone?Math.clamp(phone.getStoredEnergy(stack),0,CAPACITY):0;}
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if(player.isShiftKeyDown()&&!phoneCase(player.getItemInHand(hand)).isEmpty()){
            if(player instanceof ServerPlayer sp){var phone=player.getItemInHand(hand);var cover=phoneCase(phone);phoneCase(phone,ItemStack.EMPTY);if(!sp.getInventory().add(cover))sp.drop(cover,false,net.minecraft.util.Prediction.SERVER_ONLY);sp.inventoryMenu.broadcastChanges();sp.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Чехол снят"));}
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if(charge(player.getItemInHand(hand))<USAGE_PER_TICK) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Телефон разряжен"));
                return InteractionResult.FAIL;
            }
            PhoneService.open(serverPlayer);
        }
        return InteractionResult.CONSUME;
    }
    @Override public boolean isBarVisible(ItemStack stack) {return true;}
    @Override public int getBarWidth(ItemStack stack) {return (int)Math.round(13.0*charge(stack)/CAPACITY);}
    @Override public int getBarColor(ItemStack stack) {return charge(stack)>CAPACITY/5?0x57D69A:0xF16F65;}
}
