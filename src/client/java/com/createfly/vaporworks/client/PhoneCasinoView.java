package com.createfly.vaporworks.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
/** Staggered reels and a result celebration; economics remain server authoritative. */
final class PhoneCasinoView {
 private static void text(GuiGraphicsExtractor g,String value,int x,int y,int color){PhoneTypography.draw(g,Minecraft.getInstance().font,PhoneTheme.label(value),x,y,color);}
 static void draw(GuiGraphicsExtractor g,int x,int y,int w,long start,int[] reels,String[] symbols,int balance,int settled,boolean won){
  long elapsed=start==0?10000:System.currentTimeMillis()-start;boolean spinning=elapsed<2400;boolean win=!spinning&&won&&elapsed<4300;
  text(g,"ДОЛБЕРИС · JACKPOT",x+8,y,0xffffd77a);text(g,(spinning?balance:settled)+" монет",x+8,y+22,0xffefeff5);
  PhoneButton.rounded(g,x,y+48,w,112,16,0xff292239);PhoneButton.rounded(g,x+4,y+52,w-8,104,13,0xff100e1b);
  int rw=(w-24)/3;
  for(int i=0;i<3;i++){
   int rx=x+8+i*(rw+4),duration=1600+i*400;boolean moving=elapsed<duration;
   PhoneButton.rounded(g,rx,y+60,rw,88,9,win?0xff6d4b20:0xff28243c);
   g.enableScissor(rx,y+62,rx+rw,y+146);
   double progress=Math.clamp(elapsed/(double)duration,0,1),travel=(1-Math.pow(1-progress,3))*(18+Math.floorMod(reels[i]-i*2,6));
   double offset=moving?(travel-Math.floor(travel))*58:0;
   for(int row=-1;row<=1;row++){
    int index=moving?Math.floorMod((int)Math.floor(travel)+row+i*2,6):Math.floorMod(reels[i]+row,6);
    var label=PhoneTheme.label(start==0?"—":symbols[index]);var font=Minecraft.getInstance().font;
    g.pose().pushMatrix();g.pose().translate(rx+rw/2f,(float)(y+99+row*58-offset));g.pose().scale(2.3f,2.3f);PhoneTypography.draw(g,font,label,-font.width(label)/2,-5,0xffffd36a);g.pose().popMatrix();
   }g.disableScissor();
  }
  text(g,spinning?"Барабаны вращаются…":win?"ВЫИГРЫШ!":"Выберите ставку",x+10,y+175,win?0xffffd36a:0xffd4c9e5);
  text(g,"Три одинаковых ×8 · $$$ ×20",x+4,y+199,0xffb4a9c9);text(g,"Два одинаковых: возврат ставки",x+4,y+216,0xffb4a9c9);
  if(win)for(int i=0;i<26;i++){double t=(elapsed-2400)/1000.0;int px=x+Math.floorMod(i*47,w),py=y+48+(int)((i*19+t*75)%180);PhoneButton.rounded(g,px,py,3,5,1,i%2==0?0xffffd36a:0xffef89c7);}
 }
}
