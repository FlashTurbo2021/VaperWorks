package com.createfly.vaporworks.clientonly;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Frame-only Windows desktops, including the names used by KSEPSP. */
public final class KsepsMonitors {
    private static final LaptopDevices.Profile MONITOR = new LaptopDevices.Profile(
            "kseps_monitor", "Монитор", "KSEPSP", "samsung", 0x0067c0, false, false, "monitor", true);
    public static final LaptopDevices.Profile OLD_MONITOR = new LaptopDevices.Profile(
            "kseps_old_monitor", "Старый монитор", "KSEPSP", "samsung", 0x486e87, false, false, "monitor_old", true);

    private KsepsMonitors() {}

    public static LaptopDevices.Profile profile(ItemStack stack) {
        String model = model(stack);
        if (model == null) return null;
        return model.startsWith("monitor_old") || model.endsWith("terminal") ? OLD_MONITOR : MONITOR;
    }

    static String model(ItemStack stack) {
        if (!stack.is(Items.IRON_INGOT)) return null;
        var name = stack.get(DataComponents.CUSTOM_NAME);
        if (name == null) return null;
        return switch (name.getString()) {
            case "Terminal", "Терминал" -> "terminal";
            case "Handmade Terminal", "Самодельный терминал" -> "handmade_terminal";
            case "Old Handmade Terminal", "Старый самодельный терминал" -> "old_handmade_terminal";
            case "Monitor", "Монитор" -> "monitor";
            case "Monitor With Keyboard", "Монитор с клавиатурой" -> "monitor_with_keyboard";
            case "Old Monitor", "Старый монитор" -> "monitor_old";
            case "Old Monitor With Keyboard", "Старый монитор с клавиатурой" -> "monitor_old_with_keyboard";
            default -> null;
        };
    }
}
