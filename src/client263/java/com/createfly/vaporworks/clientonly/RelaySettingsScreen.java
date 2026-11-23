package com.createfly.vaporworks.clientonly;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
public final class RelaySettingsScreen extends UiScreen {
    private EditBox url;
    private final net.minecraft.client.gui.screens.Screen parent;
    public RelaySettingsScreen(){this(null);}
    public RelaySettingsScreen(net.minecraft.client.gui.screens.Screen parent){super("Макс · подключение");this.parent=parent;}
    @Override protected void init(){
        url=input("Сервис по умолчанию",12,40,Math.max(120,width-24));url.setValue(RelayClient.endpoint.equals(RelayClient.DEFAULT_ENDPOINT)?"":RelayClient.endpoint);
        button("Сохранить",12,68,110,()->{if(url.getValue().isBlank())RelayClient.useDefault();else RelayClient.configure(url.getValue());});
        button("Назад",128,68,80,()->minecraft.gui.setScreen(parent==null?new MaxScreen():parent));
        button("По умолчанию",12,242,140,()->{RelayClient.useDefault();url.setValue("");});
        button("Отключить",160,242,110,()->{RelayClient.configure("");url.setValue("");});
        button("Скопировать ID",12,160,140,()->minecraft.keyboardHandler.setClipboard(RelayClient.account));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float dt){super.extractRenderState(g,x,y,dt);
        g.text(font,font.plainSubstrByWidth(RelayClient.displayStatus(),width-24),12,100,0xffa8d9ed);
        g.textWithWordWrap(font,net.minecraft.network.chat.Component.literal("Один и тот же адрес сервиса нужен всем участникам. Переписка разделена по адресу игрового сервера. Ник не подтверждён Minecraft-сервером."),12,118,width-24,0xffd0d9e0);
        g.text(font,"Ключ: config/vaporworks-client/identity.properties",12,192,0xffb5c3cf);
        g.textWithWordWrap(font,net.minecraft.network.chat.Component.literal("Сохрани резервную копию ключа для переноса аккаунта. Не отправляй закрытый ключ другим."),12,208,width-24,0xffd0d9e0);
    }
}
