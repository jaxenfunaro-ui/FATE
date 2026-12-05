package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.util.Damage;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The thought magecraft of the Atlas Institute. TYPE-MOON wiki ("Alchemy", "Atlas"): Atlas alchemists
 * have few circuits and "make use of the human body as an arithmetic unit"; they "specialize in
 * thought partitioning and thought acceleration".
 *
 * <ul>
 *   <li><b>Thought Acceleration</b> ("the proof of an alchemist"): for {@code 10 s × mystery} the
 *       magus foresees. Projectiles coming at them show their path, and the next
 *       {@code max(1, round(mystery))} melee blows are read in advance and sidestepped.</li>
 *   <li><b>Memory Partition</b>: dividing "this one room into several". Sion uses it "to calculate
 *       the opponent's movements in battle" and "think out multiple separate ideas at once". For
 *       {@code 60 s × mystery} the magus thinks in {@link #rooms} rooms: a blow no longer breaks a
 *       chant (another room holds the formula), and each finished chant is also kept whole in a free
 *       room, to be released later with the chant key and no aria (prana is still paid). Rooms grow
 *       with practice from {@value #FIRST_ROOMS} to Sion's {@value #MAX_ROOMS}; canon's record is 8.</li>
 * </ul>
 * Gap-fills: what foresight and partition do in play, durations, counts and the growth of rooms.
 */
public final class AtlasCrafts {
    private AtlasCrafts() {}

    public static final int FIRST_ROOMS = 2, MAX_ROOMS = 7, PRACTICE_PER_ROOM = 25;
    private static final String KEY = "fatemagecraft:partition";
    private static final int COLOR = 0x9CE8FF;

    // ---- Thought Acceleration ---------------------------------------------------------------

    public static final class ThoughtAcceleration extends SignatureCraft {
        public ThoughtAcceleration() { super(null, null, 25f, 25f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            int charges = Math.max(1, Math.round(mystery));
            caster.addEffect(new MobEffectInstance(ModEffects.THOUGHT_ACCELERATION, (int) (200 * mystery), charges - 1, false, false, true));
            MagicFx.motes(level, caster.getEyePosition(), 12, 0.3, 0.04, COLOR);
            level.playSound(null, caster, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 1.8f);
            caster.sendOverlayMessage(Component.translatable("message.fatemagecraft.thought_accelerated", charges).withStyle(ChatFormatting.AQUA));
        }
    }

    /** Foreseeing: shows the paths of projectiles coming at the magus. */
    public static final class Foresight extends MobEffect {
        public Foresight() { super(MobEffectCategory.BENEFICIAL, COLOR); }

        @Override public boolean shouldApplyEffectTickThisTick(int tick, int amp) { return tick % 4 == 0; }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amp) {
            for (Projectile p : level.getEntitiesOfClass(Projectile.class, mob.getBoundingBox().inflate(16),
                    p -> p.getOwner() != mob && p.getDeltaMovement().dot(mob.position().subtract(p.position())) > 0)) {
                Vec3 from = p.position();
                MagicFx.stream(level, MagicFx.mote(COLOR), from, from.add(p.getDeltaMovement().scale(10)), 1);
            }
            return true;
        }
    }

    /** A foreseen melee blow is sidestepped: true if the hit is cancelled. Called on incoming damage. */
    public static boolean sidestep(LivingEntity victim, DamageSource source) {
        MobEffectInstance fx = victim.getEffect(ModEffects.THOUGHT_ACCELERATION);
        if (fx == null || !(source.getEntity() instanceof LivingEntity attacker) || !Damage.isMelee(source)) return false;
        Vec3 away = victim.position().subtract(attacker.position()).multiply(1, 0, 1).normalize();
        Vec3 side = new Vec3(-away.z, 0, away.x).scale(victim.getRandom().nextBoolean() ? 0.6 : -0.6);
        victim.setDeltaMovement(victim.getDeltaMovement().add(side.add(away.scale(0.2))));
        victim.needsSync = true;
        victim.syncVelocity = true;
        if (victim.level() instanceof ServerLevel sl) MagicFx.motes(sl, victim.position().add(0, 1, 0), 8, 0.3, 0.05, COLOR);
        victim.level().playSound(null, victim, SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.8f, 1.6f);
        int left = fx.getAmplifier();
        victim.removeEffect(ModEffects.THOUGHT_ACCELERATION);
        if (left > 0) victim.addEffect(new MobEffectInstance(ModEffects.THOUGHT_ACCELERATION, fx.getDuration(), left - 1, false, false, true));
        return true;
    }

    // ---- Memory Partition ---------------------------------------------------------------------

    public static final class MemoryPartition extends SignatureCraft {
        public MemoryPartition() { super(null, null, 20f, 30f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            held(caster).clear();
            caster.addEffect(new MobEffectInstance(ModEffects.MEMORY_PARTITION, (int) (1200 * mystery), 0, false, false, true));
            MagicFx.motes(level, caster.getEyePosition(), 16, 0.4, 0.04, COLOR);
            level.playSound(null, caster, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.6f);
            caster.sendOverlayMessage(Component.translatable("message.fatemagecraft.partitioned", rooms(caster)).withStyle(ChatFormatting.AQUA));
        }
    }

    private static CompoundTag tag(ServerPlayer p) {
        CompoundTag data = p.getPersistentData();
        if (!data.contains(KEY)) data.put(KEY, new CompoundTag());
        return data.getCompoundOrEmpty(KEY);
    }

    private static ListTag held(ServerPlayer p) {
        CompoundTag t = tag(p);
        if (!t.contains("held")) t.put("held", new ListTag());
        return t.getListOrEmpty("held");
    }

    public static boolean partitioned(LivingEntity e) { return e.hasEffect(ModEffects.MEMORY_PARTITION); }

    /** How many rooms the magus's mind divides into. */
    public static int rooms(ServerPlayer p) {
        return Math.min(MAX_ROOMS, FIRST_ROOMS + tag(p).getIntOr("practice", 0) / PRACTICE_PER_ROOM);
    }

    /** Practice toward the next room; for tests. */
    public static void practise(ServerPlayer p, int times) {
        CompoundTag t = tag(p);
        t.putInt("practice", t.getIntOr("practice", 0) + times);
    }

    /** Formulas waiting in rooms. */
    public static int heldCount(ServerPlayer p) { return partitioned(p) ? held(p).size() : 0; }

    /** After a chant completes: keeps the formula whole in a free room (the first room is the one thinking). */
    public static void keep(ServerPlayer p, Identifier craft, AriaTier tier) {
        if (!partitioned(p) || craft.equals(ModMagecraft.MEMORY_PARTITION.getId())) return;
        ListTag list = held(p);
        if (list.size() >= rooms(p) - 1) return;
        list.add(StringTag.valueOf(craft + "|" + tier.name()));
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.partition_kept", list.size(), rooms(p) - 1).withStyle(ChatFormatting.AQUA));
    }

    /** The oldest formula kept in a room, taken out; null if none (or the partition has closed). */
    public static @Nullable Held release(ServerPlayer p) {
        ListTag list = held(p);
        if (!partitioned(p)) { list.clear(); return null; }
        if (list.isEmpty()) return null;
        String[] s = list.getStringOr(0, "").split("\\|");
        list.remove(0);
        practise(p, 1);
        Identifier id = Identifier.tryParse(s[0]);
        return id == null || s.length < 2 ? null : new Held(id, AriaTier.valueOf(s[1]));
    }

    public record Held(Identifier craft, AriaTier tier) {}

}
