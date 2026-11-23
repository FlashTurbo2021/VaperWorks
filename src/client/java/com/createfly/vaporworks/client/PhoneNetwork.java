package com.createfly.vaporworks.client;

import com.createfly.vaporworks.PhonePayload;
import com.createfly.vaporworks.RemoveCoilPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ServerboundPlayChannelEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Optional channels must not consume Paper's plugin-channel budget on vanilla servers. */
final class PhoneNetwork {
    private static final List<Runnable> receivers=new ArrayList<>();
    private static boolean enabled;
    static void init(){
        ClientPlayConnectionEvents.INIT.register((handler,client)->enabled=false);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->enabled=false);
        ClientPlayConnectionEvents.JOIN.register((handler,sender,client)->{
            enable();
            org.slf4j.LoggerFactory.getLogger("Vaporworks").info("Optional networking: {}; {} client play channels",enabled?"server supported":"not advertised",ClientPlayNetworking.getReceived().size());
        });
        ServerboundPlayChannelEvents.REGISTER.register((handler,sender,client,channels)->client.execute(PhoneNetwork::enable));
    }
    static <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type,ClientPlayNetworking.PlayPayloadHandler<T> handler){
        receivers.add(()->ClientPlayNetworking.registerReceiver(type,handler));
    }
    private static void enable(){
        if(enabled||Minecraft.getInstance().getConnection()==null)return;
        if(!ClientPlayNetworking.canSend(PhonePayload.Action.TYPE)&&!ClientPlayNetworking.canSend(RemoveCoilPayload.TYPE))return;
        enabled=true;
        for(var receiver:receivers)receiver.run();
    }
    static boolean send(CustomPacketPayload payload){
        if(Minecraft.getInstance().getConnection()==null||!ClientPlayNetworking.canSend(payload.type()))return false;
        ClientPlayNetworking.send(payload);return true;
    }
    private PhoneNetwork(){}
}
