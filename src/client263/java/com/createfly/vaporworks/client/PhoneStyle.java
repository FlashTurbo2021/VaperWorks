package com.createfly.vaporworks.client;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Shared geometry and visual tokens; the launcher and its hit regions use the same coordinates. */
final class PhoneStyle {
 static boolean pixel(String device){return device.equals("handset_003");}
 static boolean ios(String device){return hasFaceId(device)||device.equals("handset_008");}
 static boolean hasFaceId(String device){return device.equals("handset_001")||device.equals("handset_004")||device.equals("handset_005")||device.equals("handset_013");}
 static boolean hasFingerprint(String device){return !hasFaceId(device);}
 static boolean shellCoversDisplay(String device){
  return ios(device)||switch(device){
   case "handset_009","handset_010","handset_011","handset_012" -> true;
   default -> false;
  };
 }
 static int screenRadius(String device){return pixel(device)?35:device.equals("handset_013")?28:ios(device)?33:(device.equals("handset_007")||device.equals("handset_011"))?27:device.equals("handset_012")?25:device.equals("handset_006")?24:16;}
 static int radius(String device){return pixel(device)?16:ios(device)?10:device.equals("handset_006")?12:14;}
 static int settingsY(String device){return pixel(device)?92:ios(device)?77:device.equals("handset_006")?107:125;}
 static int gridY(String device,int h){return h-(pixel(device)?204:ios(device)?214:246)-2*rowStep(device);}
 static int rowStep(String device){return pixel(device)?50:66;}
 static int dockY(String device,int h){return h-(pixel(device)?96:ios(device)?65:88);}
 static int dotsY(String device,int h){return dockY(device,h)-20;}
 static void text(GuiGraphicsExtractor g,Font f,String s,int x,int y,int color){PhoneTypography.draw(g,f,PhoneTheme.label(s),x,y,color);}
 static void scaled(GuiGraphicsExtractor g,Font f,String s,int x,int y,float size,int color){g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(size,size);text(g,f,s,0,0,color);g.pose().popMatrix();}
 static void clock(GuiGraphicsExtractor g,Font f,String device,String time,int x,int y,float scale,int color){
  if(!device.equals("handset_006")){scaled(g,f,time,x,y,scale,color);return;}
  g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(scale,scale);int advance=0;
  boolean hours=true;for(char c:time.toCharArray()){if(c==':')hours=false;String part=String.valueOf(c);text(g,f,part,advance,0,hours&&c=='1'?0xffed3348:color);advance+=f.width(PhoneTheme.label(part));}
  g.pose().popMatrix();
 }
 static void glass(GuiGraphicsExtractor g,int x,int y,int w,int h,int radius,int tint){
  PhoneButton.rounded(g,x,y,w,h,radius,0x35ffffff);
  PhoneButton.rounded(g,x+1,y+1,w-2,h-2,radius-1,tint);
 }
 static void homeWidgets(GuiGraphicsExtractor g,Font f,PhoneTheme t,int x,int y,int w,int h){
  String mode=t.widgets==null?"system":t.widgets;
  if(mode.equals("none"))return;
  if(!mode.equals("system")){
   int cy=y+63;PhoneButton.rounded(g,x+22,cy,w-44,112,24,t.iconContainer());
   if(mode.equals("clock")){String time=LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));float scale=2.8f;clock(g,f,t.device,time,x+(w-Math.round(f.width(PhoneTheme.label(time))*scale))/2,cy+27,scale,t.iconInk());}
   else if(mode.equals("weather")){var l=net.minecraft.client.Minecraft.getInstance().level;boolean rain=l!=null&&l.isRaining();PhoneIcons.draw(g,rain?"widget_cloud":"widget_sun",x+w/2,cy+36,40,t.iconInk());PhoneTypography.centered(g,f,rain?"Дождь":"Ясно",x+w/2,cy+76,13,w-66,t.iconInk());}
   else {PhoneTypography.centered(g,f,LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM",Locale.forLanguageTag("ru"))),x+w/2,cy+39,24,w-66,t.iconInk());}
   return;
  }
  String time=LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
  var today=LocalDate.now();String date=today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Locale.forLanguageTag("ru")));
  if(pixel(t.device)){
   int pale=t.iconInk(),container=t.iconContainer();
   text(g,f,today.format(DateTimeFormatter.ofPattern("EEE, d MMM",Locale.forLanguageTag("ru"))),x+19,y+39,PhoneWallpapers.foreground(t));
   PhoneButton.rounded(g,x+30,y+103,60,112,30,container);
   String hours=time.substring(0,2),minutes=time.substring(3);
   String clockDate=today.format(DateTimeFormatter.ofPattern("d MMM",Locale.forLanguageTag("ru")));
   PhoneTypography.centered(g,f,clockDate,x+60,y+118,9,46,pale);
   PhoneTypography.centered(g,f,hours,x+60,y+138,26,46,pale);
   PhoneTypography.centered(g,f,minutes,x+60,y+173,26,46,pale);
   var level=net.minecraft.client.Minecraft.getInstance().level;
   boolean rainy=level!=null&&level.isRaining();
   g.pose().pushMatrix();g.pose().translate(x+169,y+119);g.pose().rotate(-.32f);
   PhoneButton.rounded(g,-46,-47,92,94,38,container);g.pose().popMatrix();
   PhoneIcons.draw(g,rainy?"widget_cloud":"widget_sun",x+169,y+106,32,pale);
   String weather=rainy?"Дождь":"Ясно";
   text(g,f,weather,x+169-f.width(PhoneTheme.label(weather))/2,y+135,pale);
  }else if(ios(t.device)){
   glass(g,x+18,y+54,96,100,21,0x705b657c);
   glass(g,x+122,y+54,w-140,100,21,0xc5f4f3f5);
   text(g,f,"Часы",x+29,y+68,0xffe9eef8);
   scaled(g,f,time,x+28,y+91,1.65f,0xffffffff);
   text(g,f,"Местное время",x+29,y+126,0xffe9eef8);
   text(g,f,today.format(DateTimeFormatter.ofPattern("EEEE",Locale.forLanguageTag("ru"))),x+132,y+68,0xffb3434d);
   scaled(g,f,String.valueOf(today.getDayOfMonth()),x+132,y+86,3.3f,0xff23242a);
   text(g,f,today.format(DateTimeFormatter.ofPattern("MMMM",Locale.forLanguageTag("ru"))),x+132,y+132,0xff666671);
  }else if(t.device.equals("handset_006")){
   clock(g,f,t.device,time,x+20,y+62,3.8f,0xffffffff);
   text(g,f,date,x+22,y+114,0xffedf0f5);
  }else{
   float scale=3.3f;int width=Math.round(f.width(PhoneTheme.label(time))*scale);
   scaled(g,f,time,x+(w-width)/2,y+64,scale,0xffffffff);
   text(g,f,date,x+(w-f.width(PhoneTheme.label(date)))/2,y+112,0xffedf0f5);
  }
 }
 static void widget(GuiGraphicsExtractor g,Font f,PhoneTheme t,String kind,int x,int y,int w,int h){
  int ink=t.iconInk(),container=t.iconContainer();
  if(ios(t.device)){container=kind.equals("calendar")?0xd9f4f3f5:0x90616b80;ink=kind.equals("calendar")?0xff23242a:0xffffffff;}
  if(pixel(t.device)&&kind.equals("clock")){
   int cw=Math.min(w,60);PhoneButton.rounded(g,x+(w-cw)/2,y,cw,h,cw/2,container);
   String time=LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
   PhoneTypography.centered(g,f,LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM",Locale.forLanguageTag("ru"))),x+w/2,y+10,9,cw-8,ink);
   PhoneTypography.centered(g,f,time.substring(0,2),x+w/2,y+28,24,cw-8,ink);
   PhoneTypography.centered(g,f,time.substring(3),x+w/2,y+58,24,cw-8,ink);return;
  }
  PhoneButton.rounded(g,x,y,w,h,pixel(t.device)?Math.min(w,h)/3:ios(t.device)?18:22,container);
  if(kind.equals("clock")){
   String time=LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));float scale=Math.min(2.6f,(w-12f)/f.width(PhoneTheme.label(time)));
   clock(g,f,t.device,time,x+(w-Math.round(f.width(PhoneTheme.label(time))*scale))/2,y+28,scale,ink);
   PhoneTypography.centered(g,f,"Местное время",x+w/2,y+h-20,9,w-12,ink);
  }else if(kind.equals("weather")){
   var level=net.minecraft.client.Minecraft.getInstance().level;boolean rain=level!=null&&level.isRaining();
   PhoneIcons.draw(g,rain?"widget_cloud":"widget_sun",x+w/2,y+31,30,ink);
   PhoneTypography.centered(g,f,rain?"Дождь":"Ясно",x+w/2,y+h-25,11,w-12,ink);
  }else{
   var date=LocalDate.now();PhoneTypography.centered(g,f,date.format(DateTimeFormatter.ofPattern("EEE",Locale.forLanguageTag("ru"))),x+w/2,y+10,10,w-12,ios(t.device)?0xffd33b45:ink);
   PhoneTypography.centered(g,f,""+date.getDayOfMonth(),x+w/2,y+30,26,w-12,ink);
   PhoneTypography.centered(g,f,date.format(DateTimeFormatter.ofPattern("MMMM",Locale.forLanguageTag("ru"))),x+w/2,y+h-20,9,w-12,ink);
  }
 }
 static void homeChrome(GuiGraphicsExtractor g,Font f,PhoneTheme t,int x,int y,int w,int h){
  if(pixel(t.device)){int container=t.iconContainer(),pale=t.iconInk();
   PhoneButton.rounded(g,x+13,y+h-42,w-26,25,13,(container&0xffffff)|0xd0000000);
   PhoneTypography.centered(g,f,"G",x+25,y+h-34,9,14,pale);
   PhoneIcons.draw(g,"music",x+w-74,y+h-29,13,pale);
   PhoneIcons.draw(g,"mic",x+w-47,y+h-29,13,pale);
   PhoneIcons.draw(g,"search_lens",x+w-22,y+h-29,13,pale);
  }
  int dy=y+dockY(t.device,h);
  if(ios(t.device))glass(g,x+10,dy-7,w-20,54,20,0x60777b89);
  else if(t.device.equals("handset_006"))glass(g,x+12,dy-6,w-24,52,19,0x23353a45);
 }
 private PhoneStyle(){}
}
