package com.fatemagecraft.projection;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unlimited Blade Works, standing. It lives through four phases:
 * <ol>
 *   <li>{@link #ARIA}: the eight lines are sung, one every {@value #VERSE_TICKS} ticks, the marble
 *       following its owner. The first line is given in full; the rest by number.</li>
 *   <li>{@link #FIRE}: fixed where the owner stands, a ring of heatless fire runs out to the edge.</li>
 *   <li>{@link #OPEN}: the wasteland. Prana drains each second, more the longer it stands. It falls
 *       when the owner leaves it, dies, runs dry, or after {@value #MAX_OPEN_TICKS} ticks.</li>
 *   <li>{@link #CLOSING}: the world returns.</li>
 * </ol>
 * The clients draw it ({@code RealityMarbleRenderer}); nothing in the world is changed.
 */
public class RealityMarbleEntity extends Entity {
    public static final int ARIA = 0, FIRE = 1, OPEN = 2, CLOSING = 3;
    public static final int VERSES = 8, VERSE_TICKS = 25, FIRE_TICKS = 40, CLOSING_TICKS = 20;
    public static final int MAX_OPEN_TICKS = 3600;
    public static final float RADIUS = 24f;
    /** Prana per second: the base, plus one more for every ten seconds the marble has stood. */
    public static final float DRAIN_BASE = 8f;
    /** Shirou's twilight, or Archer's embers and smog (the landscape is chosen at random each time). */
    public static final int TWILIGHT = 0, EMBERS = 1;

    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(RealityMarbleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LANDSCAPE = SynchedEntityData.defineId(RealityMarbleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(RealityMarbleEntity.class, EntityDataSerializers.INT);
    private static final Map<UUID, RealityMarbleEntity> MARBLES = new ConcurrentHashMap<>();

    private @Nullable UUID owner;
    private int phaseTicks;
    /** Client side: tickCount when the current phase began. */
    public int clientPhaseStart;

    public RealityMarbleEntity(EntityType<? extends RealityMarbleEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Begins the aria (or, with {@code open}, skips straight to the open marble). */
    public static RealityMarbleEntity start(ServerPlayer caster, boolean open) {
        RealityMarbleEntity old = of(caster);
        if (old != null) old.discard();
        RealityMarbleEntity m = new RealityMarbleEntity(ProjectionRegistry.REALITY_MARBLE.get(), caster.level());
        m.owner = caster.getUUID();
        m.entityData.set(OWNER_ID, caster.getId());
        m.entityData.set(LANDSCAPE, caster.getRandom().nextInt(2));
        m.snapTo(caster.getX(), caster.getY(), caster.getZ(), 0, 0);
        caster.level().addFreshEntity(m);
        MARBLES.put(caster.getUUID(), m);
        if (open) m.setPhase(OPEN);
        else m.verse(caster, 1);
        return m;
    }

    public static @Nullable RealityMarbleEntity of(ServerPlayer p) {
        RealityMarbleEntity m = MARBLES.get(p.getUUID());
        return m != null && !m.isRemoved() ? m : null;
    }

    public int phase() { return entityData.get(PHASE); }
    public int landscape() { return entityData.get(LANDSCAPE); }
    public void setLandscape(int landscape) { entityData.set(LANDSCAPE, landscape); }
    public int ownerId() { return entityData.get(OWNER_ID); }
    public boolean isOpen() { return phase() == OPEN; }
    public int phaseTicks() { return phaseTicks; }

    public boolean contains(Vec3 at) {
        return at.distanceToSqr(position()) <= RADIUS * RADIUS;
    }

    /** Prana each second after {@code openTicks} ticks open. */
    public static float drain(int openTicks) {
        return DRAIN_BASE + openTicks / 200;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PHASE, ARIA);
        builder.define(LANDSCAPE, TWILIGHT);
        builder.define(OWNER_ID, -1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PHASE.equals(key)) clientPhaseStart = tickCount;
    }

    private void setPhase(int phase) {
        entityData.set(PHASE, phase);
        phaseTicks = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        phaseTicks++;
        ServerPlayer caster = owner != null && sl.getEntity(owner) instanceof ServerPlayer sp ? sp : null;
        if (phase() == CLOSING) {
            if (phaseTicks >= CLOSING_TICKS) remove();
            return;
        }
        if (caster == null || !caster.isAlive() || caster.level() != sl) { close(sl, null); return; }
        switch (phase()) {
            case ARIA -> {
                setPos(caster.getX(), caster.getY(), caster.getZ());
                if (phaseTicks % 3 == 0) MagicFx.motes(sl, caster.position().add(0, 0.2, 0), 3, 1.2, 0.02, 0xFF8A3A);
                if (phaseTicks % VERSE_TICKS == 0) {
                    int line = phaseTicks / VERSE_TICKS + 1;
                    if (line <= VERSES) verse(caster, line);
                    else {
                        setPhase(FIRE);
                        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.5f, 0.6f);
                    }
                }
            }
            case FIRE -> {
                if (phaseTicks >= FIRE_TICKS) {
                    setPhase(OPEN);
                    caster.sendOverlayMessage(Component.translatable("message.fatemagecraft.ubw_open").withStyle(ChatFormatting.GOLD));
                    sl.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2f, 0.5f);
                }
            }
            case OPEN -> {
                if (!contains(caster.position())) { close(sl, "message.fatemagecraft.ubw_left"); return; }
                if (phaseTicks >= MAX_OPEN_TICKS) { close(sl, "message.fatemagecraft.ubw_spent"); return; }
                if (phaseTicks % 20 == 0 && !caster.isCreative()
                        && !PranaService.channel(caster, ModAttachments.get(caster), drain(phaseTicks), Element.SWORD).success()) {
                    close(sl, "message.fatemagecraft.ubw_spent");
                    return;
                }
                if (landscape() == EMBERS && phaseTicks % 4 == 0) {   // embers drifting on the smog
                    double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * RADIUS * 0.8;
                    MagicFx.motes(sl, position().add(Math.cos(a) * r, 1 + random.nextDouble() * 6, Math.sin(a) * r), 2, 0.5, 0.03, 0xFF6A1A);
                }
            }
            default -> {}
        }
    }

    private void verse(ServerPlayer caster, int line) {
        caster.sendOverlayMessage(verseText(landscape(), line));
        caster.level().playSound(null, caster, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.5f + 0.1f * line);
    }

    /** The given line of the aria as sung in the given landscape. */
    public static Component verseText(int landscape, int line) {
        // Archer's aria is ubw.fatemagecraft.verse_<n>. In Shirou's twilight his own wording,
        // ubw.fatemagecraft.shirou_verse_<n>, is sung instead; a line he leaves blank falls back to Archer's.
        String archer = "ubw.fatemagecraft.verse_" + line;
        String fallback = Language.getInstance().getOrDefault(archer, "Unlimited Blade Works: verse " + line + " of " + VERSES);
        return (landscape == TWILIGHT
                ? Component.translatableWithFallback("ubw.fatemagecraft.shirou_verse_" + line, fallback)
                : Component.translatableWithFallback(archer, fallback)).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC);
    }

    /** The world returns. */
    public void close(ServerLevel sl, @Nullable String messageKey) {
        if (phase() == CLOSING) return;
        if (messageKey != null && owner != null && sl.getEntity(owner) instanceof ServerPlayer p)
            p.sendOverlayMessage(Component.translatable(messageKey).withStyle(ChatFormatting.GRAY));
        if (phase() == OPEN || phase() == FIRE) sl.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2f, 0.6f);
        setPhase(CLOSING);
        if (owner != null) MARBLES.remove(owner, this);
    }

    private void remove() {
        if (owner != null) MARBLES.remove(owner, this);
        discard();
    }

    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < (RADIUS * 6) * (RADIUS * 6); }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
    @Override protected void readAdditionalSaveData(ValueInput input) {}
}
