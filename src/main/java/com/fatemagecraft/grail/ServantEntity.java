package com.fatemagecraft.grail;

import com.fatemagecraft.registry.ModAttachments;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/**
 * A Servant: "Spirits made into special familiars of the highest rank ... bound to the Master" (TYPE-MOON wiki
 * "Servant"). One entity type for all seven; its {@link ServantKind} sets its parameters and its skin. It follows
 * its Master, fights what the Master fights or what strikes the Master, and turns the Master's magecraft aside
 * by its Magic Resistance. The contract, spirit form and upkeep live in {@link Servants}.
 */
public class ServantEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ServantEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.run");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.attack");
    private static final RawAnimation NOBLE_PHANTASM = RawAnimation.begin().thenPlay("animation.noble_phantasm");
    /** Ticks a Servant with no Master to supply it lasts, before Independent Action [gap-fill]. */
    public static final int MASTERLESS_TICKS = 60 * 20;

    private final AnimatableInstanceCache geo = GeckoLibUtil.createInstanceCache(this);
    private UUID master;
    private int masterless;
    /**
     * Held by a Caster, not by its Master's own contract: Medea is the Master of a Servant she summoned
     * (Sasaki Kojirou) or took with Rule Breaker. It answers to her Master's side and lasts while her Master
     * holds her. Gap-fill: her Master's contract with her stands in for her own with it.
     */
    boolean held;
    /** The gate a Servant is bound to (Kojirou, summoned with Ryuudou Temple's mountain gate); null if none. */
    net.minecraft.core.BlockPos gate;
    /** How far from its gate a bound Servant may go [gap-fill]. */
    public static final double GATE_RADIUS = 8;
    /** Game times when its Noble Phantasm and its own move in a fight ({@link Servants#combatTick}) are ready again. */
    public long npReady, airReady;
    /** Game time when EMIYA can raise Rho Aias before his Master again ({@link Servants#guard}). */
    public long rhoReady;
    /** Game time when Medea's Atlas is ready again ({@link Servants#atlas}). */
    public long spellReady;
    /** God Hand (Heracles): lives left, this one included, and the attacks that have killed him once ({@link #attackKind}). */
    public int lives;
    public final java.util.Set<String> godHandProof = new java.util.HashSet<>();
    private float overkill;
    /** Heracles stands 253 cm, the others about a player's height [gap-fill: one scale for his body and hitbox]. */
    public static final float HERACLES_SCALE = 1.4f;

    public ServantEntity(EntityType<? extends ServantEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, 0);
    }

    public ServantKind kind() { return ServantKind.values()[Math.clamp(entityData.get(KIND), 0, ServantKind.values().length - 1)]; }

    public Optional<UUID> master() { return Optional.ofNullable(master); }

    /** Binds this body to a kind and a Master, its parameters set from the kind. */
    public void bind(ServantKind kind, UUID masterId) {
        entityData.set(KIND, kind.ordinal());
        master = masterId;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.health());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.damage());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(kind.speed());
        getAttribute(Attributes.ARMOR).setBaseValue(kind.armor());
        setHealth(getMaxHealth());
        lives = kind == ServantKind.HERACLES ? NoblePhantasm.GOD_HAND_LIVES : 0;
        godHandProof.clear();
    }

    /**
     * Swallowed by the black mud, Artoria is blackened: Saber Alter, her parameters hers, her contract the same
     * (canon: Saber Alter stays Sakura's Saber). Gap-fill: at once, at full health.
     */
    public void blacken() {
        if (kind() != ServantKind.ARTORIA || !(level() instanceof ServerLevel sl)) return;
        UUID m = master;
        boolean wasHeld = held;
        net.minecraft.core.BlockPos g = gate;
        bind(ServantKind.ARTORIA_ALTER, m);
        held = wasHeld;
        gate = g;
        ServerPlayer p = masterPlayer();
        if (p != null && contracted()) p.setData(ModAttachments.SERVANT, p.getData(ModAttachments.SERVANT).withKind(ServantKind.ARTORIA_ALTER));
        if (masterEntity() instanceof NpcMaster n && getUUID().equals(n.servant())) n.servantBecame(ServantKind.ARTORIA_ALTER);
        Vec3 c = getBoundingBox().getCenter();
        com.fatemagecraft.vfx.MagicFx.curse(sl, c, 60, 0.6, 0.06);
        com.fatemagecraft.vfx.MagicFx.shockwave(sl, position().add(0, 0.1, 0), 4f, BlackMudBlock.EVIL_RED);
        sl.playSound(null, this, net.minecraft.sounds.SoundEvents.WITHER_SPAWN, net.minecraft.sounds.SoundSource.HOSTILE, 1f, 1.4f);
        if (p != null) p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.fatemagecraft.servant_blackened")
                .withStyle(st -> st.withColor(BlackMudBlock.EVIL_RED)));
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        var d = super.getDefaultDimensions(pose);
        return kind() == ServantKind.HERACLES ? d.scale(HERACLES_SCALE) : d;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (KIND.equals(key)) refreshDimensions();
    }

    /** God Hand as one string, lives then what he is proof against (kept through spirit form and saves). */
    String godHand() { return lives + ";" + String.join(",", godHandProof); }

    void godHand(String saved) {
        if (saved.isEmpty()) return;
        String[] p = saved.split(";", 2);
        lives = Integer.parseInt(p[0]);
        godHandProof.clear();
        if (p.length > 1 && !p[1].isEmpty()) godHandProof.addAll(java.util.List.of(p[1].split(",")));
    }

    /** "The attack": its damage type and who dealt it (a Servant by kind, a player by the item in hand, else by creature). */
    public static String attackKind(DamageSource source) {
        String type = source.typeHolder().unwrapKey().map(k -> k.identifier().toString()).orElse("?");
        Entity by = source.getEntity();
        String who = by == null ? "-" : by instanceof ServantEntity s ? s.kind().id()
                : by instanceof Player p ? net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString()
                : EntityType.getKey(by.getType()).toString();
        return type + "/" + who;
    }

    public ServerPlayer masterPlayer() {
        return master != null && level() instanceof ServerLevel sl ? sl.getServer().getPlayerList().getPlayer(master) : null;
    }

    /** The Master, player or NPC ({@link NpcMaster}), if it is in this level. */
    public LivingEntity masterEntity() {
        ServerPlayer p = masterPlayer();
        if (p != null || master == null) return p;
        return level().getEntity(master) instanceof NpcMaster n && n.isAlive() ? n : null;
    }

    /** Whether the Master's contract still names this body (or, held by a Caster, still names her). */
    public boolean contracted() {
        ServerPlayer m = masterPlayer();
        if (m == null) return masterEntity() instanceof NpcMaster n
                && (held ? n.servantKind() == ServantKind.MEDEA : getUUID().equals(n.servant()));
        ServantBond b = m.getData(ModAttachments.SERVANT);
        return held ? b.kind().map(ServantKind.MEDEA::equals).orElse(false) : b.body().map(getUUID()::equals).orElse(false);
    }

    public boolean held() { return held; }

    /** Who holds its Master's Book of False Attendant, and until when that holds (refreshed while it is carried). */
    private UUID commander;
    private long commandUntil;

    /** {@code holder} of the Master's Book of False Attendant commands it until {@code until}. */
    public void commandBy(LivingEntity holder, long until) {
        commander = holder.getUUID();
        commandUntil = until;
    }

    /**
     * Whom it follows and defends: the carrier whose Crest Worm is implanted in it (step 16; canon: implanted worms
     * hold even a Servant), else whoever carries its Master's Book of False Attendant, else its Master.
     */
    public LivingEntity leader() {
        if (level() instanceof ServerLevel sl) {
            String worm = com.fatemagecraft.matou.Puppets.of(this).master();
            if (!worm.isEmpty() && sl.getServer().getPlayerList().getPlayer(UUID.fromString(worm)) instanceof ServerPlayer w && w.level() == sl) return w;
            if (commander != null && sl.getGameTime() < commandUntil
                    && sl.getServer().getPlayerList().getPlayer(commander) instanceof ServerPlayer c && c.level() == sl) return c;
        }
        return masterEntity();
    }

    public net.minecraft.core.BlockPos gate() { return gate; }

    /** Held by the Caster of {@code casterMaster}'s side, bound to {@code gate} if not null. */
    void holdFor(UUID casterMaster, net.minecraft.core.BlockPos gate) {
        master = casterMaster;
        held = casterMaster != null;
        this.gate = gate;
        masterless = 0;
        setTarget(null);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(4, new FollowMaster());
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendMaster());
        targetSelector.addGoal(2, new HurtByTargetGoal(this));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (master != null && target.getUUID().equals(master)) return false;
        if (target instanceof ServantEntity s && master != null && master.equals(s.master)) return false;
        ServerPlayer m = masterPlayer();
        if (m != null && level().getGameTime() < m.getData(ModAttachments.SERVANT).standDown()) return false;
        return super.canAttack(target);
    }

    /** Plays one of its action animations ("attack", "noble_phantasm") for those watching. */
    public void play(String anim) {
        try {
            triggerAnim("action", anim);
        } catch (UnsupportedOperationException headless) {
            // shortcut: the game-test server's mock players cannot take GeckoLib's payload; nobody is watching there
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        play("attack");
        return super.doHurtTarget(level, target);
    }

    /**
     * Magic Resistance turns aside that share of magecraft. Cú Chulainn's Protection from Arrows (B) turns
     * aside anything thrown or shot, Noble Phantasms too, but not what explodes where it lands (wiki).
     * Gap-fill: he turns them aside even unseen (canon: he read Hassan's dirks from the dark by sound and intent).
     */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (lives > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && (amount < NoblePhantasm.GOD_HAND_RANK_A || godHandProof.contains(attackKind(source)))) {
            // God Hand: "B or lower", or what killed him once, does nothing to him
            com.fatemagecraft.vfx.MagicFx.sparks(level, getBoundingBox().getCenter(), 6, 0.4, 0.6, 0.4, NoblePhantasm.GOD_HAND.color);
            level.playSound(null, this, net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.HOSTILE, 0.4f, 0.6f);
            return false;
        }
        overkill = amount - getHealth();
        if (kind() == ServantKind.CU_CHULAINN && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
                && !source.is(DamageTypeTags.IS_EXPLOSION)) {
            com.fatemagecraft.vfx.MagicFx.sparks(level, source.getDirectEntity().position(), 10, 0.2, 0.2, 0.2, 0xD8E0F0);
            level.playSound(null, this, net.minecraft.sounds.SoundEvents.SHIELD_BLOCK.value(), net.minecraft.sounds.SoundSource.HOSTILE, 1f, 1.3f);
            return false;
        }
        if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypeTags.WITCH_RESISTANT_TO))
            amount *= 1 - kind().magicResistance();
        float before = getHealth();
        boolean hurt = super.hurtServer(level, source, amount);
        // Verg Avesta: a wound Angra Mainyu lives through goes back to who dealt it (not to another Avenger, or round they'd go)
        if (hurt && kind() == ServantKind.ANGRA_MAINYU && isAlive() && before > getHealth() && source.getEntity() instanceof LivingEntity by
                && by != this && !(by instanceof ServantEntity s && s.kind() == ServantKind.ANGRA_MAINYU))
            NoblePhantasm.returnWounds(level, this, by, before - getHealth());
        return hurt;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel)) return;
        if (tickCount % 5 == 0) { Servants.combatTick(this); Servants.guard(this); }
        if (tickCount % 20 != 0) return;
        Servants.territory(this);
        if (gate != null && distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(gate)) > GATE_RADIUS * GATE_RADIUS) {
            teleportTo(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5);   // he cannot leave the gate
            setTarget(null);
        }
        if (contracted()) { masterless = 0; return; }
        // No Master to supply it: it lasts a while, Independent Action longer, then returns to the Throne.
        masterless += 20;
        Rank ia = kind().skill("independent_action");
        int limit = ia == null ? MASTERLESS_TICKS : Math.round(MASTERLESS_TICKS * 2 * ia.value());
        if (masterless >= limit) Servants.returnToThrone(this);
    }

    @Override
    public void die(DamageSource source) {
        if (lives > 0 && level() instanceof ServerLevel sl) {
            lives -= 1 + (int) (Math.max(0, overkill) / getMaxHealth());   // a great blow takes more than one life
            if (lives > 0) {   // God Hand: he rises again, proof against what killed him
                godHandProof.add(attackKind(source));
                setHealth(getMaxHealth());
                Vec3 c = getBoundingBox().getCenter();
                com.fatemagecraft.vfx.MagicFx.shockwave(sl, position().add(0, 0.1, 0), 4f, NoblePhantasm.GOD_HAND.color);
                com.fatemagecraft.vfx.MagicFx.glyphs(sl, c, 24, 1.0, NoblePhantasm.GOD_HAND.color);
                com.fatemagecraft.vfx.MagicFx.motes(sl, c, 40, 0.8, 0.1, 0xFFE8B0);
                sl.playSound(null, this, net.minecraft.sounds.SoundEvents.RAVAGER_ROAR, net.minecraft.sounds.SoundSource.HOSTILE, 2f, 0.6f);
                play("noble_phantasm");
                return;
            }
            lives = 0;
        }
        super.die(source);
        if (level() instanceof ServerLevel) Servants.fallen(this);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("kind", entityData.get(KIND));
        if (master != null) output.putString("master", master.toString());
        output.putInt("masterless", masterless);
        output.putBoolean("held", held);
        if (gate != null) output.putLong("gate", gate.asLong());
        if (kind() == ServantKind.HERACLES) output.putString("god_hand", godHand());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(KIND, input.getIntOr("kind", 0));
        String m = input.getStringOr("master", "");
        master = m.isEmpty() ? null : UUID.fromString(m);
        masterless = input.getIntOr("masterless", 0);
        held = input.getBooleanOr("held", false);
        long g = input.getLongOr("gate", Long.MIN_VALUE);
        gate = g == Long.MIN_VALUE ? null : net.minecraft.core.BlockPos.of(g);
        godHand(input.getStringOr("god_hand", ""));
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    // ---- animation ----------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<ServantEntity>("main", 4,
                test -> test.setAndContinue(!test.isMoving() ? IDLE : getDeltaMovement().horizontalDistanceSqr() > 0.02 ? RUN : WALK)));
        controllers.add(new AnimationController<ServantEntity>("action", 0, test -> com.geckolib.animation.object.PlayState.STOP)
                .triggerableAnim("attack", ATTACK).triggerableAnim("noble_phantasm", NOBLE_PHANTASM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return geo; }

    // ---- goals --------------------------------------------------------------------------------

    /** Keeps near the Master; too far, and it is simply beside them again. */
    final class FollowMaster extends Goal {
        FollowMaster() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override
        public boolean canUse() {
            LivingEntity m = leader();
            return m != null && gate == null && getTarget() == null && m.level() == level() && distanceToSqr(m) > 36;
        }

        @Override
        public void tick() {
            LivingEntity m = leader();
            if (m == null) return;
            if (distanceToSqr(m) > 24 * 24) teleportTo(m.getX(), m.getY(), m.getZ());
            else getNavigation().moveTo(m, 1.1);
        }
    }

    /** Strikes whatever strikes the Master, or whatever the Master strikes. */
    final class DefendMaster extends TargetGoal {
        private LivingEntity found;

        DefendMaster() {
            super(ServantEntity.this, false);
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            LivingEntity m = leader();
            if (m == null) return false;
            LivingEntity hit = m.getLastHurtByMob() != null ? m.getLastHurtByMob() : m.getLastHurtMob();
            found = hit != null && hit.isAlive() && hit != ServantEntity.this && ServantEntity.this.canAttack(hit) ? hit : null;
            return found != null;
        }

        @Override
        public void start() {
            mob.setTarget(found);
            super.start();
        }
    }
}
