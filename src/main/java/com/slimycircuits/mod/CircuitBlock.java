package com.slimycircuits.mod;

import com.mojang.serialization.MapCodec;
import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CircuitBlock extends BaseEntityBlock {
    public static final MapCodec<CircuitBlock> CODEC = simpleCodec(CircuitBlock::new);

    public CircuitBlock(Properties props) {
        super(props.lightLevel(st -> st.getValue(CircuitBE.LIGHT)));
        registerDefaultState(stateDefinition.any().setValue(CircuitBE.TICKING, true).setValue(CircuitBE.LIGHT, 0));
        Circuits.BLOCK = this;
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CircuitBE.TICKING, CircuitBE.LIGHT);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return level.getBlockEntity(pos) instanceof CircuitBE be ? Interact.shapeFor(be, ctx) : Shapes.create(Interact.plate(0));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return level.getBlockEntity(pos) instanceof CircuitBE be ? Interact.collision(be) : Shapes.empty();
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext ctx) {
        BlockEntity be = ctx.getLevel().getBlockEntity(ctx.getClickedPos());
        if (be instanceof CircuitBE c && Interact.covered(c)) return false;
        if (!super.canBeReplaced(state, ctx)) return false;
        Interact.creativeClear(ctx.getLevel(), ctx.getClickedPos(), ctx.getPlayer());
        return true;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        Interact.creativeClear(level, pos, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // A solve put off because it came too deep inside other updates, or a light change held back by the debounce.
        Net.solveAround(level, pos);
        if (level.getBlockEntity(pos) instanceof CircuitBE be) be.updateTicking();
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CircuitEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        // Plain paste never needs the per-tick update; see CircuitBE.TICKING.
        if (!state.getValue(CircuitBE.TICKING)) return null;
        return createTickerHelper(type, SlimyCircuits.CIRCUIT_BE.get(), (l, p, s, be) -> be.serverTick());
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return false;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        if (!(level.getBlockEntity(pos) instanceof CircuitBE be)) return 0;
        Direction s = dir.getOpposite();
        boolean asker = level.getBlockState(pos.relative(s)).getBlock() == this;
        return Circuits.emission(be, s, asker, false);
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        if (!(level.getBlockEntity(pos) instanceof CircuitBE be)) return 0;
        Direction s = dir.getOpposite();
        boolean asker = level.getBlockState(pos.relative(s)).getBlock() == this;
        return Circuits.emission(be, s, asker, true);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && old.getBlock() != this) Net.solveAround(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level.isClientSide) return;
        if (!Interact.checkSupport(level, pos) && level.getBlockState(pos).getBlock() == this) Net.solveAround(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (state.getBlock() != newState.getBlock()) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof CircuitBE be) Interact.dropAll(level, pos, be);
            super.onRemove(state, level, pos, newState, moving);
            if (!level.isClientSide) Interact.afterRemoved(level, pos);
        } else {
            super.onRemove(state, level, pos, newState, moving);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof CircuitItem) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        Vec3 eye = player.getEyePosition();
        Vec3 reach = eye.add(player.getLookAngle().scale(6));
        if (Interact.wantsItem(level, pos, eye, reach, stack)) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            return Interact.useItem(level, player, pos, eye, reach, stack) ? ItemInteractionResult.CONSUME : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.getItem() instanceof BlockItem bi && Interact.acceptsCover(bi.getBlock())) {
            // Already covered: let the slab act as a normal item instead of eating the click.
            if (level.getBlockEntity(pos) instanceof CircuitBE c && Interact.covered(c)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            String name = BuiltInRegistries.BLOCK.getKey(bi.getBlock()).toString();
            if (Interact.setCover(level, pos, name)) {
                if (!player.isCreative()) stack.shrink(1);
                return ItemInteractionResult.CONSUME;
            }
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getLookAngle().scale(6));
        return Interact.use(level, player, pos, from, to) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }
}
