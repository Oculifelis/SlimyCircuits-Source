package com.slimycircuits.mod;

import com.slimycircuits.core.MixMatrix;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;

public class MixBlockEntity extends BlockEntity {
    public final MixMatrix state = new MixMatrix();

    public MixBlockEntity(BlockPos pos, BlockState blockState) {
        super(SlimyCircuits.MIX_BLOCK_BE.get(), pos, blockState);
    }

    void serverTick(BlockState bs) {
        Direction front = bs.getValue(MixBlock.FACING);
        int[] in = new int[MixMatrix.SIZE];
        for (int i = 0; i < MixMatrix.SIZE; i++) {
            Direction side = MixBlock.inputSide(front, i);
            in[i] = level.getSignal(worldPosition.relative(side), side);
        }
        int changed = state.update(in);
        if (changed == 0) return;
        outputsChanged(bs, changed);
    }

    /** Save and tell the neighbours on every output side in {@code changed} (a bit per output). */
    void outputsChanged(BlockState bs, int changed) {
        setChanged();
        level.updateNeighborsAt(worldPosition, bs.getBlock());
        Direction front = bs.getValue(MixBlock.FACING);
        for (int o = 0; o < MixMatrix.SIZE; o++) {
            if ((changed >> o & 1) != 0) level.updateNeighborsAt(worldPosition.relative(MixBlock.outputSide(front, o)), bs.getBlock());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray("mix", state.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("mix")) state.load(tag.getIntArray("mix"));
    }
}
