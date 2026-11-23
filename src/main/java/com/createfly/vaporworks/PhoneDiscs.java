package com.createfly.vaporworks;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.Properties;

/** Optional server integration; the client cannot choose the price or item data. */
public final class PhoneDiscs {
    public static int price = 100;
    public static void init() {
        price=PhoneEconomyConfig.discPrice;
    }
    private static Method bridge() throws ReflectiveOperationException {
        return Class.forName("space.subkek.customdiscs.fabric.PhoneRecording").getMethod("prepare",ItemStack.class,String.class,String.class);
    }
    public static boolean available(){
        if(!BuyerEconomy.available())return false;
        try{bridge();return true;}catch(ReflectiveOperationException | LinkageError e){return false;}
    }
    static String record(ServerPlayer player,int slot,String url,String name) {
        if(slot<0 || slot>=36)return "Выберите пластинку из инвентаря";
        try {
            ItemStack original=player.getInventory().getItem(slot);
            // All checks and item preparation happen before payment, on the server thread.
            ItemStack recorded=(ItemStack)bridge().invoke(null,original,url,name);
            if(!BuyerEconomy.available())return "KPKH Buyer недоступен";
            if(!BuyerEconomy.withdraw(player.getUUID(),price,"vaporworks_disc","Запись музыкальной пластинки"))
                return "Недостаточно модсов KPKH Buyer";
            player.getInventory().setItem(slot,recorded);
            player.inventoryMenu.broadcastChanges();
            return "Пластинка записана · −"+price+" модсов";
        } catch(InvocationTargetException e){
            var cause=e.getCause();
            if(cause instanceof IllegalArgumentException)return cause.getMessage();
            return "Не удалось подготовить запись";
        } catch(ReflectiveOperationException | LinkageError e){return "Сервис записи недоступен";}
    }
    private PhoneDiscs() {}
}
