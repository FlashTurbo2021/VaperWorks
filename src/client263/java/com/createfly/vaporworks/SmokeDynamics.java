package com.createfly.vaporworks;

/** Bounded visual simulation shared by the client renderer and standalone regression checks. */
public final class SmokeDynamics {
    public static final int MAX_PARTICLES_PER_BREATH = 288;
    public static final int MAX_ACTIVE_CLOUDS = 1800;
    public static final int MAX_MOVERS = 24;
    public static final Flow STILL = new Flow(0, 0, 0, 0);

    private SmokeDynamics() {}

    private static double unit(double value) { return Math.clamp(value, 0, 1); }
    private static double smooth(double value) {
        double t = unit(value);
        return t * t * (3 - 2 * t);
    }

    public static int durationForDraw(int ticks) { return Math.clamp(14 + Math.clamp(ticks, 0, 120) / 3, 16, 50); }
    public static int budgetForPuff(int amount) { return Math.clamp(Math.clamp(amount, 0, 32) * 9, 27, MAX_PARTICLES_PER_BREATH); }

    public static int emissionCount(int age, int amount, int duration) {
        if (age < 0 || age >= duration || duration <= 0 || amount <= 0) return 0;
        int before = (int) Math.floor(amount * smooth((double) age / duration));
        int after = (int) Math.floor(amount * smooth((double) (age + 1) / duration));
        return after - before;
    }

    public static int trailSections(int age,double mouthDistance){
        if(age<0||!Double.isFinite(mouthDistance))return 0;
        if(mouthDistance>1.2)return 1;
        if(mouthDistance>.08)return Math.clamp((int)Math.ceil(mouthDistance/.12),1,6);
        return age%2==0?1:0;
    }

    /** The vanilla particle shader discards textureAlpha * vertexAlpha below 0.1.
     * Our original texture peaks at 156/255: trail alpha must not be scaled to 0.16. */
    public static float cloudAlpha(float base, boolean trail, double fullness, double fade, double mixing){
        return (float)(base*(trail?.85:1)*(.25+.75*unit(fullness))
            *(1-smooth(fade))*(1-.55*unit(mixing)));
    }

    public static float singleCloudRadius(float original,double filled,double mixing){
        return (float)(original*(.08+.92*smooth(filled))*(1+.35*unit(mixing)));
    }

    public static float radius(float initial, double progress, double mixing) {
        return (float) (initial * (1 + 3.6 * smooth(progress) + .9 * unit(mixing)));
    }

    public static float opacity(double progress, double mixing) {
        double t = unit(progress);
        return (float) (smooth(t / .08) * Math.pow(1 - smooth(t), 1.15) * (1 - .55 * unit(mixing)));
    }

    public record Mover(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                        double vx, double vy, double vz) {}
    public record Flow(double x, double y, double z, double mixing) {}

    public static Flow wake(Mover mover, double x, double y, double z, double cloudRadius) {
        double speed = Math.sqrt(mover.vx * mover.vx + mover.vy * mover.vy + mover.vz * mover.vz);
        // Stationary bodies do not create wind; teleports do not create explosive wakes.
        if (speed < .003 || speed > 1.2) return STILL;
        double dx = x - Math.clamp(x, mover.minX, mover.maxX);
        double dy = y - Math.clamp(y, mover.minY, mover.maxY);
        double dz = z - Math.clamp(z, mover.minZ, mover.maxZ);
        double reach = .55 + Math.min(2, Math.max(0, cloudRadius)) * .75;
        double distance = dx * dx + dy * dy + dz * dz;
        if (distance >= reach * reach) return STILL;
        double weight = 1 - distance / (reach * reach);
        weight *= weight;

        double rx = x - (mover.minX + mover.maxX) * .5;
        double rz = z - (mover.minZ + mover.maxZ) * .5;
        double radialLength = Math.hypot(rx, rz);
        if (radialLength < .001) {
            rx = -mover.vz; rz = mover.vx;
            radialLength = Math.max(.001, Math.hypot(rx, rz));
        }
        rx /= radialLength; rz /= radialLength;
        double cappedSpeed = Math.min(.6, speed);
        double side = rx * mover.vz - rz * mover.vx >= 0 ? 1 : -1;
        double outward = cappedSpeed * .18 * weight;
        double curl = cappedSpeed * .07 * weight * side;
        return new Flow(
            Math.clamp(mover.vx * .14 * weight + rx * outward - rz * curl, -.055, .055),
            Math.clamp(mover.vy * .05 * weight + cappedSpeed * .008 * weight, -.02, .03),
            Math.clamp(mover.vz * .14 * weight + rz * outward + rx * curl, -.055, .055),
            weight * Math.min(1, speed * 4));
    }
}
