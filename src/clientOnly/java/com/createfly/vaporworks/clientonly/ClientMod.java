package com.createfly.vaporworks.clientonly;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.*;
import net.minecraft.network.chat.Component;
import org.slf4j.*;

public final class ClientMod implements ClientModInitializer {
    public static final Logger LOG=LoggerFactory.getLogger("vaporworks-client");
    @Override public void onInitializeClient(){
        RelayClient.init();
        ClientTickEvents.END_CLIENT_TICK.register(mc->{RelayClient.tick(mc);HookahMarkers.tick(mc);ClientSmoke.tick(mc);if(mc.level==null)BoomboxAudio.stopIfLoaded();});
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{RelayClient.close();BoomboxAudio.stop();});
        ItemTooltipCallback.EVENT.register((stack,context,flag,lines)->{
            Catalog.Device d=device(stack);if(d==null)return;
            lines.add(Component.literal(d.model().label()));
            if(d.model().max()>0)lines.add(Component.literal(d.flavor().label()+" · "+d.watts()+" Вт"));
        });
        LOG.info("Vaporworks client-only: {} models, no server registries or custom Minecraft packets",Catalog.MODELS.size());
    }
    public static Catalog.Device device(ItemStack stack){
        if(!stack.is(Items.IRON_INGOT))return null;
        Component name=stack.get(DataComponents.CUSTOM_NAME);var device=name==null?null:Catalog.parse(name.getString());return device==null||Catalog.external(device.model())?null:device;
    }
}
