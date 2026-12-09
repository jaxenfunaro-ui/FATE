package com.fatemagecraft.necromancy;

import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Psychoscopy (TYPE-MOON wiki, "Necromancy"): calling down the dead is summoning their "residual
 * thoughts", and Psychoscopy plays back "the thoughts or 'residual memories' of what once existed in a
 * place". "There is nothing they cling onto better than a dead body. The thoughts left behind in a corpse
 * form a never-ending loop of the moment immediately before death; over time, these thoughts and emotions
 * disappear, but the more violent the death, the more powerful those remaining senses become." "To be able
 * to erase all traces of a spirit, one would have to be a fellow necromancer."
 *
 * <p>Every death leaves a {@link Residue} where it fell, a player's too. {@link Read} replays the ones near
 * the caster: the body's shape in pale light, a trail from where its killer stood, and the moment itself
 * (its death message, and how long ago). {@link Erase} wipes them away. Gap-fills: how long a residue
 * lasts ({@link #lifetime}), the reach, the replay's look, and that synchronizing with a human being's
 * violent death leaves a weak reader reeling.
 *
 * @param residues the residual thoughts in a level, oldest first
 */
public record Psychoscopy(List<Residue> residues) {
    public static final Psychoscopy NONE = new Psychoscopy(List.of());
    public static final int KEEP = 256;
    public static final double REACH = 8;
    public static final int COLOR = 0xA8C8E8;

    /** One death's residual thoughts. */
    public record Residue(Vec3 pos, float height, long at, String moment, boolean violent, boolean human, Optional<Vec3> killer) {
        public static final Codec<Residue> CODEC = RecordCodecBuilder.create(i -> i.group(
                Vec3.CODEC.fieldOf("pos").forGetter(Residue::pos),
                Codec.FLOAT.fieldOf("height").forGetter(Residue::height),
                Codec.LONG.fieldOf("at").forGetter(Residue::at),
                Codec.STRING.fieldOf("moment").forGetter(Residue::moment),
                Codec.BOOL.fieldOf("violent").forGetter(Residue::violent),
                Codec.BOOL.fieldOf("human").forGetter(Residue::human),
                Vec3.CODEC.optionalFieldOf("killer").forGetter(Residue::killer)
        ).apply(i, Residue::new));

        public boolean faded(long now) { return now - at > lifetime(violent, human); }
    }

    public static final MapCodec<Psychoscopy> MAP_CODEC = Residue.CODEC.listOf().fieldOf("residues").xmap(Psychoscopy::new, Psychoscopy::residues);

    /** A quiet death lingers a day; a violent one three times as long, a human being's twice again. */
    public static long lifetime(boolean violent, boolean human) { return 24000L * (violent ? 3 : 1) * (human ? 2 : 1); }

    /** A death leaves its residual thoughts where it fell (called on every death, from DeathGround). */
    public static void leave(ServerLevel level, LivingEntity dead, DamageSource src) {
        long now = level.getGameTime();
        List<Residue> l = new ArrayList<>();
        for (Residue r : level.getData(ModAttachments.RESIDUES).residues) if (!r.faded(now)) l.add(r);
        Vec3 killer = src.getEntity() != null ? src.getEntity().position() : src.getSourcePosition();
        l.add(new Residue(dead.position(), dead.getBbHeight(), now, src.getLocalizedDeathMessage(dead).getString(),
                DeathGround.violent(src), DeathGround.human(dead), Optional.ofNullable(killer)));
        if (l.size() > KEEP) l = l.subList(l.size() - KEEP, l.size());
        level.setData(ModAttachments.RESIDUES, new Psychoscopy(List.copyOf(l)));
    }

    /** The residues within reach of {@code at} that have not faded, oldest first. */
    public static List<Residue> near(ServerLevel level, Vec3 at) {
        long now = level.getGameTime();
        return level.getData(ModAttachments.RESIDUES).residues.stream()
                .filter(r -> !r.faded(now) && r.pos.distanceToSqr(at) <= REACH * REACH).toList();
    }

    /** Wipes away the residues within reach of {@code at}; returns how many. */
    public static int erase(ServerLevel level, Vec3 at) {
        List<Residue> all = level.getData(ModAttachments.RESIDUES).residues;
        List<Residue> keep = all.stream().filter(r -> r.pos.distanceToSqr(at) > REACH * REACH).toList();
        level.setData(ModAttachments.RESIDUES, new Psychoscopy(keep));
        return all.size() - keep.size();
    }

    private static Component ago(long ticks) {
        return ticks < 24000 ? Component.translatable("message.fatemagecraft.psychoscopy_minutes", Math.max(1, ticks / 1200))
                : Component.translatable("message.fatemagecraft.psychoscopy_days", ticks / 24000);
    }

    /** The moment replayed where it happened: the body's shape in pale light, a trail from its killer. */
    private static void replay(ServerLevel level, Residue r) {
        for (int i = 0; i < 6; i++)
            MagicFx.motes(level, r.pos.add(0, r.height * (i + 0.5) / 6, 0), 3, 0.15, 0.0, COLOR);
        MagicFx.puff(level, net.minecraft.core.particles.ParticleTypes.SOUL, r.pos.add(0, r.height * 0.5, 0), r.violent ? 10 : 4, 0.2, 0.01);
        r.killer.ifPresent(k -> MagicFx.stream(level, MagicFx.mote(0xC85A5A), k.add(0, 1, 0), r.pos.add(0, r.height * 0.6, 0), 1));
    }

    public static final class Read extends SignatureCraft {
        public Read() { super(null, null, 8f, 8f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            List<Residue> found = near(level, caster.position());
            if (found.isEmpty()) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.psychoscopy_none").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            long now = level.getGameTime();
            boolean reeling = false;
            for (Residue r : found) {
                replay(level, r);
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.psychoscopy_moment", r.moment, ago(now - r.at))
                        .withStyle(r.violent ? ChatFormatting.DARK_RED : ChatFormatting.GRAY));
                reeling |= r.violent && r.human;
            }
            level.playSound(null, caster.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1f, 0.7f);
            // synchronizing with a murder without blocking one's own senses: a weak reader reels
            if (reeling && mystery < 1.5f) caster.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false, true));
        }
    }

    public static final class Erase extends SignatureCraft {
        public Erase() { super(null, null, 12f, 12f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            int n = erase(level, caster.position());
            MagicFx.shockwave(level, caster.position().add(0, 0.05, 0), (float) REACH, 0x5A6A7A);
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.psychoscopy_erased", n).withStyle(ChatFormatting.GRAY), true);
        }
    }
}
