package com.slimycircuits.mod;

import com.slimycircuits.core.CrawlerBase;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class PasteCrawler extends CrawlerBase {
    public PasteCrawler(EntityType<? extends PathfinderMob> type, Level level) { super(type, level); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CARGO, ItemStack.EMPTY);
        entityData.define(STATE, (byte) 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag data) {
        super.addAdditionalSaveData(data);
        if (!cargo().isEmpty()) data.put("Cargo", cargo().save(new CompoundTag()));
        if (home != null) data.putLong("Home", home.asLong());
        if (source != null) data.putLong("Source", source.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data);
        setCargo(data.contains("Cargo") ? ItemStack.of(data.getCompound("Cargo")) : ItemStack.EMPTY);
        home = data.contains("Home") ? BlockPos.of(data.getLong("Home")) : null;
        source = data.contains("Source") ? BlockPos.of(data.getLong("Source")) : null;
    }
}
