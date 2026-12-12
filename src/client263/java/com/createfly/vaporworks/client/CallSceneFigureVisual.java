package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.HandsetAvatarState;
import com.createfly.vaporworks.clientonly.CallHandsetVisual;
import com.mojang.math.Transformation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemDisplayEntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.core.Rotations;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

record CallSceneFigureVisual(boolean handset, boolean invisible, Direction bed, Flight flight,
                             Map<Integer, CallSceneItem> equipment, Decoration decoration, Stand stand,
                             DyeColor cushion, CallScenePlayerAction action) {
    static final CallSceneFigureVisual EMPTY = new CallSceneFigureVisual(false, false, null, null, Map.of(), null, null, null, null);

    sealed interface Decoration permits Frame, ItemDisplay {}
    record Frame(CallSceneItem item, Direction direction, int rotation) implements Decoration {}
    record ItemDisplay(CallSceneItem item, ItemDisplayContext context, Display.BillboardConstraints billboard,
                       Transformation transform, int brightness) implements Decoration {}
    record Flight(int ticks, float wingX, float wingY, float wingZ) {}
    record Stand(boolean small, boolean arms, boolean base, boolean marker, List<Rotations> pose) {}

    static boolean visible(Entity entity, Player viewer) {
        return !entity.isInvisibleTo(viewer)
                || entity instanceof ItemFrame frame && !frame.getItem().isEmpty()
                || entity instanceof ArmorStand
                || entity instanceof Display.ItemDisplay;
    }

    static CallSceneFigureVisual capture(Entity entity, Map<Integer, CallSceneItem> equipment) {
        var living = entity instanceof LivingEntity l ? l : null;
        Decoration decoration = null;
        if (entity instanceof ItemFrame frame) {
            decoration = new Frame(CallSceneItem.capture(frame.getItem()), frame.getDirection(), frame.getRotation());
        } else if (entity instanceof Display.ItemDisplay display && display.itemRenderState() != null
                && display.renderState() != null) {
            var item = display.itemRenderState();
            var state = display.renderState();
            decoration = new ItemDisplay(CallSceneItem.capture(item.itemStack()), item.itemTransform(),
                    state.billboardConstraints(), state.transformation().get(display.calculateInterpolationProgress(1)),
                    state.brightnessOverride());
        }
        Stand stand = entity instanceof ArmorStand armor ? new Stand(armor.isSmall(), armor.showArms(),
                armor.showBasePlate(), armor.isMarker(), List.of(armor.getHeadPose(), armor.getBodyPose(),
                armor.getLeftArmPose(), armor.getRightArmPose(), armor.getLeftLegPose(), armor.getRightLegPose())) : null;
        Flight flight = null;
        if (living != null && CallWorldCamera.gliding(living)) {
            var wings = living.elytraAnimationState;
            flight = new Flight(Math.clamp(living.getFallFlyingTicks(), 6, 255),
                    wings.getRotX(1), wings.getRotY(1), wings.getRotZ(1));
        }
        return new CallSceneFigureVisual(entity instanceof Player player && PhoneCallView.holdingHandset(player),
                entity.isInvisible(), living == null ? null : living.getBedOrientation(),
                flight,
                Map.copyOf(equipment), decoration, stand,
                entity instanceof Cushion seat ? seat.getColor() : null,
                entity instanceof Player player ? CallScenePlayerAction.capture(player) : null);
    }

    void apply(Minecraft mc, Entity model, EntityRenderState state, org.joml.Quaternionf camera) {
        if (state instanceof AvatarRenderState avatar) {
            if (handset && model instanceof Player player) {
                var phone = (HandsetAvatarState) avatar;
                phone.vaporworks$setHandset(true);
                phone.vaporworks$setHandsetModel(PhoneCallView.handset(player),
                        CallHandsetVisual.extensionFor(player), CallHandsetVisual.unfoldedFor(player));
            }
            if (flight != null || CallWorldCamera.gliding(model)) {
                avatar.isFallFlying = true;
                avatar.pose = Pose.FALL_FLYING;
                avatar.fallFlyingTimeInTicks = flight != null ? Math.max(6, flight.ticks) : 6;
            }
            if (flight != null) {
                avatar.elytraRotX = flight.wingX;
                avatar.elytraRotY = flight.wingY;
                avatar.elytraRotZ = flight.wingZ;
                Vec3 velocity = model.getDeltaMovement();
                if (velocity.horizontalDistanceSqr() > 0.0001) {
                    var forward = Vec3.directionFromRotation(0, model.getYRot());
                    double facing = forward.dot(velocity) / velocity.horizontalDistance();
                    avatar.shouldApplyFlyingYRot = true;
                    avatar.flyingYRot = (float) Math.copySign(Math.acos(Math.clamp(facing, -1, 1)),
                            velocity.x * forward.z - velocity.z * forward.x);
                }
            }
        }
        if (bed != null && state instanceof LivingEntityRenderState living && living.pose == Pose.SLEEPING) {
            living.bedOrientation = bed;
        }
        if (state instanceof ItemDisplayEntityRenderState display && decoration instanceof ItemDisplay item) {
            display.renderState = new Display.RenderState(Display.GenericInterpolator.constant(item.transform),
                    item.billboard, item.brightness, Display.FloatInterpolator.constant(0),
                    Display.FloatInterpolator.constant(1), -1);
            var view = camera.transform(new Vector3f(0, 0, -1));
            display.cameraYRot = (float) Math.toDegrees(Math.atan2(-view.x, view.z));
            display.cameraXRot = (float) Math.toDegrees(Math.asin(Math.clamp(-view.y, -1, 1)));
            mc.getItemModelResolver().updateForNonLiving(display.item, item.item.stack(), item.context, model);
        }
        if (state instanceof ArmorStandRenderState armor && stand != null) {
            armor.isSmall = stand.small;
            armor.isMarker = stand.marker;
            armor.showArms = stand.arms;
            armor.showBasePlate = stand.base;
            armor.headPose = stand.pose.get(0);
            armor.bodyPose = stand.pose.get(1);
            armor.leftArmPose = stand.pose.get(2);
            armor.rightArmPose = stand.pose.get(3);
            armor.leftLegPose = stand.pose.get(4);
            armor.rightLegPose = stand.pose.get(5);
        }
    }

    void write(DataOutputStream out, boolean actions) throws IOException {
        out.writeByte((handset ? 1 : 0) | (invisible ? 2 : 0) | (bed != null ? 4 : 0)
                | (flight != null ? 8 : 0) | (decoration instanceof Frame ? 16 : 0)
                | (decoration instanceof ItemDisplay ? 32 : 0) | (stand != null ? 64 : 0));
        if (bed != null) out.writeByte(bed.get3DDataValue());
        if (flight != null) {
            out.writeByte(flight.ticks);
            out.writeFloat(flight.wingX);
            out.writeFloat(flight.wingY);
            out.writeFloat(flight.wingZ);
        }
        out.writeByte(equipment.size());
        for (var entry : equipment.entrySet()) {
            out.writeByte(entry.getKey());
            entry.getValue().write(out);
        }
        if (decoration instanceof Frame frame) {
            frame.item.write(out);
            out.writeByte(frame.direction.get3DDataValue());
            out.writeByte(frame.rotation);
        }
        if (decoration instanceof ItemDisplay display) {
            display.item.write(out);
            out.writeByte(display.context.getId());
            out.writeByte(display.billboard.ordinal());
            out.writeInt(display.brightness);
            for (float value : display.transform.getMatrix().get(new float[16])) out.writeFloat(value);
        }
        if (stand != null) {
            out.writeByte((stand.small ? 1 : 0) | (stand.arms ? 2 : 0) | (stand.base ? 4 : 0) | (stand.marker ? 8 : 0));
            for (var rotation : stand.pose) {
                out.writeFloat(rotation.x());
                out.writeFloat(rotation.y());
                out.writeFloat(rotation.z());
            }
        }
        if (actions) {
            out.writeByte((cushion != null ? 1 : 0) | (action != null ? 2 : 0));
            if (cushion != null) out.writeByte(cushion.getId());
            if (action != null) action.write(out);
        }
    }

    static CallSceneFigureVisual read(DataInputStream in, int slots, boolean actions) throws IOException {
        int flags = in.readUnsignedByte();
        var bed = (flags & 4) == 0 ? null : Direction.from3DDataValue(in.readUnsignedByte());
        Flight flight = (flags & 8) == 0 ? null
                : new Flight(in.readUnsignedByte(), readFloat(in, 7), readFloat(in, 7), readFloat(in, 7));
        int count = in.readUnsignedByte();
        if (count > slots) throw new IOException("Phone scene equipped models");
        var equipment = new HashMap<Integer, CallSceneItem>();
        for (int i = 0; i < count; i++) {
            int slot = in.readUnsignedByte();
            if (slot >= slots || equipment.put(slot, CallSceneItem.read(in)) != null)
                throw new IOException("Phone scene equipment slot");
        }
        Decoration decoration = null;
        if ((flags & 16) != 0) {
            decoration = new Frame(CallSceneItem.read(in), Direction.from3DDataValue(in.readUnsignedByte()),
                    in.readUnsignedByte() & 7);
        } else if ((flags & 32) != 0) {
            var item = CallSceneItem.read(in);
            var context = ItemDisplayContext.BY_ID.apply(in.readUnsignedByte());
            var billboard = Display.BillboardConstraints.BY_ID.apply(in.readUnsignedByte());
            int brightness = in.readInt();
            var matrix = new float[16];
            for (int i = 0; i < matrix.length; i++) matrix[i] = readFloat(in, 256);
            decoration = new ItemDisplay(item, context, billboard, new Transformation(new Matrix4f().set(matrix)), brightness);
        }
        Stand stand = null;
        if ((flags & 64) != 0) {
            int variants = in.readUnsignedByte();
            var pose = new ArrayList<Rotations>(6);
            for (int i = 0; i < 6; i++) {
                pose.add(new Rotations(readFloat(in, 360), readFloat(in, 360), readFloat(in, 360)));
            }
            stand = new Stand((variants & 1) != 0, (variants & 2) != 0, (variants & 4) != 0,
                    (variants & 8) != 0, List.copyOf(pose));
        }
        int extra = actions ? in.readUnsignedByte() : 0;
        var cushion = (extra & 1) == 0 ? null : DyeColor.byId(in.readUnsignedByte());
        var action = (extra & 2) == 0 ? null : CallScenePlayerAction.read(in);
        return new CallSceneFigureVisual((flags & 1) != 0, (flags & 2) != 0, bed, flight,
                Map.copyOf(equipment), decoration, stand, cushion, action);
    }

    private static float readFloat(DataInputStream in, float bound) throws IOException {
        float value = in.readFloat();
        if (!Float.isFinite(value) || Math.abs(value) > bound) throw new IOException("Phone scene transform");
        return value;
    }
}
