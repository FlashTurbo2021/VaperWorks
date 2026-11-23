package com.createfly.vaporworks;
import java.util.*;
/** Native runner using Chromium's 60 Hz jump parameters and sprite geometry.
 * BSD attribution: assets/vaporworks/licenses/chromium-dino.txt. Custom score counts obstacles. */
public final class PhoneDino {
 public static final String[] SPRITE={"000000111111","000001111111","000001101111","000001111111","100001111000","110011111000","111111111110","011111111010","001111110000","000111100000","000110110000","000100010000"};
 public static final class Hazard {
  public double x,previousX;public final int type,size,width,height,top,gap;public boolean counted;
  public Hazard(double x,int type,int size,int top,int gap){this.x=this.previousX=x;this.type=type;this.size=size;this.width=(type==0?17:type==1?25:46)*size;this.height=type==0?35:type==1?50:40;this.top=top;this.gap=gap;}
 }
 public final List<Hazard> hazards=new ArrayList<>();
 public double y,previousY,velocity,speed=4.8,distance;
 public int frames,ticks,score;public boolean started,over,ducking,jumpHeld;public long updated;
 private final Random random;
 private static final int[][] RUN={{22,0,17,16},{1,18,30,9},{10,35,14,8},{1,24,29,5},{5,30,21,4},{9,34,15,4}};
 private static final int[][] SMALL={{0,7,5,27},{4,0,6,34},{10,4,7,14}},LARGE={{0,12,7,38},{8,0,7,49},{13,10,10,38}},BIRD={{15,15,16,5},{18,21,24,6},{2,14,4,3},{6,10,4,7},{10,8,6,9}};
 public PhoneDino(Random random){this.random=random;}
 public void jump(){if(over)return;started=true;jumpHeld=true;if(y==0&&!ducking)velocity=10+speed/10;}
 public void releaseJump(){jumpHeld=false;if(y>=30&&velocity>5)velocity=5;}
 public void duck(boolean value){ducking=value;}
 public boolean night(){return ((int)(distance*.025)/700)%2==1;}
 public double seconds(){return frames/60.0;}
 public void tick(){
  if(!started||over)return;ticks++;previousY=y;updated=System.nanoTime();for(var h:hazards)h.previousX=h.x;
  for(int step=0;step<3&&!over;step++){
   frames++;speed=Math.min(13,speed+.001);distance+=speed;
   if(y>0||velocity>0){if(ducking)velocity=Math.min(velocity,-3);y=Math.max(0,y+Math.round(velocity));velocity-=.6;if((y>63||!jumpHeld&&y>=30)&&velocity>5)velocity=5;if(y==0)velocity=0;}
   if(frames>180&&(hazards.isEmpty()||hazards.getLast().x+hazards.getLast().width+hazards.getLast().gap<400))spawn();
   for(var h:hazards){h.x-=speed+(h.type==2?.8:0);
    if(collides(h)){over=true;break;}
    if(!h.counted&&h.x+h.width<51){h.counted=true;score++;}
   }
   hazards.removeIf(h->h.x+h.width<0);
  }
 }
 private void spawn(){
  int type=speed>=8.5?random.nextInt(3):random.nextInt(2),size=type==2?1:1+random.nextInt(speed>7?3:2);
  int top=type==0?105:type==1?90:new int[]{100,75,50}[random.nextInt(3)];
  int width=(type==0?17:type==1?25:46)*size,min=(int)(width*speed+(type==2?150:120)*.6);
  hazards.add(new Hazard(400,type,size,top,min+random.nextInt(Math.max(1,min/2))));
 }
 private boolean collides(Hazard h){
  int[][] player=ducking&&y==0?new int[][]{{1,18,55,25}}:RUN;
  int[][] obstacle=h.type==0?SMALL:h.type==1?LARGE:BIRD;
  for(var a:player)for(var b:obstacle){int bx=b[0],bw=b[2];if(h.size>1){if(b==obstacle[1])bw=h.width-obstacle[0][2]-obstacle[2][2];else if(b==obstacle[2])bx=h.width-bw;}
   if(50+a[0]<h.x+bx+bw&&50+a[0]+a[2]>h.x+bx&&93-y+a[1]<h.top+b[1]+b[3]&&93-y+a[1]+a[3]>h.top+b[1])return true;
  }return false;
 }
}
