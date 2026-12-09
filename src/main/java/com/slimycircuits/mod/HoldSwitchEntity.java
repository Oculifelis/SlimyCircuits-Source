package com.slimycircuits.mod;

import com.slimycircuits.core.HoldSwitch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;

public class HoldSwitchEntity extends BlockEntity {
    public final HoldSwitch state = new HoldSwitch();

    public HoldSwitchEntity(BlockPos pos, BlockState blockState) {
        super(SlimyCircuits.HOLD_SWITCH_BE.get(), pos, blockState);
    }

    void serverTick(BlockState bs) {
        Direction front = bs.getValue(HoldSwitchBlock.FACING), back = front.getOpposite();
        int input = level.getSignal(worldPosition.relative(back), back);
        boolean clock = level.getSignal(worldPosition.above(), Direction.UP) > 0;
        int[] before = state.held.clone();
        if (!state.update(input, clock)) return;
        setChanged();
        level.updateNeighborsAt(worldPosition, bs.getBlock());
        for (int i = 0; i < HoldSwitch.OUTPUTS; i++) {
            if (before[i] == state.held[i]) continue;
            Direction side = i == 0 ? front : i == 1 ? front.getCounterClockWise() : i == 2 ? front.getClockWise() : Direction.DOWN;
            level.updateNeighborsAt(worldPosition.relative(side), bs.getBlock());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray("hold", state.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        state.load(tag.getIntArray("hold"));
    }
}
