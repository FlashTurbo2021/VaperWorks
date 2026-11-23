package com.createfly.vaporworks;

/** Standalone boundary regression check, run by Gradle check. */
public final class WithdrawalTimingTest {
    public static void main(String[] args) {
        check(!WithdrawalTiming.isActive(100, 1200, 0, 12000), "One-minute AFK must not trigger withdrawal");
        check(!WithdrawalTiming.isActive(100, 11999, 0, 12000), "Grace period");
        check(WithdrawalTiming.isActive(20, 12000, 0, 12000), "Ten-minute boundary");
        check(!WithdrawalTiming.isActive(19, 15000, 0, 12000), "Low dependence");
        check(!WithdrawalTiming.isActive(100, 15000, 15000, 12000), "New use resets grace period");
        check(!WithdrawalTiming.isActive(100, 1000, 15000, 12000), "Clock rollback");
        check(WithdrawalTiming.isActive(20, 18000, 0, 18000), "Configured delay");
        check(!WithdrawalTiming.isDue(17999, 0, 18000), "Recovery follows configured grace period");
        System.out.println("Withdrawal timing: 8 checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
