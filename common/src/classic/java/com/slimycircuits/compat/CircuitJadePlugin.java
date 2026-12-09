package com.slimycircuits.compat;

import com.slimycircuits.mod.SlimyCircuits;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public final class CircuitJadePlugin extends CircuitJade {
    @Override
    public ResourceLocation getUid() { return SlimyCircuits.id("faces"); }
}
