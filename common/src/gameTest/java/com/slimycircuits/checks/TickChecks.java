package com.slimycircuits.checks;

import com.fundamentum.port.FNet;
import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.CircuitTimings;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.FundLink;
import com.slimycircuits.core.GaltonBoard;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Mesh;
import com.slimycircuits.core.Part;
import com.slimycircuits.mod.GaltonBlock;
import com.slimycircuits.mod.GaltonBlockEntity;
import com.slimycircuits.mod.HoldSwitchBlock;
import com.slimycircuits.mod.MixBlock;
import com.slimycircuits.mod.SlimyCircuits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Server load checks: what ticks, what waits for a neighbour, and the settings and timing sync. */
public final class TickChecks {
    private TickChecks() {}

    private static boolean ticks(GameTestHelper h, BlockPos pos) {
        BlockState s = h.getLevel().getBlockState(pos);
        BlockEntity be = h.getLevel().getBlockEntity(pos);
        h.assertTrue(be != null, "a block entity at " + pos);
        return s.getTicker(h.getLevel(), be.getType()) != null;
    }

    private static boolean scheduled(GameTestHelper h, BlockPos pos, Block block) {
        return h.getLevel().getBlockTicks().hasScheduledTick(pos, block);
    }

    /** Plain paste has no per-tick update, a timer part beside it keeps one, and the flag follows the faces. */
    public static void pasteIdle(GameTestHelper h) {
        BlockPos paste = NlcChecks.centre(h), clock = paste.east(2);
        NlcChecks.face(h, paste, Face.PASTE, 0, NlcChecks.FRONT, 0);
        NlcChecks.part(h, clock, Part.CLOCK, NlcChecks.FRONT);
        int half = CircuitTimings.of(h.getLevel()).value(Part.CLOCK, 0);
        int end = 2 + half * 4;
        int[] r = NlcChecks.trace(h, 2, end, () -> NlcChecks.sent(h, clock, NlcChecks.FRONT));
        h.runAfterDelay(1, () -> {
            h.assertTrue(!h.getLevel().getBlockState(paste).getValue(CircuitBE.TICKING), "plain paste is flagged idle");
            h.assertTrue(!ticks(h, paste), "plain paste gets no per-tick update");
            h.assertTrue(h.getLevel().getBlockState(clock).getValue(CircuitBE.TICKING), "a clock part is flagged ticking");
            h.assertTrue(ticks(h, clock), "a clock part gets a per-tick update");
        });
        h.runAfterDelay(end + 1, () -> {
            h.assertTrue(NlcChecks.changes(r, 2, end).size() >= 3, "the clock beside idle paste keeps running");
            // A part placed on the idle block turns its update back on; taking it away turns it off again.
            NlcChecks.part(h, paste, Part.CLOCK, NlcChecks.FRONT);
            h.assertTrue(ticks(h, paste), "a part on the block turns its update on");
            CircuitBE be = Circuits.at(h.getLevel(), paste);
            be.faces[Direction.DOWN.ordinal()] = Face.paste();
            be.sync();
            h.assertTrue(!ticks(h, paste), "back to paste, the update is off again");
            h.succeed();
        });
    }

    /** The three full blocks have no per-tick update and still react to a neighbour change on the next tick. */
    public static void fullBlocksWait(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos galton = NlcChecks.centre(h), hold = galton.east(2), mix = galton.west(2);
        level.setBlock(galton, SlimyCircuits.GALTON.get().defaultBlockState().setValue(GaltonBlock.FACING, Direction.NORTH), 3);
        level.setBlock(hold, SlimyCircuits.HOLD_SWITCH.get().defaultBlockState().setValue(HoldSwitchBlock.FACING, Direction.NORTH), 3);
        level.setBlock(mix, SlimyCircuits.MIX_BLOCK.get().defaultBlockState().setValue(MixBlock.FACING, Direction.NORTH), 3);
        h.runAfterDelay(4, () -> {
            for (BlockPos p : new BlockPos[] {galton, hold, mix}) {
                h.assertTrue(!ticks(h, p), "a full block gets no per-tick update at " + p);
                h.assertTrue(!scheduled(h, p, level.getBlockState(p).getBlock()), "an idle full block has nothing queued at " + p);
            }
            NlcChecks.power(h, galton.south(), true);
            NlcChecks.power(h, hold.south(), true);
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(galton).getValue(GaltonBlock.INPUT), "Galton Gel sees its input after a neighbour change");
            h.assertTrue(level.getBlockState(hold).getValue(HoldSwitchBlock.INPUT), "Hold Switch sees its input after a neighbour change");
            NlcChecks.power(h, galton.south(), false);
            NlcChecks.power(h, hold.south(), false);
        });
        h.runAfterDelay(8, () -> {
            h.assertTrue(!level.getBlockState(hold).getValue(HoldSwitchBlock.INPUT), "Hold Switch sees its input go");
            h.succeed();
        });
    }

    /** A Galton Gel pulse keeps a tick queued while it lasts, ends on time, and leaves nothing queued after. */
    public static void galtonPulseEnds(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = NlcChecks.centre(h);
        level.setBlock(pos, SlimyCircuits.GALTON.get().defaultBlockState().setValue(GaltonBlock.FACING, Direction.NORTH), 3);
        Block block = level.getBlockState(pos).getBlock();
        int pulse = CircuitTimings.of(level).galtonPulseTicks;
        int start = 4, stop = start + 2 + pulse + 4;
        int[] lit = NlcChecks.trace(h, start, stop, () -> level.getBlockState(pos).getValue(GaltonBlock.LIT));
        h.runAfterDelay(start, () -> NlcChecks.power(h, pos.south(), true));
        h.runAfterDelay(start + 2, () -> {
            GaltonBlockEntity be = (GaltonBlockEntity) level.getBlockEntity(pos);
            h.assertTrue(be.board.bin != GaltonBoard.NO_BIN, "a ball is out");
            h.assertTrue(scheduled(h, pos, block), "a tick is queued while the ball is out");
            NlcChecks.power(h, pos.south(), false);
        });
        h.runAfterDelay(stop + 1, () -> {
            int on = -1, off = -1;
            for (int t = start; t <= stop; t++) {
                if (on < 0 && lit[t] != 0) on = t;
                if (on >= 0 && off < 0 && lit[t] == 0) off = t;
            }
            h.assertTrue(on >= 0 && off >= 0, "the pulse starts and ends, on " + on + " off " + off);
            h.assertTrue(off - on == pulse, "the pulse lasts " + pulse + " ticks, saw " + (off - on));
            GaltonBlockEntity be = (GaltonBlockEntity) level.getBlockEntity(pos);
            h.assertTrue(be.board.bin == GaltonBoard.NO_BIN, "the ball is gone");
            h.assertTrue(!scheduled(h, pos, block), "nothing stays queued after the pulse");
            h.succeed();
        });
    }

    /** The pack timing file reaches a client intact and its readouts use it. */
    public static void timingsSync(GameTestHelper h) {
        var level = h.getLevel();
        CircuitTimings server = CircuitTimings.of(level);
        FundLink.TimingsMsg sent = FundLink.timings(level.getServer());
        FundLink.TimingsMsg got = FNet.roundTrip(sent, level.registryAccess());
        h.assertTrue(sent.json().equals(got.json()), "the file arrives unchanged");
        CircuitTimings before = CircuitTimings.synced;
        try {
            FundLink.receive(got);
            CircuitTimings client = CircuitTimings.synced;
            h.assertTrue(client != null, "the client keeps the sent timings");
            h.assertTrue(client.galtonPulseTicks == server.galtonPulseTicks && client.dripPulseTicks == server.dripPulseTicks
                    && client.rippleMaxTiles == server.rippleMaxTiles && client.value(Part.CLOCK, 0) == server.value(Part.CLOCK, 0),
                    "the client's timings match the server's");
            FundLink.receive(new FundLink.TimingsMsg("not json"));
            h.assertTrue(CircuitTimings.synced == client, "a broken message keeps the last good timings");
        } finally {
            CircuitTimings.synced = before;
        }
        h.succeed();
    }

    /** Glow starts on, and every other setting starts at the value that keeps the mod working as it did before. */
    public static void configDefaults(GameTestHelper h) {
        h.assertTrue(FundLink.HIGH_CONTRAST != null, "settings are registered");
        h.assertTrue(FundLink.HIGH_CONTRAST.getOr(true) == FundLink.DEF_HIGH_CONTRAST && !FundLink.DEF_HIGH_CONTRAST, "high contrast starts off");
        h.assertTrue(FundLink.DEF_GLOW && FundLink.GLOW != null && FundLink.GLOW.getOr(false) && FundLink.glow(), "glow starts on");
        h.assertTrue(FundLink.hologram(), "the placement preview starts on");
        h.assertTrue(FundLink.hologramOpacity() == Mesh.GHOST[3], "the preview starts at its old opacity");
        h.assertTrue(Interact.ACTIONBAR.getAsBoolean(), "the setting readout starts on");
        h.assertTrue(FundLink.RIPPLE_CAP.getOr(-1) == 0 && FundLink.LICHEN_CAP.getOr(-1) == 0, "no extra tile caps");
        CircuitTimings t = CircuitTimings.of(h.getLevel());
        h.assertTrue(t.rippleLimit() == t.rippleMaxTiles && t.lichenLimit() == t.lichenMaxTiles, "the pack limits apply unchanged");
        h.assertTrue(FundLink.AUTO_CONNECT != null && FundLink.AUTO_CONNECT.getOr(false) && Interact.AUTO_CONNECT.getAsBoolean(),
                "auto connect starts on");
        for (com.slimycircuits.core.Group g : com.slimycircuits.core.Group.ALL) {
            h.assertTrue(g.on() && FundLink.GROUPS.get(g) != null && FundLink.GROUPS.get(g).getOr(false), g.key + " starts on");
        }
        h.succeed();
    }
}
