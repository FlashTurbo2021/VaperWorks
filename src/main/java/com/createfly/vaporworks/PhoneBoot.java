package com.createfly.vaporworks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
/** A rare in-game VPN easter egg; state belongs to the physical phone. */
public final class PhoneBoot {
 public static boolean bricks(int roll){return roll==0;}
 public static boolean bricked(ItemStack phone){return phone.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBooleanOr("phone_bricked",false);}
 public static void brick(ItemStack phone){CustomData.update(DataComponents.CUSTOM_DATA,phone,t->t.putBoolean("phone_bricked",true));}
 private PhoneBoot(){}
}
