package com.fatemagecraft.magus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Per-player thaumaturgical state, stored as a NeoForge Data Attachment on the player.
 *
 * <p><b>Persistent</b> (saved to disk, copied on death): awakened flag, Magic Circuits, elements,
 * Origin, Magic Crest, Od, and held Mana.
 * <br><b>Transient</b> (synced to the owning client, never saved): circuit activation, heat,
 * ambient Mana density, and Aria progress. These reset on login/respawn — nobody wakes up with their
 * circuits still open.
 *
 * <p>Mutable by design (attachments are mutated in place); every mutator marks the data dirty so
 * {@link com.fatemagecraft.network.MagusSync} knows to push a snapshot to the client.
 */
public final class MagusData {

    // ---- persistent ----
    private boolean awakened;
    private int circuitQuantity = MagusBalance.MIN_CIRCUITS;
    private float circuitQuality = 1.0f;
    private final EnumSet<Element> elements = EnumSet.noneOf(Element.class);
    private Origin origin = Origin.UNAWAKENED;
    private @Nullable MagicCrest crest;
    private float od;
    private float mana;
    private final LinkedHashSet<Identifier> knownCrafts = new LinkedHashSet<>();
    private @Nullable Identifier selectedCraft;
    private AriaTier selectedAria = AriaTier.SINGLE_LINE;
    /** Lineage this magus is heir to ("" for none); grafting your own family's crest rejects less. */
    private String bloodline = "";
    /** The Workshop core this magus has claimed (server only, not synced). */
    private net.minecraft.core.@Nullable GlobalPos workshop;
    /** Game time the Magic Crest last kept this magus alive (Long.MIN_VALUE: never). */
    private long lastPreservation = Long.MIN_VALUE;
    /** Ticks of grimoire study per craft; kept between sessions, cleared once the craft is learnt. */
    private final java.util.LinkedHashMap<Identifier, Integer> studyProgress = new java.util.LinkedHashMap<>();

    // ---- transient ----
    private boolean circuitsActive;
    private float circuitHeat;
    private int activeTicks;
    private float ambientMana;
    private AriaTier ariaTier = AriaTier.NONE;
    private int ariaProgress;
    private int ariaRequired;
    private @Nullable Identifier chantCraft;
    private int chantTicks;
    private int gandrShots;
    private float gandrMystery;

    private boolean dirty = true;

    public MagusData() {
        this.od = odMax();
    }

    // =====================================================================================
    // Serialization
    // =====================================================================================

    /** Disk codec: persistent fields only. */
    public static final MapCodec<MagusData> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("awakened", false).forGetter(d -> d.awakened),
            Codec.intRange(MagusBalance.MIN_CIRCUITS, MagusBalance.MAX_CIRCUITS)
                    .optionalFieldOf("circuit_quantity", MagusBalance.MIN_CIRCUITS).forGetter(d -> d.circuitQuantity),
            Codec.floatRange(MagusBalance.MIN_QUALITY, MagusBalance.MAX_QUALITY)
                    .optionalFieldOf("circuit_quality", 1.0f).forGetter(d -> d.circuitQuality),
            Element.CODEC.listOf().optionalFieldOf("elements", List.of()).forGetter(d -> List.copyOf(d.elements)),
            Origin.CODEC.optionalFieldOf("origin", Origin.UNAWAKENED).forGetter(d -> d.origin),
            MagicCrest.CODEC.optionalFieldOf("magic_crest").forGetter(d -> Optional.ofNullable(d.crest)),
            Codec.FLOAT.optionalFieldOf("od", -1f).forGetter(d -> d.od),
            Codec.FLOAT.optionalFieldOf("mana", 0f).forGetter(d -> d.mana),
            Identifier.CODEC.listOf().optionalFieldOf("known_crafts", List.of()).forGetter(d -> List.copyOf(d.knownCrafts)),
            Identifier.CODEC.optionalFieldOf("selected_craft").forGetter(d -> Optional.ofNullable(d.selectedCraft)),
            AriaTier.CODEC.optionalFieldOf("selected_aria", AriaTier.SINGLE_LINE).forGetter(d -> d.selectedAria),
            Codec.STRING.optionalFieldOf("bloodline", "").forGetter(d -> d.bloodline),
            Codec.LONG.optionalFieldOf("last_preservation", Long.MIN_VALUE).forGetter(d -> d.lastPreservation),
            Codec.unboundedMap(Identifier.CODEC, Codec.INT).optionalFieldOf("study_progress", java.util.Map.of())
                    .forGetter(d -> java.util.Map.copyOf(d.studyProgress)),
            net.minecraft.core.GlobalPos.CODEC.optionalFieldOf("workshop").forGetter(d -> Optional.ofNullable(d.workshop))
    ).apply(i, MagusData::fromDisk));

    private static MagusData fromDisk(boolean awakened, int quantity, float quality, List<Element> elements,
                                      Origin origin, Optional<MagicCrest> crest, float od, float mana,
                                      List<Identifier> known, Optional<Identifier> selected, AriaTier aria,
                                      String bloodline, long lastPreservation, java.util.Map<Identifier, Integer> study,
                                      Optional<net.minecraft.core.GlobalPos> workshop) {
        MagusData d = new MagusData();
        d.awakened = awakened;
        d.circuitQuantity = quantity;
        d.circuitQuality = quality;
        d.elements.addAll(elements);
        d.origin = origin;
        d.crest = crest.orElse(null);
        d.od = od < 0 ? d.odMax() : Mth.clamp(od, 0, d.odMax());
        d.mana = Mth.clamp(mana, 0, d.manaCapacity());
        d.knownCrafts.addAll(known);
        d.selectedCraft = selected.orElse(null);
        d.setSelectedAria(aria);
        d.bloodline = bloodline;
        d.lastPreservation = lastPreservation;
        d.studyProgress.putAll(study);
        d.workshop = workshop.orElse(null);
        return d;
    }

    /** Network codec: full snapshot, transient fields included, for the owning client's HUD. */
    public static final StreamCodec<RegistryFriendlyByteBuf, MagusData> STREAM_CODEC = StreamCodec.of(
            (buf, d) -> {
                buf.writeBoolean(d.awakened);
                buf.writeVarInt(d.circuitQuantity);
                buf.writeFloat(d.circuitQuality);
                Element.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, List.copyOf(d.elements));
                Origin.STREAM_CODEC.encode(buf, d.origin);
                ByteBufCodecs.optional(MagicCrest.STREAM_CODEC).encode(buf, Optional.ofNullable(d.crest));
                buf.writeFloat(d.od);
                buf.writeFloat(d.mana);
                buf.writeBoolean(d.circuitsActive);
                buf.writeFloat(d.circuitHeat);
                buf.writeFloat(d.ambientMana);
                AriaTier.STREAM_CODEC.encode(buf, d.ariaTier);
                buf.writeVarInt(d.ariaProgress);
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, List.copyOf(d.knownCrafts));
                ByteBufCodecs.optional(Identifier.STREAM_CODEC).encode(buf, Optional.ofNullable(d.selectedCraft));
                AriaTier.STREAM_CODEC.encode(buf, d.selectedAria);
                ByteBufCodecs.optional(Identifier.STREAM_CODEC).encode(buf, Optional.ofNullable(d.chantCraft));
                buf.writeVarInt(d.ariaRequired);
                buf.writeUtf(d.bloodline);
                buf.writeVarInt(d.studyProgress.size());
                d.studyProgress.forEach((id, t) -> { Identifier.STREAM_CODEC.encode(buf, id); buf.writeVarInt(t); });
            },
            buf -> {
                MagusData d = new MagusData();
                d.awakened = buf.readBoolean();
                d.circuitQuantity = buf.readVarInt();
                d.circuitQuality = buf.readFloat();
                d.elements.addAll(Element.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf));
                d.origin = Origin.STREAM_CODEC.decode(buf);
                d.crest = ByteBufCodecs.optional(MagicCrest.STREAM_CODEC).decode(buf).orElse(null);
                d.od = buf.readFloat();
                d.mana = buf.readFloat();
                d.circuitsActive = buf.readBoolean();
                d.circuitHeat = buf.readFloat();
                d.ambientMana = buf.readFloat();
                d.ariaTier = AriaTier.STREAM_CODEC.decode(buf);
                d.ariaProgress = buf.readVarInt();
                d.knownCrafts.addAll(Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf));
                d.selectedCraft = ByteBufCodecs.optional(Identifier.STREAM_CODEC).decode(buf).orElse(null);
                d.selectedAria = AriaTier.STREAM_CODEC.decode(buf);
                d.chantCraft = ByteBufCodecs.optional(Identifier.STREAM_CODEC).decode(buf).orElse(null);
                d.ariaRequired = buf.readVarInt();
                d.bloodline = buf.readUtf();
                int n = buf.readVarInt();
                for (int k = 0; k < n; k++) d.studyProgress.put(Identifier.STREAM_CODEC.decode(buf), buf.readVarInt());
                return d;
            });

    /** Overwrites this instance with {@code other}. Used by the client when a sync arrives. */
    public void copyFrom(MagusData other) {
        awakened = other.awakened;
        circuitQuantity = other.circuitQuantity;
        circuitQuality = other.circuitQuality;
        elements.clear();
        elements.addAll(other.elements);
        origin = other.origin;
        crest = other.crest;
        od = other.od;
        mana = other.mana;
        circuitsActive = other.circuitsActive;
        circuitHeat = other.circuitHeat;
        activeTicks = other.activeTicks;
        ambientMana = other.ambientMana;
        ariaTier = other.ariaTier;
        ariaProgress = other.ariaProgress;
        knownCrafts.clear();
        knownCrafts.addAll(other.knownCrafts);
        selectedCraft = other.selectedCraft;
        selectedAria = other.selectedAria;
        chantCraft = other.chantCraft;
        ariaRequired = other.ariaRequired;
        chantTicks = other.chantTicks;
        bloodline = other.bloodline;
        lastPreservation = other.lastPreservation;
        studyProgress.clear();
        studyProgress.putAll(other.studyProgress);
        if (other.workshop != null) workshop = other.workshop;
        dirty = true;
    }

    // =====================================================================================
    // Derived stats
    // =====================================================================================

    /** Od capacity scales with circuit count: more circuits, more life-force they can refine. */
    public float odMax() {
        return MagusBalance.OD_BASE + circuitQuantity * MagusBalance.OD_PER_CIRCUIT;
    }

    public float odFraction() {
        return od / odMax();
    }

    /** Greater Source Mana the open circuits can hold at once. */
    public float manaCapacity() {
        return circuitQuantity * MagusBalance.MANA_CAPACITY_PER_CIRCUIT;
    }

    /** Maximum prana one action may push through the circuits before overdraw (and heat) occurs. */
    public float outputCap() {
        return circuitQuantity * MagusBalance.OUTPUT_PER_CIRCUIT;
    }

    /** Base Mystery multiplier from circuit quality; Aria multiplies further. */
    public float mysteryMultiplier() {
        return circuitQuality;
    }

    public boolean hasElement(Element e) {
        return elements.contains(e);
    }

    /** 五大元素使い: holds all five Great Elements. */
    public boolean isAverageOne() {
        for (Element e : Element.values()) {
            if (e.isGreatElement() && !elements.contains(e)) return false;
        }
        return true;
    }

    /** Sword alignment <i>or</i> Sword Origin unlocks Tracing in place of plain Projection. */
    public boolean canTrace() {
        return origin == Origin.SWORD || elements.contains(Element.SWORD);
    }

    public boolean isOverheating() {
        return circuitHeat >= MagusBalance.HEAT_OVERHEAT;
    }

    // =====================================================================================
    // Accessors / mutators
    // =====================================================================================

    public boolean isAwakened() { return awakened; }
    public void setAwakened(boolean v) { awakened = v; markDirty(); }

    public int circuitQuantity() { return circuitQuantity; }
    public void setCircuitQuantity(int v) {
        float frac = odFraction();
        circuitQuantity = Mth.clamp(v, MagusBalance.MIN_CIRCUITS, MagusBalance.MAX_CIRCUITS);
        od = frac * odMax();
        mana = Math.min(mana, manaCapacity());
        markDirty();
    }

    public float circuitQuality() { return circuitQuality; }
    public void setCircuitQuality(float v) {
        circuitQuality = Mth.clamp(v, MagusBalance.MIN_QUALITY, MagusBalance.MAX_QUALITY);
        markDirty();
    }

    public Set<Element> elements() { return Collections.unmodifiableSet(elements); }
    public void setElements(Set<Element> v) { elements.clear(); elements.addAll(v); markDirty(); }
    public void addElement(Element e) { if (elements.add(e)) markDirty(); }
    public void removeElement(Element e) { if (elements.remove(e)) markDirty(); }

    public Origin origin() { return origin; }
    public void setOrigin(Origin v) { origin = v; markDirty(); }

    public Optional<MagicCrest> crest() { return Optional.ofNullable(crest); }
    public void setCrest(@Nullable MagicCrest v) { crest = v; markDirty(); }

    public float od() { return od; }
    public void setOd(float v) {
        float clamped = Mth.clamp(v, 0, odMax());
        if (clamped != od) { od = clamped; markDirty(); }
    }

    public float mana() { return mana; }
    public void setMana(float v) {
        float clamped = Mth.clamp(v, 0, manaCapacity());
        if (clamped != mana) { mana = clamped; markDirty(); }
    }

    /** Crafts this magus has learnt, in learning order. Gates what can be inscribed into gems. */
    public Set<Identifier> knownCrafts() { return Collections.unmodifiableSet(knownCrafts); }
    public boolean knows(Identifier craft) { return knownCrafts.contains(craft); }
    public void learn(Identifier craft) { if (knownCrafts.add(craft)) markDirty(); }
    public void forget(Identifier craft) { if (knownCrafts.remove(craft)) markDirty(); }

    /** Known personally, or recorded in the grafted Magic Crest (which can be cast without learning it). */
    public boolean canCast(Identifier craft) {
        return knownCrafts.contains(craft) || (crest != null && crest.stores(craft));
    }

    /** Everything this magus can cast: learnt crafts first, then crest-only ones. */
    public List<Identifier> castableCrafts() {
        List<Identifier> out = new ArrayList<>(knownCrafts);
        if (crest != null) for (Identifier id : crest.storedCrafts()) if (!out.contains(id)) out.add(id);
        return out;
    }

    public Optional<net.minecraft.core.GlobalPos> workshop() { return Optional.ofNullable(workshop); }
    public void setWorkshop(net.minecraft.core.@Nullable GlobalPos pos) { workshop = pos; markDirty(); }

    public String bloodline() { return bloodline; }
    public void setBloodline(String v) { bloodline = v == null ? "" : v; markDirty(); }

    public long lastPreservation() { return lastPreservation; }
    public void setLastPreservation(long t) { lastPreservation = t; markDirty(); }

    public int studyProgress(Identifier craft) { return studyProgress.getOrDefault(craft, 0); }
    public void setStudyProgress(Identifier craft, int ticks) {
        if (ticks <= 0) studyProgress.remove(craft); else studyProgress.put(craft, ticks);
        markDirty();
    }

    public boolean circuitsActive() { return circuitsActive; }
    public void setCircuitsActive(boolean v) {
        if (v != circuitsActive) { circuitsActive = v; activeTicks = 0; markDirty(); }
    }

    public float circuitHeat() { return circuitHeat; }
    public void setCircuitHeat(float v) {
        float clamped = Mth.clamp(v, 0, MagusBalance.HEAT_MAX);
        if (clamped != circuitHeat) { circuitHeat = clamped; markDirty(); }
    }

    public int activeTicks() { return activeTicks; }
    public void incrementActiveTicks() { activeTicks++; }

    public float ambientMana() { return ambientMana; }
    public void setAmbientMana(float v) {
        if (Math.abs(v - ambientMana) > 1e-3f) { ambientMana = v; markDirty(); }
    }

    /** Craft the chant key sings; empty means "first chantable craft known". */
    public Optional<Identifier> selectedCraft() { return Optional.ofNullable(selectedCraft); }
    public void setSelectedCraft(@Nullable Identifier v) { selectedCraft = v; markDirty(); }

    /** Chant length the next chant uses. Never {@link AriaTier#NONE}. */
    public AriaTier selectedAria() { return selectedAria; }
    public void setSelectedAria(AriaTier v) {
        selectedAria = v == AriaTier.NONE ? AriaTier.SINGLE_ACTION : v;
        markDirty();
    }

    public AriaTier ariaTier() { return ariaTier; }
    public int ariaProgress() { return ariaProgress; }
    /** Segments the current chant needs: the tier's count less any Magic Crest reduction. */
    public int ariaRequired() { return ariaRequired > 0 ? ariaRequired : ariaTier.count(); }
    public boolean isChanting() { return ariaTier != AriaTier.NONE; }
    public Optional<Identifier> chantCraft() { return Optional.ofNullable(chantCraft); }

    /** Begins singing {@code craft}; it fires once {@code required} segments are complete. */
    public void startChant(Identifier craft, AriaTier tier, int required) {
        chantCraft = craft;
        ariaTier = tier;
        ariaProgress = 0;
        ariaRequired = Mth.clamp(required, 1, Math.max(1, tier.count()));
        chantTicks = 0;
        markDirty();
    }

    /** Advances the chant clock by one tick and returns the ticks sung so far. */
    public int tickChant() { return ++chantTicks; }

    /** Sets the chant currently being sung; {@code progress} is the number of segments completed. */
    public void setAria(AriaTier tier, int progress) {
        ariaTier = tier;
        ariaProgress = Mth.clamp(progress, 0, tier == AriaTier.NONE ? 0 : ariaRequired());
        markDirty();
    }
    public void clearAria() {
        chantCraft = null;
        ariaRequired = 0;
        chantTicks = 0;
        setAria(AriaTier.NONE, 0);
    }

    // ---- Gandr machine gun: shots still queued after the cast (server-only, not synced) ----
    public int gandrShots() { return gandrShots; }
    public float gandrMystery() { return gandrMystery; }
    public void queueGandr(int shots, float mystery) { gandrShots = shots; gandrMystery = mystery; }
    public void consumeGandrShot() { if (gandrShots > 0) gandrShots--; }

    /** Resets everything that should not survive a death or a relog. */
    public void resetTransient() {
        circuitsActive = false;
        circuitHeat = 0;
        activeTicks = 0;
        ariaTier = AriaTier.NONE;
        ariaProgress = 0;
        ariaRequired = 0;
        chantCraft = null;
        chantTicks = 0;
        gandrShots = 0;
        markDirty();
    }

    public void markDirty() { dirty = true; }
    public boolean consumeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }

    @Override
    public String toString() {
        List<String> els = new ArrayList<>();
        elements.forEach(e -> els.add(e.getSerializedName()));
        return "MagusData[circuits=%d q=%.2f elements=%s origin=%s crest=%s od=%.1f/%.1f mana=%.1f active=%s heat=%.1f]"
                .formatted(circuitQuantity, circuitQuality, els, origin.getSerializedName(),
                        crest == null ? "none" : crest.lineage() + "#" + crest.tier(),
                        od, odMax(), mana, circuitsActive, circuitHeat) + " crafts=" + knownCrafts;
    }
}
