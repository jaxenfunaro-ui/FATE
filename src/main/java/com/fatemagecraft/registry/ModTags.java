package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    private ModTags() {}

    /**
     * Blocks that represent Civilization's hold on a place. Mystery weakens as more people know of
     * and rely on rational, mechanised systems, so redstone and machinery thin the local Mana.
     */
    public static final TagKey<Block> MANA_SUPPRESSING = TagKey.create(Registries.BLOCK, id("mana_suppressing"));

    /** Servants (Heroic Spirits). Empty until the Holy Grail War phase; datapacks may fill it. */
    public static final TagKey<EntityType<?>> SERVANTS = TagKey.create(Registries.ENTITY_TYPE, id("servants"));

    /** Dead Apostles and other vampiric beings. Black Keys hit them as hard as the undead. */
    public static final TagKey<EntityType<?>> VAMPIRIC = TagKey.create(Registries.ENTITY_TYPE, id("vampiric"));

    /** Human beings, besides players: their deaths drench the ground most for Necromancy. */
    public static final TagKey<EntityType<?>> HUMAN = TagKey.create(Registries.ENTITY_TYPE, id("human"));

    /** Treasures Archaeology's Phantasm Overload can drive past their limit, besides Mystic Codes and Noble Phantasms. */
    public static final TagKey<net.minecraft.world.item.Item> TREASURES = TagKey.create(Registries.ITEM, id("treasures"));

    /**
     * Items that can serve as the Core of a first-generation Magic Crest: a fragment of a lost
     * Phantasmal Species or a Mystic Code (TYPE-MOON wiki, Magic Crest: Creation).
     */
    public static final TagKey<net.minecraft.world.item.Item> CREST_CORES = TagKey.create(Registries.ITEM, id("crest_cores"));
    /** Archer's projected Noble Phantasms (Phase 9): graspable though not plain melee weapons, and traced one rank lower. */
    public static final TagKey<net.minecraft.world.item.Item> NOBLE_PHANTASMS = TagKey.create(Registries.ITEM, id("noble_phantasms"));

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, path);
    }
}
