package com.fatemagecraft.alchemy;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Touko Aozaki's puppet body (TYPE-MOON wiki, "Touko Aozaki"): "a perfect puppet imitation of
 * herself"; "even if her body is destroyed and her soul is severed, the next Touko simply awakens".
 * "The closer the proximity, the more likely she will inherit the original's will, and the further
 * away ... the greater a blank in her memory proportional to the distance will be formed."
 *
 * <p>Built at the Doll-maker's Bench from a Blood Vial and placed anywhere, one at a time: placing a
 * new one forgets the last. When its maker dies (and their Magic Crest has not already saved them)
 * they wake in it with full health; the body is used up. They lose a share of their experience
 * levels and Od proportional to the distance, all of it at {@value #BLANK_DISTANCE} blocks or across
 * dimensions. Broken, the body is gone. Gap-fills: the recipe, one body at a time, the losses (the
 * blank in memory), keeping what they carried.
 */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class PuppetBody {
    private PuppetBody() {}

    public static final double BLANK_DISTANCE = 2000;
    private static final String KEY = "fatemagecraft:puppet_body";

    /** The magus's body waits here now; any earlier one is forgotten. */
    public static void register(ServerPlayer p, Level level, BlockPos pos) {
        CompoundTag t = new CompoundTag();
        t.putString("dim", level.dimension().identifier().toString());
        t.putInt("x", pos.getX());
        t.putInt("y", pos.getY());
        t.putInt("z", pos.getZ());
        p.getPersistentData().put(KEY, t);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.puppet_body_placed").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    public static boolean hasBody(ServerPlayer p) { return p.getPersistentData().contains(KEY); }

    /** On death: wakes the magus in their puppet body. False if they have none (or it was broken). */
    public static boolean wake(ServerPlayer p) {
        CompoundTag t = p.getPersistentData().getCompoundOrEmpty(KEY);
        if (t.isEmpty()) return false;
        p.getPersistentData().remove(KEY);
        Identifier dim = Identifier.tryParse(t.getStringOr("dim", ""));
        ServerLevel level = dim == null ? null : p.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        BlockPos pos = new BlockPos(t.getIntOr("x", 0), t.getIntOr("y", 0), t.getIntOr("z", 0));
        if (level == null || !level.getBlockState(pos).is(ModBlocks.PUPPET_BODY.get())) return false;

        double distance = level == p.level() ? Math.sqrt(p.blockPosition().distSqr(pos)) : BLANK_DISTANCE;
        float blank = (float) Math.min(1, distance / BLANK_DISTANCE);
        MagicFx.motes(p.level(), p.position().add(0, 1, 0), 20, 0.4, 0.05, 0xC8A882);
        level.removeBlock(pos, false);

        p.setHealth(p.getMaxHealth());
        p.removeAllEffects();
        p.clearFire();
        p.resetFallDistance();
        p.getFoodData().setFoodLevel(20);
        p.setExperienceLevels(Math.round(p.experienceLevel * (1 - blank)));
        MagusData d = ModAttachments.get(p);
        d.setOd(d.od() * (1 - blank));
        MagusSync.sendNow(p);
        p.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(pos), Vec3.ZERO, p.getYRot(), 0, TeleportTransition.DO_NOTHING));
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1f, 0.8f);
        MagicFx.motes(level, Vec3.atCenterOf(pos), 24, 0.5, 0.05, 0xC8A882);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.puppet_body_wake", Math.round(blank * 100))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    /** After the Magic Crest (LOW) has had its chance to keep the old body alive. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer p && wake(p)) event.setCanceled(true);
    }
}
