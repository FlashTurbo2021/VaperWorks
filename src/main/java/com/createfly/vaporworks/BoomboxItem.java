package com.createfly.vaporworks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.Level;
import team.reborn.energy.api.base.SimpleEnergyItem;
import java.util.List;

/** The physical item owns its disc, charge and play intent. */
public final class BoomboxItem extends Item implements SimpleEnergyItem {
    public static final long CAPACITY=120000, DRAIN=2;
    public BoomboxItem(Properties properties){super(properties.stacksTo(1));}
    public long getEnergyCapacity(ItemStack stack){return CAPACITY;}
    public long getEnergyMaxInput(ItemStack stack){return 512;}
    public long getEnergyMaxOutput(ItemStack stack){return 0;}
    public static final int SLOTS=5;
    public static net.minecraft.core.NonNullList<ItemStack> discs(ItemStack stack){
        var list=net.minecraft.core.NonNullList.withSize(SLOTS,ItemStack.EMPTY);
        stack.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).copyInto(list);return list;
    }
    public static int selected(ItemStack stack){return Math.clamp(data(stack).getIntOr("boombox_track",0),0,SLOTS-1);}
    public static void selected(ItemStack stack,int slot){CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putInt("boombox_track",Math.clamp(slot,0,SLOTS-1)));}
    public static ItemStack disc(ItemStack stack){return discs(stack).get(selected(stack));}
    public static void discs(ItemStack stack,List<ItemStack> list){stack.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(list));}
    public static void disc(ItemStack stack,ItemStack disc){var list=discs(stack);list.set(selected(stack),disc.isEmpty()?ItemStack.EMPTY:disc.copyWithCount(1));discs(stack,list);}
    public static boolean isDisc(ItemStack s){return !s.isEmpty()&&s.has(DataComponents.JUKEBOX_PLAYABLE);}
    public static int next(ItemStack stack,int direction){var list=discs(stack);for(int n=1;n<=SLOTS;n++){int i=Math.floorMod(selected(stack)+direction*n,SLOTS);if(!list.get(i).isEmpty())return i;}return -1;}
    public static String titleOf(ItemStack record){if(record.isEmpty())return "Пусто";var custom=data(record).getCompound("customdiscs");if(custom.isPresent()){String name=custom.get().getStringOr("name","");if(!name.isBlank())return name;}var song=record.get(DataComponents.JUKEBOX_PLAYABLE);return record.has(DataComponents.CUSTOM_NAME)||song==null?record.getHoverName().getString():song.song().value().description().getString();}
    public static boolean playing(ItemStack stack){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBooleanOr("boombox_playing",false);}
    public static void playing(ItemStack stack,boolean value){CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putBoolean("boombox_playing",value));}
    public static net.minecraft.nbt.CompoundTag data(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    public static String id(ItemStack s){String id=data(s).getStringOr("boombox_id","");if(id.isEmpty()){id=java.util.UUID.randomUUID().toString();String value=id;CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putString("boombox_id",value));}return id;}
    public static void owner(ItemStack s,ServerPlayer p){CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putString("boombox_owner",p.getUUID().toString()));id(s);}
    public static int strapColor(ItemStack s){return data(s).getIntOr("boombox_strap_color",0x30363b)&0xffffff;}
    public static void strapColor(ItemStack s,int color){CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putInt("boombox_strap_color",color&0xffffff));}
    public static int volume(ItemStack s){return Math.clamp(data(s).getIntOr("boombox_volume",75),0,100);}
    public static int elapsed(ItemStack s){return Math.max(0,data(s).getIntOr("boombox_elapsed",0));}
    public static void elapsed(ItemStack s,int ticks){CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putInt("boombox_elapsed",Math.max(0,ticks)));}
    public static boolean paused(ItemStack s){return data(s).getBooleanOr("boombox_paused",false);}
    public static String skin(ItemStack s){String value=data(s).getStringOr("boombox_skin","black");return SKINS.contains(value)?value:"black";}
    public static final List<String> SKINS=List.of("black","silver","stickers","worn");
    public static final List<String> SKIN_NAMES=List.of("Чёрный","Серебристое ретро","С наклейками","Потёртый");
    public static void skin(ItemStack s,String value){if(!SKINS.contains(value))return;CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putString("boombox_skin",value));model(s,false);}
    public static void model(ItemStack s,boolean pressed){s.set(DataComponents.ITEM_MODEL,net.minecraft.resources.Identifier.fromNamespaceAndPath(Vaporworks.ID,"boombox_"+skin(s)+(pressed?"_pressed_"+(List.of("power","pause","eject").contains(data(s).getStringOr("boombox_button",""))?data(s).getStringOr("boombox_button",""):"pause"):"")));}
    public static void press(ItemStack s,long time,String key){CustomData.update(DataComponents.CUSTOM_DATA,s,t->{t.putLong("boombox_button_until",time+5);t.putString("boombox_button",key);});model(s,true);}
    public static String title(ItemStack s){return disc(s).isEmpty()?"Нет пластинки":titleOf(disc(s));}
    @Override public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext ctx){
        // Sneak + a block places the complete physical item, preserving the disc and battery.
        if(!ctx.isSecondaryUseActive())return InteractionResult.PASS;
        var pos=ctx.getClickedPos().relative(ctx.getClickedFace());var level=ctx.getLevel();var p=ctx.getPlayer();
        if(p==null||!level.mayInteract(p,pos)||!p.mayUseItemAt(pos,ctx.getClickedFace(),ctx.getItemInHand())||!level.getBlockState(pos).canBeReplaced())return InteractionResult.FAIL;
        if(!level.isClientSide()&&p instanceof ServerPlayer sp){
            var stack=ctx.getItemInHand();owner(stack,sp);BoomboxService.detach(stack);
            if(level.setBlock(pos,BoomboxContent.BLOCK.defaultBlockState().setValue(BoomboxBlock.FACING,p.getDirection().getOpposite()),3)&&level.getBlockEntity(pos) instanceof BoomboxBlockEntity box){box.box=stack.copyWithCount(1);stack.shrink(1);box.changed();}
        }return InteractionResult.SUCCESS;
    }
    @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
        if(!(player instanceof ServerPlayer p))return InteractionResult.SUCCESS;
        ItemStack box=p.getItemInHand(hand);owner(box,p);
        BoomboxInventory.open(p,box,()->BoomboxService.carried(p).stream().anyMatch(b->b==box),()->{});
        return InteractionResult.SUCCESS;
    }
    @Override public boolean isBarVisible(ItemStack stack){return true;}
    @Override public int getBarWidth(ItemStack stack){return (int)Math.clamp(getStoredEnergy(stack)*13/CAPACITY,0,13);}
    @Override public int getBarColor(ItemStack stack){return getStoredEnergy(stack)>CAPACITY/5?0x57d69a:0xf16f65;}
}
