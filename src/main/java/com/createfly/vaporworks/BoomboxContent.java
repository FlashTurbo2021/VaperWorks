package com.createfly.vaporworks;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
public final class BoomboxContent {
 private static Identifier id(String s){return Identifier.fromNamespaceAndPath(Vaporworks.ID,s);}
 public static final BoomboxBlock BLOCK=Registry.register(BuiltInRegistries.BLOCK,id("boombox"),new BoomboxBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK,id("boombox"))).strength(.8f).noOcclusion()));
 public static final BlockEntityType<BoomboxBlockEntity> ENTITY=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id("boombox"),new BlockEntityType<>(BoomboxBlockEntity::new,Set.of(BLOCK)));
 public static final net.minecraft.world.inventory.MenuType<BoomboxMenu> MENU=Registry.register(BuiltInRegistries.MENU,id("boombox"),new net.minecraft.world.inventory.MenuType<>(BoomboxMenu::new,net.minecraft.world.flag.FeatureFlags.VANILLA_SET));
 public static void init(){}
 private BoomboxContent(){}
}
