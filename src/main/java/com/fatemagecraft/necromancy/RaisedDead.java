package com.fatemagecraft.necromancy;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModTags;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Raising the dead (TYPE-MOON wiki, "Necromancy"): necromancers perform "feats like raising simple
 * zombies", and are "sometimes having to battle their own rampaging creations". {@link RaiseCorpse}
 * lifts a creature that died near the caster a moment ago ({@link #FRESH}) as a zombie that serves
 * them for good: it follows, fights whoever fights its master and whatever its master strikes, and
 * never turns on them. A weak casting may raise one that answers to no one ({@link #rampageChance}).
 * Its strength follows the Mystery, doubled on ground drenched by death ({@link DeathGround}).
 * Gap-fills: every corpse rises as a zombie (canon's "simple zombies"), how long a body stays fresh,
 * the limit of {@link #MAX} raised at once, their strength, the rampage chance, and that they do not
 * burn in the sun (they rise as husks).
 */
public final class RaisedDead {
    private RaisedDead() {}

    public static final long FRESH = 600;
    public static final double REACH = 12;
    public static final int MAX = 4;
    private static final String OWNER = "fatemagecraft:raised_by";

    // ---- fresh corpses ----------------------------------------------------------------------

    /** A body where it fell: what it was, and whether a human being. */
    public record Corpse(Vec3 pos, long at, boolean human, Component name) {}

    // shortcut: fresh corpses live in memory only; a restart loses the last half-minute's dead
    private static final Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, List<Corpse>> CORPSES = new ConcurrentHashMap<>();

    /** Remembers a body to raise (called on every death, from DeathGround). */
    public static void remember(ServerLevel level, LivingEntity dead) {
        if (dead.is(ModTags.SERVANTS) || owner(dead) != null || dead instanceof net.minecraft.world.entity.boss.wither.WitherBoss
                || dead instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) return;
        List<Corpse> l = CORPSES.computeIfAbsent(level.dimension(), k -> new java.util.concurrent.CopyOnWriteArrayList<>());
        long now = level.getGameTime();
        l.removeIf(c -> now - c.at > FRESH);
        l.add(new Corpse(dead.position(), now, DeathGround.human(dead), dead.getName()));
    }

    /** Lays a body taken up but not used back where it was. */
    public static void remember(ServerLevel level, Corpse c) {
        CORPSES.computeIfAbsent(level.dimension(), k -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(c);
    }

    /** The freshest body within reach of {@code at}, taken from the ground, or null. */
    public static @Nullable Corpse take(ServerLevel level, Vec3 at) {
        List<Corpse> l = CORPSES.get(level.dimension());
        if (l == null) return null;
        long now = level.getGameTime();
        Corpse best = null;
        for (Corpse c : l)
            if (now - c.at <= FRESH && c.pos.distanceToSqr(at) <= REACH * REACH && (best == null || c.at > best.at)) best = c;
        if (best != null) l.remove(best);
        return best;
    }

    /** Up to {@code max} fresh bodies within reach of {@code at}, freshest first, taken from the ground. */
    public static List<Corpse> takeAll(ServerLevel level, Vec3 at, int max) {
        List<Corpse> out = new ArrayList<>();
        for (Corpse c; out.size() < max && (c = take(level, at)) != null; ) out.add(c);
        return out;
    }

    // ---- the raised -------------------------------------------------------------------------

    // shortcut: counts only the raised in loaded chunks; ones left far away do not hold a place
    private static final Set<Mob> RAISED = ConcurrentHashMap.newKeySet();

    public static @Nullable UUID owner(Entity e) {
        String s = e.getPersistentData().getStringOr(OWNER, "");
        return s.isEmpty() ? null : UUID.fromString(s);
    }

    /** The raised that serve {@code master} and are loaded. */
    public static List<Mob> raisedBy(ServerPlayer master) {
        List<Mob> out = new ArrayList<>();
        for (Mob m : RAISED) if (m.isAlive() && !m.isRemoved() && master.getUUID().equals(owner(m))) out.add(m);
        return out;
    }

    /** Chance a raising answers to no one: none from Mystery 1.25 up. */
    public static float rampageChance(float mystery) { return Math.max(0f, 0.5f - 0.4f * mystery); }

    /** Raises {@code corpse} as a zombie; it serves {@code master} unless {@code rampant}. */
    public static @Nullable Mob raise(ServerLevel level, Corpse corpse, @Nullable ServerPlayer master, float mystery, boolean rampant) {
        return rise(level, corpse.pos, master, rampant, 20.0 * mystery, 3.0 * mystery,
                corpse.human ? Component.translatable("entity.fatemagecraft.raised_corpse_of", corpse.name) : null);
    }

    /** A zombie of the dead at {@code pos}, for good; it serves {@code master} unless {@code rampant}. */
    public static @Nullable Mob rise(ServerLevel level, Vec3 pos, @Nullable ServerPlayer master, boolean rampant,
                                     double health, double attack, @Nullable Component name) {
        Mob z = EntityTypes.HUSK.create(level, EntitySpawnReason.MOB_SUMMONED);   // a zombie that does not burn in the sun
        if (z == null) return null;
        z.snapTo(pos.x, pos.y, pos.z, level.getRandom().nextFloat() * 360f, 0f);
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        z.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(attack);
        z.setHealth(z.getMaxHealth());
        z.setPersistenceRequired();
        if (name != null) z.setCustomName(name);
        if (!rampant && master != null) z.getPersistentData().putString(OWNER, master.getUUID().toString());
        level.addFreshEntity(z);
        MagicFx.puff(level, net.minecraft.core.particles.ParticleTypes.SOUL, pos.add(0, 0.5, 0), 12, 0.4, 0.02);
        MagicFx.shockwave(level, pos.add(0, 0.05, 0), 1.5f, 0x6A8A5A);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 0.6f, 0.6f);
        return z;
    }

    public static final class RaiseCorpse extends SignatureCraft {
        public RaiseCorpse() { super(null, null, 20f, 20f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (raisedBy(caster).size() >= MAX) {
                say(caster, "message.fatemagecraft.raise_corpse_full", MAX);
                return;
            }
            Corpse c = take(level, caster.position());
            if (c == null) {
                say(caster, "message.fatemagecraft.raise_corpse_none");
                return;
            }
            float m = mystery * DeathGround.mysteryFactor(level, net.minecraft.core.BlockPos.containing(c.pos));
            boolean rampant = level.getRandom().nextFloat() < rampageChance(m);
            raise(level, c, caster, m, rampant);
            say(caster, rampant ? "message.fatemagecraft.raise_corpse_rampant" : "message.fatemagecraft.raise_corpse_risen");
        }

        private static void say(ServerPlayer p, String key, Object... args) {
            p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.DARK_GREEN), true);
        }
    }

    /** Whom a raised corpse may turn on: never its master or their dead; their foes, monsters, whoever hurt it, or an intruder in the master's Workshop. */
    public static boolean mayTarget(Mob raised, @Nullable LivingEntity target) {
        UUID master = owner(raised);
        if (master == null || target == null) return true;
        if (master.equals(target.getUUID()) || master.equals(owner(target))) return false;
        if (target == raised.getLastHurtByMob()) return true;
        if (target instanceof net.minecraft.world.entity.player.Player p && com.fatemagecraft.field.WorkshopService.intrudes(p, master, raised.blockPosition())) return true;
        if (raised.level().getPlayerByUUID(master) instanceof ServerPlayer p && (target == p.getLastHurtByMob() || target == p.getLastHurtMob())) return true;
        return target instanceof Enemy;
    }

    /** The raised take up their master's fights and keep close to them. */
    public static void serve(ServerLevel level) {
        RAISED.removeIf(m -> m.isRemoved() || !m.isAlive());
        for (Mob m : RAISED) {
            if (m.level() != level || !(level.getPlayerByUUID(owner(m)) instanceof ServerPlayer master)) continue;
            LivingEntity foe = master.getLastHurtByMob() != null && master.getLastHurtByMob().isAlive() ? master.getLastHurtByMob()
                    : master.getLastHurtMob() != null && master.getLastHurtMob().isAlive() ? master.getLastHurtMob() : null;
            if (foe == null && m.getTarget() == null) foe = com.fatemagecraft.field.WorkshopService.intruderNear(level, master.getUUID(), m.blockPosition(), m.position(), 24);
            if (foe != null && foe != m && mayTarget(m, foe) && foe.distanceToSqr(m) < 24 * 24) m.setTarget(foe);
            else if (m.getTarget() != null && !mayTarget(m, m.getTarget())) m.setTarget(null);
            double d = m.distanceToSqr(master);
            if (d > 32 * 32) m.teleportTo(master.getX(), master.getY(), master.getZ());
            else if (m.getTarget() == null && d > 6 * 6) m.getNavigation().moveTo(master, 1.1);
        }
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onJoin(EntityJoinLevelEvent event) {
            if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob m && owner(m) != null) RAISED.add(m);
        }

        @SubscribeEvent
        public static void onChangeTarget(LivingChangeTargetEvent event) {
            if (event.getEntity() instanceof Mob m && !mayTarget(m, event.getNewAboutToBeSetTarget())) event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onLevelTick(LevelTickEvent.Post event) {
            if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % 10 == 0) serve(level);
        }
    }
}
