package com.createfly.vaporworks.clientonly;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.nio.charset.StandardCharsets;
/** Optional voice integration stays isolated so the main mod also loads without Simple Voice Chat. */
public final class VoiceBridgeCalls {
    public static void call(String target){
        if(!FabricLoader.getInstance().isModLoaded("voicechat")){RelayClient.status="Установи Simple Voice Chat для звонков";return;}
        try{Adapter.call(target);}catch(LinkageError|RuntimeException e){RelayClient.status="Звонок недоступен: "+e.getMessage();}
    }
    private static final class Adapter {
        static void call(String target){
            var api=VoiceBridge.api;
            if(api==null||api.isDisconnected()){RelayClient.status="На игровом сервере нет подключения Simple Voice Chat";return;}
            String conversation=target.startsWith("g:")?target:String.join(":",new TreeSet<>(List.of(RelayClient.account,target)));
            String seed=RelayClient.room+":"+conversation;
            String group="VW-"+UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)).toString().substring(0,12);
            var groups=de.maxhenkel.voicechat.voice.client.ClientManager.getGroupManager().getGroups();
            var match=groups.stream().filter(g->g.getName().equals(group)).findFirst();
            var connection=Minecraft.getInstance().getConnection();if(connection==null)return;
            if(match.isPresent())connection.send(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new de.maxhenkel.voicechat.net.JoinGroupPacket(match.get().getId(),"")));
            else connection.send(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new de.maxhenkel.voicechat.net.CreateGroupPacket(group,"",de.maxhenkel.voicechat.api.Group.Type.NORMAL)));
            RelayClient.message(target,"☎ Звонок: нажми «Звонок SVC» в этом чате. Группа "+group);
            RelayClient.status="Запрос голосовой группы отправлен: "+group;
        }
    }
    private VoiceBridgeCalls(){}
}
