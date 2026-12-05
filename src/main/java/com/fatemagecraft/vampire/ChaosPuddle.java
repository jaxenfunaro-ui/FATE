package com.fatemagecraft.vampire;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * What a slain beast of Nrvnqsr Chaos becomes: the beasts "return to the form of chaos, dissipate
 * into the surroundings, and work their way back to him" (TYPE-MOON wiki), and once back "they
 * regenerate as part of his chaos". So the puddle crawls home and gives its lives back, unless it
 * is destroyed first: blows only splash it, but fire, a holy rite, a Black Key or the Seventh Holy
 * Scripture end it, and the lives in it with it ("All 666 of his lives must be ended ... before any
 * of them can be allowed to return to him"). What can destroy it is a gap-fill.
 */
public class ChaosPuddle extends PathfinderMob {
    public static final double CRAWL = 0.9;
    private @Nullable UUID owner;
    private int lives;

    public ChaosPuddle(EntityType<? extends ChaosPuddle> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, 0.18)
                .add(Attributes.FOLLOW_RANGE, 64);
    }

    public void carry(NrvnqsrChaos master, int carried) {
        owner = master.getUUID();
        lives = carried;
    }

    public int lives() { return lives; }

    @Override
    public void aiStep() {
        super.aiStep();
        // a slain puddle lingers through its death animation: its lives are ended, not carried home
        if (!(level() instanceof ServerLevel sl) || !isAlive()) return;
        if (tickCount % 4 == 0) MagicFx.curse(sl, position().add(0, 0.1, 0), 2, 0.3, 0.005);
        if (tickCount % 10 != 0) return;
        NrvnqsrChaos master = owner != null && sl.getEntity(owner) instanceof NrvnqsrChaos n && n.isAlive() ? n : null;
        if (master == null) {
            discard();
            return;
        }
        if (distanceToSqr(master) < 2.25) {
            master.absorb(lives, true);
            discard();
        } else getNavigation().moveTo(master, CRAWL);
    }

    /** Only what is bane to chaos touches it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return NrvnqsrChaos.bane(source, this) && super.hurtServer(level, source, damage);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) MagicFx.sparks(sl, position().add(0, 0.2, 0), 14, 0.3, 0.1, 0.3, 0xCFE8FF);
    }

    @Override protected boolean shouldDropLoot(ServerLevel level) { return false; }

    @Override public boolean canAttack(LivingEntity target) { return false; }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Owner", UUIDUtil.CODEC, owner);
        output.putInt("Lives", lives);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        lives = input.getIntOr("Lives", 0);
    }
}
