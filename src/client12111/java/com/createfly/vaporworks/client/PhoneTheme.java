package com.createfly.vaporworks.client;

import com.createfly.vaporworks.PhoneData;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import java.nio.file.*;

final class PhoneTheme {
    transient String device="samsung";
    boolean dark=true,sound=true;
    boolean laptopExpanded;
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
    String pinHash="";Boolean fingerprintEnabled;
    boolean facePreviewRegistered;
    boolean fingerprint(){return PhoneStyle.hasFingerprint(device)&&Boolean.TRUE.equals(fingerprintEnabled);}
    java.util.Map<String,Integer> appSlots=new java.util.LinkedHashMap<>();
    java.util.Map<String,Integer> desktopSlots;
    int doomSensitivity=100,doomVolume=70;
    int homePages=1;
    int layoutRevision,widgetGridRevision;
    java.util.Set<String> installed=new java.util.LinkedHashSet<>();
    java.util.Map<String,Integer> records=new java.util.HashMap<>();int wallpaper=0;String customWallpaper="";
    String ownerName="";
    private transient String lastSaved="";
    private transient java.nio.file.Path storage;
    static PhoneTheme load(){
        Path path=PhoneClient.themePath();PhoneTheme t=null;
        try{if(Files.exists(path))t=PhoneData.JSON.fromJson(Files.readString(path),PhoneTheme.class);}catch(Exception e){com.createfly.vaporworks.clientonly.ClientMod.LOG.warn("Cannot load phone preferences",e);}
        if(t==null)t=new PhoneTheme();t.storage=path;t.device=PhoneClient.device();t.bricked=false;
        if(t.appSlots==null)t.appSlots=new java.util.LinkedHashMap<>();if(t.installed==null)t.installed=new java.util.LinkedHashSet<>();
        if(t.records==null)t.records=new java.util.HashMap<>();if(t.pinHash==null)t.pinHash="";if(t.ownerName==null)t.ownerName="";if(t.customWallpaper==null)t.customWallpaper="";
        t.wallpaper=Math.floorMod(t.wallpaper,PhoneWallpapers.COUNT);t.doomSensitivity=Math.clamp(t.doomSensitivity,25,400);t.doomVolume=Math.clamp(t.doomVolume,0,100);return t;
    }
    static PhoneTheme loadLaptop(){
        var path=PhoneClient.themePath().resolveSibling("laptop.json");PhoneTheme t=null;
        try{if(Files.exists(path))t=PhoneData.JSON.fromJson(Files.readString(path),PhoneTheme.class);}catch(Exception ignored){}
        if(t==null){t=load();t.dark=false;t.wallpaperAccent=false;t.accentColor=0x0067c0;}
        t.storage=path;t.bricked=false;return t;
    }
    static PhoneTheme loadComputer(com.createfly.vaporworks.clientonly.LaptopDevices.Profile profile){
        if(profile==com.createfly.vaporworks.clientonly.LaptopDevices.LAPTOP||profile==com.createfly.vaporworks.clientonly.LaptopDevices.OLD)return loadLaptop();
        var path=PhoneClient.themePath().resolveSibling(profile.id()+".json");PhoneTheme t=null;
        try{if(Files.exists(path))t=PhoneData.JSON.fromJson(Files.readString(path),PhoneTheme.class);}catch(Exception ignored){}
        if(t==null){t=load();t.dark=profile.android();t.wallpaperAccent=true;t.accentColor=profile.color();}
        t.storage=path;t.device=profile.skin();t.bricked=false;return t;
    }
    void bindOwner(){var p=net.minecraft.client.Minecraft.getInstance().player;if(p!=null&&ownerName.isEmpty())ownerName=p.getUUID().toString();}
    boolean biometricOwner(){var p=net.minecraft.client.Minecraft.getInstance().player;return p!=null&&ownerName.equals(p.getUUID().toString());}
    void save(){String json=PhoneData.JSON.toJson(this);if(json.equals(lastSaved))return;try{PhoneClient.write(storage==null?PhoneClient.themePath():storage,json);lastSaved=json;}catch(Exception e){com.createfly.vaporworks.clientonly.ClientMod.LOG.warn("Cannot save phone preferences",e);}}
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
