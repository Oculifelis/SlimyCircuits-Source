package com.slimycircuits.compat;

import com.slimycircuits.core.CircuitBE;
import com.slimycircuits.core.CircuitInfo;
import com.slimycircuits.mod.CircuitBlock;
import snownee.jade.api.*;

public abstract class CircuitJade implements IWailaPlugin, IBlockComponentProvider {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(this, CircuitBlock.class);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, snownee.jade.api.config.IPluginConfig config) {
        if (accessor.getBlockEntity() instanceof CircuitBE be) CircuitInfo.lines(be).forEach(tooltip::add);
    }
}
