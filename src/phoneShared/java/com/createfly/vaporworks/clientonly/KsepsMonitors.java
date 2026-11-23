package com.createfly.vaporworks.clientonly;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Frame-only Windows desktops. KSEPSP supplies the item models in the world. */
public final class KsepsMonitors {
    private static final LaptopDevices.Profile MONITOR = new LaptopDevices.Profile(
            "kseps_monitor", "Монитор", "KSEPSP", "samsung", 0x0067c0, false, false, "monitor", true);
    public static final LaptopDevices.Profile OLD_MONITOR = new LaptopDevices.Profile(
            "kseps_old_monitor", "Старый монитор", "KSEPSP", "samsung", 0x486e87, false, false, "monitor_old", true);

    private KsepsMonitors() {}

    public static LaptopDevices.Profile profile(ItemStack stack) {
        if (!stack.is(Items.IRON_INGOT)) return null;
        var name = stack.get(DataComponents.CUSTOM_NAME);
        if (name == null) return null;
        return switch (name.getString()) {
            case "Monitor", "Монитор", "Monitor With Keyboard", "Монитор с клавиатурой" -> MONITOR;
            case "Old Monitor", "Старый монитор", "Old Monitor With Keyboard", "Старый монитор с клавиатурой" -> OLD_MONITOR;
            default -> null;
        };
    }
}
