package com.slimycircuits.mod;

import com.slimycircuits.core.RefundPile;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;

public final class RefundEntity extends RefundPile {
    public RefundEntity(EntityType<? extends RefundEntity> type, Level level) { super(type, level); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DISPLAY, ItemStack.EMPTY);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag data) {
        ContainerHelper.loadAllItems(data, contents, registryAccess());
        age = data.getInt("Age");
        setChanged();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag data) {
        ContainerHelper.saveAllItems(data, contents, registryAccess());
        data.putInt("Age", age);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide() || isInvulnerableTo(source) || amount <= 0) return false;
        discard();
        return true;
    }
}
