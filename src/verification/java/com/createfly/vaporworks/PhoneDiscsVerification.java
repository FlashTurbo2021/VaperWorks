package com.createfly.vaporworks;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import java.nio.file.Files;
import java.util.UUID;

final class PhoneDiscsVerification {
    private static int checks;
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static int run(MinecraftServer server) throws Exception {
        if(!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("customdiscs"))return 0;
        var economy=Class.forName("net.kpkh_buyer.economy.EconomyManager");
        economy.getMethod("initialize",java.nio.file.Path.class).invoke(null,Files.createTempDirectory("vaporworks-disc-buyer-"));
        BuyerEconomy.connect(PhoneDiscsVerification.class.getClassLoader());
        try {
            var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"DiscPhone"),ClientInformation.createDefault());
            var read=Class.forName("space.subkek.customdiscs.fabric.DiscData").getMethod("read",ItemStack.class);
            int cost=PhoneDiscs.price;long clock=System.currentTimeMillis();
            economy.getMethod("setBalance",UUID.class,double.class).invoke(null,p.getUUID(),1600.0);
            p.getInventory().setItem(1,new ItemStack(Items.MUSIC_DISC_13));
            PhoneService.handle(p,new PhonePayload.Action("disc","Track","https://youtu.be/test",1),clock+=2000);
            check(read.invoke(null,p.getInventory().getItem(1))==null && BuyerEconomy.balance(p.getUUID())==1600.0,"Recording requires held powered phone and session");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE));
            ((PhoneItem)Vaporworks.BIG_SAMSUNG_PHONE).setStoredEnergy(p.getMainHandItem(),PhoneItem.CAPACITY);
            PhoneService.handle(p,new PhonePayload.Action("disc","Track","https://youtu.be/test",1),clock+=2000);
            check(read.invoke(null,p.getInventory().getItem(1))==null,"Forged action without open session rejected");
            PhoneService.open(p);
            check(PhoneDiscs.available(),"Actual CustomDiscs recording bridge and Buyer connected");
            int coins=PhoneService.accounts(p).get(p.getUUID().toString()).coins();
            PhoneService.handle(p,new PhonePayload.Action("disc","Track","https://youtube.com.evil.invalid/test",1),clock+=2000);
            check(read.invoke(null,p.getInventory().getItem(1))==null && BuyerEconomy.balance(p.getUUID())==1600.0,"Bad URL does not charge or write");
            PhoneService.handle(p,new PhonePayload.Action("disc"," ","https://youtu.be/test",1),clock+=2000);
            check(BuyerEconomy.balance(p.getUUID())==1600.0,"Blank title does not charge");
            PhoneService.handle(p,new PhonePayload.Action("disc","Track","https://youtu.be/test",36),clock+=2000);
            check(BuyerEconomy.balance(p.getUUID())==1600.0,"Invalid slot does not charge");
            PhoneService.handle(p,new PhonePayload.Action("disc","Мой трек","https://youtu.be/test",1),clock+=2000);
            check(read.invoke(null,p.getInventory().getItem(1))!=null,"Paid phone action writes actual disc");
            check(p.getInventory().getItem(1).getCount()==1,"Recording retains one physical disc");
            check(BuyerEconomy.balance(p.getUUID())==1600.0-cost,"Actual Buyer SQLite charged exactly configured mods");
            check(PhoneService.accounts(p).get(p.getUUID().toString()).coins()==coins,"Recording never spends casino coins");
            PhoneService.handle(p,new PhonePayload.Action("disc","Duplicate","https://youtu.be/test",1),clock+=2000);
            check(BuyerEconomy.balance(p.getUUID())==1600.0-cost,"Repeated recording cannot charge twice");
            economy.getMethod("setBalance",UUID.class,double.class).invoke(null,p.getUUID(),cost-1.0);
            p.getInventory().setItem(2,new ItemStack(Items.MUSIC_DISC_CAT));
            PhoneService.handle(p,new PhonePayload.Action("disc","Poor","https://soundcloud.com/test/track",2),clock+=2000);
            check(read.invoke(null,p.getInventory().getItem(2))==null && BuyerEconomy.balance(p.getUUID())==cost-1.0,"Insufficient mods leaves balance and blank disc unchanged");
            p.getInventory().setItem(2,new ItemStack(Items.STONE));
            PhoneService.handle(p,new PhonePayload.Action("disc","Wrong item","https://youtu.be/test",2),clock+=2000);
            check(p.getInventory().getItem(2).is(Items.STONE) && BuyerEconomy.balance(p.getUUID())==cost-1.0,"Non-disc item cannot be recorded or charged");
            checks+=PhoneUploadVerification.run(server,p,economy);
            PhoneService.handle(p,new PhonePayload.Action("close","","",0),clock+=2000);
            return checks;
        } finally {economy.getMethod("shutdown").invoke(null);}
    }
}
