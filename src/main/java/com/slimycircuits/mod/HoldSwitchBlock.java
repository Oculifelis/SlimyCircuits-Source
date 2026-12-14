package com.slimycircuits.mod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Hold Switch: signal in at the back, step clock on top, outputs front, left, right and bottom. */
public class HoldSwitchBlock extends BaseEntityBlock {
    // Drops itself in code: Forge 1.20.1 loot tables cannot be switched off with the full-block group.
    @Override
    public java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        Float radius = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.EXPLOSION_RADIUS);
        if (radius != null && radius > 0F && params.getLevel().random.nextFloat() > 1.0F / radius) return java.util.List.of();
        return java.util.List.of(new net.minecraft.world.item.ItemStack(this));
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Live output shown on the model (0 front, 1 left, 2 right, 3 bottom), and whether input and clock are on. */
    public static final IntegerProperty ACTIVE = IntegerProperty.create("active", 0, 3);
    public static final BooleanProperty INPUT = BooleanProperty.create("input"), CLOCK = BooleanProperty.create("clock");

    public HoldSwitchBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, 0).setValue(INPUT, false).setValue(CLOCK, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE, INPUT, CLOCK);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Output index toward a side, or -1: 0 front, 1 left, 2 right, 3 bottom. */
    public static int outputToward(BlockState state, Direction side) {
        Direction front = state.getValue(FACING);
        if (side == front) return 0;
        if (side == front.getCounterClockWise()) return 1;
        if (side == front.getClockWise()) return 2;
        if (side == Direction.DOWN) return 3;
        return -1;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HoldSwitchEntity(pos, state);
    }

    /**
     * No per-tick update: the block looks at its inputs one tick after a neighbour changes, the same delay the
     * old every-tick check had.
     */
    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide && old.getBlock() != this) level.scheduleTick(pos, this, 1);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 1);
    }

    @Override
    public void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof HoldSwitchEntity be)) return;
        be.serverTick(state);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        if (!(level.getBlockEntity(pos) instanceof HoldSwitchEntity be)) return 0;
        return be.state.level(outputToward(state, dir.getOpposite()));
    }

    @Override
    public int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        return getSignal(state, level, pos, dir);
    }
}
