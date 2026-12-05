package com.fatemagecraft.material;

import com.fatemagecraft.jewel.JewelCharge;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.OdVessel;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * A vial of a magus's own blood. TYPE-MOON wiki ("Magical Energy"): a magus's fluids hold magical
 * energy for some time after leaving the body, and drinking a magus's blood replenishes mana; Rin
 * drips her blood onto jewels to store her surplus ("Rin Tohsaka").
 *
 * <ul>
 *   <li>Drawn by sneak-using a glass bottle with circuits open ({@link MaterialEvents}): costs
 *       {@link #HEALTH} health and takes up to {@link #DRAW} Od into the vial [gap-fill numbers].</li>
 *   <li>Used with a gem (or any Od vessel) in the other hand: the blood is dripped on it and its
 *       prana goes into the stone, Rin's way.</li>
 *   <li>Otherwise used: drunk, giving its prana back as Mana [gap-fill: at full value].</li>
 * </ul>
 * The prana rides on the {@link JewelCharge} component, as a gem's does.
 */
public class BloodVialItem extends Item {
    public static final float HEALTH = 4f;
    public static final float DRAW = 20f;

    public BloodVialItem(Properties p) {
        super(p.component(ModDataComponents.JEWEL_CHARGE.get(), JewelCharge.EMPTY));
    }

    public static float prana(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.JEWEL_CHARGE.get(), JewelCharge.EMPTY).storedOd();
    }

    public static ItemStack of(float prana) {
        ItemStack s = new ItemStack(ModItems.BLOOD_VIAL.get());
        s.set(ModDataComponents.JEWEL_CHARGE.get(), JewelCharge.EMPTY.withOd(prana));
        return s;
    }

    /** Draws a vial from the player: false (and nothing taken) without open circuits or Od. */
    public static boolean draw(ServerPlayer p, ItemStack bottle) {
        MagusData d = ModAttachments.get(p);
        if (!d.isAwakened() || !d.circuitsActive() || d.od() < 1f) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.blood_needs_circuits").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        float took = Math.min(DRAW, d.od());
        d.setOd(d.od() - took);
        MagusSync.sendNow(p);
        p.hurtServer(p.level(), p.damageSources().magic(), HEALTH);
        bottle.consume(1, p);
        ItemStack vial = of(took);
        if (!p.getInventory().add(vial)) p.spawnAtLocation(p.level(), vial);
        p.level().playSound(null, p, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1f, 0.7f);
        MagicFx.sparks(p.level(), p.position().add(0, 1, 0), 8, 0.2, 0.3, 0.2, 0x8A0E1E);
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ItemStack vial = player.getItemInHand(hand);
        // In a Ritual Circle, a sneaking use is the rite of the Origin Bullets instead.
        if (com.fatemagecraft.mysticcode.OriginBullets.applies(sp))
            return com.fatemagecraft.mysticcode.OriginBullets.ritual(sp, vial) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        float prana = prana(vial);
        if (other.getItem() instanceof OdVessel vessel) {
            float room = vessel.capacity(other) - vessel.storedOd(other);
            if (room <= 0) return InteractionResult.FAIL;
            vessel.setStoredOd(other, vessel.storedOd(other) + Math.min(room, prana));
            MagicFx.sparks(sl, player.position().add(0, 1.2, 0), 10, 0.2, 0.2, 0.2, 0xB0142A);
            level.playSound(null, player, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.8f);
        } else {
            MagusData d = ModAttachments.get(sp);
            d.setMana(d.mana() + prana);
            MagusSync.sendNow(sp);
            level.playSound(null, player, SoundEvents.HONEY_DRINK.value(), SoundSource.PLAYERS, 1f, 0.8f);
        }
        vial.consume(1, player);
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
        if (!player.getInventory().add(bottle)) sp.spawnAtLocation(sl, bottle);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.fatemagecraft.blood_prana", Mth.floor(prana(stack))).withStyle(ChatFormatting.DARK_RED));
    }
}
