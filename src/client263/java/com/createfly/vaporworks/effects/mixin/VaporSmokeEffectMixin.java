package com.createfly.vaporworks.effects.mixin;

import com.createfly.vaporworks.clientonly.Catalog;
import com.createfly.vaporworks.effects.ClientUse;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only completed local puffs affect dependence; remote smoke stays cosmetic. */
@Pseudo
@Mixin(targets="com.createfly.vaporworks.clientonly.ClientSmoke",remap=false)
public abstract class VaporSmokeEffectMixin {
    @Inject(method="remote",at=@At("HEAD"),remap=false)
    private static void vaporfx$empty_vesselRemote(com.google.gson.JsonObject event,CallbackInfo ci) {
        com.createfly.vaporworks.effects.VisualSync.remote(event);
    }
    @Shadow private static Catalog.Device own;
    @Shadow private static int held;
    @Inject(method="finish",at=@At("HEAD"),remap=false)
    private static void vaporfx$rolledEffect(Minecraft mc,boolean puff,CallbackInfo ci) {
        if(puff && held>=12 && own!=null) {
            if(own.model().id().equals("effect_stick_003"))ClientUse.applyRolledCigarette(held);
            else { com.createfly.vaporworks.effects.VisualEffectsClient.state.consumePuff(held);
                com.createfly.vaporworks.effects.VisualEffectsClient.save(); }
        }
    }
}
