package com.fatemagecraft.eye.zeppelin;

import com.fatemagecraft.eye.EyeBond;
import com.fatemagecraft.eye.EyeService;
import com.fatemagecraft.eye.MysticEyeItem;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.InteractGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Rodin, the conductor of the Rail Zeppelin (TYPE-MOON wiki, "Rodin.png"), who keeps the Mystic Eye
 * Collection Train's trade. He sells eyes from the auction stock (the train's only Petrification
 * and Death Perception lots), buys eyes, and, as the train can "transplant Mystic Eyes directly
 * into a new host without risk of failure", attunes an eye on the spot with no ritual and no
 * rejection: sneak-use him holding it. Prices are a gap-fill.
 */
public class EyeMerchant extends AbstractVillager implements com.geckolib.animatable.GeoEntity {
    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");

    public static final int TRANSPLANT_EMERALDS = 8;
    public static final float PETRIFICATION_CHANCE = 0.25f;
    public static final float DEATH_PERCEPTION_CHANCE = 0.10f;

    public EyeMerchant(EntityType<? extends EyeMerchant> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<EyeMerchant>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(9, new InteractGoal(this, Player.class, 3f, 1f));
        goalSelector.addGoal(10, new LookAtPlayerGoal(this, Mob.class, 8f));
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading()) return super.mobInteract(player, hand);
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && held.getItem() instanceof MysticEyeItem) {
            if (player instanceof ServerPlayer sp) transplant(sp, held);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (!level().isClientSide() && !getOffers().isEmpty()) {
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /** The Rail Zeppelin's transplant: no ritual, no rejection. */
    public void transplant(ServerPlayer p, ItemStack eye) {
        EyeBond bond = MysticEyeItem.bond(eye);
        if (bond.isAttunedTo(p.getUUID())) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.eye_already_attuned").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!p.hasInfiniteMaterials()) {
            if (p.getInventory().countItem(Items.EMERALD) < TRANSPLANT_EMERALDS) {
                p.sendOverlayMessage(Component.translatable("message.fatemagecraft.transplant_price", TRANSPLANT_EMERALDS).withStyle(ChatFormatting.GRAY));
                return;
            }
            p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.EMERALD), false, TRANSPLANT_EMERALDS, p.inventoryMenu.getCraftSlots());
        }
        eye.set(com.fatemagecraft.registry.ModDataComponents.EYE_BOND.get(), bond.attunedTo(p.getUUID()));
        level().playSound(null, this, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 0.8f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.transplanted",
                Component.translatable(((MysticEyeItem) eye.getItem()).type().translationKey())).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    protected void updateTrades(ServerLevel level) {
        MerchantOffers offers = getOffers();
        offers.addAll(stock(getRandom()));
    }

    /** Five lots from the auction, perhaps the rare ones, and three eyes he will buy. */
    public static List<MerchantOffer> stock(RandomSource r) {
        List<MerchantOffer> out = new ArrayList<>();
        List<MysticEyeType> pool = new ArrayList<>();
        for (MysticEyeType t : MysticEyeType.values()) if (t.inbornWeight() > 0) pool.add(t);
        for (int i = 0; i < 5 && !pool.isEmpty(); i++) out.add(sell(pool.remove(r.nextInt(pool.size()))));
        if (r.nextFloat() < PETRIFICATION_CHANCE) out.add(sell(MysticEyeType.PETRIFICATION));
        if (r.nextFloat() < DEATH_PERCEPTION_CHANCE) out.add(sell(MysticEyeType.DEATH_PERCEPTION));
        pool.clear();
        for (MysticEyeType t : MysticEyeType.values()) pool.add(t);
        for (int i = 0; i < 3; i++) {
            MysticEyeType t = pool.remove(r.nextInt(pool.size()));
            out.add(new MerchantOffer(new ItemCost(ModItems.MYSTIC_EYES.get(t).get()), new ItemStack(Items.EMERALD, buyPrice(t)), 4, 0, 0f));
        }
        return out;
    }

    public static MerchantOffer sell(MysticEyeType t) {
        ItemStack eye = EyeService.eyeItem(t, EyeBond.NONE);
        return switch (t.rank()) {
            case RED -> new MerchantOffer(new ItemCost(Items.EMERALD, 16), eye, 1, 0, 0f);
            case NOBLE -> new MerchantOffer(new ItemCost(Items.EMERALD, 32), Optional.of(new ItemCost(ModItems.RUBY.get(), 1)), eye, 1, 0, 0f);
            case GOLD -> new MerchantOffer(new ItemCost(Items.EMERALD, 48), Optional.of(new ItemCost(ModItems.CUT_DIAMOND.get(), 1)), eye, 1, 0, 0f);
            case JEWEL -> new MerchantOffer(new ItemCost(Items.EMERALD, 64), Optional.of(new ItemCost(ModItems.CUT_DIAMOND.get(), 2)), eye, 1, 0, 0f);
            case RAINBOW -> new MerchantOffer(new ItemCost(Items.EMERALD, 64), Optional.of(new ItemCost(Items.NETHER_STAR, 1)), eye, 1, 0, 0f);
        };
    }

    public static int buyPrice(MysticEyeType t) {
        return switch (t.rank()) { case RED -> 8; case NOBLE -> 16; case GOLD -> 32; default -> 48; };
    }
}
