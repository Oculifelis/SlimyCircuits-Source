package com.slimycircuits.compat;

import com.slimycircuits.mod.CircuitBlock;
import com.slimycircuits.mod.GaltonBlock;
import com.slimycircuits.mod.HoldSwitchBlock;
import com.slimycircuits.mod.MixBlock;
import com.slimycircuits.mod.MeterBlock;
import snownee.jade.api.*;

public abstract class CircuitJade implements IWailaPlugin, IBlockComponentProvider {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        // switched off in the settings file: no readout at all
        if (!com.slimycircuits.core.Group.JADE.on()) return;
        registration.registerBlockComponent(this, CircuitBlock.class);
        if (com.slimycircuits.core.Group.DISPLAY_PARTS.on()) registration.registerBlockComponent(this, MeterBlock.class);
        if (com.slimycircuits.core.Group.FULL_BLOCKS.on()) {
            registration.registerBlockComponent(this, HoldSwitchBlock.class);
            registration.registerBlockComponent(this, MixBlock.class);
            registration.registerBlockComponent(this, GaltonBlock.class);
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, snownee.jade.api.config.IPluginConfig config) {
        CircuitReadout.lines(accessor.getBlockEntity()).forEach(tooltip::add);
    }
}
