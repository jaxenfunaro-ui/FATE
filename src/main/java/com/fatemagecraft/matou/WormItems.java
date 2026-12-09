package com.fatemagecraft.matou;

import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.familiar.FamiliarTypes;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Matou's bred worms as items (Phase 12); see {@link WormNestBlockEntity} for how each is bred. */
public final class WormItems {
    private WormItems() {}

    /**
     * A Crest Worm: used, it is let loose as a familiar (30 s, as the Crest Worms craft); bred in jars.
     * Used crouching on a Ritual Circle, the whole stack is implanted into the user, the self-made way
     * (a quarter of them into the nerves) [gap-fill: canon shows only the Matou pit].
     */
    public static final class CrestWorm extends Item {
        public CrestWorm(Properties p) { super(p); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            if (player.isShiftKeyDown() && player instanceof net.minecraft.server.level.ServerPlayer sp
                    && com.fatemagecraft.eye.EyeRitual.circleUnder(sp) != null) {
                int took = Matou.state(sp).crestWorms() >= Matou.MAX_WORMS ? (WormBody.become(sp) ? 1 : 0)
                        : Matou.implant(sp, stack.getCount(), stack.getCount() / Matou.NERVE_SHARE);
                stack.consume(took, sp);
                return took > 0 ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
            }
            Vec3 look = player.getViewVector(1f);
            FamiliarEntity.spawn(sl, FamiliarTypes.of(FamiliarKind.CREST_WORM), player, player.position().add(look.x * 1.2, 0.1, look.z * 1.2));
            player.getItemInHand(hand).consume(1, player);
            return InteractionResult.SUCCESS_SERVER;
        }

        /** Put on a living creature by a carrier, the worm burrows in and binds it as their puppet (see {@link Puppets}). */
        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) return InteractionResult.SUCCESS;
            if (!Puppets.bind(sp, target)) return InteractionResult.PASS;
            stack.consume(1, player);
            return InteractionResult.SUCCESS_SERVER;
        }
    }

    /** A Spine Worm, bred on bone: used where a creature just died, it takes the spine's place and moves the body (see {@link Puppets}). */
    public static final class SpineWorm extends Item {
        public SpineWorm(Properties p) { super(p); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) return InteractionResult.SUCCESS;
            if (Puppets.raiseCorpse(sp, com.fatemagecraft.magecraft.craft.SignatureCraft.aimEnd(sp, 6)) == null) return InteractionResult.FAIL;
            player.getItemInHand(hand).consume(1, player);
            return InteractionResult.SUCCESS_SERVER;
        }
    }

    /**
     * A healing worm: the Matou mend flesh with worms (Zouken replaces his body with them). It
     * closes the wounds of whoever it is put on. How much it heals is a gap-fill.
     */
    public static final class HealingWorm extends Item {
        public static final float HEAL = 8f;

        public HealingWorm(Properties p) { super(p); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel sl) heal(sl, player, player.getItemInHand(hand), player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (player.level() instanceof ServerLevel sl) heal(sl, target, stack, player);
            return InteractionResult.SUCCESS;
        }

        static void heal(ServerLevel level, LivingEntity target, ItemStack stack, Player user) {
            target.heal(HEAL);
            target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, false, false, true));
            MagicFx.motes(level, target.position().add(0, target.getBbHeight() * 0.5, 0), 10, 0.3, 0.02, 0x8A3A4A);
            level.playSound(null, target, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.8f, 0.7f);
            stack.consume(1, user);
        }
    }

    /**
     * A Lust Worm, by its non-sexual canon behaviour only: it feeds on its victim and cripples them
     * (TYPE-MOON wiki, Matou). Put on a grown animal that can breed, it also sends it into love mode
     * (by the user's request). On villagers and every other creature it only feeds and cripples.
     * Damage and effect lengths are gap-fills.
     */
    public static final class LustWorm extends Item {
        public static final float FEED = 2f;
        public static final int CRIPPLE_TICKS = 200;

        public LustWorm(Properties p) { super(p); }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!(player.level() instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
            infest(sl, player, target);
            stack.consume(1, player);
            return InteractionResult.SUCCESS_SERVER;
        }

        public static void infest(ServerLevel level, Player user, LivingEntity target) {
            target.hurtServer(level, level.damageSources().indirectMagic(user, user), FEED);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, CRIPPLE_TICKS, 1, false, false, true));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, CRIPPLE_TICKS, 1, false, false, true));
            if (target instanceof Player p) p.addEffect(new MobEffectInstance(MobEffects.HUNGER, CRIPPLE_TICKS, 1, false, false, true));
            if (target instanceof Animal a && a.getAge() == 0 && a.canFallInLove()) a.setInLove(user);
            MagicFx.curse(level, target.position().add(0, target.getBbHeight() * 0.5, 0), 12, 0.3, 0.02);
            level.playSound(null, target, SoundEvents.SILVERFISH_HURT, SoundSource.PLAYERS, 0.8f, 0.6f);
        }
    }
}
