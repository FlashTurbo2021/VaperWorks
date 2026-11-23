package com.createfly.vaporworks;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Optional read-only bridge; phone rendering never opens the addon's desktop window. */
public final class PhoneNavigator {
    public record Leg(String train,String line,String from,String to,long departure,long arrival,boolean estimated) {}
    public record Journey(List<Leg> legs,long departure,long arrival) {}
    public record Data(int serial,long now,long clock,List<String> stations,List<Journey> journeys,String error) {}
    public static void query(ServerPlayer player,String from,String to,int serial) {
        Data result;
        if(!FabricLoader.getInstance().isModLoaded("createrailwaysnavigator"))
            result=new Data(serial,0,0,List.of(),List.of(),"Railways Navigator не установлен на сервере");
        else try {
            Class<?> type=Class.forName("de.mrjulsen.crn.port.RailwayBackend");
            Object backend=type.getField("INSTANCE").get(null);
            var snapshot=PhoneData.JSON.toJsonTree(type.getMethod("snapshot").invoke(backend)).getAsJsonObject();
            var stations=PhoneData.JSON.fromJson(snapshot.get("stations"),String[].class);
            Object routes=from.isBlank()||to.isBlank()?List.of():type.getMethod("search",String.class,String.class).invoke(backend,from,to);
            Journey[] journeys=PhoneData.JSON.fromJson(PhoneData.JSON.toJsonTree(routes),Journey[].class);
            result=new Data(serial,snapshot.get("now").getAsLong(),snapshot.get("clock").getAsLong(),List.of(stations),List.of(journeys),"");
        } catch(ReflectiveOperationException|LinkageError|RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("vaporworks").warn("Phone navigator query failed",e);
            result=new Data(serial,0,0,List.of(),List.of(),"Не удалось получить расписание. Проверьте версию Railways Navigator");
        }
        if(ServerPlayNetworking.canSend(player,PhonePayload.Navigation.TYPE))ServerPlayNetworking.send(player,new PhonePayload.Navigation(result));
    }
    private PhoneNavigator() {}
}
