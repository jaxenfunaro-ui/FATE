package com.fatemagecraft.alchemy;

import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.familiar.FamiliarService;
import com.fatemagecraft.familiar.FamiliarTypes;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

/**
 * Touko Aozaki's Projection Machine (幻燈機械), kept in her Orange Bag (TYPE-MOON wiki, "Touko Aozaki"):
 * "a suitcase with a projector installed inside. It shapes an Ether Clump in the form of a monstrous
 * cat that cannot be destroyed unless the suitcase is destroyed. It also has the ability to heal Touko
 * by enveloping her." Its modes are Run (走る), Devour (食べる) and Spoil (甘える).
 *
 * <p>Use: project the cat, or withdraw it. Sneak-use with the cat out: change its mode.
 * <ul>
 *   <li>{@link Mode#RUN}: fast, quick claws.</li>
 *   <li>{@link Mode#DEVOUR}: slower, heavy bites that hold the prey.</li>
 *   <li>{@link Mode#SPOIL}: it stays by its master and envelops them, healing {@value #HEAL} health a second.</li>
 * </ul>
 * Every blow on the cat wears the case instead; when the case breaks, or its master no longer carries
 * it, the cat is gone. Gap-fills: what each mode does, the case's durability, the healing.
 */
public class ProjectionMachineItem extends Item {
    public enum Mode { RUN, DEVOUR, SPOIL }

    public static final float HEAL = 1f;

    public ProjectionMachineItem(Properties p) { super(p); }

    public static ItemStack caseOf(Player p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(ModItems.PROJECTION_MACHINE.get())) return inv.getItem(i);
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        List<FamiliarEntity> cats = FamiliarService.familiars(sp, FamiliarKind.ETHER_CAT);
        if (cats.isEmpty()) project(sp);
        else if (sp.isShiftKeyDown()) {
            FamiliarEntity cat = cats.getFirst();
            Mode next = Mode.values()[(cat.catMode().ordinal() + 1) % Mode.values().length];
            cat.setCatMode(next);
            sp.sendSystemMessage(Component.translatable("message.fatemagecraft.ether_cat_mode",
                    Component.translatable("mode.fatemagecraft.ether_cat." + next.name().toLowerCase())).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        } else cats.forEach(c -> vanish(sp.level(), c));
        return InteractionResult.SUCCESS_SERVER;
    }

    public static FamiliarEntity project(ServerPlayer p) {
        Vec3 look = p.getViewVector(1f);
        FamiliarEntity cat = FamiliarEntity.spawn(p.level(), FamiliarTypes.of(FamiliarKind.ETHER_CAT), p,
                p.position().add(look.x * 1.5, 0, look.z * 1.5));
        MagicFx.curse(p.level(), cat.position().add(0, 0.5, 0), 20, 0.5, 0.03);
        p.level().playSound(null, p, SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.8f, 0.6f);
        return cat;
    }

    private static void vanish(ServerLevel level, FamiliarEntity cat) {
        MagicFx.curse(level, cat.position().add(0, 0.5, 0), 16, 0.5, 0.03);
        cat.discard();
    }

    /** Once a second: no case, no cat; in Spoil it heals its master. False if the cat is gone. */
    public static boolean tickCat(ServerLevel level, FamiliarEntity cat, Player owner) {
        if (caseOf(owner).isEmpty()) { vanish(level, cat); return false; }
        if (cat.catMode() == Mode.SPOIL && cat.distanceToSqr(owner) < 9 && owner.getHealth() < owner.getMaxHealth()) {
            owner.heal(HEAL);
            MagicFx.curse(level, owner.position().add(0, 1, 0), 6, 0.4, 0.01);
        }
        return true;
    }

    /** A blow on the cat passes "only a light ripple" through it and wears the case; false (no harm to the cat). */
    public static boolean struck(ServerLevel level, FamiliarEntity cat, float amount) {
        if (!(cat.owner() instanceof ServerPlayer owner)) { vanish(level, cat); return false; }
        ItemStack bag = caseOf(owner);
        if (bag.isEmpty()) { vanish(level, cat); return false; }
        bag.hurtAndBreak(Math.max(1, (int) Math.ceil(amount)), level, owner, item -> {});
        MagicFx.curse(level, cat.position().add(0, 0.5, 0), 4, 0.3, 0.01);
        if (bag.isEmpty()) {
            owner.sendSystemMessage(Component.translatable("message.fatemagecraft.ether_cat_case_broken").withStyle(ChatFormatting.GRAY));
            vanish(level, cat);
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.fatemagecraft.projection_machine").withStyle(ChatFormatting.GRAY));
    }
}
