package com.createfly.vaporworks;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;
import java.util.UUID;

/** Read the real picture component, never accept a client-supplied picture ID. */
public final class PhonePhotos {
    public static UUID picture(ItemStack stack){
        if(!FabricLoader.getInstance().isModLoaded("camerapture"))return null;
        return read(stack);
    }
    private static UUID read(ItemStack stack){
        if(!(stack.getItem() instanceof me.chrr.camerapture.item.PictureItem))return null;
        var data=me.chrr.camerapture.item.PictureItem.getPictureData(stack);
        return data==null?null:data.id();
    }
    private PhonePhotos(){}
}
