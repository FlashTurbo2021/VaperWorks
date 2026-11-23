package com.createfly.vaporworks.clientonly;
import net.minecraft.world.phys.Vec3;
final class HoseCurveTest {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static void run(){
        for(double distance:new double[]{.2,1,3,6})for(double height:new double[]{.15,.9,1.5}){
            var end=new Vec3(distance,height,2);var points=HoseCurve.points(end,p->0);
            check(points.getFirst().equals(HoseCurve.START)&&points.getLast().distanceTo(end)<1e-12,"Hose endpoints stay attached");
            for(var p:points)check(p.y>=.055-1e-9,"Tube radius clears flat ground");
            double previousSlope=Double.NaN;
            for(int i=1;i<points.size();i++){
                double slope=points.get(i).y-points.get(i-1).y;
                if(Double.isFinite(previousSlope))check(Math.abs(slope-previousSlope)<.03,"No flattened ground-clipped kink");previousSlope=slope;
            }
        }
        var raised=HoseCurve.points(new Vec3(4,.9,2),p->p.x>1&&p.x<3?.5:0);
        for(var p:raised)if(p.x>1&&p.x<3)check(p.y>=.555-1e-9,"Raised block surface clearance");
        // A narrow edge between the former 24 sample positions must still be cleared.
        var edge=HoseCurve.points(new Vec3(6,.9,2),p->p.x>2.08&&p.x<2.13?.75:0);
        for(int i=1;i<edge.size();i++)for(int j=0;j<=10;j++){
            var p=edge.get(i-1).lerp(edge.get(i),j/10d);
            if(p.x>2.08&&p.x<2.13)check(p.y>=.805-1e-9,"Segment clears narrow obstacle, not only vertices");
        }
        var slab=HoseCurve.points(new Vec3(4,.9,2),p->p.x>1&&p.x<3?.5:0);
        for(var p:slab)if(p.x>1&&p.x<3)check(p.y>=.555-1e-9,"Slab top clearance");
        var free=HoseCurve.points(new Vec3(4,.9,2),p->Double.NEGATIVE_INFINITY);
        check(free.get(12).y<HoseCurve.START.lerp(new Vec3(4,.9,2),.5).y,"Free hose keeps natural slack");
        // Sharp block-edge bend and nearly vertical run used to leave disconnected rings.
        var bend=java.util.List.of(new Vec3(0,0,0),new Vec3(0,.8,0),new Vec3(.001,1,0),new Vec3(.3,1,.1),new Vec3(.8,1,.2));
        var rings=HoseMesh.rings(bend);
        check(rings.size()==bend.size(),"One shared ring per centerline point");
        for(int i=0;i<rings.size();i++)for(int side=0;side<HoseMesh.SIDES;side++){
            var p=rings.get(i).vertices().get(side);var normal=rings.get(i).normals().get(side);
            check(Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z),"Vertical bend remains finite");
            check(Math.abs(p.distanceTo(bend.get(i))-HoseMesh.RADIUS)<1e-10,"Tube radius preserved at bend");
            check(Math.abs(normal.length()-1)<1e-10,"Unit mesh normal");
            if(i>0)check(normal.dot(rings.get(i-1).normals().get(side))>0,"Cross section does not flip at vertical threshold");
        }
        // Count undirected mesh edges: only the two open attachment rims may be unpaired.
        var edges=new java.util.HashMap<String,Integer>();
        for(int i=0;i<rings.size()-1;i++)for(int side=0;side<HoseMesh.SIDES;side++){
            int next=(side+1)%HoseMesh.SIDES;
            var quad=java.util.List.of(rings.get(i).vertices().get(side),rings.get(i).vertices().get(next),rings.get(i+1).vertices().get(next),rings.get(i+1).vertices().get(side));
            var faceNormal=quad.get(1).subtract(quad.get(0)).cross(quad.get(2).subtract(quad.get(0)));
            check(faceNormal.dot(rings.get(i).normals().get(side))>0,"Front face winding points outside hose, not inside");
            for(int j=0;j<4;j++){
                String a=quad.get(j).toString(),b=quad.get((j+1)%4).toString();
                String key=a.compareTo(b)<0?a+":"+b:b+":"+a;edges.merge(key,1,Integer::sum);
            }
        }
        check(edges.values().stream().filter(n->n==1).count()==2*HoseMesh.SIDES,"No unpaired edges or holes between hose sections");
        check(edges.values().stream().allMatch(n->n==1||n==2),"Manifold tube faces");
        System.out.println("PASS: watertight hose mesh at block and vertical bends");
        System.out.println("PASS: hose terrain clearance, endpoint attachment and smooth flat-ground sag");
    }
}
