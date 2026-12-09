package com.fatemagecraft.mysticcode;

import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * The Holy Shrouds: cloths that wrapped saints' remains, used by members of the Holy Church as
 * Mystic Codes (TYPE-MOON wiki, "Holy Shroud").
 *
 * <ul>
 *   <li><b>Magdalene</b> ("Shroud of Magdalene", Caren Hortensia): it binds men so they cannot move,
 *       reaching out "as if it has its own will"; it does not work on women and harms no one. Used, it
 *       reaches up to {@value #REACH} blocks and binds its target for {@value #BIND_SECONDS} s. Entities
 *       tagged {@code #fatemagecraft:female} slip it; Minecraft players have no sex, so it always takes
 *       a player [gap-fill].</li>
 *   <li><b>Martin</b> ("Shroud of Martin", Kirei, Shirou): it seals a "certain event" or returns it to
 *       normal; wrapped round Shirou's arm, it held Archer's arm back. Held in the off-hand, every harmful
 *       effect on the bearer is sealed away, neither ticking nor running out, and comes back as it was
 *       when the shroud is put away [gap-fill: how the sealing is played].</li>
 * </ul>
 * Priests sell both to members of the Burial Agency [gap-fill].
 */
public class HolyShroudItem extends Item {
    public enum Kind { MAGDALENE, MARTIN }

    public static final int REACH = 12, BIND_SECONDS = 10;
    public static final TagKey<EntityType<?>> FEMALE = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("fatemagecraft", "female"));
    private static final String SEALED = "fatemagecraft.martin_sealed";

    public final Kind kind;

    public HolyShroudItem(Kind kind, Properties p) {
        super(p);
        this.kind = kind;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (kind != Kind.MAGDALENE) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        LivingEntity target = SignatureCraft.aimed(sp, REACH);
        if (target == null) return InteractionResult.FAIL;
        bind(sp, target);
        player.getCooldowns().addCooldown(player.getItemInHand(hand), BIND_SECONDS * 20);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** The shroud reaches for the target; false if it slips a woman. Public for tests. */
    public static boolean bind(ServerPlayer p, LivingEntity target) {
        ServerLevel level = p.level();
        MagicFx.stream(level, MagicFx.mote(0xB0142A), p.getEyePosition(), target.getBoundingBox().getCenter(), 6);
        if (!(target instanceof Player) && target.is(FEMALE)) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.magdalene_slips").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        target.addEffect(new MobEffectInstance(ModEffects.SHROUD_BOUND, BIND_SECONDS * 20, 0, false, true, true));
        level.playSound(null, target, SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.2f, 0.7f);
        return true;
    }

    /** Each tick: a Shroud of Martin in the off-hand seals harmful effects away; put away, they return. */
    public static void martinTick(ServerPlayer p) {
        boolean held = p.getOffhandItem().getItem() instanceof HolyShroudItem s && s.kind == Kind.MARTIN;
        CompoundTag data = p.getPersistentData();
        if (held) {
            List<MobEffectInstance> harmful = new ArrayList<>();
            for (MobEffectInstance e : p.getActiveEffects())
                if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) harmful.add(e);
            if (harmful.isEmpty()) return;
            ListTag list = data.getListOrEmpty(SEALED);
            for (MobEffectInstance e : harmful) {
                MobEffectInstance.CODEC.encodeStart(NbtOps.INSTANCE, new MobEffectInstance(e)).ifSuccess(list::add);
                p.removeEffect(e.getEffect());
            }
            data.put(SEALED, list);
            MagicFx.motes(p.level(), p.position().add(0, 1, 0), 8, 0.3, 0.01, 0xC8202E);
        } else if (data.contains(SEALED)) {
            for (var t : data.getListOrEmpty(SEALED))
                MobEffectInstance.CODEC.parse(NbtOps.INSTANCE, t).ifSuccess(p::addEffect);
            data.remove(SEALED);
        }
    }

    public static boolean hasSealed(ServerPlayer p) { return p.getPersistentData().contains(SEALED); }
}
