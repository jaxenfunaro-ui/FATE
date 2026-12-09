package com.fatemagecraft.matou;

import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.Map;

/**
 * Worm puppets (TYPE-MOON wiki, "Zouken Matou"): Zouken put a worm in place of a corpse's spinal cord
 * to move the body, and implanted worms make the living into the implanter's puppets.
 *
 * <p>Gap-fills: a Spine Worm used where a creature died in the last {@value #CORPSE_WINDOW_SECONDS} s
 * raises its body for {@value #CORPSE_SECONDS} s, and a Crest Worm put on a living creature binds it
 * for good. Only a magus carrying Crest Worms can do either; players cannot be made puppets, and
 * neither can bosses. Puppets defend their master like thralls, never turn on them, and a corpse
 * drops nothing when it falls again.
 * <p>Servants (Holy Grail War step 16; canon: implanted Crest Worms hold even a Servant): a worm takes only in a
 * Servant brought low, to half its health or below, lower by the share its Magic Resistance turns aside (Saber's A:
 * a twentieth); bound, it follows and defends the carrier ({@code grail.ServantEntity#leader}) while its contract and upkeep
 * stay its Master's. A Command Spell's "cut the worms" frees it. Gap-fills: the health threshold and Magic Resistance
 * lowering it, the contract staying.
 */
public final class Puppets {
    private Puppets() {}

    public static final int CORPSE_WINDOW_SECONDS = 30, CORPSE_SECONDS = 300;
    public static final double CORPSE_REACH = 4, GUARD_RADIUS = 16, LEASH = 6;

    private record Death(EntityType<?> type, Vec3 at, long time) {}

    private static final Map<ServerLevel, Deque<Death>> DEATHS = new java.util.WeakHashMap<>();

    public static Puppet of(LivingEntity e) { return e.getData(ModAttachments.PUPPET); }

    public static boolean isPuppetOf(LivingEntity e, Player master) {
        return master.getUUID().toString().equals(of(e).master());
    }

    /** Remembers where a creature that could be raised died. */
    public static void died(ServerLevel level, LivingEntity dead) {
        if (!(dead instanceof Mob) || dead.is(Tags.EntityTypes.BOSSES) || of(dead).corpse()) return;
        Deque<Death> d = DEATHS.computeIfAbsent(level, k -> new ArrayDeque<>());
        long now = level.getGameTime();
        while (!d.isEmpty() && now - d.peekFirst().time() > CORPSE_WINDOW_SECONDS * 20L) d.pollFirst();
        d.addLast(new Death(dead.getType(), dead.position(), now));
    }

    /** A Spine Worm raises the nearest fresh body within reach. Returns the corpse puppet, or null. */
    public static @Nullable Mob raiseCorpse(ServerPlayer master, Vec3 near) {
        if (!Matou.state(master).carrier()) return null;
        ServerLevel level = master.level();
        Deque<Death> d = DEATHS.get(level);
        if (d == null) return null;
        long now = level.getGameTime();
        Death body = d.stream().filter(x -> now - x.time() <= CORPSE_WINDOW_SECONDS * 20L && x.at().distanceTo(near) <= CORPSE_REACH)
                .min(Comparator.comparingDouble(x -> x.at().distanceTo(near))).orElse(null);
        if (body == null || !(body.type().create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Mob m)) return null;
        d.remove(body);
        m.snapTo(body.at().x, body.at().y, body.at().z, master.getYRot(), 0);
        m.setPersistenceRequired();
        m.setData(ModAttachments.PUPPET, new Puppet(master.getUUID().toString(), true, now + CORPSE_SECONDS * 20L));
        level.addFreshEntity(m);
        MagicFx.curse(level, body.at().add(0, 0.5, 0), 24, 0.4, 0.03);
        level.playSound(null, BlockPos.containing(body.at()), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 0.6f, 0.6f);
        return m;
    }

    /** A worm implanted in a living creature binds it as {@code master}'s puppet. False if it cannot be. */
    public static boolean bind(ServerPlayer master, LivingEntity target) {
        if (!Matou.state(master).carrier() || !(target instanceof Mob m) || target.is(Tags.EntityTypes.BOSSES)
                || of(target).bound()) return false;
        if (target instanceof com.fatemagecraft.grail.ServantEntity s) {
            if (s.masterEntity() == master) return false;
            if (s.getHealth() > s.getMaxHealth() / 2 * (1 - s.kind().magicResistance())) {   // too whole to take it: thrown off
                MagicFx.sparks(master.level(), s.getBoundingBox().getCenter(), 10, 0.3, 0.3, 0.3, s.kind().color);
                return false;
            }
        }
        m.setPersistenceRequired();
        m.setTarget(null);
        m.setData(ModAttachments.PUPPET, new Puppet(master.getUUID().toString(), false, 0));
        MagicFx.curse(master.level(), m.position().add(0, m.getBbHeight() * 0.5, 0), 16, 0.3, 0.02);
        master.level().playSound(null, m, SoundEvents.SILVERFISH_AMBIENT, SoundSource.PLAYERS, 0.8f, 0.6f);
        return true;
    }

    /** Once a second: a master's puppets hunt what threatens them and keep close; spent corpses fall. */
    public static void tick(ServerPlayer master) {
        ServerLevel level = master.level();
        String id = master.getUUID().toString();
        for (Mob m : level.getEntitiesOfClass(Mob.class, master.getBoundingBox().inflate(48), e -> id.equals(of(e).master()))) {
            Puppet p = of(m);
            if (p.corpse() && level.getGameTime() >= p.expires()) {
                MagicFx.curse(level, m.position().add(0, m.getBbHeight() * 0.5, 0), 20, 0.4, 0.03);
                m.discard();
                continue;
            }
            LivingEntity foe = master.getLastHurtByMob();
            if (foe == null || !foe.isAlive() || isPuppetOf(foe, master))
                foe = level.getEntitiesOfClass(LivingEntity.class, master.getBoundingBox().inflate(GUARD_RADIUS),
                                e -> e instanceof Enemy && e.isAlive() && !id.equals(of(e).master()))
                        .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(master))).orElse(null);
            if (foe != null) m.setTarget(foe);
            else if (m.distanceToSqr(master) > LEASH * LEASH) m.getNavigation().moveTo(master, 1.2);
        }
    }

    /** A puppet never sets its sights on its master or the master's other puppets. */
    public static boolean refusesTarget(LivingEntity puppet, @Nullable LivingEntity target) {
        Puppet p = of(puppet);
        if (!p.bound() || target == null) return false;
        return target.getUUID().toString().equals(p.master()) || p.master().equals(of(target).master());
    }
}
