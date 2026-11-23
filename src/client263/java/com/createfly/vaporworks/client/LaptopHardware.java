package com.createfly.vaporworks.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.*;
import java.util.*;

/** Laptop deck. It forwards input without stealing focus from the application. */
final class LaptopHardware {
    record Key(int code,String en,String ru,float width){}
    record Hit(Key key,int x,int y,int w,int h){}
    private final PhoneScreen screen;
    private final List<Hit> hits=new ArrayList<>();
    private final Map<Integer,Long> pressed=new HashMap<>();
    private boolean russian,shift,caps,control,alt,padDragging,padMoved;
    private double padX,padY,cursorX=380,cursorY=220;
    private Key repeat;private long repeatAt;
    // Foreshortened deck: retain full keyboard geometry and invert this for input.
    private float deckDepth(){return screen.laptopExpanded()?1f:.16f;}
    private int originX,originY;
    private double deckY(double y){return originY+(y-originY)/deckDepth();}
    LaptopHardware(PhoneScreen screen){this.screen=screen;}
    private static Key key(int code,String en,String ru,float width){return new Key(code,en,ru,width);}
    private List<List<Key>> rows(){
        var rows=new ArrayList<List<Key>>();
        var numbers=new ArrayList<Key>();String en="1234567890-=",ru="1234567890-=";
        for(int i=0;i<en.length();i++)numbers.add(key(i<9?49+i:i==9?48:i==10?45:61,""+en.charAt(i),""+ru.charAt(i),1));numbers.add(key(259,"Backspace","⌫",2));rows.add(numbers);
        rows.add(letterRow(key(258,"Tab","Tab",1.5f),"qwertyuiop[]","йцукенгшщзхъ",null));
        rows.add(letterRow(key(280,"Caps","Caps",1.75f),"asdfghjkl;'","фывапролджэ",key(257,"Enter","Enter",1.75f)));
        rows.add(letterRow(key(340,"Shift","Shift",2.1f),"zxcvbnm,./","ячсмитьбю.",key(344,"Shift","Shift",2.1f)));
        rows.add(List.of(key(341,"Ctrl","Ctrl",1.5f),key(342,"Alt","Alt",1.5f),key(-1,"EN / RU","EN / RU",2),key(32,"Space","Пробел",5),key(263,"←","←",1),key(265,"↑","↑",1),key(264,"↓","↓",1),key(262,"→","→",1)));
        return rows;
    }
    private static List<Key> letterRow(Key first,String en,String ru,Key last){var row=new ArrayList<Key>();row.add(first);for(int i=0;i<en.length();i++){char c=en.charAt(i);int code=c>='a'&&c<='z'?65+c-'a':switch(c){case '['->91;case ']'->93;case ';'->59;case '\''->39;case ','->44;case '.'->46;default->47;};row.add(key(code,""+c,""+ru.charAt(i),1));}if(last!=null)row.add(last);return row;}
    private void layout(int x,int y){originX=x;originY=y;hits.clear();int rowY=y+34;for(var row:rows()){float total=0;for(var k:row)total+=k.width;float unit=(712-(row.size()-1)*6)/total;float keyX=x+24;for(var k:row){int w=Math.round(k.width*unit);hits.add(new Hit(k,Math.round(keyX),rowY,w,36));keyX+=w+6;}rowY+=44;}}
    void draw(GuiGraphicsExtractor g,int x,int y,int casing){layout(x,y);g.pose().pushMatrix();g.pose().translate(0,y);g.pose().scale(1,deckDepth());g.pose().translate(0,-y);PhoneButton.rounded(g,x-7,y-4,774,482,5,casing);PhoneButton.rounded(g,x+18,y+25,724,226,5,screen.oldComputer()?0xff706b61:0xff292a2d);g.fill(x+8,y+3,x+752,y+4,screen.oldComputer()?0xffb7b2a7:0xff575a5b);
        long now=System.currentTimeMillis();for(var hit:hits){var k=hit.key;boolean down=pressed.getOrDefault(k.code,0L)>now||k.code==280&&caps||(k.code==340||k.code==344)&&shift||k.code==341&&control||k.code==342&&alt;int ky=hit.y+(down?2:0);PhoneButton.rounded(g,hit.x,hit.y+3,hit.w,hit.h,4,0xff11151b);PhoneButton.rounded(g,hit.x,ky,hit.w,hit.h-1,4,down?0xff52657d:screen.oldComputer()?0xffb7b2a7:0xff333538);String label=k.code==-1?(russian?"RU → EN":"EN → RU"):(russian?k.ru:k.en);if(label.length()==1)label=label.toUpperCase(Locale.ROOT);PhoneTypography.keyLabel(g,label,hit.x+hit.w/2,ky+10,hit.w-8,screen.oldComputer()?0xff292a2d:0xffe3e8ed);}
        PhoneButton.rounded(g,x+247,y+294,266,143,5,0xff171d26);PhoneButton.rounded(g,x+248,y+295,264,141,5,padDragging?0xff485465:screen.oldComputer()?0xff827c73:0xff333538);g.fill(x+248,y+407,x+512,y+408,0xff303846);g.fill(x+380,y+408,x+381,y+436,0xff303846);
        g.pose().popMatrix();

    }
    void cursor(GuiGraphicsExtractor g,int left,int top){if(!padMoved)return;var id=net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","textures/gui/desktop/pointer.png");g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,id,left+(int)cursorX,top+(int)cursorY,0,0,12,18,1,1,1,1);}
    void physical(int code,boolean down){code=PlatformKeys.legacy(code);if(down)pressed.put(code,Long.MAX_VALUE);else pressed.put(code,System.currentTimeMillis()+85);}
    void typed(int codepoint){String en="qwertyuiop[]asdfghjkl;'zxcvbnm,./",ru="йцукенгшщзхъфывапролджэячсмитьбю.";int c=Character.toLowerCase(codepoint);int i=ru.indexOf(c);if(i>=0)c=en.charAt(i);if(c>='a'&&c<='z')pressed.put(65+c-'a',System.currentTimeMillis()+130);}
    boolean click(double x,double y,int button){
        y=deckY(y);
        for(var hit:hits)if(x>=hit.x&&x<hit.x+hit.w&&y>=hit.y&&y<hit.y+hit.h){if(button!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return true;press(hit.key);repeat=hit.key;repeatAt=System.currentTimeMillis()+420;return true;}
        if(x>=originX+247&&x<originX+513&&y>=originY+294&&y<originY+437){padX=x;padY=y;padMoved=true;if(y>=originY+407){screen.hardwareClick(cursorX,cursorY,x<originX+380?0:1);return true;}padDragging=true;padTap=true;return true;}
        return y>=originY-4&&y<=originY+478;
    }
    private boolean padTap;
    boolean drag(double x,double y){if(!padDragging)return false;y=deckY(y);double dx=x-padX,dy=y-padY;if(Math.abs(dx)+Math.abs(dy)>1.5)padTap=false;cursorX=Math.clamp(cursorX+dx*2.4,0,759);cursorY=Math.clamp(cursorY+dy*2.4,0,467);padX=x;padY=y;screen.hardwareMove(cursorX,cursorY);return true;}
    boolean release(){boolean handled=repeat!=null||padDragging;if(repeat!=null){pressed.put(repeat.code,System.currentTimeMillis()+70);repeat=null;}if(padDragging){padDragging=false;if(padTap)screen.hardwareClick(cursorX,cursorY,0);}return handled;}
    boolean scroll(double x,double y,double horizontal,double vertical){y=deckY(y);if(x<originX+247||x>originX+513||y<originY+294||y>originY+437)return false;padMoved=true;screen.hardwareScroll(cursorX,cursorY,horizontal,vertical);return true;}
    void tick(){if(repeat!=null&&System.currentTimeMillis()>=repeatAt){if(repeat.code!=280&&repeat.code!=340&&repeat.code!=344&&repeat.code!=341&&repeat.code!=342&&repeat.code!=-1)press(repeat);repeatAt=System.currentTimeMillis()+65;}}
    private void press(Key key){pressed.put(key.code,System.currentTimeMillis()+140);if(key.code==-1){russian=!russian;return;}if(key.code==280){caps=!caps;return;}if(key.code==340||key.code==344){shift=!shift;return;}if(key.code==341){control=!control;return;}if(key.code==342){alt=!alt;return;}
        int mods=(shift?InputConstants.MOD_SHIFT:0)|(control?InputConstants.MOD_CONTROL:0)|(alt?InputConstants.MOD_ALT:0);var event=new KeyEvent(PlatformKeys.scan(key.code),org.lwjgl.sdl.SDLKeyboard.SDL_GetKeyFromScancode(PlatformKeys.scan(key.code),(short)mods,true),mods);screen.keyPressed(event);
        if(!control&&!alt&&(key.en.length()==1||key.code==32)){String value=key.code==32?" ":russian?key.ru:key.en;if(shift^caps)value=value.toUpperCase(Locale.ROOT);if(shift&&key.code>=48&&key.code<=57)value="!@#$%^&*()".substring(key.code==48?9:key.code-49,(key.code==48?9:key.code-49)+1);for(int cp:value.codePoints().toArray())screen.charTyped(new CharacterEvent(cp));}screen.keyReleased(event);
    }
}
