package com.createfly.vaporworks;

/** Fail closed for stale, muted or out-of-range sources. */
public final class DiscLyricsAudibility {
    public static double gain(double sourceGain,long ageNanos,double distance,double radius){
        if(!Double.isFinite(sourceGain)||!Double.isFinite(distance)||!Double.isFinite(radius)||sourceGain<=0||ageNanos<0||ageNanos>350_000_000L||distance<0||radius<=0||distance>=radius)return 0;
        return sourceGain*(1-distance/radius);
    }
    private DiscLyricsAudibility(){}
}
