package com.fatemagecraft.mysticcode;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/**
 * Kairi Sisigou's grenades (TYPE-MOON wiki, "Kairi Sisigou"): a magus's heart packed with that magus's
 * teeth and nails, a dark-red shrivelled mass that lands with a wet sound, swells and bursts, its
 * shrapnel killing as if by poison; he also makes them of animal eyeballs. The heart grenade hits
 * everything within {@value #RADIUS} blocks for {@value #HEART_DAMAGE} and poisons it; the eyeball
 * grenade for {@value #EYE_DAMAGE}, and blinds. It breaks no blocks.
 * [gap-fill: the numbers, the eyeball grenade's blinding]
 */
public class SisigouGrenade extends ThrowableItemProjectile {
    public static final double RADIUS = 3;
    public static final float HEART_DAMAGE = 10f, EYE_DAMAGE = 5f;

    public SisigouGrenade(EntityType<? extends SisigouGrenade> type, Level level) { super(type, level); }

    public SisigouGrenade(Level level, LivingEntity owner, ItemStack item) {
        super(ModEntities.SISIGOU_GRENADE.get(), owner, level, item);
    }

    @Override protected Item getDefaultItem() { return ModItems.HEART_GRENADE.get(); }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) {
            burst(sl);
            discard();
        }
    }

    /** Public for tests. */
    public void burst(ServerLevel sl) {
        boolean heart = getItem().is(ModItems.HEART_GRENADE.get());
        sl.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.2f, 0.6f);
        sl.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8f, 1.2f);
        MagicFx.shockwave(sl, position(), (float) RADIUS, heart ? 0x6A0C1C : 0xE8E0C8);
        MagicFx.curse(sl, position(), 20, 0.6, 0.06);
        for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RADIUS), e -> e != getOwner())) {
            t.damageCooldownTime = 0;
            t.hurtServer(sl, damageSources().thrown(this, getOwner()), heart ? HEART_DAMAGE : EYE_DAMAGE);
            t.addEffect(heart ? new MobEffectInstance(MobEffects.POISON, 120, 1) : new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
        }
    }

    /** A grenade item: used, it is thrown. */
    public static class GrenadeItem extends Item {
        public GrenadeItem(Properties p) { super(p); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack s = player.getItemInHand(hand);
            if (level instanceof ServerLevel sl) {
                SisigouGrenade g = new SisigouGrenade(sl, player, s.copyWithCount(1));
                g.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, 1.0f, 1f);
                sl.addFreshEntity(g);
                sl.playSound(null, player, SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6f, 0.5f);
            }
            s.consume(1, player);
            return InteractionResult.SUCCESS;
        }
    }
}
