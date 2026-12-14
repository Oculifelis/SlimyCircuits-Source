package com.slimycircuits.core;

import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** One loose pickup for the original items on a broken support. Hoppers can extract its real stacks. */
public abstract class RefundPile extends Entity implements Container, ItemSupplier {
    public static Function<Level, RefundPile> create;
    public static Predicate<ServerLevel> blockDrops;
    protected static final EntityDataAccessor<ItemStack> DISPLAY = SynchedEntityData.defineId(RefundPile.class, EntityDataSerializers.ITEM_STACK);
    protected final NonNullList<ItemStack> contents = NonNullList.withSize(16, ItemStack.EMPTY);
    protected int age;
    /** Hits left before fire, lava, cactus or a blast destroys the pile, as with a dropped item. */
    protected float health = 5;

    protected RefundPile(EntityType<?> type, Level level) { super(type, level); }

    public static void drop(Level level, BlockPos anchor, ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(level instanceof ServerLevel server) || !blockDrops.test(server)) return;
        for (RefundPile pile : level.getEntitiesOfClass(RefundPile.class, new AABB(anchor),
                p -> p.age == 0 && p.blockPosition().equals(anchor) && p.isAlive())) {
            pile.deposit(stack);
            if (stack.isEmpty()) return;
        }
        RefundPile pile = create.apply(level);
        pile.setPos(anchor.getX() + 0.5, anchor.getY() + 0.25, anchor.getZ() + 0.5);
        pile.deposit(stack);
        level.addFreshEntity(pile);
    }

    private void deposit(ItemStack stack) {
        for (ItemStack existing : contents) {
            if (existing.isEmpty() || !ItemStack.matches(existing.copyWithCount(1), stack.copyWithCount(1))) continue;
            int count = Math.min(stack.getCount(), existing.getMaxStackSize() - existing.getCount());
            existing.grow(count);
            stack.shrink(count);
            if (stack.isEmpty()) break;
        }
        for (int i = 0; i < contents.size() && !stack.isEmpty(); i++) {
            if (contents.get(i).isEmpty()) contents.set(i, stack.split(stack.getMaxStackSize()));
        }
        setChanged();
    }

    @Override public ItemStack getItem() { return entityData.get(DISPLAY); }
    @Override public int getContainerSize() { return contents.size(); }
    @Override public ItemStack getItem(int slot) { return contents.get(slot); }
    @Override public boolean isEmpty() { return contents.stream().noneMatch(s -> !s.isEmpty()); }
    @Override public boolean stillValid(Player player) { return isAlive() && distanceToSqr(player) < 64; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return false; }
    @Override public void setItem(int slot, ItemStack stack) { contents.set(slot, stack); setChanged(); }
    @Override public void clearContent() { contents.clear(); setChanged(); }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack result = ContainerHelper.removeItem(contents, slot, count);
        setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack result = ContainerHelper.takeItem(contents, slot);
        setChanged();
        return result;
    }

    /** Players walk up to collect a pile; punching it never destroys the items. */
    @Override
    public boolean isAttackable() { return false; }

    /**
     * Damage rule shared by every version: hits from players and their arrows are ignored, anything else wears the
     * pile down and it goes once its health is spent. Returns true when the hit counted.
     */
    public boolean takeDamage(DamageSource source, float amount) {
        if (level().isClientSide() || amount <= 0 || !isAlive()) return false;
        Entity direct = source.getDirectEntity();
        if (direct instanceof Player || direct instanceof Projectile) return false;
        health -= amount;
        if (health <= 0) discard();
        return true;
    }

    @Override
    public void setChanged() {
        ItemStack display = ItemStack.EMPTY;
        for (ItemStack stack : contents) {
            if (!stack.isEmpty()) {
                display = stack.copy();
                break;
            }
        }
        entityData.set(DISPLAY, display);
    }

    @Override
    public void playerTouch(Player player) {
        if (level().isClientSide() || age < 10 || !isAlive() || player.isSpectator()) return;
        int total = 0;
        for (ItemStack stack : contents) {
            if (stack.isEmpty()) continue;
            int before = stack.getCount();
            var item = stack.getItem();
            player.getInventory().add(stack);
            int taken = before - stack.getCount();
            if (taken > 0) {
                player.awardStat(Stats.ITEM_PICKED_UP.get(item), taken);
                total += taken;
            }
        }
        if (total > 0) {
            player.take(this, total);
            setChanged();
            if (isEmpty()) discard();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (++age >= 6000 || isEmpty()) {
            discard();
            return;
        }
        if (!isNoGravity()) setDeltaMovement(getDeltaMovement().add(0, -0.04, 0));
        // Stuck inside a block (a support placed back over it, a piston): ease out to the nearest open space.
        noPhysics = !level().noCollision(this, getBoundingBox().deflate(1.0E-7));
        if (noPhysics) moveTowardsClosestSpace(getX(), (getBoundingBox().minY + getBoundingBox().maxY) / 2.0, getZ());
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().multiply(0.98, onGround() ? 0 : 0.98, 0.98));
    }
}
