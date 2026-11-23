package com.createfly.vaporworks.client;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
/** Device-specific failure screens for the fictional VPN event. */
final class PhoneBootScreen {
 static void draw(GuiGraphicsExtractor g,Font f,PhoneTheme t,int x,int y,int w,int h,long at){
  boolean samsung=PhoneAppIcons.pack(t.device).equals("oneui"),ios=PhoneStyle.ios(t.device);
  PhoneButton.rounded(g,x,y,w,h,PhoneStyle.screenRadius(t.device),samsung?0xff087c9f:0xff050505);
  long elapsed=at==0?10000:System.currentTimeMillis()-at;
  if(elapsed<1800){PhoneTypography.centered(g,f,elapsed<650?"VPN connected":"Restarting…",x+w/2,y+h/2-8,18,w-32,0xffffffff);return;}
  if(ios){
   PhoneTypography.centered(g,f,"support.apple.com/iphone/restore",x+w/2,y+85,9,w-30,0xffdedede);
   PhoneButton.rounded(g,x+w/2-39,y+148,78,49,4,0xffb5bac0);PhoneButton.rounded(g,x+w/2-34,y+153,68,39,2,0xff111419);
   PhoneButton.rounded(g,x+w/2-46,y+201,92,4,1,0xffb5bac0);
   PhoneTypography.centered(g,f,"↑",x+w/2,y+228,25,50,0xffd7dce2);
   PhoneButton.rounded(g,x+w/2-2,y+272,4,63,1,0xffdedede);PhoneButton.rounded(g,x+w/2-8,y+264,16,23,2,0xffdedede);
  }else{
   String title=samsung?"Warning":t.device.equals("xiaomi_17_ultra")?"The system has been destroyed":"Your device is corrupt";
   PhoneTypography.centered(g,f,"!",x+w/2,y+107,42,60,samsung?0xffffffff:0xffffa438);
   PhoneTypography.centered(g,f,title,x+w/2,y+176,13,w-26,0xffffffff);
   String[] lines=samsung?new String[]{"Custom binary blocked","by secure boot","System software is modified","Unable to boot"}:t.device.equals("xiaomi_17_ultra")?new String[]{"Press power button to shutdown"}:new String[]{"It cannot be trusted","No valid operating system","Device will not boot"};
   for(int i=0;i<lines.length;i++)PhoneTypography.centered(g,f,lines[i],x+w/2,y+211+i*21,10,w-30,0xffdedede);
  }
 }
 private PhoneBootScreen(){}
}
