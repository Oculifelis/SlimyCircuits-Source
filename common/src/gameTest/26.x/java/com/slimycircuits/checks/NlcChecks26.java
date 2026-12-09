package com.slimycircuits.checks;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.Part;
import com.slimycircuits.mod.HoldSwitchBlock;
import com.slimycircuits.mod.SlimyCircuits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;

/** Checks that need this version's save format or blocks. */
public final class NlcChecks26 {
    private NlcChecks26() {}

    public static void oldSave(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Face f = NlcChecks.part(h, pos, Part.TIMER, Direction.NORTH);
        f.power = 15;
        f.setting = 2;
        Face ooze = new Face();
        ooze.kind = Face.PART;
        ooze.part = Part.TRIPLE_OOZE.ordinal();
        ooze.outs = Face.withOut(0, Direction.EAST, 9);
        ooze.setD(0, 0.75);
        CircuitBE be = Circuits.at(level, pos);
        be.faces[Direction.WEST.ordinal()] = ooze;
        var registries = level.registryAccess();
        var tag = be.saveWithoutMetadata(registries);
        h.assertTrue(tag.contains("face_extra"), "new saves carry the side array");
        BlockPos other = pos.east(2);
        level.setBlock(other, Circuits.BLOCK.defaultBlockState(), 3);
        CircuitBE copy = Circuits.at(level, other);
        copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        Face back = copy.face(Direction.WEST.ordinal());
        h.assertTrue(back != null && back.out(Direction.EAST) == 9 && back.getD(0) == 0.75, "side outputs and part state survive saving");
        // the same world as an older version wrote it: no side array at all
        tag.remove("face_extra");
        BlockPos old = pos.west(2);
        level.setBlock(old, Circuits.BLOCK.defaultBlockState(), 3);
        CircuitBE oldBe = Circuits.at(level, old);
        oldBe.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        Face timer = oldBe.face(Direction.DOWN.ordinal());
        h.assertTrue(timer != null && timer.partType() == Part.TIMER && timer.power == 15 && timer.setting == 2, "an old save loads its parts");
        h.assertTrue(oldBe.face(Direction.WEST.ordinal()).outs == 0, "missing side data starts empty");
        h.succeed();
    }

    public static void holdSwitch(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(pos, SlimyCircuits.HOLD_SWITCH.get().defaultBlockState().setValue(HoldSwitchBlock.FACING, Direction.NORTH), 3);
        Direction west = Direction.NORTH.getCounterClockWise();
        level.setBlock(pos.south(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        h.runAfterDelay(2, () -> {
            h.assertTrue(level.getSignal(pos, Direction.SOUTH) == 15, "first output follows the input");
            level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            h.runAfterDelay(2, () -> {
                h.assertTrue(level.getSignal(pos, west.getOpposite()) == 15, "a step moves the input to the next output");
                level.setBlock(pos.south(), Blocks.AIR.defaultBlockState(), 3);
                h.runAfterDelay(2, () -> {
                    h.assertTrue(level.getSignal(pos, west.getOpposite()) == 0, "the active output drops with the input");
                    h.assertTrue(level.getSignal(pos, Direction.SOUTH) == 15, "the earlier output holds its level");
                    h.succeed();
                });
            });
        });
    }
}
