package com.slimycircuits.checks;

import com.slimycircuits.core.CrawlerBase;
import com.slimycircuits.core.Face;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/** The Paste Crawler rides a paste trail, takes a stack in at one end and puts it down past the other. */
public final class CrawlerChecks {
    private CrawlerChecks() {}

    /** Saves a crawler and loads the save into a new one, the way each version writes entities. */
    public static UnaryOperator<CrawlerBase> reload;

    /** Ticks the crawler checks may run. */
    public static final int TICKS = 600;

    /** Floor paste on stone through the given cells (test-room positions), each joined to the next. */
    static void trail(GameTestHelper h, BlockPos... cells) {
        for (int i = 0; i < cells.length; i++) {
            int arms = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = cells[i].relative(d);
                for (BlockPos c : cells) if (c.equals(n)) arms |= NlcChecks.bit(d);
            }
            NlcChecks.face(h, h.absolutePos(cells[i]), Face.PASTE, 0, NlcChecks.FRONT, arms);
        }
    }

    static CrawlerBase crawler(GameTestHelper h, BlockPos cell) {
        CrawlerBase c = CrawlerBase.create.apply(h.getLevel());
        BlockPos a = h.absolutePos(cell);
        c.setPos(a.getX() + 0.5, a.getY(), a.getZ() + 0.5);
        h.getLevel().addFreshEntity(c);
        return c;
    }

    static ItemEntity loose(GameTestHelper h, BlockPos cell, ItemStack stack) {
        BlockPos a = h.absolutePos(cell);
        ItemEntity e = new ItemEntity(h.getLevel(), a.getX() + 0.5, a.getY() + 0.05, a.getZ() + 0.5, stack);
        e.setDeltaMovement(0, 0, 0);
        h.getLevel().addFreshEntity(e);
        return e;
    }

    /** Checks every 5 ticks until {@code done} holds, then runs {@code then}; fails with {@code what} when time runs out. */
    static void until(GameTestHelper h, int left, BooleanSupplier done, Runnable then, String what) {
        if (done.getAsBoolean()) {
            then.run();
            return;
        }
        h.assertTrue(left > 0, what);
        h.runAfterDelay(5, () -> until(h, left - 5, done, then, what));
    }

    private static final BlockPos WEST_END = new BlockPos(1, 2, 3), EAST_END = new BlockPos(4, 2, 3);

    private static BlockPos[] line() {
        return new BlockPos[] {WEST_END, new BlockPos(2, 2, 3), new BlockPos(3, 2, 3), EAST_END};
    }

    /** A stack lying at a trail end is taken into the core and the loose item is gone. */
    public static void picksUp(GameTestHelper h) {
        trail(h, line());
        ItemEntity item = loose(h, WEST_END, new ItemStack(Items.DIAMOND, 3));
        CrawlerBase c = crawler(h, new BlockPos(2, 2, 3));
        until(h, TICKS - 20, () -> c.cargo().is(Items.DIAMOND), () -> {
            h.assertTrue(c.cargo().getCount() == 3, "the whole stack is taken in");
            h.assertTrue(!item.isAlive(), "the loose item is gone once taken in");
            h.succeed();
        }, "the crawler takes in the stack at the trail end");
    }

    /** Along a bent trail it stays on paste every tick and reaches the far end. */
    public static void followsTrail(GameTestHelper h) {
        BlockPos[] cells = {new BlockPos(1, 2, 1), new BlockPos(1, 2, 2), new BlockPos(1, 2, 3), new BlockPos(2, 2, 3),
                new BlockPos(3, 2, 3), new BlockPos(4, 2, 3), new BlockPos(4, 2, 4), new BlockPos(4, 2, 5)};
        trail(h, cells);
        CrawlerBase c = crawler(h, cells[0]);
        List<BlockPos> path = java.util.Arrays.stream(cells).map(h::absolutePos).toList();
        BlockPos far = h.absolutePos(cells[cells.length - 1]);
        boolean[] strayed = {false};
        watch(h, TICKS - 20, () -> {
            if (!path.contains(c.blockPosition())) strayed[0] = true;
        });
        until(h, TICKS - 20, () -> c.blockPosition().equals(far), () -> {
            h.assertTrue(!strayed[0], "the crawler stays on the paste trail");
            h.succeed();
        }, "the crawler reaches the far end of a bent trail");
    }

    private static void watch(GameTestHelper h, int left, Runnable each) {
        if (left <= 0) return;
        each.run();
        h.runAfterDelay(1, () -> watch(h, left - 1, each));
    }

    /** A crawler carrying a stack puts it down just past the trail end and is empty after. */
    public static void dropsAtEnd(GameTestHelper h) {
        // Start with one end in place so the crawler is resting there when fed.
        trail(h, WEST_END);
        CrawlerBase c = crawler(h, WEST_END);
        h.runAfterDelay(3, () -> {
            var player = TestPlayers.inLevel(h);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 2));
            TestPlayers.feedCrawler(player, c);
            h.assertTrue(c.cargo().getCount() == 2, "the resting crawler accepts both items");
            player.setPos(player.getX(), player.getY() + 200, player.getZ());
        });
        h.runAfterDelay(45, () -> {
            h.assertTrue(c.cargo().getCount() == 2, "the crawler keeps the hand-fed items at their source");
            trail(h, line());
        });
        BlockPos end = h.absolutePos(EAST_END), start = h.absolutePos(WEST_END);
        AABB area = new AABB(start).inflate(4, 1, 1).move(1.5, 0, 0);
        until(h, TICKS - 20, () -> c.cargo().isEmpty() && !h.getLevel().getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(Items.EMERALD)).isEmpty(), () -> {
            ItemEntity out = h.getLevel().getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(Items.EMERALD)).get(0);
            h.assertTrue(out.getItem().getCount() == 2, "the whole stack is put down");
            h.assertTrue(Math.abs(out.getX() - (end.getX() + 0.5)) < 1.0,
                    "the stack lands at a trail end, x " + out.getX());
            h.succeed();
        }, "the crawler puts its stack down at the trail end");
    }

    /** A trail that steps up a block and back down: the crawler climbs to the high end and comes back to the low one. */
    public static void climbsStep(GameTestHelper h) {
        BlockPos low = new BlockPos(1, 2, 3), high = new BlockPos(4, 3, 3);
        trail(h, low, new BlockPos(2, 2, 3));
        trail(h, new BlockPos(3, 3, 3), high);
        CrawlerBase c = crawler(h, low);
        BlockPos up = h.absolutePos(high), down = h.absolutePos(low);
        until(h, TICKS - 20, () -> c.blockPosition().equals(up), () ->
                until(h, TICKS / 2, () -> c.blockPosition().equals(down), h::succeed, "the crawler steps back down to the low end"),
                "the crawler climbs a one-block step to the high end");
    }

    /** Two crawlers share one trail: the stack is never doubled or lost, and it reaches the far end. */
    public static void sharedTrail(GameTestHelper h) {
        trail(h, line());
        loose(h, WEST_END, new ItemStack(Items.DIAMOND, 3));
        CrawlerBase a = crawler(h, new BlockPos(2, 2, 3)), b = crawler(h, new BlockPos(3, 2, 3));
        AABB area = new AABB(h.absolutePos(WEST_END)).inflate(6, 2, 3);
        BlockPos east = h.absolutePos(EAST_END);
        int[] wrong = {-1};
        watch(h, TICKS - 20, () -> {
            int n = a.cargo().getCount() * (a.cargo().is(Items.DIAMOND) ? 1 : 0) + b.cargo().getCount() * (b.cargo().is(Items.DIAMOND) ? 1 : 0);
            for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, area, e -> e.isAlive() && e.getItem().is(Items.DIAMOND))) n += e.getItem().getCount();
            if (n != 3 && wrong[0] < 0) wrong[0] = n;
        });
        until(h, TICKS - 20, () -> !h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(east).inflate(1.5, 1, 1.5),
                e -> e.isAlive() && e.getItem().is(Items.DIAMOND) && e.getItem().getCount() == 3).isEmpty(), () -> {
            h.assertTrue(wrong[0] < 0, "the three diamonds stay three with two crawlers, saw " + wrong[0]);
            h.assertTrue(a.isAlive() && b.isAlive(), "both crawlers are still there");
            h.succeed();
        }, "a stack reaches the far end with two crawlers on the trail");
    }

    /** Sets a slime's size; the Slime class sits in a different package on some game versions, so it is found by name. */
    static void slimeSize(net.minecraft.world.entity.Entity slime, int size) {
        try {
            slime.getClass().getMethod("setSize", int.class, boolean.class).invoke(slime, size, true);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Paste on a small slime makes a crawler, keeps its name and gives back a lead it wore; a big slime is left alone. */
    public static void tames(GameTestHelper h) {
        var player = TestPlayers.inLevel(h);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var paste = com.slimycircuits.mod.SlimyCircuits.PASTE.get();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(paste, 2));
        net.minecraft.world.entity.EntityType<net.minecraft.world.entity.Mob> slimeType = com.slimycircuits.core.Ids.entity("minecraft:slime");
        var big = h.spawn(slimeType, new BlockPos(1, 2, 1));
        slimeSize(big, 2);
        h.assertTrue(CrawlerBase.tame(player, net.minecraft.world.InteractionHand.MAIN_HAND, big, paste) == null && big.isAlive(), "a big slime is not tamed");
        var slime = h.spawn(slimeType, new BlockPos(3, 2, 3));
        slimeSize(slime, 1);
        slime.setCustomName(net.minecraft.network.chat.Component.literal("Blob"));
        slime.setLeashedTo(player, true);
        h.assertTrue(slime.isLeashed(), "the slime wears a lead");
        BlockPos at = slime.blockPosition();
        h.assertTrue(CrawlerBase.tame(player, net.minecraft.world.InteractionHand.MAIN_HAND, slime, paste) != null, "paste tames a small slime");
        h.assertTrue(!slime.isAlive(), "the slime is gone");
        AABB around = new AABB(at).inflate(2);
        var crawlers = h.getLevel().getEntitiesOfClass(CrawlerBase.class, around);
        h.assertTrue(crawlers.size() == 1 && "Blob".equals(crawlers.get(0).getCustomName().getString()), "one crawler takes its place and keeps the name");
        h.assertTrue(player.getMainHandItem().getCount() == 1, "taming uses one paste");
        int leads = h.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(Items.LEAD)).size();
        h.assertTrue(leads == 1, "the lead is given back once, " + leads);
        player.setPos(player.getX(), player.getY() + 200, player.getZ());
        h.succeed();
    }

    /** Cargo survives a save and load. */
    public static void savesCargo(GameTestHelper h) {
        CrawlerBase c = crawler(h, new BlockPos(3, 2, 3));
        c.setCargo(new ItemStack(Items.REDSTONE, 7));
        CrawlerBase copy = reload.apply(c);
        h.assertTrue(copy.cargo().is(Items.REDSTONE) && copy.cargo().getCount() == 7, "a saved crawler keeps its stack");
        CrawlerBase empty = reload.apply(crawler(h, new BlockPos(2, 2, 3)));
        h.assertTrue(empty.cargo().isEmpty(), "an empty crawler loads empty");
        h.succeed();
    }
}
