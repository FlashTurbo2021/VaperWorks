package com.createfly.vaporworks;

import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.Properties;

/** Server-owned commerce values; old price files are imported only on first creation. */
public final class PhoneEconomyConfig {
    public static int boomboxPrice=1500,boomboxSkinPrice=150;
    public static int discPrice=100,elytraPrice=1000,elytraMinutes=1440,phoneLootboxPrice=2500,caseLootboxPrice=250;
    private static int number(Properties p,String key,int fallback,int max){
        try{int n=Integer.parseInt(p.getProperty(key,""));return n>=1&&n<=max?n:fallback;}catch(NumberFormatException e){return fallback;}
    }
    private static int legacy(Path dir,String file,String key,int fallback,int max){
        var p=new Properties();try(var reader=Files.newBufferedReader(dir.resolve(file))){p.load(reader);}catch(Exception ignored){}return number(p,key,fallback,max);
    }
    public static void load(){
        Path dir=FabricLoader.getInstance().getConfigDir(),file=dir.resolve("vaporworks-phone-economy.properties");var p=new Properties();
        try{
            Files.createDirectories(dir);
            if(Files.exists(file)){try(var reader=Files.newBufferedReader(file)){p.load(reader);}}
            else{
                p.setProperty("discRecordingPrice",""+legacy(dir,"vaporworks-discs.properties","recordingPrice",100,1_000_000));
                p.setProperty("elytraPrice",""+legacy(dir,"vaporworks-elytra.properties","price24Hours",1000,1_000_000_000));
                p.setProperty("elytraDurationMinutes","1440");
                try(var writer=Files.newBufferedWriter(file)){p.store(writer,"Server commerce: KPKH Buyer mods. Duration: real minutes (1..525600). Restart server after editing.");}
            }
        }catch(Exception e){org.slf4j.LoggerFactory.getLogger("vaporworks").warn("Cannot load phone commerce config; using defaults",e);}
        boolean changed=false;
        for(String key:new String[]{"phoneLootboxPrice","caseLootboxPrice","boomboxPrice","boomboxSkinPrice"})if(!p.containsKey(key)){p.setProperty(key,key.equals("phoneLootboxPrice")?"2500":key.equals("boomboxPrice")?"1500":key.equals("boomboxSkinPrice")?"150":"250");changed=true;}
        if(changed)try(var writer=Files.newBufferedWriter(file)){p.store(writer,"Server commerce: KPKH Buyer mods. Restart server after editing.");}catch(Exception e){org.slf4j.LoggerFactory.getLogger("vaporworks").warn("Cannot save lootbox prices",e);}
        boomboxSkinPrice=number(p,"boomboxSkinPrice",150,1_000_000_000);
        boomboxPrice=number(p,"boomboxPrice",1500,1_000_000_000);
        phoneLootboxPrice=number(p,"phoneLootboxPrice",2500,1_000_000_000);
        caseLootboxPrice=number(p,"caseLootboxPrice",250,1_000_000_000);
        discPrice=number(p,"discRecordingPrice",100,1_000_000);
        elytraPrice=number(p,"elytraPrice",1000,1_000_000_000);
        elytraMinutes=number(p,"elytraDurationMinutes",1440,525600);
    }
    public static long durationMillis(){return elytraMinutes*60_000L;}
    private PhoneEconomyConfig(){}
}
