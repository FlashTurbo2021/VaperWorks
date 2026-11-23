package com.createfly.vaporworks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.Prediction;

public final class HookahBlock extends BaseEntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    private static final VoxelShape SHAPE = Shapes.or(Block.box(6, 0, 6, 10, 4, 10),
        Block.box(6, 4, 6.5, 10, 6, 9.5), Block.box(7, 6, 7, 9, 13.5, 9),
        Block.box(6, 13.5, 6, 10, 16, 10));

    public HookahBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(FILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(LIT, FILLED); }
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new HookahBlockEntity(pos, state); }
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, HookahContent.BLOCK_ENTITY, HookahBlockEntity::tick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HookahBlockEntity hookah) {
            var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            tag.getCompound("session").ifPresent(hookah::restoreSession);
            hookah.changed();
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                           Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof HookahBlockEntity hookah)) return InteractionResult.PASS;
        if (stack.getItem() instanceof HookahHoseItem hose) return hose.bind(level, player, stack, hookah);
        boolean supply = stack.is(Items.WATER_BUCKET) || stack.is(HookahContent.COAL)
            || stack.getItem() instanceof HookahTobaccoItem || stack.is(Items.FLINT_AND_STEEL)
            || stack.is(Items.FIRE_CHARGE) || stack.is(HookahContent.TONGS) || stack.is(Items.BUCKET);
        if (!supply) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        HookahSession bowl = hookah.session();
        String message = null;
        if (stack.is(Items.WATER_BUCKET)) {
            if (bowl.fillWater()) {
                if (!player.getAbilities().instabuild) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                message = "water_filled";
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, .6f, 1);
            } else message = "water_full";
        } else if (stack.getItem() instanceof HookahTobaccoItem tobacco) {
            if (bowl.fillBowl(tobacco.flavor())) {
                stack.consume(1, player);
                message = "bowl_filled";
            } else message = "bowl_busy";
        } else if (stack.is(HookahContent.COAL)) {
            if (bowl.addCoal()) { stack.consume(1, player); message = "coal_added"; }
            else message = "coal_full";
        } else if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
            if (bowl.ignite()) {
                if (stack.is(Items.FLINT_AND_STEEL)) stack.hurtAndBreak(1, player, hand);
                else stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, .6f, 1);
                message = "ignited";
            } else message = "ignite_failed";
        } else if (stack.is(HookahContent.TONGS)) {
            int removed = bowl.removeCoal();
            if (removed > 0) {
                ItemStack returned = new ItemStack(removed == 1 ? HookahContent.COAL : HookahContent.ASH);
                if (!player.getAbilities().instabuild && !player.addItem(returned)) player.drop(returned, false, Prediction.SERVER_ONLY);
                message = "coal_removed";
            } else message = "no_coal";
        } else if (stack.is(Items.BUCKET)) {
            message = bowl.clean() ? "cleaned" : "too_hot";
        }
        hookah.changed();
        if (player instanceof ServerPlayer serverPlayer && message != null)
            serverPlayer.sendOverlayMessage(Component.translatable("hookah.vaporworks." + message));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
            && level.getBlockEntity(pos) instanceof HookahBlockEntity hookah) {
            if (!player.isShiftKeyDown() || !hookah.purge(serverPlayer)) hookah.status(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }
}
