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
        LaptopDevices.registerCatalog();
        net.fabricmc.fabric.api.resource.v1.ResourceLoader.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES).registerReloadListener(
            net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","content"),
            (net.minecraft.server.packs.resources.ResourceManagerReloadListener) resources -> {
                try(var catalog=resources.openAsReader(net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","client_catalog.json"));
                    var effects=resources.openAsReader(net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporfx","renames.json"))) {
                    try(var devices=resources.openAsReader(net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","portable_devices.json"))){LaptopDevices.reloadAliases(devices);}
                    Catalog.reload(catalog);
                    LaptopDevices.registerCatalog();
                    com.createfly.vaporworks.effects.RenamedItems.load(effects);
                    com.createfly.vaporworks.effects.VaporworksCompat.registerAnvilItems();
                } catch(Exception error) { LOG.error("Unable to reload content pack",error); }
            });
        RelayClient.init();
        com.createfly.vaporworks.client.PhoneCallView.registerKey();
        ClientTickEvents.END_CLIENT_TICK.register(mc->{RelayClient.tick(mc);com.createfly.vaporworks.client.PhoneClient.tickCalls(mc);HookahMarkers.tick(mc);HookahHoses.tick(mc);ClientSmoke.tick(mc);ClientVisualToken.tick(mc);BoomboxAudio.tick(mc);BoomboxCarry.tick(mc);if(mc.level==null)BoomboxAudio.stopIfLoaded();});
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{com.createfly.vaporworks.client.PhoneClient.shutdown();RelayClient.close();BoomboxAudio.stop();});
        ItemTooltipCallback.EVENT.register((stack,context,flag,lines)->{
            if(LaptopDevices.isLaptop(stack)){
                var profile=LaptopDevices.profile(stack);lines.add(Component.literal(profile.label()));
                lines.add(Component.literal("ПКМ в руке или рамке · Shift+ПКМ: повернуть рамку"));
                lines.add(Component.literal(profile.tablet()?"Планшет · "+(profile.android()?"Android":"Windows 11"):"Клавиатура RU/EN и тачпад · приложения и данные телефона"));
                return;
            }
            Catalog.Device d=device(stack);if(d==null)return;
            lines.add(Component.literal(d.model().label()));
            if(d.model().powered())lines.add(Component.literal(d.flavor().label()+" · "+d.watts()+" Вт"));
            if(d.model().kind().equals("hose"))lines.add(Component.literal("ПКМ по кальяну: подключить · радиус 6 блоков"));
            if(d.model().kind().equals("vessel"))lines.add(Component.literal(d.flavor().label()+" · слиток в рамку рядом с варочной стойкой"));
            if(d.model().kind().equals("visual_token")){
                lines.add(Component.literal("Удерживай ПКМ 1,2 с · визуальный эффект 30 с · без игровых бонусов"));
                if(net.minecraft.client.Minecraft.getInstance().options.screenEffectScale().get()<=0)
                    lines.add(Component.literal("Экранные эффекты выключены: включи их в настройках доступности Minecraft"));
            }
        });
        LOG.info("Vaporworks client-only: {} models, no server registries or custom Minecraft packets",Catalog.MODELS.size());
    }
    public static Catalog.Device device(ItemStack stack){
        Component name=stack.get(DataComponents.CUSTOM_NAME);var device=name==null?null:Catalog.parse(name.getString());return device==null||Catalog.external(device.model())||!Catalog.acceptsBase(device.model(),net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())?null:device;
    }
}
