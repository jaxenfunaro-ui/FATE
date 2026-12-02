package com.fatemagecraft.vampire;

import com.fatemagecraft.mysticcode.BlackKeyEntity;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Michael Roa Valdamjong (ミハイル・ロア・バルダムヨォン, TYPE-MOON wiki), "The Serpent of Akasha",
 * "The Infinite Reincarnator": the numberless "Extra" Ancestor. Once a priest of the Church who
 * founded the Burial Class with Narbareck, he became a Dead Apostle and fixed his soul to
 * reincarnate whenever he dies.
 * <ul>
 *   <li>He wakes in a host and grows "by creating The Dead throughout a city like a traditional
 *       vampire ... acting like a queen bee being nourished by the worker bees": whatever his Dead
 *       kill rises as his, and "more than half of the energy goes to him".</li>
 *   <li>An ex-priest of the Church, he throws Black Keys ({@value #VOLLEY_EVERY} ticks apart).</li>
 *   <li>Killed, he wakes again in a new host ({@link RoaCycle}). Only the Seventh Holy Scripture,
 *       made to "renounce the heretical doctrine of Reincarnation", ends him.</li>
 * </ul>
 * He counts as a lord for the Burial Agency. Numbers, and waking in a villager, are a gap-fill.
 */
public class MichaelRoa extends DeadApostle {
    public static final float HEALTH = 220f;
    public static final int VOLLEY_EVERY = 60;
    public static final double VOLLEY_MIN = 5, VOLLEY_MAX = 18;
    /** The share of a victim's blood his Dead pass up to him. */
    public static final float TRIBUTE = 8f;

    public MichaelRoa(EntityType<? extends MichaelRoa> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCustomName(Component.translatable("entity.fatemagecraft.michael_roa"));
    }

    public static AttributeSupplier.Builder attributes() {
        return DeadApostle.attributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, 13)
                .add(Attributes.ARMOR, 8).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override public boolean isLord() { return true; }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || !isAlive() || tickCount % VOLLEY_EVERY != 0) return;
        LivingEntity target = getTarget();
        if (target == null || !hasLineOfSight(target)) return;
        double d = distanceTo(target);
        if (d < VOLLEY_MIN || d > VOLLEY_MAX) return;
        for (int i = 0; i < 3; i++) {
            BlackKeyEntity key = new BlackKeyEntity(level(), this, new ItemStack(ModItems.BLACK_KEY.get()));
            key.shoot(target.getX() - getX(), target.getY(0.6) - key.getY(), target.getZ() - getZ(), 2.4f, 3f + i * 3f);
            level().addFreshEntity(key);
        }
        playSound(SoundEvents.TRIDENT_THROW.value(), 0.9f, 1.2f);
    }

    /** A victim of one of his Dead rises as his, and feeds him. */
    public void tribute(ServerLevel level, LivingEntity victim) {
        raiseDead(level, victim);
        setBlood(blood() + TRIBUTE);
    }
}
