package com.createfly.vaporworks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
/** Model-specific cosmetic shell, with the compatible model stored on the reward item. */
public final class PhoneCaseItem extends Item {
    private final int color;
    public PhoneCaseItem(Properties properties,int color){super(properties);this.color=color;}
    public int color(){return color;}
    public static String modelName(String id){return switch(id){case "xiaomi_17_ultra"->"Xiaomi 17 Ultra";case "oneplus_15"->"OnePlus 15";case "google_pixel_10"->"Google Pixel 10";case "aphone_18_pro_max","iphone_18_pro_max"->"Афон 18 Про Макс";default->"Самсунг 67";};}
    public static String model(ItemStack stack){var tag=stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag();String id=tag.getStringOr("case_model","");if(id.isEmpty()){var data=stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,net.minecraft.world.item.component.CustomModelData.EMPTY);if(!data.strings().isEmpty())id=data.strings().getFirst();}return id;}
    public static void model(ItemStack stack,String id){net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,stack,t->t.putString("case_model",id));stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(java.util.List.of(),java.util.List.of(),java.util.List.of(id),java.util.List.of()));}
    @Override public net.minecraft.network.chat.Component getName(ItemStack stack){String id=model(stack);var name=id.isEmpty()?super.getName(stack):net.minecraft.network.chat.Component.empty().append(super.getName(stack)).append(" · "+modelName(id));return stack.is(Vaporworks.CASE_LEGENDARY)?name.copy().withStyle(net.minecraft.ChatFormatting.GOLD,net.minecraft.ChatFormatting.BOLD):name;}
    @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
        var phone=player.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
        if(!(phone.getItem() instanceof PhoneItem)){if(player instanceof ServerPlayer)player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Возьмите телефон в другую руку"));return InteractionResult.FAIL;}
        String expected=model(player.getItemInHand(hand));
        String actual=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(phone.getItem()).getPath();if(!expected.isEmpty()&&!expected.equals(actual)){if(player instanceof ServerPlayer)player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Чехол для "+modelName(expected)));return InteractionResult.FAIL;}
        if(!PhoneItem.phoneCase(phone).isEmpty()){if(player instanceof ServerPlayer)player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Сначала снимите чехол: Shift + ПКМ с телефоном"));return InteractionResult.FAIL;}
        if(player instanceof ServerPlayer){if(expected.isEmpty())model(player.getItemInHand(hand),actual);PhoneItem.phoneCase(phone,player.getItemInHand(hand));if(!player.getAbilities().instabuild)player.getItemInHand(hand).shrink(1);player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Чехол установлен"));}
        return InteractionResult.SUCCESS;
    }
}
