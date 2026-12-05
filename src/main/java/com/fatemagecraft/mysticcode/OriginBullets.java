package com.fatemagecraft.mysticcode;

import com.fatemagecraft.eye.EyeRitual;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * The rite that makes the Origin Bullets. TYPE-MOON wiki ("Thompson Contender"): Kiritsugu's first
 * and second ribs on both sides were ground to dust, condensed with a craft that preserves his soul,
 * and sealed as the cores of 66 bullets that make his Origin, Severing and Binding, real in the target.
 *
 * <p>Sneak-use a Vial of Blood standing in a Ritual Circle with open circuits. Only a magus whose
 * Origin is Severing and Binding can do it [gap-fill, the user's], and only once: the ribs are gone
 * for good (max health {@value #RIB_HEALTH} lower, permanently) and the 66 bullets are all there
 * will ever be. [gap-fill: the trigger, the health cost]
 */
public final class OriginBullets {
    private OriginBullets() {}

    public static final int BULLETS = 66;
    public static final float RIB_HEALTH = -4f;
    public static final Identifier RIBS = Identifier.fromNamespaceAndPath("fatemagecraft", "origin_bullet_ribs");

    public static boolean ribsTaken(ServerPlayer p) {
        var hp = p.getAttribute(Attributes.MAX_HEALTH);
        return hp != null && hp.hasModifier(RIBS);
    }

    /** Performs the rite; false (with a message) if this magus cannot. */
    public static boolean ritual(ServerPlayer p, ItemStack vial) {
        MagusData d = ModAttachments.get(p);
        String refusal = !d.circuitsActive() ? "message.fatemagecraft.table_needs_circuits"
                : d.origin() != Origin.SEVERING_AND_BINDING ? "message.fatemagecraft.ribs_wrong_origin"
                : ribsTaken(p) ? "message.fatemagecraft.ribs_taken" : null;
        if (refusal != null) {
            p.sendSystemMessage(Component.translatable(refusal).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        p.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(RIBS, RIB_HEALTH, AttributeModifier.Operation.ADD_VALUE));
        p.hurtServer(p.level(), p.damageSources().magic(), 6f);
        vial.shrink(1);
        ItemStack bullets = new ItemStack(ModItems.ORIGIN_BULLET_ITEM.get(), BULLETS);
        if (!p.getInventory().add(bullets)) p.spawnAtLocation(p.level(), bullets);
        MagicFx.sparks(p.level(), p.position().add(0, 1, 0), 24, 0.3, 0.4, 0.3, 0xC21F35);
        MagicFx.shockwave(p.level(), p.position(), 2.5f, 0x9A9AA8);
        p.level().playSound(null, p, SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 1f, 0.6f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.ribs_sealed").withStyle(ChatFormatting.DARK_RED), true);
        return true;
    }

    /** Whether a sneaking use of a vial here is the rite rather than a drink. */
    public static boolean applies(ServerPlayer p) {
        return p.isShiftKeyDown() && EyeRitual.circleUnder(p) != null;
    }
}
