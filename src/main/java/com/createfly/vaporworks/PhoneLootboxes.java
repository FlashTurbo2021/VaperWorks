package com.createfly.vaporworks;
import java.util.List;
import net.minecraft.world.item.*;
import net.minecraft.server.level.ServerPlayer;
/** Paid rewards persist across restarts and are delivered after the opening animation. */
public final class PhoneLootboxes {
    public static final long OPEN_MILLIS=3800;
    private record Pending(ItemStack item,long ready){}
    private static final com.mojang.serialization.Codec<Pending> CODEC=com.mojang.serialization.codecs.RecordCodecBuilder.create(i->i.group(ItemStack.CODEC.fieldOf("item").forGetter(Pending::item),com.mojang.serialization.Codec.LONG.fieldOf("ready").forGetter(Pending::ready)).apply(i,Pending::new));
    private static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<java.util.Map<String,Pending>> PENDING=net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.<java.util.Map<String,Pending>>builder().persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,CODEC)).buildAndRegister(net.minecraft.resources.Identifier.fromNamespaceAndPath(Vaporworks.ID,"pending_phone_loot"));
    public static void tick(net.minecraft.server.MinecraftServer server){for(var player:server.getPlayerList().getPlayers())deliver(player,System.currentTimeMillis());}
    static void deliver(net.minecraft.server.level.ServerPlayer player,long now){
        var world=player.level().getServer().overworld();var pending=new java.util.HashMap<>(world.getAttachedOrElse(PENDING,java.util.Map.of()));var reward=pending.get(player.getUUID().toString());
        if(reward==null||now<reward.ready())return;
        var item=reward.item().copy();if(!player.getInventory().add(item))player.drop(item,false,net.minecraft.util.Prediction.SERVER_ONLY);
        player.inventoryMenu.broadcastChanges();pending.remove(player.getUUID().toString());world.setAttached(PENDING,java.util.Map.copyOf(pending));
    }
    public static List<Item> phones(){return List.of(Vaporworks.XIAOMI_PHONE,Vaporworks.ONEPLUS_PHONE,Vaporworks.PIXEL_PHONE,Vaporworks.IPHONE_PHONE);}
    public static List<Item> cases(){return List.of(Vaporworks.CASE_BLUE,Vaporworks.CASE_RED,Vaporworks.CASE_GREEN,Vaporworks.CASE_PURPLE,Vaporworks.CASE_GOLD,Vaporworks.CASE_BLACK,Vaporworks.CASE_LEGENDARY);}
    /** 1 legendary outcome and 99 evenly divided ordinary outcomes per 100 rolls. */
    static Item caseReward(int roll){
        if(roll<0||roll>=600)throw new IllegalArgumentException("Case roll outside 0..599");
        return roll<6?Vaporworks.CASE_LEGENDARY:cases().get((roll-6)/99);
    }
    public static String purchase(ServerPlayer player,String kind){
        if(player.level().getServer().overworld().getAttachedOrElse(PENDING,java.util.Map.of()).containsKey(player.getUUID().toString()))return "Дождитесь открытия лутбокса";
        if(!kind.equals("phone")&&!kind.equals("case"))return "Неизвестный лутбокс";
        int price=kind.equals("phone")?PhoneEconomyConfig.phoneLootboxPrice:PhoneEconomyConfig.caseLootboxPrice;
        if(player.getInventory().getFreeSlot()<0)return "Освободите место в инвентаре";
        if(!BuyerEconomy.available())return "KPKH Buyer недоступен";
        if(BuyerEconomy.balance(player.getUUID())<price)return "Недостаточно модсов";
        var pool=kind.equals("phone")?phones():cases();var item=kind.equals("case")?caseReward(player.getRandom().nextInt(600)):pool.get(player.getRandom().nextInt(pool.size()));var reward=new ItemStack(item);
        if(item instanceof PhoneCaseItem){var models=new java.util.ArrayList<Item>(phones());models.add(Vaporworks.BIG_SAMSUNG_PHONE);String model=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(models.get(player.getRandom().nextInt(models.size()))).getPath();PhoneCaseItem.model(reward,model);}
        if(item instanceof PhoneItem phone)phone.setStoredEnergy(reward,PhoneItem.CAPACITY);
        try{if(!BuyerEconomy.withdraw(player.getUUID(),price,"vaporworks_lootbox","Лутбокс: "+kind))return "Оплата не прошла";}
        catch(ReflectiveOperationException e){return "Ошибка оплаты KPKH Buyer";}
        var world=player.level().getServer().overworld();var pending=new java.util.HashMap<>(world.getAttachedOrElse(PENDING,java.util.Map.of()));pending.put(player.getUUID().toString(),new Pending(reward,System.currentTimeMillis()+OPEN_MILLIS));world.setAttached(PENDING,java.util.Map.copyOf(pending));
        String model=reward.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getStringOr("case_model","");
        return "loot:"+net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath()+":"+model;
    }
    private PhoneLootboxes(){}
}
