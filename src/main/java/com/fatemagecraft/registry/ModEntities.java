package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.GandrEntity;
import com.fatemagecraft.mysticcode.BlackKeyEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private ModEntities() {}

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, FateMagecraft.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<BlackKeyEntity>> BLACK_KEY = ENTITIES.register("black_key",
            id -> EntityType.Builder.<BlackKeyEntity>of(BlackKeyEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    /** The Rail Zeppelin's guards (a gap-fill: canon names none). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.eye.zeppelin.ZeppelinGuard>> ZEPPELIN_GUARD = ENTITIES.register("zeppelin_guard",
            id -> EntityType.Builder.<com.fatemagecraft.eye.zeppelin.ZeppelinGuard>of(com.fatemagecraft.eye.zeppelin.ZeppelinGuard::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.mysticcode.SisigouGrenade>> SISIGOU_GRENADE = ENTITIES.register("sisigou_grenade",
            id -> EntityType.Builder.<com.fatemagecraft.mysticcode.SisigouGrenade>of(com.fatemagecraft.mysticcode.SisigouGrenade::new, MobCategory.MISC)
                    .sized(0.3f, 0.3f).clientTrackingRange(4).updateInterval(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.mysticcode.IstariDog>> ISTARI_DOG = ENTITIES.register("istari_dog",
            id -> EntityType.Builder.<com.fatemagecraft.mysticcode.IstariDog>of(com.fatemagecraft.mysticcode.IstariDog::new, MobCategory.CREATURE)
                    .sized(0.6f, 0.85f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.alchemy.Homunculus>> HOMUNCULUS = ENTITIES.register("homunculus",
            id -> EntityType.Builder.<com.fatemagecraft.alchemy.Homunculus>of(com.fatemagecraft.alchemy.Homunculus::new, MobCategory.CREATURE)
                    .sized(0.6f, 1.8f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<GandrEntity>> GANDR = ENTITIES.register("gandr",
            id -> EntityType.Builder.<GandrEntity>of(GandrEntity::new, MobCategory.MISC)
                    .sized(0.3f, 0.3f).clientTrackingRange(6).updateInterval(2)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** Rodin, the Rail Zeppelin's conductor and eye merchant (Phase 8). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.eye.zeppelin.EyeMerchant>> EYE_MERCHANT = ENTITIES.register("eye_merchant",
            id -> EntityType.Builder.<com.fatemagecraft.eye.zeppelin.EyeMerchant>of(com.fatemagecraft.eye.zeppelin.EyeMerchant::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** Phase 10: the Dead (Rank I) and Ghouls (Rank II), a vampire's corpse familiars. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.vampire.TheDead>> THE_DEAD = ENTITIES.register("the_dead",
            id -> EntityType.Builder.<com.fatemagecraft.vampire.TheDead>of(com.fatemagecraft.vampire.TheDead::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.vampire.Ghoul>> GHOUL = ENTITIES.register("ghoul",
            id -> EntityType.Builder.<com.fatemagecraft.vampire.Ghoul>of(com.fatemagecraft.vampire.Ghoul::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    /** Phase 10: an Executor of the Holy Church, and the priest who keeps a chapel. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.church.Executor>> EXECUTOR = ENTITIES.register("executor",
            id -> EntityType.Builder.<com.fatemagecraft.church.Executor>of(com.fatemagecraft.church.Executor::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.church.Priest>> PRIEST = ENTITIES.register("priest",
            id -> EntityType.Builder.<com.fatemagecraft.church.Priest>of(com.fatemagecraft.church.Priest::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.church.Narbareck>> NARBARECK = ENTITIES.register("narbareck",
            id -> EntityType.Builder.<com.fatemagecraft.church.Narbareck>of(com.fatemagecraft.church.Narbareck::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.church.Ciel>> CIEL = ENTITIES.register("ciel",
            id -> EntityType.Builder.<com.fatemagecraft.church.Ciel>of(com.fatemagecraft.church.Ciel::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    /** Phase 10: a standing Temple, the Church's vampire-burning Bounded Field. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.church.TempleEntity>> TEMPLE = ENTITIES.register("temple",
            id -> EntityType.Builder.<com.fatemagecraft.church.TempleEntity>of(com.fatemagecraft.church.TempleEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(8).noSave()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    /** Phase 10: a Dead Apostle (Rank VI), a full vampire. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.vampire.DeadApostle>> DEAD_APOSTLE = ENTITIES.register("dead_apostle",
            id -> EntityType.Builder.<com.fatemagecraft.vampire.DeadApostle>of(com.fatemagecraft.vampire.DeadApostle::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** Phase 10 extras: Michael Roa Valdamjong, the reincarnating "Extra" Ancestor. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.vampire.MichaelRoa>> MICHAEL_ROA = ENTITIES.register("michael_roa",
            id -> EntityType.Builder.<com.fatemagecraft.vampire.MichaelRoa>of(com.fatemagecraft.vampire.MichaelRoa::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** Nrvnqsr Chaos, tenth Ancestor, and the chaos he is made of. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.vampire.NrvnqsrChaos>> NRVNQSR_CHAOS = ENTITIES.register("nrvnqsr_chaos",
            id -> EntityType.Builder.<com.fatemagecraft.vampire.NrvnqsrChaos>of(com.fatemagecraft.vampire.NrvnqsrChaos::new, MobCategory.MONSTER)
                    .sized(0.65f, 2.05f).eyeHeight(1.85f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final java.util.Map<com.fatemagecraft.vampire.ChaosBeast.Kind, DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.vampire.ChaosBeast>>> CHAOS_BEASTS = chaosBeasts();
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.vampire.ChaosPuddle>> CHAOS_PUDDLE = ENTITIES.register("chaos_puddle",
            id -> EntityType.Builder.<com.fatemagecraft.vampire.ChaosPuddle>of(com.fatemagecraft.vampire.ChaosPuddle::new, MobCategory.MISC)
                    .sized(0.9f, 0.25f).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    private static java.util.Map<com.fatemagecraft.vampire.ChaosBeast.Kind, DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.vampire.ChaosBeast>>> chaosBeasts() {
        var map = new java.util.EnumMap<com.fatemagecraft.vampire.ChaosBeast.Kind, DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.vampire.ChaosBeast>>>(com.fatemagecraft.vampire.ChaosBeast.Kind.class);
        for (var kind : com.fatemagecraft.vampire.ChaosBeast.Kind.values())
            map.put(kind, ENTITIES.register("chaos_" + kind.id,
                    id -> EntityType.Builder.<com.fatemagecraft.vampire.ChaosBeast>of(com.fatemagecraft.vampire.ChaosBeast::new, MobCategory.MONSTER)
                            .sized(kind.width, kind.height).clientTrackingRange(10)
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, id))));
        return map;
    }

    /** Phase 11: a clerk of the Mage's Association, keeping a branch chapter. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.association.AssociationClerk>> ASSOCIATION_CLERK = ENTITIES.register("association_clerk",
            id -> EntityType.Builder.<com.fatemagecraft.association.AssociationClerk>of(com.fatemagecraft.association.AssociationClerk::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** Phase 11: a Sealing Designation Enforcer, and the heretic magi they hunt. */
    /** Servants (Grail War step 2): one type, the Servant's kind set on it. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.grail.ServantEntity>> SERVANT = ENTITIES.register("servant",
            id -> EntityType.Builder.<com.fatemagecraft.grail.ServantEntity>of(com.fatemagecraft.grail.ServantEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    /** NPC Masters (Grail War step 12). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.grail.NpcMaster>> NPC_MASTER = ENTITIES.register("npc_master",
            id -> EntityType.Builder.<com.fatemagecraft.grail.NpcMaster>of(com.fatemagecraft.grail.NpcMaster::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.association.Enforcer>> ENFORCER = ENTITIES.register("enforcer",
            id -> EntityType.Builder.<com.fatemagecraft.association.Enforcer>of(com.fatemagecraft.association.Enforcer::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.emiya.Heartless>> HEARTLESS = ENTITIES.register("heartless",
            id -> EntityType.Builder.<com.fatemagecraft.emiya.Heartless>of(com.fatemagecraft.emiya.Heartless::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.association.HereticMagus>> HERETIC_MAGUS = ENTITIES.register("heretic_magus",
            id -> EntityType.Builder.<com.fatemagecraft.association.HereticMagus>of(com.fatemagecraft.association.HereticMagus::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    /** Souren Araya, the Ogawa Apartment's boss (Spatial magecraft step 6). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.field.SourenAraya>> SOUREN_ARAYA = ENTITIES.register("souren_araya",
            id -> EntityType.Builder.<com.fatemagecraft.field.SourenAraya>of(com.fatemagecraft.field.SourenAraya::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** Phase 11: a surfaced bubble of the Spiritual Tomb of Albion (invisible; it keeps the bubble's clock). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.fatemagecraft.association.AlbionBubble>> ALBION_BUBBLE = ENTITIES.register("albion_bubble",
            id -> EntityType.Builder.<com.fatemagecraft.association.AlbionBubble>of(com.fatemagecraft.association.AlbionBubble::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(4).updateInterval(Integer.MAX_VALUE)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) -> {
            e.put(EXECUTOR.get(), com.fatemagecraft.church.Executor.attributes().build());
            e.put(PRIEST.get(), com.fatemagecraft.church.Priest.attributes().build());
            e.put(NARBARECK.get(), com.fatemagecraft.church.Narbareck.attributes().build());
            e.put(CIEL.get(), com.fatemagecraft.church.Ciel.attributes().build());
            e.put(ASSOCIATION_CLERK.get(), com.fatemagecraft.association.AssociationClerk.attributes().build());
            e.put(ENFORCER.get(), com.fatemagecraft.association.Enforcer.attributes().build());
            e.put(SERVANT.get(), com.fatemagecraft.grail.ServantEntity.attributes().build());
            e.put(NPC_MASTER.get(), com.fatemagecraft.grail.NpcMaster.attributes().build());
            e.put(HERETIC_MAGUS.get(), com.fatemagecraft.association.HereticMagus.attributes().build());
            e.put(HEARTLESS.get(), com.fatemagecraft.emiya.Heartless.attributes().build());
            e.put(SOUREN_ARAYA.get(), com.fatemagecraft.field.SourenAraya.attributes().build());
            e.put(ISTARI_DOG.get(), net.minecraft.world.entity.animal.wolf.Wolf.createAttributes().build());
            e.put(HOMUNCULUS.get(), com.fatemagecraft.alchemy.Homunculus.attributes().build());
            e.put(DEAD_APOSTLE.get(), com.fatemagecraft.vampire.DeadApostle.attributes().build());
            e.put(MICHAEL_ROA.get(), com.fatemagecraft.vampire.MichaelRoa.attributes().build());
            e.put(NRVNQSR_CHAOS.get(), com.fatemagecraft.vampire.NrvnqsrChaos.attributes().build());
            e.put(CHAOS_PUDDLE.get(), com.fatemagecraft.vampire.ChaosPuddle.attributes().build());
            CHAOS_BEASTS.forEach((kind, type) -> e.put(type.get(), kind.attributes().build()));
            e.put(THE_DEAD.get(), net.minecraft.world.entity.monster.zombie.Zombie.createAttributes().build());
            e.put(GHOUL.get(), com.fatemagecraft.vampire.Ghoul.attributes().build());
        });
        modBus.addListener((net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent e) ->
                e.register(HERETIC_MAGUS.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                        net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules,
                        net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) ->
                {
                    e.put(EYE_MERCHANT.get(), com.fatemagecraft.eye.zeppelin.EyeMerchant.attributes().build());
                    e.put(ZEPPELIN_GUARD.get(), com.fatemagecraft.eye.zeppelin.ZeppelinGuard.attributes().build());
                });
    }
}
