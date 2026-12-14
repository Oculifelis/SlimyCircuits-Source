package com.slimycircuits.mod;

import com.slimycircuits.core.CircuitInfo;
import com.slimycircuits.core.CircuitTimings;
import com.slimycircuits.core.MixMatrix;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Mix Block: inputs left, back and right, outputs top, front and bottom. The front face is a 3x3 grid, one cell per
 * crosspoint (columns are inputs, rows are outputs); right-clicking a cell steps its weight through the pack list.
 * Sneak-right-click with an empty hand shows the whole matrix and changes nothing.
 */
public class MixBlock extends BaseEntityBlock {
    // Drops itself in code: Forge 1.20.1 loot tables cannot be switched off with the full-block group.
    @Override
    public java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        Float radius = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.EXPLOSION_RADIUS);
        if (radius != null && radius > 0F && params.getLevel().random.nextFloat() > 1.0F / radius) return java.util.List.of();
        return java.util.List.of(new net.minecraft.world.item.ItemStack(this));
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final String[] INPUTS = {"left", "back", "right"}, OUTPUTS = {"top", "front", "bottom"};

    public MixBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Input side: 0 the left of someone facing the front, 1 the back, 2 their right. */
    public static Direction inputSide(Direction front, int input) {
        return input == 0 ? front.getClockWise() : input == 1 ? front.getOpposite() : front.getCounterClockWise();
    }

    /** Output side: 0 top, 1 front, 2 bottom. */
    public static Direction outputSide(Direction front, int output) {
        return output == 0 ? Direction.UP : output == 1 ? front : Direction.DOWN;
    }

    /** Output index toward a side, or -1. */
    public static int outputToward(BlockState state, Direction side) {
        Direction front = state.getValue(FACING);
        for (int o = 0; o < MixMatrix.SIZE; o++) if (outputSide(front, o) == side) return o;
        return -1;
    }

    /** Grid cell under a hit on the front face as {output row, input column}, or null when the hit is elsewhere. */
    public static int[] cell(Direction front, BlockPos pos, Direction face, Vec3 hit) {
        if (face != front) return null;
        Direction right = front.getCounterClockWise();
        double lx = hit.x - pos.getX() - 0.5, lz = hit.z - pos.getZ() - 0.5;
        double u = 0.5 + lx * right.getStepX() + lz * right.getStepZ();
        double v = 1 - (hit.y - pos.getY());
        int col = Math.max(0, Math.min(2, (int) Math.floor(u * 3)));
        int row = Math.max(0, Math.min(2, (int) Math.floor(v * 3)));
        return new int[] {row, col};
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        // Blocks and circuit pastes in hand place as usual instead of changing a setting.
        if (held.getItem() instanceof CircuitItem || held.getItem() instanceof BlockItem) return InteractionResult.PASS;
        if (player.isShiftKeyDown() && held.isEmpty()) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (level.getBlockEntity(pos) instanceof MixBlockEntity be) player.displayClientMessage(CircuitInfo.mixSummary(be.state), true);
            return InteractionResult.CONSUME;
        }
        int[] c = cell(state.getValue(FACING), pos, hit.getDirection(), hit.getLocation());
        if (c == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof MixBlockEntity be)) return InteractionResult.PASS;
        int w = CircuitTimings.of(level).nextMixWeight(be.state.get(c[0], c[1]));
        be.state.set(c[0], c[1], w);
        be.sync();
        be.serverTick(state);
        if (com.slimycircuits.core.Interact.ACTIONBAR.getAsBoolean()) player.displayClientMessage(Component.translatable("slimycircuits.mix.cell",
                Component.translatable("slimycircuits.mix.in." + INPUTS[c[1]]),
                Component.translatable("slimycircuits.mix.out." + OUTPUTS[c[0]]), w), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MixBlockEntity(pos, state);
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
        if (!(level.getBlockEntity(pos) instanceof MixBlockEntity be)) return;
        be.serverTick(state);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        if (!(level.getBlockEntity(pos) instanceof MixBlockEntity be)) return 0;
        return be.state.level(outputToward(state, dir.getOpposite()));
    }

    @Override
    public int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        return getSignal(state, level, pos, dir);
    }
}
