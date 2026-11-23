package com.createfly.vaporworks.clientonly;
import java.util.*;
/** Pure bounded geometry shared by the flavor codec and operator effects. */
public final class SmokeShape {
    public record Point(double x,double y,double z) {}
    public static boolean valid(String shape){return Set.of("cloud","ring","heart","spiral").contains(shape);}
    public static String flavor(String id){for(String s:List.of("ring","heart","spiral"))if(id.startsWith(s+"_"))return s;return "cloud";}
    public static List<Point> points(String shape){
        if(!valid(shape))return List.of();
        var result=new ArrayList<Point>();
        for(int i=0;i<64;i++){
            double t=i/64d,a=t*Math.PI*2,x,y,z=0;
            switch(shape){
                case "heart" -> {x=Math.pow(Math.sin(a),3);y=(13*Math.cos(a)-5*Math.cos(2*a)-2*Math.cos(3*a)-Math.cos(4*a))/16;}
                case "spiral" -> {x=Math.cos(a*3)*(.25+.65*t);y=(t-.5)*2;z=Math.sin(a*3)*(.25+.65*t);}
                case "ring" -> {x=Math.cos(a);y=Math.sin(a);}
                default -> {x=Math.cos(a)*Math.sin(i*12.3);y=Math.sin(a)*Math.sin(i*8.7);z=Math.cos(i*4.1)*.4;}
            }
            result.add(new Point(x,y,z));
        }
        return List.copyOf(result);
    }
    private SmokeShape(){}
}
