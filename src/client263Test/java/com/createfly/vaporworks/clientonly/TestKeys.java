package com.createfly.vaporworks.clientonly;
final class TestKeys {
 static net.minecraft.client.input.KeyEvent event(int scan){return new net.minecraft.client.input.KeyEvent(scan,org.lwjgl.sdl.SDLKeyboard.SDL_GetKeyFromScancode(scan,(short)0,true),0);}
}
