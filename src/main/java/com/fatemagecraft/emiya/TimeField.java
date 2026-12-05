package com.fatemagecraft.emiya;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.field.BoundedFieldMode;
import com.fatemagecraft.field.FieldRegistry;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

import java.util.List;

/**
 * Norikata Emiya's Time Alteration at full size: the family's Bounded Field laid over an area by
 * ritual, before Kiritsugu shrank it into his own body. TYPE-MOON wiki: Time Manipulation "can only
 * stagnate or accelerate time"; Norikata halted the flow of time in one hundred flowers, which
 * "never age or wither".
 *
 * <p>It is two modes of a consecrated ritual circle, raised only by an owner who knows Time
 * Alteration [gap-fill: canon shows no mechanics, only that it is large and needs ritual]:
 * <ul>
 *   <li>{@link BoundedFieldMode#TIME_ACCEL}: the ground inside lives twice as fast (each second one
 *       more second of random ticks) and the young grow up twice as fast.</li>
 *   <li>{@link BoundedFieldMode#TIME_STAGNATE}: nothing inside ages. Crops do not grow, the young do
 *       not grow up, and intruders crawl.</li>
 * </ul>
 */
public final class TimeField {
    private TimeField() {}

    /** Half-height of the field's slab of ground, in blocks. */
    public static final int HEIGHT = 4;
    public static final int ACCEL_COLOR = 0xF2C45A, STAGNATE_COLOR = 0x8CC8E8;

    /** A time mode needs a ritual (a circle) and an owner who knows the family's craft. */
    public static boolean canRaise(BoundedFieldBlockEntity be, ServerPlayer owner) {
        return be.anchor().ritual && ModAttachments.get(owner).knows(ModMagecraft.DOUBLE_ACCEL.getId());
    }

    /** Vanilla random ticks per second over the field's ground, so adding them once doubles its time. */
    public static int ticksPerSecond(ServerLevel sl, int r) {
        double blocks = Math.PI * r * r * (2 * HEIGHT + 1);
        return (int) Math.round(blocks * sl.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED) * 20 / 4096.0);
    }

    /** One second of Accel. */
    public static void accel(ServerLevel sl, BoundedFieldBlockEntity be, int r, List<LivingEntity> near) {
        RandomSource rnd = sl.getRandom();
        BlockPos c = be.getBlockPos();
        for (int i = ticksPerSecond(sl, r); i > 0; i--) {
            double a = rnd.nextDouble() * Math.PI * 2, d = Math.sqrt(rnd.nextDouble()) * r;
            BlockPos p = c.offset((int) Math.round(Math.cos(a) * d), rnd.nextInt(2 * HEIGHT + 1) - HEIGHT, (int) Math.round(Math.sin(a) * d));
            if (!sl.isLoaded(p)) continue;
            BlockState s = sl.getBlockState(p);
            if (s.isRandomlyTicking()) s.randomTick(sl, p, rnd);
        }
        for (LivingEntity e : near)
            if (e instanceof AgeableMob m && m.getAge() < 0 && inside(be, e)) m.setAge(Math.min(0, m.getAge() + 20));
        if (sl.getGameTime() % 60 < 20) MagicFx.motes(sl, be.center().add(0, 0.6, 0), 12, r * 0.4, 0.06, ACCEL_COLOR);
    }

    /** One second of Stagnate. */
    public static void stagnate(ServerLevel sl, BoundedFieldBlockEntity be, int r, List<LivingEntity> near) {
        for (LivingEntity e : near) {
            if (!inside(be, e)) continue;
            if (e instanceof AgeableMob m && m.getAge() != 0) m.setAge(m.getAge() + (m.getAge() < 0 ? -20 : 20));   // undo the second that passed
            if (be.isIntruder(e)) {
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 3, true, true));
                e.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 30, 2, true, true));
            }
        }
        if (sl.getGameTime() % 60 < 20) MagicFx.motes(sl, be.center().add(0, 0.6, 0), 8, r * 0.4, 0.005, STAGNATE_COLOR);
    }

    private static boolean inside(BoundedFieldBlockEntity be, LivingEntity e) {
        return be.contains(e.position()) && Math.abs(e.getY() - be.getBlockPos().getY()) <= HEIGHT + 2;
    }

    /** A raised Stagnate field holding {@code pos}, if any. */
    public static boolean stagnated(Level level, BlockPos pos) {
        Vec3 v = Vec3.atCenterOf(pos);
        for (BoundedFieldBlockEntity f : FieldRegistry.fields(level))
            if (!f.isRemoved() && f.mode() == BoundedFieldMode.TIME_STAGNATE && f.isPowered() && f.contains(v)
                    && Math.abs(pos.getY() - f.getBlockPos().getY()) <= HEIGHT) return true;
        return false;
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        /** The hundred flowers: what grows does not grow inside a stagnated field. */
        @SubscribeEvent
        public static void onCropGrow(CropGrowEvent.Pre event) {
            if (event.getLevel() instanceof Level l && !l.isClientSide() && stagnated(l, event.getPos()))
                event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
        }
    }
}
