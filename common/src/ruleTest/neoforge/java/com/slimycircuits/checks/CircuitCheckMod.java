package com.slimycircuits.checks;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@Mod("circuitrulechecks")
public final class CircuitCheckMod {
    public CircuitCheckMod() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> CircuitRuleChecks.run(e.getServer()));
    }
}
