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

    private CircuitTimings(JsonObject json) {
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
        return BY_PACKS.computeIfAbsent(level.getServer().getResourceManager(), CircuitTimings::read);
    }

    /** Timings for readouts. A client with no server at hand shows the timings the mod ships with. */
    public static CircuitTimings forDisplay(Level level) {
        if (level != null && level.getServer() != null) return of(level);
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
