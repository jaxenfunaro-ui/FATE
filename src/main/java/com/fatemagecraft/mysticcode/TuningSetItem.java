package com.fatemagecraft.mysticcode;

import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Melvin Weins's tuning set (TYPE-MOON wiki, "Melvin Weins"; the material book calls his tuning tools a
 * Renaissance Mystic Code assembled by his mother): in the novel he strikes a tuning fork on his violin
 * case and paints medicine on Yvette's neck like a magic circle, raising her Magic Crest output by 20%
 * for a while. Used on another magus who carries a crest, their chanted crafts gain 20% Mystery for
 * {@value #SECONDS} s. [gap-fill: the length, Mystery as the output]
 */
public class TuningSetItem extends Item {
    public static final int SECONDS = 180;
    public static final float BOOST = 1.2f;

    public TuningSetItem(Properties p) { super(p); }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        return tune(p, target) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Public for tests. */
    public static boolean tune(ServerPlayer p, LivingEntity target) {
        if (!(target instanceof ServerPlayer other) || other == p || ModAttachments.get(other).crest().isEmpty()) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.tuning_needs_crest").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        other.addEffect(new MobEffectInstance(ModEffects.CREST_TUNED, SECONDS * 20, 0));
        p.level().playSound(null, other, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1f, 1.5f);
        MagicFx.glyphs(p.level(), other.getEyePosition().add(0, -0.3, 0), 8, 0.2, 0xE8D8A0);
        return true;
    }

    /** The Mystery multiplier for a tuned magus's chant. */
    public static float boost(Player p) { return p.hasEffect(ModEffects.CREST_TUNED) ? BOOST : 1f; }
}
