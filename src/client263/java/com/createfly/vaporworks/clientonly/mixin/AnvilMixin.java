package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AnvilMenu;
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
public abstract class AnvilMixin extends AbstractContainerScreen<AnvilMenu> {
    // Editing must use the server codec, even though inventory names are translated.
    @Redirect(method="slotChanged",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component vaporworks$editableName(net.minecraft.world.item.ItemStack stack){
        var raw=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return raw==null?stack.getHoverName():raw;
    }
    @Shadow private EditBox name;
    @Unique private EditBox vaporworks$search;
    @Unique private StringWidget vaporworks$ingredient,vaporworks$ingredientStatus;
    @Unique private Button vaporworks$previous,vaporworks$next,vaporworks$toggle,vaporworks$flavor,vaporworks$power,vaporworks$apply,vaporworks$minus,vaporworks$plus;
    @Unique private final List<RenameModelButton> vaporworks$cells=new ArrayList<>();
    @Unique private final List<AbstractWidget> vaporworks$panelWidgets=new ArrayList<>();
    @Unique private StringWidget vaporworks$pageLabel;
    @Unique private boolean vaporworks$open=true;
    @Unique private int vaporworks$page;
    @Unique private List<Catalog.Model> vaporworks$models=List.of();
    @Unique private int vaporworks$index,vaporworks$flavorIndex,vaporworks$watts=20;
    @Unique private int vaporworks$anchorX,vaporworks$anchorY;
    protected AnvilMixin(){super(null,null,Component.empty());}
    @Inject(method="subInit",at=@At("RETURN"))
    private void vaporworks$panel(CallbackInfo ci){
        String previousQuery=vaporworks$search==null?"":vaporworks$search.getValue();
        var previousModel=vaporworks$selected();
        name.setCanLoseFocus(true);
        vaporworks$cells.clear();vaporworks$panelWidgets.clear();
        int x=leftPos+imageWidth+4,y=Math.max(4,topPos-29);
        int columns=Math.max(3,Math.min(6,(width-x-4)/24)),w=columns*24;
        vaporworks$anchorX=x;vaporworks$anchorY=y;
        int rows=height>=330?4:2,gridHeight=rows*24,controls=y+46+gridHeight;
        vaporworks$toggle=addRenderableWidget(Button.builder(Component.literal("VaperWorks >"),b->{vaporworks$open=!vaporworks$open;vaporworks$refresh();}).bounds(x,y,w,18).build());
        vaporworks$search=addRenderableWidget(new EditBox(font,x,y+22,w,18,Component.literal("Поиск предмета")));
        vaporworks$search.setHint(Component.literal("Предметы: поиск"));
        for(int i=0;i<columns*rows;i++){
            final int cell=i;
            var button=new RenameModelButton(x+(i%columns)*24,y+44+(i/columns)*24,b->{
                int index=vaporworks$page*vaporworks$cells.size()+cell;
                if(index<vaporworks$models.size()){
                    var previous=vaporworks$selected();vaporworks$index=index;if(!Objects.equals(previous,vaporworks$selected()))vaporworks$watts=vaporworks$selected().watts();vaporworks$refresh();
                    if(vaporworks$apply.active)vaporworks$apply.onPress(null);
                }
            });
            vaporworks$cells.add(addRenderableWidget(button));
        }
        vaporworks$previous=addRenderableWidget(Button.builder(Component.literal("<"),b->vaporworks$turnPage(-1)).bounds(x,controls,22,18).build());
        vaporworks$next=addRenderableWidget(Button.builder(Component.literal(">"),b->vaporworks$turnPage(1)).bounds(x+w-22,controls,22,18).build());
        vaporworks$pageLabel=addRenderableWidget(new StringWidget(x+24,controls+4,w-48,12,Component.empty(),font));
        vaporworks$flavor=addRenderableWidget(Button.builder(Component.empty(),b->{vaporworks$flavorIndex=(vaporworks$flavorIndex+1)%Catalog.FLAVORS.size();vaporworks$refresh();}).bounds(x,controls+22,w,18).build());
        vaporworks$power=addRenderableWidget(Button.builder(Component.empty(),b->{var m=vaporworks$selected();if(m!=null){vaporworks$watts=vaporworks$watts>=m.max()?m.min():Math.min(m.max(),vaporworks$watts+1);vaporworks$refresh();}}).bounds(x+26,controls+42,w-52,18).build());
        vaporworks$minus=addRenderableWidget(Button.builder(Component.literal("-"),b->{var m=vaporworks$selected();if(m!=null){vaporworks$watts=Math.max(m.min(),vaporworks$watts-5);vaporworks$refresh();}}).bounds(x,controls+42,24,18).build());
        vaporworks$plus=addRenderableWidget(Button.builder(Component.literal("+5"),b->{var m=vaporworks$selected();if(m!=null){vaporworks$watts=Math.min(m.max(),vaporworks$watts+5);vaporworks$refresh();}}).bounds(x+w-24,controls+42,24,18).build());
        vaporworks$apply=addRenderableWidget(Button.builder(Component.literal("Подставить имя"),b->{var m=vaporworks$selected();if(m!=null)name.setValue(Catalog.name(m,Catalog.FLAVORS.get(vaporworks$flavorIndex),vaporworks$watts));}).bounds(x,controls+64,w,18).build());
        vaporworks$ingredient=addRenderableWidget(new StringWidget(x,controls+86,w,12,Component.empty(),font));
        vaporworks$ingredientStatus=addRenderableWidget(new StringWidget(x,controls+100,w,12,Component.empty(),font));
        vaporworks$panelWidgets.addAll(vaporworks$cells);
        vaporworks$panelWidgets.addAll(List.of(vaporworks$search,vaporworks$previous,vaporworks$next,vaporworks$pageLabel,vaporworks$flavor,vaporworks$power,vaporworks$minus,vaporworks$plus,vaporworks$apply,vaporworks$ingredient,vaporworks$ingredientStatus));
        vaporworks$search.setResponder(query->{var previous=vaporworks$selected();vaporworks$models=Catalog.MODELS.stream().filter(m->(m.label()+" "+m.id()+" "+m.alias()).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))).toList();vaporworks$index=0;vaporworks$page=0;var selected=vaporworks$selected();if(selected!=null&&!Objects.equals(previous,selected))vaporworks$watts=selected.watts();vaporworks$refresh();});
        vaporworks$models=Catalog.MODELS;var d=Catalog.parse(name.getValue());
        if(d!=null){vaporworks$index=Catalog.MODELS.indexOf(d.model());vaporworks$flavorIndex=Catalog.FLAVORS.indexOf(d.flavor());vaporworks$watts=d.watts();}
        if(!previousQuery.isEmpty()){vaporworks$search.setValue(previousQuery);if(previousModel!=null)vaporworks$index=Math.max(0,vaporworks$models.indexOf(previousModel));}
        vaporworks$page=vaporworks$index/vaporworks$cells.size();
        vaporworks$refresh();
    }
    @Inject(method="keyPressed",at=@At("HEAD"),cancellable=true)
    private void vaporworks$searchKey(KeyEvent event,CallbackInfoReturnable<Boolean> ci){
        if(vaporworks$search!=null&&vaporworks$search.isFocused()&&!event.isEscape())
            ci.setReturnValue(vaporworks$search.keyPressed(event)||super.keyPressed(event));
    }
    @Unique private Catalog.Model vaporworks$selected(){return vaporworks$models.isEmpty()?null:vaporworks$models.get(Math.floorMod(vaporworks$index,vaporworks$models.size()));}
    @Unique private void vaporworks$turnPage(int step){
        int pages=Math.max(1,(vaporworks$models.size()+vaporworks$cells.size()-1)/vaporworks$cells.size());
        vaporworks$page=Math.clamp(vaporworks$page+step,0,pages-1);vaporworks$refresh();
    }
    @Unique private void vaporworks$refresh(){
        if(vaporworks$apply==null)return;var m=vaporworks$selected();
        vaporworks$toggle.setMessage(Component.literal(vaporworks$open?"VaperWorks <":"VaperWorks >"));
        for(var widget:vaporworks$panelWidgets)widget.visible=vaporworks$open;
        if(!vaporworks$open){vaporworks$search.setFocused(false);return;}
        int pages=Math.max(1,(vaporworks$models.size()+vaporworks$cells.size()-1)/vaporworks$cells.size());
        vaporworks$page=Math.clamp(vaporworks$page,0,pages-1);
        vaporworks$pageLabel.setMessage(Component.literal((vaporworks$page+1)+" / "+pages));
        vaporworks$previous.active=vaporworks$page>0;vaporworks$next.active=vaporworks$page+1<pages;
        for(int i=0;i<vaporworks$cells.size();i++){
            var cell=vaporworks$cells.get(i);int index=vaporworks$page*vaporworks$cells.size()+i;
            cell.visible=index<vaporworks$models.size();cell.active=cell.visible;
            if(!cell.visible)continue;
            var model=vaporworks$models.get(index);cell.selected=model.equals(m);
            var preview=new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(Catalog.baseItem(model))));
            preview.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(Catalog.name(model,Catalog.FLAVORS.get(vaporworks$flavorIndex),model.equals(m)?vaporworks$watts:model.watts())));
            cell.preview=preview;cell.setMessage(Component.literal(model.label()));
            String ingredient=model.kind().equals("food")?"любое мясо или рыба":new net.minecraft.world.item.ItemStack(preview.getItem()).getHoverName().getString();
            cell.setTooltip(Tooltip.create(Component.literal(model.label()+"\nНужно: "+ingredient+"\nИмя: "+Catalog.name(model,Catalog.FLAVORS.get(vaporworks$flavorIndex),model.equals(m)?vaporworks$watts:model.watts()))));
        }
        vaporworks$flavor.setMessage(Component.literal(font.plainSubstrByWidth(Catalog.FLAVORS.get(vaporworks$flavorIndex).label(),vaporworks$flavor.getWidth()-8)));
        vaporworks$flavor.active=m!=null&&(m.powered()||m.kind().equals("vessel"));
        if(m!=null)vaporworks$watts=Math.clamp(vaporworks$watts,m.min(),m.max());
        vaporworks$power.setMessage(Component.literal(m!=null&&m.powered()?vaporworks$watts+" W":"Без ватт"));vaporworks$power.active=m!=null&&m.powered()&&m.min()!=m.max();
        vaporworks$minus.visible=vaporworks$plus.visible=vaporworks$power.visible=m!=null&&m.powered();
        vaporworks$apply.active=m!=null&&Catalog.acceptsBase(m,BuiltInRegistries.ITEM.getKey(((AnvilScreen)(Object)this).getMenu().getSlot(0).getItem().getItem()).toString());
        var base=m==null?net.minecraft.world.item.ItemStack.EMPTY:new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(Catalog.baseItem(m))));
        Component needed=m==null?Component.literal("Выбери модель"):m.kind().equals("food")?Component.literal("Нужно: любое мясо или рыба"):Component.literal("Нужно: ").append(base.getHoverName());
        vaporworks$ingredient.setMessage(Component.literal(font.plainSubstrByWidth(needed.getString(),vaporworks$ingredient.getWidth())));vaporworks$ingredient.setTooltip(Tooltip.create(needed));
        vaporworks$ingredientStatus.setMessage(Component.literal(font.plainSubstrByWidth(m==null?"":vaporworks$apply.active?"Предмет подходит":"Положи в левый слот",vaporworks$ingredientStatus.getWidth())).withColor(vaporworks$apply.active?0x80ef90:0xffcc80));
        vaporworks$apply.setTooltip(Tooltip.create(Component.literal(m==null?"Выбери модель":"Слева: "+(m.kind().equals("food")?"сырое или готовое мясо / рыба":base.getHoverName().getString())+". Имя: "+Catalog.name(m,Catalog.FLAVORS.get(vaporworks$flavorIndex),vaporworks$watts))));
    }
    @Inject(method="containerTick",at=@At("RETURN"))
    private void vaporworks$update(CallbackInfo ci){vaporworks$position();vaporworks$refresh();}
    /** Follow the real container origin, including RP Renames toggles after init. */
    @Unique private void vaporworks$position(){
        if(vaporworks$toggle==null)return;
        int x=leftPos+imageWidth+4,y=Math.max(4,topPos-29);
        int dx=x-vaporworks$anchorX,dy=y-vaporworks$anchorY;
        if(dx==0&&dy==0)return;
        vaporworks$toggle.setPosition(vaporworks$toggle.getX()+dx,vaporworks$toggle.getY()+dy);
        for(var widget:vaporworks$panelWidgets)widget.setPosition(widget.getX()+dx,widget.getY()+dy);
        vaporworks$anchorX=x;vaporworks$anchorY=y;
    }
}
