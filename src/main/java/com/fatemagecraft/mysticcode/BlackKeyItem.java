package com.fatemagecraft.mysticcode;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Black Keys (黒鍵): the Church's conceptual weapon. Each is a hilt whose blade is formed from
 * prayer and scripture. They are Sacraments rather than Thaumaturgy, so any faithful wielder can
 * throw them, magus or not.
 * <ul>
 *   <li>Use: throw one Key.</li>
 *   <li>Sneak-use: throw three in a fan, held between the fingers the way Executors like
 *       Kotomine Kirei throw them.</li>
 *   <li>Thrown at a sprint: the Iron Plate Effect, a martial throw that hits far harder.</li>
 *   <li>A Key engraved with a {@link BurialRite} (crafted with its reagent) lays that rite on
 *       whatever it pierces.</li>
 * </ul>
 */
public class BlackKeyItem extends Item {
    private static final float SPEED = 2.4f;

    public BlackKeyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        // The fan throws three; with fewer than three in the stack a sneak-throw throws one.
        int count = player.isShiftKeyDown() && (player.getAbilities().instabuild || stack.getCount() >= 3) ? 3 : 1;
        float[] spread = count == 3 ? new float[]{-7f, 0f, 7f} : new float[]{0f};
        for (float yaw : spread) {
            BlackKeyEntity key = new BlackKeyEntity(sl, player, stack.copyWithCount(1));
            key.ironPlate = player.isSprinting();
            key.shootFromRotation(player, player.getXRot(), player.getYRot() + yaw, 0f, SPEED, 0.4f);
            sl.addFreshEntity(key);
        }
        sl.playSound(null, player, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
        player.getCooldowns().addCooldown(stack, (count == 3 ? 16 : 6) + (player.isSprinting() ? 14 : 0));
        stack.consume(count, player);   // after the cooldown: an emptied stack's cooldown would land on air
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> out, TooltipFlag flag) {
        BurialRite rite = stack.get(com.fatemagecraft.registry.ModDataComponents.BLACK_KEY_RITE.get());
        if (rite != null) out.accept(Component.translatable("rite.fatemagecraft." + rite.getSerializedName()).withStyle(s -> s.withColor(rite == BurialRite.EXCARNATION ? 0x8A7AA0 : rite.color)));
        out.accept(Component.translatable("item.fatemagecraft.black_key.desc").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }
}
