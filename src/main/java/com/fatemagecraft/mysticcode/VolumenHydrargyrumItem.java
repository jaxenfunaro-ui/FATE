package com.fatemagecraft.mysticcode;

import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/**
 * Volumen Hydrargyrum (月霊髄液): Kayneth El-Melloi Archibald's masterwork, a self-moving body of
 * mercury that guards and strikes on its own, carrying thousands of pre-set responses. It runs on
 * the Od stored in it, so infuse it before battle.
 *
 * <p>Modes (sneak-use cycles): <b>Dormant → Auto-Guard → Seek-and-Destroy</b>.
 * <ul>
 *   <li><b>Auto-Guard</b>: intercepts incoming melee and projectile hits. Each block costs
 *       {@value #GUARD_COST_PER_DAMAGE} Od per point of damage stopped. If the reservoir can't cover
 *       a hit, the hit gets through.</li>
 *   <li><b>Seek-and-Destroy</b>: use to lash out as a whip in a {@value #WHIP_RANGE}-block arc,
 *       and the mercury also strikes the nearest hostile on its own every 1.5 s.</li>
 * </ul>
 * It only reacts to things with a physical body (melee, projectiles). Fire, falling, magic and the
 * like get through, just as the mercury could not stop Kiritsugu's Origin Bullet.
 */
public class VolumenHydrargyrumItem extends MysticCodeItem {
    public static final int DORMANT = 0, AUTO_GUARD = 1, SEEK = 2;
    public static final float GUARD_COST_PER_DAMAGE = 3.0f;
    public static final double WHIP_RANGE = 7.0;
    private static final float WHIP_COST = 15f;
    private static final float AUTO_STRIKE_COST = 8f;
    /** Ticks a block keeps the mercury raised, matching vanilla's post-hit invulnerability. */
    private static final int GUARD_WINDOW = 20;
    private static final int MERCURY = 0xC9D1D9;

    public VolumenHydrargyrumItem(Properties properties) {
        super(properties, 800f);
    }

    public static int mode(ItemStack stack) { return state(stack).mode(); }

    @Override protected boolean toggleOnSneakUse() { return false; }
    @Override protected float upkeep(ItemStack stack) { return 0.4f; }

    @Override
    protected @Nullable String modeKey(ItemStack stack) {
        return switch (mode(stack)) {
            case AUTO_GUARD -> "mode.fatemagecraft.volumen.guard";
            case SEEK -> "mode.fatemagecraft.volumen.seek";
            default -> "mode.fatemagecraft.volumen.dormant";
        };
    }

    @Override
    public void setActive(ItemStack stack, ServerPlayer player, boolean active) {
        super.setActive(stack, player, active);
        if (!active) setState(stack, state(stack).withMode(DORMANT));
    }

    @Override
    protected InteractionResult useCode(ServerLevel level, ServerPlayer player, InteractionHand hand, ItemStack stack) {
        if (player.isShiftKeyDown()) {
            int next = (mode(stack) + 1) % 3;
            if (next != DORMANT && storedOd(stack) <= 0) {
                player.sendOverlayMessage(Component.translatable("message.fatemagecraft.code_depleted", getName(stack)).withStyle(ChatFormatting.GRAY));
                return InteractionResult.FAIL;
            }
            setState(stack, state(stack).withMode(next).withActive(next != DORMANT));
            level.playSound(null, player, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.PLAYERS, 0.7f, next == DORMANT ? 0.8f : 1.6f);
            player.sendOverlayMessage(Component.translatable("tooltip.fatemagecraft.mode", Component.translatable(modeKey(stack)))
                    .withStyle(ChatFormatting.WHITE));
            return InteractionResult.SUCCESS_SERVER;
        }
        if (mode(stack) == SEEK && isActive(stack)) {
            if (!spend(stack, player, WHIP_COST)) return InteractionResult.FAIL;
            whip(level, player);
            player.getCooldowns().addCooldown(stack, 12);
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.PASS;
    }

    // ---- active behaviour ----

    @Override
    protected void activeTick(ItemStack stack, ServerLevel level, ServerPlayer player, @Nullable EquipmentSlot slot) {
        if (player.tickCount % 2 == 0) orbit(level, player);
        if (mode(stack) == SEEK && player.tickCount % 30 == 0) autoStrike(stack, level, player);
    }

    private static void orbit(ServerLevel level, ServerPlayer player) {
        double t = player.tickCount * 0.25;
        var dust = new DustParticleOptions(MERCURY, 0.9f);
        for (int i = 0; i < 3; i++) {
            double a = t + i * (Math.PI * 2 / 3);
            double y = player.getY() + 1.0 + Math.sin(t * 0.7 + i) * 0.35;
            level.sendParticles(dust, player.getX() + Math.cos(a) * 1.1, y, player.getZ() + Math.sin(a) * 1.1, 1, 0, 0, 0, 0);
        }
    }

    private void autoStrike(ItemStack stack, ServerLevel level, ServerPlayer player) {
        LivingEntity target = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(6.0),
                        e -> e instanceof Enemy && e.isAlive())
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(player))).orElse(null);
        if (target == null || !spend(stack, player, AUTO_STRIKE_COST)) return;
        target.hurtServer(level, level.damageSources().indirectMagic(player, player), 5.0f + 2 * quality(player));
        tendril(level, player.position().add(0, 1.0, 0), target.position().add(0, target.getBbHeight() / 2, 0));
        level.playSound(null, target, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6f, 1.4f);
    }

    private static void whip(ServerLevel level, ServerPlayer player) {
        Vec3 look = player.getViewVector(1f).multiply(1, 0, 1).normalize();
        Vec3 origin = player.position().add(0, 1.0, 0);
        DamageSource source = level.damageSources().playerAttack(player);
        float damage = 6.0f + 2 * quality(player);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(WHIP_RANGE),
                e -> e != player && e.isAlive())) {
            Vec3 to = target.position().add(0, 1.0, 0).subtract(origin);
            if (to.length() > WHIP_RANGE || to.multiply(1, 0, 1).normalize().dot(look) < 0.55) continue; // ~113° arc
            target.hurtServer(level, source, damage);
            target.knockback(0.6, -to.x, -to.z, source, damage);
        }
        for (int i = -6; i <= 6; i++) {
            double a = Math.toRadians(i * 9);
            Vec3 dir = new Vec3(look.x * Math.cos(a) - look.z * Math.sin(a), 0, look.x * Math.sin(a) + look.z * Math.cos(a));
            tendril(level, origin, origin.add(dir.scale(WHIP_RANGE * 0.9)));
        }
        level.playSound(null, player, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.7f);
    }

    private static void tendril(ServerLevel level, Vec3 from, Vec3 to) {
        var dust = new DustParticleOptions(MERCURY, 0.7f);
        Vec3 d = to.subtract(from);
        int steps = (int) Math.max(2, d.length() * 2);
        for (int i = 1; i <= steps; i++) {
            Vec3 p = from.add(d.scale(i / (double) steps));
            level.sendParticles(dust, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    private static float quality(ServerPlayer player) {
        return ModAttachments.get(player).circuitQuality();
    }

    // ---- auto-guard, called from MysticCodeEvents ----

    /** Finds the first awake Volumen in Auto-Guard mode in the player's inventory. */
    public static @Nullable ItemStack findGuard(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof VolumenHydrargyrumItem && mode(s) == AUTO_GUARD && state(s).active()) return s;
        }
        return null;
    }

    /** Attempts to stop a hit of {@code amount}. Returns true if the mercury took it. */
    public static boolean tryGuard(ServerPlayer player, DamageSource source, float amount) {
        if (source.getDirectEntity() == null || source.getDirectEntity() == player) return false;
        ItemStack stack = findGuard(player);
        if (stack == null) return false;
        // The mercury wall is still up from the last block: absorb follow-ups for free. A cancelled hit
        // never starts vanilla's invulnerability ticks, so without this slimes and mobs that hit on
        // contact would "land" (and be charged for) a blow every tick.
        if (player.damageCooldownTime > GUARD_WINDOW / 2) return true;
        VolumenHydrargyrumItem code = (VolumenHydrargyrumItem) stack.getItem();
        float cost = amount * GUARD_COST_PER_DAMAGE;
        if (code.storedOd(stack) < cost) return false;
        code.setStoredOd(stack, code.storedOd(stack) - cost);
        player.damageCooldownTime = GUARD_WINDOW;

        ServerLevel level = player.level();
        Vec3 from = source.getDirectEntity().position();
        Vec3 shield = player.position().add(0, 1.0, 0).lerp(from.add(0, 0.5, 0), 0.35);
        level.sendParticles(new DustParticleOptions(MERCURY, 1.4f), shield.x, shield.y, shield.z, 24, 0.35, 0.45, 0.35, 0);
        level.sendParticles(ParticleTypes.CRIT, shield.x, shield.y, shield.z, 6, 0.2, 0.2, 0.2, 0.2);
        level.playSound(null, player, SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.0f, 1.5f);
        return true;
    }
}
