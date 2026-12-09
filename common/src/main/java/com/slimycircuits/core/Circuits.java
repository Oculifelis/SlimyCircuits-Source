package com.slimycircuits.core;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Static hooks shared by the core. The block is set by the registration code. */
public final class Circuits {
    private Circuits() {}

    public static Block BLOCK;
    /** Paste nodes (position, support ordinal) being solved right now; their emissions read as zero. */
    public static final Set<Long> SOLVING = new HashSet<>();
    public static int depth;

    public static long key(BlockPos p, int s) {
        return p.asLong() * 8L + s;
    }

    public static CircuitBE at(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof CircuitBE c ? c : null;
    }

    /** Level emitted by the faces of a circuit toward the neighbour on side {@code s}. */
    public static int emission(CircuitBE be, Direction s, boolean askerIsCircuit, boolean strongOnly) {
        int best = 0;
        for (int i = 0; i < 6; i++) {
            Face f = be.face(i);
            if (f == null) continue;
            boolean multi = f.kind == Face.PART && f.partType().multiOut();
            if (!multi && f.power <= best) continue;
            Direction sup = Dirs.D[i];
            if (f.isPaste()) {
                if (askerIsCircuit || SOLVING.contains(key(be.getBlockPos(), i))) continue;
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
