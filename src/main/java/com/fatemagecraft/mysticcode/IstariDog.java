package com.fatemagecraft.mysticcode;

import com.fatemagecraft.association.HereticMagus;
import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.field.FieldRegistry;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Heine Istari's dog robot (TYPE-MOON wiki, "Heine Istari"): a metallic, dog-shaped Mystic Code made by
 * the Istari family's alchemy that sniffs out scents, wavelengths and lingering traces of magic. The
 * wiki says no more of it.
 *
 * <p>A tame dog that follows and sits as a wolf does. Its owner sneak-uses it with an empty hand to set
 * it sniffing: it finds the nearest trace of magic within {@value #NOSE} blocks (another magus's Bounded
 * Field anchor, a magus with open circuits, a heretic magus), runs toward it and marks it, and tells its
 * owner how far and which way. Its GeckoLib rig (tools/blockbench/istari_dog_rig.bbmodel) is a steel dog
 * of armour panels and rivets with glowing eyes and a green Istari stone at the collar. [gap-fill: what
 * it smells, the range, its whole look]
 */
public class IstariDog extends Wolf implements com.geckolib.animatable.GeoEntity {
    public static final double NOSE = 64;
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");
    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<IstariDog>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }

    public IstariDog(EntityType<? extends IstariDog> type, net.minecraft.world.level.Level level) { super(type, level); }

    @Override public boolean isFood(ItemStack s) { return false; }
    @Override public @Nullable Wolf getBreedOffspring(ServerLevel level, AgeableMob partner) { return null; }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p && p.isShiftKeyDown() && player.getItemInHand(hand).isEmpty() && isOwnedBy(p)) {
            sniff(p);
            return InteractionResult.SUCCESS_SERVER;
        }
        return super.mobInteract(player, hand);
    }

    /** The nearest trace of magic, or null. Public for tests. */
    public @Nullable Vec3 sniff(ServerPlayer owner) {
        ServerLevel level = (ServerLevel) level();
        Vec3 best = null;
        double bestD = NOSE * NOSE;
        for (BoundedFieldBlockEntity f : FieldRegistry.fields(level)) {
            if (f.isRemoved() || owner.getUUID().equals(f.owner())) continue;
            Vec3 at = Vec3.atCenterOf(f.getBlockPos());
            if (at.distanceToSqr(position()) < bestD) { bestD = at.distanceToSqr(position()); best = at; }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(NOSE), e -> e != owner
                && (e instanceof HereticMagus || e instanceof ServerPlayer sp && ModAttachments.get(sp).circuitsActive()))) {
            if (e.distanceToSqr(this) < bestD) {
                bestD = e.distanceToSqr(this);
                best = e.position();
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false, true));
            }
        }
        level.playSound(null, this, SoundEvents.IRON_GOLEM_STEP, SoundSource.NEUTRAL, 1f, 1.4f);
        if (best == null) {
            owner.sendSystemMessage(Component.translatable("message.fatemagecraft.dog_nothing").withStyle(ChatFormatting.GRAY), true);
            return null;
        }
        setOrderedToSit(false);
        getNavigation().moveTo(best.x, best.y, best.z, 1.2);
        MagicFx.stream(level, MagicFx.mote(0x9CE8FF), position().add(0, 0.6, 0), best.add(0, 0.6, 0), 1);
        Vec3 d = best.subtract(owner.position());
        String dir = Math.abs(d.x) > Math.abs(d.z) ? (d.x > 0 ? "east" : "west") : (d.z > 0 ? "south" : "north");
        owner.sendSystemMessage(Component.translatable("message.fatemagecraft.dog_scent", (int) Math.sqrt(bestD),
                Component.translatable("direction.fatemagecraft." + dir)).withStyle(ChatFormatting.AQUA), true);
        return best;
    }

    /** The dog as an item: used on the ground, it is set down tame to its maker. */
    public static class DogItem extends Item {
        public DogItem(Properties p) { super(p); }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            if (!(ctx.getLevel() instanceof ServerLevel sl) || !(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
            IstariDog dog = ModEntities.ISTARI_DOG.get().create(sl, net.minecraft.world.entity.EntitySpawnReason.SPAWN_ITEM_USE);
            if (dog == null) return InteractionResult.FAIL;
            dog.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), 0);
            dog.tame(p);
            sl.addFreshEntity(dog);
            ctx.getItemInHand().consume(1, p);
            return InteractionResult.SUCCESS_SERVER;
        }
    }
}
