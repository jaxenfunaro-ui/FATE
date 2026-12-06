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
 * Barriers:
 * <ul>
 *   <li>{@link Tiwaz}: "a Rune of divine protection, which Touko can use to make a Bounded Field as a
 *       protective barrier": a small dome round the caster.</li>
 *   <li>{@link RuneBarrier}: Cú Chulainn "is able to set up a powerful Bounded Field in an instant by
 *       carving all of his runes onto the ground. It is able to block a great Noble Phantasm, but it was
 *       unable to stop the encroachment of the Shadow": the more runes the caster knows, the more it
 *       holds; the Matou Shadow passes it.</li>
 *   <li>A powered runestone (Tiwaz engraved) keeps the Dead out of its field [gap-fill].</li>
 * </ul>
 * {@link AthNGabla} ("Ford of the Forked Branch"): "a spell for death-matches; a curse of one-on-one combat
 * amongst the Knights of the Red Branch. Once it is cast by inscribing Algiz, Nauthiz, Ansuz and Inguz in
 * successive order, the caster becomes forbidden from retreating and the target cannot refuse combat."
 * It carries no magical energy of its own, so it costs no prana. Gap-fills: the ring's size and length,
 * that neither duellist can leave it, that a creature bound by it fights the caster, that no one else's
 * blows reach the duellists, and that it needs Ansuz known.
 * <p>"By using thin crystalline lenses, Touko is able to amplify the power of her carved runes tens of
 * millions of times": a {@link #amplify Rune Lens} held in the off hand doubles a rune's Mystery and wears
 * with each rune [gap-fill: the factor, the wear]. Cú Chulainn "inscribes his armor with runic protections"
 * and uses runes "as a counter measure against Mystic Eyes, even those as potent as Mystic Eyes of
 * Petrification": {@link RuneArmour} carves the armour worn, which then turns Mystic Eyes aside and softens
 * magic [gap-fill: how much each piece softens].
 * Gap-fills: what each rune does in play, the costs, durations and damage, the rights' price, which
 * runes the rights teach, how much a barrier holds and that it pushes hostile creatures out.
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

        @Override
        public void cast(com.fatemagecraft.magecraft.CastContext ctx) {
            perform(ctx.caster(), ctx.level(), ctx.data(), amplify(ctx.caster(), ctx.mystery()));
        }

        @Override
        public void discharge(com.fatemagecraft.magecraft.JewelContext ctx) {
            perform(ctx.caster(), ctx.level(), ModAttachments.get(ctx.caster()), amplify(ctx.caster(), 1f + ctx.prana() / 100f));
        }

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
                ModMagecraft.HEALING_RUNE.getId(), ModMagecraft.TIWAZ.getId());
    }

    public static final float LENS_FACTOR = 2f;

    /** A Rune Lens in the off hand amplifies the rune carved through it, and wears a little. */
    public static float amplify(ServerPlayer p, float mystery) {
        net.minecraft.world.item.ItemStack lens = p.getOffhandItem();
        if (!lens.is(com.fatemagecraft.registry.ModItems.RUNE_LENS.get())) return mystery;
        lens.hurtAndBreak(1, p, net.minecraft.world.entity.EquipmentSlot.OFFHAND);
        MagicFx.glyphs(p.level(), p.getEyePosition().add(p.getViewVector(1f).scale(0.6)), 6, 0.15, 0xCFE8FF);
        return mystery * LENS_FACTOR;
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

    // ---- barriers ---------------------------------------------------------------------------

    /** A rune barrier standing in the world: attacks from outside break on it until it is spent. */
    public static final class Barrier {
        final Vec3 center;
        final double radius;
        final long until;
        float hold;

        Barrier(Vec3 center, double radius, long until, float hold) {
            this.center = center; this.radius = radius; this.until = until; this.hold = hold;
        }

        public boolean contains(Vec3 p) { return p.distanceToSqr(center) <= radius * radius; }
        public float hold() { return hold; }
    }

    // shortcut: barriers live in memory only and vanish on restart, as a carved-in-a-moment field would
    private static final java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, List<Barrier>> BARRIERS =
            new java.util.concurrent.ConcurrentHashMap<>();
    /** Set while the Matou Shadow strikes: "unable to stop the encroachment of the Shadow". */
    public static boolean shadowStrike;

    public static Barrier raise(ServerLevel level, Vec3 center, double radius, int ticks, float hold) {
        Barrier b = new Barrier(center, radius, level.getGameTime() + ticks, hold);
        BARRIERS.computeIfAbsent(level.dimension(), k -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(b);
        MagicFx.shockwave(level, center.add(0, 0.1, 0), (float) radius, RUNE_COLOR);
        MagicFx.glyphs(level, center.add(0, 0.2, 0), 24, radius * 0.5, RUNE_COLOR);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.4f);
        return b;
    }

    public static List<Barrier> barriers(ServerLevel level) {
        List<Barrier> l = BARRIERS.get(level.dimension());
        if (l == null) return List.of();
        long now = level.getGameTime();
        l.removeIf(b -> b.until <= now || b.hold <= 0);
        return l;
    }

    /** Where an attack comes from: whoever caused it (an archer, not the arrow). */
    private static @Nullable Vec3 origin(DamageSource src) {
        if (src.getEntity() != null) return src.getEntity().position();
        return src.getDirectEntity() != null ? src.getDirectEntity().position() : null;
    }

    /** A blow from outside a barrier at someone inside it breaks on the barrier. Returns whether it did. */
    public static boolean blocks(LivingEntity victim, DamageSource src, float amount) {
        if (shadowStrike || !(victim.level() instanceof ServerLevel level)) return false;
        Vec3 from = origin(src);
        if (from == null) return false;
        for (Barrier b : barriers(level)) {
            if (!b.contains(victim.position()) || b.contains(from)) continue;
            b.hold -= amount;
            MagicFx.glyphs(level, victim.getBoundingBox().getCenter(), 6, 0.4, RUNE_COLOR);
            level.playSound(null, victim.blockPosition(), b.hold > 0 ? SoundEvents.AMETHYST_BLOCK_HIT : SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1f, 1.2f);
            if (b.hold <= 0) MagicFx.shockwave(level, b.center.add(0, 0.1, 0), (float) b.radius, 0xFFFFFF);
            return true;
        }
        return false;
    }

    public static final class Tiwaz extends RuneCraft {
        public static final double RADIUS = 3;

        public Tiwaz() { super(14f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            carve(level, caster.position().add(0, 0.1, 0));
            raise(level, caster.position(), RADIUS, (int) (400 * mystery), 20f * mystery);
        }
    }

    public static final class RuneBarrier extends RuneCraft {
        public static final double RADIUS = 5;
        public static final int MIN_RUNES = 6;
        public static final float HOLD_PER_RUNE = 15f;

        public RuneBarrier() { super(30f, Target.SELF); }

        /** How many runes the caster could carve into the ground. */
        public static int runesKnown(MagusData data) {
            int n = 0;
            for (Identifier id : futhark()) if (data.knows(id)) n++;
            return n;
        }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            int runes = runesKnown(data);
            if (runes < MIN_RUNES) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.rune_barrier_few", MIN_RUNES).withStyle(ChatFormatting.GRAY), true);
                return;
            }
            for (int i = 0; i < runes; i++) {
                double a = Math.PI * 2 * i / runes;
                carve(level, caster.position().add(Math.cos(a) * RADIUS * 0.6, 0.1, Math.sin(a) * RADIUS * 0.6));
            }
            raise(level, caster.position(), RADIUS, (int) (600 * mystery), HOLD_PER_RUNE * runes * mystery);
        }
    }

    // ---- rune-carved armour -------------------------------------------------------------------

    public static final class RuneArmour extends RuneCraft {
        /** How much of a magical blow each carved piece worn turns aside. */
        public static final float WARD_PER_PIECE = 0.1f;

        public RuneArmour() { super(20f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            int n = 0;
            for (net.minecraft.world.entity.EquipmentSlot s : net.minecraft.world.entity.EquipmentSlot.values()) {
                if (s.getType() != net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR) continue;
                net.minecraft.world.item.ItemStack stack = caster.getItemBySlot(s);
                if (stack.isEmpty() || carved(stack)) continue;
                carveInto(stack);
                n++;
            }
            if (n == 0) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.rune_armour_none").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            carve(level, caster.position().add(0, 1, 0));
            MagicFx.motes(level, caster.position().add(0, 1, 0), 20, 0.5, 0.02, RUNE_COLOR);
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.rune_armour_carved", n).withStyle(ChatFormatting.GOLD), true);
        }

        public static boolean carved(net.minecraft.world.item.ItemStack s) { return s.has(com.fatemagecraft.registry.ModDataComponents.RUNE_CARVED.get()); }

        public static void carveInto(net.minecraft.world.item.ItemStack s) {
            s.set(com.fatemagecraft.registry.ModDataComponents.RUNE_CARVED.get(), net.minecraft.util.Unit.INSTANCE);
            s.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            s.set(net.minecraft.core.component.DataComponents.LORE, s.getOrDefault(net.minecraft.core.component.DataComponents.LORE,
                    net.minecraft.world.item.component.ItemLore.EMPTY).withLineAdded(Component.translatable("lore.fatemagecraft.rune_carved").withStyle(ChatFormatting.GOLD)));
        }

        /** How many rune-carved pieces of armour {@code e} wears. */
        public static int pieces(LivingEntity e) {
            int n = 0;
            for (net.minecraft.world.entity.EquipmentSlot s : net.minecraft.world.entity.EquipmentSlot.values())
                if (s.getType() == net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR && carved(e.getItemBySlot(s))) n++;
            return n;
        }

        /** "A counter measure against Mystic Eyes, even those as potent as Mystic Eyes of Petrification." */
        public static boolean wards(LivingEntity e) { return pieces(e) > 0; }

        /** The share of a magical blow that gets through the runic protections. */
        public static float magicFactor(LivingEntity e, DamageSource src) {
            if (!src.is(net.minecraft.tags.DamageTypeTags.WITCH_RESISTANT_TO)) return 1f;
            return 1f - WARD_PER_PIECE * pieces(e);
        }
    }

    // ---- Ath nGabla ---------------------------------------------------------------------------

    /** A duel bound by Ath nGabla: two fighters inside a ring of four runes. */
    public static final class Duel {
        final LivingEntity caster, target;
        final Vec3 center;
        final double radius;
        final long until;

        Duel(LivingEntity caster, LivingEntity target, Vec3 center, double radius, long until) {
            this.caster = caster; this.target = target; this.center = center; this.radius = radius; this.until = until;
        }

        public boolean involves(net.minecraft.world.entity.@Nullable Entity e) { return e == caster || e == target; }
        public Vec3 center() { return center; }
        public double radius() { return radius; }
    }

    // shortcut: duels live in memory only, like barriers; a restart ends them
    private static final java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, List<Duel>> DUELS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** The duels standing in a level; one ends when its time runs out or a duellist falls or leaves. */
    public static List<Duel> duels(ServerLevel level) {
        List<Duel> l = DUELS.get(level.dimension());
        if (l == null) return List.of();
        long now = level.getGameTime();
        l.removeIf(d -> d.until <= now || !d.caster.isAlive() || !d.target.isAlive() || d.caster.level() != level || d.target.level() != level);
        return l;
    }

    /** "One-on-one combat": a blow from anyone outside the duel does not reach a duellist. */
    public static boolean outsideTheDuel(LivingEntity victim, DamageSource src) {
        if (src.getEntity() == null || !(victim.level() instanceof ServerLevel level)) return false;
        for (Duel d : duels(level)) {
            if (!d.involves(victim) || d.involves(src.getEntity())) continue;
            MagicFx.glyphs(level, victim.getBoundingBox().getCenter(), 4, 0.4, RUNE_COLOR);
            return true;
        }
        return false;
    }

    public static final class AthNGabla extends RuneCraft {
        public static final double RANGE = 16;
        public static final double MIN_RADIUS = 6;

        /** "Algiz, Nauthiz, Ansuz and Inguz in successive order": no magical energy of its own, no prana. */
        public AthNGabla() { super(0f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!data.knows(ModMagecraft.ANSUZ.getId())) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.ath_ngabla_runes").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            LivingEntity target = aimed(caster, RANGE);
            if (target == null) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.ath_ngabla_none").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            bind(level, caster, target, (int) (1200 * mystery));
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.ath_ngabla_bound", target.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
        }

        /** Carves the four runes round the two fighters and binds them to fight it out. */
        public static Duel bind(ServerLevel level, LivingEntity caster, LivingEntity target, int ticks) {
            Vec3 center = caster.position().add(target.position()).scale(0.5);
            double radius = Math.max(MIN_RADIUS, Math.sqrt(caster.distanceToSqr(target)) / 2 + 3);
            for (int i = 0; i < 4; i++) {   // Algiz, Nauthiz, Ansuz, Inguz, one at each corner in turn
                double a = Math.PI / 4 + Math.PI / 2 * i;
                carve(level, center.add(Math.cos(a) * radius * 0.7, 0.1, Math.sin(a) * radius * 0.7));
            }
            MagicFx.shockwave(level, center.add(0, 0.1, 0), (float) radius, 0xD8402A);
            level.playSound(null, center.x, center.y, center.z, SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 0.6f, 1.3f);
            Duel d = new Duel(caster, target, center, radius, level.getGameTime() + ticks);
            DUELS.computeIfAbsent(level.dimension(), k -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(d);
            Wards.hold(level, d);
            return d;
        }
    }

    @net.neoforged.fml.common.EventBusSubscriber(modid = com.fatemagecraft.FateMagecraft.MOD_ID)
    public static final class Wards {
        private Wards() {}

        @net.neoforged.bus.api.SubscribeEvent
        public static void onLevelTick(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
            if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 5 != 0) return;
            boolean second = level.getGameTime() % 20 == 0;
            for (Barrier b : barriers(level)) {
                // hostile creatures are pushed back out of the barrier
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(b.center, b.center).inflate(b.radius), e -> e instanceof Enemy && e.isAlive() && b.contains(e.position())))
                    shove(level, e, b.center);
                if (second) MagicFx.glyphs(level, b.center.add(0, 0.2, 0), 6, b.radius * 0.6, RUNE_COLOR);
            }
            if (second) keepOutTheDead(level);
            for (Duel d : duels(level)) {
                hold(level, d);
                if (second) MagicFx.glyphs(level, d.center.add(0, 0.2, 0), 4, d.radius * 0.7, 0xD8402A);
            }
        }

        /** Neither duellist may leave the ring, and a creature bound by it fights its foe. */
        public static void hold(ServerLevel level, Duel d) {
            for (LivingEntity e : List.of(d.caster, d.target)) {
                LivingEntity foe = e == d.caster ? d.target : d.caster;
                if (e.position().distanceToSqr(d.center) > d.radius * d.radius) {
                    Vec3 in = d.center.subtract(e.position());
                    Vec3 h = new Vec3(in.x, 0, in.z).normalize();
                    e.push(h.x * 0.9, 0.2, h.z * 0.9);
                    if (e instanceof ServerPlayer sp) sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));
                    MagicFx.sparks(level, e.position().add(0, e.getBbHeight() * 0.5, 0), 4, 0.3, 0.4, 0.3, 0xD8402A);
                }
                if (e instanceof net.minecraft.world.entity.Mob m && m.getTarget() != foe) m.setTarget(foe);
            }
        }

        /** A powered runestone, Tiwaz engraved, lets none of the Dead into its field. */
        public static void keepOutTheDead(ServerLevel level) {
            for (com.fatemagecraft.field.BoundedFieldBlockEntity f : com.fatemagecraft.field.FieldRegistry.fields(level)) {
                if (f.isRemoved() || f.anchor() != com.fatemagecraft.field.FieldAnchor.RUNESTONE || !f.isPowered()) continue;
                Vec3 c = f.center();
                double r = f.radius();
                for (com.fatemagecraft.vampire.TheDead dead : level.getEntitiesOfClass(com.fatemagecraft.vampire.TheDead.class, new AABB(c, c).inflate(r), d -> d.isAlive() && d.position().distanceToSqr(c) <= r * r))
                    shove(level, dead, c);
            }
        }

        private static void shove(ServerLevel level, LivingEntity e, Vec3 c) {
            Vec3 d = e.position().subtract(c);
            Vec3 h = new Vec3(d.x, 0, d.z);
            h = h.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : h.normalize();
            e.push(h.x * 0.9, 0.3, h.z * 0.9);
            MagicFx.sparks(level, e.position().add(0, e.getBbHeight() * 0.5, 0), 4, 0.3, 0.4, 0.3, RUNE_COLOR);
        }
    }
}
