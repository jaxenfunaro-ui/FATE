package com.fatemagecraft.eye;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * The Mystic Eyes (魔眼) a magus can hold, after the TYPE-MOON wiki's "Mystic Eyes" page.
 *
 * <p>{@link Kind#CONTACT} eyes work "upon eye contact": on a player they need that player to look
 * back, and Mystic Eye Killers stop them. {@link Kind#SIGHT} eyes act on whatever enters the
 * field of vision; {@link Kind#PASSIVE} eyes are the receptive types (Precognition, Retrocognition).
 * The inborn weight is the chance (per 100) that a magus born with Mystic Eyes has this one; 0
 * means the eye is never inborn (Lehrman jewel eyes, and the Rail Zeppelin's rarest lots).
 */
public enum MysticEyeType implements StringRepresentable {
    /** "Distorts the target's perception so they see the caster as someone of great sex appeal." */
    CHARM("charm", Rank.RED, 20, Kind.CONTACT),
    /** "Casts a suggestion spell that cripples the target upon eye contact"; the most common Noble Color. */
    BINDING("binding", Rank.NOBLE, 30, Kind.CONTACT),
    /** "Anything that enters the vision of these Mystic Eyes undergoes spontaneous combustion." */
    FLAME("flame", Rank.NOBLE, 12, Kind.SIGHT),
    /** Predictive Precognition: sees a possible future from everything in the environment. */
    PRECOGNITION("precognition", Rank.NOBLE, 10, Kind.PASSIVE),
    /** "Use eye contact to cast illusions and alter their target's perception of reality." */
    ILLUSION("illusion", Rank.NOBLE, 8, Kind.CONTACT),
    /** Jinx (凶運), localized as "Misfortune". */
    JINX("jinx", Rank.NOBLE, 8, Kind.SIGHT),
    /** "Mystic Eyes that allow one to see the past." */
    RETROCOGNITION("retrocognition", Rank.NOBLE, 6, Kind.PASSIVE),
    /** "Forcibly take control of a target's body against their will." */
    COMPULSION("compulsion", Rank.NOBLE, 4, Kind.CONTACT),
    /** Fujino Asagami's eyes: "creates an axis of revolution in a certain area of space." */
    DISTORTION("distortion", Rank.NOBLE, 1, Kind.SIGHT),
    /** The vampires' eyes, Gold-ranked in Arcueid: "take complete control of their thoughts." */
    ENCHANTMENT("enchantment", Rank.GOLD, 1, Kind.CONTACT),
    /** Yvette L. Lehrman's artificial right eye, cut from malachite: "allows her to see human emotions." */
    SEEING_EMOTIONS("seeing_emotions", Rank.NOBLE, 0, Kind.PASSIVE),
    /** Medusa's Cybele, Jewel-ranked: stones what she sees and absorbs its life force and magical energy. */
    PETRIFICATION("petrification", Rank.JEWEL, 0, Kind.SIGHT),
    /** Rainbow-ranked: sees the "lines" of death in living things and objects. */
    DEATH_PERCEPTION("death_perception", Rank.RAINBOW, 0, Kind.SIGHT);

    public static final Codec<MysticEyeType> CODEC = StringRepresentable.fromEnum(MysticEyeType::values);

    private final String name;
    private final Rank rank;
    private final int inbornWeight;
    private final Kind kind;

    MysticEyeType(String name, Rank rank, int inbornWeight, Kind kind) {
        this.name = name;
        this.rank = rank;
        this.inbornWeight = inbornWeight;
        this.kind = kind;
    }

    public Rank rank() { return rank; }
    public int inbornWeight() { return inbornWeight; }
    public Kind kind() { return kind; }
    public String translationKey() { return "mystic_eye.fatemagecraft." + name; }

    @Override
    public String getSerializedName() {
        return name;
    }

    public enum Kind { CONTACT, SIGHT, PASSIVE }

    /**
     * The Clock Tower's Noble Color ranking: "Normal Mystic Eyes shine red or green, strong ones glow
     * a luminous Gold, and Mystic Eyes that fall in the realm of Gods glimmer with multiple colors,
     * like Jewels or Rainbows." Red and Blue (Ruby and Sapphire) denote ordinary eyes. Od per second
     * while open; the reagent tier the attunement ritual needs (1 quartz or amethyst, 2 ruby or
     * sapphire, 3 diamond).
     */
    public enum Rank {
        RED("red", 1f, 0xE0304A, 1),
        NOBLE("noble", 2f, 0x3A8CE8, 2),
        GOLD("gold", 4f, 0xF2C84A, 3),
        JEWEL("jewel", 5f, 0xB06CF0, 3),
        RAINBOW("rainbow", 6f, 0xFFFFFF, 3);

        private final String name;
        private final float odPerSecond;
        private final int color;
        private final int reagentTier;

        Rank(String name, float odPerSecond, int color, int reagentTier) {
            this.name = name;
            this.odPerSecond = odPerSecond;
            this.color = color;
            this.reagentTier = reagentTier;
        }

        public float odPerSecond() { return odPerSecond; }
        public int reagentTier() { return reagentTier; }
        public String translationKey() { return "mystic_eye_rank.fatemagecraft." + name; }

        /** The glow colour; Rainbow cycles through the hues. */
        public int color(long time) {
            return this == RAINBOW ? java.awt.Color.HSBtoRGB((time % 60) / 60f, 0.7f, 1f) & 0xFFFFFF : color;
        }
    }
}
