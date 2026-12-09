package com.fatemagecraft.matou;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/**
 * The Matou (Makiri / Zolgen) magecraft of Absorption, "to bind something to one's self", and the
 * Crest Worms that carve it into the body (TYPE-MOON wiki, "Matou", "Kariya Matou", "Sakura Matou").
 *
 * <p>Canon: the worms are the Matou Magic Crest; they force magical energy and the family's crafts
 * into the body at the price of a body that breaks down ("glass cannon", Kariya had a month left),
 * they eat the host's prana and, starved, the host's flesh, and getting used to them is agony.
 * Every number below is a gap-fill.
 */
public final class Matou {
    private Matou() {}

    public static final int MAX_WORMS = 64;
    /** One forced circuit per this many worms. */
    public static final int WORMS_PER_CIRCUIT = 2;
    /** One worm in this many merges into the nerves. */
    public static final int NERVE_SHARE = 4;
    /** Prana the worms eat each second, per worm. */
    public static final float HUNGER_PER_WORM = 0.05f;
    public static final int PAIN_TICKS = 5 * 60 * 20;
    /** Most max health the worms and the decay can take away (a carrier keeps at least 3 hearts). */
    public static final int MAX_FRAILTY = 14;
    static final Identifier FRAILTY = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "crest_worm_frailty");

    public static MatouState state(Player p) { return p.getData(ModAttachments.MATOU); }

    /** Zouken "cannot use Curses" because of the Matou attribute; carrying Crest Worms bars Gandr. */
    public static boolean barsCurses(Player p) { return state(p).carrier(); }

    /**
     * Puts {@code worms} Crest Worms ({@code nerve} of them in the nerves) into {@code p}: they force
     * open circuits (awakening a non-magus), carve Shadow Tendril and the Crest Worms craft into the
     * body, and start the pain of acclimatization. They take the Magic Crest's place, so a crest
     * bearer is refused [gap-fill]. Sakura's implantation "changed her element to Water"; the old
     * alignment is overwritten [gap-fill: canon has only her case, so every carrier is Water alone].
     * Returns how many worms took.
     */
    public static int implant(ServerPlayer p, int worms, int nerve) {
        MagusData d = ModAttachments.get(p);
        MatouState s = state(p);
        if (d.crest().isPresent()) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.worms_crest_occupied").withStyle(ChatFormatting.RED), true);
            return 0;
        }
        int took = Math.min(worms, MAX_WORMS - s.crestWorms());
        if (took <= 0) return 0;
        int total = s.crestWorms() + took;
        int forced = total / WORMS_PER_CIRCUIT - s.crestWorms() / WORMS_PER_CIRCUIT;
        int before = d.circuitQuantity();
        d.setAwakened(true);
        d.setCircuitQuantity(before + forced);
        forced = d.circuitQuantity() - before;   // the circuit cap may refuse some
        p.setData(ModAttachments.MATOU, new MatouState(total, Math.min(total, s.nerveWorms() + Math.min(took, nerve)),
                s.forcedCircuits() + forced, s.carriedTicks(), PAIN_TICKS));
        d.setElements(EnumSet.of(Element.WATER));
        d.learn(ModMagecraft.SHADOW_TENDRIL.get().id());
        d.learn(ModMagecraft.CREST_WORMS.get().id());
        p.hurtServer(p.level(), p.damageSources().magic(), 2f);
        p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0, false, false, true));
        MagicFx.curse(p.level(), p.position().add(0, 1, 0), 30, 0.5, 0.03);
        p.level().playSound(null, p, SoundEvents.SILVERFISH_AMBIENT, SoundSource.PLAYERS, 1f, 0.5f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.worms_implanted", took).withStyle(ChatFormatting.DARK_PURPLE), true);
        MagusSync.sendNow(p);
        return took;
    }

    /**
     * A Baptism Rite burns out every worm but the ones merged into the nerves [gap-fill: in canon
     * Kariya's were cut off with Command Spells: that order, {@code grail.CommandSpells.Order#CUT_WORMS}, calls this
     * too]. The circuits they forced
     * go with them, in proportion. Returns how many were burnt.
     */
    public static int burnOut(ServerPlayer p) {
        MatouState s = state(p);
        int burnt = s.crestWorms() - s.nerveWorms();
        if (burnt <= 0) return 0;
        int keptCircuits = s.crestWorms() == 0 ? 0 : s.forcedCircuits() * s.nerveWorms() / s.crestWorms();
        MagusData d = ModAttachments.get(p);
        d.setCircuitQuantity(d.circuitQuantity() - (s.forcedCircuits() - keptCircuits));
        p.setData(ModAttachments.MATOU, new MatouState(s.nerveWorms(), s.nerveWorms(), keptCircuits, s.nerveWorms() > 0 ? s.carriedTicks() : 0, 0));
        p.hurtServer(p.level(), p.damageSources().magic(), 4f);
        MagicFx.curse(p.level(), p.position().add(0, 1, 0), 40, 0.6, 0.06);
        p.level().playSound(null, p, SoundEvents.SILVERFISH_DEATH, SoundSource.PLAYERS, 1f, 0.6f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.worms_burnt", burnt, s.nerveWorms()).withStyle(ChatFormatting.AQUA), true);
        MagusSync.sendNow(p);
        return burnt;
    }

    /** Max health the worms and the decay take: one point per 8 worms and one per day carried. */
    public static int frailty(MatouState s) {
        return s.carrier() ? Math.min(MAX_FRAILTY, s.crestWorms() / 8 + s.days()) : 0;
    }

    /** Once a second: the worms eat, the body decays, acclimatization hurts. */
    public static void tick(ServerPlayer p) {
        MatouState s = state(p);
        var health = p.getAttribute(Attributes.MAX_HEALTH);
        int frail = frailty(s);
        if (health != null) {
            if (frail > 0) health.addOrUpdateTransientModifier(new AttributeModifier(FRAILTY, -frail, AttributeModifier.Operation.ADD_VALUE));
            else health.removeModifier(FRAILTY);
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
        if (!s.carrier()) return;
        s = s.withCarried(s.carriedTicks() + 20);
        if (!eat(p, s.crestWorms() * HUNGER_PER_WORM) && p.tickCount % 100 == 0) {
            // starved of prana, they eat the flesh
            p.hurtServer(p.level(), p.damageSources().starve(), 1f);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.worms_starving").withStyle(ChatFormatting.DARK_RED), true);
        }
        if (s.pain() > 0) {
            s = s.withPain(Math.max(0, s.pain() - 20));
            if (p.tickCount % 60 == 0) {
                p.hurtServer(p.level(), p.damageSources().magic(), 1f);
                p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, false, false, true));
                MagicFx.curse(p.level(), p.position().add(0, 1, 0), 6, 0.3, 0.01);
            }
        }
        p.setData(ModAttachments.MATOU, s);
    }

    /** Takes {@code cost} prana from the carrier, mana first. False if there is not enough. */
    static boolean eat(ServerPlayer p, float cost) {
        if (p.hasInfiniteMaterials()) return true;
        MagusData d = ModAttachments.get(p);
        if (d.mana() + d.od() < cost) {
            d.setMana(0);
            d.setOd(0);
            return false;
        }
        float fromMana = Math.min(d.mana(), cost);
        d.setMana(d.mana() - fromMana);
        d.setOd(d.od() - (cost - fromMana));
        return true;
    }
}
