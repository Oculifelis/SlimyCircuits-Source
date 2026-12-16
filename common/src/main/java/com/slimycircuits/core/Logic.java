package com.slimycircuits.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Component behaviour: repeaters, comparators and the gate family. */
public final class Logic {
    private Logic() {}

    public static final int GATE_DELAY = 2;
    public static final int PULSE_LEN = 2;
    public static final int REPEATER_STEP = 2;
    public static final int COMPARATOR_DELAY = 2;

    private static final Map<Level, long[]> TX_LAST = new WeakHashMap<>();

    /** Direction a component pushes its output toward, or null. */
    public static Direction emitDir(Face f, Direction support) {
        Direction front = Dirs.D[f.facing];
        if (f.kind == Face.PART) {
            Part p = f.partType();
            if (p == Part.TX) return null;
            if (p == Part.ROTARY) {
                if (f.setting == 1) return Dirs.side(support, front, 1);
                if (f.setting == 2) return Dirs.side(support, front, -1);
            }
        }
        return front;
    }

    /** Level a component face sends toward {@code toward}. Parts that drive several sides keep a level per side. */
    public static int levelToward(Face f, Direction support, Direction toward) {
        if (f.kind == Face.PART && f.partType().multiOut()) return f.out(toward);
        return emitDir(f, support) == toward ? f.power : 0;
    }

    /** Strength arriving from the space beside pos in direction d, for the face on support s. */
    public static int input(Level level, BlockPos pos, int s, Direction d) {
        BlockPos q = pos.relative(d);
        if (!level.hasChunkAt(q)) return 0;
        int v = Circuits.sideSignal(level, q, d, s);
        CircuitBE nb = Circuits.at(level, q);
        if (nb != null) {
            Face pf = nb.face(s);
            if (pf != null && pf.isPaste() && (pf.arms == 0 || pf.hasArm(d.getOpposite()))) v = Math.max(v, pf.power);
        }
        return v;
    }

    private static int sides(Level level, BlockPos pos, int s, Face f) {
        Direction sup = Dirs.D[s], front = Dirs.D[f.facing];
        return Math.max(input(level, pos, s, Dirs.side(sup, front, 1)), input(level, pos, s, Dirs.side(sup, front, -1)));
    }

    private static boolean lockedBy(Level level, BlockPos pos, int s, Direction side) {
        CircuitBE nb = Circuits.at(level, pos.relative(side));
        if (nb == null) return false;
        Face o = nb.face(s);
        if (o == null || (o.kind != Face.REPEATER && o.kind != Face.COMPARATOR)) return false;
        return o.power > 0 && Dirs.D[o.facing] == side.getOpposite();
    }

    public static void tick(Level level, BlockPos pos, CircuitBE be) {
        long now = level.getGameTime();
        for (int s = 0; s < 6; s++) {
            Face f = be.face(s);
            if (f != null && f.isComponent()) tickFace(level, pos, be, s, f, now);
        }
        be.nudged = false;
    }

    private static void apply(Level level, BlockPos pos, CircuitBE be, int s, Face f, int v) {
        if (f.power == v) return;
        f.power = v;
        be.sync();
        Direction out = emitDir(f, Dirs.D[s]);
        level.updateNeighborsAt(pos, Circuits.BLOCK);
        if (out != null) level.updateNeighborsAt(pos.relative(out), Circuits.BLOCK);
    }

    /** Set every side output of a multi-output part at once; {@code primary} is the level shown on the part. */
    private static void applyOuts(Level level, BlockPos pos, CircuitBE be, Face f, int outs, int primary) {
        if (f.outs == outs && f.power == primary) return;
        int changed = f.outs ^ outs;
        f.outs = outs;
        f.power = primary;
        be.sync();
        level.updateNeighborsAt(pos, Circuits.BLOCK);
        for (Direction d : Dirs.D) if ((changed >> (d.ordinal() * 4) & 15) != 0) level.updateNeighborsAt(pos.relative(d), Circuits.BLOCK);
    }

    /** Delay line: start a change when the wanted value differs, apply it when due. */
    private static void delayed(Level level, BlockPos pos, CircuitBE be, int s, Face f, int want, int delay, long now) {
        if (f.pending >= 0) {
            if (now >= f.due) {
                int v = f.pending;
                f.pending = -1;
                apply(level, pos, be, s, f, v);
                be.setChanged();
            }
        } else if (want != f.power) {
            f.pending = want;
            f.due = now + delay;
            be.setChanged();
        }
    }

    private static void tickFace(Level level, BlockPos pos, CircuitBE be, int s, Face f, long now) {
        Direction sup = Dirs.D[s], front = Dirs.D[f.facing], rear = front.getOpposite();
        switch (f.kind) {
            case Face.REPEATER -> {
                boolean lock = lockedBy(level, pos, s, Dirs.side(sup, front, 1)) || lockedBy(level, pos, s, Dirs.side(sup, front, -1));
                if (lock != f.locked) {
                    f.locked = lock;
                    be.sync();
                }
                if (lock) return;
                boolean in = input(level, pos, s, rear) > 0;
                if (f.pending >= 0) {
                    if (now >= f.due) {
                        f.pending = -1;
                        if (f.power > 0 && !in) apply(level, pos, be, s, f, 0);
                        else if (f.power == 0) {
                            apply(level, pos, be, s, f, 15);
                            if (!in) {
                                f.pending = 0;
                                f.due = now + f.delay * REPEATER_STEP;
                            }
                        }
                        be.setChanged();
                    }
                } else if ((f.power > 0) != in) {
                    f.pending = in ? 15 : 0;
                    f.due = now + f.delay * REPEATER_STEP;
                    be.setChanged();
                }
            }
            case Face.COMPARATOR -> {
                if (now % 2 != 0 && f.pending < 0) return;
                int rearV = rearValue(level, pos, s, rear);
                int side = sides(level, pos, s, f);
                int out = f.mode == 1 ? Math.max(rearV - side, 0) : (rearV >= side ? rearV : 0);
                delayed(level, pos, be, s, f, out, COMPARATOR_DELAY, now);
            }
            case Face.PART -> tickPart(level, pos, be, s, f, now, sup, front, rear);
            default -> {}
        }
    }

    private static void tickPart(Level level, BlockPos pos, CircuitBE be, int s, Face f, long now, Direction sup, Direction front, Direction rear) {
        Part p = f.partType();
        switch (p) {
            case AND, OR, XOR, NAND, NOR, XNOR -> {
                boolean a = input(level, pos, s, Dirs.side(sup, front, 1)) > 0;
                boolean b = input(level, pos, s, Dirs.side(sup, front, -1)) > 0;
                boolean r = switch (p) {
                    case AND -> a && b;
                    case OR -> a || b;
                    case XOR -> a ^ b;
                    case NAND -> !(a && b);
                    case NOR -> !(a || b);
                    default -> !(a ^ b);
                };
                delayed(level, pos, be, s, f, r ? 15 : 0, GATE_DELAY, now);
            }
            case NOT -> delayed(level, pos, be, s, f, input(level, pos, s, rear) > 0 ? 0 : 15, GATE_DELAY, now);
            case SR -> {
                boolean set = input(level, pos, s, Dirs.side(sup, front, 1)) > 0;
                boolean reset = input(level, pos, s, Dirs.side(sup, front, -1)) > 0;
                int want = reset ? 0 : (set ? 15 : f.power);
                delayed(level, pos, be, s, f, want, GATE_DELAY, now);
            }
            case RAIN, THUNDER -> {
                if (now % 5 != 0) return;
                boolean on = (p == Part.RAIN ? level.isRaining() : level.isThundering()) && level.canSeeSky(pos);
                apply(level, pos, be, s, f, on ? 15 : 0);
            }
            case CLOCK -> {
                boolean stopped = input(level, pos, s, rear) > 0;
                int half = CircuitTimings.of(level).value(p, f.setting);
                boolean on = !stopped && ((now - f.start) / half) % 2 == 0;
                apply(level, pos, be, s, f, on ? 15 : 0);
            }
            case ACLOCK -> {
                boolean stopped = input(level, pos, s, rear) > 0;
                int period = CircuitTimings.of(level).value(p, f.setting);
                boolean on = !stopped && Math.floorMod(now - f.start, (long) period) < 2;
                apply(level, pos, be, s, f, on ? 15 : 0);
            }
            case FAST -> delayed(level, pos, be, s, f, input(level, pos, s, rear) > 0 ? 15 : 0, 1, now);
            case SLOW -> delayed(level, pos, be, s, f, input(level, pos, s, rear) > 0 ? 15 : 0, CircuitTimings.of(level).value(p, f.setting), now);
            case ROTARY -> delayed(level, pos, be, s, f, input(level, pos, s, rear) > 0 ? 15 : 0, GATE_DELAY, now);
            case TIMER -> {
                if (input(level, pos, s, rear) > 0) {
                    f.start = now;
                    f.due = 0;
                } else if (now - f.start >= CircuitTimings.of(level).value(p, f.setting) * 20L) {
                    f.start = now;
                    f.due = now + PULSE_LEN;
                    be.setChanged();
                }
                apply(level, pos, be, s, f, now < f.due ? 15 : 0);
            }
            case PULSE -> {
                boolean in = input(level, pos, s, rear) > 0;
                boolean was = (f.aux & 1) != 0;
                if (in != was) {
                    f.aux = in ? 1 : 0;
                    be.setChanged();
                    int mode = Math.floorMod(f.setting, 3);
                    if (mode == 2) {
                        // Stretch: each rising edge (re)starts a long pulse.
                        if (in) f.due = now + stretchTicks(f, CircuitTimings.of(level));
                    } else if (in == (mode == 0)) f.due = now + PULSE_LEN;
                }
                apply(level, pos, be, s, f, now < f.due ? 15 : 0);
            }
            case TOGGLE -> {
                boolean in = input(level, pos, s, rear) > 0;
                boolean was = (f.aux & 1) != 0;
                boolean forced = input(level, pos, s, Dirs.side(sup, front, 1)) > 0 || input(level, pos, s, Dirs.side(sup, front, -1)) > 0;
                int out = f.power;
                if (in != was) {
                    f.aux = in ? 1 : 0;
                    be.setChanged();
                    if (in) out = out > 0 ? 0 : 15;
                }
                apply(level, pos, be, s, f, forced ? 0 : out);
            }
            case COUNTER -> {
                boolean l = input(level, pos, s, Dirs.side(sup, front, 1)) > 0;
                boolean r = input(level, pos, s, Dirs.side(sup, front, -1)) > 0;
                int before = f.count;
                if (l && (f.aux & 1) == 0 && f.count < 15) f.count++;
                if (r && (f.aux & 2) == 0 && f.count > 0) f.count--;
                f.aux = (l ? 1 : 0) | (r ? 2 : 0);
                if (f.count != before) be.sync();
                apply(level, pos, be, s, f, f.count >= f.setting + 1 ? 15 : 0);
            }
            case MUX -> {
                boolean sel = input(level, pos, s, rear) > 0;
                boolean l = input(level, pos, s, Dirs.side(sup, front, 1)) > 0;
                boolean r = input(level, pos, s, Dirs.side(sup, front, -1)) > 0;
                delayed(level, pos, be, s, f, (sel ? r : l) ? 15 : 0, GATE_DELAY, now);
            }
            case SYNC -> {
                boolean l = input(level, pos, s, Dirs.side(sup, front, 1)) > 0;
                boolean r = input(level, pos, s, Dirs.side(sup, front, -1)) > 0;
                boolean b = input(level, pos, s, rear) > 0;
                if (l && r && b && (f.aux & 1) == 0) {
                    f.aux = 1;
                    f.due = now + PULSE_LEN;
                    be.setChanged();
                } else if (!l && !r && !b && f.aux != 0) {
                    f.aux = 0;
                    be.setChanged();
                }
                apply(level, pos, be, s, f, now < f.due ? 15 : 0);
            }
            case RANDOM -> {
                boolean in = input(level, pos, s, rear) > 0;
                boolean was = (f.aux & 1) != 0;
                if (in != was) {
                    f.aux = in ? 1 : 0;
                    be.setChanged();
                    if (in) apply(level, pos, be, s, f, level.getRandom().nextBoolean() ? 15 : 0);
                }
            }
            case TX -> {
                boolean on = input(level, pos, s, rear) > 0;
                if (on != (f.power > 0)) {
                    f.power = on ? 15 : 0;
                    be.sync();
                }
                if (on) markTx(level, f.setting & 15, now);
            }
            case RX -> {
                if (now % 2 != 0) return;
                apply(level, pos, be, s, f, txActive(level, f.setting & 15, now) ? 15 : 0);
            }
            case SLOW_OOZE, TRIPLE_OOZE -> {
                CircuitTimings t = CircuitTimings.of(level);
                double[] v = {f.getD(0), f.getD(2), f.getD(4)};
                if (v[0] == 0 && v[1] == 0 && v[2] == 0) Living.oozeSeed(v, pos.hashCode() + s);
                double a = t.oozeLightMode(f.setting) ? Living.oozeA(level.getMaxLocalRawBrightness(pos)) : Living.OOZE_A_DEFAULT;
                Living.oozeStep(v, a, Living.oozeDt(t.oozeLoopSeconds(f.setting)));
                f.setD(0, v[0]);
                f.setD(2, v[1]);
                f.setD(4, v[2]);
                int x = Living.oozeLevelX(v[0]);
                int outs = Face.withOut(0, front, x);
                outs = Face.withOut(outs, Dirs.side(sup, front, -1), Living.oozeLevelYZ(v[1]));
                if (p == Part.TRIPLE_OOZE) outs = Face.withOut(outs, Dirs.side(sup, front, 1), Living.oozeLevelYZ(v[2]));
                boolean moved = outs != f.outs;
                applyOuts(level, pos, be, f, outs, x);
                if (moved) be.setChanged();
                else if (now % 20 == 0) be.markUnsaved();
            }
            case GAP_GEL -> {
                int[] g = Living.gap(input(level, pos, s, Dirs.side(sup, front, 1)), input(level, pos, s, Dirs.side(sup, front, -1)));
                applyOuts(level, pos, be, f, Face.withOut(Face.withOut(0, front, g[0]), rear, g[1]), g[0]);
            }
            case SPARK_BLOB -> {
                CircuitTimings t = CircuitTimings.of(level);
                if (now >= f.due && now >= f.start) {
                    int excite = input(level, pos, s, Dirs.side(sup, front, 1)) + input(level, pos, s, Dirs.side(sup, front, -1));
                    double v = Living.spark(f.getD(0), excite, input(level, pos, s, rear), t.sparkLeakPercent, t.sparkThreshold);
                    if (v >= t.sparkThreshold) {
                        v = 0;
                        f.due = now + t.sparkPulseTicks;
                        f.start = f.due + t.sparkRestTicks;
                    }
                    if (v != f.getD(0)) {
                        f.setD(0, v);
                        // Once a second the charge goes to clients for the readout.
                        if (now % 20 == 0) be.sync();
                        else if (v == 0) be.setChanged();
                    }
                }
                apply(level, pos, be, s, f, now < f.due ? 15 : 0);
            }
            case AXON_STRIP -> {
                CircuitTimings t = CircuitTimings.of(level);
                boolean above = input(level, pos, s, rear) >= t.axonThreshold;
                boolean rising = above && (f.aux & 1) == 0;
                if (above != ((f.aux & 1) != 0)) {
                    f.aux = above ? 1 : 0;
                    be.setChanged();
                }
                long fireAt = f.getL(0);
                if (rising && fireAt == 0 && now >= f.start) {
                    f.setL(0, now + t.axonDelayTicks);
                    be.setChanged();
                } else if (fireAt != 0 && now >= fireAt) {
                    f.setL(0, 0);
                    f.due = now + t.sparkPulseTicks;
                    f.start = f.due + t.sparkRestTicks;
                    be.setChanged();
                }
                apply(level, pos, be, s, f, now < f.due ? 15 : 0);
            }
            case FADE_GEL -> {
                int in = input(level, pos, s, rear);
                double v = Living.fade(f.getD(0), in, CircuitTimings.of(level).value(p, f.setting) * 20.0 / 3.0);
                if (v != f.getD(0)) f.setD(0, v);
                int out = (int) Math.round(v);
                if (out != f.power) be.setChanged();
                apply(level, pos, be, s, f, out);
            }
            case BIT_STRIP -> {
                boolean clock = input(level, pos, s, rear) > 0;
                if (clock != ((f.aux & 1) != 0)) {
                    f.aux = clock ? 1 : 0;
                    if (clock) {
                        boolean data = input(level, pos, s, Dirs.side(sup, front, 1)) > 0;
                        boolean lock = input(level, pos, s, Dirs.side(sup, front, -1)) > 0;
                        f.count = Living.shift(f.count, data, f.setting == 1, lock);
                        be.sync();
                    }
                    be.setChanged();
                }
                apply(level, pos, be, s, f, Living.shiftLevel(f.count));
            }
            case LICHEN_TILE -> {
                boolean clock = !isLichen(level, pos.relative(rear), s) && input(level, pos, s, rear) > 0;
                if (clock != ((f.aux & 1) != 0)) {
                    f.aux = clock ? 1 : 0;
                    be.setChanged();
                    if (clock && f.getL(0) != now) stepLichen(level, pos, s, now);
                }
                int v = (f.count & 1) != 0 ? 15 : 0;
                applyOuts(level, pos, be, f, Face.withOut(Face.withOut(0, sup, v), front, v), v);
            }
            case MEMORY_VEIN -> {
                CircuitTimings t = CircuitTimings.of(level);
                boolean fresh = (f.aux & 2) == 0;
                double g = fresh ? t.veinStartPercent / 100.0 : f.getD(0);
                int fwd = input(level, pos, s, rear);
                int back = input(level, pos, s, front);
                if (back <= f.power) back = 0;
                double n = Living.vein(g, fwd, back, t.veinGrowSeconds, t.veinShrinkSeconds);
                if (n != g || fresh) {
                    f.setD(0, n);
                    f.aux |= 2;
                    if (now % 20 == 0) be.sync();
                    else if (fresh) be.setChanged();
                }
                apply(level, pos, be, s, f, Living.veinLevel(fwd, n));
            }
            case BEAT_MIXER -> {
                boolean a = input(level, pos, s, Dirs.side(sup, front, 1)) > 0;
                boolean b = input(level, pos, s, Dirs.side(sup, front, -1)) > 0;
                int ca = f.count & 15, cb = f.count >> 4 & 15;
                if (input(level, pos, s, rear) > 0) {
                    ca = 0;
                    cb = 0;
                } else {
                    if (a && (f.aux & 1) == 0) ca = (ca + 1) & 15;
                    if (b && (f.aux & 2) == 0) cb = (cb + 1) & 15;
                }
                int count = ca | cb << 4, aux = (a ? 1 : 0) | (b ? 2 : 0);
                if (count != f.count) {
                    // The beat counts show in the readout, so a new count goes to clients too.
                    f.count = count;
                    f.aux = aux;
                    be.sync();
                } else if (aux != f.aux) {
                    f.aux = aux;
                    be.setChanged();
                }
                apply(level, pos, be, s, f, Living.beatMix(ca, cb, CircuitTimings.of(level).beatMixerWeights));
            }
            case BEAT_FOLLOWER -> {
                CircuitTimings t = CircuitTimings.of(level);
                double phase = f.getD(0), period = f.getD(2);
                if (!(period >= 2) || !Double.isFinite(phase)) {
                    period = t.followerStartTicks;
                    phase = 0;
                }
                period = Math.min(period, t.followerMaxTicks);
                boolean odd = (f.count & 1) != 0;
                boolean in = input(level, pos, s, rear) > 0;
                boolean beat = in && (f.aux & 1) == 0;
                if (beat) {
                    long last = f.getL(4);
                    double[] r = Living.follow(phase, period, last == 0 ? 0 : now - last, t.followerLockPercent, t.followerPhasePercent, t.followerMaxTicks);
                    phase = r[0];
                    period = r[1];
                    f.setL(4, now);
                } else {
                    phase += 1;
                    if (phase >= period) {
                        phase -= period;
                        odd = !odd;
                    }
                }
                f.setD(0, phase);
                f.setD(2, period);
                f.count = odd ? 1 : 0;
                if (in != ((f.aux & 1) != 0)) f.aux = in ? 1 : 0;
                if (beat) be.setChanged();
                else if (now % 20 == 0) be.markUnsaved();
                int bits = Living.followerBits(phase, period, odd);
                int main = (bits & 1) != 0 ? 15 : 0;
                int outs = Face.withOut(0, front, main);
                outs = Face.withOut(outs, Dirs.side(sup, front, 1), (bits & 2) != 0 ? 15 : 0);
                outs = Face.withOut(outs, Dirs.side(sup, front, -1), (bits & 4) != 0 ? 15 : 0);
                applyOuts(level, pos, be, f, outs, main);
            }
            case BOING_GEL -> {
                CircuitTimings t = CircuitTimings.of(level);
                int in = input(level, pos, s, rear);
                double amp = f.getD(0), phase = f.getD(2);
                if (!Double.isFinite(amp) || !Double.isFinite(phase)) amp = phase = 0;
                if (in > 0 && (f.aux & 1) == 0) {
                    amp = in / 15.0;
                    phase = 0;
                    level.playSound(null, pos, SoundEvents.SLIME_JUMP_SMALL, SoundSource.BLOCKS, 0.4F + in * 0.04F,
                            Living.boingPitch(in, t.boingPitchLow, t.boingPitchHigh));
                    be.setChanged();
                } else if (amp > 0) {
                    // A signal at either side is a damper: it stops the ring at once.
                    amp = sides(level, pos, s, f) > 0 ? 0 : amp * t.value(p, f.setting) / 100.0;
                    phase = (phase + t.boingStepDegrees) % 360;
                    if (amp < Living.BOING_QUIET) {
                        amp = 0;
                        be.setChanged();
                    }
                }
                if ((in > 0) != ((f.aux & 1) != 0)) {
                    f.aux = in > 0 ? 1 : 0;
                    be.setChanged();
                }
                f.setD(0, amp);
                f.setD(2, phase);
                apply(level, pos, be, s, f, Living.boingLevel(amp, phase));
            }
            case SWITCHABLE_GATE -> {
                int[] ops = CircuitTimings.of(level).gateOps;
                int op = ops[Living.gateBand(input(level, pos, s, rear), ops.length)];
                if (f.count != op) {
                    f.count = op;
                    be.sync();
                }
                int a = input(level, pos, s, Dirs.side(sup, front, 1));
                int b = input(level, pos, s, Dirs.side(sup, front, -1));
                delayed(level, pos, be, s, f, Living.gateOp(op, a, b) ? 15 : 0, GATE_DELAY, now);
            }
            case ENCODER -> {
                CircuitTimings t = CircuitTimings.of(level);
                int want = Living.encode(input(level, pos, s, Dirs.side(sup, front, 1)), input(level, pos, s, rear),
                        input(level, pos, s, Dirs.side(sup, front, -1)));
                if (f.setting == 0) {
                    delayed(level, pos, be, s, f, want, GATE_DELAY, now);
                } else {
                    // Clocked takes the bits only on its own beat; glide walks one level at a time toward them.
                    int period = f.setting == 1 ? t.encoderClockTicks : t.encoderGlideTicks;
                    if (now % period == 0) {
                        int v = f.setting == 1 ? want : Living.glide(f.power, want);
                        if (v != f.power) be.setChanged();
                        apply(level, pos, be, s, f, v);
                    }
                }
            }
            case ANALOG_MATH -> {
                CircuitTimings t = CircuitTimings.of(level);
                int a = input(level, pos, s, rear);
                int b = input(level, pos, s, Dirs.side(sup, front, 1));
                delayed(level, pos, be, s, f, Living.analogMath(f.setting, analogOp(f, t), a, b, t.analogMathCut), GATE_DELAY, now);
            }
            case ECHO_BLOB -> {
                CircuitTimings t = CircuitTimings.of(level);
                if (f.aux != f.setting) {
                    // A new mode starts with an empty buffer, which is also how a ringing loop is stopped.
                    Arrays.fill(f.extra, 0);
                    f.aux = f.setting;
                    f.count = 0;
                    be.setChanged();
                }
                int in = input(level, pos, s, rear);
                boolean idle = in == 0;
                for (int i = 0; idle && i < f.extra.length; i++) idle = f.extra[i] == 0;
                if (idle) {
                    apply(level, pos, be, s, f, 0);
                } else {
                    int delay = Living.echoDelay(t.echoDelayTicks, t.echoStretchTicks, input(level, pos, s, Dirs.side(sup, front, -1)));
                    int head = Math.floorMod(f.count, Living.ECHO_SLOTS);
                    int back = Living.echoGet(f.extra, head - delay);
                    Living.echoPut(f.extra, head, Living.echoWrite(f.setting, in, back, t.echoFeedbackPercent, t.echoGainPercent, t.echoClip));
                    f.count = (head + 1) % Living.ECHO_SLOTS;
                    be.setChanged();
                    apply(level, pos, be, s, f, back);
                }
            }
            case SPLIT_GEL -> {
                int v = Living.split(input(level, pos, s, rear), splitPercent(f, CircuitTimings.of(level)), f.setting == 1);
                int outs = Face.withOut(0, front, v);
                outs = Face.withOut(outs, Dirs.side(sup, front, 1), v);
                outs = Face.withOut(outs, Dirs.side(sup, front, -1), v);
                applyOuts(level, pos, be, f, outs, v);
            }
            case LIGHT_SENSOR -> {
                int light = level.getMaxLocalRawBrightness(pos);
                int out = light;
                if (f.setting == 1) {
                    CircuitTimings t = CircuitTimings.of(level);
                    for (int i = 1; i <= t.lightRange; i++) {
                        BlockPos q = pos.relative(front, i);
                        if (!level.hasChunkAt(q)) break;
                        light = Math.max(light, level.getMaxLocalRawBrightness(q));
                    }
                    double v = f.getD(0);
                    if (!Double.isFinite(v)) v = 0;
                    double n = Living.vactrol(v, light, t.lightRiseTicks, t.lightFallTicks);
                    if (n != v) f.setD(0, n);
                    out = (int) Math.round(n);
                }
                if (out != f.power) be.setChanged();
                apply(level, pos, be, s, f, out);
            }

            case RATE_GEL -> {
                int in = input(level, pos, s, rear);
                int window = CircuitTimings.of(level).value(p, f.setting);
                double acc = Living.rate(f.getD(0), in - (f.aux & 15), window);
                if (acc < 1e-3) acc = 0;
                if (acc != f.getD(0)) f.setD(0, acc);
                int out = Living.rateLevel(acc);
                if ((f.aux & 15) != in || out != f.power) {
                    f.aux = in;
                    be.setChanged();
                }
                apply(level, pos, be, s, f, out);
            }
            case DRIP_OSCILLATOR -> {
                CircuitTimings t = CircuitTimings.of(level);
                double phase = f.getD(0);
                if (!Double.isFinite(phase) || phase < 0) phase = 0;
                double period = Living.dripPeriod(input(level, pos, s, rear), t.dripSlowTicks, t.dripFastTicks);
                phase += 1 / period;
                if (phase >= 1) {
                    phase -= Math.floor(phase);
                    f.due = now + t.dripPulseTicks;
                    be.setChanged();
                }
                f.setD(0, phase);
                int ticks = (int) Math.round(period);
                // The readout shows the period; resend only when it moves.
                if (ticks != f.count) {
                    f.count = ticks;
                    be.sync();
                } else if (now % 20 == 0) {
                    be.markUnsaved();
                }
                int pulse = now < f.due ? 15 : 0;
                applyOuts(level, pos, be, f, Face.withOut(Face.withOut(0, front, pulse), Dirs.side(sup, front, -1), Living.dripRamp(phase)), pulse);
            }
            case SNAP_GEL -> {
                CircuitTimings t = CircuitTimings.of(level);
                int[] set = f.setting < 4 ? t.snapSets[f.setting] : Living.crushSet(t.snapCrush[Math.min(2, f.setting - 4)]);
                int snapped = Living.snap(input(level, pos, s, rear), set);
                boolean clock = sides(level, pos, s, f) > 0;
                if (clock != ((f.aux & 1) != 0)) {
                    f.aux = clock ? 1 : 0;
                    if (clock) {
                        long prev = f.getL(0);
                        // The gap between the last two clock edges lets a slow clock hold its note until the next edge.
                        f.setL(2, prev != 0 && now - prev <= Living.SNAP_MAX_GAP ? now - prev : 0);
                        f.count = snapped;
                        f.setL(0, now);
                    }
                    be.setChanged();
                }
                long last = f.getL(0);
                boolean held = last != 0 && now - last < Living.snapHold(t.snapFreeTicks, f.getL(2));
                int out = held ? Math.min(15, f.count) : snapped;
                if (out != f.power) be.setChanged();
                apply(level, pos, be, s, f, out);
            }
            case BOUNCE_BLOB -> {
                CircuitTimings t = CircuitTimings.of(level);
                boolean in = input(level, pos, s, rear) > 0;
                if (in != ((f.aux & 1) != 0)) {
                    f.aux = in ? 1 : 0;
                    if (in) f.setL(0, now);
                    be.setChanged();
                }
                long at = f.getL(0);
                int[] b = at == 0 ? new int[3] : Living.bounceAt(now - at, t.bounceCounts[f.setting % 3], t.bouncePercent, t.bounceFirstGap, f.setting >= 3);
                if (at != 0 && b[2] == 0) {
                    f.setL(0, 0);
                    be.setChanged();
                }
                int outs = Face.withOut(0, front, b[0]);
                outs = Face.withOut(outs, Dirs.side(sup, front, 1), b[1]);
                outs = Face.withOut(outs, Dirs.side(sup, front, -1), b[1]);
                applyOuts(level, pos, be, f, outs, b[0]);
            }
            case FIREFLY_GEL -> {
                CircuitTimings t = CircuitTimings.of(level);
                int k = Math.floorMod(f.setting, 4);
                double phase = f.getD(0);
                if ((f.aux & 4) == 0 || !Double.isFinite(phase)) {
                    phase = Living.fireflySeed(pos.hashCode() * 31 + s);
                    f.aux |= 4;
                    be.setChanged();
                }
                phase += 1.0 / t.fireflyPeriods[k];
                Direction left = Dirs.side(sup, front, 1), right = Dirs.side(sup, front, -1);
                for (Direction d : Dirs.plane(sup)) {
                    Face o = partAt(level, pos.relative(d), s, Part.FIREFLY_GEL);
                    if (o != null && o.getL(2) == now - 1) phase = Living.fireflyNudge(phase, t.fireflyCoupling[k]);
                }
                int edges = 0;
                for (int i = 0; i < 2; i++) {
                    Direction d = i == 0 ? left : right;
                    boolean on = partAt(level, pos.relative(d), s, Part.FIREFLY_GEL) == null && input(level, pos, s, d) > 0;
                    int bit = 8 << i;
                    if (on != ((f.aux & bit) != 0)) {
                        f.aux ^= bit;
                        if (on) edges++;
                        be.setChanged();
                    }
                }
                for (int i = 0; i < edges; i++) phase = Living.fireflyNudge(phase, t.fireflyCoupling[k]);
                boolean force = input(level, pos, s, rear) > 0;
                if (force != ((f.aux & 1) != 0)) {
                    f.aux ^= 1;
                    be.setChanged();
                } else force = false;
                if (phase >= 1 || force) {
                    phase = 0;
                    f.setL(2, now);
                    f.due = now + t.fireflyFlashTicks;
                    be.setChanged();
                }
                f.setD(0, phase);
                if (now % 20 == 0) be.markUnsaved();
                int flash = now < f.due ? 15 : 0;
                int outs = Face.withOut(0, front, (int) Math.round(Math.min(1, phase) * 15));
                outs = Face.withOut(outs, left, flash);
                outs = Face.withOut(outs, right, flash);
                applyOuts(level, pos, be, f, outs, flash);
            }
            case GLOOP_HUNT -> {
                CircuitTimings t = CircuitTimings.of(level);
                double[] v = {f.getD(0), f.getD(2)};
                if ((f.aux & 4) == 0 || !Double.isFinite(v[0]) || !Double.isFinite(v[1])) {
                    v[0] = Living.GLOOP_PREY0;
                    v[1] = Living.GLOOP_PRED0;
                    f.aux = 4;
                    be.setChanged();
                }
                int food = input(level, pos, s, rear), cull = input(level, pos, s, Dirs.side(sup, front, 1));
                if ((food > 0) != ((f.aux & 1) != 0)) {
                    f.aux ^= 1;
                    if (food > 0) v[0] += Living.GLOOP_PREY0 * food / 15.0 * t.gloopFoodPercent / 100.0;
                    be.setChanged();
                }
                if ((cull > 0) != ((f.aux & 2) != 0)) {
                    f.aux ^= 2;
                    if (cull > 0) v[1] *= 1 - cull / 15.0 * t.gloopCullPercent / 100.0;
                    be.setChanged();
                }
                Living.gloopStep(v, Living.gloopDt(t.gloopCycleSeconds));
                f.setD(0, v[0]);
                f.setD(2, v[1]);
                int prey = Living.gloopLevel(v[0], Living.GLOOP_PREY_FULL);
                int outs = Face.withOut(Face.withOut(0, front, prey), Dirs.side(sup, front, -1), Living.gloopLevel(v[1], Living.GLOOP_PRED_FULL));
                if (outs != f.outs) be.setChanged();
                else if (now % 20 == 0) be.markUnsaved();
                applyOuts(level, pos, be, f, outs, prey);
            }
            case BENJO_BLOB -> {
                CircuitTimings t = CircuitTimings.of(level);
                double pa = f.getD(0), pb = f.getD(2);
                if (!Double.isFinite(pa) || !Double.isFinite(pb)) pa = pb = 0;
                int reg = f.count & 255;
                if (reg == 0 && (f.aux & 4) == 0) {
                    reg = 0b10110010;
                    f.aux |= 4;
                }
                int r = Living.rungler(reg);
                pa += 1 / Living.benjoPeriod(t.benjoATicks, r, t.benjoModPercent, 1);
                pb += 1 / Living.benjoPeriod(t.benjoBTicks, r, t.benjoModPercent, -1);
                pa -= Math.floor(pa);
                boolean wrapB = pb >= 1;
                pb -= Math.floor(pb);
                boolean a = pa < 0.5;
                boolean ext = input(level, pos, s, rear) > 0;
                boolean extEdge = ext && (f.aux & 1) == 0;
                if (ext != ((f.aux & 1) != 0)) f.aux ^= 1;
                long lastExt = f.getL(4);
                boolean overridden = lastExt != 0 && now - lastExt < t.benjoHoldTicks;
                if (extEdge) f.setL(4, now);
                if (extEdge || (wrapB && !overridden)) {
                    reg = Living.benjoShift(reg, a, Math.floorMod(f.setting, 4));
                    be.setChanged();
                }
                if (reg != f.count) {
                    f.count = reg;
                    be.sync();
                }
                f.setD(0, pa);
                f.setD(2, pb);
                if (now % 20 == 0) be.markUnsaved();
                int main = a ? 15 : 0, stepped = Living.rungler(reg) * 15 / 7;
                int outs = Face.withOut(Face.withOut(0, front, main), Dirs.side(sup, front, -1), stepped);
                applyOuts(level, pos, be, f, outs, stepped);
            }
            case RIPPLE_SKIN -> {
                int pokeLevel = ripplePoke(level, pos, s, front);
                boolean poke = pokeLevel > 0;
                if (poke != ((f.aux & 1) != 0)) {
                    f.aux ^= 1;
                    if (poke) f.setD(0, pokeLevel / 15.0);
                    be.setChanged();
                }
                CircuitTimings t = CircuitTimings.of(level);
                if (now % t.rippleStepTicks == 0 && f.getL(4) != now) {
                    if (rippleStill(level, pos, s, f, now)) f.setL(4, now);
                    else stepRipple(level, pos, s, now, t);
                }
                int v = Living.rippleLevel(f.getD(0));
                applyOuts(level, pos, be, f, Face.withOut(Face.withOut(0, sup, v), front, v), v);
            }
            case FILL_SENSOR -> {
                if (now % 2 != 0) return;
                CircuitTimings t = CircuitTimings.of(level);
                int v = rearValue(level, pos, s, rear);
                apply(level, pos, be, s, f, Sensors.fillOutput(f.power > 0, v, Sensors.fillOn(f, t), Sensors.fillOff(f, t)) ? 15 : 0);
            }
            case CALENDAR -> {
                if (!Beat.due(now, pos, s, CircuitTimings.of(level).calendarBeat) && now - f.start > 1) return;
                apply(level, pos, be, s, f, Sensors.calendar(f.setting, Ids.dayTime(level), Ids.moonPhase(level, pos)));
            }
            case BLOCK_DETECTOR -> {
                if (!be.nudged && !Beat.due(now, pos, s, CircuitTimings.of(level).detectorBeat) && now - f.start > 1) return;
                BlockPos q = pos.relative(front);
                BlockState sample = WorldSensors.sample(f);
                boolean on = sample != null && level.hasChunkAt(q) && WorldSensors.matches(sample, level.getBlockState(q), f.setting == 1);
                apply(level, pos, be, s, f, on ? 15 : 0);
            }
            case PROXIMITY_SENSOR -> {
                CircuitTimings t = CircuitTimings.of(level);
                if (!Beat.due(now, pos, s, t.proximityBeat) && now - f.start > 1) return;
                apply(level, pos, be, s, f, WorldSensors.proximity(level, pos, s, f.setting, t.proximityRange));
            }
            case GEL_PRESSURE_PAD -> {
                if (!Beat.due(now, pos, s, CircuitTimings.of(level).padBeat) && now - f.start > 1) return;
                apply(level, pos, be, s, f, WorldSensors.pad(level, pos, s, f.setting));
            }
            case DROP_SENSOR -> {
                if (!Beat.due(now, pos, s, CircuitTimings.of(level).dropBeat) && now - f.start > 1) return;
                apply(level, pos, be, s, f, WorldSensors.drops(level, pos, front, f.text, f.setting == 1));
            }
            case GLANCE_SENSOR -> {
                CircuitTimings t = CircuitTimings.of(level);
                if (!Beat.due(now, pos, s, t.glanceBeat) && now - f.start > 1) return;
                apply(level, pos, be, s, f, WorldSensors.glance(level, pos, s, t.glanceRange, f.setting == 1));
            }
            case NUMBER_DISPLAY -> {
                // Shows the strongest signal into its back or either side; gives no output of its own.
                int v = Math.max(input(level, pos, s, rear), sides(level, pos, s, f));
                if (f.count != v) {
                    f.count = v;
                    be.sync();
                }
            }
            case GRAPH_PANEL -> {
                // Each panel keeps the strongest signal into it from any side; the graph plots the strongest of its panels.
                int v = 0;
                for (Direction d : Dirs.plane(sup)) v = Math.max(v, input(level, pos, s, d));
                if (f.count != v) {
                    f.count = v;
                    be.sync();
                }
            }
            case TINY_LAMP -> {
                // Lit from any side. The level is kept for the drawn shade; the part gives no output.
                int v = 0;
                for (Direction d : Dirs.plane(sup)) v = Math.max(v, input(level, pos, s, d));
                if (f.count != v) {
                    f.count = v;
                    be.sync();
                }
            }
            case CROSSOVER -> {
                // One way only: back to front and left to right, each at its own level. The face shows the back line.
                int straight = input(level, pos, s, rear), across = input(level, pos, s, Dirs.side(sup, front, 1));
                int outs = Face.withOut(0, front, straight);
                outs = Face.withOut(outs, Dirs.side(sup, front, -1), across);
                applyOuts(level, pos, be, f, outs, straight);
            }
            case DECODER -> {
                int bits = Living.decode(input(level, pos, s, rear), Math.floorMod(f.setting, 2));
                Direction left = Dirs.side(sup, front, 1), right = Dirs.side(sup, front, -1);
                int outs = Face.withOut(0, left, (bits & 1) != 0 ? 15 : 0);
                outs = Face.withOut(outs, front, (bits & 2) != 0 ? 15 : 0);
                outs = Face.withOut(outs, right, (bits & 4) != 0 ? 15 : 0);
                applyOuts(level, pos, be, f, outs, bits != 0 ? 15 : 0);
            }
            case SEQUENCER -> {
                CircuitTimings t = CircuitTimings.of(level);
                Direction left = Dirs.side(sup, front, 1), right = Dirs.side(sup, front, -1);
                Direction on;
                if (!Living.sequencerClocked(f.setting)) {
                    int step = t.sequencerSteps[Living.sequencerIndex(f.setting, t.sequencerSteps.length)];
                    on = switch (Living.loopSide(now, f.start, step)) {
                        case 0 -> front;
                        case 1 -> right;
                        case 2 -> rear;
                        default -> left;
                    };
                } else {
                    // Clocked: each rising edge on the back walks left, front, right.
                    boolean in = input(level, pos, s, rear) > 0;
                    if (in != ((f.aux & 1) != 0)) {
                        f.aux = in ? 1 : 0;
                        if (in) f.count = Math.floorMod(f.count, 3) + 1;
                        be.setChanged();
                    }
                    // 0 is the fresh state with nothing on yet
                    on = f.count == 1 ? left : f.count == 2 ? front : f.count == 3 ? right : null;
                }
                applyOuts(level, pos, be, f, on == null ? 0 : Face.withOut(0, on, 15), on == null ? 0 : 15);
            }
            case JELLY_JAR -> {
                // Fills one level a step while the back is on, drains one a step after; each change of input restarts the step.
                CircuitTimings t = CircuitTimings.of(level);
                boolean in = input(level, pos, s, rear) > 0;
                int step = in ? t.jarFill : t.jarDrain[Math.floorMod(f.setting, t.jarDrain.length)];
                boolean moving = in ? f.count < 15 : f.count > 0;
                if (!moving) {
                    if (f.due != 0) { f.due = 0; be.setChanged(); }
                } else if (f.due == 0 || (f.aux & 1) != (in ? 1 : 0)) {
                    f.aux = in ? 1 : 0;
                    f.due = now + step;
                    be.setChanged();
                } else if (now >= f.due) {
                    f.count = Math.max(0, Math.min(15, f.count + (in ? 1 : -1)));
                    f.due = now + step;
                    if (Living.jarStage(f.count) != Living.jarStage(f.power)) be.sync();
                    else be.setChanged();
                }
                apply(level, pos, be, s, f, f.count);
            }
            case COMBINATION_PAD -> {
                // extra[2]: buttons pressed so far in this entry; f.due: when a half entry times out; extra[6..7]: open until.
                if (Interact.expirePadEntry(f, now)) be.sync();
                apply(level, pos, be, s, f, now < f.getL(6) ? 15 : 0);
            }
            case STATE_CELL -> {
                boolean in = input(level, pos, s, rear) > 0;
                Direction left = Dirs.side(sup, front, 1), right = Dirs.side(sup, front, -1);
                if (in != ((f.aux & 1) != 0)) {
                    f.aux = in ? 1 : 0;
                    if (in) {
                        // A rising edge (re)starts the count.
                        CircuitTimings t = CircuitTimings.of(level);
                        f.due = now + t.stateCellSeconds[Math.floorMod(f.setting, t.stateCellSeconds.length)] * 20L;
                    }
                    be.setChanged();
                }
                if (f.due > 0 && input(level, pos, s, left) > 0) {
                    f.due = 0;
                    be.setChanged();
                } else if (f.due > 0 && now >= f.due) {
                    f.due = 0;
                    f.setL(0, now + PULSE_LEN);
                    be.setChanged();
                }
                boolean counting = f.due > 0, pulse = now < f.getL(0);
                int outs = Face.withOut(0, front, counting ? 15 : 0);
                outs = Face.withOut(outs, right, pulse ? 15 : 0);
                applyOuts(level, pos, be, f, outs, counting || pulse ? 15 : 0);
            }
            case SCULK_PASTE -> {
                if (be.nudged || now - f.start <= 1 || Beat.due(now, pos, s, 20)) Sculk.listen(level, pos);
                apply(level, pos, be, s, f, Sculk.output(f, now));
            }
            case SEGMENT_DRIP -> {
                if (isSegmentHead(level, pos, s, f)) runSegments(level, pos, be, s, f, now, rear);
                int lv = Math.min(15, f.count), pulse = now < f.due ? 15 : 0;
                int outs = Face.withOut(0, front, lv);
                outs = Face.withOut(outs, Dirs.side(sup, front, 1), pulse);
                outs = Face.withOut(outs, Dirs.side(sup, front, -1), pulse);
                applyOuts(level, pos, be, f, outs, lv);
            }
        }
    }

    /** Pulse Former stretch length; the index lives in {@code count}, so old faces start on the first length. */
    public static int stretchTicks(Face f, CircuitTimings t) {
        return t.pulseStretchTicks[Math.floorMod(f.count, t.pulseStretchTicks.length)];
    }

    /** The face on support s at q when it is the given part, else null. */
    public static Face partAt(Level level, BlockPos q, int s, Part part) {
        if (!level.hasChunkAt(q)) return null;
        CircuitBE nb = Circuits.at(level, q);
        if (nb == null) return null;
        Face o = nb.face(s);
        return o != null && o.kind == Face.PART && o.partType() == part ? o : null;
    }

    /** Every Ripple Skin tile joined to the one at pos on the same support, up to the pack limit. */
    public static List<BlockPos> ripplePatch(Level level, BlockPos pos, int s, int max) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(pos);
        seen.add(pos);
        Direction[] plane = Dirs.plane(Dirs.D[s]);
        while (!queue.isEmpty() && found.size() < max) {
            BlockPos q = queue.poll();
            found.add(q);
            for (Direction d : plane) {
                BlockPos n = q.relative(d);
                if (!seen.contains(n) && partAt(level, n, s, Part.RIPPLE_SKIN) != null) {
                    seen.add(n);
                    queue.add(n);
                }
            }
        }
        return found;
    }

    /**
     * Strongest poke reaching a Ripple Skin tile: a signal on any side that is not another tile and not its own
     * front (which it drives), or strong power in the block it lies on from anything but the tile itself.
     */
    private static int ripplePoke(Level level, BlockPos pos, int s, Direction front) {
        int best = 0;
        for (Direction d : Dirs.plane(Dirs.D[s])) {
            if (d == front || partAt(level, pos.relative(d), s, Part.RIPPLE_SKIN) != null) continue;
            best = Math.max(best, input(level, pos, s, d));
        }
        Direction sup = Dirs.D[s];
        BlockPos support = pos.relative(sup);
        if (level.hasChunkAt(support) && level.getBlockState(support).isRedstoneConductor(level, support)) {
            best = Math.max(best, Circuits.strongInto(level, support, pos, true));
        }
        return best;
    }

    /** Height a Ripple Skin tile had before this tick's step: tiles already stepped this tick keep it as their previous height. */
    private static double rippleBefore(Face f, long now) {
        double u = f.getL(4) == now ? f.getD(2) : f.getD(0);
        return Double.isFinite(u) ? u : 0;
    }

    /** A tile at rest with neighbours at rest stays at rest: no patch walk, no save and no resend. */
    private static boolean rippleStill(Level level, BlockPos pos, int s, Face f, long now) {
        if (f.getD(0) != 0 || f.getD(2) != 0) return false;
        for (Direction d : Dirs.plane(Dirs.D[s])) {
            Face n = partAt(level, pos.relative(d), s, Part.RIPPLE_SKIN);
            if (n != null && rippleBefore(n, now) != 0) return false;
        }
        return true;
    }

    /**
     * Step every tile of a Ripple Skin patch at once. Edges reflect: a missing neighbour counts as the tile itself.
     * Tiles already stepped this tick (a patch larger than the pack limit is walked in parts) are left out, so no
     * tile ever steps twice. All new heights are worked out first; outputs and neighbour updates follow.
     */
    private static void stepRipple(Level level, BlockPos pos, int s, long now, CircuitTimings t) {
        List<BlockPos> patch = new ArrayList<>();
        for (BlockPos q : ripplePatch(level, pos, s, t.rippleLimit())) {
            Face f = partAt(level, q, s, Part.RIPPLE_SKIN);
            if (f != null && f.getL(4) != now) patch.add(q);
        }
        Direction[] plane = Dirs.plane(Dirs.D[s]);
        int size = patch.size();
        Face[] faces = new Face[size];
        CircuitBE[] owners = new CircuitBE[size];
        for (int i = 0; i < size; i++) {
            owners[i] = Circuits.at(level, patch.get(i));
            faces[i] = owners[i].face(s);
        }
        double[] next = new double[size];
        for (int i = 0; i < size; i++) {
            double u = rippleBefore(faces[i], now), sum = 0;
            for (Direction d : plane) {
                Face n = partAt(level, patch.get(i).relative(d), s, Part.RIPPLE_SKIN);
                sum += n == null ? u : rippleBefore(n, now);
            }
            double prev = faces[i].getD(2);
            next[i] = Living.ripple(u, Double.isFinite(prev) ? prev : u, sum, plane.length, t.rippleSpeedPercent, t.rippleDampPercent);
            if (!Double.isFinite(next[i]) || Math.abs(next[i]) < 1e-3) next[i] = 0;
        }
        boolean[] moved = new boolean[size];
        for (int i = 0; i < size; i++) {
            Face f = faces[i];
            double u = rippleBefore(f, now);
            moved[i] = u != 0 || f.getD(2) != 0 || next[i] != 0;
            f.setD(2, u);
            f.setD(0, next[i]);
            f.setL(4, now);
        }
        // Second pass: neighbour updates may change the world, so check each tile is still there first.
        for (int i = 0; i < size; i++) {
            BlockPos q = patch.get(i);
            CircuitBE be = Circuits.at(level, q);
            Face f = faces[i];
            if (be != owners[i] || be.face(s) != f) continue;
            int v = Living.rippleLevel(next[i]);
            Direction sup = Dirs.D[s], front = Dirs.D[f.facing];
            applyOuts(level, q, be, f, Face.withOut(Face.withOut(0, sup, v), front, v), v);
            if (moved[i]) be.setChanged();
        }
    }

    /** The segment that the one at pos feeds: the Segment Drip in front of it, unless that one points straight back. */
    private static BlockPos nextSegment(Level level, BlockPos pos, int s, Face f) {
        Direction front = Dirs.D[f.facing];
        BlockPos q = pos.relative(front);
        Face o = partAt(level, q, s, Part.SEGMENT_DRIP);
        return o == null || Dirs.D[o.facing] == front.getOpposite() ? null : q;
    }

    /** A chain starts at a segment that no other segment feeds. */
    private static boolean isSegmentHead(Level level, BlockPos pos, int s, Face f) {
        for (Direction d : Dirs.plane(Dirs.D[s])) {
            BlockPos q = pos.relative(d);
            Face o = partAt(level, q, s, Part.SEGMENT_DRIP);
            if (o != null && pos.equals(nextSegment(level, q, s, o))) return false;
        }
        return true;
    }

    public static final int SEGMENT_MAX = 16;

    /** The chain from its head, in order, up to {@link #SEGMENT_MAX} segments. */
    public static List<BlockPos> segmentChain(Level level, BlockPos head, int s) {
        List<BlockPos> chain = new ArrayList<>();
        BlockPos q = head;
        while (q != null && chain.size() < SEGMENT_MAX && !chain.contains(q)) {
            chain.add(q);
            q = nextSegment(level, q, s, Circuits.at(level, q).face(s));
        }
        return chain;
    }

    /**
     * The head runs the program. A rising gate on its back starts the chain; each segment in turn ramps, holds or
     * steps for its own time and sends an end pulse out of its sides. A gate still on at the end starts it again.
     * Every segment's front carries the chain level, which stays at the last level when the chain stops.
     */
    private static void runSegments(Level level, BlockPos pos, CircuitBE be, int s, Face f, long now, Direction rear) {
        CircuitTimings t = CircuitTimings.of(level);
        boolean gate = input(level, pos, s, rear) > 0;
        boolean rising = gate && (f.aux & 1) == 0;
        if (gate != ((f.aux & 1) != 0)) {
            f.aux ^= 1;
            be.setChanged();
        }
        if (rising) {
            f.aux |= 2;
            f.setL(4, now);
            be.setChanged();
        }
        if ((f.aux & 2) == 0) return;
        List<BlockPos> chain = segmentChain(level, pos, s);
        long e = now - f.getL(4);
        int from = (f.aux & 4) != 0 ? f.extra[7] & 15 : 0;
        if (rising) {
            from = 0;
            f.aux &= ~4;
        }
        int lv = from;
        long acc = 0;
        boolean done = true;
        for (int i = 0; i < chain.size(); i++) {
            Face seg = Circuits.at(level, chain.get(i)).face(s);
            int dur = t.segmentTicks[Math.max(0, Math.min(3, seg.delay - 1))];
            int st = seg.setting;
            int kind = st < 4 ? 0 : st == 4 ? 1 : 2;
            int target = st < 4 ? t.segmentLevels[st] : st > 4 ? t.segmentLevels[Math.min(3, st - 5)] : lv;
            if (e < acc + dur) {
                lv = Living.segmentLevel(kind, lv, target, e - acc, dur);
                done = false;
                break;
            }
            lv = kind == 1 ? lv : target;
            acc += dur;
            if (e == acc) {
                CircuitBE sb = Circuits.at(level, chain.get(i));
                seg.due = now + PULSE_LEN;
                sb.setChanged();
            }
        }
        if (done) {
            if (gate) {
                f.setL(4, now);
                f.extra[7] = lv;
                f.aux |= 4;
            } else f.aux &= ~2;
            be.setChanged();
        }
        for (BlockPos q : chain) {
            CircuitBE sb = Circuits.at(level, q);
            Face seg = sb.face(s);
            if (seg.count != lv) {
                seg.count = lv;
                sb.setChanged();
            }
        }
    }

    public static boolean isLichen(Level level, BlockPos q, int s) {
        CircuitBE nb = Circuits.at(level, q);
        if (nb == null) return false;
        Face o = nb.face(s);
        return o != null && o.kind == Face.PART && o.partType() == Part.LICHEN_TILE;
    }

    /** Every Lichen Tile joined to the one at pos on the same support, up to the pack limit. */
    public static List<BlockPos> lichenPatch(Level level, BlockPos pos, int s, int max) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(pos);
        seen.add(pos);
        Direction[] plane = Dirs.plane(Dirs.D[s]);
        while (!queue.isEmpty() && found.size() < max) {
            BlockPos q = queue.poll();
            found.add(q);
            for (Direction d : plane) {
                BlockPos n = q.relative(d);
                if (!seen.contains(n) && isLichen(level, n, s)) {
                    seen.add(n);
                    queue.add(n);
                }
            }
        }
        return found;
    }

    /** Step a whole patch at once. A plain signal at the left or right of an edge tile counts as a live neighbour, which seeds the pattern. */
    private static void stepLichen(Level level, BlockPos pos, int s, long now) {
        List<BlockPos> patch = lichenPatch(level, pos, s, CircuitTimings.of(level).lichenLimit());
        Face self = Circuits.at(level, pos).face(s);
        boolean rule150 = self.setting == 1;
        Direction[] plane = Dirs.plane(Dirs.D[s]);
        int size = patch.size();
        boolean[] next = new boolean[size];
        Face[] faces = new Face[size];
        CircuitBE[] owners = new CircuitBE[size];
        for (int i = 0; i < size; i++) {
            BlockPos q = patch.get(i);
            owners[i] = Circuits.at(level, q);
            Face f = faces[i] = owners[i].face(s);
            Direction tileFront = Dirs.D[f.facing];
            int live = 0;
            for (Direction d : plane) {
                BlockPos n = q.relative(d);
                if (isLichen(level, n, s)) {
                    if ((Circuits.at(level, n).face(s).count & 1) != 0) live++;
                } else if (d.getAxis() != tileFront.getAxis() && input(level, q, s, d) > 0) live++;
            }
            next[i] = Living.lichen((f.count & 1) != 0, live, rule150);
        }
        boolean[] flipped = new boolean[size];
        for (int i = 0; i < size; i++) {
            Face f = faces[i];
            int count = next[i] ? 1 : 0;
            flipped[i] = f.count != count;
            f.count = count;
            f.setL(0, now);
        }
        // Second pass: neighbour updates may change the world, so check each tile is still there first.
        for (int i = 0; i < size; i++) {
            BlockPos q = patch.get(i);
            CircuitBE be = Circuits.at(level, q);
            Face f = faces[i];
            if (be != owners[i] || be.face(s) != f) continue;
            int v = next[i] ? 15 : 0;
            Direction sup = Dirs.D[s], front = Dirs.D[f.facing];
            applyOuts(level, q, be, f, Face.withOut(Face.withOut(0, sup, v), front, v), v);
            if (flipped[i]) be.setChanged();
        }
    }

    /** Analog Math operation: the one picked by sneak-use (stored one higher in the count), else the pack default. */
    public static int analogOp(Face f, CircuitTimings t) {
        return f.count > 0 ? Math.floorMod(f.count - 1, Living.ANALOG_OPS.length) : t.analogMathOp;
    }

    /** Split Gel percent: the dial step picked by sneak-use (stored one higher in the count), else the pack default. */
    public static int splitPercent(Face f, CircuitTimings t) {
        return f.count > 0 ? t.splitDial[Math.floorMod(f.count - 1, t.splitDial.length)] : t.splitPercent;
    }

    private static void markTx(Level level, int freq, long now) {
        synchronized (TX_LAST) {
            long[] a = TX_LAST.computeIfAbsent(level, k -> {
                long[] fresh = new long[16];
                Arrays.fill(fresh, -1L);
                return fresh;
            });
            a[freq] = now;
        }
    }

    /** Version glue replaces this where the analog-output call takes a direction. */
    public interface Analog { int read(BlockState st, Level level, BlockPos pos, Direction dir); }
    public static Analog ANALOG = (st, level, pos, dir) -> 0;

    public static boolean txActive(Level level, int freq, long now) {
        synchronized (TX_LAST) {
            long[] a = TX_LAST.get(level);
            // -1 means never sent, so a send on world tick 0 still counts; a stale future time never does.
            return a != null && a[freq] >= 0 && now >= a[freq] && now - a[freq] <= 2;
        }
    }

    /** Rear reading of a comparator: container, block behind a block, framed item, or plain signal. */
    private static int rearValue(Level level, BlockPos pos, int s, Direction rear) {
        BlockPos q = pos.relative(rear);
        if (!level.hasChunkAt(q)) return 0;
        BlockState st = level.getBlockState(q);
        if (st.hasAnalogOutputSignal()) return ANALOG.read(st, level, q, rear.getOpposite());
        int v = input(level, pos, s, rear);
        if (v >= 15) return v;
        if (st.isRedstoneConductor(level, q)) {
            BlockPos q2 = q.relative(rear);
            if (level.hasChunkAt(q2)) {
                BlockState st2 = level.getBlockState(q2);
                if (st2.hasAnalogOutputSignal()) return ANALOG.read(st2, level, q2, rear.getOpposite());
                int fv = frameValue(level, q2, rear);
                if (fv >= 0) return fv;
            }
        } else {
            int fv = frameValue(level, q, rear);
            if (fv >= 0) return fv;
        }
        return v;
    }

    private static int frameValue(Level level, BlockPos q, Direction rear) {
        for (ItemFrame fr : level.getEntitiesOfClass(ItemFrame.class, new AABB(q), e -> e.getDirection() == rear)) {
            return fr.getItem().isEmpty() ? 0 : fr.getRotation() % 8 + 1;
        }
        return -1;
    }
}
