package com.createfly.vaporworks.clientonly;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
public final class RelaySettingsScreen extends UiScreen {
    private EditBox url;
    public RelaySettingsScreen(){super("Макс · подключение");}
    @Override protected void init(){
        url=input("https://relay.example.org/api",12,40,Math.max(120,width-24));url.setValue(RelayClient.endpoint);
        button("Сохранить",12,68,110,()->{RelayClient.configure(url.getValue());});
        button("Назад",128,68,80,()->minecraft.gui.setScreen(new MaxScreen()));
        button("Скопировать ID",12,160,140,()->minecraft.keyboardHandler.setClipboard(RelayClient.account));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float dt){super.extractRenderState(g,x,y,dt);
        g.text(font,font.plainSubstrByWidth(RelayClient.status,width-24),12,100,0xffa8d9ed);
        g.textWithWordWrap(font,net.minecraft.network.chat.Component.literal("Один и тот же адрес сервиса нужен всем участникам. Переписка разделена по адресу игрового сервера. Ник не подтверждён Minecraft-сервером."),12,118,width-24,0xffd0d9e0);
        g.text(font,"Ключ: config/vaporworks-client/identity.properties",12,192,0xffb5c3cf);
        g.textWithWordWrap(font,net.minecraft.network.chat.Component.literal("Сохрани резервную копию ключа для переноса аккаунта. Не отправляй закрытый ключ другим."),12,208,width-24,0xffd0d9e0);
    }
}
