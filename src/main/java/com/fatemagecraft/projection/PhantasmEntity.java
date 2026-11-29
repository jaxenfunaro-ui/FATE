package com.fatemagecraft.projection;

import com.fatemagecraft.vfx.MagicFx;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Broken Phantasm (壊れた幻想): a projected blade hurled to burst. A Noble Phantasm's stored
 * energy "explodes on impact"; only a Faker, who can make endless copies, would ever spend one
 * (TYPE-MOON wiki, Noble Phantasm). The blast grows with the blade: its attack damage and its
 * enchantments. It hurts what stands near and throws it back; it breaks no blocks.
 */
public class PhantasmEntity extends ThrowableItemProjectile {
    private static final int BLAST_COLOR = 0xFFB070;

    public PhantasmEntity(EntityType<? extends PhantasmEntity> type, Level level) {
        super(type, level);
    }

    public PhantasmEntity(Level level, LivingEntity owner, ItemStack blade) {
        super(ProjectionRegistry.PHANTASM.get(), owner, level, blade.copyWithCount(1));
    }

    @Override protected Item getDefaultItem() { return Items.IRON_SWORD; }

    @Override protected double getDefaultGravity() { return 0.01; }

    /** Blast strength from the blade: base, attack damage and enchantment levels. */
    public static float power(ItemStack blade) {
        double damage = 0;
        ItemAttributeModifiers mods = blade.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (var e : mods.modifiers()) if (e.attribute().is(Attributes.ATTACK_DAMAGE)) damage += e.modifier().amount();
        int levels = 0;
        for (Object2IntMap.Entry<Holder<Enchantment>> e : blade.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet())
            levels += e.getIntValue();
        return Mth.clamp(1.5f + (float) damage * 0.3f + levels * 0.25f, 1.5f, 5f);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel sl)) return;
        burst(sl, hit.getLocation(), power(getItem()), getOwner() instanceof LivingEntity o ? o : null);
        discard();
    }

    /** The detonation: damage and knockback falling off with distance, and the mod's own HD effects. */
    public static void burst(ServerLevel sl, Vec3 at, float power, LivingEntity owner) {
        double radius = power * 1.6;
        var src = owner != null ? sl.damageSources().indirectMagic(owner, owner) : sl.damageSources().magic();
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius))) {
            double d = e.position().add(0, e.getBbHeight() / 2, 0).distanceTo(at);
            if (d > radius) continue;
            float k = (float) (1 - d / radius);
            e.hurtServer(sl, src, power * 4f * k);
            Vec3 push = e.position().subtract(at).normalize().scale(0.6 * power * k);
            e.push(push.x, 0.25 * k + push.y * 0.3, push.z);
        }
        MagicFx.shockwave(sl, at, (float) radius, BLAST_COLOR);
        MagicFx.shards(sl, at, 24, 0.35, 0xE8E8F0);
        MagicFx.motes(sl, at, 30, radius * 0.3, 0.12, BLAST_COLOR);
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 1.2f);
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1f, 0.7f);
    }
}
