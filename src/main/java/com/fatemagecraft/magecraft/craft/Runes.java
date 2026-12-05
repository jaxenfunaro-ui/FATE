package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.association.Admission;
import com.fatemagecraft.association.Enrollment;
import com.fatemagecraft.association.Patents;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Comparator;

/**
 * Rune Magecraft (TYPE-MOON wiki, "Runes"): a system from Scandinavia, made by Odin. "Once engraved
 * they make the meaning of the letters a reality by carving a powerful seal into the target like a
 * Curse." Bazett carves them "so efficiently that use in the middle of combat is possible", so a
 * rune is carved in at most one verse ({@link #maxAria()}). Touko Aozaki recovered "the 24 Runes of
 * the Futhark" and "the rights to [them] were sold throughout the Clock Tower": an Association member
 * buys the {@link #RIGHTS_PRICE Futhark rights} from a clerk and learns every Futhark rune.
 *
 * <ul>
 *   <li>{@link Ansuz}: "heat・flame attacks", Caster Cú's specialty, which "was able to completely burn
 *       down the Einzbern Castle": a burst of flame where the caster looks.</li>
 *   <li>{@link Sowilo}: carved on a foe, "the target would be bathed in flames, ignoring any internal
 *       resistance spells". Carved into the air with no foe in sight, its meaning "Sun" scatters "the
 *       lingering shadows and darkness of one's magecraft" round the caster.</li>
 *   <li>{@link Kenaz}: "used by Bazett to enhance her sight": night sight, and creatures near her shown.</li>
 *   <li>{@link Berkanan}: "used by Cú Chulainn for tracking purposes. It uses stones as material
 *       components": a stone carved with it marks a creature, seen through walls.</li>
 *   <li>{@link Eihwaz}: Bazett hardens her gloves with it: bare-handed blows strike harder.</li>
 * </ul>
 * Runes the wiki names only by what they do:
 * <ul>
 *   <li>{@link LegRune}: "speed enhancing Rune that Bazett inscribes into both of her legs".</li>
 *   <li>{@link LookAway}: "a 'look-away' Rune making even someone as striking as Touko Aozaki go
 *       unnoticed": creatures cannot fix their attention on the caster until she strikes.</li>
 *   <li>{@link HeelWard}: "Runes that Bazett inscribes with the heel of her shoes on the floor to stop a
 *       potential attack": the next blow is stopped.</li>
 *   <li>{@link IceThorns}: "a Rune that creates Thorns of Ice" to entrap someone.</li>
 *   <li>{@link HealingRune}: "a Healing Rune used by Bazett".</li>
 *   <li>{@link Resurrection}: Bazett's Rune of Resurrection, "Noble Phantasm-class magecraft": carved
 *       beforehand, it raises the bearer "as soon as her heart stops, while simultaneously healing her".
 *       Not part of the Futhark rights; found only in ancient grimoires.</li>
 * </ul>
 * Gap-fills: what each rune does in play, the costs, durations and damage, the rights' price, which
 * runes the rights teach.
 */
public final class Runes {
    private Runes() {}

    public static final int RIGHTS_PRICE = 16;
    public static final int RUNE_COLOR = 0xFF9A3C;
    private static final String RIGHTS_KEY = "fatemagecraft:futhark_rights";

    /** A carved rune: quick (one verse at most), not elemental. */
    public abstract static class RuneCraft extends SignatureCraft {
        protected RuneCraft(float cost, Target target) { super(null, null, cost, cost, target); }

        @Override public AriaTier maxAria() { return AriaTier.SINGLE_LINE; }

        /** The rune's mark, drawn where it is carved. */
        protected static void carve(ServerLevel level, Vec3 at) {
            MagicFx.glyphs(level, at, 8, 0.25, RUNE_COLOR);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.5f, 1.8f);
        }
    }

    /** The Futhark runes the rights teach. */
    public static List<Identifier> futhark() {
        return List.of(ModMagecraft.ANSUZ.getId(), ModMagecraft.SOWILO.getId(), ModMagecraft.KENAZ.getId(),
                ModMagecraft.BERKANAN.getId(), ModMagecraft.EIHWAZ.getId(), ModMagecraft.LEG_RUNE.getId(),
                ModMagecraft.LOOK_AWAY.getId(), ModMagecraft.HEEL_WARD.getId(), ModMagecraft.ICE_THORNS.getId(),
                ModMagecraft.HEALING_RUNE.getId());
    }

    public static boolean hasRights(ServerPlayer p) { return p.getPersistentData().getBooleanOr(RIGHTS_KEY, false); }

    /** Buys Touko's Futhark rights from a clerk: every Futhark rune is learnt. */
    public static boolean buyRights(ServerPlayer p) {
        String fail = !Admission.state(p).member() ? "message.fatemagecraft.enroll_not_member"
                : !Enrollment.nearClerk(p) ? "message.fatemagecraft.enroll_no_clerk"
                : hasRights(p) ? "message.fatemagecraft.futhark_owned"
                : !p.hasInfiniteMaterials() && Patents.count(p) < RIGHTS_PRICE ? "message.fatemagecraft.futhark_price" : null;
        if (fail != null) {
            p.sendSystemMessage(Component.translatable(fail, RIGHTS_PRICE).withStyle(ChatFormatting.RED));
            return false;
        }
        if (!p.hasInfiniteMaterials()) Patents.pay(p, RIGHTS_PRICE);
        p.getPersistentData().putBoolean(RIGHTS_KEY, true);
        MagusData d = ModAttachments.get(p);
        futhark().forEach(d::learn);
        MagusSync.sendNow(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 1f, 1f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.futhark_bought").withStyle(ChatFormatting.GOLD));
        return true;
    }

    // ---- the runes ----------------------------------------------------------------------------

    public static final class Ansuz extends RuneCraft {
        public Ansuz() { super(14f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            Vec3 at = aimEnd(caster, 24);
            carve(level, caster.getEyePosition().add(caster.getViewVector(1f)));
            double r = 2 + mystery * 0.5;
            MagicFx.sparks(level, at, 40, r * 0.5, 0.6, r * 0.5, 0xFF6A1E);
            MagicFx.shockwave(level, at, (float) r, 0xFF8A2A);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1f, 0.8f);
            DamageSource src = level.damageSources().indirectMagic(caster, caster);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), e -> e != caster && e.isAlive())) {
                e.hurtServer(level, src, 4f * mystery);
                e.igniteForSeconds(4);
            }
        }
    }

    public static final class Sowilo extends RuneCraft {
        public static final double SUN_RADIUS = 8;

        public Sowilo() { super(12f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            LivingEntity target = aimed(caster, 16);
            if (target != null) {
                carve(level, target.getBoundingBox().getCenter());
                target.addEffect(new MobEffectInstance(ModEffects.SOWILO, (int) (80 * mystery), Math.max(0, Math.round(mystery) - 1), false, true, true), caster);
                target.igniteForSeconds(Math.max(1, (int) (4 * mystery)));
                return;
            }
            // no foe in sight: the Sun scatters the darkness of magecraft round the caster
            carve(level, caster.position().add(0, 2.2, 0));
            MagicFx.shockwave(level, caster.position().add(0, 0.2, 0), (float) SUN_RADIUS, 0xFFE38A);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(SUN_RADIUS), LivingEntity::isAlive))
                dispelDarkness(e);
        }

        static final List<Holder<MobEffect>> DARKNESS = List.of(ModEffects.SHADOW_PINNED, ModEffects.MISFORTUNE, MobEffects.DARKNESS, MobEffects.BLINDNESS);

        public static void dispelDarkness(LivingEntity e) {
            for (Holder<MobEffect> h : DARKNESS) e.removeEffect(h);
        }
    }

    /** The Sun rune's flames: fire that ignores fire resistance, so it wounds as magic. */
    public static final class SowiloBurn extends MobEffect {
        public SowiloBurn() { super(MobEffectCategory.HARMFUL, 0xFFB03A); }

        @Override public boolean shouldApplyEffectTickThisTick(int tick, int amp) { return tick % 20 == 0; }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amp) {
            mob.hurtServer(level, level.damageSources().magic(), 1.5f * (amp + 1));
            mob.setRemainingFireTicks(Math.max(mob.getRemainingFireTicks(), 25));
            MagicFx.sparks(level, mob.getBoundingBox().getCenter(), 6, 0.3, 0.5, 0.3, 0xFF8A2A);
            return true;
        }
    }

    public static final class Kenaz extends RuneCraft {
        public static final double SIGHT = 24;

        public Kenaz() { super(8f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            carve(level, caster.getEyePosition());
            caster.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, (int) (600 * mystery), 0, false, false, true));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(SIGHT), e -> e != caster && e.isAlive()))
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) (200 * mystery), 0, false, false, false));
        }
    }

    public static final class Berkanan extends RuneCraft {
        public static final double RANGE = 48;

        public Berkanan() { super(8f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!caster.hasInfiniteMaterials() && !com.fatemagecraft.familiar.FamiliarCrafts.consume(caster, s -> s.is(ItemTags.STONE_CRAFTING_MATERIALS), 1)) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.berkanan_stone").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            LivingEntity target = aimed(caster, RANGE);
            if (target == null) target = level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(RANGE), e -> e instanceof Enemy && e.isAlive())
                    .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(caster))).orElse(null);
            if (target == null) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.berkanan_nothing").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            mark(caster, target, mystery);
        }

        /** The stone finds its mark: the creature glows through walls while the rune lasts. */
        public static void mark(ServerPlayer caster, LivingEntity target, float mystery) {
            ServerLevel level = caster.level();
            MagicFx.stream(level, MagicFx.mote(RUNE_COLOR), caster.getEyePosition(), target.getBoundingBox().getCenter(), 2);
            carve(level, target.getBoundingBox().getCenter());
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) (1200 * mystery), 0, false, false, false));
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.berkanan_marked", target.getDisplayName(),
                    (int) Math.sqrt(target.distanceToSqr(caster))).withStyle(ChatFormatting.GOLD), true);
        }
    }

    public static final class Eihwaz extends RuneCraft {
        public static final float BLOW = 3f;

        public Eihwaz() { super(8f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            carve(level, caster.position().add(0, 1, 0));
            caster.addEffect(new MobEffectInstance(ModEffects.EIHWAZ, (int) (1200 * mystery), Math.max(0, Math.round(mystery) - 1), false, false, true));
        }

        /** Extra damage a bare-handed blow does under Eihwaz. Called on incoming damage. */
        public static float hardened(@Nullable LivingEntity attacker) {
            if (attacker == null || !attacker.getMainHandItem().isEmpty()) return 0f;
            MobEffectInstance fx = attacker.getEffect(ModEffects.EIHWAZ);
            return fx == null ? 0f : BLOW * (fx.getAmplifier() + 1);
        }
    }

    // ---- runes named by what they do --------------------------------------------------------

    public static final class LegRune extends RuneCraft {
        public LegRune() { super(8f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            carve(level, caster.position().add(0, 0.4, 0));
            caster.addEffect(new MobEffectInstance(MobEffects.SPEED, (int) (600 * mystery), Math.max(1, Math.round(mystery)), false, false, true));
        }
    }

    public static final class LookAway extends RuneCraft {
        public LookAway() { super(10f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            carve(level, caster.position().add(0, 1, 0));
            caster.addEffect(new MobEffectInstance(ModEffects.LOOK_AWAY, (int) (600 * mystery), 0, false, false, true));
            for (net.minecraft.world.entity.Mob m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, caster.getBoundingBox().inflate(32), m -> m.getTarget() == caster))
                m.setTarget(null);
        }

        /** Whether a creature fails to notice this target. */
        public static boolean unnoticed(LivingEntity target) { return target.hasEffect(ModEffects.LOOK_AWAY); }

        /** Striking someone draws every eye: the rune breaks. */
        public static void struck(@Nullable LivingEntity attacker) {
            if (attacker != null) attacker.removeEffect(ModEffects.LOOK_AWAY);
        }
    }

    public static final class HeelWard extends RuneCraft {
        public HeelWard() { super(10f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            carve(level, caster.position().add(0, 0.1, 0));
            MagicFx.shockwave(level, caster.position().add(0, 0.05, 0), 1.2f, RUNE_COLOR);
            caster.addEffect(new MobEffectInstance(ModEffects.HEEL_WARD, (int) (400 * mystery), 0, false, false, true));
        }

        /** The ward stops one blow a creature aims at the bearer, and is spent. */
        public static boolean stops(LivingEntity victim, DamageSource src) {
            if (src.getEntity() == null || !victim.hasEffect(ModEffects.HEEL_WARD)) return false;
            victim.removeEffect(ModEffects.HEEL_WARD);
            if (victim.level() instanceof ServerLevel level) {
                MagicFx.shockwave(level, victim.position().add(0, 0.05, 0), 1.5f, RUNE_COLOR);
                level.playSound(null, victim.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1f, 1.2f);
            }
            return true;
        }
    }

    public static final class IceThorns extends RuneCraft {
        public static final int ICE_COLOR = 0xBEEBFF;

        public IceThorns() { super(12f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            LivingEntity target = aimed(caster, 16);
            if (target == null) return;
            Vec3 at = target.position();
            carve(level, at.add(0, 0.1, 0));
            MagicFx.shards(level, at.add(0, 0.5, 0), 30, 0.25, ICE_COLOR);
            MagicFx.shockwave(level, at.add(0, 0.05, 0), 1.5f, ICE_COLOR);
            level.playSound(null, target.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1f, 0.7f);
            int ticks = (int) (60 * mystery);
            target.addEffect(new MobEffectInstance(ModEffects.BOUND, ticks, 0, false, true, true), caster);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 5, false, true, true), caster);
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), target.getTicksRequiredToFreeze() + ticks));
            target.hurtServer(level, level.damageSources().indirectMagic(caster, caster), 3f * mystery);
        }
    }

    public static final class HealingRune extends RuneCraft {
        public HealingRune() { super(12f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            carve(level, caster.position().add(0, 1, 0));
            MagicFx.motes(level, caster.position().add(0, 1, 0), 16, 0.4, 0.03, RUNE_COLOR);
            caster.heal(6f * mystery);
        }
    }

    public static final class Resurrection extends RuneCraft {
        private static final String KEY = "fatemagecraft:resurrection_rune";

        public Resurrection() { super(60f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            carve(level, caster.position().add(0, 1.2, 0));
            MagicFx.shockwave(level, caster.position().add(0, 0.1, 0), 2f, RUNE_COLOR);
            boolean had = carried(caster);
            caster.getPersistentData().putBoolean(KEY, true);
            caster.sendSystemMessage(Component.translatable(had ? "message.fatemagecraft.resurrection_already"
                    : "message.fatemagecraft.resurrection_carved").withStyle(ChatFormatting.GOLD));
        }

        public static boolean carried(ServerPlayer p) { return p.getPersistentData().getBooleanOr(KEY, false); }

        /** The heart stops: the rune is spent, and the bearer rises healed. Returns whether it did. */
        public static boolean rise(ServerPlayer p) {
            if (!carried(p)) return false;
            p.getPersistentData().remove(KEY);
            p.setHealth(p.getMaxHealth());
            p.clearFire();
            ServerLevel level = p.level();
            carve(level, p.position().add(0, 1, 0));
            MagicFx.shockwave(level, p.position().add(0, 0.1, 0), 3f, RUNE_COLOR);
            level.playSound(null, p, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 0.9f);
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.resurrection_rose").withStyle(ChatFormatting.GOLD));
            return true;
        }
    }
}
