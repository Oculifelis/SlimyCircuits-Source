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
            String item = switch (f.kind) {
                case Face.PASTE -> "redstone_paste";
                case Face.REPEATER -> "sticky_repeater";
                case Face.COMPARATOR -> "sticky_comparator";
                default -> f.partType().id;
            };
            var line = Component.translatable("slimycircuits.hud.face",
                    Component.translatable("slimycircuits.side." + Dirs.D[side].getSerializedName()),
                    Component.translatable("item.slimycircuits." + item), f.power);
            Component settings = setting(f, side, CircuitTimings.forDisplay(be.getLevel()));
            if (settings != null) line.append(" · ").append(settings);
            lines.add(line);
        }
        return lines;
    }

    private static Component setting(Face f, int side, CircuitTimings timings) {
        if (f.kind == Face.REPEATER) {
            var delay = Component.translatable("slimycircuits.hud.delay", Logic.REPEATER_STEP * f.delay);
            if (f.locked) delay.append(" · ").append(Component.translatable("slimycircuits.hud.locked"));
            return delay;
        }
        if (f.kind == Face.COMPARATOR) return Component.translatable(f.mode == 1 ? "slimycircuits.hud.subtract" : "slimycircuits.hud.compare");
        if (f.kind != Face.PART) return null;
        return switch (f.partType()) {
            case CLOCK -> Component.translatable("slimycircuits.hud.period", 2 * timings.value(Part.CLOCK, f.setting));
            case ACLOCK -> Component.translatable("slimycircuits.hud.period", timings.value(Part.ACLOCK, f.setting));
            case SLOW -> Component.translatable("slimycircuits.hud.delay", timings.value(Part.SLOW, f.setting));
            case TIMER -> Component.translatable("slimycircuits.hud.seconds", timings.value(Part.TIMER, f.setting));
            case COUNTER -> Component.translatable("slimycircuits.hud.counter", f.count, f.setting + 1);
            case PULSE -> Component.translatable(f.setting == 0 ? "slimycircuits.hud.rising" : "slimycircuits.hud.falling");
            case TX, RX -> Component.translatable("slimycircuits.hud.frequency", f.setting & 15);
            case ROTARY -> Component.translatable("slimycircuits.hud.output",
                    Component.translatable("slimycircuits.side." + Logic.emitDir(f, Dirs.D[side]).getSerializedName()));
            case SLOW_OOZE, TRIPLE_OOZE -> timings.oozeLightMode(f.setting)
                    ? Component.translatable("slimycircuits.hud.light_loop", timings.oozeLoopSeconds(f.setting))
                    : Component.translatable("slimycircuits.hud.loop", timings.oozeLoopSeconds(f.setting));
            case FADE_GEL -> Component.translatable("slimycircuits.hud.fade", timings.value(Part.FADE_GEL, f.setting));
            case BIT_STRIP -> Component.translatable(f.setting == 1 ? "slimycircuits.hud.mutate" : "slimycircuits.hud.shift");
            case LICHEN_TILE -> Component.translatable("slimycircuits.hud.rule", f.setting == 1 ? 150 : 90);
            case BEAT_MIXER -> Component.translatable("slimycircuits.hud.beats", f.count & 15, f.count >> 4 & 15);
            case BEAT_FOLLOWER -> Component.translatable("slimycircuits.hud.beat", (int) Math.round(f.getD(2) >= 2 ? f.getD(2) : timings.followerStartTicks));
            case BOING_GEL -> Component.translatable("slimycircuits.hud.ring", timings.value(Part.BOING_GEL, f.setting));
            case SWITCHABLE_GATE -> Component.translatable("slimycircuits.hud.gate_op",
                    Component.translatable("slimycircuits.gate_op." + Living.GATE_OPS[Math.floorMod(f.count, Living.GATE_OPS.length)]));
            case ENCODER, ANALOG_MATH, ECHO_BLOB, SPLIT_GEL, LIGHT_SENSOR -> Component.translatable("slimycircuits.hud.mode",
                    Component.translatable("slimycircuits.mode." + f.partType().id + "." + Math.floorMod(f.setting, f.partType().modes().length)));
            case RATE_GEL -> Component.translatable("slimycircuits.hud.window", timings.value(Part.RATE_GEL, f.setting));
            case FIREFLY_GEL -> Component.translatable("slimycircuits.hud.firefly", timings.fireflyPeriods[Math.floorMod(f.setting, 4)],
                    timings.fireflyCoupling[Math.floorMod(f.setting, 4)]);
            case BENJO_BLOB -> Component.translatable("slimycircuits.hud.tap",
                    Component.translatable("slimycircuits.benjo_tap." + Math.floorMod(f.setting, 4)));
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
            case GLOOP_HUNT -> {
                Direction front = Dirs.D[f.facing];
                yield Component.translatable("slimycircuits.hud.gloop", f.out(front), f.out(Dirs.side(Dirs.D[side], front, -1)));
            }
            default -> null;
        };
    }
}
