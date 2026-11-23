package com.createfly.vaporworks;

import team.reborn.energy.api.base.SimpleEnergyItem;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

/** Charges held phones/vapes while enabled in the inventory. Energy is transferred, never created. */
public final class PowerbankItem extends Item implements SimpleEnergyItem {
    private final long capacity,rate;
    public PowerbankItem(Properties properties,long capacity,long rate){super(properties.stacksTo(1));this.capacity=capacity;this.rate=rate;}
    @Override public long getEnergyCapacity(ItemStack stack){return capacity;}
    @Override public long getEnergyMaxInput(ItemStack stack){return 1024;}
    @Override public long getEnergyMaxOutput(ItemStack stack){return rate;}
    public static boolean enabled(ItemStack stack){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean("powerbank_on").orElse(false);}
    @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
        if(!level.isClientSide()){
            ItemStack stack=player.getItemInHand(hand);boolean on=!enabled(stack);
            CustomData.update(DataComponents.CUSTOM_DATA,stack,data->data.putBoolean("powerbank_on",on));
            player.sendSystemMessage(Component.literal(on?"Повербанк включён: держите телефон или заряжаемый вейп в любой руке":"Повербанк выключен"));
        }
        return InteractionResult.SUCCESS;
    }
    public long transfer(ItemStack bank,ItemStack target){
        if(bank==target||target.isEmpty()||target.getCount()!=1||bank.getCount()!=1||!(target.getItem() instanceof PhoneItem||target.getItem() instanceof VaporDeviceItem))return 0;
        if(target.getItem() instanceof VaporDeviceItem device)device.initialize(target);
        SimpleEnergyItem receiver=(SimpleEnergyItem)target.getItem();
        long stored=Math.clamp(receiver.getStoredEnergy(target),0,receiver.getEnergyCapacity(target));
        long amount=Math.min(Math.min(Math.max(0,getStoredEnergy(bank)),rate),Math.min(receiver.getEnergyMaxInput(target),receiver.getEnergyCapacity(target)-stored));
        if(amount<=0)return 0;
        setStoredEnergy(bank,getStoredEnergy(bank)-amount);receiver.setStoredEnergy(target,stored+amount);return amount;
    }
    public static void init(){ServerTickEvents.END_SERVER_TICK.register(server->{
        for(var player:server.getPlayerList().getPlayers()){
            boolean changed=false;
            for(int i=0;i<player.getInventory().getContainerSize();i++){
                var bank=player.getInventory().getItem(i);
                if(bank.getItem() instanceof PowerbankItem item&&enabled(bank)){
                    long sent=item.transfer(bank,player.getMainHandItem());
                    if(sent==0)sent=item.transfer(bank,player.getOffhandItem());
                    changed|=sent>0;
                }
            }
            if(changed)player.inventoryMenu.broadcastChanges();
        }
    });}
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,TooltipDisplay display,Consumer<Component> tooltip,TooltipFlag flag){
        tooltip.accept(Component.literal("Заряд: "+getStoredEnergy(stack)+"/"+capacity+" FE"));
        tooltip.accept(Component.literal("Выход: "+rate+" FE/тик · "+(enabled(stack)?"включён":"выключен")));
        tooltip.accept(Component.literal("ПКМ: вкл/выкл · заряжает устройство в руке, находясь в инвентаре"));
        tooltip.accept(Component.literal("Сначала зарядите повербанк от FE-зарядки"));
    }
    @Override public boolean isBarVisible(ItemStack stack){return true;}
    @Override public int getBarWidth(ItemStack stack){return (int)Math.clamp(Math.round(13.0*getStoredEnergy(stack)/capacity),0,13);}
    @Override public int getBarColor(ItemStack stack){return enabled(stack)?0x5bdba6:0x6c8cab;}
}
