package com.createfly.vaporworks;

/** Boundary and shared-resource regression checks, without a game client. */
public final class HookahSessionTest {
    private static int checks;

    public static void main(String[] args) {
        HookahSession bowl = new HookahSession();
        check(!bowl.ignite(), "An empty hookah cannot ignite");
        check(bowl.puff(100) == 0, "An empty bowl cannot produce a puff");
        check(bowl.fillWater() && !bowl.fillWater(), "A full base cannot consume another water bucket");
        check(bowl.fillBowl("mint") && !bowl.fillBowl("berry"), "A loaded bowl cannot swallow a second flavor");
        check(bowl.addCoal() && bowl.addCoal() && bowl.addCoal() && !bowl.addCoal(), "At most three coals");
        check(bowl.removeCoal() == 1 && bowl.coalCount() == 2, "Fresh unlit coals can be recovered");
        check(bowl.ignite() && !bowl.ignite(), "Relighting cannot reset burning fuel");
        for (int i = 0; i < 14; i++) bowl.tickSecond();
        check(bowl.heat() == 28 && bowl.puff(100) == 0, "No smoke before the warm-up boundary");
        bowl.tickSecond();
        check(bowl.heat() == 30 && bowl.problem().isEmpty(), "Warm-up completes after fifteen seconds");
        int water = bowl.water(), tobacco = bowl.tobacco();
        check(bowl.puff(9) == 0 && bowl.water() == water && bowl.tobacco() == tobacco, "Aborted draws consume nothing");
        check(bowl.puff(100) == 5 && bowl.water() == water - 10 && bowl.tobacco() == tobacco - 5, "Long puff consumes shared supplies");
        check(bowl.puff(20) == 1 && bowl.tobacco() == tobacco - 6, "Another player's puff consumes the same bowl");
        check(!bowl.clean() && !bowl.fillBowl("berry"), "A burning bowl cannot be cleaned or repacked");
        check(bowl.removeCoal() == 2, "Used coals become ash instead of fresh fuel");
        check(bowl.coal(0) == HookahSession.COAL_LIFETIME - 300, "Fuel burns in world time");
        for (int i = 0; i < 60; i++) bowl.tickSecond();
        check(bowl.heat() == 45, "One coal stabilizes at low heat");
        check(bowl.addCoal() && bowl.addCoal(), "Additional coals occupy empty slots");
        for (int i = 0; i < 40; i++) bowl.tickSecond();
        check(bowl.heat() == 98 && bowl.tobacco() < tobacco - 6, "Three coals overheat and char the bowl");
        int before = bowl.heat();
        check(bowl.purge() && bowl.heat() == before - 15 && !bowl.purge(), "Purge cools the bowl and has a cooldown");
        bowl.tickSecond(); bowl.tickSecond();
        check(bowl.purge(), "Purge becomes available after two seconds");

        HookahSession resumed = new HookahSession();
        resumed.restore(bowl.water(), bowl.tobacco(), bowl.heat(), bowl.flavor(), bowl.burning(),
            new int[]{bowl.coal(0), bowl.coal(1), bowl.coal(2)});
        bowl.tickSecond(); resumed.tickSecond();
        check(resumed.coal(0) == bowl.coal(0) && resumed.heat() == bowl.heat()
            && resumed.water() == bowl.water() && resumed.tobacco() == bowl.tobacco(), "Save/reload preserves simulation progress");
        while (resumed.coalCount() > 0) resumed.removeCoal();
        for (int i = 0; i < 40; i++) resumed.tickSecond();
        check(resumed.heat() == 0 && resumed.clean() && resumed.water() == 0 && resumed.tobacco() == 0,
            "Extinguished hookah cools and can be cleaned");
        check(resumed.fillWater() && resumed.fillBowl("berry") && resumed.addCoal() && resumed.ignite(), "Clean bowl can start a new flavor");

        HookahSession lastPuff = new HookahSession();
        lastPuff.restore(2, 1, 45, "mint", true, new int[]{100, 0, 0});
        check(lastPuff.puff(100) == 1 && lastPuff.puff(100) == 0
            && lastPuff.water() == 0 && lastPuff.tobacco() == 0, "Concurrent finish requests cannot duplicate the last puff");
        HookahSession expired = new HookahSession();
        expired.restore(1000, 180, 45, "mint", true, new int[]{20, 0, 0});
        expired.tickSecond();
        check(!expired.burning() && expired.coalCount() == 0 && expired.heat() == 42, "Expired coal stops heating immediately");
        expired.restore(-20, 999, 1000, "mint", true, new int[]{-10, 99999, 1});
        check(expired.water() == 0 && expired.tobacco() == 180 && expired.heat() == 100
            && expired.coal(0) == 0 && expired.coal(1) == HookahSession.COAL_LIFETIME, "Malformed stored counters are clamped");
        System.out.println("Hookah session: " + checks + " checks passed");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
