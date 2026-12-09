package com.slimycircuits.compat;

import com.slimycircuits.mod.SlimyCircuits;
import net.minecraft.resources.Identifier;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public final class CircuitJadePlugin extends CircuitJade {
    @Override
    public Identifier getUid() { return SlimyCircuits.id("faces"); }
}
