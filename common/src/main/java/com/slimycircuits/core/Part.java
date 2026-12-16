package com.slimycircuits.core;

/** The kinds of surface part. Paste, sticky repeater and sticky comparator are faces of their own kind; gates are parts. */
public enum Part {
    AND("and_gate"), OR("or_gate"), XOR("xor_gate"), NAND("nand_gate"), NOR("nor_gate"), XNOR("xnor_gate"), NOT("not_gate"),
    SR("sr_flip_flop"), RAIN("rain_detector"), THUNDER("thunder_detector"), CLOCK("redstone_clock"),
    ACLOCK("advanced_redstone_clock"), FAST("fast_repeater"), SLOW("slow_repeater"), ROTARY("rotary_switch"),
    TX("wireless_transmitter"), RX("wireless_receiver"),
    TIMER("timer"), PULSE("pulse_former"), TOGGLE("toggle_latch"), COUNTER("counter"), MUX("multiplexer"), SYNC("synchronizer"), RANDOM("randomizer"),
    // Living parts. Saved by ordinal: only ever append. The second name is the texture in use until their own art lands.
    SLOW_OOZE("slow_ooze"), TRIPLE_OOZE("triple_ooze"), GAP_GEL("gap_gel"), SPARK_BLOB("spark_blob"),
    AXON_STRIP("axon_strip"), FADE_GEL("fade_gel"), BIT_STRIP("bit_strip"), LICHEN_TILE("lichen_tile"),
    MEMORY_VEIN("memory_vein"),
    BEAT_MIXER("beat_mixer"), BEAT_FOLLOWER("beat_follower"), BOING_GEL("boing_gel"), SWITCHABLE_GATE("switchable_gate"),
    ENCODER("encoder"), ANALOG_MATH("analog_math"), ECHO_BLOB("echo_blob"), SPLIT_GEL("split_gel"), LIGHT_SENSOR("light_sensor"),
    // Wild parts.
    RIPPLE_SKIN("ripple_skin"), BOUNCE_BLOB("bounce_blob"), FIREFLY_GEL("firefly_gel"), GLOOP_HUNT("gloop_hunt"),
    BENJO_BLOB("benjo_blob"), RATE_GEL("rate_gel"), DRIP_OSCILLATOR("drip_oscillator"), SNAP_GEL("snap_gel"),
    SEGMENT_DRIP("segment_drip"),
    // Sensors and timing parts.
    FILL_SENSOR("fill_sensor"), CALENDAR("calendar"), BLOCK_DETECTOR("block_detector"),
    PROXIMITY_SENSOR("proximity_sensor"), GEL_PRESSURE_PAD("gel_pressure_pad"), DROP_SENSOR("drop_sensor"), GLANCE_SENSOR("glance_sensor"),
    SCULK_PASTE("sculk_paste"),
    DECODER("decoder"), SEQUENCER("sequencer"), STATE_CELL("state_cell"), JELLY_JAR("jelly_jar"), COMBINATION_PAD("combination_pad"),
    CROSSOVER("crossover"),
    // Display parts.
    NUMBER_DISPLAY("number_display"), TINY_LAMP("tiny_lamp"), GRAPH_PANEL("graph_panel");

    /** Item id path. */
    public final String id;
    /** Texture base name used by the art files. */
    public final String art;

    Part(String id) {
        this.id = id;
        this.art = name().toLowerCase();
    }

    Part(String id, String art) {
        this.id = id;
        this.art = art;
    }

    /** Parts that drive several sides with their own levels, read through {@link Face#out}. */
    public boolean multiOut() {
        return this == SLOW_OOZE || this == TRIPLE_OOZE || this == GAP_GEL || this == LICHEN_TILE || this == BEAT_FOLLOWER
                || this == SPLIT_GEL || this == RIPPLE_SKIN || this == BOUNCE_BLOB || this == FIREFLY_GEL || this == GLOOP_HUNT
                || this == BENJO_BLOB || this == DRIP_OSCILLATOR || this == SEGMENT_DRIP
                || this == DECODER || this == SEQUENCER || this == STATE_CELL || this == CROSSOVER;
    }

    /** Parts whose output is a 0-15 level rather than on or off; they show it as a digit. */
    public boolean analog() {
        return this == SLOW_OOZE || this == TRIPLE_OOZE || this == GAP_GEL || this == FADE_GEL || this == BIT_STRIP || this == MEMORY_VEIN
                || this == BEAT_MIXER || this == BOING_GEL
                || this == ENCODER || this == ANALOG_MATH || this == ECHO_BLOB || this == SPLIT_GEL || this == LIGHT_SENSOR
                || this == RIPPLE_SKIN || this == BOUNCE_BLOB || this == GLOOP_HUNT || this == BENJO_BLOB || this == RATE_GEL
                || this == SNAP_GEL || this == SEGMENT_DRIP || this == CALENDAR || this == JELLY_JAR
                || this == PROXIMITY_SENSOR || this == GEL_PRESSURE_PAD || this == DROP_SENSOR || this == GLANCE_SENSOR
                || this == SCULK_PASTE;
    }

    public static final Part[] ALL = values();

    /**
     * Creative tab order, after paste, repeater and comparator: sensors, logic, timing and wireless, analog and math,
     * then living and chaos parts. Lists every part once.
     */
    public static final Part[] CREATIVE_ORDER = {
            RAIN, THUNDER, LIGHT_SENSOR, FILL_SENSOR, CALENDAR, BLOCK_DETECTOR,
            PROXIMITY_SENSOR, GEL_PRESSURE_PAD, DROP_SENSOR, GLANCE_SENSOR, SCULK_PASTE,
            AND, OR, XOR, NAND, NOR, XNOR, NOT, SR, TOGGLE, COUNTER, MUX, SWITCHABLE_GATE, ENCODER, ROTARY,
            CLOCK, ACLOCK, FAST, SLOW, TIMER, PULSE, SYNC, TX, RX, DECODER, SEQUENCER, STATE_CELL, JELLY_JAR, COMBINATION_PAD, CROSSOVER,
            NUMBER_DISPLAY, TINY_LAMP, GRAPH_PANEL,
            ANALOG_MATH, SPLIT_GEL, ECHO_BLOB, FADE_GEL, GAP_GEL, RATE_GEL, BEAT_MIXER, BEAT_FOLLOWER,
            SLOW_OOZE, TRIPLE_OOZE, SPARK_BLOB, AXON_STRIP, BIT_STRIP, LICHEN_TILE, MEMORY_VEIN, BOING_GEL, RIPPLE_SKIN,
            BOUNCE_BLOB, FIREFLY_GEL, GLOOP_HUNT, BENJO_BLOB, DRIP_OSCILLATOR, SNAP_GEL, SEGMENT_DRIP, RANDOM};

    /** True when the part has settings changed by right-click. */
    public boolean hasSetting() {
        return this == CLOCK || this == ACLOCK || this == SLOW || this == ROTARY || this == TX || this == RX
                || this == TIMER || this == PULSE || this == COUNTER
                || this == SLOW_OOZE || this == TRIPLE_OOZE || this == FADE_GEL || this == BIT_STRIP || this == LICHEN_TILE
                || this == BOING_GEL || this == FIREFLY_GEL || this == BENJO_BLOB || this == RATE_GEL || this == FILL_SENSOR || this == STATE_CELL || this == JELLY_JAR
                || this == NUMBER_DISPLAY || this == TINY_LAMP || this == GRAPH_PANEL || modes().length > 1;
    }

    /** Number of values the setting cycles through. */
    /** True when a data pack sets how many settings this part has (see {@link CircuitTimings#settingCount}). */
    public boolean packSettings() {
        return switch (this) {
            case CLOCK, ACLOCK, SLOW, TIMER, FADE_GEL, BOING_GEL, RATE_GEL, SLOW_OOZE, TRIPLE_OOZE,
                    STATE_CELL, JELLY_JAR, GRAPH_PANEL, SEQUENCER -> true;
            default -> false;
        };
    }

    public int settingCount() {
        return switch (this) {
            case CLOCK, ACLOCK, SLOW -> 4;
            case ROTARY -> 3;
            case TIMER -> 7;
            // rising, falling, stretch
            case PULSE -> 3;
            case DECODER -> modes().length;
            // five step lengths in loop mode, then the same five clocked
            case SEQUENCER -> 10;
            case STATE_CELL -> 8;
            case JELLY_JAR -> 3;
            // decimal, hex, bar
            case NUMBER_DISPLAY -> 3;
            // plain, shade by strength
            case TINY_LAMP -> 2;
            // sample steps from the pack list
            case GRAPH_PANEL -> 5;
            case COUNTER -> 15;
            case TX, RX -> 16;
            case SLOW_OOZE, TRIPLE_OOZE -> 5;
            case FADE_GEL -> 3;
            case BOING_GEL -> 4;
            case ENCODER, ANALOG_MATH, ECHO_BLOB, SPLIT_GEL, LIGHT_SENSOR -> modes().length;
            case BIT_STRIP, LICHEN_TILE -> 2;
            case FIREFLY_GEL, BENJO_BLOB -> 4;
            case RATE_GEL -> 3;
            case BOUNCE_BLOB, SNAP_GEL, SEGMENT_DRIP -> modes().length;
            // On level in the high four bits, off level in the low four; 0 means the pack defaults.
            case FILL_SENSOR -> 256;
            case CALENDAR, BLOCK_DETECTOR, PROXIMITY_SENSOR, GEL_PRESSURE_PAD, DROP_SENSOR, GLANCE_SENSOR, SCULK_PASTE -> modes().length;
            default -> 1;
        };
    }

    private static final String[] NO_MODES = {""};

    /**
     * Modes picked by right-click on the host parts, in setting order. The name is the texture suffix; the first mode
     * uses the plain texture. Other parts have one unnamed mode.
     */
    public String[] modes() {
        return switch (this) {
            case ENCODER -> new String[] {"", "clocked", "glide"};
            case ANALOG_MATH -> new String[] {"", "invert", "cut"};
            case ECHO_BLOB -> new String[] {"", "feedback", "distort"};
            case SPLIT_GEL -> new String[] {"", "invert"};
            case LIGHT_SENSOR -> new String[] {"", "vactrol"};
            case BOUNCE_BLOB -> new String[] {"", "", "", "reverse", "reverse", "reverse"};
            case SNAP_GEL -> new String[] {"", "", "", "", "crush", "crush", "crush"};
            case SEGMENT_DRIP -> new String[] {"", "", "", "", "hold", "step", "step", "step", "step"};
            case CALENDAR -> new String[] {"", "day", "moon", "phase"};
            case BLOCK_DETECTOR -> new String[] {"", "exact"};
            case PROXIMITY_SENSOR -> new String[] {"", "mobs", "anyone"};
            case GEL_PRESSURE_PAD -> new String[] {"", "mobs", "players"};
            case DROP_SENSOR, GLANCE_SENSOR -> new String[] {"", "count"};
            case SCULK_PASTE -> new String[] {"", "distance"};
            case PULSE -> new String[] {"", "", "stretch"};
            case DECODER -> new String[] {"", "bands"};
            case SEQUENCER -> new String[] {"", "", "", "", "", "clocked", "clocked", "clocked", "clocked", "clocked"};
            default -> NO_MODES;
        };
    }

    /** Texture base name for a setting: the plain art for the first mode, art plus the mode name for the others. */
    public String art(int setting) {
        String[] m = modes();
        String mode = m[Math.floorMod(setting, m.length)];
        return mode.isEmpty() ? art : art + "_" + mode;
    }
}
