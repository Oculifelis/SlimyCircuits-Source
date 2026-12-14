package com.slimycircuits.mod;

import com.slimycircuits.core.CircuitTimings;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Galton Gel: a pulse on the back drops a ball through peg rows and it leaves through one of five faces. The front
 * is the centre, left and right the near outputs, top and bottom the far ones. Right-click steps the peg rows. Only
 * the face the ball left through lights up: {@link #LIT} is the bin plus 3, or 0 for none.
 */
public class GaltonBlock extends BaseEntityBlock {
    // Drops itself in code: Forge 1.20.1 loot tables cannot be switched off with the full-block group.
    @Override
    public java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        Float radius = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.EXPLOSION_RADIUS);
        if (radius != null && radius > 0F && params.getLevel().random.nextFloat() > 1.0F / radius) return java.util.List.of();
        return java.util.List.of(new net.minecraft.world.item.ItemStack(this));
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty INPUT = BooleanProperty.create("input");
    public static final IntegerProperty LIT = IntegerProperty.create("lit", 0, 5);

    public GaltonBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(INPUT, false).setValue(LIT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, INPUT, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Side a bin leaves through: 0 front, -1 and 1 left and right of someone facing the front, -2 bottom, 2 top. */
    public static Direction binSide(Direction front, int bin) {
        return switch (bin) {
            case 0 -> front;
            case -1 -> front.getClockWise();
            case 1 -> front.getCounterClockWise();
            case -2 -> Direction.DOWN;
            default -> Direction.UP;
        };
    }

    /** {@link #LIT} value for a bin, or 0 when no ball is out. */
    public static int litFor(int bin) {
        return bin >= -2 && bin <= 2 ? bin + 3 : 0;
    }

    /** Bin that leaves toward {@code side}, or {@link com.slimycircuits.core.GaltonBoard#NO_BIN} for the back. */
    public static int binToward(Direction front, Direction side) {
        for (int b = -2; b <= 2; b++) if (binSide(front, b) == side) return b;
        return com.slimycircuits.core.GaltonBoard.NO_BIN;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        // Blocks and circuit pastes in hand place as usual instead of changing a setting.
        if (held.getItem() instanceof CircuitItem || held.getItem() instanceof BlockItem) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof GaltonBlockEntity be)) return InteractionResult.PASS;
        int[] rows = CircuitTimings.of(level).galtonRows;
        be.board.rowsSetting = Math.floorMod(be.board.rowsSetting + (player.isShiftKeyDown() ? -1 : 1), rows.length);
        be.sync();
        if (com.slimycircuits.core.Interact.ACTIONBAR.getAsBoolean()) player.displayClientMessage(Component.translatable("slimycircuits.galton.rows", rows[be.board.rowsSetting]), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GaltonBlockEntity(pos, state);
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
        if (!(level.getBlockEntity(pos) instanceof GaltonBlockEntity be)) return;
        be.serverTick(state);
        // While a ball is out, look again next tick so the pulse ends on time and a new edge is never missed.
        if (be.board.bin != com.slimycircuits.core.GaltonBoard.NO_BIN) level.scheduleTick(pos, this, 1);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        if (!(level.getBlockEntity(pos) instanceof GaltonBlockEntity be)) return 0;
        return be.board.level(binToward(state.getValue(FACING), dir.getOpposite()));
    }

    @Override
    public int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        return getSignal(state, level, pos, dir);
    }
}
