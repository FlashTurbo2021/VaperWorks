package com.createfly.vaporworks;

import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

/** Bottles retain their actual remaining contents when a small tank is topped up. */
public class JuiceItem extends Item {
    private final String flavor;
    private final float vaporMultiplier;
    private final int volumeMl,nicotine;
    public JuiceItem(Properties properties,String flavor,float vaporMultiplier){this(properties,flavor,vaporMultiplier,16,defaultVolume(flavor),defaultStrength(flavor));}
    protected JuiceItem(Properties properties,String flavor,float vaporMultiplier,int stackSize){this(properties,flavor,vaporMultiplier,stackSize,30,0);}
    public JuiceItem(Properties properties,String flavor,float vaporMultiplier,int volumeMl,int nicotine){this(properties,flavor,vaporMultiplier,16,volumeMl,nicotine);}
    private JuiceItem(Properties properties,String flavor,float vaporMultiplier,int stackSize,int volumeMl,int nicotine){
        super(properties.stacksTo(stackSize));this.flavor=flavor;this.vaporMultiplier=vaporMultiplier;this.volumeMl=volumeMl;this.nicotine=nicotine;
    }
    private static int defaultVolume(String flavor){return switch(flavor){case "fog","cloud","vanilla","coffee","cola","tropical","apple"->30;default->10;};}
    private static int defaultStrength(String flavor){return switch(flavor){case "fog"->0;case "cloud","vanilla","apple"->3;case "coffee","cola","berry","grape","watermelon","citrus","tropical"->6;case "tobacco"->12;default->20;};}
    public String flavor(){return flavor;}
    public String flavor(ItemStack stack){return flavor;}
    public float vaporMultiplier(){return vaporMultiplier;}
    public int strength(ItemStack stack){return nicotine;}
    public int volumeMl(){return volumeMl;}
    public int remaining(ItemStack stack){return Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("bottle_liquid_u").orElse(volumeMl*1000),0,volumeMl*1000);}
    public void drain(Player player,ItemStack supply,int units){
        int left=Math.max(0,remaining(supply)-units);
        if(supply.getCount()==1&&left>0){CustomData.update(DataComponents.CUSTOM_DATA,supply,data->data.putInt("bottle_liquid_u",left));return;}
        ItemStack remainder=left>0?supply.copyWithCount(1):new ItemStack(Items.GLASS_BOTTLE);
        if(left>0)CustomData.update(DataComponents.CUSTOM_DATA,remainder,data->data.putInt("bottle_liquid_u",left));
        supply.shrink(1);
        if(!player.addItem(remainder))player.drop(remainder,false,net.minecraft.util.Prediction.SERVER_ONLY);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,TooltipDisplay display,Consumer<Component> tooltip,TooltipFlag flag){
        tooltip.accept(Component.literal(VaporDeviceItem.formatLiquid(remaining(stack))+"/"+volumeMl+" мл · "+strength(stack)+" мг/мл"));
        tooltip.accept(Component.literal("Заправка: ПКМ вейпом, жидкость во второй руке"));
    }
}
