package ru.elytracontrol;

import net.minecraft.world.entity.player.Player;
import java.lang.reflect.Method;

/** Optional integration: without Vaporworks, retain the original global switch. */
public final class SubscriptionBridge {
    public static final int API_VERSION = 1;
    private static Method active;
    private static boolean resolved;
    public static boolean blocked(Player player) {
        if (!ElytraControl.isBlocked()) return false;
        try {
            if (!resolved) {
                resolved=true;
                active=Class.forName("com.createfly.vaporworks.ElytraSubscription").getMethod("active",Player.class);
            }
            return active==null || !Boolean.TRUE.equals(active.invoke(null,player));
        } catch (ReflectiveOperationException | LinkageError ex) { return true; }
    }
    private SubscriptionBridge() {}
}
