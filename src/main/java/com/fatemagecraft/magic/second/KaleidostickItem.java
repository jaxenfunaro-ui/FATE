package com.fatemagecraft.magic.second;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.util.Aim;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.UUID;

/**
 * The Kaleidosticks, Magical Ruby and Magical Sapphire (TYPE-MOON wiki, "Kaleidostick", "Magical Ruby",
 * "Magical Sapphire"; Fate/kaleid liner PRISMA☆ILLYA): Mystic Codes Zelretch made through the Second
 * Magic, holding artificial Nature Spirits.
 * <ul>
 *   <li>The contract is "a small amount of user's blood" and "willingly grasping the handle"; the stick
 *       must consent, and "the contract can only be terminated from their side".</li>
 *   <li>Contracted, it turns its master into a Magical Girl with "unlimited amount of Magical Energy
 *       (although at a limited rate)" from parallel worlds, "similar to how the Jeweled Sword works".</li>
 *   <li>Shots "made of pure Magical Energy", A-rank barriers, Physical Protection, Regeneration,
 *       increased Strength, and flight.</li>
 *   <li>The transformation ends when the stick is parted from its master "longer than 30 seconds".</li>
 * </ul>
 * Gap-fills: the numbers; the stick always consenting to a first master; "parted" meaning out of the
 * master's inventory (the 50 metres comes with it); the barrier as a short burst of Resistance.
 * Left out: the women-only rule (the game does not know a player's sex), Class Cards (Holy Grail War),
 * Prism Trance, the gags (cellphone mode, potions, hypnosis), Zwei.
 */
public class KaleidostickItem extends Item {
    public enum Spirit {
        RUBY(0xE8336E), SAPPHIRE(0x3E7BE6);
        public final int color;
        Spirit(int color) { this.color = color; }
        String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final int PARTED_TICKS = 30 * 20;
    public static final float SHOT_DAMAGE = 6f;
    public static final int SHOT_COOLDOWN = 10;
    public static final int BARRIER_COOLDOWN = 100;
    /** The "limited rate": a share of the master's mana capacity each second. */
    public static final float MANA_RATE = 0.05f;
    private static final String PARTED = "fatemagecraft:kaleido_parted";

    public final Spirit spirit;

    public KaleidostickItem(Properties p, Spirit spirit) {
        super(p.stacksTo(1));
        this.spirit = spirit;
    }

    private void say(ServerPlayer p, String line) {
        p.sendSystemMessage(Component.translatable("message.fatemagecraft." + spirit.key() + "_" + line).withStyle(s -> s.withColor(spirit.color)));
    }

    /** Signs the contract in blood; false if the stick already has another master. Public for tests. */
    public boolean contract(ServerPlayer p, ItemStack stick) {
        UUID master = stick.get(ModDataComponents.KALEIDO_MASTER.get());
        if (master != null) return master.equals(p.getUUID());
        p.hurtServer(p.level(), p.level().damageSources().magic(), 1f);   // a small amount of blood
        stick.set(ModDataComponents.KALEIDO_MASTER.get(), p.getUUID());
        MagicFx.shockwave(p.level(), p.position().add(0, 0.1, 0), 3f, spirit.color);
        MagicFx.motes(p.level(), p.position().add(0, 1, 0), 40, 0.6, 0.05, spirit.color);
        p.level().playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 1.4f);
        say(p, "contract");
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stick = player.getItemInHand(hand);
        UUID master = stick.get(ModDataComponents.KALEIDO_MASTER.get());
        if (master == null) { contract(p, stick); return InteractionResult.SUCCESS_SERVER; }
        if (!master.equals(p.getUUID())) { say(p, "refuses"); return InteractionResult.FAIL; }
        if (player.getCooldowns().isOnCooldown(stick)) return InteractionResult.FAIL;
        if (player.isShiftKeyDown()) barrier(p, stick); else shot(p, stick);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** A shot of pure Magical Energy. Public for tests. */
    public void shot(ServerPlayer p, ItemStack stick) {
        ServerLevel level = p.level();
        Aim.Hit hit = Aim.trace(p, 32);
        MagicFx.beam(p, hit.location(), 6, spirit.color, 0.25f);
        MagicFx.motes(level, hit.location(), 12, 0.3, 0.1, spirit.color);
        level.playSound(null, p, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1f, 1.6f);
        if (hit.entity() instanceof LivingEntity target)
            target.hurtServer(level, level.damageSources().indirectMagic(p, p), SHOT_DAMAGE);
        p.getCooldowns().addCooldown(stick, SHOT_COOLDOWN);
    }

    /** An A-rank barrier pressed close round the body. */
    private void barrier(ServerPlayer p, ItemStack stick) {
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 3, false, false, true));
        MagicFx.shockwave(p.level(), p.position().add(0, 1, 0), 1.6f, spirit.color);
        p.level().playSound(null, p, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.8f);
        p.getCooldowns().addCooldown(stick, BARRIER_COOLDOWN);
    }

    /** The stick in {@code p}'s inventory that has {@code p} as master, or empty. */
    static ItemStack stickOf(Player p) {
        for (ItemStack s : p.getInventory()) {
            if (s.getItem() instanceof KaleidostickItem && p.getUUID().equals(s.get(ModDataComponents.KALEIDO_MASTER.get()))) return s;
        }
        return ItemStack.EMPTY;
    }

    /** Whether {@code p} is a Magical Girl now. */
    public static boolean transformed(Player p) { return p.getPersistentData().getIntOr(PARTED, -1) >= 0; }

    /** One tick of a master's life with (or without) the stick. Public for tests. */
    public static void tick(ServerPlayer p) {
        ItemStack stick = stickOf(p);
        int parted = p.getPersistentData().getIntOr(PARTED, -1);
        if (stick.isEmpty()) {
            if (parted < 0) return;
            if (++parted < PARTED_TICKS) { p.getPersistentData().putInt(PARTED, parted); return; }
            p.getPersistentData().remove(PARTED);
            if (!p.isCreative() && !p.isSpectator()) {
                p.getAbilities().mayfly = false;
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
            }
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.kaleido_undone").withStyle(ChatFormatting.GRAY));
            return;
        }
        Spirit spirit = ((KaleidostickItem) stick.getItem()).spirit;
        if (parted < 0) {
            MagicFx.shockwave(p.level(), p.position().add(0, 1, 0), 2.5f, spirit.color);
            MagicFx.glyphs(p.level(), p.position().add(0, 1, 0), 24, 0.7, spirit.color);
            ((KaleidostickItem) stick.getItem()).say(p, "transform");
        }
        p.getPersistentData().putInt(PARTED, 0);
        if (!p.getAbilities().mayfly) { p.getAbilities().mayfly = true; p.onUpdateAbilities(); }
        if (p.tickCount % 20 != 0 && parted >= 0) return;
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 40, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0, true, false, true));
        MagusData d = ModAttachments.get(p);
        if (d.isAwakened()) d.setMana(d.mana() + d.manaCapacity() * MANA_RATE);
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onTick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p) tick(p);
        }
    }
}
