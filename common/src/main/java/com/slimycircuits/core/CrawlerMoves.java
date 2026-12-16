package com.slimycircuits.core;

/**
 * Picks and blends the Paste Crawler's clips for one frame. Idle breathes while it stands; on paste it slides, with the
 * slide paced by the ground it covers; off paste it hops. Taking an item in and putting one down play once, alone.
 */
public final class CrawlerMoves {
    private CrawlerMoves() {}

    /** Blocks covered in one loop of the slide clip, at the crawler's normal trail speed. */
    public static final float SLIDE_STRIDE = 1.5F;
    /** Ground speed, in blocks a tick, at which a moving clip takes over fully from idle. */
    public static final float FULL_SPEED = 0.05F;

    /**
     * @param ageTicks  ticks the crawler has lived, with the part tick
     * @param act       {@link CrawlerBase#ACT_NONE}, {@link CrawlerBase#ACT_PICKUP} or {@link CrawlerBase#ACT_DROP}
     * @param actTicks  ticks since the act began
     * @param speed     ground speed, blocks a tick
     * @param walked    blocks walked in total
     * @param onPaste   true when it rides a paste trail
     */
    public static CrawlerRig.Pose pose(CrawlerRig rig, float ageTicks, int act, float actTicks, float speed, float walked, boolean onPaste) {
        CrawlerRig.Pose p = rig.rest();
        if (act == CrawlerBase.ACT_PICKUP || act == CrawlerBase.ACT_DROP) {
            rig.play(p, act == CrawlerBase.ACT_PICKUP ? "pickup" : "drop", actTicks / 20.0F, 1.0F);
            return p;
        }
        float move = Math.max(0.0F, Math.min(1.0F, speed / FULL_SPEED));
        rig.play(p, "idle", ageTicks / 20.0F, 1.0F - move);
        if (move > 0.0F) {
            if (onPaste) rig.play(p, "slide", walked / SLIDE_STRIDE * rig.length("slide"), move);
            else rig.play(p, "hop", ageTicks / 20.0F, move);
        }
        return p;
    }
}
