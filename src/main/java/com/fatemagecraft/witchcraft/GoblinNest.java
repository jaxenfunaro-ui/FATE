package com.fatemagecraft.witchcraft;

import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * May Riddell Archelot's Goblin Nest (TYPE-MOON wiki, "May Riddell Archelot", from Mahou Tsukai no Yoru's extra story
 * "Potete dormire, ma nessun rida"): a spell of Modern Black Magic "whose exact nature is unknown". She avoided the
 * rain drops so as not to get wet, used a Goblin to keep a helicopter from the rain's turbulence, and, with the phone
 * lines cut for everyone, still called her father twice and sent her coordinates to a military helicopter.
 * <p>
 * Casting it raises the ward for {@link #WARD_TICKS}: the rain keeps off the witch, it no longer buffets her broom
 * ({@link BroomFlight}), and {@code /magus goblin <player> <message>} carries a message and her coordinates to anyone,
 * in any world.
 * <p>
 * Gap-fills: the ward's length and cost, that rain buffets broom flight at all, the command (Minecraft has no phone
 * line to cut, so the goblin's message is what carries her position, as May's did).
 */
public final class GoblinNest {
    private GoblinNest() {}

    public static final int WARD_TICKS = 1200;
    private static final int COLOR = 0x7FCF6A;

    // shortcut: wards live in memory; a restart drops them (recast)
    private static final Map<UUID, Long> WARDS = new ConcurrentHashMap<>();

    public static boolean warded(ServerPlayer p) {
        Long until = WARDS.get(p.getUUID());
        return until != null && p.level().getGameTime() <= until;
    }

    /** Rain on a broom rider the goblins don't shelter. */
    public static boolean storm(ServerPlayer p) {
        return p.level().isRainingAt(p.blockPosition().above()) && !warded(p);
    }

    /** While it rains on the warded witch, the goblins' canopy shows above her. */
    public static void tick(ServerPlayer p) {
        if (p.level().getGameTime() % 5 == 0 && warded(p) && p.level().isRainingAt(p.blockPosition().above())
                && p.level() instanceof ServerLevel level)
            MagicFx.motes(level, p.position().add(0, 2.2, 0), 4, 0.6, 0.01, COLOR);
    }

    /** The goblin carries a message and the sender's coordinates; only while the ward is up. */
    public static boolean send(ServerPlayer from, ServerPlayer to, String message) {
        if (!warded(from)) {
            from.sendSystemMessage(Component.translatable("message.fatemagecraft.goblin_nest_none").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (com.fatemagecraft.field.WorkshopService.cutOff(from.level(), from.blockPosition(), to.level(), to.blockPosition(), from.getUUID())) {
            com.fatemagecraft.field.WorkshopService.tellCutOff(from);
            return false;
        }
        to.sendSystemMessage(Component.translatable("message.fatemagecraft.goblin_nest_message", from.getName(), message,
                from.getBlockX(), from.getBlockY(), from.getBlockZ(), from.level().dimension().identifier().toString())
                .withStyle(ChatFormatting.GREEN));
        if (from != to) from.sendSystemMessage(Component.translatable("message.fatemagecraft.goblin_nest_sent", to.getName())
                .withStyle(ChatFormatting.GRAY), true);
        if (from.level() instanceof ServerLevel level) MagicFx.motes(level, from.position().add(0, 2, 0), 8, 0.2, 0.05, COLOR);
        return true;
    }

    public static final class Ward extends SignatureCraft {
        public Ward() { super(null, null, 5f, 5f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            WARDS.put(caster.getUUID(), level.getGameTime() + (long) (WARD_TICKS * Math.max(1f, mystery)));
            MagicFx.motes(level, caster.position().add(0, 2.2, 0), 24, 0.8, 0.02, COLOR);   // the goblins' canopy
            level.playSound(null, caster.blockPosition(), SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, SoundSource.PLAYERS, 0.8f, 1.3f);
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.goblin_nest_up").withStyle(ChatFormatting.GREEN), true);
        }
    }
}
