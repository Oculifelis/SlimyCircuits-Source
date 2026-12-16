package com.slimycircuits.mod;

import com.slimycircuits.core.Interact;
import com.slimycircuits.core.CircuitBE;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.state.BlockState;

public class CircuitEntity extends CircuitBE {
    public CircuitEntity(BlockPos pos, BlockState state) {
        super(SlimyCircuits.CIRCUIT_BE.get(), pos, state);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putIntArray("faces", packFaces());
        tag.putIntArray("face_extra", packExtra());
        if (cover != null) tag.putString("cover", cover);
        String texts = packTexts();
        if (!texts.isEmpty()) tag.putString("face_sample", texts);
        int[] owners = packOwners();
        if (owners != null) tag.putIntArray("face_owner", owners);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        unpackFaces(tag.getIntArray("faces"));
        if (tag.contains("face_extra")) unpackExtra(tag.getIntArray("face_extra"));
        unpackTexts(tag.contains("face_sample") ? tag.getString("face_sample") : "");
        unpackOwners(tag.contains("face_owner") ? tag.getIntArray("face_owner") : null);
        cover = tag.contains("cover") ? Interact.cleanCover(tag.getString("cover")) : null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = new CompoundTag();
        saveAdditional(t);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
