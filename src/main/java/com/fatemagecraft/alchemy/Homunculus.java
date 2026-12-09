package com.fatemagecraft.alchemy;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A homunculus. TYPE-MOON wiki ("Homunculus", "Einzbern"): "born with mature bodies and all necessary
 * knowledge", they "never become older"; "the Homunculus will invariably have some sort of physical
 * defect (small stature, short lifespan, lower intellect or lack of reproductive capabilities)";
 * they are "Magic Circuits with a human form", and even Einzbern failures "pose a threat to the
 * Enforcers". Their "functions [are] determined during the design stages"; the better failures
 * serve as maids (Sella, Leysritt, who fights with a halberd). The Yggdmillennia made combat
 * homunculi with halberds living two months, and "living Magical Energy batteries".
 *
 * <ul>
 *   <li>{@link Design#MAID}: follows its maker and fights for them.</li>
 *   <li>{@link Design#BATTERY}: follows and pours {@value #FEED} Od a second into its maker within
 *       {@value #FEED_RANGE} blocks.</li>
 *   <li>Einzbern grade (grown in the maker's Workshop) lives on; Yggdmillennia grade lasts
 *       {@link #MASS_LIFESPAN} ticks.</li>
 * </ul>
 * Gap-fills: the two designs as the player's choice, the amounts and lifespans, an iron axe standing
 * for the halberd, how each defect shows.
 */
public class Homunculus extends TamableAnimal implements com.geckolib.animatable.GeoEntity {
    public static final float FEED = 2f;
    public static final double FEED_RANGE = 10;
    /** Three in-game days for a mass-made homunculus (canon: two months). */
    public static final int MASS_LIFESPAN = 3 * 24000;
    /** An Einzbern homunculus born with the short-lifespan defect. */
    public static final int SHORT_EINZBERN_LIFESPAN = 10 * 24000;

    public enum Design { MAID, BATTERY }
    public enum Defect { SMALL_STATURE, SHORT_LIFESPAN, LOWER_INTELLECT, NO_REPRODUCTION }

    private Design design = Design.MAID;
    private Defect defect = Defect.NO_REPRODUCTION;
    private boolean einzbern;
    /** Servant souls taken in: an Einzbern homunculus is a Lesser Grail (see {@link com.fatemagecraft.magic.third.HeavensFeel}). */
    private int souls;
    /** Ticks left to live, or -1 for no end. */
    private int lifeLeft = -1;

    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");

    public Homunculus(EntityType<? extends Homunculus> type, Level level) {
        super(type, level);
    }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<Homunculus>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }

    public static AttributeSupplier.Builder attributes() {
        return TamableAnimal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.0, 6f, 2f));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
    }

    /** Sets the homunculus up at birth: its design, its grade and one defect rolled from canon's list. */
    public void born(ServerPlayer maker, Design design, boolean einzbern) {
        this.design = design;
        this.einzbern = einzbern;
        this.defect = Defect.values()[getRandom().nextInt(Defect.values().length)];
        tame(maker);
        applyDefect();
        if (design == Design.MAID) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        setHealth(getMaxHealth());
        maker.sendSystemMessage(Component.translatable("message.fatemagecraft.homunculus_born",
                Component.translatable("homunculus.fatemagecraft.design." + design.name().toLowerCase()),
                Component.translatable(einzbern ? "homunculus.fatemagecraft.einzbern" : "homunculus.fatemagecraft.mass"),
                Component.translatable("homunculus.fatemagecraft.defect." + defect.name().toLowerCase())).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private void applyDefect() {
        if (defect == Defect.SMALL_STATURE) {
            getAttribute(Attributes.SCALE).setBaseValue(0.75);
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        }
        lifeLeft = einzbern ? (defect == Defect.SHORT_LIFESPAN ? SHORT_EINZBERN_LIFESPAN : -1)
                : (defect == Defect.SHORT_LIFESPAN ? MASS_LIFESPAN / 2 : MASS_LIFESPAN);
    }

    public Design design() { return design; }
    public Defect defect() { return defect; }
    public boolean einzbern() { return einzbern; }
    public int lifeLeft() { return lifeLeft; }
    public int souls() { return souls; }
    public void setSouls(int n) { souls = n; }
    public void setLifeLeft(int ticks) { lifeLeft = ticks; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel sl) || !isAlive()) return;
        if (lifeLeft > 0 && --lifeLeft == 0) { expire(sl); return; }
        if (design == Design.BATTERY && tickCount % 20 == 0) feed(sl);
    }

    /** One second of a battery's prana flowing into its maker. Public for tests. */
    public boolean feed(ServerLevel level) {
        if (!(getOwner() instanceof ServerPlayer owner) || owner.distanceToSqr(this) > FEED_RANGE * FEED_RANGE) return false;
        MagusData d = ModAttachments.get(owner);
        if (!d.isAwakened() || d.od() >= d.odMax()) return false;
        d.setOd(Math.min(d.odMax(), d.od() + FEED));
        MagusSync.sendNow(owner);
        if (tickCount % 60 == 0) MagicFx.stream(level, MagicFx.mote(0xE8E8F0), position().add(0, 1.2, 0), owner.position().add(0, 1.0, 0), 1);
        return true;
    }

    private void expire(ServerLevel level) {
        MagicFx.motes(level, position().add(0, 1, 0), 24, 0.4, 0.05, 0xE8E8F0);
        level.playSound(null, this, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.NEUTRAL, 1f, 0.7f);
        if (getOwner() instanceof ServerPlayer owner)
            owner.sendSystemMessage(Component.translatable("message.fatemagecraft.homunculus_expired").withStyle(ChatFormatting.GRAY));
        discard();
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p && isOwnedBy(p) && player.getItemInHand(hand).isEmpty()) {
            if (p.isShiftKeyDown() && souls > 0)   // a Lesser Grail holding souls: the Einzbern rite
                return com.fatemagecraft.magic.third.HeavensFeel.einzbernRite(p, this) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
            if (defect == Defect.LOWER_INTELLECT) {   // it does not understand being told to stay
                p.sendSystemMessage(Component.translatable("message.fatemagecraft.homunculus_confused").withStyle(ChatFormatting.GRAY), true);
                return InteractionResult.SUCCESS_SERVER;
            }
            setOrderedToSit(!isOrderedToSit());
            getNavigation().stop();
            setTarget(null);
            return InteractionResult.SUCCESS_SERVER;
        }
        return super.mobInteract(player, hand);
    }

    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return null; }
    @Override public boolean canMate(net.minecraft.world.entity.animal.Animal other) { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("design", design.name());
        out.putString("defect", defect.name());
        out.putBoolean("einzbern", einzbern);
        out.putInt("life_left", lifeLeft);
        out.putInt("souls", souls);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        design = in.getString("design").map(Design::valueOf).orElse(Design.MAID);
        defect = in.getString("defect").map(Defect::valueOf).orElse(Defect.NO_REPRODUCTION);
        einzbern = in.getBooleanOr("einzbern", false);
        lifeLeft = in.getIntOr("life_left", -1);
        souls = in.getIntOr("souls", 0);
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return design == Design.MAID && !(target instanceof Homunculus h && h.getOwner() == owner) && target != owner;
    }
}
