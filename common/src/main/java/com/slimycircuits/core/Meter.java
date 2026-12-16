package com.slimycircuits.core;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * Signal Meter Block: reads the strongest signal into any side and shows it as a bar in the gauge window on all four
 * sides. The level lives in the block entity, never the block state, so a fast clock never rebuilds the chunk.
 */
public final class Meter {
    private Meter() {}

    public static final String BAR = Mesh.NS + "signal_meter_bar";
    @SuppressWarnings("unchecked")
    private static final List<Mesh.Quad>[] BARS = new List[16];
    private static int barsGeneration = -1;

    /** The strongest signal coming into the block from any of its six sides. */
    public static int read(Level level, BlockPos pos) {
        int v = 0;
        for (Direction d : Dirs.D) v = Math.max(v, Circuits.signal(level, pos.relative(d), d));
        return Math.min(15, v);
    }

    /** The bar for level {@code lv} on the four sides, shared by every meter at that level. */
    public static List<Mesh.Quad> bar(int lv) {
        lv = Math.max(0, Math.min(15, lv));
        if (barsGeneration != Mesh.generation) {
            java.util.Arrays.fill(BARS, null);
            barsGeneration = Mesh.generation;
        }
        List<Mesh.Quad> q = BARS[lv];
        if (q == null) {
            q = new ArrayList<>();
            if (lv > 0) {
                for (Direction s : Dirs.plane(Direction.UP)) {
                    // Just outside the side face; the sprite's bar fills x 7..8, level 15 reaches row 1.
                    float y0 = (16 - lv) / 16f;
                    Mesh.add(q, s, Direction.UP, -0.002f, BAR, 7f / 16f, y0, 9f / 16f, 1f, null);
                    q.get(q.size() - 1).glow = true;
                }
            }
            q = List.copyOf(q);
            BARS[lv] = q;
        }
        return q;
    }
}
