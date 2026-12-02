package com.fatemagecraft.vampire;

import com.fatemagecraft.church.SeventhScriptureItem;
import com.fatemagecraft.mysticcode.BlackKeyEntity;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Nrvnqsr Chaos (ネロ・カオス), tenth of the Twenty-seven Dead Apostle Ancestors (TYPE-MOON wiki):
 * once the alchemist Fabro Rowan, now "a living mass of chaotic matter" holding 666 beasts in the
 * Reality Marble inside his own body, the Lair of the Beast King. "The number of beasts he has
 * absorbed gives him an equal number of lives, so he can be called both 'one and 666'."
 * <ul>
 *   <li><b>Lives</b>: his body "is only chaos in a human shape"; a blow to it costs one life, a
 *       bane (holy, fire, a Black Key) a few, the Seventh Holy Scripture many. At none he dies.</li>
 *   <li><b>Beasts</b>: he looses {@link ChaosBeast}s that carry lives; slain, they crawl home as
 *       {@link ChaosPuddle}s unless destroyed on the way. Called back, they rejoin him.</li>
 *   <li><b>Beasts from the body</b>: "a crocodile large enough to swallow a man whole emerge[s]
 *       from his stomach" at close range.</li>
 *   <li><b>Soil of Genesis</b>: the Age-of-Gods cage Roa taught him, pinning and swallowing a
 *       target; the lives in it are away from him until it ends.</li>
 *   <li><b>999th Beast</b>: hard pressed, he condenses into "one ultimate form"; the lives it
 *       uses are spent.</li>
 *   <li><b>Devour</b>: what he kills becomes him; "Magi become better for him as the quantity and
 *       quality of their Magic Circuits increase".</li>
 *   <li>He has "conquered the weakness against sunlight" but "is still weakened during the day",
 *       and his Mystic Eyes of Enchantment are "notably weak".</li>
 * </ul>
 * Life costs, cooldowns and thresholds are a gap-fill. How he comes into the world is still to
 * be decided: for now he is summoned.
 */
public class NrvnqsrChaos extends DeadApostle {
    public static final int LIVES = 666;
    public static final int MAW_COOLDOWN = 80, SOIL_COOLDOWN = 400, LOOSE_COOLDOWN = 100;
    public static final int SOIL_LIVES = 100, SOIL_TICKS = 120;
    public static final int SERIOUS_AT = 400, BEAST_999_AT = 250, BEAST_999_LIVES = 560;
    public static final float MAW_DAMAGE = 16f;

    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(),
            Component.translatable("entity.fatemagecraft.nrvnqsr_chaos"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_20);
    private int lives = LIVES, away;
    private int mawCooldown, soilCooldown = 100, looseCooldown = 40, soilReturn;
    private boolean spidersLoosed, condensed;
    private @Nullable UUID vessel;

    public NrvnqsrChaos(EntityType<? extends NrvnqsrChaos> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCustomName(Component.translatable("entity.fatemagecraft.nrvnqsr_chaos"));
    }

    public static AttributeSupplier.Builder attributes() {
        return DeadApostle.attributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    public int lives() { return lives; }

    public void setLives(int lives) { this.lives = Math.clamp(lives, 1, LIVES); }

    /** What chaos cannot simply reform around: fire, holy rites, Black Keys, the Seventh Holy Scripture. */
    public static boolean bane(DamageSource source, Entity target) {
        return source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)
                || source.getDirectEntity() instanceof BlackKeyEntity || target.entityTags().contains(SeventhScriptureItem.DISPERSED);
    }

    /** Lives a blow costs him. */
    public static int livesLost(DamageSource source, Entity target) {
        if (target.entityTags().contains(SeventhScriptureItem.DISPERSED)) return 60;
        return bane(source, target) ? 4 : 1;
    }

    @Override public boolean isLord() { return true; }
    @Override public float restore() { return 0; }   // no Curse of Restoration: his flesh simply reforms
    @Override public boolean mist(ServerLevel level) { return false; }
    @Override protected boolean raisesDead() { return false; }   // he makes no Dead: he eats
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (vessel != null) return false;   // he is the 999th Beast now
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);   // /kill, the void
        boolean dispersing = entityTags().contains(SeventhScriptureItem.DISPERSED);
        // chaos does not drown, choke or break its bones: only a foe's blow or a bane costs a life
        if (source.getEntity() == null && !bane(source, this)) return false;
        // the blow lands (flinch, knockback, grace ticks) but the chaos reforms around it
        if (!super.hurtServer(level, source, 0.01f) && !dispersing) return false;
        setHealth(getMaxHealth());
        lives -= livesLost(source, this);
        MagicFx.curse(level, position().add(0, 1.2, 0), 8, 0.4, 0.03);
        if (lives <= 0) {
            lives = 0;
            setHealth(0.01f);
            setInvulnerableTime(0);
            return super.hurtServer(level, source, 100f);
        }
        return true;
    }

    /** Lives come home: a beast that rejoins him, or the chaos of a slain one. */
    public void absorb(int returning, boolean puddle) {
        lives = Math.min(LIVES, lives + returning);
        if (level() instanceof ServerLevel sl) MagicFx.curse(sl, position().add(0, 1, 0), puddle ? 12 : 6, 0.5, 0.02);
    }

    /** Spends lives on a beast and looses it beside him. */
    public @Nullable ChaosBeast loose(ChaosBeast.Kind kind, @Nullable LivingEntity target) {
        if (!(level() instanceof ServerLevel sl) || lives <= kind.lives) return null;
        ChaosBeast beast = ModEntities.CHAOS_BEASTS.get(kind).get().create(sl, EntitySpawnReason.MOB_SUMMONED);
        if (beast == null) return null;
        double a = getRandom().nextDouble() * Math.PI * 2;
        beast.snapTo(getX() + Math.cos(a) * 1.5, getY() + (kind.flies ? 1.5 : 0), getZ() + Math.sin(a) * 1.5, getYRot(), 0);
        beast.bindTo(this, kind.lives);
        lives -= kind.lives;
        if (target != null) beast.setTarget(target);
        sl.addFreshEntity(beast);
        MagicFx.curse(sl, beast.position().add(0, kind.height * 0.5, 0), 10, kind.width * 0.5, 0.03);
        return beast;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel sl) || !isAlive()) return;
        bar.setProgress(lives / (float) LIVES);
        if (vessel != null) { ride(sl); return; }
        if (mawCooldown > 0) mawCooldown--;
        if (soilCooldown > 0) soilCooldown--;
        if (looseCooldown > 0) looseCooldown--;
        if (soilReturn > 0 && --soilReturn == 0) { absorb(away, false); away = 0; }
        if (tickCount % 40 == 0 && sl.isBrightOutside() && sl.canSeeSky(blockPosition())) {
            addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, false));
            addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, false, false));
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) return;
        double d = distanceTo(target);
        if (lives <= BEAST_999_AT && !condensed) { condense(sl, target); return; }
        if (d <= 3.5 && mawCooldown == 0) maw(sl, target);
        else if (d >= 4 && d <= 20 && soilCooldown == 0 && lives > SOIL_LIVES * 2 && hasLineOfSight(target)) soil(sl, target);
        if (looseCooldown == 0) looseFor(target, d);
    }

    /** The beasts he sends depend on how hard he is pressed and how far off his prey is. */
    private void looseFor(LivingEntity target, double d) {
        looseCooldown = LOOSE_COOLDOWN;
        int pack = level().getEntitiesOfClass(ChaosBeast.class, getBoundingBox().inflate(48), b -> getUUID().equals(b.owner())).size();
        if (pack >= 14) return;
        if (lives <= SERIOUS_AT && !spidersLoosed) {
            // tearing into his own chest, he opens a hole from which they emerge
            spidersLoosed = true;
            playSound(SoundEvents.WARDEN_EMERGE, 1.2f, 0.6f);
            for (int i = 0; i < 3; i++) loose(ChaosBeast.Kind.CRAB_SPIDER, target);
            return;
        }
        int roll = getRandom().nextInt(6);
        if (lives < 550 && roll == 0) loose(getRandom().nextBoolean() ? ChaosBeast.Kind.UNICORN : ChaosBeast.Kind.WYRM, target);
        else if (d > 12 || roll == 1) for (int i = 0; i < 5; i++) loose(ChaosBeast.Kind.CROW, target);
        else if (roll == 2) for (int i = 0; i < 2; i++) loose(ChaosBeast.Kind.LEOPARD, target);
        else if (roll == 3) for (int i = 0; i < 3; i++) loose(ChaosBeast.Kind.WOLF, target);
        else for (int i = 0; i < 3; i++) loose(ChaosBeast.Kind.HOUND, target);
    }

    /** A crocodile's jaws burst out of his coat. */
    public void maw(ServerLevel level, LivingEntity target) {
        mawCooldown = MAW_COOLDOWN;
        playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.2f, 0.6f);
        MagicFx.curse(level, target.position().add(0, target.getBbHeight() * 0.5, 0), 24, 0.6, 0.05);
        target.hurtServer(level, level.damageSources().mobAttack(this), MAW_DAMAGE);
        Vec3 pull = position().subtract(target.position()).normalize().scale(0.6);
        target.push(pull.x, 0.1, pull.z);
        target.needsSync = true;
    }

    /** The Soil of Genesis: a hundred lives of chaos pin and swallow the target; they come back when it ends. */
    public void soil(ServerLevel level, LivingEntity target) {
        soilCooldown = SOIL_COOLDOWN;
        lives -= SOIL_LIVES;
        away += SOIL_LIVES;
        soilReturn = SOIL_TICKS;
        target.addEffect(new MobEffectInstance(ModEffects.SOIL_OF_GENESIS, SOIL_TICKS, SOIL_LIVES / 100, false, true, true));
        MagicFx.curse(level, target.position(), 40, 0.8, 0.02);
        playSound(SoundEvents.MUD_BREAK, 1.2f, 0.5f);
    }

    /** All he has left, condensed into the 999th Beast; he rides inside it until it falls. */
    public void condense(ServerLevel level, @Nullable LivingEntity target) {
        condensed = true;
        ChaosBeast beast = ModEntities.CHAOS_BEASTS.get(ChaosBeast.Kind.BEAST_999).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (beast == null) return;
        int used = Math.min(BEAST_999_LIVES, lives - 1);
        beast.snapTo(getX(), getY(), getZ(), getYRot(), 0);
        beast.bindTo(this, used);
        if (target != null) beast.setTarget(target);
        level.addFreshEntity(beast);
        lives -= used;
        vessel = beast.getUUID();
        setInvisible(true);
        playSound(SoundEvents.RAVAGER_ROAR, 1.6f, 0.5f);
        MagicFx.curse(level, position().add(0, 1.5, 0), 60, 1.2, 0.06);
    }

    private void ride(ServerLevel level) {
        if (level.getEntity(vessel) instanceof ChaosBeast beast && beast.isAlive()) {
            snapTo(beast.getX(), beast.getY(), beast.getZ(), beast.getYRot(), 0);
            getNavigation().stop();
        } else vessel = null;   // lost some other way: he steps out
        if (vessel == null) setInvisible(false);
    }

    /** The 999th Beast fell: the lives it used are spent, and he reforms with what is left. */
    public void beastFell(ChaosBeast beast) {
        vessel = null;
        setInvisible(false);
        snapTo(beast.getX(), beast.getY(), beast.getZ(), beast.getYRot(), 0);
        if (lives <= 0 && level() instanceof ServerLevel sl) kill(sl);
    }

    /** Devour: what he kills becomes him. */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source) {
        int gained = entity instanceof Player p ? 10 + (ModAttachments.get(p).isAwakened() ? ModAttachments.get(p).circuitQuantity() / 4 : 0)
                : entity instanceof AbstractVillager ? 6 : entity instanceof Animal ? 1 : 0;
        if (gained > 0) absorb(gained, false);
        return super.killedEntity(level, entity, source);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Lives", lives + away);
        output.putBoolean("Spiders", spidersLoosed);
        output.putBoolean("Condensed", condensed);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        lives = input.getIntOr("Lives", LIVES);
        spidersLoosed = input.getBooleanOr("Spiders", false);
        condensed = input.getBooleanOr("Condensed", false);
    }
}
