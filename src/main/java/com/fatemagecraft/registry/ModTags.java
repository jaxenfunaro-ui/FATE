package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    private ModTags() {}

    /**
     * Blocks that represent Civilization's hold on a place. Mystery weakens as more people know of
     * and rely on rational, mechanised systems — so redstone and machinery thin the local Mana.
     */
    public static final TagKey<Block> MANA_SUPPRESSING = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "mana_suppressing"));
}
