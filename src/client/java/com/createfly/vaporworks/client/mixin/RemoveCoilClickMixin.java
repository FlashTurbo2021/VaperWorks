package com.createfly.vaporworks.client.mixin;

import com.createfly.vaporworks.RemoveCoilPayload;
import com.createfly.vaporworks.VaporDeviceItem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class RemoveCoilClickMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void vaporworks$removeCoil(CallbackInfoReturnable<Boolean> callback) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !client.player.isShiftKeyDown()
            || !client.player.getOffhandItem().isEmpty()) return;
        ItemStack stack = client.player.getMainHandItem();
        if (!(stack.getItem() instanceof VaporDeviceItem)
            || !stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                .getBoolean("infinite_coil").orElse(false)) return;
        if (ClientPlayNetworking.canSend(RemoveCoilPayload.TYPE)) {
            ClientPlayNetworking.send(RemoveCoilPayload.INSTANCE);
            callback.setReturnValue(false);
        }
    }
}
