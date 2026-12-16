package com.slimycircuits.mod;

import net.minecraft.world.entity.EquipmentSlot;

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
import net.minecraft.resources.Identifier;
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
    public static void wearUnsealer(net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.player.Player player) {
        var slot = stack == player.getOffhandItem() ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
        stack.hurtAndBreak(1, player, slot);
    }

    public static final String MOD_ID = "slimycircuits";

    // The settings file decides which groups register, so it is read before the registers below fill.
    static {
        com.slimycircuits.core.FundLink.init();
    }
    private static final boolean FULL = com.slimycircuits.core.Group.FULL_BLOCKS.on();

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BE_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final DeferredBlock<CircuitBlock> CIRCUIT = BLOCKS.registerBlock("surface_circuit", CircuitBlock::new,
            p -> p.dynamicShape().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).strength(0.5F).replaceable().noLootTable());

    public static final DeferredHolder<EntityType<?>, EntityType<RefundEntity>> REFUND = ENTITY_TYPES.register("circuit_refund", () ->
            EntityType.Builder.<RefundEntity>of(RefundEntity::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(6).updateInterval(3).build(net.minecraft.resources.ResourceKey.create(Registries.ENTITY_TYPE, id("circuit_refund"))));

    public static final boolean CRAWLERS = com.slimycircuits.core.Group.PASTE_CRAWLER.on();
    public static final DeferredHolder<EntityType<?>, EntityType<PasteCrawler>> CRAWLER = CRAWLERS ? ENTITY_TYPES.register("paste_crawler", () ->
            EntityType.Builder.<PasteCrawler>of(PasteCrawler::new, MobCategory.CREATURE).sized(0.52F, 0.52F).eyeHeight(0.33F)
                    .clientTrackingRange(8).build(net.minecraft.resources.ResourceKey.create(Registries.ENTITY_TYPE, id("paste_crawler")))) : null;
    public static final DeferredItem<net.minecraft.world.item.SpawnEggItem> CRAWLER_EGG = CRAWLERS
            ? ITEMS.registerItem("paste_crawler_spawn_egg", p -> new net.minecraft.world.item.SpawnEggItem(p.spawnEgg(CRAWLER.get()))) : null;

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CircuitEntity>> CIRCUIT_BE = BE_TYPES.register("surface_circuit",
            () -> new BlockEntityType<>(CircuitEntity::new, CIRCUIT.get()));

    public static final DeferredBlock<HoldSwitchBlock> HOLD_SWITCH = FULL ? BLOCKS.registerBlock("hold_switch", HoldSwitchBlock::new,
            p -> p.strength(0.5F).isRedstoneConductor((st, lv, ps) -> false)) : null;
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HoldSwitchEntity>> HOLD_SWITCH_BE = FULL ? BE_TYPES.register("hold_switch",
            () -> new BlockEntityType<>(HoldSwitchEntity::new, HOLD_SWITCH.get())) : null;
    public static final DeferredItem<net.minecraft.world.item.BlockItem> HOLD_SWITCH_ITEM = FULL ? ITEMS.registerSimpleBlockItem(HOLD_SWITCH) : null;

    public static final DeferredBlock<MixBlock> MIX_BLOCK = FULL ? BLOCKS.registerBlock("mix_block", MixBlock::new,
            p -> p.strength(0.5F).isRedstoneConductor((st, lv, ps) -> false)) : null;
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MixBlockEntity>> MIX_BLOCK_BE = FULL ? BE_TYPES.register("mix_block",
            () -> new BlockEntityType<>(MixBlockEntity::new, MIX_BLOCK.get())) : null;
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MIX_BLOCK_ITEM = FULL ? ITEMS.registerSimpleBlockItem(MIX_BLOCK) : null;

    public static final DeferredBlock<GaltonBlock> GALTON = FULL ? BLOCKS.registerBlock("galton_gel", GaltonBlock::new,
            p -> p.strength(0.5F).isRedstoneConductor((st, lv, ps) -> false)) : null;
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GaltonBlockEntity>> GALTON_BE = FULL ? BE_TYPES.register("galton_gel",
            () -> new BlockEntityType<>(GaltonBlockEntity::new, GALTON.get())) : null;
    public static final DeferredItem<net.minecraft.world.item.BlockItem> GALTON_ITEM = FULL ? ITEMS.registerSimpleBlockItem(GALTON) : null;

    public static final boolean DISPLAY = com.slimycircuits.core.Group.DISPLAY_PARTS.on();
    public static final DeferredBlock<MeterBlock> SIGNAL_METER = DISPLAY ? BLOCKS.registerBlock("signal_meter", MeterBlock::new,
            p -> p.strength(0.5F).isRedstoneConductor((st, lv, ps) -> false)) : null;
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MeterEntity>> SIGNAL_METER_BE = DISPLAY ? BE_TYPES.register("signal_meter",
            () -> new BlockEntityType<>(MeterEntity::new, SIGNAL_METER.get())) : null;
    public static final DeferredItem<net.minecraft.world.item.BlockItem> SIGNAL_METER_ITEM = DISPLAY ? ITEMS.registerSimpleBlockItem(SIGNAL_METER) : null;

    public static final DeferredItem<CircuitItem> PASTE = ITEMS.registerItem("redstone_paste", p -> new CircuitItem(CircuitItem.PASTE, 0, p));
    public static final DeferredItem<CircuitItem> GLOW_PASTE = com.slimycircuits.core.Group.PASTE_VARIANTS.on() ? ITEMS.registerItem("glow_paste", p -> new CircuitItem(CircuitItem.PASTE, Face.GLOW, p)) : null;
    public static final DeferredItem<CircuitItem> GHOST_PASTE = com.slimycircuits.core.Group.PASTE_VARIANTS.on() ? ITEMS.registerItem("ghost_paste", p -> new CircuitItem(CircuitItem.PASTE, Face.GHOST, p)) : null;
    public static final DeferredItem<CircuitItem> REPEATER = ITEMS.registerItem("sticky_repeater", p -> new CircuitItem(CircuitItem.REPEATER, 0, p));
    public static final DeferredItem<CircuitItem> COMPARATOR = ITEMS.registerItem("sticky_comparator", p -> new CircuitItem(CircuitItem.COMPARATOR, 0, p));
    public static final DeferredItem<PagerItem> PAGER = com.slimycircuits.core.Group.TIMING_PARTS.on()
            ? ITEMS.registerItem("pager", p -> new PagerItem(p.stacksTo(1))) : null;
    public static final DeferredItem<ProbeItem> PASTE_PROBE = com.slimycircuits.core.Group.PASTE_PROBE.on()
            ? ITEMS.registerItem("paste_probe", p -> new ProbeItem(p.stacksTo(1))) : null;
    public static final DeferredItem<net.minecraft.world.item.Item> SIGNAL_GOGGLES = com.slimycircuits.core.Group.SIGNAL_GOGGLES.on()
            ? ITEMS.registerItem("signal_goggles", p -> new net.minecraft.world.item.Item(p.stacksTo(1).component(
                    net.minecraft.core.component.DataComponents.EQUIPPABLE,
                    net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD)
                            .setAsset(net.minecraft.resources.ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID,
                                    net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "signal_goggles")))
                            .build()))) : null;
    public static final List<DeferredItem<CircuitItem>> PARTS = new ArrayList<>();

    static {
        for (Part p : Part.ALL) {
            PARTS.add(com.slimycircuits.core.Group.enabled(p) ? ITEMS.registerItem(p.id, ip -> new CircuitItem(CircuitItem.PART, p.ordinal(), ip)) : null);
        }
    }

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.translatable("itemGroup.slimycircuits"))
            .icon(() -> new ItemStack(PASTE.get()))
            .displayItems((params, out) -> {
                out.accept(PASTE.get());
                if (GLOW_PASTE != null) {
                    out.accept(GLOW_PASTE.get());
                    out.accept(GHOST_PASTE.get());
                }
                out.accept(REPEATER.get());
                out.accept(COMPARATOR.get());
                for (Part p : Part.CREATIVE_ORDER) if (PARTS.get(p.ordinal()) != null) out.accept(PARTS.get(p.ordinal()).get());
                if (PAGER != null) out.accept(PAGER.get());
                if (PASTE_PROBE != null) out.accept(PASTE_PROBE.get());
                if (SIGNAL_GOGGLES != null) out.accept(SIGNAL_GOGGLES.get());
                if (FULL) {
                    out.accept(HOLD_SWITCH_ITEM.get());
                    out.accept(MIX_BLOCK_ITEM.get());
                    out.accept(GALTON_ITEM.get());
                }
                if (SIGNAL_METER_ITEM != null) out.accept(SIGNAL_METER_ITEM.get());
                if (CRAWLER_EGG != null) out.accept(CRAWLER_EGG.get());
            }).build());

    public SlimyCircuits(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BE_TYPES.register(bus);
        ENTITY_TYPES.register(bus);
        TABS.register(bus);
        RefundPile.create = world -> new RefundEntity(REFUND.get(), world);
        if (CRAWLERS) {
            com.slimycircuits.core.CrawlerBase.create = world -> new PasteCrawler(CRAWLER.get(), world);
            bus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) -> e.put(CRAWLER.get(), com.slimycircuits.core.CrawlerBase.attributes().build()));
        }
        RefundPile.blockDrops = world -> world.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.BLOCK_DROPS);
        Interact.DROP = SlimyCircuits::dropFor;
        Interact.REVEAL_ITEM = st -> st.getItem() instanceof CircuitItem ci && ci.kind() == CircuitItem.PASTE
                || st.getItem() instanceof ProbeItem || (SIGNAL_GOGGLES != null && st.is(SIGNAL_GOGGLES.get()));
        com.slimycircuits.core.Overlay.GOGGLES = st -> SIGNAL_GOGGLES != null && st.is(SIGNAL_GOGGLES.get());
        Interact.NOTIFY = (pl, msg) -> pl.sendOverlayMessage(msg);
        Interact.COVER_ITEM = name -> {
            Identifier id = Identifier.tryParse(name);
            return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.BLOCK.getValue(id).asItem());
        };
        Logic.ANALOG = (st, lv, ps, d) -> st.getAnalogOutputSignal(lv, ps, d);
        com.slimycircuits.core.Net.WIRE_POWER = st -> st.getBlock() instanceof net.minecraft.world.level.block.RedStoneWireBlock ? st.getValue(net.minecraft.world.level.block.RedStoneWireBlock.POWER) : -1;
        com.slimycircuits.core.FundLink.init();
        NeoForge.EVENT_BUS.register(new Events());
    }

    public static ItemStack dropFor(Face f) {
        return switch (f.kind) {
            case Face.PASTE -> new ItemStack(f.isGlow() && GLOW_PASTE != null ? GLOW_PASTE.get()
                    : f.isGhost() && GHOST_PASTE != null ? GHOST_PASTE.get() : PASTE.get(), f.pasteAmount());
            case Face.REPEATER -> new ItemStack(REPEATER.get());
            case Face.COMPARATOR -> new ItemStack(COMPARATOR.get());
            default -> f.part >= 0 && f.part < PARTS.size() && PARTS.get(f.part) != null ? new ItemStack(PARTS.get(f.part).get()) : ItemStack.EMPTY;
        };
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static final class Events {
        private static final net.minecraft.tags.TagKey<net.minecraft.world.level.gameevent.GameEvent> SCULK_HEARS =
                net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.GAME_EVENT, id("sculk_paste_hears"));

        @SubscribeEvent
        public void vibration(net.neoforged.neoforge.event.VanillaGameEvent event) {
            if (!com.slimycircuits.core.Group.SENSOR_PARTS.on()) return;
            var heard = event.getVanillaEvent();
            if (!heard.is(SCULK_HEARS)) return;
            com.slimycircuits.core.Sculk.heard(event.getLevel(), event.getEventPosition(),
                    net.minecraft.world.level.gameevent.vibrations.VibrationSystem.getGameEventFrequency(heard));
        }

        @SubscribeEvent
        public void reloadRules(net.neoforged.neoforge.event.AddServerReloadListenersEvent event) {
            event.addListener(id("circuit_timings"), com.slimycircuits.core.CircuitTimings.RELOAD);
        }

        @SubscribeEvent
        public void tameSlime(PlayerInteractEvent.EntityInteract event) {
            if (!CRAWLERS) return;
            var result = com.slimycircuits.core.CrawlerBase.tame(event.getEntity(), event.getHand(), event.getTarget(), PASTE.get());
            if (result == null) return;
            event.setCanceled(true);
            event.setCancellationResult(result);
        }

        @SubscribeEvent
        public void leftClick(PlayerInteractEvent.LeftClickBlock event) {
            var level = event.getLevel();
            BlockPos pos = event.getPos();
            if (level.getBlockState(pos).getBlock() != Circuits.BLOCK) return;
            event.setCanceled(true);
            if (level.isClientSide() || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
            var pl = event.getEntity();
            Vec3 from = pl.getEyePosition();
            Vec3 to = from.add(pl.getLookAngle().scale(6));
            Interact.remove(level, pl, pos, from, to, !pl.isCreative());
        }
    }
}
