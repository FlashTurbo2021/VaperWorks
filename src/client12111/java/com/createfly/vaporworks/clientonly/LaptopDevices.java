package com.createfly.vaporworks.clientonly;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.*;
import net.minecraft.resources.Identifier;
import net.minecraft.client.Minecraft;
import java.util.*;

/** Local device identity; the authoritative vanilla stack is never changed. */
public final class LaptopDevices {
    private LaptopDevices(){}
    public record Profile(String id,String label,String brand,String skin,int color,boolean tablet,boolean android,String model,boolean monitor){
        public Profile(String id,String label,String brand,String skin,int color,boolean tablet,boolean android,String model){
            this(id,label,brand,skin,color,tablet,android,model,false);
        }
    }
    public static final Profile LAPTOP=new Profile("laptop","Ноутбук","Vaporworks","samsung",0x0067c0,false,false,"laptop");
    public static final Profile OLD=new Profile("old_laptop","Старый ноутбук","Vaporworks","samsung",0x0067c0,false,false,"old_laptop");
    private static final Map<String,Profile> ALIASES=new LinkedHashMap<>();
    private static final List<Profile> PROFILES=new ArrayList<>();
    static {
        add(LAPTOP,"Ноутбук","Laptop");add(OLD,"Старый ноутбук","Old Laptop");
        String[] brands={"Series1","Series2","Series3","Series4","Series5"};
        String[] skins={"samsung","handset_007","handset_003","handset_006","handset_001"};
        int[] colors={0x3678da,0xf57832,0x79a979,0xcd3838,0x8a7db9};
        for(int i=0;i<brands.length;i++)for(boolean android:new boolean[]{false,true}){
            String system=android?"Android":"Windows",id="tablet_"+brands[i].toLowerCase(Locale.ROOT)+"_"+system.toLowerCase(Locale.ROOT);
            var p=new Profile(id,brands[i]+" · "+system,brands[i],skins[i],colors[i],true,android,id);
            add(p,"Планшет "+brands[i]+" "+system,brands[i]+" "+system+" Tablet",system+" Tablet "+brands[i]);
        }
        alias("Планшет", "tablet_series1_android");alias("Tablet","tablet_series1_android");
        alias("Планшет Windows","tablet_series1_windows");alias("Windows Tablet","tablet_series1_windows");
    }
    public static void reloadAliases(java.io.Reader reader){
        var data=com.google.gson.JsonParser.parseReader(reader).getAsJsonArray();
        Map<String,Profile> next=new LinkedHashMap<>();List<Profile> profiles=new ArrayList<>();
        for(var element:data){var o=element.getAsJsonObject();String id=o.get("id").getAsString();
            Profile base=PROFILES.stream().filter(p->p.id().equals(id)).findFirst().orElseThrow();
            Profile profile=new Profile(id,o.get("label").getAsString(),base.brand(),o.has("skin")?o.get("skin").getAsString():base.skin(),base.color(),base.tablet(),base.android(),base.model());
            profiles.add(profile);next.put(profile.label(),profile);
            for(var name:o.getAsJsonArray("aliases")){Profile previous=next.put(name.getAsString(),profile);if(previous!=null&&!previous.id().equals(id))throw new IllegalArgumentException("Duplicate portable device alias");}
        }
        if(profiles.size()!=PROFILES.size())throw new IllegalArgumentException("Portable profiles must retain every stable ID");
        ALIASES.clear();ALIASES.putAll(next);PROFILES.clear();PROFILES.addAll(profiles);
    }
    private static void add(Profile p,String... names){PROFILES.add(p);for(String name:names)ALIASES.put(name,p);}
    private static void alias(String name,String id){PROFILES.stream().filter(p->p.id.equals(id)).findFirst().ifPresent(p->ALIASES.put(name,p));}
    public static Profile profile(ItemStack stack){if(!stack.is(Items.IRON_INGOT))return null;var name=stack.get(DataComponents.CUSTOM_NAME);return name==null?null:ALIASES.get(name.getString());}
    public static void registerCatalog(){
        for(var profile:PROFILES){
            String name=profile.label();
            Catalog.registerExternal(new Catalog.Model(profile.id(),name,name,profile.tablet()?"tablet":"laptop",0,0,0),"minecraft:iron_ingot");
        }
    }
    public static List<Profile> profiles(){return List.copyOf(PROFILES);}
    public static Map<String,Profile> aliases(){return Collections.unmodifiableMap(ALIASES);}
    public static String model(ItemStack stack){var p=profile(stack);return p==null?null:p.model;}
    public static boolean isLaptop(ItemStack stack){return profile(stack)!=null;}
    public static boolean available(String model){return Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("vaporworks","models/item/portable/"+model+".json")).isPresent();}
}
