package com.fatemagecraft.magic.fifth;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magic.MagicService;
import com.fatemagecraft.magic.TrueMagic;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Fifth Magic, Magic Blue, the Retrograde Canal, and Aoko Aozaki's magic bullets (TYPE-MOON wiki,
 * "Fifth Magic", "Aoko Aozaki"; Mahoutsukai no Yoru).
 * <ul>
 *   <li><b>Magic bullets</b> are "materialized magical energy fired as heat", her spinning circuits the
 *       barrel; "only possible with the simplest of Magic Circuits which only Aoko has been shown to have",
 *       so here only the Fifth's Magician fires them. Three levels: <b>Snap</b>, single-action, "rate of
 *       fire over power"; <b>Draw</b>, "a formula-triggered bullet encased in a jacket of wind pressure",
 *       her artillery shot; <b>Starmine: Convergent Launch</b>, a bullet of "3000 degrees Celsius".</li>
 *   <li><b>Unfinished Blue: Retrogalaxy - Redshift.</b> She borrows another's forgotten time ("ten
 *       years worth of his time") to bring her future self into the present: "superhuman Magic Circuits
 *       that generate colossal amounts of magical energy". She "originally meant to take time from
 *       herself". Here a villager or player within {@value #MEDIUM_RANGE} blocks lends it (their memories
 *       jumbled for the while), or failing one, the Magician's own experience levels pay.</li>
 *   <li><b>Retrograde Canal.</b> Aoko "averted his death rather than restore his life", moving the
 *       minutes of Soujuurou's death elsewhere so he "is returned to as he was before". Here the Magician
 *       returns a player (the one aimed at, or themself) to where and as they were
 *       {@value #REWIND_SECONDS} seconds ago.</li>
 * </ul>
 * Using either Magic brings the Counter Force the first time; Avalon turns the Retrograde Canal away.
 * Gap-fills: every number, the medium being any villager or player, the rewind's span, explosions that
 * break no blocks. Left out: the white flower field (shown only as light), Force to Fourth and the
 * Starbows, Set: Octogram, rewinding broken blocks (it would duplicate their drops).
 */
public final class MagicBlue {
    private MagicBlue() {}

    public static final int BLUE = TrueMagic.FIFTH.color;
    public static final int RED = 0xE0402A;
    public static final int REDSHIFT_TICKS = 60 * 20;
    public static final int MEDIUM_RANGE = 8;
    public static final int SELF_LEVELS = 10;
    public static final int REWIND_SECONDS = 5;
    private static final String REDSHIFT = "fatemagecraft:redshift_until";
    private static final Map<UUID, ArrayDeque<Moment>> PAST = new HashMap<>();

    /** Where and how a player stood, one second at a time. */
    record Moment(net.minecraft.resources.ResourceKey<Level> dim, Vec3 pos, float health, int food) {}

    private static boolean aoko(ServerPlayer p) {
        if (MagicService.magicOf(p).equals(Optional.of(TrueMagic.FIFTH))) return true;
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.blue_not_yours").withStyle(ChatFormatting.GRAY));
        return false;
    }

    public static boolean redshift(LivingEntity e) {
        return e.level().getGameTime() < e.getPersistentData().getLongOr(REDSHIFT, 0L);
    }

    /** A magic bullet; Redshift doubles it. Returns what was hit. Public for tests. */
    public static Optional<LivingEntity> fire(ServerPlayer p, float damage, float blast, boolean heat, double range) {
        ServerLevel level = p.level();
        float mult = redshift(p) ? 2f : 1f;
        int colour = redshift(p) ? RED : BLUE;
        LivingEntity target = SignatureCraft.aimed(p, range);
        Vec3 end = target != null ? target.getBoundingBox().getCenter() : SignatureCraft.aimEnd(p, range);
        MagicFx.beam(p, end, 5, colour, blast > 0 ? 0.5f : 0.2f);
        MagicFx.sparks(level, end, 16, 0.3, 0.3, 0.3, colour);
        level.playSound(null, p, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1f, blast > 0 ? 0.7f : 1.6f);
        if (target != null) {
            target.damageCooldownTime = 0;
            target.hurtServer(level, level.damageSources().indirectMagic(p, p), damage * mult);
            if (heat) target.igniteForSeconds(5);
        }
        if (blast > 0) {
            level.explode(p, end.x, end.y, end.z, blast * mult, heat, Level.ExplosionInteraction.NONE);
            MagicFx.shockwave(level, end, blast * mult * 1.5f, colour);
        }
        return Optional.ofNullable(target);
    }

    /** Redshift; false if nothing was paid. Public for tests. */
    public static boolean enterRedshift(ServerPlayer p) {
        if (!aoko(p)) return false;
        ServerLevel level = p.level();
        Optional<LivingEntity> medium = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(MEDIUM_RANGE),
                        e -> e != p && e.isAlive() && (e instanceof Villager || e instanceof Player))
                .stream().min(Comparator.comparingDouble(p::distanceToSqr));
        if (medium.isEmpty() && p.experienceLevel < SELF_LEVELS) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.redshift_no_time").withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (!MagicService.use(p, TrueMagic.FIFTH, null)) return false;
        if (medium.isPresent()) {   // their forgotten time, lent for the while: their memories are jumbled
            medium.get().addEffect(new MobEffectInstance(MobEffects.NAUSEA, REDSHIFT_TICKS, 0, false, false, true));
            medium.get().addEffect(new MobEffectInstance(MobEffects.SLOWNESS, REDSHIFT_TICKS, 0, false, false, true));
            MagicFx.stream(level, MagicFx.mote(RED), medium.get().getEyePosition(), p.getEyePosition(), 3);
        } else {
            p.giveExperienceLevels(-SELF_LEVELS);
        }
        p.getPersistentData().putLong(REDSHIFT, level.getGameTime() + REDSHIFT_TICKS);
        MagicFx.motes(level, p.position().add(0, 1, 0), 120, 4, 0.05, 0xFFFFFF);   // the field of white flowers
        MagicFx.shockwave(level, p.position().add(0, 0.1, 0), 8f, BLUE);
        level.playSound(null, p, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2f, 1.6f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.redshift").withStyle(s -> s.withColor(RED)));
        return true;
    }

    /** Remembers where {@code p} is now. Public for tests. */
    public static void remember(ServerPlayer p) {
        ArrayDeque<Moment> past = PAST.computeIfAbsent(p.getUUID(), u -> new ArrayDeque<>());
        past.addLast(new Moment(p.level().dimension(), p.position(), p.getHealth(), p.getFoodData().getFoodLevel()));
        while (past.size() > REWIND_SECONDS + 1) past.removeFirst();
    }

    /** The Retrograde Canal on {@code target} (a player, or the caster). Public for tests. */
    public static boolean retrograde(ServerPlayer p, ServerPlayer target) {
        if (!aoko(p)) return false;
        ArrayDeque<Moment> past = PAST.get(target.getUUID());
        if (past == null || past.isEmpty()) return false;
        if (!MagicService.use(p, TrueMagic.FIFTH, target == p ? null : target)) return false;
        Moment then = past.peekFirst();
        MagicFx.shards(target.level(), target.position().add(0, 1, 0), 30, 0.2, BLUE);
        if (then.dim() == target.level().dimension()) target.teleportTo(then.pos().x, then.pos().y, then.pos().z);
        target.setHealth(Math.max(target.getHealth(), then.health()));
        target.getFoodData().setFoodLevel(Math.max(target.getFoodData().getFoodLevel(), then.food()));
        target.clearFire();
        past.clear();
        MagicFx.glyphs(target.level(), target.position().add(0, 1, 0), 24, 0.6, BLUE);
        target.level().playSound(null, target, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 0.6f);
        return true;
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onTick(PlayerTickEvent.Post event) {
            if (!(event.getEntity() instanceof ServerPlayer p)) return;
            if (p.tickCount % 20 == 0) remember(p);
            if (redshift(p)) {   // circuits spinning near lightspeed
                MagusData d = ModAttachments.get(p);
                d.setMana(d.manaCapacity());
            }
        }

        @SubscribeEvent
        public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
            PAST.remove(event.getEntity().getUUID());
        }
    }

    // ---- the crafts the Fifth's Magician casts ----

    public static final class Snap extends SignatureCraft {
        public Snap() { super(null, null, 2f, 2f, Target.AIMED); }
        @Override public void perform(ServerPlayer c, ServerLevel l, MagusData d, float m) { if (aoko(c)) fire(c, 4f * m, 0, false, 48); }
    }

    public static final class Draw extends SignatureCraft {
        public Draw() { super(null, null, 12f, 12f, Target.AIMED); }
        @Override public void perform(ServerPlayer c, ServerLevel l, MagusData d, float m) { if (aoko(c)) fire(c, 10f * m, 2f, false, 64); }
    }

    public static final class Starmine extends SignatureCraft {
        public Starmine() { super(null, null, 40f, 40f, Target.AIMED); }
        @Override public void perform(ServerPlayer c, ServerLevel l, MagusData d, float m) { if (aoko(c)) fire(c, 20f * m, 3f, true, 128); }
    }

    public static final class Redshift extends SignatureCraft {
        public Redshift() { super(null, null, 0f, 0f, Target.SELF); }
        @Override public void perform(ServerPlayer c, ServerLevel l, MagusData d, float m) { enterRedshift(c); }
    }

    public static final class Retrograde extends SignatureCraft {
        public Retrograde() { super(null, null, 0f, 0f, Target.SELF); }
        @Override public void perform(ServerPlayer c, ServerLevel l, MagusData d, float m) {
            retrograde(c, SignatureCraft.aimed(c, 16) instanceof ServerPlayer t ? t : c);
        }
    }
}
