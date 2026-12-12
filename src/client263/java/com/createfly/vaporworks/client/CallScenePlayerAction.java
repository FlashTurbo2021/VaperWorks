package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientSmoke;
import com.createfly.vaporworks.clientonly.HandsetAvatarState;
import com.createfly.vaporworks.clientonly.mixin.CallSceneItemUseAccessor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity.SwingDescription;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.SwingAnimation;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

record CallScenePlayerAction(boolean seated, HumanoidArm mainArm, InteractionHand using, int useTicks,
                             InteractionHand drawing, int drawTicks, int swingSequence, SwingDescription swing) {
    static CallScenePlayerAction capture(Player player) {
        boolean using = player.isUsingItem();
        var uuid = player.getUUID();
        boolean drawing = ClientSmoke.drawing(uuid);
        int sequence = PhoneCallView.swingSequence(player);
        return new CallScenePlayerAction(player.isPassenger(), player.getMainArm(),
                using ? player.getUsedItemHand() : null, player.getTicksUsingItem(),
                drawing ? ClientSmoke.hand(uuid) : null, drawing ? ClientSmoke.ticks(uuid) : 0,
                sequence, PhoneCallView.latestSwing());
    }

    void prepare(Player player, float ageTicks) {
        player.setMainArm(mainArm);
        var access = (CallSceneItemUseAccessor) player;
        var stack = using == null ? net.minecraft.world.item.ItemStack.EMPTY : player.getItemInHand(using);
        int duration = stack.getUseDuration(player);
        // Vanilla model properties read the active stack by identity and its elapsed use time.
        access.vaporworks$setUseFlag(2, using == InteractionHand.OFF_HAND);
        access.vaporworks$setUseFlag(1, duration > 0);
        access.vaporworks$setUseItem(stack);
        access.vaporworks$setUseRemaining(duration > 0 ? Math.max(1, duration - useTicks - (int) ageTicks) : 0);
    }

    void apply(AvatarRenderState state, float ageTicks, float swingProgress) {
        state.isPassenger = seated;
        ((HandsetAvatarState) state).vaporworks$setDraw(drawing, Math.min(80, drawTicks + ageTicks));
        if (swing != null && swingProgress < 1) {
            state.currentSwing = swing;
            state.swingAnimation = swingProgress;
        }
    }

    void write(DataOutputStream out) throws IOException {
        int flags = (seated ? 1 : 0) | (mainArm == HumanoidArm.LEFT ? 2 : 0)
                | handBits(using) << 2 | handBits(drawing) << 4 | (swing != null ? 64 : 0);
        out.writeByte(flags);
        if (using != null) out.writeShort(Math.clamp(useTicks, 0, 65535));
        if (drawing != null) out.writeByte(Math.clamp(drawTicks, 0, 80));
        if (swing != null) {
            out.writeInt(swingSequence);
            out.writeByte(handBits(swing.hand()) | swing.animation().type().ordinal() << 2);
            out.writeByte(Math.clamp(swing.durationTicks(), 1, 255));
        }
    }

    static CallScenePlayerAction read(DataInputStream in) throws IOException {
        int flags = in.readUnsignedByte();
        var using = readHand(flags >> 2 & 3);
        var drawing = readHand(flags >> 4 & 3);
        int useTicks = using == null ? 0 : in.readUnsignedShort();
        int drawTicks = drawing == null ? 0 : Math.min(80, in.readUnsignedByte());
        SwingDescription swing = null;
        int sequence = 0;
        if ((flags & 64) != 0) {
            sequence = in.readInt();
            int style = in.readUnsignedByte();
            var hand = readHand(style & 3);
            int type = style >> 2;
            int duration = in.readUnsignedByte();
            var types = SwingAnimationType.values();
            if (hand == null || type >= types.length || duration == 0) throw new IOException("Phone scene swing");
            swing = new SwingDescription(hand, new SwingAnimation(types[type], duration), duration);
        }
        return new CallScenePlayerAction((flags & 1) != 0, (flags & 2) != 0 ? HumanoidArm.LEFT : HumanoidArm.RIGHT,
                using, useTicks, drawing, drawTicks, sequence, swing);
    }

    private static int handBits(InteractionHand hand) {
        return hand == null ? 0 : hand == InteractionHand.MAIN_HAND ? 1 : 2;
    }

    private static InteractionHand readHand(int bits) throws IOException {
        return switch (bits) {
            case 0 -> null;
            case 1 -> InteractionHand.MAIN_HAND;
            case 2 -> InteractionHand.OFF_HAND;
            default -> throw new IOException("Phone scene hand");
        };
    }
}
