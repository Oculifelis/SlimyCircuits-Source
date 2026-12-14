package com.slimycircuits.mod;

import com.slimycircuits.core.HoldSwitch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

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
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putIntArray("hold", state.save());
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        in.getIntArray("hold").ifPresent(state::load);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(out);
        return out.buildResult();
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
