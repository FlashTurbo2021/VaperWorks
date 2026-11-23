package com.createfly.vaporworks.client;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
/** The optional addon stays isolated from ordinary phone clients. */
interface PhoneNavigationApp {
 record Layout(Font font,PhoneTheme theme,int x,int y,int w,int h){}
 static PhoneNavigationApp create(PhoneScreen host){
  return null;
 }
 void open();void widgets();void render(GuiGraphics g);void tick();boolean back();String title();void board(Object payload);void close();
}
