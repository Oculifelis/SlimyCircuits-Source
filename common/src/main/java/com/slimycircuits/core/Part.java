package com.slimycircuits.core;

/** The kinds of surface part. Paste, sticky repeater and sticky comparator are faces of their own kind; gates are parts. */
public enum Part {
    AND("and_gate"), OR("or_gate"), XOR("xor_gate"), NAND("nand_gate"), NOR("nor_gate"), XNOR("xnor_gate"), NOT("not_gate"),
    SR("sr_flip_flop"), RAIN("rain_detector"), THUNDER("thunder_detector"), CLOCK("redstone_clock"),
    ACLOCK("advanced_redstone_clock"), FAST("fast_repeater"), SLOW("slow_repeater"), ROTARY("rotary_switch"),
    TX("wireless_transmitter"), RX("wireless_receiver"),
    TIMER("timer"), PULSE("pulse_former"), TOGGLE("toggle_latch"), COUNTER("counter"), MUX("multiplexer"), SYNC("synchronizer"), RANDOM("randomizer");

    /** Item id path. */
    public final String id;
    /** Texture base name used by the art files. */
    public final String art;

    Part(String id) {
        this.id = id;
        this.art = name().toLowerCase();
    }

    public static final Part[] ALL = values();

    /** True when the part has settings changed by right-click. */
    public boolean hasSetting() {
        return this == CLOCK || this == ACLOCK || this == SLOW || this == ROTARY || this == TX || this == RX
                || this == TIMER || this == PULSE || this == COUNTER;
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
            default -> 1;
        };
    }
}
