package com.fatemagecraft.familiar;

import com.fatemagecraft.FateMagecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** One entity type per familiar kind (their sizes differ), all backed by {@link FamiliarEntity}. */
public final class FamiliarTypes {
    private FamiliarTypes() {}

    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, FateMagecraft.MOD_ID);
    private static final Map<FamiliarKind, DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>>> BY_KIND = new EnumMap<>(FamiliarKind.class);
    private static final Map<EntityType<?>, FamiliarKind> KIND_OF = new IdentityHashMap<>();

    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> AMETHYST_OWL = type(FamiliarKind.AMETHYST_OWL, 0.5f, 0.6f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> JADE_BIRD = type(FamiliarKind.JADE_BIRD, 0.4f, 0.4f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> STORCH_RITTER = type(FamiliarKind.STORCH_RITTER, 0.6f, 0.9f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> ZAHRE = type(FamiliarKind.ZAHRE, 0.5f, 0.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> WIRE_EAGLE = type(FamiliarKind.WIRE_EAGLE, 1.4f, 1.0f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> CREST_WORM = type(FamiliarKind.CREST_WORM, 0.4f, 0.25f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> TRIMMAU = type(FamiliarKind.TRIMMAU, 0.6f, 1.8f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> BLADE_WING_WORM = type(FamiliarKind.BLADE_WING_WORM, 0.6f, 0.4f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> GIANT_WORM = type(FamiliarKind.GIANT_WORM, 2.4f, 1.5f);

    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> COMBAT_PUPPET = type(FamiliarKind.COMBAT_PUPPET, 0.6f, 1.8f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> EYE_AUTOMATON = type(FamiliarKind.EYE_AUTOMATON, 0.6f, 1.8f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> BRASS_BIRD = type(FamiliarKind.BRASS_BIRD, 0.4f, 0.4f);
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> ETHER_CAT = type(FamiliarKind.ETHER_CAT, 1.0f, 1.0f);

    private static DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>> type(FamiliarKind kind, float w, float h) {
        var holder = TYPES.register(kind.id(), id -> EntityType.Builder.<FamiliarEntity>of(FamiliarEntity::new, MobCategory.MISC)
                .sized(w, h).clientTrackingRange(10).updateInterval(2)
                .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
        BY_KIND.put(kind, holder);
        return holder;
    }

    public static EntityType<FamiliarEntity> of(FamiliarKind kind) {
        return BY_KIND.get(kind).get();
    }

    public static FamiliarKind kindOf(EntityType<?> type) {
        if (KIND_OF.isEmpty()) BY_KIND.forEach((k, h) -> KIND_OF.put(h.get(), k));
        return KIND_OF.getOrDefault(type, FamiliarKind.AMETHYST_OWL);
    }

    public static Map<FamiliarKind, DeferredHolder<EntityType<?>, EntityType<FamiliarEntity>>> all() {
        return BY_KIND;
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        BY_KIND.forEach((kind, holder) -> event.put(holder.get(), FamiliarEntity.attributes(kind).build()));
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        modBus.addListener(FamiliarTypes::attributes);
    }
}
