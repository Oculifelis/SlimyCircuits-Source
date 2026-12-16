package com.slimycircuits.mod;

import com.slimycircuits.core.Interact;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Paste, sticky repeater, sticky comparator and the gate family. */
public class CircuitItem extends Item {
    public static final int PASTE = 1, REPEATER = 2, COMPARATOR = 3, PART = 4;
    private final int kind;
    private final int part;

    public int kind() {
        return kind;
    }

    public int part() {
        return part;
    }

    public CircuitItem(int kind, int part, Properties props) {
        super(props);
        this.kind = kind;
        this.part = part;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        var level = ctx.getLevel();
        var player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        var stack = ctx.getItemInHand();
        boolean free = player.isCreative();
        boolean done;
        if (kind == PASTE) {
            int used = Interact.placePaste(level, player, ctx.getClickedPos(), ctx.getClickedFace(), ctx.getClickLocation(), free ? 64 : stack.getCount(), part);
            done = used > 0;
            if (done && !free) stack.shrink(used);
        } else {
            done = Interact.placeComponent(level, player, ctx.getClickedPos(), ctx.getClickedFace(), ctx.getClickLocation(), kind, part);
            if (done && !free) stack.shrink(1);
        }
        return done ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
}
