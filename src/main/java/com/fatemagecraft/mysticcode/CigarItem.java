package com.fatemagecraft.mysticcode;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Waver Velvet's cigars (TYPE-MOON wiki, Mystic Code page quoting the Case Files material book): one of
 * the few Mystic Codes he carries, the tobacco blended by himself, in kinds for defence, for setting up
 * Bounded Fields, for calming the mind and for activating Magic Circuits.
 *
 * <ul>
 *   <li>Defence: Resistance I for 60 s.</li>
 *   <li>Bounded Field: for 2 minutes a circle you work into the land takes half the time.</li>
 *   <li>Calm: your circuits cool at once.</li>
 *   <li>Circuits: they open without an Aria.</li>
 * </ul>
 * [gap-fill: every effect's form and length]
 */
public class CigarItem extends Item {
    public enum Kind { DEFENCE, FIELD, CALM, CIRCUITS }

    public final Kind kind;

    public CigarItem(Kind kind, Properties p) { super(p); this.kind = kind; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!smoke(p, kind)) return InteractionResult.FAIL;
        player.getItemInHand(hand).consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Public for tests. */
    public static boolean smoke(ServerPlayer p, Kind kind) {
        MagusData d = ModAttachments.get(p);
        switch (kind) {
            case DEFENCE -> p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1200, 0));
            case FIELD -> p.addEffect(new MobEffectInstance(ModEffects.FIELD_BLEND, 2400, 0));
            case CALM -> d.setCircuitHeat(0);
            case CIRCUITS -> {
                if (!d.isAwakened()) return false;
                d.setCircuitsActive(true);
            }
        }
        MagusSync.sendNow(p);
        MagicFx.motes(p.level(), p.getEyePosition().add(p.getLookAngle().scale(0.4)), 10, 0.15, 0.01, 0xC8C4BC);
        p.level().playSound(null, p, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.PLAYERS, 0.6f, 1.4f);
        return true;
    }
}
