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
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;

@Mod(SlimyCircuits.MOD_ID)
public final class SlimyCircuits {
    public static void wearUnsealer(net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.player.Player player) {
        var hand = stack == player.getOffhandItem() ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND;
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
    }

    public static final String MOD_ID = "slimycircuits";

    // The settings file decides which groups register, so it is read before the registers below fill.
    static {
        com.slimycircuits.core.FundLink.init();
    }
    private static final boolean FULL = com.slimycircuits.core.Group.FULL_BLOCKS.on();

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BE_TYPES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final RegistryObject<CircuitBlock> CIRCUIT = BLOCKS.register("surface_circuit",
            () -> new CircuitBlock(BlockBehaviour.Properties.of().dynamicShape().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).strength(0.5F).replaceable().noLootTable()));

    public static final RegistryObject<EntityType<RefundEntity>> REFUND = ENTITY_TYPES.register("circuit_refund", () ->
            EntityType.Builder.<RefundEntity>of(RefundEntity::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(6).updateInterval(3).build(MOD_ID + ":circuit_refund"));

    public static final boolean CRAWLERS = com.slimycircuits.core.Group.PASTE_CRAWLER.on();
    public static final RegistryObject<EntityType<PasteCrawler>> CRAWLER = CRAWLERS ? ENTITY_TYPES.register("paste_crawler", () ->
            EntityType.Builder.<PasteCrawler>of(PasteCrawler::new, MobCategory.CREATURE).sized(0.52F, 0.52F)
                    .clientTrackingRange(8).build(MOD_ID + ":paste_crawler")) : null;
    public static final RegistryObject<net.minecraftforge.common.ForgeSpawnEggItem> CRAWLER_EGG = CRAWLERS
            ? ITEMS.register("paste_crawler_spawn_egg", () -> new net.minecraftforge.common.ForgeSpawnEggItem(CRAWLER, 0x6FB34F, 0xB3261E, new Item.Properties())) : null;

    public static final RegistryObject<BlockEntityType<CircuitEntity>> CIRCUIT_BE = BE_TYPES.register("surface_circuit",
            () -> BlockEntityType.Builder.of(CircuitEntity::new, CIRCUIT.get()).build(null));

    public static final RegistryObject<HoldSwitchBlock> HOLD_SWITCH = FULL ? BLOCKS.register("hold_switch",
            () -> new HoldSwitchBlock(BlockBehaviour.Properties.of().strength(0.5F).isRedstoneConductor((st, lv, ps) -> false))) : null;
    public static final RegistryObject<BlockEntityType<HoldSwitchEntity>> HOLD_SWITCH_BE = FULL ? BE_TYPES.register("hold_switch",
            () -> BlockEntityType.Builder.of(HoldSwitchEntity::new, HOLD_SWITCH.get()).build(null)) : null;
    public static final RegistryObject<net.minecraft.world.item.BlockItem> HOLD_SWITCH_ITEM = FULL ? ITEMS.register("hold_switch",
            () -> new net.minecraft.world.item.BlockItem(HOLD_SWITCH.get(), new Item.Properties())) : null;

    public static final RegistryObject<MixBlock> MIX_BLOCK = FULL ? BLOCKS.register("mix_block",
            () -> new MixBlock(BlockBehaviour.Properties.of().strength(0.5F).isRedstoneConductor((st, lv, ps) -> false))) : null;
    public static final RegistryObject<BlockEntityType<MixBlockEntity>> MIX_BLOCK_BE = FULL ? BE_TYPES.register("mix_block",
            () -> BlockEntityType.Builder.of(MixBlockEntity::new, MIX_BLOCK.get()).build(null)) : null;
    public static final RegistryObject<net.minecraft.world.item.BlockItem> MIX_BLOCK_ITEM = FULL ? ITEMS.register("mix_block",
            () -> new net.minecraft.world.item.BlockItem(MIX_BLOCK.get(), new Item.Properties())) : null;

    public static final RegistryObject<GaltonBlock> GALTON = FULL ? BLOCKS.register("galton_gel",
            () -> new GaltonBlock(BlockBehaviour.Properties.of().strength(0.5F).isRedstoneConductor((st, lv, ps) -> false))) : null;
    public static final RegistryObject<BlockEntityType<GaltonBlockEntity>> GALTON_BE = FULL ? BE_TYPES.register("galton_gel",
            () -> BlockEntityType.Builder.of(GaltonBlockEntity::new, GALTON.get()).build(null)) : null;
    public static final RegistryObject<net.minecraft.world.item.BlockItem> GALTON_ITEM = FULL ? ITEMS.register("galton_gel",
            () -> new net.minecraft.world.item.BlockItem(GALTON.get(), new Item.Properties())) : null;

    public static final boolean DISPLAY = com.slimycircuits.core.Group.DISPLAY_PARTS.on();
    public static final RegistryObject<MeterBlock> SIGNAL_METER = DISPLAY ? BLOCKS.register("signal_meter",
            () -> new MeterBlock(BlockBehaviour.Properties.of().strength(0.5F).isRedstoneConductor((st, lv, ps) -> false))) : null;
    public static final RegistryObject<BlockEntityType<MeterEntity>> SIGNAL_METER_BE = DISPLAY ? BE_TYPES.register("signal_meter",
            () -> BlockEntityType.Builder.of(MeterEntity::new, SIGNAL_METER.get()).build(null)) : null;
    public static final RegistryObject<net.minecraft.world.item.BlockItem> SIGNAL_METER_ITEM = DISPLAY ? ITEMS.register("signal_meter",
            () -> new net.minecraft.world.item.BlockItem(SIGNAL_METER.get(), new Item.Properties())) : null;

    public static final RegistryObject<CircuitItem> PASTE = ITEMS.register("redstone_paste", () -> new CircuitItem(CircuitItem.PASTE, 0, new Item.Properties()));
    public static final RegistryObject<CircuitItem> GLOW_PASTE = com.slimycircuits.core.Group.PASTE_VARIANTS.on() ? ITEMS.register("glow_paste", () -> new CircuitItem(CircuitItem.PASTE, Face.GLOW, new Item.Properties())) : null;
    public static final RegistryObject<CircuitItem> GHOST_PASTE = com.slimycircuits.core.Group.PASTE_VARIANTS.on() ? ITEMS.register("ghost_paste", () -> new CircuitItem(CircuitItem.PASTE, Face.GHOST, new Item.Properties())) : null;
    public static final RegistryObject<CircuitItem> REPEATER = ITEMS.register("sticky_repeater", () -> new CircuitItem(CircuitItem.REPEATER, 0, new Item.Properties()));
    public static final RegistryObject<CircuitItem> COMPARATOR = ITEMS.register("sticky_comparator", () -> new CircuitItem(CircuitItem.COMPARATOR, 0, new Item.Properties()));
    public static final RegistryObject<PagerItem> PAGER = com.slimycircuits.core.Group.TIMING_PARTS.on()
            ? ITEMS.register("pager", () -> new PagerItem(new Item.Properties().stacksTo(1))) : null;
    public static final RegistryObject<ProbeItem> PASTE_PROBE = com.slimycircuits.core.Group.PASTE_PROBE.on()
            ? ITEMS.register("paste_probe", () -> new ProbeItem(new Item.Properties().stacksTo(1))) : null;
    public static final RegistryObject<net.minecraft.world.item.ArmorItem> SIGNAL_GOGGLES = com.slimycircuits.core.Group.SIGNAL_GOGGLES.on()
            ? ITEMS.register("signal_goggles", () -> new net.minecraft.world.item.ArmorItem(GogglesMaterial.INSTANCE,
                    net.minecraft.world.item.ArmorItem.Type.HELMET, new Item.Properties().stacksTo(1))) : null;
    public static final List<RegistryObject<CircuitItem>> PARTS = new ArrayList<>();

    static {
        for (Part p : Part.ALL) {
            PARTS.add(com.slimycircuits.core.Group.enabled(p) ? ITEMS.register(p.id, () -> new CircuitItem(CircuitItem.PART, p.ordinal(), new Item.Properties())) : null);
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

    public SlimyCircuits() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BE_TYPES.register(bus);
        ENTITY_TYPES.register(bus);
        TABS.register(bus);
        RefundPile.create = world -> new RefundEntity(REFUND.get(), world);
        if (CRAWLERS) {
            com.slimycircuits.core.CrawlerBase.create = world -> new PasteCrawler(CRAWLER.get(), world);
            bus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) -> e.put(CRAWLER.get(), com.slimycircuits.core.CrawlerBase.attributes().build()));
        }
        RefundPile.blockDrops = world -> world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        Interact.DROP = SlimyCircuits::dropFor;
        Interact.REVEAL_ITEM = st -> st.getItem() instanceof CircuitItem ci && ci.kind() == CircuitItem.PASTE
                || st.getItem() instanceof ProbeItem || (SIGNAL_GOGGLES != null && st.is(SIGNAL_GOGGLES.get()));
        com.slimycircuits.core.Overlay.GOGGLES = st -> SIGNAL_GOGGLES != null && st.is(SIGNAL_GOGGLES.get());
        Interact.NOTIFY = (pl, msg) -> pl.displayClientMessage(msg, true);
        Interact.COVER_ITEM = name -> {
            ResourceLocation id = ResourceLocation.tryParse(name);
            return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.BLOCK.get(id).asItem());
        };
        Logic.ANALOG = (st, lv, ps, d) -> st.getAnalogOutputSignal(lv, ps);
        com.slimycircuits.core.Net.WIRE_POWER = st -> st.getBlock() instanceof net.minecraft.world.level.block.RedStoneWireBlock ? st.getValue(net.minecraft.world.level.block.RedStoneWireBlock.POWER) : -1;
        com.slimycircuits.core.FundLink.init();
        MinecraftForge.EVENT_BUS.register(new Events());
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

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    public static final class Events {
        private static final net.minecraft.tags.TagKey<net.minecraft.world.level.gameevent.GameEvent> SCULK_HEARS =
                net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.GAME_EVENT, id("sculk_paste_hears"));

        @SubscribeEvent
        public void vibration(net.minecraftforge.event.VanillaGameEvent event) {
            if (!com.slimycircuits.core.Group.SENSOR_PARTS.on()) return;
            var heard = event.getVanillaEvent();
            if (!heard.is(SCULK_HEARS)) return;
            com.slimycircuits.core.Sculk.heard(event.getLevel(), event.getEventPosition(),
                    net.minecraft.world.level.gameevent.vibrations.VibrationSystem.getGameEventFrequency(heard));
        }

        @SubscribeEvent
        public void reloadRules(net.minecraftforge.event.AddReloadListenerEvent event) {
            event.addListener(com.slimycircuits.core.CircuitTimings.RELOAD);
        }

        @SubscribeEvent
        public void tameSlime(PlayerInteractEvent.EntityInteract event) {
            if (CRAWLER == null) return;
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
            if (level.isClientSide || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
            var pl = event.getEntity();
            Vec3 from = pl.getEyePosition();
            Vec3 to = from.add(pl.getLookAngle().scale(6));
            Interact.remove(level, pl, pos, from, to, !pl.isCreative());
        }
    }
}
