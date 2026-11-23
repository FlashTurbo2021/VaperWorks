package com.createfly.vaporworks;

final class WithdrawalTiming {
    static boolean isDue(long now, long lastUse, long delayTicks) {
        return now >= lastUse && now - lastUse >= delayTicks;
    }

    static boolean isActive(int dependence, long now, long lastUse, long delayTicks) {
        return dependence >= 20 && isDue(now, lastUse, delayTicks);
    }
}
