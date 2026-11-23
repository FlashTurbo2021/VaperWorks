package com.createfly.vaporworks;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class VaporSounds {
    public static final SoundEvent INHALE = register("inhale");
    public static final SoundEvent COUGH = register("cough");
    public static final SoundEvent EXHALE = register("exhale");

    public static final SoundEvent[] PHONE_RINGTONES = {register("phone_ring_0"),register("phone_ring_1"),register("phone_ring_2")};
    public static final SoundEvent[] PHONE_NOTIFICATIONS = {register("phone_notify_0"),register("phone_notify_1"),register("phone_notify_2")};
    public static final SoundEvent PHONE_VIBRATION = register("phone_vibration");

    private VaporSounds() {}

    private static SoundEvent register(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(Vaporworks.ID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {}
}
