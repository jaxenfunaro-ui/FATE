package com.fatemagecraft.eye;

import com.fatemagecraft.network.VfxPayload;
import com.fatemagecraft.registry.ModParticles;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.util.Aim;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Opening, feeding and using Mystic Eyes (TYPE-MOON wiki, "Mystic Eyes"): they "usually work like
 * Single Action spells and are activated through the use of magical energy". While open they cost
 * their rank's Od each second ({@link MysticEyeType.Rank#odPerSecond()}) and act on what the
 * wearer looks at within {@value #RANGE} blocks. Inborn eyes "can activate all on their own,
 * forcefully drawing the Od" unless Mystic Eye Killers are worn.
 */
public final class EyeService {
    private EyeService() {}

    public static final double RANGE = 16;
    /** Share of new magi born with Mystic Eyes ("extraordinarily rare"). */
    public static final float INBORN_CHANCE = 0.05f;
    /** Chance per tick that an unguarded inborn eye opens on its own (about once every five minutes). */
    public static final float MISFIRE_CHANCE = 1f / 6000f;
    public static final int MISFIRE_TICKS = 100;
    public static final float PRECOG_DODGE = 0.25f;
    public static final int PRECOG_OVERLOAD_TICKS = 600;
    public static final int DEATH_HEADACHE_TICKS = 400;
    public static final float JINX_MISS = 0.30f;
    public static final int PETRIFY_STAGES = 5;

    private static final Map<UUID, Integer> OPEN_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> MISFIRE = new ConcurrentHashMap<>();
    private static final Map<UUID, Gaze> GAZE = new ConcurrentHashMap<>();
    /** Enthralled mob → the magus it serves. */
    private static final Map<UUID, UUID> THRALLS = new ConcurrentHashMap<>();
    /** Retrocognition: where nearby creatures have been, sampled every second, for 60 s. */

    private record Gaze(int targetId, MysticEyeType eye, int ticks) {}

    // =====================================================================================
    // State
    // =====================================================================================

    public static EyeState state(Player p) {
        return p.getData(ModAttachments.EYES);
    }

    public static void setEye(Player p, ItemStack eye) {
        p.setData(ModAttachments.EYES, state(p).withEye(eye));
    }

    /** The eye the player can open: worn, and attuned to this body. */
    public static @Nullable MysticEyeType attuned(Player p) {
        ItemStack eye = state(p).eye();
        if (!(eye.getItem() instanceof MysticEyeItem item)) return null;
        return MysticEyeItem.bond(eye).isAttunedTo(p.getUUID()) ? item.type() : null;
    }

    /** The open eye, or null. */
    public static @Nullable MysticEyeType open(Player p) {
        return state(p).active() ? attuned(p) : null;
    }

    public static boolean wearsKillers(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof MysticEyeKillersItem;
    }

    public static ItemStack eyeItem(MysticEyeType type, EyeBond bond) {
        ItemStack s = new ItemStack(ModItems.MYSTIC_EYES.get(type).get());
        s.set(com.fatemagecraft.registry.ModDataComponents.EYE_BOND.get(), bond);
        return s;
    }

    // =====================================================================================
    // Birth, opening and closing
    // =====================================================================================

    /** A newly awakened magus: one in twenty is born with Mystic Eyes, weighted by rarity. */
    public static @Nullable MysticEyeType rollInborn(ServerPlayer p) {
        RandomSource r = p.getRandom();
        if (r.nextFloat() >= INBORN_CHANCE) return null;
        MysticEyeType type = weighted(r);
        setEye(p, eyeItem(type, EyeBond.NONE.attunedTo(p.getUUID())));
        return type;
    }

    public static MysticEyeType weighted(RandomSource r) {
        int total = 0;
        for (MysticEyeType t : MysticEyeType.values()) total += t.inbornWeight();
        int roll = r.nextInt(total);
        for (MysticEyeType t : MysticEyeType.values()) {
            roll -= t.inbornWeight();
            if (roll < 0) return t;
        }
        return MysticEyeType.BINDING;
    }

    public static void toggle(ServerPlayer p) {
        EyeState s = state(p);
        if (s.active()) {
            close(p, null);
            return;
        }
        MysticEyeType type = attuned(p);
        if (type == null) {
            p.sendOverlayMessage(Component.translatable(s.eye().isEmpty() ? "message.fatemagecraft.eye_none"
                    : "message.fatemagecraft.eye_not_attuned").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (wearsKillers(p)) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.eye_killers").withStyle(ChatFormatting.GRAY));
            return;
        }
        MagusData data = ModAttachments.get(p);
        if (data.od() < type.rank().odPerSecond()) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.insufficient_prana").withStyle(ChatFormatting.RED));
            return;
        }
        p.setData(ModAttachments.EYES, s.withActive(true));
        OPEN_TICKS.put(p.getUUID(), 0);
        p.level().playSound(null, p, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 1.6f);
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.eye_open", Component.translatable(type.translationKey()))
                .withColor(type.rank().color(p.level().getGameTime())));
    }

    public static void close(ServerPlayer p, @Nullable String why) {
        if (state(p).active()) p.setData(ModAttachments.EYES, state(p).withActive(false));
        OPEN_TICKS.remove(p.getUUID());
        MISFIRE.remove(p.getUUID());
        GAZE.remove(p.getUUID());
        if (why != null) p.sendOverlayMessage(Component.translatable(why).withStyle(ChatFormatting.GRAY));
    }

    public static void forget(Player p) {
        OPEN_TICKS.remove(p.getUUID());
        MISFIRE.remove(p.getUUID());
        GAZE.remove(p.getUUID());
    }

    // =====================================================================================
    // Ticking
    // =====================================================================================

    public static void tick(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) {
            if (state(p).active()) close(p, null);
            return;
        }
        EyeState s = state(p);
        MysticEyeType type = attuned(p);
        if (!s.active()) {
            // Inborn eyes open on their own when nothing holds them shut.
            if (type != null && !MysticEyeItem.bond(s.eye()).artificial() && !wearsKillers(p)
                    && p.getRandom().nextFloat() < MISFIRE_CHANCE && ModAttachments.get(p).od() > type.rank().odPerSecond()) {
                p.setData(ModAttachments.EYES, s.withActive(true));
                OPEN_TICKS.put(p.getUUID(), 0);
                MISFIRE.put(p.getUUID(), MISFIRE_TICKS);
                p.sendOverlayMessage(Component.translatable("message.fatemagecraft.eye_misfire").withStyle(ChatFormatting.RED));
            }
            return;
        }
        if (type == null) { close(p, null); return; }
        if (wearsKillers(p)) { close(p, "message.fatemagecraft.eye_killers"); return; }

        int open = OPEN_TICKS.merge(p.getUUID(), 1, Integer::sum);
        Integer misfire = MISFIRE.computeIfPresent(p.getUUID(), (k, v) -> v - 1);
        if (misfire != null && misfire <= 0) { close(p, "message.fatemagecraft.eye_settle"); return; }

        // Charged at the start of each second open (tick 1, 21, 41...): charging at the end let a
        // player blink (B, act, B within 19 ticks) and never pay.
        if (open % 20 == 1) {
            MagusData data = ModAttachments.get(p);
            float cost = type.rank().odPerSecond();
            if (type == MysticEyeType.PRECOGNITION && open > PRECOG_OVERLOAD_TICKS) cost *= 2;   // information overload
            if (data.od() < cost) { close(p, "message.fatemagecraft.eye_exhausted"); return; }
            data.setOd(data.od() - cost);
            if ((type == MysticEyeType.PRECOGNITION && open > PRECOG_OVERLOAD_TICKS)
                    || (type == MysticEyeType.DEATH_PERCEPTION && open > DEATH_HEADACHE_TICKS))
                p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, true, false, true));
        }

        ServerLevel level = p.level();
        switch (type) {
            case PRECOGNITION -> {}                          // works in EyeEvents (dodging)
            case RETROCOGNITION -> {}                        // drawn by the seer's client (EyeClient)
            case SEEING_EMOTIONS -> { if (open % 10 == 0) seeEmotions(p, level); }
            default -> gaze(p, level, type);
        }
        if (open % 20 == 0) tickThralls(p, level);
    }

    /** True if {@code viewer} is looking back at {@code at} (eye contact). */
    public static boolean looksAt(LivingEntity viewer, LivingEntity at) {
        Vec3 to = at.getEyePosition().subtract(viewer.getEyePosition()).normalize();
        return viewer.getViewVector(1f).dot(to) > 0.9;
    }

    /** Whether a gazing eye can affect this target: players need eye contact and no Killers for contact eyes. */
    public static boolean reaches(ServerPlayer caster, LivingEntity target, MysticEyeType type) {
        if (target == caster || !target.isAlive()) return false;
        if (com.fatemagecraft.magecraft.craft.Runes.RuneArmour.wards(target)) return false;   // Cú's runes counter Mystic Eyes
        // "Illusions do not work" on the Matou's worms (Zouken Matou).
        if (type == MysticEyeType.ILLUSION && target instanceof com.fatemagecraft.familiar.FamiliarEntity f && f.kind().worm()) return false;
        if (!(target instanceof Player tp)) return true;
        if (tp.isSpectator() || tp.isCreative()) return false;
        if (!caster.canHarmPlayer(tp)) return false;   // PvP off or friendly team: fire and debuffs would bypass it
        if (type.kind() != MysticEyeType.Kind.CONTACT) return true;
        return looksAt(tp, caster) && !wearsKillers(tp);
    }

    private static void gaze(ServerPlayer p, ServerLevel level, MysticEyeType type) {
        Aim.Hit hit = Aim.trace(p, RANGE);
        if (type == MysticEyeType.DEATH_PERCEPTION) return;   // works in EyeEvents (lines of death)
        if (!(hit.entity() instanceof LivingEntity target) || !reaches(p, target, type)) {
            GAZE.remove(p.getUUID());
            return;
        }
        Gaze g = GAZE.get(p.getUUID());
        int ticks = g != null && g.targetId() == target.getId() && g.eye() == type ? g.ticks() + 1 : 1;   // a new eye starts a new gaze
        GAZE.put(p.getUUID(), new Gaze(target.getId(), type, ticks));

        switch (type) {
            case CHARM -> {
                if (target instanceof Mob m) beguile(m, 200);
                if (ticks % 20 == 1)   // gap-fill: a couple of hearts rise off the charmed
                    MagicFx.puff(level, ModParticles.HEART.get(), target.position().add(0, target.getBbHeight() + 0.2, 0), 2, 0.25, 0);
            }
            case BINDING -> {
                if (ticks % 10 == 1) MagicFx.eye(VfxPayload.Kind.CHAINS, target, 0xC8D4E8, 0, 12);   // gap-fill
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 3, true, false, true));
                target.addEffect(new MobEffectInstance(ModEffects.BOUND, 10, 0, true, false, true));
            }
            case FLAME -> {
                if (ticks == 1 || (ticks > 20 && (ticks - 20) % 40 == 1))   // the sign first, then the fire
                    MagicFx.eye(VfxPayload.Kind.FLAME_SIGN, target, 0xE2364C, 0, 24);
                if (ticks >= 20 && (ticks - 20) % 40 == 0) target.igniteForSeconds(4);
            }
            case ILLUSION -> {
                if (ticks % 10 == 1)   // gap-fill: a green haze flickers about the deceived
                    MagicFx.motes(level, target.getEyePosition(), 3, 0.5, 0.01, 0x3ACF72);
                if (target instanceof Mob m) beguile(m, 160);
                else if (ticks % 100 == 1) {
                    target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false, true));
                    target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false, true));
                }
            }
            case JINX -> {
                if (ticks % 20 == 1) {   // gap-fill: a dark cloud over the jinxed, dripping
                    MagicFx.puff(level, ModParticles.JINX_CLOUD.get(), target.position().add(0, target.getBbHeight() + 0.6, 0), 4, 0.3, 0);
                    MagicFx.puff(level, ModParticles.INK_DROP.get(), target.position().add(0, target.getBbHeight() + 0.4, 0), 2, 0.25, 0);
                    target.addEffect(new MobEffectInstance(ModEffects.MISFORTUNE, 300, 0, false, false, true));
                    target.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 300, 0, false, false, true));
                }
            }
            case COMPULSION -> { if (ticks == 10 && target instanceof Mob m) compel(m, level); }
            case DISTORTION -> {
                if (ticks % 20 == 0) {
                    target.hurtServer(level, level.damageSources().indirectMagic(p, p), 2f);
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, false, true));
                    MagicFx.eye(VfxPayload.Kind.DISTORTION, target, 0, 0, 22);
                }
            }
            case ENCHANTMENT -> {
                if (target instanceof Mob m) {
                    if (ticks == 20) enthrall(m, p);
                } else {
                    target.lookAt(EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 1, true, false, true));
                }
            }
            case PETRIFICATION -> {
                // Recognition of the eyes slows the stoning: a target looking back resists at half the rate.
                int step = looksAt(target, p) ? 40 : 20;
                if (ticks % step == 0) petrify(p, level, target);
            }
            default -> {}
        }
    }

    // =====================================================================================
    // Effects
    // =====================================================================================

    public static void beguile(Mob m, int ticks) {
        m.addEffect(new MobEffectInstance(ModEffects.BEGUILED, ticks, 0, false, false, true));
        if (m.getTarget() instanceof Player) m.setTarget(null);
    }

    /** The compelled mob turns on the nearest other hostile and cannot turn back for 10 s. */
    public static boolean compel(Mob m, ServerLevel level) {
        LivingEntity victim = level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(12),
                        e -> e != m && e instanceof Enemy && e.isAlive())
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(m))).orElse(null);
        beguile(m, 200);
        if (victim == null) return false;
        m.setTarget(victim);
        return true;
    }

    public static void enthrall(Mob m, ServerPlayer owner) {
        m.addEffect(new MobEffectInstance(ModEffects.ENTHRALLED, 600, 0, false, false, true));
        m.addEffect(new MobEffectInstance(ModEffects.BEGUILED, 600, 0, false, false, true));
        m.setTarget(null);
        THRALLS.put(m.getUUID(), owner.getUUID());
        MagicFx.motes(owner.level(), m.getEyePosition(), 12, 0.4, 0.02, MysticEyeType.Rank.GOLD.color(0));
        MagicFx.eye(VfxPayload.Kind.HALO, m, 0xF2C84A, 0, 600);   // gap-fill
    }

    public static @Nullable UUID thrallOwner(LivingEntity e) {
        return e.hasEffect(ModEffects.ENTHRALLED) ? THRALLS.get(e.getUUID()) : null;
    }

    /** Thralls hunt whatever hostile is nearest their master, and keep close to them. */
    private static void tickThralls(ServerPlayer owner, ServerLevel level) {
        THRALLS.entrySet().removeIf(en -> {
            if (!en.getValue().equals(owner.getUUID())) return false;
            if (!(level.getEntity(en.getKey()) instanceof Mob m) || !m.isAlive() || !m.hasEffect(ModEffects.ENTHRALLED)) return true;
            LivingEntity foe = level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(16),
                            e -> e != m && e instanceof Enemy && e.isAlive() && thrallOwner(e) == null)
                    .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(owner))).orElse(null);
            if (foe != null) m.setTarget(foe);
            else if (m.distanceToSqr(owner) > 36) m.getNavigation().moveTo(owner, 1.2);
            return false;
        });
    }

    /** Cybele: each step stones the target further; the fifth turns it to stone. Its life flows back as Od. */
    public static void petrify(ServerPlayer p, ServerLevel level, LivingEntity target) {
        MobEffectInstance cur = target.getEffect(ModEffects.PETRIFYING);
        int stage = cur == null ? 0 : cur.getAmplifier() + 1;
        MagicFx.puff(level, ModParticles.STONE_CHIP.get(), target.position().add(0, target.getBbHeight() / 2, 0), 12, 0.35, 0.05);
        // the body stiffening into stone, stage by stage (drawn by the client's stone layer)
        MagicFx.eye(VfxPayload.Kind.STONE, target, 0, stage + 1, stage + 1 >= PETRIFY_STAGES ? 30 : 100);
        MagusData data = ModAttachments.get(p);
        data.setOd(data.od() + 1f);
        if (stage + 1 >= PETRIFY_STAGES) {
            target.removeEffect(ModEffects.PETRIFYING);
            if (target instanceof Player) {
                target.hurtServer(level, level.damageSources().indirectMagic(p, p), 8f);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 6, false, false, true));
            } else {
                target.hurtServer(level, level.damageSources().indirectMagic(p, p), Float.MAX_VALUE);
            }
            level.playSound(null, target, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 1f, 0.6f);
            return;
        }
        target.addEffect(new MobEffectInstance(ModEffects.PETRIFYING, 100, stage, false, false, true));
    }

    /** Seeing Emotions: who means the seer harm (red) and who does not (green). */
    private static void seeEmotions(ServerPlayer p, ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24), e -> e != p && e.isAlive())) {
            boolean hostile = e instanceof Mob m && m.getTarget() == p;
            MagicFx.eyeFor(p, VfxPayload.Kind.MARK, e.getId(), e.position(), hostile ? 0xE0304A : 0x3ACF72, 0, 12);
        }
    }
}
