package com.fatemagecraft.mysticcode;

import com.fatemagecraft.magic.MagicService;
import com.fatemagecraft.magic.TrueMagic;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * Jeweled Sword Kischur Zelretch Schweinorg, the original (TYPE-MOON wiki, "Second Magic"): Zelretch's
 * own weapon, "the greatest treasure of humanity", whose true form is a staff. It uses the
 * Multi-Dimensional Refraction Phenomenon, a fragment of the Second Magic: it opens a small gap onto
 * the same place in a parallel world, draws its mana, and when that is spent opens another, so its
 * supply is "functionally endless"; the mana channelled into it fires as a beam of light. Rin and
 * Illya call it a Conceptual Weapon that "matches or outperforms" Excalibur. Through a special magic
 * circle, the "Magic Square", Zelretch fired a "virtually endless ether cannon" that pushed back the
 * mirror image of the moon the Crimson Moon dropped on the planet.
 *
 * <ul>
 *   <li>Unlike Shirou's projection ({@link ZelretchJeweledSwordItem}) it never wears out.</li>
 *   <li>Its beam hits {@value #POWER}x as hard and twice as wide.</li>
 *   <li>The Magician of the Second sneaks and holds use for the Magic Square: a wider, stronger
 *       ether cannon over a magic circle. That is Magic, so the Counter Force answers its first use
 *       and Avalon turns it away. Only the Magician's body bears the flow without strain.</li>
 * </ul>
 * Gap-fills: the numbers, the Magic Square being a sneak-use, others bearing the same strain as the replica.
 */
public class KischurJeweledSwordItem extends ZelretchJeweledSwordItem {
    public static final float POWER = 2.5f;
    public static final float SQUARE_POWER = 4f;

    public KischurJeweledSwordItem(Properties properties) { super(properties); }

    private static boolean magician(ServerPlayer p) {
        return MagicService.magicOf(p).equals(Optional.of(TrueMagic.SECOND));
    }

    @Override
    protected void pulse(ServerLevel level, ServerPlayer player, MagusData data, int pulse) {
        if (player.isShiftKeyDown() && magician(player) && MagicService.use(player, TrueMagic.SECOND, null)) {
            MagicFx.circle(player, PULSE_INTERVAL + 2, TrueMagic.SECOND.color, 3);
            fireBeam(level, player, data, pulse, SQUARE_POWER, 3f, true);
            return;
        }
        fireBeam(level, player, data, pulse, POWER, 2f, false);
    }

    @Override protected boolean strains(ServerPlayer player) { return !magician(player); }

    @Override protected boolean wears() { return false; }
}
