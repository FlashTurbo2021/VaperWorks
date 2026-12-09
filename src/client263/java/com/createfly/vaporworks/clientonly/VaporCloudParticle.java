package com.createfly.vaporworks.clientonly;


import com.createfly.vaporworks.SmokeDynamics;
import net.minecraft.core.particles.ParticleLimit;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.RandomSource;
import java.util.Optional;

public final class VaporCloudParticle extends SingleQuadParticle {
    private static final java.util.Set<VaporCloudParticle> LIVE =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public record CameraPuff(net.minecraft.world.phys.Vec3 position, float size, int color, int light) {}

    public static java.util.List<CameraPuff> cameraPuffs(ClientLevel level, net.minecraft.world.phys.Vec3 center, int max) {
        return LIVE.stream().filter(p->p.level==level&&p.isAlive()&&p.alpha>.02f)
                .filter(p->center.distanceToSqr(p.x,p.y,p.z)<196)
                .sorted(java.util.Comparator.comparingDouble(p->center.distanceToSqr(p.x,p.y,p.z)))
                .limit(max).map(p->new CameraPuff(new net.minecraft.world.phys.Vec3(p.x,p.y,p.z),p.getQuadSize(1),
                        (Math.round(p.alpha*255)<<24)|(Math.round(p.rCol*255)<<16)|
                        (Math.round(p.gCol*255)<<8)|Math.round(p.bCol*255),p.getLightCoords(1))).toList();
    }

    private static final ParticleLimit LIMIT = new ParticleLimit(SmokeDynamics.MAX_ACTIVE_CLOUDS);
    private final float initialSize;
    private final float initialAlpha;
    private final float spin;
    private float mixing;
    private int fillDuration=30,releaseAge=-1;
    private float fullness;
    private boolean trail,shaped;
    public void shapedSection(){trail=true;shaped=true;fillDuration=2;lifetime=32;xd=0;yd=.001;zd=0;gravity=0;spinShape();}
    private void spinShape(){roll=oRoll=0;}
    public void trailSection(){trail=true;fillDuration=10;lifetime=78;}
    public void exhaleFor(int ticks){fillDuration=Math.clamp(ticks,8,60);lifetime=fillDuration+90;}
    public void finishExhale(){if(releaseAge<0)releaseAge=age;}
    private float sizeAt(float partial){return SmokeDynamics.singleCloudRadius(initialSize*(shaped?.09f:trail?.55f:1),Math.min(1,fullness+(releaseAge<0?partial/fillDuration:0)),mixing);}


    public VaporCloudParticle(ClientLevel level, double x, double y, double z,
                              double vx, double vy, double vz, TextureAtlasSprite sprite,
                              CloudOptions options, RandomSource random) {
        super(level, x, y, z, sprite);
        hasPhysics = true;
        setSize(.06f, .06f);
        gravity = -0.003f;
        friction = .965f;
        lifetime = 120;
        float strength = Float.isFinite(options.size()) ? Math.clamp(options.size(), .4f, 2.6f) : 1;
        initialSize = strength * (.8f + random.nextFloat() * .4f);
        quadSize = initialSize * .08f;
        initialAlpha = .55f + random.nextFloat() * .15f;
        spin = (random.nextFloat() - .5f) * .018f;
        setAlpha(0);
        int color = options.color();
        setColor(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f);
        xd = vx + (random.nextDouble() - .5) * .008;
        yd = vy + .004 + random.nextDouble() * .004;
        zd = vz + (random.nextDouble() - .5) * .008;
        roll = oRoll = random.nextFloat() * 6.28318f;
        LIVE.add(this);
    }

    @Override
    public void tick() {
        // Each overlapping section moves independently, letting bodies part the visible volume.
        double time = level.getGameTime() * .035;
        if(!shaped) xd += Math.sin(z * 1.3 + time) * Math.cos(y * .7 + time * .6) * .0009;
        if(!shaped) zd -= Math.sin(x * 1.3 + time) * Math.cos(y * .7 + time * .6) * .0009;
        if(!shaped) yd += .00045;
        if (age > 2 && !shaped) {
            SmokeDynamics.Flow flow = SmokeFlowField.sample(x, y, z, quadSize);
            xd += flow.x(); yd += flow.y(); zd += flow.z();
            mixing = Math.min(1, mixing + (float) flow.mixing() * .18f);
        }
        // Several bodies may touch one cloud. Their combined wake stays bounded.
        xd = Math.clamp(xd, -.28, .28);
        yd = Math.clamp(yd, -.20, .24);
        zd = Math.clamp(zd, -.28, .28);
        super.tick();
        if(releaseAge<0){fullness=Math.min(1,fullness+1f/fillDuration);if(age>=fillDuration)finishExhale();}
        quadSize=sizeAt(0);
        oRoll=roll;roll+=spin*(1+mixing);
        double fade=releaseAge<0?0:Math.clamp((age-releaseAge)/(double)(lifetime-fillDuration),0,1);
        setAlpha(SmokeDynamics.cloudAlpha(initialAlpha,trail,fullness,fade,mixing));
    }

    @Override public float getQuadSize(float partialTick){return sizeAt(partialTick);}

    @Override
    public Optional<ParticleLimit> getParticleLimit() { return Optional.of(LIMIT); }

    @Override
    public Layer getLayer() { return Layer.TRANSLUCENT; }
}
