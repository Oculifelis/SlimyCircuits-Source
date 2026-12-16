package com.slimycircuits.core;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** The Pager item: lit while a Wireless Transmitter on its channel is on, in the holder's own dimension. */
public final class Pager {
    private Pager() {}

    public static final String CHANNEL = "channel", LIT = "lit";

    /** The lit flag a pager should carry now, or -1 when this tick is not one of its beats. */
    public static int beat(Level level, Entity holder, int channel) {
        if (!Group.TIMING_PARTS.on()) return -1;
        long now = level.getGameTime();
        int every = CircuitTimings.of(level).pagerBeat;
        if (Math.floorMod(now + holder.getId(), every) != 0) return -1;
        return Logic.txActive(level, channel & 15, now) ? 1 : 0;
    }

    /** Next channel when stepping by right click; sneaking steps back. */
    public static int step(int channel, boolean back) {
        return (channel + (back ? 15 : 1)) & 15;
    }

    /** Whether a lit pager shows its bright frame at this game time: on for 10 ticks, off for 10. */
    public static boolean blinkOn(long gameTime) {
        return (gameTime / 10) % 2 == 0;
    }
}
