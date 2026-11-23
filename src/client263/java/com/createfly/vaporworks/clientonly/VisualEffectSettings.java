package com.createfly.vaporworks.clientonly;
import java.nio.file.*;
import java.util.Properties;
/** Optional client preference; does not change visual gameplay state. */
public final class VisualEffectSettings {
    private static final Path FILE=RelayClient.DIR.resolve("effects.properties");
    private static double intensity=load();
    public static int renderedPasses;
    private static double load(){try{var p=new Properties();if(Files.exists(FILE))try(var in=Files.newInputStream(FILE)){p.load(in);}double v=Double.parseDouble(p.getProperty("vaporfx","1"));return Double.isFinite(v)?Math.clamp(v,0,1):1;}catch(Exception e){return 1;}}
    public static double intensity(){return intensity;}
    public static float renderIntensity(){return (float)intensity * com.createfly.vaporworks.effects.VisualEffectsClient.state.visualStrength();}
    public static void set(double value){if(!Double.isFinite(value))return;intensity=Math.clamp(Math.round(value*100)/100d,0,1);try{Files.createDirectories(FILE.getParent());var p=new Properties();p.setProperty("vaporfx",Double.toString(intensity));try(var out=Files.newOutputStream(FILE)){p.store(out,"Vaporworks visual intensity");}}catch(Exception e){ClientMod.LOG.error("Cannot save effect intensity",e);}}
    private VisualEffectSettings(){}
}
