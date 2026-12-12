package com.createfly.vaporworks.clientonly;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Pure name codec: the server only stores ordinary CUSTOM_NAME on a vanilla iron ingot. */
public final class Catalog {
    public record Model(String id,String label,String alias,String kind,int min,int max,int watts) {
        public boolean powered(){return !kind.equals("hose")&&!kind.equals("vessel")&&max>0;}
        public boolean smokes(){return Set.of("emitter","hose","effect_stick").contains(kind);}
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
    private static final Set<String> MEAT=Set.of("porkchop","cooked_porkchop","beef","cooked_beef","chicken","cooked_chicken","mutton","cooked_mutton","rabbit","cooked_rabbit","cod","cooked_cod","salmon","cooked_salmon","tropical_fish","pufferfish","rotten_flesh");
    public static String baseItem(Model model){return model.kind().equals("food")?"minecraft:cooked_porkchop":externalBases.getOrDefault(model.id(),"minecraft:iron_ingot");}
    public static boolean acceptsBase(Model model,String item){return model.kind().equals("food")?item.startsWith("minecraft:")&&MEAT.contains(item.substring(10)):baseItem(model).equals(item);}
    public static boolean external(Model model){return externalBases.containsKey(model.id());}
    static {
        try(var in=Catalog.class.getResourceAsStream("/assets/vaporworks/client_catalog.json")){
            if(in==null)throw new IOException("Missing device catalog");
            reload(new InputStreamReader(in,StandardCharsets.UTF_8));
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
    }
    public static synchronized void reload(Reader reader){
        List<Model> MODELS=new ArrayList<>();List<Flavor> FLAVORS=new ArrayList<>();Map<String,Model> lookup=new HashMap<>();
            JsonObject data=JsonParser.parseReader(reader).getAsJsonObject();
            for(var e:data.getAsJsonArray("models")){
                var o=e.getAsJsonObject();var m=new Model(str(o,"id"),str(o,"label"),str(o,"alias"),str(o,"kind"),o.get("min").getAsInt(),o.get("max").getAsInt(),o.get("watts").getAsInt());
                MODELS.add(m);putAlias(lookup,m.id(),m);putAlias(lookup,m.alias(),m);
                if(o.has("aliases"))for(var alias:o.getAsJsonArray("aliases"))putAlias(lookup,alias.getAsString(),m);
            }
            Map<String,Integer> labels=new HashMap<>();for(var m:MODELS)labels.merge(key(m.label()),1,Integer::sum);
            for(var m:MODELS)if(labels.get(key(m.label()))==1)lookup.putIfAbsent(key(m.label()),m);
            for(var e:data.getAsJsonArray("flavors")){var o=e.getAsJsonObject();FLAVORS.add(new Flavor(str(o,"id"),str(o,"label"),o.get("color").getAsInt()));}
        if(MODELS.isEmpty()||FLAVORS.isEmpty())throw new IllegalArgumentException("Empty content catalog");
        var mi = new Model("handset_014", "Mi 9T Pro", "Mi 9T Pro", "phone", 0, 0, 0);
        if (!lookup.containsKey(mi.id())) {
            MODELS.add(mi);
            putAlias(lookup, mi.id(), mi);
            putAlias(lookup, mi.alias(), mi);
            putAlias(lookup, "Xiaomi Mi 9T Pro", mi);
        }
        Catalog.MODELS.clear();Catalog.MODELS.addAll(MODELS);
        Catalog.FLAVORS.clear();Catalog.FLAVORS.addAll(FLAVORS);
        Catalog.lookup.clear();Catalog.lookup.putAll(lookup);externalBases.clear();
    }
    private static void putAlias(Map<String,Model> aliases,String name,Model model){
        if(name.isBlank()||name.length()>128||name.contains("|"))throw new IllegalArgumentException("Invalid alias");
        Model previous=aliases.put(key(name),model);
        if(previous!=null&&!previous.id().equals(model.id()))throw new IllegalArgumentException("Duplicate alias: "+name);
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
        if(m.powered())watts=Math.clamp(watts,m.min(),m.max());else watts=0;
        return new Device(m,f,watts);
    }
    public static String name(Model m,Flavor f,int watts){
        if(m.kind().equals("hose"))return m.alias();
        if(m.kind().equals("vessel"))return m.alias()+" | "+(m.alias().length()+f.label().length()+3<=50?f.label():f.id());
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
