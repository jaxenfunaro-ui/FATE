package com.fatemagecraft.matou;

import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vampire.Vampirism;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;

import java.util.Comparator;
import java.util.Optional;

/**
 * The body of worms (TYPE-MOON wiki, "Zouken Matou"): Zouken replaced his body with worms. Struck
 * down, the body scatters into Blood Worms and reforms by devouring a living person; his soul lives
 * in a small main-body worm he keeps hidden, and destroying it kills him; the soul decays all the
 * same; the Blood Worms hate sunlight; and the Church does not count him a vampire.
 *
 * <p>Gap-fills: a carrier already full of Crest Worms (64) who goes into the pit again, or works the
 * self-made ritual again, becomes worms and is given the main-body worm to hide (a block). Until it is
 * set down a fatal blow kills as usual. Scattered, the player is unseen and powerless until they come
 * within reach of a living creature (no boss, none of their own puppets) and devour it. The soul
 * decays a stage a day; from {@value #ROT_DAYS} days on it brings fits of sickness. Sunlight burns
 * the worms. Nothing here touches vampirism, so Executors and the Agency leave a worm body be.
 */
public final class WormBody {
    private WormBody() {}

    public static final double DEVOUR_REACH = 2.5;
    public static final int ROT_DAYS = 3;
    public static final float SUN_DAMAGE = 2f;

    public static WormBodyState state(net.minecraft.world.entity.player.Player p) { return p.getData(ModAttachments.WORM_BODY); }

    private static void set(ServerPlayer p, WormBodyState s) { p.setData(ModAttachments.WORM_BODY, s); }

    /** A full carrier's body becomes worms; they are handed the main-body worm to hide. False if not ready. */
    public static boolean become(ServerPlayer p) {
        if (state(p).active() || Matou.state(p).crestWorms() < Matou.MAX_WORMS) return false;
        set(p, new WormBodyState(true, Optional.empty(), false, 0));
        p.getInventory().placeItemBackInInventory(new ItemStack(ModItems.SOUL_WORM.get()), net.minecraft.util.Prediction.SERVER_ONLY);
        MagicFx.curse(p.level(), p.position().add(0, 1, 0), 60, 0.6, 0.05);
        p.level().playSound(null, p, SoundEvents.SILVERFISH_AMBIENT, SoundSource.PLAYERS, 1f, 0.3f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.worm_body_become").withStyle(ChatFormatting.DARK_PURPLE));
        return true;
    }

    /** The main-body worm set down at {@code at}: the soul now lives there. */
    public static void hideSoul(ServerPlayer p, GlobalPos at) {
        set(p, state(p).withSoul(Optional.of(at)));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.soul_hidden").withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    public static void takeSoul(ServerPlayer p) { set(p, state(p).withSoul(Optional.empty())); }

    /** A fatal blow: if the soul is hidden and whole, the body scatters instead of dying. */
    public static boolean onFatal(ServerPlayer p, DamageSource source) {
        WormBodyState s = state(p);
        if (!s.active() || s.soul().isEmpty() || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        p.setHealth(1f);
        if (!s.scattered()) {
            set(p, s.withScattered(true));
            MagicFx.curse(p.level(), p.position().add(0, 1, 0), 50, 0.8, 0.08);
            MagicFx.motes(p.level(), p.position().add(0, 0.5, 0), 30, 0.8, 0.06, BLOOD);
            p.level().playSound(null, p, SoundEvents.SILVERFISH_DEATH, SoundSource.PLAYERS, 1f, 0.5f);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.worm_body_scattered").withStyle(ChatFormatting.DARK_RED));
        }
        scatteredEffects(p);
        return true;
    }

    public static final int BLOOD = 0x6A0E1A;

    private static void scatteredEffects(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 9, false, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 3, false, false, true));
    }

    /** Once a second. */
    public static void tick(ServerPlayer p) {
        WormBodyState s = state(p);
        if (!s.active()) return;
        if (soulDestroyed(p, s)) { die(p); return; }
        s = s.withSoulTicks(s.soulTicks() + 20);
        set(p, s);
        ServerLevel level = p.level();
        if (Vampirism.inSunlight(p) && p.tickCount % 40 == 0) {
            p.hurtServer(level, level.damageSources().onFire(), SUN_DAMAGE);
            MagicFx.curse(level, p.position().add(0, 1, 0), 8, 0.4, 0.02);
        }
        if (s.decay() >= ROT_DAYS && p.tickCount % 600 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0, false, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400, 0, false, false, true));
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.soul_decays").withStyle(ChatFormatting.DARK_GRAY), true);
        }
        if (s.scattered()) {
            scatteredEffects(p);
            MagicFx.motes(level, p.position().add(0, 0.3, 0), 6, 0.5, 0.02, BLOOD);
            devour(p);
        }
    }

    /** Scattered: devours the nearest living creature within reach and reforms. Returns what it ate, or null. */
    public static @org.jspecify.annotations.Nullable LivingEntity devour(ServerPlayer p) {
        ServerLevel level = p.level();
        LivingEntity prey = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(DEVOUR_REACH),
                        e -> e instanceof Mob && e.isAlive() && !e.is(Tags.EntityTypes.BOSSES) && !Puppets.isPuppetOf(e, p))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
        if (prey == null) return null;
        prey.hurtServer(level, level.damageSources().indirectMagic(p, p), Float.MAX_VALUE);
        set(p, state(p).withScattered(false));
        p.removeEffect(MobEffects.INVISIBILITY);
        p.removeEffect(MobEffects.WEAKNESS);
        p.removeEffect(MobEffects.RESISTANCE);
        p.setHealth(p.getMaxHealth());
        MagicFx.curse(level, prey.position().add(0, prey.getBbHeight() * 0.5, 0), 40, 0.5, 0.05);
        level.playSound(null, p, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 1f, 0.5f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.worm_body_reformed").withStyle(ChatFormatting.DARK_PURPLE), true);
        return prey;
    }

    private static boolean soulDestroyed(ServerPlayer p, WormBodyState s) {
        if (s.soul().isEmpty()) return false;
        GlobalPos at = s.soul().get();
        ServerLevel level = p.level().getServer().getLevel(at.dimension());
        return level != null && level.isLoaded(at.pos()) && !level.getBlockState(at.pos()).is(ModBlocks.SOUL_WORM.get());
    }

    /** The main-body worm is gone: the soul with it. */
    public static void die(ServerPlayer p) {
        set(p, WormBodyState.NONE);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.soul_destroyed").withStyle(ChatFormatting.DARK_RED));
        p.kill(p.level());
    }
}
