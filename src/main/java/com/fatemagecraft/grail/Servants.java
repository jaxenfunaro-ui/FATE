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
        e.discard();
    }

    /** Spirit form and back. */
    public static void toggleForm(ServerPlayer p) {
        if (!bond(p).bound()) return;
        if (bond(p).spirit()) materialize(p); else astralize(p);
    }

    /** The contract ends: the Servant is gone, and a regular Master's Command Spells go back to the Grail. */
    static void release(ServerPlayer p, String why) {
        ServantBond b = bond(p);
        if (!b.bound()) return;
        setBond(p, ServantBond.NONE);
        p.getPersistentData().remove(STARVED);
        CommandSpells.lose(p);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.servant_" + why).withStyle(ChatFormatting.GRAY));
    }

    /** The Servant was slain. */
    static void fallen(ServantEntity e) {
        ServerPlayer m = e.masterPlayer();
        MagicFx.motes((ServerLevel) e.level(), e.position().add(0, 1, 0), 60, 0.6, 0.12, 0xF2D675);
        if (m != null && !e.held() && e.contracted()) release(m, "fallen");
    }

    /** A Servant with no Master to anchor it returns to the Throne of Heroes. */
    static void returnToThrone(ServantEntity e) {
        MagicFx.motes((ServerLevel) e.level(), e.position().add(0, 1, 0), 60, 0.6, 0.12, 0xF2D675);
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

    /** Pays {@code cost} from Mana and then Od, all or nothing. */
    static boolean pay(ServerPlayer p, float cost) {
        MagusData d = ModAttachments.get(p);
        if (d.mana() + d.od() < cost) return false;
        float fromMana = Math.min(d.mana(), cost);
        d.setMana(d.mana() - fromMana);
        d.setOd(d.od() - (cost - fromMana));
        return true;
    }

    /** Whether {@code e} is the Master's side: the Master or a Servant of theirs. */
    static java.util.function.Predicate<net.minecraft.world.entity.Entity> side(ServerPlayer p) {
        return e -> e == p || e instanceof ServantEntity s && s.master().map(p.getUUID()::equals).orElse(false);
    }

    public static final int NP_COOLDOWN = 60 * 20;

    /**
     * The Master orders the true name released: the Servant's Noble Phantasm at its foe, or where the Master
     * looks, the Master paying its magical energy (canon: a Master who cannot supply it, as Shirou could not,
     * leaves the Servant unable to). Public for tests.
     */
    public static boolean releaseNoblePhantasm(ServerPlayer p) {
        ServantEntity e = body(p);
        if (e == null) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.servant_none").withStyle(ChatFormatting.GRAY)); return false; }
        NoblePhantasm np = NoblePhantasm.primary(e.kind());
        if (np == null) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_unknown").withStyle(ChatFormatting.GRAY)); return false; }
        if (e.level().getGameTime() < e.npReady) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_recovering").withStyle(ChatFormatting.GRAY)); return false; }
        if (!pay(p, np.cost)) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_energy").withStyle(ChatFormatting.RED)); return false; }
        net.minecraft.world.entity.LivingEntity foe = e.getTarget();
        Vec3 dir = foe != null ? foe.getBoundingBox().getCenter().subtract(e.getEyePosition()) : p.getLookAngle();
        e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.getEyePosition().add(dir));
        e.play("noble_phantasm");
        np.release(e, dir, side(p));
        e.npReady = e.level().getGameTime() + NP_COOLDOWN;
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.np_released", Component.translatable(np.key())).withStyle(s -> s.withColor(np.color)));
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
     * which costs his Master nothing. Gap-fills: when each comes, how often, the long cut as his ordinary blow
     * at a distance. Public for tests.
     */
    public static void combatTick(ServantEntity e) {
        ServerPlayer m = e.masterPlayer();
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
                if (d2 < 9 || d2 > RAIN_RANGE * RAIN_RANGE || !e.hasLineOfSight(foe) || !pay(m, RAIN_COST)) return;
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
            default -> { return; }
        }
        if (!pay(m, move.cost)) return;
        e.play("attack");
        move.release(e, foe.getBoundingBox().getCenter().subtract(e.getEyePosition()), side(m));
        e.airReady = e.level().getGameTime() + every * 20L;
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
