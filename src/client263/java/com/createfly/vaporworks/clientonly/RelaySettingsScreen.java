package com.createfly.vaporworks.clientonly;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
public final class RelaySettingsScreen extends UiScreen {
    private EditBox url, backup;
    private final net.minecraft.client.gui.screens.Screen parent;
    public RelaySettingsScreen(){this(null);}
    public RelaySettingsScreen(net.minecraft.client.gui.screens.Screen parent){super("Макс · подключение");this.parent=parent;}
    @Override protected void init(){
        if(Distribution.CURSEFORGE){
            button("Разрешить передачу данных MAX",12,145,Math.max(120,width-24),RelayClient::useDefault);
            button("Отключить MAX",12,173,140,()->RelayClient.configure(""));
            button("Назад",12,210,100,()->minecraft.gui.setScreen(parent==null?new MaxScreen():parent));
            return;
        }
        url=input("Сервис по умолчанию",12,40,Math.max(120,width-24));url.setValue(RelayClient.endpoint.equals(RelayClient.DEFAULT_ENDPOINT)?"":RelayClient.endpoint);
        backup=input("Резервный адрес MAX",12,67,Math.max(120,width-24));backup.setValue(RelayClient.backupAddress());
        button("Сохранить",12,95,110,()->{
            String primary=url.getValue().isBlank()?RelayClient.DEFAULT_ENDPOINT:url.getValue();
            RelayClient.configure(primary,backup.getValue());
        });
        button("Назад",128,95,80,()->minecraft.gui.setScreen(parent==null?new MaxScreen():parent));
        button("По умолчанию",12,242,140,()->{RelayClient.useDefault();url.setValue("");backup.setValue("");});
        button("Отключить",160,242,110,()->{RelayClient.configure("");url.setValue("");});
        button("Скопировать ID",12,173,140,()->minecraft.keyboardHandler.setClipboard(RelayClient.account));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float dt){super.extractRenderState(g,x,y,dt);
        if(Distribution.CURSEFORGE){
            g.textWithWordWrap(font,net.minecraft.network.chat.Component.literal(Distribution.RELAY_CONSENT),12,40,width-24,0xffd0d9e0);
            g.text(font,font.plainSubstrByWidth(RelayClient.displayStatus(),width-24),12,125,0xffa8d9ed);
            return;
        }
        g.text(font,font.plainSubstrByWidth(RelayClient.displayStatus(),width-24),12,125,0xffa8d9ed);
        g.textWithWordWrap(font,net.minecraft.network.chat.Component.literal("Оба адреса должны вести к одному MAX."),12,140,width-24,0xffd0d9e0);
        g.text(font,"Ключ: config/vaporworks-client/identity.properties",12,198,0xffb5c3cf);
        g.textWithWordWrap(font,net.minecraft.network.chat.Component.literal("Сохрани резервную копию ключа для переноса аккаунта. Не отправляй закрытый ключ другим."),12,214,width-24,0xffd0d9e0);
    }
}
