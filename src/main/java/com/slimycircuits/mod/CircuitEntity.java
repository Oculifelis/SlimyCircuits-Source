package com.slimycircuits.mod;

import com.slimycircuits.core.Interact;
import com.slimycircuits.core.CircuitBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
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
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray("faces", packFaces());
        tag.putIntArray("face_extra", packExtra());
        if (cover != null) tag.putString("cover", cover);
        String texts = packTexts();
        if (!texts.isEmpty()) tag.putString("face_sample", texts);
        int[] owners = packOwners();
        if (owners != null) tag.putIntArray("face_owner", owners);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        unpackFaces(tag.getIntArray("faces"));
        if (tag.contains("face_extra")) unpackExtra(tag.getIntArray("face_extra"));
        unpackTexts(tag.contains("face_sample") ? tag.getString("face_sample") : "");
        unpackOwners(tag.contains("face_owner") ? tag.getIntArray("face_owner") : null);
        cover = tag.contains("cover") ? Interact.cleanCover(tag.getString("cover")) : null;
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
}
