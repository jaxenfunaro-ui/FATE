package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magecraft.craft.JewelBarrier;
import com.fatemagecraft.magecraft.craft.JewelBurst;
import com.fatemagecraft.magecraft.craft.Gandr;
import com.fatemagecraft.magecraft.craft.JewelHealing;
import com.fatemagecraft.magecraft.craft.Projection;
import com.fatemagecraft.magecraft.craft.Reinforcement;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/** Custom registry {@code fatemagecraft:magecraft}: every craft in the mod, chanted or jeweled. */
public final class ModMagecraft {
    private ModMagecraft() {}

    public static final ResourceKey<Registry<Magecraft>> KEY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "magecraft"));

    private static final DeferredRegister<Magecraft> CRAFTS = DeferredRegister.create(KEY, FateMagecraft.MOD_ID);
    public static final Registry<Magecraft> REGISTRY = CRAFTS.makeRegistry(b -> {});

    public static final DeferredHolder<Magecraft, JewelBurst> JEWEL_BURST = CRAFTS.register("jewel_burst", JewelBurst::new);
    public static final DeferredHolder<Magecraft, JewelBarrier> JEWEL_BARRIER = CRAFTS.register("jewel_barrier", JewelBarrier::new);
    public static final DeferredHolder<Magecraft, JewelHealing> JEWEL_HEALING = CRAFTS.register("jewel_healing", JewelHealing::new);

    // ---- chanted starter Magecraft (also inscribable into gems) ----
    public static final DeferredHolder<Magecraft, Reinforcement> REINFORCEMENT = CRAFTS.register("reinforcement", Reinforcement::new);
    public static final DeferredHolder<Magecraft, Projection> PROJECTION = CRAFTS.register("projection", Projection::new);
    public static final DeferredHolder<Magecraft, Gandr> GANDR = CRAFTS.register("gandr", Gandr::new);

    // ---- Origin crafts (Phase 6): only a magus of that Origin can cast them ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.OriginBullet> ORIGIN_BULLET =
            CRAFTS.register("origin_bullet", com.fatemagecraft.magecraft.craft.OriginBullet::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Devour> DEVOUR =
            CRAFTS.register("devour", com.fatemagecraft.magecraft.craft.Devour::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Stillness> STILLNESS =
            CRAFTS.register("stillness", com.fatemagecraft.magecraft.craft.Stillness::new);
    /** Souren Araya's mobile three-layered field (Spatial magecraft step 1). */
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.RokudouKyoukai> ROKUDOU_KYOUKAI =
            CRAFTS.register("rokudou_kyoukai", com.fatemagecraft.magecraft.craft.RokudouKyoukai::new);
    /** Araya's barrier isolated from space, cast around one target (Spatial magecraft step 2). */
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.SpatialIsolation> SPATIAL_ISOLATION =
            CRAFTS.register("spatial_isolation", com.fatemagecraft.magecraft.craft.SpatialIsolation::new);
    /** Displacement (Spatial magecraft step 3): Shape Replacement, and the Ainsworth's door and projectile crafts. */
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.DisplacementCrafts.ShapeReplacement> SHAPE_REPLACEMENT =
            CRAFTS.register("shape_replacement", com.fatemagecraft.magecraft.craft.DisplacementCrafts.ShapeReplacement::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.DisplacementCrafts.DoorDisplacement> DOOR_DISPLACEMENT =
            CRAFTS.register("door_displacement", com.fatemagecraft.magecraft.craft.DisplacementCrafts.DoorDisplacement::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.DisplacementCrafts.ProjectileDisplacement> PROJECTILE_DISPLACEMENT =
            CRAFTS.register("projectile_displacement", com.fatemagecraft.magecraft.craft.DisplacementCrafts.ProjectileDisplacement::new);
    /** Spatial Transportation within one's own Workshop (Spatial magecraft step 4). */
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.SpatialTransportation> SPATIAL_TRANSPORTATION =
            CRAFTS.register("spatial_transportation", com.fatemagecraft.magecraft.craft.SpatialTransportation::new);
    /** Shuku, crushing space within one's Hounouden Rokujyuyonshou (Spatial magecraft step 5). */
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Shuku> SHUKU =
            CRAFTS.register("shuku", com.fatemagecraft.magecraft.craft.Shuku::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.ReturnToNothing> RETURN_TO_NOTHING =
            CRAFTS.register("return_to_nothing", com.fatemagecraft.magecraft.craft.ReturnToNothing::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Taboo> TABOO =
            CRAFTS.register("taboo", com.fatemagecraft.magecraft.craft.Taboo::new);

    // ---- Elemental signature crafts (Phase 6) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.ElementalCrafts.FlameLance> FLAME_LANCE =
            CRAFTS.register("flame_lance", com.fatemagecraft.magecraft.craft.ElementalCrafts.FlameLance::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.ElementalCrafts.Torrent> TORRENT =
            CRAFTS.register("torrent", com.fatemagecraft.magecraft.craft.ElementalCrafts.Torrent::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.ElementalCrafts.EarthenBind> EARTHEN_BIND =
            CRAFTS.register("earthen_bind", com.fatemagecraft.magecraft.craft.ElementalCrafts.EarthenBind::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.ElementalCrafts.GaleStep> GALE_STEP =
            CRAFTS.register("gale_step", com.fatemagecraft.magecraft.craft.ElementalCrafts.GaleStep::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.ElementalCrafts.SpiritLantern> SPIRIT_LANTERN =
            CRAFTS.register("spirit_lantern", com.fatemagecraft.magecraft.craft.ElementalCrafts.SpiritLantern::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.ElementalCrafts.ImaginaryShadow> IMAGINARY_SHADOW =
            CRAFTS.register("imaginary_shadow", com.fatemagecraft.magecraft.craft.ElementalCrafts.ImaginaryShadow::new);

    // ---- Familiars (Phase 7) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.familiar.FamiliarCrafts.JewelFamiliar> JEWEL_FAMILIAR =
            CRAFTS.register("jewel_familiar", com.fatemagecraft.familiar.FamiliarCrafts.JewelFamiliar::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.familiar.FamiliarCrafts.Binding> FAMILIAR_BINDING =
            CRAFTS.register("familiar_binding", com.fatemagecraft.familiar.FamiliarCrafts.Binding::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.familiar.FamiliarCrafts.EngelLied> ENGEL_LIED =
            CRAFTS.register("engel_lied", com.fatemagecraft.familiar.FamiliarCrafts.EngelLied::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.familiar.FamiliarCrafts.ShapeIstLeben> SHAPE_IST_LEBEN =
            CRAFTS.register("shape_ist_leben", com.fatemagecraft.familiar.FamiliarCrafts.ShapeIstLeben::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.familiar.FamiliarCrafts.CrestWorms> CREST_WORMS =
            CRAFTS.register("crest_worms", com.fatemagecraft.familiar.FamiliarCrafts.CrestWorms::new);

    // ---- The Holy Church's Sacraments (Phase 10) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.church.Sacraments.BaptismRite> BAPTISM_RITE =
            CRAFTS.register("baptism_rite", com.fatemagecraft.church.Sacraments.BaptismRite::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.church.Sacraments.Temple> TEMPLE =
            CRAFTS.register("temple", com.fatemagecraft.church.Sacraments.Temple::new);

    // ---- The Matou family (Phase 12) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.matou.MatouCrafts.ShadowTendril> SHADOW_TENDRIL =
            CRAFTS.register("shadow_tendril", com.fatemagecraft.matou.MatouCrafts.ShadowTendril::new);

    // ---- Alchemy (Alchemy and puppetry step 1) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Transmutation> TRANSMUTATION =
            CRAFTS.register("transmutation", com.fatemagecraft.magecraft.craft.Transmutation::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.AtlasCrafts.ThoughtAcceleration> THOUGHT_ACCELERATION =
            CRAFTS.register("thought_acceleration", com.fatemagecraft.magecraft.craft.AtlasCrafts.ThoughtAcceleration::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.AtlasCrafts.MemoryPartition> MEMORY_PARTITION =
            CRAFTS.register("memory_partition", com.fatemagecraft.magecraft.craft.AtlasCrafts.MemoryPartition::new);

    // ---- Runes (Runes step 1) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.Ansuz> ANSUZ =
            CRAFTS.register("ansuz", com.fatemagecraft.magecraft.craft.Runes.Ansuz::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.Sowilo> SOWILO =
            CRAFTS.register("sowilo", com.fatemagecraft.magecraft.craft.Runes.Sowilo::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.Kenaz> KENAZ =
            CRAFTS.register("kenaz", com.fatemagecraft.magecraft.craft.Runes.Kenaz::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.Berkanan> BERKANAN =
            CRAFTS.register("berkanan", com.fatemagecraft.magecraft.craft.Runes.Berkanan::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.Eihwaz> EIHWAZ =
            CRAFTS.register("eihwaz", com.fatemagecraft.magecraft.craft.Runes.Eihwaz::new);
    // ---- Runes named by what they do (Runes step 2) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.LegRune> LEG_RUNE =
            CRAFTS.register("leg_rune", com.fatemagecraft.magecraft.craft.Runes.LegRune::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.LookAway> LOOK_AWAY =
            CRAFTS.register("look_away", com.fatemagecraft.magecraft.craft.Runes.LookAway::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.HeelWard> HEEL_WARD =
            CRAFTS.register("heel_ward", com.fatemagecraft.magecraft.craft.Runes.HeelWard::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.IceThorns> ICE_THORNS =
            CRAFTS.register("ice_thorns", com.fatemagecraft.magecraft.craft.Runes.IceThorns::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.HealingRune> HEALING_RUNE =
            CRAFTS.register("healing_rune", com.fatemagecraft.magecraft.craft.Runes.HealingRune::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.Resurrection> RESURRECTION_RUNE =
            CRAFTS.register("resurrection_rune", com.fatemagecraft.magecraft.craft.Runes.Resurrection::new);
    // ---- Rune barriers (Runes step 3) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.Tiwaz> TIWAZ =
            CRAFTS.register("tiwaz", com.fatemagecraft.magecraft.craft.Runes.Tiwaz::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.RuneBarrier> RUNE_BARRIER =
            CRAFTS.register("rune_barrier", com.fatemagecraft.magecraft.craft.Runes.RuneBarrier::new);

    // ---- Ath nGabla (Runes step 4) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.AthNGabla> ATH_NGABLA =
            CRAFTS.register("ath_ngabla", com.fatemagecraft.magecraft.craft.Runes.AthNGabla::new);

    // ---- Necromancy (Necromancy step 2) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.necromancy.RaisedDead.RaiseCorpse> RAISE_CORPSE =
            CRAFTS.register("raise_corpse", com.fatemagecraft.necromancy.RaisedDead.RaiseCorpse::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.necromancy.CobbledMonster.Stitch> COBBLE_THE_DEAD =
            CRAFTS.register("cobble_the_dead", com.fatemagecraft.necromancy.CobbledMonster.Stitch::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.necromancy.Psychoscopy.Read> PSYCHOSCOPY =
            CRAFTS.register("psychoscopy", com.fatemagecraft.necromancy.Psychoscopy.Read::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.necromancy.Psychoscopy.Erase> ERASE_TRACES =
            CRAFTS.register("erase_traces", com.fatemagecraft.necromancy.Psychoscopy.Erase::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.necromancy.CrestPlunder.Plunder> PLUNDER_CREST =
            CRAFTS.register("plunder_crest", com.fatemagecraft.necromancy.CrestPlunder.Plunder::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.necromancy.SpiritCrafts.QuothTheRaven> QUOTH_THE_RAVEN =
            CRAFTS.register("quoth_the_raven", com.fatemagecraft.necromancy.SpiritCrafts.QuothTheRaven::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.necromancy.SpiritCrafts.BiteAndCurse> BITE_AND_CURSE =
            CRAFTS.register("bite_and_curse", com.fatemagecraft.necromancy.SpiritCrafts.BiteAndCurse::new);

    // ---- Astromancy (Departments step 2) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.astromancy.Astromancy.Fortune> FORTUNE =
            CRAFTS.register("fortune", com.fatemagecraft.astromancy.Astromancy.Fortune::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.astromancy.Astromancy.TurnOfFate> TURN_OF_FATE =
            CRAFTS.register("turn_of_fate", com.fatemagecraft.astromancy.Astromancy.TurnOfFate::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.astromancy.Astromancy.MeteorShower> METEOR_SHOWER =
            CRAFTS.register("meteor_shower", com.fatemagecraft.astromancy.Astromancy.MeteorShower::new);

    // ---- Modern Magecraft Theory (Departments step 3) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.association.ModernTheory.Decipher> DECIPHER =
            CRAFTS.register("decipher", com.fatemagecraft.association.ModernTheory.Decipher::new);

    // ---- Archaeology (Departments step 4) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.association.Archaeology.Overload> PHANTASM_OVERLOAD =
            CRAFTS.register("phantasm_overload", com.fatemagecraft.association.Archaeology.Overload::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.association.Archaeology.EtherFill> ETHER_FILL =
            CRAFTS.register("ether_fill", com.fatemagecraft.association.Archaeology.EtherFill::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.association.Archaeology.JewelFlight> JEWEL_FLIGHT =
            CRAFTS.register("jewel_flight", com.fatemagecraft.association.Archaeology.JewelFlight::new);

    // ---- Witchcraft (Witchcraft step 1) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.Sacrifice.Rite> SACRIFICE =
            CRAFTS.register("sacrifice", com.fatemagecraft.witchcraft.Sacrifice.Rite::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.WitchCrafts.RavenFeather> RAVEN_FEATHER =
            CRAFTS.register("raven_feather", com.fatemagecraft.witchcraft.WitchCrafts.RavenFeather::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.WitchCrafts.HuntPrey> HUNT_PREY =
            CRAFTS.register("hunt_prey", com.fatemagecraft.witchcraft.WitchCrafts.HuntPrey::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.WitchCrafts.Concealment> CONCEALMENT =
            CRAFTS.register("concealment", com.fatemagecraft.witchcraft.WitchCrafts.Concealment::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.WitchCrafts.LethalPoison> LETHAL_POISON =
            CRAFTS.register("lethal_poison", com.fatemagecraft.witchcraft.WitchCrafts.LethalPoison::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.WitchCrafts.AmplifyPain> AMPLIFY_PAIN =
            CRAFTS.register("amplify_pain", com.fatemagecraft.witchcraft.WitchCrafts.AmplifyPain::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.WitchCrafts.LoanOfMisfortune> LOAN_OF_MISFORTUNE =
            CRAFTS.register("loan_of_misfortune", com.fatemagecraft.witchcraft.WitchCrafts.LoanOfMisfortune::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.WitchCrafts.CurseReturn> CURSE_RETURN =
            CRAFTS.register("curse_return", com.fatemagecraft.witchcraft.WitchCrafts.CurseReturn::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.BroomFlight.JetMethod> JET_METHOD =
            CRAFTS.register("jet_method", com.fatemagecraft.witchcraft.BroomFlight.JetMethod::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.BroomFlight.EtherSail> ETHER_SAIL =
            CRAFTS.register("ether_sail", com.fatemagecraft.witchcraft.BroomFlight.EtherSail::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.BroomFlight.ToukoTravel> TOUKO_TRAVEL =
            CRAFTS.register("touko_travel", com.fatemagecraft.witchcraft.BroomFlight.ToukoTravel::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.witchcraft.GoblinNest.Ward> GOBLIN_NEST =
            CRAFTS.register("goblin_nest", com.fatemagecraft.witchcraft.GoblinNest.Ward::new);

    // ---- Rune-carved armour (Runes step 5) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magecraft.craft.Runes.RuneArmour> RUNE_ARMOUR =
            CRAFTS.register("rune_armour", com.fatemagecraft.magecraft.craft.Runes.RuneArmour::new);

    // ---- The Emiya family's Innate Time Control (Time Alteration) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.emiya.TimeAlter> DOUBLE_ACCEL =
            CRAFTS.register("double_accel", () -> new com.fatemagecraft.emiya.TimeAlter(2, 20f));
    public static final DeferredHolder<Magecraft, com.fatemagecraft.emiya.TimeAlter> TRIPLE_ACCEL =
            CRAFTS.register("triple_accel", () -> new com.fatemagecraft.emiya.TimeAlter(3, 35f));
    public static final DeferredHolder<Magecraft, com.fatemagecraft.emiya.TimeAlter> SQUARE_ACCEL =
            CRAFTS.register("square_accel", () -> new com.fatemagecraft.emiya.TimeAlter(4, 50f));
    public static final DeferredHolder<Magecraft, com.fatemagecraft.emiya.TimeAlter> TRIPLE_STAGNATE =
            CRAFTS.register("triple_stagnate", () -> new com.fatemagecraft.emiya.TimeAlter(0, 15f));

    // ---- The Second Magic's workings, only for its Magician (True Magics step 4) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.second.Kaleidoscope.Transfer> PARALLEL_TRANSFER =
            CRAFTS.register("parallel_transfer", com.fatemagecraft.magic.second.Kaleidoscope.Transfer::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.second.Kaleidoscope.Observe> OBSERVATION_ROOM =
            CRAFTS.register("observation_room", com.fatemagecraft.magic.second.Kaleidoscope.Observe::new);

    // ---- Magic Blue and Aoko's magic bullets, only for the Fifth's Magician (True Magics step 5) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.fifth.MagicBlue.Snap> BULLET_SNAP =
            CRAFTS.register("bullet_snap", com.fatemagecraft.magic.fifth.MagicBlue.Snap::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.fifth.MagicBlue.Draw> BULLET_DRAW =
            CRAFTS.register("bullet_draw", com.fatemagecraft.magic.fifth.MagicBlue.Draw::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.fifth.MagicBlue.Starmine> STARMINE =
            CRAFTS.register("starmine", com.fatemagecraft.magic.fifth.MagicBlue.Starmine::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.fifth.MagicBlue.Redshift> REDSHIFT =
            CRAFTS.register("redshift", com.fatemagecraft.magic.fifth.MagicBlue.Redshift::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.fifth.MagicBlue.Retrograde> RETROGRADE_CANAL =
            CRAFTS.register("retrograde_canal", com.fatemagecraft.magic.fifth.MagicBlue.Retrograde::new);

    // ---- The First Magic's working (True Magics step 6) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.first.EtherClumpItem.Denial> DENIAL_OF_NOTHINGNESS =
            CRAFTS.register("denial_of_nothingness", com.fatemagecraft.magic.first.EtherClumpItem.Denial::new);

    // ---- The Third Magic's workings (Grail War step 15) ----
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.third.HeavensFeel.Dress> DRESS_OF_HEAVEN =
            CRAFTS.register("dress_of_heaven", com.fatemagecraft.magic.third.HeavensFeel.Dress::new);
    public static final DeferredHolder<Magecraft, com.fatemagecraft.magic.third.HeavensFeel.Soul> SOUL_MATERIALIZATION =
            CRAFTS.register("soul_materialization", com.fatemagecraft.magic.third.HeavensFeel.Soul::new);

    /** The signature craft of each elemental alignment (Sword's is Tracing, inside Projection). */
    public static java.util.Map<com.fatemagecraft.magus.Element, DeferredHolder<Magecraft, ?>> elementCrafts() {
        return java.util.Map.of(com.fatemagecraft.magus.Element.FIRE, FLAME_LANCE, com.fatemagecraft.magus.Element.WATER, TORRENT,
                com.fatemagecraft.magus.Element.EARTH, EARTHEN_BIND, com.fatemagecraft.magus.Element.WIND, GALE_STEP,
                com.fatemagecraft.magus.Element.ETHER, SPIRIT_LANTERN, com.fatemagecraft.magus.Element.HOLLOW, IMAGINARY_SHADOW);
    }

    /** The signature craft of each awakened Origin (Sword's is Tracing, inside Projection). */
    public static java.util.Map<com.fatemagecraft.magus.Origin, DeferredHolder<Magecraft, ?>> originCrafts() {
        return java.util.Map.of(com.fatemagecraft.magus.Origin.SEVERING_AND_BINDING, ORIGIN_BULLET,
                com.fatemagecraft.magus.Origin.CONSUMPTION, DEVOUR, com.fatemagecraft.magus.Origin.STAGNATION, STILLNESS,
                com.fatemagecraft.magus.Origin.NOTHINGNESS, RETURN_TO_NOTHING, com.fatemagecraft.magus.Origin.PROHIBITION, TABOO);
    }

    public static @Nullable Magecraft get(Identifier id) {
        return REGISTRY.getValue(id);
    }

    public static void register(IEventBus modBus) {
        CRAFTS.register(modBus);
    }
}
