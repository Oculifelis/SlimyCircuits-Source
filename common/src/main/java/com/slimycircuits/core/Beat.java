package com.slimycircuits.core;

import net.minecraft.core.BlockPos;

/** Spreads slow scans over time so many sensors placed together do not all scan on the same tick. */
public final class Beat {
    private Beat() {}

    /** Offset of the face at pos on side s within any beat, the same every call. */
    public static int offset(long pos, int side) {
        long h = pos * 0x9E3779B97F4A7C15L + side * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (int) (h & 0x7FFFFFFF);
    }

    /** True on one tick in every {@code every}, at a time picked by the face's place. */
    public static boolean due(long now, BlockPos pos, int side, int every) {
        return dueKey(now, pos.asLong(), side, every);
    }

    public static boolean dueKey(long now, long pos, int side, int every) {
        if (every <= 1) return true;
        return Math.floorMod(now + offset(pos, side), (long) every) == 0;
    }
}
