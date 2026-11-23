package com.createfly.vaporworks.effects;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Cosmetic use is intercepted before vanilla can send an interaction to the server. */
public final class ClientUse {
    private static ItemStack empty_vessel = ItemStack.EMPTY;
    private static String loaded;
    private static long litUntil, cooldown;
    private static InteractionHand drawHand;
    private static int drawTicks;
    private static boolean waitForRelease;
    public static boolean isDrawing(ItemStack stack) { return drawHand != null && stack == empty_vessel; }
    public static String visualId(ItemStack stack, String original) {
        return stack == empty_vessel ? (loaded == null ? "empty_vessel" : loaded) : original;
    }
    public static boolean intercept(Minecraft client) {
        if (client.player == null || client.level == null || client.player.isSpectator()) return false;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = client.player.getItemInHand(hand);
            String id = RenamedItems.id(stack);
            if (id == null) continue;
            if (client.gui.screen() != null || client.isPaused() || waitForRelease || drawHand != null
                    || VisualEffectsClient.state.ticks < cooldown) return true;
            if ((id.equals("empty_vessel") || id.startsWith("charged_vessel"))) useVessel(client, stack, id, hand);
            else {
                if (id.equals("recovery_kit") && !RecoveryRules.accepts(stack)) {
                    message(client, "message.vaporfx.recovery_failed");
                    waitForRelease = true;
                    return true;
                }
                apply(id);
                sound(client, id.equals("recovery_kit") ? SoundEvents.GENERIC_DRINK.value() : SoundEvents.GENERIC_EAT.value(), .7f, 1.1f);
                client.player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
                cooldown = VisualEffectsClient.state.ticks + 40;
                waitForRelease = true;
            }
            return true;
        }
        return false;
    }
    private static void useVessel(Minecraft client, ItemStack stack, String id, InteractionHand hand) {
        if (empty_vessel != stack) { empty_vessel = stack; loaded = id.equals("empty_vessel") ? null : id; litUntil = 0; }
        ItemStack other = client.player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (loaded == null) {
            String mix = RenamedItems.id(other);
            loaded = mix == null ? null : switch (mix) {
                case "material_d", "material_f" -> "charged_vessel";
                case "material_e" -> "charged_vessel_c";
                case "material_c" -> "charged_vessel_d";
                case "material_b", "material_a" -> "charged_vessel_b";
                default -> null;
            };
            message(client, loaded == null ? "message.vaporfx.need_mix" : "message.vaporfx.loaded");
            waitForRelease = true;
            return;
        }
        if (VisualEffectsClient.state.ticks >= litUntil) {
            if (!other.is(Items.FLINT_AND_STEEL) && !other.is(Items.FIRE_CHARGE)) {
                message(client, "message.vaporfx.need_lighter"); waitForRelease = true; return;
            }
            litUntil = VisualEffectsClient.state.ticks + 600;
            sound(client, SoundEvents.FLINTANDSTEEL_USE, .8f, 1.15f);
            smoke(client, 6, false);
            // Lighting and drawing belong to the same held click. Previously the
            // lighting click only emitted smoke, even when held for a full draw.
        }
        drawHand = hand; drawTicks = 0;
        VisualSync.send("start", loaded, 0);
        client.player.startUsingItem(hand);
    }
    public static void tick(Minecraft client) {
        if (!client.options.keyUse.isDown()) waitForRelease = false;
        if (!empty_vessel.isEmpty() && client.player.getMainHandItem() != empty_vessel && client.player.getOffhandItem() != empty_vessel) {
            reset(client); return;
        }
        if (drawHand != null) {
            if (!client.options.keyUse.isDown() || client.gui.screen() != null || client.player.getItemInHand(drawHand) != empty_vessel
                    || !client.player.isAlive() || client.player.isSpectator()) { release(client); return; }
            if (!client.player.isUsingItem()) client.player.startUsingItem(drawHand);
            drawTicks++;
            if (drawTicks % 5 == 0) {
                var p = client.player;
                for (int i = 0; i < 5; i++) client.level.addParticle(ParticleTypes.BUBBLE,
                    p.getX(), p.getEyeY() - .3, p.getZ(), 0, .02, 0);
                sound(client, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, .35f, .8f);
            }
            if (drawTicks >= 60) release(client);
        }
        if (loaded != null && VisualEffectsClient.state.ticks < litUntil && VisualEffectsClient.state.ticks % 12 == 0)
            smoke(client, 1, false);
    }
    public static boolean release(Minecraft client) {
        if (drawHand == null) return false;
        boolean complete = drawTicks >= 24 && client.player != null && client.player.isAlive() && !client.player.isSpectator()
            && client.player.getItemInHand(drawHand) == empty_vessel && VisualEffectsClient.state.ticks < litUntil;
        VisualSync.send(complete ? "end" : "cancel", loaded, drawTicks);
        drawHand = null;
        if (client.player != null) client.player.stopUsingItem();
        if (complete) {
            apply(loaded, drawTicks, 24, 60);
            smoke(client, 12, true);
            sound(client, SoundEvents.PLAYER_BREATH, .5f, .85f);
            // Keep the real renamed bottle untouched; the local bowl is now empty.
            loaded = null; litUntil = 0;
            cooldown = VisualEffectsClient.state.ticks + 40;
            waitForRelease = true;
        }
        drawTicks = 0;
        return true;
    }
    public static void reset(Minecraft client) {
        if (drawHand != null) VisualSync.send("cancel", loaded, 0);
        if (drawHand != null && client.player != null) client.player.stopUsingItem();
        empty_vessel = ItemStack.EMPTY; loaded = null; litUntil = 0; cooldown = 0; drawHand = null; drawTicks = 0; waitForRelease = false;
    }
    public static void applyRolledCigarette() { applyRolledCigarette(12); }
    public static void applyRolledCigarette(int ticks) { apply("charged_vessel", ticks, 12, 80); }
    private static void apply(String id) { apply(id, 0, 0, 1); }
    private static void apply(String id, int heldTicks, int minimum, int maximum) {
        var state = VisualEffectsClient.state;
        switch (id) {
            case "material_a" -> state.consumeDraw(0, 10, 1200, heldTicks, minimum, maximum);
            case "material_b", "charged_vessel_b" -> state.consumeDraw(0, 15, 1800, heldTicks, minimum, maximum);
            case "material_d", "material_f" -> state.consumeDraw(1, 8, 900, heldTicks, minimum, maximum);
            case "material_e", "charged_vessel", "charged_vessel_c" -> state.consumeDraw(1, 13, 1500, heldTicks, minimum, maximum);
            case "material_c", "charged_vessel_d" -> state.consumeDraw(2, 12, 1100, heldTicks, minimum, maximum);
            case "recovery_kit" -> {
                long ticks = state.ticks;
                VisualEffectsClient.state = new VisualState();
                VisualEffectsClient.state.ticks = ticks;
                cooldown = 0;
                message(Minecraft.getInstance(), "message.vaporfx.recovered");
            }
            default -> { return; }
        }
        VisualEffectsClient.save();
    }
    private static void message(Minecraft client, String key) { client.gui.hud.setOverlayMessage(Component.translatable(key), true); }
    private static void sound(Minecraft client, SoundEvent sound, float volume, float pitch) {
        var p = client.player;
        client.level.playLocalSound(p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
    }
    private static int smokeColor() {
        return switch (loaded == null ? "" : loaded) {
            case "charged_vessel_c" -> 0xD482AD;
            case "charged_vessel_d" -> 0xAE82DC;
            case "charged_vessel_b" -> 0x71BCE8;
            default -> 0x9ABD86;
        };
    }
    private static void smoke(Minecraft client, int count, boolean exhale) {
        if (exhale ? VaporworksCompat.exhale(client, smokeColor(), "charged_vessel_d".equals(loaded) ? 1.6f : 1.35f, drawTicks)
                : VaporworksCompat.heatedSmoke(client, smokeColor(), count)) return;
        var p = client.player; var look = p.getLookAngle();
        for (int i = 0; i < count; i++) {
            double jitter = (java.util.concurrent.ThreadLocalRandom.current().nextDouble() - .5) * .12;
            client.level.addParticle(exhale ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.SMOKE,
                p.getX() + look.x * .42 + jitter, p.getEyeY() - (exhale ? .1 : .38), p.getZ() + look.z * .42 + jitter,
                look.x * (exhale ? .035 : .005), .015, look.z * (exhale ? .035 : .005));
        }
    }
}
