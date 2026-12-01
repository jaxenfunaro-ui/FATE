package com.fatemagecraft.vampire;

import net.minecraft.world.entity.player.Player;

/** A player's vampirism (Phase 10 step 6). */
public final class Vampirism {
    private Vampirism() {}

    // shortcut: no player is a vampire until step 6 gives them the state.
    public static boolean isVampire(Player p) {
        return false;
    }
}
