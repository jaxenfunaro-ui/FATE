package com.fatemagecraft.grail;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Optional;

/**
 * Contracts between Masters and Servants (TYPE-MOON wiki "Servant", "Command Spell"):
 * <ul>
 *   <li>A Servant needs its Master "for magical energy upkeep and acting as their anchor to the world":
 *       materialized it costs {@link ServantKind#upkeep()} a second, from the Master's Mana and then Od;
 *       in spirit form (unseen, beside the Master) a quarter of that. A Master who cannot pay leaves it
 *       weakened, and after {@value #STARVE_SECONDS} s with nothing it fades.</li>
 *   <li>Command Spells order it: come to me, be strengthened, stand down; and a Servant falling ends the
 *       contract, the Master's Command Spells returning to the Grail ("with regular Masters, this happens
 *       instantly upon losing their Servant").</li>
 * </ul>
 * Gap-fills: the numbers, spirit form keeping the Servant's health but not its body, logging out or
 * changing dimension turning it to spirit form, each order's effect.
 */
public final class Servants {
    private Servants() {}

    public static final float SPIRIT_UPKEEP = 0.25f;
    public static final int STARVE_SECONDS = 60;
    public static final int STRENGTHEN_TICKS = 60 * 20;
    public static final int STAND_DOWN_TICKS = 60 * 20;
    private static final String STARVED = "fatemagecraft:servant_starved";
    /** Heracles' God Hand while he is in spirit form: lives left and what he is proof against. */
    private static final String GOD_HAND = "fatemagecraft:god_hand";

    public static ServantBond bond(ServerPlayer p) { return p.getData(ModAttachments.SERVANT); }

    private static void setBond(ServerPlayer p, ServantBond b) { p.setData(ModAttachments.SERVANT, b); }

    /** The Master's materialized Servant, if it stands in their level. */
    public static ServantEntity body(ServerPlayer p) {
        return bond(p).body().map(id -> p.level().getEntity(id)).filter(e -> e instanceof ServantEntity).map(e -> (ServantEntity) e).orElse(null);
    }

    /** Forms a contract and materializes the Servant beside the Master; false if they already have one. */
    public static boolean contract(ServerPlayer p, ServantKind kind) {
        if (bond(p).bound()) return false;
        setBond(p, new ServantBond(Optional.of(kind), Optional.empty(), (float) kind.health(), 0));
        materialize(p);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.servant_contract",
                Component.translatable(kind.servantClass.key())).withStyle(s -> s.withColor(kind.color)));
        return true;
    }

    /** Out of spirit form: the Servant takes a body beside its Master. */
    public static ServantEntity materialize(ServerPlayer p) {
        ServantBond b = bond(p);
        if (!b.bound()) return null;
        ServantEntity e = body(p);
        if (e != null) return e;
        ServerLevel level = p.level();
        e = ModEntities.SERVANT.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (e == null) return null;
        ServantKind kind = b.kind().get();
        e.bind(kind, p.getUUID());
        Vec3 at = p.position().add(p.getLookAngle().multiply(1.5, 0, 1.5));
        e.snapTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
        if (b.health() > 0) e.setHealth(Math.min(e.getMaxHealth(), b.health()));
        e.godHand(p.getPersistentData().getStringOr(GOD_HAND, ""));
        level.addFreshEntity(e);
        setBond(p, b.withBody(Optional.of(e.getUUID()), e.getHealth()));
        MagicFx.motes(level, e.position().add(0, 1, 0), 40, 0.5, 0.05, kind.color);
        MagicFx.shockwave(level, e.position().add(0, 0.1, 0), 2f, kind.color);
        level.playSound(null, e, SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.NEUTRAL, 0.7f, 1.2f);
        return e;
    }

    /** Into spirit form: the body dissolves and the Servant goes on, unseen, beside its Master. */
    public static void astralize(ServerPlayer p) {
        ServantEntity e = body(p);
        ServantBond b = bond(p);
        if (e == null) { if (b.body().isPresent()) setBond(p, b.withBody(Optional.empty(), b.health())); return; }
        MagicFx.motes(p.level(), e.position().add(0, 1, 0), 30, 0.5, 0.08, e.kind().color);
        setBond(p, b.withBody(Optional.empty(), e.getHealth()));
        if (e.lives > 0) p.getPersistentData().putString(GOD_HAND, e.godHand());
        e.discard();
    }

    /**
     * Spirit form and back. A Berserker in a fight will not go: Mad Enhancement leaves him "completely void of
     * thought", and Illya lowered its rank "to better control him outside of combat" (wiki), so in combat only
     * a Command Spell reaches him [gap-fill: the refusal, Stand Down as the way to calm him].
     */
    public static void toggleForm(ServerPlayer p) {
        if (!bond(p).bound()) return;
        ServantEntity e = body(p);
        if (e != null && e.getTarget() != null && e.kind().skill("mad_enhancement") != null) {
            // Mad Enhancement: in a fight he hears no plain word; only a Command Spell's Stand Down reaches him
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.servant_berserk").withStyle(ChatFormatting.RED));
            return;
        }
        if (bond(p).spirit()) materialize(p); else astralize(p);
    }

    /** The contract ends: the Servant is gone, and a regular Master's Command Spells go back to the Grail. */
    static void release(ServerPlayer p, String why) {
        ServantBond b = bond(p);
        if (!b.bound()) return;
        setBond(p, ServantBond.NONE);
        p.getPersistentData().remove(STARVED);
        p.getPersistentData().remove(GOD_HAND);
        CommandSpells.lose(p);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.servant_" + why).withStyle(ChatFormatting.GRAY));
    }

    /** The Servant was slain. */
    static void fallen(ServantEntity e) {
        ServerPlayer m = e.masterPlayer();
        MagicFx.motes((ServerLevel) e.level(), e.position().add(0, 1, 0), 60, 0.6, 0.12, 0xF2D675);
        boolean contracted = !e.held() && e.contracted();
        if (m != null && contracted) release(m, "fallen");
        if (contracted && e.masterEntity() instanceof NpcMaster n) n.lostServant();
        HolyGrailWar.servantGone(e);   // after the seals are back with the Grail, so a War ending now hands them all to the Overseer
    }

    /** A Servant with no Master to anchor it returns to the Throne of Heroes. */
    static void returnToThrone(ServantEntity e) {
        MagicFx.motes((ServerLevel) e.level(), e.position().add(0, 1, 0), 60, 0.6, 0.12, 0xF2D675);
        HolyGrailWar.servantGone(e);
        e.discard();
    }

    /** One second of upkeep, paid from Mana and then Od. Public for tests. */
    public static void upkeep(ServerPlayer p) {
        ServantBond b = bond(p);
        if (!b.bound()) return;
        ServantEntity e = body(p);
        if (b.body().isPresent() && e == null && p.level().getEntity(b.body().get()) == null) {
            // the body is not here (unloaded, or another level): treat it as spirit form
            setBond(p, b.withBody(Optional.empty(), b.health()));
        }
        float cost = b.kind().get().upkeep() * (e == null ? SPIRIT_UPKEEP : 1f);
        MagusData d = ModAttachments.get(p);
        float fromMana = Math.min(d.mana(), cost);
        d.setMana(d.mana() - fromMana);
        float rest = cost - fromMana;
        float fromOd = Math.min(d.od(), rest);
        d.setOd(d.od() - fromOd);
        int starved = p.getPersistentData().getIntOr(STARVED, 0);
        if (rest - fromOd > 1e-4f) {
            starved++;
            if (e != null) e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1, false, false, true));
            if (starved == 1) p.sendOverlayMessage(Component.translatable("message.fatemagecraft.servant_starving").withStyle(ChatFormatting.RED));
            if (starved >= STARVE_SECONDS) { if (e != null) returnToThrone(e); release(p, "faded"); return; }
        } else starved = 0;
        p.getPersistentData().putInt(STARVED, starved);
        if (e != null) setBond(p, bond(p).withBody(Optional.of(e.getUUID()), e.getHealth()));
    }

    /** Pays {@code cost} from Mana and then Od (an NPC Master from its own store), all or nothing. */
    static boolean pay(net.minecraft.world.entity.LivingEntity master, float cost) {
        if (master instanceof NpcMaster n) return n.pay(cost);
        if (!(master instanceof ServerPlayer p)) return false;
        MagusData d = ModAttachments.get(p);
        if (d.mana() + d.od() < cost) return false;
        float fromMana = Math.min(d.mana(), cost);
        d.setMana(d.mana() - fromMana);
        d.setOd(d.od() - (cost - fromMana));
        return true;
    }

    /** Whether {@code e} is the Master's side: the Master or a Servant of theirs. */
    static java.util.function.Predicate<net.minecraft.world.entity.Entity> side(net.minecraft.world.entity.LivingEntity p) {
        return e -> e == p || e instanceof ServantEntity s && s.master().map(p.getUUID()::equals).orElse(false);
    }

    public static final int NP_COOLDOWN = 60 * 20;

    /**
     * The Master orders the true name released: the Servant's Noble Phantasm at its foe, or where the Master
     * looks, the Master paying its magical energy (canon: a Master who cannot supply it, as Shirou could not,
     * leaves the Servant unable to). Public for tests.
     */
    public static boolean releaseNoblePhantasm(ServerPlayer p) {
        if (TranceMediumship.hero(p) != null) return TranceMediumship.release(p);   // the hero within the magus, not a Servant beside them
        ServantEntity e = body(p);
        if (e == null) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.servant_none").withStyle(ChatFormatting.GRAY)); return false; }
        NoblePhantasm np = NoblePhantasm.primary(e.kind());
        if (np == null) { p.sendOverlayMessage(Component.translatable(e.kind() == ServantKind.HERACLES ? "message.fatemagecraft.np_god_hand" : "message.fatemagecraft.np_unknown").withStyle(ChatFormatting.GRAY)); return false; }
        return release(p, e, np);
    }

    /**
     * The Master orders the Servant's second Noble Phantasm ({@link NoblePhantasm#secondary}): Artoria's Avalon,
     * which she holds only when its holder gives it back (canon: Shirou returns it to her), so her Master must have
     * it sealed inside them; it stays there after [gap-fill]. Public for tests.
     */
    public static boolean releaseSecond(ServerPlayer p) {
        ServantEntity e = body(p);
        if (e == null) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.servant_none").withStyle(ChatFormatting.GRAY)); return false; }
        NoblePhantasm np = NoblePhantasm.secondary(e.kind());
        if (np == null) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_unknown").withStyle(ChatFormatting.GRAY)); return false; }
        if (np == NoblePhantasm.AVALON && !com.fatemagecraft.emiya.Avalon.sealed(p)) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_avalon_sheath").withStyle(ChatFormatting.GRAY));
            return false;
        }
        return release(p, e, np);
    }

    private static boolean release(ServerPlayer p, ServantEntity e, NoblePhantasm np) { return release(p, p, e, np); }

    /**
     * The Servant of {@code master} releases its Noble Phantasm at the order of {@code orderer}, who holds the
     * Master's Book of False Attendant ({@link FalseAttendantBook}); the true Master pays, as Sakura supplied Rider
     * while Shinji gave the orders. Public for tests.
     */
    public static boolean releaseNoblePhantasm(ServerPlayer master, ServerPlayer orderer) {
        ServantEntity e = body(master);
        NoblePhantasm np = e == null ? null : NoblePhantasm.primary(e.kind());
        if (np == null) { orderer.sendOverlayMessage(Component.translatable(e == null ? "message.fatemagecraft.servant_none" : "message.fatemagecraft.np_unknown").withStyle(ChatFormatting.GRAY)); return false; }
        return release(master, orderer, e, np);
    }

    /** {@code p} pays; {@code o} gives the order, hears the answer and is spared. */
    private static boolean release(ServerPlayer p, ServerPlayer o, ServantEntity e, NoblePhantasm np) {
        if (e.level().getGameTime() < e.npReady) { o.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_recovering").withStyle(ChatFormatting.GRAY)); return false; }
        if (!pay(p, np.cost)) { o.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_energy").withStyle(ChatFormatting.RED)); return false; }
        net.minecraft.world.entity.LivingEntity foe = e.getTarget();
        Vec3 dir = foe != null ? foe.getBoundingBox().getCenter().subtract(e.getEyePosition()) : o.getLookAngle();
        e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.getEyePosition().add(dir));
        e.play("noble_phantasm");
        np.release(e, dir, side(p).or(x -> x == o));
        e.npReady = e.level().getGameTime() + NP_COOLDOWN;
        o.sendSystemMessage(Component.translatable("message.fatemagecraft.np_released", Component.translatable(np.key())).withStyle(s -> s.withColor(np.color)));
        return true;
    }

    /**
     * A Servant's own moves in a fight, the Master paying: Saber lets the wind round her blade loose (Strike
     * Air) up close; Archer, at range, looses Caladbolg II from his bow; Lancer, within the spear's reach,
     * thrusts Gáe Bolg at the heart (canon: cheap enough for seven before he needs more; every 30 s a gap-fill);
     * Rider raises Blood Fort Andromeda among three foes or more, takes off Breaker Gorgon up close so her Mystic
     * Eyes see, and beyond that hurls her nail-dagger on its chain ({@link #chainDagger}); Caster, at range,
     * looses High-Speed Divine Words' Rain of Light ({@link #rainOfLight}); Assassin, within the Monohoshi Zao's
     * reach, cuts with it from where he stands (canon: "he does not have to move if he does not wish", slashing
     * "even while standing idly, without assuming any stances") and, when it is ready, looses Tsubame Gaeshi,
     * which costs his Master nothing; Berserker, within the axe-sword's reach, sweeps it through everything
     * before him with a roar ({@link #axeSword}). Gap-fills: when each comes, how often, the long cut as his
     * ordinary blow at a distance. Public for tests.
     */
    public static void combatTick(ServantEntity e) {
        net.minecraft.world.entity.LivingEntity m = e.masterEntity();
        net.minecraft.world.entity.LivingEntity foe = e.getTarget();
        if (m == null || foe == null || e.level().getGameTime() < e.airReady) return;
        double d2 = e.distanceToSqr(foe);
        NoblePhantasm move;
        int every;
        switch (e.kind()) {
            case ARTORIA -> { if (d2 > 36) return; move = NoblePhantasm.INVISIBLE_AIR; every = 12; }
            case EMIYA -> { if (d2 < 64 || d2 > 48 * 48 || !e.hasLineOfSight(foe)) return; move = NoblePhantasm.CALADBOLG_II; every = 15; }
            case CU_CHULAINN -> { if (d2 > NoblePhantasm.GAE_BOLG_RANGE * NoblePhantasm.GAE_BOLG_RANGE) return; move = NoblePhantasm.GAE_BOLG; every = 30; }
            case MEDUSA -> {
                if (e.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, e.getBoundingBox().inflate(NoblePhantasm.BLOOD_FORT_RADIUS),
                        x -> x == foe || x.isAlive() && !side(m).test(x) && (x instanceof net.minecraft.world.entity.monster.Enemy
                                || x instanceof net.minecraft.world.entity.Mob mob && (mob.getTarget() == e || mob.getTarget() == m))).size() >= 3) {
                    move = NoblePhantasm.BLOOD_FORT_ANDROMEDA; every = 120;   // a crowd of foes: the Blood Temple
                }
                else if (d2 <= 16) { move = NoblePhantasm.BREAKER_GORGON; every = 20; }
                else if (d2 <= CHAIN_RANGE * CHAIN_RANGE && e.hasLineOfSight(foe)) { chainDagger(e, foe); e.airReady = e.level().getGameTime() + 5 * 20L; return; }
                else return;
            }
            case MEDEA -> {
                long now = e.level().getGameTime();
                if (d2 < 9) { if (trofa(e, foe)) e.airReady = now + 3 * 20L; return; }   // too close: she transfers away
                if (d2 <= ATLAS_RANGE * ATLAS_RANGE && now >= e.spellReady && e.hasLineOfSight(foe) && pay(m, ATLAS_COST)) {
                    atlas(e, foe);
                    e.spellReady = now + ATLAS_EVERY * 20L;
                    e.airReady = now + 2 * 20L;
                    return;
                }
                if (d2 > RAIN_RANGE * RAIN_RANGE || !e.hasLineOfSight(foe) || !pay(m, RAIN_COST)) return;
                rainOfLight(e, foe, side(m));
                e.airReady = e.level().getGameTime() + 4 * 20L;
                return;
            }
            case SASAKI_KOJIROU -> {
                if (d2 > NoblePhantasm.TSUBAME_GAESHI_REACH * NoblePhantasm.TSUBAME_GAESHI_REACH) return;
                if (e.level().getGameTime() < e.npReady) {   // the long blade, from where he stands
                    e.doHurtTarget((ServerLevel) e.level(), foe);
                    e.airReady = e.level().getGameTime() + 20L;
                    return;
                }
                move = NoblePhantasm.TSUBAME_GAESHI; every = 1;
                e.npReady = e.level().getGameTime() + 10 * 20L;
            }
            case HERACLES -> {
                if (d2 > AXE_REACH * AXE_REACH) return;
                axeSword(e, foe, side(m));
                e.airReady = e.level().getGameTime() + 3 * 20L;
                return;
            }
            default -> { return; }
        }
        if (!pay(m, move.cost)) return;
        e.play("attack");
        move.release(e, foe.getBoundingBox().getCenter().subtract(e.getEyePosition()), side(m));
        e.airReady = e.level().getGameTime() + every * 20L;
    }

    public static final double GUARD_RANGE = 24, GUARD_REACH = 16;
    public static final float RHO_AIAS_COST = 40f;
    public static final int RHO_AIAS_PETALS = 7, RHO_AIAS_COOLDOWN = 30 * 20, VOLLEY = 3;

    /**
     * Archer shields his Master with Rho Aias: the Seven Rings that Cover the Seven Heavens (wiki "Rho Aias": Ajax's
     * shield, "the ultimate defense against thrown weapons", seven petals each "as strong as a fortress wall"; EMIYA
     * raised it against Lancer's Gáe Bolg, which broke six of the seven). When a volley ({@value #VOLLEY} or more) or
     * one great projectile (enough to break a petal) flies at his Master within {@value #GUARD_RANGE} blocks, and he
     * stands within {@value #GUARD_REACH} of them, he steps before them and raises all seven petals between them and
     * it, anchored for {@link com.fatemagecraft.projection.RhoAiasEntity#ANCHORED_TICKS} ticks; the Master pays
     * {@value #RHO_AIAS_COST}. Gap-fills (step 16): the trigger, the cost, the cooldown ({@value #RHO_AIAS_COOLDOWN}
     * ticks), the shield's length, his step before the Master. Public for tests.
     */
    public static boolean guard(ServantEntity e) {
        if (e.kind() != ServantKind.EMIYA || e.level().getGameTime() < e.rhoReady) return false;
        net.minecraft.world.entity.LivingEntity m = e.masterEntity();
        if (m == null || !m.isAlive() || e.distanceTo(m) > GUARD_REACH) return false;
        var level = (ServerLevel) e.level();
        Vec3 mc = m.getBoundingBox().getCenter();
        var friend = side(m);
        var volley = level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, m.getBoundingBox().inflate(GUARD_RANGE), p -> {
            if (p.isRemoved() || friend.test(p.getOwner())) return false;
            Vec3 v = p.getDeltaMovement(), to = mc.subtract(p.position());
            return v.lengthSqr() > 0.01 && to.lengthSqr() > 1 && v.normalize().dot(to.normalize()) > 0.9;   // aimed at the Master
        });
        float force = 0;
        for (var p : volley) force += com.fatemagecraft.projection.RhoAiasEntity.force(p);
        if (volley.size() < VOLLEY && force < com.fatemagecraft.projection.RhoAiasEntity.PETAL_STRENGTH) return false;
        if (!pay(m, RHO_AIAS_COST)) return false;
        Vec3 from = Vec3.ZERO;
        for (var p : volley) from = from.add(p.position());
        Vec3 dir = from.scale(1.0 / volley.size()).subtract(mc).normalize();
        Vec3 flat = dir.multiply(1, 0, 1).lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.multiply(1, 0, 1).normalize();
        e.teleportTo(m.getX() + flat.x * 0.8, m.getY(), m.getZ() + flat.z * 0.8);   // he steps before his Master
        e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, mc.add(dir.scale(8)));
        e.play("noble_phantasm");
        com.fatemagecraft.projection.RhoAiasEntity.raise(e, RHO_AIAS_PETALS, mc.add(dir.scale(com.fatemagecraft.projection.RhoAiasEntity.DISTANCE + 0.8)), dir, m);
        e.rhoReady = level.getGameTime() + RHO_AIAS_COOLDOWN;
        if (m instanceof ServerPlayer p) p.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_rho_aias").withStyle(s -> s.withColor(0xF0347E)));
        return true;
    }

    public static final double AXE_REACH = 4;
    public static final float AXE_SWEEP = 1.5f;

    /**
     * Berserker's axe-sword, a slab of stone "carved from the foundation of a temple": with "power and speed" he
     * overwhelms even Saber, rushing in without a thought for defence. Not a Noble Phantasm, so the Master pays
     * nothing (Mad Enhancement already doubles his upkeep). One sweep strikes all before him within reach,
     * {@value #AXE_SWEEP} times his blow, and throws them back. Gap-fills: the sweep, its reach, its strength,
     * the throw, the roar.
     */
    static void axeSword(ServantEntity e, net.minecraft.world.entity.LivingEntity foe, java.util.function.Predicate<net.minecraft.world.entity.Entity> spare) {
        var level = (ServerLevel) e.level();
        e.play("attack");
        Vec3 look = foe.position().subtract(e.position()).multiply(1, 0, 1).normalize();
        float blow = (float) e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * AXE_SWEEP;
        for (var t : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, e.getBoundingBox().inflate(AXE_REACH),
                x -> x != e && x.isAlive() && !spare.test(x) && (x == foe || x.position().subtract(e.position()).multiply(1, 0, 1).normalize().dot(look) > 0.2)
                        && x.distanceToSqr(e) <= AXE_REACH * AXE_REACH)) {
            t.hurtServer(level, level.damageSources().mobAttack(e), blow);
            com.fatemagecraft.magecraft.craft.SignatureCraft.shove(t, e.position(), 1.2, 0.4);
        }
        Vec3 at = e.position().add(look.scale(2)).add(0, 0.1, 0);
        MagicFx.shockwave(level, at, 3f, 0x5A4A3A);
        MagicFx.sparks(level, at.add(0, 1, 0), 14, 0.8, 0.4, 0.8, 0xB8A890);
        level.playSound(null, e, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.6f, 0.7f);
        level.playSound(null, e, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5f, 0.5f);
    }

    public static final double CHAIN_RANGE = 16;
    public static final float CHAIN_DAMAGE = 6f;

    /**
     * Rider's weapon, "more likely to be called a nail than a dagger", on a long chain that restrains whom it
     * pierces; best thrown from a distance (wiki). Not a Noble Phantasm, so the Master pays nothing. It pierces,
     * binds a moment, and the chain draws the foe in. Gap-fills: its damage, the binding, the pull.
     */
    static void chainDagger(ServantEntity e, net.minecraft.world.entity.LivingEntity foe) {
        e.play("attack");
        foe.hurtServer((net.minecraft.server.level.ServerLevel) e.level(), e.level().damageSources().mobAttack(e), CHAIN_DAMAGE);
        foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 3));
        com.fatemagecraft.magecraft.craft.SignatureCraft.shove(foe, e.position(), -1.4, 0.3);   // the chain draws them in
        var level = (net.minecraft.server.level.ServerLevel) e.level();
        MagicFx.stream(level, MagicFx.mote(0x9A9AA8), e.getEyePosition(), foe.getBoundingBox().getCenter(), 3);   // the chain
        MagicFx.sparks(level, foe.getBoundingBox().getCenter(), 8, 0.2, 0.2, 0.2, 0xD8D8E0);
        level.playSound(null, foe, net.minecraft.sounds.SoundEvents.CHAIN_HIT, net.minecraft.sounds.SoundSource.HOSTILE, 1.5f, 0.8f);
    }

    public static final float TEMPLE_DRAIN = 1.5f, TEMPLE_HEAL = 0.5f;
    public static final int TEMPLE_MAX = 20;

    /**
     * Territory Creation (Caster's class skill; wiki "Territory Creation", Medea A): the skill "to create a special
     * terrain that is advantageous for oneself", a Workshop for gathering magical energy; at A, a "Temple" superior to
     * a Workshop. Medea made Ryuudou Temple hers and drew the life force of the people of Fuyuki through it, leaving
     * them in comas. Here, while Medea stands in her Master's claimed Workshop, each second she draws on every person
     * in it not of her side (villagers and players, up to {@value #TEMPLE_MAX}): they are left weak and hungry, a
     * player's Od drained by {@value #TEMPLE_DRAIN}, and her Master gains {@value #TEMPLE_DRAIN} Mana for each (paying
     * her upkeep), she {@value #TEMPLE_HEAL} health. Gap-fills (step 16): the Master's Workshop as her Temple, the
     * numbers, who counts as people, weakness and hunger for the coma. Returns how many she drew on. Public for tests.
     */
    public static int territory(ServantEntity e) {
        if (e.kind() != ServantKind.MEDEA) return 0;
        ServerPlayer m = e.masterPlayer();
        if (m == null || !e.contracted()) return 0;
        var at = ModAttachments.get(m).workshop().orElse(null);
        var level = (ServerLevel) e.level();
        if (at == null || at.dimension() != level.dimension()
                || !(level.getBlockEntity(at.pos()) instanceof com.fatemagecraft.field.WorkshopBlockEntity w)
                || !w.isActive() || !w.contains(e.blockPosition())) return 0;
        var friend = side(m);
        var people = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(at.pos()).inflate(w.radius()),
                x -> x.isAlive() && !friend.test(x) && w.contains(x.blockPosition())
                        && (x instanceof net.minecraft.world.entity.npc.villager.AbstractVillager || x instanceof net.minecraft.world.entity.player.Player));
        int n = Math.min(people.size(), TEMPLE_MAX);
        for (int i = 0; i < n; i++) {
            var t = people.get(i);
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1, false, false, true));
            t.addEffect(new MobEffectInstance(MobEffects.HUNGER, 60, 0, false, false, true));
            if (t instanceof ServerPlayer tp) { MagusData td = ModAttachments.get(tp); td.setOd(Math.max(0, td.od() - TEMPLE_DRAIN)); }
            MagicFx.stream(level, MagicFx.mote(0xB89CFF), t.getBoundingBox().getCenter(), e.getEyePosition(), 1.5);
        }
        if (n > 0) {
            MagusData d = ModAttachments.get(m);
            d.setMana(Math.min(d.manaCapacity(), d.mana() + n * TEMPLE_DRAIN));
            e.heal(n * TEMPLE_HEAL);
            MagicFx.glyphs(level, e.position().add(0, 0.2, 0), 8, 1.2, 0x8A5AE0);
        }
        return n;
    }

    public static final double ATLAS_RANGE = 8, TROFA_DISTANCE = 10;
    public static final float ATLAS_COST = 10f, ATLAS_DAMAGE = 4f;
    public static final int ATLAS_TICKS = 60, ATLAS_EVERY = 15;

    /**
     * Medea's Atlas (圧迫, "pressure"): magecraft of the Age of Gods that presses its target down where it stands. Its
     * foe is crushed against the ground and held ({@value #ATLAS_TICKS} ticks of Slowness V, {@value #ATLAS_DAMAGE}
     * harm); magecraft, so a Servant's Magic Resistance may turn it aside (that share of the time). Gap-fills (step 16):
     * its whole form, numbers and reach ({@value #ATLAS_RANGE}), the Master paying {@value #ATLAS_COST}, every
     * {@value #ATLAS_EVERY} s. Public for tests; returns whether it took.
     */
    public static boolean atlas(ServantEntity e, net.minecraft.world.entity.LivingEntity foe) {
        var level = (ServerLevel) e.level();
        e.play("noble_phantasm");
        Vec3 at = foe.position();
        MagicFx.glyphs(level, at.add(0, foe.getBbHeight() + 0.6, 0), 16, 0.6, 0x8A5AE0);   // the circle overhead
        MagicFx.shockwave(level, at.add(0, 0.1, 0), 2f, 0xB89CFF);
        level.playSound(null, foe, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1f, 0.5f);
        if (foe instanceof ServantEntity s && foe.getRandom().nextFloat() < s.kind().magicResistance()) {
            MagicFx.sparks(level, foe.getBoundingBox().getCenter(), 10, 0.3, 0.3, 0.3, s.kind().color);
            return false;
        }
        foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ATLAS_TICKS, 4));
        foe.setDeltaMovement(0, -1, 0);
        foe.needsSync = true;
        foe.hurtServer(level, level.damageSources().indirectMagic(e, e), ATLAS_DAMAGE);
        return true;
    }

    /**
     * Medea's Trofa (空間転移, spatial transfer): she moves herself in an instant (canon: Caster "uses spatial transfer"
     * freely, a Magic-level feat in the modern age). Here, a foe come within three blocks, she transfers
     * {@value #TROFA_DISTANCE} blocks away from it, keeping her height. Gap-fills (step 16): when, how far, free of cost.
     * Public for tests.
     */
    public static boolean trofa(ServantEntity e, net.minecraft.world.entity.LivingEntity foe) {
        Vec3 away = e.position().subtract(foe.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4) away = new Vec3(1, 0, 0);
        double turn = (e.getRandom().nextDouble() - 0.5) * Math.PI / 2;
        Vec3 dir = away.normalize().yRot((float) turn);
        Vec3 to = e.position().add(dir.scale(TROFA_DISTANCE));
        var level = (ServerLevel) e.level();
        MagicFx.motes(level, e.position().add(0, 1, 0), 30, 0.4, 0.06, 0xC89CFF);
        e.teleportTo(to.x, e.getY(), to.z);
        MagicFx.motes(level, e.position().add(0, 1, 0), 30, 0.4, 0.06, 0xC89CFF);
        level.playSound(null, e, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.8f, 1.4f);
        return true;
    }

    public static final double RAIN_RANGE = 32;
    public static final float RAIN_COST = 12f, RAIN_DAMAGE = 7f;
    public static final int RAIN_BEAMS = 5;

    /**
     * High-Speed Divine Words (A): magecraft of the Age of Gods with a single word. Her main attack, Rain of
     * Light (Machia Hecatic Graea): "a volley of rapidly fired beams of light", each of A-rank power, fired in
     * rapid succession "after simply targeting the enemy with her wand", like "a bombing raid that leaves the
     * ground scorching red" (wiki "Medea"). Magecraft, so Magic Resistance blunts it (canon: hers cannot touch
     * Saber). Gap-fills: the volley's size, each beam's damage, its splash, the Master paying for it (canon: she
     * draws on her Temple), its reach.
     */
    static void rainOfLight(ServantEntity e, net.minecraft.world.entity.LivingEntity foe, java.util.function.Predicate<net.minecraft.world.entity.Entity> spare) {
        var level = (ServerLevel) e.level();
        e.play("noble_phantasm");   // the wand raised
        Vec3 aim = foe.getBoundingBox().getCenter();
        Vec3 from = e.getEyePosition().add(0, 0.6, 0);
        java.util.Map<net.minecraft.world.entity.LivingEntity, Integer> hits = new java.util.HashMap<>();
        for (int i = 0; i < RAIN_BEAMS; i++) {
            Vec3 at = aim.add((level.getRandom().nextDouble() - 0.5) * 2.4, (level.getRandom().nextDouble() - 0.5) * 1.2, (level.getRandom().nextDouble() - 0.5) * 2.4);
            MagicFx.beam(e, at, 6 + 2 * i, 0xB89CFF, 0.6f);
            for (var t : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(1.5),
                    x -> x != e && x.isAlive() && !spare.test(x)))
                hits.merge(t, 1, Integer::sum);
            MagicFx.sparks(level, at, 10, 0.4, 0.2, 0.4, 0xE0D0FF);
        }
        // the beams land as one blow, so no beam is lost to the target's moment of invulnerability
        hits.forEach((t, n) -> t.hurtServer(level, level.damageSources().indirectMagic(e, e), RAIN_DAMAGE * n));
        MagicFx.glyphs(level, from, 10, 0.5, 0x8A5AE0);
        level.playSound(null, e, SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.HOSTILE, 1.5f, 1.4f);
        level.playSound(null, foe, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 1.5f, 0.7f);
    }

    /**
     * Rule Breaker's betrayal of a contract: {@code s}'s contract is wiped clean, and with {@code taker} (a
     * Caster's Master) named, she takes it as her own, its Master's Command Spells passing to her side (wiki
     * "Rule Breaker": "giving full control of the Master's Command Spells to Caster").
     */
    static void severContract(ServantEntity s, ServerPlayer taker) {
        ServerPlayer was = s.masterPlayer();
        if (was != null && was == taker) return;
        if (s.masterEntity() instanceof NpcMaster n && !s.held() && s.contracted()) n.lostServant();
        if (was != null && !s.held() && s.contracted()) {
            if (taker != null) CommandSpells.seize(was, taker);
            release(was, "severed");
        }
        s.holdFor(taker == null ? null : taker.getUUID(), null);
        if (taker != null) taker.sendSystemMessage(Component.translatable("message.fatemagecraft.servant_taken",
                Component.translatable(s.kind().servantClass.key())).withStyle(st -> st.withColor(ServantKind.MEDEA.color)));
    }

    /** A Command Spell's order to the Servant; false if there is no Servant to obey it. */
    static boolean order(ServerPlayer p, CommandSpells.Order order) {
        if (!bond(p).bound()) return false;
        ServantEntity e = switch (order) {
            case COME -> {
                ServantEntity s = materialize(p);
                if (s != null) s.teleportTo(p.getX(), p.getY(), p.getZ());
                yield s;
            }
            default -> body(p);
        };
        switch (order) {
            case CUT_WORMS -> {   // the worms implanted in the Servant cut off
                if (e != null && com.fatemagecraft.matou.Puppets.of(e).bound()) {
                    e.setData(ModAttachments.PUPPET, com.fatemagecraft.matou.Puppet.NONE);
                    e.setTarget(null);
                    MagicFx.curse(p.level(), e.position().add(0, 1, 0), 30, 0.5, 0.05);
                }
            }
            case STRENGTHEN -> {
                if (e == null) return false;
                e.addEffect(new MobEffectInstance(MobEffects.STRENGTH, STRENGTHEN_TICKS, 1));
                e.addEffect(new MobEffectInstance(MobEffects.SPEED, STRENGTHEN_TICKS, 1));
                e.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, STRENGTHEN_TICKS, 0));
            }
            case STAND_DOWN -> {
                setBond(p, bond(p).withStandDown(p.level().getGameTime() + STAND_DOWN_TICKS));
                if (e != null) e.setTarget(null);
            }
            default -> {}
        }
        if (e != null) MagicFx.glyphs(p.level(), e.position().add(0, 1, 0), 18, 0.5, CommandSpells.SEAL);
        return true;
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onTick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) upkeep(p);
        }

        /** Out of the world, or to another level: the Servant goes with its Master in spirit form. */
        /** A borrowed God Hand: its magus does not die this time. */
        @SubscribeEvent
        public static void onDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
            if (event.getEntity() instanceof ServerPlayer p && BorrowedPhantasmItem.godHand(p)) event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
            if (event.getEntity() instanceof ServerPlayer p) astralize(p);
        }

        @SubscribeEvent
        public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer p) || bond(p).body().isEmpty()) return;
            ServantBond b = bond(p);
            ServerLevel from = p.level().getServer().getLevel(event.getFrom());
            if (from != null && from.getEntity(b.body().get()) instanceof ServantEntity old) old.discard();
            setBond(p, b.withBody(Optional.empty(), b.health()));
        }
    }
}
