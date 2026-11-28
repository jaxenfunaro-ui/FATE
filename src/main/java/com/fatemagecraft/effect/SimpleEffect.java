package com.fatemagecraft.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * A status effect whose behaviour lives in event handlers rather than in ticks:
 * <ul>
 *   <li><b>Severed</b> (Origin Bullet): the wound was cut and bound back wrong; it cannot heal.</li>
 *   <li><b>Taboo</b> (Prohibition): the bearer is forbidden to act; its attacks do nothing and a
 *       magus cannot open their circuits or chant.</li>
 * </ul>
 * See {@code OriginEvents}.
 */
public class SimpleEffect extends MobEffect {
    public SimpleEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
