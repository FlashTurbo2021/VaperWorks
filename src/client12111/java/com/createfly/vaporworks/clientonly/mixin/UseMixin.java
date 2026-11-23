package com.createfly.vaporworks.clientonly.mixin;
import com.createfly.vaporworks.clientonly.ClientSmoke;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Minecraft.class)
public class UseMixin {
    @Inject(method="startUseItem",at=@At("HEAD"),cancellable=true)
    private void vaporworks$use(CallbackInfo ci){if(ClientSmoke.interceptUse((Minecraft)(Object)this))ci.cancel();}
}
