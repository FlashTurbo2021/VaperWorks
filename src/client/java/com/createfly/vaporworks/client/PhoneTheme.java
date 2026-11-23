package com.createfly.vaporworks.client;

import com.createfly.vaporworks.PhoneData;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import java.nio.file.*;

final class PhoneTheme {
    transient String device="samsung";
    boolean dark=true,sound=true;
    static final class HomeWidget {
        String id=java.util.UUID.randomUUID().toString(),kind; int page; float x,y;
        HomeWidget(String kind,int page,float x,float y){this.kind=kind;this.page=page;this.x=x;this.y=y;}
    }
    java.util.List<HomeWidget> homeWidgets;
    void ensureWidgets(){if(homeWidgets!=null){homeWidgets.removeIf(v->v==null||v.id==null||v.kind==null||!java.util.Set.of("clock","weather","calendar").contains(v.kind)||!Float.isFinite(v.x)||!Float.isFinite(v.y));if(homeWidgets.size()>16)homeWidgets.subList(16,homeWidgets.size()).clear();for(var v:homeWidgets){v.page=Math.clamp(v.page,0,11);v.x=Math.clamp(v.x,0,1);v.y=Math.clamp(v.y,0,1);}return;}homeWidgets=new java.util.ArrayList<>();
        if(!"none".equals(widgets)){homeWidgets.add(new HomeWidget("system".equals(widgets)?"clock":widgets,0,0f,.06f));if("system".equals(widgets))homeWidgets.add(new HomeWidget(PhoneStyle.ios(device)?"calendar":"weather",0,1f,.06f));}}
    Boolean monochromeIcons; String widgets="system"; boolean bricked;
    boolean monochrome(){return monochromeIcons==null?PhoneStyle.pixel(device):monochromeIcons;}
    boolean wallpaperAccent=true; int accentColor=0x3172ed;
    int accent(){return wallpaperAccent?PhoneWallpapers.accent(this):0xff000000|(accentColor&0xffffff);}
    String pinHash="";boolean fingerprint=true,faceId=true;
    java.util.Map<String,Integer> appSlots=new java.util.LinkedHashMap<>();
    int doomSensitivity=100;
    int homePages=1;
    int layoutRevision,widgetGridRevision;
    java.util.Set<String> installed=new java.util.LinkedHashSet<>();
    java.util.Map<String,Integer> records=new java.util.HashMap<>();int wallpaper=0;String customWallpaper="";
    String ownerName="";
    private transient String lastSaved="";
    private static net.minecraft.world.item.ItemStack held(){var p=net.minecraft.client.Minecraft.getInstance().player;if(p==null)return net.minecraft.world.item.ItemStack.EMPTY;return p.getMainHandItem().getItem() instanceof com.createfly.vaporworks.PhoneItem?p.getMainHandItem():p.getOffhandItem();}
    static PhoneTheme load(){try{String json=held().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getStringOr("phone_preferences","");var t=PhoneData.JSON.fromJson(json,PhoneTheme.class);if(t!=null){if(t.appSlots==null)t.appSlots=new java.util.LinkedHashMap<>();if(t.installed==null)t.installed=new java.util.LinkedHashSet<>();if(t.records==null)t.records=new java.util.HashMap<>();if(t.pinHash==null)t.pinHash="";if(t.ownerName==null)t.ownerName="";t.wallpaper=Math.floorMod(t.wallpaper,PhoneWallpapers.COUNT);t.bricked=com.createfly.vaporworks.PhoneBoot.bricked(held());return t;}}catch(Exception ignored){}var t=new PhoneTheme();t.bricked=com.createfly.vaporworks.PhoneBoot.bricked(held());return t;}
    void bindOwner(){var p=net.minecraft.client.Minecraft.getInstance().player;if(p!=null&&ownerName.isEmpty())ownerName=p.getGameProfile().name();}
    boolean biometricOwner(){var p=net.minecraft.client.Minecraft.getInstance().player;return p!=null&&!ownerName.isEmpty()&&ownerName.equals(p.getGameProfile().name());}
    void save(){String json=PhoneData.JSON.toJson(this);if(json.equals(lastSaved)||json.length()>8192)return;lastSaved=json;var p=net.minecraft.client.Minecraft.getInstance().player;if(p==null)return;net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,held(),tag->tag.putString("phone_preferences",json));PhoneNetwork.send(new com.createfly.vaporworks.PhonePayload.Action("preferences",json,"",0));}
    static int blend(int a,int b,double amount){int r=(int)((a>>16&255)*(1-amount)+(b>>16&255)*amount),g=(int)((a>>8&255)*(1-amount)+(b>>8&255)*amount),bl=(int)((a&255)*(1-amount)+(b&255)*amount);return 0xff000000|r<<16|g<<8|bl;}
    int iconContainer(){return blend(accent(),dark?0xff13231e:0xfff4fff4,dark?.65:.72);}
    int iconInk(){return blend(accent(),dark?0xffeffff0:0xff10271b,dark?.78:.75);}
    int bg(){return blend(dark?0xff101114:0xfff6f7f9,accent(),PhoneStyle.ios(device)?0:PhoneStyle.pixel(device)?.055:.025);}
    int card(){return blend(dark?0xff202126:0xffffffff,accent(),PhoneStyle.ios(device)?0:PhoneStyle.pixel(device)?.16:.055);}
    int surface(){return blend(dark?0xff33353b:0xffe9ebef,accent(),PhoneStyle.ios(device)?0:PhoneStyle.pixel(device)?.20:.09);}
    int text(){return dark?0xfff7f7f7:0xff202020;}
    int muted(){return blend(dark?0xffb9b9bb:0xff626264,accent(),.12);}
    int accentText(){return blend(accent(),dark?0xffffffff:0xff000000,dark?.56:.22);}
    int selected(){return blend(card(),accent(),dark?.45:.20);}
    int onAccent(){int c=accent();return ((c>>16&255)*299+(c>>8&255)*587+(c&255)*114)>160000?0xff141414:0xffffffff;}
    static Component label(String s){return Component.literal(s).withStyle(style->style.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("vaporworks","phone"))));}
}
