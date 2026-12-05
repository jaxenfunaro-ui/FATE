package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.matou.Matou;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.fatemagecraft.eye.EyeService;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.familiar.FamiliarTypes;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.matou.MatouEvents;
import com.fatemagecraft.matou.MatouHousePiece;
import com.fatemagecraft.matou.Puppet;
import com.fatemagecraft.matou.Puppets;
import com.fatemagecraft.matou.WormBody;
import com.fatemagecraft.matou.WormBodyState;
import com.fatemagecraft.vampire.Vampirism;
import net.minecraft.world.entity.Mob;
import com.fatemagecraft.matou.MatouState;
import com.fatemagecraft.matou.WormCocoonBlockEntity;
import com.fatemagecraft.matou.WormItems;
import com.fatemagecraft.matou.WormNestBlockEntity;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumSet;
import java.util.function.Consumer;

/** In-game tests for Phase 12 (the Matou), each bound to a test_instance JSON. */
@SuppressWarnings("removal")
public final class MatouGameTests {
    private MatouGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("matou_shadow_tendril", () -> TestArena.arena(MatouGameTests::shadowTendril));
        TESTS.register("matou_absorption", () -> TestArena.arena(MatouGameTests::absorption));
        TESTS.register("matou_worm_breeding", () -> TestArena.arena(MatouGameTests::wormBreeding));
        TESTS.register("matou_worm_breeds", () -> TestArena.arena(MatouGameTests::wormBreeds));
        TESTS.register("matou_implantation", () -> TestArena.arena(MatouGameTests::implantation));
        TESTS.register("matou_carrier", () -> TestArena.arena(MatouGameTests::carrier));
        TESTS.register("matou_house", () -> TestArena.arena(MatouGameTests::house));
        TESTS.register("matou_alchemy", () -> TestArena.arena(MatouGameTests::alchemy));
        TESTS.register("matou_corpse_puppet", () -> TestArena.arena(MatouGameTests::corpsePuppet));
        TESTS.register("matou_living_puppet", () -> TestArena.arena(MatouGameTests::livingPuppet));
        TESTS.register("matou_worm_body", () -> TestArena.arena(MatouGameTests::wormBody));
        TESTS.register("matou_soul_worm", () -> TestArena.arena(MatouGameTests::soulWorm));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** An awakened magus at {@code (x, 1, z)} facing +Z, circuits open, full of prana. */
    private static ServerPlayer magus(GameTestHelper h, double x, double z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(x, 1, z));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        MagusData d = ModAttachments.get(p);
        d.setAwakened(true);
        d.setCircuitQuantity(20);
        d.setCircuitQuality(1.0f);
        d.setCrest(null);
        d.setCircuitsActive(true);
        d.setMana(d.manaCapacity());
        d.setOd(d.odMax());
        return p;
    }

    private static void shadowTendril(GameTestHelper h) {
        var level = h.getLevel();
        var tendril = ModMagecraft.SHADOW_TENDRIL.get();
        ServerPlayer caster = magus(h, 0.5, 0.5);
        ServerPlayer victim = magus(h, 0.5, 6.5);
        victim.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);   // mock players start in creative, where nothing hurts
        victim.connection.markClientLoaded();   // otherwise a not-yet-loaded client is invulnerable
        MagusData cd = ModAttachments.get(caster), vd = ModAttachments.get(victim);
        cd.setMana(0);
        float victimPrana = vd.mana() + vd.od(), victimHealth = victim.getHealth();
        tendril.perform(caster, level, cd, 1f);
        h.assertTrue(victim.getHealth() < victimHealth, "the spear stabs");
        h.assertTrue(victim.hasEffect(MobEffects.SLOWNESS), "the tendril entangles");
        float taken = victimPrana - (vd.mana() + vd.od());
        h.assertTrue(taken > 0 && cd.mana() > 0, "it drains the magus's prana into the caster");

        LivingEntity pig = h.spawn(EntityTypes.PIG, new Vec3(0.5, 1, 6.5));
        cd.setMana(0);
        victim.discard();
        caster.setXRot(11f);   // look down at the pig, which is shorter than the eye line
        tendril.perform(caster, level, cd, 1f);
        h.assertTrue(pig.hasEffect(MobEffects.SLOWNESS) && cd.mana() > 0, "a beast is held and its life drained too");
        h.succeed();
    }

    private static void absorption(GameTestHelper h) {
        ServerPlayer p = magus(h, 0.5, 0.5);
        MagusData d = ModAttachments.get(p);
        d.learn(ModMagecraft.GANDR.get().id());
        d.setElements(EnumSet.of(Element.FIRE, Element.WIND));
        h.assertTrue(AriaChant.start(p, ModMagecraft.GANDR.get(), AriaTier.SINGLE_ACTION), "an ordinary magus chants Gandr");
        d.clearAria();

        Matou.implant(p, 12, 3);
        h.assertTrue(Matou.state(p).crestWorms() == 12 && Matou.state(p).nerveWorms() == 3, "the worms are counted");
        h.assertTrue(d.elements().equals(EnumSet.of(Element.WATER)), "implantation turns the element to Water");
        h.assertTrue(!AriaChant.start(p, ModMagecraft.GANDR.get(), AriaTier.SINGLE_ACTION) && !d.isChanting(), "a worm carrier cannot chant a Curse");
        d.learn(ModMagecraft.SHADOW_TENDRIL.get().id());
        h.assertTrue(AriaChant.start(p, ModMagecraft.SHADOW_TENDRIL.get(), AriaTier.SINGLE_ACTION), "but the Matou crafts still come");
        h.succeed();
    }

    /** Jar and pit: worms go in, feed decides the breed, string spins cocoons; a cocoon hatches for its master. */
    private static void wormBreeding(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer p = magus(h, 0.5, 0.5);
        BlockPos jarPos = new BlockPos(2, 1, 2);
        h.setBlock(jarPos, ModBlocks.WORM_JAR.get());
        WormNestBlockEntity jar = (WormNestBlockEntity) h.getBlockEntity(jarPos, WormNestBlockEntity.class);
        h.assertTrue(jar.setFeed(new ItemStack(Items.BEEF)), "meat is a feed");
        jar.addWorm();
        Runnable breed = () -> { for (int i = 0; i < jar.breedTicks(); i++) jar.tick(level); };
        breed.run();
        h.assertTrue(jar.worms() == 1, "a lone worm does not breed");
        jar.addWorm();
        breed.run();
        h.assertTrue(jar.worms() == 3 && jar.feed().isEmpty(), "meat breeds a Crest Worm");
        h.assertTrue(jar.setFeed(new ItemStack(Items.GLISTERING_MELON_SLICE)), "glistering melon is a feed");
        breed.run();
        h.assertTrue(jar.takeOutput().is(ModItems.HEALING_WORM.get()), "it breeds a healing worm");
        jar.setFeed(new ItemStack(Items.FERMENTED_SPIDER_EYE));
        breed.run();
        h.assertTrue(jar.takeOutput().is(ModItems.LUST_WORM.get()), "a fermented spider eye breeds a Lust Worm");
        jar.setFeed(new ItemStack(Items.BONE));
        breed.run();
        h.assertTrue(jar.takeOutput().is(ModItems.SPINE_WORM.get()), "bone breeds a Spine Worm");
        jar.setFeed(new ItemStack(Items.STRING));
        breed.run();
        h.assertTrue(jar.takeOutput().is(ModItems.WORM_COCOON.get()), "string: the worms spin a cocoon");
        h.assertTrue(!jar.setFeed(new ItemStack(Items.DIRT)), "worms will not eat dirt");

        BlockPos pitPos = new BlockPos(-2, 1, 2);
        h.setBlock(pitPos, ModBlocks.WORM_PIT.get());
        WormNestBlockEntity pit = (WormNestBlockEntity) h.getBlockEntity(pitPos, WormNestBlockEntity.class);
        h.assertTrue(pit.capacity() > jar.capacity() && pit.breedTicks() < jar.breedTicks(), "the pit holds more and breeds faster");
        for (int i = 0; i < WormNestBlockEntity.GIANT_WORMS; i++) pit.addWorm();
        pit.setFeed(new ItemStack(Items.STRING));
        for (int i = 0; i < pit.breedTicks(); i++) pit.tick(level);
        h.assertTrue(pit.takeOutput().is(ModItems.GIANT_WORM_COCOON.get()), "a full pit cocoons a Giant Worm");

        for (var block : java.util.List.of(ModBlocks.WORM_COCOON.get(), ModBlocks.GIANT_WORM_COCOON.get())) {
            BlockPos c = new BlockPos(0, 1, 4);
            h.setBlock(c, block);
            WormCocoonBlockEntity cocoon = (WormCocoonBlockEntity) h.getBlockEntity(c, WormCocoonBlockEntity.class);
            h.assertTrue(cocoon.hatch(level) == null, "a cocoon with no master waits");
            cocoon.setOwner(p);
            FamiliarEntity worm = cocoon.hatch(level);
            h.assertTrue(worm != null && worm.isOwnedBy(p) && worm.kind() == cocoon.hatches(), "it hatches for its master");
            h.assertTrue(level.getBlockState(h.absolutePos(c)).isAir(), "the cocoon is spent");
            h.assertTrue(worm.kind() == (block == ModBlocks.WORM_COCOON.get() ? FamiliarKind.BLADE_WING_WORM : FamiliarKind.GIANT_WORM), "the right breed");
            worm.discard();
        }
        h.succeed();
    }

    /** Healing and Lust Worms; worms shrug off illusions. */
    private static void wormBreeds(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer p = magus(h, 0.5, 0.5);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.connection.markClientLoaded();

        p.setHealth(6f);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HEALING_WORM.get(), 2));
        ModItems.HEALING_WORM.get().use(level, p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.getHealth() >= 13f && p.getMainHandItem().getCount() == 1, "a healing worm closes wounds and is spent");

        Animal cow = h.spawn(EntityTypes.COW, new Vec3(2.5, 1, 0.5));
        float cowHealth = cow.getHealth();
        WormItems.LustWorm.infest(level, p, cow);
        h.assertTrue(cow.isInLove() && cow.getHealth() < cowHealth && cow.hasEffect(MobEffects.SLOWNESS), "on an animal: fed on, crippled, and in love");
        LivingEntity villager = h.spawn(EntityTypes.VILLAGER, new Vec3(-2.5, 1, 0.5));
        float vHealth = villager.getHealth();
        WormItems.LustWorm.infest(level, p, villager);
        h.assertTrue(villager.getHealth() < vHealth && villager.hasEffect(MobEffects.WEAKNESS), "on a villager: only fed on and crippled");
        h.assertTrue(!(villager instanceof Animal), "villagers never go into love mode");

        FamiliarEntity worm = FamiliarEntity.spawn(level, FamiliarTypes.of(FamiliarKind.BLADE_WING_WORM), p, h.absoluteVec(new Vec3(0.5, 2, 3.5)));
        h.assertTrue(!EyeService.reaches(p, worm, MysticEyeType.ILLUSION), "illusions do not work on the worms");
        h.assertTrue(EyeService.reaches(p, worm, MysticEyeType.BINDING), "other eyes still reach them");
        h.assertTrue(EyeService.reaches(p, cow, MysticEyeType.ILLUSION), "illusions still work on other creatures");
        worm.discard();
        h.succeed();
    }

    /** The pit and the self-made ritual both implant; a crest bearer is refused, and a carrier cannot graft one. */
    private static void implantation(GameTestHelper h) {
        BlockPos pitPos = new BlockPos(0, 1, 0);
        h.setBlock(pitPos, ModBlocks.WORM_PIT.get());
        WormNestBlockEntity pit = (WormNestBlockEntity) h.getBlockEntity(pitPos, WormNestBlockEntity.class);
        for (int i = 0; i < MatouEvents.PIT_DOSE; i++) pit.addWorm();
        ServerPlayer p = magus(h, 0.5, 0.5);
        Vec3 top = h.absoluteVec(new Vec3(0.5, 2, 0.5));
        p.snapTo(top.x, top.y, top.z, 0, 0);
        MagusData d = ModAttachments.get(p);
        d.setAwakened(false);
        int circuits = d.circuitQuantity();
        MatouEvents.pit(p);
        h.assertTrue(!Matou.state(p).carrier(), "standing in the pit is not enough");
        p.setShiftKeyDown(true);
        for (int i = 0; i < MatouEvents.PIT_SECONDS; i++) MatouEvents.pit(p);
        MatouState s = Matou.state(p);
        h.assertTrue(s.crestWorms() == MatouEvents.PIT_DOSE && s.nerveWorms() == MatouEvents.PIT_DOSE / Matou.NERVE_SHARE, "the pit implants a dose");
        h.assertTrue(pit.worms() == 0, "the worms leave the pit");
        h.assertTrue(d.isAwakened() && d.circuitQuantity() == circuits + MatouEvents.PIT_DOSE / Matou.WORMS_PER_CIRCUIT, "they force circuits open");
        h.assertTrue(d.knows(ModMagecraft.SHADOW_TENDRIL.get().id()) && d.knows(ModMagecraft.CREST_WORMS.get().id()), "and carve the Matou crafts in");
        h.assertTrue(s.pain() > 0, "acclimatization hurts");
        p.setItemInHand(InteractionHand.MAIN_HAND, com.fatemagecraft.item.MagicCrestItem.of(new MagicCrest(1, "Test", java.util.List.of(), 0)));
        h.assertTrue(ModItems.MAGIC_CREST.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND) == InteractionResult.FAIL && d.crest().isEmpty(),
                "the worms hold the crest's place");

        BlockPos circle = new BlockPos(3, 1, 0);
        h.setBlock(circle, ModBlocks.RITUAL_CIRCLE.get());
        ServerPlayer q = magus(h, 3.5, 0.5);
        q.setShiftKeyDown(true);
        q.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);   // creative keeps the stack
        q.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CREST_WORM.get(), 8));
        ModItems.CREST_WORM.get().use(h.getLevel(), q, InteractionHand.MAIN_HAND);
        h.assertTrue(Matou.state(q).crestWorms() == 8 && Matou.state(q).nerveWorms() == 2 && q.getMainHandItem().isEmpty(),
                "the self-made ritual implants the worms you bred");

        ServerPlayer bearer = magus(h, -3.5, 0.5);
        ModAttachments.get(bearer).setCrest(new MagicCrest(1, "Test", java.util.List.of(), 0));
        h.assertTrue(Matou.implant(bearer, 8, 2) == 0 && !Matou.state(bearer).carrier(), "a crest bearer is refused");
        h.succeed();
    }

    /** A frail, decaying, hungry body; the Baptism Rite burns out all but the nerve worms. */
    private static void carrier(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer p = magus(h, 0.5, 0.5);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.connection.markClientLoaded();
        MagusData d = ModAttachments.get(p);
        float fullHealth = p.getMaxHealth();
        int circuits = d.circuitQuantity();
        Matou.implant(p, 32, 8);
        p.setData(ModAttachments.MATOU, Matou.state(p).withPain(0).withCarried(48000));
        d.setMana(d.manaCapacity());
        float mana = d.mana() + d.od();
        Matou.tick(p);
        h.assertTrue(p.getMaxHealth() == fullHealth - (32 / 8 + 2), "the worms and two days of decay weaken the body");
        h.assertTrue(d.mana() + d.od() < mana, "the worms eat prana");

        d.setMana(0);
        d.setOd(0);
        p.setHealth(10f);
        p.tickCount = 100;
        p.damageCooldownTime = 0;   // the implantation's hurt still guards this tick
        Matou.tick(p);
        h.assertTrue(p.getHealth() < 10f, "starved, they eat flesh");

        ServerPlayer priest = magus(h, 3.5, 0.5);
        ModMagecraft.BAPTISM_RITE.get().perform(priest, level, ModAttachments.get(priest), 1f);
        MatouState s = Matou.state(p);
        h.assertTrue(s.crestWorms() == 8 && s.nerveWorms() == 8, "the Baptism Rite burns out all but the nerve worms");
        h.assertTrue(d.circuitQuantity() == circuits + 16 / 4, "the circuits they forced go with them");
        h.assertTrue(Matou.barsCurses(p), "the nerve worms stay, and so does the bar on Curses");
        h.assertTrue(Matou.burnOut(p) == 0, "a second rite finds nothing more to burn");
        p.setData(ModAttachments.MATOU, MatouState.NONE);
        Matou.tick(p);
        h.assertTrue(p.getMaxHealth() == fullHealth, "with no worms the body is whole");
        h.succeed();
    }

    /** The mansion: a library chest of Matou books, and the worm pit beneath with Giant Worm cocoons. */
    private static void house(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 0, 2));
        var piece = new MatouHousePiece(level.getRandom(), o.getX(), o.getZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                new net.minecraft.world.level.levelgen.structure.BoundingBox(o.getX() - 32, level.getMinY(), o.getZ() - 32,
                        o.getX() + 48, level.getMaxY(), o.getZ() + 48),
                net.minecraft.world.level.ChunkPos.containing(o), o);
        var bb = piece.getBoundingBox();
        int pits = 0, fullPits = 0, cocoons = 0, shelves = 0, ladders = 0, chests = 0, gold = 0;   // ladders: the steps down
        for (BlockPos pos : BlockPos.betweenClosed(bb.minX(), bb.minY() - MatouHousePiece.DEPTH, bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
            var b = level.getBlockState(pos);
            if (b.is(ModBlocks.WORM_PIT.get())) {
                pits++;
                if (level.getBlockEntity(pos) instanceof WormNestBlockEntity n && n.worms() >= MatouEvents.PIT_DOSE) fullPits++;
            }
            if (b.is(ModBlocks.GIANT_WORM_COCOON.get())) cocoons++;
            if (b.is(net.minecraft.world.level.block.Blocks.YELLOW_POPLAR_LEAVES)) gold++;
            if (b.is(net.minecraft.world.level.block.Blocks.BOOKSHELF)) shelves++;
            if (b.is(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICK_STAIRS)) ladders++;
            if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c
                    && MatouHousePiece.LIBRARY.equals(c.getLootTable())) chests++;
        }
        h.assertTrue(pits > 20 && fullPits == pits, "the pit beneath is floored with worm pits full enough to implant");
        h.assertTrue(cocoons >= 3, "Giant Worms are cocooned in the pit");
        h.assertTrue(shelves > 20 && chests == 1, "a library, with a chest of the family's books");
        h.assertTrue(ladders >= MatouHousePiece.DEPTH - 1, "a stone stair leads down the wall to the pit: " + ladders);
        h.assertTrue(gold > 40, "golden trees stand in the garden: " + gold);
        var worms = level.getEntitiesOfClass(com.fatemagecraft.familiar.FamiliarEntity.class,
                net.minecraft.world.phys.AABB.of(bb).inflate(0, MatouHousePiece.DEPTH, 0), com.fatemagecraft.familiar.FamiliarEntity::nest);
        h.assertTrue(worms.size() == MatouHousePiece.WORMS.length && worms.stream().allMatch(w -> w.kind().worm() && w.ownerId() == null),
                "the pit's own worms live in it, masterless: " + worms.size());

        var loot = level.getServer().reloadableRegistries().getLootTable(MatouHousePiece.LIBRARY);
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(o))
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        var items = loot.getRandomItems(params);
        var crafts = items.stream().map(i -> i.get(com.fatemagecraft.registry.ModDataComponents.GRIMOIRE.get()))
                .filter(java.util.Objects::nonNull).map(c -> c.craft()).toList();
        h.assertTrue(crafts.contains(ModMagecraft.SHADOW_TENDRIL.getId()) && crafts.contains(ModMagecraft.CREST_WORMS.getId()), "the Matou crafts are written there");
        h.assertTrue(items.stream().anyMatch(i -> i.is(ModItems.ALCHEMY_NOTES.get())), "and the alchemy notes");
        h.succeed();
    }

    /** The alchemy notes work a material with no prana and no circuits at all. */
    private static void alchemy(GameTestHelper h) {
        ServerPlayer p = magus(h, 0.5, 0.5);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        MagusData d = ModAttachments.get(p);
        d.setAwakened(false);
        d.setCircuitsActive(false);
        d.setMana(0);
        d.setOd(0);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ALCHEMY_NOTES.get()));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.RAW_IRON, 2));
        h.assertTrue(ModItems.ALCHEMY_NOTES.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS_SERVER, "it works");
        h.assertTrue(p.getOffhandItem().getCount() == 1 && p.getInventory().countItem(Items.IRON_INGOT) == 1, "raw iron becomes iron");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.DIRT));
        h.assertTrue(ModItems.ALCHEMY_NOTES.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND) == InteractionResult.FAIL
                && p.getOffhandItem().getCount() == 1, "nothing to make of dirt");
        h.succeed();
    }

    /** A Spine Worm moves a fresh corpse: it fights for its master, never turns on them, falls apart in time and drops nothing. */
    private static void corpsePuppet(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer p = magus(h, 0.5, 0.5);
        Vec3 spot = h.absoluteVec(new Vec3(0.5, 1, 3.5));
        h.assertTrue(Puppets.raiseCorpse(p, spot) == null, "no body, nothing to raise");
        LivingEntity dead = h.spawn(EntityTypes.ZOMBIE, new Vec3(0.5, 1, 3.5));
        dead.kill(level);
        h.assertTrue(Puppets.raiseCorpse(p, spot) == null, "only a magus carrying Crest Worms can do it");
        Matou.implant(p, 8, 2);
        Mob corpse = Puppets.raiseCorpse(p, spot);
        h.assertTrue(corpse != null && corpse.getType() == EntityTypes.ZOMBIE && Puppets.isPuppetOf(corpse, p) && Puppets.of(corpse).corpse(),
                "the worm takes the spine's place and the body rises");
        h.assertTrue(Puppets.raiseCorpse(p, spot) == null, "a body rises once");
        corpse.setTarget(p);
        h.assertTrue(corpse.getTarget() != p, "it never turns on its master");
        LivingEntity foe = h.spawn(EntityTypes.SKELETON, new Vec3(-3.5, 1, 0.5));
        Puppets.tick(p);
        h.assertTrue(corpse.getTarget() == foe, "it fights what threatens its master");
        corpse.setData(ModAttachments.PUPPET, new Puppet(p.getUUID().toString(), true, level.getGameTime()));
        Puppets.tick(p);
        h.assertTrue(corpse.isRemoved(), "in time the corpse falls apart");

        LivingEntity boss = h.spawn(EntityTypes.WITHER, new Vec3(-6.5, 3, 6.5));
        boss.kill(level);
        h.assertTrue(Puppets.raiseCorpse(p, h.absoluteVec(new Vec3(-6.5, 3, 6.5))) == null, "no boss is a puppet");
        foe.discard();
        h.succeed();
    }

    /** A Crest Worm put on a living creature by a carrier binds it as their puppet; not players, not twice. */
    private static void livingPuppet(GameTestHelper h) {
        ServerPlayer p = magus(h, 0.5, 0.5);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        LivingEntity wolf = h.spawn(EntityTypes.WOLF, new Vec3(2.5, 1, 0.5));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CREST_WORM.get(), 3));
        var worm = ModItems.CREST_WORM.get();
        h.assertTrue(worm.interactLivingEntity(p.getMainHandItem(), p, wolf, InteractionHand.MAIN_HAND) == InteractionResult.PASS,
                "a magus without worms of their own cannot bind");
        Matou.implant(p, 8, 2);
        h.assertTrue(worm.interactLivingEntity(p.getMainHandItem(), p, wolf, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS_SERVER
                && Puppets.isPuppetOf(wolf, p) && !Puppets.of(wolf).corpse() && Puppets.of(wolf).expires() == 0, "the implanted worm binds the living for good");
        h.assertTrue(p.getMainHandItem().getCount() == 2, "the worm is spent");
        ServerPlayer other = magus(h, -2.5, 0.5);
        h.assertTrue(!Puppets.bind(p, other), "a player is never made a puppet");
        Matou.implant(other, 8, 2);
        h.assertTrue(!Puppets.bind(other, wolf), "one master to a puppet");
        ((Mob) wolf).setTarget(p);
        h.assertTrue(((Mob) wolf).getTarget() != p, "it never turns on its master");
        h.succeed();
    }

    private static ServerPlayer mortal(GameTestHelper h, double x, double z) {
        ServerPlayer p = magus(h, x, z);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.connection.markClientLoaded();
        return p;
    }

    /** Hides the main-body worm of {@code p} at {@code rel}, as setting it down would. */
    private static BlockPos hideSoul(GameTestHelper h, ServerPlayer p, BlockPos rel) {
        h.setBlock(rel, ModBlocks.SOUL_WORM.get());
        BlockPos at = h.absolutePos(rel);
        ModBlocks.SOUL_WORM.get().setPlacedBy(h.getLevel(), at, h.getLevel().getBlockState(at), p, new ItemStack(ModItems.SOUL_WORM.get()));
        return at;
    }

    /** A full carrier becomes worms; struck down they scatter instead of dying, and reform by devouring. */
    private static void wormBody(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pitPos = new BlockPos(0, 1, 0);
        h.setBlock(pitPos, ModBlocks.WORM_PIT.get());
        WormNestBlockEntity pit = (WormNestBlockEntity) h.getBlockEntity(pitPos, WormNestBlockEntity.class);
        for (int i = 0; i < MatouEvents.PIT_DOSE; i++) pit.addWorm();
        ServerPlayer p = mortal(h, 0.5, 0.5);
        Vec3 top = h.absoluteVec(new Vec3(0.5, 2, 0.5));
        p.snapTo(top.x, top.y, top.z, 0, 0);
        h.assertTrue(!WormBody.become(p), "only a body full of worms becomes worms");
        Matou.implant(p, Matou.MAX_WORMS, 16);
        p.setShiftKeyDown(true);
        for (int i = 0; i < MatouEvents.PIT_SECONDS; i++) MatouEvents.pit(p);
        h.assertTrue(WormBody.state(p).active() && p.getInventory().countItem(ModItems.SOUL_WORM.get()) == 1,
                "a full carrier in the pit becomes worms and holds the main-body worm");
        p.setShiftKeyDown(false);
        h.assertTrue(!WormBody.onFatal(p, level.damageSources().generic()), "with the soul not yet hidden, death is death");

        hideSoul(h, p, new BlockPos(4, 1, 4));
        h.assertTrue(WormBody.state(p).soul().isPresent(), "the soul lives in the hidden worm");
        p.hurtServer(level, level.damageSources().generic(), 1000f);
        h.assertTrue(p.isAlive() && WormBody.state(p).scattered() && p.hasEffect(MobEffects.INVISIBILITY), "a fatal blow scatters them into Blood Worms");
        h.assertTrue(!Vampirism.isVampire(p) && !com.fatemagecraft.church.Executor.isHeretic(p, level), "the Church does not count them a vampire");

        LivingEntity pig = h.spawn(EntityTypes.PIG, new Vec3(1.5, 2, 0.5));
        WormBody.tick(p);
        h.assertTrue(!pig.isAlive() && !WormBody.state(p).scattered() && p.getHealth() == p.getMaxHealth(), "they devour a living creature and reform");

        p.setData(ModAttachments.WORM_BODY, WormBody.state(p).withSoulTicks(WormBody.ROT_DAYS * 24000));
        p.tickCount = 600;
        WormBody.tick(p);
        h.assertTrue(p.hasEffect(MobEffects.NAUSEA) && WormBody.state(p).decay() >= WormBody.ROT_DAYS, "the soul decays");
        h.succeed();
    }

    /** Destroy the main-body worm and its owner dies; the owner alone can take it up safely. */
    private static void soulWorm(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer p = mortal(h, 0.5, 0.5);
        p.setData(ModAttachments.WORM_BODY, new WormBodyState(true, java.util.Optional.empty(), false, 0));
        BlockPos at = hideSoul(h, p, new BlockPos(3, 1, 0));
        ServerPlayer thief = mortal(h, -2.5, 0.5);
        thief.setShiftKeyDown(true);
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false);
        level.getBlockState(at).useWithoutItem(level, thief, hit);
        h.assertTrue(level.getBlockState(at).is(ModBlocks.SOUL_WORM.get()), "no one else can take it up");
        p.setShiftKeyDown(true);
        level.getBlockState(at).useWithoutItem(level, p, hit);
        h.assertTrue(level.getBlockState(at).isAir() && p.isAlive() && WormBody.state(p).soul().isEmpty()
                && p.getInventory().countItem(ModItems.SOUL_WORM.get()) == 1, "its owner takes it up unharmed");

        at = hideSoul(h, p, new BlockPos(3, 1, 0));
        level.destroyBlock(at, false);
        h.assertTrue(!p.isAlive() && !WormBody.state(p).active(), "destroy it, and its owner dies");

        ServerPlayer q = mortal(h, 0.5, 3.5);
        q.setData(ModAttachments.WORM_BODY, new WormBodyState(true,
                java.util.Optional.of(net.minecraft.core.GlobalPos.of(level.dimension(), h.absolutePos(new BlockPos(-3, 1, 3)))), false, 0));
        WormBody.tick(q);
        h.assertTrue(!q.isAlive(), "a soul whose worm is gone dies with it");
        h.succeed();
    }
}
