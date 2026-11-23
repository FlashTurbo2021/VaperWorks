package com.createfly.vaporworks.client.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="de.mrjulsen.crn.client.gui.overlay.RouteDetailsOverlay",remap=false)
public abstract class PhoneNavigatorBoardMixin {
 @Inject(method="receiveBoard",at=@At("HEAD"),require=0,remap=false)
 private static void vaporworks$phoneBoard(@Coerce Object payload,CallbackInfo ci){
  var screen=net.minecraft.client.Minecraft.getInstance().gui.screen();
  if(screen instanceof com.createfly.vaporworks.client.PhoneScreen phone)phone.acceptNavigatorBoard(payload);
 }
}
