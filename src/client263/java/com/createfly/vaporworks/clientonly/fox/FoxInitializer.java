package com.createfly.vaporworks.clientonly.fox;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class FoxInitializer implements ClientModInitializer {
    @Override public void onInitializeClient() {
        if (!FabricLoader.getInstance().isModLoaded("voicechat")) return;
        try {
            var initializer = (ClientModInitializer) Class.forName("dev.yukiinotenshi.simplephonepromax.SimpleVoiceCallClient").getConstructor().newInstance();
            initializer.onInitializeClient();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot initialize Fox Mobile", error);
        }
    }
}
