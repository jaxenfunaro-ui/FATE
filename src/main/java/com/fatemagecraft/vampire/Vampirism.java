package com.fatemagecraft.vampire;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.eye.EyeBond;
import com.fatemagecraft.eye.EyeService;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModTags;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.MoonPhase;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * A player as a vampire (TYPE-MOON wiki, "Dead Apostle" and "Dead Apostle/Remake").
 * <ul>
 *   <li><b>Turning</b>: killed by a Dead Apostle, a magus with enough circuits ("high physical
 *       potential and the capacity of their soul is excellent") rises as a Rank III Undead bound to
 *       it; anyone else's corpse rises as the Dead. Or a magus turns themself by ritual, as Nrvnqsr
 *       Chaos did by magecraft, and has no sire.</li>
 *   <li><b>Blood</b>: the body degenerates without it. Sneak-use the living with an empty hand to
 *       drink; "the blood of animals is a viable alternative" to human blood, which serves best.</li>
 *   <li><b>The climb</b>: III Undead, IV Nightkin, V Nightmare by blood drunk; VI Dead Apostle only
 *       once free of the sire ("a vampire can only become a full-fledged Dead Apostle after breaking
 *       free from the control of their parent vampire"), which here means killing it.</li>
 *   <li><b>Powers</b>: strength and speed by rank; the Curse of Restoration, tied to the moon and
 *       paid in blood; at Rank VI the Mystic Eyes of Enchantment and the Dead raised from villagers
 *       drunk dry.</li>
 *   <li><b>Weaknesses</b>: sunlight (a Nightkin or Nightmare "may become anemic under the sunlight";
 *       the rest burn), Sacraments, and the Executors.</li>
 * </ul>
 * Every number here is a gap-fill.
 */
public final class Vampirism {
    private Vampirism() {}

    public static final int UNDEAD = 3, NIGHTKIN = 4, NIGHTMARE = 5, DEAD_APOSTLE = 6;
    public static final float MAX_BLOOD = 100f;
    /** Blood lost each second to the body's degeneration. */
    public static final float THIRST = 0.05f;
    public static final float ANIMAL_BLOOD = 6f, HUMAN_BLOOD = 15f, BITE_DAMAGE = 4f;
    /** Blood drunk in all to reach Nightkin, Nightmare, and (once free) Dead Apostle. */
    public static final float[] CLIMB = {60f, 180f, 360f};
    /** Circuits a magus needs for body and soul to survive a vampire's blood. */
    public static final int POTENTIAL = 20;
    private static final Identifier MODIFIER = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "vampire");

    public static VampireState state(Player p) { return p.getData(ModAttachments.VAMPIRE); }
    public static boolean isVampire(Player p) { return state(p).rank() > 0; }

    /** Dead Apostles and their kind, mob or player: what Sacraments are made to destroy. */
    public static boolean isVampiric(LivingEntity e) {
        return e.is(ModTags.VAMPIRIC) || (e instanceof Player p && isVampire(p));
    }

    public static void turn(ServerPlayer p, int rank, @Nullable UUID sire) {
        p.setData(ModAttachments.VAMPIRE, new VampireState(rank, MAX_BLOOD / 2, 0, Optional.ofNullable(sire), false));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.vampire_turned", rankName(rank)).withStyle(ChatFormatting.DARK_RED));
        strengthen(p);
        gifts(p);
    }

    public static Component rankName(int rank) {
        return Component.translatable("vampire.fatemagecraft.rank_" + rank);
    }

    /** One second of a vampire's existence. */
    public static void second(ServerPlayer p) {
        VampireState s = state(p);
        if (s.rank() == 0 || !p.isAlive() || p.getAbilities().invulnerable) return;   // creative and spectator
        ServerLevel level = p.level();
        float blood = s.blood() - THIRST;
        if (blood <= 0) {
            // "If they don't [drink], they begin to break down."
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1, false, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, false, false, true));
            if (p.tickCount % 100 < 20) p.hurtServer(level, level.damageSources().starve(), 1f);
        } else if (s.rank() >= UNDEAD && p.getHealth() < p.getMaxHealth() && !p.hasEffect(ModEffects.PURIFIED)) {
            float back = Math.min(Math.min(restoration(s.rank(), moon(p)), p.getMaxHealth() - p.getHealth()), blood);
            p.heal(back);
            blood -= back;
        }
        p.setData(ModAttachments.VAMPIRE, s.withBlood(blood));
        if (inSunlight(p)) {
            if (s.rank() == NIGHTKIN || s.rank() == NIGHTMARE) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, false, true));
            else p.igniteForSeconds(3);
        }
        strengthen(p);
    }

    /** Health the Curse of Restoration winds back each second. */
    public static float restoration(int rank, MoonPhase phase) {
        return 2f * rank / DEAD_APOSTLE * DeadApostle.moonFactor(phase);
    }

    private static MoonPhase moon(Player p) {
        return p.level().environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, p.position());
    }

    /** The same test the sun makes of the undead, with a helmet as shade. */
    public static boolean inSunlight(Player p) {
        return p.level().environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, p.position())
                && p.getLightLevelDependentMagicValue() > 0.5f && !p.isInWaterOrRain()
                && p.level().canSeeSky(p.blockPosition().above()) && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
    }

    /** Strength and speed by rank: abilities "beyond human limitations". */
    public static void strengthen(Player p) {
        int rank = state(p).rank();
        var damage = p.getAttribute(Attributes.ATTACK_DAMAGE);
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        damage.removeModifier(MODIFIER);
        speed.removeModifier(MODIFIER);
        if (rank == 0) return;
        damage.addTransientModifier(new AttributeModifier(MODIFIER, rank * 0.75, AttributeModifier.Operation.ADD_VALUE));
        speed.addTransientModifier(new AttributeModifier(MODIFIER, rank * 0.03, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /**
     * Drinks from {@code prey} (sneak-use, empty hand). Returns false when there is nothing to drink:
     * the undead have no living blood.
     */
    public static boolean drink(ServerPlayer p, LivingEntity prey) {
        VampireState s = state(p);
        if (s.rank() == 0 || !p.isAlive() || !prey.isAlive() || prey.is(EntityTypeTags.UNDEAD) || isVampiric(prey)
                || prey instanceof net.minecraft.world.entity.decoration.ArmorStand) return false;
        ServerLevel level = p.level();
        boolean human = prey instanceof AbstractVillager || prey instanceof Player;
        float gained = human ? HUMAN_BLOOD : ANIMAL_BLOOD;
        // Blood only from a bite that lands: not through PvP protection, creative, Taboo or the
        // prey's invulnerability frames (which also paces repeated bites to vanilla's 10 ticks).
        if (!prey.hurtServer(level, level.damageSources().playerAttack(p), BITE_DAMAGE)) return false;
        level.playSound(null, p, SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.8f, 0.7f);
        MagicFx.motes(level, prey.getEyePosition(), 8, 0.2, 0.02, 0x8A0F1E);
        // A villager drunk dry by a full Dead Apostle rises as its Dead.
        if (!prey.isAlive() && prey instanceof AbstractVillager && s.rank() >= DEAD_APOSTLE) {
            TheDead dead = ModEntities.THE_DEAD.get().create(level, EntitySpawnReason.CONVERSION);
            if (dead != null) {
                dead.snapTo(prey.getX(), prey.getY(), prey.getZ(), prey.getYRot(), 0);
                dead.setSire(p.getUUID());
                level.addFreshEntity(dead);
            }
        }
        p.setData(ModAttachments.VAMPIRE, s.withBlood(s.blood() + gained).withDrunk(s.drunk() + gained));
        climb(p);
        return true;
    }

    /** Rises a rank when enough blood has been drunk; the last step waits for freedom from the sire. */
    public static void climb(ServerPlayer p) {
        VampireState s = state(p);
        int rank = s.rank();
        while (rank >= UNDEAD && rank < DEAD_APOSTLE && s.drunk() >= CLIMB[rank - UNDEAD]
                && (rank + 1 < DEAD_APOSTLE || s.sire().isEmpty())) rank++;
        if (rank == s.rank()) return;
        p.setData(ModAttachments.VAMPIRE, s.withRank(rank));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.vampire_rank", rankName(rank)).withStyle(ChatFormatting.DARK_RED));
        strengthen(p);
        gifts(p);
    }

    /** A full Dead Apostle's eyes: "most Dead Apostles possess the Mystic Eyes of Enchantment". Given once. */
    private static void gifts(ServerPlayer p) {
        VampireState s = state(p);
        if (s.rank() < DEAD_APOSTLE || s.eyed()) return;
        net.minecraft.world.item.ItemStack eye = EyeService.eyeItem(MysticEyeType.ENCHANTMENT, EyeBond.NONE.attunedTo(p.getUUID()));
        if (!p.getInventory().add(eye)) p.spawnAtLocation(p.level(), eye);
        p.setData(ModAttachments.VAMPIRE, s.withEyes());
    }

    /** The sire is dead: the child is its own master, and may finish the climb. */
    public static void free(ServerPlayer p) {
        VampireState s = state(p);
        if (s.sire().isEmpty()) return;
        p.setData(ModAttachments.VAMPIRE, s.freed());
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.vampire_freed").withStyle(ChatFormatting.DARK_RED));
        climb(p);
    }

    /** What a Dead Apostle's kill makes of a player: an Undead if body and soul can bear the blood, else the Dead. */
    public static void killedBy(ServerPlayer p, DeadApostle apostle) {
        if (isVampire(p)) return;
        MagusData d = ModAttachments.get(p);
        if (d.isAwakened() && d.circuitQuantity() >= POTENTIAL) turn(p, UNDEAD, apostle.getUUID());
        else apostle.raiseDead(p.level(), p);
    }
}
