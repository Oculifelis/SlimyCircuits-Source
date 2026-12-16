package com.slimycircuits.mod;

import com.slimycircuits.core.Interact;
import com.slimycircuits.core.CircuitBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class CircuitEntity extends CircuitBE {
    public CircuitEntity(BlockPos pos, BlockState state) {
        super(SlimyCircuits.CIRCUIT_BE.get(), pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putIntArray("faces", packFaces());
        out.putIntArray("face_extra", packExtra());
        if (cover != null) out.putString("cover", cover);
        String texts = packTexts();
        if (!texts.isEmpty()) out.putString("face_sample", texts);
        int[] owners = packOwners();
        if (owners != null) out.putIntArray("face_owner", owners);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        in.getIntArray("faces").ifPresent(this::unpackFaces);
        in.getIntArray("face_extra").ifPresent(this::unpackExtra);
        unpackTexts(in.getString("face_sample").orElse(""));
        unpackOwners(in.getIntArray("face_owner").orElse(null));
        cover = Interact.cleanCover(in.getString("cover").orElse(null));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) com.slimycircuits.core.Interact.dropAll(level, pos, this);
        super.preRemoveSideEffects(pos, state);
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
}
