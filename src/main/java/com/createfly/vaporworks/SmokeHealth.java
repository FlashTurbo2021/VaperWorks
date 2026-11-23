package com.createfly.vaporworks;
/** Pure gameplay balance, not a medical model. */
public final class SmokeHealth {
    private SmokeHealth(){}
    public static int strain(int old,long now,long last,int ticks,int nicotine,int watts){
        int rest=(int)Math.clamp(Math.max(0,now-last)/10,0,200);
        return Math.min(200,Math.max(0,old-rest)+Math.min(18,8+Math.clamp(ticks,6,120)/20+Math.clamp(nicotine,0,50)/10));
    }
    public static boolean inPlume(double x,double y,double z,double dx,double dy,double dz){
        double along=x*dx+y*dy+z*dz;
        return along>.15&&along<=4.5&&x*x+y*y+z*z-along*along<=Math.pow(.4+along*.28,2);
    }
    public static int mix(int oldUnits,int oldStrength,int added,int newStrength){
        return oldUnits+added<=0?0:(int)(((long)oldUnits*oldStrength+(long)added*newStrength)/(oldUnits+added));
    }
    public static int migrateTank(int remaining,int oldCapacity,int newCapacity){
        return (int)Math.clamp(Math.round((double)Math.max(0,remaining)*newCapacity/Math.max(1,oldCapacity)),0,newCapacity);
    }
}
