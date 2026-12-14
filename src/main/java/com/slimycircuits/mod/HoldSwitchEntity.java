package com.slimycircuits.mod;

import com.slimycircuits.core.HoldSwitch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;

public class HoldSwitchEntity extends BlockEntity {
    public final HoldSwitch state = new HoldSwitch();

    public HoldSwitchEntity(BlockPos pos, BlockState blockState) {
        super(SlimyCircuits.HOLD_SWITCH_BE.get(), pos, blockState);
    }

    void serverTick(BlockState bs) {
        Direction front = bs.getValue(HoldSwitchBlock.FACING), back = front.getOpposite();
        int input = com.slimycircuits.core.Circuits.signal(level, worldPosition.relative(back), back);
        boolean clock = com.slimycircuits.core.Circuits.signal(level, worldPosition.above(), Direction.UP) > 0;
        int[] before = state.held.clone();
        if (!state.update(input, clock)) return;
        setChanged();
        BlockState shown = bs.setValue(HoldSwitchBlock.ACTIVE, state.active).setValue(HoldSwitchBlock.INPUT, input > 0)
                .setValue(HoldSwitchBlock.CLOCK, clock);
        if (shown != bs) {
            level.setBlock(worldPosition, shown, 2);
            bs = shown;
        }
        level.sendBlockUpdated(worldPosition, bs, bs, 2);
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

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        saveAdditional(t, registries);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Save and send the new state to watching clients. */
    void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
}
