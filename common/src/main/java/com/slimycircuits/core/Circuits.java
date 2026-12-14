package com.slimycircuits.core;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Static hooks shared by the core. The block is set by the registration code. */
public final class Circuits {
    private Circuits() {}

    public static Block BLOCK;

    /** One face of one circuit space: its position and support ordinal. Never collides, unlike a packed long. */
    public record Spot(BlockPos pos, int side) {}

    /** Solver state, one per thread, so two levels solving on different threads never share it. */
    private static final class SolveState {
        /** Paste nodes being solved right now; their emissions read as zero. */
        final Set<Spot> solving = new HashSet<>();
        int depth;
    }

    private static final ThreadLocal<SolveState> STATE = ThreadLocal.withInitial(SolveState::new);

    /** Paste nodes being solved right now on this thread. */
    public static Set<Spot> solving() { return STATE.get().solving; }

    /** How many solves are nested on this thread. */
    public static int depth() { return STATE.get().depth; }

    static void enter() { STATE.get().depth++; }

    static void leave() { STATE.get().depth--; }

    /**
     * Asked before paste takes strong power from the block it lies on. {@code source} is the block giving the power,
     * {@code support} the block the paste lies on and {@code paste} the paste's own block. Return false to ignore that
     * source, for blocks whose sides can be switched off.
     */
    @FunctionalInterface
    public interface StrongSource {
        boolean gives(Level level, BlockPos source, BlockPos support, BlockPos paste);
    }

    private static final List<StrongSource> STRONG_SOURCES = new CopyOnWriteArrayList<>();

    /** Adds a check other mods use to stop paste taking strong power from some of their blocks. */
    public static void addStrongSource(StrongSource check) {
        STRONG_SOURCES.add(check);
    }

    /** Strong power reaching {@code support}, leaving out sources a {@link StrongSource} turns down for this paste. */
    public static int strongInto(Level level, BlockPos support, BlockPos paste) {
        return strongInto(level, support, paste, false);
    }

    /** As {@link #strongInto(Level, BlockPos, BlockPos)}; with {@code notSelf} the paste's own space is not counted as a source. */
    public static int strongInto(Level level, BlockPos support, BlockPos paste, boolean notSelf) {
        if (!level.hasChunkAt(support)) return 0;
        int best = 0;
        for (Direction d : Direction.values()) {
            BlockPos source = support.relative(d);
            if (notSelf && source.equals(paste)) continue;
            // Never load a neighbouring chunk just to read its power.
            if (!level.hasChunkAt(source)) continue;
            int s = level.getDirectSignal(source, d);
            if (s <= best || !allowed(level, source, support, paste)) continue;
            best = s;
            if (best >= 15) break;
        }
        return best;
    }

    private static boolean allowed(Level level, BlockPos source, BlockPos support, BlockPos paste) {
        for (StrongSource check : STRONG_SOURCES) {
            if (!check.gives(level, source, support, paste)) return false;
        }
        return true;
    }

    public static Spot key(BlockPos p, int s) {
        return new Spot(p.immutable(), s);
    }

    /**
     * Signal reaching a face on support {@code s} from the space at {@code q}, which lies in direction {@code d}.
     * A neighbouring circuit only counts its faces that can touch this one: a face on the opposite surface
     * (a ceiling part beside a floor part) lies across the gap and is left out.
     */
    public static int sideSignal(Level level, BlockPos q, Direction d, int s) {
        if (!level.hasChunkAt(q)) return 0;
        if (level.getBlockState(q).getBlock() == BLOCK && level.getBlockEntity(q) instanceof CircuitBE nb) {
            return emission(nb, d.getOpposite(), true, false, Dirs.D[s].getOpposite().ordinal());
        }
        return level.getSignal(q, d);
    }

    /** Signal read by a block entity from its neighbour, or 0 when that neighbour's chunk is not loaded. */
    public static int signal(Level level, BlockPos q, Direction d) {
        return level.hasChunkAt(q) ? level.getSignal(q, d) : 0;
    }

    public static CircuitBE at(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof CircuitBE c ? c : null;
    }

    /** Level emitted by the faces of a circuit toward the neighbour on side {@code s}. */
    public static int emission(CircuitBE be, Direction s, boolean askerIsCircuit, boolean strongOnly) {
        return emission(be, s, askerIsCircuit, strongOnly, -1);
    }

    /** As {@link #emission(CircuitBE, Direction, boolean, boolean)}, leaving out the face on support {@code skip} (-1 for none). */
    public static int emission(CircuitBE be, Direction s, boolean askerIsCircuit, boolean strongOnly, int skip) {
        int best = 0;
        Set<Spot> solving = solving();
        for (int i = 0; i < 6; i++) {
            Face f = be.face(i);
            if (f == null || i == skip) continue;
            boolean multi = f.kind == Face.PART && f.partType().multiOut();
            if (!multi && f.power <= best) continue;
            Direction sup = Dirs.D[i];
            if (f.isPaste()) {
                if (askerIsCircuit || (!solving.isEmpty() && solving.contains(key(be.getBlockPos(), i)))) continue;
                boolean toSupport = sup == s;
                boolean arm = !strongOnly && s.getAxis() != sup.getAxis() && (f.arms == 0 || f.hasArm(s));
                if (toSupport || arm) best = f.power;
            } else {
                best = Math.max(best, Logic.levelToward(f, sup, s));
            }
        }
        return best;
    }
}
