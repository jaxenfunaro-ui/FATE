package com.fatemagecraft.client;

import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModMagecraft;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Item model condition {@code fatemagecraft:sacrament}: the grimoire records one of the Church's Sacraments, so it is drawn as scripture. */
public record SacramentTome() implements ConditionalItemModelProperty {
    public static final MapCodec<SacramentTome> MAP_CODEC = MapCodec.unit(new SacramentTome());

    @Override
    public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
        var c = stack.get(ModDataComponents.GRIMOIRE.get());
        return c != null && (c.craft().equals(ModMagecraft.BAPTISM_RITE.getId()) || c.craft().equals(ModMagecraft.TEMPLE.getId()));
    }

    @Override
    public MapCodec<SacramentTome> type() {
        return MAP_CODEC;
    }
}
