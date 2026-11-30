package com.fatemagecraft.projection;

import com.fatemagecraft.FateMagecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Phase 9's registrations (Projection and Unlimited Blade Works), kept apart from the shared registries. */
public final class ProjectionRegistry {
    private ProjectionRegistry() {}

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, FateMagecraft.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, FateMagecraft.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FateMagecraft.MOD_ID);
    private static final DeferredRegister<com.fatemagecraft.magecraft.Magecraft> CRAFTS = DeferredRegister.create(com.fatemagecraft.registry.ModMagecraft.KEY, FateMagecraft.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, FateMagecraft.MOD_ID);

    /** Kanshou and Bakuya in their Overedge form (while the pair's Reinforcement lasts). */
    public static final Supplier<net.minecraft.core.component.DataComponentType<net.minecraft.util.Unit>> OVEREDGE =
            COMPONENTS.registerComponentType("overedge", b -> b.persistent(net.minecraft.util.Unit.CODEC)
                    .networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));

    // ---- Archer's arsenal (projected Noble Phantasms; found at the hill of swords, or traced) ----
    public static final net.neoforged.neoforge.registries.DeferredItem<ArsenalItems.MarriedBlade> KANSHOU = ITEMS.registerItem("kanshou",
            p -> new ArsenalItems.MarriedBlade(p.sword(net.minecraft.world.item.ToolMaterial.IRON, 4.0f, -2.6f).durability(700)
                    .rarity(net.minecraft.world.item.Rarity.RARE), () -> ProjectionRegistry.BAKUYA.get(), "tooltip.fatemagecraft.kanshou"));
    public static final net.neoforged.neoforge.registries.DeferredItem<ArsenalItems.MarriedBlade> BAKUYA = ITEMS.registerItem("bakuya",
            p -> new ArsenalItems.MarriedBlade(p.sword(net.minecraft.world.item.ToolMaterial.IRON, 4.0f, -2.6f).durability(700)
                    .rarity(net.minecraft.world.item.Rarity.RARE), () -> ProjectionRegistry.KANSHOU.get(), "tooltip.fatemagecraft.bakuya"));
    public static final net.neoforged.neoforge.registries.DeferredItem<ArsenalItems.ArchersBow> ARCHERS_BOW = ITEMS.registerItem("archers_bow",
            p -> new ArsenalItems.ArchersBow(p.durability(900).rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final net.neoforged.neoforge.registries.DeferredItem<ArsenalItems.Caladbolg> CALADBOLG = ITEMS.registerItem("caladbolg",
            p -> new ArsenalItems.Caladbolg(p.sword(net.minecraft.world.item.ToolMaterial.DIAMOND, 5.0f, -2.6f).durability(500)
                    .rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final net.neoforged.neoforge.registries.DeferredItem<ArsenalItems.Hrunting> HRUNTING = ITEMS.registerItem("hrunting",
            p -> new ArsenalItems.Hrunting(p.sword(net.minecraft.world.item.ToolMaterial.DIAMOND, 4.0f, -2.4f).durability(500)
                    .rarity(net.minecraft.world.item.Rarity.EPIC)));

    public static java.util.List<net.neoforged.neoforge.registries.DeferredItem<?>> arsenal() {
        return java.util.List.of(KANSHOU, BAKUYA, ARCHERS_BOW, CALADBOLG, HRUNTING);
    }

    /** The inner armory: saved, kept through death, synced to its owner for the selection display. */
    public static final Supplier<AttachmentType<Armory>> ARMORY = ATTACHMENTS.register("armory",
            () -> AttachmentType.builder(() -> Armory.EMPTY)
                    .serialize(Armory.MAP_CODEC)
                    .copyOnDeath()
                    .sync(Armory.STREAM_CODEC)
                    .build());

    /** A traced blade thrown as a Broken Phantasm: it detonates where it strikes. */
    public static final DeferredHolder<EntityType<?>, EntityType<PhantasmEntity>> PHANTASM = ENTITIES.register("broken_phantasm",
            id -> EntityType.Builder.<PhantasmEntity>of(PhantasmEntity::new, MobCategory.MISC)
                    .sized(0.3f, 0.3f).clientTrackingRange(6).updateInterval(2)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** Rho Aias, chanted (Tracers only). */
    public static final DeferredHolder<com.fatemagecraft.magecraft.Magecraft, RhoAias> RHO_AIAS_CRAFT = CRAFTS.register("rho_aias", RhoAias::new);

    /** Unlimited Blade Works, chanted (Sword Origin only). */
    public static final DeferredHolder<com.fatemagecraft.magecraft.Magecraft, UnlimitedBladeWorks> UBW_CRAFT = CRAFTS.register("unlimited_blade_works", UnlimitedBladeWorks::new);

    /** The Reality Marble standing: drawn over the world by its clients. */
    public static final DeferredHolder<EntityType<?>, EntityType<RealityMarbleEntity>> REALITY_MARBLE = ENTITIES.register("reality_marble",
            id -> EntityType.Builder.<RealityMarbleEntity>of(RealityMarbleEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(10).updateInterval(2).noSave()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** A sword launched from the marble. */
    public static final DeferredHolder<EntityType<?>, EntityType<LaunchedBlade>> LAUNCHED_BLADE = ENTITIES.register("launched_blade",
            id -> EntityType.Builder.<LaunchedBlade>of(LaunchedBlade::new, MobCategory.MISC)
                    .sized(0.4f, 0.4f).clientTrackingRange(8).updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** Rho Aias held up in front of its caster. */
    public static final DeferredHolder<EntityType<?>, EntityType<RhoAiasEntity>> RHO_AIAS = ENTITIES.register("rho_aias",
            id -> EntityType.Builder.<RhoAiasEntity>of(RhoAiasEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(8).updateInterval(1).noSave()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** A blade planted in the ground (the hill of swords). */
    public static final DeferredHolder<EntityType<?>, EntityType<EmbeddedBlade>> EMBEDDED_BLADE = ENTITIES.register("embedded_blade",
            id -> EntityType.Builder.<EmbeddedBlade>of(EmbeddedBlade::new, MobCategory.MISC)
                    .sized(0.4f, 1.1f).clientTrackingRange(8).updateInterval(Integer.MAX_VALUE)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<MarriedBladeEntity>> MARRIED_BLADE = ENTITIES.register("married_blade",
            id -> EntityType.Builder.<MarriedBladeEntity>of(MarriedBladeEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.3f).clientTrackingRange(6).updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<CaladbolgArrow>> CALADBOLG_ARROW = ENTITIES.register("caladbolg_arrow",
            id -> EntityType.Builder.<CaladbolgArrow>of(CaladbolgArrow::new, MobCategory.MISC)
                    .sized(0.4f, 0.4f).clientTrackingRange(8).updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<HruntingBolt>> HRUNTING_BOLT = ENTITIES.register("hrunting_bolt",
            id -> EntityType.Builder.<HruntingBolt>of(HruntingBolt::new, MobCategory.MISC)
                    .sized(0.35f, 0.35f).clientTrackingRange(8).updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static Armory armory(Player p) {
        return p.getData(ARMORY);
    }

    public static void setArmory(Player p, Armory a) {
        p.setData(ARMORY, a);
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        CRAFTS.register(modBus);
    }
}
