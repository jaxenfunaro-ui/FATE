package com.fatemagecraft.magus;

import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.EnumSet;
import java.util.List;

/**
 * Rolls a new magus's innate potential. Circuits are fixed at birth in canon — they cannot be
 * trained, only inherited or (rarely) transplanted — so this runs once, on first login.
 *
 * <p>Distributions are tuned so a "typical" magus lands around 20–30 circuits of middling quality,
 * matching the common-tier magi of the Clock Tower; 40+ circuits (Rin's 40 main circuits) is rare.
 */
public final class MagusAwakening {
    private MagusAwakening() {}

    private static final List<Element> GREAT = List.of(Element.FIRE, Element.WATER, Element.EARTH, Element.WIND, Element.ETHER);
    private static final List<Origin> AWAKENED_ORIGINS = List.of(
            Origin.SWORD, Origin.SEVERING_AND_BINDING, Origin.CONSUMPTION,
            Origin.STAGNATION, Origin.NOTHINGNESS, Origin.PROHIBITION);

    /** Forcibly awakens a dormant Origin (the Magecraft Table's ritual): one of the six at random. */
    public static Origin awakenOrigin(MagusData data, RandomSource random) {
        Origin o = AWAKENED_ORIGINS.get(random.nextInt(AWAKENED_ORIGINS.size()));
        data.setOrigin(o);
        grantStarterCrafts(data);
        return o;
    }

    public static void awaken(MagusData data, RandomSource random) {
        data.setCircuitQuantity(rollQuantity(random));
        data.setCircuitQuality(rollQuality(random));
        data.setElements(rollElements(random));
        data.setOrigin(random.nextFloat() < 0.08f ? AWAKENED_ORIGINS.get(random.nextInt(AWAKENED_ORIGINS.size())) : Origin.UNAWAKENED);
        data.setOd(data.odMax());
        data.setAwakened(true);
        grantStarterCrafts(data);
    }

    /**
     * Every magus can break a charged gem and knows the basics taught to any apprentice:
     * Reinforcement, Projection and the Gandr curse. Protective and restorative jewel crafts come
     * naturally to Earth and Water magi, and an Average One learns all of them.
     * Idempotent, so it also brings older saves up to date on login.
     */
    public static void grantStarterCrafts(MagusData data) {
        data.learn(ModMagecraft.JEWEL_BURST.getId());
        data.learn(ModMagecraft.REINFORCEMENT.getId());
        data.learn(ModMagecraft.PROJECTION.getId());
        data.learn(ModMagecraft.GANDR.getId());
        // Familiars are "orthodox" for any magus; every apprentice can bind an animal or make a jewel familiar.
        data.learn(ModMagecraft.FAMILIAR_BINDING.getId());
        data.learn(ModMagecraft.JEWEL_FAMILIAR.getId());
        if (data.hasElement(Element.EARTH) || data.hasElement(Element.ETHER) || data.isAverageOne())
            data.learn(ModMagecraft.JEWEL_BARRIER.getId());
        if (data.hasElement(Element.WATER) || data.hasElement(Element.ETHER) || data.isAverageOne())
            data.learn(ModMagecraft.JEWEL_HEALING.getId());
        // Phase 6: each element's signature craft, and an awakened Origin's own craft.
        ModMagecraft.elementCrafts().forEach((element, craft) -> {
            if (data.hasElement(element)) data.learn(craft.getId());
        });
        var originCraft = ModMagecraft.originCrafts().get(data.origin());
        if (originCraft != null) data.learn(originCraft.getId());
    }

    private static int rollQuantity(RandomSource r) {
        if (r.nextFloat() < 0.02f) return Mth.nextInt(r, 40, 80); // exceptional lineage
        return Mth.clamp((int) Math.round(24 + r.nextGaussian() * 9), MagusBalance.MIN_CIRCUITS, 39);
    }

    private static float rollQuality(RandomSource r) {
        float q = (float) (1.0 + r.nextGaussian() * 0.35);
        if (r.nextFloat() < 0.02f) q += 1.0f;
        return Mth.clamp(Math.round(q * 20f) / 20f, MagusBalance.MIN_QUALITY, MagusBalance.MAX_QUALITY);
    }

    private static EnumSet<Element> rollElements(RandomSource r) {
        float roll = r.nextFloat();
        if (roll < 0.003f) return EnumSet.copyOf(GREAT);                 // Average One
        if (roll < 0.006f) return EnumSet.of(Element.SWORD);
        if (roll < 0.008f) return EnumSet.of(Element.HOLLOW);
        EnumSet<Element> set = EnumSet.of(GREAT.get(r.nextInt(GREAT.size())));
        if (roll > 0.88f) set.add(GREAT.get(r.nextInt(GREAT.size())));  // dual element
        return set;
    }
}
