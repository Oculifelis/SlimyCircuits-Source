package com.slimycircuits.compat;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.CircuitInfo;
import com.slimycircuits.core.CircuitTimings;
import com.slimycircuits.mod.GaltonBlockEntity;
import com.slimycircuits.mod.HoldSwitchEntity;
import com.slimycircuits.mod.MixBlockEntity;
import com.slimycircuits.mod.MeterEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Lines for the block tooltip mods, shared by Jade and WTHIT. */
final class CircuitReadout {
    private CircuitReadout() {}

    static List<Component> lines(BlockEntity be) {
        if (be instanceof MeterEntity m) return List.of(Component.translatable("slimycircuits.hud.meter", m.shown));
        if (be instanceof CircuitBE c) return CircuitInfo.lines(c);
        if (be instanceof HoldSwitchEntity h) return CircuitInfo.holdLines(h.state);
        if (be instanceof MixBlockEntity m) return CircuitInfo.mixLines(m.state);
        if (be instanceof GaltonBlockEntity g) return CircuitInfo.galtonLines(g.board, CircuitTimings.forDisplay(g.getLevel()));
        return List.of();
    }
}
