package com.createfly.vaporworks.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** No executable Doom runtime is included in the CurseForge distribution. */
final class PhoneDoom implements AutoCloseable {
    void volume(int percent){}
    void sensitivity(int percent){}
    void key(int scan,boolean down){}
    void mouse(double dx){}
    void tap(int scan){}
    void releaseKeys(){}
    static int scan(int key){return -1;}
    void draw(GuiGraphicsExtractor g,int x,int y,int width){}
    String status(){return "DOOM недоступен в сборке CurseForge";}
    long frames(){return 0;}
    public void close(){}
}
