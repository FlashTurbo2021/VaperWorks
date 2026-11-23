package com.createfly.vaporworks;

public final class SmokeDynamicsTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        check(SmokeDynamics.durationForDraw(6) < SmokeDynamics.durationForDraw(100), "Longer draws make longer exhalations");
        check(SmokeDynamics.durationForDraw(Integer.MIN_VALUE) == 16
            && SmokeDynamics.durationForDraw(Integer.MAX_VALUE) == 50, "Draw duration stays bounded without overflow");
        check(SmokeDynamics.budgetForPuff(Integer.MAX_VALUE) == 288
            && SmokeDynamics.budgetForPuff(Integer.MIN_VALUE) == 27, "Particle budgets stay bounded without overflow");
        for (int amount : new int[]{27, 72, 144, 288}) {
            for (int duration : new int[]{16, 30, 50}) {
                int sum = 0, peak = 0, activeTicks = 0;
                for (int age = 0; age < duration; age++) {
                    int emitted = SmokeDynamics.emissionCount(age, amount, duration);
                    if (emitted > 0) activeTicks++;
                    sum += emitted;
                    peak = Math.max(peak, emitted);
                }
                check(sum == amount, "A breath must emit its full budget over time");
                check(activeTicks >= 8, "Even short breaths must span multiple ticks");
                check(peak <= Math.ceil(1.5 * amount / duration) + 1 && peak < amount,
                    "No frame may receive the entire cloud or an unbounded burst");
            }
        }
        check(SmokeDynamics.emissionCount(-1, 24, 30) == 0
            && SmokeDynamics.emissionCount(30, 24, 30) == 0
            && SmokeDynamics.emissionCount(0, 24, 0) == 0, "No emission outside a valid breath");
        check(SmokeDynamics.opacity(0, 0) == 0 && SmokeDynamics.opacity(.04, 0) > 0,
            "A puff fades in instead of popping into view");
        check(SmokeDynamics.opacity(.15, 0) > SmokeDynamics.opacity(.5, 0)
            && SmokeDynamics.opacity(.5, 0) > SmokeDynamics.opacity(.8, 0), "Smoke becomes thinner with age");
        check(SmokeDynamics.opacity(.99, 0) < .001 && SmokeDynamics.opacity(1, 0) == 0,
            "Particles are visually gone before their lifetime expires");
        check(SmokeDynamics.opacity(.5, 1) < SmokeDynamics.opacity(.5, 0), "A body passing through smoke dilutes it");
        check(SmokeDynamics.radius(.2f, .6, 1) > SmokeDynamics.radius(.2f, .6, 0), "Body wakes spread the cloud");
        boolean monotonic = true;
        float previous = 0;
        for (int age = 0; age <= 110; age++) {
            float radius = SmokeDynamics.radius(.2f, age/110.0, 0);
            monotonic &= Float.isFinite(radius) && radius >= previous;
            previous = radius;
        }
        check(monotonic && previous < 1, "A small puff gradually expands within bounded size");

        check(SmokeDynamics.singleCloudRadius(2,0,0)<.2,"Single cloud starts small");
        check(SmokeDynamics.singleCloudRadius(2,1,0)==2,"Full breath retains original cloud scale");
        check(SmokeDynamics.singleCloudRadius(2,.5,0)>SmokeDynamics.singleCloudRadius(2,.2,0),"Single cloud grows progressively");
        check(SmokeDynamics.singleCloudRadius(2,1,1)>2,"Bodies expand the single cloud");
        check(SmokeDynamics.trailSections(0,0)==1&&SmokeDynamics.trailSections(1,0)==0,"Stationary exhale remains sparse and bounded");
        check(SmokeDynamics.trailSections(1,.22)==2,"Walking continuously fills the gap from the previous mouth position");
        check(SmokeDynamics.trailSections(1,40)==1,"Teleport does not draw a line of smoke");
        check(SmokeDynamics.trailSections(1,Double.NaN)==0,"Invalid movement is rejected");
        check(SmokeDynamics.wake(body(0,0,.22),1.1,1,0,1.4).mixing()>0,"Passing through the edge of a visible section disturbs it");
        var texture=javax.imageio.ImageIO.read(new java.io.File("src/client/resources/assets/vaporworks/textures/particle/vapor_cloud.png"));
        int peak=0,oldVisible=0,newVisible=0;
        for(int y=0;y<texture.getHeight();y++)for(int x=0;x<texture.getWidth();x++){
            int alpha=texture.getRGB(x,y)>>>24;peak=Math.max(peak,alpha);
            if(alpha/255.0*.7*.16>=.1)oldVisible++;
            if(alpha/255.0*SmokeDynamics.cloudAlpha(.55f,true,1,0,0)>=.1)newVisible++;
        }
        check(oldVisible==0&&newVisible>texture.getWidth()*texture.getHeight()/10,
            "Actual smoke texture now has a visible area through the vanilla shader cutoff");
        double texturePeak=peak/255.0;
        check(texturePeak*.7*.16<.1,"Previous trail alpha was entirely discarded by the vanilla shader");
        check(texturePeak*SmokeDynamics.cloudAlpha(.55f,true,1,0,0)>.1,"Trail is visible with the real texture and vanilla alpha cutoff");
        check(texturePeak*SmokeDynamics.cloudAlpha(.55f,true,.5,0,0)>.1,"Growing smoke becomes visible before fully expanded");
        check(texturePeak*SmokeDynamics.cloudAlpha(.55f,true,1,.3,.5)>.1,"Smoke stays visible while dispersing in a body wake");
        check(SmokeDynamics.cloudAlpha(.55f,true,1,1,0)==0,"Smoke still fades away fully");
        var stationary = body(0, 0, 0);
        check(SmokeDynamics.wake(stationary, .35, 1, 0, .2) == SmokeDynamics.STILL,
            "Idle entities do not continually blow smoke away");
        var walking = body(0, 0, .22);
        var left = SmokeDynamics.wake(walking, -.35, 1, 0, .2);
        var right = SmokeDynamics.wake(walking, .35, 1, 0, .2);
        check(left.x() < 0 && right.x() > 0 && left.mixing() > 0 && right.mixing() > 0,
            "A moving body parts the cloud to both sides");
        check(left.z() > 0 && right.z() > 0, "The body entrains some smoke in its direction of travel");
        check(SmokeDynamics.wake(walking, 10, 1, 0, .2) == SmokeDynamics.STILL,
            "Far-away bodies do not disturb a cloud");
        check(SmokeDynamics.wake(walking, .35, 4, 0, .2) == SmokeDynamics.STILL,
            "Clouds well above a body are outside its wake");
        check(SmokeDynamics.wake(body(3, 0, 0), 0, 1, 0, .2) == SmokeDynamics.STILL,
            "Teleports cannot fling clouds across the world");
        var center = SmokeDynamics.wake(walking, 0, 1, 0, .2);
        check(Double.isFinite(center.x()) && Double.isFinite(center.y()) && Double.isFinite(center.z()),
            "A particle at the exact body center has a finite wake");
        check(SmokeDynamics.wake(body(0, .2, 0), 0, 1, 0, .2).y() > 0,
            "A jumping body lifts nearby smoke");
        check(Math.abs(left.x()) <= .055 && Math.abs(left.z()) <= .055,
            "Wake acceleration stays bounded");
        System.out.println("Smoke dynamics: " + checks + " checks passed");
    }

    private static SmokeDynamics.Mover body(double vx, double vy, double vz) {
        return new SmokeDynamics.Mover(-.3, 0, -.3, .3, 1.8, .3, vx, vy, vz);
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
