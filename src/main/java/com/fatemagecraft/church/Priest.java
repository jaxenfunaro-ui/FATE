package com.fatemagecraft.church;

import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModMagecraft;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * A priest of the Holy Church keeping a chapel. He teaches the Baptism Rite, "the sole Mystery that
 * is freely taught to all members of the Church" (sneak-use him, no charge), and supplies the
 * Church's arms: Black Keys, the Ash Lock and Executor's vestments, and one copy of the Temple's
 * scripture. Prices, and selling the Temple at all, are a gap-fill.
 */
public class Priest extends AbstractVillager implements com.geckolib.animatable.GeoEntity {
    /** The author written into the Church's own grimoires. */
    public static final String CHURCH = "The Holy Church";
    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");

    public Priest(EntityType<? extends Priest> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8f));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading()) return super.mobInteract(player, hand);
        if (player.isShiftKeyDown()) {
            // a reserve of the Burial Agency sends word for Ciel through him; anyone else is taught the Rite
            if (player instanceof ServerPlayer sp && BurialAgency.challenge(sp) == null) teach(sp);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (!level().isClientSide() && !getOffers().isEmpty()) {
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /** The Baptism Rite, freely taught. */
    public void teach(ServerPlayer p) {
        var data = ModAttachments.get(p);
        var rite = ModMagecraft.BAPTISM_RITE.get();
        boolean knew = data.knows(rite.id());
        data.learn(rite.id());
        level().playSound(null, this, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 0.8f);
        p.sendSystemMessage(Component.translatable(knew ? "message.fatemagecraft.baptism_known" : "message.fatemagecraft.baptism_taught")
                .withStyle(ChatFormatting.AQUA));
    }

    /** The Holy Shrouds are offered only to members of the Burial Agency [gap-fill]. */
    @Override
    public void setTradingPlayer(@Nullable Player player) {
        super.setTradingPlayer(player);
        if (!(player instanceof ServerPlayer sp)) return;
        var offers = getOffers();
        offers.removeIf(o -> o.getResult().getItem() instanceof com.fatemagecraft.mysticcode.HolyShroudItem);
        if (sp.getData(com.fatemagecraft.registry.ModAttachments.AGENCY).member()) {
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 30), new ItemStack(ModItems.SHROUD_OF_MAGDALENE.get()), 1, 0, 0f));
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 30), new ItemStack(ModItems.SHROUD_OF_MARTIN.get()), 1, 0, 0f));
        }
    }

    @Override
    protected void updateTrades(ServerLevel level) {
        var offers = getOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 4), new ItemStack(ModItems.BLACK_KEY.get(), 4), 16, 0, 0f));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 24), new ItemStack(ModItems.ASH_LOCK.get()), 2, 0, 0f));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 32), new ItemStack(ModItems.EXECUTOR_VESTMENTS.get()), 2, 0, 0f));
        // the Temple is not taught for nothing like the Baptism Rite: its scripture is sold, once
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 40),
                com.fatemagecraft.lineage.GrimoireItem.written(com.fatemagecraft.registry.ModMagecraft.TEMPLE.getId(), CHURCH, false), 1, 0, 0f));
    }

    @Override public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return null; }
    @Override public boolean showProgressBar() { return false; }
    @Override protected void rewardTradeXp(MerchantOffer offer) {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<Priest>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
