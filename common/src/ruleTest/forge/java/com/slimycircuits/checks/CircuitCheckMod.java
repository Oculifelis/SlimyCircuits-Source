package com.slimycircuits.checks;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;

@Mod("circuitrulechecks")
public final class CircuitCheckMod {
    public CircuitCheckMod() {
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> CircuitRuleChecks.run(e.getServer()));
    }
}
