package com.slimycircuits.checks;

import static com.slimycircuits.checks.NlcChecks.BACK;
import static com.slimycircuits.checks.NlcChecks.FRONT;
import static com.slimycircuits.checks.NlcChecks.centre;
import static com.slimycircuits.checks.NlcChecks.part;
import static com.slimycircuits.checks.NlcChecks.power;
import static com.slimycircuits.checks.NlcChecks.sent;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Part;
import com.slimycircuits.core.RefundPile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Checks for covers, pistons, dropped faces, refund piles, edited data and the strong power rules. */
public final class SafetyChecks {
    private SafetyChecks() {}

    /** Source the strong power check below turns down; null turns nothing down. */
    private static volatile BlockPos refused;

    static {
        Circuits.addStrongSource((level, source, support, paste) -> refused == null || !source.equals(refused));
    }

    /** A circuit at pos on the given support block below, with one floor face. */
    private static Face floor(GameTestHelper h, BlockPos pos, Block support, int kind, int part, Direction facing) {
        var level = h.getLevel();
        level.setBlock(pos.below(), support.defaultBlockState(), 3);
        level.setBlock(pos, Circuits.BLOCK.defaultBlockState(), 3);
        CircuitBE be = Circuits.at(level, pos);
        Face f = new Face();
        f.kind = kind;
        f.part = part;
        f.facing = facing.ordinal();
        be.faces[Direction.DOWN.ordinal()] = f;
        be.sync();
        com.slimycircuits.core.Net.solveAround(level, pos);
        return f;
    }

    /** A switched-on lever on the east side of {@code block}, giving it strong power. */
    private static BlockPos lever(GameTestHelper h, BlockPos block, boolean on) {
        BlockPos at = block.east();
        h.getLevel().setBlock(at, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, Direction.EAST).setValue(LeverBlock.POWERED, on), 3);
        h.getLevel().updateNeighborsAt(block, Blocks.LEVER);
        return at;
    }

    /** A slab cover stands half a block high and can be walked on; bare paste has nothing to bump into. */
    public static void slabCover(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        floor(h, pos, Blocks.STONE, Face.PASTE, 0, FRONT);
        h.assertTrue(level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(), "bare paste has no collision");
        CircuitBE be = Circuits.at(level, pos);
        be.cover = "minecraft:oak_slab";
        be.sync();
        VoxelShape box = level.getBlockState(pos).getCollisionShape(level, pos);
        h.assertTrue(!box.isEmpty() && Math.abs(box.max(Direction.Axis.Y) - 0.5) < 1e-6 && box.min(Direction.Axis.Y) == 0, "covered paste collides as a bottom slab");
        VoxelShape outline = level.getBlockState(pos).getShape(level, pos);
        h.assertTrue(Math.abs(outline.max(Direction.Axis.Y) - 0.5) < 1e-6, "the outline matches the slab");
        h.succeed();
    }

    /** A piston pushing into a circuit space breaks it and returns the pieces instead of being blocked. */
    public static void pistonBreaks(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        floor(h, pos, Blocks.STONE, Face.PART, Part.AND.ordinal(), FRONT);
        BlockPos piston = pos.west();
        level.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST), 3);
        h.runAfterDelay(3, () -> power(h, piston.west(), true));
        h.runAfterDelay(15, () -> {
            h.assertTrue(level.getBlockState(pos).getBlock() != Circuits.BLOCK, "the piston broke the circuit space");
            h.assertTrue(level.getBlockState(piston).getValue(PistonBaseBlock.EXTENDED), "the piston extended");
            var piles = level.getEntitiesOfClass(RefundPile.class, new AABB(pos).inflate(2));
            h.assertTrue(!piles.isEmpty(), "the broken part came back as a pickup");
            h.succeed();
        });
    }

    /** When one face of a two-face space falls, whatever it powered turns off. */
    public static void droppedFaceTurnsOff(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        floor(h, pos, Blocks.STONE, Face.PASTE, 0, FRONT);
        BlockPos wallSupport = pos.north();
        level.setBlock(wallSupport, Blocks.STONE.defaultBlockState(), 3);
        CircuitBE be = Circuits.at(level, pos);
        Face not = new Face();
        not.kind = Face.PART;
        not.part = Part.NOT.ordinal();
        not.facing = Direction.EAST.ordinal();
        be.faces[Direction.NORTH.ordinal()] = not;
        be.sync();
        BlockPos lamp = pos.east();
        level.setBlock(lamp, Blocks.REDSTONE_LAMP.defaultBlockState(), 3);
        h.runAfterDelay(10, () -> {
            h.assertTrue(level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the wall gate lights the lamp");
            level.setBlock(wallSupport, Blocks.AIR.defaultBlockState(), 3);
        });
        h.runAfterDelay(25, () -> {
            CircuitBE left = Circuits.at(level, pos);
            h.assertTrue(left != null && left.face(Direction.NORTH.ordinal()) == null && left.face(Direction.DOWN.ordinal()) != null, "only the wall face fell");
            h.assertTrue(!level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the lamp went out with the gate");
            h.succeed();
        });
    }

    /** A pile buried by a block works its way out; fire and cactus wear it down, players and arrows do not. */
    public static void refundPile(GameTestHelper h, Player player) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        RefundPile.drop(level, pos, new ItemStack(Items.REDSTONE, 3));
        var piles = level.getEntitiesOfClass(RefundPile.class, new AABB(pos));
        h.assertTrue(piles.size() == 1, "one pile dropped");
        RefundPile pile = piles.get(0);
        level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(!pile.isAttackable(), "players cannot punch a pile");
        h.assertTrue(!pile.takeDamage(level.damageSources().playerAttack(player), 20), "a player hit is ignored");
        h.assertTrue(pile.takeDamage(level.damageSources().cactus(), 1) && pile.isAlive(), "one small hit leaves the pile");
        h.runAfterDelay(40, () -> {
            h.assertTrue(pile.isAlive(), "the buried pile is still there");
            h.assertTrue(level.noCollision(pile, pile.getBoundingBox().deflate(1.0E-7)), "the pile worked its way out of the block");
            h.assertTrue(pile.countItem(Items.REDSTONE) == 3, "its items are kept");
            h.assertTrue(pile.takeDamage(level.damageSources().lava(), 10) && !pile.isAlive(), "lava destroys it");
            h.succeed();
        });
    }

    /** A still Ripple Skin stays still; strong power in the block under an inner tile pokes it. */
    public static void rippleInterior(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos mid = centre(h);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) part(h, mid.offset(dx, 0, dz), Part.RIPPLE_SKIN, FRONT);
        }
        Face inner = Circuits.at(level, mid).face(Direction.DOWN.ordinal());
        h.runAfterDelay(20, () -> {
            h.assertTrue(inner.getD(0) == 0 && inner.getD(2) == 0, "an unpoked skin stays still");
            h.assertTrue(inner.getL(4) > 0, "the still skin still keeps its step time");
            // A lever under the support block powers it strongly.
            level.setBlock(mid.below(2), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.CEILING)
                    .setValue(LeverBlock.FACING, Direction.NORTH).setValue(LeverBlock.POWERED, true), 3);
            level.updateNeighborsAt(mid.below(), Blocks.LEVER);
        });
        int[] peak = new int[1];
        for (int t = 21; t <= 40; t++) h.runAfterDelay(t, () -> peak[0] = Math.max(peak[0], sent(h, mid, FRONT)));
        h.runAfterDelay(41, () -> {
            h.assertTrue(peak[0] >= 10, "the inner tile felt the poke, peak " + peak[0]);
            h.succeed();
        });
    }

    /** A part on the ceiling of the next space does not feed a floor part beside it; a floor part does. */
    public static void noCrossFaceBleed(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        part(h, pos, Part.OR, FRONT);
        BlockPos west = pos.west();
        level.setBlock(west.above(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(west, Circuits.BLOCK.defaultBlockState(), 3);
        CircuitBE ceiling = Circuits.at(level, west);
        Face not = new Face();
        not.kind = Face.PART;
        not.part = Part.NOT.ordinal();
        not.facing = Direction.EAST.ordinal();
        ceiling.faces[Direction.UP.ordinal()] = not;
        ceiling.sync();
        h.runAfterDelay(10, () -> {
            h.assertTrue(sent(h, pos, FRONT) == 0, "the ceiling gate does not reach the floor gate");
            part(h, pos.east(), Part.NOT, Direction.WEST);
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(sent(h, pos, FRONT) > 0, "a floor gate beside it does");
            h.succeed();
        });
    }

    /** Strong power reaches paste through stone but not through glass, as with vanilla dust. */
    public static void conductorOnly(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos onGlass = centre(h).west(), onStone = centre(h).east();
        level.setBlock(onGlass.below(), Blocks.GLASS.defaultBlockState(), 3);
        level.setBlock(onStone.below(), Blocks.STONE.defaultBlockState(), 3);
        lever(h, onGlass.below(), true);
        lever(h, onStone.below(), true);
        Face glass = floor(h, onGlass, Blocks.GLASS, Face.PASTE, 0, FRONT);
        Face stone = floor(h, onStone, Blocks.STONE, Face.PASTE, 0, FRONT);
        h.runAfterDelay(5, () -> {
            h.assertTrue(stone.power > 0, "paste on powered stone is on, " + stone.power);
            h.assertTrue(glass.power == 0, "paste on glass ignores the lever, " + glass.power);
            h.succeed();
        });
    }

    /** Edited data: a bad cover name and broken numbers neither crash nor stick. */
    public static void corruptData(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        h.assertTrue(Interact.COVER_ITEM.apply("Not A Block!").isEmpty(), "a bad cover name gives nothing back");
        BlockPos near = new BlockPos(0, 64, 0), far = new BlockPos(1 << 23, 64, 0);
        h.assertTrue(!Circuits.key(near, 0).equals(Circuits.key(far, 0)), "far-apart spaces get different solver keys");
        h.assertTrue(!Circuits.key(near, 0).equals(Circuits.key(near, 1)), "two faces of one space get different solver keys");
        h.assertTrue(Circuits.key(near, 3).equals(Circuits.key(new BlockPos(0, 64, 0), 3)), "the same face gets the same key");
        Face flat = new Face();
        flat.kind = Face.PART;
        flat.part = Part.AND.ordinal();
        flat.facing = Direction.DOWN.ordinal();
        flat.fitSide(Direction.DOWN.ordinal());
        h.assertTrue(Direction.values()[flat.facing].getAxis() != Direction.Axis.Y, "a part never faces into its support");
        Face wall = new Face();
        wall.kind = Face.REPEATER;
        wall.facing = Direction.UP.ordinal();
        wall.fitSide(Direction.NORTH.ordinal());
        h.assertTrue(wall.facing == Direction.UP.ordinal(), "an in-plane facing is kept");
        Face arms = Face.paste();
        arms.arms = 63;
        arms.fitSide(Direction.DOWN.ordinal());
        h.assertTrue(!arms.hasArm(Direction.UP) && !arms.hasArm(Direction.DOWN) && arms.hasArm(Direction.NORTH) && arms.hasArm(Direction.EAST), "paste arms stay on the surface");
        floor(h, pos, Blocks.STONE, Face.PASTE, 0, FRONT);
        CircuitBE be = Circuits.at(level, pos);
        be.cover = "Not A Block!";
        BlockPos skin = pos.east(2);
        Face ripple = part(h, skin, Part.RIPPLE_SKIN, FRONT);
        ripple.setD(0, Double.NaN);
        ripple.setD(2, Double.POSITIVE_INFINITY);
        h.runAfterDelay(10, () -> {
            h.assertTrue(Double.isFinite(ripple.getD(0)) && Double.isFinite(ripple.getD(2)), "broken heights settle to numbers");
            h.assertTrue(sent(h, skin, FRONT) == 0, "a broken skin sends nothing");
            level.destroyBlock(pos.below(), false);
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(level.getBlockState(pos).isAir(), "the space with the bad cover broke cleanly");
            var piles = level.getEntitiesOfClass(RefundPile.class, new AABB(pos.below()).inflate(1));
            h.assertTrue(piles.size() == 1 && piles.get(0).countItem(com.slimycircuits.mod.SlimyCircuits.PASTE.get()) == 1, "the paste still came back");
            h.succeed();
        });
    }

    /** A creative player breaking a circuit space gets nothing back; a survival player gets the pieces. */
    public static void creativeBreak(GameTestHelper h, Player player) {
        var level = h.getLevel();
        BlockPos creative = centre(h), survival = centre(h).east(2);
        floor(h, creative, Blocks.STONE, Face.PART, Part.AND.ordinal(), FRONT);
        floor(h, survival, Blocks.STONE, Face.PART, Part.AND.ordinal(), FRONT);
        player.getAbilities().instabuild = true;
        var st = level.getBlockState(creative);
        st.getBlock().playerWillDestroy(level, creative, st, player);
        level.destroyBlock(creative, false);
        h.assertTrue(level.getBlockState(creative).getBlock() != Circuits.BLOCK, "the creative break cleared the space");
        h.assertTrue(level.getEntitiesOfClass(RefundPile.class, new AABB(creative).inflate(0.75)).isEmpty(), "a creative break gives nothing back");
        player.getAbilities().instabuild = false;
        st = level.getBlockState(survival);
        st.getBlock().playerWillDestroy(level, survival, st, player);
        level.destroyBlock(survival, false);
        var piles = level.getEntitiesOfClass(RefundPile.class, new AABB(survival).inflate(0.75));
        h.assertTrue(piles.size() == 1 && piles.get(0).countItem(com.slimycircuits.mod.SlimyCircuits.PARTS.get(Part.AND.ordinal()).get()) == 1, "a survival break gives the part back");
        h.succeed();
    }

    /** Power reads never load a chunk: an unloaded support or source counts as no power. */
    public static void unloadedChunk(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos far = centre(h).offset(1 << 16, 0, 1 << 16);
        h.assertTrue(!level.hasChunkAt(far), "the far chunk starts unloaded");
        h.assertTrue(Circuits.strongInto(level, far, far.above()) == 0, "an unloaded support gives no power");
        h.assertTrue(!level.hasChunkAt(far), "reading it did not load the chunk");
        // The last loaded block going east: its east neighbour sits in an unloaded chunk.
        BlockPos edge = centre(h);
        for (int i = 0; i < 4096 && level.hasChunkAt(edge.east(16)); i++) edge = edge.east(16);
        while (level.hasChunkAt(edge.east())) edge = edge.east();
        h.assertTrue(level.hasChunkAt(edge) && !level.hasChunkAt(edge.east()), "found the edge of the loaded area at " + edge);
        h.assertTrue(Circuits.strongInto(level, edge, edge.above()) == 0, "a support at the edge reads nothing from the unloaded side");
        h.assertTrue(!level.hasChunkAt(edge.east()), "the unloaded neighbour stayed unloaded");
        h.succeed();
    }

    /** A wireless send on world tick 0 is heard for two ticks; a channel nobody used stays off, even on tick 0. */
    @SuppressWarnings("unchecked")
    public static void wirelessTickZero(GameTestHelper h) {
        var level = h.getLevel();
        try {
            var field = com.slimycircuits.core.Logic.class.getDeclaredField("TX_LAST");
            field.setAccessible(true);
            var map = (java.util.Map<net.minecraft.world.level.Level, long[]>) field.get(null);
            var mark = com.slimycircuits.core.Logic.class.getDeclaredMethod("markTx", net.minecraft.world.level.Level.class, int.class, long.class);
            var active = com.slimycircuits.core.Logic.class.getDeclaredMethod("txActive", net.minecraft.world.level.Level.class, int.class, long.class);
            mark.setAccessible(true);
            active.setAccessible(true);
            // The world clock cannot be wound back to 0, so the channel table is swapped out for a fresh one and put back.
            long[] saved;
            synchronized (map) { saved = map.remove(level); }
            try {
                h.assertTrue(!(boolean) active.invoke(null, level, 3, 0L), "an unused channel is off on tick 0");
                mark.invoke(null, level, 3, 0L);
                h.assertTrue((boolean) active.invoke(null, level, 3, 0L), "a send on tick 0 is heard on tick 0");
                h.assertTrue((boolean) active.invoke(null, level, 3, 2L), "and still on tick 2");
                h.assertTrue(!(boolean) active.invoke(null, level, 3, 3L), "and gone on tick 3");
                h.assertTrue(!(boolean) active.invoke(null, level, 4, 0L), "other channels stay off");
                mark.invoke(null, level, 5, 100L);
                h.assertTrue(!(boolean) active.invoke(null, level, 5, 50L), "a send stamped later than now is ignored");
            } finally {
                synchronized (map) {
                    if (saved != null) map.put(level, saved);
                    else map.remove(level);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("wireless channel table not found", e);
        }
        h.succeed();
    }

    /** A check added through {@link Circuits#addStrongSource} stops paste taking strong power from that source. */
    public static void strongSourceVeto(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        BlockPos source = pos.below().east();
        refused = source;
        lever(h, pos.below(), true);
        Face paste = floor(h, pos, Blocks.STONE, Face.PASTE, 0, FRONT);
        h.runAfterDelay(5, () -> {
            h.assertTrue(paste.power == 0, "the refused lever does not power the paste, " + paste.power);
            refused = null;
            lever(h, pos.below(), false);
            lever(h, pos.below(), true);
        });
        h.runAfterDelay(10, () -> {
            refused = null;
            h.assertTrue(paste.power > 0, "with the check lifted the lever powers it, " + paste.power);
            h.succeed();
        });
    }
}
