package com.slimycircuits.core;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Component behaviour: repeaters, comparators and the gate family. Timings are constants here. */
public final class Logic {
    private Logic() {}

    public static final int[] CLOCK_HALF = {10, 20, 30, 40};
    public static final int[] ACLOCK_PERIOD = {20, 40, 60, 80};
    public static final int[] SLOW_WAIT = {20, 40, 60, 80};
    public static final int GATE_DELAY = 2;
    public static final int[] TIMER_SECONDS = {1, 2, 5, 10, 20, 30, 60};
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

    /** Strength arriving from the space beside pos in direction d, for the face on support s. */
    public static int input(Level level, BlockPos pos, int s, Direction d) {
        BlockPos q = pos.relative(d);
        if (!level.hasChunkAt(q)) return 0;
        int v = level.getSignal(q, d);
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
    }

    private static void apply(Level level, BlockPos pos, CircuitBE be, int s, Face f, int v) {
        if (f.power == v) return;
        f.power = v;
        be.sync();
        Direction out = emitDir(f, Dirs.D[s]);
        level.updateNeighborsAt(pos, Circuits.BLOCK);
        if (out != null) level.updateNeighborsAt(pos.relative(out), Circuits.BLOCK);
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
                int half = CLOCK_HALF[f.setting & 3];
                boolean on = !stopped && ((now - f.start) / half) % 2 == 0;
                apply(level, pos, be, s, f, on ? 15 : 0);
            }
            case ACLOCK -> {
                boolean stopped = input(level, pos, s, rear) > 0;
                int period = ACLOCK_PERIOD[f.setting & 3];
                boolean on = !stopped && Math.floorMod(now - f.start, (long) period) < 2;
                apply(level, pos, be, s, f, on ? 15 : 0);
            }
            case FAST -> delayed(level, pos, be, s, f, input(level, pos, s, rear) > 0 ? 15 : 0, 1, now);
            case SLOW -> delayed(level, pos, be, s, f, input(level, pos, s, rear) > 0 ? 15 : 0, SLOW_WAIT[f.setting & 3], now);
            case ROTARY -> delayed(level, pos, be, s, f, input(level, pos, s, rear) > 0 ? 15 : 0, GATE_DELAY, now);
            case TIMER -> {
                if (input(level, pos, s, rear) > 0) {
                    f.start = now;
                    f.due = 0;
                } else if (now - f.start >= TIMER_SECONDS[f.setting % 7] * 20L) {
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
                    if (in == (f.setting == 0)) f.due = now + PULSE_LEN;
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
        }
    }

    private static void markTx(Level level, int freq, long now) {
        synchronized (TX_LAST) {
            long[] a = TX_LAST.computeIfAbsent(level, k -> new long[16]);
            a[freq] = now;
        }
    }

    /** Version glue replaces this where the analog-output call takes a direction. */
    public interface Analog { int read(BlockState st, Level level, BlockPos pos, Direction dir); }
    public static Analog ANALOG = (st, level, pos, dir) -> 0;

    private static boolean txActive(Level level, int freq, long now) {
        synchronized (TX_LAST) {
            long[] a = TX_LAST.get(level);
            return a != null && a[freq] != 0 && now - a[freq] <= 2;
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
