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
    MEMORY_VEIN("memory_vein");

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
        return this == SLOW_OOZE || this == TRIPLE_OOZE || this == GAP_GEL || this == LICHEN_TILE;
    }

    /** Parts whose output is a 0-15 level rather than on or off; they show it as a digit. */
    public boolean analog() {
        return this == SLOW_OOZE || this == TRIPLE_OOZE || this == GAP_GEL || this == FADE_GEL || this == BIT_STRIP || this == MEMORY_VEIN;
    }

    public static final Part[] ALL = values();

    /** True when the part has settings changed by right-click. */
    public boolean hasSetting() {
        return this == CLOCK || this == ACLOCK || this == SLOW || this == ROTARY || this == TX || this == RX
                || this == TIMER || this == PULSE || this == COUNTER
                || this == SLOW_OOZE || this == TRIPLE_OOZE || this == FADE_GEL || this == BIT_STRIP || this == LICHEN_TILE;
    }

    /** Number of values the setting cycles through. */
    public int settingCount() {
        return switch (this) {
            case CLOCK, ACLOCK, SLOW -> 4;
            case ROTARY -> 3;
            case TIMER -> 7;
            case PULSE -> 2;
            case COUNTER -> 15;
            case TX, RX -> 16;
            case SLOW_OOZE, TRIPLE_OOZE -> 5;
            case FADE_GEL -> 3;
            case BIT_STRIP, LICHEN_TILE -> 2;
            default -> 1;
        };
    }
}
