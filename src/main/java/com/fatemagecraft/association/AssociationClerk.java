package com.fatemagecraft.association;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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

/**
 * A clerk of the Mage's Association keeping an External Branch Chapter (the wiki names a clerk,
 * Cryer, at the Clock Tower; branches such as Singapore's have a manager). Use him to sit the Color
 * Card Invitation, or, once registered, to have your standing reviewed for promotion; sneak-use him for the
 * faculties' prospectus.
 */
public class AssociationClerk extends PathfinderMob implements com.geckolib.animatable.GeoEntity {
    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");

    public AssociationClerk(EntityType<? extends AssociationClerk> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8f));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) {
            var state = Admission.state(sp);
            if (state.designated()) SealingDesignation.offer(sp);
            else if (!state.member()) Admission.invite(sp);
            else if (sp.isShiftKeyDown()) Enrollment.prospectus(sp);
            else Promotion.review(sp);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<AssociationClerk>("main", 4, test -> test.setAndContinue(IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
