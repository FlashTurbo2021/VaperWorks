package com.createfly.vaporworks.client;

import com.createfly.vaporworks.VaporParticles;
import com.createfly.vaporworks.HookahContent;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;

public final class VaporworksClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        PhoneNetwork.init();
        VaporExhalationClient.init();
        PhoneClient.init();
        BoomboxClient.init();
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("voicechat")) DiscLyricsClient.init();
        net.minecraft.client.gui.screens.MenuScreens.register(com.createfly.vaporworks.BoomboxContent.MENU,BoomboxScreen::new);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(client->PhoneBrowser.prewarm());
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(client->PhoneBrowser.shutdown());
        BlockEntityRenderers.register(com.createfly.vaporworks.BoomboxContent.ENTITY, BoomboxBlockRenderer::new);
        BlockEntityRenderers.register(HookahContent.BLOCK_ENTITY, HookahRenderer::new);
        ParticleProviderRegistry.getInstance().register(VaporParticles.CLOUD,
            sprites -> (options, level, x, y, z, vx, vy, vz, random) ->
                new VaporCloudParticle(level, x, y, z, vx, vy, vz, sprites.first(), options, random));
    }
}
