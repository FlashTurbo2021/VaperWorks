package com.createfly.vaporworks;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.resources.Identifier;

/** The slowdown belongs to this named effect; it never removes unrelated potion effects. */
public final class WithdrawalEffect extends MobEffect {
    public WithdrawalEffect() {
        super(MobEffectCategory.HARMFUL, 0x9A876B);
        addAttributeModifier(Attributes.MOVEMENT_SPEED,
            Identifier.fromNamespaceAndPath(Vaporworks.ID, "withdrawal_speed"), -0.15,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}
