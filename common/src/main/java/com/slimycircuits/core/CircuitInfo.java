package com.slimycircuits.core;

import java.util.ArrayList;
import java.util.List;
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
            default -> null;
        };
    }
}
