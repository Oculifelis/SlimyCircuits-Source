package com.slimycircuits.mod;

import com.slimycircuits.core.CrawlerBase;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class PasteCrawler extends CrawlerBase {
    public PasteCrawler(EntityType<? extends PathfinderMob> type, Level level) { super(type, level); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CARGO, ItemStack.EMPTY);
        builder.define(STATE, (byte) 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput data) {
        super.addAdditionalSaveData(data);
        if (!cargo().isEmpty()) data.store("Cargo", ItemStack.CODEC, cargo());
        if (home != null) data.putLong("Home", home.asLong());
        if (source != null) data.putLong("Source", source.asLong());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput data) {
        super.readAdditionalSaveData(data);
        setCargo(data.read("Cargo", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        home = data.getLong("Home").map(BlockPos::of).orElse(null);
        source = data.getLong("Source").map(BlockPos::of).orElse(null);
    }
}
