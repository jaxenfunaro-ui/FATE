package com.fatemagecraft.emiya;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Avalon, the scabbard of Excalibur, only as far as Innate Time Control needs it. TYPE-MOON wiki
 * ("Kiritsugu Emiya", "Time Manipulation"): Kiritsugu "seals it inside himself as a Conceptual
 * Weapon"; it heals injuries from enemies and the damage he does to himself, "only nullifies the
 * damage without taking away his pain", revived him seconds before his brain died, and let him use
 * Triple and Square Accel "while enduring his body breaking down and healing at an extremely high rate".
 *
 * <ul>
 *   <li>Use it to seal it in your body. It leaves the body only when you die, falling where you fell.</li>
 *   <li>The World's correction after Time Alter cannot take you below 1 health; the rest is healed
 *       at once (Regeneration II), the pain (Slowness, Weakness) stays.</li>
 *   <li>A killing blow is undone once while 40% of your Od remains, which it burns.</li>
 * </ul>
 * Gap-fills: canon Avalon runs on King Arthur's magical energy through a Servant contract; without
 * her it burns its holder's Od instead (2 Od per health mended).
 * Where it is found (very rarely, in Albion's bubbles, the tomb that leads down to the fairies)
 * is also a gap-fill. It blocks the five Magics (see MagicService); it is Artoria's summoning catalyst
 * ({@code grail.Summoning}).
 * <p><b>With its owner</b> (Holy Grail War step 16; wiki "Avalon": "as long as the sheath's original owner,
 * King Arthur, is close by, it will provide its holder with eternal youth and the ability to heal near
 * anything"; Kiritsugu and Shirou healed through Saber's magical energy): while Artoria is the holder's Servant,
 * in spirit form or materialized within {@value #KING_RANGE} blocks, it heals {@value #KING_HEAL} health a
 * second, mends the World's correction and undoes a killing blow, all without Od.
 * <p><b>Released by Artoria</b> ({@link #raise}; wiki: "Avalon: The Everdistant Utopia", EX, Barrier, range 0,
 * one person): the sheath scattered into countless pieces round its bearer cuts them off from the world; "no
 * physical interference" reaches them, "even the five True Magics". While it stands, every harm to its bearer is
 * turned away and no Magic touches them. Gap-fills: the release lasting {@value #BARRIER_TICKS} ticks, harm
 * past invulnerability (the void, {@code /kill}) still landing, Saber Alter not healing through it (canon says
 * nothing of the blackened king and the sheath), the healing's rate and reach.
 */
public final class Avalon extends Item {
    private static final String KEY = "fatemagecraft:avalon";
    public static final int REVIVE_OD_SHARE = 4;
    public static final float OD_PER_HEALTH = 2f;
    private static final int COLOR = 0xF2D675;

    public Avalon(Properties p) { super(p); }

    public static final double KING_RANGE = 32;
    public static final float KING_HEAL = 4f;
    public static final int BARRIER_TICKS = 200;
    private static final String BARRIER = "fatemagecraft:avalon_barrier";

    public static boolean sealed(LivingEntity e) { return e.getPersistentData().getBooleanOr(KEY, false); }

    /** Whether its rightful owner, Artoria, is the holder's Servant and with them. */
    public static boolean kingNear(LivingEntity e) {
        if (!(e instanceof ServerPlayer p) || !sealed(p)) return false;
        var b = com.fatemagecraft.grail.Servants.bond(p);
        if (b.kind().orElse(null) != com.fatemagecraft.grail.ServantKind.ARTORIA) return false;
        var s = com.fatemagecraft.grail.Servants.body(p);
        return s == null ? b.spirit() : s.distanceTo(p) <= KING_RANGE;
    }

    /** The Everdistant Utopia raised round {@code e} for {@code ticks}. */
    public static void raise(LivingEntity e, int ticks) {
        e.getPersistentData().putLong(BARRIER, e.level().getGameTime() + ticks);
        if (!(e.level() instanceof ServerLevel l)) return;
        var c = e.getBoundingBox().getCenter();
        MagicFx.shards(l, c, 60, 1.2, COLOR);      // the sheath scattered into countless pieces
        MagicFx.glyphs(l, c, 30, 1.4, 0x6A8AE0);   // the blue of the scabbard's fairy script
        MagicFx.shockwave(l, e.position().add(0, 0.1, 0), 3f, COLOR);
        l.playSound(null, e, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5f, 1.6f);
    }

    /** Whether the Everdistant Utopia stands round {@code e}. */
    public static boolean barrier(LivingEntity e) {
        return e.level().getGameTime() < e.getPersistentData().getLongOr(BARRIER, 0L);
    }

    /** Whether Avalon shields {@code e} from the five Magics: sealed in them, or released round them. */
    public static boolean shields(LivingEntity e) { return sealed(e) || barrier(e); }

    /** Seals Avalon in the body; false if one is already there. Public for tests. */
    public static boolean seal(ServerPlayer p) {
        if (sealed(p)) return false;
        p.getPersistentData().putBoolean(KEY, true);
        MagicFx.motes(p.level(), p.position().add(0, 1, 0), 40, 0.6, 0.05, COLOR);
        MagicFx.glyphs(p.level(), p.position().add(0, 1, 0), 16, 0.6, COLOR);
        p.level().playSound(null, p, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.4f);
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.avalon_sealed").withStyle(ChatFormatting.GOLD));
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!seal(sp)) return InteractionResult.FAIL;
        player.getItemInHand(hand).shrink(1);
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * The World's correction about to hit a body holding Avalon: returns the damage that lands (never
     * enough to kill); what it cannot take is healed, paid in Od. Without Od Avalon does nothing.
     */
    static float mend(LivingEntity e, float damage) {
        if (!(e instanceof ServerPlayer p)) return damage;
        MagusData d = ModAttachments.get(p);
        float lethal = Math.max(0, damage - (e.getHealth() - 1));
        if (kingNear(p)) return damage - lethal;   // the king's own energy mends it
        float affordable = d.od() / OD_PER_HEALTH;
        float mended = Math.min(lethal, affordable);
        d.setOd(d.od() - mended * OD_PER_HEALTH);
        e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, false, false, true));
        MagicFx.motes(p.level(), p.position().add(0, 1, 0), 12, 0.4, 0.03, COLOR);
        return damage - mended;
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        /** Seconds before the brain dies, Avalon heals the body whole, if there is Od to burn. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onDeath(LivingDeathEvent event) {
            if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || !sealed(p)) return;
            if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) { drop(p); return; }
            MagusData d = ModAttachments.get(p);
            boolean king = kingNear(p);
            float cost = king ? 0 : d.odMax() * REVIVE_OD_SHARE / 10f;
            if (d.od() >= cost) {
                d.setOd(d.od() - cost);
                event.setCanceled(true);
                p.setHealth(p.getMaxHealth() * (king ? 1f : 0.5f));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 2, false, false, true));
                MagicFx.shockwave(p.level(), p.position().add(0, 0.1, 0), 2.5f, COLOR);
                p.level().playSound(null, p, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.3f);
                p.sendOverlayMessage(Component.translatable("message.fatemagecraft.avalon_revived").withStyle(ChatFormatting.GOLD));
                return;
            }
            drop(p);
        }

        /** With its owner near, it heals its holder fast and whole. */
        @SubscribeEvent
        public static void onTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
            if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
            if (p.getHealth() >= p.getMaxHealth() || !kingNear(p)) return;
            p.heal(KING_HEAL);
            MagicFx.motes(p.level(), p.position().add(0, 1, 0), 8, 0.4, 0.03, COLOR);
        }

        /** The Everdistant Utopia: no harm reaches its bearer. */
        @SubscribeEvent
        public static void onIncoming(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
            LivingEntity e = event.getEntity();
            if (!barrier(e) || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            event.setCanceled(true);
            if (e.level() instanceof ServerLevel l) MagicFx.sparks(l, e.getBoundingBox().getCenter(), 10, 0.5, 0.5, 0.5, COLOR);
        }

        private static void drop(ServerPlayer p) {
            p.getPersistentData().remove(KEY);
            ServerLevel l = p.level();
            l.addFreshEntity(new ItemEntity(l, p.getX(), p.getY() + 0.5, p.getZ(), new ItemStack(ModItems.AVALON.get())));
        }
    }
}
