package com.createfly.vaporworks.clientonly;
import com.google.gson.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import java.util.*;
public final class GroupScreen extends UiScreen {
    private final Set<String> members=new LinkedHashSet<>();private EditBox name;private int page;
    public GroupScreen(){super("Макс · новая группа");}
    @Override protected void init(){
        name=input("Название группы",12,34,Math.max(100,width-24));name.setMaxLength(60);
        int count=Math.max(1,(height-125)/24);var users=RelayClient.list("users");page=Math.min(page,Math.max(0,(users.size()-1)/count));
        for(int i=0;i<count&&page*count+i<users.size();i++){
            var u=users.get(page*count+i).getAsJsonObject();String id=u.get("account").getAsString(),label=u.get("nick").getAsString();
            var b=button((members.contains(id)?"✓ ":"+ ")+label,12,62+i*24,width-24,()->{});
            // Toggle membership without replacing the screen or losing entered text.
            removeWidget(b);final Button[] ref=new Button[1];ref[0]=button((members.contains(id)?"✓ ":"+ ")+label,12,62+i*24,width-24,()->{if(!members.remove(id))members.add(id);ref[0].setMessage(Component.literal((members.contains(id)?"✓ ":"+ ")+label));});
            ref[0].setTooltip(Tooltip.create(Component.literal(id)));
        }
        button("Создать",12,height-32,90,()->{if(!name.getValue().isBlank()){RelayClient.group(name.getValue(),List.copyOf(members));minecraft.gui.setScreen(new MaxScreen());}});
        button("Отмена",108,height-32,80,()->minecraft.gui.setScreen(new MaxScreen()));
        button("←",width-76,height-32,28,()->{page=Math.max(0,page-1);String text=name.getValue();rebuildWidgets();name.setValue(text);});
        button("→",width-44,height-32,28,()->{page++;String text=name.getValue();rebuildWidgets();name.setValue(text);});
    }
}
