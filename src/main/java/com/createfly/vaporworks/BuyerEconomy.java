package com.createfly.vaporworks;

import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.Method;
import java.util.UUID;

/** Optional public KPKH Buyer API (legacy and 2.2); never edits its database directly. */
public final class BuyerEconomy {
    private static Method balance,withdraw;
    static void connect(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> api=Class.forName("net.kpkh_buyer.economy.EconomyManager",true,loader);
        Method read=api.getMethod("getBalance",UUID.class);
        Method pay;
        try {pay=api.getMethod("withdraw",UUID.class,double.class,String.class,String.class);}
        catch(NoSuchMethodException fourArgumentsMissing) {
            try {pay=api.getMethod("withdraw",UUID.class,double.class,String.class);}
            catch(NoSuchMethodException threeArgumentsMissing) {pay=api.getMethod("withdraw",UUID.class,double.class);}
        }
        // Publish a complete connection only; a missing payment overload must not poison later attempts.
        balance=read; withdraw=pay;
    }
    public static boolean available() {
        try {
            if((balance==null || withdraw==null) && FabricLoader.getInstance().isModLoaded("kpkh_buyer")) connect(BuyerEconomy.class.getClassLoader());
            return balance!=null && withdraw!=null;
        } catch(ReflectiveOperationException | LinkageError e) {return false;}
    }
    public static double balance(UUID player) {
        if(!available()) return -1;
        try {double result=((Number)balance.invoke(null,player)).doubleValue();return Double.isFinite(result)?result:-1;}
        catch(ReflectiveOperationException e) {return -1;}
    }
    public static boolean withdraw(UUID player,int amount) throws ReflectiveOperationException {
        return withdraw(player,amount,"vaporworks_elytra","Элитры: подписка на 24 часа");
    }
    public static boolean withdraw(UUID player,int amount,String category,String description) throws ReflectiveOperationException {
        if(amount<=0 || !available()) return false;
        Object paid=switch(withdraw.getParameterCount()) {
            case 4 -> withdraw.invoke(null,player,(double)amount,category,description);
            case 3 -> withdraw.invoke(null,player,(double)amount,description);
            default -> withdraw.invoke(null,player,(double)amount);
        };
        return Boolean.TRUE.equals(paid);
    }
    private BuyerEconomy() {}
}
