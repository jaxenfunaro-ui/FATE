package com.fatemagecraft.projection;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.Projected;
import com.fatemagecraft.magecraft.craft.Projection;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.util.Aim;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Structural Grasp (構造把握) and the traced blade's life (Phase 9).
 *
 * <ul>
 *   <li>A magus who can Trace reads a blade's structure "as if... viewing a blueprint", and the
 *   armory records "every weapon the user has seen... at a glance" (TYPE-MOON wiki). Twice a
 *   second, blades in view are recorded: what the crosshair rests on (a mob's or player's held
 *   blade, an item frame, a dropped item), blades lying or hung within a few blocks in front, and
 *   the magus's own.</li>
 *   <li>Throwing a traced copy away (Q) dismisses it: it comes apart instead of landing.</li>
 *   <li>Sneak-using a traced blade hurls it as a Broken Phantasm ({@link PhantasmEntity}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class StructuralGrasp {
    private StructuralGrasp() {}

    /** How far blades lying or hung in front of the magus are noticed without looking straight at them. */
    public static final double GLANCE_RANGE = 8;

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        if (!ModAttachments.get(p).canTrace()) return;
        for (ItemStack blade : inView(p)) grasp(p, blade);
    }

    /** Blades the magus can see right now. */
    public static List<ItemStack> inView(ServerPlayer p) {
        List<ItemStack> out = new ArrayList<>();
        Entity looked = Aim.trace(p, Projection.SCAN_RANGE).entity();
        switch (looked) {
            case ItemEntity item -> out.add(item.getItem());
            case ItemFrame frame -> out.add(frame.getItem());
            case LivingEntity living -> { out.add(living.getMainHandItem()); out.add(living.getOffhandItem()); }
            case null, default -> {}
        }
        out.add(p.getMainHandItem());
        out.add(p.getOffhandItem());
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1f);
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(GLANCE_RANGE),
                e -> e instanceof ItemEntity || e instanceof ItemFrame || e instanceof EmbeddedBlade)) {
            Vec3 to = e.position().subtract(eye);
            if (to.length() > GLANCE_RANGE || look.dot(to.normalize()) < 0.7 || !p.hasLineOfSight(e)) continue;
            out.add(switch (e) {
                case ItemEntity item -> item.getItem();
                case ItemFrame frame -> frame.getItem();
                case EmbeddedBlade blade -> blade.blade();
                default -> ItemStack.EMPTY;
            });
        }
        out.removeIf(s -> !graspable(s));
        return out;
    }

    /** Blades only: melee weapons, and Archer's named Noble Phantasms. */
    public static boolean graspable(ItemStack s) {
        return !s.isEmpty() && (Projection.isMeleeWeapon(s) || s.is(com.fatemagecraft.registry.ModTags.NOBLE_PHANTASMS));
    }

    /** Records the blade if it is new; returns whether it was. */
    public static boolean grasp(ServerPlayer p, ItemStack blade) {
        Armory a = ProjectionRegistry.armory(p);
        Armory next = a.record(blade);
        if (next == a) return false;
        ProjectionRegistry.setArmory(p, next);
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.grasped", blade.getHoverName(), next.size())
                .withStyle(ChatFormatting.AQUA));
        Vec3 eye = p.getEyePosition().add(p.getViewVector(1f).scale(0.8));
        MagicFx.glyphs(p.level(), eye, 3, 0.2, 0x9BE7FF);
        p.level().playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 1.6f);
        return true;
    }

    public static boolean isTraced(ItemStack s) {
        Projected tag = s.get(ModDataComponents.PROJECTED.get());
        return tag != null && tag.traced();
    }

    /** A traced copy thrown away is dismissed. */
    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        ItemEntity item = event.getEntity();
        if (!(item.level() instanceof ServerLevel sl) || !isTraced(item.getItem())) return;
        Projection.fadeEffects(sl, item.position(), item.getItem());
        event.getPlayer().sendOverlayMessage(Component.translatable("message.fatemagecraft.dismissed", item.getItem().getHoverName())
                .withStyle(ChatFormatting.DARK_AQUA));
        event.setCanceled(true);
    }

    /** Sneak-use a traced blade: Broken Phantasm. */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        ItemStack held = event.getItemStack();
        if (!event.getEntity().isShiftKeyDown() || !isTraced(held) || !graspable(held)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        var p = event.getEntity();
        PhantasmEntity thrown = new PhantasmEntity(sl, p, held);
        thrown.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, 2.2f, 0.5f);
        sl.addFreshEntity(thrown);
        sl.playSound(null, p, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1f, 0.8f);
        held.shrink(1);
    }
}
