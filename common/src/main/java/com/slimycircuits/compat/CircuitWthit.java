package com.slimycircuits.compat;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.CircuitInfo;
import com.slimycircuits.mod.CircuitBlock;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;

public final class CircuitWthit implements IWailaClientPlugin, IBlockComponentProvider {
    @Override
    public void register(IClientRegistrar registration) { registration.body(this, CircuitBlock.class); }

    @Override
    public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
        if (accessor.getBlockEntity() instanceof CircuitBE be) CircuitInfo.lines(be).forEach(tooltip::addLine);
    }
}
