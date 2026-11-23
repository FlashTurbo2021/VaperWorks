package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.client.PhoneClient;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The installed call engine must recognize Vaporworks devices too. */
@Pseudo
@Mixin(targets={"dev.yukiinotenshi.simplephonepromax.phone.PhoneDetector","com.yogurt278990.simplevoicecall.phone.PhoneDetector"},remap=false)
public abstract class CallPhoneDetectorMixin {
    @Inject(target=@Desc(value="isPhone",args=ItemStack.class,ret=boolean.class),at=@At("HEAD"),remap=false,cancellable=true,require=0)
    private static void vaporworks$device(ItemStack stack,CallbackInfoReturnable<Boolean> ci){
        if(PhoneClient.isPhone(stack))ci.setReturnValue(true);
    }
}
