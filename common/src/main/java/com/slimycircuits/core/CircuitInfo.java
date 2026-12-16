package com.slimycircuits.core;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/** Readout for the six synced circuit faces, in their saved direction order. */
public final class CircuitInfo {
    private CircuitInfo() {}

    public static List<Component> lines(CircuitBE be) {
        List<Component> lines = new ArrayList<>();
        for (int side = 0; side < 6; side++) {
            Face f = be.face(side);
            if (f == null) continue;
            var line = Component.translatable("slimycircuits.hud.face",
                    Component.translatable("slimycircuits.side." + Dirs.D[side].getSerializedName()), name(f), f.power);
            Component settings = setting(f, side, CircuitTimings.forDisplay(be.getLevel()));
            if (settings != null) line.append(" · ").append(settings);
            lines.add(line);
        }
        return lines;
    }

    private static final String[] MIX_INPUTS = {"left", "back", "right"};

    /** Mix Block readout: one line per input, its weight into each output. */
    public static List<Component> mixLines(MixMatrix m) {
        List<Component> lines = new ArrayList<>();
        for (int in = 0; in < MixMatrix.SIZE; in++) {
            lines.add(Component.translatable("slimycircuits.mix.row", Component.translatable("slimycircuits.mix.in." + MIX_INPUTS[in]),
                    m.get(0, in), m.get(1, in), m.get(2, in)));
        }
        return lines;
    }

    /** The whole Mix Block matrix on one line, for the hotbar. */
    public static Component mixSummary(MixMatrix m) {
        Object[] cols = new Object[MixMatrix.SIZE];
        for (int in = 0; in < MixMatrix.SIZE; in++) cols[in] = m.get(0, in) + "/" + m.get(1, in) + "/" + m.get(2, in);
        return Component.translatable("slimycircuits.mix.matrix", cols);
    }

    /** Hold Switch readout: the live output and the level each output holds. */
    public static List<Component> holdLines(HoldSwitch h) {
        return List.of(Component.translatable("slimycircuits.hold.active", Component.translatable("slimycircuits.hold.out." + h.active)),
                Component.translatable("slimycircuits.hold.levels", h.level(0), h.level(1), h.level(2), h.level(3)));
    }

    /** Galton Gel readout: the peg rows in use. */
    public static List<Component> galtonLines(GaltonBoard b, CircuitTimings timings) {
        int[] rows = timings.galtonRows;
        return List.of(Component.translatable("slimycircuits.galton.rows", rows[Math.floorMod(b.rowsSetting, rows.length)]));
    }

    /** Item name of a face. */
    public static Component name(Face f) {
        String item = switch (f.kind) {
            case Face.PASTE -> f.isGlow() ? "glow_paste" : f.isGhost() ? "ghost_paste" : "redstone_paste";
            case Face.REPEATER -> "sticky_repeater";
            case Face.COMPARATOR -> "sticky_comparator";
            default -> f.partType().id;
        };
        return Component.translatable("item.slimycircuits." + item);
    }

    /** Eight register bits, highest first. */
    private static String bits(int reg) {
        StringBuilder b = new StringBuilder(8);
        for (int i = 7; i >= 0; i--) b.append((reg >> i & 1) != 0 ? '1' : '0');
        return b.toString();
    }

    /** Settings and live values of one face, or null when it has none; sealed faces say so. */
    public static Component setting(Face f, int side, CircuitTimings timings) {
        Component base = settingOnly(f, side, timings);
        if (f.owner == null || !Group.TIMING_PARTS.on()) return base;
        Component wax = Component.translatable("slimycircuits.hud.sealed");
        return base == null ? wax : base.copy().append(" · ").append(wax);
    }

    private static Component settingOnly(Face f, int side, CircuitTimings timings) {
        if (f.kind == Face.REPEATER) {
            var delay = Component.translatable("slimycircuits.hud.delay", Logic.REPEATER_STEP * f.delay);
            if (f.locked) delay.append(" · ").append(Component.translatable("slimycircuits.hud.locked"));
            return delay;
        }
        if (f.kind == Face.COMPARATOR) return Component.translatable(f.mode == 1 ? "slimycircuits.hud.subtract" : "slimycircuits.hud.compare");
        if (f.kind != Face.PART) return null;
        Direction sup = Dirs.D[side], front = Dirs.D[f.facing];
        return switch (f.partType()) {
            case CLOCK -> Component.translatable("slimycircuits.hud.period", 2 * timings.value(Part.CLOCK, f.setting));
            case ACLOCK -> Component.translatable("slimycircuits.hud.period", timings.value(Part.ACLOCK, f.setting));
            case SLOW -> Component.translatable("slimycircuits.hud.delay", timings.value(Part.SLOW, f.setting));
            case TIMER -> Component.translatable("slimycircuits.hud.seconds", timings.value(Part.TIMER, f.setting));
            case COUNTER -> Component.translatable("slimycircuits.hud.counter", f.count, f.setting + 1);
            case PULSE -> Math.floorMod(f.setting, 3) == 2 ? Component.translatable("slimycircuits.hud.stretch", Logic.stretchTicks(f, timings))
                    : Component.translatable(f.setting == 0 ? "slimycircuits.hud.rising" : "slimycircuits.hud.falling");
            case SEQUENCER -> Component.translatable(Living.sequencerClocked(f.setting) ? "slimycircuits.hud.sequencer_clocked" : "slimycircuits.hud.sequencer_loop",
                    timings.sequencerSteps[Living.sequencerIndex(f.setting, timings.sequencerSteps.length)]);
            case STATE_CELL -> Component.translatable("slimycircuits.hud.count_seconds", timings.stateCellSeconds[Math.floorMod(f.setting, timings.stateCellSeconds.length)]);
            case JELLY_JAR -> Component.translatable("slimycircuits.hud.drain", timings.jarDrain[Math.floorMod(f.setting, timings.jarDrain.length)]);
            case COMBINATION_PAD -> Component.translatable(f.extra[5] != 0 ? "slimycircuits.hud.code_set" : "slimycircuits.hud.code_waiting");
            case TX, RX -> Component.translatable("slimycircuits.hud.frequency", f.setting & 15);
            case ROTARY -> Component.translatable("slimycircuits.hud.output",
                    Component.translatable("slimycircuits.side." + Logic.emitDir(f, Dirs.D[side]).getSerializedName()));
            case SLOW_OOZE, TRIPLE_OOZE -> {
                var loop = timings.oozeLightMode(f.setting)
                        ? Component.translatable("slimycircuits.hud.light_loop", timings.oozeLoopSeconds(f.setting))
                        : Component.translatable("slimycircuits.hud.loop", timings.oozeLoopSeconds(f.setting));
                yield loop.append(" · ").append(f.partType() == Part.TRIPLE_OOZE
                        ? Component.translatable("slimycircuits.hud.xyz", f.out(front), f.out(Dirs.side(sup, front, -1)), f.out(Dirs.side(sup, front, 1)))
                        : Component.translatable("slimycircuits.hud.xy", f.out(front), f.out(Dirs.side(sup, front, -1))));
            }
            case GAP_GEL -> Component.translatable("slimycircuits.hud.gap", f.out(front), f.out(front.getOpposite()));
            case SPARK_BLOB -> Component.translatable("slimycircuits.hud.charge", (int) Math.round(f.getD(0)), timings.sparkThreshold);
            case MEMORY_VEIN -> Component.translatable("slimycircuits.hud.conductance",
                    (f.aux & 2) != 0 ? (int) Math.round(f.getD(0) * 100) : timings.veinStartPercent);
            case DRIP_OSCILLATOR -> Component.translatable("slimycircuits.hud.drip", f.count, f.out(Dirs.side(sup, front, -1)));
            case FADE_GEL -> Component.translatable("slimycircuits.hud.fade", timings.value(Part.FADE_GEL, f.setting));
            case BIT_STRIP -> Component.translatable(f.setting == 1 ? "slimycircuits.hud.mutate" : "slimycircuits.hud.shift")
                    .append(" · ").append(Component.translatable("slimycircuits.hud.bits", bits(f.count)));
            case LICHEN_TILE -> Component.translatable("slimycircuits.hud.rule", f.setting == 1 ? 150 : 90);
            case BEAT_MIXER -> Component.translatable("slimycircuits.hud.beats", f.count & 15, f.count >> 4 & 15);
            case BEAT_FOLLOWER -> Component.translatable("slimycircuits.hud.beat", (int) Math.round(f.getD(2) >= 2 ? f.getD(2) : timings.followerStartTicks));
            case BOING_GEL -> Component.translatable("slimycircuits.hud.ring", timings.value(Part.BOING_GEL, f.setting));
            case SWITCHABLE_GATE -> Component.translatable("slimycircuits.hud.gate_op",
                    Component.translatable("slimycircuits.gate_op." + Living.GATE_OPS[Math.floorMod(f.count, Living.GATE_OPS.length)]));
            case FILL_SENSOR -> Component.translatable("slimycircuits.hud.fill", Sensors.fillOn(f, timings), Sensors.fillOff(f, timings));
            case ENCODER, ANALOG_MATH, ECHO_BLOB, SPLIT_GEL, LIGHT_SENSOR, CALENDAR, BLOCK_DETECTOR,
                    PROXIMITY_SENSOR, GEL_PRESSURE_PAD, DROP_SENSOR, GLANCE_SENSOR, SCULK_PASTE, DECODER -> {
                var mode = Component.translatable("slimycircuits.hud.mode",
                        Component.translatable("slimycircuits.mode." + f.partType().id + "." + Math.floorMod(f.setting, f.partType().modes().length)));
                if (f.partType() == Part.ANALOG_MATH) mode.append(" · ").append(Component.translatable("slimycircuits.analog_op." + Living.ANALOG_OPS[Logic.analogOp(f, timings)]));
                if (f.partType() == Part.BLOCK_DETECTOR) {
                    var sample = WorldSensors.sample(f);
                    mode.append(" · ").append(sample == null ? Component.translatable("slimycircuits.hud.no_sample")
                            : Component.translatable("slimycircuits.hud.sample", sample.getBlock().getName()));
                }
                if (f.partType() == Part.DROP_SENSOR) {
                    var item = f.text.isEmpty() ? null : Ids.item(f.text);
                    mode.append(" · ").append(item == null ? Component.translatable("slimycircuits.hud.any_item")
                            : Component.translatable("slimycircuits.hud.sample", Component.translatable(item.getDescriptionId())));
                }
                if (f.partType() == Part.SPLIT_GEL) mode.append(" · ").append(Component.translatable("slimycircuits.hud.percent", Logic.splitPercent(f, timings)));
                yield mode;
            }
            case NUMBER_DISPLAY -> Component.translatable("slimycircuits.hud.display_" + Mesh.DISPLAY_MODES[Math.floorMod(f.setting, 3)], f.count);
            case TINY_LAMP -> Component.translatable(f.setting == 1 ? "slimycircuits.hud.lamp_shade" : "slimycircuits.hud.lamp_plain", f.count);
            case GRAPH_PANEL -> Component.translatable("slimycircuits.hud.graph", timings.graphSteps[Math.floorMod(f.setting, timings.graphSteps.length)], f.count);
            case RATE_GEL -> Component.translatable("slimycircuits.hud.window", timings.value(Part.RATE_GEL, f.setting));
            case FIREFLY_GEL -> Component.translatable("slimycircuits.hud.firefly", timings.fireflyPeriods[Math.floorMod(f.setting, 4)],
                    timings.fireflyCoupling[Math.floorMod(f.setting, 4)])
                    .append(" · ").append(Component.translatable("slimycircuits.hud.phase", (int) Math.round(Math.max(0, Math.min(1, f.getD(0))) * 100)));
            case BENJO_BLOB -> Component.translatable("slimycircuits.hud.tap",
                    Component.translatable("slimycircuits.benjo_tap." + Math.floorMod(f.setting, 4)))
                    .append(" · ").append(Component.translatable("slimycircuits.hud.rungler", Living.rungler(f.count & 255), bits(f.count & 255)));
            case BOUNCE_BLOB -> Component.translatable(f.setting >= 3 ? "slimycircuits.hud.bounces_reverse" : "slimycircuits.hud.bounces",
                    timings.bounceCounts[Math.floorMod(f.setting, 3)]);
            case SNAP_GEL -> f.setting < 4
                    ? Component.translatable("slimycircuits.hud.snap_set", Component.translatable("slimycircuits.snap_set." + f.setting))
                    : Component.translatable("slimycircuits.hud.crush", timings.snapCrush[Math.min(2, f.setting - 4)]);
            case SEGMENT_DRIP -> {
                int ticks = timings.segmentTicks[Math.max(0, Math.min(3, f.delay - 1))];
                yield f.setting == 4 ? Component.translatable("slimycircuits.hud.segment_hold", ticks)
                        : Component.translatable(f.setting < 4 ? "slimycircuits.hud.segment_ramp" : "slimycircuits.hud.segment_step",
                                timings.segmentLevels[f.setting < 4 ? f.setting : Math.min(3, f.setting - 5)], ticks);
            }
            case GLOOP_HUNT -> Component.translatable("slimycircuits.hud.gloop", f.out(front), f.out(Dirs.side(sup, front, -1)));
            default -> null;
        };
    }
}
