package com.createfly.vaporworks;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import java.nio.file.*;
import java.util.*;

final class SubscriptionVerification {
    private static int checks;
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static int run(MinecraftServer server) throws Exception {
        if(!ElytraSubscription.controlAvailable()) return 0;
        var economy=Class.forName("net.kpkh_buyer.economy.EconomyManager");
        economy.getMethod("initialize",Path.class).invoke(null,Files.createTempDirectory("vaporworks-buyer-test-"));
        BuyerEconomy.connect(SubscriptionVerification.class.getClassLoader());
        try {
            var player=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"Subscriber"),ClientInformation.createDefault()) {
                @Override public void sendSystemMessage(net.minecraft.network.chat.Component message) {}
            };
            var other=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"NoSubscription"),ClientInformation.createDefault());
            var bridge=Class.forName("ru.elytracontrol.SubscriptionBridge").getMethod("blocked",Player.class);
            var suppression=Class.forName("ru.elytracontrol.GliderSuppression").getMethod("updatePlayer",ServerPlayer.class);
            long now=System.currentTimeMillis();int price=ElytraSubscription.price;
            check((boolean)bridge.invoke(null,player),"Original global block applies before subscription");
            economy.getMethod("setBalance",UUID.class,double.class).invoke(null,player.getUUID(),1600.0);
            check(BuyerEconomy.balance(player.getUUID())==1600.0,"Real Buyer SQLite balance of 1600");
            player.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.ELYTRA));
            suppression.invoke(null,player);
            check(!player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER),"Original suppression blocks elytra");
            String result=ElytraSubscription.purchase(player,now);
            check(result.contains("продлена"),"Subscription purchase succeeds");
            check(BuyerEconomy.balance(player.getUUID())==1600.0-price,"Balance of 1600 can pay for the 1000-mods subscription");
            check(ElytraSubscription.expires(player)==now+ElytraSubscription.DAY,"Exactly 24 real hours granted");
            check(!(boolean)bridge.invoke(null,player),"Subscriber bypasses global block");
            check((boolean)bridge.invoke(null,other),"Other players remain blocked");
            check(player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER),"Suppressed glider restored on purchase");
            player.setOnGround(false);
            check(player.tryToStartFallFlying(),"Actual patched Player mixin allows subscriber to start flight");
            player.stopFallFlying();
            economy.getMethod("setBalance",UUID.class,double.class).invoke(null,player.getUUID(),price*3.0);
            ElytraSubscription.purchase(player,now+1000);
            check(ElytraSubscription.expires(player)==now+2*ElytraSubscription.DAY,"Renewal adds a day to remaining time");
            check(BuyerEconomy.balance(player.getUUID())==price*2.0,"Renewal charged once");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE));
            ((PhoneItem)Vaporworks.BIG_SAMSUNG_PHONE).setStoredEnergy(player.getMainHandItem(),PhoneItem.CAPACITY);
            double beforePaint=BuyerEconomy.balance(player.getUUID());
            PhoneService.open(player);
            PhoneService.handle(player,new PhonePayload.Action("paint","","",0xE030A0),now+10000);
            check(PhoneItem.color(player.getMainHandItem())==0xE030A0,"Casino-funded RGB applied");
            check(PhoneService.accounts(player).get(player.getUUID().toString()).coins()==400,"Exactly 100 casino coins charged");
            check(BuyerEconomy.balance(player.getUUID())==beforePaint,"RGB never withdraws KPKH money");
            ElytraSubscription.load(server);
            check(ElytraSubscription.expires(player)==now+2*ElytraSubscription.DAY,"Entitlement restored from world file");
            check(ElytraSubscription.active(player),"Persisted subscription remains active");
            economy.getMethod("setBalance",UUID.class,double.class).invoke(null,other.getUUID(),price-1.0);
            String denied=ElytraSubscription.purchase(other,now);
            check(denied.contains("Недостаточно"),"Insufficient Buyer currency rejected");
            check(ElytraSubscription.expires(other)==0,"Unpaid player gets no access");
            check(BuyerEconomy.balance(other.getUUID())==price-1.0,"Rejected purchase leaves Buyer balance unchanged");
            check(ElytraSubscription.extend(0,now)==now+ElytraSubscription.DAY,"New subscription starts now");
            check(ElytraSubscription.extend(now-10000,now)==now+ElytraSubscription.DAY,"Expired subscription restarts now");
            // Expire this account using an old timestamp, then exercise the original suppression loop.
            var file=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("vaporworks-elytra-subscriptions.json");
            Files.writeString(file,PhoneData.JSON.toJson(Map.of(player.getUUID().toString(),now-1)));
            ElytraSubscription.load(server);
            check(!ElytraSubscription.active(player),"Expired subscription rejected by real clock");
            player.startFallFlying();suppression.invoke(null,player);
            check(!player.isFallFlying(),"Expiry stops active flight");
            check(!player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER),"Expiry reapplies component suppression");
            check(!player.tryToStartFallFlying(),"Expired player cannot restart flight");
            return checks;
        } finally {economy.getMethod("shutdown").invoke(null);}
    }
}
