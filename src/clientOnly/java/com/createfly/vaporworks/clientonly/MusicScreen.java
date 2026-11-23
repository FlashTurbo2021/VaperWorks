package com.createfly.vaporworks.clientonly;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.nio.file.*;
public final class MusicScreen extends UiScreen {
    private EditBox file;
    public MusicScreen(){super("Бумбокс · музыка");}
    @Override protected void init(){
        file=input("Полный путь к WAV / MP3",12,38,width-24);
        button("Открыть",12,66,90,()->{try{BoomboxAudio.load(Path.of(file.getValue()));}catch(RuntimeException e){BoomboxAudio.status=e.getMessage();}});
        button("Пуск / пауза",108,66,110,BoomboxAudio::toggle);
        button("Стоп",224,66,70,BoomboxAudio::stop);
        button("Тише",12,96,90,()->BoomboxAudio.volume(BoomboxAudio.volume-.1f));button("Громче",108,96,90,()->BoomboxAudio.volume(BoomboxAudio.volume+.1f));
        button("Макс",12,height-32,90,()->minecraft.gui.setScreen(new MaxScreen()));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float dt){super.extractRenderState(g,x,y,dt);
        g.text(font,font.plainSubstrByWidth(BoomboxAudio.title,width-24),12,132,0xffeef6ff);
        g.text(font,font.plainSubstrByWidth(BoomboxAudio.status,width-24),12,148,0xffa8d9ed);
        g.text(font,BoomboxAudio.time()+" · "+Math.round(BoomboxAudio.volume*100)+"%",12,164,0xffeef6ff);
        g.textWithWordWrap(font,net.minecraft.network.chat.Component.literal("Музыка передаётся через Simple Voice Chat от твоего игрока. Нужен работающий Voice Chat на сервере; в голосовой группе действуют её правила слышимости."),12,188,width-24,0xffb5c3cf);
    }
}
