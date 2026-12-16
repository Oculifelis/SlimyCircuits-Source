package com.slimycircuits.checks;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.CircuitTimings;
import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Dirs;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.Ids;
import com.slimycircuits.core.Living;
import com.slimycircuits.core.Logic;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** In-world checks of every part, using only the shared core so every version can run them. */
public final class NlcChecks {
    private NlcChecks() {}

    /** Every check builds on the floor facing north: inputs at the left (west), right (east) and back (south). */
    static final Direction FRONT = Direction.NORTH, BACK = FRONT.getOpposite();
    static final Direction LEFT = Dirs.side(Direction.DOWN, FRONT, 1), RIGHT = Dirs.side(Direction.DOWN, FRONT, -1);

    /** A circuit on a stone support at pos with one floor face of the given kind. */
    static Face face(GameTestHelper h, BlockPos pos, int kind, int part, Direction facing, int arms) {
        var level = h.getLevel();
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(pos, Circuits.BLOCK.defaultBlockState(), 3);
        CircuitBE be = Circuits.at(level, pos);
        Face f = new Face();
        f.kind = kind;
        f.part = part;
        f.facing = facing.ordinal();
        f.arms = arms;
        be.faces[Direction.DOWN.ordinal()] = f;
        be.sync();
        return f;
    }

    static Face part(GameTestHelper h, BlockPos pos, Part p, Direction facing) {
        return face(h, pos, Face.PART, p.ordinal(), facing, 0);
    }

    /** Level the circuit at pos sends toward its neighbour on side {@code toward}. */
    static int sent(GameTestHelper h, BlockPos pos, Direction toward) {
        return h.getLevel().getSignal(pos, toward.getOpposite());
    }

    /** The pack-editable defaults line up with the parts (needs the game classes, so it is not a unit test). */
    public static void settingDefaults(GameTestHelper h) {
        var t = com.slimycircuits.core.CircuitTimings.defaults();
        var pack = com.google.gson.JsonParser.parseString(t.source).getAsJsonObject();
        var lengths = new com.google.gson.JsonArray();
        for (int i = 1; i <= 12; i++) lengths.add(i);
        for (String key : new String[]{"state_cell_seconds", "jar_drain", "sequencer_steps", "graph_sample_steps"}) pack.add(key, lengths);
        var extended = CircuitTimings.fromJson(pack.toString());
        for (Part part : new Part[]{Part.STATE_CELL, Part.JELLY_JAR, Part.GRAPH_PANEL}) {
            h.assertTrue(extended.settingCount(part) == 12 && extended.value(part, 11) == 12, "all pack steps are available for " + part);
        }
        h.assertTrue(extended.settingCount(Part.SEQUENCER) == 24, "each sequencer step has loop and clocked modes");
        h.assertTrue(t.settingCount(Part.BOING_GEL) == 4, "Boing Gel has 4 settings");
        h.assertTrue(t.gateOps.length == 8, "Switchable Gate has 8 operations");
        h.assertTrue(t.nextMixWeight(0) == 25 && t.nextMixWeight(-100) == 0 && t.nextMixWeight(33) == 0, "mix weights");
        h.assertTrue(t.analogMathOp == 0, "Analog Math defaults to add");
        for (Part p : new Part[] {Part.ENCODER, Part.ANALOG_MATH, Part.ECHO_BLOB, Part.SPLIT_GEL, Part.LIGHT_SENSOR}) {
            h.assertTrue(p.modes().length == t.settingCount(p), p + " mode count matches its setting count");
        }
        h.succeed();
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

    // ---- helpers for the part checks ----

    static BlockPos centre(GameTestHelper h) {
        return h.absolutePos(new BlockPos(3, 2, 3));
    }

    /** A redstone block at {@code at}, or air. */
    static void power(GameTestHelper h, BlockPos at, boolean on) {
        h.getLevel().setBlock(at, (on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState(), 3);
    }

    static void composter(GameTestHelper h, BlockPos at, int level) {
        h.getLevel().setBlock(at, Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, level), 3);
    }

    static int bit(Direction d) {
        return 1 << d.ordinal();
    }

    /** Runs each step {@code gap} ticks after the one before, then passes. */
    static void steps(GameTestHelper h, int gap, Runnable... steps) {
        for (int i = 0; i < steps.length; i++) h.runAfterDelay(gap * (i + 1), steps[i]);
        h.runAfterDelay(gap * steps.length + 1, h::succeed);
    }

    /**
     * Runs {@code act} in order. Stage i starts at least {@code gap[i]} ticks after the stage before, then waits up to
     * {@code window[i]} more ticks for {@code ready[i]}; {@code act[i]} then runs its checks either way. Light and
     * weather updates can lag a few ticks on a busy test server, so a check waits for them instead of reading on one
     * fixed tick. The test passes after the last stage.
     */
    static void stages(GameTestHelper h, int[] gap, int[] window, BooleanSupplier[] ready, Runnable[] act) {
        int total = 1;
        for (int i = 0; i < act.length; i++) total += gap[i] + window[i];
        int[] at = {0, 0};
        for (int t = 1; t <= total; t++) {
            int now = t;
            h.runAfterDelay(now, () -> {
                int s = at[0];
                if (s >= act.length) return;
                int since = now - at[1];
                if (since < gap[s]) return;
                if (since < gap[s] + window[s] && !ready[s].getAsBoolean()) return;
                at[0] = s + 1;
                at[1] = now;
                act[s].run();
                if (at[0] == act.length) h.succeed();
            });
        }
    }

    /** Records {@code read} once a tick from {@code from} to {@code to}; index by tick. */
    static int[] trace(GameTestHelper h, int from, int to, IntSupplier read) {
        int[] r = new int[to + 1];
        for (int t = from; t <= to; t++) {
            int k = t;
            h.runAfterDelay(k, () -> r[k] = read.getAsInt());
        }
        return r;
    }

    /** Ticks in (from, to] where the trace goes from off to on. */
    static List<Integer> rises(int[] r, int from, int to) {
        List<Integer> out = new ArrayList<>();
        for (int t = from + 1; t <= to; t++) if (r[t] > 0 && r[t - 1] == 0) out.add(t);
        return out;
    }

    /** Ticks in (from, to] where the trace changes. */
    static List<Integer> changes(int[] r, int from, int to) {
        List<Integer> out = new ArrayList<>();
        for (int t = from + 1; t <= to; t++) if (r[t] != r[t - 1]) out.add(t);
        return out;
    }

    static int highs(int[] r, int from, int to) {
        int n = 0;
        for (int t = from; t <= to; t++) if (r[t] > 0) n++;
        return n;
    }

    /** Length of the on run starting at tick t. */
    static int width(int[] r, int t, int to) {
        int n = 0;
        while (t + n <= to && r[t + n] > 0) n++;
        return n;
    }

    /** First tick in (from, to] where the trace equals v, or -1. */
    static int first(int[] r, int from, int to, int v) {
        for (int t = from + 1; t <= to; t++) if (r[t] == v) return t;
        return -1;
    }

    static boolean within(int v, int lo, int hi) {
        return v >= lo && v <= hi;
    }

    // ---- gates ----

    /** Walks the inputs through every pair; {@code truth} is indexed left * 2 + right. */
    static void gate(GameTestHelper h, Part p, boolean... truth) {
        BlockPos pos = centre(h);
        part(h, pos, p, FRONT);
        int[][] in = {{0, 0}, {1, 0}, {1, 1}, {0, 1}, {0, 0}};
        Runnable[] st = new Runnable[in.length + 1];
        for (int i = 0; i <= in.length; i++) {
            int k = i;
            st[i] = () -> {
                if (k > 0) {
                    int[] was = in[k - 1];
                    int want = truth[was[0] * 2 + was[1]] ? 15 : 0;
                    int got = sent(h, pos, FRONT);
                    h.assertTrue(got == want, p + " with left " + was[0] + " right " + was[1] + " should send " + want + ", sent " + got);
                    h.assertTrue(sent(h, pos, BACK) == 0, p + " sends nothing out of the back");
                }
                if (k < in.length) {
                    power(h, pos.relative(LEFT), in[k][0] == 1);
                    power(h, pos.relative(RIGHT), in[k][1] == 1);
                }
            };
        }
        steps(h, 6, st);
    }

    public static void andGate(GameTestHelper h) { gate(h, Part.AND, false, false, false, true); }

    public static void orGate(GameTestHelper h) { gate(h, Part.OR, false, true, true, true); }

    public static void xorGate(GameTestHelper h) { gate(h, Part.XOR, false, true, true, false); }

    public static void nandGate(GameTestHelper h) { gate(h, Part.NAND, true, true, true, false); }

    public static void norGate(GameTestHelper h) { gate(h, Part.NOR, true, false, false, false); }

    public static void xnorGate(GameTestHelper h) { gate(h, Part.XNOR, true, false, false, true); }

    public static void notGate(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        part(h, pos, Part.NOT, FRONT);
        steps(h, 6,
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "no input gives a full output");
                    power(h, rear, true);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "an input at the back turns it off");
                    power(h, rear, false);
                },
                () -> h.assertTrue(sent(h, pos, FRONT) == 15, "removing the input turns it back on"));
    }

    public static void srLatch(GameTestHelper h) {
        BlockPos pos = centre(h), set = pos.relative(LEFT), reset = pos.relative(RIGHT);
        part(h, pos, Part.SR, FRONT);
        steps(h, 6,
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "starts off");
                    power(h, set, true);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "set turns it on");
                    power(h, set, false);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "it stays on after set ends");
                    power(h, reset, true);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "reset turns it off");
                    power(h, reset, false);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "it stays off after reset ends");
                    power(h, set, true);
                    power(h, reset, true);
                },
                () -> h.assertTrue(sent(h, pos, FRONT) == 0, "reset wins over set"));
    }

    // ---- weather ----

    static void weather(GameTestHelper h, boolean rain, boolean thunder) {
        var level = h.getLevel();
        TestWeather.set(level, rain ? 0 : 1000000, rain ? 1000000 : 0, rain, thunder);
        level.setRainLevel(rain ? 1 : 0);
        level.setThunderLevel(thunder ? 1 : 0);
    }

    /**
     * Clear, rain, thunderstorm, clear again; {@code want} is the expected state in each. One detector sits on the
     * ground surface above the check room (the room itself may be underground); a second sits in the room under a
     * roof and must stay off.
     */
    static void detector(GameTestHelper h, Part p, boolean... want) {
        var level = h.getLevel();
        BlockPos covered = centre(h);
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, covered);
        BlockPos pos = top.getY() > covered.getY() + 3 ? top.above() : h.absolutePos(new BlockPos(1, 2, 1));
        BlockState[] was = {level.getBlockState(pos.below()), level.getBlockState(pos)};
        part(h, pos, p, FRONT);
        part(h, covered, p, FRONT);
        level.setBlock(covered.above(), Blocks.STONE.defaultBlockState(), 3);
        boolean[][] sky = {{false, false}, {true, false}, {true, true}, {false, false}};
        String[] name = {"clear sky", "rain", "a thunderstorm", "clear sky again"};
        weather(h, false, false);
        int n = sky.length + 1;
        Runnable[] st = new Runnable[n];
        BooleanSupplier[] ready = new BooleanSupplier[n];
        int[] gap = new int[n], window = new int[n];
        for (int i = 0; i < n; i++) {
            int k = i;
            gap[i] = 15;
            window[i] = k == 0 ? 0 : 20;
            ready[i] = k == 0 ? () -> true
                    : () -> sent(h, pos, FRONT) == (want[k - 1] ? 15 : 0) && sent(h, covered, FRONT) == 0;
            st[i] = () -> {
                if (k == 0) {
                    // sky light settles a few ticks after the roof goes on
                    h.assertTrue(level.canSeeSky(pos), "the open detector can see the sky");
                    // sky light under the new roof can lag on a busy test server, so check the roof itself here;
                    // the later steps check that the roofed part stays off once light has settled
                    h.assertTrue(level.getHeight(Heightmap.Types.MOTION_BLOCKING, covered.getX(), covered.getZ()) > covered.getY(),
                            "the roofed detector has a roof over it");
                }
                if (k > 0) {
                    int got = sent(h, pos, FRONT);
                    h.assertTrue(got == (want[k - 1] ? 15 : 0), p + " in " + name[k - 1] + " should send " + (want[k - 1] ? 15 : 0) + ", sent " + got);
                    h.assertTrue(sent(h, covered, FRONT) == 0, p + " under a roof stays off in " + name[k - 1]);
                }
                if (k < sky.length) weather(h, sky[k][0], sky[k][1]);
                else if (!pos.equals(h.absolutePos(new BlockPos(1, 2, 1)))) {
                    level.setBlock(pos, was[1], 3);
                    level.setBlock(pos.below(), was[0], 3);
                }
            };
        }
        stages(h, gap, window, ready, st);
    }

    public static void rainDetector(GameTestHelper h) {
        detector(h, Part.RAIN, false, true, true, false);
    }

    public static void thunderDetector(GameTestHelper h) {
        detector(h, Part.THUNDER, false, false, true, false);
    }

    // ---- clocks ----

    public static void clock(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        part(h, pos, Part.CLOCK, FRONT);
        int half = CircuitTimings.of(h.getLevel()).value(Part.CLOCK, 0);
        int end = 2 + half * 6, stop = end + 1, quiet = stop + 3, quietEnd = quiet + half * 2 + 2, again = quietEnd + 1;
        int[] r = trace(h, 2, end, () -> sent(h, pos, FRONT));
        int[] q = trace(h, quiet, quietEnd, () -> sent(h, pos, FRONT));
        int[] a = trace(h, again + 1, again + half * 2 + 2, () -> sent(h, pos, FRONT));
        h.runAfterDelay(stop, () -> {
            List<Integer> edges = changes(r, 2, end);
            h.assertTrue(edges.size() >= 4, "the clock switches at least four times in three periods, switched " + edges.size());
            for (int i = 1; i < edges.size(); i++) {
                h.assertTrue(edges.get(i) - edges.get(i - 1) == half, "each half period is " + half + " ticks, saw " + (edges.get(i) - edges.get(i - 1)));
            }
            for (int t = 2; t <= end; t++) h.assertTrue(r[t] == 0 || r[t] == 15, "the clock is fully on or off");
            power(h, rear, true);
        });
        h.runAfterDelay(again, () -> {
            h.assertTrue(highs(q, quiet, quietEnd) == 0, "a signal at the back stops the clock");
            power(h, rear, false);
        });
        h.runAfterDelay(again + half * 2 + 3, () -> {
            h.assertTrue(highs(a, again + 1, again + half * 2 + 2) > 0, "the clock runs again when the back signal ends");
            h.succeed();
        });
    }

    public static void advancedClock(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        part(h, pos, Part.ACLOCK, FRONT);
        int period = CircuitTimings.of(h.getLevel()).value(Part.ACLOCK, 0);
        int end = 2 + period * 4, stop = end + 1, quiet = stop + 3, quietEnd = quiet + period * 2;
        int[] r = trace(h, 2, end, () -> sent(h, pos, FRONT));
        int[] q = trace(h, quiet, quietEnd, () -> sent(h, pos, FRONT));
        h.runAfterDelay(stop, () -> {
            List<Integer> up = rises(r, 2, end);
            h.assertTrue(up.size() >= 3, "at least three pulses in four periods, saw " + up.size());
            for (int i = 1; i < up.size(); i++) {
                h.assertTrue(up.get(i) - up.get(i - 1) == period, "pulses are " + period + " ticks apart, saw " + (up.get(i) - up.get(i - 1)));
            }
            for (int i = 0; i < up.size() - 1; i++) h.assertTrue(width(r, up.get(i), end) == 2, "each pulse lasts two ticks");
            power(h, rear, true);
        });
        h.runAfterDelay(quietEnd + 1, () -> {
            h.assertTrue(highs(q, quiet, quietEnd) == 0, "a signal at the back stops the clock");
            h.succeed();
        });
    }

    // ---- repeaters and delays ----

    /** Turns the back input on and off and measures how long the output takes to follow. */
    static void delayLine(GameTestHelper h, Part p, int... settings) {
        int n = settings.length;
        BlockPos[] at = new BlockPos[n];
        int[] delay = new int[n];
        CircuitTimings t = CircuitTimings.of(h.getLevel());
        int max = 0;
        for (int i = 0; i < n; i++) {
            at[i] = h.absolutePos(new BlockPos(1 + 4 * i, 2, 3));
            part(h, at[i], p, FRONT).setting = settings[i];
            delay[i] = p == Part.FAST ? 1 : t.value(p, settings[i]);
            max = Math.max(max, delay[i]);
        }
        int on = 5, off = on + max + 4, end = off + max + 3;
        int[][] r = new int[n][];
        for (int i = 0; i < n; i++) {
            BlockPos pos = at[i];
            r[i] = trace(h, on, end, () -> sent(h, pos, FRONT));
        }
        h.runAfterDelay(on, () -> { for (BlockPos pos : at) power(h, pos.relative(BACK), true); });
        h.runAfterDelay(off, () -> { for (BlockPos pos : at) power(h, pos.relative(BACK), false); });
        h.runAfterDelay(end + 1, () -> {
            for (int i = 0; i < n; i++) {
                int up = first(r[i], on, off, 15) - on, down = first(r[i], off, end, 0) - off;
                h.assertTrue(within(up, delay[i], delay[i] + 1), p + " setting " + settings[i] + " turns on after " + delay[i] + " ticks, took " + up);
                h.assertTrue(within(down, delay[i], delay[i] + 1), p + " setting " + settings[i] + " turns off after " + delay[i] + " ticks, took " + down);
            }
            h.succeed();
        });
    }

    public static void fastRepeater(GameTestHelper h) { delayLine(h, Part.FAST, 0); }

    public static void slowRepeater(GameTestHelper h) { delayLine(h, Part.SLOW, 0, 1); }

    public static void rotarySwitch(GameTestHelper h) {
        BlockPos[] at = new BlockPos[3];
        Direction[] want = {FRONT, LEFT, RIGHT};
        for (int i = 0; i < 3; i++) {
            at[i] = h.absolutePos(new BlockPos(1 + 2 * i, 2, 3));
            part(h, at[i], Part.ROTARY, FRONT).setting = i;
        }
        steps(h, 8,
                () -> { for (BlockPos pos : at) power(h, pos.relative(BACK), true); },
                () -> {
                    for (int i = 0; i < 3; i++) {
                        for (Direction d : Dirs.plane(Direction.DOWN)) {
                            int got = sent(h, at[i], d);
                            h.assertTrue(got == (d == want[i] ? 15 : 0), "setting " + i + " sends only toward " + want[i] + ", sent " + got + " toward " + d);
                        }
                    }
                    for (BlockPos pos : at) power(h, pos.relative(BACK), false);
                },
                () -> {
                    for (int i = 0; i < 3; i++) h.assertTrue(sent(h, at[i], want[i]) == 0, "setting " + i + " turns off with its input");
                });
    }

    // ---- wireless ----

    public static void transmitter(GameTestHelper h) {
        BlockPos tx = h.absolutePos(new BlockPos(1, 2, 3)), rx = h.absolutePos(new BlockPos(5, 2, 3));
        part(h, tx, Part.TX, FRONT).setting = 3;
        part(h, rx, Part.RX, FRONT).setting = 3;
        steps(h, 6,
                () -> {
                    h.assertTrue(sent(h, rx, FRONT) == 0, "a receiver is off while its transmitter is unpowered");
                    power(h, tx.relative(BACK), true);
                },
                () -> {
                    h.assertTrue(sent(h, rx, FRONT) == 15, "a powered transmitter turns on its receiver");
                    for (Direction d : Dirs.plane(Direction.DOWN)) h.assertTrue(sent(h, tx, d) == 0, "a transmitter sends no signal of its own");
                    power(h, tx.relative(BACK), false);
                },
                () -> h.assertTrue(sent(h, rx, FRONT) == 0, "the receiver turns off when the transmitter stops"));
    }

    public static void receiver(GameTestHelper h) {
        BlockPos tx = h.absolutePos(new BlockPos(1, 2, 3)), same = h.absolutePos(new BlockPos(3, 2, 1)), other = h.absolutePos(new BlockPos(5, 2, 3));
        part(h, tx, Part.TX, FRONT).setting = 11;
        part(h, same, Part.RX, FRONT).setting = 11;
        part(h, other, Part.RX, FRONT).setting = 12;
        steps(h, 6,
                () -> power(h, tx.relative(BACK), true),
                () -> {
                    h.assertTrue(sent(h, same, FRONT) == 15, "a receiver on the same frequency turns on");
                    h.assertTrue(sent(h, other, FRONT) == 0, "a receiver on another frequency stays off");
                    h.assertTrue(sent(h, same, BACK) == 0, "a receiver sends only out of its front");
                    power(h, tx.relative(BACK), false);
                },
                () -> h.assertTrue(sent(h, same, FRONT) == 0 && sent(h, other, FRONT) == 0, "both receivers are off"));
    }

    // ---- timing parts ----

    public static void timer(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        part(h, pos, Part.TIMER, FRONT);
        int p = CircuitTimings.of(h.getLevel()).value(Part.TIMER, 0) * 20;
        int end = 2 + p * 3 + 2, hold = end + 2, quiet = hold + 3, quietEnd = quiet + p + 5, release = quietEnd + 1, last = release + p + 6;
        int[] r = trace(h, 2, end, () -> sent(h, pos, FRONT));
        int[] q = trace(h, quiet, quietEnd, () -> sent(h, pos, FRONT));
        int[] a = trace(h, release, last, () -> sent(h, pos, FRONT));
        h.runAfterDelay(hold, () -> {
            List<Integer> up = rises(r, 2, end);
            h.assertTrue(up.size() >= 2, "the timer pulses every " + p + " ticks, saw " + up.size() + " pulses");
            for (int i = 1; i < up.size(); i++) h.assertTrue(up.get(i) - up.get(i - 1) == p, "pulses are " + p + " ticks apart, saw " + (up.get(i) - up.get(i - 1)));
            for (int i = 0; i < up.size() - 1; i++) h.assertTrue(width(r, up.get(i), end) == Logic.PULSE_LEN, "each pulse lasts " + Logic.PULSE_LEN + " ticks");
            power(h, rear, true);
        });
        h.runAfterDelay(release, () -> {
            h.assertTrue(highs(q, quiet, quietEnd) == 0, "a signal at the back holds the timer");
            power(h, rear, false);
        });
        h.runAfterDelay(last + 1, () -> {
            int up = first(a, release, last, 15) - release;
            h.assertTrue(within(up, p - 1, p + 1), "the first pulse comes " + p + " ticks after release, came after " + up);
            h.succeed();
        });
    }

    public static void pulseFormer(GameTestHelper h) {
        BlockPos rise = h.absolutePos(new BlockPos(1, 2, 3)), fall = h.absolutePos(new BlockPos(5, 2, 3));
        part(h, rise, Part.PULSE, FRONT).setting = 0;
        part(h, fall, Part.PULSE, FRONT).setting = 1;
        int on = 5, off = 25, end = 45;
        int[] r = trace(h, on, end, () -> sent(h, rise, FRONT));
        int[] f = trace(h, on, end, () -> sent(h, fall, FRONT));
        h.runAfterDelay(on, () -> { power(h, rise.relative(BACK), true); power(h, fall.relative(BACK), true); });
        h.runAfterDelay(off, () -> { power(h, rise.relative(BACK), false); power(h, fall.relative(BACK), false); });
        h.runAfterDelay(end + 1, () -> {
            h.assertTrue(highs(r, on, off - 1) == Logic.PULSE_LEN, "a rising input gives one " + Logic.PULSE_LEN + "-tick pulse, saw " + highs(r, on, off - 1));
            h.assertTrue(highs(r, off, end) == 0, "the rising-edge setting ignores the falling edge");
            h.assertTrue(highs(f, on, off - 1) == 0, "the falling-edge setting ignores the rising edge");
            h.assertTrue(highs(f, off, end) == Logic.PULSE_LEN, "a falling input gives one " + Logic.PULSE_LEN + "-tick pulse, saw " + highs(f, off, end));
            h.succeed();
        });
    }

    public static void toggleLatch(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK), side = pos.relative(LEFT);
        part(h, pos, Part.TOGGLE, FRONT);
        steps(h, 4,
                () -> power(h, rear, true),
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "the first rising edge turns it on");
                    power(h, rear, false);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "a falling edge changes nothing");
                    power(h, rear, true);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "the next rising edge turns it off");
                    power(h, rear, false);
                },
                () -> power(h, rear, true),
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "a third rising edge turns it on again");
                    power(h, side, true);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "a side signal forces it off");
                    power(h, side, false);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "the side signal reset the latch");
                    power(h, rear, false);
                },
                () -> power(h, rear, true),
                () -> h.assertTrue(sent(h, pos, FRONT) == 15, "it toggles normally after a reset"));
    }

    public static void counter(GameTestHelper h) {
        BlockPos pos = centre(h), up = pos.relative(LEFT), down = pos.relative(RIGHT);
        Face f = part(h, pos, Part.COUNTER, FRONT);
        f.setting = 2;
        steps(h, 3,
                () -> power(h, up, true),
                () -> {
                    power(h, up, false);
                    h.assertTrue(f.count == 1 && sent(h, pos, FRONT) == 0, "one count is below the target of three");
                },
                () -> power(h, up, true),
                () -> {
                    power(h, up, false);
                    h.assertTrue(f.count == 2 && sent(h, pos, FRONT) == 0, "two counts are below the target of three");
                },
                () -> power(h, up, true),
                () -> {
                    power(h, up, false);
                    h.assertTrue(f.count == 3 && sent(h, pos, FRONT) == 15, "three counts reach the target");
                },
                () -> power(h, down, true),
                () -> {
                    power(h, down, false);
                    h.assertTrue(f.count == 2 && sent(h, pos, FRONT) == 0, "the right side counts down");
                },
                () -> {
                    power(h, up, true);
                    power(h, down, true);
                },
                () -> {
                    power(h, up, false);
                    power(h, down, false);
                    h.assertTrue(f.count == 2, "up and down together cancel out, count " + f.count);
                });
    }

    public static void multiplexer(GameTestHelper h) {
        BlockPos pos = centre(h), sel = pos.relative(BACK), l = pos.relative(LEFT), r = pos.relative(RIGHT);
        part(h, pos, Part.MUX, FRONT);
        steps(h, 6,
                () -> power(h, l, true),
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "with no select signal the left input passes");
                    power(h, sel, true);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "with a select signal the (off) right input passes");
                    power(h, r, true);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "with a select signal the right input passes");
                    power(h, l, false);
                    power(h, sel, false);
                },
                () -> h.assertTrue(sent(h, pos, FRONT) == 0, "without select the right input is ignored"));
    }

    public static void synchronizer(GameTestHelper h) {
        BlockPos pos = centre(h), l = pos.relative(LEFT), r = pos.relative(RIGHT), b = pos.relative(BACK);
        part(h, pos, Part.SYNC, FRONT);
        int[] t = trace(h, 2, 72, () -> sent(h, pos, FRONT));
        h.runAfterDelay(2, () -> { power(h, l, true); power(h, r, true); });
        h.runAfterDelay(21, () -> power(h, b, true));
        h.runAfterDelay(36, () -> power(h, b, false));
        h.runAfterDelay(38, () -> power(h, b, true));
        h.runAfterDelay(51, () -> { power(h, l, false); power(h, r, false); power(h, b, false); });
        h.runAfterDelay(55, () -> { power(h, l, true); power(h, r, true); power(h, b, true); });
        h.runAfterDelay(73, () -> {
            h.assertTrue(highs(t, 2, 20) == 0, "two of three inputs give nothing");
            h.assertTrue(highs(t, 21, 35) == Logic.PULSE_LEN, "all three inputs give one pulse, saw " + highs(t, 21, 35));
            h.assertTrue(highs(t, 36, 50) == 0, "it does not fire again until every input has dropped");
            h.assertTrue(highs(t, 55, 72) == Logic.PULSE_LEN, "after all inputs drop it fires again, saw " + highs(t, 55, 72));
            h.succeed();
        });
    }

    public static void randomizer(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        part(h, pos, Part.RANDOM, FRONT);
        int n = 30;
        int[] t = trace(h, 1, 4 * n + 2, () -> sent(h, pos, FRONT));
        for (int k = 0; k < n; k++) {
            h.runAfterDelay(4 * k + 2, () -> power(h, rear, true));
            h.runAfterDelay(4 * k + 4, () -> power(h, rear, false));
        }
        h.runAfterDelay(4 * n + 3, () -> {
            boolean on = false, off = false;
            for (int k = 0; k < n; k++) {
                int v = t[4 * k + 3], held = t[4 * k + 5];
                h.assertTrue(v == 0 || v == 15, "each rising edge gives 0 or 15, gave " + v);
                h.assertTrue(held == v, "a falling edge leaves the output alone");
                on |= v == 15;
                off |= v == 0;
            }
            h.assertTrue(on && off, "thirty rising edges give both outcomes");
            h.succeed();
        });
    }

    // ---- living parts ----

    public static void slowOoze(GameTestHelper h) {
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.SLOW_OOZE, FRONT);
        f.setting = 3;
        int[] lo = {15, 15}, hi = {0, 0};
        Direction[] sides = {FRONT, RIGHT};
        for (int t = 1; t <= 120; t++) {
            h.runAfterDelay(t, () -> {
                for (int i = 0; i < 2; i++) {
                    int v = sent(h, pos, sides[i]);
                    lo[i] = Math.min(lo[i], v);
                    hi[i] = Math.max(hi[i], v);
                }
                h.assertTrue(sent(h, pos, LEFT) == 0, "a slow ooze has no left output");
                h.assertTrue(sent(h, pos, BACK) == 0, "nothing out of the back");
            });
        }
        h.runAfterDelay(121, () -> {
            for (int i = 0; i < 2; i++) h.assertTrue(hi[i] - lo[i] >= 3, "output toward " + sides[i] + " drifts: " + lo[i] + ".." + hi[i]);
            h.succeed();
        });
    }

    /** Charge updates from rest until the blob fires with a steady excitation. */
    static int sparkSteps(CircuitTimings t, int excite) {
        double v = 0;
        int n = 0;
        while (v < t.sparkThreshold && n < 1000) {
            v = Living.spark(v, excite, 0, t.sparkLeakPercent, t.sparkThreshold);
            n++;
        }
        return n;
    }

    public static void sparkBlob(GameTestHelper h) {
        BlockPos pos = centre(h), l = pos.relative(LEFT), r = pos.relative(RIGHT), b = pos.relative(BACK);
        part(h, pos, Part.SPARK_BLOB, FRONT);
        CircuitTimings ct = CircuitTimings.of(h.getLevel());
        int one = sparkSteps(ct, 15), two = sparkSteps(ct, 30), pulse = ct.sparkPulseTicks, rest = ct.sparkRestTicks;
        int[] t = trace(h, 1, 230, () -> sent(h, pos, FRONT));
        h.runAfterDelay(21, () -> power(h, l, true));
        h.runAfterDelay(92, () -> power(h, l, false));
        h.runAfterDelay(112, () -> { power(h, l, true); power(h, b, true); });
        h.runAfterDelay(171, () -> { power(h, b, false); power(h, r, true); });
        h.runAfterDelay(231, () -> {
            h.assertTrue(highs(t, 1, 20) == 0, "no input, no spikes");
            List<Integer> up = rises(t, 21, 91);
            h.assertTrue(up.size() >= 3, "a steady side input makes repeated spikes, saw " + up.size());
            h.assertTrue(within(up.get(0) - 21, one - 1, one + 1), "first spike after " + one + " ticks of charge, came after " + (up.get(0) - 21));
            for (int i = 1; i < up.size(); i++) {
                h.assertTrue(up.get(i) - up.get(i - 1) == pulse + rest + one - 1, "spikes " + (pulse + rest + one - 1) + " ticks apart, saw " + (up.get(i) - up.get(i - 1)));
            }
            for (int s : up) if (s + pulse < 92) h.assertTrue(width(t, s, 230) == pulse, "each spike lasts " + pulse + " ticks");
            h.assertTrue(highs(t, 114, 170) == 0, "an equal signal at the back holds it quiet");
            List<Integer> fast = rises(t, 171, 230);
            h.assertTrue(fast.size() >= 2, "both sides together keep spiking");
            for (int i = 1; i < fast.size(); i++) {
                h.assertTrue(fast.get(i) - fast.get(i - 1) == pulse + rest + two - 1, "both sides add up: spikes " + (pulse + rest + two - 1) + " ticks apart, saw " + (fast.get(i) - fast.get(i - 1)));
            }
            h.succeed();
        });
    }

    public static void axonStrip(GameTestHelper h) {
        CircuitTimings ct = CircuitTimings.of(h.getLevel());
        h.assertTrue(ct.axonThreshold > 5 && ct.axonThreshold <= 8, "this check expects a threshold between 6 and 8");
        int pulse = ct.sparkPulseTicks, delay = ct.axonDelayTicks;
        // A: fed through a comparator reading a composter, to try levels either side of the threshold
        BlockPos a = centre(h), src = a.relative(BACK), bin = src.relative(BACK);
        part(h, a, Part.AXON_STRIP, FRONT);
        face(h, src, Face.COMPARATOR, 0, FRONT, 0);
        composter(h, bin, 5);
        int[] ta = trace(h, 1, 80, () -> sent(h, a, FRONT));
        h.runAfterDelay(41, () -> composter(h, bin, 8));
        // B: a plain full signal, to check the delay and the rest after a spike
        BlockPos b = h.absolutePos(new BlockPos(1, 2, 1)), rb = b.relative(BACK);
        part(h, b, Part.AXON_STRIP, FRONT);
        int[] tb = trace(h, 5, 50, () -> sent(h, b, FRONT));
        h.runAfterDelay(5, () -> power(h, rb, true));
        h.runAfterDelay(14, () -> power(h, rb, false));
        h.runAfterDelay(16, () -> power(h, rb, true));
        h.runAfterDelay(30, () -> power(h, rb, false));
        h.runAfterDelay(32, () -> power(h, rb, true));
        h.runAfterDelay(81, () -> {
            h.assertTrue(highs(ta, 1, 40) == 0, "a level below the threshold never fires");
            List<Integer> up = rises(ta, 41, 80);
            h.assertTrue(up.size() == 1, "reaching the threshold fires exactly once while held, fired " + up.size());
            h.assertTrue(width(ta, up.get(0), 80) == pulse, "the spike lasts " + pulse + " ticks");
            List<Integer> ub = rises(tb, 5, 50);
            h.assertTrue(ub.size() == 2, "a rise during the rest is ignored: expected two spikes, saw " + ub.size());
            h.assertTrue(within(ub.get(0) - 5, delay, delay + 1), "the spike follows the input after " + delay + " ticks, took " + (ub.get(0) - 5));
            h.assertTrue(within(ub.get(1) - 32, delay, delay + 1), "a rise after the rest fires again after " + delay + " ticks, took " + (ub.get(1) - 32));
            for (int s : ub) h.assertTrue(width(tb, s, 50) == pulse, "each spike lasts " + pulse + " ticks");
            h.succeed();
        });
    }

    public static void fadeGel(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        part(h, pos, Part.FADE_GEL, FRONT);
        double tau = CircuitTimings.of(h.getLevel()).value(Part.FADE_GEL, 0) * 20.0 / 3.0;
        double zero = tau * Math.log(30);
        int off = 15, end = off + (int) Math.ceil(zero) + 10;
        int[] t = trace(h, 5, end, () -> sent(h, pos, FRONT));
        h.runAfterDelay(5, () -> power(h, rear, true));
        h.runAfterDelay(off, () -> {
            h.assertTrue(t[off - 1] == 15, "the gel rises to its input at once");
            power(h, rear, false);
        });
        h.runAfterDelay(end + 1, () -> {
            h.assertTrue(first(t, 5, 8, 15) > 0, "the gel reaches 15 within two ticks");
            int levels = 0;
            for (int k = off + 1; k <= end; k++) {
                h.assertTrue(t[k] <= t[k - 1], "the gel only falls once its input is gone");
                if (t[k] > 0 && t[k] < 15 && t[k] != t[k - 1]) levels++;
            }
            h.assertTrue(levels >= 5, "the gel steps down through the levels, saw " + levels);
            int z = first(t, off, end, 0) - off;
            h.assertTrue(within(z, (int) Math.floor(zero) - 1, (int) Math.ceil(zero) + 1), "the gel empties in about " + Math.round(zero) + " ticks, took " + z);
            h.succeed();
        });
    }

    public static void bitStrip(GameTestHelper h) {
        BlockPos pos = centre(h), data = pos.relative(LEFT), lock = pos.relative(RIGHT), clk = pos.relative(BACK);
        Face f = part(h, pos, Part.BIT_STRIP, FRONT);
        List<Runnable> st = new ArrayList<>();
        int[] bits = {1, 0, 1, 1, 0, 0, 0, 0};
        for (int i = 0; i < bits.length; i++) {
            int k = i;
            st.add(() -> power(h, data, bits[k] == 1));
            st.add(() -> power(h, clk, true));
            st.add(() -> {
                power(h, clk, false);
                if (k == 3) h.assertTrue(f.count == 0b1011 && sent(h, pos, FRONT) == 0, "four clocks shift in 1011, register " + f.count);
            });
        }
        st.add(() -> {
            h.assertTrue(f.count == 0b10110000 && sent(h, pos, FRONT) == 11, "the top four bits drive the output, sent " + sent(h, pos, FRONT));
            power(h, lock, true);
            power(h, data, false);
        });
        st.add(() -> power(h, clk, true));
        st.add(() -> {
            power(h, clk, false);
            power(h, lock, false);
            h.assertTrue(f.count == 0b01100001 && sent(h, pos, FRONT) == 6, "lock loops the top bit around, register " + f.count);
            f.setting = 1;
        });
        st.add(() -> power(h, clk, true));
        st.add(() -> {
            power(h, clk, false);
            h.assertTrue(f.count == 0b11000011 && sent(h, pos, FRONT) == 12, "mutate mode feeds back taps 7, 5, 4 and 3, register " + f.count);
        });
        steps(h, 3, st.toArray(new Runnable[0]));
    }

    public static void memoryVein(GameTestHelper h) {
        BlockPos pos = centre(h), fwd = pos.relative(BACK), back = pos.relative(FRONT);
        Face f = part(h, pos, Part.MEMORY_VEIN, FRONT);
        CircuitTimings ct = CircuitTimings.of(h.getLevel());
        int start = (int) Math.round(15 * ct.veinStartPercent / 100.0);
        int[] early = new int[1], grown = new int[1];
        double[] gain = new double[2];
        h.runAfterDelay(5, () -> power(h, fwd, true));
        h.runAfterDelay(10, () -> {
            early[0] = sent(h, pos, FRONT);
            gain[0] = f.getD(0);
            h.assertTrue(within(early[0], start - 1, start + 1), "a fresh vein passes about " + ct.veinStartPercent + "% of its input, sent " + early[0]);
        });
        h.runAfterDelay(150, () -> {
            grown[0] = sent(h, pos, FRONT);
            gain[1] = f.getD(0);
            h.assertTrue(gain[1] > gain[0] && grown[0] >= early[0] + 2, "use strengthens the vein: " + early[0] + " to " + grown[0]);
            power(h, fwd, false);
            power(h, back, true);
        });
        h.runAfterDelay(300, () -> {
            h.assertTrue(f.getD(0) < gain[1], "a signal coming back the other way weakens the vein");
            power(h, back, false);
            power(h, fwd, true);
        });
        h.runAfterDelay(305, () -> {
            int now = sent(h, pos, FRONT);
            h.assertTrue(now < grown[0] - 1, "the weakened vein passes less than before: " + now + " after " + grown[0]);
            h.succeed();
        });
    }

    // ---- paste, sticky repeater, sticky comparator ----

    public static void paste(GameTestHelper h) {
        BlockPos a = centre(h), b = a.relative(RIGHT), src = a.relative(LEFT);
        int arms = bit(LEFT) | bit(RIGHT);
        Face fa = face(h, a, Face.PASTE, 0, FRONT, arms);
        Face fb = face(h, b, Face.PASTE, 0, FRONT, arms);
        steps(h, 4,
                () -> power(h, src, true),
                () -> {
                    h.assertTrue(fa.power == 15 && fb.power == 14, "paste loses one level per step: " + fa.power + ", " + fb.power);
                    h.assertTrue(sent(h, b, RIGHT) == 14, "the trail end powers the block it points at");
                    h.assertTrue(sent(h, b, FRONT) == 0, "paste does not power sides it has no arm toward");
                    power(h, src, false);
                },
                () -> h.assertTrue(fa.power == 0 && fb.power == 0 && sent(h, b, RIGHT) == 0, "the trail empties when its source goes"));
    }

    public static void stickyRepeater(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK), locker = pos.relative(LEFT), lockSrc = locker.relative(LEFT);
        Face f = face(h, pos, Face.REPEATER, 0, FRONT, 0);
        f.delay = 2;
        Face lk = face(h, locker, Face.REPEATER, 0, LEFT.getOpposite(), 0);
        int d = f.delay * Logic.REPEATER_STEP;
        int[] t = trace(h, 5, 30, () -> sent(h, pos, FRONT));
        int[] p = trace(h, 80, 100, () -> sent(h, pos, FRONT));
        h.runAfterDelay(5, () -> power(h, rear, true));
        h.runAfterDelay(16, () -> power(h, rear, false));
        h.runAfterDelay(31, () -> {
            int up = first(t, 5, 15, 15) - 5, down = first(t, 16, 30, 0) - 16;
            h.assertTrue(within(up, d, d + 1), "delay 2 turns on after " + d + " ticks, took " + up);
            h.assertTrue(within(down, d, d + 1), "delay 2 turns off after " + d + " ticks, took " + down);
            power(h, rear, true);
        });
        h.runAfterDelay(41, () -> {
            h.assertTrue(sent(h, pos, FRONT) == 15, "on again before locking");
            power(h, lockSrc, true);
        });
        h.runAfterDelay(51, () -> {
            h.assertTrue(lk.power == 15 && f.locked, "a powered repeater pointing at its side locks it");
            power(h, rear, false);
        });
        h.runAfterDelay(63, () -> {
            h.assertTrue(sent(h, pos, FRONT) == 15, "a locked repeater holds its output");
            power(h, lockSrc, false);
        });
        h.runAfterDelay(77, () -> h.assertTrue(!f.locked && sent(h, pos, FRONT) == 0, "unlocked, it follows its input again"));
        h.runAfterDelay(80, () -> power(h, rear, true));
        h.runAfterDelay(81, () -> power(h, rear, false));
        h.runAfterDelay(101, () -> {
            h.assertTrue(highs(p, 80, 100) == d, "a one-tick input is stretched to the delay, " + d + " ticks; saw " + highs(p, 80, 100));
            h.succeed();
        });
    }

    public static void stickyComparator(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK), side = pos.relative(LEFT), sideBin = side.relative(LEFT);
        Face f = face(h, pos, Face.COMPARATOR, 0, FRONT, 0);
        f.mode = 1;
        face(h, side, Face.COMPARATOR, 0, LEFT.getOpposite(), 0);
        composter(h, sideBin, 6);
        power(h, rear, true);
        steps(h, 10,
                () -> {
                    h.assertTrue(sent(h, side, LEFT.getOpposite()) == 6, "a comparator reads a composter's fill level");
                    h.assertTrue(sent(h, pos, FRONT) == 9, "subtract mode takes the side from the back: 15 - 6, sent " + sent(h, pos, FRONT));
                    f.mode = 0;
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "compare mode passes the back when it is at least the side");
                    composter(h, rear, 5);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "compare mode gives nothing when the back (5) is below the side (6)");
                    composter(h, rear, 8);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 8, "compare mode passes the back level 8");
                    f.mode = 1;
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 2, "subtract mode gives 8 - 6");
                    h.getLevel().setBlock(sideBin, Blocks.AIR.defaultBlockState(), 3);
                },
                () -> h.assertTrue(sent(h, pos, FRONT) == 8, "with no side signal the back passes whole"));
    }

    public static void beatMixer(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH, left = Dirs.side(Direction.DOWN, front, 1);
        part(h, pos, Part.BEAT_MIXER, front);
        BlockPos clock = pos.relative(left);
        h.runAfterDelay(2, () -> level.setBlock(clock, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3));
        h.runAfterDelay(4, () -> {
            h.assertTrue(sent(h, pos, front) == 1, "one beat on A sets the divide-by-two step");
            level.setBlock(clock, Blocks.AIR.defaultBlockState(), 3);
        });
        h.runAfterDelay(6, () -> level.setBlock(clock, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3));
        h.runAfterDelay(8, () -> {
            h.assertTrue(sent(h, pos, front) == 2, "a second beat moves to the divide-by-four step");
            level.setBlock(pos.relative(front.getOpposite()), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(sent(h, pos, front) == 0, "the back input resets both counters");
            h.succeed();
        });
    }

    public static void beatFollower(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH;
        part(h, pos, Part.BEAT_FOLLOWER, front);
        int[] seen = new int[2];
        for (int t = 1; t <= 45; t++) {
            h.runAfterDelay(t, () -> seen[sent(h, pos, front) > 0 ? 1 : 0]++);
        }
        h.runAfterDelay(46, () -> {
            h.assertTrue(seen[0] > 5 && seen[1] > 5, "with no input it keeps its own beat: " + seen[0] + " off, " + seen[1] + " on");
            h.assertTrue(sent(h, pos, front.getOpposite()) == 0, "nothing out of the back");
            h.succeed();
        });
    }

    public static void boingGel(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH;
        part(h, pos, Part.BOING_GEL, front);
        int[] lo = {15}, hi = {0};
        h.runAfterDelay(2, () -> level.setBlock(pos.relative(front.getOpposite()), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3));
        for (int t = 3; t <= 12; t++) {
            h.runAfterDelay(t, () -> {
                int v = sent(h, pos, front);
                lo[0] = Math.min(lo[0], v);
                hi[0] = Math.max(hi[0], v);
            });
        }
        h.runAfterDelay(13, () -> h.assertTrue(hi[0] > 9 && lo[0] < 6, "a strike rings above and below the middle: " + lo[0] + ".." + hi[0]));
        h.runAfterDelay(40, () -> {
            h.assertTrue(sent(h, pos, front) == 0, "the ring dies out");
            h.succeed();
        });
    }

    public static void switchableGate(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH, left = Dirs.side(Direction.DOWN, front, 1), right = Dirs.side(Direction.DOWN, front, -1);
        Face f = part(h, pos, Part.SWITCHABLE_GATE, front);
        level.setBlock(pos.relative(left), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        h.runAfterDelay(5, () -> {
            h.assertTrue(f.count == 0 && sent(h, pos, front) == 0, "no selector is AND, so A alone gives nothing");
            level.setBlock(pos.relative(front.getOpposite()), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(f.count == 7 && sent(h, pos, front) == 0, "a full selector is A = B, and 15 is not 0");
            level.setBlock(pos.relative(right), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(sent(h, pos, front) == 15, "equal inputs pass A = B");
            h.succeed();
        });
    }

    public static void encoder(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH, left = Dirs.side(Direction.DOWN, front, 1), right = Dirs.side(Direction.DOWN, front, -1);
        BlockPos back = pos.relative(front.getOpposite());
        Face f = part(h, pos, Part.ENCODER, front);
        level.setBlock(pos.relative(left), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        level.setBlock(pos.relative(right), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        h.runAfterDelay(5, () -> {
            h.assertTrue(sent(h, pos, front) == 5, "left (1) and right (4) give 5, got " + sent(h, pos, front));
            level.setBlock(back, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(sent(h, pos, front) == 7, "all three bits give 7, got " + sent(h, pos, front));
            f.setting = 2;
            for (BlockPos q : new BlockPos[] {pos.relative(left), pos.relative(right), back}) level.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
        });
        h.runAfterDelay(19, () -> {
            int v = sent(h, pos, front);
            h.assertTrue(v >= 3 && v <= 6, "glide walks down one level at a time, got " + v);
        });
        h.runAfterDelay(50, () -> {
            h.assertTrue(sent(h, pos, front) == 0, "glide settles on the new value");
            h.succeed();
        });
    }

    public static void analogMath(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH, left = Dirs.side(Direction.DOWN, front, 1);
        Face f = part(h, pos, Part.ANALOG_MATH, front);
        level.setBlock(pos.relative(front.getOpposite()), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        h.runAfterDelay(5, () -> {
            h.assertTrue(sent(h, pos, front) == 15, "math adds A 15 and B 0");
            f.setting = 1;
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(sent(h, pos, front) == 0, "invert gives 15 minus the sum");
            f.setting = 2;
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(sent(h, pos, front) == 15, "cut passes A while B is low");
            level.setBlock(pos.relative(left), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(sent(h, pos, front) == 0, "cut drops to 0 once B is past halfway");
            h.succeed();
        });
    }

    public static void echoBlob(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH;
        BlockPos back = pos.relative(front.getOpposite());
        part(h, pos, Part.ECHO_BLOB, front);
        int[] early = {0}, echo = {0};
        h.runAfterDelay(2, () -> level.setBlock(back, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3));
        h.runAfterDelay(4, () -> level.setBlock(back, Blocks.AIR.defaultBlockState(), 3));
        for (int t = 3; t <= 9; t++) h.runAfterDelay(t, () -> early[0] = Math.max(early[0], sent(h, pos, front)));
        for (int t = 10; t <= 18; t++) h.runAfterDelay(t, () -> echo[0] = Math.max(echo[0], sent(h, pos, front)));
        h.runAfterDelay(30, () -> {
            h.assertTrue(early[0] == 0, "nothing comes out before the delay");
            h.assertTrue(echo[0] == 15, "the pulse comes back after the delay, got " + echo[0]);
            h.assertTrue(sent(h, pos, front) == 0, "a plain echo comes back once");
            h.succeed();
        });
    }

    public static void echoFeedback(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH;
        BlockPos back = pos.relative(front.getOpposite());
        Face f = part(h, pos, Part.ECHO_BLOB, front);
        f.setting = 1;
        boolean[] seen = new boolean[16];
        h.runAfterDelay(2, () -> level.setBlock(back, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3));
        h.runAfterDelay(4, () -> level.setBlock(back, Blocks.AIR.defaultBlockState(), 3));
        for (int t = 5; t <= 45; t++) h.runAfterDelay(t, () -> seen[sent(h, pos, front)] = true);
        h.runAfterDelay(80, () -> {
            h.assertTrue(seen[15] && seen[9] && seen[5], "feedback repeats the pulse at 15, then 9, then 5");
            h.assertTrue(sent(h, pos, front) == 0, "the repeats fade out");
            h.succeed();
        });
    }

    public static void splitGel(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH, left = Dirs.side(Direction.DOWN, front, 1), right = Dirs.side(Direction.DOWN, front, -1);
        BlockPos back = pos.relative(front.getOpposite());
        Face f = part(h, pos, Part.SPLIT_GEL, front);
        level.setBlock(back, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        h.runAfterDelay(3, () -> {
            h.assertTrue(sent(h, pos, front) == 8 && sent(h, pos, left) == 8 && sent(h, pos, right) == 8, "15 in gives half (8) out the front and both sides");
            h.assertTrue(sent(h, pos, front.getOpposite()) == 0, "nothing out of the back");
            f.setting = 1;
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(sent(h, pos, front) == 0, "inverted, a full input gives nothing");
            level.setBlock(back, Blocks.AIR.defaultBlockState(), 3);
        });
        h.runAfterDelay(9, () -> {
            h.assertTrue(sent(h, pos, front) == 8, "inverted, no input gives half");
            h.succeed();
        });
    }

    public static void lightSensor(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        Direction front = Direction.NORTH;
        Face f = part(h, pos, Part.LIGHT_SENSOR, front);
        level.setBlock(pos.relative(front, 2), Blocks.GLOWSTONE.defaultBlockState(), 3);
        int[] full = {0};
        // the new glowstone's light can take a few ticks to spread on a busy server, so wait for it (up to 40 ticks)
        stages(h, new int[] {4, 4, 1}, new int[] {40, 0, 37}, new BooleanSupplier[] {
                () -> sent(h, pos, front) >= 13, () -> true, () -> sent(h, pos, front) >= 14}, new Runnable[] {
                () -> {
                    full[0] = sent(h, pos, front);
                    h.assertTrue(full[0] >= 13, "glowstone two blocks away lights the part to at least 13, got " + full[0]);
                    f.setting = 1;
                },
                () -> {
                    int v = sent(h, pos, front);
                    h.assertTrue(v < full[0], "vactrol rises slowly, got " + v + " against " + full[0]);
                },
                () -> h.assertTrue(sent(h, pos, front) >= 14,
                        "vactrol reaches the light up to two blocks ahead, got " + sent(h, pos, front))});
    }

    // ---- wild parts ----

    public static void rateGel(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        part(h, pos, Part.RATE_GEL, FRONT);
        int window = CircuitTimings.of(h.getLevel()).value(Part.RATE_GEL, 0);
        h.assertTrue(window >= 10, "this check expects a window of at least 10 ticks");
        int[] t = trace(h, 1, 160, () -> sent(h, pos, FRONT));
        // ten full swings, one every two ticks
        for (int k = 0; k < 10; k++) {
            boolean on = k % 2 == 0;
            h.runAfterDelay(5 + 2 * k, () -> power(h, rear, on));
        }
        h.runAfterDelay(30, () -> power(h, rear, true));
        h.runAfterDelay(161, () -> {
            h.assertTrue(highs(t, 1, 4) == 0, "no movement, no output");
            int peak = 0;
            for (int k = 5; k <= 26; k++) peak = Math.max(peak, t[k]);
            h.assertTrue(peak >= 5, "ten fast swings push the rate up, peak " + peak);
            h.assertTrue(t[160] == 0, "a steady input lets the rate fall back to 0, still " + t[160]);
            for (int k = 32; k <= 160; k++) h.assertTrue(t[k] <= t[k - 1], "with a steady input the rate only falls");
            h.succeed();
        });
    }

    public static void dripOscillator(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        part(h, pos, Part.DRIP_OSCILLATOR, FRONT);
        CircuitTimings ct = CircuitTimings.of(h.getLevel());
        int fast = ct.dripFastTicks, pulse = ct.dripPulseTicks;
        h.assertTrue(ct.dripSlowTicks > 40, "this check expects the slow drip to take over 40 ticks");
        int[] t = trace(h, 1, 100, () -> sent(h, pos, FRONT));
        int[] ramp = trace(h, 1, 100, () -> sent(h, pos, RIGHT));
        h.runAfterDelay(40, () -> power(h, rear, true));
        h.runAfterDelay(101, () -> {
            h.assertTrue(highs(t, 1, 38) == 0, "with no input the drip is slow: no drop in the first 38 ticks");
            List<Integer> up = rises(t, 50, 100);
            h.assertTrue(up.size() >= 50 / fast - 2, "a full input drips every " + fast + " ticks, saw " + up.size());
            for (int i = 1; i < up.size(); i++) h.assertTrue(up.get(i) - up.get(i - 1) == fast, "drops " + fast + " ticks apart, saw " + (up.get(i) - up.get(i - 1)));
            for (int u : up) if (u + pulse < 100) h.assertTrue(width(t, u, 100) == pulse, "each drop lasts " + pulse + " ticks");
            java.util.Set<Integer> levels = new java.util.HashSet<>();
            for (int k = 50; k <= 100; k++) levels.add(ramp[k]);
            h.assertTrue(levels.size() >= 3, "the right side ramps through levels, saw " + levels);
            h.assertTrue(sent(h, pos, LEFT) == 0 && sent(h, pos, BACK) == 0, "nothing out of the left or back");
            h.succeed();
        });
    }

    public static void snapGel(GameTestHelper h) {
        BlockPos pos = centre(h), src = pos.relative(BACK), bin = src.relative(BACK), clk = pos.relative(LEFT);
        Face f = part(h, pos, Part.SNAP_GEL, FRONT);
        face(h, src, Face.COMPARATOR, 0, FRONT, 0);
        CircuitTimings ct = CircuitTimings.of(h.getLevel());
        int[] major = ct.snapSets[0];
        int free = ct.snapFreeTicks;
        composter(h, bin, 3);
        h.runAfterDelay(5, () -> h.assertTrue(sent(h, pos, FRONT) == Living.snap(3, major), "3 snaps to " + Living.snap(3, major) + ", sent " + sent(h, pos, FRONT)));
        h.runAfterDelay(6, () -> composter(h, bin, 6));
        h.runAfterDelay(11, () -> {
            h.assertTrue(sent(h, pos, FRONT) == Living.snap(6, major), "6 snaps to " + Living.snap(6, major) + ", sent " + sent(h, pos, FRONT));
            f.setting = 5;
        });
        h.runAfterDelay(14, () -> {
            int want = Living.snap(6, Living.crushSet(ct.snapCrush[1]));
            h.assertTrue(sent(h, pos, FRONT) == want, "crushed to " + ct.snapCrush[1] + " levels, 6 gives " + want + ", sent " + sent(h, pos, FRONT));
            f.setting = 0;
            composter(h, bin, 3);
        });
        h.runAfterDelay(20, () -> power(h, clk, true));
        h.runAfterDelay(22, () -> {
            power(h, clk, false);
            composter(h, bin, 5); // not 7: a level-7 composter ripens to 8 on its own
        });
        h.runAfterDelay(28, () -> h.assertTrue(sent(h, pos, FRONT) == Living.snap(3, major), "a clock holds the snapped level while the input moves, sent " + sent(h, pos, FRONT)));
        h.runAfterDelay(20 + free + 5, () -> {
            h.assertTrue(sent(h, pos, FRONT) == Living.snap(5, major), "after " + free + " ticks the hold lets go and it follows again, sent " + sent(h, pos, FRONT));
            h.succeed();
        });
    }

    public static void bounceBlob(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        Face f = part(h, pos, Part.BOUNCE_BLOB, FRONT);
        CircuitTimings ct = CircuitTimings.of(h.getLevel());
        int n = ct.bounceCounts[0];
        int[] t = trace(h, 1, 150, () -> sent(h, pos, FRONT));
        int[] side = trace(h, 1, 150, () -> Math.min(sent(h, pos, LEFT), sent(h, pos, RIGHT)));
        h.runAfterDelay(2, () -> power(h, rear, true));
        h.runAfterDelay(4, () -> power(h, rear, false));
        h.runAfterDelay(74, () -> f.setting = 3);
        h.runAfterDelay(76, () -> power(h, rear, true));
        h.runAfterDelay(78, () -> power(h, rear, false));
        h.runAfterDelay(151, () -> {
            List<Integer> up = rises(t, 1, 73);
            h.assertTrue(up.size() == n, "one trigger gives " + n + " bounces, saw " + up.size());
            h.assertTrue(t[up.get(0)] == 15, "the first bounce is full strength, got " + t[up.get(0)]);
            for (int i = 1; i < up.size(); i++) h.assertTrue(t[up.get(i)] < t[up.get(i - 1)], "each bounce is weaker than the one before");
            for (int i = 2; i < up.size(); i++) h.assertTrue(up.get(i) - up.get(i - 1) < up.get(i - 1) - up.get(i - 2), "the gaps shrink");
            List<Integer> end = rises(side, 1, 73);
            h.assertTrue(end.size() == 1 && end.get(0) > up.get(up.size() - 1), "both sides pulse once after the last bounce, saw " + end);
            List<Integer> rev = rises(t, 75, 150);
            h.assertTrue(rev.size() == n, "reversed, still " + n + " bounces, saw " + rev.size());
            h.assertTrue(t[rev.get(0)] < 15 && t[rev.get(rev.size() - 1)] == 15, "reversed, the strong hit comes last");
            h.assertTrue(sent(h, pos, BACK) == 0, "nothing out of the back");
            h.succeed();
        });
    }

    public static void fireflyGel(GameTestHelper h) {
        BlockPos a = centre(h), b = a.relative(RIGHT), c = h.absolutePos(new BlockPos(1, 2, 1)), cr = c.relative(BACK);
        part(h, a, Part.FIREFLY_GEL, FRONT);
        part(h, b, Part.FIREFLY_GEL, FRONT);
        Face fc = part(h, c, Part.FIREFLY_GEL, FRONT);
        int end = 560;
        int[] ta = trace(h, 1, end, () -> sent(h, a, LEFT));
        int[] tb = trace(h, 1, end, () -> sent(h, b, RIGHT));
        long[] poweredAt = new long[1];
        h.runAfterDelay(20, () -> {
            poweredAt[0] = h.getLevel().getGameTime();
            power(h, cr, true);
        });
        h.runAfterDelay(23, () -> h.assertTrue(fc.getL(2) >= poweredAt[0] && sent(h, c, LEFT) == 15,
                "a rising back input makes it flash at once, last flash " + fc.getL(2) + " after power at " + poweredAt[0]));
        h.runAfterDelay(end + 1, () -> {
            List<Integer> fa = rises(ta, 400, end), fb = rises(tb, 400, end);
            h.assertTrue(fa.size() >= 2 && fb.size() >= 2, "both fireflies keep flashing");
            for (int x : fa) {
                boolean near = false;
                for (int y : fb) near |= Math.abs(x - y) <= 1;
                h.assertTrue(near, "two fireflies side by side flash together after a while: " + fa + " against " + fb);
            }
            h.succeed();
        });
    }

    public static void gloopHunt(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK), cull = pos.relative(LEFT);
        part(h, pos, Part.GLOOP_HUNT, FRONT);
        int cycle = CircuitTimings.of(h.getLevel()).gloopCycleSeconds * 20;
        int end = cycle + 40;
        int[] prey = trace(h, 1, end, () -> sent(h, pos, FRONT));
        int[] pred = trace(h, 1, end, () -> sent(h, pos, RIGHT));
        h.runAfterDelay(6, () -> power(h, rear, true));
        h.runAfterDelay(9, () -> power(h, cull, true));
        h.runAfterDelay(end + 1, () -> {
            h.assertTrue(prey[8] - prey[5] >= 3, "food at the back adds prey: " + prey[5] + " to " + prey[8]);
            h.assertTrue(pred[8] - pred[11] >= 2, "a cull on the left takes predators: " + pred[8] + " to " + pred[11]);
            int plo = 15, phi = 0, qlo = 15, qhi = 0;
            for (int k = 12; k <= end; k++) {
                plo = Math.min(plo, prey[k]);
                phi = Math.max(phi, prey[k]);
                qlo = Math.min(qlo, pred[k]);
                qhi = Math.max(qhi, pred[k]);
            }
            h.assertTrue(phi - plo >= 5, "prey rise and fall, " + plo + ".." + phi);
            h.assertTrue(qhi - qlo >= 5, "predators rise and fall, " + qlo + ".." + qhi);
            h.assertTrue(sent(h, pos, LEFT) == 0 && sent(h, pos, BACK) == 0, "nothing out of the left or back");
            h.succeed();
        });
    }

    public static void benjoBlob(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        Face f = part(h, pos, Part.BENJO_BLOB, FRONT);
        int hold = CircuitTimings.of(h.getLevel()).benjoHoldTicks;
        h.assertTrue(hold > 25, "this check expects the clock hold to be over 25 ticks");
        int[] main = trace(h, 1, 300, () -> sent(h, pos, FRONT));
        int[] rung = trace(h, 1, 300, () -> sent(h, pos, RIGHT));
        int[] reg = new int[2];
        h.runAfterDelay(200, () -> f.setting = 3);
        h.runAfterDelay(210, () -> power(h, rear, true));
        h.runAfterDelay(212, () -> {
            power(h, rear, false);
            reg[0] = f.count & 255;
        });
        h.runAfterDelay(225, () -> power(h, rear, true));
        h.runAfterDelay(227, () -> {
            power(h, rear, false);
            reg[1] = f.count & 255;
        });
        h.runAfterDelay(301, () -> {
            java.util.Set<Integer> rv = new java.util.HashSet<>();
            for (int k = 1; k <= 200; k++) rv.add(rung[k]);
            h.assertTrue(rv.size() >= 3, "the rungler wanders over several levels, saw " + rv);
            java.util.Set<Integer> widths = new java.util.HashSet<>();
            for (int u : rises(main, 1, 190)) widths.add(width(main, u, 200));
            h.assertTrue(widths.size() >= 2, "the rungler bends oscillator A's speed, widths " + widths);
            for (int k = 213; k <= 224; k++) h.assertTrue(rung[k] == rung[213], "while the back clock holds, oscillator B does not shift the register");
            int r = reg[0];
            h.assertTrue(reg[1] == ((r << 1 | r >> 7) & 255), "locked, one back clock turns the register by one: " + r + " then " + reg[1]);
            h.succeed();
        });
    }

    public static void rippleSkin(GameTestHelper h) {
        BlockPos[] row = new BlockPos[5];
        for (int i = 0; i < 5; i++) {
            row[i] = h.absolutePos(new BlockPos(1 + i, 2, 3));
            part(h, row[i], Part.RIPPLE_SKIN, FRONT);
        }
        BlockPos poke = row[0].relative(BACK);
        int end = 450;
        int[] near = trace(h, 1, end, () -> sent(h, row[0], FRONT));
        int[] far = trace(h, 1, end, () -> sent(h, row[4], FRONT));
        h.runAfterDelay(5, () -> power(h, poke, true));
        h.runAfterDelay(end + 1, () -> {
            h.assertTrue(highs(near, 1, 4) == 0 && highs(far, 1, 4) == 0, "a still skin sends nothing");
            int peak = 0;
            for (int k = 5; k <= 9; k++) peak = Math.max(peak, near[k]);
            h.assertTrue(peak >= 10, "a poke lifts the poked tile, peak " + peak);
            int arrive = -1;
            for (int k = 6; k <= end; k++) if (far[k] > 0) { arrive = k; break; }
            h.assertTrue(arrive > 5 && arrive < 60, "the wave reaches the far end of the row, at " + arrive);
            h.assertTrue(near[end] == 0 && far[end] == 0, "the ripples die away");
            h.assertTrue(sent(h, row[2], BACK) == 0, "nothing out of the back");
            h.succeed();
        });
    }

    public static void segmentDrip(GameTestHelper h) {
        Direction east = Direction.EAST;
        BlockPos s1 = h.absolutePos(new BlockPos(2, 2, 3)), s2 = s1.relative(east), s3 = s2.relative(east), gate = s1.relative(Direction.WEST);
        Face a = part(h, s1, Part.SEGMENT_DRIP, east), b = part(h, s2, Part.SEGMENT_DRIP, east), c = part(h, s3, Part.SEGMENT_DRIP, east);
        a.setting = 0;
        b.setting = 4;
        c.setting = 6;
        a.delay = b.delay = c.delay = 1;
        CircuitTimings ct = CircuitTimings.of(h.getLevel());
        int d = ct.segmentTicks[0], top = ct.segmentLevels[0], step = ct.segmentLevels[1];
        h.assertTrue(d >= 8 && top > step && step > 0, "this check expects a first segment time of 8+ ticks and a step level below the ramp top");
        int end = 10 + 3 * d + 30;
        int[] lv = trace(h, 1, end + 3 * d, () -> sent(h, s3, east));
        int[] head = trace(h, 1, end, () -> sent(h, s1, Direction.NORTH));
        int[] mid = trace(h, 1, end, () -> sent(h, s2, Direction.SOUTH));
        h.runAfterDelay(10, () -> power(h, gate, true));
        h.runAfterDelay(12, () -> power(h, gate, false));
        h.runAfterDelay(end, () -> power(h, gate, true));
        h.runAfterDelay(end + 3 * d, () -> {
            h.assertTrue(highs(lv, 1, 9) == 0, "nothing runs before the gate");
            int midRamp = lv[10 + d / 2];
            h.assertTrue(midRamp > 0 && midRamp < top, "half way through the first segment the level is part way up, got " + midRamp);
            h.assertTrue(lv[10 + d + d / 2] == top, "the hold segment keeps " + top + ", got " + lv[10 + d + d / 2]);
            h.assertTrue(lv[10 + 2 * d + d / 2] == step, "the step segment jumps to " + step + ", got " + lv[10 + 2 * d + d / 2]);
            h.assertTrue(lv[end - 1] == step, "with the gate gone the chain stops and keeps its last level, got " + lv[end - 1]);
            h.assertTrue(!rises(head, 10 + d - 2, 10 + d + 3).isEmpty(), "the first segment sends an end pulse out of its side");
            h.assertTrue(!rises(mid, 10 + 2 * d - 2, 10 + 2 * d + 3).isEmpty(), "the second segment sends its end pulse in turn");
            int peak = 0;
            for (int k = end + 1; k < end + 3 * d; k++) peak = Math.max(peak, lv[k]);
            h.assertTrue(peak == top, "a new gate runs the chain again, peak " + peak);
            h.succeed();
        });
    }

    // ---- 1.4.0 changes ----

    /** Boing Gel steps a quarter turn a tick, so 2-tick redstone can follow it, and even the longest ring dies. */
    public static void boingStep(GameTestHelper h) {
        CircuitTimings t = CircuitTimings.of(h.getLevel());
        h.assertTrue(t.boingStepDegrees == 90, "the default step is 90 degrees, got " + t.boingStepDegrees);
        for (int i = 0; i < t.settingCount(Part.BOING_GEL); i++) {
            h.assertTrue(t.value(Part.BOING_GEL, i) <= CircuitTimings.BOING_MAX_DECAY, "no decay setting rings forever");
        }
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.BOING_GEL, FRONT);
        f.setting = t.settingCount(Part.BOING_GEL) - 1;
        int[] r = trace(h, 1, 150, () -> sent(h, pos, FRONT));
        h.runAfterDelay(2, () -> power(h, pos.relative(BACK), true));
        h.runAfterDelay(151, () -> {
            int strike = first(r, 0, 20, 15);
            h.assertTrue(strike > 0, "the strike rings at full");
            h.assertTrue(within(r[strike + 1], 6, 9), "a quarter turn later it sits mid-way, got " + r[strike + 1]);
            h.assertTrue(r[strike + 2] < 4, "half a turn later it is low, got " + r[strike + 2]);
            h.assertTrue(r[strike + 4] > 11, "a full turn later it is high again, got " + r[strike + 4]);
            h.assertTrue(r[strike + 30] > 0, "the longest setting still rings after 30 ticks");
            for (int k = strike + 70; k <= 150; k++) h.assertTrue(r[k] == 0, "the longest setting has died out by tick " + k);
            h.succeed();
        });
    }

    /** On a clock slower than the free time, Snap Gel holds each note until the next clock edge. */
    public static void snapSlowClock(GameTestHelper h) {
        BlockPos pos = centre(h), src = pos.relative(BACK), bin = src.relative(BACK), clk = pos.relative(LEFT);
        part(h, pos, Part.SNAP_GEL, FRONT);
        face(h, src, Face.COMPARATOR, 0, FRONT, 0);
        CircuitTimings ct = CircuitTimings.of(h.getLevel());
        int[] major = ct.snapSets[0];
        int free = ct.snapFreeTicks, gap = 100;
        h.assertTrue(gap > free + 20 && Living.snap(3, major) != Living.snap(5, major), "the check needs a clock well past the free time");
        composter(h, bin, 3);
        h.runAfterDelay(10, () -> power(h, clk, true));
        h.runAfterDelay(12, () -> power(h, clk, false));
        h.runAfterDelay(10 + gap, () -> power(h, clk, true));
        h.runAfterDelay(12 + gap, () -> power(h, clk, false));
        h.runAfterDelay(14 + gap, () -> composter(h, bin, 5));
        h.runAfterDelay(10 + gap + free + 20, () -> h.assertTrue(sent(h, pos, FRONT) == Living.snap(3, major),
                "past the free time the note still holds on a slow clock, sent " + sent(h, pos, FRONT)));
        h.runAfterDelay(10 + 2 * gap + 20, () -> {
            h.assertTrue(sent(h, pos, FRONT) == Living.snap(5, major), "once a clock gap has passed with no edge it follows again, sent " + sent(h, pos, FRONT));
            h.succeed();
        });
    }

    /** Benjo Blob's own level (the readout) is the stepped rungler, while the front keeps oscillator A's pulses. */
    public static void benjoReadout(GameTestHelper h) {
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.BENJO_BLOB, FRONT);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int t = 5; t <= 200; t++) {
            h.runAfterDelay(t, () -> {
                h.assertTrue(f.power == sent(h, pos, RIGHT), "the shown level is the rungler output, " + f.power + " vs " + sent(h, pos, RIGHT));
                int a = sent(h, pos, FRONT);
                h.assertTrue(a == 0 || a == 15, "the front stays a pulse");
                seen.add(f.power);
            });
        }
        h.runAfterDelay(201, () -> {
            h.assertTrue(seen.size() >= 3, "the shown level steps through several values, saw " + seen);
            h.succeed();
        });
    }

    /** Beat Mixer's readout follows the beat counts as they change. */
    public static void beatMixerReadout(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.BEAT_MIXER, FRONT);
        CircuitBE be = Circuits.at(level, pos);
        var before = com.slimycircuits.core.CircuitInfo.lines(be);
        h.runAfterDelay(2, () -> power(h, pos.relative(LEFT), true));
        h.runAfterDelay(4, () -> {
            h.assertTrue((f.count & 15) == 1, "one beat counted on A");
            h.assertTrue(!com.slimycircuits.core.CircuitInfo.lines(be).equals(before), "the readout shows the new count");
            h.succeed();
        });
    }

    // ---- sensors and timing parts ----

    static void fillBarrel(GameTestHelper h, BlockPos at, int stacks) {
        var c = (net.minecraft.world.Container) h.getLevel().getBlockEntity(at);
        for (int i = 0; i < c.getContainerSize(); i++) {
            c.setItem(i, i < stacks ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 64)
                    : net.minecraft.world.item.ItemStack.EMPTY);
        }
        c.setChanged();
    }

    public static void fillSensor(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        BlockPos back = pos.relative(BACK);
        level.setBlock(back, Blocks.BARREL.defaultBlockState(), 3);
        part(h, pos, Part.FILL_SENSOR, FRONT);
        steps(h, 6,
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "an empty barrel leaves it off");
                    fillBarrel(h, back, 22);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "a barrel filled past the on level turns it on, got " + sent(h, pos, FRONT));
                    fillBarrel(h, back, 10);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "between the off and on levels it stays on");
                    fillBarrel(h, back, 2);
                },
                () -> h.assertTrue(sent(h, pos, FRONT) == 0, "at the off level or lower it turns off"));
    }

    public static void calendar(GameTestHelper h) {
        var level = h.getLevel();
        long was = Ids.dayTime(level);
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.CALENDAR, FRONT);
        // each case sets the time and mode, then reads the part a few ticks later
        long[] time = {6000, 3 * 24000L + 100, 0, 4 * 24000L, 4 * 24000L};
        int[] mode = {0, 1, 2, 2, 3};
        int[] want = {4, 3, 15, 0, 5};
        String[] what = {"time of day at noon", "day count on day 3", "moon light at full moon", "moon light at new moon", "moon phase at new moon"};
        Runnable[] run = new Runnable[time.length + 1];
        for (int i = 0; i <= time.length; i++) {
            int k = i;
            run[i] = () -> {
                if (k > 0) {
                    int v = sent(h, pos, FRONT);
                    h.assertTrue(v == want[k - 1], what[k - 1] + " should be " + want[k - 1] + ", got " + v);
                }
                if (k < time.length) {
                    Ids.setDayTime(level, time[k]);
                    f.setting = mode[k];
                    f.start = level.getGameTime();
                } else {
                    Ids.setDayTime(level, was);
                }
            };
        }
        steps(h, 4, run);
    }

    public static void blockDetector(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        BlockPos ahead = pos.relative(FRONT);
        level.setBlock(ahead.below(), Blocks.FARMLAND.defaultBlockState(), 3);
        Face f = part(h, pos, Part.BLOCK_DETECTOR, FRONT);
        var young = Blocks.WHEAT.defaultBlockState();
        var ripe = young.setValue(net.minecraft.world.level.block.CropBlock.AGE, 7);
        steps(h, 4,
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "no sample never fires");
                    f.text = Ids.text(young);
                    level.setBlock(ahead, young, 3);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "block mode matches wheat of any age");
                    f.text = Ids.text(ripe);
                    f.setting = 1;
                    f.start = level.getGameTime();
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "exact mode wants ripe wheat");
                    level.setBlock(ahead, ripe, 3);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "exact mode matches ripe wheat");
                    level.setBlock(ahead, Blocks.AIR.defaultBlockState(), 3);
                },
                () -> h.assertTrue(sent(h, pos, FRONT) == 0, "air in front gives 0"));
    }

    /** Stone at floor level under relative (x, 2, z), so things set there have ground to stand on. */
    static void floor(GameTestHelper h, int x, int z) {
        h.getLevel().setBlock(h.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
    }

    static void clearItems(GameTestHelper h, BlockPos pos) {
        for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(3))) e.discard();
    }

    public static void proximitySensor(GameTestHelper h) {
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.PROXIMITY_SENSOR, FRONT);
        f.setting = 1;
        floor(h, 3, 2); floor(h, 3, 1);
        var pig = h.spawnWithNoFreeWill(com.slimycircuits.core.Ids.<net.minecraft.world.entity.Mob>entity("minecraft:pig"), 3, 2, 2);
        int[] near = {0};
        steps(h, 6,
                () -> {
                    near[0] = sent(h, pos, FRONT);
                    h.assertTrue(near[0] > 0, "a pig a block away is seen in mobs mode");
                    var far = h.absolutePos(new BlockPos(3, 2, 1));
                    pig.setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
                },
                () -> {
                    int v = sent(h, pos, FRONT);
                    h.assertTrue(v > 0 && v < near[0], "a pig further away reads lower, got " + v + " against " + near[0]);
                    f.setting = 0;
                    f.start = h.getLevel().getGameTime();
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "players mode ignores the pig");
                    f.setting = 1;
                    f.start = h.getLevel().getGameTime();
                    pig.discard();
                },
                () -> h.assertTrue(sent(h, pos, FRONT) == 0, "nobody in range reads 0"));
    }

    public static void gelPressurePad(GameTestHelper h) {
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.GEL_PRESSURE_PAD, FRONT);
        var level = h.getLevel();
        // armor stands do not push each other off the pad; the pig is the one mob
        h.spawnWithNoFreeWill(com.slimycircuits.core.Ids.<net.minecraft.world.entity.Mob>entity("minecraft:pig"), 3, 2, 3);
        for (int i = 0; i < 2; i++) h.spawn(com.slimycircuits.core.Ids.<net.minecraft.world.entity.Entity>entity("minecraft:armor_stand"), 3, 2, 3);
        steps(h, 5,
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 3, "three things on the pad give 3, got " + sent(h, pos, FRONT));
                    h.spawnItem(net.minecraft.world.item.Items.STICK, 3.5f, 2.05f, 3.5f);
                    h.spawnItem(net.minecraft.world.item.Items.STONE, 3.5f, 2.05f, 3.5f);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 5, "two dropped items add two in anything mode, got " + sent(h, pos, FRONT));
                    f.setting = 1;
                    f.start = level.getGameTime();
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 1, "mobs mode counts only the pig, got " + sent(h, pos, FRONT));
                    f.setting = 2;
                    f.start = level.getGameTime();
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "players mode counts nobody here");
                    clearItems(h, pos);
                });
    }

    public static void dropSensor(GameTestHelper h) {
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.DROP_SENSOR, FRONT);
        var level = h.getLevel();
        f.text = Ids.id(net.minecraft.world.item.Items.IRON_INGOT);
        steps(h, 6,
                () -> {
                    floor(h, 3, 2);
                    h.spawnItem(net.minecraft.world.item.Items.STICK, 3.5f, 2.1f, 2.5f);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "a stick does not match an iron ingot sample");
                    for (int i = 0; i < 3; i++) h.spawnItem(net.minecraft.world.item.Items.IRON_INGOT, 3.5f, 2.1f, 2.5f);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "matching ingots turn it on");
                    f.setting = 1;
                    f.start = level.getGameTime();
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 3, "count mode gives the number of ingots, got " + sent(h, pos, FRONT));
                    clearItems(h, pos);
                },
                () -> h.assertTrue(sent(h, pos, FRONT) == 0, "no items gives 0"));
    }

    /** Points a player's view from where it stands toward {@code at}. */
    static void aim(net.minecraft.world.entity.player.Player p, net.minecraft.world.phys.Vec3 at) {
        var d = at.subtract(p.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
    }

    public static void glanceSensor(GameTestHelper h) {
        BlockPos pos = centre(h);
        part(h, pos, Part.GLANCE_SENSOR, FRONT);
        var level = h.getLevel();
        var c = com.slimycircuits.core.WorldSensors.faceCentre(pos, Direction.DOWN.ordinal());
        var p = TestPlayers.inLevel(h);
        var stand = h.absolutePos(new BlockPos(3, 2, 5));
        p.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        aim(p, c);
        BlockPos between = pos.relative(BACK);
        steps(h, 5,
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 15, "a player looking at it turns it on, got " + sent(h, pos, FRONT));
                    p.setYRot(p.getYRot() + 180);
                    p.setYHeadRot(p.getYRot());
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "a player looking away leaves it off");
                    aim(p, c);
                    level.setBlock(between, Blocks.STONE.defaultBlockState(), 3);
                },
                () -> {
                    h.assertTrue(sent(h, pos, FRONT) == 0, "a block in between hides it");
                    level.setBlock(between, Blocks.AIR.defaultBlockState(), 3);
                    // mock players stay in the level's player list, so move it well out of range
                    p.setPos(p.getX(), p.getY() + 200, p.getZ());
                });
    }

    public static void sculkPaste(GameTestHelper h) {
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.SCULK_PASTE, FRONT);
        var level = h.getLevel();
        var event = net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE;
        int freq = net.minecraft.world.level.gameevent.vibrations.VibrationSystem.getGameEventFrequency(event);
        int hold = CircuitTimings.of(level).sculkHold;
        int[] far = {0};
        // first tick lists the part as a listener; the event comes after
        h.runAfterDelay(2, () -> level.gameEvent((net.minecraft.world.entity.Entity) null, event, pos.relative(FRONT, 3)));
        h.runAfterDelay(4, () -> h.assertTrue(sent(h, pos, FRONT) == freq,
                "a block placed 3 away gives its frequency " + freq + ", got " + sent(h, pos, FRONT)));
        h.runAfterDelay(4 + hold + 2, () -> {
            h.assertTrue(sent(h, pos, FRONT) == 0, "after the hold it drops to 0");
            f.setting = 1;
            level.gameEvent((net.minecraft.world.entity.Entity) null, event, pos.relative(FRONT, 6));
        });
        h.runAfterDelay(4 + hold + 5, () -> {
            far[0] = sent(h, pos, FRONT);
            h.assertTrue(far[0] > 0, "distance mode hears a block 6 away");
            level.gameEvent((net.minecraft.world.entity.Entity) null, event, pos.relative(FRONT, 1));
        });
        h.runAfterDelay(4 + hold + 8, () -> {
            h.assertTrue(sent(h, pos, FRONT) > far[0], "closer gives more, got " + sent(h, pos, FRONT) + " against " + far[0]);
            h.succeed();
        });
    }

    public static void decoder(GameTestHelper h) {
        var level = h.getLevel();
        Direction left = LEFT, right = RIGHT;
        BlockPos d = centre(h), e = d.relative(BACK);
        part(h, e, Part.ENCODER, FRONT);
        part(h, d, Part.DECODER, FRONT);
        for (int i = 0; i < 8; i++) {
            int bits = i;
            h.runAfterDelay(8 * i + 2, () -> {
                power(h, e.relative(left), (bits & 1) != 0);
                power(h, e.relative(BACK), (bits & 2) != 0);
                power(h, e.relative(right), (bits & 4) != 0);
            });
            h.runAfterDelay(8 * i + 9, () -> {
                String got = sent(h, d, left) + "/" + sent(h, d, FRONT) + "/" + sent(h, d, right);
                h.assertTrue(sent(h, d, left) == ((bits & 1) != 0 ? 15 : 0) && sent(h, d, FRONT) == ((bits & 2) != 0 ? 15 : 0)
                        && sent(h, d, right) == ((bits & 4) != 0 ? 15 : 0), "encoder bits " + bits + " come back out as left/front/right, got " + got);
            });
        }
        // Bands: a comparator reading a barrel feeds levels 3, 8 and 13.
        BlockPos b = h.absolutePos(new BlockPos(1, 2, 1)), cmp = b.relative(BACK), barrel = cmp.relative(BACK);
        int[] stacks = {4, 14, 24}, want = {1, 2, 4};
        h.runAfterDelay(70, () -> {
            part(h, b, Part.DECODER, FRONT).setting = 1;
            level.setBlock(cmp.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(cmp, Blocks.COMPARATOR.defaultBlockState().setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, BACK), 3);
            level.setBlock(barrel, Blocks.BARREL.defaultBlockState(), 3);
        });
        for (int i = 0; i < 3; i++) {
            int k = i;
            h.runAfterDelay(72 + 10 * i, () -> fillBarrel(h, barrel, stacks[k]));
            h.runAfterDelay(80 + 10 * i, () -> {
                int in = level.getSignal(cmp, FRONT);
                int got = (sent(h, b, left) > 0 ? 1 : 0) | (sent(h, b, FRONT) > 0 ? 2 : 0) | (sent(h, b, right) > 0 ? 4 : 0);
                h.assertTrue(got == want[k], "bands mode at level " + in + " lights " + want[k] + ", got " + got);
            });
        }
        h.runAfterDelay(102, h::succeed);
    }

    public static void sequencer(GameTestHelper h) {
        BlockPos loop = centre(h), clocked = h.absolutePos(new BlockPos(1, 2, 3));
        Face f = part(h, loop, Part.SEQUENCER, FRONT);
        f.setting = 2;
        f.start = h.getLevel().getGameTime();
        int step = CircuitTimings.of(h.getLevel()).sequencerSteps[2];
        Direction[] order = {FRONT, RIGHT, BACK, LEFT};
        int end = 2 + step * 6;
        int[] which = trace(h, 2, end, () -> {
            int on = -1, n = 0;
            for (int k = 0; k < 4; k++) if (sent(h, loop, order[k]) > 0) { on = k; n++; }
            return n == 1 ? on + 1 : n == 0 ? 0 : 9;
        });
        h.runAfterDelay(end + 1, () -> {
            int run = 1, runs = 0;
            for (int t = 3; t <= end; t++) {
                h.assertTrue(which[t] >= 1 && which[t] <= 4, "exactly one side is on at tick " + t + ", got code " + which[t]);
                if (which[t] == which[t - 1]) { run++; continue; }
                h.assertTrue(which[t] == which[t - 1] % 4 + 1, "sides go front, right, back, left; saw " + which[t - 1] + " then " + which[t]);
                if (runs++ > 0) h.assertTrue(run == step, "each side stays on one step of " + step + ", saw " + run);
                run = 1;
            }
            h.assertTrue(runs >= 4, "the loop moved through the sides, saw " + runs + " changes");
        });
        part(h, clocked, Part.SEQUENCER, FRONT).setting = 5;
        BlockPos in = clocked.relative(BACK);
        Direction[] walk = {LEFT, FRONT, RIGHT};
        int base = end + 3;
        h.runAfterDelay(base, () -> h.assertTrue(sent(h, clocked, LEFT) + sent(h, clocked, FRONT) + sent(h, clocked, RIGHT) == 0,
                "clocked mode starts with nothing on"));
        for (int i = 0; i < 3; i++) {
            int k = i;
            h.runAfterDelay(base + 1 + 8 * i, () -> power(h, in, true));
            h.runAfterDelay(base + 5 + 8 * i, () -> power(h, in, false));
            h.runAfterDelay(base + 7 + 8 * i, () -> {
                if (k == 0) {
                    var p = TestPlayers.inLevel(h);
                    var ray = floorRay(clocked);
                    Interact.use(h.getLevel(), p, clocked, ray[0], ray[1]);
                    Face clicked = Circuits.at(h.getLevel(), clocked).face(Direction.DOWN.ordinal());
                    h.assertTrue(clicked.count == 1 && clicked.setting == 5, "plain click preserves the clocked step and mode");
                }
                for (Direction d : walk) h.assertTrue((sent(h, clocked, d) > 0) == (d == walk[k]),
                        "edge " + (k + 1) + " lights only " + walk[k] + ", " + d + " reads " + sent(h, clocked, d));
            });
        }
        h.runAfterDelay(base + 30, h::succeed);
    }

    public static void stateCell(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK), left = pos.relative(LEFT);
        part(h, pos, Part.STATE_CELL, FRONT);
        int len = CircuitTimings.of(h.getLevel()).stateCellSeconds[0] * 20;
        int[] fr = trace(h, 2, 150, () -> sent(h, pos, FRONT));
        int[] rt = trace(h, 2, 150, () -> sent(h, pos, RIGHT));
        h.runAfterDelay(3, () -> power(h, rear, true));
        h.runAfterDelay(5, () -> power(h, rear, false));
        h.runAfterDelay(40, () -> {
            int on = highs(fr, 2, 39);
            h.assertTrue(Math.abs(on - len) <= 1, "the front stays on for the count of " + len + " ticks, saw " + on);
            h.assertTrue(highs(rt, 2, 39) == Logic.PULSE_LEN, "the right pulses once at the end, saw " + highs(rt, 2, 39));
            int pulse = rises(rt, 2, 39).get(0), fallFront = rises(fr, 2, 39).get(0) + on;
            h.assertTrue(Math.abs(pulse - fallFront) <= 1, "the pulse comes as the count ends");
            power(h, rear, true);
        });
        h.runAfterDelay(42, () -> power(h, rear, false));
        h.runAfterDelay(50, () -> power(h, rear, true));
        h.runAfterDelay(52, () -> power(h, rear, false));
        h.runAfterDelay(90, () -> {
            int start = rises(fr, 39, 89).get(0), w = width(fr, start, 89);
            h.assertTrue(Math.abs(w - (len + 10)) <= 1, "a new edge mid-count restarts it, front on " + w + " ticks");
            power(h, rear, true);
        });
        h.runAfterDelay(92, () -> power(h, rear, false));
        h.runAfterDelay(100, () -> power(h, left, true));
        h.runAfterDelay(140, () -> {
            h.assertTrue(highs(rt, 90, 139) == 0, "a cancel on the left gives no pulse");
            h.assertTrue(highs(fr, 103, 139) == 0, "a cancel on the left stops the count");
            power(h, left, false);
            h.succeed();
        });
    }

    public static void pulseExtender(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        Face f = part(h, pos, Part.PULSE, FRONT);
        f.setting = 2;
        f.count = 2;
        int len = Logic.stretchTicks(f, CircuitTimings.of(h.getLevel()));
        int[] r = trace(h, 2, 110, () -> sent(h, pos, FRONT));
        h.runAfterDelay(5, () -> power(h, rear, true));
        h.runAfterDelay(7, () -> power(h, rear, false));
        h.runAfterDelay(50, () -> power(h, rear, true));
        h.runAfterDelay(52, () -> power(h, rear, false));
        h.runAfterDelay(60, () -> power(h, rear, true));
        h.runAfterDelay(62, () -> power(h, rear, false));
        h.runAfterDelay(111, () -> {
            h.assertTrue(highs(r, 2, 49) == len, "a 2 tick input gives a " + len + " tick pulse, saw " + highs(r, 2, 49));
            int start = rises(r, 49, 110).get(0), w = width(r, start, 110);
            h.assertTrue(w == len + 10, "an edge while on restarts the length, saw " + w + " ticks");
            h.succeed();
        });
    }

    public static void jellyJar(GameTestHelper h) {
        BlockPos pos = centre(h), rear = pos.relative(BACK);
        part(h, pos, Part.JELLY_JAR, FRONT);
        var t = CircuitTimings.of(h.getLevel());
        int drain = t.jarDrain[0], off = 23, empty = off + drain * 7, pulse = empty + 5;
        int[] r = trace(h, 2, pulse + 20, () -> sent(h, pos, FRONT));
        h.runAfterDelay(3, () -> power(h, rear, true));
        h.runAfterDelay(off, () -> power(h, rear, false));
        h.runAfterDelay(pulse, () -> power(h, rear, true));
        h.runAfterDelay(pulse + 2, () -> power(h, rear, false));
        h.runAfterDelay(pulse + 21, () -> {
            int top = r[off];
            h.assertTrue(top >= 20 / t.jarFill - 1 && top <= 20 / t.jarFill, "20 ticks of power fill it to about " + 20 / t.jarFill + ", got " + top);
            for (int k = off + 1; k <= empty; k++) h.assertTrue(r[k] <= r[k - 1] && r[k - 1] - r[k] <= 1, "it drains one level at a time");
            int drop = 0;
            for (int k = off + 1; k <= empty && r[k] > 0; k++) if (r[k] < r[k - 1]) drop = k;
            h.assertTrue(r[empty] == 0, "it drains to 0 by " + drain + " ticks a level, still at " + r[empty]);
            List<Integer> steps = new ArrayList<>();
            for (int k = off + 1; k <= empty; k++) if (r[k] < r[k - 1]) steps.add(k);
            for (int k = 1; k < steps.size(); k++) h.assertTrue(steps.get(k) - steps.get(k - 1) == drain, "drain steps are " + drain + " ticks apart");
            int most = 0;
            for (int k = pulse; k <= pulse + 20; k++) most = Math.max(most, r[k]);
            h.assertTrue(most <= 1, "a 2 tick pulse leaves at most 1, got " + most);
            h.succeed();
        });
    }

    /** Clicks the Combination Pad button {@code b} on a floor face at pos, the way a player's ray would. */
    static void press(GameTestHelper h, net.minecraft.world.entity.player.Player p, BlockPos pos, int b) {
        Vec3 spot = Interact.faceSpot(Direction.DOWN.ordinal(), FRONT.ordinal(), Living.PAD_X[b % 3] / 16.0, Living.PAD_Y[b / 3] / 16.0)
                .add(pos.getX(), pos.getY(), pos.getZ());
        Interact.use(h.getLevel(), p, pos, spot.add(0, 0.3, 0), spot.add(0, -0.05, 0));
    }

    public static void combinationPad(GameTestHelper h) {
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.COMBINATION_PAD, FRONT);
        var t = CircuitTimings.of(h.getLevel());
        var p = TestPlayers.inLevel(h);
        int[] code = {0, 4, 8, 2, 6, 1, 3, 5};
        int n = t.padCodeLength, open = t.padOpenTicks;
        for (int b = 0; b < 9; b++) {
            Vec3 spot = Interact.faceSpot(Direction.DOWN.ordinal(), FRONT.ordinal(), Living.PAD_X[b % 3] / 16.0, Living.PAD_Y[b / 3] / 16.0);
            double[] xy = Interact.faceXY(Direction.DOWN.ordinal(), FRONT.ordinal(), spot);
            h.assertTrue(Living.padButton(xy[0], xy[1]) == b, "button " + b + " maps back to itself");
        }
        press(h, p, pos, 7);
        f.due = h.getLevel().getGameTime();
        int at = 3;
        h.runAfterDelay(2, () -> h.assertTrue(f.extra[0] == 0 && f.extra[1] == 0 && f.extra[4] == 0, "setup timeout discards the partial code"));
        for (int i = 0; i < n; i++) { int b = code[i]; h.runAfterDelay(at++, () -> press(h, p, pos, b)); }
        int setDone = at;
        h.runAfterDelay(setDone, () -> h.assertTrue(f.extra[5] != 0 && sent(h, pos, FRONT) == 0, "the first " + n + " presses set the code and do not open it"));
        at += 2;
        for (int i = 0; i < n; i++) { int b = code[i]; h.runAfterDelay(at++, () -> press(h, p, pos, b)); }
        int opened = at + 1;
        h.runAfterDelay(opened, () -> h.assertTrue(sent(h, pos, FRONT) == 15, "the right order turns the front on"));
        int closed = opened + open + 2;
        h.runAfterDelay(closed, () -> h.assertTrue(sent(h, pos, FRONT) == 0, "it turns off after " + open + " ticks"));
        at = closed + 1;
        // Wrong order: first, second, then a wrong button, then the rest.
        int[] wrong = new int[n];
        for (int i = 0; i < n; i++) wrong[i] = code[i];
        wrong[2] = code[2] == 7 ? 6 : 7;
        for (int i = 0; i < n; i++) { int b = wrong[i]; h.runAfterDelay(at++, () -> press(h, p, pos, b)); }
        int wrongEnd = at + 2;
        h.runAfterDelay(wrongEnd, () -> h.assertTrue(sent(h, pos, FRONT) == 0, "a wrong order does not open it"));
        at = wrongEnd + 1;
        // Half an entry, then the timeout, then the rest: the rest alone does not open it.
        int half = n / 2;
        for (int i = 0; i < half; i++) { int b = code[i]; h.runAfterDelay(at++, () -> press(h, p, pos, b)); }
        at += t.padTimeout + 2;
        h.runAfterDelay(at - 1, () -> h.assertTrue(f.extra[2] == 0, "the timeout clears a half entry"));
        for (int i = half; i < n; i++) { int b = code[i]; h.runAfterDelay(at++, () -> press(h, p, pos, b)); }
        int last = at + 2;
        h.runAfterDelay(last, () -> {
            h.assertTrue(sent(h, pos, FRONT) == 0, "the second half after a timeout does not open it");
            p.setPos(p.getX(), p.getY() + 200, p.getZ());
            h.succeed();
        });
    }

    /** A player's look ray at the middle of the floor face at pos: {from, to}. */
    static Vec3[] floorRay(BlockPos pos) {
        Vec3 spot = Interact.faceSpot(Direction.DOWN.ordinal(), FRONT.ordinal(), 0.5, 0.5).add(pos.getX(), pos.getY(), pos.getZ());
        return new Vec3[] {spot.add(0, 0.3, 0), spot.add(0, -0.05, 0)};
    }

    public static void waxSeal(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        Face f = part(h, pos, Part.TIMER, FRONT);
        var a = TestPlayers.inLevel(h);
        var b = TestPlayers.inLevel(h);
        a.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3[] r = floorRay(pos);
        var comb = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.HONEYCOMB, 2);
        h.assertTrue(Interact.useItem(level, a, pos, r[0], r[1], comb), "honeycomb seals the face");
        h.assertTrue(a.getUUID().equals(f.owner) && comb.getCount() == 1, "the seal records its owner and uses one honeycomb");
        h.assertTrue(!Interact.useItem(level, a, pos, r[0], r[1], comb), "a sealed face takes no more honeycomb");
        h.assertTrue(!Ids.isOp(b), "the second test player is not an operator");
        h.assertTrue(Interact.lockedOut(f, b) && !Interact.lockedOut(f, a), "only others are locked out");
        int before = f.setting;
        Interact.use(level, b, pos, r[0], r[1]);
        h.assertTrue(f.setting == before, "someone else's right click does not change a sealed Timer");
        Interact.use(level, a, pos, r[0], r[1]);
        h.assertTrue(f.setting != before, "the sealer's right click still changes it");
        var axe = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE);
        Interact.useItem(level, b, pos, r[0], r[1], axe);
        h.assertTrue(f.owner != null, "someone else's axe does not take the seal off");
        // The seal survives a save and load of the block.
        CircuitBE be = Circuits.at(level, pos);
        int[] faces = be.packFaces(), owners = be.packOwners();
        be.unpackFaces(faces);
        be.unpackOwners(owners);
        Face back = be.faces[Direction.DOWN.ordinal()];
        h.assertTrue(a.getUUID().equals(back.owner), "the seal survives save and load");
        clearItems(h, pos);
        h.assertTrue(Interact.useItem(level, a, pos, r[0], r[1], axe), "the sealer's axe takes the seal off");
        h.assertTrue(back.owner == null, "the seal is gone");
        h.assertTrue(axe.getDamageValue() == 1, "one successful scrape wears the axe once");
        h.runAfterDelay(2, () -> {
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(1.5),
                    e -> e.getItem().is(net.minecraft.world.item.Items.HONEYCOMB));
            h.assertTrue(!drops.isEmpty(), "unsealing gives the honeycomb back");
            clearItems(h, pos);
            a.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            for (int kind : new int[]{Face.REPEATER, Face.COMPARATOR}) {
                Face sticky = face(h, pos, kind, 0, FRONT, 0);
                h.assertTrue(Interact.useItem(level, a, pos, r[0], r[1], comb) && sticky.owner != null, "sticky part accepts wax");
                h.assertTrue(Interact.useItem(level, a, pos, r[0], r[1], axe) && sticky.owner == null, "sticky part can be unsealed");
            }
            h.assertTrue(axe.getDamageValue() == 1, "creative scraping preserves the axe");
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(1.5), e -> e.getItem().is(net.minecraft.world.item.Items.HONEYCOMB)).isEmpty(),
                    "creative scraping gives no honeycomb");
            a.setPos(a.getX(), a.getY() + 200, a.getZ());
            b.setPos(b.getX(), b.getY() + 200, b.getZ());
            h.succeed();
        });
    }

    /**
     * Seal edge cases: every part type refuses someone else's right click once sealed, sealed paste refuses someone
     * else's new arms, and a sealed face that is broken, loses its support or is built over gives its honeycomb back.
     */
    public static void waxEdges(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = centre(h);
        var a = TestPlayers.inLevel(h);
        var b = TestPlayers.inLevel(h);
        a.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        b.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        h.assertTrue(!Ids.isOp(b), "the second test player is not an operator");
        Vec3[] r = floorRay(pos);
        var comb = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.HONEYCOMB, 64);
        int sealedParts = 0;
        for (Part p : Part.ALL) {
            if (!com.slimycircuits.core.Group.enabled(p.ordinal())) continue;
            Face f = part(h, pos, p, FRONT);
            comb.setCount(64); // survival sealing uses one each, and there are more parts than a stack
            h.assertTrue(Interact.useItem(level, a, pos, r[0], r[1], comb) && a.getUUID().equals(f.owner), p + " takes the seal");
            if (p == Part.COMBINATION_PAD) {
                // Sealed before any code was set: someone else's presses must not set one.
                press(h, b, pos, 4);
                h.assertTrue(f.extra[1] == 0 && f.extra[5] == 0, "someone else cannot set the code of a sealed pad");
                press(h, a, pos, 4);
                h.assertTrue(f.extra[1] == 1, "the sealer sets the code of a sealed pad");
                continue;
            }
            int[] before = f.save();
            String text = f.text;
            Interact.use(level, b, pos, r[0], r[1]);
            b.setShiftKeyDown(true);
            Interact.use(level, b, pos, r[0], r[1]);
            b.setShiftKeyDown(false);
            h.assertTrue(java.util.Arrays.equals(before, f.save()) && text.equals(f.text), "someone else's clicks leave a sealed " + p + " as it was");
            sealedParts++;
        }
        h.assertTrue(sealedParts > 20, "the seal was tried on every part type, " + sealedParts);
        // Sealed paste: someone else cannot add arms, the sealer can.
        Face paste = face(h, pos, Face.PASTE, 0, FRONT, bit(Direction.EAST));
        paste.owner = null;
        h.assertTrue(Interact.useItem(level, a, pos, r[0], r[1], comb) && paste.owner != null, "honeycomb seals paste");
        Vec3 west = new Vec3(pos.getX() + 0.1, pos.getY(), pos.getZ() + 0.5);
        h.assertTrue(Interact.placePaste(level, b, pos.below(), Direction.UP, west, 64) == 0 && paste.arms == bit(Direction.EAST),
                "someone else cannot add an arm to sealed paste");
        h.assertTrue(Interact.placePaste(level, a, pos.below(), Direction.UP, west, 64) == 1 && paste.hasArm(Direction.WEST),
                "the sealer can add an arm to sealed paste");
        // Broken by hand in Survival: the part and its honeycomb come back.
        clearItems(h, pos);
        Face timer = part(h, pos, Part.TIMER, FRONT);
        Interact.useItem(level, a, pos, r[0], r[1], comb);
        h.assertTrue(timer.owner != null && Interact.remove(level, b, pos, r[0], r[1], true), "a sealed face can still be broken");
        var area = new net.minecraft.world.phys.AABB(pos).inflate(1.5);
        h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area,
                e -> e.getItem().is(net.minecraft.world.item.Items.HONEYCOMB)).size() == 1, "breaking a sealed face gives its honeycomb back");
        clearItems(h, pos);
        // An unsealed face gives no honeycomb.
        part(h, pos, Part.TIMER, FRONT);
        Interact.remove(level, b, pos, r[0], r[1], true);
        h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area,
                e -> e.getItem().is(net.minecraft.world.item.Items.HONEYCOMB)).isEmpty(), "an unsealed face gives no honeycomb");
        // Support gone, then built over: each refund pile holds the honeycomb.
        for (int way = 0; way < 2; way++) {
            for (var pile : level.getEntitiesOfClass(com.slimycircuits.core.RefundPile.class, area.inflate(1))) pile.discard();
            part(h, pos, Part.TIMER, FRONT);
            Interact.useItem(level, a, pos, r[0], r[1], comb);
            if (way == 0) level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 3);
            else level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            int combs = 0;
            for (var pile : level.getEntitiesOfClass(com.slimycircuits.core.RefundPile.class, area.inflate(1))) combs += pile.countItem(net.minecraft.world.item.Items.HONEYCOMB);
            h.assertTrue(combs == 1, (way == 0 ? "a sealed face that loses its support" : "a sealed face that is built over") + " gives its honeycomb back, " + combs);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        a.setPos(a.getX(), a.getY() + 200, a.getZ());
        b.setPos(b.getX(), b.getY() + 200, b.getZ());
        h.succeed();
    }

    public static void pager(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos tx = h.absolutePos(new BlockPos(1, 2, 3));
        // Channels 13 and 14 so the wireless test's channel 3 never overlaps this one.
        part(h, tx, Part.TX, FRONT).setting = 13;
        var pl = TestPlayers.inLevel(h);
        var item = com.slimycircuits.mod.SlimyCircuits.PAGER.get();
        var three = new net.minecraft.world.item.ItemStack(item);
        var four = new net.minecraft.world.item.ItemStack(item);
        com.slimycircuits.mod.PagerItem.set(three, com.slimycircuits.core.Pager.CHANNEL, 13);
        com.slimycircuits.mod.PagerItem.set(four, com.slimycircuits.core.Pager.CHANNEL, 14);
        pl.getInventory().setItem(10, three);
        pl.getInventory().setItem(11, four);
        int beat = CircuitTimings.of(level).pagerBeat;
        h.onEachTick(() -> pl.getInventory().tick());
        h.runAfterDelay(2, () -> {
            h.assertTrue(!com.slimycircuits.mod.PagerItem.lit(pl.getInventory().getItem(10)), "a pager is dark while its channel is off");
            power(h, tx.relative(BACK), true);
        });
        h.runAfterDelay(4 + beat, () -> {
            h.assertTrue(com.slimycircuits.mod.PagerItem.lit(pl.getInventory().getItem(10)), "a pager lights within a beat of its channel turning on");
            h.assertTrue(!com.slimycircuits.mod.PagerItem.lit(pl.getInventory().getItem(11)), "a pager on another channel stays dark");
            power(h, tx.relative(BACK), false);
        });
        h.runAfterDelay(8 + 2 * beat, () -> {
            h.assertTrue(!com.slimycircuits.mod.PagerItem.lit(pl.getInventory().getItem(10)), "the pager goes dark when the transmitter stops");
            pl.setPos(pl.getX(), pl.getY() + 200, pl.getZ());
            h.succeed();
        });
    }

    public static void crossover(GameTestHelper h) {
        BlockPos c = centre(h), back = c.relative(BACK), left = c.relative(LEFT);
        part(h, c, Part.CROSSOVER, FRONT);
        BlockPos f1 = c.relative(FRONT), f2 = f1.relative(FRONT);
        BlockPos kick = c.relative(RIGHT, 2).relative(FRONT, 2);
        Face[] loop = new Face[7];
        steps(h, 4,
                () -> power(h, back, true),
                () -> {
                    h.assertTrue(sent(h, c, FRONT) == 15 && sent(h, c, RIGHT) == 0, "the back line reaches the front and not the right");
                    h.assertTrue(sent(h, c, LEFT) == 0 && sent(h, c, BACK) == 0, "nothing goes back out of the inputs");
                    power(h, back, false);
                    power(h, left, true);
                },
                () -> {
                    h.assertTrue(sent(h, c, RIGHT) == 15 && sent(h, c, FRONT) == 0, "the left line reaches the right and not the front");
                    power(h, back, true);
                },
                () -> {
                    h.assertTrue(sent(h, c, RIGHT) == 15 && sent(h, c, FRONT) == 15, "both lines run at once");
                    power(h, left, false);
                },
                () -> {
                    h.assertTrue(sent(h, c, RIGHT) == 0 && sent(h, c, FRONT) == 15, "each line keeps its own level");
                    power(h, back, false);
                    // A paste loop from the right output back round to the left input, with a side arm to start it.
                    loop[0] = face(h, c.relative(RIGHT), Face.PASTE, 0, FRONT, bit(LEFT) | bit(FRONT));
                    loop[1] = face(h, c.relative(RIGHT).relative(FRONT), Face.PASTE, 0, FRONT, bit(BACK) | bit(FRONT));
                    loop[2] = face(h, c.relative(RIGHT).relative(FRONT, 2), Face.PASTE, 0, FRONT, bit(BACK) | bit(LEFT) | bit(RIGHT));
                    loop[3] = face(h, f2, Face.PASTE, 0, FRONT, bit(RIGHT) | bit(LEFT));
                    loop[4] = face(h, c.relative(LEFT).relative(FRONT, 2), Face.PASTE, 0, FRONT, bit(RIGHT) | bit(BACK));
                    loop[5] = face(h, c.relative(LEFT).relative(FRONT), Face.PASTE, 0, FRONT, bit(FRONT) | bit(BACK));
                    loop[6] = face(h, left, Face.PASTE, 0, FRONT, bit(FRONT) | bit(RIGHT));
                    power(h, kick, true);
                },
                () -> {
                    h.assertTrue(sent(h, c, RIGHT) > 0, "the loop carries the start signal through the crossover");
                    power(h, kick, false);
                },
                () -> {}, () -> {}, () -> {}, () -> {},
                () -> {
                    h.assertTrue(sent(h, c, RIGHT) == 0, "a paste loop through the crossover does not hold itself on");
                    for (Face lf : loop) h.assertTrue(lf.power == 0, "the loop paste empties");
                });
    }
}
