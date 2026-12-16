package com.slimycircuits.core;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** The Paste Probe: a right click reads the signal at a block and outlines the paste network it belongs to. */
public final class Probe {
    private Probe() {}

    /** Ticks between two probe clicks. */
    public static final int COOLDOWN = 10;
    /** How long a traced network stays outlined, in ticks. */
    public static final int SHOW_TICKS = 100;

    private static List<Circuits.Spot> shown = List.of();
    private static long shownUntil;
    private static WeakReference<Level> shownLevel = new WeakReference<>(null);

    /**
     * Run a probe click on either side. The server sends the readout to the player's hotbar line; the client
     * traces the network for the outline. Returns false when there is nothing to read.
     */
    public static boolean use(Level level, Player player, BlockPos pos) {
        if (level.isClientSide()) {
            CircuitTimings t = CircuitTimings.forDisplay(level);
            List<Circuits.Spot> spots = Net.trace(level, pos, t.probeTraceMax);
            shown = spots;
            shownLevel = new WeakReference<>(level);
            shownUntil = level.getGameTime() + SHOW_TICKS;
            return true;
        }
        if (Interact.NOTIFY != null) Interact.NOTIFY.accept(player, readout(level, pos));
        return true;
    }

    /** One line for the hotbar: every circuit face at the block, or what a plain block receives and gives. */
    public static Component readout(Level level, BlockPos pos) {
        CircuitBE be = Circuits.at(level, pos);
        if (be != null && be.count() > 0) {
            List<Component> lines = CircuitInfo.lines(be);
            var out = Component.empty();
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) out.append("  |  ");
                out.append(lines.get(i));
            }
            return out;
        }
        int gives = 0;
        for (Direction d : Dirs.D) gives = Math.max(gives, level.getSignal(pos, d));
        return Component.translatable("slimycircuits.hud.probe", level.getBestNeighborSignal(pos), gives);
    }

    /** The traced network still outlined in this level, or an empty list. */
    public static List<Circuits.Spot> shown(Level level) {
        if (shownLevel.get() != level || level.getGameTime() > shownUntil) {
            if (!shown.isEmpty()) shown = List.of();
            return shown;
        }
        return shown;
    }

    /** Outline quads for one traced paste face, in block space. Four thin strips round the face's edge. */
    public static List<Mesh.Quad> outline(int side) {
        Direction s = Dirs.D[side];
        Direction up = Dirs.plane(s)[0];
        float[] tint = {1.0f, 0.92f, 0.35f};
        float e = 1f / 16f;
        float h = 0.006f;
        List<Mesh.Quad> out = new ArrayList<>(4);
        Mesh.add(out, s, up, h, OUTLINE, 0, 0, 1, e, tint);
        Mesh.add(out, s, up, h, OUTLINE, 0, 1 - e, 1, 1, tint);
        Mesh.add(out, s, up, h, OUTLINE, 0, e, e, 1 - e, tint);
        Mesh.add(out, s, up, h, OUTLINE, 1 - e, e, 1, 1 - e, tint);
        for (Mesh.Quad q : out) q.glow = true;
        return out;
    }

    public static final String OUTLINE = "minecraft:block/white_concrete";
}
