package com.slimycircuits.core;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Sculk Paste hearing. Each level keeps the few blocks that hold a Sculk Paste face; the loader's game event hook
 * hands every vibration to {@link #heard}, which only looks at those blocks. Blocks drop out of the list once they
 * no longer hold one, so plain paste and other parts never cost anything here.
 */
public final class Sculk {
    private Sculk() {}

    private static final Map<Level, Set<BlockPos>> EARS = new WeakHashMap<>();

    /** Called from the part's tick so the block is listed (again after a reload). */
    static void listen(Level level, BlockPos pos) {
        EARS.computeIfAbsent(level, l -> new HashSet<>()).add(pos.immutable());
    }

    /** Vanilla sculk sensor strength for a vibration {@code d} blocks away. */
    public static int strength(double d, int range) {
        return Math.max(1, 15 - (int) Math.floor(15.0 / range * d));
    }

    /** A vibration of the given frequency (1-15) at {@code at}. */
    public static void heard(Level level, Vec3 at, int frequency) {
        if (frequency <= 0 || level.isClientSide()) return;
        Set<BlockPos> ears = EARS.get(level);
        if (ears == null || ears.isEmpty()) return;
        CircuitTimings t = CircuitTimings.of(level);
        long now = level.getGameTime();
        for (Iterator<BlockPos> it = ears.iterator(); it.hasNext(); ) {
            BlockPos pos = it.next();
            if (!level.hasChunkAt(pos)) {
                it.remove();
                continue;
            }
            CircuitBE be = Circuits.at(level, pos);
            boolean any = false;
            if (be != null) {
                for (int s = 0; s < 6; s++) {
                    Face f = be.faces[s];
                    if (f == null || f.kind != Face.PART || f.partType() != Part.SCULK_PASTE) continue;
                    any = true;
                    double d = WorldSensors.faceCentre(pos, s).distanceTo(at);
                    if (d > t.sculkRange) continue;
                    f.count = frequency;
                    f.aux = strength(d, t.sculkRange);
                    f.due = now + t.sculkHold;
                }
            }
            if (!any) it.remove();
        }
    }

    /** What the face sends now: the last frequency (or distance strength) until the hold runs out. */
    static int output(Face f, long now) {
        if (now >= f.due) return 0;
        return f.setting == 1 ? f.aux : f.count;
    }
}
