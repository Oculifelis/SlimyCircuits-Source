package com.slimycircuits.mod;

import com.slimycircuits.core.RefundPile;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class RefundEntity extends RefundPile {
    public RefundEntity(EntityType<? extends RefundEntity> type, Level level) { super(type, level); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DISPLAY, ItemStack.EMPTY);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput data) {
        ContainerHelper.loadAllItems(data, contents);
        age = data.getIntOr("Age", 0);
        setChanged();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput data) {
        ContainerHelper.saveAllItems(data, contents);
        data.putInt("Age", age);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (isInvulnerableToBase(source) || amount <= 0) return false;
        discard();
        return true;
    }
}
