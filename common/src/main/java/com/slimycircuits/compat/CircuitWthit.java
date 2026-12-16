package com.slimycircuits.compat;

import com.slimycircuits.mod.CircuitBlock;
import com.slimycircuits.mod.GaltonBlock;
import com.slimycircuits.mod.HoldSwitchBlock;
import com.slimycircuits.mod.MixBlock;
import com.slimycircuits.mod.MeterBlock;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;

public final class CircuitWthit implements IWailaClientPlugin, IBlockComponentProvider {
    @Override
    public void register(IClientRegistrar registration) {
        // switched off in the settings file: no readout at all
        if (!com.slimycircuits.core.Group.WTHIT.on()) return;
        registration.body(this, CircuitBlock.class);
        if (com.slimycircuits.core.Group.DISPLAY_PARTS.on()) registration.body(this, MeterBlock.class);
        if (com.slimycircuits.core.Group.FULL_BLOCKS.on()) {
            registration.body(this, HoldSwitchBlock.class);
            registration.body(this, MixBlock.class);
            registration.body(this, GaltonBlock.class);
        }
    }

    @Override
    public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
        CircuitReadout.lines(accessor.getBlockEntity()).forEach(tooltip::addLine);
    }
}
