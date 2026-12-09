package com.fatemagecraft.eye.zeppelin;

import com.fatemagecraft.eye.EyeService;
import com.fatemagecraft.eye.MysticEyeItem;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * The Rail Zeppelin's Mystic Eye Projector (TYPE-MOON wiki, "Rail Zeppelin"): it "uses the main car
 * Rircapello and the Spiritual Nature Regression-type Lense Roseeye to push the abilities of a given
 * Mystic Eye to its absolute limits, completely incinerating it to exhibit power hundreds to
 * thousands of times its normal capabilities". Use it holding a Mystic Eye: the eye burns away and
 * its power fires through the lens as a beam {@value #REACH} blocks long, wherever you look, laying
 * the eye's effect at full strength on everything in it. Gap-fills: the reach, the beam's width and
 * each eye's numbers at full strength; and that passive eyes light up everything in the beam.
 */
public class MysticEyeProjectorBlock extends HorizontalDirectionalBlock {
    public static final int REACH = 64;
    private static final double WIDTH = 1.5;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 15, 15);

    public MysticEyeProjectorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof MysticEyeItem eye)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            project(sp, server, eye.type());
            stack.shrink(1);   // "completely incinerating it"
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable("message.fatemagecraft.projector_empty"));
        return InteractionResult.SUCCESS;
    }

    /** Fires {@code type} at full strength along the player's look; returns everything it struck. */
    public static List<LivingEntity> project(ServerPlayer p, ServerLevel level, MysticEyeType type) {
        Vec3 from = p.getEyePosition(), dir = p.getViewVector(1f), to = from.add(dir.scale(REACH));
        List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(WIDTH), e -> {
            if (e == p || !e.isAlive()) return false;
            if (e instanceof Player other && (other.isCreative() || other.isSpectator() || !p.canHarmPlayer(other))) return false;
            Vec3 rel = e.getBoundingBox().getCenter().subtract(from);
            double along = rel.dot(dir);
            return along > 0 && along < REACH && rel.subtract(dir.scale(along)).length() < WIDTH + e.getBbWidth() / 2;
        });
        int rgb = type.rank().color(0);
        MagicFx.beam(p, to, 30, rgb, 3f);
        MagicFx.shockwave(level, from.add(dir.scale(1.5)), 3f, rgb);
        level.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5f, 0.6f);
        for (LivingEntity e : hit) strike(p, level, type, e);
        return hit;
    }

    private static void strike(ServerPlayer p, ServerLevel level, MysticEyeType type, LivingEntity e) {
        boolean mob = !(e instanceof Player);
        switch (type) {
            case CHARM, ILLUSION, COMPULSION -> {
                if (e instanceof Mob m) EyeService.beguile(m, 1200);
                else effects(e, new MobEffectInstance(MobEffects.NAUSEA, 300), new MobEffectInstance(MobEffects.DARKNESS, 300));
            }
            case ENCHANTMENT -> {
                if (e instanceof Mob m) EyeService.enthrall(m, p);
                else effects(e, new MobEffectInstance(MobEffects.SLOWNESS, 300, 3));
            }
            case BINDING -> effects(e, new MobEffectInstance(MobEffects.SLOWNESS, 600, 6), new MobEffectInstance(ModEffects.BOUND, 600, 0));
            case FLAME -> {
                e.igniteForSeconds(20);
                e.hurtServer(level, level.damageSources().indirectMagic(p, p), 20f);
            }
            case JINX -> effects(e, new MobEffectInstance(ModEffects.MISFORTUNE, 6000), new MobEffectInstance(MobEffects.UNLUCK, 6000));
            case DISTORTION -> e.hurtServer(level, level.damageSources().indirectMagic(p, p), 40f);
            case PETRIFICATION -> { for (int i = 0; i < EyeService.PETRIFY_STAGES && e.isAlive(); i++) EyeService.petrify(p, level, e); }
            case DEATH_PERCEPTION -> e.hurtServer(level, level.damageSources().indirectMagic(p, p), mob ? Float.MAX_VALUE : 40f);
            default -> effects(e, new MobEffectInstance(MobEffects.GLOWING, 1200));   // the seeing eyes: everything in the beam laid bare
        }
    }

    private static void effects(LivingEntity e, MobEffectInstance... all) {
        for (MobEffectInstance i : all) e.addEffect(i);
    }
}
