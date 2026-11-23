package com.createfly.vaporworks.client.mixin;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(EditBox.class)
public interface PhoneEditBoxAccessor {
    @Accessor("displayPos") int vaporworks$displayPos();
    @Accessor("highlightPos") int vaporworks$highlightPos();
}
