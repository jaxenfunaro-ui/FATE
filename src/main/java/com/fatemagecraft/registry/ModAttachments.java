package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusData;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class ModAttachments {
    private ModAttachments() {}

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, FateMagecraft.MOD_ID);

    /**
     * The player's Magus state. Serialized via {@link MagusData#MAP_CODEC} (persistent fields only)
     * and copied across death — the copy goes through the codec, so transient circuit state resets.
     * The Magic Crest is the exception: it is removed before the copy and dropped as an item
     * (see {@code MagusServerEvents#onDrops}).
     */
    public static final Supplier<AttachmentType<MagusData>> MAGUS = ATTACHMENTS.register("magus",
            () -> AttachmentType.builder(MagusData::new)
                    .serialize(MagusData.MAP_CODEC)
                    .copyOnDeath()
                    .build());

    /** A living animal bound as a familiar (see FamiliarBond). */
    public static final Supplier<AttachmentType<com.fatemagecraft.familiar.FamiliarBond>> FAMILIAR_BOND = ATTACHMENTS.register("familiar_bond",
            () -> AttachmentType.builder(() -> com.fatemagecraft.familiar.FamiliarBond.NONE)
                    .serialize(com.fatemagecraft.familiar.FamiliarBond.CODEC.fieldOf("bond"))
                    .build());

    /** The eye slot (Phase 8): the worn Mystic Eye, saved and kept through death; whether it is open, synced to watchers for the glow. */
    public static final Supplier<AttachmentType<com.fatemagecraft.eye.EyeState>> EYES = ATTACHMENTS.register("eyes",
            () -> AttachmentType.builder(() -> com.fatemagecraft.eye.EyeState.EMPTY)
                    .serialize(com.fatemagecraft.eye.EyeState.MAP_CODEC)
                    .copyOnDeath()
                    .sync(com.fatemagecraft.eye.EyeState.STREAM_CODEC)
                    .build());

    /** What others see of a magus's circuits (CircuitLook); not saved, kept current by MagusSync. */
    public static final Supplier<AttachmentType<com.fatemagecraft.magus.circuit.CircuitLook>> CIRCUIT_LOOK = ATTACHMENTS.register("circuit_look",
            () -> AttachmentType.builder(() -> com.fatemagecraft.magus.circuit.CircuitLook.CLOSED)
                    .sync(com.fatemagecraft.magus.circuit.CircuitLook.STREAM_CODEC)
                    .build());

    /** A player's vampirism (Phase 10), saved and kept through death: undeath is not cured by dying. */
    public static final Supplier<AttachmentType<com.fatemagecraft.church.AgencyState>> AGENCY = ATTACHMENTS.register("agency",
            () -> AttachmentType.builder(() -> com.fatemagecraft.church.AgencyState.OUTSIDE)
                    .serialize(com.fatemagecraft.church.AgencyState.MAP_CODEC)
                    .copyOnDeath()
                    .build());

    /** Michael Roa's reincarnation, kept on the overworld. */
    public static final Supplier<AttachmentType<com.fatemagecraft.vampire.RoaCycle>> ROA = ATTACHMENTS.register("roa",
            () -> AttachmentType.builder(() -> com.fatemagecraft.vampire.RoaCycle.UNBORN)
                    .serialize(com.fatemagecraft.vampire.RoaCycle.MAP_CODEC)
                    .build());

    public static final Supplier<AttachmentType<com.fatemagecraft.vampire.VampireState>> VAMPIRE = ATTACHMENTS.register("vampire",
            () -> AttachmentType.builder(() -> com.fatemagecraft.vampire.VampireState.HUMAN)
                    .serialize(com.fatemagecraft.vampire.VampireState.MAP_CODEC)
                    .copyOnDeath()
                    .sync(com.fatemagecraft.vampire.VampireState.STREAM_CODEC)
                    .build());

    /** A player's standing with the Mage's Association (Phase 11), saved and kept through death. */
    public static final Supplier<AttachmentType<com.fatemagecraft.association.AssociationState>> ASSOCIATION = ATTACHMENTS.register("association",
            () -> AttachmentType.builder(() -> com.fatemagecraft.association.AssociationState.OUTSIDER)
                    .serialize(com.fatemagecraft.association.AssociationState.MAP_CODEC)
                    .copyOnDeath()
                    .build());

    /** Every patented Magic Formula (Phase 11), held on the overworld and saved with it. */
    public static final Supplier<AttachmentType<com.fatemagecraft.association.PatentRegistry>> PATENTS = ATTACHMENTS.register("patents",
            () -> AttachmentType.builder(() -> com.fatemagecraft.association.PatentRegistry.EMPTY)
                    .serialize(com.fatemagecraft.association.PatentRegistry.MAP_CODEC)
                    .build());

    /** Where a magus came down into Albion from (Phase 11), to return them there. */
    public static final Supplier<AttachmentType<java.util.Optional<net.minecraft.core.GlobalPos>>> ALBION_RETURN = ATTACHMENTS.register("albion_return",
            () -> AttachmentType.builder(() -> java.util.Optional.<net.minecraft.core.GlobalPos>empty())
                    .serialize(net.minecraft.core.GlobalPos.CODEC.optionalFieldOf("pos"))
                    .copyOnDeath()
                    .build());
    /** On the overworld: whether Doctor Heartless has been slain (he is found once a world). */
    public static final Supplier<AttachmentType<Boolean>> HEARTLESS_SLAIN = ATTACHMENTS.register("heartless_slain",
            () -> AttachmentType.builder(() -> false)
                    .serialize(com.mojang.serialization.Codec.BOOL.fieldOf("slain"))
                    .build());
    /** On the Albion dimension: whether Magisfair, the Ancient Heart and the Observatory are built. */
    public static final Supplier<AttachmentType<Boolean>> ALBION_BUILT = ATTACHMENTS.register("albion_built",
            () -> AttachmentType.builder(() -> false)
                    .serialize(com.mojang.serialization.Codec.BOOL.fieldOf("built"))
                    .build());

    /** The Crest Worms a player carries (Phase 12), saved and kept through death: the worms live on in the body. */
    public static final Supplier<AttachmentType<com.fatemagecraft.matou.MatouState>> MATOU = ATTACHMENTS.register("matou",
            () -> AttachmentType.builder(() -> com.fatemagecraft.matou.MatouState.NONE)
                    .serialize(com.fatemagecraft.matou.MatouState.MAP_CODEC)
                    .copyOnDeath()
                    .build());

    /** A creature moved by a Matou worm (Phase 12), saved with it. */
    public static final Supplier<AttachmentType<com.fatemagecraft.matou.Puppet>> PUPPET = ATTACHMENTS.register("puppet",
            () -> AttachmentType.builder(() -> com.fatemagecraft.matou.Puppet.NONE)
                    .serialize(com.fatemagecraft.matou.Puppet.MAP_CODEC)
                    .build());

    /** A body become worms (Phase 12), saved and kept through death: the soul outlives the body. */
    public static final Supplier<AttachmentType<com.fatemagecraft.matou.WormBodyState>> WORM_BODY = ATTACHMENTS.register("worm_body",
            () -> AttachmentType.builder(() -> com.fatemagecraft.matou.WormBodyState.NONE)
                    .serialize(com.fatemagecraft.matou.WormBodyState.MAP_CODEC)
                    .copyOnDeath()
                    .build());

    /** A hero taken in by Trance Mediumship (Grail War step 11); not saved: logging out ends it. */
    public static final Supplier<AttachmentType<com.fatemagecraft.grail.TranceMediumship.State>> TRANCE = ATTACHMENTS.register("trance",
            () -> AttachmentType.builder(() -> com.fatemagecraft.grail.TranceMediumship.State.NONE).build());

    /** On the overworld: who holds each True Magic (see MagicService). */
    public static final Supplier<AttachmentType<com.fatemagecraft.magic.Magicians>> MAGICIANS = ATTACHMENTS.register("magicians",
            () -> AttachmentType.builder(() -> com.fatemagecraft.magic.Magicians.NONE)
                    .serialize(com.fatemagecraft.magic.Magicians.MAP_CODEC)
                    .build());

    /** On each level: how drenched by death each chunk's ground is (Necromancy; see DeathGround). */
    public static final Supplier<AttachmentType<com.fatemagecraft.necromancy.DeathGround>> DEATH_GROUND = ATTACHMENTS.register("death_ground",
            () -> AttachmentType.builder(() -> com.fatemagecraft.necromancy.DeathGround.EMPTY)
                    .serialize(com.fatemagecraft.necromancy.DeathGround.MAP_CODEC)
                    .build());

    /** Where the Second's Magician left from to enter the Observation Room. */
    public static final Supplier<AttachmentType<java.util.Optional<net.minecraft.core.GlobalPos>>> KALEIDO_RETURN = ATTACHMENTS.register("kaleido_return",
            () -> AttachmentType.builder(() -> java.util.Optional.<net.minecraft.core.GlobalPos>empty())
                    .serialize(net.minecraft.core.GlobalPos.CODEC.optionalFieldOf("pos"))
                    .copyOnDeath()
                    .build());

    /** On each level: the residual thoughts each death left where it fell (Necromancy; see Psychoscopy). */
    public static final Supplier<AttachmentType<com.fatemagecraft.necromancy.Psychoscopy>> RESIDUES = ATTACHMENTS.register("residues",
            () -> AttachmentType.builder(() -> com.fatemagecraft.necromancy.Psychoscopy.NONE)
                    .serialize(com.fatemagecraft.necromancy.Psychoscopy.MAP_CODEC)
                    .build());

    /** A Master's Command Spells, 0 to 3 strokes (Grail War step 1); not kept through death: a dead Master loses them. */
    public static final Supplier<AttachmentType<Integer>> COMMAND_SPELLS = ATTACHMENTS.register("command_spells",
            () -> AttachmentType.builder(() -> 0)
                    .serialize(com.mojang.serialization.Codec.INT.fieldOf("strokes"))
                    .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                    .build());
    /** On the overworld: the Command Spells the Grail took back and the Overseer keeps. */
    public static final Supplier<AttachmentType<com.fatemagecraft.grail.GrailSpells>> GRAIL_SPELLS = ATTACHMENTS.register("grail_spells",
            () -> AttachmentType.builder(() -> com.fatemagecraft.grail.GrailSpells.NONE)
                    .serialize(com.fatemagecraft.grail.GrailSpells.MAP_CODEC)
                    .build());
    /** The Holy Grail War on the overworld: its seats, centre and the Lesser Grail's count. */
    public static final Supplier<AttachmentType<com.fatemagecraft.grail.HolyGrailWar.State>> GRAIL_WAR = ATTACHMENTS.register("grail_war",
            () -> AttachmentType.builder(() -> com.fatemagecraft.grail.HolyGrailWar.State.NONE)
                    .serialize(com.fatemagecraft.grail.HolyGrailWar.State.MAP_CODEC)
                    .build());

    /** A Master's contract with a Servant (Grail War step 2); not kept through death: a dead Master's contract ends. */
    public static final Supplier<AttachmentType<com.fatemagecraft.grail.ServantBond>> SERVANT = ATTACHMENTS.register("servant",
            () -> AttachmentType.builder(() -> com.fatemagecraft.grail.ServantBond.NONE)
                    .serialize(com.fatemagecraft.grail.ServantBond.MAP_CODEC)
                    .build());

    /** A witch's sacrificial power and the curse thread round their bloodline (Witchcraft step 1); kept through death. */
    public static final Supplier<AttachmentType<com.fatemagecraft.witchcraft.Sacrifice.State>> WITCH = ATTACHMENTS.register("witch",
            () -> AttachmentType.builder(() -> com.fatemagecraft.witchcraft.Sacrifice.State.NONE)
                    .serialize(com.fatemagecraft.witchcraft.Sacrifice.State.MAP_CODEC)
                    .copyOnDeath()
                    .build());

    public static MagusData get(Player player) {
        return player.getData(MAGUS);
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
