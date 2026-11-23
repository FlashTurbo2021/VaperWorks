package com.createfly.vaporworks.effects;

/** Local visual timers only: deliberately independent of entities, effects and attributes. */
public final class VisualState {
    public long ticks;
    public int exposureTolerance;
    public long lastExposure;
    public void consumeExposure(int amount) {
        exposureTolerance = Math.clamp(exposureTolerance + amount, 0, 100);
        lastExposure = ticks;
    }
    public final int[] tolerance = new int[3];
    public final long[] lastDose = new long[3];
    public final long[] highUntil = new long[3];
    public void consume(int kind, int amount, int duration) {
        tolerance[kind] = Math.min(100, tolerance[kind] + amount);
        lastDose[kind] = ticks;
        highUntil[kind] = ticks + duration;
    }
    public void tick() {
        ticks++;
        if (ticks % 200 != 0) return;
        if (ticks - lastExposure > 3600) exposureTolerance = Math.max(0, exposureTolerance - 2);
        for (int i = 0; i < 3; i++)
            if (ticks - lastDose[i] > 3600) tolerance[i] = Math.max(0, tolerance[i] - 2);
    }
    /** A short completed puff adds 4; a four-second puff adds 16. Cancelled puffs add nothing. */
    public void consumePuff(int drawTicks) {
        if (drawTicks >= 12) consumeExposure(4 + Math.round(12f * Math.clamp((drawTicks - 12) / 68f, 0, 1)));
    }
    /** Preserve the minimum empty_vessel dose; a full three-second draw doubles dependence. */
    public void consumeDraw(int kind, int amount, int duration, int drawTicks, int minimum, int maximum) {
        float fraction = Math.clamp((drawTicks - minimum) / (float)(maximum - minimum), 0, 1);
        consume(kind, Math.round(amount * (1 + fraction)), duration);
    }
    private int dependence(int kind) { return kind == 3 ? exposureTolerance : tolerance[kind]; }
    private long sinceDose(int kind) { return ticks - (kind == 3 ? lastExposure : lastDose[kind]); }
    private float severity(int kind) { return Math.clamp((dependence(kind) - 20) / 80f, 0, 1); }
    public int withdrawalDelay(int kind) {
        int base = switch(kind) { case 1 -> 1800; case 2 -> 2200; default -> 2400; };
        return Math.round(base * (1 - .75f * severity(kind)));
    }
    private int withdrawalKind() {
        // Keep original aftereffect priority, with nicotine after the three original kinds.
        for (int kind : new int[]{2, 0, 1, 3})
            if (dependence(kind) >= 20 && sinceDose(kind) > withdrawalDelay(kind)) return kind;
        return -1;
    }
    public String effect() {
        int kind = withdrawalKind();
        if (kind >= 0) return switch(kind) {
            case 1 -> "aftereffect_b"; case 2 -> "aftereffect_c"; default -> "aftereffect";
        };
        String[] highs = {"visual_a", "visual_b", "visual_c"};
        for (int i : new int[]{2, 0, 1}) if (ticks < highUntil[i]) return highs[i];
        return null;
    }
    /** Progress from zero to a dependence-dependent peak, then fade as dependence decays. */
    public float visualStrength() {
        int kind = withdrawalKind();
        if (kind < 0) return effect() == null ? 0 : 1;
        float severity = severity(kind);
        float rampTicks = 2400 - 1800 * severity;
        float progress = Math.clamp((sinceDose(kind) - withdrawalDelay(kind)) / rampTicks, 0, 1);
        progress = progress * progress * (3 - 2 * progress);
        // Fade the tail before the original threshold ends the aftereffect.
        float tail = Math.clamp((dependence(kind) - 18) / 12f, 0, 1);
        return progress * (.45f + .55f * severity) * tail;
    }
}
