package com.fatemagecraft.mysticcode;

import com.fatemagecraft.vfx.MagicFx;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A thrown Black Key. The blade is scripture given form, so it unravels on impact and nothing is
 * left to pick up.
 */
public class BlackKeyEntity extends ThrowableItemProjectile {
    public static final float BASE_DAMAGE = 7.0f;
    /** Conceptual weapon of the Church: devastating against the undead and Dead Apostles. */
    public static final float UNDEAD_MULTIPLIER = 2.5f;
    public static final int PIN_TICKS = 60;
    /** How long a Key's wound keeps a vampire from restoring itself. */
    public static final int PURIFY_TICKS = 200;
    /** Iron Plate Effect: how much harder the martial throw lands. */
    public static final float IRON_PLATE_MULTIPLIER = 1.5f;
    private static final int HOLY = 0xCFE8FF;

    /**
     * Iron Plate Effect (鉄甲作用): "a secret martial arts technique rather than a form of magecraft"
     * that multiplies the force of impact, likened to being struck by a car.
     */
    public boolean ironPlate;

    public BlackKeyEntity(EntityType<? extends BlackKeyEntity> type, Level level) {
        super(type, level);
    }

    public BlackKeyEntity(Level level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.BLACK_KEY.get(), owner, level, stack);
    }

    @Override protected Item getDefaultItem() { return ModItems.BLACK_KEY.get(); }

    /** Thrown with enough force to fly nearly flat. */
    @Override protected double getDefaultGravity() { return 0.008; }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(level() instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity target)) return;
        boolean unholy = target.is(EntityTypeTags.UNDEAD) || com.fatemagecraft.vampire.Vampirism.isVampiric(target);
        float damage = BASE_DAMAGE * (unholy ? UNDEAD_MULTIPLIER : 1f) * (ironPlate ? IRON_PLATE_MULTIPLIER : 1f);
        // The pin, the rite and the shove ride on the wound: a blow that is refused (PvP off, an Ash
        // Lock, invulnerability frames, creative) lays none of them.
        if (!target.hurtServer(sl, damageSources().thrown(this, getOwner()), damage)) return;
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, PIN_TICKS, 3, false, false, true));
        target.addEffect(new MobEffectInstance(ModEffects.SHADOW_PINNED, PIN_TICKS, 0, false, false, true));
        if (com.fatemagecraft.vampire.Vampirism.isVampiric(target)) target.addEffect(new MobEffectInstance(ModEffects.PURIFIED, PURIFY_TICKS, 0, false, false, true));
        if (ironPlate) {
            target.push(getDeltaMovement().normalize().scale(1.6).add(0, 0.35, 0));
            target.syncVelocity = true;   // needsSync alone never reaches a struck player's own client
            MagicFx.shockwave(sl, target.position().add(0, target.getBbHeight() * 0.5, 0), 1.5f, HOLY);
        }
        BurialRite rite = getItem().get(com.fatemagecraft.registry.ModDataComponents.BLACK_KEY_RITE.get());
        if (rite != null) rite.apply(sl, target);
        if (unholy) MagicFx.glyphs(sl, target.position().add(0, target.getBbHeight() * 0.5, 0), 10, 0.3, HOLY);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) {
            // Scripture given form unravels: pages of light and a few glyphs.
            MagicFx.motes(sl, position(), 10, 0.12, 0.06, HOLY);
            MagicFx.glyphs(sl, position(), 3, 0.1, HOLY);
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.5f);
            discard();
        }
    }
}
