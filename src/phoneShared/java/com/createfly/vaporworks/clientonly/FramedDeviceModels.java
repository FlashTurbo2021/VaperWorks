package com.createfly.vaporworks.clientonly;

import com.createfly.vaporworks.client.LandlineScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class FramedDeviceModels {
    private FramedDeviceModels() {}

    public static Identifier bundledModel(ItemStack stack) {
        String model = LandlineScreen.itemModel(stack);
        if (model == null) model = KsepsMonitors.model(stack);
        if (model == null) return null;

        String directory = model.equals("cellphone") ? "weapons/shield/" : "furniture/furniture/";
        Identifier resource = Identifier.fromNamespaceAndPath("ksepsp", "models/item/9_0/" + directory + model + ".json");
        var resources = Minecraft.getInstance().getResourceManager();
        if (resources.getResource(resource).isPresent()) return null;

        String itemModel = "furniture_" + model;
        Identifier definition = Identifier.fromNamespaceAndPath("vaporworks", "items/" + itemModel + ".json");
        return resources.getResource(definition).isPresent()
                ? Identifier.fromNamespaceAndPath("vaporworks", itemModel) : null;
    }
}
