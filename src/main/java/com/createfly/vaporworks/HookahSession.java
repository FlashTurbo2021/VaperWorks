package com.createfly.vaporworks;

/** Server-owned bowl simulation. Time advances only while the hookah's chunk is ticking. */
public final class HookahSession {
    public static final int WATER_CAPACITY = 1000;
    public static final int TOBACCO_CAPACITY = 180;
    public static final int COAL_LIFETIME = 12000;
    private int water;
    private int tobacco;
    private int heat;
    private final int[] coals = new int[3];
    private boolean burning;
    private int purgeCooldown;
    private String flavor = "none";

    public int water() { return water; }
    public int tobacco() { return tobacco; }
    public int heat() { return heat; }
    public String flavor() { return flavor; }
    public boolean burning() { return burning; }
    public int coal(int index) { return coals[index]; }
    public int coalCount() {
        int count = 0;
        for (int coal : coals) if (coal > 0) count++;
        return count;
    }

    public void restore(int water, int tobacco, int heat, String flavor, boolean burning, int[] coals) {
        this.water = Math.clamp(water, 0, WATER_CAPACITY);
        this.tobacco = Math.clamp(tobacco, 0, TOBACCO_CAPACITY);
        this.heat = Math.clamp(heat, 0, 100);
        this.flavor = flavor;
        for (int i = 0; i < 3; i++) this.coals[i] = Math.clamp(i < coals.length ? coals[i] : 0, 0, COAL_LIFETIME);
        this.burning = burning && coalCount() > 0;
    }

    public boolean fillWater() {
        if (water == WATER_CAPACITY) return false;
        water = WATER_CAPACITY;
        return true;
    }

    public boolean fillBowl(String flavor) {
        if (burning || heat > 15 || tobacco > 0) return false;
        this.flavor = flavor;
        tobacco = TOBACCO_CAPACITY;
        return true;
    }

    public boolean addCoal() {
        for (int i = 0; i < 3; i++) if (coals[i] == 0) {
            coals[i] = COAL_LIFETIME;
            return true;
        }
        return false;
    }

    /** Returns 0 for none, 1 for a fresh recoverable coal, 2 for a spent/hot coal. */
    public int removeCoal() {
        for (int i = 2; i >= 0; i--) if (coals[i] > 0) {
            int result = !burning && coals[i] == COAL_LIFETIME ? 1 : 2;
            coals[i] = 0;
            if (coalCount() == 0) burning = false;
            return result;
        }
        return 0;
    }

    public boolean ignite() {
        if (burning || water <= 0 || tobacco <= 0 || coalCount() == 0) return false;
        burning = true;
        return true;
    }

    public void tickSecond() {
        purgeCooldown = Math.max(0, purgeCooldown - 20);
        if (burning) {
            for (int i = 0; i < 3; i++) coals[i] = Math.max(0, coals[i] - 20);
            if (coalCount() == 0) burning = false;
        }
        int target = burning ? switch (coalCount()) { case 1 -> 45; case 2 -> 72; default -> 98; } : 0;
        heat += Integer.compare(target, heat) * Math.min(Math.abs(target - heat), burning ? 2 : 3);
        // An overheated unattended bowl slowly chars instead of lasting forever.
        if (heat > 85 && tobacco > 0) tobacco--;
    }

    public String problem() {
        if (water < 2) return "water";
        if (tobacco <= 0) return "tobacco";
        if (heat < 30) return burning ? "warming" : "coal";
        return "";
    }

    /** Atomic per-puff withdrawal from the shared bowl. Zero means the puff cannot finish. */
    public int puff(int heldTicks) {
        if (!problem().isEmpty() || heldTicks < 10) return 0;
        int units = Math.clamp(heldTicks / 20, 1, 5);
        units = Math.min(units, Math.min(tobacco, water / 2));
        tobacco -= units;
        water -= units * 2;
        heat = Math.min(100, heat + 1);
        return units;
    }

    public boolean purge() {
        if (water < 10 || heat <= 0 || purgeCooldown > 0) return false;
        water -= 10;
        heat = Math.max(0, heat - 15);
        purgeCooldown = 40;
        return true;
    }

    public boolean clean() {
        if (burning || heat > 15) return false;
        water = 0;
        tobacco = 0;
        flavor = "none";
        return true;
    }
}
