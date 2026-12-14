package com.slimycircuits.checks;

import com.slimycircuits.core.CircuitInfo;
import com.slimycircuits.mod.GaltonBlock;
import com.slimycircuits.mod.GaltonBlockEntity;
import com.slimycircuits.mod.HoldSwitchBlock;
import com.slimycircuits.mod.HoldSwitchEntity;
import com.slimycircuits.mod.MixBlock;
import com.slimycircuits.mod.MixBlockEntity;
import com.slimycircuits.mod.SlimyCircuits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Full-block checks that read only block states and shared readouts, so every version runs the same code. */
public final class BlockChecks {
    private BlockChecks() {}

    /** Galton Gel lights only the face the ball left through, and goes dark again with the bin. */
    public static void galtonLitFace(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH;
        level.setBlock(pos, SlimyCircuits.GALTON.get().defaultBlockState().setValue(GaltonBlock.FACING, front), 3);
        BlockPos in = pos.relative(front.getOpposite());
        Direction[] outs = {front, front.getClockWise(), front.getCounterClockWise(), Direction.UP, Direction.DOWN};
        for (int i = 0; i < 12; i++) {
            int at = 4 + 8 * i;
            h.runAfterDelay(at, () -> level.setBlock(in, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3));
            h.runAfterDelay(at + 2, () -> {
                level.setBlock(in, Blocks.AIR.defaultBlockState(), 3);
                Direction out = null;
                for (Direction d : outs) if (NlcChecks.sent(h, pos, d) > 0) out = d;
                h.assertTrue(out != null, "a ball is out");
                BlockState s = level.getBlockState(pos);
                int lit = s.getValue(GaltonBlock.LIT);
                h.assertTrue(lit == GaltonBlock.litFor(GaltonBlock.binToward(front, out)), "only the face the ball left through is lit, lit " + lit + " for " + out);
            });
            h.runAfterDelay(at + 7, () -> h.assertTrue(level.getBlockState(pos).getValue(GaltonBlock.LIT) == 0, "no face is lit between balls"));
        }
        h.runAfterDelay(4 + 8 * 12 + 2, () -> {
            GaltonBlockEntity be = (GaltonBlockEntity) level.getBlockEntity(pos);
            h.assertTrue(!CircuitInfo.galtonLines(be.board, com.slimycircuits.core.CircuitTimings.of(level)).isEmpty(), "the readout names the peg rows");
            h.succeed();
        });
    }

    /** Hold Switch shows which output is live, and whether its input and clock are on. */
    public static void holdSwitchState(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(pos, SlimyCircuits.HOLD_SWITCH.get().defaultBlockState().setValue(HoldSwitchBlock.FACING, Direction.NORTH), 3);
        level.setBlock(pos.south(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        h.runAfterDelay(2, () -> {
            BlockState s = level.getBlockState(pos);
            h.assertTrue(s.getValue(HoldSwitchBlock.ACTIVE) == 0 && s.getValue(HoldSwitchBlock.INPUT) && !s.getValue(HoldSwitchBlock.CLOCK), "the first output is live and the input shows on");
            level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        });
        h.runAfterDelay(4, () -> {
            BlockState s = level.getBlockState(pos);
            h.assertTrue(s.getValue(HoldSwitchBlock.ACTIVE) == 1 && s.getValue(HoldSwitchBlock.CLOCK), "a clock step moves the live output and the clock shows on");
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.south(), Blocks.AIR.defaultBlockState(), 3);
        });
        h.runAfterDelay(6, () -> {
            BlockState s = level.getBlockState(pos);
            h.assertTrue(s.getValue(HoldSwitchBlock.ACTIVE) == 1 && !s.getValue(HoldSwitchBlock.CLOCK) && !s.getValue(HoldSwitchBlock.INPUT), "input and clock go dark, the live output stays");
            HoldSwitchEntity be = (HoldSwitchEntity) level.getBlockEntity(pos);
            h.assertTrue(CircuitInfo.holdLines(be.state).size() >= 2, "the readout shows the live output and the held levels");
            h.succeed();
        });
    }

    /** Mix Block readout lists every input row. */
    public static void mixReadout(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(pos, SlimyCircuits.MIX_BLOCK.get().defaultBlockState().setValue(MixBlock.FACING, Direction.NORTH), 3);
        MixBlockEntity be = (MixBlockEntity) level.getBlockEntity(pos);
        h.assertTrue(CircuitInfo.mixLines(be.state).size() == 3, "one readout line per input");
        h.assertTrue(CircuitInfo.mixSummary(be.state) != null, "a one-line matrix summary");
        h.succeed();
    }

    /** The three full blocks are pickaxe blocks, so a pickaxe breaks them quickly. */
    public static void pickaxeTags(GameTestHelper h) {
        var tag = net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE;
        h.assertTrue(SlimyCircuits.HOLD_SWITCH.get().defaultBlockState().is(tag), "Hold Switch is a pickaxe block");
        h.assertTrue(SlimyCircuits.MIX_BLOCK.get().defaultBlockState().is(tag), "Mix Block is a pickaxe block");
        h.assertTrue(SlimyCircuits.GALTON.get().defaultBlockState().is(tag), "Galton Gel is a pickaxe block");
        h.succeed();
    }
}
