package com.slimycircuits.core;

import com.fundamentum.config.ConfigEvent;
import com.fundamentum.config.ConfigValue;
import com.fundamentum.config.FConfig;
import com.fundamentum.port.FId;
import com.fundamentum.port.FLife;
import com.fundamentum.port.FNet;
import com.fundamentum.port.FStreamCodec;

/**
 * Settings and the timing sync, both through Fundamentum. Every Fundamentum reference lives here, so the game-free
 * core and its checks never load Fundamentum classes. Call {@link #init()} once while the mod loads, before anything
 * registers: it also reads the {@link Group} switches.
 */
public final class FundLink {
    private FundLink() {}

    public static final String NS = "slimycircuits";
    public static final FId CONFIG_ID = FId.of(NS, "settings");
    public static final FId TIMINGS_ID = FId.of(NS, "circuit_timings");

    /** The pack timing file, sent to clients so their readouts match the server. */
    public record TimingsMsg(String json) {}

    public static final FStreamCodec<TimingsMsg> TIMINGS_CODEC = FStreamCodec.STRING.map(TimingsMsg::new, TimingsMsg::json);

    public static ConfigValue<Boolean> HIGH_CONTRAST, GLOW, HOLOGRAM, ACTIONBAR, AUTO_CONNECT, GLOW_BLOCK_LIGHT, GHOST_REVEAL;
    public static ConfigValue<Double> HOLOGRAM_OPACITY;
    public static ConfigValue<Boolean> GOGGLES_VANILLA;
    public static ConfigValue<Integer> GOGGLES_RANGE;
    public static final int DEF_GOGGLES_RANGE = 16;
    public static final boolean DEF_GOGGLES_VANILLA = true;
    public static ConfigValue<Integer> RIPPLE_CAP, LICHEN_CAP;

    /** Built-in defaults. Glow starts on; the rest match how the mod behaved before these settings existed. */
    public static final boolean DEF_HIGH_CONTRAST = false, DEF_GLOW = true, DEF_HOLOGRAM = true, DEF_ACTIONBAR = true,
            DEF_AUTO_CONNECT = true, DEF_GLOW_BLOCK_LIGHT = true, DEF_GHOST_REVEAL = true;
    /** Every group starts on. */
    public static final boolean DEF_GROUP = true;
    /** The group switches, in {@link Group} order. Read once at startup; a change needs a restart. */
    public static final java.util.Map<Group, ConfigValue<Boolean>> GROUPS = new java.util.EnumMap<>(Group.class);
    public static final double DEF_HOLOGRAM_OPACITY = 0.55;
    public static final int DEF_RIPPLE_CAP = 0, DEF_LICHEN_CAP = 0;

    private static boolean done;

    public static synchronized void init() {
        if (done) return;
        done = true;
        FConfig c = FConfig.create(CONFIG_ID);
        HIGH_CONTRAST = c.bool("high_contrast", DEF_HIGH_CONTRAST).side(FConfig.Side.CLIENT).category("display");
        GLOW = c.bool("glow", DEF_GLOW).side(FConfig.Side.CLIENT).category("display");
        HOLOGRAM = c.bool("hologram", DEF_HOLOGRAM).side(FConfig.Side.CLIENT).category("display");
        HOLOGRAM_OPACITY = c.decimal("hologram_opacity", DEF_HOLOGRAM_OPACITY, 0.1, 1.0).side(FConfig.Side.CLIENT).category("display");
        ACTIONBAR = c.bool("actionbar_readout", DEF_ACTIONBAR).side(FConfig.Side.SERVER).category("server");
        RIPPLE_CAP = c.integer("ripple_max_tiles", DEF_RIPPLE_CAP, 0, 4096).side(FConfig.Side.SERVER).category("server");
        LICHEN_CAP = c.integer("lichen_max_tiles", DEF_LICHEN_CAP, 0, 4096).side(FConfig.Side.SERVER).category("server");
        AUTO_CONNECT = c.bool("auto_connect", DEF_AUTO_CONNECT).side(FConfig.Side.SERVER).category("server");
        GLOW_BLOCK_LIGHT = c.bool("glow_block_light", DEF_GLOW_BLOCK_LIGHT).side(FConfig.Side.SERVER).category("server");
        GHOST_REVEAL = c.bool("ghost_reveal", DEF_GHOST_REVEAL).side(FConfig.Side.CLIENT).category("display");
        GOGGLES_RANGE = c.integer("goggles_range", DEF_GOGGLES_RANGE, 4, 32).side(FConfig.Side.CLIENT).category("display");
        GOGGLES_VANILLA = c.bool("goggles_vanilla_labels", DEF_GOGGLES_VANILLA).side(FConfig.Side.CLIENT).category("display");
        // Startup switches: read here, before the mod registers anything. Server and players need the same values.
        for (Group g : Group.ALL) GROUPS.put(g, c.bool(g.key, DEF_GROUP).side(FConfig.Side.STARTUP).category("modules"));
        for (Group g : Group.ALL) g.set(GROUPS.get(g).getOr(DEF_GROUP));

        CircuitTimings.rippleCap = () -> RIPPLE_CAP.getOr(DEF_RIPPLE_CAP);
        CircuitTimings.lichenCap = () -> LICHEN_CAP.getOr(DEF_LICHEN_CAP);
        Interact.ACTIONBAR = () -> ACTIONBAR.getOr(DEF_ACTIONBAR);
        Interact.AUTO_CONNECT = () -> AUTO_CONNECT.getOr(DEF_AUTO_CONNECT);
        CircuitBE.GLOW_BLOCK_LIGHT = () -> GLOW_BLOCK_LIGHT.getOr(DEF_GLOW_BLOCK_LIGHT);
        ConfigEvent.listen(changed -> {
            if (CONFIG_ID.equals(changed.id())) applyClient();
        });

        FNet.register(TIMINGS_ID, TimingsMsg.class, TIMINGS_CODEC, FNet.Side.TO_CLIENT, (msg, ctx) -> receive(msg));
        FLife.playerLoggedIn(player -> FNet.toPlayer(player, timings(player.level().getServer())));
        FLife.dataReloaded(server -> FNet.toAll(timings(server)));
    }

    /** Push client display settings into the mesh builder; a change redraws every circuit. */
    public static void applyClient() {
        if (HIGH_CONTRAST != null) Mesh.setStrengthDotsOption(HIGH_CONTRAST.getOr(DEF_HIGH_CONTRAST));
    }

    public static boolean glow() {
        return GLOW == null ? DEF_GLOW : GLOW.getOr(DEF_GLOW);
    }

    /** Client setting: Ghost Paste shows while holding paste or the probe, or wearing goggles. */
    public static boolean ghostReveal() {
        return GHOST_REVEAL == null || GHOST_REVEAL.getOr(DEF_GHOST_REVEAL);
    }

    /** Client setting: how far the Signal Goggles label strengths, in blocks. */
    public static int gogglesRange() {
        return GOGGLES_RANGE == null ? DEF_GOGGLES_RANGE : GOGGLES_RANGE.getOr(DEF_GOGGLES_RANGE);
    }

    /** Client setting: the goggles also label vanilla redstone dust. */
    public static boolean gogglesVanilla() {
        return GOGGLES_VANILLA == null ? DEF_GOGGLES_VANILLA : GOGGLES_VANILLA.getOr(DEF_GOGGLES_VANILLA);
    }

    public static boolean hologram() {
        return HOLOGRAM == null || HOLOGRAM.getOr(DEF_HOLOGRAM);
    }

    public static float hologramOpacity() {
        return HOLOGRAM_OPACITY == null ? (float) DEF_HOLOGRAM_OPACITY : HOLOGRAM_OPACITY.getOr(DEF_HOLOGRAM_OPACITY).floatValue();
    }

    public static TimingsMsg timings(net.minecraft.server.MinecraftServer server) {
        return new TimingsMsg(CircuitTimings.of(server).source);
    }

    /** Client side: keep the server's timings for readouts. A bad file keeps the previous ones. */
    public static void receive(TimingsMsg msg) {
        try {
            CircuitTimings.synced = CircuitTimings.fromJson(msg.json());
        } catch (RuntimeException ignored) {
            // The server already checked this file when it loaded it.
        }
    }
}
