package com.fatemagecraft.mysticcode;

import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Jeweled Sword Zelretch (宝石剣ゼルレッチ), replica. It is built from the Tohsaka family's
 * inheritance, the Kischur Zelretch Schweinorg's assignment to reach the Second Magic.
 *
 * <p>Its blade opens onto parallel worlds. Each swing borrows the Mana of a neighbouring timeline in
 * which the same magus stands in the same place, so its supply is effectively limitless and
 * ignores local leylines and Civilization. The bottleneck is the wielder's body:
 * <ul>
 *   <li>Hold use (circuits open) to fire a sustained Ether beam. Each pulse refills the
 *       wielder's held Mana to capacity from the parallel worlds.</li>
 *   <li>Each pulse costs 1 durability, because the replica is not a true Kaleidoscope.</li>
 *   <li>Wielders with fewer than {@value #CIRCUIT_REQUIREMENT} circuits take Circuit Heat, hunger
 *       and Od strain that scale with how far short they fall. Weak magi burn out within seconds.</li>
 * </ul>
 */
public class ZelretchJeweledSwordItem extends MysticCodeItem {
    public static final int CIRCUIT_REQUIREMENT = 50;
    private static final int PULSE_INTERVAL = 3;
    private static final double RANGE = 48;

    public ZelretchJeweledSwordItem(Properties properties) {
        super(properties.sword(ToolMaterial.DIAMOND, 2.0f, -2.4f).durability(600), 0f);
    }

    @Override protected boolean toggleOnSneakUse() { return false; }

    @Override
    protected InteractionResult useCode(ServerLevel level, ServerPlayer player, InteractionHand hand, ItemStack stack) {
        MagusData data = ModAttachments.get(player);
        if (!data.isAwakened() || !data.circuitsActive()) {
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.table_needs_circuits").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        level.playSound(null, player, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 0.6f);
        return InteractionResult.CONSUME;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.BOW; }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
        if (!(entity instanceof ServerPlayer player) || !(level instanceof ServerLevel sl)) return;
        if ((72000 - ticksRemaining) % PULSE_INTERVAL != 0) return;
        MagusData data = ModAttachments.get(player);
        if (!data.circuitsActive()) { player.stopUsingItem(); return; }

        // Mana from parallel worlds: limitless, independent of local density.
        data.setMana(data.manaCapacity());
        fireBeam(sl, player, data, (72000 - ticksRemaining) / PULSE_INTERVAL);
        strain(player, data);

        InteractionHand hand = player.getUsedItemHand();
        stack.hurtAndBreak(1, player, hand);
    }

    private static void fireBeam(ServerLevel level, ServerPlayer player, MagusData data, int pulse) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1f);
        Vec3 end = level.clip(new ClipContext(eye, eye.add(look.scale(RANGE)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getLocation();

        float damage = 3.0f + 1.5f * data.circuitQuality();
        DamageSource source = level.damageSources().indirectMagic(player, player);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.0),
                e -> e != player && e.isAlive())) {
            if (target.getBoundingBox().inflate(0.4).clip(eye, end).isPresent()) {
                target.damageCooldownTime = 0; // a continuous beam: every pulse lands
                target.hurtServer(level, source, damage);
            }
        }

        // Kaleidoscope: the beam cycles through the spectrum as it crosses timelines.
        Vec3 d = end.subtract(eye);
        int steps = (int) (d.length() * 1.5);
        for (int i = 2; i <= steps; i++) {
            float hue = ((pulse * 0.07f) + i * 0.02f) % 1f;
            int rgb = Mth.hsvToRgb(hue, 0.55f, 1.0f);
            Vec3 p = eye.add(d.scale(i / (double) steps)).subtract(0, 0.15, 0);
            level.sendParticles(new DustParticleOptions(rgb, 1.3f), p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0);
        }
        if (pulse % 4 == 0) level.playSound(null, player, SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.8f, 1.8f);
    }

    /** The price of channelling infinite Mana through an inadequate circuit system. */
    private static void strain(Player player, MagusData data) {
        float deficit = Math.max(0, CIRCUIT_REQUIREMENT - data.circuitQuantity()) / (float) CIRCUIT_REQUIREMENT;
        if (deficit <= 0) return;
        data.setCircuitHeat(data.circuitHeat() + 5.0f * deficit);
        data.setOd(data.od() - data.odMax() * 0.01f * deficit);
        player.causeFoodExhaustion(0.6f * deficit);
        if (data.circuitHeat() > MagusBalance.HEAT_OVERHEAT * 0.6f) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1, true, false));
        }
    }
}
