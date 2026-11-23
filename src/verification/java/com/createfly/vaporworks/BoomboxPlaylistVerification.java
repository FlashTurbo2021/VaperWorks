package com.createfly.vaporworks;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;

final class BoomboxPlaylistVerification {
 private static int checks;
 private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);checks++;}
 static int run(MinecraftServer server){
  var player=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"PlaylistTest"),ClientInformation.createDefault());
  var box=new ItemStack(Vaporworks.BOOMBOX);
  box.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(java.util.List.of(new ItemStack(Items.MUSIC_DISC_13))));
  check(BoomboxItem.disc(box).is(Items.MUSIC_DISC_13),"Legacy single disc remains in first slot");
  check(BoomboxItem.discs(box).size()==5,"Legacy container expands to five slots");
  var records=BoomboxItem.discs(box);records.set(3,new ItemStack(Items.MUSIC_DISC_CAT));BoomboxItem.discs(box,records);
  check(BoomboxItem.next(box,1)==3&&BoomboxItem.next(box,-1)==3,"Track traversal skips empty slots both ways");
  BoomboxItem.selected(box,3);check(BoomboxItem.next(box,1)==0,"Playlist wraps to first record");
  var saved=ItemStack.CODEC.encodeStart(server.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),box).getOrThrow();
  var loaded=ItemStack.CODEC.parse(server.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),saved).getOrThrow();
  check(BoomboxItem.selected(loaded)==3&&BoomboxItem.discs(loaded).get(0).is(Items.MUSIC_DISC_13)&&BoomboxItem.disc(loaded).is(Items.MUSIC_DISC_CAT),"Registry codec saves playlist and selected slot together");
  check(BoomboxService.control(player,box,"track",1).equals("Пустой слот"),"Forged selection of empty track rejected");
  check(!BoomboxService.control(player,box,"track",99).isEmpty(),"Out of range selection rejected");
  BoomboxService.control(player,box,"track",0);check(BoomboxItem.playing(box)&&BoomboxItem.selected(box)==0,"Selecting a record starts it");
  BoomboxService.control(player,box,"seek",-10);check(BoomboxItem.elapsed(box)==0,"Backward seek clamps to start");
  BoomboxService.control(player,box,"seek",10);check(BoomboxItem.elapsed(box)==200,"Forward seek updates shared timeline");
  BoomboxService.control(player,box,"next",0);check(BoomboxItem.selected(box)==3&&BoomboxItem.elapsed(box)==0,"Next track resets timeline");
  BoomboxService.control(player,box,"pause",0);check(BoomboxItem.paused(box),"Playlist pauses");
  BoomboxService.control(player,box,"previous",0);check(!BoomboxItem.paused(box)&&BoomboxItem.selected(box)==0,"Previous track resumes");
  player.getInventory().setItem(0,box);var valid=new AtomicBoolean(true);
  var menu=BoomboxInventory.menu(1,player.getInventory(),box,valid::get,()->{});
  check(menu.getType()==BoomboxContent.MENU,"Dedicated boombox menu opens the matching client screen");
  check(menu.slots.get(5).y==79&&menu.slots.get(32).y==137,"Inventory leaves room below records for playback buttons");
  check(menu.clickMenuButton(player,2)&&BoomboxItem.selected(box)==3,"Next button targets open box");
  check(menu.clickMenuButton(player,0)&&BoomboxItem.selected(box)==0,"Previous button targets open box");
  BoomboxItem.elapsed(box,200);
  check(menu.clickMenuButton(player,1)&&!BoomboxItem.playing(box)&&!BoomboxItem.paused(box)&&BoomboxItem.elapsed(box)==0,"Stop button stops and rewinds playback");
  check(menu.clickMenuButton(player,1)&&BoomboxItem.playing(box)&&!BoomboxItem.paused(box),"Same middle button restarts stopped playback");
  check(menu.clickMenuButton(player,1)&&!BoomboxItem.playing(box),"Middle button stops again");
  check(menu.clickMenuButton(player,2)&&BoomboxItem.playing(box),"Next button restarts stopped playback");
  menu.clickMenuButton(player,0);
  check(!menu.clickMenuButton(player,99),"Unknown menu button rejected");
  check(!menu.slots.get(1).mayPlace(new ItemStack(Items.STONE))&&menu.slots.get(1).mayPlace(new ItemStack(Items.MUSIC_DISC_CAT)),"Inventory accepts only records");
  check(menu.slots.get(1).getMaxStackSize()==1,"One physical record per slot");
  player.getInventory().setItem(9,new ItemStack(Items.MUSIC_DISC_BLOCKS));
  menu.quickMoveStack(player,5);
  check(BoomboxItem.discs(box).get(1).is(Items.MUSIC_DISC_BLOCKS)&&player.getInventory().getItem(9).isEmpty(),"Shift insertion transfers one record into persistent stack");
  menu.quickMoveStack(player,1);
  check(BoomboxItem.discs(box).get(1).isEmpty(),"Shift extraction clears persistent slot");
  menu.clicked(2,0,ContainerInput.SWAP,player);check(player.getInventory().getItem(0)==box,"Hotbar swap cannot nest source box inside itself");
  check(menu.quickMoveStack(player,32).isEmpty()&&player.getInventory().getItem(0)==box,"Source box cannot be shift moved while open");
  check(BoomboxService.accessible(player,box),"A carried target stays accessible independently of default selection");
  player.getInventory().setItem(1,new ItemStack(Vaporworks.BOOMBOX));
  player.getInventory().setItem(0,player.getInventory().getItem(1));player.getInventory().setItem(1,box);
  check(BoomboxService.accessible(player,box),"Selecting another held box does not invalidate playlist target");
  var secondMenu=BoomboxInventory.menu(2,player.getInventory(),box,valid::get,()->{});
  menu.quickMoveStack(player,0);secondMenu.broadcastChanges();
  check(secondMenu.slots.get(0).getItem().isEmpty(),"Other viewers observe extraction without duplicating the record");
  records=BoomboxItem.discs(box);records.set(0,new ItemStack(Items.MUSIC_DISC_13));BoomboxItem.discs(box,records);BoomboxItem.selected(box,0);
  menu.broadcastChanges();
  valid.set(false);check(!menu.clickMenuButton(player,2)&&BoomboxItem.selected(box)==0,"Unavailable box rejects playback buttons");
  check(!menu.stillValid(player),"Menu closes when physical box is unavailable");
  check(menu.quickMoveStack(player,0).isEmpty()&&BoomboxItem.disc(box).is(Items.MUSIC_DISC_13),"Invalid menu cannot extract records");
  ((BoomboxItem)box.getItem()).setStoredEnergy(box,BoomboxItem.CAPACITY);
  BoomboxItem.elapsed(box,BoomboxItem.disc(box).get(DataComponents.JUKEBOX_PLAYABLE).song().value().lengthInTicks());
  try{
   var advance=BoomboxService.class.getDeclaredMethod("advance",ItemStack.class,ServerLevel.class,net.minecraft.world.phys.Vec3.class,ServerPlayer.class);
   advance.setAccessible(true);advance.invoke(null,box,server.overworld(),player.position(),player);
  }catch(ReflectiveOperationException e){throw new AssertionError("Playback tick failed",e);}
  check(BoomboxItem.selected(box)==3&&BoomboxItem.elapsed(box)==0&&BoomboxItem.playing(box),"Finished record automatically advances to next nonempty slot");
  BoomboxService.detach(box);
  System.out.println("BOOMBOX_PLAYLIST_OK: "+checks+" checks passed");return checks;
 }
}
