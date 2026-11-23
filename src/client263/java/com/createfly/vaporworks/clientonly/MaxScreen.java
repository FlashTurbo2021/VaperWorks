package com.createfly.vaporworks.clientonly;
import com.google.gson.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import java.util.*;

public final class MaxScreen extends UiScreen {
    private String target="",targetName="";private EditBox composer;
    private int page,ticks,historyPage;private String lastContacts="";private final List<Button> contacts=new ArrayList<>();
    public MaxScreen(){super("Макс");}
    @Override protected void init(){
        int listWidth=Math.min(180,width/3);
        button("Сервис",width-92,6,80,()->minecraft.gui.setScreen(new RelaySettingsScreen()));
        button("Группа +",12,32,80,()->minecraft.gui.setScreen(new GroupScreen()));
        button("←",96,32,28,()->{page=Math.max(0,page-1);updateContacts();});button("→",128,32,28,()->{page++;updateContacts();});
        composer=input("Сообщение",listWidth+20,height-32,Math.max(40,width-listWidth-116));
        button("Отправить",width-90,height-32,78,()->{if(!target.isEmpty()&&!composer.getValue().isBlank()){RelayClient.message(target,composer.getValue());composer.setValue("");}});
        button("Звонок SVC",listWidth+20,32,100,()->{if(!target.isEmpty())VoiceBridgeCalls.call(target);});
        button("↑",width-76,32,28,()->historyPage++);button("↓",width-44,32,28,()->historyPage=Math.max(0,historyPage-1));
        updateContacts();
    }
    private void updateContacts(){
        for(var b:contacts)removeWidget(b);contacts.clear();
        List<JsonObject> all=new ArrayList<>();for(var e:RelayClient.list("users")){var u=e.getAsJsonObject();if(!u.get("account").getAsString().equals(RelayClient.account))all.add(u);}
        for(var e:RelayClient.list("groups"))all.add(e.getAsJsonObject());
        int count=Math.max(1,(height-115)/24),maxPage=Math.max(0,(all.size()-1)/count);page=Math.min(page,maxPage);
        for(int i=0;i<count&&page*count+i<all.size();i++){
            var u=all.get(page*count+i);boolean group=u.has("members");String id=u.get(group?"id":"account").getAsString(),name=u.get(group?"name":"nick").getAsString();
            Button b=button((group?"# ":"")+font.plainSubstrByWidth(name,Math.min(180,width/3)-25),12,60+i*24,Math.min(180,width/3)-4,()->{target=id;targetName=name;historyPage=0;});
            b.setTooltip(Tooltip.create(Component.literal(name+"\nID: "+id+"\nНик не подтверждён игровым сервером")));contacts.add(b);
        }
    }
    @Override public void tick(){if(++ticks%20==0){String current=RelayClient.list("users").toString()+RelayClient.list("groups");if(!current.equals(lastContacts)){lastContacts=current;updateContacts();}}}
    private String nick(String account){if(account.equals(RelayClient.account))return "Ты";for(var e:RelayClient.list("users")){var u=e.getAsJsonObject();if(u.get("account").getAsString().equals(account))return u.get("nick").getAsString();}return account.substring(0,Math.min(8,account.length()));}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float dt){super.extractRenderState(g,x,y,dt);
        int start=Math.min(180,width/3)+20,w=width-start-12;g.text(font,font.plainSubstrByWidth(targetName,w),start,60,0xff9ddcff);
        // Keep wrapped visual lines as formatted sequences, preserving Cyrillic and long messages.
        List<net.minecraft.util.FormattedCharSequence> wrapped=new ArrayList<>();
        for(var e:RelayClient.messages()){
            var m=e.getAsJsonObject();String from=m.get("sender").getAsString(),to=m.get("target").getAsString();
            boolean match=target.startsWith("g:")?to.equals(target):(from.equals(target)&&to.equals(RelayClient.account))||(from.equals(RelayClient.account)&&to.equals(target));
            if(match)wrapped.addAll(font.split(Component.literal(nick(from)+": "+m.get("body").getAsString()),Math.max(30,w)));
        }
        int visible=Math.max(1,(height-128)/11),end=Math.max(0,wrapped.size()-historyPage*visible),begin=Math.max(0,end-visible);
        for(int i=begin;i<end;i++)g.text(font,wrapped.get(i),start,78+(i-begin)*11,0xffe2e9ef);
        String status=RelayClient.room.isEmpty()?"Подключись к игровому серверу":RelayClient.status;
        g.text(font,font.plainSubstrByWidth(status,width-24),12,height-48,0xff8eb6ca);
        if(RelayClient.endpoint.isEmpty())g.text(font,"Укажи адрес сервиса в настройках",start,92,0xffffd79b);
    }
}
