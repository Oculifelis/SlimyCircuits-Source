package com.slimycircuits.mod;

import com.slimycircuits.core.Meter;
import com.slimycircuits.core.Mesh;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Holds the Signal Meter's shown level, saved and sent to watching clients. */
public class MeterEntity extends BlockEntity implements com.slimycircuits.core.Drawn {
    /** The level shown, 0 to 15. */
    public int shown;

    public MeterEntity(BlockPos pos, BlockState blockState) {
        super(SlimyCircuits.SIGNAL_METER_BE.get(), pos, blockState);
    }

    @Override
    public List<Mesh.Quad> quads() {
        return Meter.bar(shown);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("level", shown);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        shown = Math.max(0, Math.min(15, in.getIntOr("level", 0)));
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

    /** Save and send the new level to watching clients. */
    void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
}
