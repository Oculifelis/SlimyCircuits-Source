package com.slimycircuits.checks;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.Part;
import com.slimycircuits.mod.GaltonBlock;
import com.slimycircuits.mod.GaltonBlockEntity;
import com.slimycircuits.mod.HoldSwitchBlock;
import com.slimycircuits.mod.MixBlock;
import com.slimycircuits.mod.MixBlockEntity;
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
        ooze.text = "minecraft:wheat[age=7]";
        ooze.owner = new java.util.UUID(12345L, -678L);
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
        h.assertTrue(back.text.equals(ooze.text) && ooze.owner.equals(back.owner), "a face's sample and owner survive saving");
        h.assertTrue(copy.face(Direction.DOWN.ordinal()).text.isEmpty() && copy.face(Direction.DOWN.ordinal()).owner == null,
                "a face with no sample stays empty");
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

    public static void mixBlock(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH;
        level.setBlock(pos, SlimyCircuits.MIX_BLOCK.get().defaultBlockState().setValue(MixBlock.FACING, front), 3);
        level.setBlock(pos.relative(MixBlock.inputSide(front, 0)), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        h.runAfterDelay(2, () -> {
            h.assertTrue(level.getSignal(pos, Direction.DOWN) == 15, "the left input reaches the top by default");
            h.assertTrue(level.getSignal(pos, front.getOpposite()) == 0, "and not the front");
            MixBlockEntity be = (MixBlockEntity) level.getBlockEntity(pos);
            be.state.set(1, 0, 50);
            be.setChanged();
            // The block has no per-tick update: queue its tick, as a click or a neighbour change does.
            level.scheduleTick(pos, level.getBlockState(pos).getBlock(), 1);
            h.runAfterDelay(2, () -> {
                h.assertTrue(level.getSignal(pos, front.getOpposite()) == 8, "a 50% crosspoint sends half to the front");
                int[] cell = MixBlock.cell(front, pos, front, new net.minecraft.world.phys.Vec3(pos.getX() + 0.9, pos.getY() + 0.5, pos.getZ()));
                h.assertTrue(cell != null && cell[0] == 1 && cell[1] == 0, "the middle-row cell on the viewer's left is left to front");
                h.succeed();
            });
        });
    }

    public static void galtonGel(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH;
        level.setBlock(pos, SlimyCircuits.GALTON.get().defaultBlockState().setValue(GaltonBlock.FACING, front), 3);
        GaltonBlockEntity be = (GaltonBlockEntity) level.getBlockEntity(pos);
        be.board.rowsSetting = 1;
        BlockPos in = pos.relative(front.getOpposite());
        Direction[] outs = {front, front.getClockWise(), front.getCounterClockWise(), Direction.UP, Direction.DOWN};
        int drops = 40;
        int[] seen = new int[outs.length];
        for (int i = 0; i < drops; i++) {
            int at = 4 + 8 * i;
            h.runAfterDelay(at, () -> level.setBlock(in, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3));
            h.runAfterDelay(at + 2, () -> {
                level.setBlock(in, Blocks.AIR.defaultBlockState(), 3);
                int lit = 0;
                for (int k = 0; k < outs.length; k++) {
                    int v = NlcChecks.sent(h, pos, outs[k]);
                    h.assertTrue(v == 0 || v == 15, "outputs are on or off");
                    if (v > 0) {
                        lit++;
                        seen[k]++;
                    }
                }
                h.assertTrue(lit == 1, "each ball lands in exactly one bin, lit " + lit);
                h.assertTrue(NlcChecks.sent(h, pos, front.getOpposite()) == 0, "nothing out of the back");
            });
            h.runAfterDelay(at + 7, () -> {
                for (Direction d : outs) h.assertTrue(NlcChecks.sent(h, pos, d) == 0, "the bin goes dark before the next ball");
            });
        }
        h.runAfterDelay(8 * drops + 8, () -> {
            int bins = 0;
            for (int n : seen) if (n > 0) bins++;
            h.assertTrue(bins >= 3, "40 balls spread over at least 3 bins, counts " + java.util.Arrays.toString(seen));
            h.assertTrue(seen[0] >= seen[3] && seen[0] >= seen[4], "the centre catches at least as many as each far bin, counts " + java.util.Arrays.toString(seen));
            h.succeed();
        });
    }

    /** Full blocks: a held block passes through to placing, sneak on the Mix Block only reads, and clients get the saved state. */
    public static void fullBlockUse(GameTestHelper h, net.minecraft.world.entity.player.Player player) {
        var level = h.getLevel();
        Direction front = Direction.NORTH;
        BlockPos gPos = h.absolutePos(new BlockPos(1, 2, 1)), mPos = h.absolutePos(new BlockPos(3, 2, 1)), hPos = h.absolutePos(new BlockPos(5, 2, 1));
        level.setBlock(gPos, SlimyCircuits.GALTON.get().defaultBlockState().setValue(GaltonBlock.FACING, front), 3);
        level.setBlock(mPos, SlimyCircuits.MIX_BLOCK.get().defaultBlockState().setValue(MixBlock.FACING, front), 3);
        level.setBlock(hPos, SlimyCircuits.HOLD_SWITCH.get().defaultBlockState().setValue(HoldSwitchBlock.FACING, front), 3);
        GaltonBlockEntity galton = (GaltonBlockEntity) level.getBlockEntity(gPos);
        MixBlockEntity mix = (MixBlockEntity) level.getBlockEntity(mPos);
        var gHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(gPos), Direction.UP, gPos, false);
        var mHit = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(mPos.getX() + 0.9, mPos.getY() + 0.5, mPos.getZ()), front, mPos, false);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        int rows = galton.board.rowsSetting;
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE));
        var r = level.getBlockState(gPos).useItemOn(player.getItemInHand(hand), level, player, hand, gHit);
        h.assertTrue(r == net.minecraft.world.InteractionResult.PASS, "a held block on the Galton Gel passes to placing, got " + r);
        var rm = level.getBlockState(mPos).useItemOn(player.getItemInHand(hand), level, player, hand, mHit);
        h.assertTrue(rm == net.minecraft.world.InteractionResult.PASS, "a held block on the Mix Block passes to placing, got " + rm);
        h.assertTrue(galton.board.rowsSetting == rows, "a held block leaves the Galton rows alone");
        player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
        int[] before = mix.state.save();
        player.setShiftKeyDown(true);
        level.getBlockState(mPos).useWithoutItem(level, player, mHit);
        player.setShiftKeyDown(false);
        h.assertTrue(java.util.Arrays.equals(before, mix.state.save()), "sneak on the Mix Block only shows the matrix");
        level.getBlockState(mPos).useWithoutItem(level, player, mHit);
        h.assertTrue(!java.util.Arrays.equals(before, mix.state.save()), "a plain click still changes the cell");
        level.getBlockState(gPos).useWithoutItem(level, player, gHit);
        h.assertTrue(galton.board.rowsSetting != rows, "an empty hand still steps the Galton rows");
        h.assertTrue(galton.getUpdateTag(level.registryAccess()).contains("galton") && mix.getUpdateTag(level.registryAccess()).contains("mix") && level.getBlockEntity(hPos).getUpdateTag(level.registryAccess()).contains("hold"), "clients get each block's saved state");
        h.assertTrue(galton.getUpdatePacket() != null && mix.getUpdatePacket() != null && level.getBlockEntity(hPos).getUpdatePacket() != null, "each full block sends an update packet");
        h.succeed();
    }
}
