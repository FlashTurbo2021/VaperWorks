package com.createfly.vaporworks.clientonly;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Pure name codec: the server only stores ordinary CUSTOM_NAME on a vanilla iron ingot. */
public final class Catalog {
    public record Model(String id,String label,String alias,String kind,int min,int max,int watts) {
        public boolean smokes(){return Set.of("vape","hose","cigarette").contains(kind);}
    }
    public record Flavor(String id,String label,int color) {}
    public record Device(Model model,Flavor flavor,int watts) {
        public String name(){return Catalog.name(model,flavor,watts);}
    }
    public static final List<Model> MODELS=new ArrayList<>();
    public static final List<Flavor> FLAVORS=new ArrayList<>();
    private static final Map<String,Model> lookup=new HashMap<>();
    private static final Map<String,String> externalBases=new HashMap<>();
    /** Register client rename presets without making them Vaporworks devices. */
    public static void registerExternal(Model model,String baseItem){
        if(MODELS.stream().anyMatch(m->m.id().equals(model.id())))return;
        if(lookup.containsKey(key(model.alias())))throw new IllegalArgumentException("Duplicate rename alias: "+model.alias());
        MODELS.add(model);externalBases.put(model.id(),baseItem);
        lookup.put(key(model.id()),model);lookup.put(key(model.alias()),model);
    }
    public static String baseItem(Model model){return externalBases.getOrDefault(model.id(),"minecraft:iron_ingot");}
    public static boolean external(Model model){return externalBases.containsKey(model.id());}
    static {
        try(var in=Catalog.class.getResourceAsStream("/assets/vaporworks/client_catalog.json")){
            if(in==null)throw new IOException("Missing device catalog");
            JsonObject data=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            for(var e:data.getAsJsonArray("models")){
                var o=e.getAsJsonObject();var m=new Model(str(o,"id"),str(o,"label"),str(o,"alias"),str(o,"kind"),o.get("min").getAsInt(),o.get("max").getAsInt(),o.get("watts").getAsInt());
                MODELS.add(m);lookup.put(key(m.id()),m);lookup.put(key(m.alias()),m);
                // Only unambiguous translated labels are accepted below.
            }
            Map<String,Integer> labels=new HashMap<>();for(var m:MODELS)labels.merge(key(m.label()),1,Integer::sum);
            for(var m:MODELS)if(labels.get(key(m.label()))==1)lookup.putIfAbsent(key(m.label()),m);
            for(var e:data.getAsJsonArray("flavors")){var o=e.getAsJsonObject();FLAVORS.add(new Flavor(str(o,"id"),str(o,"label"),o.get("color").getAsInt()));}
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
    }
    private static String str(JsonObject o,String k){return o.get(k).getAsString();}
    private static String key(String s){return s.strip().toLowerCase(Locale.ROOT);}
    public static Device parse(String name){
        if(name==null||name.length()>128)return null;
        String[] parts=name.split("\\|",-1);if(parts.length>3)return null;
        Model m=lookup.get(key(parts[0]));if(m==null)return null;
        Flavor f=FLAVORS.getFirst();int watts=m.watts();
        if(parts.length>1){String v=key(parts[1]);f=FLAVORS.stream().filter(x->key(x.id()).equals(v)||key(x.label()).equals(v)||("f"+FLAVORS.indexOf(x)).equals(v)).findFirst().orElse(null);if(f==null)return null;}
        if(parts.length>2){String v=key(parts[2]).replace("вт","w");if(!v.matches("[0-9]{1,3}w"))return null;watts=Integer.parseInt(v.substring(0,v.length()-1));}
        if(m.max()>0)watts=Math.clamp(watts,m.min(),m.max());else watts=0;
        return new Device(m,f,watts);
    }
    public static String name(Model m,Flavor f,int watts){
        if(m.max()==0)return m.alias();
        watts=Math.clamp(watts,m.min(),m.max());
        String flavor=f.label();String result=m.alias()+" | "+flavor+" | "+watts+"W";
        if(result.length()>50)result=m.alias()+" | "+f.id()+" | "+watts+"W";
        if(result.length()>50)result=m.alias()+" | f"+FLAVORS.indexOf(f)+" | "+watts+"W";
        if(result.length()>50)throw new IllegalArgumentException("Name exceeds vanilla anvil limit");
        return result;
    }
    public static double density(String f){return switch(f){case "fog"->2.8;case "cloud"->1.8;case "mint"->.6;case "citrus"->1.25;case "grape"->1.5;case "vanilla"->1.7;case "coffee"->.9;case "tobacco"->.8;case "ice"->1.3;default->1;};}
    private Catalog(){}
}
