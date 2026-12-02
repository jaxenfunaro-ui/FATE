package com.fatemagecraft.church;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Narbareck (ナルバレック), first seat and head of the Burial Agency (TYPE-MOON wiki): a young
 * woman and a "powerhouse" who keeps hold over the Agency's "freaks", said to have captured three
 * of the Twenty-seven Ancestors. She comes to whoever destroyed a Dead Apostle lord and offers the
 * reserve seat; use her to accept. She will not be harmed, and leaves after a while. Her coming
 * in person is a gap-fill.
 */
public class Narbareck extends PathfinderMob implements com.geckolib.animatable.GeoEntity {
    public static final int STAY = 2400;
    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");

    private @Nullable UUID invited;
    private int stay = STAY;

    public Narbareck(EntityType<? extends Narbareck> type, Level level) {
        super(type, level);
        setPermanentlyInvulnerable(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 12f));
    }

    public void invite(ServerPlayer p) { invited = p.getUUID(); }

    public @Nullable UUID invited() { return invited; }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND && sp.getUUID().equals(invited)
                && BurialAgency.join(sp)) {
            invited = null;
            stay = Math.min(stay, 60);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel sl && --stay <= 0) {
            MagicFx.motes(sl, position().add(0, 1, 0), 30, 0.5, 0.03, Sacraments.HOLY);
            discard();
        }
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<>("idle", 5, s -> s.setAndContinue(IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Invited", UUIDUtil.CODEC, invited);
        output.putInt("Stay", stay);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        invited = input.read("Invited", UUIDUtil.CODEC).orElse(null);
        stay = input.getIntOr("Stay", STAY);
    }
}
