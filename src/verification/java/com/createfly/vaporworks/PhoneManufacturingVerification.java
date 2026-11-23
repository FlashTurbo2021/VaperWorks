package com.createfly.vaporworks;

import com.mojang.authlib.GameProfile;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.util.RandomSource;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import team.reborn.energy.api.EnergyStorage;
import java.util.*;

final class PhoneManufacturingVerification {
    private static int checks;
    private static void check(boolean ok,String message) {if(!ok)throw new AssertionError(message);checks++;}
    @SuppressWarnings({"rawtypes","unchecked"})
    static int run(MinecraftServer server) throws Exception {
        for(String part:List.of("processor","housing","screen","battery","phone")) {
            var key=ResourceKey.<Recipe<?>>create(Registries.RECIPE,Identifier.fromNamespaceAndPath(Vaporworks.ID,"phone/"+part));
            var recipe=server.getRecipeManager().byKey(key).orElseThrow().value();
            var type=recipe.getClass();
            check(type.getSimpleName().equals("SequencedAssemblyRecipe"),"Actual Create assembly loaded: "+part);
            Ingredient base=(Ingredient)type.getMethod("ingredient").invoke(recipe);
            ItemStack current=new ItemStack(base.items().findFirst().orElseThrow());
            List<?> sequence=(List<?>)type.getMethod("sequence").invoke(recipe);
            check(sequence.size()>=6,"Complex multi-step chain: "+part);
            for(Object step:sequence) {
                Class<?> stepType=step.getClass();RecipeInput input;
                boolean deploying=stepType.getSimpleName().equals("DeployerApplicationRecipe");
                if(deploying) {
                    Ingredient ingredient=(Ingredient)stepType.getMethod("ingredient").invoke(step);
                    ItemStack component=new ItemStack(ingredient.items().findFirst().orElseThrow());
                    input=(RecipeInput)Class.forName("com.zurrtum.create.content.kinetics.deployer.ItemApplicationInput")
                        .getConstructor(ItemStack.class,ItemStack.class).newInstance(current,component);
                } else input=new SingleRecipeInput(current);
                check(((Recipe)step).matches(input,server.overworld()),"Next machine accepts actual previous output: "+part);
                var assemble=stepType.getMethod("assemble",input.getClass(),RandomSource.class);
                List<ItemStack> outputs=(List<ItemStack>)assemble.invoke(step,input,RandomSource.create(42));
                check(outputs.size()==1 && !outputs.getFirst().isEmpty(),"Machine produces one valid intermediate: "+part);
                current=outputs.getFirst();
            }
            Item expected=part.equals("phone")?Vaporworks.BIG_SAMSUNG_PHONE:PhoneComponents.ITEMS.get("phone_"+part);
            check(current.is(expected),"Entire chain produces correct final component: "+part);
        }
        var player=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"BatteryTest"),ClientInformation.createDefault());
        var phone=(PhoneItem)Vaporworks.BIG_SAMSUNG_PHONE;
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(phone));
        ItemStack stack=player.getMainHandItem();
        check(PhoneItem.charge(stack)==0,"Fresh phone is uncharged");
        check(!PhoneService.holding(player),"Empty phone cannot perform app actions");
        var storage=EnergyStorage.ITEM.find(stack,ContainerItemContext.ofPlayerHand(player,InteractionHand.MAIN_HAND));
        check(storage!=null && storage.getCapacity()==PhoneItem.CAPACITY,"Actual FE item lookup exposes phone battery");
        try(var transaction=Transaction.openOuter()) {
            check(storage.insert(100000,transaction)==512,"FE input respects charging rate");transaction.commit();
        }
        stack=player.getMainHandItem();
        check(PhoneItem.charge(stack)==512,"FE charge committed to actual item");
        try(var transaction=Transaction.openOuter()) {
            check(storage.extract(512,transaction)==0,"Phone cannot be drained through charger output");
        }
        phone.setStoredEnergy(stack,PhoneItem.CAPACITY);
        PhoneService.open(player);
        var configuredPhone=player.getMainHandItem();
        String prefs="{\"installed\":[\"vpn\"],\"wallpaper\":2,\"ownerName\":\"PhoneTest\"}";
        PhoneService.handle(player,new PhonePayload.Action("preferences",prefs,"",0));
        check(configuredPhone.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getStringOr("phone_preferences","").equals(prefs),"Preferences saved on the physical phone");
        var freshPhone=new ItemStack(Vaporworks.BIG_SAMSUNG_PHONE);
        check(freshPhone.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getStringOr("phone_preferences","").isEmpty(),"New phone does not inherit player apps");
        var transferred=configuredPhone.copy();
        check(transferred.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getStringOr("phone_preferences","").equals(prefs),"Transferred phone retains apps and settings");

        long tick=server.overworld().getGameTime();
        PhoneService.tickPhone(player,tick);
        check(PhoneItem.charge(stack)==PhoneItem.CAPACITY-5,"Open phone consumes power on server tick");
        PhoneService.handle(player,new PhonePayload.Action("close","","",0),System.currentTimeMillis());
        PhoneService.tickPhone(player,tick+1);
        check(PhoneItem.charge(stack)==PhoneItem.CAPACITY-5,"Closed phone stops consuming power");
        PhoneService.open(player);PhoneService.tickPhone(player,tick+101);
        check(PhoneItem.charge(stack)==PhoneItem.CAPACITY-5,"Missing heartbeat ends power consumption");
        phone.setStoredEnergy(stack,5);PhoneService.open(player);PhoneService.tickPhone(player,tick);
        check(PhoneItem.charge(stack)==0 && !PhoneService.holding(player),"Last charge consumed and apps disabled");
        phone.setStoredEnergy(stack,PhoneItem.CAPACITY-10);
        storage=EnergyStorage.ITEM.find(stack,ContainerItemContext.ofPlayerHand(player,InteractionHand.MAIN_HAND));
        try(var transaction=Transaction.openOuter()) {check(storage.insert(512,transaction)==10,"Charging stops at full capacity");transaction.commit();}
        check(PhoneItem.charge(player.getMainHandItem())==PhoneItem.CAPACITY,"Full battery capped correctly");
        return checks;
    }
}
