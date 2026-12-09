package com.fatemagecraft.field;

import com.fatemagecraft.jewel.GemItem;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlockEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * An anchor of a {@link BoundedFieldBlockEntity}: a runestone, a Jewel Barrier or a ritual circle
 * ({@link FieldAnchor}). Its owner is whoever placed it.
 * <ul>
 *   <li>Sneak-use (empty hand): cycle the mode (off, alarm, repel, conceal, and on a circle whose
 *       owner knows Time Alteration, time accel and time stagnate).</li>
 *   <li>Use with circuits open: channel {@value #CHANNEL} prana into the stone.</li>
 *   <li>Use with a charged gem: pour the gem's stored Od into the stone.</li>
 *   <li>Otherwise use shows the field's status.</li>
 * </ul>
 */
public class BoundedFieldBlock extends BaseEntityBlock {
    public static final EnumProperty<BoundedFieldMode> MODE = EnumProperty.create("mode", BoundedFieldMode.class);
    public static final float CHANNEL = 40f;

    public final FieldAnchor anchor;
    private final VoxelShape shape;

    /** {@code shape} matches the Blockbench model. */
    public BoundedFieldBlock(FieldAnchor anchor, VoxelShape shape, Properties properties) {
        super(properties);
        this.anchor = anchor;
        this.shape = shape;
        registerDefaultState(stateDefinition.any().setValue(MODE, BoundedFieldMode.OFF));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MODE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BoundedFieldBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.BOUNDED_FIELD.get(), BoundedFieldBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (by instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof BoundedFieldBlockEntity be) {
            be.claim(sp);
            sp.sendSystemMessage(Component.translatable("message.fatemagecraft.field_placed").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof BoundedFieldBlockEntity be))
            return InteractionResult.SUCCESS;
        if (!be.isOwner(sp)) return status(sp, be);
        if (sp.isShiftKeyDown()) {
            BoundedFieldMode next = state.getValue(MODE).next();
            while (next.time() && !com.fatemagecraft.emiya.TimeField.canRaise(be, sp)
                    || next == BoundedFieldMode.ISOLATE && !Isolation.canRaise(be, sp)
                    || next == BoundedFieldMode.DISPLACE && !Displacement.canRaise(be, sp)) next = next.next();
            return setMode(sp, (ServerLevel) level, pos, state, be, next);
        }
        MagusData data = ModAttachments.get(sp);
        if (data.isAwakened() && data.circuitsActive()) {
            float want = Math.min(CHANNEL, be.capacity() - be.prana());
            if (want <= 0.5f) return status(sp, be);
            if (!PranaService.channel(sp, data, want, null).success()) {
                sp.sendSystemMessage(Component.translatable("message.fatemagecraft.insufficient_prana").withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
            be.addPrana(want);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1f, 1.2f);
            MagicFx.motes((ServerLevel) level, be.center().add(0, 0.5, 0), 10, 0.3, 0.03, state.getValue(MODE).color);
            MagusSync.sendNow(sp);
        }
        return status(sp, be);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof GemItem gem) || gem.storedOd(stack) <= 0) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof BoundedFieldBlockEntity be))
            return InteractionResult.SUCCESS;
        if (!be.isOwner(sp)) return status(sp, be);
        if (stack.getCount() > 1) {   // a stack shares one charge: pouring it would empty every gem for the Od of one
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.one_vessel").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        float mult = be.anchor().gemPour;   // a Jewel Barrier holds a jewel's Od better
        float poured = be.addPrana(gem.storedOd(stack) * mult);
        if (poured <= 0) return status(sp, be);
        gem.setStoredOd(stack, Math.max(0, gem.storedOd(stack) - poured / mult));
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 0.8f);
        MagicFx.motes((ServerLevel) level, be.center().add(0, 0.5, 0), 14, 0.3, 0.04, 0xFF8A96);
        return status(sp, be);
    }

    private static InteractionResult setMode(ServerPlayer sp, ServerLevel level, BlockPos pos, BlockState state,
                                             BoundedFieldBlockEntity be, BoundedFieldMode mode) {
        level.setBlock(pos, state.setValue(MODE, mode), Block.UPDATE_ALL);
        level.playSound(null, pos, mode == BoundedFieldMode.OFF ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.BEACON_ACTIVATE,
                SoundSource.BLOCKS, 0.7f, 1.4f);
        if (mode != BoundedFieldMode.OFF) MagicFx.shockwave(level, be.center().add(0, -0.4, 0), be.radius(), mode.color);
        return status(sp, be);
    }

    private static InteractionResult status(ServerPlayer sp, BoundedFieldBlockEntity be) {
        Component msg = !be.isOwner(sp) ? Component.translatable("message.fatemagecraft.field_foreign", be.ownerName())
                : !be.consecrated() ? Component.translatable("message.fatemagecraft.field_unconsecrated", be.anchor().ritualSeconds())
                : Component.translatable("message.fatemagecraft.field_status",
                    Component.translatable("field.fatemagecraft.mode." + be.mode().getSerializedName()),
                    Math.round(be.prana()), Math.round(be.capacity()), be.radius());
        sp.sendSystemMessage(msg.copy().withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof BoundedFieldBlockEntity be
                && !be.isOwner(player) && be.owner() != null && be.isPowered()) {
            ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(be.owner());
            if (owner != null) owner.sendSystemMessage(Component.translatable("message.fatemagecraft.field_broken",
                    player.getDisplayName(), pos.getX() + ", " + pos.getY() + ", " + pos.getZ()).withStyle(ChatFormatting.RED), true);
        }
        // a field of a Hounouden is part of its owner's body: breaking it hurts them (shortcut: only a player's breaking)
        if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof BoundedFieldBlockEntity be
                && !be.isOwner(player) && be.workshop() != null && be.workshop().hounouden()) Isolation.pain(sl, be.owner());
        return super.playerWillDestroy(level, pos, state, player);
    }
}
