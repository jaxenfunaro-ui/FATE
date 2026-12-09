package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.item.MagicCrestItem;
import com.fatemagecraft.jewel.GemGrade;
import com.fatemagecraft.jewel.GemItem;
import com.fatemagecraft.mysticcode.AzothDaggerItem;
import com.fatemagecraft.mysticcode.BlackKeyItem;
import com.fatemagecraft.mysticcode.VolumenHydrargyrumItem;
import com.fatemagecraft.mysticcode.ZelretchJeweledSwordItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class ModItems {
    private ModItems() {}

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FateMagecraft.MOD_ID);

    public static final DeferredItem<MagicCrestItem> MAGIC_CREST = ITEMS.registerItem("magic_crest",
            MagicCrestItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    // ---- Magecraft Gems ----
    public static final DeferredItem<GemItem> CUT_QUARTZ = gem("cut_quartz", GemGrade.QUARTZ, Rarity.COMMON);
    public static final DeferredItem<GemItem> CUT_AMETHYST = gem("cut_amethyst", GemGrade.AMETHYST, Rarity.COMMON);
    public static final DeferredItem<GemItem> TOPAZ = gem("topaz", GemGrade.TOPAZ, Rarity.UNCOMMON);
    public static final DeferredItem<GemItem> CUT_EMERALD = gem("cut_emerald", GemGrade.EMERALD, Rarity.UNCOMMON);
    public static final DeferredItem<GemItem> SAPPHIRE = gem("sapphire", GemGrade.SAPPHIRE, Rarity.UNCOMMON);
    public static final DeferredItem<GemItem> RUBY = gem("ruby", GemGrade.RUBY, Rarity.UNCOMMON);
    public static final DeferredItem<GemItem> CUT_DIAMOND = gem("cut_diamond", GemGrade.DIAMOND, Rarity.RARE);
    public static final DeferredItem<GemItem> JADE = gem("jade", GemGrade.JADE, Rarity.UNCOMMON);
    /** Zähre taken up as Illya's wire épée (see DegenItem). */
    public static final DeferredItem<com.fatemagecraft.familiar.DegenItem> DEGEN = ITEMS.registerItem("degen",
            com.fatemagecraft.familiar.DegenItem::new, p -> p.stacksTo(1).sword(net.minecraft.world.item.ToolMaterial.IRON, 2.5f, -1.8f));

    public static final List<DeferredItem<GemItem>> GEMS = List.of(CUT_QUARTZ, CUT_AMETHYST, TOPAZ, CUT_EMERALD, SAPPHIRE, RUBY, CUT_DIAMOND, JADE);

    // ---- Mystic Codes ----
    public static final DeferredItem<AzothDaggerItem> AZOTH_DAGGER = ITEMS.registerItem("azoth_dagger",
            AzothDaggerItem::new, p -> p.rarity(Rarity.UNCOMMON));
    public static final DeferredItem<ZelretchJeweledSwordItem> JEWELED_SWORD_ZELRETCH = ITEMS.registerItem("jeweled_sword_zelretch",
            ZelretchJeweledSwordItem::new, p -> p.rarity(Rarity.EPIC));
    /** The original, Zelretch's own (True Magics step 2); no recipe: it is reached only through the Second Magic's paths. */
    public static final DeferredItem<com.fatemagecraft.mysticcode.KischurJeweledSwordItem> JEWELED_SWORD_KISCHUR = ITEMS.registerItem("jeweled_sword_kischur",
            com.fatemagecraft.mysticcode.KischurJeweledSwordItem::new,
            // canon art shows the original as the projection does, so it shares the model and shimmers to tell them apart
            p -> p.rarity(Rarity.EPIC).component(net.minecraft.core.component.DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE)
                    .component(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    /** Zelretch's Treasure Chest and the Kaleidosticks (True Magics step 3). */
    public static final DeferredItem<com.fatemagecraft.magic.second.TreasureChestItem> TREASURE_CHEST = ITEMS.registerItem("treasure_chest",
            com.fatemagecraft.magic.second.TreasureChestItem::new, p -> p.rarity(Rarity.EPIC));
    public static final DeferredItem<com.fatemagecraft.magic.second.KaleidostickItem> MAGICAL_RUBY = ITEMS.registerItem("magical_ruby",
            p -> new com.fatemagecraft.magic.second.KaleidostickItem(p, com.fatemagecraft.magic.second.KaleidostickItem.Spirit.RUBY), p -> p.rarity(Rarity.EPIC));
    public static final DeferredItem<com.fatemagecraft.magic.second.KaleidostickItem> MAGICAL_SAPPHIRE = ITEMS.registerItem("magical_sapphire",
            p -> new com.fatemagecraft.magic.second.KaleidostickItem(p, com.fatemagecraft.magic.second.KaleidostickItem.Spirit.SAPPHIRE), p -> p.rarity(Rarity.EPIC));
    /** Ether Clump (True Magics step 6): the First's matter out of nothing. */
    public static final DeferredItem<com.fatemagecraft.magic.first.EtherClumpItem> ETHER_CLUMP = ITEMS.registerItem("ether_clump",
            com.fatemagecraft.magic.first.EtherClumpItem::new, p -> p.rarity(Rarity.RARE));
    /** The ways to a Magic (True Magics step 7): the Aozaki path, Zelretch's assignment. */
    public static final DeferredItem<Item> AOZAKI_TESTAMENT = ITEMS.registerSimpleItem("aozaki_testament", p -> p.stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<Item> JEWELED_SWORD_BLUEPRINTS = ITEMS.registerSimpleItem("jeweled_sword_blueprints", p -> p.stacksTo(1).rarity(Rarity.EPIC));
    /** The summoning circle and the Fifth War's catalysts (Grail War step 3). */
    public static final DeferredItem<?> SUMMONING_CIRCLE = ITEMS.registerSimpleBlockItem(ModBlocks.SUMMONING_CIRCLE);
    /** A jewel crafted into an earring, engraved with Cú Chulainn's own rune: Bazett's catalyst. */
    public static final DeferredItem<Item> CU_EARRING = ITEMS.registerSimpleItem("cu_earring", p -> p.stacksTo(1).rarity(Rarity.EPIC));
    /** The axe-sword: a slab of rock from a temple of Heracles, the Einzbern's catalyst. */
    public static final DeferredItem<Item> HERACLES_SLAB = ITEMS.registerSimpleItem("heracles_slab", p -> p.stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<Item> ETRURIAN_MIRROR = ITEMS.registerSimpleItem("etrurian_mirror", p -> p.stacksTo(1).rarity(Rarity.EPIC));
    /** Literature from Colchis with ties to her: Medea's catalyst (wiki "Medea"). */
    public static final DeferredItem<Item> COLCHIAN_TEXT = ITEMS.registerSimpleItem("colchian_text", p -> p.stacksTo(1).rarity(Rarity.EPIC));
    /** A stone of Ryuudou Temple's mountain gate, Kojirou's anchor [gap-fill: catalyst for Partial Access only]. */
    public static final DeferredItem<Item> MOUNTAIN_GATE_STONE = ITEMS.registerSimpleItem("mountain_gate_stone", p -> p.stacksTo(1).rarity(Rarity.EPIC));
    /** Noble Phantasms borrowed by Spiritual Evocation (Grail War step 4). */
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_EXCALIBUR = ITEMS.registerItem("borrowed_excalibur",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.EXCALIBUR));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_INVISIBLE_AIR = ITEMS.registerItem("borrowed_invisible_air",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.INVISIBLE_AIR));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_UNLIMITED_BLADE_WORKS = ITEMS.registerItem("borrowed_unlimited_blade_works",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.UNLIMITED_BLADE_WORKS));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_GAE_BOLG = ITEMS.registerItem("borrowed_gae_bolg",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.GAE_BOLG));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_BELLEROPHON = ITEMS.registerItem("borrowed_bellerophon",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.BELLEROPHON));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_RULE_BREAKER = ITEMS.registerItem("borrowed_rule_breaker",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.RULE_BREAKER));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_MONOHOSHI_ZAO = ITEMS.registerItem("borrowed_monohoshi_zao",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.TSUBAME_GAESHI));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_GOD_HAND = ITEMS.registerItem("borrowed_god_hand",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.GOD_HAND));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_EXCALIBUR_MORGAN = ITEMS.registerItem("borrowed_excalibur_morgan",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.EXCALIBUR_MORGAN));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_VERG_AVESTA = ITEMS.registerItem("borrowed_verg_avesta",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.VERG_AVESTA));
    public static final DeferredItem<com.fatemagecraft.grail.BorrowedPhantasmItem> BORROWED_AVALON = ITEMS.registerItem("borrowed_avalon",
            p -> new com.fatemagecraft.grail.BorrowedPhantasmItem(p.rarity(Rarity.EPIC), com.fatemagecraft.grail.NoblePhantasm.AVALON));
    /** The Avesta, the Einzbern's catalyst for Angra Mainyu in the Third War (wiki: "Summoning Catalyst: Avesta"). */
    public static final DeferredItem<Item> AVESTA = ITEMS.registerSimpleItem("avesta", p -> p.stacksTo(1).rarity(Rarity.EPIC));
    /** Shinji's Book of False Attendant, made by a Command Spell (Grail War step 16). */
    public static final DeferredItem<com.fatemagecraft.grail.FalseAttendantBook> BOOK_OF_FALSE_ATTENDANT = ITEMS.registerItem("book_of_false_attendant",
            p -> new com.fatemagecraft.grail.FalseAttendantBook(p.rarity(Rarity.RARE)));
    public static final DeferredItem<BlackKeyItem> BLACK_KEY = ITEMS.registerItem("black_key",
            BlackKeyItem::new, p -> p.stacksTo(16));
    public static final DeferredItem<VolumenHydrargyrumItem> VOLUMEN_HYDRARGYRUM = ITEMS.registerItem("volumen_hydrargyrum",
            VolumenHydrargyrumItem::new, p -> p.stacksTo(1).rarity(Rarity.RARE));

    /** A grimoire: blank until written at a Magecraft Table; written ones teach their craft. */
    public static final DeferredItem<com.fatemagecraft.lineage.GrimoireItem> GRIMOIRE = ITEMS.registerItem("grimoire",
            com.fatemagecraft.lineage.GrimoireItem::new, p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));

    /** Render-only sprite for the Gandr curse bolt. Not obtainable, not in the creative tab. */
    public static final DeferredItem<Item> GANDR_ORB = ITEMS.registerSimpleItem("gandr_orb");

    // ---- Mystic Eyes (Phase 8) ----
    public static final java.util.Map<com.fatemagecraft.eye.MysticEyeType, DeferredItem<com.fatemagecraft.eye.MysticEyeItem>> MYSTIC_EYES = mysticEyes();
    /** Shiki Tohno's pair keeps the original id; the other styles are made from it. */
    public static final DeferredItem<com.fatemagecraft.eye.MysticEyeKillersItem> MYSTIC_EYE_KILLERS =
            killers("mystic_eye_killers", com.fatemagecraft.eye.MysticEyeKillersItem.Style.SHIKI);
    public static final List<DeferredItem<com.fatemagecraft.eye.MysticEyeKillersItem>> MYSTIC_EYE_KILLER_STYLES = List.of(
            killers("mystic_eye_killers_ciel", com.fatemagecraft.eye.MysticEyeKillersItem.Style.CIEL),
            killers("mystic_eye_killers_mikiya", com.fatemagecraft.eye.MysticEyeKillersItem.Style.MIKIYA),
            killers("mystic_eye_killers_touko", com.fatemagecraft.eye.MysticEyeKillersItem.Style.TOUKO),
            killers("mystic_eye_killers_mash", com.fatemagecraft.eye.MysticEyeKillersItem.Style.MASH));

    private static DeferredItem<com.fatemagecraft.eye.MysticEyeKillersItem> killers(String id, com.fatemagecraft.eye.MysticEyeKillersItem.Style style) {
        return ITEMS.registerItem(id, p -> new com.fatemagecraft.eye.MysticEyeKillersItem(p, style),
                p -> p.stacksTo(1).rarity(Rarity.UNCOMMON).component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
                        // no equipment asset: client.vfx.EyeFaceLayer draws the glasses on the face
                        net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD).build()));
    }
    /** Phase 10: a Dead Apostle's black blood, left when it dies; the reagent of the vampirism ritual. */
    public static final DeferredItem<Item> BLACK_BLOOD = ITEMS.registerSimpleItem("black_blood", p -> p.stacksTo(16).rarity(Rarity.RARE));
    /** Phase 10: the Ash Lock, the Scriptural Weapon most Executors prefer (behaviour in church.ChurchEvents). */
    public static final DeferredItem<Item> ASH_LOCK = ITEMS.registerSimpleItem("ash_lock", p -> p.durability(250).rarity(Rarity.UNCOMMON));
    /** Touko's thin crystalline lens: held in the off hand, it amplifies carved runes (Runes.amplify). */
    public static final DeferredItem<Item> RUNE_LENS = ITEMS.registerSimpleItem("rune_lens", p -> p.durability(64).rarity(Rarity.UNCOMMON));
    /** Phase 10: an Executor's enchanted vestments, worn on the chest (behaviour in church.ChurchEvents). */
    public static final DeferredItem<Item> EXECUTOR_VESTMENTS = ITEMS.registerSimpleItem("executor_vestments",
            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON).component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
                    // drawn on the body from equipment/executor_vestments (torso and arms: the chest slot)
                    net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.CHEST)
                            .setAsset(net.minecraft.resources.ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID,
                                    net.minecraft.resources.Identifier.fromNamespaceAndPath(com.fatemagecraft.FateMagecraft.MOD_ID, "executor_vestments")))
                            .setEquipSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER).build()));
    /** The Burial Agency's Seventh Holy Scripture: Ciel's pile bunker, won with her seat. */
    public static final DeferredItem<com.fatemagecraft.church.SeventhScriptureItem> SEVENTH_SCRIPTURE = ITEMS.registerItem("seventh_scripture",
            com.fatemagecraft.church.SeventhScriptureItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    /** Yvette L. Lehrman's Seeing Emotions eye is cut from malachite; a rare find in copper ore. */
    public static final DeferredItem<Item> MALACHITE = ITEMS.registerSimpleItem("malachite");

    private static java.util.Map<com.fatemagecraft.eye.MysticEyeType, DeferredItem<com.fatemagecraft.eye.MysticEyeItem>> mysticEyes() {
        var map = new java.util.EnumMap<com.fatemagecraft.eye.MysticEyeType, DeferredItem<com.fatemagecraft.eye.MysticEyeItem>>(com.fatemagecraft.eye.MysticEyeType.class);
        for (var t : com.fatemagecraft.eye.MysticEyeType.values()) {
            Rarity r = switch (t.rank()) { case RED -> Rarity.UNCOMMON; case NOBLE -> Rarity.RARE; default -> Rarity.EPIC; };
            map.put(t, ITEMS.registerItem("mystic_eye_" + t.getSerializedName(), p -> new com.fatemagecraft.eye.MysticEyeItem(t, p), p -> p.rarity(r)));
        }
        return java.util.Collections.unmodifiableMap(map);
    }

    // ---- Blocks ----
    public static final DeferredItem<?> MAGECRAFT_TABLE = block(ModBlocks.MAGECRAFT_TABLE);
    public static final DeferredItem<?> BOUNDED_FIELD_STONE = block(ModBlocks.BOUNDED_FIELD_STONE);
    public static final DeferredItem<?> JEWEL_BARRIER = block(ModBlocks.JEWEL_BARRIER);
    public static final DeferredItem<?> RITUAL_CIRCLE = block(ModBlocks.RITUAL_CIRCLE);
    public static final DeferredItem<?> WORKSHOP_CORE = block(ModBlocks.WORKSHOP_CORE);
    public static final DeferredItem<?> RITUAL_PEDESTAL = block(ModBlocks.RITUAL_PEDESTAL);
    public static final DeferredItem<?> MYSTIC_EYE_PROJECTOR = block(ModBlocks.MYSTIC_EYE_PROJECTOR);
    public static final DeferredItem<?> RUBY_ORE = block(ModBlocks.RUBY_ORE);
    public static final DeferredItem<?> DEEPSLATE_RUBY_ORE = block(ModBlocks.DEEPSLATE_RUBY_ORE);
    public static final DeferredItem<?> SAPPHIRE_ORE = block(ModBlocks.SAPPHIRE_ORE);
    public static final DeferredItem<?> DEEPSLATE_SAPPHIRE_ORE = block(ModBlocks.DEEPSLATE_SAPPHIRE_ORE);
    public static final DeferredItem<?> JADE_ORE = block(ModBlocks.JADE_ORE);
    public static final DeferredItem<?> DEEPSLATE_JADE_ORE = block(ModBlocks.DEEPSLATE_JADE_ORE);
    public static final DeferredItem<?> TOPAZ_ORE = block(ModBlocks.TOPAZ_ORE);
    public static final DeferredItem<?> DEEPSLATE_TOPAZ_ORE = block(ModBlocks.DEEPSLATE_TOPAZ_ORE);

    // ---- The Matou (Phase 12) ----
    public static final DeferredItem<com.fatemagecraft.matou.WormItems.CrestWorm> CREST_WORM = ITEMS.registerItem("crest_worm",
            com.fatemagecraft.matou.WormItems.CrestWorm::new, p -> p.stacksTo(64));
    public static final DeferredItem<com.fatemagecraft.matou.WormItems.HealingWorm> HEALING_WORM = ITEMS.registerItem("healing_worm",
            com.fatemagecraft.matou.WormItems.HealingWorm::new, p -> p.stacksTo(16));
    public static final DeferredItem<com.fatemagecraft.matou.WormItems.LustWorm> LUST_WORM = ITEMS.registerItem("lust_worm",
            com.fatemagecraft.matou.WormItems.LustWorm::new, p -> p.stacksTo(16));
    public static final DeferredItem<com.fatemagecraft.matou.WormItems.SpineWorm> SPINE_WORM = ITEMS.registerItem("spine_worm",
            com.fatemagecraft.matou.WormItems.SpineWorm::new, p -> p.stacksTo(16));
    public static final DeferredItem<com.fatemagecraft.matou.AlchemyNotesItem> ALCHEMY_NOTES = ITEMS.registerItem("alchemy_notes",
            com.fatemagecraft.matou.AlchemyNotesItem::new, p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<?> SOUL_WORM = ITEMS.registerSimpleBlockItem(ModBlocks.SOUL_WORM, p -> p.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<?> WORM_JAR = block(ModBlocks.WORM_JAR);
    public static final DeferredItem<?> WORM_PIT = block(ModBlocks.WORM_PIT);
    public static final DeferredItem<?> WORM_COCOON = block(ModBlocks.WORM_COCOON);
    public static final DeferredItem<?> GIANT_WORM_COCOON = block(ModBlocks.GIANT_WORM_COCOON);

    // ---- Materials and ritual ingredients (Mystic Codes section) ----
    public static final DeferredItem<Item> CINNABAR = ITEMS.registerSimpleItem("cinnabar");
    /** Spirits: alcohol is "an ingredient necessary for [Einzbern] magecraft" (TYPE-MOON wiki, "Einzbern"). */
    public static final DeferredItem<Item> SPIRITS = ITEMS.registerSimpleItem("spirits", p -> p.stacksTo(16));
    /** Mercury: Volumen Hydrargyrum's body (TYPE-MOON wiki, Kayneth El-Melloi Archibald). */
    public static final DeferredItem<Item> MERCURY = ITEMS.registerSimpleItem("mercury", p -> p.stacksTo(16));
    public static final DeferredItem<com.fatemagecraft.material.BloodVialItem> BLOOD_VIAL = ITEMS.registerItem("blood_vial",
            com.fatemagecraft.material.BloodVialItem::new, p -> p.stacksTo(16));
    /** Chalk of bone dust and a magus's blood, as Kairi Sisigou draws his circles (TYPE-MOON wiki). */
    /** Used on the ground, it draws the bone-chalk circle (the drawn circle drops nothing when erased). */
    public static final DeferredItem<?> BONE_CHALK = ITEMS.registerItem("bone_chalk",
            p -> new net.minecraft.world.item.BlockItem(ModBlocks.BONE_CHALK_CIRCLE.get(), p));
    /** A part of the Age-of-Gods Ether Clump Albion's miners found; the El-Melloi made their reactors of it. */
    public static final DeferredItem<Item> ETHER_CLUMP_FRAGMENT = ITEMS.registerSimpleItem("ether_clump_fragment",
            p -> p.stacksTo(16).rarity(Rarity.EPIC));
    public static final DeferredItem<Item> ANIMAL_EYEBALL = ITEMS.registerSimpleItem("animal_eyeball");
    /** Singapore's necromancy (SpiritCrafts.BiteAndCurse): a head with its skull taken out, shrunk, sewn shut. */
    public static final DeferredItem<Item> SHRUNKEN_HEAD = ITEMS.registerSimpleItem("shrunken_head", p -> p.stacksTo(1));
    /** Astromancy: Flueger's twelve knives, the zodiac engraved on them, and Olga's zodiac-engraved stones. */
    public static final DeferredItem<Item> ZODIAC_KNIVES = ITEMS.registerSimpleItem("zodiac_knives", p -> p.stacksTo(1));
    public static final DeferredItem<Item> ZODIAC_STONE = ITEMS.registerSimpleItem("zodiac_stone");
    /** Archaeology: a jewel drained of its alignment and filled with colourless Ether; carried, it stops a spell. */
    public static final DeferredItem<Item> ETHER_JEWEL = ITEMS.registerSimpleItem("ether_jewel", p -> p.stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<Item> BLINDFOLDED_HEAD = ITEMS.registerSimpleItem("blindfolded_head", p -> p.stacksTo(1));
    // ---- Tohsaka Mystic Codes ----
    public static final DeferredItem<com.fatemagecraft.mysticcode.JewelStaffItem> TOKIOMI_STAFF = ITEMS.registerItem("tokiomi_staff",
            com.fatemagecraft.mysticcode.JewelStaffItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<com.fatemagecraft.mysticcode.KireiAzothSwordItem> KIREI_AZOTH_SWORD = ITEMS.registerItem("kirei_azoth_sword",
            com.fatemagecraft.mysticcode.KireiAzothSwordItem::new, p -> p.rarity(Rarity.RARE));
    public static final DeferredItem<com.fatemagecraft.mysticcode.RinsPendantItem> RINS_PENDANT = ITEMS.registerItem("rins_pendant",
            com.fatemagecraft.mysticcode.RinsPendantItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<Item> SPENT_PENDANT = ITEMS.registerSimpleItem("spent_pendant", p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    // ---- Kiritsugu's Thompson Contender ----
    public static final DeferredItem<com.fatemagecraft.mysticcode.ThompsonContenderItem> THOMPSON_CONTENDER = ITEMS.registerItem("thompson_contender",
            com.fatemagecraft.mysticcode.ThompsonContenderItem::new, p -> p.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<Item> CONTENDER_ROUND = ITEMS.registerSimpleItem("contender_round");
    public static final DeferredItem<Item> ORIGIN_BULLET_ITEM = ITEMS.registerSimpleItem("origin_bullet", p -> p.stacksTo(66).rarity(Rarity.EPIC));
    // ---- Church and Association codes ----
    public static final DeferredItem<com.fatemagecraft.mysticcode.HolyShroudItem> SHROUD_OF_MAGDALENE = ITEMS.registerItem("shroud_of_magdalene",
            p -> new com.fatemagecraft.mysticcode.HolyShroudItem(com.fatemagecraft.mysticcode.HolyShroudItem.Kind.MAGDALENE, p), p -> p.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<com.fatemagecraft.mysticcode.HolyShroudItem> SHROUD_OF_MARTIN = ITEMS.registerItem("shroud_of_martin",
            p -> new com.fatemagecraft.mysticcode.HolyShroudItem(com.fatemagecraft.mysticcode.HolyShroudItem.Kind.MARTIN, p), p -> p.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<com.fatemagecraft.mysticcode.FragarachItem> FRAGARACH = ITEMS.registerItem("fragarach",
            com.fatemagecraft.mysticcode.FragarachItem::new, p -> p.stacksTo(5).rarity(Rarity.EPIC));
    public static final DeferredItem<Item> UNWORKED_FRAGARACH = ITEMS.registerSimpleItem("unworked_fragarach", p -> p.stacksTo(5));
    public static final DeferredItem<com.fatemagecraft.association.GeminiItem> GEMINI = ITEMS.registerItem("gemini",
            com.fatemagecraft.association.GeminiItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<?> ENERGY_REACTOR = block(ModBlocks.ENERGY_REACTOR);
    public static final DeferredItem<?> HOMUNCULUS_TANK = block(ModBlocks.HOMUNCULUS_TANK);
    public static final DeferredItem<?> DOLL_BENCH = block(ModBlocks.DOLL_BENCH);
    public static final DeferredItem<?> PUPPET_BODY = block(ModBlocks.PUPPET_BODY);
    // ---- Witchcraft: herbalism (see witchcraft.Herbalism) ----
    public static final DeferredItem<?> WITCH_CAULDRON = block(ModBlocks.WITCH_CAULDRON);
    public static final DeferredItem<Item> MANDRAKE_ROOT = ITEMS.registerSimpleItem("mandrake_root");
    public static final DeferredItem<Item> BELLADONNA = ITEMS.registerSimpleItem("belladonna");
    public static final DeferredItem<Item> HEALING_MEDICINE = ITEMS.registerSimpleItem("healing_medicine", p -> p.stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, net.minecraft.world.item.component.Consumables.defaultDrink()
                    .onConsume(new net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect(List.of(
                            new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INSTANT_HEALTH, 1, 1),
                            new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 200)))).build())
            .usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE));
    /** Botany's anti-aging medicine, which the Association buys dear. */
    public static final DeferredItem<Item> ANTI_AGING_MEDICINE = ITEMS.registerSimpleItem("anti_aging_medicine", p -> p.stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<Item> WITCH_OINTMENT = ITEMS.registerSimpleItem("witch_ointment", p -> p.stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, net.minecraft.world.item.component.Consumables.defaultDrink().consumeSeconds(2.4f)
                    .onConsume(new net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect(
                            new net.minecraft.world.effect.MobEffectInstance(ModEffects.WITCH_OINTMENT, 3600))).build()));
    /** Witchcraft: the broom a magus hovers on (see witchcraft.BroomFlight). */
    public static final DeferredItem<Item> BROOM = ITEMS.registerSimpleItem("broom", p -> p.stacksTo(1));
    /** Touko Aozaki's Projection Machine, in her Orange Bag; its durability is the case's. */
    public static final DeferredItem<com.fatemagecraft.alchemy.ProjectionMachineItem> PROJECTION_MACHINE = ITEMS.registerItem("projection_machine",
            com.fatemagecraft.alchemy.ProjectionMachineItem::new, p -> p.durability(200));
    public static final DeferredItem<com.fatemagecraft.alchemy.PuppetItem> COMBAT_PUPPET = ITEMS.registerItem("combat_puppet",
            p -> new com.fatemagecraft.alchemy.PuppetItem(com.fatemagecraft.familiar.FamiliarKind.COMBAT_PUPPET, p), p -> p.stacksTo(16));
    public static final DeferredItem<com.fatemagecraft.alchemy.PuppetItem> EYE_AUTOMATON = ITEMS.registerItem("eye_automaton",
            p -> new com.fatemagecraft.alchemy.PuppetItem(com.fatemagecraft.familiar.FamiliarKind.EYE_AUTOMATON, p), p -> p.stacksTo(1));
    public static final DeferredItem<com.fatemagecraft.alchemy.PuppetItem> BRASS_BIRD = ITEMS.registerItem("brass_bird",
            p -> new com.fatemagecraft.alchemy.PuppetItem(com.fatemagecraft.familiar.FamiliarKind.BRASS_BIRD, p), p -> p.stacksTo(1));
    // ---- The Emiya family (Time Alteration) ----
    public static final DeferredItem<com.fatemagecraft.emiya.Avalon> AVALON = ITEMS.registerItem("avalon",
            com.fatemagecraft.emiya.Avalon::new, p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<com.fatemagecraft.emiya.NorikataRemainsItem> NORIKATA_REMAINS = ITEMS.registerItem("norikata_remains",
            com.fatemagecraft.emiya.NorikataRemainsItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC));
    // ---- Case Files and Apocrypha codes ----
    public static final DeferredItem<com.fatemagecraft.mysticcode.AddItem> ADD = ITEMS.registerItem("add",
            com.fatemagecraft.mysticcode.AddItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<com.fatemagecraft.mysticcode.PrimevalBatteryItem> PRIMEVAL_BATTERY = ITEMS.registerItem("primeval_battery",
            com.fatemagecraft.mysticcode.PrimevalBatteryItem::new, p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.fatemagecraft.mysticcode.CigarItem> CIGAR_DEFENCE = cigar("cigar_defence", com.fatemagecraft.mysticcode.CigarItem.Kind.DEFENCE);
    public static final DeferredItem<com.fatemagecraft.mysticcode.CigarItem> CIGAR_FIELD = cigar("cigar_field", com.fatemagecraft.mysticcode.CigarItem.Kind.FIELD);
    public static final DeferredItem<com.fatemagecraft.mysticcode.CigarItem> CIGAR_CALM = cigar("cigar_calm", com.fatemagecraft.mysticcode.CigarItem.Kind.CALM);
    public static final DeferredItem<com.fatemagecraft.mysticcode.CigarItem> CIGAR_CIRCUITS = cigar("cigar_circuits", com.fatemagecraft.mysticcode.CigarItem.Kind.CIRCUITS);
    public static final DeferredItem<com.fatemagecraft.mysticcode.TuningSetItem> TUNING_SET = ITEMS.registerItem("tuning_set",
            com.fatemagecraft.mysticcode.TuningSetItem::new, p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.fatemagecraft.mysticcode.BronzeLinkItem> BRONZE_LINK = ITEMS.registerItem("bronze_link",
            com.fatemagecraft.mysticcode.BronzeLinkItem::new, p -> p.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<com.fatemagecraft.mysticcode.BronzeLinkItem.Unbound> UNBOUND_BRONZE_LINK = ITEMS.registerItem("unbound_bronze_link",
            com.fatemagecraft.mysticcode.BronzeLinkItem.Unbound::new, p -> p.stacksTo(1));
    public static final DeferredItem<com.fatemagecraft.mysticcode.SisigouShotgunItem> SISIGOU_SHOTGUN = ITEMS.registerItem("sisigou_shotgun",
            com.fatemagecraft.mysticcode.SisigouShotgunItem::new, p -> p.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<Item> FINGER_SHELL = ITEMS.registerSimpleItem("finger_shell");
    public static final DeferredItem<Item> MAGUS_FINGER = ITEMS.registerSimpleItem("magus_finger");
    public static final DeferredItem<Item> MAGUS_HEART = ITEMS.registerSimpleItem("magus_heart");
    public static final DeferredItem<Item> TEETH_AND_NAILS = ITEMS.registerSimpleItem("teeth_and_nails");
    public static final DeferredItem<com.fatemagecraft.mysticcode.SisigouGrenade.GrenadeItem> HEART_GRENADE = ITEMS.registerItem("heart_grenade",
            com.fatemagecraft.mysticcode.SisigouGrenade.GrenadeItem::new, p -> p.stacksTo(16));
    public static final DeferredItem<com.fatemagecraft.mysticcode.SisigouGrenade.GrenadeItem> EYEBALL_GRENADE = ITEMS.registerItem("eyeball_grenade",
            com.fatemagecraft.mysticcode.SisigouGrenade.GrenadeItem::new, p -> p.stacksTo(16));
    public static final DeferredItem<com.fatemagecraft.mysticcode.IstariDog.DogItem> ISTARI_DOG = ITEMS.registerItem("istari_dog",
            com.fatemagecraft.mysticcode.IstariDog.DogItem::new, p -> p.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<?> CINNABAR_ORE = block(ModBlocks.CINNABAR_ORE);
    public static final DeferredItem<?> DEEPSLATE_CINNABAR_ORE = block(ModBlocks.DEEPSLATE_CINNABAR_ORE);
    public static final DeferredItem<?> DRAGON_BONE = block(ModBlocks.DRAGON_BONE);
    public static final DeferredItem<?> DRAGON_BONE_BRICKS = block(ModBlocks.DRAGON_BONE_BRICKS);
    public static final DeferredItem<?> DRAGON_BONE_BRICK_STAIRS = block(ModBlocks.DRAGON_BONE_BRICK_STAIRS);
    public static final DeferredItem<?> DRAGON_BONE_BRICK_SLAB = block(ModBlocks.DRAGON_BONE_BRICK_SLAB);
    public static final DeferredItem<?> JEWEL_PENDULUM = block(ModBlocks.JEWEL_PENDULUM);

    private static DeferredItem<com.fatemagecraft.mysticcode.CigarItem> cigar(String id, com.fatemagecraft.mysticcode.CigarItem.Kind kind) {
        return ITEMS.registerItem(id, p -> new com.fatemagecraft.mysticcode.CigarItem(kind, p), p -> p.stacksTo(16));
    }

    private static DeferredItem<GemItem> gem(String name, GemGrade grade, Rarity rarity) {
        return ITEMS.registerItem(name, p -> new GemItem(grade, p), p -> p.stacksTo(16).rarity(rarity));
    }

    private static DeferredItem<?> block(DeferredBlock<?> block) {
        return ITEMS.registerSimpleBlockItem(block);
    }

    /**
     * A spawn egg for every mob of the mod, by entity id. Familiars are left out (one without a
     * master comes apart), and so is the chaos puddle (it only exists as part of Nrvnqsr's fight).
     */
    public static final java.util.Map<String, DeferredItem<net.minecraft.world.item.SpawnEggItem>> SPAWN_EGGS = spawnEggs();

    private static java.util.Map<String, DeferredItem<net.minecraft.world.item.SpawnEggItem>> spawnEggs() {
        var map = new java.util.LinkedHashMap<String, DeferredItem<net.minecraft.world.item.SpawnEggItem>>();
        java.util.function.BiConsumer<String, java.util.function.Supplier<? extends net.minecraft.world.entity.EntityType<?>>> egg = (name, type) ->
                map.put(name, ITEMS.registerItem(name + "_spawn_egg", net.minecraft.world.item.SpawnEggItem::new, p -> p.spawnEgg(type.get())));
        egg.accept("eye_merchant", ModEntities.EYE_MERCHANT);
        egg.accept("the_dead", ModEntities.THE_DEAD);
        egg.accept("ghoul", ModEntities.GHOUL);
        egg.accept("dead_apostle", ModEntities.DEAD_APOSTLE);
        egg.accept("michael_roa", ModEntities.MICHAEL_ROA);
        egg.accept("nrvnqsr_chaos", ModEntities.NRVNQSR_CHAOS);
        ModEntities.CHAOS_BEASTS.forEach((kind, type) -> egg.accept("chaos_" + kind.id, type));
        egg.accept("executor", ModEntities.EXECUTOR);
        egg.accept("priest", ModEntities.PRIEST);
        egg.accept("narbareck", ModEntities.NARBARECK);
        egg.accept("ciel", ModEntities.CIEL);
        egg.accept("association_clerk", ModEntities.ASSOCIATION_CLERK);
        egg.accept("enforcer", ModEntities.ENFORCER);
        egg.accept("heretic_magus", ModEntities.HERETIC_MAGUS);
        egg.accept("heartless", ModEntities.HEARTLESS);
        egg.accept("npc_master", ModEntities.NPC_MASTER);
        egg.accept("souren_araya", ModEntities.SOUREN_ARAYA);
        return map;
    }

    public static List<DeferredItem<?>> all() {
        var list = new java.util.ArrayList<DeferredItem<?>>(List.of(MAGIC_CREST, GRIMOIRE, CUT_QUARTZ, CUT_AMETHYST, TOPAZ, CUT_EMERALD, SAPPHIRE, RUBY, CUT_DIAMOND, JADE,
                AZOTH_DAGGER, JEWELED_SWORD_ZELRETCH, JEWELED_SWORD_KISCHUR, TREASURE_CHEST, MAGICAL_RUBY, MAGICAL_SAPPHIRE, ETHER_CLUMP, AOZAKI_TESTAMENT, JEWELED_SWORD_BLUEPRINTS, SUMMONING_CIRCLE, CU_EARRING, HERACLES_SLAB, ETRURIAN_MIRROR, COLCHIAN_TEXT, MOUNTAIN_GATE_STONE, AVESTA, BLACK_KEY, VOLUMEN_HYDRARGYRUM,
                MAGECRAFT_TABLE, WORKSHOP_CORE, BOUNDED_FIELD_STONE, JEWEL_BARRIER, RITUAL_CIRCLE, RUBY_ORE, DEEPSLATE_RUBY_ORE, SAPPHIRE_ORE, DEEPSLATE_SAPPHIRE_ORE, TOPAZ_ORE, DEEPSLATE_TOPAZ_ORE, JADE_ORE, DEEPSLATE_JADE_ORE, DEGEN));
        list.add(RITUAL_PEDESTAL);
        list.add(MYSTIC_EYE_PROJECTOR);
        list.add(MYSTIC_EYE_KILLERS);
        list.addAll(MYSTIC_EYE_KILLER_STYLES);
        list.add(MALACHITE);
        list.add(ASH_LOCK);
        list.add(BLACK_BLOOD);
        list.add(EXECUTOR_VESTMENTS);
        list.add(SEVENTH_SCRIPTURE);
        list.addAll(List.of(CREST_WORM, HEALING_WORM, LUST_WORM, SPINE_WORM, ALCHEMY_NOTES, WORM_JAR, WORM_PIT, WORM_COCOON, GIANT_WORM_COCOON, SOUL_WORM));
        list.addAll(List.of(CINNABAR, MERCURY, BLOOD_VIAL, BONE_CHALK, ETHER_CLUMP_FRAGMENT, ANIMAL_EYEBALL, CINNABAR_ORE, DEEPSLATE_CINNABAR_ORE, DRAGON_BONE,
                DRAGON_BONE_BRICKS, DRAGON_BONE_BRICK_STAIRS, DRAGON_BONE_BRICK_SLAB, JEWEL_PENDULUM,
                TOKIOMI_STAFF, KIREI_AZOTH_SWORD, RINS_PENDANT, SPENT_PENDANT, THOMPSON_CONTENDER, CONTENDER_ROUND, ORIGIN_BULLET_ITEM, AVALON, NORIKATA_REMAINS,
                SHROUD_OF_MAGDALENE, SHROUD_OF_MARTIN, FRAGARACH, UNWORKED_FRAGARACH, GEMINI, ENERGY_REACTOR,
                ADD, PRIMEVAL_BATTERY, CIGAR_DEFENCE, CIGAR_FIELD, CIGAR_CALM, CIGAR_CIRCUITS, TUNING_SET, BRONZE_LINK, UNBOUND_BRONZE_LINK,
                SISIGOU_SHOTGUN, FINGER_SHELL, MAGUS_FINGER, MAGUS_HEART, TEETH_AND_NAILS, HEART_GRENADE, EYEBALL_GRENADE, ISTARI_DOG));
        list.addAll(List.of(SPIRITS, HOMUNCULUS_TANK, DOLL_BENCH, COMBAT_PUPPET, BRASS_BIRD, PROJECTION_MACHINE));
        list.addAll(List.of(WITCH_CAULDRON, MANDRAKE_ROOT, BELLADONNA, HEALING_MEDICINE, ANTI_AGING_MEDICINE, WITCH_OINTMENT, BROOM));
        list.addAll(MYSTIC_EYES.values());
        list.addAll(SPAWN_EGGS.values());
        return list;
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
