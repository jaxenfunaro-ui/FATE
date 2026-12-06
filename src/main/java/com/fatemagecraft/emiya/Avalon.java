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
 * Gap-fills: canon Avalon runs on King Arthur's magical energy through a Servant contract; the
 * mod has no Holy Grail War, so here it burns its holder's Od instead (2 Od per health mended).
 * Where it is found (very rarely, in Albion's bubbles, the tomb that leads down to the fairies)
 * is also a gap-fill. It blocks the five Magics (see MagicService). Left out: the Noble Phantasm, the summoning catalyst.
 */
public final class Avalon extends Item {
    private static final String KEY = "fatemagecraft:avalon";
    public static final int REVIVE_OD_SHARE = 4;
    public static final float OD_PER_HEALTH = 2f;
    private static final int COLOR = 0xF2D675;

    public Avalon(Properties p) { super(p); }

    public static boolean sealed(LivingEntity e) { return e.getPersistentData().getBooleanOr(KEY, false); }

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
            float cost = d.odMax() * REVIVE_OD_SHARE / 10f;
            if (d.od() >= cost) {
                d.setOd(d.od() - cost);
                event.setCanceled(true);
                p.setHealth(p.getMaxHealth() * 0.5f);
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 2, false, false, true));
                MagicFx.shockwave(p.level(), p.position().add(0, 0.1, 0), 2.5f, COLOR);
                p.level().playSound(null, p, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.3f);
                p.sendOverlayMessage(Component.translatable("message.fatemagecraft.avalon_revived").withStyle(ChatFormatting.GOLD));
                return;
            }
            drop(p);
        }

        private static void drop(ServerPlayer p) {
            p.getPersistentData().remove(KEY);
            ServerLevel l = p.level();
            l.addFreshEntity(new ItemEntity(l, p.getX(), p.getY() + 0.5, p.getZ(), new ItemStack(ModItems.AVALON.get())));
        }
    }
}
