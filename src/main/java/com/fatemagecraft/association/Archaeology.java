package com.fatemagecraft.association;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.jewel.GemItem;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModTags;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Archaeology, the Meluastea department (TYPE-MOON wiki, "Karmaglyph Meluastea Deluc"), whose Lord "carries
 * concealed in his person a diverse array of treasures".
 * <ul>
 *   <li>{@link Overload}, Phantasm Overload, his secret: "By using Alteration on his own Magical Energy with
 *       extreme delicacy, Karmaglyph can overload the treasures beyond their normal abilities. The treasure
 *       will burn to ashes only a moment later, but for the time that it is powered up it will show Mystery
 *       far stronger than what is normal": the Mystic Code in hand, for {@link #OVERLOAD_TICKS}, makes the
 *       bearer's blows {@link #OVERLOAD_BLOWS} times as hard and their chants {@link #OVERLOAD_MYSTERY} times
 *       as strong, then burns to ash.</li>
 *   <li>{@link EtherFill}: "After Karmaglyph drains the alignment from a jewel ... he then fills the empty jewel
 *       with the colorless Ether alignment. When the Ether jewel sparkles, it disables an enemy's spell before
 *       it can reach him", a use of the "exceedingly rare" Ether affinity beyond even Rin: a magus of the Ether
 *       element turns a cut gem into an {@link ModItems#ETHER_JEWEL}, which, carried, stops one spell.</li>
 *   <li>{@link JewelFlight}: "One of his spells allows him to chew a jewel to fly", to escape: a cut gem is
 *       spent on a leap and a slow, floating fall.</li>
 * </ul>
 * Gap-fills: what counts as a treasure, every number, that only the Ether element can fill a jewel, and the
 * flight as a leap and float.
 */
public final class Archaeology {
    private Archaeology() {}

    public static final int OVERLOAD_TICKS = 200;
    public static final float OVERLOAD_BLOWS = 2f;
    public static final float OVERLOAD_MYSTERY = 2f;
    private static final String BURNS_AT = "fatemagecraft:overload_burns_at";

    /** A treasure to overload: a Mystic Code, a Noble Phantasm, or one of the treasures listed by tag. */
    public static boolean treasure(ItemStack s) {
        return !s.isEmpty() && (s.getItem() instanceof com.fatemagecraft.mysticcode.MysticCodeItem || s.has(ModDataComponents.MYSTIC_CODE.get())
                || s.is(ModTags.TREASURES) || s.is(ModTags.NOBLE_PHANTASMS));
    }

    private static void say(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
    }

    // ---- Phantasm Overload --------------------------------------------------------------------

    public static final class Overload extends SignatureCraft {
        public Overload() { super(null, null, 30f, 30f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            ItemStack held = caster.getMainHandItem();
            if (!treasure(held)) { say(caster, "message.fatemagecraft.overload_no_treasure"); return; }
            overload(caster, held);
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.overload_begun", held.getHoverName()).withStyle(ChatFormatting.GOLD));
        }
    }

    /** Overloads {@code treasure}: its bearer is filled with Mystery, and it is marked to burn. */
    public static void overload(ServerPlayer p, ItemStack treasure) {
        long burns = p.level().getGameTime() + OVERLOAD_TICKS;
        CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, treasure, t -> t.putLong(BURNS_AT, burns));
        p.addEffect(new MobEffectInstance(ModEffects.PHANTASM_OVERLOAD, OVERLOAD_TICKS, 0, false, true, true));
        MagicFx.sparks(p.level(), p.position().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0xFFD27A);
        p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.8f);
    }

    /** Whether {@code s} is an overloaded treasure whose moment is over. */
    public static boolean burntOut(ItemStack s, long now) {
        CustomData d = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().getLongOr(BURNS_AT, Long.MAX_VALUE) <= now;
    }

    /** Overloaded treasures burn to ashes; called each second for every player. */
    public static void burn(ServerPlayer p) {
        long now = p.level().getGameTime();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!burntOut(s, now)) continue;
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.overload_ashes", s.getHoverName()).withStyle(ChatFormatting.GRAY));
            inv.setItem(i, ItemStack.EMPTY);
            MagicFx.puff(p.level(), net.minecraft.core.particles.ParticleTypes.ASH, p.position().add(0, 1, 0), 40, 0.4, 0.02);
            p.level().playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1f, 0.6f);
        }
    }

    /** Outgoing blows while overloaded. */
    public static float blowFactor(@Nullable LivingEntity attacker) {
        return attacker != null && attacker.hasEffect(ModEffects.PHANTASM_OVERLOAD) ? OVERLOAD_BLOWS : 1f;
    }

    /** Chanted Mystery while overloaded. */
    public static float mysteryFactor(Player p) {
        return p.hasEffect(ModEffects.PHANTASM_OVERLOAD) ? OVERLOAD_MYSTERY : 1f;
    }

    // ---- the Ether jewel ----------------------------------------------------------------------

    public static final class EtherFill extends SignatureCraft {
        public EtherFill() { super(null, null, 20f, 20f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!data.elements().contains(Element.ETHER)) { say(caster, "message.fatemagecraft.ether_fill_element"); return; }
            if (!spendGem(caster)) { say(caster, "message.fatemagecraft.archaeology_no_gem"); return; }
            ItemStack jewel = new ItemStack(ModItems.ETHER_JEWEL.get());
            if (!caster.getInventory().add(jewel)) caster.spawnAtLocation(level, jewel);
            MagicFx.motes(level, caster.getEyePosition(), 16, 0.3, 0.02, Element.ETHER.color());
            level.playSound(null, caster.blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 1f, 1.2f);
        }
    }

    /** "When the Ether jewel sparkles, it disables an enemy's spell before it can reach him." Called on incoming damage. */
    public static boolean etherStops(LivingEntity victim, DamageSource src) {
        if (!(victim instanceof Player p) || src.getEntity() == null || src.getEntity() == victim || !src.is(DamageTypeTags.WITCH_RESISTANT_TO)) return false;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(ModItems.ETHER_JEWEL.get())) continue;
            s.shrink(1);
            if (p.level() instanceof ServerLevel level) {
                MagicFx.motes(level, p.getEyePosition(), 24, 0.6, 0.05, Element.ETHER.color());
                level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1f, 1.6f);
            }
            return true;
        }
        return false;
    }

    // ---- chewing a jewel to fly ---------------------------------------------------------------

    /** Takes one cut gem from the caster; false if they carry none. */
    private static boolean spendGem(ServerPlayer p) {
        if (p.hasInfiniteMaterials()) return true;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof GemItem) { s.shrink(1); return true; }
        }
        return false;
    }

    public static final class JewelFlight extends SignatureCraft {
        public JewelFlight() { super(null, null, 10f, 10f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!spendGem(caster)) { say(caster, "message.fatemagecraft.archaeology_no_gem"); return; }
            Vec3 look = caster.getViewVector(1f);
            caster.push(look.x * 1.6 * mystery, 0.9, look.z * 1.6 * mystery);
            caster.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(caster));
            caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, (int) (160 * mystery), 0, false, false, true));
            MagicFx.shards(level, caster.getEyePosition(), 12, 0.15, 0xFFE2F0);
            level.playSound(null, caster.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1f, 0.8f);
        }
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onPlayerTick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) burn(p);
        }
    }
}
