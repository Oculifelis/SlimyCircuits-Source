package com.slimycircuits.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Solves whole paste networks from zero so loops cannot hold themselves on. */
public final class Net {
    /** Version glue: power of a vanilla dust block, or -1 when the state is not dust. */
    public static java.util.function.ToIntFunction<BlockState> WIRE_POWER = st -> -1;

    private Net() {}

    public static final int MAX_NODES = 32768;
    /** Solves nested deeper than this wait for the next tick. */
    public static final int MAX_DEPTH = 12;
    /** Least time between two warnings about an oversized network, in milliseconds. */
    private static final long WARN_GAP_MS = 60_000;
    private static volatile long lastWarn;
    private static final Direction[] D = Dirs.D;

    private static final class Node {
        final BlockPos pos;
        final int side;
        final Face face;
        final CircuitBE be;
        int in;
        int strength;
        final List<Node> links = new ArrayList<>(3);

        Node(BlockPos pos, int side, Face face, CircuitBE be) {
            this.pos = pos;
            this.side = side;
            this.face = face;
            this.be = be;
        }
    }

    /** Solve every network touching the circuit at {@code pos}. */
    public static void solveAround(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        CircuitBE be = Circuits.at(level, pos);
        if (be == null) return;
        if (Circuits.depth() > MAX_DEPTH) {
            // Too deep inside other updates to solve safely now: solve on the next tick instead of leaving it stale.
            level.scheduleTick(pos, Circuits.BLOCK, 1);
            return;
        }
        Set<Circuits.Spot> done = new HashSet<>();
        for (int s = 0; s < 6; s++) {
            Face f = be.face(s);
            if (f != null && f.isPaste() && !done.contains(Circuits.key(pos, s))) solve(level, pos, s, done);
        }
    }

    public static void solve(Level level, BlockPos start, int startSide, Set<Circuits.Spot> done) {
        Circuits.enter();
        try {
            Map<Circuits.Spot, Node> nodes = new HashMap<>();
            ArrayDeque<Node> stack = new ArrayDeque<>();
            Node first = make(level, start, startSide);
            if (first == null) return;
            nodes.put(Circuits.key(start, startSide), first);
            stack.push(first);
            while (!stack.isEmpty()) {
                Node n = stack.pop();
                for (Node m : neighbours(level, n)) {
                    Circuits.Spot k = Circuits.key(m.pos, m.side);
                    Node ex = nodes.get(k);
                    if (ex == null) {
                        if (nodes.size() >= MAX_NODES) {
                            warn(level, start);
                            return;
                        }
                        nodes.put(k, m);
                        stack.push(m);
                        ex = m;
                    }
                    n.links.add(ex);
                }
            }
            done.addAll(nodes.keySet());
            Set<Circuits.Spot> solving = Circuits.solving();
            solving.addAll(nodes.keySet());
            try {
                for (Node n : nodes.values()) n.in = worldInput(level, n);
            } finally {
                solving.removeAll(nodes.keySet());
            }
            List<List<Node>> buckets = new ArrayList<>(16);
            for (int i = 0; i < 16; i++) buckets.add(new ArrayList<>());
            for (Node n : nodes.values()) {
                n.strength = Math.max(0, Math.min(15, n.in));
                buckets.get(n.strength).add(n);
            }
            for (int lv = 15; lv >= 1; lv--) {
                List<Node> b = buckets.get(lv);
                for (int i = 0; i < b.size(); i++) {
                    Node n = b.get(i);
                    if (n.strength != lv) continue;
                    for (Node m : n.links) {
                        if (m.strength < lv - 1) {
                            m.strength = lv - 1;
                            buckets.get(lv - 1).add(m);
                        }
                    }
                }
            }
            Set<BlockPos> notify = new HashSet<>();
            // A block with several pasted sides is one block entity: resend it once, not once per side.
            Set<CircuitBE> changed = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for (Node n : nodes.values()) {
                if (n.face.power != n.strength) {
                    n.face.power = n.strength;
                    changed.add(n.be);
                    notify.add(n.pos);
                    notify.add(n.pos.relative(D[n.side]));
                }
            }
            for (CircuitBE be : changed) be.sync();
            for (BlockPos p : notify) level.updateNeighborsAt(p, Circuits.BLOCK);
        } finally {
            Circuits.leave();
        }
    }

    /**
     * The paste faces joined to any paste on the circuit at {@code pos}, breadth first, at most {@code cap} of them.
     * Used by the Paste Probe to outline a network; reads only, works on either side.
     */
    public static List<Circuits.Spot> trace(Level level, BlockPos pos, int cap) {
        List<Circuits.Spot> out = new ArrayList<>();
        CircuitBE be = Circuits.at(level, pos);
        if (be == null || cap <= 0) return out;
        Set<Circuits.Spot> seen = new HashSet<>();
        ArrayDeque<Node> queue = new ArrayDeque<>();
        for (int s = 0; s < 6; s++) {
            Node n = make(level, pos, s);
            if (n != null && seen.add(Circuits.key(pos, s))) queue.add(n);
        }
        while (!queue.isEmpty() && out.size() < cap) {
            Node n = queue.poll();
            out.add(Circuits.key(n.pos, n.side));
            for (Node m : neighbours(level, n)) {
                if (seen.add(Circuits.key(m.pos, m.side))) queue.add(m);
            }
        }
        return out;
    }

    private static void warn(Level level, BlockPos pos) {
        long now = System.currentTimeMillis();
        if (now - lastWarn < WARN_GAP_MS) return;
        lastWarn = now;
        com.mojang.logging.LogUtils.getLogger().warn("Slimy Circuits network near {} is over {} nodes and was not solved", pos, MAX_NODES);
    }

    private static Node make(Level level, BlockPos p, int s) {
        CircuitBE be = Circuits.at(level, p);
        if (be == null) return null;
        Face f = be.face(s);
        if (f == null || !f.isPaste()) return null;
        return new Node(p, s, f, be);
    }

    private static List<Node> neighbours(Level level, Node n) {
        List<Node> out = new ArrayList<>(3);
        Direction f = D[n.side];
        for (Direction e : Dirs.plane(f)) {
            if (!n.face.hasArm(e)) continue;
            // straight across the shared edge
            BlockPos q = n.pos.relative(e);
            Node m = make(level, q, n.side);
            if (m != null && m.face.hasArm(e.getOpposite())) out.add(m);
            // inside corner: the face on the block next to us whose support is toward e
            m = make(level, n.pos, e.ordinal());
            if (m != null && m.face.hasArm(f)) out.add(m);
            // outside corner: the face wrapping round the support block's edge
            BlockPos r = n.pos.relative(f).relative(e);
            BlockState across = level.hasChunkAt(q) ? level.getBlockState(q) : null;
            if (across != null && !across.isCollisionShapeFullBlock(level, q)) {
                m = make(level, r, e.getOpposite().ordinal());
                if (m != null && m.face.hasArm(f.getOpposite())) out.add(m);
            }
        }
        return out;
    }

    private static int worldInput(Level level, Node n) {
        int best = 0;
        Direction f = D[n.side];
        BlockPos support = n.pos.relative(f);
        // Strong power only passes through blocks that conduct it, as with vanilla dust: not glass or sea lanterns.
        if (level.hasChunkAt(support) && level.getBlockState(support).isRedstoneConductor(level, support)) {
            best = Math.max(best, Circuits.strongInto(level, support, n.pos));
        }
        Direction[] arms = Dirs.plane(f);
        for (Direction e : arms) {
            if (n.face.arms != 0 && !n.face.hasArm(e)) continue;
            BlockPos q = n.pos.relative(e);
            if (!level.hasChunkAt(q)) continue;
            BlockState st = level.getBlockState(q);
            int wire = WIRE_POWER.applyAsInt(st);
            if (wire >= 0) {
                if (f == Direction.DOWN && n.face.arms != 0) best = Math.max(best, wire - 1);
                continue;
            }
            best = Math.max(best, Circuits.sideSignal(level, q, e, n.side));
        }
        return best;
    }
}
