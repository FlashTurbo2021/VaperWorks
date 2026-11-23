package com.createfly.vaporworks;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Local roleplay screen lock. Decorative biometrics deliberately bypass the PIN. */
public final class PhoneLock {
    public static String hash(String pin){
        if(pin==null||!pin.matches("[0-9]{4}"))return "";
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(("vaporworks-phone:"+pin).getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public static boolean accepts(String stored,String pin){return stored!=null&&!stored.isEmpty()&&stored.equals(hash(pin));}
    public static float ease(double progress){float t=(float)Math.clamp(progress,0,1);return 1-(1-t)*(1-t)*(1-t);}
    private PhoneLock(){}
}
