package com.createfly.vaporworks.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** No browser engine is bundled, downloaded or launched in the CurseForge build. */
final class PhoneBrowser implements AutoCloseable {
    static final int WIDTH=612, HEIGHT=900;
    static String startUrl(String app){return "";}
    static PhoneBrowser acquire(String app){return new PhoneBrowser();}
    static void prewarm(){}
    static void shutdown(){}
    boolean homePage(){return true;}
    boolean takeHomeChanged(){return false;}
    void home(){}
    void resize(int w,int h,int scale){}
    void detach(){}
    void navigate(String address){}
    void back(){}
    void forward(){}
    void reload(){}
    void mouse(int type,int x,int y,int button){}
    void scroll(int x,int y,int amount){}
    void key(int key,int modifiers,boolean down){}
    void text(String text){}
    String url(){return "";}
    String status(){return "Браузер недоступен в сборке CurseForge";}
    long frames(){return 0;}
    void draw(GuiGraphicsExtractor g,int x,int y,int w,int h){}
    public void close(){}
}
