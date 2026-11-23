package com.createfly.vaporworks.client.mixin;
import com.createfly.vaporworks.client.BoomboxRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.*;
@Mixin(AvatarRenderState.class)
public class BoomboxStateMixin implements BoomboxRenderState {
 @Unique private final ItemStackRenderState vaporworks$boombox=new ItemStackRenderState();
 public ItemStackRenderState vaporworks$boombox(){return vaporworks$boombox;}
}
