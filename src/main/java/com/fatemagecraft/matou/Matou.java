package com.fatemagecraft.matou;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/**
 * The Matou (Makiri / Zolgen) magecraft of Absorption, "to bind something to one's self"
 * (TYPE-MOON wiki, "Matou"). The pit and the self ritual that call {@link #implant} come in later steps.
 */
public final class Matou {
    private Matou() {}

    public static MatouState state(Player p) { return p.getData(ModAttachments.MATOU); }

    /** Zouken "cannot use Curses" because of the Matou attribute; carrying Crest Worms bars Gandr. */
    public static boolean barsCurses(Player p) { return state(p).carrier(); }

    /**
     * Puts {@code worms} Crest Worms ({@code nerve} of them in the nerves) into {@code p}. Sakura's
     * implantation "changed her element to Water"; the old alignment is overwritten
     * [gap-fill: canon has only Sakura's case, so every carrier is made Water alone].
     */
    public static void implant(Player p, int worms, int nerve) {
        MatouState s = state(p);
        p.setData(ModAttachments.MATOU, new MatouState(s.crestWorms() + worms, Math.min(s.crestWorms() + worms, s.nerveWorms() + nerve)));
        MagusData d = ModAttachments.get(p);
        d.setElements(EnumSet.of(Element.WATER));
    }
}
