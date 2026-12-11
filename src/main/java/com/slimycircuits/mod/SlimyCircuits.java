package com.slimycircuits.mod;

import com.slimycircuits.core.Circuits;
import com.slimycircuits.core.Face;
import com.slimycircuits.core.Interact;
import com.slimycircuits.core.Logic;
import com.slimycircuits.core.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import com.slimycircuits.core.RefundPile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SlimyCircuits.MOD_ID)
public final class SlimyCircuits {
    public static final String MOD_ID = "slimycircuits";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BE_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final DeferredBlock<CircuitBlock> CIRCUIT = BLOCKS.register("surface_circuit",
            () -> new CircuitBlock(BlockBehaviour.Properties.of().noCollission().noOcclusion().strength(0.5F).replaceable().noLootTable()));

    public static final DeferredHolder<EntityType<?>, EntityType<RefundEntity>> REFUND = ENTITY_TYPES.register("circuit_refund", () ->
            EntityType.Builder.<RefundEntity>of(RefundEntity::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(6).updateInterval(3).build(MOD_ID + ":circuit_refund"));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CircuitEntity>> CIRCUIT_BE = BE_TYPES.register("surface_circuit",
            () -> BlockEntityType.Builder.of(CircuitEntity::new, CIRCUIT.get()).build(null));

    public static final DeferredBlock<HoldSwitchBlock> HOLD_SWITCH = BLOCKS.register("hold_switch",
            () -> new HoldSwitchBlock(BlockBehaviour.Properties.of().strength(0.5F).isRedstoneConductor((st, lv, ps) -> false)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HoldSwitchEntity>> HOLD_SWITCH_BE = BE_TYPES.register("hold_switch",
            () -> BlockEntityType.Builder.of(HoldSwitchEntity::new, HOLD_SWITCH.get()).build(null));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> HOLD_SWITCH_ITEM = ITEMS.registerSimpleBlockItem(HOLD_SWITCH);

    public static final DeferredBlock<MixBlock> MIX_BLOCK = BLOCKS.register("mix_block",
            () -> new MixBlock(BlockBehaviour.Properties.of().strength(0.5F).isRedstoneConductor((st, lv, ps) -> false)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MixBlockEntity>> MIX_BLOCK_BE = BE_TYPES.register("mix_block",
            () -> BlockEntityType.Builder.of(MixBlockEntity::new, MIX_BLOCK.get()).build(null));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MIX_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(MIX_BLOCK);

    public static final DeferredBlock<GaltonBlock> GALTON = BLOCKS.register("galton_gel",
            () -> new GaltonBlock(BlockBehaviour.Properties.of().strength(0.5F).isRedstoneConductor((st, lv, ps) -> false)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GaltonBlockEntity>> GALTON_BE = BE_TYPES.register("galton_gel",
            () -> BlockEntityType.Builder.of(GaltonBlockEntity::new, GALTON.get()).build(null));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> GALTON_ITEM = ITEMS.registerSimpleBlockItem(GALTON);

    public static final DeferredItem<CircuitItem> PASTE = ITEMS.register("redstone_paste", () -> new CircuitItem(CircuitItem.PASTE, 0, new Item.Properties()));
    public static final DeferredItem<CircuitItem> REPEATER = ITEMS.register("sticky_repeater", () -> new CircuitItem(CircuitItem.REPEATER, 0, new Item.Properties()));
    public static final DeferredItem<CircuitItem> COMPARATOR = ITEMS.register("sticky_comparator", () -> new CircuitItem(CircuitItem.COMPARATOR, 0, new Item.Properties()));
    public static final List<DeferredItem<CircuitItem>> PARTS = new ArrayList<>();

    static {
        for (Part p : Part.ALL) {
            PARTS.add(ITEMS.register(p.id, () -> new CircuitItem(CircuitItem.PART, p.ordinal(), new Item.Properties())));
        }
    }

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.translatable("itemGroup.slimycircuits"))
            .icon(() -> new ItemStack(PASTE.get()))
            .displayItems((params, out) -> {
                out.accept(PASTE.get());
                out.accept(REPEATER.get());
                out.accept(COMPARATOR.get());
                for (DeferredItem<CircuitItem> p : PARTS) out.accept(p.get());
                out.accept(HOLD_SWITCH_ITEM.get());
                out.accept(MIX_BLOCK_ITEM.get());
                out.accept(GALTON_ITEM.get());
            }).build());

    public SlimyCircuits(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BE_TYPES.register(bus);
        ENTITY_TYPES.register(bus);
        TABS.register(bus);
        RefundPile.create = world -> new RefundEntity(REFUND.get(), world);
        RefundPile.blockDrops = world -> world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        Interact.DROP = SlimyCircuits::dropFor;
        Interact.COVER_ITEM = name -> {
            Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name));
            return new ItemStack(b.asItem());
        };
        Logic.ANALOG = (st, lv, ps, d) -> st.getAnalogOutputSignal(lv, ps);
        com.slimycircuits.core.Net.WIRE_POWER = st -> st.getBlock() instanceof net.minecraft.world.level.block.RedStoneWireBlock ? st.getValue(net.minecraft.world.level.block.RedStoneWireBlock.POWER) : -1;
        NeoForge.EVENT_BUS.register(new Events());
    }

    public static ItemStack dropFor(Face f) {
        return switch (f.kind) {
            case Face.PASTE -> new ItemStack(PASTE.get(), f.pasteAmount());
            case Face.REPEATER -> new ItemStack(REPEATER.get());
            case Face.COMPARATOR -> new ItemStack(COMPARATOR.get());
            default -> new ItemStack(PARTS.get(f.part).get());
        };
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static final class Events {
        @SubscribeEvent
        public void reloadRules(net.neoforged.neoforge.event.AddReloadListenerEvent event) {
            event.addListener(com.slimycircuits.core.CircuitTimings.RELOAD);
        }

        @SubscribeEvent
        public void leftClick(PlayerInteractEvent.LeftClickBlock event) {
            var level = event.getLevel();
            BlockPos pos = event.getPos();
            if (level.getBlockState(pos).getBlock() != Circuits.BLOCK) return;
            event.setCanceled(true);
            if (level.isClientSide || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
            var pl = event.getEntity();
            Vec3 from = pl.getEyePosition();
            Vec3 to = from.add(pl.getLookAngle().scale(6));
            Interact.remove(level, pl, pos, from, to, !pl.isCreative());
        }
    }
}
