package com.slimycircuits.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.slimycircuits.mod.SlimyCircuits;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.level.Level;

public final class CircuitTimings {
    private static final Map<ResourceManager, CircuitTimings> BY_PACKS = Collections.synchronizedMap(new WeakHashMap<>());
    public static final ResourceManagerReloadListener RELOAD = packs -> BY_PACKS.put(packs, read(packs));
    private final int[] clock, advanced, slow, timer;
    /** Living part settings. Optional in packs: a pack written before these parts existed keeps the built-in values. */
    private final int[] oozeLoop, fade;
    public final int oozeLightLoop, sparkThreshold, sparkLeakPercent, sparkPulseTicks, sparkRestTicks, axonDelayTicks, axonThreshold,
            veinStartPercent, veinGrowSeconds, veinShrinkSeconds, lichenMaxTiles;
    /** Wave 2 part settings, optional in packs like the living ones. */
    private final int[] boingDecay;
    public final int[] beatMixerWeights, gateOps, mixWeights;
    public final int followerStartTicks, followerMaxTicks, followerLockPercent, followerPhasePercent,
            boingStepDegrees, boingPitchLow, boingPitchHigh;
    /** Host part settings, optional in packs like the living ones. */
    public final int encoderClockTicks, encoderGlideTicks, analogMathOp, analogMathCut, echoDelayTicks, echoStretchTicks,
            echoFeedbackPercent, echoGainPercent, echoClip, splitPercent, lightRange, lightRiseTicks, lightFallTicks;
    /** Wild part settings, optional in packs like the living ones. */
    /** Highest Boing Gel decay a pack may set, so every ring dies out. */
    public static final int BOING_MAX_DECAY = 98;
    /** Split Gel dial steps, in percent, picked by sneak-use. */
    public final int[] splitDial;
    public final int[] bounceCounts, fireflyPeriods, fireflyCoupling, rateWindows, snapCrush, segmentLevels, segmentTicks, galtonRows;
    public final int[][] snapSets;
    public final int rippleStepTicks, rippleSpeedPercent, rippleDampPercent, rippleMaxTiles, bouncePercent, bounceFirstGap,
            fireflyFlashTicks, gloopCycleSeconds, gloopFoodPercent, gloopCullPercent, benjoATicks, benjoBTicks, benjoModPercent,
            benjoHoldTicks, dripSlowTicks, dripFastTicks, dripPulseTicks, snapFreeTicks, galtonPulseTicks;

    /** The pack file this was read from, sent as is to players so their readouts match the server. */
    public final String source;
    /** Timings the server sent this client; null until it does. */
    public static volatile CircuitTimings synced;
    /** Server config caps on spreading parts (0 means only the pack limit applies). */
    public static volatile java.util.function.IntSupplier rippleCap = () -> 0, lichenCap = () -> 0;

    private CircuitTimings(JsonObject json) {
        source = json.toString();
        clock = values(json, "clock_half_ticks");
        advanced = values(json, "advanced_period_ticks");
        slow = values(json, "slow_repeater_ticks");
        timer = values(json, "timer_seconds");
        oozeLoop = json.has("ooze_loop_seconds") ? values(json, "ooze_loop_seconds") : new int[] {20, 180, 1200, 2};
        fade = json.has("fade_seconds") ? values(json, "fade_seconds") : new int[] {1, 4, 12};
        oozeLightLoop = single(json, "ooze_light_loop_seconds", 20);
        sparkThreshold = single(json, "spark_threshold", 60);
        sparkLeakPercent = Math.min(100, single(json, "spark_leak_percent", 5));
        sparkPulseTicks = single(json, "spark_pulse_ticks", 4);
        sparkRestTicks = single(json, "spark_rest_ticks", 10);
        axonDelayTicks = single(json, "axon_delay_ticks", 2);
        axonThreshold = Math.min(15, single(json, "axon_threshold", 8));
        veinStartPercent = Math.min(100, single(json, "vein_start_percent", 30));
        veinGrowSeconds = single(json, "vein_grow_seconds", 30);
        veinShrinkSeconds = single(json, "vein_shrink_seconds", 30);
        lichenMaxTiles = single(json, "lichen_max_tiles", 1024);
        beatMixerWeights = ranged(json, "beat_mixer_weights", new int[] {1, 2, 4, 8}, 0, 15, 4);
        followerMaxTicks = single(json, "follower_max_ticks", 400);
        followerStartTicks = Math.min(followerMaxTicks, Math.max(2, single(json, "follower_start_ticks", 20)));
        followerLockPercent = Math.min(200, single(json, "follower_lock_percent", 35));
        followerPhasePercent = Math.min(100, single(json, "follower_phase_percent", 50));
        // A ring that never decays would resend its level every tick forever, so decay stops short of 100%.
        boingDecay = ranged(json, "boing_decay_percent", new int[] {60, 80, 90, 95}, 1, 100, 0).clone();
        for (int i = 0; i < boingDecay.length; i++) boingDecay[i] = Math.min(BOING_MAX_DECAY, boingDecay[i]);
        boingStepDegrees = Math.min(180, single(json, "boing_step_degrees", 90));
        boingPitchLow = Math.min(200, single(json, "boing_pitch_low_percent", 50));
        boingPitchHigh = Math.min(200, single(json, "boing_pitch_high_percent", 200));
        gateOps = ops(json, "switchable_gate_ops");
        mixWeights = ranged(json, "mix_weights_percent", new int[] {0, 25, 50, 100, -100}, -100, 100, 0);
        encoderClockTicks = single(json, "encoder_clock_ticks", 20);
        encoderGlideTicks = single(json, "encoder_glide_ticks", 4);
        analogMathOp = analogOp(json, "analog_math_op");
        analogMathCut = Math.min(15, single(json, "analog_math_cut_level", 8));
        echoDelayTicks = Math.min(Living.ECHO_SLOTS - 1, single(json, "echo_delay_ticks", 10));
        echoStretchTicks = Math.min(Living.ECHO_SLOTS - 1, single(json, "echo_stretch_ticks", 2));
        echoFeedbackPercent = Math.min(100, single(json, "echo_feedback_percent", 60));
        echoGainPercent = Math.min(400, single(json, "echo_distort_gain_percent", 150));
        echoClip = Math.min(15, single(json, "echo_distort_clip", 12));
        splitPercent = Math.min(100, single(json, "split_percent", 50));
        splitDial = ranged(json, "split_dial_percent", new int[] {25, 50, 75}, 0, 100, 0);
        lightRange = Math.min(8, single(json, "light_sensor_range", 2));
        lightRiseTicks = single(json, "light_sensor_rise_ticks", 2);
        lightFallTicks = single(json, "light_sensor_fall_ticks", 20);
        rippleStepTicks = single(json, "ripple_step_ticks", 2);
        rippleSpeedPercent = Math.min(50, single(json, "ripple_speed_percent", 50));
        rippleDampPercent = Math.min(100, single(json, "ripple_damping_percent", 96));
        rippleMaxTiles = single(json, "ripple_max_tiles", 256);
        bounceCounts = ranged(json, "bounce_blob_bounces", new int[] {4, 6, 8}, 1, 16, 3);
        bouncePercent = Math.min(99, single(json, "bounce_blob_percent", 72));
        bounceFirstGap = single(json, "bounce_blob_first_gap_ticks", 16);
        fireflyPeriods = ranged(json, "firefly_period_ticks", new int[] {40, 80, 160, 80}, 4, 24000, 4);
        fireflyCoupling = ranged(json, "firefly_coupling_percent", new int[] {15, 15, 15, 4}, 0, 100, 4);
        fireflyFlashTicks = single(json, "firefly_flash_ticks", 4);
        gloopCycleSeconds = single(json, "gloop_cycle_seconds", 20);
        gloopFoodPercent = Math.min(200, single(json, "gloop_food_percent", 50));
        gloopCullPercent = Math.min(100, single(json, "gloop_cull_percent", 50));
        benjoATicks = Math.max(2, single(json, "benjo_a_ticks", 6));
        benjoBTicks = Math.max(2, single(json, "benjo_b_ticks", 17));
        benjoModPercent = Math.min(200, single(json, "benjo_mod_percent", 100));
        benjoHoldTicks = single(json, "benjo_clock_hold_ticks", 40);
        rateWindows = ranged(json, "rate_gel_window_ticks", new int[] {20, 40, 100}, 1, 24000, 3);
        dripSlowTicks = Math.max(2, single(json, "drip_slow_ticks", 80));
        dripFastTicks = Math.max(2, Math.min(dripSlowTicks, single(json, "drip_fast_ticks", 4)));
        dripPulseTicks = Math.min(dripFastTicks - 1, single(json, "drip_pulse_ticks", 2));
        snapSets = levelSets(json, "snap_gel_sets", new int[][] {
                {0, 2, 4, 5, 7, 9, 11, 12, 14}, {0, 2, 3, 5, 7, 8, 10, 12, 14, 15}, {0, 3, 6, 9, 12, 15}, {0, 5, 10, 15}}, 4);
        snapCrush = ranged(json, "snap_gel_crush_levels", new int[] {8, 4, 2}, 2, 16, 3);
        snapFreeTicks = single(json, "snap_gel_free_ticks", 40);
        segmentLevels = ranged(json, "segment_drip_levels", new int[] {15, 10, 5, 0}, 0, 15, 4);
        segmentTicks = ranged(json, "segment_drip_ticks", new int[] {10, 20, 40, 80}, 1, 24000, 4);
        galtonRows = ranged(json, "galton_rows", new int[] {2, 4, 6, 8}, 1, 16, 4);
        galtonPulseTicks = single(json, "galton_pulse_ticks", 4);
    }

    /** Lists of levels 0-15, exactly {@code size} of them, each with at least one level. */
    private static int[][] levelSets(JsonObject json, String field, int[][] fallback, int size) {
        if (!json.has(field)) return fallback;
        if (!json.get(field).isJsonArray()) throw new IllegalArgumentException(field + " expects a list of lists");
        JsonArray list = json.getAsJsonArray(field);
        if (list.size() != size) throw new IllegalArgumentException(field + " needs exactly " + size + " lists");
        int[][] out = new int[size][];
        for (int i = 0; i < size; i++) {
            JsonObject one = new JsonObject();
            one.add("v", list.get(i));
            try {
                out[i] = ranged(one, "v", null, 0, 15, 0);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(field + " list " + (i + 1) + ": " + ex.getMessage().substring(2));
            }
        }
        return out;
    }

    /** Analog Math Part operation by name; missing gives add. */
    private static int analogOp(JsonObject json, String field) {
        if (!json.has(field)) return 0;
        var value = json.get(field);
        int op = value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? Living.analogOpIndex(value.getAsString()) : -1;
        if (op < 0) throw new IllegalArgumentException(field + " has an unknown operation " + value + "; known: " + String.join(", ", Living.ANALOG_OPS));
        return op;
    }

    /** Whole numbers within min..max; {@code size} above 0 demands exactly that many. Missing gives the fallback. */
    private static int[] ranged(JsonObject json, String field, int[] fallback, int min, int max, int size) {
        if (!json.has(field)) return fallback;
        if (!json.get(field).isJsonArray()) throw new IllegalArgumentException(field + " expects a list");
        JsonArray list = json.getAsJsonArray(field);
        if (list.size() == 0 || (size > 0 && list.size() != size))
            throw new IllegalArgumentException(field + (size > 0 ? " needs exactly " + size + " values" : " needs at least one value"));
        int[] values = new int[list.size()];
        for (int i = 0; i < values.length; i++) {
            var value = list.get(i);
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(field + " expects integers");
            values[i] = value.getAsBigDecimal().intValueExact();
            if (values[i] < min || values[i] > max) throw new IllegalArgumentException(field + " values must be " + min + " to " + max);
        }
        return values;
    }

    /** Switchable Gate operations by name, in the order the selector walks them. */
    private static int[] ops(JsonObject json, String field) {
        if (!json.has(field)) {
            int[] all = new int[Living.GATE_OPS.length];
            for (int i = 0; i < all.length; i++) all[i] = i;
            return all;
        }
        if (!json.get(field).isJsonArray()) throw new IllegalArgumentException(field + " expects a list");
        JsonArray list = json.getAsJsonArray(field);
        if (list.size() == 0 || list.size() > 16) throw new IllegalArgumentException(field + " needs 1 to 16 operations");
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) {
            var value = list.get(i);
            int op = value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? Living.gateOpIndex(value.getAsString()) : -1;
            if (op < 0) throw new IllegalArgumentException(field + " has an unknown operation " + value + "; known: " + String.join(", ", Living.GATE_OPS));
            out[i] = op;
        }
        return out;
    }

    /** Weight after {@code current} in the Mix Block list; a weight not in the list goes to the first one. */
    public int nextMixWeight(int current) {
        for (int i = 0; i < mixWeights.length; i++) if (mixWeights[i] == current) return mixWeights[(i + 1) % mixWeights.length];
        return mixWeights[0];
    }

    private static int single(JsonObject json, String field, int fallback) {
        if (!json.has(field)) return fallback;
        var value = json.get(field);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(field + " expects an integer");
        int v = value.getAsBigDecimal().intValueExact();
        if (v < 1) throw new IllegalArgumentException(field + " expects a positive setting");
        return v;
    }

    /** Built-in values with no pack at all, for checks that run without a server. */
    public static CircuitTimings defaults() {
        JsonObject json = new JsonObject();
        for (String f : new String[] {"clock_half_ticks", "advanced_period_ticks", "slow_repeater_ticks", "timer_seconds"}) {
            JsonArray one = new JsonArray();
            one.add(1);
            json.add(f, one);
        }
        return new CircuitTimings(json);
    }

    /** Seconds per loop of a Slow Ooze setting; the last setting is the light mode. */
    public int oozeLoopSeconds(int setting) {
        int s = Math.floorMod(setting, oozeLoop.length + 1);
        return s == oozeLoop.length ? oozeLightLoop : oozeLoop[s];
    }

    public boolean oozeLightMode(int setting) {
        return Math.floorMod(setting, oozeLoop.length + 1) == oozeLoop.length;
    }

    public static CircuitTimings of(Level level) {
        return of(level.getServer());
    }

    public static CircuitTimings of(net.minecraft.server.MinecraftServer server) {
        return BY_PACKS.computeIfAbsent(server.getResourceManager(), CircuitTimings::read);
    }

    /** Timings rebuilt from {@link #source}. */
    public static CircuitTimings fromJson(String json) {
        return new CircuitTimings(JsonParser.parseString(json).getAsJsonObject());
    }

    /** Ripple Skin tile limit: the pack value, lowered by the server config cap when one is set. */
    public int rippleLimit() {
        int cap = rippleCap.getAsInt();
        return cap > 0 ? Math.min(rippleMaxTiles, cap) : rippleMaxTiles;
    }

    /** Lichen tile limit: the pack value, lowered by the server config cap when one is set. */
    public int lichenLimit() {
        int cap = lichenCap.getAsInt();
        return cap > 0 ? Math.min(lichenMaxTiles, cap) : lichenMaxTiles;
    }

    /** Timings for readouts. A client with no server at hand shows the timings the mod ships with. */
    public static CircuitTimings forDisplay(Level level) {
        if (level != null && level.getServer() != null) return of(level);
        CircuitTimings sent = synced;
        if (sent != null) return sent;
        if (builtIn == null) builtIn = readBuiltIn();
        return builtIn;
    }

    private static CircuitTimings builtIn;

    private static CircuitTimings readBuiltIn() {
        String path = "/data/" + SlimyCircuits.id("circuit_timings.json").getNamespace() + "/circuit_timings.json";
        try (var in = CircuitTimings.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("missing " + path);
            return new CircuitTimings(JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("Invalid built-in circuit timing file " + path, ex);
        }
    }

    private static CircuitTimings read(ResourceManager packs) {
        var id = SlimyCircuits.id("circuit_timings.json");
        try (var reader = packs.getResourceOrThrow(id).openAsReader()) {
            return new CircuitTimings(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("Invalid circuit timing file " + id, ex);
        }
    }

    private static int[] values(JsonObject json, String field) {
        JsonArray list = json.getAsJsonArray(field);
        if (list == null || list.size() == 0) throw new IllegalArgumentException(field + " needs at least one setting");
        int[] values = new int[list.size()];
        for (int i = 0; i < values.length; i++) {
            var value = list.get(i);
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(field + " expects integers");
            values[i] = value.getAsBigDecimal().intValueExact();
            if (values[i] < 1) throw new IllegalArgumentException(field + " expects positive settings");
        }
        return values;
    }

    private int[] profile(Part part) {
        return switch (part) {
            case CLOCK -> clock;
            case ACLOCK -> advanced;
            case SLOW -> slow;
            case TIMER -> timer;
            case FADE_GEL -> fade;
            case BOING_GEL -> boingDecay;
            case RATE_GEL -> rateWindows;
            default -> null;
        };
    }

    public int value(Part part, int setting) {
        int[] values = profile(part);
        return values[Math.floorMod(setting, values.length)];
    }

    public int settingCount(Part part) {
        if (part == Part.SLOW_OOZE || part == Part.TRIPLE_OOZE) return oozeLoop.length + 1;
        int[] values = profile(part);
        return values == null ? part.settingCount() : values.length;
    }
}
