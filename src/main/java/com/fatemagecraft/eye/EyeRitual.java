package com.fatemagecraft.eye;

import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ritual that roots a Mystic Eye in a body (TYPE-MOON wiki: "Mystic Eyes are something
 * developed and rooted within one's own body"), and Spiritual Surgery, "a process similar to
 * forging a Magic Crest" that can only make Charm-type eyes and does not always succeed.
 *
 * <p>Layout (a gap-fill the user approved): stand in a Ritual Circle with four Ritual Pedestals
 * two blocks out on each side, each holding a reagent of the eye's tier (1 cut quartz or amethyst,
 * 2 ruby or sapphire, 3 cut diamond); open your circuits and use the eye (or a cut diamond, for
 * Surgery), then stay in the circle holding it for {@value #SECONDS} seconds.
 */
public final class EyeRitual {
    private EyeRitual() {}

    public static final int SECONDS = 10;
    public static final float SURGERY_SUCCESS = 0.7f;
    public static final int SURGERY_TIER = 2;
    public static final int REJECTION_TICKS = 12000;
    public static final int FAILED_SURGERY_BLIND_TICKS = 6000;
    public static final int RITUAL_COLOR = 0xB06CF0;

    private static final Map<UUID, Ritual> RITUALS = new ConcurrentHashMap<>();

    private record Ritual(BlockPos circle, boolean surgery, int ticks) {}

    /** The pedestals around a circle, in order. */
    public static List<BlockPos> pedestals(BlockPos circle) {
        return List.of(circle.north(2), circle.east(2), circle.south(2), circle.west(2));
    }

    public static int reagentTier(ItemStack s) {
        if (s.is(ModItems.CUT_DIAMOND.get())) return 3;
        if (s.is(ModItems.RUBY.get()) || s.is(ModItems.SAPPHIRE.get())) return 2;
        if (s.is(ModItems.CUT_QUARTZ.get()) || s.is(ModItems.CUT_AMETHYST.get())) return 1;
        return 0;
    }

    /** The lowest reagent tier on the four pedestals, or 0 if any is missing. */
    public static int pedestalTier(Level level, BlockPos circle) {
        int tier = 3;
        for (BlockPos p : pedestals(circle)) {
            if (!(level.getBlockEntity(p) instanceof RitualPedestalBlockEntity be)) return 0;
            tier = Math.min(tier, reagentTier(be.item()));
        }
        return tier;
    }

    public static @Nullable BlockPos circleUnder(Player p) {
        BlockPos at = p.blockPosition();
        if (isCircle(p.level().getBlockState(at))) return at;
        return isCircle(p.level().getBlockState(at.below())) ? at.below() : null;
    }

    /** Any drawn ritual circle: the Ritual Circle or Sisigou's bone-chalk one. */
    public static boolean isCircle(net.minecraft.world.level.block.state.BlockState s) {
        return s.is(ModBlocks.RITUAL_CIRCLE.get()) || s.is(ModBlocks.BONE_CHALK_CIRCLE.get());
    }

    private static int neededTier(ItemStack held) {
        if (held.getItem() instanceof MysticEyeItem eye) return eye.type().rank().reagentTier();
        return held.is(ModItems.CUT_DIAMOND.get()) ? SURGERY_TIER : 0;
    }

    /** Starts the ritual if the player stands in a ready circle holding an eye (or a cut diamond). */
    public static boolean begin(Player player, ItemStack held) {
        if (!(player instanceof ServerPlayer p)) return circleUnder(player) != null;
        BlockPos circle = circleUnder(p);
        if (circle == null) return false;
        boolean surgery = !(held.getItem() instanceof MysticEyeItem);
        if (!surgery && MysticEyeItem.bond(held).isAttunedTo(p.getUUID()))
            return fail(p, "message.fatemagecraft.eye_already_attuned");
        if (!ModAttachments.get(p).circuitsActive()) return fail(p, "message.fatemagecraft.circuits_closed");
        int need = neededTier(held);
        if (pedestalTier(p.level(), circle) < need)
            return fail(p, "message.fatemagecraft.eye_ritual_reagents", Component.translatable("message.fatemagecraft.reagent_tier." + need));
        RITUALS.put(p.getUUID(), new Ritual(circle, surgery, 0));
        p.sendOverlayMessage(Component.translatable(surgery ? "message.fatemagecraft.surgery_begin" : "message.fatemagecraft.eye_ritual_begin", SECONDS)
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        p.level().playSound(null, circle, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7f, 1.6f);
        return true;
    }

    public static void cancel(Player p) {
        RITUALS.remove(p.getUUID());
    }

    public static boolean inProgress(Player p) {
        return RITUALS.containsKey(p.getUUID());
    }

    public static void tick(ServerPlayer p) {
        Ritual r = RITUALS.get(p.getUUID());
        if (r == null) return;
        ItemStack held = p.getMainHandItem();
        boolean holding = r.surgery() ? held.is(ModItems.CUT_DIAMOND.get()) : held.getItem() instanceof MysticEyeItem;
        if (!r.circle().equals(circleUnder(p)) || !holding || !ModAttachments.get(p).circuitsActive()
                || pedestalTier(p.level(), r.circle()) < neededTier(held)) {
            RITUALS.remove(p.getUUID());
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.eye_ritual_broken").withStyle(ChatFormatting.RED));
            return;
        }
        int ticks = r.ticks() + 1;
        ServerLevel level = p.level();
        if (ticks % 10 == 0) {
            for (BlockPos ped : pedestals(r.circle()))
                MagicFx.stream(level, MagicFx.mote(RITUAL_COLOR), Vec3.atCenterOf(ped).add(0, 0.6, 0), p.getEyePosition(), 3);
            MagicFx.motes(level, Vec3.atBottomCenterOf(r.circle()).add(0, 0.1, 0), 8, 1.2, 0.02, RITUAL_COLOR);
        }
        if (ticks < SECONDS * 20) {
            RITUALS.put(p.getUUID(), new Ritual(r.circle(), r.surgery(), ticks));
            return;
        }
        RITUALS.remove(p.getUUID());
        for (BlockPos ped : pedestals(r.circle()))
            if (level.getBlockEntity(ped) instanceof RitualPedestalBlockEntity be) be.setItem(ItemStack.EMPTY);
        if (r.surgery()) surgery(p, held);
        else attune(p, held);
        MagicFx.shockwave(level, Vec3.atBottomCenterOf(r.circle()).add(0, 0.2, 0), 3f, RITUAL_COLOR);
    }

    /** Roots the held eye in this body. An artificial eye is rejected like a foreign organ. */
    public static void attune(ServerPlayer p, ItemStack eye) {
        EyeBond bond = MysticEyeItem.bond(eye);
        eye.set(com.fatemagecraft.registry.ModDataComponents.EYE_BOND.get(), bond.attunedTo(p.getUUID()));
        if (bond.artificial()) p.addEffect(new MobEffectInstance(ModEffects.EYE_REJECTION, REJECTION_TICKS, 0, false, false, true));
        p.level().playSound(null, p, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 0.8f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.eye_attuned",
                Component.translatable(((MysticEyeItem) eye.getItem()).type().translationKey())).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /** Spiritual Surgery: an artificial Charm eye, if the operation takes. */
    public static void surgery(ServerPlayer p, ItemStack diamond) {
        diamond.consume(1, p);
        if (p.getRandom().nextFloat() >= SURGERY_SUCCESS) {
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, FAILED_SURGERY_BLIND_TICKS, 0, false, false, true));
            p.level().playSound(null, p, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1f, 0.7f);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.surgery_failed").withStyle(ChatFormatting.RED));
            return;
        }
        ItemStack eye = EyeService.eyeItem(MysticEyeType.CHARM, EyeBond.ARTIFICIAL.attunedTo(p.getUUID()));
        p.addEffect(new MobEffectInstance(ModEffects.EYE_REJECTION, REJECTION_TICKS, 0, false, false, true));
        p.getInventory().placeItemBackInInventory(eye, net.minecraft.util.Prediction.SERVER_ONLY);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.surgery_done").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static boolean fail(ServerPlayer p, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY));
        return false;
    }
}
