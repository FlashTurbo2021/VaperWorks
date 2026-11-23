package com.createfly.vaporworks.client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
/** HSV wheel, using the same RGB values as the editable numeric fields. */
final class PhoneColorWheel {
 static void draw(GuiGraphicsExtractor g,int cx,int cy,int radius,int selected){
  g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
   net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/color_wheel.png"),
   cx-radius,cy-radius,0,0,radius*2,radius*2,256,256,256,256);
  float[] hsv=java.awt.Color.RGBtoHSB(selected>>16&255,selected>>8&255,selected&255,null);double a=hsv[0]*Math.PI*2;int x=cx+(int)(Math.cos(a)*hsv[1]*radius),y=cy+(int)(Math.sin(a)*hsv[1]*radius);
  PhoneButton.rounded(g,x-4,y-4,9,9,5,0xff111111);PhoneButton.rounded(g,x-3,y-3,7,7,4,0xffffffff);PhoneButton.rounded(g,x-2,y-2,5,5,3,0xff000000|selected);
 }
}
