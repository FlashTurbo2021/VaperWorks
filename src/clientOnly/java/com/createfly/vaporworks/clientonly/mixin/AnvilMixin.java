package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.input.KeyEvent;
import java.util.*;

@Mixin(AnvilScreen.class)
public abstract class AnvilMixin extends Screen {
    @Shadow private EditBox name;
    @Unique private EditBox vaporworks$search;
    @Unique private Button vaporworks$model,vaporworks$flavor,vaporworks$power,vaporworks$apply;
    @Unique private List<Catalog.Model> vaporworks$models=List.of();
    @Unique private int vaporworks$index,vaporworks$flavorIndex,vaporworks$watts=20;
    protected AnvilMixin(){super(Component.empty());}
    @Inject(method="subInit",at=@At("RETURN"))
    private void vaporworks$panel(CallbackInfo ci){
        String previousQuery=vaporworks$search==null?"":vaporworks$search.getValue();
        var previousModel=vaporworks$selected();
        name.setCanLoseFocus(true);
        int x=Math.max(4,Math.min(width-152,width/2+96)),y=Math.max(4,height/2-83);
        vaporworks$search=addRenderableWidget(new EditBox(font,x,y,148,18,Component.literal("Поиск предмета")));
        vaporworks$search.setHint(Component.literal("Предметы: поиск"));
        vaporworks$model=addRenderableWidget(Button.builder(Component.empty(),b->vaporworks$cycle(1)).bounds(x,y+22,148,20).build());
        addRenderableWidget(Button.builder(Component.literal("←"),b->vaporworks$cycle(-1)).bounds(x,y+44,32,20).build());
        addRenderableWidget(Button.builder(Component.literal("→"),b->vaporworks$cycle(1)).bounds(x+116,y+44,32,20).build());
        vaporworks$flavor=addRenderableWidget(Button.builder(Component.empty(),b->{vaporworks$flavorIndex=(vaporworks$flavorIndex+1)%Catalog.FLAVORS.size();vaporworks$refresh();}).bounds(x,y+66,148,20).build());
        vaporworks$power=addRenderableWidget(Button.builder(Component.empty(),b->{var m=vaporworks$selected();if(m!=null){vaporworks$watts=vaporworks$watts>=m.max()?m.min():Math.min(m.max(),vaporworks$watts+1);vaporworks$refresh();}}).bounds(x+34,y+88,80,20).build());
        addRenderableWidget(Button.builder(Component.literal("−"),b->{var m=vaporworks$selected();if(m!=null){vaporworks$watts=Math.max(m.min(),vaporworks$watts-5);vaporworks$refresh();}}).bounds(x,y+88,32,20).build());
        addRenderableWidget(Button.builder(Component.literal("+5"),b->{var m=vaporworks$selected();if(m!=null){vaporworks$watts=Math.min(m.max(),vaporworks$watts+5);vaporworks$refresh();}}).bounds(x+116,y+88,32,20).build());
        vaporworks$apply=addRenderableWidget(Button.builder(Component.literal("Подставить имя"),b->{var m=vaporworks$selected();if(m!=null)name.setValue(Catalog.name(m,Catalog.FLAVORS.get(vaporworks$flavorIndex),vaporworks$watts));}).bounds(x,y+110,148,20).build());
        vaporworks$search.setResponder(query->{var previous=vaporworks$selected();vaporworks$models=Catalog.MODELS.stream().filter(m->(m.label()+" "+m.id()+" "+m.alias()).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))).toList();vaporworks$index=0;var selected=vaporworks$selected();if(selected!=null&&!Objects.equals(previous,selected))vaporworks$watts=selected.watts();vaporworks$refresh();});
        vaporworks$models=Catalog.MODELS;var d=Catalog.parse(name.getValue());
        if(d!=null){vaporworks$index=Catalog.MODELS.indexOf(d.model());vaporworks$flavorIndex=Catalog.FLAVORS.indexOf(d.flavor());vaporworks$watts=d.watts();}
        if(!previousQuery.isEmpty()){vaporworks$search.setValue(previousQuery);if(previousModel!=null)vaporworks$index=Math.max(0,vaporworks$models.indexOf(previousModel));}
        vaporworks$refresh();
    }
    @Inject(method="keyPressed",at=@At("HEAD"),cancellable=true)
    private void vaporworks$searchKey(KeyEvent event,CallbackInfoReturnable<Boolean> ci){
        if(vaporworks$search!=null&&vaporworks$search.isFocused()&&!event.isEscape())
            ci.setReturnValue(vaporworks$search.keyPressed(event)||super.keyPressed(event));
    }
    @Unique private Catalog.Model vaporworks$selected(){return vaporworks$models.isEmpty()?null:vaporworks$models.get(Math.floorMod(vaporworks$index,vaporworks$models.size()));}
    @Unique private void vaporworks$cycle(int step){vaporworks$index+=step;var m=vaporworks$selected();if(m!=null)vaporworks$watts=m.watts();vaporworks$refresh();}
    @Unique private void vaporworks$refresh(){
        if(vaporworks$model==null)return;var m=vaporworks$selected();
        vaporworks$model.setMessage(Component.literal(m==null?"Ничего не найдено":font.plainSubstrByWidth(m.label(),138)));
        if(m!=null)vaporworks$model.setTooltip(Tooltip.create(Component.literal(m.label()+" · "+m.alias())));
        vaporworks$flavor.setMessage(Component.literal(font.plainSubstrByWidth(Catalog.FLAVORS.get(vaporworks$flavorIndex).label(),136)));
        vaporworks$flavor.active=m!=null&&m.max()>0;
        if(m!=null)vaporworks$watts=Math.clamp(vaporworks$watts,m.min(),m.max());
        vaporworks$power.setMessage(Component.literal(vaporworks$watts+" W"));vaporworks$power.active=m!=null&&m.min()!=m.max();
        vaporworks$apply.active=m!=null&&((AnvilScreen)(Object)this).getMenu().getSlot(0).getItem().is(BuiltInRegistries.ITEM.getValue(Identifier.parse(Catalog.baseItem(m))));
        vaporworks$apply.setTooltip(Tooltip.create(Component.literal(m==null?"Выбери модель":"Слева: "+Component.translatable("item."+Catalog.baseItem(m).replace(':','.')).getString()+". Имя: "+Catalog.name(m,Catalog.FLAVORS.get(vaporworks$flavorIndex),vaporworks$watts))));
    }
    @Inject(method="containerTick",at=@At("RETURN"))
    private void vaporworks$update(CallbackInfo ci){vaporworks$refresh();}
}
