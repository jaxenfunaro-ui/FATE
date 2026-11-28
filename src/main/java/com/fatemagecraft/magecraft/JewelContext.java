package com.fatemagecraft.magecraft;

import com.fatemagecraft.jewel.GemGrade;
import com.fatemagecraft.magus.Element;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Everything a craft needs when a gem shatters.
 *
 * @param center    where the effect lands (the caster's chest for SELF crafts, the aim point for AIMED)
 * @param prana     stored Od being released, with any resonance bonus already applied
 * @param element   the gem's element (may differ from the craft's own)
 * @param resonant  the gem's element matches one of the caster's elements
 */
public record JewelContext(ServerPlayer caster, ServerLevel level, Vec3 center, float prana,
                           @Nullable Element element, GemGrade grade, boolean resonant) {
}
