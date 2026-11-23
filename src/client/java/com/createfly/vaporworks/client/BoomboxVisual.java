package com.createfly.vaporworks.client;

import com.createfly.vaporworks.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import java.util.*;

/** Per-render-state snapshots; no shared atlas mutation between different speakers. */
public final class BoomboxVisual {
 private static final Map<ItemStackRenderState,ItemStack> snapshots=Collections.synchronizedMap(new WeakHashMap<>());
 private static final Identifier WHITE=Identifier.fromNamespaceAndPath(Vaporworks.ID,"textures/misc/boombox_white.png");
 public static void capture(ItemStackRenderState state,ItemStack stack){if(stack.is(Vaporworks.BOOMBOX))snapshots.put(state,stack.copy());else snapshots.remove(state);}
 public static int strapColor(ItemStackRenderState state){var stack=snapshots.get(state);return 0xff000000|(stack==null?0x30363b:BoomboxItem.strapColor(stack));}
 public static void clear(ItemStackRenderState state){snapshots.remove(state);}
 public static void submit(ItemStackRenderState state,ItemDisplayContext context,PoseStack pose,SubmitNodeCollector out,int light){
  ItemStack stack=snapshots.get(state);if(stack==null||context==ItemDisplayContext.GUI)return;
  var tag=BoomboxItem.data(stack);var v=BoomboxClient.view(tag.getStringOr("boombox_id",""));
  int battery=v==null?(int)(100*((BoomboxItem)stack.getItem()).getStoredEnergy(stack)/BoomboxItem.CAPACITY):v.battery();
  boolean on=v==null?BoomboxItem.playing(stack):v.on(),paused=v==null?BoomboxItem.paused(stack):v.paused();
  String title=v==null?BoomboxItem.title(stack):v.title();int seconds=v==null?BoomboxItem.elapsed(stack)/20:v.seconds();
  pose.pushPose();
  switch(context){
   case GROUND->{pose.translate(0,2/16f,0);pose.scale(.6f,.6f,.6f);}
   case THIRD_PERSON_LEFT_HAND,THIRD_PERSON_RIGHT_HAND->{pose.translate(0,-3/16f,1/16f);pose.scale(.75f,.75f,.75f);}
   case FIRST_PERSON_LEFT_HAND,FIRST_PERSON_RIGHT_HAND->{pose.translate(0,-1/16f,0);pose.rotateDegrees(com.mojang.math.Axis.YP,context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND?185:175);pose.scale(.8f,.8f,.8f);}
   default->{}
  }
  // Item quads are centred on the half-block; local coordinates below are model units.
  pose.translate(-.5,-.5,-.5);
  quad(pose,out,6.75f,7.2f,9.25f,8.25f,3.98f,battery==0||!on?0xff090e12:0xff173c43,light);
  if(battery>0&&on){
   String clipped=Minecraft.getInstance().font.plainSubstrByWidth(title,96);
   label(pose,out,clipped,9.12f,8.12f,.00145f,0xff9bddbd);
   label(pose,out,(paused?"II ":"> ")+String.format(java.util.Locale.ROOT,"%d:%02d  %d%%",seconds/60,seconds%60,battery),9.12f,7.60f,.00145f,0xff9bddbd);
   if(!paused){
    float pulse=BoomboxClient.amplitude(tag.getStringOr("boombox_id",""));
    // Animate the whole stepped cone, in front of the static grille.
    // Depth alone is nearly invisible head-on; radial travel makes the audio
    // response readable from the front as well as from the shoulder.
    float response=(float)Math.sqrt(pulse),radius=1.65f+response*.35f,z=5.35f-response*.7f;
    int shade=35+(int)(response*24),color=0xff000000|(shade<<16)|((shade+7)<<8)|(shade+14);
    for(float x:new float[]{4,12}){
     for(int row=-3;row<=3;row++){
      float half=radius*(Math.abs(row)==3?.55f:Math.abs(row)==2?.85f:1f);
      quad(pose,out,x-half,5.5f+(row-.5f)*radius/3.5f,x+half,5.5f+(row+.5f)*radius/3.5f,z,color,light);
     }
     float cap=.6f+response*.18f;
     quad(pose,out,x-cap,5.5f-cap,x+cap,5.5f+cap,z-.02f,0xff13191f,light);
    }
   }
  }
  pose.popPose();
 }
 private static void label(PoseStack pose,SubmitNodeCollector out,String text,float x,float y,float scale,int color){
  pose.pushPose();pose.translate(x/16f,y/16f,3.96f/16);pose.rotateDegrees(com.mojang.math.Axis.YP,180);pose.scale(scale,-scale,scale);
  out.submitText(pose,0,0,net.minecraft.network.chat.Component.literal(text).getVisualOrderText(),false,Font.DisplayMode.NORMAL,0xf000f0,color,0,0);pose.popPose();
 }
 public static void quad(PoseStack pose,SubmitNodeCollector out,float x1,float y1,float x2,float y2,float z,int color,int light){
  out.submitCustomGeometry(pose,RenderTypes.entityCutout(WHITE),(p,c)->{
   vertex(c,p,x1,y1,z,color,light,0,1);vertex(c,p,x1,y2,z,color,light,0,0);vertex(c,p,x2,y2,z,color,light,1,0);vertex(c,p,x2,y1,z,color,light,1,1);
  });
 }
 private static void vertex(VertexConsumer c,PoseStack.Pose p,float x,float y,float z,int color,int light,float u,float v){c.addVertex(p,x/16,y/16,z/16).setColor(color).setUv(u,v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p,0,0,-1);}
 private BoomboxVisual(){}
}
