package com.fatemagecraft.mysticcode;

import com.fatemagecraft.field.FieldRegistry;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Fragarach, the Answerer (TYPE-MOON wiki, "Fragarach"): a grey lead ball the Fraga line makes by
 * pouring blood on it, performing a ritual and leaving it in the basement for a month; about ten a
 * year, carried five to a case, each used once. It floats behind its user; when the enemy's strongest
 * attack begins it charges, forms a blade and is punched at them, rewriting time so it struck first:
 * a needle-thin blast through the heart, the enemy's attack wiped out. It cannot stop what "remains
 * alive after it has been killed", and it burns the user's glove and hand.
 *
 * <ul>
 *   <li>Use with open circuits: it rises and floats behind you, primed.</li>
 *   <li>The next blow on you of {@value #THRESHOLD}+ damage from a living attacker is wiped out, and
 *       the attacker takes a blow through the heart ({@value #HEART}); the ball is spent and your hand
 *       burns for {@value #BURN}. Multiple lives, reincarnation and totems answer it as they answer any
 *       killing blow.</li>
 *   <li>Made by players [the user's gap-fill]: an Unworked Fragarach (iron for the lead, a vial of
 *       blood) laid on a Ritual Pedestal inside your own Workshop and taken up {@value #DAYS} days later.
 *       Enforcers rarely carry one.</li>
 * </ul>
 * [gap-fill: every number, the priming]
 */
public class FragarachItem extends Item {
    public static final float THRESHOLD = 10f, HEART = 1000f, BURN = 2f;
    public static final int DAYS = 30;
    public static final long RIPEN_TICKS = DAYS * 24000L;

    public FragarachItem(Properties p) { super(p); }

    public static boolean primed(ItemStack s) {
        return s.getItem() instanceof FragarachItem && s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr("primed", false);
    }

    @Override public boolean isFoil(ItemStack s) { return primed(s); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        return prime(sp, player.getItemInHand(hand)) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Raises one ball behind its user. Public for tests. */
    public static boolean prime(ServerPlayer p, ItemStack stack) {
        if (!ModAttachments.get(p).circuitsActive()) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.table_needs_circuits").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (primedIn(p) != null) return false;
        ItemStack one = stack.split(1);
        CustomData.update(DataComponents.CUSTOM_DATA, one, t -> t.putBoolean("primed", true));
        if (!p.getInventory().add(one)) p.spawnAtLocation(p.level(), one);
        p.level().playSound(null, p, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 1.6f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.fragarach_primed").withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    public static @Nullable ItemStack primedIn(Player p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (primed(p.getInventory().getItem(i))) return p.getInventory().getItem(i);
        return null;
    }

    /**
     * Called before a blow lands on {@code p}: returns true when Fragarach answers it (the blow must
     * then be cancelled).
     */
    public static boolean answer(ServerPlayer p, LivingEntity attacker, float amount) {
        if (amount < THRESHOLD || attacker == p) return false;
        ItemStack ball = primedIn(p);
        if (ball == null) return false;
        ball.shrink(1);
        ServerLevel level = p.level();
        MagicFx.beam(p, attacker.getBoundingBox().getCenter(), 6, 0xF4E9A0, 0.08f);
        MagicFx.sparks(level, attacker.getBoundingBox().getCenter(), 20, 0.2, 0.3, 0.2, 0xF4E9A0);
        level.playSound(null, p, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.6f, 1.8f);
        attacker.damageCooldownTime = 0;
        attacker.hurtServer(level, level.damageSources().indirectMagic(p, p), HEART);
        p.setHealth(Math.max(1f, p.getHealth() - BURN));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.fragarach_answers").withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    // ---- Making one: laid on a pedestal in your Workshop, taken up a month later ----

    /** An unworked ball set on a pedestal remembers who laid it and when. */
    public static void laid(ServerPlayer p, ItemStack stack) {
        if (!stack.is(ModItems.UNWORKED_FRAGARACH.get())) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> {
            t.putString("maker", p.getUUID().toString());
            t.putLong("laid_at", p.level().getGameTime());
        });
    }

    /** Taken up from a pedestal: a ball laid a month ago in its maker's Workshop has become Fragarach. */
    public static ItemStack takenUp(ServerLevel level, BlockPos pedestal, ItemStack stack) {
        if (!stack.is(ModItems.UNWORKED_FRAGARACH.get())) return stack;
        CompoundTag t = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String maker = t.getStringOr("maker", "");
        long laid = t.getLongOr("laid_at", Long.MAX_VALUE);
        stack.remove(DataComponents.CUSTOM_DATA);
        if (maker.isEmpty() || level.getGameTime() - laid < RIPEN_TICKS
                || FieldRegistry.workshopOf(level, UUID.fromString(maker), pedestal) == null) return stack;
        MagicFx.sparks(level, net.minecraft.world.phys.Vec3.atCenterOf(pedestal).add(0, 0.8, 0), 12, 0.2, 0.2, 0.2, 0xF4E9A0);
        return new ItemStack(ModItems.FRAGARACH.get(), stack.getCount());
    }
}
