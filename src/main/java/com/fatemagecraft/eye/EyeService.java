package com.fatemagecraft.eye;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.util.Aim;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.block.Blocks;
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
    private static final Map<UUID, Map<Integer, ArrayDeque<Vec3>>> TRAILS = new ConcurrentHashMap<>();

    private record Gaze(int targetId, int ticks) {}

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
        TRAILS.remove(p.getUUID());
        if (why != null) p.sendOverlayMessage(Component.translatable(why).withStyle(ChatFormatting.GRAY));
    }

    public static void forget(Player p) {
        OPEN_TICKS.remove(p.getUUID());
        MISFIRE.remove(p.getUUID());
        GAZE.remove(p.getUUID());
        TRAILS.remove(p.getUUID());
    }

    // =====================================================================================
    // Ticking
    // =====================================================================================

    public static void tick(ServerPlayer p) {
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

        if (open % 20 == 0) {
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
            case RETROCOGNITION -> { if (open % 20 == 0) retrocognition(p, level); }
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
        if (!(target instanceof Player tp)) return true;
        if (tp.isSpectator() || tp.isCreative()) return false;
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
        int ticks = g != null && g.targetId() == target.getId() ? g.ticks() + 1 : 1;
        GAZE.put(p.getUUID(), new Gaze(target.getId(), ticks));
        int color = type.rank().color(level.getGameTime());
        if (ticks % 5 == 0) MagicFx.sparksFor(p, target.getEyePosition(), 2, 0.2, 0.2, 0.2, color);

        switch (type) {
            case CHARM -> { if (target instanceof Mob m) beguile(m, 200); }
            case BINDING -> {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 3, true, false, true));
                target.addEffect(new MobEffectInstance(ModEffects.BOUND, 10, 0, true, false, true));
            }
            case FLAME -> {
                if (ticks >= 20 && (ticks - 20) % 40 == 0) {
                    target.igniteForSeconds(4);
                    triangles(level, target);
                }
            }
            case ILLUSION -> {
                if (target instanceof Mob m) beguile(m, 160);
                else if (ticks % 100 == 1) {
                    target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
                    target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
                }
            }
            case JINX -> {
                if (ticks % 20 == 1) {
                    target.addEffect(new MobEffectInstance(ModEffects.MISFORTUNE, 300, 0));
                    target.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 300, 0));
                }
            }
            case COMPULSION -> { if (ticks == 10 && target instanceof Mob m) compel(m, level); }
            case DISTORTION -> {
                if (ticks % 20 == 0) {
                    target.hurtServer(level, level.damageSources().indirectMagic(p, p), 2f);
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
                    spiral(level, target, color);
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
        m.addEffect(new MobEffectInstance(ModEffects.BEGUILED, ticks, 0));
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
        m.addEffect(new MobEffectInstance(ModEffects.ENTHRALLED, 600, 0));
        m.addEffect(new MobEffectInstance(ModEffects.BEGUILED, 600, 0));
        m.setTarget(null);
        THRALLS.put(m.getUUID(), owner.getUUID());
        MagicFx.motes(owner.level(), m.getEyePosition(), 12, 0.4, 0.02, MysticEyeType.Rank.GOLD.color(0));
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
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
        MagusData data = ModAttachments.get(p);
        data.setOd(data.od() + 1f);
        if (stage + 1 >= PETRIFY_STAGES) {
            target.removeEffect(ModEffects.PETRIFYING);
            if (target instanceof Player) {
                target.hurtServer(level, level.damageSources().indirectMagic(p, p), 8f);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 6));
            } else {
                target.hurtServer(level, level.damageSources().indirectMagic(p, p), Float.MAX_VALUE);
            }
            level.playSound(null, target, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 1f, 0.6f);
            return;
        }
        target.addEffect(new MobEffectInstance(ModEffects.PETRIFYING, 100, stage));
    }

    /** Yvette's ruby eye "projects a symbol of three overlapping triangles on a target before setting it aflame." */
    private static void triangles(ServerLevel level, LivingEntity t) {
        Vec3 c = t.position().add(0, t.getBbHeight() + 0.4, 0);
        DustParticleOptions dust = new DustParticleOptions(0xE2364C, 1f);
        for (int k = 0; k < 3; k++) {
            double rot = k * Math.PI * 2 / 9;
            for (int i = 0; i < 3; i++) {
                double a0 = rot + i * Math.PI * 2 / 3, a1 = rot + (i + 1) * Math.PI * 2 / 3;
                for (int s = 0; s <= 6; s++) {
                    double f = s / 6.0, a = 0.6;
                    double x = Math.cos(a0) * a * (1 - f) + Math.cos(a1) * a * f;
                    double z = Math.sin(a0) * a * (1 - f) + Math.sin(a1) * a * f;
                    level.sendParticles(dust, c.x + x, c.y, c.z + z, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    private static void spiral(ServerLevel level, LivingEntity t, int color) {
        DustParticleOptions dust = new DustParticleOptions(color, 0.8f);
        for (int i = 0; i < 16; i++) {
            double a = i * 0.8, r = 0.2 + i * 0.04;
            level.sendParticles(dust, t.getX() + Math.cos(a) * r, t.getY() + i * t.getBbHeight() / 16, t.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    /** Retrocognition: the paths nearby creatures took over the last minute, as faint trails only the seer sees. */
    private static void retrocognition(ServerPlayer p, ServerLevel level) {
        Map<Integer, ArrayDeque<Vec3>> trails = TRAILS.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        var near = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24), e -> e != p && e.isAlive());
        trails.keySet().removeIf(id -> near.stream().noneMatch(e -> e.getId() == id));
        DustParticleOptions dust = new DustParticleOptions(0x9FD8FF, 0.7f);
        for (LivingEntity e : near.stream().limit(16).toList()) {
            ArrayDeque<Vec3> q = trails.computeIfAbsent(e.getId(), k -> new ArrayDeque<>());
            q.addLast(e.position().add(0, 0.1, 0));
            while (q.size() > 60) q.removeFirst();
            for (Vec3 v : q) level.sendParticles(p, dust, false, false, v.x, v.y, v.z, 1, 0.05, 0, 0.05, 0);
        }
    }

    /** Seeing Emotions: who means the seer harm (red) and who does not (green). */
    private static void seeEmotions(ServerPlayer p, ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24), e -> e != p && e.isAlive())) {
            boolean hostile = e instanceof Mob m && m.getTarget() == p;
            DustParticleOptions dust = new DustParticleOptions(hostile ? 0xE0304A : 0x3ACF72, 1f);
            level.sendParticles(p, dust, false, false, e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 2, 0.15, 0.05, 0.15, 0);
        }
    }
}
