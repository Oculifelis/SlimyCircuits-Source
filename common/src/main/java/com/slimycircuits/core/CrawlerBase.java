package com.slimycircuits.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * The Paste Crawler: a small tame slime that rides floor paste. It slides along a trail one cell at a time, picks up
 * a dropped stack at one end, carries it inside its core and puts it down past the other end. A player can also hand
 * it a stack or take its stack back. Each game version adds the synced data and the save format.
 */
public abstract class CrawlerBase extends PathfinderMob {
    public static Function<Level, CrawlerBase> create;
    public static final int ACT_NONE = 0, ACT_PICKUP = 1, ACT_DROP = 2;
    /** Ticks the take-in and put-down moves last; matches their clips. */
    public static final int ACT_TICKS = 28;
    /** Ticks into the put-down move when the item touches the ground. */
    public static final int DROP_AT = 14;
    /** How far ahead of the crawler a stack is put down, in blocks. */
    public static final double DROP_AHEAD = 9.0 / 16.0;
    /** How near the trail end a dropped stack must lie to be picked up, in blocks. */
    public static final double REACH = 1.25;
    public static final double TRAIL_SPEED = 0.9;
    private static final int ON_PASTE = 4;

    protected static final EntityDataAccessor<ItemStack> CARGO = SynchedEntityData.defineId(CrawlerBase.class, EntityDataSerializers.ITEM_STACK);
    protected static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(CrawlerBase.class, EntityDataSerializers.BYTE);

    /** The trail end where it last put a stack down, and the one where it last picked one up. Saved. */
    protected BlockPos home, source;
    /** The cell it last reached on the trail, the one before it, and the one it heads for. */
    private BlockPos here, prev, next;
    private int actTimer, rest, scan;

    /** Client side: when the current act began, and the ground it has covered, for the moves. */
    public int actStart;
    private int lastAct;
    public float walked, walkedO;

    protected CrawlerBase(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6.0).add(Attributes.MOVEMENT_SPEED, 0.2);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8, 60) {
            @Override public boolean canUse() { return here == null && actTimer == 0 && super.canUse(); }
            @Override public boolean canContinueToUse() { return here == null && super.canContinueToUse(); }
        });
    }

    public ItemStack cargo() { return entityData.get(CARGO); }

    public void setCargo(ItemStack stack) { entityData.set(CARGO, stack.copy()); }

    public int act() { return entityData.get(STATE) & 3; }

    public boolean onPaste() { return (entityData.get(STATE) & ON_PASTE) != 0; }

    private void setState(int act, boolean paste) { entityData.set(STATE, (byte) (act | (paste ? ON_PASTE : 0))); }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            int a = act();
            if (a != lastAct) actStart = tickCount;
            lastAct = a;
            walkedO = walked;
            double dx = getX() - xo, dz = getZ() - zo;
            walked += (float) Math.sqrt(dx * dx + dz * dz);
        } else if (isAlive()) {
            think();
        }
    }

    /** True when floor paste lies in this cell. */
    public static boolean paste(Level level, BlockPos p) {
        CircuitBE be = Circuits.at(level, p);
        if (be == null) return false;
        Face f = be.faces[Direction.DOWN.ordinal()];
        return f != null && f.kind == Face.PASTE;
    }

    private List<BlockPos> links(BlockPos p) {
        List<BlockPos> out = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos q = p.relative(d);
            if (paste(level(), q)) out.add(q);
            else if (paste(level(), q.above())) out.add(q.above());
            else if (paste(level(), q.below())) out.add(q.below());
        }
        return out;
    }

    private void think() {
        BlockPos cell = blockPosition();
        boolean paste = paste(level(), cell);
        if (actTimer > 0) {
            actTimer--;
            getNavigation().stop();
            if (act() == ACT_DROP && actTimer == ACT_TICKS - DROP_AT) putDown();
            if (actTimer == 0) setState(ACT_NONE, paste);
            return;
        }
        setState(ACT_NONE, paste);
        if (here != null && cell.distSqr(here) > 2.5 && (next == null || cell.distSqr(next) > 2.5)) here = next = prev = null;
        if (here == null) {
            if (paste) {
                here = cell;
                prev = null;
                next = null;
            } else {
                seek();
                return;
            }
        }
        getNavigation().stop();
        if (next != null) {
            double dx = next.getX() + 0.5 - getX(), dz = next.getZ() + 0.5 - getZ();
            if (dx * dx + dz * dz > 0.04 || Math.abs(next.getY() - getY()) > 0.6) {
                getMoveControl().setWantedPosition(next.getX() + 0.5, next.getY(), next.getZ() + 0.5, TRAIL_SPEED);
                return;
            }
            prev = here;
            here = next;
            next = null;
        }
        if (rest > 0) {
            rest--;
            return;
        }
        List<BlockPos> ways = links(here);
        if (prev != null) ways.remove(prev);
        if (!ways.isEmpty()) {
            next = straightest(ways);
            return;
        }
        atEnd();
    }

    private BlockPos straightest(List<BlockPos> ways) {
        if (prev != null) {
            int sx = here.getX() - prev.getX(), sz = here.getZ() - prev.getZ();
            for (BlockPos w : ways) if (w.getX() - here.getX() == sx && w.getZ() - here.getZ() == sz) return w;
        }
        return ways.get(0);
    }

    /** At a trail end: put the stack down, take one in, or turn back. */
    private void atEnd() {
        if (prev != null) face(prev, here);
        if (!cargo().isEmpty()) {
            if (!here.equals(source)) {
                actTimer = ACT_TICKS;
                setState(ACT_DROP, true);
                return;
            }
        } else if (!here.equals(home)) {
            ItemEntity item = loose(here);
            if (item != null) {
                setCargo(item.getItem());
                item.discard();
                source = here;
                actTimer = ACT_TICKS;
                setState(ACT_PICKUP, true);
                return;
            }
        }
        List<BlockPos> ways = links(here);
        if (ways.isEmpty()) {
            rest = 20;
            return;
        }
        rest = 40;
        prev = null;
    }

    private ItemEntity loose(BlockPos end) {
        AABB box = new AABB(end).inflate(REACH - 0.5, 0.5, REACH - 0.5);
        for (ItemEntity e : level().getEntitiesOfClass(ItemEntity.class, box, e -> e.isAlive() && !e.getItem().isEmpty())) return e;
        return null;
    }

    private void face(BlockPos from, BlockPos to) {
        float yaw = (float) (Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX()) * 180.0 / Math.PI) - 90.0F;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    private void putDown() {
        ItemStack stack = cargo();
        if (stack.isEmpty()) return;
        double yaw = Math.toRadians(getYRot());
        ItemEntity out = new ItemEntity(level(), getX() - Math.sin(yaw) * DROP_AHEAD, getY() + 0.1, getZ() + Math.cos(yaw) * DROP_AHEAD, stack.copy());
        out.setDeltaMovement(0, 0, 0);
        out.setDefaultPickUpDelay();
        level().addFreshEntity(out);
        setCargo(ItemStack.EMPTY);
        home = here;
    }

    /** Off the trail it looks for paste nearby now and then, and wanders when it finds none. */
    private void seek() {
        if (--scan > 0) return;
        scan = 20;
        BlockPos at = blockPosition(), best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, -1, -4), at.offset(4, 1, 4))) {
            if (!paste(level(), p)) continue;
            double d = p.distSqr(at);
            if (d < bestD) {
                bestD = d;
                best = p.immutable();
            }
        }
        if (best != null) getNavigation().moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, 1.0);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (act() != ACT_NONE || player.isShiftKeyDown()) return super.mobInteract(player, hand);
        if (held.isEmpty() && !cargo().isEmpty()) {
            if (!level().isClientSide()) {
                ItemStack back = cargo().copy();
                setCargo(ItemStack.EMPTY);
                if (!player.getInventory().add(back)) level().addFreshEntity(new ItemEntity(level(), player.getX(), player.getY(), player.getZ(), back));
            }
            return InteractionResult.SUCCESS;
        }
        if (!held.isEmpty() && cargo().isEmpty() && !held.is(Items.NAME_TAG) && !held.is(Items.LEAD)) {
            if (!level().isClientSide()) {
                setCargo(held);
                source = here == null ? blockPosition() : here;
                if (!player.getAbilities().instabuild) player.setItemInHand(hand, ItemStack.EMPTY);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void die(DamageSource cause) {
        if (!level().isClientSide() && !cargo().isEmpty()) {
            level().addFreshEntity(new ItemEntity(level(), getX(), getY() + 0.2, getZ(), cargo().copy()));
            setCargo(ItemStack.EMPTY);
        }
        super.die(cause);
    }

    /**
     * Redstone paste used on a small slime turns it into a Paste Crawler. Returns null when this use is not that, so
     * the game handles it as usual.
     */
    public static InteractionResult tame(Player player, InteractionHand hand, Entity target, Item paste) {
        ItemStack held = player.getItemInHand(hand);
        if (create == null || !held.is(paste) || !"minecraft:slime".equals(String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()))) || target.getBbWidth() > 0.7F || !target.isAlive()) return null;
        Level level = target.level();
        if (level instanceof ServerLevel server) {
            CrawlerBase crawler = create.apply(level);
            crawler.setPos(target.getX(), target.getY(), target.getZ());
            crawler.setYRot(target.getYRot());
            if (target.hasCustomName()) crawler.setCustomName(target.getCustomName());
            // A lead on the slime would vanish with it: give it back, as a mob that dies on a lead does.
            if (target instanceof Mob mob && mob.isLeashed()) net.minecraft.world.level.block.Block.popResource(level, target.blockPosition(), new ItemStack(Items.LEAD));
            target.discard();
            server.addFreshEntity(crawler);
            server.sendParticles(ParticleTypes.HEART, target.getX(), target.getY() + 0.5, target.getZ(), 5, 0.25, 0.2, 0.25, 0.0);
            if (!player.getAbilities().instabuild) held.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}
