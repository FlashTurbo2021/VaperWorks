package com.createfly.vaporworks;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.item.Item;
import java.util.*;

public final class PhoneComponents {
    public static final Map<String,Item> ITEMS=new LinkedHashMap<>();
    static {
        for(String part:List.of("processor","housing","screen","battery","phone")) {
            if(!part.equals("phone")) register("phone_"+part);
            register("incomplete_phone_"+part);
        }
    }
    private static void register(String name) {
        Identifier id=Identifier.fromNamespaceAndPath(Vaporworks.ID,name);
        ITEMS.put(name,Registry.register(BuiltInRegistries.ITEM,id,new Item(new Item.Properties()
            .setId(ResourceKey.create(Registries.ITEM,id)).stacksTo(1))));
    }
    public static void init() {}
    private PhoneComponents() {}
}
