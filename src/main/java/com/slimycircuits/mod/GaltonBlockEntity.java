package com.slimycircuits.mod;

import com.slimycircuits.core.CircuitTimings;
import com.slimycircuits.core.GaltonBoard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.HolderLookup;

public class GaltonBlockEntity extends BlockEntity {
    public final GaltonBoard board = new GaltonBoard();

    public GaltonBlockEntity(BlockPos pos, BlockState blockState) {
        super(SlimyCircuits.GALTON_BE.get(), pos, blockState);
    }

    void serverTick(BlockState bs) {
        Direction back = bs.getValue(GaltonBlock.FACING).getOpposite();
        boolean in = com.slimycircuits.core.Circuits.signal(level, worldPosition.relative(back), back) > 0;
        CircuitTimings t = CircuitTimings.of(level);
        int[] rows = t.galtonRows;
        if (!board.tick(in, level.getGameTime(), rows[Math.floorMod(board.rowsSetting, rows.length)], t.galtonPulseTicks, worldPosition.hashCode())) return;
        setChanged();
        int b = board.bin;
        BlockState lit = bs.setValue(GaltonBlock.INPUT, board.input).setValue(GaltonBlock.LIT, GaltonBlock.litFor(b));
        if (lit != bs) level.setBlock(worldPosition, lit, 2);
        level.updateNeighborsAt(worldPosition, lit.getBlock());
        for (Direction d : Direction.values()) if (d != back) level.updateNeighborsAt(worldPosition.relative(d), lit.getBlock());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray("galton", board.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("galton")) board.load(tag.getIntArray("galton"));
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
