package com.createfly.vaporworks.client;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
/** The optional addon stays isolated from ordinary phone clients. */
interface PhoneNavigationApp {
 record Layout(Font font,PhoneTheme theme,int x,int y,int w,int h){}
 static PhoneNavigationApp create(PhoneScreen host){
  if(!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("createrailwaysnavigator"))return null;
  return new PhoneRailwayApp(host);
 }
 void open();void widgets();void render(GuiGraphicsExtractor g);void tick();boolean back();String title();void board(Object payload);void close();
}
