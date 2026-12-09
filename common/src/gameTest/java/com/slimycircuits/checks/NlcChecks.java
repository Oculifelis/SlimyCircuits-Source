package com.slimycircuits.checks;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Dirs;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

/** In-world checks of the living parts, using only the shared core so every version can run them. */
public final class NlcChecks {
    private NlcChecks() {}

    static Face part(GameTestHelper h, BlockPos pos, Part p, Direction facing) {
        var level = h.getLevel();
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(pos, Circuits.BLOCK.defaultBlockState(), 3);
        CircuitBE be = Circuits.at(level, pos);
        Face f = new Face();
        f.kind = Face.PART;
        f.part = p.ordinal();
        f.facing = facing.ordinal();
        be.faces[Direction.DOWN.ordinal()] = f;
        be.sync();
        return f;
    }

    /** Level the circuit at pos sends toward its neighbour on side {@code toward}. */
    static int sent(GameTestHelper h, BlockPos pos, Direction toward) {
        return h.getLevel().getSignal(pos, toward.getOpposite());
    }

    public static void gapGel(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH, left = Dirs.side(Direction.DOWN, front, 1), right = Dirs.side(Direction.DOWN, front, -1);
        part(h, pos, Part.GAP_GEL, front);
        var level = h.getLevel();
        level.setBlock(pos.relative(left), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        h.runAfterDelay(4, () -> {
            h.assertTrue(sent(h, pos, front) == 15 && sent(h, pos, front.getOpposite()) == 0, "A above B drives the front only");
            level.setBlock(pos.relative(left), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.relative(right), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            h.runAfterDelay(4, () -> {
                h.assertTrue(sent(h, pos, front) == 0 && sent(h, pos, front.getOpposite()) == 15, "B above A drives the back only");
                level.setBlock(pos.relative(left), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                h.runAfterDelay(4, () -> {
                    h.assertTrue(sent(h, pos, front) == 0 && sent(h, pos, front.getOpposite()) == 0, "equal inputs give nothing");
                    h.succeed();
                });
            });
        });
    }

    public static void ooze(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH;
        Face f = part(h, pos, Part.TRIPLE_OOZE, front);
        f.setting = 3;
        int[] lo = {15, 15, 15}, hi = {0, 0, 0};
        Direction[] sides = {front, Dirs.side(Direction.DOWN, front, -1), Dirs.side(Direction.DOWN, front, 1)};
        for (int t = 1; t <= 120; t++) {
            h.runAfterDelay(t, () -> {
                for (int i = 0; i < 3; i++) {
                    int v = sent(h, pos, sides[i]);
                    h.assertTrue(v >= 0 && v <= 15, "level in range");
                    lo[i] = Math.min(lo[i], v);
                    hi[i] = Math.max(hi[i], v);
                }
                h.assertTrue(sent(h, pos, front.getOpposite()) == 0, "nothing out of the back");
            });
        }
        h.runAfterDelay(121, () -> {
            for (int i = 0; i < 3; i++) h.assertTrue(hi[i] - lo[i] >= 3, "output " + i + " drifts: " + lo[i] + ".." + hi[i]);
            h.succeed();
        });
    }

    public static void lichen(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos[] row = new BlockPos[3];
        Face[] tiles = new Face[3];
        Direction east = Dirs.side(Direction.DOWN, Direction.NORTH, -1);
        BlockPos start = h.absolutePos(new BlockPos(2, 2, 3));
        for (int i = 0; i < 3; i++) {
            row[i] = start.relative(east, i);
            tiles[i] = part(h, row[i], Part.LICHEN_TILE, Direction.NORTH);
        }
        tiles[1].count = 1;
        h.runAfterDelay(2, () -> {
            level.setBlock(row[0].south(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            h.runAfterDelay(3, () -> {
                h.assertTrue(tiles[0].count == 1 && tiles[1].count == 0 && tiles[2].count == 1, "one clock steps the whole row once (Rule 90)");
                h.assertTrue(sent(h, row[0], Direction.DOWN) == 15 && sent(h, row[1], Direction.DOWN) == 0, "live tiles power their support");
                h.succeed();
            });
        });
    }
}
