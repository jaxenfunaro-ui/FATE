package com.fatemagecraft.jewel;

import com.fatemagecraft.vfx.MagicFx;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Magecraft Table: a workbench for engraving a formula into a charged gem.
 * <ul>
 *   <li>Use a charged gem on it (circuits open) to inscribe the next craft you know, paying
 *       that craft's inscription cost in prana. Use it again to cycle to the next craft.</li>
 *   <li>Sneak-use to erase the inscription.</li>
 *   <li>Use with an empty hand to open the lineage screen
 *       ({@link com.fatemagecraft.lineage.LineageService}).</li>
 * </ul>
 */
public class MagecraftTableBlock extends Block {
    /** The cloth-covered Einzbern workshop table and its jar; matches the Blockbench model (tools/blockbench/magecraft_table.bbmodel). */
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 13, 16),          // the cloth-covered table
            Block.box(11, 13, 2, 14.5, 16, 5.5));    // the jar

    public MagecraftTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Empty hand: open the lineage screen (found, engrave, refine, split, write grimoires). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        com.fatemagecraft.lineage.LineageService.openedTable(sp, pos);
        MagusSync.sendNow(sp);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new com.fatemagecraft.network.OpenTablePayload(pos));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(com.fatemagecraft.registry.ModItems.VOLUMEN_HYDRARGYRUM.get()))
            return player instanceof ServerPlayer sp ? com.fatemagecraft.familiar.Trimmau.reprogram(sp, stack, pos) : InteractionResult.SUCCESS;
        if (!(stack.getItem() instanceof GemItem gem)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ServerLevel sl = sp.level();
        JewelCharge charge = GemItem.charge(stack);

        if (sp.isShiftKeyDown()) {
            if (charge.inscribed().isEmpty()) return InteractionResult.PASS;
            stack.set(com.fatemagecraft.registry.ModDataComponents.JEWEL_CHARGE.get(), charge.withInscription(Optional.empty()));
            sl.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 0.8f);
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.inscription_erased").withStyle(ChatFormatting.GRAY));
            return InteractionResult.SUCCESS_SERVER;
        }

        MagusData data = ModAttachments.get(sp);
        if (!data.isAwakened() || !data.circuitsActive()) {
            return fail(sp, "message.fatemagecraft.table_needs_circuits");
        }
        if (charge.storedOd() <= 0) return fail(sp, "message.fatemagecraft.gem_uncharged");
        if (stack.getCount() > 1) return fail(sp, "message.fatemagecraft.one_vessel");   // one cost would inscribe the whole stack

        List<Magecraft> known = new ArrayList<>();
        for (Identifier id : data.castableCrafts()) { // crest formulae included
            Magecraft m = ModMagecraft.get(id);
            if (m != null) known.add(m);
        }
        if (known.isEmpty()) return fail(sp, "message.fatemagecraft.no_known_crafts");

        int current = charge.inscribed().map(id -> indexOf(known, id)).orElse(-1);
        Magecraft next = known.get((current + 1) % known.size());

        var result = PranaService.channel(sp, data, next.inscriptionCost(), next.element());
        if (!result.success()) return fail(sp, "message.fatemagecraft.insufficient_prana");

        stack.set(com.fatemagecraft.registry.ModDataComponents.JEWEL_CHARGE.get(), charge.withInscription(Optional.of(next.id())));
        sl.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1f, 1.1f);
        var above = new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5);
        MagicFx.glyphs(sl, above, 14, 0.35, 0xE2364C);
        MagicFx.motes(sl, above, 10, 0.3, 0.03, 0xFF8A96);
        sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.inscribed", next.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        MagusSync.sendNow(sp);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static int indexOf(List<Magecraft> list, Identifier id) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).id().equals(id)) return i;
        return -1;
    }

    private static InteractionResult fail(ServerPlayer sp, String key) {
        sp.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
        return InteractionResult.FAIL;
    }
}
