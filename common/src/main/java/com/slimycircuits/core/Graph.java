package com.slimycircuits.core;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Signal Graph Panels: panels on one wall facing the same way join into rectangles of at most {@code graph_max_panels}
 * a side. Each rectangle plots the strongest input of its panels as a scrolling line, newest on the right. Sampling and
 * drawing happen only on the client while the graph is drawn; nothing is saved or sent.
 */
public final class Graph {
    private Graph() {}

    private static final String SCREEN = Mesh.NS + "graph_panel_screen";
    private static final String WHITE = "minecraft:block/white_concrete";

    private record Key(BlockPos anchor, int side, Direction up) {}

    private static final Map<Key, GraphBuffer> BUFFERS = new HashMap<>();
    private static WeakReference<Level> bufferLevel = new WeakReference<>(null);

    public static String screenSprite() {
        return SCREEN;
    }

    /** The "up" of a panel's picture: straight up on walls, the placed facing on floors and ceilings. */
    public static Direction up(Direction support, Face f) {
        return support.getAxis().isHorizontal() ? Direction.UP : Dirs.D[f.facing];
    }

    /** The direction to the right of the picture. */
    public static Direction right(Direction support, Direction up) {
        return Dirs.side(support, up, -1);
    }

    static boolean panel(Level level, BlockPos pos, int s, Direction up) {
        if (!level.hasChunkAt(pos)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof CircuitBE c)) return false;
        Face f = c.faces[s];
        if (f == null || f.kind != Face.PART || f.partType() != Part.GRAPH_PANEL) return false;
        return up(Dirs.D[s], f) == up;
    }

    /** How many panels in a row continue from {@code pos} toward {@code d}, not counting {@code pos}. */
    static int run(Level level, BlockPos pos, int s, Direction up, Direction d, int limit) {
        int n = 0;
        BlockPos p = pos.relative(d);
        while (n < limit && panel(level, p, s, up)) {
            n++;
            p = p.relative(d);
        }
        return n;
    }

    /**
     * Where a panel sits in its graph: {x, y, width, height}, counted from the bottom-left. A run longer than
     * {@code cap} splits into graphs of {@code cap} panels.
     */
    public static int[] cell(int left, int right, int below, int above, int cap) {
        int x = left % cap, y = below % cap;
        int w = Math.min(cap, left + 1 + right - (left - x)), h = Math.min(cap, below + 1 + above - (below - y));
        return new int[] {x, y, w, h};
    }

    // Only stack rows whose capped horizontal spans coincide. Every panel in a rectangle
    // then resolves the same anchor and size, even when the surrounding wall has holes.
    static int[] layout(Level level, BlockPos pos, int s, Direction up, Direction right, int cap) {
        int left = run(level, pos, s, up, right.getOpposite(), Integer.MAX_VALUE);
        int x = left % cap;
        int rt = run(level, pos, s, up, right, cap - 1 - x);
        int width = x + rt + 1;
        BlockPos start = pos.relative(right, -x);
        int below = 0, above = 0;
        while (matchesRow(level, start.relative(up, -below - 1), s, up, right, width, cap)) below++;
        while (above < cap - 1 - below % cap && matchesRow(level, start.relative(up, above + 1), s, up, right, width, cap)) above++;
        return cell(x, rt, below, above, cap);
    }

    private static boolean matchesRow(Level level, BlockPos start, int s, Direction up, Direction right, int width, int cap) {
        if (!panel(level, start, s, up)) return false;
        return run(level, start, s, up, right.getOpposite(), Integer.MAX_VALUE) % cap == 0
                && 1 + run(level, start, s, up, right, cap - 1) == width;
    }

    /** The picture row of level {@code v} in a graph {@code rows} pixels tall, 0 at the top; three pixels of frame stay clear. */
    public static int row(int v, int rows) {
        int inner = rows - 6;
        return rows - 3 - Math.round(Math.max(0, Math.min(15, v)) / 15f * inner);
    }

    /** Frame and trace quads for every graph panel in {@code be}. Empty when it has none. */
    public static List<Mesh.Quad> overlay(CircuitBE be) {
        Level level = be.getLevel();
        if (level == null) return List.of();
        List<Mesh.Quad> out = null;
        for (int s = 0; s < 6; s++) {
            Face f = be.faces[s];
            if (f == null || f.kind != Face.PART || f.partType() != Part.GRAPH_PANEL) continue;
            if (out == null) out = new ArrayList<>();
            draw(out, level, be.getBlockPos(), s, f);
        }
        return out == null ? List.of() : out;
    }

    private static void draw(List<Mesh.Quad> out, Level level, BlockPos pos, int s, Face f) {
        Direction sup = Dirs.D[s], up = up(sup, f), right = right(sup, up);
        CircuitTimings t = CircuitTimings.of(level);
        int[] c = layout(level, pos, s, up, right, t.graphMaxPanels);
        int x = c[0], y = c[1], w = c[2], h = c[3];
        float hz = Mesh.PLATE + 0.002f;
        // Frame on every side that has no panel of the same graph beyond it.
        boolean top = y == h - 1, bottom = y == 0, l = x == 0, r = x == w - 1;
        if (top) Mesh.add(out, sup, up, hz, Mesh.NS + "graph_panel_edge_top", 0, 0, 1, 1, null);
        if (bottom) Mesh.add(out, sup, up, hz, Mesh.NS + "graph_panel_edge_bottom", 0, 0, 1, 1, null);
        if (l) Mesh.add(out, sup, up, hz, Mesh.NS + "graph_panel_edge_left", 0, 0, 1, 1, null);
        if (r) Mesh.add(out, sup, up, hz, Mesh.NS + "graph_panel_edge_right", 0, 0, 1, 1, null);
        if (top && l) Mesh.add(out, sup, up, hz + 0.001f, Mesh.NS + "graph_panel_corner_tl", 0, 0, 1, 1, null);
        if (top && r) Mesh.add(out, sup, up, hz + 0.001f, Mesh.NS + "graph_panel_corner_tr", 0, 0, 1, 1, null);
        if (bottom && l) Mesh.add(out, sup, up, hz + 0.001f, Mesh.NS + "graph_panel_corner_bl", 0, 0, 1, 1, null);
        if (bottom && r) Mesh.add(out, sup, up, hz + 0.001f, Mesh.NS + "graph_panel_corner_br", 0, 0, 1, 1, null);

        BlockPos anchor = pos.relative(right, -x).relative(up, -y);
        GraphBuffer buf = sample(level, anchor, s, up, right, w, h, t);
        if (buf == null) return;
        // Columns of the whole graph that land on this panel; two pixels each side stay frame.
        int cols = w * 16, rows = h * 16, n = buf.size();
        int first = cols - 2 - n;
        float tz = hz + 0.003f;
        int prev = -1;
        for (int i = 0; i < n; i++) {
            int col = first + i;
            int v = buf.get(i), yv = row(v, rows);
            int y0 = prev < 0 ? yv : Math.min(prev, yv), y1 = prev < 0 ? yv : Math.max(prev, yv);
            prev = yv;
            int lc = col - x * 16;
            if (lc < 0 || lc >= 16 || col < 2) continue;
            // This panel shows rows (h - 1 - y) * 16 .. +16 of the picture, counted from the top.
            int topRow = (h - 1 - y) * 16;
            int a = Math.max(y0, topRow), b = Math.min(y1, topRow + 15);
            if (a > b) continue;
            Mesh.add(out, sup, up, tz, WHITE, lc / 16f, (a - topRow) / 16f, (lc + 1) / 16f, (b - topRow + 1) / 16f, Mesh.pasteTint(Math.max(1, v)));
            out.get(out.size() - 1).glow = true;
        }
    }

    /** The anchor's sample buffer, brought up to date with the strongest input of the graph's panels. */
    private static GraphBuffer sample(Level level, BlockPos anchor, int s, Direction up, Direction right, int w, int h, CircuitTimings t) {
        if (bufferLevel.get() != level) {
            BUFFERS.clear();
            bufferLevel = new WeakReference<>(level);
        }
        BlockEntity abe = level.getBlockEntity(anchor);
        if (!(abe instanceof CircuitBE ac) || ac.faces[s] == null) return null;
        int step = t.graphSteps[Math.floorMod(ac.faces[s].setting, t.graphSteps.length)];
        long now = level.getGameTime();
        Key key = new Key(anchor, s, up);
        int capacity = w * 16 - 4;
        GraphBuffer buf = BUFFERS.get(key);
        if (buf == null || buf.capacity() != capacity) {
            if (BUFFERS.size() > 512) BUFFERS.values().removeIf(b -> now - b.seen > 1200);
            buf = new GraphBuffer(capacity);
            BUFFERS.put(key, buf);
        }
        buf.seen = now;
        if (buf.step != step) {
            buf.step = step;
            buf.lastSample = -1;
        }
        long idx = now / step;
        if (idx != buf.lastSample) {
            int v = 0;
            for (int i = 0; i < w; i++) {
                for (int j = 0; j < h; j++) {
                    BlockEntity be = level.getBlockEntity(anchor.relative(right, i).relative(up, j));
                    if (be instanceof CircuitBE c && c.faces[s] != null && c.faces[s].kind == Face.PART && c.faces[s].partType() == Part.GRAPH_PANEL) v = Math.max(v, c.faces[s].count);
                }
            }
            buf.advance(idx, v);
        }
        return buf;
    }

    /** True when any face of {@code be} is a graph panel, so its drawing changes as time passes. */
    public static boolean any(CircuitBE be) {
        for (Face f : be.faces) if (f != null && f.kind == Face.PART && f.partType() == Part.GRAPH_PANEL) return true;
        return false;
    }
}
