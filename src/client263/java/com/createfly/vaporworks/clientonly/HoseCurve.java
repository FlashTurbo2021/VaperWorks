package com.createfly.vaporworks.clientonly;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.ToDoubleFunction;
/** Dense terrain envelope: each segment includes the swept tube footprint. */
public final class HoseCurve {
    public static final Vec3 START=new Vec3((8+(5-8)*(16/33.9))/16,11/33.9,.5);
    public static final double CLEARANCE=.055;
    public static List<Vec3> points(Vec3 end,ToDoubleFunction<Vec3> surface){
        int count=Math.max(96,(int)Math.ceil(START.distanceTo(end)*64));
        double[] heights=new double[count+1];
        double slack=.35+START.distanceTo(end)*.11;
        for(int i=0;i<=count;i++){
            double t=i/(double)count;Vec3 line=START.lerp(end,t);
            double floor=Double.NEGATIVE_INFINITY;
            // Query both sides of every segment, including partial-block edges.
            for(int j=-1;j<=1;j++){
                Vec3 sample=START.lerp(end,Math.clamp((i+j*.5)/count,0,1));
                floor=Math.max(floor,surface.applyAsDouble(sample));
            }
            heights[i]=Math.max(line.y-Math.sin(Math.PI*t)*slack,floor+CLEARANCE);
        }
        // Lift neighbours into a rounded ramp without lowering any collision constraint.
        for(int pass=0;pass<20;pass++){
            double[] next=heights.clone();
            for(int i=1;i<count;i++)next[i]=Math.max(heights[i],(heights[i-1]+2*heights[i]+heights[i+1])/4);
            heights=next;
        }
        var points=new ArrayList<Vec3>();
        for(int i=0;i<=count;i++){
            Vec3 line=START.lerp(end,i/(double)count);
            points.add(i==0?START:i==count?end:new Vec3(line.x,heights[i],line.z));
        }
        return List.copyOf(points);
    }
    private HoseCurve(){}
}
