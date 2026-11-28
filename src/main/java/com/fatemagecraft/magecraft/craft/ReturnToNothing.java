package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.field.FieldRegistry;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.mysticcode.BlackKeyEntity;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Return to Nothing (虚無), Nothingness. Ryougi Shiki's Origin: what exists is returned to the
 * nothing it came from. Within {@value #RADIUS} blocks:
 * <ul>
 *   <li>other living things lose every effect on them, and magi among them lose their chant;</li>
 *   <li>the caster loses every harmful effect;</li>
 *   <li>magecraft in flight (Gandr, Black Keys) and others' projectiles vanish;</li>
 *   <li>other magi's Bounded Fields whose stones stand inside are emptied of prana.</li>
 * </ul>
 */
public final class ReturnToNothing extends SignatureCraft {
    public static final double RADIUS = 6;

    public ReturnToNothing() {
        super(null, Origin.NOTHINGNESS, 35f, 30f, Target.SELF);
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        Vec3 c = caster.position();
        for (LivingEntity e : around(caster, c, RADIUS)) {
            e.removeAllEffects();
            if (e instanceof ServerPlayer p) {
                MagusData pd = ModAttachments.get(p);
                if (pd.isChanting()) AriaChant.cancel(p, pd, "message.fatemagecraft.chant_broken");
            }
        }
        List<MobEffectInstance> harmful = caster.getActiveEffects().stream()
                .filter(i -> !i.getEffect().value().isBeneficial()).toList();
        harmful.forEach(i -> caster.removeEffect(i.getEffect()));
        for (Projectile p : level.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(RADIUS))) {
            if (p.getOwner() == caster) continue;
            MagicFx.motes(level, p.position(), 4, 0.1, 0.02, 0xF4F4FF);
            p.discard();
        }
        for (BoundedFieldBlockEntity f : List.copyOf(FieldRegistry.fields(level))) {
            if (f.isRemoved() || caster.getUUID().equals(f.owner())) continue;
            if (Vec3.atCenterOf(f.getBlockPos()).distanceToSqr(c) <= RADIUS * RADIUS) f.setPrana(0);
        }
        level.playSound(null, caster, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 0.6f);
        MagicFx.shockwave(level, c.add(0, 0.1, 0), (float) RADIUS, 0xF4F4FF);
    }
}
