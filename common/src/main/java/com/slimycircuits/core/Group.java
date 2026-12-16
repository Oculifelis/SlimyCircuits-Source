package com.slimycircuits.core;

/**
 * Parts of the mod the settings file can switch off as a whole. Each part family matches a guide chapter. Every group
 * starts on; {@link FundLink#init()} reads the file once while the mod loads, before anything registers. A group that
 * is off registers nothing, and faces of its parts found in a saved world are dropped as they load, the way the game
 * drops blocks it no longer knows.
 */
public enum Group {
    LOGIC_PARTS("logic_parts"),
    LIVING_PARTS("living_parts"),
    ANALOG_PARTS("analog_parts"),
    WAVE_PARTS("wave_parts"),
    FULL_BLOCKS("full_blocks"),
    SENSOR_PARTS("sensor_parts"),
    TIMING_PARTS("timing_parts"),
    DISPLAY_PARTS("display_parts"),
    PASTE_VARIANTS("paste_variants"),
    PASTE_PROBE("paste_probe"),
    SIGNAL_GOGGLES("signal_goggles"),
    PASTE_CRAWLER("paste_crawler"),
    JADE("jade_compat"),
    WTHIT("wthit_compat");

    /** Key in the settings file. */
    public final String key;
    private volatile boolean on = true;

    Group(String key) {
        this.key = key;
    }

    public boolean on() {
        return on;
    }

    /** Set while the mod loads, and by checks. Changing it later does not add or remove registered things. */
    public void set(boolean value) {
        on = value;
    }

    public static final Group[] ALL = values();

    /** The family a part belongs to, the same as the guide chapter that explains it. */
    public static Group of(Part p) {
        return switch (p) {
            case AND, OR, XOR, NAND, NOR, XNOR, NOT, SR, RAIN, THUNDER, CLOCK, ACLOCK, FAST, SLOW, ROTARY, TX, RX,
                 TIMER, PULSE, TOGGLE, COUNTER, MUX, SYNC, RANDOM -> LOGIC_PARTS;
            case SLOW_OOZE, TRIPLE_OOZE, GLOOP_HUNT, BENJO_BLOB, SPARK_BLOB, AXON_STRIP, FADE_GEL, MEMORY_VEIN, BIT_STRIP,
                 BEAT_MIXER, BEAT_FOLLOWER, BOING_GEL, BOUNCE_BLOB -> LIVING_PARTS;
            case GAP_GEL, SWITCHABLE_GATE, ENCODER, ANALOG_MATH, SPLIT_GEL, ECHO_BLOB, LIGHT_SENSOR, RATE_GEL,
                 DRIP_OSCILLATOR, SNAP_GEL, SEGMENT_DRIP -> ANALOG_PARTS;
            case RIPPLE_SKIN, FIREFLY_GEL, LICHEN_TILE -> WAVE_PARTS;
            case FILL_SENSOR, CALENDAR, BLOCK_DETECTOR, PROXIMITY_SENSOR, GEL_PRESSURE_PAD, DROP_SENSOR, GLANCE_SENSOR, SCULK_PASTE -> SENSOR_PARTS;
            case DECODER, SEQUENCER, STATE_CELL, JELLY_JAR, COMBINATION_PAD, CROSSOVER -> TIMING_PARTS;
            case NUMBER_DISPLAY, TINY_LAMP, GRAPH_PANEL -> DISPLAY_PARTS;
        };
    }

    /** True when the part's family is on. */
    public static boolean enabled(Part p) {
        return of(p).on();
    }

    /** True when the part with this saved number exists and its family is on. */
    public static boolean enabled(int part) {
        return part >= 0 && part < Part.ALL.length && enabled(Part.ALL[part]);
    }
}
